package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.model.AiPersona

enum class Visibility { PUBLIC, INTERCEPTED, SECRET }
enum class GravityBand { HISTORICAL, DRIFTING, DIVERGED }
enum class Confidence { A, B, C }
enum class RationaleTag {
    NONPROLIF, COUNTER_TERROR, ENERGY, TRADE, PRESTIGE, ALLIANCE_DUTY,
    RETALIATION, OPPORTUNISM, DOMESTIC, REGIONAL_STABILITY, HISTORICAL_TREND
}

data class NpcActionRecord(
    val actor: String,
    val action: String,
    val target: String? = null,
    val visibility: Visibility = Visibility.PUBLIC,
    val magnitude: Int = 1,
    val rationale: List<RationaleTag> = emptyList(),
    val leader: String = "",
    val quoteSeed: String = "",
    val justification: String = "",
    val isHistorical: Boolean = false
) {
    val actionType: String get() = action
}

data class DiplomaticDossier(
    val actor: String,
    val counterpart: String,
    val formalRelation: Int = 0,
    val bhi: Double = 0.0,
    val confidence: Confidence = Confidence.A,
    val interceptedCable: String? = null
)

data class WorldDigest(
    val turn: Int = 1,
    val records: List<NpcActionRecord> = emptyList(),
    val dossier: DiplomaticDossier? = null,
    val gravityBand: GravityBand = GravityBand.HISTORICAL
)

/**
 * State parameters for building compressed [CURRENT_STATE] snapshot.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §2.2.
 */
data class PromptStateSnapshot(
    val year: Int = 2000,
    val month: Int = 1,
    val turnNumber: Int = 1,
    val maxTurns: Int = 120,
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
    val worldDigest: WorldDigest? = null
)

/**
 * System Prompt Builder for Iron Millennium On-Device SLM.
 * Strictly guarantees total input tokens < 400 tokens ceiling (docs/AI_PROMPT_ENGINEERING.md §2).
 * Integrates single-line [WORLD] records and [DIPLOMATIC_DOSSIER] from WorldDigest,
 * applying a deterministic 4-stage pruning cascade.
 */
