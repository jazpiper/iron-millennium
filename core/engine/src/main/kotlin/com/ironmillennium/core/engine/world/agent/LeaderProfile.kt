package com.ironmillennium.core.engine.world.agent

import com.ironmillennium.core.engine.world.NationId

/**
 * Historical or dynamic leader profile governing major nation utility decisions.
 */
data class LeaderProfile(
    val nation: NationId,
    val name: String,
    val turnRange: IntRange,
    val personality: PersonalityVector,
    val goals: List<StrategicGoal>,
    val personaSeed: String,
    val isDemocracy: Boolean = true
) {
    val utilityWeights: UtilityWeights get() = personality.toUtilityWeights(isDemocracy)
}

/**
 * 2000-2009 historical leader timeline matrix for the 10 major nations.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §2.2
 */
object LeaderProfileCatalog {

    val PROFILES: List<LeaderProfile> = listOf(
        // USA
        LeaderProfile(
            nation = NationId.USA,
            name = "빌 클린턴 (Bill Clinton)",
            turnRange = 1..12,
            personality = PersonalityVector(aggression = 0.45, riskTolerance = 0.45, multilateralism = 0.70, econPriority = 0.65, treatyFidelity = 0.75, opportunism = 0.30, prestige = 0.80),
            goals = listOf(StrategicGoal.GLOBAL_PRIMACY, StrategicGoal.NONPROLIFERATION, StrategicGoal.FREE_TRADE),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.USA,
            name = "조지 W. 부시 (George W. Bush)",
            turnRange = 13..108,
            personality = PersonalityVector(aggression = 0.75, riskTolerance = 0.65, multilateralism = 0.30, econPriority = 0.45, treatyFidelity = 0.55, opportunism = 0.40, prestige = 0.90),
            goals = listOf(StrategicGoal.COUNTER_TERROR, StrategicGoal.NONPROLIFERATION, StrategicGoal.GLOBAL_PRIMACY, StrategicGoal.REGIME_CHANGE_IRQ),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.USA,
            name = "버락 오바마 (Barack Obama)",
            turnRange = 109..120,
            personality = PersonalityVector(aggression = 0.40, riskTolerance = 0.35, multilateralism = 0.80, econPriority = 0.80, treatyFidelity = 0.75, opportunism = 0.25, prestige = 0.75),
            goals = listOf(StrategicGoal.ECON_RECOVERY, StrategicGoal.MULTILATERAL_RESET, StrategicGoal.NONPROLIFERATION),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),

        // CHN
        LeaderProfile(
            nation = NationId.CHN,
            name = "장쩌민 (Jiang Zemin)",
            turnRange = 1..34,
            personality = PersonalityVector(aggression = 0.35, riskTolerance = 0.25, multilateralism = 0.40, econPriority = 0.90, treatyFidelity = 0.60, opportunism = 0.45, prestige = 0.60),
            goals = listOf(StrategicGoal.ECON_RISE, StrategicGoal.WTO_ACCESSION, StrategicGoal.TAIWAN_DETERRENCE),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = false
        ),
        LeaderProfile(
            nation = NationId.CHN,
            name = "후진타오 (Hu Jintao)",
            turnRange = 35..120,
            personality = PersonalityVector(aggression = 0.30, riskTolerance = 0.20, multilateralism = 0.55, econPriority = 0.90, treatyFidelity = 0.65, opportunism = 0.40, prestige = 0.65),
            goals = listOf(StrategicGoal.PEACEFUL_RISE, StrategicGoal.RESOURCE_SECURITY, StrategicGoal.TAIWAN_DETERRENCE, StrategicGoal.PENINSULA_STABILITY),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = false
        ),

        // RUS
        LeaderProfile(
            nation = NationId.RUS,
            name = "블라디미르 푸틴 (Vladimir Putin)",
            turnRange = 1..100,
            personality = PersonalityVector(aggression = 0.70, riskTolerance = 0.60, multilateralism = 0.30, econPriority = 0.55, treatyFidelity = 0.40, opportunism = 0.75, prestige = 0.85),
            goals = listOf(StrategicGoal.NEAR_ABROAD, StrategicGoal.ENERGY_LEVERAGE, StrategicGoal.ANTI_NATO_EXPANSION),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = false
        ),
        LeaderProfile(
            nation = NationId.RUS,
            name = "드미트리 메드베데프 / 푸틴 (Dmitry Medvedev)",
            turnRange = 101..120,
            personality = PersonalityVector(aggression = 0.60, riskTolerance = 0.55, multilateralism = 0.40, econPriority = 0.65, treatyFidelity = 0.45, opportunism = 0.65, prestige = 0.85),
            goals = listOf(StrategicGoal.NEAR_ABROAD, StrategicGoal.ENERGY_LEVERAGE, StrategicGoal.MODERNIZATION),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = false
        ),

        // JPN
        LeaderProfile(
            nation = NationId.JPN,
            name = "오부치 게이조 / 모리 요시로 (Obuchi / Mori)",
            turnRange = 1..15,
            personality = PersonalityVector(aggression = 0.15, riskTolerance = 0.15, multilateralism = 0.70, econPriority = 0.85, treatyFidelity = 0.85, opportunism = 0.15, prestige = 0.40),
            goals = listOf(StrategicGoal.ECON_RECOVERY, StrategicGoal.US_ALLIANCE),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.JPN,
            name = "고이즈미 준이치로 (Koizumi Junichiro)",
            turnRange = 16..80,
            personality = PersonalityVector(aggression = 0.30, riskTolerance = 0.45, multilateralism = 0.45, econPriority = 0.70, treatyFidelity = 0.85, opportunism = 0.25, prestige = 0.55),
            goals = listOf(StrategicGoal.US_ALLIANCE, StrategicGoal.ABDUCTEE_ISSUE, StrategicGoal.STRUCTURAL_REFORM),
            personaSeed = "[SEED:P1_CYNIC]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.JPN,
            name = "아베 / 후쿠다 / 아소 (Abe / Fukuda / Aso)",
            turnRange = 81..116,
            personality = PersonalityVector(aggression = 0.40, riskTolerance = 0.40, multilateralism = 0.50, econPriority = 0.65, treatyFidelity = 0.85, opportunism = 0.20, prestige = 0.65),
            goals = listOf(StrategicGoal.US_ALLIANCE, StrategicGoal.NORMAL_NATION, StrategicGoal.ABDUCTEE_ISSUE),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.JPN,
            name = "하토야마 유키오 (Hatoyama Yukio)",
            turnRange = 117..120,
            personality = PersonalityVector(aggression = 0.10, riskTolerance = 0.35, multilateralism = 0.80, econPriority = 0.75, treatyFidelity = 0.70, opportunism = 0.20, prestige = 0.45),
            goals = listOf(StrategicGoal.ASIA_COMMUNITY, StrategicGoal.ECON_RECOVERY),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),

        // DEU
        LeaderProfile(
            nation = NationId.DEU,
            name = "게르하르트 슈뢰더 (Gerhard Schroeder)",
            turnRange = 1..70,
            personality = PersonalityVector(aggression = 0.15, riskTolerance = 0.30, multilateralism = 0.75, econPriority = 0.80, treatyFidelity = 0.70, opportunism = 0.35, prestige = 0.50),
            goals = listOf(StrategicGoal.EU_INTEGRATION, StrategicGoal.RUS_ENERGY_PARTNERSHIP, StrategicGoal.AVOID_WAR),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.DEU,
            name = "앙겔라 메르켈 (Angela Merkel)",
            turnRange = 71..120,
            personality = PersonalityVector(aggression = 0.15, riskTolerance = 0.20, multilateralism = 0.85, econPriority = 0.85, treatyFidelity = 0.85, opportunism = 0.20, prestige = 0.55),
            goals = listOf(StrategicGoal.EU_INTEGRATION, StrategicGoal.TRANSATLANTIC_REPAIR, StrategicGoal.FISCAL_DISCIPLINE),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = true
        ),

        // GBR
        LeaderProfile(
            nation = NationId.GBR,
            name = "토니 블레어 (Tony Blair)",
            turnRange = 1..89,
            personality = PersonalityVector(aggression = 0.55, riskTolerance = 0.55, multilateralism = 0.60, econPriority = 0.60, treatyFidelity = 0.85, opportunism = 0.25, prestige = 0.70),
            goals = listOf(StrategicGoal.SPECIAL_RELATIONSHIP, StrategicGoal.LIBERAL_INTERVENTION, StrategicGoal.COUNTER_TERROR),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.GBR,
            name = "고든 브라운 (Gordon Brown)",
            turnRange = 90..120,
            personality = PersonalityVector(aggression = 0.35, riskTolerance = 0.30, multilateralism = 0.70, econPriority = 0.85, treatyFidelity = 0.80, opportunism = 0.20, prestige = 0.55),
            goals = listOf(StrategicGoal.FINANCIAL_STABILITY, StrategicGoal.SPECIAL_RELATIONSHIP),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = true
        ),

        // FRA
        LeaderProfile(
            nation = NationId.FRA,
            name = "자크 시라크 (Jacques Chirac)",
            turnRange = 1..88,
            personality = PersonalityVector(aggression = 0.35, riskTolerance = 0.40, multilateralism = 0.80, econPriority = 0.60, treatyFidelity = 0.70, opportunism = 0.40, prestige = 0.85),
            goals = listOf(StrategicGoal.MULTIPOLARITY, StrategicGoal.UN_PRIMACY, StrategicGoal.AFRICA_INFLUENCE),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.FRA,
            name = "니콜라 사르코지 (Nicolas Sarkozy)",
            turnRange = 89..120,
            personality = PersonalityVector(aggression = 0.45, riskTolerance = 0.55, multilateralism = 0.70, econPriority = 0.65, treatyFidelity = 0.70, opportunism = 0.45, prestige = 0.85),
            goals = listOf(StrategicGoal.ATLANTICIST_RETURN, StrategicGoal.MEDIATION_PRESTIGE, StrategicGoal.EU_INTEGRATION),
            personaSeed = "[SEED:P1_CYNIC]",
            isDemocracy = true
        ),

        // IND
        LeaderProfile(
            nation = NationId.IND,
            name = "아탈 비하리 바지파이 (Atal Bihari Vajpayee)",
            turnRange = 1..52,
            personality = PersonalityVector(aggression = 0.45, riskTolerance = 0.50, multilateralism = 0.45, econPriority = 0.70, treatyFidelity = 0.70, opportunism = 0.40, prestige = 0.65),
            goals = listOf(StrategicGoal.KASHMIR_SECURITY, StrategicGoal.NUCLEAR_LEGITIMACY, StrategicGoal.US_RAPPROCHEMENT),
            personaSeed = "[SEED:P2_HAWK]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.IND,
            name = "만모한 싱 (Manmohan Singh)",
            turnRange = 53..120,
            personality = PersonalityVector(aggression = 0.25, riskTolerance = 0.25, multilateralism = 0.60, econPriority = 0.90, treatyFidelity = 0.75, opportunism = 0.30, prestige = 0.60),
            goals = listOf(StrategicGoal.GROWTH, StrategicGoal.CIVIL_NUCLEAR_DEAL, StrategicGoal.STRATEGIC_AUTONOMY),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = true
        ),

        // BRA
        LeaderProfile(
            nation = NationId.BRA,
            name = "페르난두 엔히키 카르도주 (F. H. Cardoso)",
            turnRange = 1..36,
            personality = PersonalityVector(aggression = 0.10, riskTolerance = 0.20, multilateralism = 0.70, econPriority = 0.90, treatyFidelity = 0.80, opportunism = 0.20, prestige = 0.40),
            goals = listOf(StrategicGoal.CURRENCY_STABILITY, StrategicGoal.MERCOSUR),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.BRA,
            name = "루이스 이나시우 룰라 다 시우바 (Lula da Silva)",
            turnRange = 37..120,
            personality = PersonalityVector(aggression = 0.10, riskTolerance = 0.35, multilateralism = 0.85, econPriority = 0.85, treatyFidelity = 0.70, opportunism = 0.30, prestige = 0.70),
            goals = listOf(StrategicGoal.SOUTH_SOUTH, StrategicGoal.UNSC_SEAT, StrategicGoal.BRIC_BLOC),
            personaSeed = "[SEED:P4_RADICAL]",
            isDemocracy = true
        ),

        // KOR (NPC fallback)
        LeaderProfile(
            nation = NationId.KOR,
            name = "김대중 (Kim Dae-jung)",
            turnRange = 1..37,
            personality = PersonalityVector(aggression = 0.10, riskTolerance = 0.35, multilateralism = 0.60, econPriority = 0.80, treatyFidelity = 0.80, opportunism = 0.20, prestige = 0.40),
            goals = listOf(StrategicGoal.SUNSHINE_ENGAGEMENT, StrategicGoal.IMF_RECOVERY, StrategicGoal.US_ALLIANCE),
            personaSeed = "[SEED:P3_DIPLOMAT]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.KOR,
            name = "노무현 (Roh Moo-hyun)",
            turnRange = 38..97,
            personality = PersonalityVector(aggression = 0.15, riskTolerance = 0.40, multilateralism = 0.55, econPriority = 0.75, treatyFidelity = 0.70, opportunism = 0.30, prestige = 0.50),
            goals = listOf(StrategicGoal.BALANCER_ROLE, StrategicGoal.OPCON_TRANSFER, StrategicGoal.PENINSULA_STABILITY),
            personaSeed = "[SEED:P4_RADICAL]",
            isDemocracy = true
        ),
        LeaderProfile(
            nation = NationId.KOR,
            name = "이명박 (Lee Myung-bak)",
            turnRange = 98..120,
            personality = PersonalityVector(aggression = 0.25, riskTolerance = 0.30, multilateralism = 0.55, econPriority = 0.90, treatyFidelity = 0.85, opportunism = 0.20, prestige = 0.55),
            goals = listOf(StrategicGoal.US_ALLIANCE, StrategicGoal.GLOBAL_KOREA, StrategicGoal.GROWTH),
            personaSeed = "[SEED:P5_TECHNOCRAT]",
            isDemocracy = true
        )
    )

    /** Historical leader at [turn]; null past the 2009 timeline, where rulers come from [LeaderSuccession]. */
    fun historicalProfile(nation: NationId, turn: Int): LeaderProfile? =
        PROFILES.firstOrNull { it.nation == nation && turn.coerceAtLeast(1) in it.turnRange }

    /** [historicalProfile], else the nation's last historical leader (the government handed over at T121). */
    fun getProfile(nation: NationId, turn: Int): LeaderProfile {
        return historicalProfile(nation, turn)
            ?: PROFILES.lastOrNull { it.nation == nation }
            ?: LeaderProfile(
                nation = nation,
                name = "${nation.name} 국가원수",
                turnRange = 1..120,
                personality = PersonalityVector(0.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5),
                goals = emptyList(),
                personaSeed = "[SEED:P1_CYNIC]",
                isDemocracy = true
            )
    }
}
