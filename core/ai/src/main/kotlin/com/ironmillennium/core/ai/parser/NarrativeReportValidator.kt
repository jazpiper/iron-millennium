package com.ironmillennium.core.ai.parser

import com.ironmillennium.core.ai.model.ActiveCrisis
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.StateModifiers
import com.ironmillennium.core.ai.model.TurnNarrativeReport

/** Absolute per-choice delta limits applied to model-generated modifiers. */
data class ModifierBounds(
    val stability: Int = 30,
    val politicalPower: Int = 80,
    val money: Double = 1.5e10,
    val militaryReadiness: Int = 20,
    val casualties: Int = 100_000,
    val diplomacyRelation: Int = 30,
    val resource: Int = 50,
    val eventFlags: Int = 4
)

/** Enforces the report schema invariants the model output cannot be trusted to keep. */
object NarrativeReportValidator {

    val CATEGORIES: Set<String> = setOf("군사", "외교", "경제", "정치", "첩보", "사회")
    const val DEFAULT_CATEGORY: String = "정치"

    /**
     * Keeps the first crisis with 3-4 uniquely identified choices (else the [fallback] crisis),
     * coerces its category and clamps every choice's deltas to [bounds].
     */
    fun validate(
        report: TurnNarrativeReport,
        bounds: ModifierBounds = ModifierBounds(),
        fallback: TurnNarrativeReport
    ): TurnNarrativeReport {
        val crisis = firstValidCrisis(report) ?: fallback.activeCrises.firstOrNull()
        return report.copy(activeCrises = listOfNotNull(crisis?.let { normalize(it, bounds) }))
    }

    /** First of [denied] named anywhere in the report's text, ignoring case and whitespace; null if none. */
    fun deniedName(report: TurnNarrativeReport, denied: Set<String>): String? =
        if (denied.isEmpty()) null else deniedName(texts(report), denied)

    /** Every free-text field of [report]. */
    fun texts(report: TurnNarrativeReport): List<String> =
        listOfNotNull(report.worldNews, report.previousTurnEvaluation, report.betrayalAlert) +
            report.activeCrises.flatMap { c ->
                listOf(c.title, c.description) + c.choices.flatMap { listOfNotNull(it.label, it.expectedImpact, it.ministerQuip) }
            } +
            report.suggestedActions.map { it.actionText }

    fun deniedName(texts: List<String>, denied: Set<String>): String? {
        if (denied.isEmpty()) return null
        val haystack = texts.joinToString("\u0000") { squash(it) }
        return denied.firstOrNull { name -> squash(name).let { it.isNotEmpty() && haystack.contains(it) } }
    }

    private fun squash(text: String): String = text.filterNot(Char::isWhitespace).lowercase()

    fun firstValidCrisis(report: TurnNarrativeReport): ActiveCrisis? =
        report.activeCrises.firstOrNull { crisis ->
            crisis.choices.size in 3..4 && crisis.choices.map { it.choiceId }.toSet().size == crisis.choices.size
        }

    fun clamp(modifiers: ImmediateModifiers, bounds: ModifierBounds = ModifierBounds()): ImmediateModifiers =
        ImmediateModifiers(
            stabilityDelta = modifiers.stabilityDelta.coerceIn(-bounds.stability, bounds.stability),
            moneyDelta = clampMoney(modifiers.moneyDelta, bounds),
            politicalPowerDelta = modifiers.politicalPowerDelta.coerceIn(-bounds.politicalPower, bounds.politicalPower)
        )

    private fun normalize(crisis: ActiveCrisis, bounds: ModifierBounds): ActiveCrisis = crisis.copy(
        category = crisis.category.trim().takeIf { it in CATEGORIES } ?: DEFAULT_CATEGORY,
        choices = crisis.choices.map { choice ->
            choice.copy(stateModifiers = choice.stateModifiers?.let { clamp(it, bounds) })
        }
    )

    /** Fields the engine does not apply yet are bounded too, so wiring them later cannot import raw model numbers. */
    internal fun clamp(modifiers: StateModifiers, bounds: ModifierBounds): StateModifiers = StateModifiers(
        stabilityDelta = modifiers.stabilityDelta.coerceIn(-bounds.stability, bounds.stability),
        moneyDelta = clampMoney(modifiers.moneyDelta, bounds),
        politicalPowerDelta = modifiers.politicalPowerDelta.coerceIn(-bounds.politicalPower, bounds.politicalPower),
        militaryReadinessDelta = modifiers.militaryReadinessDelta?.coerceIn(-bounds.militaryReadiness, bounds.militaryReadiness),
        casualtyCount = modifiers.casualtyCount?.coerceIn(0, bounds.casualties),
        eventFlags = modifiers.eventFlags?.filter { EVENT_FLAG.matches(it) }?.distinct()?.take(bounds.eventFlags),
        diplomacyRelationDelta = modifiers.diplomacyRelationDelta
            ?.filterKeys { NATION_CODE.matches(it) }
            ?.mapValues { (_, v) -> v.coerceIn(-bounds.diplomacyRelation, bounds.diplomacyRelation) },
        resourceDeltas = modifiers.resourceDeltas
            ?.filterKeys { it in RESOURCE_KEYS }
            ?.mapValues { (_, v) -> v.coerceIn(-bounds.resource, bounds.resource) }
    )

    private val EVENT_FLAG = Regex("[A-Za-z0-9_]{1,48}")
    private val NATION_CODE = Regex("[A-Z]{3}")
    /** docs/DATA_SCHEMA.md `resource_deltas` properties. */
    private val RESOURCE_KEYS = setOf("manpower", "steel", "oil", "rare_earth", "electronics")

    private fun clampMoney(value: Double, bounds: ModifierBounds): Double =
        if (value.isNaN()) 0.0 else value.coerceIn(-bounds.money, bounds.money)
}
