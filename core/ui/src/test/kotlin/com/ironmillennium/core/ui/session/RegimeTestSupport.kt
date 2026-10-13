package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.TurnSnapshot

/** Long extended test reigns that leave crises open still answer the regime crisis like the headless player (first choice). */
internal fun GameSessionController.advancePastRegimeCrisis(): TurnSnapshot {
    if (regimeCrisisPending) check(selectCrisisChoice(RegimeTransition.Choice.MILITARY.id))
    return advanceTurn()
}
