package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import com.ironmillennium.core.engine.world.diplomacy.MessageEffect
import com.ironmillennium.core.engine.world.diplomacy.PlayerDiplomacyRules
import com.ironmillennium.core.engine.world.diplomacy.PlayerMessageResolver
import com.ironmillennium.core.engine.world.state.NpcMemory
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** NARRATIVE_PLAN N5 engine side: keyword fallback, deterministic acceptance by the target's leader, capped effects. */
class PlayerDiplomacyTest {

    private val rules = requireNotNull(PlayerDiplomacyRules.CURRENT) { PlayerDiplomacyRules.loadFailure.orEmpty() }
    private val kor = NationId.KOR

    private fun world(relation: Double, target: NationId = NationId.USA, grievance: Double = 0.0): WorldState {
        val w = WorldState.initial(30)
        val memory = (w.memories[target] ?: NpcMemory()).copy(grievance = mapOf(kor to grievance))
        return w.copy(relations = w.relations + mapOf((target to kor) to relation, (kor to target) to relation), memories = w.memories + (target to memory))
    }

    @Test
    fun keywordsPickEachActionAndUnmatchedTextFallsBack() {
        assertEquals(DiplomaticMessage.IMPROVE_RELATIONS, rules.classify("양국 우호와 대화를 이어 갑시다"))
        assertEquals(DiplomaticMessage.TRADE_OFFER, rules.classify("교역과 투자를 넓히고 관세를 낮춥시다"))
        assertEquals(DiplomaticMessage.ALLIANCE_PROBE, rules.classify("안보 분야에서 동맹 수준의 협력을 원합니다"))
        assertEquals(DiplomaticMessage.WARNING, rules.classify("이번 도발을 좌시하지 않겠다는 경고를 보냅니다"))
        assertEquals(DiplomaticMessage.APOLOGY, rules.classify("지난 일에 깊은 유감과 사과를 전합니다"))
        assertEquals(rules.fallback, rules.classify("안녕하십니까"))
    }

    @Test
    fun sameInputsGiveTheSameVerdictAndTheAllyAcceptsMoreReadilyThanAnAggrievedRival() {
        val ally = PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, DiplomaticMessage.IMPROVE_RELATIONS, rules, 0, 7L)
        assertEquals(ally, PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, DiplomaticMessage.IMPROVE_RELATIONS, rules, 0, 7L))
        assertTrue(ally.accepted, ally.toString())
        assertTrue(ally.effect.relation > 0.0)
        val hostile = world(-100.0, NationId.CHN, grievance = 100.0)
        val rival = PlayerMessageResolver.judge(hostile, kor, NationId.CHN, DiplomaticMessage.ALLIANCE_PROBE, rules, 2, 7L)
        assertFalse(rival.accepted, rival.toString())
        assertTrue(rival.effect.relation <= 0.0, "a refused probe never raises the relation")
        // Seeded noise only moves the score inside its band.
        val scores = (1L..20L).map { PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, DiplomaticMessage.TRADE_OFFER, rules, 0, it).score }
        assertTrue(scores.max() - scores.min() <= 2 * rules.noise)
    }

    @Test
    fun repeatsHalveGainsButNotCostsAndCapsBoundEveryEffect() {
        val first = PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, DiplomaticMessage.IMPROVE_RELATIONS, rules, 0, 3L)
        val second = PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, DiplomaticMessage.IMPROVE_RELATIONS, rules, 1, 3L)
        if (second.accepted) assertEquals(first.effect.relation / 2, second.effect.relation, 1e-9)
        val cost = MessageEffect(relation = -3.0, credibility = -1.0)
        assertEquals(cost, cost.diminished(0.25))

        val huge = rules.copy(rules = rules.rules.map { it.copy(accept = MessageEffect(500.0, 500.0, 500.0, 5.0), reject = MessageEffect(-500.0, -500.0)) })
        for (message in DiplomaticMessage.entries) {
            val v = PlayerMessageResolver.judge(world(60.0), kor, NationId.USA, message, huge, 0, 3L)
            assertTrue(kotlin.math.abs(v.effect.relation) <= rules.caps.relation, "$message $v")
            assertTrue(kotlin.math.abs(v.effect.credibility) <= rules.caps.credibility)
            assertTrue(v.effect.grievanceRelief <= rules.caps.grievanceRelief && v.effect.tradeGdpShare <= rules.caps.tradeGdpShare)
        }
    }

    @Test
    fun theTurnEngineAppliesRelationWithDampingCredibilityGrievanceAndExportEarnings() {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
        val turnEngine = TurnEngine(engine, world(60.0, grievance = 30.0).copy(turn = engine.state.turn), 1L, kor)
        val money = engine.state.money
        val applied = turnEngine.applyPlayerMessage(NationId.USA, MessageEffect(relation = 3.0, credibility = 1.0, grievanceRelief = 10.0, tradeGdpShare = 0.001))
        assertEquals(3.0 * (1.0 - 60.0 / 150.0), applied, 1e-9)
        val w = turnEngine.worldState
        assertEquals(60.0 + applied, w.getRelation(NationId.USA, kor), 1e-9)
        assertEquals(60.0 + applied, w.getRelation(kor, NationId.USA), 1e-9)
        assertEquals(71.0, w.credibility[kor])
        assertEquals(20.0, w.memories.getValue(NationId.USA).getGrievance(kor), 1e-9)
        assertEquals(money + 0.001 * engine.state.gdp, engine.state.money, 1.0)
    }

    @Test
    fun aRuleFileMissingAnActionIsRefused() {
        assertThrows<IllegalArgumentException> { PlayerDiplomacyRules.parse("""{"maxChars": 10, "fallback": "WARNING", "caps": {}, "warning": {}, "actions": []}""") }
        assertNotNull(PlayerDiplomacyRules.load())
    }
}
