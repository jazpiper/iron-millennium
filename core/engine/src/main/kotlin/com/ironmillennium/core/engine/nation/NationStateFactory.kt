package com.ironmillennium.core.engine.nation

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.tech.TechModifierPipeline
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object NationStateFactory {

    private val SEARCH_PATHS = listOf(
        "data/nations",
        "../data/nations",
        "../../data/nations",
        "../../../data/nations"
    )

    fun resolveNationsDir(customDir: File? = null): File {
        if (customDir != null && customDir.exists() && customDir.isDirectory) {
            return customDir
        }
        val overrideDir = com.ironmillennium.core.engine.GameData.root?.let { File(it, "nations") }
        if (overrideDir != null && overrideDir.exists() && overrideDir.isDirectory && File(overrideDir, "index.json").exists()) {
            return overrideDir
        }
        for (path in SEARCH_PATHS) {
            val dir = File(path)
            if (dir.exists() && dir.isDirectory && File(dir, "index.json").exists()) {
                return dir
            }
        }
        val userDir = System.getProperty("user.dir")
        if (userDir != null) {
            for (path in SEARCH_PATHS) {
                val dir = File(userDir, path)
                if (dir.exists() && dir.isDirectory && File(dir, "index.json").exists()) {
                    return dir
                }
            }
        }
        // Fallback to first search path
        return File("data/nations")
    }

    fun listPlayableNations(customDir: File? = null): List<NationSummary> {
        val dir = resolveNationsDir(customDir)
        val indexFile = File(dir, "index.json")
        if (indexFile.exists()) {
            try {
                val jsonText = indexFile.readText(Charsets.UTF_8)
                val root = NationJsonParser.parseObject(jsonText)
                val nationsArr = root.getArray("nations")
                if (nationsArr != null) {
                    val result = mutableListOf<NationSummary>()
                    for (elem in nationsArr.elements) {
                        val obj = elem.asObject() ?: continue
                        val keyStats = obj.getObject("key_stats")
                        result.add(
                            NationSummary(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                leader = obj.getString("leader"),
                                government = Government.parse(obj.getString("government")) ?: Government.DEMOCRACY,
                                difficulty = obj.getString("difficulty"),
                                file = obj.getString("file"),
                                description = obj.getString("description"),
                                gdpGrowth = keyStats?.getDouble("gdp_growth") ?: 0.0,
                                armyDivisions = keyStats?.getInt("army_divisions") ?: 0,
                                stability = keyStats?.getDouble("stability") ?: 0.0,
                                treasuryUsd = keyStats?.getDouble("treasury_usd") ?: 0.0
                            )
                        )
                    }
                    if (result.isNotEmpty()) return result
                }
            } catch (e: Exception) {
                // Fallback to built-in list if parsing fails
            }
        }
        return getFallbackNationSummaries()
    }

    private val startingGovernments: Map<String, Government> by lazy { listPlayableNations().associate { it.id to it.government } }

    /** Starting government of a playable nation (index.json); NPC majors keep it for the affinity term. */
    fun startingGovernment(iso: String): Government = startingGovernments[iso.uppercase()] ?: Government.DEMOCRACY

    fun loadNationDefinition(nationId: String, customDir: File? = null): NationDefinition {
        val iso = nationId.trim().uppercase()
        val dir = resolveNationsDir(customDir)

        val fileCandidates = listOf(
            File(dir, "$iso.json"),
            File(dir, "${nationId.trim()}.json"),
            File(dir, "${iso.lowercase()}.json")
        )
        val file = fileCandidates.firstOrNull { it.exists() && it.isFile }
            ?: throw IllegalArgumentException("Nation definition file for '$iso' not found in: ${dir.absolutePath}")

        val jsonText = file.readText(Charsets.UTF_8)
        val root = NationJsonParser.parseObject(jsonText)

        val turnObj = root.getObject("turn")
        val playerNationObj = root.getObject("player_nation")
        val resourcesObj = root.getObject("resources")
        val economyObj = root.getObject("economy")
        val militaryObj = root.getObject("military")
        val domesticObj = root.getObject("domestic")
        val techObj = root.getObject("tech")
        val intelObj = root.getObject("intelligence")
        val diplomacyObj = root.getObject("diplomacy")

        val startingProjects = mutableListOf<StartingProject>()
        techObj?.getArray("active_projects")?.elements?.forEach { el ->
            el.asObject()?.let { pObj ->
                startingProjects.add(
                    StartingProject(
                        id = pObj.getString("id"),
                        name = pObj.getString("name"),
                        progress = pObj.getInt("progress"),
                        remainingMonths = pObj.getInt("remaining_months")
                    )
                )
            }
        }

        val activeOps = mutableListOf<ActiveOperation>()
        intelObj?.getArray("active_operations")?.elements?.forEach { el ->
            el.asObject()?.let { opObj ->
                activeOps.add(
                    ActiveOperation(
                        id = opObj.getString("id"),
                        targetCountry = opObj.getString("target_country"),
                        operationType = opObj.getString("operation_type"),
                        riskLevel = opObj.getString("risk_level")
                    )
                )
            }
        }

        return NationDefinition(
            id = playerNationObj?.getString("id", iso) ?: iso,
            name = playerNationObj?.getString("name", "") ?: "",
            leader = playerNationObj?.getString("leader", "") ?: "",
            government = Government.parse(playerNationObj?.getString("government", "")) ?: Government.DEMOCRACY,
            year = turnObj?.getInt("year", 2000) ?: 2000,
            month = turnObj?.getInt("month", 1) ?: 1,
            manpower = resourcesObj?.getInt("manpower", 5000) ?: 5000,
            steelResource = resourcesObj?.getDouble("steel", 100.0) ?: 100.0,
            oilResource = resourcesObj?.getDouble("oil", 100.0) ?: 100.0,
            rareEarthResource = resourcesObj?.getDouble("rare_earth", 50.0) ?: 50.0,
            electronicsResource = resourcesObj?.getDouble("electronics", 50.0) ?: 50.0,
            money = resourcesObj?.getDouble("money", 50_000_000_000.0) ?: 50_000_000_000.0,
            politicalPower = resourcesObj?.getDouble("political_power", 100.0) ?: 100.0,
            gdpGrowth = economyObj?.getDouble("gdp_growth", 3.0) ?: 3.0,
            inflation = economyObj?.getDouble("inflation", 2.0) ?: 2.0,
            unemployment = economyObj?.getDouble("unemployment", 4.0) ?: 4.0,
            tradeBalance = economyObj?.getDouble("trade_balance", 0.0) ?: 0.0,
            tradeExposure = economyObj?.getDouble("trade_exposure", 1.0) ?: 1.0,
            oilSelfSufficiency = economyObj?.getDouble("oil_self_sufficiency", 0.0) ?: 0.0,
            armyDivisions = militaryObj?.getInt("army_divisions", 20) ?: 20,
            navyFleets = militaryObj?.getInt("navy_fleets", 10) ?: 10,
            airWings = militaryObj?.getInt("air_wings", 15) ?: 15,
            specialForces = militaryObj?.getInt("special_forces", 3) ?: 3,
            cyberCapacity = militaryObj?.getInt("cyber_capacity", 1) ?: 1,
            supplyLevel = militaryObj?.getDouble("supply_level", 85.0) ?: 85.0,
            stability = domesticObj?.getDouble("stability", 75.0) ?: 75.0,
            publicOpinion = domesticObj?.getDouble("public_opinion", 60.0) ?: 60.0,
            policyFocus = domesticObj?.getString("policy_focus", "") ?: "",
            oppositionStrength = domesticObj?.getDouble("opposition_strength", 30.0) ?: 30.0,
            techTier = techObj?.getInt("tier", 1) ?: 1,
            activeProjects = startingProjects,
            unlockedTechs = techObj?.getStringList("unlocked") ?: emptyList(),
            intelligenceTier = intelObj?.getInt("tier", 1) ?: 1,
            activeOperations = activeOps,
            allies = diplomacyObj?.getStringList("allies") ?: emptyList(),
            enemies = diplomacyObj?.getStringList("enemies") ?: emptyList(),
            relations = diplomacyObj?.getDoubleMap("relations") ?: emptyMap(),
            cabinet = root.getArray("cabinet")?.elements.orEmpty().mapNotNull { el ->
                el.asObject()?.let { m ->
                    CabinetMemberDefinition(
                        ministryKey = m.getString("ministry_key"),
                        ministryTitle = m.getString("ministry_title"),
                        ministerName = m.getString("minister_name"),
                        quote = m.getString("quote"),
                        loyalty = m.getInt("loyalty", 80),
                        stance = m.getString("stance"),
                        personaSeed = m.getString("persona_seed", "[SEED:P1_CYNIC]")
                    )
                }
            }.filter { it.ministryKey.isNotBlank() }
        )
    }

    fun createSimulationState(nationId: String, customDir: File? = null): SimulationState {
        val iso = nationId.trim().uppercase()
        val def = loadNationDefinition(iso, customDir)
        val macro = NationMacroeconomicTable.getBaseline(iso)

        val gdp = macro.gdp
        val debt = macro.debt
        val potentialGdp = gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER
        val money = def.money

        val turn = (def.year - 2000) * 12 + def.month
        // JSON inflation is always percent (CHN 0.4 -> 0.004, JPN -0.7 -> -0.007)
        val inflation = def.inflation / 100.0
        val unemployment = def.unemployment
        val stability = def.stability.coerceIn(0.0, 100.0)
        val publicOpinion = def.publicOpinion.coerceIn(0.0, 100.0)
        val supplyLevel = def.supplyLevel.coerceIn(0.0, 100.0)
        val techTier = def.techTier
        // The engine raises techTier to the starting techs' highest tier on turn 1; that tier is the growth baseline.
        val startTechTier = max(techTier, TechModifierPipeline.aggregateModifiers(IronMillenniumEngine.initialTechsFor(iso)).highestTier.level)
        val unlockedTechs = max(1, def.unlockedTechs.size)
        val alliesCount = def.allies.size

        val bilateralRelations = if (def.relations.isNotEmpty()) {
            val allyRelations = def.relations.filterKeys { it in def.allies }
            if (allyRelations.isNotEmpty()) {
                allyRelations.values.average()
            } else {
                def.relations.values.average()
            }
        } else {
            65.0
        }

        // 12-archetype normalized military forces
        val forcesMap = NationOrderOfBattleTable.getOrderOfBattle(iso).toMutableMap()

        // Stockpile & production scaling
        val gdpScale = gdp / 570_000_000_000.0
        val oilRatio = def.oilResource / 65.0
        val steelRatio = def.steelResource / 120.0
        val rareRatio = def.rareEarthResource / 15.0
        val elecRatio = def.electronicsResource / 60.0

        val stockpiles: MutableMap<String, Double>
        val baseProduction: MutableMap<String, Double>
        // Oil output is the 2000 production/consumption ratio of the engine's T1 demand (civilian + unit upkeep).
        val t1OilDemand = 0.12 * gdp / 12.0 / 1e9 +
            forcesMap.entries.sumOf { (code, count) -> (UnitRegistry.REGISTRY[code]?.oilUpkeep ?: 0.0) * count }
        val oilProduction = def.oilSelfSufficiency * t1OilDemand

        if (iso == "KOR") {
            stockpiles = mutableMapOf(
                "oil" to 1200.0,
                "steel" to 400.0,
                "rare_earth" to 100.0,
                "electronics" to 200.0
            )
            baseProduction = mutableMapOf(
                "oil" to oilProduction,
                "steel" to 30.0,
                "rare_earth" to 0.2,
                "electronics" to 25.0
            )
        } else {
            val gdpRoot = sqrt(gdpScale)
            stockpiles = mutableMapOf(
                "oil" to (1200.0 * oilRatio * gdpRoot).coerceAtLeast(300.0),
                "steel" to (400.0 * steelRatio * gdpRoot).coerceAtLeast(200.0),
                "rare_earth" to (100.0 * rareRatio * gdpRoot).coerceAtLeast(50.0),
                "electronics" to (200.0 * elecRatio * gdpRoot).coerceAtLeast(100.0)
            )
            baseProduction = mutableMapOf(
                "oil" to oilProduction,
                "steel" to (30.0 * steelRatio * gdpScale).coerceAtLeast(5.0),
                "rare_earth" to (0.2 * rareRatio * gdpScale).coerceAtLeast(0.1),
                "electronics" to (25.0 * elecRatio * gdpScale).coerceAtLeast(5.0)
            )
        }

        return SimulationState(
            turn = turn,
            gdp = gdp,
            potentialGdp = potentialGdp,
            debt = debt,
            money = money,
            taxRate = 0.22,
            unemployment = unemployment,
            inflation = inflation,
            stability = stability,
            publicOpinion = publicOpinion,
            supplyLevel = supplyLevel,
            techTier = techTier,
            startTechTier = startTechTier,
            corruptionTier = 1,
            industrialTier = if (gdpScale >= 2.0) 4 else 3,
            isAtWar = false,
            warMonths = 0,
            armisticePressure = 0.0,
            totalCasualties = 0,
            victories = 0,
            defeats = 0,
            alliesCount = alliesCount,
            bilateralRelations = bilateralRelations,
            riotsCount = 0,
            unlockedTechs = unlockedTechs,
            coercionEvents = 0,
            borderProvocations = 0,
            tradeExtortions = 0,
            alliesLost = 0,
            tributePaid = 0.0,
            deterrenceGapMonths = 0,
            severeGapMonths = 0,
            forces = forcesMap,
            stockpiles = stockpiles,
            baseProduction = baseProduction,
            nationIso = iso,
            baseGrowth = macro.baseGrowth,
            // The start rate is the natural rate, so no nation opens with a standing unemployment drag on opinion.
            naturalUnemployment = unemployment,
            // JSON trade_balance is a monthly national trade flow; the treasury captures a fixed share of it
            baseTradeBalanceMonthly = def.tradeBalance * SimulationConstants.BASE_TRADE_JSON_SCALE,
            tradeExposure = def.tradeExposure,
            government = def.government
        )
    }

    private fun getFallbackNationSummaries(): List<NationSummary> = listOf(
        NationSummary("KOR", "대한민국", "김대중", Government.DEMOCRACY, "보통", "KOR.json", "외환위기 극복 중, IT/반도체/조선 도약기.", 5.4, 28, 75.0, 85_000_000_000.0),
        NationSummary("USA", "미국", "빌 클린턴", Government.DEMOCRACY, "매우 쉬움", "USA.json", "냉전 승리 후 초강대국, 닷컴 붐의 정점.", 4.1, 32, 88.0, 350_000_000_000.0),
        NationSummary("CHN", "중국", "장쩌민", Government.ONE_PARTY, "쉬움", "CHN.json", "개혁개방 가속화 및 WTO 가입 목전.", 8.5, 75, 78.0, 160_000_000_000.0),
        NationSummary("RUS", "러시아", "블라디미르 푸틴 (대행)", Government.AUTHORITARIAN, "어려움", "RUS.json", "소련 붕괴 후 모라토리엄 및 체첸 전쟁의 혼란.", 6.4, 45, 58.0, 25_000_000_000.0),
        NationSummary("JPN", "일본", "오부치 게이조", Government.DEMOCRACY, "보통", "JPN.json", "세계 2위 경제대국이나 잃어버린 10년의 늪.", 1.0, 15, 85.0, 280_000_000_000.0),
        NationSummary("DEU", "독일", "게르하르트 슈뢰더", Government.DEMOCRACY, "보통", "DEU.json", "통일 후 유럽 경제의 엔진.", 3.0, 18, 82.0, 120_000_000_000.0),
        NationSummary("GBR", "영국", "토니 블레어", Government.DEMOCRACY, "보통", "GBR.json", "'신노동당 제3의 길', 미국과의 특별한 동맹.", 3.8, 14, 84.0, 110_000_000_000.0),
        NationSummary("FRA", "프랑스", "자크 시라크", Government.DEMOCRACY, "보통", "FRA.json", "독자적 외교노선(골리즘), 강력한 핵전력.", 3.9, 16, 80.0, 115_000_000_000.0),
        NationSummary("IND", "인도", "아탈 비하리 바지파이", Government.DEMOCRACY, "어려움", "IND.json", "거대한 인구와 IT 소프트웨어 성장 잠재력.", 6.5, 38, 68.0, 38_000_000_000.0),
        NationSummary("BRA", "브라질", "페르난두 엔히키 카르도주", Government.DEMOCRACY, "어려움", "BRA.json", "남미 최대 강국, 헤알화 안정화 성공.", 4.3, 12, 70.0, 32_000_000_000.0)
    )
}
