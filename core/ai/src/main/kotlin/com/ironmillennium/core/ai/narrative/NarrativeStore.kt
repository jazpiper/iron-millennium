package com.ironmillennium.core.ai.narrative

import org.json.JSONObject

/**
 * How long a kind's entries are kept: the last [keepMonths] turns and/or the newest [maxEntries]. A [spared] kind loses
 * entries to the byte cap only after every other kind's are gone (its old entries are the point of keeping it).
 */
data class Retention(val keepMonths: Int? = DEFAULT_KEEP_MONTHS, val maxEntries: Int? = null, val spared: Boolean = false) {
    init {
        require(keepMonths == null || keepMonths > 0) { "keepMonths must be positive" }
        require(maxEntries == null || maxEntries > 0) { "maxEntries must be positive" }
    }

    companion object {
        const val DEFAULT_KEEP_MONTHS = 12
    }
}

/** Registered kinds and the store's byte cap. Every kind is generated per turn, so an unbounded one is rejected. */
class NarrativePolicy(retention: Map<NarrativeKind, Retention>, val maxBytes: Int = MAX_BYTES) {
    val retention: Map<NarrativeKind, Retention> = retention.toMap()

    init {
        for ((kind, rule) in this.retention) {
            require(rule.keepMonths != null || rule.maxEntries != null) { "per-turn kind $kind needs keepMonths or maxEntries" }
        }
    }

    companion object {
        const val MAX_BYTES: Int = 96 * 1024
        /** Chronicle lines kept (A2 record cap: the newest lines in full, older ones dropped); the session keeps as many records. */
        const val CHRONICLE_MAX_ENTRIES: Int = 48
        /** Backgrounds of current and recently departed cast members; the session prunes the rest with [NarrativeStore.retain]. */
        const val CAST_MAX_ENTRIES: Int = 32
        /** Era chapters kept (one per 120 turns, so T2400) and paragraphs per chapter; all are kept, spared by the byte cap. */
        const val ERA_MAX_CHAPTERS: Int = 20
        const val ERA_PARAGRAPHS: Int = 4
        val DEFAULT = NarrativePolicy(
            NarrativeKind.entries.associateWith { kind ->
                when (kind) {
                    NarrativeKind.CHRONICLE -> Retention(keepMonths = null, maxEntries = CHRONICLE_MAX_ENTRIES)
                    NarrativeKind.CAST -> Retention(keepMonths = null, maxEntries = CAST_MAX_ENTRIES)
                    NarrativeKind.ERA -> Retention(keepMonths = null, maxEntries = ERA_MAX_CHAPTERS * ERA_PARAGRAPHS, spared = true)
                    else -> Retention()
                }
            }
        )
    }
}

/**
 * Immutable record of displayed narrative text plus the per-kind budget miss counters. Entries are ordered by
 * (turn, kind) and by insertion within a group; retention and the [NarrativePolicy.maxBytes] cap evict oldest first.
 * Determinism lives here: text is stored when displayed and every later display reads it back.
 */
