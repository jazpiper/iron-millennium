package com.ironmillennium.core.database

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.File

class DatabaseModuleTest {

    private val eventsDir = File("../../data/events")
    private lateinit var gameStateRepo: GameStateRepository

    @BeforeEach
    fun setUp() {
        gameStateRepo = GameStateRepository("jdbc:sqlite::memory:")
    }

    @AfterEach
    fun tearDown() {
        gameStateRepo.close()
    }

    // --------------------------------------------------------------------------
    // 1. Master Event Dataset Loading & Uniqueness Verification (180 campaign events + 33 extended templates)
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("EventJsonLoader successfully loads all 213 canonical events from data/events")
    fun testLoadAll180Events() {
        assertTrue(eventsDir.exists(), "Events directory must exist: ${eventsDir.absolutePath}")

        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, events.size, "Must load exactly 213 canonical events")

        val uniqueIds = events.map { it.id }.toSet()
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, uniqueIds.size, "All 213 event IDs must be strictly unique")
        assertEquals(180, events.count { it.recurrence?.extendedOnly != true }, "The campaign keeps exactly 180 events")

        // Validate each event structure
        for (event in events) {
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
        val (procedural, events) = EventJsonLoader.loadAllFromDirectory(eventsDir).partition { it.recurrence?.extendedOnly == true }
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

    // --------------------------------------------------------------------------
    // 2. EventRepository Query Tests
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("EventRepository correctly queries by turn, nation, category, and trigger flags")
    fun testEventRepositoryQueries() {
        val repo = EventRepository()
        val count = repo.loadFromDirectory(eventsDir)
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, count)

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

    // --------------------------------------------------------------------------
    // 3. GameStateRepository Persistence & Turn History Tests
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("GameStateRepository saves and loads full game state correctly")
    fun testSaveAndLoadGameState() {
        val saveMeta = SaveGameRecord(
            slotId = 1,
            saveName = "대한민국 2000 시작",
            currentYear = 2000,
            currentMonth = 1,
            currentTurn = 1,
            playerNationId = "KOR",
            playerNationName = "대한민국",
            playerLeader = "김대중",
            ideology = "민주주의",
            difficulty = "NORMAL",
            engineMode = "SLM_FAST",
            eventFlags = listOf("flag_imf_workout_in_progress")
        )

        val nations = listOf(
            NationStateRecord(
                slotId = 1,
                nationId = "KOR",
                nationName = "대한민국",
                leaderName = "김대중",
                ideology = "민주주의",
                defconLevel = 4,
                tensionIndex = 28.5,
                militaryReadiness = 85,
                isPlayer = true
            )
        )

        val cabinet = listOf(
            CabinetMinisterRecord(
                slotId = 1,
                nationId = "KOR",
                ministerId = "min_def_kor",
                name = "조성태",
                role = "국방부 장관",
                loyalty = 85,
                personaSeed = "[SEED:P2_HAWK]"
            )
        )

        val tech = listOf(
            TechProgressRecord(
                slotId = 1,
                nationId = "KOR",
                techTier = 1,
                researchSlotsUnlocked = 1,
                unlockedTechsJson = "[\"tech_mat_t1_composite_armor\"]"
            )
        )

        gameStateRepo.saveGame(saveMeta, nations, cabinet, tech)

        val loaded = gameStateRepo.loadSaveGame(1)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.saveGame.slotId)
        assertEquals("대한민국 2000 시작", loaded.saveGame.saveName)
        assertEquals(2000, loaded.saveGame.currentYear)
        assertEquals("KOR", loaded.saveGame.playerNationId)
        assertTrue(loaded.saveGame.eventFlags.contains("flag_imf_workout_in_progress"))

        assertEquals(1, loaded.nations.size)
        assertEquals("KOR", loaded.nations[0].nationId)
        assertTrue(loaded.nations[0].isPlayer)

        assertEquals(1, loaded.cabinet.size)
        assertEquals("조성태", loaded.cabinet[0].name)

        assertEquals(1, loaded.techProgress.size)
        assertEquals(1, loaded.techProgress[0].techTier)
    }

    @Test
    @DisplayName("GameStateRepository records turn history and advances turn atomically")
    fun testAdvanceTurnAndHistory() {
        val saveMeta = SaveGameRecord(
            slotId = 0, // Autosave slot
            saveName = "자동저장",
            currentYear = 2000,
            currentMonth = 1,
            currentTurn = 1,
            playerNationId = "KOR",
            playerNationName = "대한민국",
            playerLeader = "김대중",
            ideology = "민주주의"
        )
        val nations = listOf(
            NationStateRecord(slotId = 0, nationId = "KOR", nationName = "대한민국", leaderName = "김대중", ideology = "민주주의", isPlayer = true)
        )
        gameStateRepo.saveGame(saveMeta, nations)

        // Turn 1 History
        val turn1History = TurnHistoryRecord(
            slotId = 0,
            turnNumber = 1,
            year = 2000,
            month = 1,
            worldNews = "밀레니엄의 서막이 올랐습니다.",
            previousTurnEval = "새 정부 첫 내각이 출범했습니다.",
            activeCrisisId = "event_2000_01_y2k_aftermath",
            selectedChoiceId = "y2k_invest_digital_infra",
            selectedChoiceLabel = "국가 초고속 정보통신망 구축 가속화"
        )

        val historyId = gameStateRepo.commitTurn(
            save = saveMeta.copy(currentMonth = 2, currentTurn = 2),
            nations = listOf(
                NationStateRecord(slotId = 0, nationId = "KOR", nationName = "대한민국", leaderName = "김대중", ideology = "민주주의", defconLevel = 4, militaryReadiness = 86, isPlayer = true)
            ),
            cabinet = emptyList(),
            tech = emptyList(),
            history = turn1History
        )
        assertTrue(historyId > 0)

        val updated = gameStateRepo.loadSaveGame(0)
        assertNotNull(updated)
        assertEquals(2000, updated!!.saveGame.currentYear)
        assertEquals(2, updated.saveGame.currentMonth)
        assertEquals(2, updated.saveGame.currentTurn)
        assertEquals(86, updated.nations.single().militaryReadiness, "Nation update must actually be applied")

        val histories = gameStateRepo.getTurnHistories(0)
        assertEquals(1, histories.size)
        assertEquals("y2k_invest_digital_infra", histories[0].selectedChoiceId)
        assertEquals(histories, gameStateRepo.loadSaveGame(0, includeHistories = true)!!.histories)
        assertTrue(updated.histories.isEmpty(), "Histories are opt-in on load")
    }

    @Test
    @DisplayName("GameStateRepository seeds all 213 events into SQLite and executes DB queries")
    fun testSeedAndQueryHistoricalEventsInDb() {
        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, events.size)

        gameStateRepo.seedHistoricalEvents(events)

        val countInDb = gameStateRepo.getEventCountInDb()
        assertEquals(EventJsonLoader.CANONICAL_EVENT_COUNT, countInDb, "All 213 events must be persisted in SQLite table")

        // Query events from SQLite table
        val events200001 = gameStateRepo.queryHistoricalEventsFromDb(year = 2000, month = 1)
        assertTrue(events200001.isNotEmpty())
        assertTrue(events200001.any { it.id == "event_2000_01_y2k_aftermath" })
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
    @DisplayName("GameStateRepository preserves requiredFlags, isBlackSwan and recurrence across SQLite roundtrip")
    fun testDatabasePreservesRequiredFlagsAndBlackSwan() {
        val events = EventJsonLoader.loadAllFromDirectory(eventsDir)
        gameStateRepo.seedHistoricalEvents(events)

        // Query conditional generic events from DB (60 campaign + 33 extended-only templates)
        val genericEventsFromDb = gameStateRepo.queryConditionalGenericEventsFromDb()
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

        // Check black swan preservation in DB
        val lehmanFromDb = gameStateRepo.queryHistoricalEventsFromDb(year = 2008, month = 9)
            .find { it.id == "event_2008_09_lehman_brothers_collapse" }
        assertNotNull(lehmanFromDb)
        assertTrue(lehmanFromDb!!.isBlackSwan, "is_black_swan flag must be preserved across DB roundtrip")

        // Query nation-unique events from DB
        val korUniqueFromDb = gameStateRepo.queryNationUniqueEventsFromDb("KOR")
        assertEquals(6, korUniqueFromDb.size, "Must retrieve exactly 6 KOR-unique events from DB")
    }

    @Test
    @DisplayName("GameStateRepository commitTurn persists the event flags carried by the save record")
    fun testCommitTurnPersistsEventFlagsInSaveGame() {
        val saveMeta = SaveGameRecord(
            slotId = 2,
            saveName = "플래그 전이 테스트",
            currentYear = 2000,
            currentMonth = 1,
            currentTurn = 1,
            playerNationId = "KOR",
            playerNationName = "대한민국",
            playerLeader = "김대중",
            ideology = "민주주의",
            eventFlags = listOf("initial_flag")
        )
        gameStateRepo.saveGame(saveMeta)

        val turnHistory = TurnHistoryRecord(
            slotId = 2,
            turnNumber = 1,
            year = 2000,
            month = 1,
            worldNews = "뉴스",
            previousTurnEval = "평가",
            eventFlags = listOf("new_turn1_flag")
        )

        gameStateRepo.commitTurn(
            save = saveMeta.copy(currentMonth = 2, currentTurn = 2, eventFlags = listOf("initial_flag", "new_turn1_flag")),
            nations = emptyList(),
            cabinet = emptyList(),
            tech = emptyList(),
            history = turnHistory
        )

        val loaded = gameStateRepo.loadSaveGame(2)
        assertNotNull(loaded)
        assertTrue(loaded!!.saveGame.eventFlags.contains("initial_flag"))
        assertTrue(loaded.saveGame.eventFlags.contains("new_turn1_flag"))
    }
}
