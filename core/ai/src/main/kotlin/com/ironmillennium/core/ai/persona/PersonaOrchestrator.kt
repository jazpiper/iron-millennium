package com.ironmillennium.core.ai.persona

import com.ironmillennium.core.ai.model.AiPersona
import kotlin.math.abs

/**
 * Input state metrics for dynamic multi-criteria ministerial persona weighting.
 */
data class PersonaMetrics(
    val tensionIndex: Double = 30.0,
    val debtToGdpRatio: Double = 0.45,
    val sovereignDebtStress: Double? = null,
    val isAtWar: Boolean = false,
    val defcon: Int = 4,
    val stability: Double = 70.0,
    val publicOpinion: Double = 60.0,
    val hasDisaster: Boolean = false,
    val techFocusActive: Boolean = false,
    /** Ruling government's leaning, 0 dovish .. 1 hawkish (POLITICS_PLAN P3); 0.5 leaves the weights as before. */
    val governmentIdeology: Double = 0.5
)

/**
 * Breakdown of computed continuous dynamic weights across all 5 ministerial personas
 * plus the winning persona.
 */
data class PersonaWeights(
    val hawk: Double,
    val cynic: Double,
    val dove: Double,
    val bureaucrat: Double,
    val gambler: Double,
    val winningPersona: AiPersona
)

/**
 * Dynamic Ministerial Persona Orchestrator for Iron Millennium AI Game Master.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §3 and ONDEVICE_RUNTIME_SPEC.md §3.
 *
 * Evaluates continuous dynamic weights across:
 * - W_HAWK (National defense rearmament & vigilance)
 * - W_CYNIC (Bureaucratic audit, sarcasm, fiscal waste)
 * - W_DOVE (Diplomatic accords, appeasement, de-escalation)
 * - W_BUREAUCRAT / RADICAL (Ideological purge, state authority)
 * - W_GAMBLER (Machiavellian opportunism, high-risk gambits)
 *
 * Override order: disaster (SOLEMN_CHRONICLER) → tech focus (TECHNOCRATIC) → weights.
 * Supports canonical and alias seed names ([SEED:P3_DOVE], [SEED:P4_BUREAUCRAT], etc.).
 */
object PersonaOrchestrator {

    /** Hawk/Dove weight shift at a fully hawkish (+) or dovish (−) government. */
    const val LEANING_TONE = 15.0

    /**
     * Computes multi-factor dynamic weights and determines the winning persona.
     */
    fun calculateWeights(metrics: PersonaMetrics): PersonaWeights {
        if (metrics.hasDisaster) {
            return PersonaWeights(
                hawk = 0.0,
                cynic = 0.0,
                dove = 0.0,
                bureaucrat = 0.0,
                gambler = 0.0,
                winningPersona = AiPersona.SOLEMN_CHRONICLER
            )
        }

        val tension = metrics.tensionIndex.coerceIn(0.0, 100.0)
        val stability = metrics.stability.coerceIn(0.0, 100.0)
        val publicOpinion = metrics.publicOpinion.coerceIn(0.0, 100.0)
        val defcon = metrics.defcon.coerceIn(1, 5)

        val debtStress = if (metrics.sovereignDebtStress != null) {
            metrics.sovereignDebtStress.coerceIn(0.0, 100.0)
        } else {
            val ratio = if (metrics.debtToGdpRatio > 5.0) metrics.debtToGdpRatio / 100.0 else metrics.debtToGdpRatio
            ((ratio - 0.50) / 1.10 * 100.0).coerceIn(0.0, 100.0)
        }

        val warMultiplier = if (metrics.isAtWar) 1.0 else 0.0
        val defconInverted = (5 - defcon).coerceIn(0, 4)
        // A hawkish government tilts the cabinet tone toward the Hawk, a dovish one toward the Dove (±LEANING_TONE).
        val leaning = (metrics.governmentIdeology.coerceIn(0.0, 1.0) - 0.5) * 2.0 * LEANING_TONE

        // Continuous Dynamic Weighting Formulas (spec §3.1: DEFCON 3 or higher alert favours the Hawk):
        val hawkWeight = 10.0 + (defconInverted * 12.0) + (if (defcon <= 3) 30.0 else 0.0) +
                (tension * 0.50) + (warMultiplier * 50.0) + leaning

        val cynicWeight = 25.0 + (debtStress * 0.50) +
                ((50.0 - abs(stability - 50.0)).coerceAtLeast(0.0) * 0.40) -
                (warMultiplier * 30.0)

        val doveWeight = 20.0 +
                ((100.0 - tension) * 0.35) +
                (stability * 0.15) -
                (warMultiplier * 50.0) - leaning

        val bureaucratWeight = 15.0 +
                (if (stability < 35.0) 40.0 else 0.0) +
                (if (publicOpinion > 70.0) 35.0 else 0.0) +
                ((100.0 - stability) * 0.25)

        val gamblerWeight = 10.0 +
                (if (debtStress > 80.0) 45.0 else 0.0) +
                (if (stability < 28.0) 40.0 else 0.0) +
                ((tension * debtStress / 100.0) * 0.35)

        // Ordered candidates establish deterministic tie-breaking precedence:
        // HAWK (survival) > GAMBLER (acute crisis) > BUREAUCRAT (order) > DOVE (diplomacy) > CYNIC (default)
        val candidates = listOf(
            AiPersona.HARDLINE_MILITARISTIC to hawkWeight,
            AiPersona.ERRATIC_GAMBLER to gamblerWeight,
            AiPersona.REVOLUTIONARY to bureaucratWeight,
            AiPersona.CAUTIOUS_DIPLOMATIC to doveWeight,
            AiPersona.SATIRICAL_CYNIC to cynicWeight
        )

        val winner = if (metrics.techFocusActive) {
            AiPersona.TECHNOCRATIC
        } else {
            candidates.maxByOrNull { it.second }?.first ?: AiPersona.SATIRICAL_CYNIC
        }

        return PersonaWeights(
            hawk = hawkWeight,
            cynic = cynicWeight,
            dove = doveWeight,
            bureaucrat = bureaucratWeight,
            gambler = gamblerWeight,
            winningPersona = winner
        )
    }

