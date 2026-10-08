"""
Nation-Unique Event Builder: 60 Events (10 Playable Nations x 6 Events)
Strictly adheres to docs/CONTENT_PLAN.md §2.1 ~ §2.10 and docs/DATA_SCHEMA.md.
"""

def get_nations_unique_part1():
    events = []

    # --------------------------------------------------------------------------
    # 1. 대한민국 (KOR) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_kor_2000_08_family_reunion",
        "title": "8·15 이산가족 상봉과 남북 인도주의 교류",
        "description": "2000년 8월 15일 광복절, 6·15 남북공동선언의 첫 결실로 반세기 만에 서울과 평양에서 역사적인 제1차 남북 이산가족 상봉이 동시에 성사되었습니다. 눈물의 상봉이 전파를 타며 민족 화해의 열기가 고조되었으나, 비전향 장기수 송환과 국군포로·납북자 문제 해결을 둘러싼 보혁 갈등이 대두되었습니다.",
        "category": "사회",
        "trigger": {"year": 2000, "month": 8, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_expand_reunions",
                "label": "이산가족 면회소 상설화 및 서신 교환·화상 상봉 정례화 추진",
                "expected_impact": "남북 인도주의 협력을 제도화하여 국민적 지지를 얻으나 대북 쌀·비료 지원 예산이 수반됩니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -400000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "kor_demand_pow_abductee_reciprocity",
                "label": "국군포로 및 납북자 생사 확인을 전제조건으로 상호주의 엄격 적용",
                "expected_impact": "보수 여론의 지지를 얻으나 북측의 반발로 후속 상봉 행사가 무기한 연기될 위험이 있습니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 10}
            },
            {
                "choice_id": "kor_red_cross_depoliticization",
                "label": "적십자사 중심의 순수 민간 채널 위임 및 정치적 논란 분리",
                "expected_impact": "정치적 부담을 덜어내며 안정적인 상봉 행사를 이어갑니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -200000000.0, "political_power_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/kor_2000_08_family_reunion.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_kor_2002_12_candlelight_election",
        "title": "미군 장갑차 여중생 압사 사건 촛불시위와 16대 대선",
        "description": "2002년 겨울, 미군 장갑차에 희생된 신효순·심미선 양 사건의 미 군사법원 무죄 평결을 계기로 광화문 광장에 수만 개의 촛불이 타올랐습니다. 한미 주둔군지위협정(SOFA) 개정 요구와 자존 외교 열풍이 16대 대통령 선거 정국의 최대 변수로 떠올랐습니다.",
        "category": "정치",
        "trigger": {"year": 2002, "month": 12, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_demand_sofa_revision",
                "label": "한미 SOFA 전면 개정 요구 및 수평적 동맹 외교 천명",
                "expected_impact": "국민적 자존감과 정치력을 결집하나 워싱턴의 불신과 주한미군 감축 위협을 촉발합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -200000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "kor_appease_alliance_quiet_diplomacy",
                "label": "한미 안보동맹 우선 확인 및 실무 차원의 운용 개선 합의",
                "expected_impact": "안보 공백을 차단하나 촛불 민심의 거센 저항과 정권 지지율 하락에 직면합니다.",
                "state_modifiers": {"stability_delta": -3, "money_delta": 0.0, "political_power_delta": -15}
            },
            {
                "choice_id": "kor_joint_investigation_statute",
                "label": "한미 합동조사위원회 상설화 및 형사관할권 예외 제한 조항 신설",
                "expected_impact": "여론과 동맹 사이에서 실리적 절충점을 도출합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -100000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/kor_2002_12_candlelight_election.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_kor_2003_06_kaesong_groundbreaking",
        "title": "개성공업지구 착공과 남북 경제협력의 실험",
        "description": "2003년 6월 30일, 군사분계선 너머 개성특구에서 개성공단 1단계 건설 착공식이 열렸습니다. 남측의 자본·기술과 북측의 토지·노동력이 결합하는 평화경제의 실험장이 열렸으나, 전략물자 반출 통제와 2차 북핵 위기의 소용돌이 속에서 사업의 지속성에 대한 우려가 상존합니다.",
        "category": "경제",
        "trigger": {"year": 2003, "month": 6, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_kaesong_scale_up",
                "label": "국책 기반시설 전액 선투자 및 중소 제조기업 입주 특혜 금융",
                "expected_impact": "중소제조업의 한계 돌파구를 열고 군사적 완충지대를 확보하나 막대한 국고가 투입됩니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1200000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "kor_kaesong_commercial_caution",
                "label": "북핵 진행 상황과 연계한 엄격한 단계별 시범단지 위주 추진",
                "expected_impact": "정치적 리스크를 통제하나 사업 추진 동력이 약화됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 5}
            },
            {
                "choice_id": "kor_kaesong_international_park",
                "label": "외국계 기업 유치 및 다국적 공단 전환을 통한 안보 볼모화 방지",
                "expected_impact": "공단의 국제화를 통해 북한의 일방적 폐쇄 리스크를 원천 봉쇄합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -600000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/kor_2003_06_kaesong_groundbreaking.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_kor_2004_02_zaytun_dispatch",
        "title": "자이툰 부대 이라크 평화재건사단 파병 국회 표결",
        "description": "2004년 2월, 미국의 이라크 추가 파병 요청에 부응하여 3,000명 규모의 자이툰 부대를 쿠르드 자치지역 아르빌로 파견하는 동의안이 국회에 상정되었습니다. 동맹에 대한 의무와 국가 신인도 제고를 주장하는 찬성론과, 침략전쟁 동조 반대를 외치는 시민사회의 대규모 반대 시위가 정면충돌했습니다.",
        "category": "군사",
        "trigger": {"year": 2004, "month": 2, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_dispatch_peace_reconstruction",
                "label": "자이툰 부대 파병 가결 및 쿠르드 지역 민군작전(재건·의료) 전념",
                "expected_impact": "한미동맹을 굳건히 다지고 전후 재건 진출 발판을 마련하나 국내 진보 진영의 거센 반발을 삽니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -800000000.0, "political_power_delta": 15, "military_readiness_delta": 10}
            },
            {
                "choice_id": "kor_reject_dispatch_un_condition",
                "label": "유엔 평화유지군 전환 전까지 파병 전면 유보 및 거부",
                "expected_impact": "국민 여론의 지지를 얻으나 미국과의 주한미군 재배치 협상에서 막대한 압박을 받습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 200000000.0, "political_power_delta": -20}
            },
            {
                "choice_id": "kor_downscale_to_medical_transport",
                "label": "병력을 500명 이하 의료·수송 지원단으로 대폭 축소 파견",
                "expected_impact": "비용과 국내 반발을 줄이는 절충안이나 동맹국으로부터 미온적이라는 평가를 받습니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/kor_2004_02_zaytun_dispatch.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_kor_2007_07_afghan_hostage_crisis",
        "title": "아프가니스탄 샘물교회 선교단 탈레반 피랍 사태",
        "description": "2007년 7월 19일, 아프가니스탄 가즈니주 도로에서 한국인 봉사단 23명이 탈레반 무장세력에 납치되었습니다. 인질 2명이 살해되는 비극 속에 정부는 직접 대면 협상이라는 전례 없는 외교 결단을 내려야 했으며, 피랍자의 무분별한 위험지역 입국에 대한 국민적 공분과 국가의 보호 의무가 도마에 올랐습니다.",
        "category": "첩보",
        "trigger": {"year": 2007, "month": 7, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_direct_negotiation_release",
                "label": "국정원 직통 대면 협상 및 연내 동의·다산부대 철군 이행으로 전원 석방",
                "expected_impact": "잔여 인질 21명을 무사 구출하나 테러범과의 직접 협상 선례로 국제적 논란을 부릅니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "kor_special_forces_raid_plan",
                "label": "미 특수전사령부 공조 707특임대 현지 파견 무력 구출 작전 검토",
                "expected_impact": "테러 굴복을 거부하는 강경 노선을 세우나 인질들의 전원 희생 위험을 감수해야 합니다.",
                "state_modifiers": {"stability_delta": -4, "money_delta": -600000000.0, "political_power_delta": 15, "military_readiness_delta": 10}
            },
            {
                "choice_id": "kor_passport_law_criminalize",
                "label": "위험 국가 여행금지국 지정(여권법 개정) 및 민간 무단 출국 엄벌",
                "expected_impact": "재발 방지를 위한 제도적 안전장치를 확립합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/kor_2007_07_afghan_hostage_crisis.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_kor_2008_05_beef_candlelight",
        "title": "미국산 쇠고기 수입 재개 합의와 대규모 촛불시위",
        "description": "2008년 5월, 한미 정상회담 직전 타결된 미국산 쇠고기 수입 위생조건 개정 합의로 광우병 위험 논란이 촉발되며 서울 청계광장과 광화문에 매일 밤 수십만 명의 시민들이 모여들었습니다. 국민 식탁 주권과 검역 주권 침해 논란이 번지며 신임 정권의 국정 동력이 조기에 급격히 마비되었습니다.",
        "category": "사회",
        "trigger": {"year": 2008, "month": 5, "target_country": "KOR"},
        "choices": [
            {
                "choice_id": "kor_renegotiate_beef_30months",
                "label": "미국과의 추가 협상으로 30개월령 이상 쇠고기 수입 전면 차단 관철",
                "expected_impact": "국민적 불신을 누그러뜨리고 국정을 정상화하나 대미 통상 관계에서 추가 양보를 요구받습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "kor_enforce_law_and_order",
                "label": "불법 도심 집회 엄정 대처 및 명박산성 차벽 설치로 법치 확립",
                "expected_impact": "보수 지지층을 결집하나 국민적 저항과 민심 이반이 걷잡을 수 없이 격화됩니다.",
                "state_modifiers": {"stability_delta": -6, "money_delta": -200000000.0, "political_power_delta": -15}
            },
            {
                "choice_id": "kor_massive_livestock_subsidies",
                "label": "한우 농가 피해 전액 보전 직불금 신설 및 원산지 표시제 의무화",
                "expected_impact": "축산 농가의 반발을 달래고 먹거리 불안을 해소하나 국가 재정이 소요됩니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1200000000.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/kor_2008_05_beef_candlelight.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })

    # --------------------------------------------------------------------------
    # 2. 미국 (USA) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_usa_2001_10_patriot_act",
        "title": "애국법(USA PATRIOT Act) 제정과 국가 안보 통제 강화",
        "description": "2001년 10월 26일, 9·11 테러의 충격 속에 테러 차단과 수사기관의 전자감청·영장 없는 구금 권한을 대폭 확대한 애국법이 의회를 통과했습니다. 시민 자유와 헌법상 권리 침해 논란이 거세게 일었습니다.",
        "category": "정치",
        "trigger": {"year": 2001, "month": 10, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_patriot_sign_full",
                "label": "애국법 즉각 서명 및 국토안보부(DHS) 창설로 통합 지휘 체계 구축",
                "expected_impact": "대테러 첩보 역량을 극대화하나 민권 단체의 반발과 소송전에 직면합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -2000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "usa_patriot_sunset_clauses",
                "label": "도청·구금 권한에 엄격한 일몰조항(Sunset) 및 사법부 감시 삽입",
                "expected_impact": "시민권 침해 우려를 완화하며 초당적 합의를 형성합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1000000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "usa_patriot_narrow_focus",
                "label": "해외 정보기관 간 정보 공유 개선에만 국한하고 국내 사찰 배제",
                "expected_impact": "자유주의적 가치를 지키나 FBI와 CIA의 권한 갈등이 지속됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/usa_2001_10_patriot_act.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_usa_2001_12_enron_collapse",
        "title": "엔론(Enron) 파산 사태와 사베인스-옥슬리 회계 개혁법",
        "description": "2001년 12월, 미국 최대 에너지 거래 기업 엔론이 수십억 달러에 달하는 분식회계와 특수목적회사 은폐가 드러나며 파산했습니다. 굴지의 회계법인 아서 앤더슨이 해체되고 월가 기업들의 회계 불투명성에 대한 신뢰가 붕괴했습니다.",
        "category": "경제",
        "trigger": {"year": 2001, "month": 12, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_sarbanes_oxley_strict",
                "label": "사베인스-옥슬리법 통과 및 최고경영진 회계부정 형사처벌 강화",
                "expected_impact": "시장 투명성을 복원하나 기업들의 준법 감시 비용이 급증합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "usa_enron_deregulation_defense",
                "label": "과잉 규제 방지 및 민간 신용평가기관 자율 정화 유도",
                "expected_impact": "기업 친화적 기조를 유지하나 국민들의 부패 척결 요구에 역행합니다.",
                "state_modifiers": {"stability_delta": -3, "money_delta": 500000000.0, "political_power_delta": -15}
            },
            {
                "choice_id": "usa_sec_enforcement_funding",
                "label": "증권거래위원회(SEC) 수사인력 2배 증원 및 금융사기 특별수사본부 가동",
                "expected_impact": "금융 범죄 수사 역량을 획기적으로 높입니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/usa_2001_12_enron_collapse.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_usa_2002_10_iraq_aumf",
        "title": "이라크 무력사용 승인 결의안(AUMF) 의회 통과",
        "description": "2002년 10월 16일, 미 의회는 사담 후세인 정권에 대한 대통령의 군사력 사용을 전면 승인하는 AUMF를 초당적으로 통과시켰습니다. 백악관의 전쟁 드라이브에 합법적 날개가 달렸으나 탈냉전 이후 미국의 패권적 일방주의가 본격화되었습니다.",
        "category": "군사",
        "trigger": {"year": 2002, "month": 10, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_aumf_unilateral_mobilization",
                "label": "유엔 추가 결의 없이 다국적 연합군 독자 편성 및 페르시아만 전진 배치",
                "expected_impact": "군사 작전 주도권을 쥐고 신속한 정권 교체를 노리나 외교적 고립을 자초합니다.",
                "state_modifiers": {"stability_delta": -1, "money_delta": -3000000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "usa_aumf_unsc_weapon_inspections",
                "label": "유엔 안보리 사찰단(UNMOVIC) 최종 현장 검증을 거쳐 개전 명분 확보",
                "expected_impact": "국제적 명분을 축적하나 기습 효과가 상실되고 전비가 낭비됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -1000000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "usa_aumf_deterrence_containment",
                "label": "비행금지구역 감시와 경제 제재만 유지하는 스마트 봉쇄 노선",
                "expected_impact": "전면전의 수렁을 피하나 네오콘과 군산복합체의 거센 반발을 삽니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 1000000000.0, "political_power_delta": -20}
            }
        ],
        "image_asset_path": "assets/events/usa_2002_10_iraq_aumf.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_usa_2004_04_abu_ghraib",
        "title": "이라크 아부그라이브 교도소 포로 학대 폭로와 도덕적 위기",
        "description": "2004년 4월 말, 바그다드 인근 아부그라이브 교도소에서 미군 헌병들이 이라크인 수감자들을 고문하고 능욕하는 충격적인 사진들이 CBS 방송을 통해 공개되었습니다. '자유와 민주주의의 전파'라는 미국의 전쟁 명분이 회복할 수 없는 치명타를 입었습니다.",
        "category": "군사",
        "trigger": {"year": 2004, "month": 4, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_abu_ghraib_full_accountability",
                "label": "지휘부 지휘책임 엄벌 및 제네바 협약 엄격 준수 선언",
                "expected_impact": "도덕적 신뢰를 일부 회복하나 군부 사기가 저하됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "usa_abu_ghraib_rogue_soldiers_framing",
                "label": "일탈한 하급 병사들의 개인 범죄로 규정하고 신속한 군사재판 종결",
                "expected_impact": "국방부 고위층을 보호하나 아랍권의 반미 분노가 극에 달합니다.",
                "state_modifiers": {"stability_delta": -4, "money_delta": 0.0, "political_power_delta": -15}
            },
            {
                "choice_id": "usa_abu_ghraib_pr_campaign",
                "label": "중동 공공외교 방송국(알후라 등) 예산 증액 및 인도적 학교 건설",
                "expected_impact": "공공외교로 이미지를 개선하려 시도하나 비용이 소요됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -600000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/usa_2004_04_abu_ghraib.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_usa_2007_01_the_surge",
        "title": "이라크 2만 명 증파(The Surge) 결단과 페트레이어스 교리",
        "description": "2007년 1월, 이라크 종파 내전이 걷잡을 수 없이 악화되자 조지 W. 부시 대통령은 의회와 여론의 반대를 무릅쓰고 미군 2만 명을 긴급 증파하는 '서지(The Surge)' 전략을 결단했습니다. 주민 보호와 수니파 부족 포용(안바르 각성)을 핵심으로 하는 대반군 작전이 시작되었습니다.",
        "category": "군사",
        "trigger": {"year": 2007, "month": 1, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_surge_full_deployment",
                "label": "5개 전투여단 전진 배치 및 수니파 부족 지원금 직불제 가동",
                "expected_impact": "폭력 사태를 획기적으로 진정시키나 막대한 추가 전비와 병력 피로가 가중됩니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -3500000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "usa_surge_iraq_study_group",
                "label": "이라크 연구그룹(ISG) 권고 수용: 단계적 철군 및 이란·시리아와의 외교 협상",
                "expected_impact": "전쟁 비용을 절감하나 미군의 조기 패퇴라는 인상을 남깁니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 1500000000.0, "political_power_delta": -10}
            },
            {
                "choice_id": "usa_surge_drone_and_special_ops",
                "label": "대규모 지상군 대신 무인기(드론) 표적 암살 및 특수부대 중심 전환",
                "expected_impact": "인명 피해를 줄이며 테러 지도부를 제거하나 민간인 오폭 논란을 낳습니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -1200000000.0, "political_power_delta": 15, "military_readiness_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/usa_2007_01_the_surge.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_usa_2008_10_tarp_bailout",
        "title": "7천억 달러 부실자산구제프로그램(TARP) 의회 격돌",
        "description": "2008년 10월 3일, 리먼 브라더스 파산 후 전 세계 금융이 붕괴 직전에 몰리자 미 재무부는 7,000억 달러의 공적자금을 월가 은행 부실 자산 매입에 투입하는 긴급경제안정화법(TARP)을 의회에 제출했습니다. 1차 부결 후 증시가 대폭락하자 간신히 가결되었습니다.",
        "category": "경제",
        "trigger": {"year": 2008, "month": 10, "target_country": "USA"},
        "choices": [
            {
                "choice_id": "usa_tarp_direct_capital_injection",
                "label": "대형 은행 우선주 직접 매입으로 자본 확충 및 신용 경색 해소",
                "expected_impact": "금융 시스템을 구원하나 '월가 구제금융, 메인스트리트 방치'라는 포퓰리즘 분노를 낳습니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -7000000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "usa_tarp_homeowner_mortgage_relief",
                "label": "주택압류 위기 가계 모기지 재조정 및 중산층 직접 구제 결합",
                "expected_impact": "사회적 갈등을 치유하고 주거 안정을 지키나 재정 회수율이 낮아집니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -8500000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "usa_tarp_reject_free_market",
                "label": "구제금융 거부 및 부실 금융기관 시장 자율 청산 방임",
                "expected_impact": "자본주의 원칙을 지키나 전 세계 신용 시스템의 연쇄 붕괴를 초래합니다.",
                "state_modifiers": {"stability_delta": -10, "money_delta": 0.0, "political_power_delta": -30}
            }
        ],
        "image_asset_path": "assets/events/usa_2008_10_tarp_bailout.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })

    # --------------------------------------------------------------------------
    # 3. 중국 (CHN) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_chn_2000_03_chen_shuibian_elected",
        "title": "대만 대선 천수이볜 민진당 후보 당선과 양안 정권교체 충격",
        "description": "2000년 3월 18일, 대만 총통 선거에서 대만 독립 성향의 민주진보당 천수이볜 후보가 당선되며 50여 년 국민당 통치가 종식되었습니다. 주룽지 총리의 엄중 경고에도 불구하고 대만 유권자들이 정권교체를 선택하자 베이징은 비상 안보 태세에 돌입했습니다.",
        "category": "외교",
        "trigger": {"year": 2000, "month": 3, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_cross_strait_deterrence",
                "label": "대만 대안 난징군구 미사일 기지 확충 및 해상 합동 훈련 시위",
                "expected_impact": "군사적 억지력을 과시하나 미국 항모 전단의 개입과 양안 긴장을 고조시킵니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -800000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "chn_economic_absorption_taiwan",
                "label": "대만 기업가(대만상인) 투자 세제 특혜 및 대만 경제 흡수 노선",
                "expected_impact": "경제적 상호의존을 심화시켜 평화적 통합 기반을 다집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 1200000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "chn_listen_to_words_watch_actions",
                "label": "'청기언 관기행(聽其言 觀其行)' 관망 및 92공식 수용 압박",
                "expected_impact": "원칙을 견지하면서도 불필요한 충돌을 회피합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/chn_2000_03_chen_shuibian_elected.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_chn_2003_10_shenzhou5",
        "title": "선저우 5호 첫 유인 우주비행 성공과 우주 강국 도약",
        "description": "2003년 10월 15일, 양리웨이 중령을 태운 선저우 5호 우주선이 창정 2F 로켓에 실려 성공적으로 지구 궤도에 진입했습니다. 구소련과 미국에 이어 세계 3번째로 유인 우주비행에 성공하며 중국의 항공우주 기술력과 애국주의 열풍이 최고조에 달했습니다.",
        "category": "사회",
        "trigger": {"year": 2003, "month": 10, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_space_station_moon_plan",
                "label": "창어(달 탐사) 및 톈궁(독자 우주정거장) 프로젝트 전폭 승인",
                "expected_impact": "우주 기술 패권을 향해 박차를 가하며 국가적 자긍심을 극대화합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": -2500000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "chn_military_c4isr_space",
                "label": "베이더우(BDS) 위성항법 및 군용 조기경보 정찰망 전력화 우선",
                "expected_impact": "대함탄도미사일(ASBM) 표적 획득 등 반접근·지역거부(A2/AD) 역량을 완성합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -1800000000.0, "political_power_delta": 20, "military_readiness_delta": 20}
            },
            {
                "choice_id": "chn_commercial_space_export",
                "label": "제3세계 위성 대리 발사 및 상업용 우주 수출 시장 개척",
                "expected_impact": "기술 투자를 조기 상업화하여 외화를 획득합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 1000000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/chn_2003_10_shenzhou5.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_chn_2005_03_anti_secession_vote",
        "title": "반분열국가법 통과와 군사적 레드라인 수립",
        "description": "2005년 3월 14일, 중국 제10기 전인대 3차 회의에서 반분열국가법이 표결에 부쳐졌습니다. 대만이 독립을 선포할 경우 국가와 인민해방군이 비평화적 수단을 동원할 수 있음을 법적으로 규정해 독립 시도를 봉쇄하려 했습니다.",
        "category": "군사",
        "trigger": {"year": 2005, "month": 3, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_anti_secession_hawkish",
                "label": "대만 독립 시 무조건 무력 개입 명문화 및 해상 봉쇄 교리 완성",
                "expected_impact": "확고한 군사적 레드라인을 긋고 대만 독립 세력을 영구 마비시킵니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1000000000.0, "political_power_delta": 25, "military_readiness_delta": 15}
            },
            {
                "choice_id": "chn_anti_secession_moderate_carrots",
                "label": "평화통일 혜택 조항 병기 및 농산물 무관세 수입 등 유화책 병행",
                "expected_impact": "대만 내부 여론을 갈라치며 강경 법안의 대외적 충격을 완화합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "chn_anti_secession_lien_chan_visit",
                "label": "국민당 롄잔 주석 방중 성사 및 국공합작 평화 플랫폼 구축",
                "expected_impact": "역사적 국공 대화를 열어 민진당 정권을 정치적으로 고립시킵니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 200000000.0, "political_power_delta": 30}
            }
        ],
        "image_asset_path": "assets/events/chn_2005_03_anti_secession_vote.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_chn_2005_04_anti_japan_protests",
        "title": "전국적 반일 대시위와 역사 교과서·야스쿠니 갈등",
        "description": "2005년 4월, 일본의 우익 후소샤 교과서 검정 통과와 고이즈미 총리의 야스쿠니 참배에 항의하여 베이징, 상하이, 광저우 등 중국 전역에서 수만 명의 시민들이 일본 대사관과 상점을 포위하고 시위를 벌였습니다. 민족주의 여론 통제와 대일 통상 마찰이 시험대에 올랐습니다.",
        "category": "사회",
        "trigger": {"year": 2005, "month": 4, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_anti_japan_channel_nationalism",
                "label": "애국주의 여론 용인 및 유엔 안보리 상임이사국 일본 진출 저지",
                "expected_impact": "국민적 단결을 과시하고 일본의 외교적 확장을 분쇄합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "chn_anti_japan_cool_down_protests",
                "label": "공안 투입 도심 시위 질서 회복 및 일제 상업 자산 보호",
                "expected_impact": "외국인 투자 이탈을 막고 경제 안정을 지키나 '친일 굴욕' 비판을 받습니다.",
                "state_modifiers": {"stability_delta": -1, "money_delta": 1000000000.0, "political_power_delta": -10}
            },
            {
                "choice_id": "chn_anti_japan_rare_earth_signal",
                "label": "희토류 및 정밀 자원 대일 수출 통관 검사 지연으로 실력 행사",
                "expected_impact": "일본 첨단 전자업계의 급소를 찔러 비대칭 무역 우위를 각인시킵니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -300000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/chn_2005_04_anti_japan_protests.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_chn_2008_03_tibet_unrest",
        "title": "티베트 라싸 소요 사태와 올림픽 성화 봉송 수난",
        "description": "2008년 3월 14일, 티베트 라싸에서 승려들과 주민들의 독립 요구 시위가 유혈 폭동으로 번져 상점들이 불타고 사망자가 발생했습니다. 무력 진압 후 전 세계로 나간 베이징 올림픽 성화 봉송로마다 인권 단체의 격렬한 저지 시위가 벌어졌습니다.",
        "category": "정치",
        "trigger": {"year": 2008, "month": 3, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_tibet_iron_fist_crackdown",
                "label": "무장경찰 신속 투입 엄정 진압 및 서구 미디어 왜곡 선전 반격",
                "expected_impact": "체제 안정을 신속히 회복하나 올림픽 보이콧 위협과 국제적 비난에 직면합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -600000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "chn_tibet_economic_development_blitz",
                "label": "티베트 민생 인프라 칭짱철도 연계 대규모 자금 투입 및 관광 진흥",
                "expected_impact": "경제적 번영으로 갈등을 치유하려 시도하며 막대한 재정을 지출합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1500000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "chn_tibet_dalai_lama_dialogue",
                "label": "달라이 라마 특사와의 비공개 대화 창구 가동으로 긴장 완화",
                "expected_impact": "서구권의 올림픽 개막식 불참 압박을 누그러뜨립니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/chn_2008_03_tibet_unrest.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_chn_2008_05_sichuan_earthquake",
        "title": "쓰촨 원촨 규모 8.0 대지진과 인민해방군 총동원 구호",
        "description": "2008년 5월 12일 오후 2시 28분, 쓰촨성 원촨현에서 규모 8.0의 파괴적인 대지진이 발생해 8만 7천여 명이 사망하거나 실종되었습니다. 원자바오 총리가 즉각 현장으로 날아가 지휘하고 14만 명의 군 장병이 투입된 사상 최대의 구호 작전이 전개되었습니다.",
        "category": "사회",
        "trigger": {"year": 2008, "month": 5, "target_country": "CHN"},
        "choices": [
            {
                "choice_id": "chn_sichuan_all_out_reconstruction",
                "label": "국가 총동원 체제 가동 및 동부 연안 성·시의 피해 지역 1:1 결연 재건",
                "expected_impact": "사회주의 집중제의 역량을 과시하며 재건을 조기 완수하나 막대한 재정이 투입됩니다.",
                "state_modifiers": {"stability_delta": 6, "money_delta": -4000000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "chn_sichuan_open_to_foreign_aid",
                "label": "해외 구조대 및 글로벌 언론 취재 전면 개방으로 투명성 제고",
                "expected_impact": "국제사회의 찬사와 원조를 이끌어내며 올림픽 전 국가 이미지를 쇄신합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 1000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "chn_sichuan_tofu_dreg_investigation",
                "label": "붕괴 학교 건물 '두부 부실공사' 철저 수사 및 부패 관리 엄벌",
                "expected_impact": "학부모들의 슬픔을 달래고 공직 기강을 확립하나 관료 사회의 동요를 낳습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/chn_2008_05_sichuan_earthquake.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "radio_chirp"
    })

    return events
