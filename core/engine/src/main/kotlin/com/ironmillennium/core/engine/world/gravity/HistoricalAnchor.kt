package com.ironmillennium.core.engine.world.gravity

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.Region
import kotlin.math.max
import kotlin.math.min

/**
 * Historical anchor tracking major geopolitical milestones in the 2000-2009 timeline.
 */
data class HistoricalAnchor(
    val id: String,
    val description: String,
    val actors: Set<NationId>,
    val target: NationId?,
    val action: ActionKey,
    val window: IntRange,
    val strength: Double,
    val region: Region,
    val isAlternative: Boolean = false,
    val isDerailed: Boolean = false,
    val isExecuted: Boolean = false
) {
    /**
     * Temporal ramp function:
     * t < start - 4 -> 0.0
     * start - 4 <= t < start -> 0.20 * (t - (start - 4))
     * start <= t <= end -> 1.0
     * t > end -> 0.0
     */
    fun ramp(turn: Int): Double {
        val start = window.first
        val end = window.last
        return when {
            turn < start - 4 -> 0.0
            turn < start -> (0.20 * (turn - (start - 4))).coerceIn(0.0, 1.0)
            turn <= end -> 1.0
            else -> 0.0
        }
    }

    /**
     * Anchor matching function H_k(a):
     * Evaluates alignment between candidate action and this anchor.
     */
    fun match(actionCandidate: CandidateAction, actor: NationId, turn: Int): Double {
        if (!actors.contains(actor)) return 0.0
        val r = ramp(turn)
        if (r <= 0.0) return 0.0

        val baseScore = when {
            actionCandidate.key == action && (target == null || actionCandidate.target == target) -> 1.0
            actionCandidate.target == target && isSameDirection(actionCandidate.key, action) -> 0.3
            actionCandidate.target == target && isOppositeDirection(actionCandidate.key, action) -> -0.5
            else -> 0.0
        }
        return r * baseScore
    }

    private fun isSameDirection(a: ActionKey, targetAction: ActionKey): Boolean {
        val pressureActions = setOf(
            ActionKey.SUSPEND_AID, ActionKey.SANCTIONS_TARGETED, ActionKey.SANCTIONS_COMPREHENSIVE,
            ActionKey.DENOUNCE, ActionKey.EXPEL_DIPLOMATS, ActionKey.EMBARGO_RESOURCE, ActionKey.DECLARE_WAR
        )
        val engagementActions = setOf(
            ActionKey.ENVOY, ActionKey.SUMMIT, ActionKey.ECONOMIC_AID, ActionKey.HOST_MULTILATERAL_TALKS,
            ActionKey.FTA, ActionKey.CURRENCY_SWAP, ActionKey.CIVIL_NUCLEAR_TREATY
        )
        return (a in pressureActions && targetAction in pressureActions) ||
                (a in engagementActions && targetAction in engagementActions)
    }

    private fun isOppositeDirection(a: ActionKey, targetAction: ActionKey): Boolean {
        val pressureActions = setOf(
            ActionKey.SUSPEND_AID, ActionKey.SANCTIONS_TARGETED, ActionKey.SANCTIONS_COMPREHENSIVE,
            ActionKey.DENOUNCE, ActionKey.EXPEL_DIPLOMATS, ActionKey.EMBARGO_RESOURCE, ActionKey.DECLARE_WAR
        )
        val engagementActions = setOf(
            ActionKey.ENVOY, ActionKey.SUMMIT, ActionKey.ECONOMIC_AID, ActionKey.HOST_MULTILATERAL_TALKS,
            ActionKey.FTA, ActionKey.CURRENCY_SWAP, ActionKey.CIVIL_NUCLEAR_TREATY
        )
        return (a in pressureActions && targetAction in engagementActions) ||
                (a in engagementActions && targetAction in pressureActions)
    }
}

/**
 * Registry of the 11 canonical historical anchors defined in docs/WORLD_AI_DIPLOMACY_INTEL.md §3.4.
 */
object HistoricalAnchorRegistry {

    val CANONICAL_ANCHORS: List<HistoricalAnchor> by lazy { createAnchors() }

