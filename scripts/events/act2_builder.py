"""
Act 2 Builder (2003 - 2005 / Turns 37 - 72): 18 Fixed Historical Events
Strictly conforms to docs/CONTENT_PLAN.md §1.2 & §1.3 and docs/HISTORICAL_SCENARIOS_2003_2009.md §3.
"""

def get_act2_events():
    events = [
        # 1. T37 (2003.01) - DPRK NPT Withdrawal
        {
            "id": "event_2003_01_dprk_npt_withdrawal",
            "title": "북한 핵확산금지조약(NPT) 탈퇴 선언과 제2차 북핵 위기 고조",
            "description": "2003년 1월 10일, 북한은 성명을 통해 핵확산금지조약(NPT)의 즉각 탈퇴를 선언하고 영변 원자로 재가동과 폐연료봉 재처리를 예고했습니다. 1994년 제네바 합의가 완전히 파기되었으며, 동북아시아는 1994년 1차 북핵 위기를 능가하는 일촉즉발의 전운에 휩싸였습니다.",
            "category": "군사",
            "trigger": {"year": 2003, "month": 1, "target_country": None},
            "choices": [
                {
                    "choice_id": "npt_military_alert",
                    "label": "대북 군사 경계태세 DEFCON 2 격상 및 한미 연합 방위력 전면 증강",
                    "expected_impact": "대북 억지력을 긴급 과시하지만, 군사적 긴장 고조로 증시와 원화 가치가 급락합니다.",
                    "state_modifiers": {
                        "stability_delta": -3,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 15
                    }
                },
                {
                    "choice_id": "npt_multilateral_diplomacy",
                    "label": "중국·러시아를 경유한 다자회담 제안 및 대북 불침략 보장 패키지 조율",
                    "expected_impact": "외교적 해결의 숨통을 틔우고 경제 불안을 진정시키나, 협상 장기화로 북핵 개발 시간을 벌어줄 위험이 있습니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -400000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "npt_unsc_sanctions_push",
                    "label": "유엔 안보리 회부 및 국제적 대북 해상 봉쇄·금융 제재 동참",
                    "expected_impact": "국제 공조로 북한의 자금줄을 차단합니다. 북한의 국지적 무력 도발 가능성이 급증합니다.",
                    "state_modifiers": {
                        "stability_delta": -2,
                        "money_delta": -600000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2003_01_dprk_npt_withdrawal.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 2. T38 (2003.02) - SARS Outbreak
        {
            "id": "event_2003_02_sars_outbreak",
            "title": "SARS(사스) 신종 감염병 발발과 방역 안보 위기",
            "description": "2002년 말 중국 광둥성에서 시작된 중증급성호흡기증후군(SARS)이 홍콩을 거쳐 전 세계 30여 개국으로 급속히 확산되었습니다. 높은 치명률과 전염력으로 항공·관광·제조업 공급망이 마비되고 글로벌 감염병 감시망 구축이 국가 안보 의제로 부상했습니다.",
            "category": "사회",
            "trigger": {"year": 2003, "month": 2, "target_country": None},
            "choices": [
                {
                    "choice_id": "sars_who_quarantine",
                    "label": "WHO 공조 기반 전면 국경 검역 및 공공의료 비상동원",
                    "expected_impact": "감염병 유입을 조기 차단하여 국민 신뢰를 얻으나, 여행·소비 위축으로 서비스업 타격이 발생합니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -800000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "sars_border_lockdown",
                    "label": "고위험국 입국 전면 차단 및 해외 인적 교류 일시 단절",
                    "expected_impact": "바이러스 유입은 완벽에 가깝게 차단하지만 외교 마찰과 수출 공급망 병목을 초래합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -2500000000.0,
                        "political_power_delta": -5,
                        "military_readiness_delta": -5
                    }
                },
                {
                    "choice_id": "sars_biotech_rd",
                    "label": "방역 전담 독립기구 신설 및 분자진단·백신 R&D 긴급 투자",
                    "expected_impact": "막대한 재정이 소요되나 국가 바이오 보건 안보 역량이 획기적으로 도약합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 2
                    }
                }
            ],
            "image_asset_path": "assets/events/2003_02_sars_outbreak.webp",
            "image_fallback_key": "fallback_disaster",
            "sfx_cue": "radio_chirp"
        },
        # 3. T39 (2003.03) - Iraq War Invasion
        {
            "id": "event_2003_03_iraq_war_invasion",
            "title": "이라크 침공('충격과 공포' 작전)과 중동 전선 폭발",
            "description": "2003년 3월 20일, 미국 조지 W. 부시 행정부는 사담 후세인 정권의 WMD 개발 의혹과 테러 지원을 명분으로 유엔 안보리 결의 없이 '이라크 자유 작전'을 개시했습니다. 정밀유도무기와 압도적 화력으로 단숨에 바그다드로 진격했으나, 탈냉전 국제법 질서를 흔들고 범아랍권의 거센 저항을 촉발했습니다.",
            "category": "군사",
            "trigger": {"year": 2003, "month": 3, "target_country": None},
            "choices": [
                {
                    "choice_id": "iraq_join_coalition",
                    "label": "다국적군 동맹 파병 및 재건 사업 전략 지분 참여",
                    "expected_impact": "대미 안보 공조를 최고조로 끌어올리고 전후 재건 이권을 확보하나, 국내 반전 시위와 중동 테러 표적이 됩니다.",
                    "state_modifiers": {
                        "stability_delta": -4,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "iraq_un_humanitarian_only",
                    "label": "비전투 의료·공병 인도적 지원으로 제한 및 유엔 중심주의 표방",
                    "expected_impact": "동맹국과의 외교적 체면을 유지하면서 국내 반발을 완화하는 절충안입니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -500000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "iraq_antiwar_neutrality",
                    "label": "침공 반대 입장 표명 및 프랑스·독일과 함께 독자 외교 노선 천명",
                    "expected_impact": "국제법적 명분과 국민적 자긍심을 지키나, 미국과의 안보 조약에 균열이 가고 무기 획득에 불이익을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 100000000.0,
                        "political_power_delta": -15
                    }
                }
            ],
            "image_asset_path": "assets/events/2003_03_iraq_war_invasion.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 4. T44 (2003.08) - First Six-Party Talks
        {
            "id": "event_2003_08_first_six_party_talks",
            "title": "베이징 제1차 6자회담 개막과 다자 안보 틀 태동",
            "description": "2003년 8월 27일, 베이징 댜오위타이에서 남·북·미·중·러·일 6개국이 마주 앉아 북핵 문제 해결을 위한 역사적인 제1차 6자회담의 막을 올렸습니다. 참가국 간의 첨예한 입장차로 합의문 도출에는 실패했으나, 대화를 통한 평화적 해결 원칙과 후속 회담 지속에 공감대를 형성했습니다.",
            "category": "외교",
            "trigger": {"year": 2003, "month": 8, "target_country": None},
            "choices": [
                {
                    "choice_id": "six_party_active_mediator",
                    "label": "능동적 중재자 역할 자임 및 단계적 동시행동 중재안 제시",
                    "expected_impact": "동북아 다자 안보의 주도권을 쥐며 외교적 위상을 격상시킵니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -300000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "six_party_strict_cvid",
                    "label": "완전하고 검증가능하며 불가역적인 핵폐기(CVID) 원칙 고수",
                    "expected_impact": "원칙적 안보 노선을 확립하나 북한의 반발로 회담 결렬 위험이 높아집니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 0.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 5
                    }
                },
                {
                    "choice_id": "six_party_economic_incentives",
                    "label": "대북 대규모 에너지·경제 보상 패키지 사전 출자 제안",
                    "expected_impact": "북한을 비핵화 테이블에 묶어두는 강력한 유인이 되나 막대한 재정이 수반됩니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2003_08_first_six_party_talks.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 5. T48 (2003.12) - Saddam Captured
        {
            "id": "event_2003_12_saddam_captured",
            "title": "사담 후세인 생포('붉은 여명 작전')와 중동 게릴라전의 서막",
            "description": "2003년 12월 13일, 미군 특수부대가 고향 티크리트 인근 지하 거미구멍에 숨어 있던 사담 후세인 전 이라크 대통령을 생포했습니다. 바트당 정권의 종말을 알렸으나, 구정권 잔당과 수니파 저항 세력, 외래 지하디스트의 유입으로 이라크는 더 참혹한 비정규 반군전의 소용돌이에 빠져들었습니다.",
            "category": "군사",
            "trigger": {"year": 2003, "month": 12, "target_country": None},
            "choices": [
                {
                    "choice_id": "saddam_declare_mission_progress",
                    "label": "전선 승리 선언 및 치안 유지를 위한 대반군(COIN) 교리 전환",
                    "expected_impact": "단기적 사기 진작을 도모하나 게릴라 소탕전에 군 병력이 묶이게 됩니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 5
                    }
                },
                {
                    "choice_id": "saddam_iraqi_self_rule",
                    "label": "이라크 임시정부 조기 이양 및 자치 경찰·군 병력 신속 육성",
                    "expected_impact": "점령 비용을 덜어내지만 치안 공백과 종파 갈등 확산 위험을 떠안습니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 500000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "saddam_oil_contract_securing",
                    "label": "남부 유전 지대 보호 집중 및 글로벌 에너지 공급선 선제 확보",
                    "expected_impact": "원유 수급 안정을 꾀하여 경제적 실리를 거두나 이라크 민중의 분노를 삽니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 1500000000.0,
                        "political_power_delta": -10
                    }
                }
            ],
            "image_asset_path": "assets/events/2003_12_saddam_captured.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "classified_stamp"
        },
        # 6. T51 (2004.03) - Madrid Train Bombing
        {
            "id": "event_2004_03_madrid_train_bombing",
            "title": "마드리드 아토차역 통근열차 동시다발 폭탄 테러",
            "description": "2004년 3월 11일 아침, 스페인 마드리드 아토차역을 향하던 4대의 통근열차에서 배낭 폭탄 10개가 연쇄 폭발하여 193명이 숨지고 2,000여 명이 다쳤습니다. 3일 뒤 치러진 스페인 총선에서 이라크 참전을 주도한 집권 국민당이 패배하고 반전 사회노동당이 정권을 탈환하며 '테러가 민주 선거를 뒤흔든' 초유의 사태가 벌어졌습니다.",
            "category": "첩보",
            "trigger": {"year": 2004, "month": 3, "target_country": None},
            "choices": [
                {
                    "choice_id": "madrid_transit_security",
                    "label": "국가 철도·지하철 테러 방호 등급 최고조 격상 및 전수 검색 도입",
                    "expected_impact": "대중교통망 안전을 확보하나 출퇴근 물류 지연과 막대한 보안 인력 예산이 소요됩니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -700000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "madrid_withdraw_or_reassess",
                    "label": "해외 파병 재검토 및 중동 분쟁 개입 수위 축소",
                    "expected_impact": "추가 보복 테러 위협을 회피하고 여론을 안정시키나 동맹국으로부터 신뢰를 잃습니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": 300000000.0,
                        "political_power_delta": -15
                    }
                },
                {
                    "choice_id": "madrid_intel_eu_crackdown",
                    "label": "유럽 합동 대테러 수사망 결성 및 극단주의 지하 세포 일제 소탕",
                    "expected_impact": "지하 테러망을 발본색원하나 인권 침해 논란과 무슬림 커뮤니티와의 마찰이 격화됩니다.",
                    "state_modifiers": {
                        "stability_delta": -1,
                        "money_delta": -500000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_03_madrid_train_bombing.webp",
            "image_fallback_key": "fallback_intel",
            "sfx_cue": "alert_klaxon"
        },
        # 7. T53 (2004.05) - EU Big Bang Enlargement
        {
            "id": "event_2004_05_eu_big_bang_enlargement",
            "title": "유럽연합(EU) 동방 10개국 동시 가입과 단일 시장 '빅뱅'",
            "description": "2004년 5월 1일, 폴란드, 체코, 헝가리, 에스토니아 등 옛 동구권 8개국과 지중해 2개국이 EU에 동시 가입했습니다. 철의 장막으로 갈라졌던 유럽 대륙이 4억 5천만 명 규모의 단일 거대 시장으로 재통합되었으나, 서유럽의 일자리 잠식 불안과 러시아의 세력권 침범 반발이 표면화되었습니다.",
            "category": "외교",
            "trigger": {"year": 2004, "month": 5, "target_country": None},
            "choices": [
                {
                    "choice_id": "eu_fdi_east_expansion",
                    "label": "동유럽 제조 기지 선제 투자 및 중동부 유럽 시장 선점",
                    "expected_impact": "저임금 숙련 노동력을 활용해 제조업 원가 경쟁력을 높이고 EU 내 수출 판로를 넗힙니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "eu_labor_protection_firewall",
                    "label": "국내 노동 시장 보호 조치 및 이주 노동자 유입 쿼터제 시행",
                    "expected_impact": "자국 노동자들의 고용 불안을 진정시키나 기업들의 인건비 부담이 가중됩니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -300000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "eu_russia_buffer_diplomacy",
                    "label": "러시아의 안보 우려 완화를 위한 완충 외교 및 에너지 대화 주도",
                    "expected_impact": "동유럽의 지정학적 긴장을 누그러뜨리지만 동유럽 신규 가입국들의 불신을 삽니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_05_eu_big_bang_enlargement.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 8. T57 (2004.09) - Beslan School Siege
        {
            "id": "event_2004_09_beslan_school_siege",
            "title": "베슬란 학교 인질 참사와 북캅카스 안보 위기",
            "description": "2004년 9월 1일, 러시아 북오세티야 베슬란의 제1호 공립학교에 체첸 반군 테러리스트 30여 명이 난입해 어린이와 학부모 1,100여 명을 인질로 잡았습니다. 사흘간의 대치 끝에 벌어진 진압 작전 중 대폭발과 총격전으로 어린이 186명을 포함해 333명이 사망하는 참극이 발생했습니다.",
            "category": "첩보",
            "trigger": {"year": 2004, "month": 9, "target_country": None},
            "choices": [
                {
                    "choice_id": "beslan_counter_terror_iron_fist",
                    "label": "대테러 초강경 철권 통치 및 북캅카스 반군 은신처 전면 섬멸 작전",
                    "expected_impact": "국가 안보 권한을 집중시켜 테러를 분쇄하나 국내 정치의 권위주의화 논란이 커집니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -800000000.0,
                        "political_power_delta": 20,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "beslan_school_security_overhaul",
                    "label": "전국 교육·공공시설 물리적 보안 인프라 전면 재구축",
                    "expected_impact": "국민들의 불안을 달래고 모방 테러를 차단하나 막대한 치안 재정이 소요됩니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "beslan_ethnic_reconciliation_fund",
                    "label": "분쟁 지역 자치권 대화 및 소수민족 화해·재건 기금 조성",
                    "expected_impact": "갈등의 근본 원인을 치유하려 시도하나 군부와 강경파의 반발에 직면합니다.",
                    "state_modifiers": {
                        "stability_delta": -2,
                        "money_delta": -500000000.0,
                        "political_power_delta": -10
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_09_beslan_school_siege.webp",
            "image_fallback_key": "fallback_intel",
            "sfx_cue": "alert_klaxon"
        },
        # 9. T59 (2004.11) - US Election Bush Reelected
        {
            "id": "event_2004_11_us_election_bush_reelected",
            "title": "조지 W. 부시 미국 대통령 재선과 '테러와의 전쟁' 2기 개막",
            "description": "2004년 11월 2일, 조지 W. 부시 대통령이 존 케리 민주당 후보를 꺾고 재선에 성공했습니다. 9·11 이후 형성된 전시대통령 이미지와 보수 기독교 유권자의 결집이 승리를 견인했으며, 네오콘 주도의 공세적 단독 행동주의와 민주주의 확산 독트린이 2기 행정부에서도 지속될 것임을 예고했습니다.",
            "category": "정치",
            "trigger": {"year": 2004, "month": 11, "target_country": None},
            "choices": [
                {
                    "choice_id": "bush2_strengthen_bilateral",
                    "label": "워싱턴과의 양자 동맹 최우선 확인 및 안보 밀착 강화",
                    "expected_impact": "미국의 확고한 핵우산과 안보 공약을 보장받으나 독자적 외교 공간이 축소됩니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -400000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "bush2_strategic_hedging",
                    "label": "다극화 질서 대비 전략적 자율성 확보 및 비미주권 협력 다변화",
                    "expected_impact": "중국, EU와의 경제 파트너십을 넓혀 리스크를 분산시킵니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 500000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "bush2_demand_consultation",
                    "label": "한반도·지역 안보 현안에 대한 일방통행 배제 및 공동 협의 요구",
                    "expected_impact": "자주적 국익을 관철하나 워싱턴과의 불협화음이 커질 수 있습니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 0.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_11_us_election_bush_reelected.webp",
            "image_fallback_key": "fallback_domestic",
            "sfx_cue": "teletype_key"
        },
        # 10. T59 (2004.11) - Orange Revolution
        {
            "id": "event_2004_11_orange_revolution",
            "title": "우크라이나 오렌지 혁명과 유라시아 지정학 격돌",
            "description": "2004년 11월 우크라이나 대선 결선 투표에서 친러 성향 야누코비치의 부정선거 의혹이 불거지자, 수도 키이우 독립광장에 수십만 명의 시민들이 오렌지색 깃발을 들고 집결했습니다. 시민 불복종 운동 끝에 친서방 성향 유셴코가 재투표에서 승리하며 우크라이나는 동서 진영 갈등의 최전선으로 떠올랐습니다.",
            "category": "정치",
            "trigger": {"year": 2004, "month": 11, "target_country": None},
            "choices": [
                {
                    "choice_id": "orange_support_democratic_transition",
                    "label": "우크라이나 민주화 과정 공개 지지 및 경제 개혁 차관 지원",
                    "expected_impact": "서방 진영과의 연대를 과시하나 러시아의 천연가스 보복 조치 위험을 부릅니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -500000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "orange_pragmatic_neutrality",
                    "label": "내정 불간섭 원칙 준수 및 키이우-모스크바 간 가스 통과선 보호",
                    "expected_impact": "에너지 공급선 안정을 지키며 중립을 유지합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 100000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "orange_energy_diversification",
                    "label": "러시아산 가스 의존도 감축 및 LNG 수입 인프라 조기 착공",
                    "expected_impact": "장기적 에너지 안보 자립을 다지나 단기 투자비가 급증합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_11_orange_revolution.webp",
            "image_fallback_key": "fallback_domestic",
            "sfx_cue": "radio_chirp"
        },
        # 11. T60 (2004.12) - Indian Ocean Tsunami
        {
            "id": "event_2004_12_indian_ocean_tsunami",
            "title": "인도양 대지진 및 쓰나미 참사와 글로벌 인도주의 공조",
            "description": "2004년 12월 26일 아침, 인도네시아 수마트라섬 앞바다에서 규모 9.1의 초대형 해저 지진이 발생하여 최대 30m 높이의 쓰나미가 14개국 해안을 덮쳤습니다. 23만 명 이상이 목숨을 잃었으며, 사상 유례없는 전 지구적 구호 및 군 수송기·항모 전단 중심의 인도적 지원 작전이 전개되었습니다.",
            "category": "사회",
            "trigger": {"year": 2004, "month": 12, "target_country": None},
            "choices": [
                {
                    "choice_id": "tsunami_massive_military_aid",
                    "label": "해군 수송함 및 공군 수송기 긴급 파견과 대규모 국가 구호단 급파",
                    "expected_impact": "글로벌 재난 외교에서 주도권을 행사하고 국격을 높이나 막대한 국고와 군비가 투입됩니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 25,
                        "military_readiness_delta": 5
                    }
                },
                {
                    "choice_id": "tsunami_un_financial_donation",
                    "label": "유엔 긴급구호기금 재정 공여 및 민간 모금 운동 독려",
                    "expected_impact": "재정적 부담을 적정 수준으로 관리하며 인도주의적 의무를 다합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -400000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "tsunami_early_warning_system",
                    "label": "인도양 해양 쓰나미 조기경보 센서 네트워크 국책 R&D 참여",
                    "expected_impact": "글로벌 방재 기술 시장에서 입지를 굳히고 첨단 센서 수출 기반을 마련합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2004_12_indian_ocean_tsunami.webp",
            "image_fallback_key": "fallback_disaster",
            "sfx_cue": "radio_chirp"
        },
        # 12. T62 (2005.02) - Kyoto Protocol
        {
            "id": "event_2005_02_kyoto_protocol_in_force",
            "title": "교토의정서 공식 발효와 탄소 배출 규제의 서막",
            "description": "2005년 2월 16일, 러시아의 비준에 힘입어 온실가스 감축을 의무화한 교토의정서가 공식 발효되었습니다. 선진국에 법적 구속력 있는 배출량 감축 목표가 부과되었으며, 탄소배출권 거래 시장이 형성되는 등 글로벌 산업계에 환경 비용이 본격적으로 전가되기 시작했습니다.",
            "category": "경제",
            "trigger": {"year": 2005, "month": 2, "target_country": None},
            "choices": [
                {
                    "choice_id": "kyoto_green_transition",
                    "label": "신재생에너지 대규모 육성 펀드 조성 및 탄소 감축 조기 달성",
                    "expected_impact": "친환경 미래 산업을 선점하나 에너지 다소비 전통 제조업의 단기 생산 단가가 상승합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1400000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "kyoto_carbon_trading_hedge",
                    "label": "국제 탄소배출권 파생시장 활성화 및 유연성 메커니즘 활용",
                    "expected_impact": "배출권 매매를 통해 기업 부담을 최소화하고 금융 허브 역량을 강화합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -300000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "kyoto_protect_heavy_industry",
                    "label": "철강·석유화학 국가 기간산업 배출권 무상할당 확대 및 예외 요구",
                    "expected_impact": "제조업 수출 경쟁력을 지켜내나 국제 사회의 기후 악당 비판을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 500000000.0,
                        "political_power_delta": -10
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_02_kyoto_protocol_in_force.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "teletype_key"
        },
        # 13. T63 (2005.03) - China Anti-Secession Law
        {
            "id": "event_2005_03_china_anti_secession_law",
            "title": "중국 전국인민대표대회 '반분열국가법' 통과와 대만해협 긴장",
            "description": "2005년 3월 14일, 중국 전인대는 대만이 독립을 선언하거나 평화통일 가능성이 완전히 사라질 경우 '비평화적 수단(무력 사용)'을 취할 수 있음을 법제화한 반분열국가법을 만장일치로 통과시켰습니다. 대만 내 대규모 반대 시위와 미국의 강력한 반발이 이어졌습니다.",
            "category": "외교",
            "trigger": {"year": 2005, "month": 3, "target_country": None},
            "choices": [
                {
                    "choice_id": "anti_secession_defend_status_quo",
                    "label": "대만해협 평화와 현상유지 지지 성명 및 해상 통항로 안전 확인",
                    "expected_impact": "자유 항행 원칙을 방어하고 서방과의 공조를 지키나 대중국 수출에 마찰이 생깁니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -400000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "anti_secession_one_china_appease",
                    "label": "하나의 중국 원칙 존중 재확인 및 양안 대화 촉구",
                    "expected_impact": "중국과의 통상 관계를 원만히 유지하나 대서양 동맹국들로부터 기회주의 비판을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 600000000.0,
                        "political_power_delta": -5
                    }
                },
                {
                    "choice_id": "anti_secession_naval_patrol",
                    "label": "인근 해역 정찰 비행 및 대잠 초계 활동 증편",
                    "expected_impact": "만약의 해상 분쟁에 대비해 조기경보 태세를 다집니다.",
                    "state_modifiers": {
                        "stability_delta": -1,
                        "money_delta": -500000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_03_china_anti_secession_law.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "alert_klaxon"
        },
        # 14. T64 (2005.04) - China Peaceful Rise
        {
            "id": "event_2005_04_china_peaceful_rise",
            "title": "중국의 '화평굴기(和平崛起)' 독트린 선언과 유화 외교 공세",
            "description": "2005년 봄, 중국 지도부는 보아오 포럼과 아시아-아프리카 회의(반둥회의) 50주년을 계기로 중국의 성장이 세계에 위협이 아닌 기회라는 '화평굴기' 독트린을 본격 천명했습니다. 동남아, 아프리카, 남미에 대한 차관 지원과 무역 확대를 약속하며 미국의 대중 포위망을 돌파하려 시도했습니다.",
            "category": "외교",
            "trigger": {"year": 2005, "month": 4, "target_country": None},
            "choices": [
                {
                    "choice_id": "peaceful_rise_expand_trade",
                    "label": "대중 통상 교역 확대 및 한·중·일 FTA 또는 양자 경협 심화",
                    "expected_impact": "거대 중국 내수 시장 수출을 통해 국가 GDP 성장을 견인합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": 1500000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "peaceful_rise_strategic_skepticism",
                    "label": "화평굴기 이면의 군비 확장 경계 및 기술 유출 차단 조치",
                    "expected_impact": "핵심 기술과 안보 주권을 지키나 중국의 보이지 않는 무역 보복에 직면합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -600000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "peaceful_rise_regional_infrastructure",
                    "label": "아시아 인프라 연계 사업 공동 참여 및 자원 개발 지분 확보",
                    "expected_impact": "지역 개발 프로젝트에 참여해 건설 및 원자재 지분을 획득합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_04_china_peaceful_rise.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 15. T67 (2005.07) - London Bombings
        {
            "id": "event_2005_07_london_bombings",
            "title": "런던 7·7 지하철·버스 동시다발 자살 폭탄 테러",
            "description": "2005년 7월 7일 출근길, 영국 런던의 지하철 3곳과 2층 버스 1대에서 알카에다에 고무된 영국 국적 자생적 테러리스트 4명에 의한 동시다발 자폭 테러가 일어났습니다. 52명이 사망하고 700여 명이 부상을 입었으며, 서구권 내부에서 자라난 '외로운 늑대' 자생적 테러의 충격이 현실화되었습니다.",
            "category": "첩보",
            "trigger": {"year": 2005, "month": 7, "target_country": None},
            "choices": [
                {
                    "choice_id": "london_homegrown_surveillance",
                    "label": "자생적 극단주의 차단을 위한 전자통신 감청 및 대테러 수사권 확대",
                    "expected_impact": "내부 테러 모의를 선제 적발하나 사생활 침해와 시민사회의 반발이 일어납니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -600000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "london_social_integration",
                    "label": "소수자 커뮤니티 사회 통합 프로그램 및 다문화 청년 고용 펀드",
                    "expected_impact": "극단주의로의 경도를 막는 근본 치유책이나 성과가 나타나기까지 오랜 시간이 걸립니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "london_cctv_ai_grid",
                    "label": "수도권 전역 첨단 안면인식 CCTV 및 스마트 통합관제망 구축",
                    "expected_impact": "공공장소 치안을 완벽에 가깝게 통제하지만 빅브라더 논란이 발생합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_07_london_bombings.webp",
            "image_fallback_key": "fallback_intel",
            "sfx_cue": "alert_klaxon"
        },
        # 16. T67 (2005.07) - Yuan Depeg
        {
            "id": "event_2005_07_yuan_depeg",
            "title": "중국 인민은행 위안화 달러 페그제 폐지 및 통화바스켓 환율제 도입",
            "description": "2005년 7월 21일, 중국 인민은행은 10여 년간 유지해 온 미 달러화 고정환율제(달러당 8.28위안)를 공식 폐지하고, 주요 통화 바스켓을 참조하는 관리변동환율제로 전환하며 위안화 가치를 즉각 2.1% 절상했습니다. 미국의 환율 조작국 압박을 완화하면서도 위안화 국제화의 첫발을 내디뎠습니다.",
            "category": "경제",
            "trigger": {"year": 2005, "month": 7, "target_country": None},
            "choices": [
                {
                    "choice_id": "yuan_export_competitiveness_gain",
                    "label": "대중국 수출 가격 경쟁력 우위 활용 및 첨단 완제품 공세",
                    "expected_impact": "위안화 절상에 따른 가격 이점을 바탕으로 중국 시장 수출 실적을 끌어올립니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 1200000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "yuan_currency_hedge",
                    "label": "환변동 보험 긴급 지원 및 중소 수출기업 외환 리스크 방어",
                    "expected_impact": "글로벌 환율 급변기에 국내 수출 기업들의 연쇄 도산을 방지합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -500000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "yuan_fx_reserve_diversification",
                    "label": "외환보유액 달러 편중 탈피 및 다변화 포트폴리오 구축",
                    "expected_impact": "유로, 엔, 위안 자산을 확충하여 달러화 약세 충격을 선제 흡수합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 200000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_07_yuan_depeg.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "teletype_key"
        },
        # 17. T68 (2005.08) - Hurricane Katrina
        {
            "id": "event_2005_08_hurricane_katrina",
            "title": "5등급 초대형 허리케인 카트리나와 미 멕시코만 에너지 생산 마비",
            "description": "2005년 8월 29일, 5등급 허리케인 카트리나가 미국 남부 루이지애나주 뉴올리언스를 강타했습니다. 제방이 무너지며 도시의 80%가 물에 잠겼고 1,800명 이상이 숨졌습니다. 멕시코만 일대 해상 정유 시설과 석유 시추선이 완파되면서 국제 유가가 배럴당 70달러를 돌파하며 글로벌 스태그플레이션 우려를 촉발했습니다.",
            "category": "사회",
            "trigger": {"year": 2005, "month": 8, "target_country": None},
            "choices": [
                {
                    "choice_id": "katrina_spr_release",
                    "label": "정부 전략비축유(SPR) 긴급 방출 및 원유 가격 안정화 조치",
                    "expected_impact": "단기 유가 폭등세를 진정시키나 국가 에너지 비축량이 소모됩니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -400000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "katrina_refinery_efficiency",
                    "label": "국내 정유 시설 고도화 설비 가동 및 대체 공급선 다변화",
                    "expected_impact": "중동 및 러시아산 중질유 정제 처리를 확대하여 수급 차질을 메웁니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "katrina_us_disaster_relief",
                    "label": "대미 긴급 재난 구호 물품 및 의료 지원단 파견",
                    "expected_impact": "초강대국의 국가적 재난에 손을 내밀어 대미 외교적 신뢰 자산을 축적합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -300000000.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_08_hurricane_katrina.webp",
            "image_fallback_key": "fallback_disaster",
            "sfx_cue": "radio_chirp"
        },
        # 18. T70 (2005.10) - Kashmir Earthquake
        {
            "id": "event_2005_10_kashmir_earthquake",
            "title": "파키스탄·인도 카슈미르 대지진과 인도주의 정전",
            "description": "2005년 10월 8일, 남아시아 카슈미르 국경 지대에서 규모 7.6의 강진이 발생하여 파키스탄령 카슈미르를 중심으로 8만 6천 명 이상이 사망하고 수백만 명의 이재민이 발생했습니다. 험준한 산악 지형과 혹한으로 구호에 어려움을 겪었으나, 참사를 계기로 인도와 파키스탄 양국이 임시 국경선을 열고 구호 물자를 나누는 화해의 계기가 마련되었습니다.",
            "category": "사회",
            "trigger": {"year": 2005, "month": 10, "target_country": None},
            "choices": [
                {
                    "choice_id": "kashmir_humanitarian_corridor",
                    "label": "유엔 긴급 항공 구호 파견 및 남아시아 평화 프로세스 지지",
                    "expected_impact": "분쟁지 화해 분위기를 지지하고 인도주의 외교 평판을 높입니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -500000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "kashmir_winter_shelter_grant",
                    "label": "혹한 대비 난방 텐트 및 의료 의약품 긴급 지원 공여",
                    "expected_impact": "이재민 생존율을 높이며 현지 사회에 우호적 여론을 형성합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -300000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "kashmir_geopolitical_vigilance",
                    "label": "남아시아 전선 정세 주시 및 국경 군사 균형 모니터링",
                    "expected_impact": "추가 자원 지출을 아끼며 중동-남아시아 안보 역학을 관망합니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 0.0,
                        "political_power_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2005_10_kashmir_earthquake.webp",
            "image_fallback_key": "fallback_disaster",
            "sfx_cue": "radio_chirp"
        }
    ]
    return events
