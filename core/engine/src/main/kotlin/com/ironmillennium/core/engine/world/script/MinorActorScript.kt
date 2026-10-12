package com.ironmillennium.core.engine.world.script

import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.min

/**
 * State machine catalogs and transition evaluation for the 6 scripted minor actors:
 * PRK, TWN, PAK, IRQ, IRN, GEO.
 * Implements historical gravity probability biasing:
 * p' = min(0.90, p * (1 + G_r))
 * with proportional normalization of the residual across alternative actions.
 */
object MinorActorScript {

    /**
     * Creates standard starting states for all 6 minor actors at Turn 1 (2000.01).
     */
    fun createInitialStates(): Map<NationId, MinorActorState> = mapOf(
        NationId.PRK to MinorActorState(
            id = NationId.PRK,
            stateName = "북한 (조선민주주의인민공화국)",
            currentState = "ENGAGEMENT",
            militaryStrength = 850.0,
            stability = 55.0,
            nuclearStatus = NuclearStage.SUSPECTED,
            eventFlags = setOf("KEDO_ACTIVE", "ARMISTICE_ACTIVE")
        ),
        NationId.TWN to MinorActorState(
            id = NationId.TWN,
            stateName = "대만 (중화민국)",
            currentState = "STATUS_QUO",
            militaryStrength = 600.0,
            stability = 80.0,
            nuclearStatus = NuclearStage.NONE,
            eventFlags = setOf("US_ARMS_BUYER")
        ),
        NationId.PAK to MinorActorState(
            id = NationId.PAK,
            stateName = "파키스탄 이슬람 공화국",
            currentState = "MILITARY_RULE",
            militaryStrength = 950.0,
            stability = 50.0,
            nuclearStatus = NuclearStage.ARSENAL,
            eventFlags = setOf("KASHMIR_DISPUTE")
        ),
        NationId.IRQ to MinorActorState(
            id = NationId.IRQ,
            stateName = "이라크 공화국",
            currentState = "CONTAINED",
            militaryStrength = 700.0,
            stability = 45.0,
            nuclearStatus = NuclearStage.NONE,
            eventFlags = setOf("NO_FLY_ZONE_ACTIVE", "UN_SANCTIONS_ACTIVE")
        ),
        NationId.IRN to MinorActorState(
            id = NationId.IRN,
            stateName = "이란 이슬람 공화국",
            currentState = "REFORMIST_DIALOGUE",
            militaryStrength = 750.0,
            stability = 65.0,
            nuclearStatus = NuclearStage.ENRICHING,
            eventFlags = setOf("EU3_DIALOGUE")
        ),
        NationId.GEO to MinorActorState(
            id = NationId.GEO,
            stateName = "조지아",
            currentState = "STAGNANT_TRANSITION",
            militaryStrength = 150.0,
            stability = 40.0,
            nuclearStatus = NuclearStage.NONE,
            eventFlags = setOf("FROZEN_CONFLICT_OSSETIA")
        )
    )

    /**
     * Evaluates state machine transition for a given minor actor based on geopolitical context.
     */
    fun evaluateTransition(
        actorState: MinorActorState,
        turn: Int,
        bilateralRelations: Map<Pair<NationId, NationId>, Double>,
        hasAidSuspended: Boolean = false,
        sanctionsActive: Boolean = false
    ): MinorActorState {
        val id = actorState.id
        return when (id) {
            NationId.PRK -> evaluatePrkTransition(actorState, turn, bilateralRelations, hasAidSuspended, sanctionsActive)
            NationId.TWN -> evaluateTwnTransition(actorState, turn, bilateralRelations)
            NationId.PAK -> evaluatePakTransition(actorState, turn, bilateralRelations)
            NationId.IRQ -> evaluateIrqTransition(actorState, turn, bilateralRelations)
            NationId.IRN -> evaluateIrnTransition(actorState, turn, bilateralRelations, sanctionsActive)
            NationId.GEO -> evaluateGeoTransition(actorState, turn, bilateralRelations)
            else -> actorState
        }
    }

    private fun getRel(a: NationId, b: NationId, rels: Map<Pair<NationId, NationId>, Double>): Double {
        return rels[a to b] ?: rels[b to a] ?: 0.0
    }

