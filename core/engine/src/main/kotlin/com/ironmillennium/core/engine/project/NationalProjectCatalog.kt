package com.ironmillennium.core.engine.project

import com.ironmillennium.core.engine.model.SimulationState
import kotlin.math.max
import kotlin.math.min

object NationalProjectCatalog {

    val PROJ_KFX_STEALTH = CanonicalNationalProject(
        id = "PROJ_KFX_STEALTH",
        name = "차세대 스텔스 전투기 개발 사업 (KF-X / JSF)",
        discipline = ProjectDiscipline.AERO,
        durationMonths = 60,
        monthlyCost = 45_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            combatPowerDelta = 1500.0,
            stabilityDelta = 4.0,
            unlockedUnits = listOf("STEALTH_STRIKE_WING"),
            eventFlag = "flag_proj_stealth_ready",
            description = "Combat Power +1,500, Stability +4.0, unlocks STEALTH_STRIKE_WING production"
        ),
        description = "5세대 독자 스텔스 형상 설계 및 고출력 AESA 레이더 통합 다목적 스텔스기 개발 프로그램"
    )

    val PROJ_BLUEWATER_FLEET = CanonicalNationalProject(
        id = "PROJ_BLUEWATER_FLEET",
        name = "대양해군 전략 기동함대 전력화 사업",
        discipline = ProjectDiscipline.MIL,
        durationMonths = 48,
        monthlyCost = 55_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            combatPowerDelta = 1200.0,
            supplyLevelDelta = 10.0,
            unlockedUnits = listOf("CARRIER_STRIKE_GROUP", "SUBMARINE_SQUADRON"),
            eventFlag = "flag_proj_bluewater_active",
            description = "Combat Power +1,200, Supply Level +10.0, unlocks CARRIER_STRIKE_GROUP & SUBMARINE_SQUADRON"
        ),
        description = "대형 이지스 구축함, 원자력/AIP 공격잠수함 및 경항공모함을 주축으로 하는 원양 기동함대 건조"
    )

    val PROJ_HIGH_SPEED_RAIL = CanonicalNationalProject(
        id = "PROJ_HIGH_SPEED_RAIL",
        name = "전국 고속철도망(KTX/Shinkansen/ICE) 인프라 사업",
        discipline = ProjectDiscipline.INFRA,
        durationMonths = 36,
        monthlyCost = 35_000_000.0,
        requiredTier = 1,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            gdpGrowthAnnualDelta = 0.004,
            publicOpinionDelta = 8.0,
            stabilityDelta = 5.0,
            eventFlag = "flag_proj_hsr_completed",
            description = "Annual GDP Growth +0.4%p, Public Opinion +8.0, Stability +5.0"
        ),
        description = "전국 주요 거점을 2시간대로 연결하는 고속 간선철도망 인프라 구축 및 물류 혁신"
    )

    val PROJ_BROADBAND_GRID = CanonicalNationalProject(
        id = "PROJ_BROADBAND_GRID",
        name = "전국 초고속 광대역 인터넷망 (CDMA/Gigabit) 확충",
        discipline = ProjectDiscipline.IT,
        durationMonths = 24,
        monthlyCost = 25_000_000.0,
        requiredTier = 1,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            gdpGrowthAnnualDelta = 0.006,
            unlockedTechsDelta = 1,
            eventFlag = "flag_proj_broadband_online",
            description = "Annual GDP Growth +0.6%p, Unlocked Techs +1"
        ),
        description = "전국 광케이블 백본망 및 3G/CDMA2000 무선 통신망 보급을 통한 IT 벤처 신경제 생태계 완성"
    )

    val PROJ_SPACE_LAUNCH_SATELLITE = CanonicalNationalProject(
        id = "PROJ_SPACE_LAUNCH_SATELLITE",
        name = "국가 우주 발사체 및 군용 정찰위성망 사업",
        discipline = ProjectDiscipline.AERO,
        durationMonths = 48,
        monthlyCost = 40_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            deterrenceRatioDelta = 0.20,
            combatPowerDelta = 600.0,
            eventFlag = "flag_proj_recon_sat_active",
            description = "Deterrence Ratio +0.20, Combat Power +600, Military Reconnaissance Satellites deployed"
        ),
        description = "독자적인 저궤도 정찰위성 발사 능력 및 액체/고체 연료 우주로켓 발사체 플랫폼 확보"
    )

    val PROJ_DEEPWATER_RESERVE = CanonicalNationalProject(
        id = "PROJ_DEEPWATER_RESERVE",
        name = "심해 유전 탐사 및 전략 비축유 인프라 사업",
        discipline = ProjectDiscipline.ENERGY,
        durationMonths = 36,
        monthlyCost = 30_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            baseOilProductionDelta = 1.5,
            oilStockpileDelta = 5000.0,
            stabilityDelta = 3.0,
            eventFlag = "flag_proj_oil_security",
            description = "Base Oil Production +1.5, Oil Stockpile capacity +5,000, Stability +3.0"
        ),
        description = "대륙붕 심해 유전 시추 기술 및 90일분 이상을 보관할 수 있는 지하 원유 전략비축기지 확충"
    )

    val PROJ_THEATER_BMD = CanonicalNationalProject(
        id = "PROJ_THEATER_BMD",
        name = "국가 통합 탄도미사일 요격망(BMD) 구축 사업",
        discipline = ProjectDiscipline.MIL,
        durationMonths = 40,
        monthlyCost = 50_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            deterrenceRatioDelta = 0.25,
            publicOpinionDelta = 6.0,
            bonusUnits = mapOf("BMD_AIR_DEFENSE_BGD" to 2),
            eventFlag = "flag_proj_bmd_shield",
            description = "Deterrence Ratio +0.25, Public Opinion +6.0, +2 BMD Brigades deployed"
        ),
        description = "다층 탄도탄 요격 시스템(패트리어트 PAC-3/이지스 SM-3) 및 조기경보 탄도탄 레이더 실전배치"
    )

    val PROJ_CYBER_C4ISR = CanonicalNationalProject(
        id = "PROJ_CYBER_C4ISR",
        name = "국가 사이버 사령부 및 C4ISR 전장망 사업",
        discipline = ProjectDiscipline.IT,
        durationMonths = 30,
        monthlyCost = 28_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            cyberTierDelta = 1,
            combatPowerDelta = 500.0,
            bonusUnits = mapOf("CYBER_OFFENSIVE_UNIT" to 1),
            eventFlag = "flag_proj_c4isr_net",
            description = "Cyber Capacity Tier +1, Combat Power +500, Coercion resistance +15%"
        ),
        description = "지휘·통제·통신·컴퓨터 및 정보(C4ISR) 합동 전술 데이터링크와 국가 대사이버전 방호센터 창설"
    )

    val PROJ_SEMICONDUCTOR_FAB = CanonicalNationalProject(
        id = "PROJ_SEMICONDUCTOR_FAB",
        name = "차세대 첨단 반도체 및 나노 신소재 국산화 사업",
        discipline = ProjectDiscipline.MAT,
        durationMonths = 36,
        monthlyCost = 42_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            baseElectronicsProductionDelta = 15.0,
            gdpGrowthAnnualDelta = 0.005,
            unlockedTechsDelta = 1,
            eventFlag = "flag_proj_semi_fab_online",
            description = "Base Electronics Production +15.0, Annual GDP Growth +0.5%p, Unlocked Techs +1"
        ),
        description = "300mm 웨이퍼 차세대 메모리/비메모리 팹 라인 국산화 및 핵심 전자소재 자립도 극대화"
    )

    val PROJ_CLEAN_NUCLEAR_ENERGY = CanonicalNationalProject(
        id = "PROJ_CLEAN_NUCLEAR_ENERGY",
        name = "차세대 청정에너지 및 신형 원전 인프라 사업",
        discipline = ProjectDiscipline.ENERGY,
        durationMonths = 48,
        monthlyCost = 38_000_000.0,
        requiredTier = 2,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            industrialTierDelta = 1,
            stabilityDelta = 4.0,
            annualTradeBalanceDelta = 500_000_000.0,
            eventFlag = "flag_proj_clean_energy",
            description = "Industrial Tier +1, Stability +4.0, Energy savings +$500M/yr"
        ),
        description = "3세대+ 가압경수로(APR1400/EPR) 대용량 원전 건설 및 차세대 청정 수소 에너지 인프라"
    )

    val PROJ_GLOBAL_FINANCIAL_HUB = CanonicalNationalProject(
        id = "PROJ_GLOBAL_FINANCIAL_HUB",
        name = "글로벌 금융 허브 육성 및 외환보유고 다변화",
        discipline = ProjectDiscipline.ECON,
        durationMonths = 24,
        monthlyCost = 20_000_000.0,
        requiredTier = 1,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            annualTradeBalanceDelta = 2_500_000_000.0,
            publicOpinionDelta = 4.0,
            eventFlag = "flag_proj_financial_hub",
            description = "Trade Balance +$2.5B/yr, Foreign reserve diversification"
        ),
        description = "국제 금융 자유화 규제 완화, 다변화된 외환 보유 포트폴리오 및 글로벌 자산운용 허브 도약"
    )

    val PROJ_BIODEFENSE_CDC = CanonicalNationalProject(
        id = "PROJ_BIODEFENSE_CDC",
        name = "질병관리 및 바이오메디컬 비상 방역체계 구축",
        discipline = ProjectDiscipline.SOCIAL,
        durationMonths = 24,
        monthlyCost = 18_000_000.0,
        requiredTier = 1,
        treasuryRefundRate = 0.0,
        politicalPowerRefundRate = 0.50,
        rewards = ProjectRewards(
            stabilityDelta = 6.0,
            publicOpinionDelta = 5.0,
            eventFlag = "flag_proj_cdc_ready",
            description = "Stability +6.0, Public Opinion +5.0, Pandemic casualty reduction -80%"
        ),
        description = "국가 질병관리본부 설립, 감염병 비축 의약품(타미플루/백신) 대량 확보 및 생물방어 긴급방역망"
    )

    private val ALL_PROJECTS: List<CanonicalNationalProject> = listOf(
        PROJ_KFX_STEALTH,
        PROJ_BLUEWATER_FLEET,
        PROJ_HIGH_SPEED_RAIL,
        PROJ_BROADBAND_GRID,
        PROJ_SPACE_LAUNCH_SATELLITE,
        PROJ_DEEPWATER_RESERVE,
        PROJ_THEATER_BMD,
        PROJ_CYBER_C4ISR,
        PROJ_SEMICONDUCTOR_FAB,
        PROJ_CLEAN_NUCLEAR_ENERGY,
        PROJ_GLOBAL_FINANCIAL_HUB,
        PROJ_BIODEFENSE_CDC
    )

    private val PROJECT_MAP: Map<String, CanonicalNationalProject> = ALL_PROJECTS.associateBy { it.id }

    fun getAll(): List<CanonicalNationalProject> = ALL_PROJECTS

    fun getById(id: String): CanonicalNationalProject? = PROJECT_MAP[id]

    fun getByDiscipline(discipline: ProjectDiscipline): List<CanonicalNationalProject> =
        ALL_PROJECTS.filter { it.discipline == discipline }

    fun getAvailableForTier(tier: Int): List<CanonicalNationalProject> =
        ALL_PROJECTS.filter { it.requiredTier <= tier }

    fun applyRewards(
        projectId: String,
        state: SimulationState,
        eventFlags: MutableList<String>? = null
    ): Boolean {
        val proj = getById(projectId) ?: return false
        applyRewards(proj, state, eventFlags)
        return true
    }

    fun applyRewards(
        project: CanonicalNationalProject,
        state: SimulationState,
        eventFlags: MutableList<String>? = null
    ) {
        val r = project.rewards
        state.stability = (state.stability + r.stabilityDelta).coerceIn(0.0, 100.0)
        state.publicOpinion = (state.publicOpinion + r.publicOpinionDelta).coerceIn(0.0, 100.0)
        state.supplyLevel = (state.supplyLevel + r.supplyLevelDelta).coerceIn(0.0, 100.0)
        state.unlockedTechs += r.unlockedTechsDelta
        state.industrialTier += r.industrialTierDelta
        state.bonusGrowthAnnual += r.gdpGrowthAnnualDelta
        state.bonusCombatPower += r.combatPowerDelta
        state.bonusDeterrence += r.deterrenceRatioDelta
        state.bonusTradeMonthly += r.annualTradeBalanceDelta / 12.0
        state.unlockedUnitCodes.addAll(r.unlockedUnits)
        // cyberTierDelta has no SimulationState field to land on yet (cyber capacity lives only in NationDefinition)

        if (r.baseOilProductionDelta != 0.0) {
            val curr = state.baseProduction.getOrDefault("oil", 0.0)
            state.baseProduction["oil"] = curr + r.baseOilProductionDelta
        }

        if (r.baseElectronicsProductionDelta != 0.0) {
            val curr = state.baseProduction.getOrDefault("electronics", 0.0)
            state.baseProduction["electronics"] = curr + r.baseElectronicsProductionDelta
        }

        if (r.oilStockpileDelta != 0.0) {
            val curr = state.stockpiles.getOrDefault("oil", 0.0)
            state.stockpiles["oil"] = curr + r.oilStockpileDelta
        }

        if (r.bonusUnits.isNotEmpty()) {
            r.bonusUnits.forEach { (unitCode, count) ->
                val curr = state.forces.getOrDefault(unitCode, 0)
                state.forces[unitCode] = curr + count
            }
        }

        if (r.eventFlag != null && eventFlags != null && !eventFlags.contains(r.eventFlag)) {
            eventFlags.add(r.eventFlag)
        }
    }
}
