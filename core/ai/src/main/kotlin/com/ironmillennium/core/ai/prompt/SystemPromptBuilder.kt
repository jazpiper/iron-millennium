package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import java.util.Locale
import kotlin.math.abs

/**
 * State parameters for building compressed [CURRENT_STATE] snapshot.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §2.2.
 */
data class PromptStateSnapshot(
    val year: Int = 2000,
    val month: Int = 1,
    val turnNumber: Int = 1,
    val nationId: String = "KOR",
    val leaderName: String = "김대중",
    val moneyBillions: Double = 85.0,
    val monthlyIncomeBillions: Double = 1.1,
    val politicalPower: Int = 120,
    val oilStockpile: Int = 65,
    val steelStockpile: Int = 120,
    val elecStockpile: Int = 65,
    val gdpGrowthPercent: Double = 5.4,
    val inflationPercent: Double = 2.8,
    val unemploymentPercent: Double = 4.1,
    val tradeBalanceBillions: Double = 1.2,
    val armyDivisions: Int = 28,
    val navyFleets: Int = 7,
    val airWings: Int = 12,
    val specialBrigades: Int = 3,
    val supplyPercent: Int = 80,
    val stabilityPercent: Int = 75,
    val approvalPercent: Int = 68,
    val oppositionPercent: Int = 35,
    val policyFocus: String = "chaebol_reform",
    val diplomaticRelations: Map<String, Int> = mapOf("USA" to 85, "JPN" to 60, "CHN" to 45, "RUS" to 40, "PRK" to -75),
    val lastPlayerOrder: String = "대북 4대 경협 합의 추진 및 금강산 육로관광 협의",
    val diplomaticDossier: String? = null,
    val isBlackSwanTriggered: Boolean = false,
    val debtToGdpRatio: Double = 0.45,
    val forexBillions: Double = 96.0
)

/**
 * Applied in declaration order: [MEMORY] line by line, [CAST] down to one member, then the documented cascade;
 * a second [CAST] after [HARD_TRUNCATE] drops the last member before the prompt is declared over budget.
 */
enum class PruneStage { MEMORY, CAST, WORLD_RECORDS, DOSSIER, PLAYER_ORDER, DIPLOMACY, HARD_TRUNCATE }

/** Selects the stable prefix: the 2000-2010 campaign or the alternate-history extended reign (T121+). */
enum class PromptEra { CAMPAIGN, EXTENDED }

/** [tokens] is measured on the final parts; [overBudget] means the ceiling held even after every stage. */
data class BuiltPrompt(
    val parts: PromptParts,
    val tokens: Int,
    val pruned: List<PruneStage>,
    val overBudget: Boolean
)

/**
 * Stateless system prompt builder for the on-device SLM (docs/AI_PROMPT_ENGINEERING.md §2).
 * The base prompt is the cacheable stable prefix; persona + state snapshot form the dynamic suffix.
 * A deterministic pruning cascade keeps the input under [INPUT_TOKEN_CEILING].
 */
object SystemPromptBuilder {
    const val INPUT_TOKEN_CEILING: Int = 400
    const val WORLD_MAX_RECORDS: Int = 3
    const val WORLD_MAX_TOKENS: Int = 25
    const val CAST_MAX_MEMBERS: Int = 3
    const val CAST_MAX_TOKENS: Int = 30
    const val MEMORY_MAX_TOKENS: Int = 40

    /** Cacheable stable prefix (≤120 heuristic tokens); the JSON schema itself is enforced by the GBNF grammar. */
    const val BASE_SYSTEM_PROMPT: String = """Iron Millennium GM (2000-2010). Write in Korean.
수치 없이 방향과 의미만 서술.
Output minified turn_report JSON: 1 crisis, exactly 3 choices, max 2 actions.
Each choice: realistic stab/money/PP trade-off.
Tone: tense intelligence dossier; orders cause side effects.
No real living persons by name in narration."""

    /** [BASE_SYSTEM_PROMPT] for the post-campaign reign (T121+); the person rule also bans post-2010 events (≤120 tokens). */
    const val EXTENDED_SYSTEM_PROMPT: String = """Iron Millennium GM (2010+, alternate history). Write in Korean.
수치 없이 방향과 의미만 서술.
Output minified turn_report JSON: 1 crisis, exactly 3 choices, max 2 actions.
Each choice: realistic stab/money/PP trade-off.
Tone: tense intelligence dossier; orders cause side effects.
Never name real persons or reference real post-2010 events."""