    /**
     * Selects winning ministerial persona given state metrics.
     */
    fun selectPersona(metrics: PersonaMetrics): AiPersona {
        return calculateWeights(metrics).winningPersona
    }

    /**
     * Resolves seed tag or alias string into AiPersona.
     * Supports both canonical tags ([SEED:P3_DIPLOMAT], [SEED:P4_RADICAL])
     * and alias tags ([SEED:P3_DOVE], [SEED:P4_BUREAUCRAT]).
     */
    fun fromSeedTag(tag: String?): AiPersona {
        if (tag.isNullOrBlank()) return AiPersona.SATIRICAL_CYNIC
        val clean = tag.trim().removeSurrounding("[", "]").trim().uppercase()
        val withoutPrefix = clean.removePrefix("SEED:").trim()

        return when (withoutPrefix) {
            "P1_CYNIC", "CYNIC", "SATIRICAL_CYNIC" -> AiPersona.SATIRICAL_CYNIC
            "P2_HAWK", "HAWK", "HARDLINE_MILITARISTIC", "MILITARIST" -> AiPersona.HARDLINE_MILITARISTIC
            "P3_DOVE", "DOVE", "P3_DIPLOMAT", "DIPLOMAT", "CAUTIOUS_DIPLOMATIC" -> AiPersona.CAUTIOUS_DIPLOMATIC
            "P4_BUREAUCRAT", "BUREAUCRAT", "P4_RADICAL", "RADICAL", "REVOLUTIONARY" -> AiPersona.REVOLUTIONARY
            "P5_GAMBLER", "GAMBLER", "ERRATIC_GAMBLER" -> AiPersona.ERRATIC_GAMBLER
            "P5_TECHNOCRAT", "TECHNOCRAT", "TECHNOCRATIC" -> AiPersona.TECHNOCRATIC
            "NEUTRAL_RECORD", "SOLEMN_CHRONICLER", "CHRONICLER" -> AiPersona.SOLEMN_CHRONICLER
            else -> AiPersona.fromSeedTag(tag)
        }
    }

    /**
     * Returns canonical or alias seed tag for an AiPersona.
     */
    fun getCanonicalSeedTag(persona: AiPersona): String {
        return persona.seedTag
    }

    fun getAliasSeedTag(persona: AiPersona): String {
        return when (persona) {
            AiPersona.CAUTIOUS_DIPLOMATIC -> "[SEED:P3_DOVE]"
            AiPersona.REVOLUTIONARY -> "[SEED:P4_BUREAUCRAT]"
            else -> persona.seedTag
        }
    }
}
