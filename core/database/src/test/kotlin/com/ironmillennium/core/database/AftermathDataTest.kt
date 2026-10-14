package com.ironmillennium.core.database

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** NARRATIVE_PLAN N3 content (data/events/events_aftermath_*.json): references, draw exclusion, ranges, names and scale. */
class AftermathDataTest {

    private val events = EventJsonLoader.loadAllFromDirectory(File("../../data/events"))
    private val byId = events.associateBy { it.id }
    private val followups = events.filter { it.isFollowup }
    private val campaignSources = events.filter { !it.isFollowup && it.recurrence?.extendedOnly != true && it.choices.any { c -> c.aftermath.isNotEmpty() } }
    private val procedural = events.filter { it.recurrence?.extendedOnly == true }

    private fun rules(event: HistoricalEvent): List<AftermathRule> = event.choices.flatMap { it.aftermath }

    private fun EventChoice.num(key: String): Double = (stateModifiers[key] as? Number)?.toDouble() ?: Double.NaN

    @Test
    fun `forty campaign events carry sixty follow-ups and every procedural template a category rule`() {
        assertEquals(40, campaignSources.size)
        val campaignTargets = campaignSources.flatMap(::rules).map { it.followupId }
        assertEquals(60, campaignTargets.size)
        assertEquals(60, campaignTargets.toSet().size, "each campaign follow-up has one source")
        for (event in procedural) {
            assertTrue(event.choices.all { it.aftermath.isNotEmpty() }, "${event.id} has no category rule")
        }
        val referenced = events.flatMap(::rules).map { it.followupId }.toSet()
        assertEquals(followups.map { it.id }.toSet(), referenced, "every follow-up is reachable and every reference exists")
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, events.count { !it.isFollowup })
    }

    @Test
    fun `delays, probabilities and conditions are in range`() {
        for (event in events) for (choice in event.choices) for (rule in choice.aftermath) {
            val where = "${event.id}/${choice.choiceId}"
            assertTrue(byId[rule.followupId]?.isFollowup == true, "$where -> ${rule.followupId}")
            assertTrue(rule.delayMin in 1..24 && rule.delayMax in rule.delayMin..24, "$where delay ${rule.delayMin}..${rule.delayMax}")
            assertTrue(rule.probability > 0.0 && rule.probability <= 1.0, "$where probability ${rule.probability}")
            rule.condition?.nation?.let { assertTrue(NationId.fromString(it) != null, "$where nation $it") }
            rule.condition?.takeIf { it.type.needsNation }?.let { assertTrue(it.value in -100.0..100.0, "$where relation ${it.value}") }
        }
    }

    @Test
    fun `follow-ups never enter the random draw`() {
        val repo = EventRepository().apply { loadEvents(events) }
        val allFlags = events.flatMap { it.trigger.requiredFlags }.toSet() + "phase_extended"
        for (event in followups) {
            assertTrue(event.trigger.year == null && event.trigger.month == null && event.trigger.targetCountry == null, event.id)
            assertTrue(event.trigger.requiredFlags.isEmpty() && event.recurrence == null, event.id)
        }
        for (year in 2000..2030) for (month in 1..12) for (nation in listOf("KOR", "USA")) {
            assertTrue(repo.getEventsMatchingTriggers(year, month, nation, allFlags).none { it.isFollowup }, "$year-$month")
        }
        assertTrue(repo.getConditionalGenericEvents().none { it.isFollowup })
    }

    @Test
    fun `follow-ups and the decisions they cite name no real person`() {
        val denied = LeaderProfileCatalog.PROFILES.flatMap { CastDynamics.nameForms(it.name) }.flatMap { it.split("/") }
            .map(::squash).filter { it.isNotEmpty() }.toSet()
        val cited = events.flatMap { ev -> ev.choices.filter { it.aftermath.isNotEmpty() }.flatMap { listOf(ev.title, it.label) } }
        val written = followups.flatMap { ev -> listOf(ev.title, ev.description) + ev.choices.flatMap { listOf(it.label, it.expectedImpact) } }
        for (text in cited + written) {
            val hit = denied.firstOrNull { squash(text).contains(it) }
            assertTrue(hit == null, "'$text' names $hit")
        }
    }

    @Test
    fun `follow-up choices follow the rebalanced event scale`() {
        for (event in followups) {
            assertTrue(event.choices.size in 3..4, event.id)
            assertTrue(event.choices.map { it.choiceId }.toSet().size == event.choices.size, event.id)
            for (choice in event.choices) {
                val where = "${event.id}/${choice.choiceId}"
                val stability = choice.num("stability_delta")
                val opposition = choice.num("opposition_delta")
                assertTrue(stability in -2.0..1.0, "$where stability $stability")
                assertTrue(opposition == 0.0 || opposition in 5.0..15.0, "$where opposition $opposition")
                assertTrue((stability <= -2.0) == (opposition > 0.0), "$where: only the hard choice costs opposition")
            }
            assertEquals(0.0, event.choices.sumOf { it.num("opinion_delta") }, "${event.id} opinion is zero-sum")
        }
        val mean = followups.flatMap { it.choices }.map { it.num("stability_delta") }.average()
        assertTrue(mean in -1.3..-0.6, "follow-up mean stability_delta $mean")
    }

    @Test
    fun `an aftermath rule pointing at an unknown follow-up or choice fails the load`() {
        val base = events.filter { !it.isFollowup }.map { ev -> ev.copy(choices = ev.choices.map { it.copy(aftermath = emptyList()) }) }
        assertEquals(base, EventJsonLoader.withAftermath(base, emptyList()))
        val badFollowup = JSONObject("""{"choices":[{"event_id":"event_2000_01_y2k_aftermath","choice_id":"y2k_fiscal_audit","aftermath":[{"followup_id":"nope","delay_months":3,"probability":1}]}]}""")
        assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.withAftermath(base, listOf(badFollowup)) }
        val badChoice = JSONObject("""{"choices":[{"event_id":"event_2000_01_y2k_aftermath","choice_id":"nope","aftermath":[]}]}""")
        assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.withAftermath(base, listOf(badChoice)) }
        val badDelay = JSONObject("""{"followups":[],"choices":[{"event_id":"event_2000_01_y2k_aftermath","choice_id":"y2k_fiscal_audit","aftermath":[{"followup_id":"x","delay_months":[5,2],"probability":1}]}]}""")
        assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.withAftermath(base, listOf(badDelay)) }
    }

    @Test
    fun `an unknown condition nation or procedural category fails the load naming the culprit`() {
        val base = events.filter { !it.isFollowup }.map { ev -> ev.copy(choices = ev.choices.map { it.copy(aftermath = emptyList()) }) }
        val followup = """{"id":"f1","title":"t","description":"d","category":"경제","trigger":{"year":null,"month":null,"target_country":null},"followup":true,"choices":[{"choice_id":"c","label":"l","expected_impact":"e","state_modifiers":{}}]}"""
        val badNation = JSONObject("""{"followups":[$followup],"choices":[{"event_id":"event_2000_01_y2k_aftermath","choice_id":"y2k_fiscal_audit","aftermath":[{"followup_id":"f1","delay_months":3,"probability":1,"condition":{"type":"relation_below","value":10,"nation":"XXX"}}]}]}""")
        val nationError = assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.withAftermath(base, listOf(badNation)) }
        assertTrue(nationError.message.orEmpty().let { "event_2000_01_y2k_aftermath/y2k_fiscal_audit" in it && "XXX" in it }, nationError.message)
        val badCategory = JSONObject("""{"followups":[$followup],"procedural":[{"category":"경재","aftermath":[{"followup_id":"f1","delay_months":3,"probability":1}]}]}""")
        val categoryError = assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.withAftermath(base, listOf(badCategory)) }
        assertTrue("경재" in categoryError.message.orEmpty(), categoryError.message)
    }

    private fun squash(text: String): String = text.filterNot(Char::isWhitespace).lowercase()
}