    fun createAnchors(): List<HistoricalAnchor> = listOf(
        HistoricalAnchor(
            id = "ANC_2001_10_AFGHAN_OP",
            description = "미국의 아프가니스탄 침공 및 대테러 전쟁 개시",
            actors = setOf(NationId.USA),
            target = null,
            action = ActionKey.DECLARE_WAR,
            window = 22..24,
            strength = 2.0,
            region = Region.MIDDLE_EAST
        ),
        HistoricalAnchor(
            id = "ANC_2002_10_HEU_CONFRONT",
            description = "미국의 대북 중유 원조 중단 (KEDO 동결)",
            actors = setOf(NationId.USA),
            target = NationId.PRK,
            action = ActionKey.SUSPEND_AID,
            window = 34..35,
            strength = 1.5,
            region = Region.EAST_ASIA
        ),
        HistoricalAnchor(
            id = "ANC_2003_02_UN_IRAQ_OPPOSE",
            description = "프랑스, 독일, 러시아의 UN 안보리 대이라크 무력 사용 반대",
            actors = setOf(NationId.FRA, NationId.DEU, NationId.RUS),
            target = NationId.IRQ,
            action = ActionKey.UN_VOTE,
            window = 37..39,
            strength = 1.2,
            region = Region.EUROPE
        ),
        HistoricalAnchor(
            id = "ANC_2003_03_IRAQ_INVASION",
            description = "미국 및 영국의 이라크 침공 (이라크 전쟁 개전)",
            actors = setOf(NationId.USA, NationId.GBR),
            target = NationId.IRQ,
            action = ActionKey.DECLARE_WAR,
            window = 38..41,
            strength = 2.0,
            region = Region.MIDDLE_EAST
        ),
        HistoricalAnchor(
            id = "ANC_2003_08_SIX_PARTY",
            description = "중국 주최 제1차 베이징 6자회담 개최",
            actors = setOf(NationId.CHN),
            target = null,
            action = ActionKey.HOST_MULTILATERAL_TALKS,
            window = 40..44,
            strength = 1.0,
            region = Region.EAST_ASIA
        ),
        HistoricalAnchor(
            id = "ANC_2005_04_JPN_UNSC_BID",
            description = "일본(G4: 일·독·인·브)의 UN 안보리 개혁 및 상임이사국 진출 추진",
            actors = setOf(NationId.JPN, NationId.DEU, NationId.IND, NationId.BRA),
            target = null,
            action = ActionKey.UN_REFORM_BID,
            window = 50..56,
            strength = 0.8,
            region = Region.EAST_ASIA
        ),
        HistoricalAnchor(
            id = "ANC_2006_01_GAS_CUTOFF",
            description = "러시아의 대우크라이나/EU 천연가스 공급 중단 및 에너지 분쟁",
            actors = setOf(NationId.RUS),
            target = null,
            action = ActionKey.EMBARGO_RESOURCE,
            window = 73..74,
            strength = 1.0,
            region = Region.EUROPE
        ),
        HistoricalAnchor(
            id = "ANC_2006_10_PRK_TEST_SANCTION",
            description = "북한 1차 핵실험에 대한 UN 안보리 대북 제재 결의안 (1718호)",
            actors = setOf(NationId.USA, NationId.JPN),
            target = NationId.PRK,
            action = ActionKey.UN_RESOLUTION,
            window = 82..84,
            strength = 1.5,
            region = Region.EAST_ASIA
        ),
        HistoricalAnchor(
            id = "ANC_2008_08_GEORGIA_WAR",
            description = "러시아-조지아 5일 전쟁 (남오세티야 분쟁 개입)",
            actors = setOf(NationId.RUS),
            target = NationId.GEO,
            action = ActionKey.DECLARE_WAR,
            window = 103..105,
            strength = 1.8,
            region = Region.EUROPE
        ),
        HistoricalAnchor(
            id = "ANC_2008_10_US_IND_NUCLEAR",
            description = "미국-인도 민간 원자력 협정 공식 서명",
            actors = setOf(NationId.USA, NationId.IND),
            target = NationId.IND,
            action = ActionKey.CIVIL_NUCLEAR_TREATY,
            window = 103..106,
            strength = 1.0,
            region = Region.SOUTH_ASIA
        ),
        HistoricalAnchor(
            id = "ANC_2008_11_G20_SWAP",
            description = "미 연준의 한국 및 브라질과의 300억 달러 통화 스와프 체결",
            actors = setOf(NationId.USA),
            target = NationId.KOR,
            action = ActionKey.CURRENCY_SWAP,
            window = 106..110,
            strength = 1.2,
            region = Region.AMERICAS
        )
    )
}
