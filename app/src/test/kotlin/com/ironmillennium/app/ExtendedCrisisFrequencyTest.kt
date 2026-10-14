package com.ironmillennium.app

import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.EventRecurrence
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.ui.audio.NoOpAudioEngineService
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.session.GameSessionController
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** A4 acceptance (EXTENDED_RULE_PLAN §5): crises keep coming in the extended reign through recurrence and procedural templates. */
class ExtendedCrisisFrequencyTest {

    private data class Crisis(val turn: Int, val eventId: String)

    /** Plays [turns] headless turns like [TurnDriver.playthrough] and records the crisis shown on each turn. */
    private fun play(nation: String, seed: Long, turns: Int): Pair<List<Crisis>, Int> {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(
            IronMillenniumEngine(), EventRepository(), repo, AiGameMaster(UnavailableLlmEngine()), NoOpAudioEngineService()
        )
        try {
            controller.startSession(nation, null, null, seed)
            val driver = TurnDriver(controller)
            val crises = mutableListOf<Crisis>()
            var lastTurn = 0
            var minStability = 100.0
            for (t in 1..turns) {
                if (controller.sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) controller.continueCampaign()
                if (controller.sessionState.value.isGameOver) break
                controller.signBriefing()
                controller.crisisState.value?.takeIf { !it.isResolved }?.let { crises += Crisis(t, it.eventId) }
                driver.autoResolveCrisis()
                val snapshot = controller.advanceTurn()
                if (t > 120) minStability = minOf(minStability, snapshot.stability)
                lastTurn = t
            }
            println("A4 $nation seed $seed: lowest stability T121+ ${"%.1f".format(minStability)}, final ${"%.1f".format(controller.engine.state.stability)}, opposition ${"%.1f".format(controller.engine.state.opposition)}")
            return crises to lastTurn
        } finally {
            controller.close()
            repo.close()
        }
    }

    @Test
    fun extendedReignKeepsCrisisFreeTurnsAtMostHalfAndRespectsCooldownsForKOR() = assertCrisisCadence("KOR")

    @Tag("balance")
    @ParameterizedTest
    @ValueSource(strings = ["USA", "BRA"])
    fun extendedReignKeepsCrisisFreeTurnsAtMostHalfAndRespectsCooldownsForUSAAndBRA(nation: String) = assertCrisisCadence(nation)

    private fun assertCrisisCadence(nation: String) {
        val events = EventRepository().apply { loadFromDirectory(java.io.File("../data/events")) }
        val (crises, lastTurn) = play(nation, 42L, 240)
        val window = 121..minOf(240, lastTurn)
        val extended = crises.filter { it.turn in window }
        val crisisFree = 1.0 - extended.size.toDouble() / window.count()
        val procedural = extended.count { it.eventId.startsWith("event_proc_") }
        println("A4 $nation seed 42: T${window.first}-${window.last} crisis-free ${"%.1f".format(crisisFree * 100)}%, procedural $procedural/${extended.size}")
        assertTrue(crisisFree <= 0.5, "$nation crisis-free share $crisisFree in $window")

        assertTrue(crises.none { it.turn <= 120 && events.getEventById(it.eventId)?.recurrence?.extendedOnly == true })
        for ((id, shown) in crises.groupBy { it.eventId }) {
            val cooldown = events.getEventById(id)?.recurrence?.cooldownTurns ?: EventRecurrence.DEFAULT_COOLDOWN_TURNS
            shown.zipWithNext().forEach { (a, b) -> assertTrue(b.turn - a.turn >= cooldown, "$nation $id at T${a.turn} and T${b.turn}") }
        }
    }
}
