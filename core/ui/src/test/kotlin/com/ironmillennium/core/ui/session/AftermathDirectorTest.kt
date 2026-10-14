package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.AftermathCondition
import com.ironmillennium.core.database.model.AftermathConditionType
import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.Government
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A ready record rechecks its condition when it actually fires, not only when it was rolled (NARRATIVE_PLAN N3). */
class AftermathDirectorTest {

    private val seed = 7L
    private val sameGovernment = AftermathCondition(AftermathConditionType.SAME_GOVERNMENT)

    private fun context(government: Government, leader: String = "L") = AftermathContext(leader, government, atWar = false, stability = 50.0, relation = { null })

    private fun scheduled(): AftermathDirector {
        val rule = AftermathRule("followup", 9, 9, 1.0, sameGovernment)
        val choice = EventChoice("a", "결정", "영향", emptyMap(), aftermath = listOf(rule))
        val event = HistoricalEvent("src", "원래", "설명", "외교", EventTrigger(), listOf(choice))
        return AftermathDirector().apply { schedule(event, choice, 120, context(Government.DEMOCRACY), seed) }
    }

    /** Rolled on the regime-crisis turn (slot taken), then the government becomes [after] before the next free slot. */
    private fun firedAfterHeldBehindRegimeCrisis(after: Government): AftermathFiring? {
        val director = scheduled()
        val due = director.state.pending.single().dueTurn
        assertNull(director.next(due, context(Government.DEMOCRACY), seed, slotFree = false))
        assertTrue(director.state.pending.single().ready, "the condition held at the roll, so the record waits")
        val fired = director.next(due + 1, context(after), seed, slotFree = true)
        assertTrue(director.state.pending.isEmpty(), "fired or dropped, never kept")
        return fired
    }

    @Test
    fun aHeldRecordStillFiresWhenTheGovernmentIsUnchanged() {
        assertNotNull(firedAfterHeldBehindRegimeCrisis(Government.DEMOCRACY))
    }

    @Test
    fun aHeldSameGovernmentRecordIsDroppedAfterAMilitaryOrRevolutionGovernmentChange() {
        assertNull(firedAfterHeldBehindRegimeCrisis(Government.MILITARY))
        assertNull(firedAfterHeldBehindRegimeCrisis(RegimeTransition.revolutionTarget(Government.DEMOCRACY)))
    }

    @Test
    fun aStaleRecordIsDroppedWithoutBlockingALaterReadyOne() {
        val director = scheduled()
        val rule = AftermathRule("other", 9, 9, 1.0)
        val choice = EventChoice("b", "결정2", "영향", emptyMap(), aftermath = listOf(rule))
        director.schedule(HistoricalEvent("src2", "원래2", "설명", "외교", EventTrigger(), listOf(choice)), choice, 120, context(Government.DEMOCRACY), seed)
        val due = director.state.pending.first().dueTurn
        director.next(due, context(Government.DEMOCRACY), seed, slotFree = false)
        val fired = director.next(due + 1, context(Government.MILITARY), seed, slotFree = true)
        assertEquals("other", fired?.record?.rule?.followupId)
    }
}
