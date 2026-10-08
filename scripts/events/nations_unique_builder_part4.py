"""
Nation-Unique Event Builder Part 4: India (IND) & Brazil (BRA) - 12 Events
Strictly adheres to docs/CONTENT_PLAN.md §2.9, §2.10 and docs/DATA_SCHEMA.md.
"""

def get_nations_unique_part4():
    events = []

    # --------------------------------------------------------------------------
    # 9. 인도 (IND) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_ind_2001_01_gujarat_earthquake",
        "title": "구자라트 부지 규모 7.7 대지진과 공공 재건",
        "description": "2001년 1월 26일 공화국의 날 아침, 인도 서부 구자라트주에서 규모 7.7의 파괴적인 대지진이 발생하여 2만 명 이상이 숨지고 16만 명이 다쳤습니다. 역사적인 유적과 수십만 채의 가옥이 무너졌으며, 바지파이 내각은 총력 구호와 인프라 재건에 착수했습니다.",
        "category": "사회",
        "trigger": {"year": 2001, "month": 1, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_gujarat_disaster_management_act",
                "label": "재난관리청(NDMA) 창설 및 내진 설계 법제화로 공공 인프라 혁신",
                "expected_impact": "미래 방재 역량을 현대화하고 국가 복원력을 구축합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1200000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "ind_gujarat_foreign_aid_mobilize",
                "label": "세계은행 차관 및 해외 인도계 디아스포라 재건 펀드 대대적 유치",
                "expected_impact": "국고 부담을 줄이며 산업 공단을 성공적으로 복구합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 800000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "ind_gujarat_communal_peace_patrol",
                "label": "종교 간 갈등 방지를 위한 군 치안 순찰대 긴급 배치",
                "expected_impact": "재난 속 힌두-무슬림 간의 소요 확산을 차단합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -300000000.0, "political_power_delta": 10, "military_readiness_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/ind_2001_01_gujarat_earthquake.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_ind_2001_12_parliament_attack",
        "title": "뉴델리 연방 국회의사당 무장 테러 공격과 분노",
        "description": "2001년 12월 13일, 파키스탄에 기반을 둔 자이시-에-무함마드 및 라슈카르-에-타이바 소속 무장 테러리스트 5명이 위조 통행증 차량으로 뉴델리 국회의사당에 난입해 총격전을 벌였습니다. 국회 경위와 경찰 9명이 전사하며 핵보유국 인도와 파키스탄 간의 군사적 긴장이 최고조로 치솟았습니다.",
        "category": "군사",
        "trigger": {"year": 2001, "month": 12, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_parliament_total_mobilization",
                "label": "국경 50만 전군 총동원령 선포 및 파키스탄과의 영공·외교 단절",
                "expected_impact": "전면전 불사의 강력한 결의를 과시하며 파키스탄에 테러 척결을 강박합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -2500000000.0, "political_power_delta": 30, "military_readiness_delta": 25}
            },
            {
                "choice_id": "ind_parliament_diplomatic_coercion",
                "label": "미국과 유엔을 통한 파키스탄 테러지원 제재 외교적 총력전",
                "expected_impact": "국제사회의 파키스탄 압박을 이끌어내며 확전 위험을 통제합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -400000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "ind_parliament_covert_retaliation",
                "label": "RAW(인도 대외정보국) 대테러 특수공작팀을 통한 비공식 보복 타격",
                "expected_impact": "전면전 없이 적 테러 수뇌부를 응징합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -600000000.0, "political_power_delta": 20, "military_readiness_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/ind_2001_12_parliament_attack.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_ind_2002_01_operation_parakram",
        "title": "파라크람(Parakram) 작전 — 50만 대군의 국경 대치",
        "description": "2002년 1월, 인도군은 파라크람 작전을 개시해 카슈미르 통제선(LoC)과 라자스탄 국경에 50만 명의 육해공 전력을 전개했습니다. 1971년 3차 인도-파키스탄 전쟁 이후 최대 규모의 군사 동원으로, 핵보유국 간의 우발적 충돌 공포 속에 미국과 국제 사회의 전방위 중재 외교가 가동되었습니다.",
        "category": "군사",
        "trigger": {"year": 2002, "month": 1, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_parakram_hold_strike_order",
                "label": "선제공격 보류하되 장기 소모전 배치 유지로 무샤라프 양보 관철",
                "expected_impact": "파키스탄으로부터 국경 너머 테러 차단 서약을 얻어내나 막대한 군사 유지비가 소모됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -2000000000.0, "political_power_delta": 25, "military_readiness_delta": 20}
            },
            {
                "choice_id": "ind_parakram_cold_start_doctrine",
                "label": "'콜드 스타트(Cold Start)' 신속 결전 교리 연구 및 군 현대화 착수",
                "expected_impact": "동원 시간을 단축하는 차세대 기동 군제 개편에 박차를 가합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -1500000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "ind_parakram_orderly_drawdown",
                "label": "국제사회의 안보 보장을 바탕으로 단계적 국경 병력 철수 단행",
                "expected_impact": "경제적 소모를 멈추고 주식시장과 외환 안정을 회복합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 800000000.0, "political_power_delta": -10}
            }
        ],
        "image_asset_path": "assets/events/ind_2002_01_operation_parakram.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_ind_2004_05_india_shining_election",
        "title": "'인디아 샤이닝' 선거 슬로건의 역풍과 만모한 싱 내각 출범",
        "description": "2004년 5월, 8%대 고성장을 앞세운 집권 인도인민당(BJP)의 '인디아 샤이닝' 캠페인에도 불구하고, 성장 혜택에서 소외된 농민과 빈곤층의 표심이 폭발하며 소니아 간디의 국민회의당이 깜짝 승리했습니다. 경제학자 만모한 싱이 총리로 취임하며 포용적 성장으로 국정 기조가 전환되었습니다.",
        "category": "정치",
        "trigger": {"year": 2004, "month": 5, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_nrega_rural_employment_guarantee",
                "label": "농촌 고용 100일 보장법(NREGA) 제정으로 농민 복지 대대적 확충",
                "expected_impact": "농촌 빈곤을 완화하고 사회 안정을 다지나 재정 지출 부담이 증가합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": -2000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "ind_it_services_export_boom",
                "label": "방갈로르 IT 아웃소싱 및 소프트웨어 서비스 수출 드라이브",
                "expected_impact": "세계의 백오피스로서 첨단 지식 서비스 수출을 견인합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 2500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "ind_infrastructure_public_private",
                "label": "민관합력(PPP) 골든 쿼드릴래터럴 국가 고속도로망 건설 완공",
                "expected_impact": "인도 대륙 4대 메트로폴리스를 연결하는 물류 동맥을 완성합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1500000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/ind_2004_05_india_shining_election.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_ind_2005_07_us_nuclear_deal",
        "title": "미·인도 민간 원자력 협력 협정과 핵보유국 사실상 인정",
        "description": "2005년 7월 18일, 워싱턴에서 부시 대통령과 만모한 싱 총리가 미·인도 민간 원자력 협력 공동성명에 서명했습니다. 인도가 NPT 미가입국임에도 민간 핵시설 분리를 조건으로 미국의 첨단 원전 기술과 핵연료를 수입할 수 있게 허용하여, 사실상의 핵보유국 지위를 공인받았습니다.",
        "category": "외교",
        "trigger": {"year": 2005, "month": 7, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_nuclear_deal_ratification",
                "label": "좌파 연정 파기를 무릅쓰고 의회 신임투표 통과로 핵 협정 최종 비준",
                "expected_impact": "대미 전략 파트너십을 완성하고 에너지 자립의 전기를 마련하나 정국 파란을 겪습니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -800000000.0, "political_power_delta": 35}
            },
            {
                "choice_id": "ind_strategic_autonomy_defense",
                "label": "전략적 자율성 수호: 러시아제 무기 도입 및 군사용 증식로 분리 거부",
                "expected_impact": "국방 자주성을 확고히 지키나 워싱턴과의 합의가 표류합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 20, "military_readiness_delta": 10}
            },
            {
                "choice_id": "ind_fast_breeder_thorium_rd",
                "label": "국내 풍부한 토륨 매장량 기반 3단계 토륨 원전 독자 R&D 매진",
                "expected_impact": "해외 의존 없는 궁극의 미래 에너지 안보 기술을 개척합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1500000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/ind_2005_07_us_nuclear_deal.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_ind_2008_11_mumbai_attacks",
        "title": "뭄바이 동시다발 테러 참사와 국가 안보 격돌",
        "description": "2008년 11월 26일 밤, 파키스탄 해상을 통해 침투한 라슈카르-에-타이바 테러범 10명이 타지마할 호텔, 오베로이 호텔, 차트라파티 시바지 기차역 등 뭄바이 10곳에서 무차별 총기 난사와 인질극을 벌였습니다. 사흘간의 교전 끝에 166명이 희생되었으며, 인도의 대테러 치안 시스템이 통렬한 시험대에 올랐습니다.",
        "category": "첩보",
        "trigger": {"year": 2008, "month": 11, "target_country": "IND"},
        "choices": [
            {
                "choice_id": "ind_nia_counter_terror_overhaul",
                "label": "국립수사국(NIA) 창설 및 해안경비대 레이더 해양 감시망 전면 구축",
                "expected_impact": "대테러 수사 역량을 미 FBI 수준으로 혁신하여 재발을 막습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1200000000.0, "political_power_delta": 30, "military_readiness_delta": 15}
            },
            {
                "choice_id": "ind_mumbai_diplomatic_isolation_pakistan",
                "label": "파키스탄 평화 대화 전면 중단 및 배후 테러범 처벌 국제 압박",
                "expected_impact": "국제 외교전에서 주도권을 쥐며 파키스탄을 압박합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "ind_mumbai_surgical_air_strike",
                "label": "파키스탄령 카슈미르 내 테러 훈련 캠프 공군 정밀 타격 단행",
                "expected_impact": "단호한 보복 의지를 천명하나 핵 확전 위험이 최고조에 달합니다.",
                "state_modifiers": {"stability_delta": -4, "money_delta": -1000000000.0, "political_power_delta": 20, "military_readiness_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/ind_2008_11_mumbai_attacks.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })

    # --------------------------------------------------------------------------
    # 10. 브라질 (BRA) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_bra_2001_06_apagao",
        "title": "전력 대란 '아파가웅(Apagão)'과 전국 강제 절전령",
        "description": "2001년 5월, 기록적인 가뭄으로 수력 발전 댐 수위가 바닥나자 브라질 정부는 가정과 산업체의 전력 소비를 20% 강제 감축하는 '아파가웅' 사태를 맞았습니다. 불응 시 단전 조치가 취해지며 산업 생산이 마비되고 페르난두 엔히키 카르도주 대통령의 지지율이 붕괴했습니다.",
        "category": "사회",
        "trigger": {"year": 2001, "month": 6, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_thermoelectric_rush_program",
                "label": "천연가스 화력발전소 긴급 비상 건설 및 수력 일변도 탈피",
                "expected_impact": "전력 부족을 조기에 극복하나 막대한 건설 채무를 지게 됩니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -2000000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "bra_energy_efficiency_quota_ration",
                "label": "전력 소비 쿼터 보너스·페널티 시장 제도 도입으로 민간 절전 유도",
                "expected_impact": "정부 예산 지출을 아끼며 국민적 절전을 달성합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "bra_amazon_hydro_megadam_projects",
                "label": "아마존 유역 벨루몬치 초대형 수력발전소 건설 계획 인가",
                "expected_impact": "장기 전력 자급률을 비약적으로 높이나 환경단체와 원주민의 극심한 저항을 삽니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -3500000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/bra_2001_06_apagao.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_bra_2002_10_lula_election",
        "title": "룰라 다 시우바 노동자당(PT) 당선과 '룰라 리스크' 극복",
        "description": "2002년 10월 27일, 금속노조위원장 출신의 루이스 이나시우 룰라 다 시우바가 4수 끝에 61.3%의 압도적 득표로 대통령에 당선되었습니다. 당선 직전 헤알화 가치가 반토막 나고 채권 금리가 폭등하는 금융 패닉이 일었으나, '브라질 국민에게 보내는 편지'를 통해 시장주의 약속을 천명했습니다.",
        "category": "정치",
        "trigger": {"year": 2002, "month": 10, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_lula_orthodox_macroeconomics",
                "label": "중앙은행 총재에 월가 출신 메이렐리스 임명 및 재정 흑자 목표 달성",
                "expected_impact": "시장 신뢰를 완벽히 획득하며 헤알화를 안정시키나 좌파 강경파의 반발을 삽니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": 2000000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "bra_lula_radical_debt_moratorium",
                "label": "IMF 차관 거부 및 대외 부채 재협상 선언으로 국익 우선",
                "expected_impact": "민족주의 세력을 결집하나 외환위기 도미노와 자본 탈출에 직면합니다.",
                "state_modifiers": {"stability_delta": -8, "money_delta": -3000000000.0, "political_power_delta": -20}
            },
            {
                "choice_id": "bra_lula_fome_zero_launch",
                "label": "'기아 제로(Fome Zero)' 빈곤 퇴치 긴급 프로그램 선포",
                "expected_impact": "서민층의 절대적 지지를 얻으며 사회적 통합을 다집니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -800000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/bra_2002_10_lula_election.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_bra_2003_10_bolsa_familia",
        "title": "조건부 현금 지원 '볼사 파밀리아(Bolsa Família)' 출범",
        "description": "2003년 10월 20일, 룰라 정부는 자녀의 학교 출석과 예방접종을 조건으로 빈곤층 가구에 매월 현금을 지급하는 '볼사 파밀리아'를 통합 출범시켰습니다. 4천만 명 이상의 극빈층을 구제하며 세계은행이 격찬한 복지 모델로 자리 잡았으나 포퓰리즘 매표 논란도 제기되었습니다.",
        "category": "사회",
        "trigger": {"year": 2003, "month": 10, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_bolsa_universal_expansion",
                "label": "지원 대상 1,100만 가구로 조기 확대 및 디지털 직불카드 지급",
                "expected_impact": "빈곤율을 획기적으로 낮추고 내수 소비를 폭발시키나 복지 예산이 고정화됩니다.",
                "state_modifiers": {"stability_delta": 6, "money_delta": -1800000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "bra_bolsa_vocational_graduation",
                "label": "직업 훈련 이수를 조건으로 지원 기간 제한(자립형 졸업제) 도입",
                "expected_impact": "만성적 복지 의존을 방지하고 노동 공급을 늘립니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -600000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "bra_bolsa_agribusiness_incentives",
                "label": "복지와 연계한 가족농 식자재 공공급식 직거래 납품 계약 체결",
                "expected_impact": "영세 농민의 소득을 보장하며 식량 자급을 돕습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -800000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/bra_2003_10_bolsa_familia.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_bra_2004_06_minustah_haiti",
        "title": "아이티 유엔 안정화 임무단(MINUSTAH) 군사령관 수임",
        "description": "2004년 6월, 브라질군은 쿠데타와 폭동으로 붕괴된 카리브해 아이티의 치안 안정을 위해 창설된 유엔 MINUSTAH의 군사 지휘권을 수임하고 1,200명의 평화유지군을 파견했습니다. 유엔 안보리 상임이사국 진출을 위한 국제 안보 기여 외교의 승부수였습니다.",
        "category": "군사",
        "trigger": {"year": 2004, "month": 6, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_minustah_cité_soleil_pacification",
                "label": "시테 솔레이 갱단 소탕 및 빈민가 평화 정착 작전 완수",
                "expected_impact": "브라질군의 작전 능력을 국제적으로 입증하고 안보리 진출 명분을 다집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -600000000.0, "political_power_delta": 30, "military_readiness_delta": 15}
            },
            {
                "choice_id": "bra_minustah_brazilian_football_diplomacy",
                "label": "브라질 축구 국가대표팀(호나우두 등) 아이티 친선경기 평화 외교",
                "expected_impact": "축구 소프트파워로 전 세계 미디어의 찬사를 받습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -200000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "bra_minustah_cost_containment",
                "label": "유엔 평화유지 예산 전액 환급 요구 및 파병 병력 규모 적정화",
                "expected_impact": "국고 낭비를 막으며 안보 기여를 지속합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 100000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/bra_2004_06_minustah_haiti.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_bra_2005_06_mensalao",
        "title": "연정 의원 뇌물 매수 스캔들 '멘살랑(Mensalão)' 폭로",
        "description": "2005년 6월, 집권 노동자당(PT) 지도부가 의회 표결에서 연립정부 법안을 통과시키기 위해 군소정당 의원들에게 매월 3만 헤알씩의 뇌물을 지급했다는 '멘살랑' 스캔들이 폭로되었습니다. 주제 지르세우 비서실장이 사임하고 룰라 탄핵 위기론이 대두되었습니다.",
        "category": "정치",
        "trigger": {"year": 2005, "month": 6, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_mensalao_ruthless_severing",
                "label": "측근 핵심 인사 전격 출당 및 연방검찰 독립 수사 전권 보장",
                "expected_impact": "대통령 본인의 청렴 이미지를 방어하며 정국을 돌파합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 20}
            },
            {
                "choice_id": "bra_mensalao_popular_appeal_campaign",
                "label": "대중 집회 직행 호소 및 엘리트 기득권의 개혁 방해 역공",
                "expected_impact": "서민 지지층을 결집하나 의회 내 야당과의 관계가 극도로 경색됩니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -200000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "bra_political_reform_bill",
                "label": "정당 공영제 및 선거자금 투명화 정치개혁 법안 제정",
                "expected_impact": "부패의 구조적 원인을 개선하는 제도적 결실을 맺습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -400000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/bra_2005_06_mensalao.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_bra_2007_11_tupi_presalt",
        "title": "산투스 분지 '투피' 심해 프리솔트(Pre-salt) 초대형 유전 발견",
        "description": "2007년 11월 8일, 국영 페트로브라스가 리우데자네이루 해안에서 250km 떨어진 해저 7,000m 암염하층(프리솔트)에서 80억 배럴 규모의 초대형 유전 '투피(현 룰라 유전)'를 발견했다고 공식 발표했습니다. 브라질이 세계 10대 산유국으로 도약하는 역사적 순간이었습니다.",
        "category": "경제",
        "trigger": {"year": 2007, "month": 11, "target_country": "BRA"},
        "choices": [
            {
                "choice_id": "bra_presalt_social_fund",
                "label": "석유 로열티 수익 전액 교육·보건 국부펀드로 적립하는 법제화",
                "expected_impact": "자원의 저주를 피하고 미래 세대의 사회적 인프라를 혁신합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": 3500000000.0, "political_power_delta": 35}
            },
            {
                "choice_id": "bra_petrobras_deepwater_rd",
                "label": "페트로브라스 심해 시추 독자 기술 R&D 및 국산 기자재 의무화",
                "expected_impact": "심해 석유 엔지니어링 패권을 쥐나 개발 속도가 다소 지연됩니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -2000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "bra_concession_global_oil_majors",
                "label": "해외 석유 메이저에 시추 광구 조기 경쟁 입찰 개방",
                "expected_impact": "외국인 투자 자금을 단기에 대규모 유치합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 5000000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/bra_2007_11_tupi_presalt.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "teletype_key"
    })

    return events
