package com.ironmillennium.app

import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PresentationIntegrationTest {

    @Test
    fun testPresentationHarnessFullLifecycle() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Initial State: Briefing View
        assertEquals(WarRoomScreenView.BRIEFING, controller.sessionState.value.activeView)
        val briefingText = renderer.renderBriefing(controller.briefingState.value)
        assertTrue(briefingText.contains("TOP SECRET // EYES ONLY"))
        assertTrue(briefingText.contains("NSC-2000-01-CONFIDENTIAL"))

        // 2. Sign Briefing
        controller.signBriefing()
        assertTrue(controller.briefingState.value.isSigned)

        // 3. Check Crisis Modal View
        if (controller.crisisState.value != null) {
            val crisis = controller.crisisState.value!!
            val modalText = renderer.renderCrisisModal(crisis)
            assertTrue(modalText.contains("CRISIS ALERT") || modalText.contains("BLACK SWAN"))
            val choiceId = crisis.choices.first().choiceId
            val resolved = controller.selectCrisisChoice(choiceId)
            assertTrue(resolved)
        }

        // 4. Navigate to Command Console & Issue Free-Text Directive
        controller.navigateTo(WarRoomScreenView.COMMAND_CONSOLE)
        val consoleText = renderer.renderCommandConsole(controller.commandState.value)
        assertTrue(consoleText.contains("국무회의 콘솔"))

        val feedback = controller.submitPlayerCommand("전국 초고속 인터넷망 조기 확충 사업 지원")
        assertTrue(feedback.isSuccess)
        assertNotNull(feedback.officialReport)

        // 5. Navigate to Dashboard View & Verify Rendering
        controller.navigateTo(WarRoomScreenView.DASHBOARD)
        val dashboardText = renderer.renderDashboard(controller.dashboardState.value)
        assertTrue(dashboardText.contains("[KOR] 대한민국"))
        assertTrue(dashboardText.contains("전략 자원 수급"))

        // 6. Advance Turn
        val snapshot = controller.advanceTurn()
        assertEquals(1, snapshot.turn)
        assertEquals(2, controller.engine.state.turn)

        // 7. Verify Headless Playthrough to Turn 120
        runHeadlessPlaythrough(controller, renderer, 120)
        assertTrue(controller.sessionState.value.isGameOver)
        assertEquals(WarRoomScreenView.SCORECARD, controller.sessionState.value.activeView)
        val scorecard = controller.sessionState.value.finalScorecard
        assertNotNull(scorecard)
        assertTrue(scorecard!!.totalScore > 0.0)

        val scorecardText = renderer.renderScorecard(scorecard, controller.sessionState.value.turnsCompleted)
        assertTrue(scorecardText.contains("10-YEAR HISTORICAL GOVERNANCE SCORECARD"))
        assertTrue(scorecardText.contains("종합 거버넌스 평점"))
    }

    @Test
    fun testMinistryCouncilSwitchingAndPolicyCommand() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // Default ministry is DEFENSE
        assertEquals("DEFENSE", controller.commandState.value.selectedMinistry)

        // Switch to Finance (tab 2)
        controller.selectMinistry("2")
        assertEquals("FINANCE", controller.commandState.value.selectedMinistry)

        // Switch to Foreign (tab 3)
        controller.selectMinistry("3")
        assertEquals("FOREIGN", controller.commandState.value.selectedMinistry)

        // Adjust policy using handlePolicyCommand
        handlePolicyCommand(controller, "def 0.35")
        assertEquals(0.35, controller.activePolicy.defenseShare)

        handlePolicyCommand(controller, "rd 0.20")
        assertEquals(0.20, controller.activePolicy.rdShare)

        handlePolicyCommand(controller, "0.20 0.30 0.25 0.25")
        assertEquals(0.20, controller.activePolicy.defenseShare)
        assertEquals(0.30, controller.activePolicy.infraShare)
        assertEquals(0.25, controller.activePolicy.rdShare)
        assertEquals(0.25, controller.activePolicy.socialShare)
    }

    @Test
    fun testCrisisChoiceKeyResolution() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        val crisis = controller.crisisState.value
        assertNotNull(crisis)
        assertEquals("event_2000_01_y2k_aftermath", crisis!!.eventId)

        // Key 'A' and '1' should both resolve to the first choice
        val choiceA = resolveChoiceId(controller, "A")
        val choice1 = resolveChoiceId(controller, "1")
        assertNotNull(choiceA)
        assertEquals(choiceA, choice1)
        // Choice order is data-defined (scripts/rebalance_events.py shuffles it), so compare by position.
        assertEquals(crisis.choices[0].choiceId, choiceA)

        // Key 'B' and '2' should resolve to second choice
        val choiceB = resolveChoiceId(controller, "B")
        val choice2 = resolveChoiceId(controller, "2")
        assertNotNull(choiceB)
        assertEquals(choiceB, choice2)
        assertEquals(crisis.choices[1].choiceId, choiceB)
        assertNotEquals(choiceA, choiceB)
    }
}
