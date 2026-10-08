"""
Act 4 Builder (2008.09 - 2009.12 / Turns 105 - 120): 10 Fixed Historical Events
Strictly conforms to docs/CONTENT_PLAN.md §1.2 & §1.3 and docs/HISTORICAL_SCENARIOS_2003_2009.md §5.
"""

def get_act4_events():
    events = [
        # 1. T105 (2008.09) - Lehman Brothers Collapse
        {
            "id": "event_2008_09_lehman_brothers_collapse",
            "title": "리먼 브라더스 파산과 글로벌 대공황급 금융위기 폭발",
            "description": "2008년 9월 15일, 158년 역사의 미국 4대 투자은행 리먼 브라더스가 6,130억 달러의 부채를 안고 파산 보호를 신청했습니다. 월가의 신용 경색이 전 세계 금융망을 순식간에 마비시켰으며, 글로벌 증시 폭락, 국제 단기 자금 시장 동결, 신흥국 외환위기 도미노가 이어졌습니다.",
            "category": "경제",
            "trigger": {"year": 2008, "month": 9, "target_country": None},
            "is_black_swan": True,
            "choices": [
                {
                    "choice_id": "lehman_us_fed_currency_swap",
                    "label": "미 연준(Fed) 양자 통화스와프 체결 및 은행 외채 전액 지급보증",
                    "expected_impact": "외환위기 전이를 막고 시장 패닉을 잠재우나 막대한 국가 재정 채무 위험을 떠안습니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -2500000000.0,
                        "political_power_delta": 25
                    }
                },
                {
                    "choice_id": "lehman_fiscal_super_stimulus",
                    "label": "국가 비상 추경 편성 및 기간산업 긴급 유동성 수혈 펀드 가동",
                    "expected_impact": "기업 연쇄 부도를 막고 고용 충격을 완화하지만 국가 채무 비율이 급등합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -4000000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "lehman_draconian_austerity_restructure",
                    "label": "부실 금융기관 과감한 정리 및 긴축 재정 체질 개선",
                    "expected_impact": "도덕적 해이를 막고 재정 건전성을 지키나 단기 실업률과 경기 침체가 극대화됩니다.",
                    "state_modifiers": {
                        "stability_delta": -6,
                        "money_delta": 1000000000.0,
                        "political_power_delta": -15
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_09_lehman_brothers_collapse.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "alert_klaxon"
        },
        # 2. T107 (2008.11) - Washington G20 Summit
        {
            "id": "event_2008_11_washington_g20_summit",
            "title": "제1차 워싱턴 G20 금융정상회의와 다자 경제 거버넌스 출범",
            "description": "2008년 11월 15일, 워싱턴 DC에서 G7을 넘어 신흥 경제국이 동등한 주체로 참여한 최초의 G20 정상회의가 열렸습니다. 금융위기 극복을 위한 재정 부양 공조, 보호무역주의 배격, IMF 지분 개혁에 합의하며 서구 중심의 브레턴우즈 체제가 다극화된 신흥국 포용 체제로 재편되었습니다.",
            "category": "외교",
            "trigger": {"year": 2008, "month": 11, "target_country": None},
            "choices": [
                {
                    "choice_id": "g20_lead_multilateral_accord",
                    "label": "G20 트로이카 의장단 참여 및 차기 정상회의 유치 결단",
                    "expected_impact": "신흥국과 선진국의 가교 역할을 맡아 국가적 외교 위상을 선진국 반열로 끌어올립니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -800000000.0,
                        "political_power_delta": 30
                    }
                },
                {
                    "choice_id": "g20_imf_quota_expansion",
                    "label": "IMF 신흥국 특별인출권(SDR) 배정 확대 및 글로벌 안전망 기여",
                    "expected_impact": "국제 금융기구 내 발언권을 대폭 확대합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "g20_standstill_free_trade_pledge",
                    "label": "새로운 무역장벽 도입 동결(Standstill) 공약 선도 및 수출 보호",
                    "expected_impact": "보호무역 확산을 막아 국가 제조업 수출 판로를 사수합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": 1000000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_11_washington_g20_summit.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 3. T107 (2008.11) - US Election Obama
        {
            "id": "event_2008_11_us_election_obama",
            "title": "버락 오바마 미국 대통령 당선과 '희망과 변화' 외교",
            "description": "2008년 11월 4일, 버락 오바마 민주당 상원의원이 존 매케인 공화당 후보를 누르고 미국 역사상 최초의 아프리카계 대통령으로 당선되었습니다. 이라크 조기 철군, 다자주의 외교 복원, 적대국과의 조건 없는 대화를 공약하며 8년간의 부시 독트린 종식과 미국의 글로벌 리더십 쇄신을 천명했습니다.",
            "category": "정치",
            "trigger": {"year": 2008, "month": 11, "target_country": None},
            "choices": [
                {
                    "choice_id": "obama_align_multilateralism",
                    "label": "스마트 파워 외교 조조 및 기후·원전 다자 협력 강화",
                    "expected_impact": "새 행정부와의 정책 코드를 선제 일치시켜 미래지향적 포괄 동맹을 구축합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -500000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "obama_demand_clear_deterrence",
                    "label": "핵우산 재확인 및 전시작전통제권 전환 조건부 신중론 제기",
                    "expected_impact": "안보 공백 우려를 불식시키나 워싱턴과의 협상에서 진통을 겪습니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -300000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 10
                    }
                },
                {
                    "choice_id": "obama_peace_initiative_dialogue",
                    "label": "북핵 대화 재개 주도 및 동북아 평화 포괄 협상안 조기 타결",
                    "expected_impact": "한반도 긴장 완화를 모색하나 북한의 도발에 따른 역풍 가능성이 있습니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -200000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_11_us_election_obama.webp",
            "image_fallback_key": "fallback_domestic",
            "sfx_cue": "teletype_key"
        },
        # 4. T108 (2008.12) - Gaza War
        {
            "id": "event_2008_12_gaza_war",
            "title": "가자 전쟁('캐스트 리드 작전')과 중동 인도주의 파탄",
            "description": "2008년 12월 27일, 하마스의 로켓 공격에 맞서 이스라엘 방위군이 가자지구를 전면 공습하고 지상 작전을 개시했습니다. 3주간의 전투로 1,400명 이상의 팔레스타인인이 숨졌으며, 민간인 거주 구역 백린탄 사용 논란 등으로 전 세계적인 반전 시위와 국제법 위반 규탄이 빗발쳤습니다.",
            "category": "군사",
            "trigger": {"year": 2008, "month": 12, "target_country": None},
            "choices": [
                {
                    "choice_id": "gaza_un_humanitarian_relief",
                    "label": "유엔 긴급구호단 참여 및 가자 난민 긴급 의약품 항공 공수",
                    "expected_impact": "국제 인도주의 규범을 수호하고 아랍권과의 우호 관계를 지킵니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -400000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "gaza_principled_neutrality",
                    "label": "양측의 무력 사용 중단 촉구 및 교전 불간섭 원칙 유지",
                    "expected_impact": "외교적 마찰을 피하나 소극적이라는 국내외 비판을 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "gaza_middle_east_trade_corridor",
                    "label": "홍해·수에즈 해상 통항로 호위 및 자국 상선 안전 호송",
                    "expected_impact": "국가 원유 수송선의 안전을 지켜내나 전비 지출이 늘어납니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -600000000.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2008_12_gaza_war.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 5. T111 (2009.03) - US-Russia Reset Button
        {
            "id": "event_2009_03_us_russia_reset_button",
            "title": "미·러 외교 '리셋(Reset) 버튼'과 신전략무기감축협정(New START)",
            "description": "2009년 3월 6일 제네바에서 힐러리 클린턴 미국 국무장관과 세르게이 라브로프 러시아 외무장관이 만나 빨간색 '리셋(재설정)' 버튼을 누르며 관계 개선을 선언했습니다. 2008년 조지아 전쟁으로 파탄 났던 미·러 관계의 해빙을 도모하고, 배치 핵탄두를 1,550기로 줄이는 전략무기 감축 협상이 시작되었습니다.",
            "category": "외교",
            "trigger": {"year": 2009, "month": 3, "target_country": None},
            "choices": [
                {
                    "choice_id": "reset_support_arms_reduction",
                    "label": "글로벌 핵군축 지지 선언 및 핵안보정상회의 유치 결단",
                    "expected_impact": "비핵 평화 국가로서의 국제적 위상을 최고조로 끌어올립니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -300000000.0,
                        "political_power_delta": 25
                    }
                },
                {
                    "choice_id": "reset_russia_energy_partnership",
                    "label": "시베리아 천연가스관 연결 및 대러 삼각 경협 실리 추진",
                    "expected_impact": "에너지 비용을 획기적으로 낮출 인프라 협상을 가동합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "reset_eastern_front_hedging",
                    "label": "단기적 해빙에 편승하지 않고 전통적 방위 공약 불변 원칙 유지",
                    "expected_impact": "안보 긴장의 끈을 놓지 않고 만약의 정세 역전에 대비합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 10,
                        "military_readiness_delta": 5
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_03_us_russia_reset_button.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 6. T112 (2009.04) - H1N1 Swine Flu Pandemic
        {
            "id": "event_2009_04_h1n1_swine_flu_pandemic",
            "title": "H1N1 신종플루 전 세계 대유행과 국가 보건 안보 비상",
            "description": "2009년 4월 멕시코와 미국에서 시작된 신종 인플루엔자 A(H1N1)가 41년 만에 WHO 팬데믹 최고 경보 단계인 6단계(대유행)에 도달했습니다. 전 세계 수천만 명이 감염되고 항바이러스제(타미플루) 확보 전쟁이 벌어지며 백신 주권이 국가 안보의 핵심 역량으로 떠올랐습니다.",
            "category": "사회",
            "trigger": {"year": 2009, "month": 4, "target_country": None},
            "choices": [
                {
                    "choice_id": "h1n1_national_tamiflu_stockpile",
                    "label": "국민 30%분 타미플루 조기 확보 및 국산 백신 긴급 상용화 지원",
                    "expected_impact": "백신 주권을 세워 사회적 공포를 완벽히 통제합니다.",
                    "state_modifiers": {
                        "stability_delta": 5,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "h1n1_school_public_gathering_curfew",
                    "label": "전국 휴교령 및 대규모 공공 집회·행사 전면 통제",
                    "expected_impact": "바이러스 확산 속도를 억제하나 자영업 및 서비스 소비가 침체됩니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": -800000000.0,
                        "political_power_delta": 5
                    }
                },
                {
                    "choice_id": "h1n1_who_global_vaccine_sharing",
                    "label": "WHO와 개도국을 위한 백신 무상 공여 기금 출자",
                    "expected_impact": "인도주의 보건 외교로 국격을 드높입니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -400000000.0,
                        "political_power_delta": 20
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_04_h1n1_swine_flu_pandemic.webp",
            "image_fallback_key": "fallback_disaster",
            "sfx_cue": "radio_chirp"
        },
        # 7. T113 (2009.05) - DPRK Second Nuclear Test
        {
            "id": "event_2009_05_dprk_second_nuclear_test",
            "title": "북한 제2차 지하 핵실험과 유엔 안보리 결의 1874호 채택",
            "description": "2009년 5월 25일 오전 9시 54분, 북한이 길주군 풍계리에서 1차 핵실험의 4배에 달하는 파괴력(규모 4.5)의 2차 지하 핵시험을 단행했습니다. 유엔 안보리는 전원일치로 결의 1874호를 채택해 대북 화물 검색 의무화와 모든 무기 수출입 금지 등 포괄적 봉쇄 조치를 단행했습니다.",
            "category": "군사",
            "trigger": {"year": 2009, "month": 5, "target_country": None},
            "is_black_swan": True,
            "choices": [
                {
                    "choice_id": "nuclear2_psi_full_participation",
                    "label": "대량살상무기 확산방지구상(PSI) 전면 정식 가입 및 서해 방호 강화",
                    "expected_impact": "핵 밀수를 차단하는 국제 대열에 동참하나 북한의 서해 무력 보복 선언에 직면합니다.",
                    "state_modifiers": {
                        "stability_delta": -2,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 25,
                        "military_readiness_delta": 20
                    }
                },
                {
                    "choice_id": "nuclear2_unsc_1874_cargo_inspect",
                    "label": "유엔 결의 1874호 의거 북한 의심 선박 공해상 검색 권한 집행",
                    "expected_impact": "철저한 해상 차단망을 가동해 대북 무기 거래망을 궤멸시킵니다.",
                    "state_modifiers": {
                        "stability_delta": 0,
                        "money_delta": -600000000.0,
                        "political_power_delta": 20,
                        "military_readiness_delta": 15
                    }
                },
                {
                    "choice_id": "nuclear2_strategic_patience_containment",
                    "label": "도발에 보상 없는 '전략적 인내' 확립 및 독자 국방력 자립 가속화",
                    "expected_impact": "원칙적 대북 억지망을 구축하고 타격 체계 국산화에 박차를 가합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 15,
                        "military_readiness_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_05_dprk_second_nuclear_test.webp",
            "image_fallback_key": "fallback_military",
            "sfx_cue": "alert_klaxon"
        },
        # 8. T114 (2009.06) - BRICs First Summit
        {
            "id": "event_2009_06_brics_first_summit",
            "title": "제1차 BRICs(브릭스) 정상회의와 신흥국 다극화 연대",
            "description": "2009년 6월 16일, 러시아 예카테린부르크에서 브라질, 러시아, 인도, 중국 4개국 정상이 모여 최초의 BRICs 공식 정상회의를 개최했습니다. 달러 패권의 한계를 지적하고 국제 금융기구 내 신흥국 지분 확대와 다극화된 국제 질서를 공동 선언하며 탈달러화와 신남남 협력의 기틀을 마련했습니다.",
            "category": "외교",
            "trigger": {"year": 2009, "month": 6, "target_country": None},
            "choices": [
                {
                    "choice_id": "brics_bilateral_currency_swaps",
                    "label": "신흥국들과의 통화스와프 체결 및 무역 결제 통화 다변화",
                    "expected_impact": "달러 유동성 위기 리스크를 분산하고 신흥 시장 수출 판로를 다변화합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": 1500000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "brics_defend_western_dollar_order",
                    "label": "기존 브레턴우즈 체제 및 기축통화 달러 결제 질서 유지 지지",
                    "expected_impact": "서방 금융 시장과의 신뢰를 다지나 신흥국들의 견제를 받습니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": 500000000.0,
                        "political_power_delta": 10
                    }
                },
                {
                    "choice_id": "brics_resource_trade_deals",
                    "label": "브릭스 국가들과의 핵심 광물·원자재 장기 공급 파트너십",
                    "expected_impact": "희토류, 철광석, 원유 등 국가 기간 자원 공급선을 안정적으로 확보합니다.",
                    "state_modifiers": {
                        "stability_delta": 2,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 15
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_06_brics_first_summit.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "teletype_key"
        },
        # 9. T119 (2009.11) - Dubai World Debt Crisis
        {
            "id": "event_2009_11_dubai_world_debt_crisis",
            "title": "두바이월드 모라토리엄(지불유예) 선언과 사막의 신기루 충격",
            "description": "2009년 11월 25일, 아랍에미리트(UAE) 두바이 정부의 최대 국영 투자기업 두바이월드가 590억 달러 규모의 채무 상환 유예를 선언했습니다. 인공섬 팜 주메이라와 세계 최고층 빌딩 부르즈 할리파로 상징되던 부동산 개발 광풍의 거품이 꺼지며 글로벌 신용시장에 제2의 충격을 안겼습니다.",
            "category": "경제",
            "trigger": {"year": 2009, "month": 11, "target_country": None},
            "choices": [
                {
                    "choice_id": "dubai_overseas_builder_emergency_loan",
                    "label": "중동 진출 건설사 및 플랜트 수주 기업 긴급 외화 보증 지원",
                    "expected_impact": "국내 대형 건설사들의 연쇄 유동성 부도를 선제 방어합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": -1200000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "dubai_abu_dhabi_bailout_arbitrage",
                    "label": "아부다비 왕가와의 직통 외교를 통한 미수금 전액 회수 협상",
                    "expected_impact": "풍부한 오일머니를 쥔 아부다비의 보증을 얻어내 손실을 전액 만회합니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": 500000000.0,
                        "political_power_delta": 20
                    }
                },
                {
                    "choice_id": "dubai_cut_speculative_real_estate",
                    "label": "부동산 PF 및 해외 고위험 대체투자 전면 감사 및 축소",
                    "expected_impact": "도덕적 해이를 근절하고 금융 자본을 실물 제조업으로 유도합니다.",
                    "state_modifiers": {
                        "stability_delta": 1,
                        "money_delta": 0.0,
                        "political_power_delta": 10
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_11_dubai_world_debt_crisis.webp",
            "image_fallback_key": "fallback_economy",
            "sfx_cue": "alert_klaxon"
        },
        # 10. T120 (2009.12) - Copenhagen Climate Accord
        {
            "id": "event_2009_12_copenhagen_climate_accord",
            "title": "코펜하겐 유엔 기후변화협약 총회(COP15)와 10년의 대단원",
            "description": "2009년 12월 18일, 덴마크 코펜하겐에서 115개국 정상들이 모여 포스트 교토의정서 체제를 논의했습니다. 선진국과 개도국 간의 치열한 대립 끝에 법적 구속력 없는 정치적 선언에 그쳤으나, 지구 기온 상승 2도 이내 제한과 2000년대 10년을 마무리하고 저탄소 녹색성장의 새 시대로 향하는 인류의 고뇌를 보여주었습니다.",
            "category": "외교",
            "trigger": {"year": 2009, "month": 12, "target_country": None},
            "choices": [
                {
                    "choice_id": "copenhagen_pledge_green_growth",
                    "label": "온실가스 자발적 감축 목표 채택 및 글로벌 녹색성장 선도국 선언",
                    "expected_impact": "친환경 기술 수출과 글로벌 소프트파워를 극대화하며 영예로운 통치를 완성합니다.",
                    "state_modifiers": {
                        "stability_delta": 5,
                        "money_delta": -1500000000.0,
                        "political_power_delta": 30
                    }
                },
                {
                    "choice_id": "copenhagen_protect_national_competitiveness",
                    "label": "국가 산업 경쟁력 보호 최우선 및 단계적 유연 감축 노선",
                    "expected_impact": "제조업 기반을 튼튼히 보존하여 120턴 최종 경제 스코어를 극대화합니다.",
                    "state_modifiers": {
                        "stability_delta": 3,
                        "money_delta": 2000000000.0,
                        "political_power_delta": 15
                    }
                },
                {
                    "choice_id": "copenhagen_technology_transfer_broker",
                    "label": "개도국 대상 첨단 기후 방재 기술 이전 및 녹색기후기금 창설 주도",
                    "expected_impact": "선진국과 신흥국을 잇는 글로벌 중견국 거버넌스를 확립합니다.",
                    "state_modifiers": {
                        "stability_delta": 4,
                        "money_delta": -1000000000.0,
                        "political_power_delta": 35
                    }
                }
            ],
            "image_asset_path": "assets/events/2009_12_copenhagen_climate_accord.webp",
            "image_fallback_key": "fallback_diplomacy",
            "sfx_cue": "classified_stamp"
        }
    ]
    return events
