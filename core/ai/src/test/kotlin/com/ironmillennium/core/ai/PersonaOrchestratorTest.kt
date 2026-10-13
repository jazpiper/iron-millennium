package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class PersonaOrchestratorTest {

    @Test
    @DisplayName("Hawk persona dominates during wartime (isAtWar = true) and low DEFCON")
    fun testHawkDominanceUnderWarAndLowDefcon() {
        val warMetrics = PersonaMetrics(
            tensionIndex = 85.0,
            debtToGdpRatio = 0.60,
            isAtWar = true,
            defcon = 1,
            stability = 55.0,
            publicOpinion = 50.0,
            hasDisaster = false
        )

        val weights = PersonaOrchestrator.calculateWeights(warMetrics)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, weights.winningPersona)
        assertTrue(weights.hawk > weights.cynic, "Hawk (${weights.hawk}) must exceed Cynic (${weights.cynic})")
        assertTrue(weights.hawk > weights.dove, "Hawk must exceed Dove")
        assertTrue(weights.hawk > weights.bureaucrat, "Hawk must exceed Bureaucrat")
        assertTrue(weights.hawk > weights.gambler, "Hawk must exceed Gambler")
    }

    @Test
    @DisplayName("Cynic persona dominates during peacetime high sovereign debt stress")
    fun testCynicDominancePeacetimeHighDebt() {
        val debtMetrics = PersonaMetrics(
            tensionIndex = 50.0,
            debtToGdpRatio = 1.40, // High sovereign debt
            isAtWar = false,
            defcon = 4,
            stability = 50.0,
            publicOpinion = 50.0,
            hasDisaster = false
        )

        val weights = PersonaOrchestrator.calculateWeights(debtMetrics)
        assertEquals(AiPersona.SATIRICAL_CYNIC, weights.winningPersona)
        assertTrue(weights.cynic > weights.hawk)
    }

    @Test
    @DisplayName("Dove persona dominates at DEFCON 5 peacetime with low tension and high stability")
    fun testDoveDominanceDefcon5Peacetime() {
        val doveMetrics = PersonaMetrics(
            tensionIndex = 15.0, // Low tension
            debtToGdpRatio = 0.45,
            isAtWar = false,
            defcon = 5,
            stability = 80.0,
            publicOpinion = 60.0,
            hasDisaster = false
        )

        val weights = PersonaOrchestrator.calculateWeights(doveMetrics)
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, weights.winningPersona)
        assertTrue(weights.dove > weights.hawk)
        assertTrue(weights.dove > weights.cynic)
    }

    @Test
    @DisplayName("Spec §3.1: DEFCON 3 alert adds +30 to Hawk (not Dove), so the same calm state turns Hawk")
    fun testDefcon3FavoursHawk() {
        val calm = PersonaMetrics(tensionIndex = 15.0, defcon = 4, stability = 80.0, publicOpinion = 60.0)
        val alert = calm.copy(defcon = 3)

        val calmWeights = PersonaOrchestrator.calculateWeights(calm)
        val alertWeights = PersonaOrchestrator.calculateWeights(alert)
        assertEquals(12.0 + 30.0, alertWeights.hawk - calmWeights.hawk, 1e-9)
        assertEquals(calmWeights.dove, alertWeights.dove, 1e-9)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, alertWeights.winningPersona)
    }

    @Test
    @DisplayName("Override order is disaster → tech focus → weights")
    fun testOverrideOrder() {
        val war = PersonaMetrics(tensionIndex = 90.0, isAtWar = true, defcon = 1)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, PersonaOrchestrator.selectPersona(war))
        assertEquals(AiPersona.TECHNOCRATIC, PersonaOrchestrator.selectPersona(war.copy(techFocusActive = true)))
        assertEquals(
            AiPersona.SOLEMN_CHRONICLER,
            PersonaOrchestrator.selectPersona(war.copy(techFocusActive = true, hasDisaster = true))
        )
    }

    @Test
    @DisplayName("Bureaucrat (Revolutionary) dominates under low domestic stability and high approval")
    fun testBureaucratDominanceLowStability() {
        val purgeMetrics = PersonaMetrics(
            tensionIndex = 40.0,
            debtToGdpRatio = 0.50,
            isAtWar = false,
            defcon = 4,
            stability = 30.0, // < 35 triggers purge weight
            publicOpinion = 75.0, // > 70 triggers populist momentum
            hasDisaster = false
        )

        val weights = PersonaOrchestrator.calculateWeights(purgeMetrics)
        assertEquals(AiPersona.REVOLUTIONARY, weights.winningPersona)
        assertTrue(weights.bureaucrat > weights.cynic)
        assertTrue(weights.bureaucrat > weights.dove)
    }

    @Test
    @DisplayName("Gambler dominates when sovereign debt stress > 80% and domestic stability collapses (< 28%)")
    fun testGamblerDominanceExtremeDebtAndCrisis() {
        val gamblerMetrics = PersonaMetrics(
            tensionIndex = 80.0,
            debtToGdpRatio = 1.55, // Debt stress > 80%
            isAtWar = false,
            defcon = 4,
            stability = 25.0, // < 28% triggers desperate gamble
            publicOpinion = 30.0,
            hasDisaster = false
        )

        val weights = PersonaOrchestrator.calculateWeights(gamblerMetrics)
        assertEquals(AiPersona.ERRATIC_GAMBLER, weights.winningPersona)
        assertTrue(weights.gambler > weights.cynic)
    }

    @Test
    @DisplayName("Solemn Chronicler tragedy override supersedes all weights during disaster")
    fun testSolemnChroniclerTragedyOverride() {
        val disasterMetrics = PersonaMetrics(
            tensionIndex = 100.0,
            debtToGdpRatio = 1.80,
            isAtWar = true,
            defcon = 1,
            stability = 10.0,
            publicOpinion = 10.0,
            hasDisaster = true // Major disaster strike
        )

        val weights = PersonaOrchestrator.calculateWeights(disasterMetrics)
        assertEquals(AiPersona.SOLEMN_CHRONICLER, weights.winningPersona)
        assertEquals(AiPersona.SOLEMN_CHRONICLER, PersonaOrchestrator.selectPersona(disasterMetrics))
    }

    @Test
    @DisplayName("PersonaOrchestrator seamlessly resolves canonical and alias seed names")
    fun testCanonicalAndAliasSeedNames() {
        // Canonical tags
        assertEquals(AiPersona.SATIRICAL_CYNIC, PersonaOrchestrator.fromSeedTag("[SEED:P1_CYNIC]"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, PersonaOrchestrator.fromSeedTag("[SEED:P2_HAWK]"))
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, PersonaOrchestrator.fromSeedTag("[SEED:P3_DIPLOMAT]"))
        assertEquals(AiPersona.REVOLUTIONARY, PersonaOrchestrator.fromSeedTag("[SEED:P4_RADICAL]"))
        assertEquals(AiPersona.ERRATIC_GAMBLER, PersonaOrchestrator.fromSeedTag("[SEED:P5_GAMBLER]"))
        assertEquals(AiPersona.TECHNOCRATIC, PersonaOrchestrator.fromSeedTag("[SEED:P5_TECHNOCRAT]"))
        assertEquals(AiPersona.SOLEMN_CHRONICLER, PersonaOrchestrator.fromSeedTag("[SEED:NEUTRAL_RECORD]"))

        // Alias tags (P3_DOVE, P4_BUREAUCRAT)
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, PersonaOrchestrator.fromSeedTag("[SEED:P3_DOVE]"))
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, PersonaOrchestrator.fromSeedTag("P3_DOVE"))
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, PersonaOrchestrator.fromSeedTag("DOVE"))
        assertEquals(AiPersona.REVOLUTIONARY, PersonaOrchestrator.fromSeedTag("[SEED:P4_BUREAUCRAT]"))
        assertEquals(AiPersona.REVOLUTIONARY, PersonaOrchestrator.fromSeedTag("P4_BUREAUCRAT"))
        assertEquals(AiPersona.REVOLUTIONARY, PersonaOrchestrator.fromSeedTag("BUREAUCRAT"))

        // Alias seed tag getters
        assertEquals("[SEED:P3_DOVE]", PersonaOrchestrator.getAliasSeedTag(AiPersona.CAUTIOUS_DIPLOMATIC))
        assertEquals("[SEED:P4_BUREAUCRAT]", PersonaOrchestrator.getAliasSeedTag(AiPersona.REVOLUTIONARY))
    }
}
