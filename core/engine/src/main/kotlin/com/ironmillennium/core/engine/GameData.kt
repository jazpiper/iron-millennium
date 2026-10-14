package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.cast.CastRules
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.diplomacy.PlayerDiplomacyRules
import java.io.File

/** Global data directory override for environments like Android where assets are unpacked to filesDir. */
object GameData {
    var root: File? = null
        set(value) {
            field = value
            LeaderSuccession.resetCache()
            CastRules.resetCache()
            PlayerDiplomacyRules.resetCache()
        }
}
