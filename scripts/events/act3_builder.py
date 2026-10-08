"""
Act 3 Builder (2006 - 2008.08 / Turns 73 - 104): 14 Fixed Historical Events
Strictly conforms to docs/CONTENT_PLAN.md §1.2 & §1.3 and docs/HISTORICAL_SCENARIOS_2003_2009.md §4.
"""

def get_act3_events():
    events = [
        # 1. T73 (2006.01) - Russia-Ukraine Gas Dispute
        {
            "id": "event_2006_01_russia_ukraine_gas_dispute",
            "title": "러시아 가스프롬 대우크라이나 가스관 밸브 차단과 유럽 에너지 위기",
            "description": "2006년 1월 1일, 러시아 국영 가스프롬은 우크라이나와의 가스 가격 인상 협상이 결렬되자 우크라이나행 천연가스 밸브를 전면 차단했습니다. 우크라이나를 경유해 유럽으로 향하던 가스 공급량까지 급감하며 이탈리아, 독일 등 유럽 각국에 겨울철 난방 비상이 걸렸고, 에너지가 지정학적 무기로 전면화되었습니다.",
            "category": "경제",
            "trigger": {"year": 2006, "month": 1, "target_country": None},
            "choices": [
                {
                    "choice_id": "gas_strategic_stockpile_boost",
                    "label": "국가 전략 비축 가스 확충 및 장기 LNG 직도입 계약 체결",
                    "expected_impact": "에너지 공급 충격을 흡수하지만 비축 시설 건설과 도입 단가 프리미엄이 발생합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "gas_transit_treaty_arbitration",
                    "label": "에너지 헌장 조약(ECT) 기반 국제 중재 및 파이프라인 통과선 감시단 파견",
                    "expected_impact": "국제법적 중재로 분쟁을 진정시키나 러시아의 영향력을 제어하기엔 역부족입니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -200000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "gas_nuclear_power_acceleration",
                    "label": "원자력 발전소 신규 증설 및 기저 부하 자립 로드맵 발표",
                    "expected_impact": "장기적 발전 원가를 낮추나 환경단체의 반발과 초기 건설 비용이 투입됩니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -2000000000.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2006_01_russia_ukraine_gas_dispute.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "teletype_key"
        },
        # 2. T79 (2006.07) - Second Lebanon War
        {
            "id": "event_2006_07_second_lebanon_war",
            "title": "제2차 레바논 전쟁과 헤즈볼라 비대칭 미사일 교전",
            "description": "2006년 7월 12일, 레바논 시아파 무장정파 헤즈볼라의 국경 기습과 이스라엘 군인 납치를 계기로 이스라엘군이 레바논 전역에 대대적 공습과 지상 작전을 감행했습니다. 34일간 이어진 전쟁에서 헤즈볼라는 4,000발에 달하는 카튜샤 로켓과 첨단 대전차 미사일로 이스라엘 정규군에 심대한 타격을 주며 비대칭 하이브리드전의 위력을 과시했습니다.",
            "category": "군사",
            "trigger": {"year": 2006, "month": 7, "target_country": None},
            "choices": [
                {
                    "choice_id": "lebanon_un_peacekeeping_dispatch",
                    "label": "유엔 레바논 평화유지군(UNIFIL) 동명부대 파병 및 정전 감시",
                    "expected_impact": "유엔 평화유지 활동에 기여하며 국격을 높이나 해외 파병 장병들의 피격 위험이 따릅니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -600000000.0,
                        "political_power_delta": 20,
                        "military_readiness_delta": 5
                    }
                },
                {
                    "choice_id": "lebanon_hybrid_warfare_rd",
                    "label": "능동방호장치(APS) 및 로켓 요격 아이언돔급 방공망 기술 R&D 착수",
                    "expected_impact": "대전차 미사일과 로켓탄을 막아내는 차세대 방호 체계를 국산화합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "lebanon_strict_arms_embargo",
                    "label": "중동 분쟁 당사자 전면 무기 금수 및 비군사적 인도 구호 집중",
                    "expected_impact": "분쟁 연루 리스크를 차단하나 방산 수출 기회를 상실합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -200000000.0,
                        "political_power_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2006_07_second_lebanon_war.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 3. T82 (2006.10) - DPRK First Nuclear Test
        {
            "id": "event_2006_10_dprk_first_nuclear_test",
            "title": "북한 제1차 지하 핵실험 단행과 한반도 핵 그림자",
            "description": "2006년 10월 9일 오전 10시 35분, 북한 함경북도 길주군 풍계리 핵시험장에서 리히터 규모 3.9의 인공지진이 감지되었으며, 조선중앙통신은 '지하 핵시험을 안전하고 성공적으로 진행했다'고 전격 발표했습니다. 동북아 안보의 루비콘강을 건넌 사건으로, 유엔 안보리는 결의 1718호를 통해 사상 최강의 대북 제재를 채택했습니다.",
            "category": "군사",
            "trigger": {"year": 2006, "month": 10, "target_country": None},
            "is_black_swan": True,
            "choices": [
                {
                    "choice_id": "nuclear_extended_deterrence_lock",
                    "label": "한미 안보협의회의(SCM) 핵우산 문서화 및 킬체인 선제타격 교리 수립",
                    "expected_impact": "미국의 확장억제를 공식 보장받고 군사적 대비태세를 최고도로 다집니다.",
                    "state_modifiers": {
                        "stability_delta": -2,
                        "money_delta": -1800000000.0,
                        "political_power_delta": 20,
                        "military_readiness_delta": 20
                    }
                },
                {
                    "choice_id": "nuclear_unsc_1718_enforcement",
                    "label": "유엔 결의 1718호 대북 금융·해상 제재 전면 동참 및 경협 잠정 중단",
                    "expected_impact": "국제 대북 압박망을 완성하나 남북 관계가 파국으로 치닫습니다.",
                    "state_modifiers": {
                        "stability_delta": -3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "nuclear_crisis_diplomacy_summit",
                    "label": "베이징 채널 가동 및 6자회담 2.13 합의 조기 도출 총력전",
                    "expected_impact": "대화 국면으로 전환시켜 시장 패닉을 진정시키나 굴종 외교 비판을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -500000000.0,
                        "political_power_delta": -5
                    }
                }
            ],
            "image_asset_path": "assets/events/2006_10_dprk_first_nuclear_test.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 4. T84 (2006.12) - Saddam Execution
        {
            "id": "event_2006_12_saddam_execution",
            "title": "사담 후세인 사형 집행과 이라크 종파 분쟁의 격화",
            "description": "2006년 12월 30일 새벽, 두자일 마을 시아파 주민 학살 혐의로 유죄 판결을 받은 사담 후세인 전 이라크 대통령의 교수형이 집행되었습니다. 후세인의 처형 영상이 유출되며 수니파와 시아파 간의 유혈 종파 갈등이 폭발했고, 이라크 전역은 사실상의 내전 상태로 치달았습니다.",
            "category": "정치",
            "trigger": {"year": 2006, "month": 12, "target_country": None},
            "choices": [
                {
                    "choice_id": "saddam_sectarian_peacekeeping",
                    "label": "종파 갈등 중재 외교단 파견 및 바그다드 평화 정착 지원",
                    "expected_impact": "중동 평화 중재 노력을 펼치나 현지 폭력 사태를 통제하기엔 역부족입니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -400000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "saddam_fortify_bases",
                    "label": "주둔군 방호 기지 요새화 및 비전투 인력 위험 지역 철수",
                    "expected_impact": "피해 발생을 최소화하나 작전 반경이 위축됩니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -300000000.0,
                        "political_power_delta": 5,
                        "military_readiness_delta": 5
                    }
                },
                {
                    "choice_id": "saddam_regional_arms_deal",
                    "label": "안정 성향 중동 온건국가들과의 방산 안보 협력 확대",
                    "expected_impact": "자주국방 무기 수출 판로를 넓혀 재정적 이익을 거둡니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": 800000000.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2006_12_saddam_execution.webp",
            "image_fallback_key": "fallback_domestic",
            "sfx_cue": "classified_stamp"
        },
        # 5. T85 (2007.01) - China ASAT Test
        {
            "id": "event_2007_01_china_asat_test",
            "title": "중국 지상발사 위성요격(ASAT) 미사일 시험과 우주 군비경쟁",
            "description": "2007년 1월 11일, 중국 시창 위성발사센터에서 발사된 SC-19 탄도미사일이 고도 865km 궤도에 있던 중국의 노후 기상위성 펑윈 1C를 직격 파괴했습니다. 3,000개 이상의 거대한 우주 파편이 발생하여 각국 저궤도 위성을 위협했으며, 미·중 간 우주 전장화 경쟁이 수면 위로 폭발했습니다.",
            "category": "군사",
            "trigger": {"year": 2007, "month": 1, "target_country": None},
            "choices": [
                {
                    "choice_id": "asat_space_situational_awareness",
                    "label": "우주상황인식(SSA) 레이더 망 확충 및 위성 궤도 회피 제어 기술 개발",
                    "expected_impact": "국가 핵심 통신·정찰 위성을 우주 파편과 요격으로부터 보호합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "asat_un_peaceful_space_treaty",
                    "label": "우주 군비경쟁 방지(PAROS) 다자 협약 제정 주도 및 외교적 규탄",
                    "expected_impact": "우주의 평화적 이용 명분을 쥐나 강대국들의 군비 확장을 막기 어렵습니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -100000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "asat_responsive_launch_rd",
                    "label": "신속 재발사 소형 고체 발사체 및 정찰 마이크로위성 군집 개발",
                    "expected_impact": "유사시 격추된 위성을 즉각 보충하는 우주 복원력을 확보합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -1800000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2007_01_china_asat_test.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "radar_ping"
        },
        # 6. T86 (2007.02) - Subprime Mortgage Cracks
        {
            "id": "event_2007_02_subprime_mortgage_cracks",
            "title": "미국 서브프라임 모기지 균열과 글로벌 유동성 경색의 전조",
            "description": "2007년 2월, 미국 2위 서브프라임 모기지 대출업체 뉴센추리 파이낸셜이 파산 위기에 처하고, HSBC가 비우량 주택담보대출 부실로 100억 달러가 넘는 대손충당금을 쌓았습니다. 월가의 복잡한 파생상품(CDO)에 묻혀 있던 부실 뇌관이 터져 나오며 글로벌 신용시장에 암운이 드리웠습니다.",
            "category": "경제",
            "trigger": {"year": 2007, "month": 2, "target_country": None},
            "choices": [
                {
                    "choice_id": "subprime_stress_test_banks",
                    "label": "국내 시중은행 외화 유동성 전수 스트레스 테스트 및 건전성 규제",
                    "expected_impact": "해외 파생상품 부실 익스포저를 선제 차단하여 금융 방파제를 쌓습니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -500000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "subprime_easy_money_stimulus",
                    "label": "기준금리 동결 및 경기 연착륙을 위한 내수 소비 진작책 유지",
                    "expected_impact": "단기 경기 호황을 이어가나 장기 금융 버블 붕괴 위험을 키웁니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 800000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "subprime_fx_stabilization_fund",
                    "label": "외환시장안정기금 조성 및 통화스와프 외교 물밑 추진",
                    "expected_impact": "외화 자금 이탈에 대비한 긴급 유동성 라인을 확보합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2007_02_subprime_mortgage_cracks.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "alert_klaxon"
        },
        # 7. T88 (2007.04) - Estonia Cyberattack
        {
            "id": "event_2007_04_estonia_cyberattack",
            "title": "에스토니아 국가 기간망 분산서비스거부(DDoS) 대공습",
            "description": "2007년 4월 말, 에스토니아 탈린의 옛 소련 청동 군인상 이전 결정을 계기로 러시아계 해커들의 대대적인 사이버 공습이 시작되었습니다. 의회, 정부 부처, 시중은행, 언론사 웹사이트가 마비되며 세계 최초로 한 국가의 디지털 기간망이 마비되는 '사이버 국가 마비전'의 충격을 던졌습니다.",
            "category": "첩보",
            "trigger": {"year": 2007, "month": 4, "target_country": None},
            "choices": [
                {
                    "choice_id": "estonia_cyber_security_command",
                    "label": "국가사이버안전센터 국방 산하 격상 및 군 사이버사령부 창설",
                    "expected_impact": "국가 사이버 방호 역량을 군사적 수준으로 끌어올립니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "estonia_nato_cyber_alliance",
                    "label": "NATO 및 다자간 사이버 방위 공동 대응 협정 체결",
                    "expected_impact": "국제 사이버 방호 우산에 편입되나 주권 전산망 정보 공유 논란이 발생합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -400000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "estonia_critical_infrastructure_airgap",
                    "label": "전력·원전·군 지휘통신망 외부 인터넷 완전 망분리(Air-gap)",
                    "expected_impact": "핵심 시설의 해킹을 원천 차단하지만 업무 효율성이 저하됩니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2007_04_estonia_cyberattack.webp",
            "image_fallback_key": "fallback_intel",
            "sfx_cue": "teletype_key"
        },
        # 8. T93 (2007.09) - Operation Orchard
        {
            "id": "event_2007_09_operation_orchard",
            "title": "시리아 알키바르 비밀 원자로 정밀 폭격('오처드 작전')",
            "description": "2007년 9월 6일 새벽, 이스라엘 공군 F-15I 라암 전투기 8대가 시리아 동부 데이르에조르 지역의 비밀 플루토늄 원자로를 정밀 폭격하여 완파했습니다. 북한 기술진이 건설에 관여한 증거가 포착되며 중동-동북아 간 불법 핵확산 네트워크의 실체가 국제 사회에 적나라하게 드러났습니다.",
            "category": "군사",
            "trigger": {"year": 2007, "month": 9, "target_country": None},
            "choices": [
                {
                    "choice_id": "orchard_counter_proliferation_inspect",
                    "label": "대량살상무기 확산방지구상(PSI) 해상 봉쇄 차단 작전 참여",
                    "expected_impact": "북한·이란 등의 핵무기 부품 밀수출을 원천 봉쇄하나 국경 긴장이 고조됩니다.",
                    "state_modifiers": {
                        "stability_delta": -1,
                        "money_delta": -600000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "orchard_standoff_strike_doctrine",
                    "label": "공대지 스텔스 장거리 정밀순항미사일(타우러스급) 도입 추진",
                    "expected_impact": "적 종심 핵시설을 원거리에서 은밀히 파괴할 타격력을 확보합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -2000000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 15
                    }
                },
                {
                    "choice_id": "orchard_iaea_diplomatic_probe",
                    "label": "IAEA 사찰 강화 촉구 및 핵 비확산 외교 공조 유지",
                    "expected_impact": "무력 분쟁 대신 국제기구를 통한 검증을 요구합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -100000000.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2007_09_operation_orchard.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 9. T94 (2007.10) - Second Inter-Korean Summit
        {
            "id": "event_2007_10_second_inter_korean_summit",
            "title": "제2차 남북정상회담과 '10·4 남북공동선언' 채택",
            "description": "2007년 10월 2일부터 4일까지 평양에서 제2차 남북정상회담이 열려 '남북관계 발전과 평화번영을 위한 선언(10·4 선언)'이 채택되었습니다. 서해평화협력특별지대 조성, 개성공단 2단계 확장, 종전선언 추진 등 굵직한 합의를 담았으나, 대규모 재정 소요와 이행 담보에 대한 논란이 일었습니다.",
            "category": "외교",
            "trigger": {"year": 2007, "month": 10, "target_country": None},
            "choices": [
                {
                    "choice_id": "summit2_west_sea_peace_zone",
                    "label": "서해평화협력특별지대 추진 및 한반도 종전선언 4자 회담 제안",
                    "expected_impact": "군사적 충돌 위험을 획기적으로 낮추고 동북아 평화 번영을 주도합니다.",
                    "state_modifiers": {
                        "stability_delta": 5,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 25
                    }
                },
                {
                    "choice_id": "summit2_economic_cooperation_priority",
                    "label": "도로·철도 연결 및 개성공단 2단계 상업적 실리 우선 추진",
                    "expected_impact": "물류망 확충을 통해 중소기업의 활로를 뚫습니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -2500000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "summit2_denuclearization_conditionality",
                    "label": "비핵화 실질 진전과 연계한 엄격한 상호주의 경제 지원 원칙 고수",
                    "expected_impact": "대북 퍼주기 논란을 불식시키나 남북 합의의 즉각 이행이 지연됩니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2007_10_second_inter_korean_summit.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 10. T98 (2008.02) - Kosovo Independence
        {
            "id": "event_2008_02_kosovo_independence",
            "title": "코소보 일방적 독립 선언과 주권 승인 외교 전쟁",
            "description": "2008년 2월 17일, 코소보 의회는 세르비아로부터의 영구적 분리 독립을 일방적으로 선포했습니다. 미국과 서유럽 주요국들은 '특수한 사례'라며 즉각 승인했으나, 세르비아와 러시아, 중국 등은 유엔 결의 위반이자 국제 국경 불가변 원칙 훼손이라며 강력 반발했습니다.",
            "category": "외교",
            "trigger": {"year": 2008, "month": 2, "target_country": None},
            "choices": [
                {
                    "choice_id": "kosovo_recognize_western_solidarity",
                    "label": "서방 진영과 함께 코소보 독립 조기 공식 승인",
                    "expected_impact": "대서양 동맹과의 신뢰를 다지나 러시아 및 세르비아와의 관계가 급랭합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "kosovo_oppose_territorial_integrity",
                    "label": "국가 주권과 영토 보전 원칙 고수 및 승인 유보",
                    "expected_impact": "분리독립 선례 확산을 경계하는 비동맹권과의 관계를 보호합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "kosovo_balkans_peacekeeping_aid",
                    "label": "발칸 지역 인도적 재건 지원 및 경제 개발 기금 출연",
                    "expected_impact": "외교적 승인 갈등에서 한발 물러나 실질적 재건 협력을 제공합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -300000000.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_02_kosovo_independence.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 11. T100 (2008.04) - Global Food Crisis
        {
            "id": "event_2008_04_global_food_crisis",
            "title": "세계 곡물 가격 폭등과 '식량 안보' 비상사태",
            "description": "2008년 봄, 쌀, 밀, 옥수수 등 주요 곡물 가격이 기후 이변과 바이오연료 수요 급증, 투기 자본 유입으로 1년 만에 2배 이상 폭등했습니다. 베트남, 인도 등이 곡물 수출 금지령을 내리고 전 세계 30여 개국에서 식량 폭동이 발발하며 식량 주권이 국방의 핵심 영역으로 떠올랐습니다.",
            "category": "경제",
            "trigger": {"year": 2008, "month": 4, "target_country": None},
            "choices": [
                {
                    "choice_id": "food_overseas_agriculture_bases",
                    "label": "해외 농업 기지 확보 및 공공 곡물비축제도 법제화",
                    "expected_impact": "중장기 곡물 자급률을 높이고 수급 불안을 해소합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "food_emergency_grain_subsidies",
                    "label": "서민 식료품 물가 안정 긴급 보조금 지급 및 관세 면제",
                    "expected_impact": "장바구니 물가 충격을 완화하여 민생을 안정시킵니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -800000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "food_agri_biotech_revolution",
                    "label": "스마트팜 및 기후적응형 유전자변형 다수확 종자 R&D 투자",
                    "expected_impact": "농업 기술 혁신을 이루나 상용화까지 시간이 필요합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_04_global_food_crisis.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "alert_klaxon"
        },
        # 12. T103 (2008.07) - Oil Record $147
        {
            "id": "event_2008_07_oil_record_147",
            "title": "국제 유가 배럴당 $147 사상 최고치 폭등과 오일쇼크 공포",
            "description": "2008년 7월 11일, 뉴욕상업거래소(NYMEX)에서 서부텍사스산원유(WTI) 가격이 장중 배럴당 147.27달러라는 사상 초유의 기록을 세웠습니다. 중동 정세 불안과 신흥국 수요 급증, 투기 자본 쏠림이 겹쳐 전 세계 경제를 인플레이션과 비용 폭등의 나락으로 몰아넣었습니다.",
            "category": "경제",
            "trigger": {"year": 2008, "month": 7, "target_country": None},
            "choices": [
                {
                    "choice_id": "oil_emergency_fuel_tax_cut",
                    "label": "유류세 30% 한시 인하 및 에너지 취약계층 환급금 지급",
                    "expected_impact": "국민 물가 고통을 즉각 덜어주나 막대한 세수 결손이 발생합니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -2500000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "oil_mandatory_energy_saving",
                    "label": "국가 에너지 비상절약령 선포 및 승용차 요일제 의무화",
                    "expected_impact": "원유 수입액을 절감하나 국민 생활 불편으로 불만이 고조됩니다.",
                    "state_modifiers": {
                        "stability_delta": -2,
                        "money_delta": 1000000000.0,
                        "political_power_delta": -10
                    }
                },
                {
                    "choice_id": "oil_strategic_reserves_release",
                    "label": "정부 비축유 방출 및 해외 자주개발 유전 생산량 풀가동",
                    "expected_impact": "시장 수급 안정을 유도하고 정유업계의 연쇄 도산을 막습니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_07_oil_record_147.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "alert_klaxon"
        },
        # 13. T104 (2008.08) - Beijing Olympics Opening
        {
            "id": "event_2008_08_beijing_olympics_opening",
            "title": "2008 베이징 올림픽 개막과 중국의 세기적 대국 굴기",
            "description": "2008년 8월 8일 저녁 8시 8분, 베이징 냐오차오(새둥지) 주경기장에서 제29회 베이징 하계 올림픽이 화려하게 개막했습니다. 100년간의 서세동점 치욕을 씻고 21세기 신흥 초강대국으로 우뚝 선 중국의 국력과 소프트파워를 전 세계에 과시한 기념비적 순간이었습니다.",
            "category": "사회",
            "trigger": {"year": 2008, "month": 8, "target_country": None},
            "choices": [
                {
                    "choice_id": "olympics_sports_diplomacy_summit",
                    "label": "정상급 축하 사절단 파견 및 한·중·일 동북아 번영 대화 가동",
                    "expected_impact": "대중국 외교 관계를 최고조로 끌어올리고 역내 경협을 심화합니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -300000000.0,
                        "political_power_delta": 25
                    }
                },
                {
                    "choice_id": "olympics_national_brand_marketing",
                    "label": "올림픽 특수를 겨냥한 국가 첨단 IT·문화 상품 글로벌 마케팅",
                    "expected_impact": "글로벌 소비자들에게 국가 브랜드를 각인시켜 수출 실적을 거둡니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": 1200000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "olympics_tibet_human_rights_stance",
                    "label": "인권 및 환경 가치 준수 촉구와 비정치적 선수단 참가 한정",
                    "expected_impact": "자유민주주의 원칙을 지키나 베이징의 외교적 불쾌감을 삽니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_08_beijing_olympics_opening.webp",
            "image_fallback_key": "fallback_domestic",
            "sfx_cue": "teletype_key"
        },
        # 14. T104 (2008.08) - Russia-Georgia War
        {
            "id": "event_2008_08_russia_georgia_war",
            "title": "러시아-조지아 5일 전쟁과 탈냉전 국제 안보 질서의 파탄",
            "description": "2008년 8월 8일 베이징 올림픽 개막일 새벽, 조지아군이 남오세티야를 침공하자 러시아 제58군은 즉각 국경을 넘어 조지아 본토까지 진격했습니다. 5일 만에 조지아군을 완파하고 압하지야와 남오세티야의 독립을 승인한 러시아는 'NATO의 동진은 더 이상 용납할 수 없다'는 군사적 레드라인을 세계에 선언했습니다.",
            "category": "군사",
            "trigger": {"year": 2008, "month": 8, "target_country": None},
            "is_black_swan": True,
            "choices": [
                {
                    "choice_id": "georgia_nato_eastern_flank_solidarity",
                    "label": "러시아 침략 규탄 동참 및 동유럽 방어 기여금 공여",
                    "expected_impact": "대서양 동맹국들과의 연대를 다지나 러시아와의 무역 및 에너지 협력이 마비됩니다.",
                    "state_modifiers": {
                        "stability_delta": -1,
                        "money_delta": -800000000.0,
                        "political_power_delta": 20,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "georgia_pragmatic_neutral_stance",
                    "label": "조기 휴전 지지 및 대러 에너지 협력 지속 유지",
                    "expected_impact": "경제적 실리를 지키나 서방 동맹국들로부터 기회주의적 태도라는 비판을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 500000000.0,
                        "political_power_delta": -10
                    }
                },
                {
                    "choice_id": "georgia_independent_deterrence_buildup",
                    "label": "정규군 기계화 전단 화력 증강 및 자주국방 전력 긴급 배치",
                    "expected_impact": "힘에 의한 현상변경에 굴복하지 않는 철통같은 독자 방위력을 건설합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -2500000000.0,
                        "political_power_delta": 25,
                        "military_readiness_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_08_russia_georgia_war.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        }
    ]
    return events
