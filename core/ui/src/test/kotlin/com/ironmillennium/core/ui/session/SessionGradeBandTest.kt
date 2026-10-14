package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/**
 * Full 120-turn campaigns per nation under two scripted players: numeric invariants every turn and the final grade band.
 * Tagged "balance" (about 4.5s): run with `./gradlew :core:ui:balanceTest`.
 */
@Tag("balance")
class SessionGradeBandTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    /** Signs, takes the first affordable crisis choice, invests yearly in an affordable project (and optionally issues a directive). */
    private fun playCampaign(nation: String, issueDirectives: Boolean): ScorecardResult {
        val session = sessions.controller()
        // Outcomes vary by game seed (BALANCE_PLAN.md §7 T3); a fixed seed keeps the grade band deterministic.
        session.startSession(nation, gameSeed = 42L)
        for (turn in 1..120) {
            session.signBriefing()
            val crisis = session.crisisState.value
            if (crisis != null && !crisis.isResolved) {
                session.selectCrisisChoice((crisis.choices.firstOrNull { it.isAffordable } ?: crisis.choices.first()).choiceId)
            }
            if (turn % 12 == 1) {
                if (issueDirectives) session.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")
                session.getAvailableProjects().firstOrNull { it.monthlyCost * 12.0 <= session.engine.state.money }
                    ?.let { session.startProject(it.id) }
            }

            val snap = session.advanceTurn()
            assertTrue(snap.gdp > 0.0 && snap.gdp.isFinite(), "Turn $turn $nation: GDP must stay positive and finite (${snap.gdp})")
            assertTrue(snap.stability > 0.0 && snap.stability.isFinite(), "Turn $turn $nation: stability must stay positive and finite (${snap.stability})")
            assertTrue(snap.debt.isFinite(), "Turn $turn $nation: debt must stay finite")
            if (session.sessionState.value.isGameOver) break
        }
        assertTrue(session.sessionState.value.isGameOver, "$nation session must finish at turn 120")
        assertEquals(120, session.sessionState.value.turnsCompleted, "$nation must complete exactly 120 turns")
        val scorecard = session.sessionState.value.finalScorecard
        assertNotNull(scorecard, "$nation scorecard must be generated")
        assertTrue(scorecard!!.totalScore > 0.0, "Total score must be positive for $nation")
        return scorecard
    }

    @Test
    fun projectInvestorGradesAToCForEveryLeadingNation() {
        for (nation in listOf("KOR", "USA", "JPN", "CHN", "RUS")) {
            val card = playCampaign(nation, issueDirectives = false)
            // BALANCE_PLAN.md B5 strict grading: default play passes (C or better) but never reaches S.
            assertTrue(card.grade in setOf(HistoryGrade.A, HistoryGrade.B, HistoryGrade.C), "$nation graded ${card.grade} ${card.totalScore}")
        }
    }

    @Test
    fun directiveIssuerGradesStayInEachNationsSeedBand() {
        // Each set is the nation's grade spread over the harness's 10 seeds (KOR/JPN sit on the B/C line, RUS ends in the GFC trough).
        val bands = mapOf(
            "KOR" to setOf(HistoryGrade.B, HistoryGrade.C),
            "USA" to setOf(HistoryGrade.A, HistoryGrade.B),
            "JPN" to setOf(HistoryGrade.B, HistoryGrade.C),
            "RUS" to setOf(HistoryGrade.B, HistoryGrade.C, HistoryGrade.D)
        )
        for ((nation, allowed) in bands) {
            val card = playCampaign(nation, issueDirectives = true)
            assertTrue(card.grade in allowed, "$nation must land in $allowed, but got ${card.grade} with score ${card.totalScore}")
        }
    }
}
