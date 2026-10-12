package com.ironmillennium.core.engine.world.diplomacy

import com.ironmillennium.core.engine.world.ActionKey

data class ActionMetadata(
    val key: ActionKey,
    val name: String,
    val ppCost: Int,
    val moneyCost: Double,
    val duration: Int,
    val baseRelationImpact: Double,
    val defaultThreshold: Double,
    val description: String
)

object DiplomaticActionCatalog {

    val CATALOG: Map<ActionKey, ActionMetadata> = mapOf(
        ActionKey.ENVOY to ActionMetadata(
            key = ActionKey.ENVOY,
            name = "특사 파견",
            ppCost = 10,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = 3.0,
            defaultThreshold = -20.0,
            description = "상대국과의 대화 채널 개설 및 관계 개선"
        ),
        ActionKey.SUMMIT to ActionMetadata(
            key = ActionKey.SUMMIT,
            name = "정상회담 개최",
            ppCost = 25,
            moneyCost = 0.05,
            duration = 1,
            baseRelationImpact = 8.0,
            defaultThreshold = 0.0,
            description = "정상급 회담을 통한 획기적 신뢰 증진"
        ),
        ActionKey.JOINT_STATEMENT to ActionMetadata(
            key = ActionKey.JOINT_STATEMENT,
            name = "공동성명 발표",
            ppCost = 15,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = 4.0,
            defaultThreshold = 10.0,
            description = "외교 안보 정책 공조 및 성명 채택"
        ),
        ActionKey.HOST_MULTILATERAL_TALKS to ActionMetadata(
            key = ActionKey.HOST_MULTILATERAL_TALKS,
            name = "다자회담 주최",
            ppCost = 50,
            moneyCost = 0.10,
            duration = 3,
            baseRelationImpact = 5.0,
            defaultThreshold = 30.0,
            description = "역내 다자 안보 회담 주최 및 중재"
        ),
        ActionKey.NON_AGGRESSION_PACT to ActionMetadata(
            key = ActionKey.NON_AGGRESSION_PACT,
            name = "불가침 조약",
            ppCost = 40,
            moneyCost = 0.0,
            duration = 24,
            baseRelationImpact = 10.0,
            defaultThreshold = 15.0,
            description = "상호 무력 불사용 협정 체결"
        ),
        ActionKey.DEFENSE_PACT to ActionMetadata(
            key = ActionKey.DEFENSE_PACT,
            name = "상호방위조약",
            ppCost = 80,
            moneyCost = 0.0,
            duration = 120,
            baseRelationImpact = 20.0,
            defaultThreshold = 40.0,
            description = "침략 피격 시 자동 군사 개입 동맹"
        ),
        ActionKey.BASING_RIGHTS to ActionMetadata(
            key = ActionKey.BASING_RIGHTS,
            name = "군사기지 사용권",
            ppCost = 50,
            moneyCost = 0.20,
            duration = 36,
            baseRelationImpact = 12.0,
            defaultThreshold = 35.0,
            description = "전구 군사기지 및 항만 사용권 획득"
        ),
        ActionKey.FTA to ActionMetadata(
            key = ActionKey.FTA,
            name = "자유무역협정 (FTA)",
            ppCost = 60,
            moneyCost = 0.0,
            duration = 6,
            baseRelationImpact = 8.0,
            defaultThreshold = 20.0,
            description = "관세 철폐 및 양자 교역 확대"
        ),
        ActionKey.ARMS_SALE to ActionMetadata(
            key = ActionKey.ARMS_SALE,
            name = "무기 판매/구매 계약",
            ppCost = 10,
            moneyCost = 1.0,
            duration = 12,
            baseRelationImpact = 6.0,
            defaultThreshold = 10.0,
            description = "첨단 무기체계 방산 계약"
        ),
        ActionKey.ECONOMIC_AID to ActionMetadata(
            key = ActionKey.ECONOMIC_AID,
            name = "경제 원조",
            ppCost = 5,
            moneyCost = 0.50,
            duration = 1,
            baseRelationImpact = 8.0,
            defaultThreshold = -10.0,
            description = "차관 및 인도적 물자 지원"
        ),
        ActionKey.SUSPEND_AID to ActionMetadata(
            key = ActionKey.SUSPEND_AID,
            name = "원조 중단",
            ppCost = 10,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = -8.0,
            defaultThreshold = 0.0,
            description = "기존 원조 중단 및 강압적 조치"
        ),
        ActionKey.SANCTIONS_TARGETED to ActionMetadata(
            key = ActionKey.SANCTIONS_TARGETED,
            name = "표적 제재",
            ppCost = 30,
            moneyCost = 0.0,
            duration = 12,
            baseRelationImpact = -15.0,
            defaultThreshold = 0.0,
            description = "자산 동결 및 핵심 인사 여행 금지"
        ),
        ActionKey.SANCTIONS_COMPREHENSIVE to ActionMetadata(
            key = ActionKey.SANCTIONS_COMPREHENSIVE,
            name = "포괄 제재",
            ppCost = 60,
            moneyCost = 0.0,
            duration = 12,
            baseRelationImpact = -30.0,
            defaultThreshold = 0.0,
            description = "전면적 통상 금수 조치"
        ),
        ActionKey.EMBARGO_RESOURCE to ActionMetadata(
            key = ActionKey.EMBARGO_RESOURCE,
            name = "전략자원 수출 통제",
            ppCost = 40,
            moneyCost = 0.0,
            duration = 6,
            baseRelationImpact = -25.0,
            defaultThreshold = 0.0,
            description = "원유, 천연가스, 희토류 수출 차단"
        ),
        ActionKey.UN_RESOLUTION to ActionMetadata(
            key = ActionKey.UN_RESOLUTION,
            name = "UN 안보리 결의안 발의",
            ppCost = 30,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = 0.0,
            defaultThreshold = 10.0,
            description = "국제사회 공식 제재 또는 규탄 결의안 상정"
        ),
        ActionKey.DENOUNCE to ActionMetadata(
            key = ActionKey.DENOUNCE,
            name = "공개 비난 성명",
            ppCost = 5,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = -8.0,
            defaultThreshold = 0.0,
            description = "적대적 도발 행위에 대한 공식 규탄"
        ),
        ActionKey.EXPEL_DIPLOMATS to ActionMetadata(
            key = ActionKey.EXPEL_DIPLOMATS,
            name = "외교관 추방",
            ppCost = 10,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = -12.0,
            defaultThreshold = 0.0,
            description = "간첩 혐의 외교관 추방 및 첩보망 삭감"
        ),
        ActionKey.CURRENCY_SWAP to ActionMetadata(
            key = ActionKey.CURRENCY_SWAP,
            name = "통화 스와프 협정",
            ppCost = 40,
            moneyCost = 0.0,
            duration = 12,
            baseRelationImpact = 10.0,
            defaultThreshold = 15.0,
            description = "외환 위기 방어를 위한 중앙은행 간 통화 교환"
        ),
        ActionKey.SECRET_BARGAIN to ActionMetadata(
            key = ActionKey.SECRET_BARGAIN,
            name = "비밀 이면 합의",
            ppCost = 20,
            moneyCost = 0.0,
            duration = 1,
            baseRelationImpact = 10.0,
            defaultThreshold = 25.0,
            description = "제3국 몰래 추진하는 비공개 전략적 거래"
        ),
        ActionKey.WITHDRAW_TREATY to ActionMetadata(
            key = ActionKey.WITHDRAW_TREATY,
            name = "조약 탈퇴 통고",
            ppCost = 10,
            moneyCost = 0.0,
            duration = 6,
            baseRelationImpact = -10.0,
            defaultThreshold = 0.0,
            description = "기존 체결 조약의 일방적 파기 또는 정당한 탈퇴"
        )
    )
}
