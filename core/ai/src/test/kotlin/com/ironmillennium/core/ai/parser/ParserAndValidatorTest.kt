package com.ironmillennium.core.ai.parser

import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.ActiveCrisis
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CrisisChoice
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.StateModifiers
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.testing.Fixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ParserAndValidatorTest {

    private val fallback = JsonGuardFallbackParser.createTurnFallbackReport(3)

    private fun choice(id: String, mods: StateModifiers? = null) = CrisisChoice(id, "label $id", "impact", stateModifiers = mods)

    private fun crisis(id: String, category: String, vararg choiceIds: String) =
        ActiveCrisis(id, "title", "desc", category, choices = choiceIds.map { choice(it) })

    @Test
    @DisplayName("parse() classifies Strict / Recovered / Fallback and parseOrRecover keeps returning the report")
    fun testParseOutcomes() {
        val strict = JsonGuardFallbackParser.parse(Fixtures.VALID_REPORT_JSON, fallback)
        assertTrue(strict is ParseOutcome.Strict)

        val recovered = JsonGuardFallbackParser.parse(Fixtures.RECOVERABLE_WITH_CRISIS, fallback)
        assertTrue(recovered is ParseOutcome.Recovered)
        assertTrue(JsonGuardFallbackParser.FIELD_ACTIVE_CRISES in (recovered as ParseOutcome.Recovered).recovered)

        val partial = JsonGuardFallbackParser.parse(Fixtures.RECOVERABLE_WITHOUT_CRISIS, fallback) as ParseOutcome.Recovered
        assertEquals(setOf(JsonGuardFallbackParser.FIELD_WORLD_NEWS, JsonGuardFallbackParser.FIELD_PREVIOUS_TURN_EVALUATION), partial.recovered)

        val failed = JsonGuardFallbackParser.parse(Fixtures.GIBBERISH, fallback)
        assertTrue(failed is ParseOutcome.Fallback)
        assertEquals(fallback, failed.report)
        assertEquals(fallback, JsonGuardFallbackParser.parseOrRecover(Fixtures.GIBBERISH, fallback))
    }

    @Test
    @DisplayName("Turn fallback is deterministic and turn-specific")
    fun testTurnFallback() {
        val t13 = JsonGuardFallbackParser.createTurnFallbackReport(13)
        assertTrue(t13.worldNews.startsWith("[2001년 1월 정세]"))
        assertEquals("crisis_fallback_t13", t13.activeCrises.single().id)
        assertEquals(t13, JsonGuardFallbackParser.createTurnFallbackReport(13))
    }

    @Test
    @DisplayName("Validator keeps the first crisis with 3-4 unique choices, coerces category, clamps deltas")
    fun testValidator() {
        val report = TurnNarrativeReport(
            worldNews = "n", previousTurnEvaluation = "e",
            activeCrises = listOf(
                crisis("two_choices", "군사", "a", "b"),
                crisis("dupes", "군사", "a", "a", "b"),
                ActiveCrisis(
                    "good", "t", "d", "Military",
                    choices = listOf(
                        choice("x", StateModifiers(stabilityDelta = 99, moneyDelta = Double.NaN, politicalPowerDelta = -500)),
                        choice("y", StateModifiers(moneyDelta = 9e12)),
                        choice("z")
                    )
                ),
                crisis("later", "경제", "p", "q", "r")
            )
        )
        val validated = NarrativeReportValidator.validate(report, ModifierBounds(), fallback)
        val kept = validated.activeCrises.single()
        assertEquals("good", kept.id)
        assertEquals(NarrativeReportValidator.DEFAULT_CATEGORY, kept.category)
        val x = kept.choices[0].stateModifiers!!
        assertEquals(30, x.stabilityDelta)
        assertEquals(0.0, x.moneyDelta)
        assertEquals(-80, x.politicalPowerDelta)
        assertEquals(1.5e10, kept.choices[1].stateModifiers!!.moneyDelta)
        assertNull(kept.choices[2].stateModifiers)
    }

    @Test
    @DisplayName("Validator substitutes the fallback crisis when no crisis is valid")
    fun testValidatorFallbackCrisis() {
        val report = TurnNarrativeReport("n", "e", activeCrises = listOf(crisis("five", "외교", "a", "b", "c", "d", "e")))
        val validated = NarrativeReportValidator.validate(report, ModifierBounds(), fallback)
        assertEquals("crisis_fallback_t3", validated.activeCrises.single().id)
        assertEquals("n", validated.worldNews)
    }

    @Test
    @DisplayName("parseCommand: valid → Parsed with clamped modifiers; missing/unknown disposition → Unusable")
    fun testParseCommand() {
        val parsed = JsonGuardFallbackParser.parseCommand(
            """{"disposition":"ADAPTED_PROJECT","minister_title":"m","official_report":"r","immediate_modifiers":{"stability_delta":-45,"money_delta":1.0,"political_power_delta":3}}"""
        )
        val result = (parsed as CommandParseOutcome.Parsed).result
        assertEquals(CommandDisposition.ADAPTED_PROJECT, result.disposition)
        assertEquals(ImmediateModifiers(-30, 1.0, 3), result.immediateModifiers)

        val truncated = JsonGuardFallbackParser.parseCommand("""{"disposition":"COUNTER_EFFECT","minister_title":"재경부","stability_delta":-5""")
        assertEquals(CommandDisposition.COUNTER_EFFECT, (truncated as CommandParseOutcome.Parsed).result.disposition)

        for (raw in listOf("""{"minister_title":"x"}""", """{"disposition":"APPROVE_EVERYTHING"}""", "")) {
            assertTrue(JsonGuardFallbackParser.parseCommand(raw) is CommandParseOutcome.Unusable, "'$raw' must be Unusable")
        }
    }

    private fun command(disposition: String, project: String = "null", modifiers: String = """{"stability_delta":-3,"money_delta":-9.0,"political_power_delta":-60}""") =
        """{"disposition":"$disposition","minister_title":"m","official_report":"r","project_conversion":$project,"immediate_modifiers":$modifiers}"""

    @Test
    @DisplayName("parseCommand validates project_conversion: unusable numbers → Unusable, high values clamped to tier+1 / caps")
    fun testParseCommandProjectConversion() {
        for (bad in listOf(
            """{"project_name":"P","duration_months":1,"monthly_cost":-1e12,"required_tech_tier":9}""",
            """{"project_name":"P","duration_months":0,"monthly_cost":1000,"required_tech_tier":1}""",
            """{"project_name":"P","duration_months":12,"monthly_cost":0,"required_tech_tier":1}""",
            """{"project_name":" ","duration_months":12,"monthly_cost":1000,"required_tech_tier":1}"""
        )) {
            assertTrue(JsonGuardFallbackParser.parseCommand(command("ADAPTED_PROJECT", bad), currentTechTier = 2) is CommandParseOutcome.Unusable, bad)
        }

        val clamped = JsonGuardFallbackParser.parseCommand(
            command("ADAPTED_PROJECT", """{"project_name":"P","duration_months":900,"monthly_cost":9e15,"required_tech_tier":9}"""),
            currentTechTier = 2
        ) as CommandParseOutcome.Parsed
        val project = clamped.result.projectConversion!!
        assertEquals(JsonGuardFallbackParser.MAX_PROJECT_MONTHS, project.durationMonths)
        assertEquals(ModifierBounds().money, project.monthlyCost)
        assertEquals(3, project.requiredTechTier)

        val nullName = JsonGuardFallbackParser.parseCommand(
            command("APPROVED_DIRECT", """{"project_name":null,"duration_months":0,"monthly_cost":0,"required_tech_tier":1}""")
        ) as CommandParseOutcome.Parsed
        assertNull(nullName.result.projectConversion, "schema's null project_name means no project")
    }

    @Test
    @DisplayName("parseCommand forces the deterministic cost for REJECTED_IMPOSSIBLE (-5 PP) and POLICY_PROHIBITED (0)")
    fun testParseCommandFixedRejectionCost() {
        val project = """{"project_name":"P","duration_months":12,"monthly_cost":1000,"required_tech_tier":1}"""
        val rejected = (JsonGuardFallbackParser.parseCommand(command("REJECTED_IMPOSSIBLE", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(0, 0.0, -5), rejected.immediateModifiers)
        assertNull(rejected.projectConversion)

        val prohibited = (JsonGuardFallbackParser.parseCommand(command("POLICY_PROHIBITED", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(), prohibited.immediateModifiers)
        assertNull(prohibited.projectConversion)

        val counter = (JsonGuardFallbackParser.parseCommand(command("COUNTER_EFFECT", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(-3, -9.0, -60), counter.immediateModifiers, "other dispositions keep clamped model numbers")
        assertNull(counter.projectConversion)
    }

    @Test
    @DisplayName("parseCommand(strictOnly) refuses regex rescue of truncated output")
    fun testParseCommandStrictOnly() {
        val truncated = """{"disposition":"APPROVED_DIRECT","minister_title":"m","official_report":"r","immediate_modifiers":{"money_delta":-45"""
        assertTrue(JsonGuardFallbackParser.parseCommand(truncated) is CommandParseOutcome.Parsed)
        assertTrue(JsonGuardFallbackParser.parseCommand(truncated, strictOnly = true) is CommandParseOutcome.Unusable)
        assertTrue(JsonGuardFallbackParser.parseCommand(command("APPROVED_DIRECT"), strictOnly = true) is CommandParseOutcome.Parsed)
    }

    @Test
    @DisplayName("Validator bounds StateModifiers fields the engine does not apply yet")
    fun testValidatorClampsUnappliedStateModifiers() {
        val raw = StateModifiers(
            militaryReadinessDelta = 500,
            casualtyCount = -3,
            eventFlags = listOf("flag_ok", "flag ok; DROP", "flag_ok", "a", "b", "c", "d"),
            diplomacyRelationDelta = mapOf("USA" to 999, "usa" to 1, "PRK" to -999),
            resourceDeltas = mapOf("oil" to 10_000, "gold" to 5)
        )
        val report = TurnNarrativeReport("n", "e", activeCrises = listOf(
            ActiveCrisis("c", "t", "d", "군사", choices = listOf(choice("x", raw), choice("y"), choice("z")))
        ))
        val mods = NarrativeReportValidator.validate(report, ModifierBounds(), fallback).activeCrises.single().choices[0].stateModifiers!!
        assertEquals(20, mods.militaryReadinessDelta)
        assertEquals(0, mods.casualtyCount)
        assertEquals(listOf("flag_ok", "a", "b", "c"), mods.eventFlags)
        assertEquals(mapOf("USA" to 30, "PRK" to -30), mods.diplomacyRelationDelta)
        assertEquals(mapOf("oil" to 50), mods.resourceDeltas)
    }

    @Test
    @DisplayName("Heuristic token counter: digits/punctuation 1 each, Latin ceil(len/4) per word, Hangul 1 per syllable")
    fun testHeuristicTokenCounter() {
        val counter = TokenCounter.HEURISTIC
        assertEquals(9, counter.count("Money=$85.0B")) // Money 2, = $ 2, 8 5 . 0 4, B 1
        assertEquals(6, counter.count("한국 2000"))
        assertEquals(2, counter.count("hello"))
        assertEquals(0, counter.count("  \n "))
    }
}
