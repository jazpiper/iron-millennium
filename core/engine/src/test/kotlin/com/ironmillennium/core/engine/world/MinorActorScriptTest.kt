package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.script.MinorActionCandidate
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.engine.world.script.NuclearStage
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class MinorActorScriptTest {

    @Test
    fun testInitialStatesOfAllSixMinorActors() {
        val states = MinorActorScript.createInitialStates()
        assertEquals(6, states.size)

        val prk = states[NationId.PRK]!!
        assertEquals("ENGAGEMENT", prk.currentState)
        assertEquals(NuclearStage.SUSPECTED, prk.nuclearStatus)
        assertTrue(prk.hasFlag("KEDO_ACTIVE"))

        val twn = states[NationId.TWN]!!
        assertEquals("STATUS_QUO", twn.currentState)

        val pak = states[NationId.PAK]!!
        assertEquals("MILITARY_RULE", pak.currentState)
        assertEquals(NuclearStage.ARSENAL, pak.nuclearStatus)

        val irq = states[NationId.IRQ]!!
        assertEquals("CONTAINED", irq.currentState)

        val irn = states[NationId.IRN]!!
        assertEquals("REFORMIST_DIALOGUE", irn.currentState)

        val geo = states[NationId.GEO]!!
        assertEquals("STAGNANT_TRANSITION", geo.currentState)
    }

    @Test
    fun testPrkStateMachineTransitions() {
        var prk = MinorActorScript.createInitialStates()[NationId.PRK]!!
        assertEquals("ENGAGEMENT", prk.currentState)

        val relations = mutableMapOf<Pair<NationId, NationId>, Double>(
            (NationId.KOR to NationId.PRK) to -30.0,
            (NationId.USA to NationId.PRK) to -55.0
        )

        // 1. Cut aid -> transitions to BRINKMANSHIP
        prk = MinorActorScript.evaluateTransition(
            actorState = prk,
            turn = 34,
            bilateralRelations = relations,
            hasAidSuspended = true
        )
        assertEquals("BRINKMANSHIP", prk.currentState)
        assertEquals(1, prk.turnsInCurrentState)
        val brinkmanshipActions = MinorActorScript.getCandidateActions(prk, turn = 36).map { it.actionId }
        assertTrue("PRK_REACTOR_RESTART" in brinkmanshipActions && "PRK_MISSILE_TEST" in brinkmanshipActions, "$brinkmanshipActions")

        // 2. Stay in Brinkmanship for 2 more turns
        prk = MinorActorScript.evaluateTransition(prk, 35, relations, hasAidSuspended = true)
        prk = MinorActorScript.evaluateTransition(prk, 36, relations, hasAidSuspended = true)
        assertEquals(3, prk.turnsInCurrentState)

        // 3. 3+ turns in Brinkmanship with R_USA < -65 -> transitions to PROVOCATION
        relations[NationId.USA to NationId.PRK] = -70.0
        prk = MinorActorScript.evaluateTransition(prk, 37, relations, hasAidSuspended = true)
        assertEquals("PROVOCATION", prk.currentState)

        // 4. Catastrophic stability drop < 30 -> transitions to ISOLATION
        val lowStabPrk = prk.copy(stability = 25.0)
        val isolated = MinorActorScript.evaluateTransition(lowStabPrk, 38, relations)
        assertEquals("ISOLATION", isolated.currentState)
    }

    @Test
    fun testHistoricalGravityBiasingOnMinorActions() {
        val candidates = listOf(
            MinorActionCandidate(
                actionId = "PRK_REACTOR_RESTART",
                description = "영변 원자로 재가동 선언",
                baseProbability = 0.35,
                isHistoricalAnchorEvent = true,
                actionKey = ActionKey.RESTART_REACTOR
            ),
            MinorActionCandidate(
                actionId = "PRK_MISSILE_TEST",
                description = "탄도 미사일 시험",
                baseProbability = 0.20,
                isHistoricalAnchorEvent = false,
                actionKey = ActionKey.MISSILE_TEST
            ),
            MinorActionCandidate(
                actionId = "PRK_DEMAND_TALKS",
                description = "평화협상 요구",
                baseProbability = 0.25,
                isHistoricalAnchorEvent = false,
                actionKey = ActionKey.ENVOY
            ),
            MinorActionCandidate(
                actionId = "PRK_EXPEL_IAEA",
                description = "사찰단 추방",
                baseProbability = 0.15,
                isHistoricalAnchorEvent = false,
                actionKey = ActionKey.EXPEL_INSPECTORS
            ),
            MinorActionCandidate(
                actionId = "PRK_STANDOFF",
                description = "대외 관망",
                baseProbability = 0.05,
                isHistoricalAnchorEvent = false,
                actionKey = ActionKey.POSTURE_ALERT
            )
        )

        // Monte Carlo check over 1,000 rolls with high historical gravity (G = 0.80)
        val rngHigh = DeterministicRng(42L)
        var anchorCountHigh = 0
        for (i in 1..1000) {
            val selected = MinorActorScript.selectAction(candidates, regionalGravity = 0.80, rng = rngHigh)
            if (selected?.isHistoricalAnchorEvent == true) {
                anchorCountHigh++
            }
        }

        // p' = min(0.90, 0.35 * (1 + 0.80)) = 0.35 * 1.80 = 0.63 -> ~63% of picks
        assertTrue(anchorCountHigh > 550, "G=0.80 하에서 역사 앵커 이벤트 빈도는 대폭 증가해야 함: $anchorCountHigh/1000")

        // Monte Carlo check with low historical gravity (G = 0.10)
        val rngLow = DeterministicRng(42L)
        var anchorCountLow = 0
        for (i in 1..1000) {
            val selected = MinorActorScript.selectAction(candidates, regionalGravity = 0.10, rng = rngLow)
            if (selected?.isHistoricalAnchorEvent == true) {
                anchorCountLow++
            }
        }
        // p' = min(0.90, 0.35 * (1 + 0.10)) = 0.35 * 1.10 = 0.385 -> ~38% of picks
        assertTrue(anchorCountLow < anchorCountHigh, "G가 낮으면 역사 이벤트 선택 빈도가 감소해야 함: $anchorCountLow vs $anchorCountHigh")
    }

    @Test
    fun testOtherMinorActorTransitions() {
        val rels = mutableMapOf<Pair<NationId, NationId>, Double>()

        // TWN crisis alert when naval exercises flag set
        var twn = MinorActorScript.createInitialStates()[NationId.TWN]!!
        twn = twn.addFlag("CHN_NAVAL_EXERCISES")
        twn = MinorActorScript.evaluateTransition(twn, 10, rels)
        assertEquals("CRISIS_ALERT", twn.currentState)

        // PAK Kashmir crisis when Kashmir relations plummet
        var pak = MinorActorScript.createInitialStates()[NationId.PAK]!!
        rels[NationId.PAK to NationId.IND] = -60.0
        pak = MinorActorScript.evaluateTransition(pak, 25, rels)
        assertEquals("KASHMIR_CRISIS", pak.currentState)

        // IRQ Defiance during invasion window T38-41
        var irq = MinorActorScript.createInitialStates()[NationId.IRQ]!!
        irq = MinorActorScript.evaluateTransition(irq, 39, rels)
        assertEquals("DEFIANCE", irq.currentState)

        // IRN Hardline Enrichment after turn 67
        var irn = MinorActorScript.createInitialStates()[NationId.IRN]!!
        irn = MinorActorScript.evaluateTransition(irn, 70, rels)
        assertEquals("HARDLINE_ENRICHMENT", irn.currentState)

        // GEO Caucasus crisis during 2008 South Ossetia war window (T103-105)
        var geo = MinorActorScript.createInitialStates()[NationId.GEO]!!
        geo = MinorActorScript.evaluateTransition(geo, 104, rels)
        assertEquals("CAUCASUS_CRISIS", geo.currentState)
    }
}
