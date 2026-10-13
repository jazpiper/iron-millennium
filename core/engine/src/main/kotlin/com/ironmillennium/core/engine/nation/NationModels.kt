package com.ironmillennium.core.engine.nation

import com.ironmillennium.core.engine.model.Government

data class NationSummary(
    val id: String,
    val name: String,
    val leader: String,
    val government: Government,
    val difficulty: String,
    val file: String,
    val description: String,
    val gdpGrowth: Double,
    val armyDivisions: Int,
    val stability: Double,
    val treasuryUsd: Double
)

data class StartingProject(
    val id: String,
    val name: String,
    val progress: Int,
    val remainingMonths: Int
)

data class ActiveOperation(
    val id: String,
    val targetCountry: String,
    val operationType: String,
    val riskLevel: String
)

data class NationDefinition(
    val id: String,
    val name: String,
    val leader: String,
    /** `player_nation.government`: starting government type (DEMOCRACY when absent). */
    val government: Government,
    val year: Int,
    val month: Int,
    val manpower: Int,
    val steelResource: Double,
    val oilResource: Double,
    val rareEarthResource: Double,
    val electronicsResource: Double,
    val money: Double,
    val politicalPower: Double,
    val gdpGrowth: Double,
    val inflation: Double,
    val unemployment: Double,
    val tradeBalance: Double,
    /** `economy.trade_exposure`: global-shock multiplier from 2008 trade openness (1.0 when absent). */
    val tradeExposure: Double,
    /** `economy.oil_self_sufficiency`: 2000 crude production / consumption; domestic output = this × T1 oil demand (0 when absent). */
    val oilSelfSufficiency: Double,
    val armyDivisions: Int,
    val navyFleets: Int,
    val airWings: Int,
    val specialForces: Int,
    val cyberCapacity: Int,
    val supplyLevel: Double,
    val stability: Double,
    val publicOpinion: Double,
    val policyFocus: String,
    val oppositionStrength: Double,
    val techTier: Int,
    val activeProjects: List<StartingProject>,
    val unlockedTechs: List<String>,
    val intelligenceTier: Int,
    val activeOperations: List<ActiveOperation>,
    val allies: List<String>,
    val enemies: List<String>,
    val relations: Map<String, Double>,
    /** Optional `cabinet` array of the nation file; empty when the file defines none. */
    val cabinet: List<CabinetMemberDefinition> = emptyList()
)

data class CabinetMemberDefinition(
    val ministryKey: String,
    val ministryTitle: String,
    val ministerName: String,
    val quote: String,
    val loyalty: Int,
    val stance: String,
    val personaSeed: String
)

data class MacroeconomicBaseline(
    val iso: String,
    val gdp: Double,
    val debt: Double,
    val debtRatio: Double,
    val baseGrowth: Double
)
