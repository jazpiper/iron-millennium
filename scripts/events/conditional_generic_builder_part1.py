"""
Conditional Generic Event Builder Part 1: Military (10), Diplomacy (10), Economy (10) - 30 Events
Strictly adheres to docs/CONTENT_PLAN.md §2.11 and docs/DATA_SCHEMA.md.
"""

def get_conditional_generic_part1():
    events = []

    # --------------------------------------------------------------------------
    # 1. 군사 (Military, mil) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_mil_border_skirmish",
        "title": "국경 분쟁 지역 국지적 교전과 포격전",
        "description": "국경 전방 비무장 완충 구역에서 적성국 수색대와의 우발적 교전이 발생하여 양측 초소 간 포격전으로 비화했습니다. 국지전이 전면전으로 번질 위험이 커지고 있습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_border_tension_high"]},
        "choices": [
            {"choice_id": "skirmish_counter_strike", "label": "비례성 원칙 3배 응징 포격 및 공중 초계 전력 긴급 발진", "expected_impact": "적의 추가 도발 의지를 분쇄하나 전면전 확전 위험이 높아집니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -500000000.0, "political_power_delta": 20, "military_readiness_delta": 15}},
            {"choice_id": "skirmish_hotline_deescalate", "label": "군사 직통 핫라인 가동 및 장성급 군사회담 긴급 소집", "expected_impact": "긴장을 누그러뜨리고 우발적 확전을 차단하나 군 내부의 불만을 삽니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -100000000.0, "political_power_delta": -10}},
            {"choice_id": "skirmish_reinforce_fortifications", "label": "전방 방어선 지뢰 지대 보강 및 콘크리트 엄체호 강화", "expected_impact": "전선 방호력을 확충합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -400000000.0, "political_power_delta": 10, "military_readiness_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_mil_border_skirmish.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_mil_naval_standoff",
        "title": "분쟁 해역 해상 초계함 대치 및 함포 조준 위기",
        "description": "영해 경계선 부근 배타적 경제수역(EEZ)에서 적성국 구축함과 아군 초계함이 사격통제 레이더를 조준하며 근접 대치하는 일촉즉발의 상황이 벌어졌습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "naval_warning_shots", "label": "경고사격 및 차단 기동으로 영해 외곽 강제 퇴거", "expected_impact": "해양 주권을 수호하나 해상 무력 충돌 위험을 감수합니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -300000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "naval_shadowing_maintain", "label": "무력 사용 억제 및 평행 항진 감시 태세 유지", "expected_impact": "안전하게 대치를 관리합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 5}},
            {"choice_id": "naval_anti_ship_patrol_air", "label": "해상초계기 및 대함미사일 고속정 전진 배치", "expected_impact": "해상 화력 우위를 달성합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -400000000.0, "political_power_delta": 15, "military_readiness_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_mil_naval_standoff.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_gen_mil_airspace_violation",
        "title": "적성국 전략 폭격기 방공식별구역(ADIZ) 무단 침범",
        "description": "적성국 장거리 초음속 폭격기와 전투기 편대가 사전 통보 없이 아군 방공식별구역(ADIZ) 깊숙이 침범하여 정찰 비행을 시도했습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "airspace_scramble_intercept", "label": "F-15/Su-27 비상 출격(Scramble) 근접 차단 및 기총 경고", "expected_impact": "영공 주권을 단호히 과시하나 공중 충돌 위험이 상존합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -200000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "airspace_diplomatic_demarche", "label": "외교부 초치 엄중 항의 및 레이더 추적 데이터 공개", "expected_impact": "외교적 압박으로 재발을 억제합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 15}},
            {"choice_id": "airspace_expand_cap", "label": "전방 초계비행(CAP) 24시간 상시 초계 체제 격상", "expected_impact": "완벽한 조기 대응력을 확보하나 항공유 소비가 급증합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -600000000.0, "political_power_delta": 15, "military_readiness_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_mil_airspace_violation.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_mil_missile_test_neighbor",
        "title": "인접 적성국 중거리 탄도미사일 기습 시험발사",
        "description": "인접 적성국이 사전 항행 경보 없이 사거리 2,000km급 탄도미사일을 기습 시험발사하여 아군 해안선 인근 공해상에 탄착시켰습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "missile_test_bmd_alert", "label": "이지스 탄도탄방어(BMD) 패트리어트 요격망 최고 경계", "expected_impact": "국민적 방공 불안을 잠재우고 방어망을 점검합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 15, "military_readiness_delta": 15}},
            {"choice_id": "missile_test_counter_slbm", "label": "아군 현무/토마호크 순항미사일 맞불 실사격 훈련 단행", "expected_impact": "대칭적 타격 능력을 과시하여 억지력을 재확립합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -700000000.0, "political_power_delta": 25, "military_readiness_delta": 10}},
            {"choice_id": "missile_test_unsc_resolution", "label": "유엔 안보리 긴급 소집 요구 및 다자 제재 추진", "expected_impact": "국제 규범을 통한 제재를 모색합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -100000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_mil_missile_test_neighbor.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_gen_mil_base_accident",
        "title": "전방 탄약창 대폭발 사고와 작전 지속성 위기",
        "description": "전방 군단 주 탄약창에서 원인 미상의 화재와 유폭이 일어나 정밀 포탄과 미사일 비축분이 대량 소실되고 장병 사상자가 발생했습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "base_accident_emergency_replenish", "label": "예비비 긴급 편성 탄약 전량 긴급 조달 및 안전 점검", "expected_impact": "작전 공백을 메우나 막대한 긴급 조달 비용이 듭니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -1200000000.0, "political_power_delta": 10}},
            {"choice_id": "base_accident_investigate_sabotage", "label": "적성국 공작원 침투 사보타주 가능성 군경합동 전수 조사", "expected_impact": "보안 기강을 쇄신하나 군내 불신과 긴장을 유발합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -300000000.0, "political_power_delta": 15}},
            {"choice_id": "base_accident_underground_depots", "label": "탄약고 전면 지하 요새화 사업 착공", "expected_impact": "향후 공습과 유폭에 대비한 방호력을 갖춥니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -1500000000.0, "political_power_delta": 15, "military_readiness_delta": 5}}
        ],
        "image_asset_path": "assets/events/gen_mil_base_accident.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_mil_mutiny_rumor",
        "title": "군부 내 장교단 불만 기류와 기강 쇄신",
        "description": "장기화된 전비 긴축과 급여 동결, 인사 적체로 인해 전방 지휘관들 사이에서 국방 정책에 대한 불만이 번지고 있다는 첩보가 보고되었습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "mutiny_pay_hike_benefits", "label": "초급·영관급 장교 봉급 인상 및 복지 처우 개선 패키지", "expected_impact": "군부 충성을 확고히 다지나 재정 부담이 발생합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -800000000.0, "political_power_delta": 20}},
            {"choice_id": "mutiny_counter_intel_purge", "label": "방첩사령부 감사 착수 및 사조직 적발 시 즉각 예편", "expected_impact": "문민 통제를 확립하나 장교단 사기가 위축됩니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -100000000.0, "political_power_delta": 15, "military_readiness_delta": -5}},
            {"choice_id": "mutiny_presidential_inspection", "label": "최고 통수권자의 전방 부대 순시 및 소통 간담회", "expected_impact": "지도자의 카리스마로 군심을 수습합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_mil_mutiny_rumor.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_mil_arms_embargo",
        "title": "국제 전략 부품 수출 통제와 무기 개발 차질",
        "description": "국제 군축 기구 및 주요 기술 선진국이 핵심 항공전자 및 미사일 자이로스코프 부품의 수출을 전격 차단했습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "embargo_crash_indigenization", "label": "국산화 크래시 프로그램(Crash Program) 긴급 국책 펀드 가동", "expected_impact": "기술 자립을 이루나 초기 불량률과 막대한 R&D 예산이 소요됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -1800000000.0, "political_power_delta": 20}},
            {"choice_id": "embargo_third_party_smuggling", "label": "제3국 중개상을 통한 우회 조달망 개척", "expected_impact": "단기 조달을 유지하나 외교적 제재 리스크를 떠안습니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -900000000.0, "political_power_delta": -10}},
            {"choice_id": "embargo_diplomatic_exception", "label": "우방국 정상 외교를 통한 전략적 예외 승인 협상", "expected_impact": "외교적 양보를 대가로 부품 공급선을 복원합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_mil_arms_embargo.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_mil_pow_exchange",
        "title": "교전 포로 및 억류 장병 송환 협상",
        "description": "적성국에 억류된 아군 조종사와 특수부대 장병들의 신병 인도를 두고 중립국 중재하에 포로 교환 협상이 제안되었습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "pow_accept_equal_swap", "label": "1:1 동수 포로 맞교환 즉각 수락 및 송환 행사 거행", "expected_impact": "국민적 감동을 자아내며 군 사기를 진작시킵니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -100000000.0, "political_power_delta": 25, "military_readiness_delta": 5}},
            {"choice_id": "pow_ransom_secret_payment", "label": "비공개 몸값 지불을 통한 전원 조기 석방 유도", "expected_impact": "확실한 석방을 담보하나 국가 자존심이 훼손됩니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -400000000.0, "political_power_delta": -15}},
            {"choice_id": "pow_demand_unconditional_geneva", "label": "제네바 협약 의거 무조건 즉각 석방 요구 및 공세 유지", "expected_impact": "원칙을 지키나 포로들의 장기 억류 고통이 지속됩니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 0.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_mil_pow_exchange.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_mil_friendly_fire",
        "title": "연합 훈련 중 아군 오폭(Friendly Fire) 참사",
        "description": "야간 야외기동훈련 도중 지휘통제 피아식별기(IFF) 오류로 아군 공격기가 아군 장갑차 대열을 오폭해 인명 피해가 발생했습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "friendly_fire_iff_upgrade", "label": "전군 C4ISR 및 디지털 전장관리체계(BMS) 긴급 현대화", "expected_impact": "오인 사격을 근절하는 첨단 체계를 갖춥니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -1000000000.0, "political_power_delta": 15, "military_readiness_delta": 10}},
            {"choice_id": "friendly_fire_thorough_court_martial", "label": "지휘 책임자 군사재판 회부 및 유가족 국가유공자 예우", "expected_impact": "군에 대한 사회적 신뢰를 지켜냅니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -200000000.0, "political_power_delta": 15}},
            {"choice_id": "friendly_fire_tactical_halt", "label": "전술 훈련 2주간 전면 중단 및 안전 매뉴얼 전수 교육", "expected_impact": "안전을 다지나 단기 전비태세가 일시 저하됩니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 5, "military_readiness_delta": -5}}
        ],
        "image_asset_path": "assets/events/gen_mil_friendly_fire.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_mil_emergency_mobilization",
        "title": "국가 총동원령 예비군 소집 훈련 발령",
        "description": "주변 정세 급변에 대응하여 국가 총력전 태세를 점검하기 위한 불시 예비군 동원 소집령이 선포되었습니다.",
        "category": "군사",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "mobilize_full_force_exercise", "label": "전방 군단 예비사단 풀가동 실병 기동훈련 완수", "expected_impact": "즉응 동원 태세를 확립하나 산업 현장의 조업 손실이 발생합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -800000000.0, "political_power_delta": 20, "military_readiness_delta": 25}},
            {"choice_id": "mobilize_command_post_cp_only", "label": "지휘소 워게임 연습(CPX)으로 대체하여 민간 피해 최소화", "expected_impact": "경제 생산성을 지키며 지휘 통제망을 점검합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 10, "military_readiness_delta": 10}},
            {"choice_id": "mobilize_modernize_reserve_gear", "label": "예비군 개인 장구류 및 노후 소총 전면 현대화 교체", "expected_impact": "동원 전력의 실전 생존성을 대폭 향상시킵니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -1200000000.0, "political_power_delta": 15, "military_readiness_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_mil_emergency_mobilization.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "classified_stamp"
    })

    # --------------------------------------------------------------------------
    # 2. 외교 (Diplomacy, dip) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_dip_ambassador_expelled",
        "title": "주재 대사 추방(Persona Non Grata)과 외교 단절 위기",
        "description": "적성국 정부가 아군 대사관 외교관들을 불법 정보 수집 혐의로 몰아 국외 추방 명령을 내렸습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "expel_tit_for_tat", "label": "상호주의 의거 적성국 대사 맞추방 및 영사 업무 중단", "expected_impact": "외교적 자주성을 지키나 양국 관계가 완전 파탄납니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 25}},
            {"choice_id": "expel_protest_keep_channels", "label": "엄중 항의 성명 발표하되 직통 대화 창구는 보존", "expected_impact": "외교적 파국을 피하는 실리적 절충안입니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}},
            {"choice_id": "expel_third_party_good_offices", "label": "스위스 등 중립국을 통한 이익대표국 수임 협상", "expected_impact": "우회 채널로 재외국민을 보호합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_dip_ambassador_expelled.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_dip_unsc_resolution_vote",
        "title": "유엔 안전보장이사회 표결과 외교적 줄타기",
        "description": "우방국과 적성국 간의 군사 제재를 둘러싸고 유엔 안보리에서 캐스팅보트 역할을 요구받았습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "unsc_vote_yes_ally", "label": "전통 동맹국의 손을 들어 찬성표 행사", "expected_impact": "동맹 결속을 다지나 반대국과의 무역 보복에 노출됩니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -400000000.0, "political_power_delta": 25}},
            {"choice_id": "unsc_vote_abstain", "label": "국익 우선 기권표 행사로 양측 압박 회피", "expected_impact": "갈등에서 빠져나오나 양측 모두로부터 기회주의 비판을 받습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}},
            {"choice_id": "unsc_amend_humanitarian", "label": "제재안에 인도적 예외 조항 삽입하는 수정안 주도", "expected_impact": "다자 외교 조정자로서의 입지를 높입니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -200000000.0, "political_power_delta": 30}}
        ],
        "image_asset_path": "assets/events/gen_dip_unsc_resolution_vote.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_dip_summit_invitation",
        "title": "주요 강대국 다자 정상회담 초청과 외교적 승부수",
        "description": "글로벌 안보 및 기후 이슈를 다루는 주요국 다자 정상회담에 특별 초청국 자격으로 초대받았습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "summit_attend_global_pledge", "label": "정상 친정 외교 및 글로벌 공공재 기여금 통 큰 발표", "expected_impact": "국제적 위상을 최고조로 끌어올리나 분담금 재정이 듭니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -1000000000.0, "political_power_delta": 35}},
            {"choice_id": "summit_bilateral_deals_focus", "label": "다자 의제보다 막후 1:1 양자 통상 협상에 집중", "expected_impact": "실질적 수출 계약을 따내 국익을 거둡니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 1200000000.0, "political_power_delta": 20}},
            {"choice_id": "summit_send_prime_minister", "label": "국무총리 대리 파견 및 국내 긴급 민생 현안 전념", "expected_impact": "외교 지출을 아끼고 내정에 집중합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_dip_summit_invitation.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_dip_alliance_burden_demand",
        "title": "동맹국의 방위비 분담금 대폭 인상 압박",
        "description": "주둔군을 둔 핵심 동맹국이 주둔 경비 분담금을 기존 대비 30% 증액하지 않을 경우 일부 전력을 철수하겠다고 통보해 왔습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "burden_accept_pay", "label": "분담금 인상 수용 및 첨단 전략무기 조기 도입 반대급부 획득", "expected_impact": "동맹 전력을 안정적으로 묶어두나 국방 예산 부담이 늡니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -1500000000.0, "political_power_delta": 15, "military_readiness_delta": 10}},
            {"choice_id": "burden_negotiate_hardline", "label": "기지 무상 공여 가치 입증 및 현상 유지 원칙 결사 방어", "expected_impact": "국민 혈세를 지키나 동맹 간의 마찰이 불거집니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 20}},
            {"choice_id": "burden_indigenous_substitute", "label": "동맹군 의존 축소 및 자주 국방 전력 증강 로드맵 가속", "expected_impact": "국방 자주성을 다집니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -2000000000.0, "political_power_delta": 25, "military_readiness_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_dip_alliance_burden_demand.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_dip_refugee_wave_request",
        "title": "인접 분쟁국 난민 유입 수용 요청",
        "description": "인근 지역 내전으로 발생한 수만 명의 난민들이 국경을 넘어오자 유엔난민기구(UNHCR)가 인도적 수용을 간곡히 호소했습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "refugee_open_camp_aid", "label": "국경 난민 캠프 개설 및 임시 체류 인도주의 비자 발급", "expected_impact": "인권 선진국으로서 국격을 높이나 사회적 갈등 비용이 듭니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -600000000.0, "political_power_delta": 25}},
            {"choice_id": "refugee_strict_border_block", "label": "국경 전면 봉쇄 및 현지 체류 지원금만 외교부 공여", "expected_impact": "국내 치안 불안을 차단하나 국제적 비난을 받습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": -10}},
            {"choice_id": "refugee_third_nation_resettlement", "label": "제3국 재정착 지원 및 다자간 쿼터 분담 회의 소집", "expected_impact": "국제 공조로 부담을 나눕니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_dip_refugee_wave_request.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_gen_dip_sanctions_coalition",
        "title": "국제 독재 정권에 대한 연합 제재 동참 요구",
        "description": "주요 민주주의 동맹국들이 인권을 탄압하는 불량 정권에 대해 금융 계좌 동결과 수출 금지 연합에 동참할 것을 강력히 촉구했습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "sanctions_full_boycott", "label": "연합 제재 전면 동참 및 해당국과의 모든 무역 거래 중단", "expected_impact": "도덕적 정당성을 확보하나 해당 시장 수출 기업들이 타격을 입습니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -800000000.0, "political_power_delta": 25}},
            {"choice_id": "sanctions_humanitarian_exemption_trade", "label": "의약품·식량 등 비군사 인도 물자 교역은 유지하는 제한적 동참", "expected_impact": "경제적 피해를 최소화하는 절충안입니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 10}},
            {"choice_id": "sanctions_reject_neutral_commerce", "label": "일방적 제재 거부 및 정경분리 원칙 상업 거래 지속", "expected_impact": "수출 이익을 지키나 동맹국들로부터 따돌림을 당합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 1000000000.0, "political_power_delta": -20}}
        ],
        "image_asset_path": "assets/events/gen_dip_sanctions_coalition.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_dip_hostage_negotiation",
        "title": "해외 피랍 외교관 구출 비공개 물밑 협상",
        "description": "분쟁 지역에 주재하던 대사관 직원들이 현지 반군 무장세력에 피랍되어 거액의 석방금과 구금 동료 석방을 요구받았습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "hostage_pay_intermediary", "label": "중립 정보기관 중재를 통한 비공개 석방금 지급 및 구출", "expected_impact": "외교관 전원을 살려내나 테러 자금 공여 비판을 면키 어렵습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 10}},
            {"choice_id": "hostage_military_extraction", "label": "동맹국 특수전 부대와 합동 강습 구출 작전 감행", "expected_impact": "테러에 굴복하지 않는 기개를 과시하나 희생 위험이 따릅니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -500000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "hostage_regional_government_pressure", "label": "주재국 정부에 군경 총동원 압박 및 수색 구출 위임", "expected_impact": "정식 외교 채널을 가동합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_dip_hostage_negotiation.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_dip_embassy_attack",
        "title": "해외 대사관 주변 반미·반서방 폭력 시위대 난입",
        "description": "해외 주재 대사관 건물이 현지 민족주의 반서방 시위대의 화염병 투척과 난입 시도로 포위되어 외교관들의 생명이 위협받고 있습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "embassy_marine_security_reinforce", "label": "해병대 대사관 경비대 투입 방호선 사수 및 긴급 헬기 철수", "expected_impact": "공관원의 안전을 사수하나 현지 군중과의 유혈 충돌 위험이 있습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 20, "military_readiness_delta": 5}},
            {"choice_id": "embassy_protest_host_nation_police", "label": "주재국 정부에 빈 협약 상 공관 보호 의무 엄정 이행 최후통첩", "expected_impact": "현지 경찰의 최루탄 진압을 이끌어냅니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 15}},
            {"choice_id": "embassy_temporary_relocation", "label": "공관 업무 일시 정지 및 안전 지대로 긴급 이전", "expected_impact": "피해를 예방하나 굴욕적 후퇴라는 비판을 받습니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -100000000.0, "political_power_delta": -10}}
        ],
        "image_asset_path": "assets/events/gen_dip_embassy_attack.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_dip_treaty_renewal",
        "title": "핵심 양자 무역협정(FTA) 만료와 개정 재협상",
        "description": "최대 교역국과의 양자 무역협정 만료가 다가오며 농업 개방과 지식재산권 강화를 둘러싼 치열한 재협상 줄다리기가 시작되었습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "treaty_broaden_service_tech", "label": "첨단 IT·서비스 시장 상호 개방으로 무역 규모 대폭 확대", "expected_impact": "수출 호황을 이끄나 취약 농민들의 반발이 거세집니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 2000000000.0, "political_power_delta": 20}},
            {"choice_id": "treaty_defend_agricultural_tariff", "label": "쌀·육류 등 민감 품목 관세 사수 및 제조업 소폭 양보", "expected_impact": "식량 안보와 농민을 지켜내나 제조업계의 불만을 삽니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -400000000.0, "political_power_delta": 15}},
            {"choice_id": "treaty_extend_current_status", "label": "기존 협정 3년 한시 연장으로 갈등 봉합", "expected_impact": "현상을 유지하며 충격을 미래로 미룹니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_dip_treaty_renewal.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_dip_defector_asylum",
        "title": "적성국 고위급 외교관의 전격 망명 신청",
        "description": "적성국 주재 공관에 근무하던 핵심 정보통 참사관이 특급 군사 비밀 서류를 지참하고 아군 공관으로 망명을 요청해 왔습니다.",
        "category": "외교",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_relation_crisis"]},
        "choices": [
            {"choice_id": "defector_grant_asylum_airlift", "label": "망명 즉각 수용 및 비밀 군용기 편으로 본국 안전 후송", "expected_impact": "최상급 적국 군사 비밀을 확보하나 상대국의 극렬한 보복에 직면합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 30}},
            {"choice_id": "defector_debrief_third_nation", "label": "제3국 비밀 안가에서 심문 후 미국 등 우방국으로 신병 인도", "expected_impact": "직접적 외교 충돌을 피하며 알짜 정보만 공유받습니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 20}},
            {"choice_id": "defector_reject_extradition", "label": "관계 파탄 방지를 위해 망명 불허 및 조용한 추방", "expected_impact": "충돌을 피하나 국제사회로부터 인권 무시 비판을 받습니다.", "state_modifiers": {"stability_delta": -3, "money_delta": 0.0, "political_power_delta": -15}}
        ],
        "image_asset_path": "assets/events/gen_dip_defector_asylum.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "classified_stamp"
    })

    # --------------------------------------------------------------------------
    # 3. 경제 (Economy, eco) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_eco_currency_attack",
        "title": "글로벌 헤지펀드의 자국 통화 환투기 공습",
        "description": "외환시장에서 투기적 헤지펀드들이 국가 통화 매도 포지션을 대량 구축하며 환율이 폭등하고 외환보유액이 급감하기 시작했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "currency_interest_rate_hike", "label": "기준금리 3%p 기습 인상 및 외환보유액 실탄 투입 방어", "expected_impact": "투기 세력을 패퇴시키나 내수 부동산과 가계 대출에 파격을 줍니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -2000000000.0, "political_power_delta": 20}},
            {"choice_id": "currency_tobin_tax_capital_control", "label": "단기 외화 유출 토빈세 부과 및 자본 통제 비상조치", "expected_impact": "자본 탈출을 물리적으로 차단하나 대외 금융 신인도가 하락합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 15}},
            {"choice_id": "currency_let_depreciate_export", "label": "고환율 용인 및 수출 대기업 가격 경쟁력 반사익 활용", "expected_impact": "외환을 아끼며 수출을 늘리나 수입 물가 폭등을 겪습니다.", "state_modifiers": {"stability_delta": -4, "money_delta": 1500000000.0, "political_power_delta": -10}}
        ],
        "image_asset_path": "assets/events/gen_eco_currency_attack.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_bond_auction_fail",
        "title": "국채 입찰 대규모 유찰과 국가 조달 금리 폭등",
        "description": "재정적자 우려 속에 실시된 10년물 국채 정례 경쟁 입찰에서 응찰률이 미달하며 사상 초유의 유찰 사태가 발생했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "bond_central_bank_monetization", "label": "중앙은행 국채 직접 인수(양적완화) 단행", "expected_impact": "국채 시장을 안정시키나 인플레이션 압력이 가중됩니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 1000000000.0, "political_power_delta": 15}},
            {"choice_id": "bond_emergency_spending_cuts", "label": "불요불급 국책 예산 15% 삭감 비상 재정안 발표", "expected_impact": "채권 시장 신뢰를 회복하나 공공 투자 중단 고통을 겪습니다.", "state_modifiers": {"stability_delta": -3, "money_delta": 2000000000.0, "political_power_delta": 10}},
            {"choice_id": "bond_sovereign_wealth_anchor", "label": "우호국 국부펀드 유치 및 장기 채권 프라이빗 블록세일", "expected_impact": "외국 장기 투자자를 유치합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 800000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_eco_bond_auction_fail.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_general_strike",
        "title": "양대 노총 철도·항만 물류 국가 총파업",
        "description": "임금 인상과 고용 안정을 요구하는 전국 철도·항만 노동자들의 무기한 총파업으로 수출입 화물 선적이 전면 중단되었습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "strike_emergency_military_drivers", "label": "업무개시명령 발동 및 군 수송 병력 긴급 투입 강경 대응", "expected_impact": "물류 마비를 타개하나 노동계와의 전면 유혈 충돌에 직면합니다.", "state_modifiers": {"stability_delta": -4, "money_delta": -400000000.0, "political_power_delta": 20}},
            {"choice_id": "strike_social_compact_compromise", "label": "노사정 대타협 위원회 소집 및 단계적 임금 인상안 중재", "expected_impact": "사회적 평화를 회복하나 기업들의 인건비 부담이 증가합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -800000000.0, "political_power_delta": 25}},
            {"choice_id": "strike_logistics_automation_fund", "label": "스마트 항만 무인 자동화 R&D 및 대체 수송망 국책 투자", "expected_impact": "미래 물류 파업 면역력을 확보합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -1200000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_eco_general_strike.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_sovereign_downgrade",
        "title": "3대 국제신용평가사 국가신용등급 강등 경고",
        "description": "무디스, S&P 등 국제 신평사들이 과도한 국가 채무와 금융권 부실을 이유로 국가 신용등급 전망을 '부정적'으로 하향 조정했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "downgrade_roadshow_investors", "label": "재무장관 뉴욕·런던 투자설명회(IR) 긴급 로드쇼 파견", "expected_impact": "국가 재정 건전성을 입증해 등급 강등을 방어합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 20}},
            {"choice_id": "downgrade_tax_hike_package", "label": "법인세·소득세 2%p 인상 세제 개편안 국회 통과", "expected_impact": "세수를 확충하나 기업 투자와 소비가 일시 위축됩니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 2500000000.0, "political_power_delta": 15}},
            {"choice_id": "downgrade_sovereign_debt_buyback", "label": "국가 채무 조기 상환 프로그램으로 채무비율 축소 과시", "expected_impact": "신평사의 우려를 원천 불식시킵니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -3000000000.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_eco_sovereign_downgrade.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_commodity_spike",
        "title": "철광석 및 산업 원자재 가격 50% 급등",
        "description": "신흥국 인프라 건설 붐과 글로벌 광산 카르텔의 생산 통제로 철광석과 구리, 알루미늄 국제가격이 50% 이상 폭등했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "commodity_strategic_reserve_subsidies", "label": "중소 제조업체 원자재 공동구매 할인 및 할당관세 0%", "expected_impact": "생산 단가 폭등을 흡수하여 도산을 막습니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -1000000000.0, "political_power_delta": 15}},
            {"choice_id": "commodity_mine_equity_acquisition", "label": "호주·아프리카 해외 핵심 광산 지분 직접 인수 펀드 가동", "expected_impact": "자원 무기화에 맞서 국가 자원 자급선을 굳건히 다집니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -2500000000.0, "political_power_delta": 20}},
            {"choice_id": "commodity_scrap_metal_recycling", "label": "국가 순환경제 자원 재활용 설비 세제 지원", "expected_impact": "국내 폐자원 수거율을 극대화합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_eco_commodity_spike.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_eco_bank_run_local",
        "title": "지방 저축은행 부동산 대출 부실과 연쇄 뱅크런",
        "description": "부동산 프로젝트파이낸싱(PF) 대출 연체율이 치솟으며 중소 저축은행 3곳의 영업정지 소문이 돌자 영업점마다 예금 인출 줄이 늘어섰습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "bank_run_deposit_insurance_cover", "label": "예금보험공사 기금 투입 예금자 원리금 5천만원 전액 보장", "expected_impact": "뱅크런 확산을 차단하나 부실 저축은행 구조조정 비용이 듭니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -1500000000.0, "political_power_delta": 20}},
            {"choice_id": "bank_run_bridge_bank_acquisition", "label": "가교저축은행 설립 및 우량 대형 금융지주 강제 인수 명령", "expected_impact": "시장 질서를 통해 수습합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 15}},
            {"choice_id": "bank_run_strict_closure_liquidation", "label": "부실 금융사 단호한 퇴출 및 대주주 사재 전액 몰수", "expected_impact": "도덕적 해이를 근절하고 공정한 시장 원칙을 세웁니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 300000000.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_eco_bank_run_local.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_imf_offer",
        "title": "국제통화기금(IMF) 조기 경보와 구조개혁 권고",
        "description": "IMF 연례협의단이 국가 경제의 구조적 위험을 경고하며 노동 유연화와 공공기관 민영화를 포함한 권고 보고서를 채택했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "imf_adopt_reforms_faithfully", "label": "IMF 권고안 충실 수용 및 공공부문 방만 경영 척결", "expected_impact": "대외 신인도를 제고하나 노조의 총력 저항을 부릅니다.", "state_modifiers": {"stability_delta": -3, "money_delta": 1200000000.0, "political_power_delta": 15}},
            {"choice_id": "imf_selective_sovereign_reforms", "label": "일방적 권고 거부 및 자주적 점진 개혁 로드맵 발표", "expected_impact": "국민적 지지를 얻으며 사회적 합의를 우선합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -300000000.0, "political_power_delta": 25}},
            {"choice_id": "imf_regional_financing_network", "label": "치앙마이 이니셔티브(CMIM) 등 지역 통화금융 협력망 강화", "expected_impact": "IMF 단독 의존에서 벗어나 지역 안전망을 다집니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_eco_imf_offer.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_eco_trade_war_tariff",
        "title": "주요 수출국 상계관세 폭탄과 무역 분쟁",
        "description": "경쟁국 정부가 아군 주력 수출 품목인 철강과 반도체에 대해 정부 보조금 지급을 구실로 25%의 보복 관세를 전격 부과했습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "tariff_wto_dispute_suit", "label": "WTO 분쟁해결기구 제소 및 국제 규범 기반 승소 판결 도출", "expected_impact": "합법적 승리를 따내나 최종 판정까지 수년이 소요됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 25}},
            {"choice_id": "tariff_counter_retaliatory_tariffs", "label": "상대국 농축산물에 동등한 규모의 보복관세 즉각 발효", "expected_impact": "강력한 맞대응을 펼치나 전면 무역전쟁으로 확전될 수 있습니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -600000000.0, "political_power_delta": 20}},
            {"choice_id": "tariff_bilateral_quota_negotiation", "label": "고위급 통상 협상을 통한 자발적 수출 쿼터(VRA) 타협", "expected_impact": "파국을 피하며 무역 충격을 완화합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 400000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_eco_trade_war_tariff.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_eco_tech_export_ban",
        "title": "첨단 반도체·전자 소재 해외 유출 차단 조치",
        "description": "국가 핵심 기술로 지정된 차세대 메모리 공정 장비와 극자외선 소재 기술이 라이벌 국가로 밀수출되려다 적발되었습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "tech_ban_national_security_white_list", "label": "전략기술 보호법 개정 및 화이트리스트 국가 외 전면 수출 금지", "expected_impact": "기술 초격차를 사수하나 단기 부품 수출 판로가 축소됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 25}},
            {"choice_id": "tech_ban_patents_pooling", "label": "국내 반도체 대기업-연구소 연합 특허 풀 구축", "expected_impact": "특허 방어망을 두텁게 쌓아 해외 소송전을 무력화합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 20}},
            {"choice_id": "tech_ban_commercial_licensing", "label": "철저한 모니터링 하에 선별적 라이선스 로열티 판매 허용", "expected_impact": "막대한 기술료 수입을 국고로 환수합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 1500000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_eco_tech_export_ban.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_eco_budget_deadlock",
        "title": "국회 예산안 법정 시한 초과 준예산 비상 편성 위기",
        "description": "여야 간의 복지 지출과 국방비 삭감을 둘러싼 극한 대립으로 회계연도 개시일까지 국가 예산안이 통과되지 못하고 공전하고 있습니다.",
        "category": "경제",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_debt_ratio_high"]},
        "choices": [
            {"choice_id": "budget_presidential_compromise", "label": "여야 지도부 청와대 회동 및 쟁점 예산 50:50 절충 타결", "expected_impact": "국정 셧다운을 막고 원만한 예산 집행을 달성합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -500000000.0, "political_power_delta": 25}},
            {"choice_id": "budget_provisional_barebone_run", "label": "헌법상 준예산 편성 집행 및 필수 공무원 인건비만 한정 지급", "expected_impact": "야당에 굴복하지 않으나 공공 서비스와 복지가 일시 정지됩니다.", "state_modifiers": {"stability_delta": -4, "money_delta": 0.0, "political_power_delta": -15}},
            {"choice_id": "budget_public_referendum_threat", "label": "국회 심의 포기 규탄 대국민 담화 및 여론 압박 공세", "expected_impact": "국민 여론의 지지를 동원해 야당을 굴복시킵니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_eco_budget_deadlock.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })

    return events