class NarrativeStore private constructor(
    val entries: List<NarrativeEntry>,
    val misses: Map<NarrativeKind, Int>,
    val policy: NarrativePolicy
) {
    val isEmpty: Boolean get() = entries.isEmpty() && misses.isEmpty()

    /** Upper bound of the encoded entries' UTF-8 size; the cap applies to this. */
    val byteSize: Int get() = entries.sumOf(::entryBytes)

    fun get(turn: Int, kind: NarrativeKind, key: String): NarrativeEntry? =
        entries.firstOrNull { it.turn == turn && it.kind == kind && it.key == key }

    /** The (turn, kind) group in stored order. */
    fun group(turn: Int, kind: NarrativeKind): List<NarrativeEntry> = entries.filter { it.turn == turn && it.kind == kind }

    /** AI entries of the newest (turn, kind) group holding any; empty if none. */
    fun lastAiGroup(): List<NarrativeEntry> {
        val last = entries.lastOrNull { it.source == NarrativeSource.AI } ?: return emptyList()
        return group(last.turn, last.kind).filter { it.source == NarrativeSource.AI }
    }

    fun missCount(kind: NarrativeKind): Int = misses[kind] ?: 0

    fun recordMiss(kind: NarrativeKind): NarrativeStore = NarrativeStore(entries, misses + (kind to missCount(kind) + 1), policy)

    fun put(vararg added: NarrativeEntry): NarrativeStore = put(added.asList())

    /** Adds or replaces entries by (turn, kind, key), then applies retention and the byte cap. Unchanged → this. */
    fun put(added: List<NarrativeEntry>): NarrativeStore {
        for (entry in added) require(entry.kind in policy.retention) { "kind ${entry.kind} is not registered" }
        var list = entries
        for (entry in added) {
            val index = list.indexOfFirst { it.turn == entry.turn && it.kind == entry.kind && it.key == entry.key }
            list = when {
                index >= 0 && list[index] == entry -> list
                index >= 0 -> list.toMutableList().also { it[index] = entry }
                else -> {
                    val at = list.indexOfFirst { it.turn > entry.turn || (it.turn == entry.turn && it.kind > entry.kind) }
                    list.toMutableList().also { if (at < 0) it.add(entry) else it.add(at, entry) }
                }
            }
        }
        return if (list === entries) this else NarrativeStore(evict(list), misses, policy)
    }

    /** Drops the [kind] entries whose key is not in [keys]; other kinds are untouched. Unchanged → this. */
    fun retain(kind: NarrativeKind, keys: Set<String>): NarrativeStore {
        val kept = entries.filter { it.kind != kind || it.key in keys }
        return if (kept.size == entries.size) this else NarrativeStore(kept, misses, policy)
    }

    private fun evict(list: List<NarrativeEntry>): List<NarrativeEntry> {
        val latest = list.maxOf { it.turn }
        var kept = list.filter { e -> policy.retention.getValue(e.kind).keepMonths?.let { e.turn > latest - it } ?: true }
        val excess = policy.retention.mapValues { (kind, rule) ->
            rule.maxEntries?.let { max -> (kept.count { it.kind == kind } - max).coerceAtLeast(0) } ?: 0
        }.toMutableMap()
        kept = kept.filter { e ->
            val left = excess.getValue(e.kind)
            if (left > 0) excess[e.kind] = left - 1
            left == 0
        }
        var size = kept.sumOf(::entryBytes)
        if (size <= policy.maxBytes) return kept
        val dropped = HashSet<Int>()
        // Oldest first: every other kind, then the spared ones.
        for (spared in listOf(false, true)) {
            for (i in kept.indices) {
                if (size <= policy.maxBytes) break
                if (policy.retention.getValue(kept[i].kind).spared != spared) continue
                size -= entryBytes(kept[i])
                dropped += i
            }
        }
        return kept.filterIndexed { i, _ -> i !in dropped }
    }

    companion object {
        /** `{"turn":<int>,"kind":"<9>","key":,"source":"<8>","text":},` with the widest values. */
        private const val ENTRY_OVERHEAD = 80

        val EMPTY: NarrativeStore = empty()

        fun empty(policy: NarrativePolicy = NarrativePolicy.DEFAULT): NarrativeStore = NarrativeStore(emptyList(), emptyMap(), policy)

        /** Rebuilds a decoded store: unregistered kinds are dropped, order, retention and the cap are re-applied. */
        internal fun restore(entries: List<NarrativeEntry>, misses: Map<NarrativeKind, Int>, policy: NarrativePolicy): NarrativeStore {
            val base = NarrativeStore(emptyList(), misses, policy)
            return base.put(entries.filter { it.kind in policy.retention })
        }

        private fun entryBytes(e: NarrativeEntry): Int =
            JSONObject.quote(e.text).toByteArray(Charsets.UTF_8).size + JSONObject.quote(e.key).toByteArray(Charsets.UTF_8).size + ENTRY_OVERHEAD
    }
}
