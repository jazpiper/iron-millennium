package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.rules.SimulationConstants

/** Policy fixtures shared by the engine tests. */
object TestPolicies {

    /** The balanced archetype the calibration and balance tests play. */
    val BALANCED = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 125.0, 25.0)

    /** Defense-heavy budget the world-phase tests run under. */
    val WAR_FOOTING = PolicyControls(0.28, 0.15, 0.12, 0.25, TacticalDoctrine.MANEUVER, 100.0, 20.0)

    /** Default social share, R&D below the auto-research threshold, imports well above any nation's demand. */
    val CALM = PolicyControls(0.25, 0.25, 0.10, SimulationConstants.DEFAULT_SOCIAL_SHARE, TacticalDoctrine.MANEUVER, 5_000.0, 5_000.0)
}
