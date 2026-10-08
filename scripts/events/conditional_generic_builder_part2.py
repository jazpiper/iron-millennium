"""
Conditional Generic Event Builder Part 2: Politics (10), Intelligence (10), Society (10) - 30 Events
Strictly adheres to docs/CONTENT_PLAN.md §2.11 and docs/DATA_SCHEMA.md.
"""

def get_conditional_generic_part2():
    events = []

    # --------------------------------------------------------------------------
    # 4. 정치 (Politics, pol) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_pol_cabinet_scandal",
        "title": "내각 최고위 관료 뇌물 수수 비리 폭로",
        "description": "국가 핵심 요직을 맡은 각료가 대형 국책 사업 수주와 관련하여 천문학적 뇌물을 수수한 정황이 유력 일간지에 폭로되어 정권 도덕성에 치명타를 입혔습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "scandal_immediate_dismissal", "label": "관련 각료 즉각 파면 및 대국민 사과 성명 발표", "expected_impact": "국정 수습 의지를 보이나 지도부의 인사 검증 실패 책임을 인정하게 됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -50000000.0, "political_power_delta": -15}},
            {"choice_id": "scandal_independent_counsel", "label": "독립 특검 임명 및 성역 없는 전면 수사 보장", "expected_impact": "정면 돌파를 시도하나 수사 장기화로 국정 동력이 크게 마비됩니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -100000000.0, "political_power_delta": 10}},
            {"choice_id": "scandal_political_offensive", "label": "야권의 정치 공작으로 규정하고 역공 감행", "expected_impact": "강성 지지층을 결집하나 여야 정쟁이 극단으로 치닫습니다.", "state_modifiers": {"stability_delta": -4, "money_delta": 0.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_pol_cabinet_scandal.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_pol_no_confidence_vote",
        "title": "의회 내각 불신임 결의안 상정 및 표결 위기",
        "description": "경제 실정과 정책 난맥상을 이유로 야당 연합이 주도하는 내각 불신임(탄핵) 결의안이 의회 본회의에 긴급 상정되어 표결을 앞두고 있습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_stability_low"]},
        "choices": [
            {"choice_id": "vote_bipartisan_compromise", "label": "중도파 의원 포섭을 위한 대규모 예산 배분 및 정책 양보", "expected_impact": "불신임안을 부결시키나 막대한 재정 출혈과 국정 주도권 약화를 초래합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": -20}},
            {"choice_id": "vote_direct_public_appeal", "label": "의회 폭거 규탄 대국민 담화 및 지지층 의회 압박", "expected_impact": "국민 여론전에 사활을 걸며 의회 내 전면전을 불사합니다.", "state_modifiers": {"stability_delta": -3, "money_delta": 0.0, "political_power_delta": 20}},
            {"choice_id": "vote_dissolve_parliament", "label": "의회 해산권 행사 및 조기 총선 선언", "expected_impact": "정국을 리셋하고 국민의 직접 심판을 요청합니다.", "state_modifiers": {"stability_delta": -5, "money_delta": -300000000.0, "political_power_delta": 30}}
        ],
        "image_asset_path": "assets/events/gen_pol_no_confidence_vote.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_pol_minister_resignation",
        "title": "핵심 경제·외교 부처 장관 전격 사임",
        "description": "국정 기조의 급격한 변화와 예산 삭감에 반발하여 핵심 부처 장관이 언론을 통해 전격 사의를 표명하고 내각 정책을 공개 비판했습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "resignation_accept_reshuffle", "label": "사의 즉각 수리 및 관료 출신 실무형 전문가 후임 임명", "expected_impact": "내각 동요를 조기에 차단하고 관료 조직을 안정시킵니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": -5}},
            {"choice_id": "resignation_persuade_retain", "label": "비공개 면담을 통한 설득 및 예산 증액 약속으로 반려", "expected_impact": "정책 연속성을 지켜내나 지도부의 리더십 상처를 입습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": -15}},
            {"choice_id": "resignation_purge_loyalists", "label": "사퇴 장관의 항명 규탄 및 직속 충성파로 전면 물갈이", "expected_impact": "정권 장악력을 확고히 하나 관료 사회의 복지부동이 심화됩니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 0.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_pol_minister_resignation.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_pol_coup_rumor",
        "title": "군부 강경파 비밀 사조직 월권 및 쿠데타 첩보",
        "description": "국가정보원 내통망으로부터 전방 사단 지휘관들과 퇴역 장성들이 비밀 회동을 갖고 정부의 국방 정책에 집단 항명을 모의한다는 첩보가 보고되었습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_stability_low", "state_defcon_le_3"]},
        "choices": [
            {"choice_id": "coup_preemptive_purge", "label": "기무사·헌병대 동원 핵심 주모자 긴급 체포 및 지휘권 박탈", "expected_impact": "군부 내 반역 음모를 분쇄하나 군의 사기와 전투 준비태세가 일시 저하됩니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": 30, "military_readiness_delta": -15}},
            {"choice_id": "coup_appease_generals", "label": "국방 예산 15% 전격 증액 및 군 장성 복지 시설 확충", "expected_impact": "군부의 불만을 돈으로 무마하나 재정 적자가 급격히 심화됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -800000000.0, "political_power_delta": -10, "military_readiness_delta": 10}},
            {"choice_id": "coup_counter_intelligence_watch", "label": "체포를 유예하고 24시간 도청 및 계좌 추적 밀착 감시", "expected_impact": "결정적 물증을 확보할 때까지 정면충돌을 피합니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -50000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_pol_coup_rumor.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_pol_election_early_call",
        "title": "국정 교착 타개를 위한 조기 총선 요구 쇄도",
        "description": "여소야대 국회의 입법 마비와 지지율 정체 상태에서, 국정 동력을 재점화하기 위한 대통령의 의회 해산 및 조기 총선 결단이 시험대에 올랐습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "election_call_snap", "label": "조기 총선 전격 실시로 국민의 신임 획득 도박", "expected_impact": "승리 시 국정 전권을 회복하나 패배 시 식물 정부로 전락합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -200000000.0, "political_power_delta": 30}},
            {"choice_id": "election_refuse_parliamentary_pact", "label": "조기 총선 거부 및 온건 야당과 연정 협약 체결", "expected_impact": "안정적 과반을 확보하나 공약 상당 부분을 포기해야 합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": -15}},
            {"choice_id": "election_executive_decrees", "label": "긴급 행정명령 발동으로 국회 우회 독자 통치", "expected_impact": "입법 없이 국정을 강행하나 위헌 심판과 독재 논란을 유발합니다.", "state_modifiers": {"stability_delta": -5, "money_delta": 0.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_pol_election_early_call.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_pol_constitutional_court",
        "title": "헌법재판소의 핵심 국책 개혁 입법 위헌 결정",
        "description": "정부가 국정 사활을 걸고 추진하던 핵심 국가 개혁 법안에 대해 최고 사법기관이 위헌 결정을 내림으로써 정책 추진이 전면 중단되었습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "court_respect_ruling", "label": "사법부 판단 전면 수용 및 대체 수정 법안 마련", "expected_impact": "법치주의를 수호하고 정국을 진정시키나 개혁 완결이 지연됩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -50000000.0, "political_power_delta": -10}},
            {"choice_id": "court_constitutional_amendment", "label": "헌법 개정 추진 선언 및 대국민 개헌 국민투표 발의", "expected_impact": "헌정 체제 전면 개편을 시도하며 거대한 정치적 판돈을 겁니다.", "state_modifiers": {"stability_delta": -3, "money_delta": -250000000.0, "political_power_delta": 20}},
            {"choice_id": "court_judicial_reform", "label": "사법부 보수화 비판 및 대법관·재판관 증원 입법 추진", "expected_impact": "사법 통제를 시도하나 삼권분립 침해 역풍에 직면합니다.", "state_modifiers": {"stability_delta": -4, "money_delta": 0.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_pol_constitutional_court.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_pol_media_leak",
        "title": "국가안보 최고 기밀 회의록 언론 유출",
        "description": "국가안전보장회의(NSC) 극비 회의에서 논의된 대외 강경 전략과 비공식 대화 녹취록이 해외 유력 언론과 인터넷에 무단 유출되었습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "leak_prosecution_leak_hunt", "label": "검찰·기무사 합동 수사본부 가동 및 유출자 색출 엄벌", "expected_impact": "기강을 바로잡고 언론 보도를 억제하나 언론 탄압 비판을 받습니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -50000000.0, "political_power_delta": 15}},
            {"choice_id": "leak_transparent_declassification", "label": "관련 문서 정식 기밀해제 및 브리핑을 통한 정면 해명", "expected_impact": "국민 신뢰를 회복하나 외교적 파장을 고스란히 감당해야 합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": -10}},
            {"choice_id": "leak_counter_intelligence_purge", "label": "대통령 비서실 및 NSC 실무진 전원 교체", "expected_impact": "보안 체계를 전면 재구축합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -100000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_pol_media_leak.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_pol_party_split",
        "title": "집권 여당 내 비주류 집단 탈당과 분당 사태",
        "description": "차기 대권 노선과 국정 개혁안을 둘러싼 계파 갈등이 폭발하여 여당 의원 40여 명이 집단 탈당하여 신당 창당을 공식 선언했습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "split_reorganize_core", "label": "친정 체제 중심 잔류 당원 결속 및 지도부 재편", "expected_impact": "당의 이념적 순수성을 확보하나 의회 과반을 상실합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 0.0, "political_power_delta": 15}},
            {"choice_id": "split_conciliatory_offer", "label": "탈당파 지도부와 당직 배분 협상 및 전당대회 조기 소집", "expected_impact": "분당을 봉합하려 시도하나 지도부의 영(令)이 서지 않습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -100000000.0, "political_power_delta": -15}},
            {"choice_id": "split_civic_new_party", "label": "시민사회 연대 및 명망가 영입을 통한 국민 신당 창당", "expected_impact": "정치 구도를 근본적으로 재편하는 승부수를 던집니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_pol_party_split.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_pol_succession_crisis",
        "title": "국가원수 건강 급변과 국정 공백 우려",
        "description": "국가 지도자가 과로와 지병 악화로 긴급 입원함에 따라 통치 공백과 권력 승계 구도를 둘러싼 권력 암투가 수면 위로 급부상했습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_stability_low"]},
        "choices": [
            {"choice_id": "succession_pm_acting", "label": "총리 권한대행 체제 즉각 가동 및 헌법 절차 투명 이행", "expected_impact": "법정 절차대로 국정을 수습하고 금융 시장을 안심시킵니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 10}},
            {"choice_id": "succession_emergency_cabinet", "label": "비상 국무회의 소집 및 국가 비상 안보 태세 유지", "expected_impact": "권력 이양기의 대내외 안보 위협을 철저히 차단합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -150000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "succession_conceal_condition", "label": "병세를 대외 비밀에 부치고 녹화 담화로 정상 통치 연출", "expected_impact": "혼란을 일시 은폐하나 발각 시 상상하기 힘든 불신을 낳습니다.", "state_modifiers": {"stability_delta": -4, "money_delta": 0.0, "political_power_delta": -20}}
        ],
        "image_asset_path": "assets/events/gen_pol_succession_crisis.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_gen_pol_corruption_probe",
        "title": "대형 방위산업·금융 복합 비리 특검 수사",
        "description": "군 현대화 사업과 국책 금융기관 융자 과정에서 수조 원대 리베이트가 조성되어 여야 유력 정치인들에게 흘러 들어간 의혹이 적발되었습니다.",
        "category": "정치",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_pp_low"]},
        "choices": [
            {"choice_id": "probe_support_fully", "label": "특검 수사 적극 지원 및 불법 비리 자금 국고 환수", "expected_impact": "정경유착의 고리를 끊어내고 국민 지지를 회복합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 500000000.0, "political_power_delta": 20}},
            {"choice_id": "probe_limit_scope", "label": "안보 기밀 유지 명분으로 군사 프로젝트 수사 제한", "expected_impact": "무기도입 사업 차질을 막으나 봐주기 수사 비판을 자초합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 0.0, "political_power_delta": -10, "military_readiness_delta": 10}},
            {"choice_id": "probe_sweeping_anti_graft_law", "label": "공직자 재산등록 의무화 및 초강력 김영란법식 반부패법 제정", "expected_impact": "국가 청렴도를 획기적으로 개선하는 제도적 결단을 내립니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -100000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_pol_corruption_probe.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })

    # --------------------------------------------------------------------------
    # 5. 첩보 (Intelligence, int) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_int_mole_discovered",
        "title": "국가 최고정보기관 내부 고위 블랙 요원 간첩 적발",
        "description": "국가정보원 작전본부 핵심 고위 간부가 10년 넘게 적성국 정보기관에 아군 비밀 공작원 명단과 도청 암호 체계를 넘겨온 사실이 발각되었습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_intel_exposed"]},
        "choices": [
            {"choice_id": "mole_arrest_and_trial", "label": "간첩 즉각 비공개 체포 및 국가반역죄 극비 군사재판", "expected_impact": "추가 누설을 막고 경종을 울리나 유출된 정보망 복구가 시급합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 20}},
            {"choice_id": "mole_turn_double_agent", "label": "체포를 숨긴 채 역공작(Double Agent)으로 적에게 역정보 주입", "expected_impact": "적의 오판을 유도하는 고위험 정보전의 도박을 겁니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -50000000.0, "political_power_delta": 15}},
            {"choice_id": "mole_overhaul_security_clearance", "label": "전 기관원 대상 거짓말탐지기 및 보안 등급 전면 재심사", "expected_impact": "방첩 기강을 쇄신하나 정보기관 내부 불신과 사기 저하가 발생합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -200000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_int_mole_discovered.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_int_cyber_intrusion",
        "title": "국가 전략 전력망 및 군 지휘통제(C4I) 해킹 침투",
        "description": "배후가 미상인 지능형 지속 위협(APT) 해커 조직이 국가 전력 제어망과 합동참모본부 전술지휘체계의 망분리를 뚫고 악성코드를 심었습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_intel_exposed"]},
        "choices": [
            {"choice_id": "cyber_quarantine_grid", "label": "전산망 즉각 물리적 단절 및 백업 독립망 강제 전환", "expected_impact": "추가 침투를 차단하나 행정 및 물류에 일시적 장애가 발생합니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -250000000.0, "political_power_delta": 10, "military_readiness_delta": 5}},
            {"choice_id": "cyber_offensive_counter_hack", "label": "국가 사이버사령부 공격 전력 동원 적성국 C2 서버 파괴 역공", "expected_impact": "비례적 사이버 보복을 가하나 국제 사이버전으로 확전됩니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -150000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "cyber_invest_defense_infrastructure", "label": "차세대 양자암호 및 국가 사이버 방벽 전면 구축 예산 배정", "expected_impact": "사이버 주권을 근본적으로 강화합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -600000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_int_cyber_intrusion.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_gen_int_assassination_plot",
        "title": "수뇌부 및 해외 주재 대사 암살 모의 첩보 입수",
        "description": "국제 테러 네트워크와 적성국 특수공작조가 연계하여 아군 해외 특명전권대사와 방문 중인 국빈을 겨냥한 폭탄 암살을 계획 중인 정황이 포착되었습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_covert_active"]},
        "choices": [
            {"choice_id": "assassination_special_forces_raid", "label": "특전사 대테러팀 현지 급파 및 공작 거점 선제 급습", "expected_impact": "암살 기도를 사전에 분쇄하나 주권 침해 외교 마찰을 감수합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 25, "military_readiness_delta": 10}},
            {"choice_id": "assassination_emergency_evacuation", "label": "해외 대사관 즉각 폐쇄 및 외교관 군 수송기 비상 철수", "expected_impact": "인명 피해를 완벽히 막으나 외교적 위신에 상처를 입습니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": -10}},
            {"choice_id": "assassination_host_nation_joint_op", "label": "주재국 경찰·정보당국과 공조하여 용의자 합동 검거", "expected_impact": "합법적 공조로 테러범들을 안전하게 법정에 세웁니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -50000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_int_assassination_plot.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_int_satellite_anomaly",
        "title": "군사 정찰위성 전자전 공격 피습 및 궤도 기능 정지",
        "description": "정밀 전략 표적을 감시하던 아군 고해상도 전자광학 군사위성이 의문의 지상 레이저 조사 및 전파 재밍 공격을 받고 통신이 두절되었습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_defcon_le_3"]},
        "choices": [
            {"choice_id": "satellite_aerial_recon_backup", "label": "고고도 무인정찰기(글로벌호크) 및 정찰기 긴급 비상 체공", "expected_impact": "정찰 공백을 메우나 항공유와 작전 운용비가 급증합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -350000000.0, "political_power_delta": 10, "military_readiness_delta": 10}},
            {"choice_id": "satellite_ally_intel_share", "label": "동맹국에 정찰위성 실시간 위성 영상 긴급 지원 요청", "expected_impact": "감시망을 즉시 복구하나 동맹국에 대한 정보 종속이 깊어집니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": -10}},
            {"choice_id": "satellite_anti_satellite_warning", "label": "우주 자산 공격을 무력 도발로 규정하고 대사관 초치 경고", "expected_impact": "대외적으로 강경한 입장을 천명합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": 0.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_int_satellite_anomaly.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_gen_int_double_agent_offer",
        "title": "적성국 핵심 군사정보장교의 극비 전향 및 망명 제의",
        "description": "적성국 총참모부 정보총국 소속 현역 대령이 제3국 안가 접촉을 통해 적국의 핵무기 배치도와 전시 작전계획 전체를 넘기는 대가로 망명을 제의했습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_covert_active"]},
        "choices": [
            {"choice_id": "double_agent_accept_extract", "label": "망명 수용 및 비밀 공작조 투입 야간 특수 탈출 작전", "expected_impact": "최고급 전략 기밀을 손에 넣으나 작전 실패 시 극심한 파장이 따릅니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 30, "military_readiness_delta": 15}},
            {"choice_id": "double_agent_keep_in_place", "label": "탈출 보류 및 적국 내부에 잔류시켜 상시 첩보 보고 지시", "expected_impact": "지속적 기밀 파이프라인을 유지하나 발각될 위험이 극도로 높습니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -100000000.0, "political_power_delta": 20}},
            {"choice_id": "double_agent_reject_trap", "label": "역공작 함정으로 판단하고 즉각 접촉 차단 및 철수", "expected_impact": "아군 공작망의 안전을 철저히 보호합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 0}}
        ],
        "image_asset_path": "assets/events/gen_int_double_agent_offer.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_int_leaked_cables",
        "title": "외교 전신문 수만 건 해킹 폭로 사태",
        "description": "폭로 전문 사이트에 자국 외교관들이 본국에 보고한 타국 정상들에 대한 원색적 평가와 비공식 이면 합의 내용이 대거 공개되어 외교적 대재앙이 닥쳤습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_intel_exposed"]},
        "choices": [
            {"choice_id": "cables_diplomatic_apology_tour", "label": "피해국 정상들에게 직접 유감 표명 및 신뢰 재확인 특사 파견", "expected_impact": "동맹 균열을 봉합하려 애쓰나 외교적 위신이 크게 실추됩니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -150000000.0, "political_power_delta": -20}},
            {"choice_id": "cables_deny_authenticity", "label": "문건의 진위 불인정 및 불법 해킹 범죄에 대한 국제 수사 촉구", "expected_impact": "공식 시인을 회피하나 국제 외교가의 냉소를 받습니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -50000000.0, "political_power_delta": 10}},
            {"choice_id": "cables_hunt_down_whistleblowers", "label": "유출 가담자 및 폭로 플랫폼 대상 전 세계적 체포 영장 청구", "expected_impact": "국가 기밀 보호 의지를 과시합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_int_leaked_cables.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gen_int_sabotage_refinery",
        "title": "국가 전략 정유시설 정밀 사보타주 폭발",
        "description": "국내 최대 원유 비축 기지와 정유 콤비나트 밸브실에서 정밀 시한폭약이 폭발하여 화재가 발생하고 전국 유류 공급에 비상이 걸렸습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_covert_active"]},
        "choices": [
            {"choice_id": "refinery_release_strategic_reserve", "label": "전략 비축유 전격 방출 및 소방·복구 인력 총동원", "expected_impact": "유류 파동을 진화하나 국가 비상 비축량이 급감합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 10}},
            {"choice_id": "refinery_declare_industrial_state_of_emergency", "label": "전국 산업 시설 군 병력 배치 및 비상 방호 태세 발령", "expected_impact": "추가 테러를 원천 차단하나 사회적 긴장감이 팽배해집니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -250000000.0, "political_power_delta": 20, "military_readiness_delta": 10}},
            {"choice_id": "refinery_covert_retaliation", "label": "테러 배후 적성국 에너지 파이프라인에 대칭적 특수 사보타주", "expected_impact": "적에게 뼈아픈 응징을 가하나 전면적 그림자 전쟁에 돌입합니다.", "state_modifiers": {"stability_delta": -1, "money_delta": -300000000.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_int_sabotage_refinery.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_int_terror_cell_tip",
        "title": "수도 지하철 다중 밀집 지역 연쇄 테러 첩보",
        "description": "해외 우방국 정보기관으로부터 자국 수도 도심 지하철 환승역에 화학 가스 및 사제 폭탄 공격을 가하려는 자생 테러 셀의 구체적 움직임이 통보되었습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_covert_active"]},
        "choices": [
            {"choice_id": "terror_tip_swat_preemptive_bust", "label": "경찰특공대 선제 급습으로 은신처 소탕 및 전원 체포", "expected_impact": "대참사를 사전에 완벽히 막아내고 국민을 안도하게 합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -100000000.0, "political_power_delta": 25}},
            {"choice_id": "terror_tip_metro_security_lockdown", "label": "지하철 전 노선 불심검문 및 금속탐지 검색대 전면 배치", "expected_impact": "안전성을 극대화하나 출퇴근 극심한 교통 정체와 시민 불편이 초래됩니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -200000000.0, "political_power_delta": 10}},
            {"choice_id": "terror_tip_controlled_surveillance", "label": "상선 추적을 위한 감시망 유지 및 무기 인수 현장 덮치기", "expected_impact": "배후 공급책까지 일망타진하는 고위험 완벽 소탕을 노립니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -50000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_int_terror_cell_tip.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_gen_int_defector_scientist",
        "title": "적성국 WMD 핵·생화학 수석 연구원 극비 망명",
        "description": "적국의 우라늄 농축 및 대량살상무기(WMD) 개발 프로그램을 총괄하던 수석 핵물리학자가 핵탄두 설계도 마이크로필름을 들고 국경을 넘어왔습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_covert_active"]},
        "choices": [
            {"choice_id": "defector_secure_safehouse", "label": "최고 등급 안가 보호 및 WMD 핵심 설계 데이터 정밀 분석", "expected_impact": "적성국 핵무기 약점을 완벽히 파악하고 방어 전략을 업그레이드합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -150000000.0, "political_power_delta": 30, "military_readiness_delta": 15}},
            {"choice_id": "defector_un_iaea_presentation", "label": "IAEA 및 UN 안보리에 증언 및 적국 불법 핵개발 폭로", "expected_impact": "적국에 강력한 국제 제재를 이끌어내며 외교적 압승을 거둡니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 25}},
            {"choice_id": "defector_swap_for_detainees", "label": "적국의 억류 아군 포로와 비공개 비밀 맞교환 협상", "expected_impact": "아군 국민을 구출하나 전략적 무기를 잃습니다.", "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_int_defector_scientist.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gen_int_disinformation_campaign",
        "title": "적성국 사이버 심리전 부대의 여론 조작 및 가짜뉴스",
        "description": "적국 군 정보부가 조직한 댓글 부대와 딥페이크 가짜 뉴스가 인터넷 포털과 언론에 대량 유포되어 정부 정책에 대한 국민적 불신을 증폭시키고 있습니다.",
        "category": "첩보",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_intel_exposed"]},
        "choices": [
            {"choice_id": "disinfo_factcheck_taskforce", "label": "정부 합동 팩트체크 TF 발족 및 실시간 왜곡 보도 반박", "expected_impact": "진실을 밝혀 여론을 차분하게 수습합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -50000000.0, "political_power_delta": 10}},
            {"choice_id": "disinfo_block_foreign_botnets", "label": "해외 불법 IP 및 트롤 계정 전면 차단 행정명령", "expected_impact": "조작 파이프라인을 끊어내나 인터넷 검열 논란이 일어납니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 15}},
            {"choice_id": "disinfo_counter_propaganda", "label": "적성국 국민을 겨냥한 대북·대외 라디오 및 자유의 소리 심리전 방송", "expected_impact": "적의 안방에 맞불 심리전을 전개합니다.", "state_modifiers": {"stability_delta": 0, "money_delta": -150000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_int_disinformation_campaign.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "radio_chirp"
    })

    # --------------------------------------------------------------------------
    # 6. 사회 (Society, soc) - 10 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gen_soc_mass_protest",
        "title": "수도 도심 백만 군중 반정부 규탄 촛불집회",
        "description": "고물가와 양극화, 국정 실정에 분노한 수백만 명의 시민들이 도심 광장에 집결하여 정권 퇴진과 전면 쇄신을 요구하는 거대한 평화 촛불을 밝혔습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_unrest_high"]},
        "choices": [
            {"choice_id": "protest_dialogue_and_reform", "label": "시민 대표단 청와대 초청 대화 및 파격적 민생안정 대책 발표", "expected_impact": "사태를 평화적으로 수습하고 국정을 안정시키나 막대한 재정이 투입됩니다.", "state_modifiers": {"stability_delta": 5, "money_delta": -700000000.0, "political_power_delta": 15}},
            {"choice_id": "protest_police_line_contain", "label": "차벽 설치 및 평화 집회 유도 무마 태세 유지", "expected_impact": "충돌을 피하며 집회 열기가 식기를 기다립니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": -10}},
            {"choice_id": "protest_hardline_disperse", "label": "불법 집회 규정 물대포 살수 및 주동자 사법처리 강경 진압", "expected_impact": "광장을 강제로 청소하나 시민사회의 거대한 저항과 정권 퇴진 운동으로 번집니다.", "state_modifiers": {"stability_delta": -6, "money_delta": -200000000.0, "political_power_delta": 25}}
        ],
        "image_asset_path": "assets/events/gen_soc_mass_protest.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_student_uprising",
        "title": "주요 명문대 동맹휴학 및 청년층 총궐기",
        "description": "청년 실업률 급등과 대학 등록금 인상에 반발하여 전국 50여 개 주요 대학 총학생회가 동맹휴학을 결의하고 국회 앞 가두행진에 돌입했습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_unrest_high"]},
        "choices": [
            {"choice_id": "student_youth_employment_package", "label": "청년 국가 일자리 뉴딜 및 반값 등록금 국가장학금 신설", "expected_impact": "청년층의 분노를 잠재우고 미래 세대 투자를 확대합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 20}},
            {"choice_id": "student_university_compromise", "label": "대학 총장단과 협의하여 등록금 동결 가이드라인 제시", "expected_impact": "재정 투입 없이 갈등을 봉합하나 근본적 청년 불만을 해소하진 못합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -50000000.0, "political_power_delta": 5}},
            {"choice_id": "student_strict_law_enforcement", "label": "수업 거부 주동 학생 징계 권고 및 도로 점거 엄단", "expected_impact": "법질서를 확립하나 젊은 유권자층의 지지를 영구히 잃습니다.", "state_modifiers": {"stability_delta": -2, "money_delta": 0.0, "political_power_delta": -15}}
        ],
        "image_asset_path": "assets/events/gen_soc_student_uprising.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "bunker_ambient"
    })
    events.append({
        "id": "event_gen_soc_ethnic_riot",
        "title": "대도시 외곽 빈민가·이민자 밀집 구역 유혈 폭동",
        "description": "경찰의 불심검문 중 발생한 사망 사고를 도화선으로 대도시 외곽 이민자 거주 구역에서 차량 방화와 관공서 습격 등 격렬한 유혈 폭동이 발발했습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_unrest_high"]},
        "choices": [
            {"choice_id": "ethnic_curfew_gendarmerie", "label": "야간 통행금지령 선포 및 무장 헌병대 투입 치안 회복", "expected_impact": "폭동을 신속히 진압하나 사회적 분열과 소수자들의 원한이 깊어집니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 20}},
            {"choice_id": "ethnic_community_investment", "label": "낙후 거주지 도시재생 펀드 긴급 투입 및 차별금지 정책 수립", "expected_impact": "사회 통합을 향한 구조적 치유를 시작합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -600000000.0, "political_power_delta": 10}},
            {"choice_id": "ethnic_civic_mediation_leaders", "label": "종교·지역 사회 지도자들과의 합동 중재위원회 구성", "expected_impact": "평화적 대화로 충돌을 완화합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -50000000.0, "political_power_delta": 5}}
        ],
        "image_asset_path": "assets/events/gen_soc_ethnic_riot.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_epidemic_outbreak",
        "title": "변종 고병원성 바이러스 전국 확산 위기",
        "description": "치명률과 전파력이 높은 신종 호흡기 전염병이 항구 도시를 중심으로 급속히 번져 중환자 병상이 포화 상태에 직면하고 경제 활동이 마비되고 있습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_disaster_window"]},
        "choices": [
            {"choice_id": "epidemic_lockdown_quarantine", "label": "발생 지역 전면 봉쇄 및 국가 격리 방역 체제 가동", "expected_impact": "바이러스 확산을 차단하나 자영업자와 지역 경제가 치명상을 입습니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -800000000.0, "political_power_delta": 15}},
            {"choice_id": "epidemic_universal_testing_vaccine", "label": "신속 진단키트 전국 보급 및 해외 백신 물량 긴급 확보", "expected_impact": "의료 붕괴를 막고 사태를 조기 통제합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -1000000000.0, "political_power_delta": 20}},
            {"choice_id": "epidemic_mitigation_natural_immunity", "label": "고위험군 선별 보호 및 경제 활동 전면 유지 완화 전략", "expected_impact": "경제 피해를 최소화하나 사망자 급증으로 여론의 뭇매를 맞습니다.", "state_modifiers": {"stability_delta": -4, "money_delta": -200000000.0, "political_power_delta": -20}}
        ],
        "image_asset_path": "assets/events/gen_soc_epidemic_outbreak.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_earthquake_regional",
        "title": "수도권 인접 내륙 진도 7.2 강진 발생",
        "description": "새벽 시간대 인구 밀집 지역 인근 단층대에서 강진이 발생하여 노후 건물들이 붕괴하고 도로와 가스관이 파열되는 대형 참사가 벌어졌습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_disaster_window"]},
        "choices": [
            {"choice_id": "earthquake_disaster_zone_military", "label": "특별재난지역 선포 및 군 병력 5만 명 구호 투입", "expected_impact": "인명 구조 골든타임을 확보하고 민심을 신속히 안정시킵니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -600000000.0, "political_power_delta": 20, "military_readiness_delta": -10}},
            {"choice_id": "earthquake_international_aid", "label": "국제연합(UN) 및 우방국 긴급 구호대 수용 및 물자 요청", "expected_impact": "구호 부담을 나누고 국제 연대를 다집니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 10}},
            {"choice_id": "earthquake_seismic_retrofitting_law", "label": "전국 건축물 내진 설계 의무화 및 재난기금 확충 입법", "expected_impact": "장기적 국가 방재 체계를 근본적으로 혁신합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_soc_earthquake_regional.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_flood_major",
        "title": "기상이변 100년 만의 기록적 폭우와 주요 댐 범람 위기",
        "description": "열대성 폭우가 연일 쏟아지며 국가 주요 강 하류가 범람하고 핵심 수력발전 댐 수위가 한계에 도달해 대규모 수해 침수 피해가 발생했습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_disaster_window"]},
        "choices": [
            {"choice_id": "flood_evacuate_and_release", "label": "하류 주민 전원 긴급 대피령 및 수문 방류 조치", "expected_impact": "댐 붕괴 참사를 막으나 하류 농경지와 공단 침수를 감수해야 합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -400000000.0, "political_power_delta": 10}},
            {"choice_id": "flood_hold_water_reinforce_dykes", "label": "수문 방류 억제 및 공병부대 제방 모래주머니 사수 작전", "expected_impact": "주택 침수를 막기 위해 극한의 방어전을 펼칩니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 15, "military_readiness_delta": -5}},
            {"choice_id": "flood_comprehensive_basin_water_project", "label": "4대 하천 유역 치수 및 빗물 지하저류조 대형 국책 사업 추진", "expected_impact": "근원적 홍수 방어 인프라를 건설합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 20}}
        ],
        "image_asset_path": "assets/events/gen_soc_flood_major.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_industrial_disaster",
        "title": "국가 핵심 석유화학 콤비나트 독성 가스 폭발 참사",
        "description": "해안 공업단지 내 대형 화학공장에서 맹독성 유독가스가 누출·폭발하여 수십 명의 사상자가 발생하고 유독 구름이 인근 주거지로 확산 중입니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_disaster_window"]},
        "choices": [
            {"choice_id": "industrial_evacuation_decontamination", "label": "반경 20km 주민 소개 및 화생방 방호사령부 투입 제독", "expected_impact": "신속한 전문 군사 제독으로 2차 피해를 차단합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -350000000.0, "political_power_delta": 15, "military_readiness_delta": -5}},
            {"choice_id": "industrial_punish_corporation", "label": "해당 대기업 경영진 형사 입건 및 안전 기준 위반 전면 수사", "expected_impact": "기업의 안전 불감증을 엄벌하여 국민적 공분을 달랩니다.", "state_modifiers": {"stability_delta": 3, "money_delta": 100000000.0, "political_power_delta": 20}},
            {"choice_id": "industrial_hazard_containment_wall", "label": "방호벽 설치 및 오염수 해양 유출 방지 차수벽 긴급 시공", "expected_impact": "해양 환경 오염을 철저히 막아냅니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -250000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_soc_industrial_disaster.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_food_shortage",
        "title": "국제 곡물가 폭등과 국가 전략 식량 수급 위기",
        "description": "세계적 가뭄과 곡물 수출국의 금수 조치로 밀과 쌀, 대두 등 주요 사료 및 곡물 가격이 3배 폭등하여 서민 장바구니 물가가 붕괴하고 있습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_inflation_high"]},
        "choices": [
            {"choice_id": "food_price_cap_subsidy", "label": "기본 식료품 정부 최고가격제 도입 및 가격 차액 국고 보조", "expected_impact": "서민 밥상 물가를 안정시키나 재정 부담이 막대합니다.", "state_modifiers": {"stability_delta": 4, "money_delta": -600000000.0, "political_power_delta": 15}},
            {"choice_id": "food_import_diversification", "label": "남미·동남아 곡물 직도입 비상 통상 사절단 파견", "expected_impact": "안정적인 수입 다변화 공급망을 개척합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 10}},
            {"choice_id": "food_rationing_quota", "label": "사재기 엄단 및 국가 전략 비축미 긴급 배급제 시행", "expected_impact": "필수 칼로리 공급을 보장하나 전시대 배급 불안감을 조장합니다.", "state_modifiers": {"stability_delta": -2, "money_delta": -100000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_soc_food_shortage.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "bunker_ambient"
    })
    events.append({
        "id": "event_gen_soc_heatwave",
        "title": "사상 최악의 극한 열파와 국가 전력망 붕괴",
        "description": "낮 최고기온이 40도를 웃도는 기록적 폭염이 한 달 넘게 지속되어 온열 질환자가 속출하고 예비 전력률이 1% 미만으로 떨어져 블랙아웃 위기에 처했습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_disaster_window"]},
        "choices": [
            {"choice_id": "heatwave_rolling_blackouts", "label": "대형 산업체 강제 조업 단축 및 주거지 순환단전 실시", "expected_impact": "전력망 붕괴는 막아내나 산업 생산성에 막대한 손실을 입습니다.", "state_modifiers": {"stability_delta": -3, "money_delta": -400000000.0, "political_power_delta": 10}},
            {"choice_id": "heatwave_emergency_peaker_plants", "label": "예비 가스터빈 비상 발전소 풀가동 및 냉방비 긴급 지원", "expected_impact": "전력 공급을 버텨내고 취약계층 인명을 보호합니다.", "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 20}},
            {"choice_id": "heatwave_smart_grid_mandate", "label": "전력망 디지털화 및 스마트 그리드 조기 구축 특별법", "expected_impact": "전력 수급의 근본적 효율성을 제고합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -350000000.0, "political_power_delta": 15}}
        ],
        "image_asset_path": "assets/events/gen_soc_heatwave.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gen_soc_labor_migration_crisis",
        "title": "국경 분쟁지 난민 유입과 외국인 노동력 갈등",
        "description": "주변 분쟁국으로부터 수만 명의 난민과 이주민이 국경을 넘어 대거 유입되면서 국경 수용 시설이 포화되고 내국인 일자리 침해 갈등이 격화되었습니다.",
        "category": "사회",
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": ["state_unrest_high"]},
        "choices": [
            {"choice_id": "migration_humanitarian_integration", "label": "인도주의적 수용 및 제조업·농촌 합법 취업 비자 발급", "expected_impact": "국제적 찬사를 받고 산업 인력난을 해소하나 문화 갈등을 치러야 합니다.", "state_modifiers": {"stability_delta": 1, "money_delta": -200000000.0, "political_power_delta": 10}},
            {"choice_id": "migration_border_wall_deport", "label": "국경 차단 철조망 강화 및 불법 월경자 즉각 강제 퇴거", "expected_impact": "국경 안보를 엄격히 지키나 인도주의 단체들의 맹비난을 받습니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 20}},
            {"choice_id": "migration_unhcr_buffer_camps", "label": "UNHCR과 공동으로 완충 지대에 임시 난민 캠프 설치 및 재정 지원", "expected_impact": "국내 직접 유입을 막고 국제 기구와 분담합니다.", "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 10}}
        ],
        "image_asset_path": "assets/events/gen_soc_labor_migration_crisis.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })

    return events
