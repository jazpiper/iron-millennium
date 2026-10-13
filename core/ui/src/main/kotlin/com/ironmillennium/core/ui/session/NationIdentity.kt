package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.nation.NationDefinition
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.MinisterProfileState
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import kotlin.math.max

/** Nation presentation identity: seal, theater and cabinet derived from the nation definition, not KOR constants. */
data class NationIdentity(
    val sealLabel: String,
    val theaterLabel: String,
    val ministers: Map<String, MinisterProfileState>,
    /** False when the KOR display-fallback cabinet stands in for a nation without its own (never persisted). */
    val persistCabinet: Boolean
) {
    companion object {
        private const val DEFAULT_THEATER = "동아시아"

        val DEFAULT = NationIdentity("대한민국 (KOR)", DEFAULT_THEATER, CommandConsolePresenter.DEFAULT_MINISTERS, true)

        fun loadDefinition(iso: String): NationDefinition? =
            runCatching { NationStateFactory.loadNationDefinition(iso) }.getOrNull()

        fun of(iso: String, nationName: String, def: NationDefinition?): NationIdentity {
            val ownCabinet = def?.cabinet.orEmpty()
            val ministers = if (ownCabinet.isNotEmpty()) {
                ownCabinet.associate { c ->
                    c.ministryKey to MinisterProfileState(
                        ministryKey = c.ministryKey,
                        ministryTitle = c.ministryTitle,
                        ministerName = c.ministerName,
                        quote = c.quote,
                        loyalty = c.loyalty,
                        stance = c.stance,
                        personaSeed = c.personaSeed
                    )
                }
            } else {
                CommandConsolePresenter.DEFAULT_MINISTERS
            }
            return NationIdentity(
                sealLabel = "${def?.name?.takeIf { it.isNotBlank() } ?: nationName} ($iso)",
                theaterLabel = NationId.fromString(iso)?.region?.displayName ?: DEFAULT_THEATER,
                ministers = ministers,
                persistCabinet = ownCabinet.isNotEmpty() || iso == "KOR"
            )
        }
    }
}

/** Opening budget policy; import targets scale with the nation's consumption net of domestic production. */
object DefaultPolicy {

    val BASE = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.20,
        rdShare = 0.15,
        socialShare = 0.20,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 150.0,
        steelImportTarget = 35.0
    )

    fun forEngine(engine: IronMillenniumEngine): PolicyControls {
        val s = engine.state
        val monthlyGdpB = (s.gdp / 12.0) / 1e9
        var milOil = 0.0
        var milSteel = 0.0
        for ((code, count) in s.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) {
                milOil += u.oilUpkeep * count
                milSteel += u.steelUpkeep * count
            }
        }
        // Oil at 1.0× net T1 demand (no floor), so the stock drains through shock cuts instead of growing (BALANCE_PLAN B4).
        val neededOil = max(0.0, 0.12 * monthlyGdpB + milOil - s.baseProduction.getOrDefault("oil", 0.0))
        val neededSteel = max(35.0, (0.08 * s.industrialTier * monthlyGdpB + milSteel - s.baseProduction.getOrDefault("steel", 0.0)) * 1.1)
        return BASE.copy(oilImportTarget = neededOil, steelImportTarget = neededSteel)
    }
}
