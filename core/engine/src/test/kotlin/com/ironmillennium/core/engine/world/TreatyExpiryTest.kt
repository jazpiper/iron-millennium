package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TreatyExpiryTest {

    private val parties = setOf(NationId.KOR, NationId.GBR)

    private fun worldWith(treaty: Treaty): WorldState {
        val initial = WorldState.initial(1)
        return initial.copy(
            relations = initial.relations + mapOf((NationId.KOR to NationId.GBR) to 100.0, (NationId.GBR to NationId.KOR) to 100.0),
            activeTreaties = initial.activeTreaties + treaty
        )
    }

    private val pactOrder = PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.DEFENSE_PACT, NationId.GBR, ppCost = 80)))

    @Test
    fun expiredTreatyDoesNotBlockResigningSameTypeAndParties() {
        val expired = Treaty("TRT_OLD_KOR_GBR", TreatyType.DEFENSE_PACT, parties, signedTurn = 0, expiresTurn = 0)
        val result = WorldAiEngine.runWorldPhase(worldWith(expired), pactOrder, gameSeed = 42L)

        assertTrue(result.executedActions.single { it.actionKey == ActionKey.DEFENSE_PACT }.isSuccess)
        val pacts = result.updatedWorldState.activeTreaties.filter { it.type == TreatyType.DEFENSE_PACT && it.parties == parties }
        assertTrue(pacts.any { it.id == "TRT_T1_DEFENSE_PACT_KOR_GBR" }, "an expired pact must not block re-signing: ${pacts.map { it.id }}")
        assertEquals(setOf(NationId.USA, NationId.GBR), result.updatedWorldState.defensePactPartners(NationId.KOR))
    }

    @Test
    fun expiredTreatiesAreRemovedDuringTheTurnAndLiveOnesKept() {
        val expiresNow = Treaty("TRT_FTA_KOR_GBR", TreatyType.FTA, parties, signedTurn = 0, expiresTurn = 1)
        val expired = Treaty("TRT_SWAP_KOR_GBR", TreatyType.CURRENCY_SWAP, parties, signedTurn = 0, expiresTurn = 0)
        val world = worldWith(expiresNow).let { it.copy(activeTreaties = it.activeTreaties + expired) }

        val afterT1 = WorldAiEngine.runWorldPhase(world, gameSeed = 42L).updatedWorldState
        val ids = afterT1.activeTreaties.map { it.id }
        assertFalse("TRT_SWAP_KOR_GBR" in ids, "a treaty expired at the turn being processed is dropped")
        assertTrue("TRT_FTA_KOR_GBR" in ids, "a treaty still valid this turn stays")
        assertTrue(WorldState.initial(1).activeTreaties.all { it.id in ids }, "open-ended treaties are untouched")

        val afterT2 = WorldAiEngine.runWorldPhase(afterT1, gameSeed = 42L).updatedWorldState
        assertFalse("TRT_FTA_KOR_GBR" in afterT2.activeTreaties.map { it.id })
    }
}
