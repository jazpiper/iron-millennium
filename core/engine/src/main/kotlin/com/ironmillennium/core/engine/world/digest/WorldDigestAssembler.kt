package com.ironmillennium.core.engine.world.digest

import com.ironmillennium.core.engine.world.*
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity

/**
 * WorldDigestAssembler: Compiles structured turn digest at Phase 6g.
 * Strictly enforces the Information Firewall: unintercepted secret actions are dropped.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §4.2, §6.1.
 */
object WorldDigestAssembler {

    /**
     * Raw candidate action event before digest filtering.
     */
    data class CandidateDigestRecord(
        val actor: NationId,
        val actionType: String = "",
        val actionKey: ActionKey = ActionKey.JOINT_STATEMENT,
        val target: NationId? = null,
        val justification: String = "",
        val isHistorical: Boolean = false,
        val isSuccess: Boolean = true,
        val visibility: Visibility = Visibility.PUBLIC,
        val magnitude: Int = 1,
        val rationale: List<RationaleTag> = emptyList(),
        val rationaleTags: List<RationaleTag> = rationale,
        val leader: String = "",
        val leaderName: String = leader,
        val quoteSeed: String = ""
    ) {
        val effectiveActionType: String
            get() = if (actionType.isNotBlank()) actionType else actionKey.name
        val effectiveRationale: List<RationaleTag>
            get() = if (rationale.isNotEmpty()) rationale else rationaleTags
        val effectiveLeader: String
            get() = if (leaderName.isNotBlank()) leaderName else leader
    }

    /**
     * Assembles immutable WorldDigest for downstream SLM consumption.
     */
    fun assemble(
        turn: Int,
        observerNation: NationId = NationId.KOR,
        playerNation: NationId = observerNation,
        candidateRecords: List<CandidateDigestRecord> = emptyList(),
        candidates: List<CandidateDigestRecord> = candidateRecords,
        alliedBhi: Double = 0.0,
        bhiCounterpart: NationId? = null,
        isBhiIntercepted: Boolean = false,
        globalGravity: Double = 1.0,
        playerAllies: Set<NationId> = emptySet()
    ): WorldDigest {
        val effectiveObserver = if (observerNation != NationId.KOR) observerNation else playerNation
        val records = if (candidates.isNotEmpty()) candidates else candidateRecords

        // Step 1 & 2: Information Firewall - Strictly keep only PUBLIC or INTERCEPTED actions
        val visibleCandidates = records.filter {
            it.visibility == Visibility.PUBLIC || it.visibility == Visibility.INTERCEPTED
        }

        // Step 3: Prioritization:
        // a. Magnitude descending (3 > 2 > 1)
        // b. Direct player relevance
        // c. Original order
        val sorted = visibleCandidates.sortedWith(
            compareByDescending<CandidateDigestRecord> { it.magnitude }
                .thenByDescending {
                    (it.actor == effectiveObserver || it.target == effectiveObserver || (it.target != null && it.target in playerAllies))
                }
        )

        // Step 4: Top <= 3 records
        val topRecords = sorted.take(3).map {
            NpcActionRecord(
                actor = it.actor.name,
                actionType = it.effectiveActionType,
                target = it.target?.name,
                justification = it.justification,
                isHistorical = it.isHistorical,
                visibility = it.visibility,
                magnitude = it.magnitude,
                rationale = it.effectiveRationale.take(2),
                leader = it.effectiveLeader,
                quoteSeed = it.quoteSeed
            )
        }

        // Step 5: Diplomatic Dossier (only if BHI > 75 AND intercepted)
        val dossier = if (alliedBhi > 75.0 && isBhiIntercepted && bhiCounterpart != null) {
            DiplomaticDossier(
                actor = effectiveObserver.name,
                counterpart = bhiCounterpart.name,
                formalRelation = 60,
                bhi = alliedBhi,
                confidence = "B"
            )
        } else null

        // Step 6: Gravity band
        val gravityBand = HistoricalGravity.getGravityBand(globalGravity)

        return WorldDigest(
            turn = turn,
            records = topRecords,
            dossier = dossier,
            gravityBand = gravityBand
        )
    }

    fun formatCompactPrompt(digest: WorldDigest): String = formatCompactSummary(digest)

    /**
     * Compact single-line summary string for prompt injection (residual token budget <= 25 tokens).
     * Format: [WORLD] ACTOR:ACTION>TGT(RATIONALE1,RATIONALE2) | ACTOR2:ACTION2*(RATIONALE)
     */
    fun formatCompactSummary(digest: WorldDigest): String {
        if (digest.records.isEmpty()) return ""
        val recordStrings = digest.records.map { r ->
            val tgt = if (r.target != null) ">${r.target}" else ""
            val secretStar = if (r.visibility == Visibility.INTERCEPTED) "*" else ""
            val rat = if (r.rationale.isNotEmpty()) "(${r.rationale.joinToString(",") { it.name.take(6) }})" else ""
            "${r.actor}:${r.actionType}$tgt$secretStar$rat"
        }
        return "[WORLD] " + recordStrings.joinToString(" | ")
    }
}