    private const val BLACK_SWAN_DEBT_TO_GDP = 1.30
    private const val BLACK_SWAN_FOREX_BILLIONS = 10.0
    private const val BLACK_SWAN_STABILITY = 28

    fun basePrompt(era: PromptEra): String = when (era) {
        PromptEra.CAMPAIGN -> BASE_SYSTEM_PROMPT
        PromptEra.EXTENDED -> EXTENDED_SYSTEM_PROMPT
    }

    /** [cast]: pre-formatted members, most important first; [memory]: chronicle lines, most relevant first (N2 fills both). */
    fun build(
        state: PromptStateSnapshot,
        world: PromptWorld?,
        persona: AiPersona,
        counter: TokenCounter,
        era: PromptEra = PromptEra.CAMPAIGN,
        cast: List<String> = emptyList(),
        memory: List<String> = emptyList()
    ): BuiltPrompt {
        val base = basePrompt(era)
        var activeState = state
        var records = world?.records.orEmpty().take(WORLD_MAX_RECORDS)
        var worldDossier = world?.dossier
        var castMembers = cast.take(CAST_MAX_MEMBERS)
        var memoryLines = memory
        val pruned = mutableListOf<PruneStage>()

        fun assemble(): PromptParts = PromptParts(
            stablePrefix = base,
            dynamicSuffix = persona.promptModifier + "\n\n" +
                formatStateSnapshot(activeState, records, worldDossier, world?.gravityTag, counter) +
                listOf(formatCastBlock(castMembers, counter), formatMemoryBlock(memoryLines, counter))
                    .filter { it.isNotEmpty() }.joinToString("") { "\n$it" }
        )
        fun measure(parts: PromptParts) = counter.count(parts.stablePrefix) + counter.count(parts.dynamicSuffix)

        var parts = assemble()
        var tokens = measure(parts)
        fun over() = tokens > INPUT_TOKEN_CEILING
        fun reassemble() {
            parts = assemble()
            tokens = measure(parts)
        }

        if (over() && formatMemoryBlock(memoryLines, counter).isNotEmpty()) {
            pruned += PruneStage.MEMORY
            while (over() && memoryLines.isNotEmpty()) {
                memoryLines = memoryLines.dropLast(1)
                reassemble()
            }
        }

        if (over() && castMembers.size > 1) {
            pruned += PruneStage.CAST
            while (over() && castMembers.size > 1) {
                castMembers = castMembers.dropLast(1)
                reassemble()
            }
        }

        if (over() && records.isNotEmpty()) {
            pruned += PruneStage.WORLD_RECORDS
            while (over() && records.isNotEmpty()) {
                records = records.dropLast(1)
                reassemble()
            }
        }

        if (over() && (worldDossier != null || !activeState.diplomaticDossier.isNullOrBlank())) {
            pruned += PruneStage.DOSSIER
            worldDossier = null
            reassemble()
            var text = activeState.diplomaticDossier
            while (over() && text != null && text.length > 20) {
                text = text.take((text.length * 0.7).toInt()) + "..."
                activeState = activeState.copy(diplomaticDossier = text)
                reassemble()
            }
            if (over()) {
                activeState = activeState.copy(diplomaticDossier = null)
                reassemble()
            }
        }

        if (over() && activeState.lastPlayerOrder.length > 20) {
            pruned += PruneStage.PLAYER_ORDER
            var order = activeState.lastPlayerOrder
            while (over() && order.length > 15) {
                order = order.take((order.length * 0.7).toInt()) + "..."
                activeState = activeState.copy(lastPlayerOrder = order)
                reassemble()
            }
        }

        if (over() && activeState.diplomaticRelations.size > 3) {
            pruned += PruneStage.DIPLOMACY
            activeState = activeState.copy(diplomaticRelations = activeState.diplomaticRelations.entries.take(3).associate { it.key to it.value })
            reassemble()
        }

        if (over()) {
            pruned += PruneStage.HARD_TRUNCATE
            activeState = activeState.copy(
                lastPlayerOrder = activeState.lastPlayerOrder.let { if (it.length > 8) it.take(8) + "..." else it },
                diplomaticRelations = activeState.diplomaticRelations.entries.take(1).associate { it.key to it.value }
            )
            reassemble()
        }

        // Last resort before overBudget: the one CAST member the cascade kept.
        if (over() && castMembers.isNotEmpty()) {
            pruned += PruneStage.CAST
            castMembers = emptyList()
            reassemble()
        }

        return BuiltPrompt(parts, tokens, pruned, overBudget = over())
    }

