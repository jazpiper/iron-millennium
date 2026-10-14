package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.catalog.NarrationModel

/** Device thermal state (Android THERMAL_STATUS_*; EMERGENCY and SHUTDOWN map to CRITICAL), ONDEVICE_RUNTIME_SPEC §5.3. */
enum class ThermalLevel {
    NONE, LIGHT, MODERATE, SEVERE, CRITICAL;

    /** MODERATE or worse: the turn-report output cap drops to 300 tokens. */
    val degraded: Boolean get() = this >= MODERATE
}

data class GenerationRequest(val kind: NarrativeKind, val maxTokens: Int)

data class Admission(val admitted: List<NarrativeKind>, val rejected: List<NarrativeKind>)

/**
 * Output tokens one decision window (45-75 s) may spend on the SPECULATIVE lane, by effective model and thermal level.
 * Requests are admitted in [NarrativeKind] priority order (or a turn's own order) until one does not fit; it and every
 * later kind are rejected.
 */
object GenerationBudget {

    /** PROVISIONAL (≈70% of 45 s at the ONDEVICE_RUNTIME_SPEC §4.1 speed estimates) until device benchmarks replace it. */
    private val TOKENS_PER_TURN: Map<NarrationModel, Map<ThermalLevel, Int>> = mapOf(
        NarrationModel.NONE to ThermalLevel.entries.associateWith { 0 },
        NarrationModel.QWEN2_5_0_5B to tiers(normal = 1_000, moderate = 500),
        NarrationModel.GEMMA4_E2B to tiers(normal = 1_600, moderate = 800)
    )

    fun tokensPerTurn(model: NarrationModel, thermal: ThermalLevel): Int = TOKENS_PER_TURN.getValue(model).getValue(thermal)

    fun admit(
        model: NarrationModel,
        thermal: ThermalLevel,
        requests: List<GenerationRequest>,
        order: List<NarrativeKind> = NarrativeKind.entries
    ): Admission {
        var left = tokensPerTurn(model, thermal)
        val admitted = mutableListOf<NarrativeKind>()
        val rejected = mutableListOf<NarrativeKind>()
        for (request in requests.sortedBy { order.indexOf(it.kind) }) {
            if (rejected.isEmpty() && request.maxTokens <= left) {
                left -= request.maxTokens
                admitted += request.kind
            } else {
                rejected += request.kind
            }
        }
        return Admission(admitted, rejected)
    }

    /** SEVERE stops pre-generation and CRITICAL unloads the model (§5.3), so both admit nothing. */
    private fun tiers(normal: Int, moderate: Int): Map<ThermalLevel, Int> = mapOf(
        ThermalLevel.NONE to normal,
        ThermalLevel.LIGHT to normal,
        ThermalLevel.MODERATE to moderate,
        ThermalLevel.SEVERE to 0,
        ThermalLevel.CRITICAL to 0
    )
}