    private fun evaluatePrkTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>,
        hasAidSuspended: Boolean,
        sanctionsActive: Boolean
    ): MinorActorState {
        if (state.stability < 30.0) return state.withState("ISOLATION")

        val rKorPrk = getRel(NationId.KOR, NationId.PRK, rels)
        val rUsaPrk = getRel(NationId.USA, NationId.PRK, rels)

        return when (state.currentState) {
            "ENGAGEMENT" -> {
                if (hasAidSuspended || sanctionsActive || rUsaPrk <= -50.0 || turn >= 34) {
                    state.withState("BRINKMANSHIP")
                } else state.withState("ENGAGEMENT")
            }
            "BRINKMANSHIP" -> {
                if (state.turnsInCurrentState >= 3 && rUsaPrk < -65.0) {
                    state.withState("PROVOCATION")
                } else if (!hasAidSuspended && !sanctionsActive && rKorPrk > -25.0) {
                    state.withState("ENGAGEMENT")
                } else state.withState("BRINKMANSHIP")
            }
            "PROVOCATION" -> {
                if (rUsaPrk > -50.0 && rKorPrk > -30.0) {
                    state.withState("BRINKMANSHIP")
                } else state.withState("PROVOCATION")
            }
            "ISOLATION" -> {
                if (state.stability >= 40.0) state.withState("BRINKMANSHIP") else state.withState("ISOLATION")
            }
            else -> state.withState("BRINKMANSHIP")
        }
    }

    private fun evaluateTwnTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>
    ): MinorActorState {
        val rTwnChn = getRel(NationId.TWN, NationId.CHN, rels)
        return when {
            state.hasFlag("CHN_NAVAL_EXERCISES") -> state.withState("CRISIS_ALERT")
            turn in 40..60 || rTwnChn < -40.0 -> state.withState("INDEPENDENCE_RHETORIC")
            else -> state.withState("STATUS_QUO")
        }
    }

    private fun evaluatePakTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>
    ): MinorActorState {
        if (state.stability < 35.0) return state.withState("DOMESTIC_EMERGENCY")
        val rPakInd = getRel(NationId.PAK, NationId.IND, rels)
        return when {
            rPakInd < -50.0 || turn in 24..36 -> state.withState("KASHMIR_CRISIS")
            else -> state.withState("MILITARY_RULE")
        }
    }

    private fun evaluateIrqTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>
    ): MinorActorState {
        return when {
            turn >= 42 || state.hasFlag("POST_INVASION_OCCUPIED") -> state.withState("INSURGENCY")
            turn in 38..41 -> state.withState("DEFIANCE")
            else -> state.withState("CONTAINED")
        }
    }

    private fun evaluateIrnTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>,
        sanctionsActive: Boolean
    ): MinorActorState {
        return when {
            sanctionsActive || state.hasFlag("UN_SANCTIONS_ACTIVE") -> state.withState("SANCTIONS_RESISTANCE")
            turn >= 67 -> state.withState("HARDLINE_ENRICHMENT")
            else -> state.withState("REFORMIST_DIALOGUE")
        }
    }

    private fun evaluateGeoTransition(
        state: MinorActorState,
        turn: Int,
        rels: Map<Pair<NationId, NationId>, Double>
    ): MinorActorState {
        val rRusGeo = getRel(NationId.RUS, NationId.GEO, rels)
        return when {
            turn in 103..105 || rRusGeo <= -60.0 -> state.withState("CAUCASUS_CRISIS")
            turn >= 47 -> state.withState("PRO_WESTERN_REFORM")
            else -> state.withState("STAGNANT_TRANSITION")
        }
    }

    /**
     * Retrieves the candidate action pool for a minor actor in its current state.
     */
    fun getCandidateActions(state: MinorActorState, turn: Int): List<MinorActionCandidate> {
        return when (state.id) {
            NationId.PRK -> getPrkActions(state.currentState, turn)
            NationId.TWN -> getTwnActions(state.currentState, turn)
            NationId.PAK -> getPakActions(state.currentState, turn)
            NationId.IRQ -> getIrqActions(state.currentState, turn)
            NationId.IRN -> getIrnActions(state.currentState, turn)
            NationId.GEO -> getGeoActions(state.currentState, turn)
            else -> emptyList()
        }
    }

    private fun getPrkActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "ENGAGEMENT" -> listOf(
            MinorActionCandidate("PRK_ECON_COOP", "남북 경제 협력 합의", 0.60, target = NationId.KOR),
            MinorActionCandidate("PRK_BORDER_PROV", "서해 북방한계선 경미한 도발", 0.05, target = NationId.KOR),
            MinorActionCandidate("PRK_INTERNAL_REFORM", "내부 7.1 경제관리개선 조치", 0.35)
        )
        "BRINKMANSHIP" -> listOf(
            MinorActionCandidate("PRK_REACTOR_RESTART", "영변 원자로 재가동 선언", 0.35, isHistoricalAnchorEvent = (turn in 34..40)),
            MinorActionCandidate("PRK_MISSILE_TEST", "탄도 미사일 시험 발사", 0.20),
            MinorActionCandidate("PRK_DEMAND_TALKS", "미국 대상 직접 평화협상 요구", 0.25, target = NationId.USA),
            MinorActionCandidate("PRK_EXPEL_IAEA", "IAEA 사찰단 추방 및 봉인 제거", 0.15, isHistoricalAnchorEvent = (turn in 35..38)),
            MinorActionCandidate("PRK_STANDOFF", "대외 관망 및 군사 대치", 0.05)
        )
        "PROVOCATION" -> {
            val nearNuclearTest = (turn in 80..85)
            val nukeProb = if (nearNuclearTest) 0.30 else 0.10
            listOf(
                MinorActionCandidate("PRK_ARMED_CLASH", "서해/DMZ 무력 충돌 도발", 0.15, target = NationId.KOR),
                MinorActionCandidate("PRK_NUCLEAR_PREP", "지하 핵실험 준비 및 강행", nukeProb, isHistoricalAnchorEvent = nearNuclearTest),
                MinorActionCandidate("PRK_MISSILE_SALVO", "장거리 미사일 연쇄 시험 발사", 0.25),
                MinorActionCandidate("PRK_RHETORICAL_FURY", "강경 성명 및 대남/대미 비난", 0.50 - (nukeProb - 0.10))
            )
        }
        "ISOLATION" -> listOf(
            MinorActionCandidate("PRK_SECURITY_PURGE", "내부 보위부 숙청 및 보안 강화", 0.50),
            MinorActionCandidate("PRK_CLOSE_BORDERS", "국경 봉쇄 및 대외 무역 차단", 0.50)
        )
        else -> listOf(MinorActionCandidate("PRK_STATUS_QUO", "기존 태세 유지", 1.0))
    }

    private fun getTwnActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "STATUS_QUO" -> listOf(
            MinorActionCandidate("TWN_SEMICONDUCTOR_INVEST", "첨단 반도체 파운드리 인프라 투자", 0.50),
            MinorActionCandidate("TWN_AIR_DEFENSE", "방공 레이더망 정비", 0.30),
            MinorActionCandidate("TWN_TRADE_FORUM", "양안 무역 포럼", 0.20, target = NationId.CHN)
        )
        "INDEPENDENCE_RHETORIC" -> listOf(
            MinorActionCandidate("TWN_REFERENDUM_RHETORIC", "국민투표 및 헌정 개정 수사", 0.40),
            MinorActionCandidate("TWN_US_ARMS_LOBBY", "미국산 방어 무기 구매 로비", 0.30, target = NationId.USA),
            MinorActionCandidate("TWN_DIPLOMATIC_PUSH", "국제사회 공식 승인 확대 외교", 0.30)
        )
        "CRISIS_ALERT" -> listOf(
            MinorActionCandidate("TWN_MOBILIZE_AIR", "전투기 비행단 긴급 출격 대기", 0.60),
            MinorActionCandidate("TWN_REQUEST_US_CARRIER", "미 7함대 항모 전단 해협 파견 요청", 0.30, target = NationId.USA),
            MinorActionCandidate("TWN_EMERGENCY_CABINET", "비상 각료회의 소집", 0.10)
        )
        else -> listOf(MinorActionCandidate("TWN_STATUS_QUO", "현상 유지", 1.0))
    }

    private fun getPakActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "MILITARY_RULE" -> listOf(
            MinorActionCandidate("PAK_BORDER_COIN", "국경 부족지역 대테러 소탕 작전", 0.50),
            MinorActionCandidate("PAK_CEASEFIRE_VERIFY", "카슈미르 정전선 감시", 0.30, target = NationId.IND),
            MinorActionCandidate("PAK_NUCLEAR_PARADE", "샤힌 전략 미사일 열병식", 0.20)
        )
        "KASHMIR_CRISIS" -> listOf(
            MinorActionCandidate("PAK_ARTILLERY_DUEL", "통제선(LoC) 포격전 전개", 0.40, target = NationId.IND),
            MinorActionCandidate("PAK_NUCLEAR_ALERT", "핵 투발 부대 경계 격상", 0.25),
            MinorActionCandidate("PAK_MEDIATION_APPEAL", "미국·중국 긴급 중재 호소", 0.35, target = NationId.USA)
        )
        "DOMESTIC_EMERGENCY" -> listOf(
            MinorActionCandidate("PAK_STATE_OF_EMERGENCY", "국가 비상사태 선포", 0.50),
            MinorActionCandidate("PAK_ANTI_CORRUPTION", "부패 척결 재판소 설치", 0.30),
            MinorActionCandidate("PAK_MILITARY_REORG", "군 수뇌부 개편", 0.20)
        )
        else -> listOf(MinorActionCandidate("PAK_STATUS_QUO", "군사 통제 유지", 1.0))
    }

    private fun getIrqActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "CONTAINED" -> listOf(
            MinorActionCandidate("IRQ_OBSTRUCT_UNSCOM", "UN 무기사찰단 접근 방해", 0.40),
            MinorActionCandidate("IRQ_SMUGGLE_OIL", "밀수 유통망을 통한 원유 우회 수출", 0.35),
            MinorActionCandidate("IRQ_PROPAGANDA", "반제국주의 선전전", 0.25)
        )
        "DEFIANCE" -> listOf(
            MinorActionCandidate("IRQ_FULL_MOBILIZATION", "전군 총동원령 선포", 0.70, isHistoricalAnchorEvent = true),
            MinorActionCandidate("IRQ_DISPERSE_GUARD", "공화국 수비대 도시 분산 배치", 0.20),
            MinorActionCandidate("IRQ_PLEA_EUROPE", "프랑스·러시아 긴급 외교 중재 호소", 0.10, target = NationId.FRA)
        )
        "INSURGENCY" -> listOf(
            MinorActionCandidate("IRQ_ASYMMETRIC_IED", "연합군 호송대 매복 및 급조폭발물(IED) 공격", 0.50),
            MinorActionCandidate("IRQ_SECTARIAN_MILITIA", "종파 민병대 무장 봉기", 0.30),
            MinorActionCandidate("IRQ_INFRA_SABOTAGE", "송유관 인프라 파괴 공작", 0.20)
        )
        else -> listOf(MinorActionCandidate("IRQ_STATUS_QUO", "현상 유지", 1.0))
    }

    private fun getIrnActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "REFORMIST_DIALOGUE" -> listOf(
            MinorActionCandidate("IRN_EU3_DIALOGUE", "EU-3(영·프·독)과의 핵 대화 지속", 0.50, target = NationId.FRA),
            MinorActionCandidate("IRN_IAEA_ACCESS", "IAEA 추가의정서 서명 및 사찰 수용", 0.30),
            MinorActionCandidate("IRN_GAS_CONCESSION", "남부 파르스 가스전 개발권 입찰", 0.20)
        )
        "HARDLINE_ENRICHMENT" -> listOf(
            MinorActionCandidate("IRN_NATANZ_CENTRIFUGES", "나탄즈 지하 농축시설 원심분리기 증설", 0.45, isHistoricalAnchorEvent = true),
            MinorActionCandidate("IRN_HORMUZ_WARGAMES", "호르무즈 해협 해군 기동훈련", 0.30),
            MinorActionCandidate("IRN_HOSTILE_RHETORIC", "이스라엘 지도 삭제 등 강경 수사", 0.25)
        )
        "SANCTIONS_RESISTANCE" -> listOf(
            MinorActionCandidate("IRN_BARTER_TRADE", "중국·러시아와 물물교환식 원유 수출", 0.40, target = NationId.CHN),
            MinorActionCandidate("IRN_BUNKER_CONSTRUCTION", "포르도 산악 지하 요새화 가속", 0.35),
            MinorActionCandidate("IRN_PROXY_SUPPORT", "역내 친이란 헤즈볼라/민병대 군사 원조", 0.25)
        )
        else -> listOf(MinorActionCandidate("IRN_STATUS_QUO", "현상 유지", 1.0))
    }

    private fun getGeoActions(currentState: String, turn: Int): List<MinorActionCandidate> = when (currentState) {
        "STAGNANT_TRANSITION" -> listOf(
            MinorActionCandidate("GEO_RUS_PEACEKEEPING", "남오세티야 러시아 평화유지군 용인", 0.50, target = NationId.RUS),
            MinorActionCandidate("GEO_OLIGARCH_TALKS", "국내 올리가르히 권력 배분 협상", 0.30),
            MinorActionCandidate("GEO_WESTERN_APPEAL", "서방 경제 지원 호소", 0.20, target = NationId.USA)
        )
        "PRO_WESTERN_REFORM" -> listOf(
            MinorActionCandidate("GEO_NATO_MAP", "NATO 회원국 행동계획(MAP) 가입 신청", 0.45, isHistoricalAnchorEvent = true),
            MinorActionCandidate("GEO_NATO_REEQUIP", "육군 NATO 표준 무기체계 재무장", 0.35, target = NationId.USA),
            MinorActionCandidate("GEO_ANTI_CORRUPTION", "부패 경찰·관료 전면 숙청", 0.20)
        )
        "CAUCASUS_CRISIS" -> listOf(
            MinorActionCandidate("GEO_TSKHINVALI_OFFENSIVE", "츠힌발리 수복 공세 작전 개시", 0.40, isHistoricalAnchorEvent = true, target = NationId.RUS),
            MinorActionCandidate("GEO_MARTIAL_LAW", "전국 계엄령 선포", 0.30),
            MinorActionCandidate("GEO_EMERGENCY_APPEAL", "미국 및 EU 긴급 군사 개입 호소", 0.30, target = NationId.USA)
        )
        else -> listOf(MinorActionCandidate("GEO_STATUS_QUO", "현상 유지", 1.0))
    }

    /**
     * Biases action candidate probabilities by regional historical gravity:
     * p' = min(0.90, p * (1 + G_r)) for historical anchor events.
     * Normalizes remaining residual probability across other options.
     */
    fun selectAction(
        candidates: List<MinorActionCandidate>,
        regionalGravity: Double,
        rng: DeterministicRng
    ): MinorActionCandidate? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()

        val g = regionalGravity.coerceIn(0.10, 1.00)
        val adjustedProbs = mutableListOf<Double>()
        var totalHistoricalProb = 0.0
        var totalNonHistoricalBaseProb = 0.0

        for (c in candidates) {
            if (c.isHistoricalAnchorEvent) {
                val boosted = min(0.90, c.baseProbability * (1.0 + g))
                adjustedProbs.add(boosted)
                totalHistoricalProb += boosted
            } else {
                adjustedProbs.add(c.baseProbability)
                totalNonHistoricalBaseProb += c.baseProbability
            }
        }

        // Normalize non-historical probabilities to sum to (1.0 - totalHistoricalProb)
        val residual = (1.0 - totalHistoricalProb).coerceAtLeast(0.05)
        val finalProbs = mutableListOf<Double>()
        for (i in candidates.indices) {
            val c = candidates[i]
            if (c.isHistoricalAnchorEvent) {
                finalProbs.add(adjustedProbs[i])
            } else {
                val share = if (totalNonHistoricalBaseProb > 0.0) {
                    (c.baseProbability / totalNonHistoricalBaseProb) * residual
                } else {
                    residual / candidates.size
                }
                finalProbs.add(share)
            }
        }

        // Cumulative roll
        val roll = rng.nextDouble()
        var cum = 0.0
        for (i in candidates.indices) {
            cum += finalProbs[i]
            if (roll <= cum) {
                return candidates[i]
            }
        }
        return candidates.last()
    }
}
