package com.ironmillennium.core.database

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.EventChoice
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

/** Invariants of the crisis choice rebalancing (scripts/rebalance_events.py, BALANCE_PLAN B2) on data/events. */
class EventChoiceBalanceTest {

    private val eventsDir = File("../../data/events")
    private val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
    private val choices = events.flatMap { it.choices }

    private fun EventChoice.num(key: String): Double = (stateModifiers[key] as? Number)?.toDouble() ?: Double.NaN

    // Same weights as the script's stability_equivalent: stability x1, opinion x2.5, opposition x-1.
    private fun EventChoice.equivalent(): Double = num("stability_delta") + 2.5 * num("opinion_delta") - num("opposition_delta")

    @Test
    fun `data carries the rebalance revision marker`() {
        val index = JSONObject(File(eventsDir, "index.json").readText())
        assertEquals("b2-v1", index.optString("balance_revision"), "run scripts/rebalance_events.py after scripts/events/build_all.py")
        val files = index.getJSONArray("balance_files").toList()
        assertEquals(EventJsonLoader.CANONICAL_EVENT_FILES, files, "every event file must carry the revision; rerun scripts/rebalance_events.py")
    }

    @Test
    fun `procedural templates are extended-only, GDP-scaled and follow the same choice rules`() {
        val procedural = events.filter { it.recurrence?.extendedOnly == true }
        assertEquals(33, procedural.size)
        for (event in procedural) {
            assertTrue(event.id.startsWith("event_proc_"), event.id)
            assertTrue(event.recurrence!!.cooldownTurns >= 12, "${event.id} cooldown ${event.recurrence!!.cooldownTurns}")
            for (choice in event.choices) {
                val share = choice.num("money_gdp_share")
                assertTrue(share in -0.01..0.01, "${event.id}/${choice.choiceId} money_gdp_share $share")
                assertTrue("money_delta" !in choice.stateModifiers, "${event.id}/${choice.choiceId} must scale money by GDP only")
            }
        }
        val proceduralChoices = procedural.flatMap { it.choices }
        val stability = proceduralChoices.map { it.num("stability_delta") }.average()
        val opinion = proceduralChoices.map { it.num("opinion_delta") }.average()
        assertTrue(stability in -1.3..-0.6, "procedural mean stability_delta $stability")
        assertTrue(abs(opinion) <= 0.2, "procedural mean opinion_delta $opinion")
        assertTrue(proceduralChoices.any { it.num("opposition_delta") >= 5.0 }, "hard choices must cost opposition")
    }

    @Test
    fun `every choice has finite stability, opinion and opposition deltas`() {
        for (event in events) for (choice in event.choices) {
            for (key in listOf("stability_delta", "opinion_delta", "opposition_delta")) {
                assertTrue(choice.num(key).isFinite(), "${event.id}/${choice.choiceId} lacks a numeric $key")
            }
            val opposition = choice.num("opposition_delta")
            assertTrue(opposition == 0.0 || opposition in 5.0..15.0, "${event.id}/${choice.choiceId} opposition $opposition outside 0 or 5..15")
        }
    }

    @Test
    fun `average choice costs about one stability point and leaves opinion neutral`() {
        val stability = choices.map { it.num("stability_delta") }.average()
        val opinion = choices.map { it.num("opinion_delta") }.average()
        assertTrue(stability in -1.3..-0.6, "mean stability_delta $stability")
        assertTrue(abs(opinion) <= 0.1, "mean opinion_delta $opinion")
    }

    @Test
    fun `first choice is not systematically the best one`() {
        val first = events.map { it.choices.first() }
        val rest = events.flatMap { it.choices.drop(1) }
        val stabilityBias = first.map { it.num("stability_delta") }.average() - rest.map { it.num("stability_delta") }.average()
        assertTrue(abs(stabilityBias) <= 0.3, "first-choice stability bias $stabilityBias")

        val all = choices.map { it.equivalent() }
        val mean = all.average()
        val sd = sqrt(all.sumOf { (it - mean) * (it - mean) } / all.size)
        val equivalentBias = (first.map { it.equivalent() }.average() - rest.map { it.equivalent() }.average()) / sd
        assertTrue(abs(equivalentBias) <= 0.25, "first-choice combined-effect bias $equivalentBias sd")

        val bestFirst = events.count { ev ->
            val values = ev.choices.map { it.equivalent() }
            values.first() == values.max() && values.count { it == values.max() } == 1
        }.toDouble() / events.size
        assertTrue(bestFirst <= 0.40, "first choice is the unique best in ${bestFirst * 100}% of events")
    }
}
