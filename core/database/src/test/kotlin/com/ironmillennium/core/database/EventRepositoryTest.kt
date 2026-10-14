package com.ironmillennium.core.database

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.EventRecurrence
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.File

/** Canonical event dataset (data/events): loading, distribution, in-memory queries and the SQLite seed. */
class EventRepositoryTest {

    private val eventsDir = File("../../data/events")

    @Test
    @DisplayName("EventJsonLoader loads all 213 canonical events (180 campaign + 33 extended) with unique ids and 3-4 well-formed choices each")
    fun testCanonicalEventsAreUniqueAndWellFormed() {
        assertTrue(eventsDir.exists(), "Events directory must exist: ${eventsDir.absolutePath}")

        val loaded = EventJsonLoader.loadAllFromDirectory(eventsDir)
        val events = loaded.filterNot { it.isFollowup }
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, events.size, "Must load exactly 213 canonical events")

        assertEquals(loaded.size, loaded.map { it.id }.toSet().size, "All event IDs, follow-ups included, must be strictly unique")
        assertEquals(180, events.count { it.recurrence?.extendedOnly != true }, "The campaign keeps exactly 180 events")

        for (event in loaded) {
            assertFalse(event.id.isBlank())
            assertFalse(event.title.isBlank())
            assertFalse(event.description.isBlank())
            assertTrue(event.choices.size in 3..4, "Event ${event.id} must have 3 or 4 choices")
            for (choice in event.choices) {
                assertFalse(choice.choiceId.isBlank())
                assertFalse(choice.label.isBlank())
                assertFalse(choice.expectedImpact.isBlank())
            }
        }
    }

    @Test
    @DisplayName("Verify event distribution: 60 historical, 60 nation unique, 60 conditional generic, 33 extended-only")
    fun testEventDistribution() {
        val (procedural, events) = EventJsonLoader.loadAllFromDirectory(eventsDir).filterNot { it.isFollowup }.partition { it.recurrence?.extendedOnly == true }
        assertEquals(33, procedural.size, "Expected exactly 33 extended-only procedural templates")
        assertTrue(procedural.all { it.trigger.year == null && it.trigger.targetCountry == null && it.trigger.requiredFlags.isNotEmpty() })

        val historical = events.filter { it.trigger.year != null && it.trigger.month != null && it.trigger.targetCountry == null }
        val nationUnique = events.filter { it.trigger.targetCountry != null }
        val conditionalGeneric = events.filter { it.trigger.year == null && it.trigger.month == null && it.trigger.targetCountry == null }

        assertEquals(60, historical.size, "Expected exactly 60 global historical events")
        assertEquals(60, nationUnique.size, "Expected exactly 60 nation-unique events")
        assertEquals(60, conditionalGeneric.size, "Expected exactly 60 conditional generic events")

        // Check 10 playable nations have exactly 6 unique events each
        val expectedNations = listOf("USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR")
        for (nation in expectedNations) {
            val nationEvents = nationUnique.filter { it.trigger.targetCountry.equals(nation, ignoreCase = true) }
            assertEquals(6, nationEvents.size, "Nation $nation must have exactly 6 unique events")
        }
    }

    @Test
    @DisplayName("EventJsonLoader correctly parses is_black_swan flag for all 4 canonical crisis events")
    fun testCanonicalBlackSwanEventsLoaded() {
        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        val blackSwanIds = setOf(
            "event_2006_10_dprk_first_nuclear_test",
            "event_2008_08_russia_georgia_war",
            "event_2008_09_lehman_brothers_collapse",
            "event_2009_05_dprk_second_nuclear_test"
        )

        val foundBlackSwans = events.filter { it.isBlackSwan }
        assertEquals(4, foundBlackSwans.size, "Exactly 4 canonical historical events must be marked is_black_swan")
        for (bs in foundBlackSwans) {
            assertTrue(blackSwanIds.contains(bs.id), "Unexpected black swan event: ${bs.id}")
        }
    }

    @Test
    @DisplayName("EventRepository correctly queries by turn, nation, category, and trigger flags")
    fun testEventRepositoryQueries() {
        val repo = EventRepository()
        val count = repo.loadFromDirectory(eventsDir)
        assertEquals(count, repo.getEventCount())
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, repo.getAllEvents().count { !it.isFollowup })

        // 1. Query for Turn 1 (2000-01) for KOR
        val turn1Events = repo.getEventsForTurn(year = 2000, month = 1, nationId = "KOR")
        assertTrue(turn1Events.isNotEmpty())
        assertTrue(turn1Events.any { it.id == "event_2000_01_y2k_aftermath" })

        // 2. Query for KOR unique events
        val korEvents = repo.getNationUniqueEvents("KOR")
        assertEquals(6, korEvents.size)

        // 3. Query by category
        val militaryEvents = repo.getEventsByCategory("군사")
        assertTrue(militaryEvents.isNotEmpty())

        // 4. Query with active trigger flags for conditional generic events
        val activeFlags = setOf("state_border_tension_high")
        val matching = repo.getEventsMatchingTriggers(
            year = 2000,
            month = 1,
            nationId = "KOR",
            activeFlags = activeFlags
        )
        assertTrue(matching.any { it.id == "event_gen_mil_border_skirmish" })
        assertTrue(matching.any { it.id == "event_2000_01_y2k_aftermath" })

        // 5. Query by ID
        val y2k = repo.getEventById("event_2000_01_y2k_aftermath")
        assertNotNull(y2k)
        assertEquals("Y2K 밀레니엄 버그 사후 수습과 디지털 전환", y2k!!.title)
    }

    @Test
    @DisplayName("GameStateRepository seeds all 213 events into SQLite and executes DB queries")
    fun testSeedAndQueryHistoricalEventsInDb() {
        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, events.count { !it.isFollowup })

        GameStateRepository().use { repo ->
            repo.seedHistoricalEvents(events)

            assertEquals(events.size, repo.getEventCountInDb(), "All 213 events and the follow-ups must be persisted in SQLite table")

            val events200001 = repo.queryHistoricalEventsFromDb(year = 2000, month = 1)
            assertTrue(events200001.isNotEmpty())
            assertTrue(events200001.any { it.id == "event_2000_01_y2k_aftermath" })
        }
    }

    @Test
    @DisplayName("GameStateRepository preserves requiredFlags, isBlackSwan and recurrence across SQLite roundtrip")
    fun testDatabasePreservesRequiredFlagsAndBlackSwan() {
        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        GameStateRepository().use { repo ->
            repo.seedHistoricalEvents(events)

            // 60 campaign + 33 extended-only templates
            val genericEventsFromDb = repo.queryConditionalGenericEventsFromDb()
            assertEquals(93, genericEventsFromDb.size, "Must retrieve exactly 93 conditional generic events from DB")
            val recession = genericEventsFromDb.single { it.id == "event_proc_eco_recession" }
            assertEquals(events.single { it.id == recession.id }.recurrence, recession.recurrence)
            assertEquals(EventRecurrence(cooldownTurns = 24, extendedOnly = true), recession.recurrence)

            val borderSkirmish = genericEventsFromDb.find { it.id == "event_gen_mil_border_skirmish" }
            assertNotNull(borderSkirmish)
            assertTrue(
                borderSkirmish!!.trigger.requiredFlags.contains("state_border_tension_high"),
                "Required flags must be preserved across DB roundtrip"
            )

            val lehmanFromDb = repo.queryHistoricalEventsFromDb(year = 2008, month = 9)
                .find { it.id == "event_2008_09_lehman_brothers_collapse" }
            assertNotNull(lehmanFromDb)
            assertTrue(lehmanFromDb!!.isBlackSwan, "is_black_swan flag must be preserved across DB roundtrip")

            val korUniqueFromDb = repo.queryNationUniqueEventsFromDb("KOR")
            assertEquals(6, korUniqueFromDb.size, "Must retrieve exactly 6 KOR-unique events from DB")

            // N3: aftermath rules ride along in the choices, follow-ups keep their marker.
            val iraq = events.single { it.id == "event_2003_03_iraq_war_invasion" }
            val fromDb = repo.queryHistoricalEventsFromDb(year = 2003, month = 3).single { it.id == iraq.id }
            assertEquals(iraq.choices.map { it.aftermath }, fromDb.choices.map { it.aftermath })
            assertTrue(iraq.choices.any { it.aftermath.isNotEmpty() })
            assertTrue(repo.queryConditionalGenericEventsFromDb().none { it.isFollowup })
        }
    }
}