    /** `[WORLD] r1 | r2 | r3`, capped at [WORLD_MAX_RECORDS] records and [WORLD_MAX_TOKENS] tokens; empty if none fit. */
    fun formatWorldBlock(records: List<String>, counter: TokenCounter): String =
        cappedBlock("[WORLD] ", records.take(WORLD_MAX_RECORDS), WORLD_MAX_TOKENS, counter)

    /** `[CAST] m1 | m2 | m3`, capped at [CAST_MAX_MEMBERS] members and [CAST_MAX_TOKENS] tokens; empty if none fit. */
    fun formatCastBlock(members: List<String>, counter: TokenCounter): String =
        cappedBlock("[CAST] ", members.take(CAST_MAX_MEMBERS), CAST_MAX_TOKENS, counter)

    /** `[MEMORY] l1 | l2 ...`, the leading lines that fit [MEMORY_MAX_TOKENS]; empty if none fit. */
    fun formatMemoryBlock(lines: List<String>, counter: TokenCounter): String =
        cappedBlock("[MEMORY] ", lines, MEMORY_MAX_TOKENS, counter)

    private fun cappedBlock(tag: String, items: List<String>, maxTokens: Int, counter: TokenCounter): String {
        var kept = items
        while (kept.isNotEmpty()) {
            val block = tag + kept.joinToString(" | ")
            if (counter.count(block) <= maxTokens) return block
            kept = kept.dropLast(1)
        }
        return ""
    }

    fun formatStateSnapshot(
        state: PromptStateSnapshot,
        worldRecords: List<String>,
        worldDossier: String?,
        gravityTag: String?,
        counter: TokenCounter
    ): String {
        val dipList = state.diplomaticRelations.entries.joinToString(" ") { (k, v) -> "$k${v.signed()}" }
        val month = String.format(Locale.ROOT, "%02d", state.month)
        val sb = StringBuilder()
        sb.appendLine("[STATE] ${state.year}-$month T${state.turnNumber} ${state.nationId} ${state.leaderName}")
        sb.appendLine("$${state.moneyBillions.compact()}B ${state.monthlyIncomeBillions.signedCompact()}B/m PP${state.politicalPower} Oil${state.oilStockpile} Steel${state.steelStockpile} Elec${state.elecStockpile}")
        sb.appendLine("GDP${state.gdpGrowthPercent.compact()} Inf${state.inflationPercent.compact()} Unemp${state.unemploymentPercent.compact()} Trade${state.tradeBalanceBillions.signedCompact()}B")
        sb.appendLine("Army${state.armyDivisions} Navy${state.navyFleets} Air${state.airWings} Spec${state.specialBrigades} Sup${state.supplyPercent}")
        sb.appendLine("Stab${state.stabilityPercent} Appr${state.approvalPercent} Opp${state.oppositionPercent} Focus:${state.policyFocus}")
        sb.appendLine("Dip $dipList")
        sb.append("Order:\"${state.lastPlayerOrder}\"")

        val worldBlock = formatWorldBlock(worldRecords, counter)
        if (worldBlock.isNotEmpty()) sb.append("\n").append(worldBlock)
        if (!gravityTag.isNullOrBlank()) sb.append("\n").append(gravityTag)
        if (isBlackSwan(state)) sb.append("\n[BLACK_SWAN]")

        val dossier = worldDossier ?: state.diplomaticDossier?.trim()?.takeIf { it.isNotEmpty() }?.let { "[DOSSIER] $it" }
        if (dossier != null) sb.append("\n").append(dossier)
        return sb.toString()
    }

    private fun isBlackSwan(state: PromptStateSnapshot): Boolean =
        state.isBlackSwanTriggered ||
            state.stabilityPercent < BLACK_SWAN_STABILITY ||
            (state.debtToGdpRatio > BLACK_SWAN_DEBT_TO_GDP && state.forexBillions < BLACK_SWAN_FOREX_BILLIONS)
}

internal fun Double.f1(): String = String.format(Locale.ROOT, "%.1f", this)

/** One decimal below 10 (where it carries information), integer otherwise. */
internal fun Double.compact(): String = if (abs(this) < 10.0) f1() else Math.round(this).toString()

internal fun Int.signed(): String = if (this >= 0) "+$this" else "$this"

internal fun Double.signedCompact(): String = (if (this < 0) "-" else "+") + abs(this).compact()
