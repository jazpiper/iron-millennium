package com.ironmillennium.core.ui

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.policy.DefaultPolicy
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.CrisisDirector
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.SessionHarness
import com.ironmillennium.core.ui.session.singleCrisisRepo
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class GameSessionControllerTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private lateinit var controller: GameSessionController

    @BeforeEach
    fun setUp() {
        val events = singleCrisisRepo(
            "event_turn_1_y2k",
            EventChoice(
                choiceId = "choice_invest",
                label = "초고속 정보통신망 투자",
                expectedImpact = "안정도 상승, 국고 소모",
                stateModifiers = mapOf(
                    "stability_delta" to 5,
                    "money_delta" to -1000000000.0,
                    "political_power_delta" to 10,
                    "add_flag" to "FLAG_Y2K_INVESTED"
                )
            ),
            EventChoice(
                choiceId = "choice_audit",
                label = "불요불급 예산 환수",
                expectedImpact = "재정 확보, 안정도 소폭 하락",
                stateModifiers = mapOf(
                    "stability_delta" to -2,
                    "money_delta" to 500000000.0
                )
            )
        )
        controller = sessions.controller(events = events)
        controller.startSession("KOR", "대한민국", "김대중")
    }

    @Test
    fun eachPlayableNationStartsFromItsTableValuesAndStepsCleanly() {
        controller.startSession("KOR")
        val korState = controller.sessionState.value
        assertEquals("KOR", korState.playerNationId)
        assertEquals("대한민국", korState.playerNationName)
        // The ruling leader comes from WorldState.leaders (POLITICS_PLAN P2), in the catalog's "한글 (Latin)" form.
        assertEquals("김대중 (Kim Dae-jung)", korState.playerLeaderName)
        assertEquals(570_000_000_000.0, controller.engine.state.gdp)
        assertEquals(105_450_000_000.0, controller.engine.state.debt)
        // BALANCE_PLAN B3: potential starts at the start GDP (was 2.5x, which left capacity damping inert).
        assertEquals(controller.engine.state.gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER, controller.engine.state.potentialGdp, 1.0)
        assertTrue(controller.engine.state.forces.containsKey("INFANTRY_DIV"))

        controller.startSession("USA")
        val usaState = controller.sessionState.value
        assertEquals("USA", usaState.playerNationId)
        assertEquals("미국", usaState.playerNationName)
        assertEquals("빌 클린턴 (Bill Clinton)", usaState.playerLeaderName)
        assertEquals(10_250_000_000_000.0, controller.engine.state.gdp)
        assertEquals(5_637_500_000_000.0, controller.engine.state.debt)
        assertTrue(controller.engine.state.techTier >= 1)
        assertTrue(controller.engine.state.forces.getOrDefault("CARRIER_STRIKE_GROUP", 0) >= 10)

        controller.startSession("JPN")
        val jpnState = controller.sessionState.value
        assertEquals("JPN", jpnState.playerNationId)
        assertEquals("일본", jpnState.playerNationName)
        assertEquals("오부치 게이조 / 모리 요시로 (Obuchi / Mori)", jpnState.playerLeaderName)
        assertEquals(4_880_000_000_000.0, controller.engine.state.gdp)
        assertEquals(6_588_000_000_000.0, controller.engine.state.debt)

        for (iso in listOf("USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR")) {
            controller.startSession(iso)
            val s = controller.sessionState.value
            assertEquals(iso, s.playerNationId)
            assertTrue(s.playerNationName.isNotBlank(), "Nation name should not be blank for $iso")
            assertTrue(s.playerLeaderName.isNotBlank(), "Leader name should not be blank for $iso")

            val sim = controller.engine.state
            assertTrue(sim.gdp > 0.0, "GDP must be positive for $iso")
            assertTrue(sim.stability > 0.0, "Stability must be positive for $iso")
            assertTrue(sim.publicOpinion > 0.0, "Public opinion must be positive for $iso")
            assertTrue(sim.forces.isNotEmpty(), "Forces must not be empty for $iso")

            val snap = controller.advanceTurn()
            assertTrue(snap.gdp > 0.0, "Post-advance GDP must be positive for $iso")
            assertFalse(snap.gdp.isNaN(), "Post-advance GDP must not be NaN for $iso")
        }
    }

    @Test
    fun `government comes from nation data, raises the power-struggle flag and survives save-load`() {
        controller.engine.state.stability = 5.0
        assertFalse(controller.deriveDynamicStateFlags(controller.engine.state, 4).contains(CrisisDirector.POWER_STRUGGLE_FLAG))

        controller.startSession("CHN")
        assertEquals(Government.ONE_PARTY, controller.government)
        controller.engine.state.stability = 25.0
        assertTrue(controller.deriveDynamicStateFlags(controller.engine.state, 4).contains(CrisisDirector.POWER_STRUGGLE_FLAG))
        assertTrue(controller.saveSession(1, "chn"))

        controller.startSession("KOR")
        assertEquals(Government.DEMOCRACY, controller.government)
        assertTrue(controller.loadSession(1))
        assertEquals(Government.ONE_PARTY, controller.government)
    }

    @Test
    fun testSessionInitialization() {
        val s = controller.sessionState.value
        assertEquals(1, s.currentTurn)
        assertEquals(WarRoomScreenView.BRIEFING, s.activeView)
        assertFalse(s.isGameOver)

        val briefing = controller.briefingState.value
        assertEquals("NSC-2000-01-CONFIDENTIAL", briefing.folderCode)
        assertFalse(briefing.isSigned)

        val crisis = controller.crisisState.value
        assertNotNull(crisis)
        assertEquals("event_turn_1_y2k", crisis!!.eventId)
    }

    @Test
    fun testSignBriefingAndResolveCrisis() {
        // 1. Sign briefing
        controller.signBriefing()
        assertTrue(controller.briefingState.value.isSigned)
        assertEquals(WarRoomScreenView.CRISIS_MODAL, controller.sessionState.value.activeView)

        // 2. Select choice A
        val initialMoney = controller.engine.state.money
        val initialStab = controller.engine.state.stability

        val success = controller.selectCrisisChoice("choice_invest")
        assertTrue(success)

        assertEquals(initialStab + 5.0, controller.engine.state.stability)
        assertEquals(initialMoney - 1_000_000_000.0, controller.engine.state.money)
        assertTrue(controller.activeEventFlags.contains("FLAG_Y2K_INVESTED"))
        assertTrue(controller.crisisState.value!!.isResolved)
    }

    @Test
    fun testSubmitCommandExecution() {
        val initialStab = controller.engine.state.stability

        // Undecided command: the deterministic filter defers it (never approves) with zero modifiers
        val fb = controller.submitPlayerCommand("공공 정보통신망 사이버 보안 강화")
        assertNotEquals("APPROVED_DIRECT", fb.disposition)
        assertFalse(fb.isSuccess)
        assertEquals(initialStab, controller.engine.state.stability)
        assertEquals(1, controller.sessionState.value.totalDirectivesIssued)

        // Submit multi-year project command
        val fbProj = controller.submitPlayerCommand("차세대 스텔스 전투기 개발 사업 착수")
        assertEquals("ADAPTED_PROJECT", fbProj.disposition)
        assertEquals(1, controller.activeProjects.size)
        assertEquals(2, controller.sessionState.value.totalDirectivesIssued)
    }

    @Test
    fun testAdvanceTurnLoop() {
        // Resolve crisis and submit command on turn 1
        controller.signBriefing()
        controller.selectCrisisChoice("choice_invest")
        controller.submitPlayerCommand("IT 벤처 육성 세제 혜택")

        // Advance to Turn 2
        val snapshot = controller.advanceTurn()
        assertEquals(1, snapshot.turn)
        assertEquals(2, controller.engine.state.turn)
        assertEquals(2, controller.sessionState.value.currentTurn)

        // Verify SQLite database persistence
        val saved = controller.gameStateRepository.loadSaveGame(0)
        assertNotNull(saved)
        assertEquals(2, saved!!.saveGame.currentTurn)
        assertEquals(2000, saved.saveGame.currentYear)
        assertEquals(2, saved.saveGame.currentMonth)

        // Verify turn history was recorded
        val histories = controller.gameStateRepository.getTurnHistories(0)
        assertEquals(1, histories.size)
        assertEquals(1, histories[0].turnNumber)
        assertEquals("choice_invest", histories[0].selectedChoiceId)
    }

    @Test
    fun testComplete120TurnPlaythrough() {
        for (t in 1..120) {
            if (controller.crisisState.value != null && !controller.crisisState.value!!.isResolved) {
                val firstChoiceId = controller.crisisState.value!!.choices.firstOrNull()?.choiceId
                if (firstChoiceId != null) {
                    controller.selectCrisisChoice(firstChoiceId)
                }
            }
            controller.advanceTurn()
        }

        assertTrue(controller.sessionState.value.isGameOver)
        assertEquals(WarRoomScreenView.SCORECARD, controller.sessionState.value.activeView)
        assertNotNull(controller.sessionState.value.finalScorecard)
        val sc = controller.sessionState.value.finalScorecard!!
        assertTrue(sc.totalScore > 0.0)
        assertNotNull(sc.grade)
        assertNotNull(sc.title)
    }

    @Test
    fun testDynamicStateFlagsAndNoRepeatCrises() {
        val genericEvent = HistoricalEvent(
            id = "event_low_stab_riot",
            title = "대규모 반정부 소요 사태",
            description = "낮은 안정도로 인하여 전국적 시위 확산.",
            category = "정치",
            trigger = EventTrigger(
                requiredFlags = listOf("state_stability_low")
            ),
            choices = listOf(
                EventChoice(
                    choiceId = "choice_curfew",
                    label = "야간 통행금지 및 비상계엄",
                    expectedImpact = "질서 회복",
                    stateModifiers = mapOf("stability_delta" to 10)
                )
            )
        )
        controller.eventRepository.loadEvents(listOf(genericEvent))

        // Trigger condition: force stability < 40.0
        controller.engine.state.stability = 30.0
        val flags = controller.deriveDynamicStateFlags(controller.engine.state, 3)
        assertTrue(flags.contains("state_stability_low"))

        // Advance to trigger prepareTurn
        controller.advanceTurn()

        val crisis = controller.crisisState.value
        assertNotNull(crisis)
        assertEquals("event_low_stab_riot", crisis!!.eventId)

        // Resolve crisis
        val ok = controller.selectCrisisChoice("choice_curfew")
        assertTrue(ok)
        assertTrue(controller.resolvedEventIds.contains("event_low_stab_riot"))

        // Advance again: even if stability remains < 40, event must NOT repeat!
        controller.engine.state.stability = 35.0
        controller.advanceTurn()
        assertNull(controller.crisisState.value)
    }

    @Test
    fun testMinistrySelectionAndPolicyUpdate() {
        assertEquals("DEFENSE", controller.commandState.value.selectedMinistry)

        controller.selectMinistry("2")
        assertEquals("FINANCE", controller.commandState.value.selectedMinistry)

        controller.selectMinistry("INTEL")
        assertEquals("INTEL", controller.commandState.value.selectedMinistry)

        controller.updatePolicy(defenseShare = 0.35, infraShare = 0.25)
        assertEquals(0.35, controller.activePolicy.defenseShare)
        assertEquals(0.25, controller.activePolicy.infraShare)
        assertEquals(0.35, controller.commandState.value.policy.defenseShare)
    }

    @Test
    fun defaultImportsAreReplannedEachTurnUntilThePlayerSetsOne() {
        controller.engine.state.stockpiles["oil"] = 0.0
        val expected = DefaultPolicy.withDemandImports(controller.activePolicy, controller.engine.state).oilImportTarget
        assertTrue(expected > controller.activePolicy.oilImportTarget, "an empty reserve raises the planned import")
        controller.advanceTurn()
        assertEquals(expected, controller.activePolicy.oilImportTarget, 1e-9)

        controller.updatePolicy(oilImport = 10.0)
        assertFalse(controller.importsFollowDemand)
        controller.advanceTurn()
        assertEquals(10.0, controller.activePolicy.oilImportTarget)

        assertTrue(controller.saveSession(3, "imports"))
        controller.startSession("KOR", "대한민국", "김대중")
        assertTrue(controller.importsFollowDemand)
        assertTrue(controller.loadSession(3))
        assertFalse(controller.importsFollowDemand, "a player-set import survives save/load")
        assertEquals(10.0, controller.activePolicy.oilImportTarget)
    }

    @Test
    fun treasuryTargetingSteersOnlyTheDefaultBudgetAndOnlyPastTheCampaign() {
        val s = controller.engine.state
        s.money = 0.35 * s.gdp
        val rich = DefaultPolicy.withFiscalTarget(DefaultPolicy.BASE, s)
        assertEquals(DefaultPolicy.BASE.infraShare + DefaultPolicy.FISCAL_TARGET_GAIN * 0.05, rich.infraShare, 1e-9)
        s.money = 0.0
        assertEquals(DefaultPolicy.INFRA_SHARE_RANGE.start, DefaultPolicy.withFiscalTarget(DefaultPolicy.BASE, s).infraShare)

        s.money = 0.90 * s.gdp
        controller.advanceTurn()
        assertEquals(DefaultPolicy.BASE.infraShare, controller.activePolicy.infraShare, "the campaign budget is untouched")

        controller.updatePolicy(infraShare = 0.30)
        assertFalse(controller.budgetFollowsTarget, "a player-set share opts out")
        assertTrue(controller.saveSession(3, "budget"))
        controller.startSession("KOR", "대한민국", "김대중")
        assertTrue(controller.budgetFollowsTarget)
        assertTrue(controller.loadSession(3))
        assertFalse(controller.budgetFollowsTarget, "the opt-out survives save/load")
    }

    @Test
    fun testStabilityCollapseTriggersRegimeGameOver() {
        controller.engine.state.stability = 1.0
        // Suffer catastrophic collapse
        controller.engine.state.stability = 0.0

        val snap = controller.advanceTurn()
        assertEquals(0.0, snap.stability)
        assertTrue(controller.sessionState.value.isGameOver)
        assertEquals(WarRoomScreenView.SCORECARD, controller.sessionState.value.activeView)
        assertNotNull(controller.sessionState.value.finalScorecard)
    }
}
