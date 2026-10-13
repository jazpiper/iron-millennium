package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.UnitArchetype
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

/** Default budget policy; import targets follow this month's consumption net of domestic production. */
object DefaultPolicy {

    /** Oil reserve the default plan holds, in months of demand; a larger stock is drawn down (BALANCE_PLAN T1). */
    const val OIL_COVER_MONTHS = 0.5

    /** The plan closes the reserve gap over this many months, so shock-month import cuts drain the reserve first. */
    const val OIL_REFILL_MONTHS = 12.0

    val BASE = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.20,
        rdShare = 0.15,
        socialShare = 0.20,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 150.0,
        steelImportTarget = 35.0
    )

    /** Extended-reign treasury target (share of annual GDP): the T120 auto-play median (USA·CHN 28%), about 1.5 years of revenue. */
    const val TREASURY_TARGET_GDP_SHARE = 0.30

    /** Infrastructure share added per unit of treasury/GDP above the target (negative below it). */
    const val FISCAL_TARGET_GAIN = 4.0

    val INFRA_SHARE_RANGE = 0.05..0.60

    fun forEngine(engine: IronMillenniumEngine): PolicyControls = withDemandImports(BASE, engine.state)

    /** Extended reign only: the infrastructure line (a pure spending line) absorbs a surplus or deficit against the treasury target. */
    fun withFiscalTarget(policy: PolicyControls, s: SimulationState): PolicyControls {
        val gap = s.money / max(1.0, s.gdp) - TREASURY_TARGET_GDP_SHARE
        val infra = (BASE.infraShare + FISCAL_TARGET_GAIN * gap).coerceIn(INFRA_SHARE_RANGE)
        return policy.copy(infraShare = infra)
    }

    /** Monthly oil demand as the engine bills it (civilian 0.12/B$ of monthly GDP plus unit upkeep, ×1.8 at war). */
    fun oilDemand(s: SimulationState): Double = 0.12 * s.gdp / 12.0 / 1e9 + militaryUpkeep(s) { it.oilUpkeep }

    /** [policy] with oil and steel imports re-planned from the current demand, stock and production. */
    fun withDemandImports(policy: PolicyControls, s: SimulationState): PolicyControls {
        val monthlyGdpB = (s.gdp / 12.0) / 1e9
        val demand = oilDemand(s)
        val reserveGap = OIL_COVER_MONTHS * demand - s.stockpiles.getOrDefault("oil", 0.0)
        val neededOil = max(0.0, demand - s.baseProduction.getOrDefault("oil", 0.0) + reserveGap / OIL_REFILL_MONTHS)
        val steelNet = 0.08 * s.industrialTier * monthlyGdpB + militaryUpkeep(s) { it.steelUpkeep } - s.baseProduction.getOrDefault("steel", 0.0)
        return policy.copy(oilImportTarget = neededOil, steelImportTarget = max(35.0, steelNet * 1.1))
    }

    private fun militaryUpkeep(s: SimulationState, upkeep: (UnitArchetype) -> Double): Double {
        val wartimeMult = if (s.isAtWar) 1.8 else 1.0
        return s.forces.entries.sumOf { (code, count) ->
            val u = UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) upkeep(u) * count * wartimeMult else 0.0
        }
    }
}