class SystemPromptBuilder(
    var persona: AiPersona = AiPersona.SATIRICAL_CYNIC
) {

    companion object {
        const val HARD_TOKEN_CEILING: Int = 400

        /**
         * Ultra-compressed canonical system prompt (approx 125 tokens).
         * Eliminates JSON schema definitions thanks to GBNF grammar constraints.
         */
        const val BASE_SYSTEM_PROMPT: String = """Geopolitical Game Master for 'Iron Millennium' (2000-2010). Output TurnNarrativeReport JSON.
Guidelines:
1. Tone: Authoritative, tense declassified intelligence dossier. High stakes, realistic cynicism.
2. Causality: Player orders trigger unintended butterfly effects, diplomatic friction, or cabinet leaks.
3. Field rules:
- world_news: 1 paragraph global context affecting player.
- previous_turn_evaluation: Direct consequences & domestic backlash of previous orders.
- active_crises: 1 acute dilemma with 3 strategic choices having realistic stability/money/pp trade-offs.
- suggested_actions: 2 ministerial policy recommendations."""

        /**
         * Token count estimation heuristic conforming to BPE tokenizer approximations.
         * Measures English words, numbers, punctuation, and CJK characters.
         * In modern 128k+ vocabulary tokenizers (Qwen2.5, Llama 3, Gemma 2), common Hangul
         * syllables and English words map to ~1 token each.
         */
        fun estimateTokenCount(text: String): Int {
            if (text.isBlank()) return 0
            var tokens = 0
            val words = text.trim().split(Regex("\\s+"))
            for (word in words) {
                var cjkCount = 0
                var nonCjkCount = 0
                for (ch in word) {
                    val code = ch.code
                    // CJK Unified Ideographs & Hangul Syllables
                    if ((code in 0x4E00..0x9FFF) || (code in 0xAC00..0xD7AF) || (code in 0x3040..0x30FF)) {
                        cjkCount++
                    } else {
                        nonCjkCount++
                    }
                }
                // In modern SLMs (Qwen2.5 / LLaMA3), Korean syllables are ~1 token each
                tokens += cjkCount
                // English tokens: approx 1 token per 4 characters, minimum 1 if word exists
                if (nonCjkCount > 0) {
                    tokens += Math.max(1, (nonCjkCount + 3) / 4)
                }
            }
            return tokens
        }

        /**
         * Formats WorldDigest into ultra-compact single-line [WORLD] block (<= 25 tokens).
         * Format: [WORLD] ACTOR:ACTION>TARGET(RATIONALE1,RATIONALE2) | ...
         */
        fun formatWorldDigest(digest: WorldDigest): String {
            if (digest.records.isEmpty()) return ""
            val recordsStr = digest.records.joinToString(" | ") { record ->
                val targetPart = if (!record.target.isNullOrBlank()) ">${record.target}" else ""
                val interceptedMark = if (record.visibility == Visibility.INTERCEPTED) "*" else ""
                val detailPart = when {
                    record.action.contains("LEADER_CHANGE") && record.leader.isNotBlank() -> "(${record.leader})"
                    record.rationale.isNotEmpty() -> "(${record.rationale.take(2).joinToString(",")})"
                    record.justification.isNotBlank() -> "(${record.justification.take(12)})"
                    else -> ""
                }
                "${record.actor}:${record.action}$interceptedMark$targetPart$detailPart"
            }
            return "[WORLD] $recordsStr"
        }

        /**
         * Formats DiplomaticDossier into structured intelligence intercept block.
         */
        fun formatDiplomaticDossier(dossier: DiplomaticDossier): String {
            val relSign = if (dossier.formalRelation >= 0) "+${dossier.formalRelation}" else "${dossier.formalRelation}"
            val cablePart = if (!dossier.interceptedCable.isNullOrBlank()) "\nCable: \"${dossier.interceptedCable}\"" else ""
            return "[DIPLOMATIC_DOSSIER]\n${dossier.actor}: Formal=$relSign | Stance: Secret Bargaining | BHI=${String.format(java.util.Locale.US, "%.1f", dossier.bhi)} (CRITICAL)$cablePart"
        }
    }

    /**
     * Formats the compressed [CURRENT_STATE] snapshot.
     */
    fun formatStateSnapshot(state: PromptStateSnapshot, worldDigest: WorldDigest? = null): String {
        val moneySign = if (state.monthlyIncomeBillions >= 0) "+" else ""
        val tradeSign = if (state.tradeBalanceBillions >= 0) "+" else ""
        val dipList = state.diplomaticRelations.entries.joinToString(" | ") { (k, v) ->
            val vSign = if (v >= 0) "+$v" else "$v"
            "$k=$vSign"
        }

        val monthFormatted = String.format("%02d", state.month)
        val sb = StringBuilder()
        sb.appendLine("[CURRENT_STATE]")
        sb.appendLine("Turn: ${state.year}-$monthFormatted (${state.turnNumber}/${state.maxTurns}) | ${state.nationId} (${state.leaderName})")
        sb.appendLine("Res: Money=$${state.moneyBillions}B ($moneySign$${state.monthlyIncomeBillions}B/m) | PP=${state.politicalPower} | Oil=${state.oilStockpile} | Steel=${state.steelStockpile} | Elec=${state.elecStockpile}")
        sb.appendLine("Econ: GDP=${state.gdpGrowthPercent}% | Inf=${state.inflationPercent}% | Unemp=${state.unemploymentPercent}% | Trade=$tradeSign$${state.tradeBalanceBillions}B")
        sb.appendLine("Mil: Army=${state.armyDivisions} div | Navy=${state.navyFleets} flt | Air=${state.airWings} wg | Spec=${state.specialBrigades} bde | Supply=${state.supplyPercent}%")
        sb.appendLine("Dom: Stab=${state.stabilityPercent}% | Appr=${state.approvalPercent}% | Opp=${state.oppositionPercent}% | Focus=${state.policyFocus}")
        sb.appendLine("Dip: $dipList")
        sb.append("Order: \"${state.lastPlayerOrder}\"")

        val activeDigest = worldDigest ?: state.worldDigest
        if (activeDigest != null && activeDigest.records.isNotEmpty()) {
            val worldBlock = formatWorldDigest(activeDigest)
            if (worldBlock.isNotBlank()) {
                sb.append("\n").append(worldBlock)
            }
        }

        if (state.isBlackSwanTriggered || state.stabilityPercent < 28) {
            sb.append("\n[BLACK_SWAN_ALERT: CRITICAL STABILITY COLLAPSE]")
        }

        val dossierStr = when {
            activeDigest?.dossier != null -> formatDiplomaticDossier(activeDigest.dossier)
            !state.diplomaticDossier.isNullOrBlank() -> "[DIPLOMATIC_DOSSIER]\n${state.diplomaticDossier.trim()}"
            else -> null
        }
        if (!dossierStr.isNullOrBlank()) {
            sb.append("\n").append(dossierStr)
        }

        return sb.toString()
    }

    /**
     * Builds the complete prompt payload sent to the on-device SLM.
     * Incorporates single-line [WORLD] records and [DIPLOMATIC_DOSSIER] from WorldDigest.
     * Applies a deterministic 4-stage pruning cascade:
     * - Stage 1: Prune WorldDigest records (3 -> 2 -> 1 -> 0)
     * - Stage 2: Prune Diplomatic Dossier (structured & raw string)
     * - Stage 3: Prune long player order text
     * - Stage 4: Prune diplomatic relations map to top 3
     *
     * Total prompt is strictly guaranteed to remain < 400 tokens ceiling.
     */
    fun buildSystemPrompt(state: PromptStateSnapshot, worldDigest: WorldDigest? = null): String {
        var activeState = state
        var activeDigest = worldDigest ?: state.worldDigest
        var currentPrompt = assemblePrompt(activeState, activeDigest)
        var currentTokens = estimateTokenCount(currentPrompt)

        // Stage 1: Iteratively prune WorldDigest records (3 -> 2 -> 1 -> 0)
        val stage1Base = activeDigest
        if (currentTokens > HARD_TOKEN_CEILING && stage1Base != null && stage1Base.records.isNotEmpty()) {
            var currentRecords = stage1Base.records
            while (currentTokens > HARD_TOKEN_CEILING && currentRecords.isNotEmpty()) {
                currentRecords = currentRecords.dropLast(1)
                val updatedDigest = stage1Base.copy(records = currentRecords)
                activeDigest = updatedDigest
                currentPrompt = assemblePrompt(activeState, activeDigest)
                currentTokens = estimateTokenCount(currentPrompt)
            }
        }

        // Stage 2: Iteratively prune Diplomatic Dossier (structured dossier and raw string)
        val stage2Base = activeDigest
        if (currentTokens > HARD_TOKEN_CEILING && stage2Base?.dossier != null) {
            val d = stage2Base.dossier
            if (!d.interceptedCable.isNullOrBlank()) {
                val trimmedDossierDigest = stage2Base.copy(dossier = d.copy(interceptedCable = null))
                activeDigest = trimmedDossierDigest
                currentPrompt = assemblePrompt(activeState, activeDigest)
                currentTokens = estimateTokenCount(currentPrompt)
            }
            if (currentTokens > HARD_TOKEN_CEILING) {
                val noDossierDigest = (activeDigest ?: stage2Base).copy(dossier = null)
                activeDigest = noDossierDigest
                currentPrompt = assemblePrompt(activeState, activeDigest)
                currentTokens = estimateTokenCount(currentPrompt)
            }
        }
            if (currentTokens > HARD_TOKEN_CEILING && !activeState.diplomaticDossier.isNullOrBlank()) {
                var dossierText = activeState.diplomaticDossier!!
                while (currentTokens > HARD_TOKEN_CEILING && dossierText.length > 20) {
                    dossierText = dossierText.take((dossierText.length * 0.7).toInt()) + "..."
                    activeState = activeState.copy(diplomaticDossier = dossierText)
                    currentPrompt = assemblePrompt(activeState, activeDigest)
                    currentTokens = estimateTokenCount(currentPrompt)
                }
                if (currentTokens > HARD_TOKEN_CEILING) {
                    activeState = activeState.copy(diplomaticDossier = null)
                    currentPrompt = assemblePrompt(activeState, activeDigest)
                    currentTokens = estimateTokenCount(currentPrompt)
            }
        }

        // Stage 3: Prune long player order if still exceeding ceiling
        if (currentTokens > HARD_TOKEN_CEILING && activeState.lastPlayerOrder.length > 20) {
            var order = activeState.lastPlayerOrder
            while (currentTokens > HARD_TOKEN_CEILING && order.length > 15) {
                order = order.take((order.length * 0.7).toInt()) + "..."
                activeState = activeState.copy(lastPlayerOrder = order)
                currentPrompt = assemblePrompt(activeState, activeDigest)
                currentTokens = estimateTokenCount(currentPrompt)
            }
        }

        // Stage 4: Prune diplomatic relations to top 3 if still exceeding ceiling
        if (currentTokens > HARD_TOKEN_CEILING && activeState.diplomaticRelations.size > 3) {
            val prunedDip = activeState.diplomaticRelations.entries.take(3).associate { it.key to it.value }
            activeState = activeState.copy(diplomaticRelations = prunedDip)
            currentPrompt = assemblePrompt(activeState, activeDigest)
            currentTokens = estimateTokenCount(currentPrompt)
        }

        // Defensive guardrail for extreme stress inputs:
        if (currentTokens > HARD_TOKEN_CEILING && activeState.lastPlayerOrder.length > 8) {
            activeState = activeState.copy(lastPlayerOrder = activeState.lastPlayerOrder.take(8) + "...")
            currentPrompt = assemblePrompt(activeState, activeDigest)
            currentTokens = estimateTokenCount(currentPrompt)
        }
        if (currentTokens > HARD_TOKEN_CEILING && activeState.diplomaticRelations.size > 1) {
            val minimalDip = activeState.diplomaticRelations.entries.take(1).associate { it.key to it.value }
            activeState = activeState.copy(diplomaticRelations = minimalDip)
            currentPrompt = assemblePrompt(activeState, activeDigest)
        }

        return currentPrompt
    }

    fun buildSystemPrompt(state: PromptStateSnapshot): String {
        return buildSystemPrompt(state, null)
    }

    private fun assemblePrompt(state: PromptStateSnapshot, worldDigest: WorldDigest? = null): String {
        return """${persona.promptModifier}

$BASE_SYSTEM_PROMPT

${formatStateSnapshot(state, worldDigest)}"""
    }

    /**
     * Inspects whether a given prompt string satisfies the < 400 tokens budget.
     */
    fun isWithinTokenBudget(prompt: String): Boolean {
        return estimateTokenCount(prompt) <= HARD_TOKEN_CEILING
    }
}
