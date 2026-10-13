package com.ironmillennium.core.ai.engine

/** Output budgets per request kind (docs/ONDEVICE_RUNTIME_SPEC.md). */
object SamplingProfiles {
    const val TURN_REPORT_MAX_TOKENS: Int = 400
    const val TURN_REPORT_DEGRADED_MAX_TOKENS: Int = 300
    const val COMMAND_MAX_TOKENS: Int = 160

    /** [degraded] = device thermal state MODERATE or worse. */
    fun turnReport(degraded: Boolean = false): SamplingParams =
        SamplingParams(maxTokens = if (degraded) TURN_REPORT_DEGRADED_MAX_TOKENS else TURN_REPORT_MAX_TOKENS)

    val COMMAND: SamplingParams = SamplingParams(maxTokens = COMMAND_MAX_TOKENS)
}
