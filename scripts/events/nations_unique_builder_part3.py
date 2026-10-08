"""
Nation-Unique Event Builder Part 3: Germany (DEU), Great Britain (GBR), France (FRA) - 18 Events
Strictly adheres to docs/CONTENT_PLAN.md §2.6 ~ §2.8 and docs/DATA_SCHEMA.md.
"""

def get_nations_unique_part3():
    events = []

    # --------------------------------------------------------------------------
    # 6. 독일 (DEU) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_deu_2002_08_elbe_flood",
        "title": "엘베강 100년 만의 대홍수와 총선 정국 역전",
        "description": "2002년 8월, 동유럽과 독일 동부를 강타한 엘베강 유역의 100년 만의 기록적인 폭우로 드레스덴 역사 도심이 침수되고 수십억 유로의 피해가 발생했습니다. 게르하르트 슈뢰더 총리가 장화를 신고 수해 현장을 진두지휘하며 총선 지지율을 극적으로 역전시켰습니다.",
        "category": "사회",
        "trigger": {"year": 2002, "month": 8, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_flood_solidarity_fund",
                "label": "국가 연대 세금 감면 연기 및 100억 유로 재건 긴급 기금 조성",
                "expected_impact": "수해 지역을 신속히 복구하고 정권 지지도를 끌어올리나 감세 공약이 후퇴합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1200000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "deu_flood_ecological_defense",
                "label": "하천 제방 복원 대신 천연 범람원 복원 및 생태 치수 대전환",
                "expected_impact": "녹색당과의 연정을 공고히 하고 미래 기후 재난 방어력을 높입니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "deu_flood_eu_solidarity_request",
                "label": "유엔 및 EU 연대기금 긴급 지원 신청으로 재정 부담 분산",
                "expected_impact": "국가 부채 증가를 억제하며 유럽 차원의 공조를 이끌어냅니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 400000000.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/deu_2002_08_elbe_flood.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_deu_2002_09_antiwar_election",
        "title": "이라크 전쟁 절대 반대 천명과 슈뢰더 총선 승리",
        "description": "2002년 9월 총선 직전, 슈뢰더 총리는 미국의 이라크 무력 개입에 독일은 어떠한 경우에도 참여하지 않겠다는 '독일의 길(Deutscher Weg)'을 선언했습니다. 보수 야당의 비판에도 불구하고 반전 평화주의 여론을 완벽히 흡수하여 연정에 성공했으나 전후 최대의 대미 외교 위기를 맞았습니다.",
        "category": "외교",
        "trigger": {"year": 2002, "month": 9, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_firm_antiwar_paris_axis",
                "label": "프랑스 시라크 대통령과 파리-베를린 반전 축 결성 및 유엔 거부권 지지",
                "expected_impact": "유럽 주도의 다자주의 외교를 선도하나 워싱턴과의 안보 관계가 동결됩니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 30}
            },
            {
                "choice_id": "deu_quiet_logistics_aid",
                "label": "지상군 불파견을 유지하되 독일 내 미군 기지 영공 통과 및 군수 기지 허용",
                "expected_impact": "원칙을 지키면서도 파국적 동맹 파탄을 막는 실리적 타협을 이룹니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -200000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "deu_humanitarian_afghan_focus",
                "label": "이라크 대신 아프가니스탄(ISAF) 북부 평화재건 임무 병력 증파",
                "expected_impact": "동맹국에 대한 성의를 보여주며 나토 내 지분을 사수합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 20, "military_readiness_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/deu_2002_09_antiwar_election.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_deu_2003_03_agenda_2010",
        "title": "'유럽의 환자' 독일의 아젠다 2010 노동·복지 구조개혁 선언",
        "description": "2003년 3월 14일, 연방의회에서 슈뢰더 총리는 '복지국가의 현대화 없이는 경제가 파멸한다'며 '아젠다 2010'을 전격 발표했습니다. 실업급여 수급 기간 단축, 해고 규제 완화, 연금 개혁을 담아 사민당 전통 지지층인 노조의 거센 반발을 샀습니다.",
        "category": "경제",
        "trigger": {"year": 2003, "month": 3, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_agenda_full_speed",
                "label": "노동 유연화 및 실업부조 축소 개혁 원안 추진으로 경제 체질 쇄신",
                "expected_impact": "장기 제조업 수출 경쟁력을 복원하나 좌파 정당 분당과 당내 이탈을 부릅니다.",
                "state_modifiers": {"stability_delta": -3, "money_delta": 1500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "deu_agenda_labor_dialogue_cushion",
                "label": "직업 재교육 훈련 예산 2배 증액 및 조기 은퇴자 연금 보전 타협",
                "expected_impact": "노조와의 정면충돌을 피하나 재정 지출 절감 효과가 반감됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -600000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "deu_agenda_hightech_mittelsand",
                "label": "독일 강소기업(히든 챔피언) R&D 세제 지원 및 인더스트리 인프라 확충",
                "expected_impact": "중소 정밀제조업의 글로벌 지배력을 공고히 다집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1000000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/deu_2003_03_agenda_2010.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_deu_2005_01_hartz_iv",
        "title": "하르츠 IV 개혁 시행과 동서독 '월요 데모' 총파업",
        "description": "2005년 1월 1일, 장기 실업수당과 사회부조를 통합해 최저생계 수준으로 강등시키는 하르츠 IV 법안이 발효되었습니다. 옛 동독 지역을 중심으로 매주 월요일 수만 명이 거리로 쏟아져 나와 '빈곤으로의 추락'에 항의하는 대규모 시위가 벌어졌습니다.",
        "category": "사회",
        "trigger": {"year": 2005, "month": 1, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_hartz_enforce_actively",
                "label": "원칙적 법 집행 및 적극적 구직활동 의무화로 복지 의존도 척결",
                "expected_impact": "실업률을 급격히 떨어뜨리며 고용 기적을 낳으나 노동시장 양극화를 심화시킵니다.",
                "state_modifiers": {"stability_delta": -4, "money_delta": 2000000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "deu_hartz_low_wage_supplements",
                "label": "저임금 취약계층 주거비 보조 및 미니잡(Mini-job) 세제 혜택 신설",
                "expected_impact": "사회적 안전판을 보강하여 민생 불안을 완화합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "deu_hartz_snap_election_gamble",
                "label": "노르트라인베스트팔렌 주선거 패배 후 연방의회 조기 해산 승부수",
                "expected_impact": "국민 신임을 다시 묻는 정면 돌파를 감행합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/deu_2005_01_hartz_iv.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_deu_2005_09_nord_stream_deal",
        "title": "노르트스트림 발트해 해저 가스관 서명과 대연정 출범",
        "description": "2005년 9월 총선 며칠 전, 슈뢰더 총리는 러시아 푸틴 대통령과 함께 우크라이나·폴란드를 우회해 독일로 직결되는 노르트스트림 해저 파이프라인 건설 협정에 서명했습니다. 총선 결과 메르켈의 기민당과 사민당의 역사적 좌우 대연정이 성립되었습니다.",
        "category": "경제",
        "trigger": {"year": 2005, "month": 9, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_nord_stream_lock_in",
                "label": "노르트스트림 프로젝트 전액 보증 승인 및 값싼 러시아 에너지 확보",
                "expected_impact": "독일 화학·중공업에 저렴한 천연가스를 안정 공급하나 폴란드와 발트국의 불신을 삽니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 2500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "deu_grand_coalition_compromise",
                "label": "기민·사민 대연정 합의: 부가세 3%p 인상 및 재정 건전화 우선",
                "expected_impact": "정치적 안정을 꾀하고 국가 채무를 대폭 줄여나갑니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 1500000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "deu_eu_energy_grid_integration",
                "label": "EU 역내 전력망 연계 및 동유럽 역방향 가스 공급 보장 조약",
                "expected_impact": "동유럽 이웃국들의 안보 우려를 달래는 유럽적 해법을 제시합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/deu_2005_09_nord_stream_deal.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_deu_2008_10_hypo_real_estate",
        "title": "히포 리얼에스테이트 500억 유로 구제와 민간 예금 전액 보장",
        "description": "2008년 10월, 독일 2위 상업용 부동산 대출 은행 히포 리얼에스테이트(HRE)가 아일랜드 자회사의 파생상품 부실로 부도 위기에 처했습니다. 메르켈 총리와 슈타인브뤽 재무장관은 일요일 저녁 긴급 성명을 통해 '독일의 개인 예금은 전액 안전하다'고 선언하며 뱅크런을 막았습니다.",
        "category": "경제",
        "trigger": {"year": 2008, "month": 10, "target_country": "DEU"},
        "choices": [
            {
                "choice_id": "deu_bank_bailout_blanket_guarantee",
                "label": "500억 유로 정부 보증 투입 및 금융시장안정기금(SoFFin) 설치",
                "expected_impact": "독일 금융 시스템의 붕괴를 막고 국민 패닉을 종식하나 막대한 잠재 채무를 떠안습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -4000000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "deu_short_work_kurzarbeit_expansion",
                "label": "조업단축 지원금(쿠르츠아르바이트) 대폭 확대로 해고 없는 위기 극복",
                "expected_impact": "숙련 기술 인력을 공장에 보존하여 위기 후 폭발적 수출 반등의 기틀을 마련합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": -2000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "deu_strict_debt_brake_constitutional",
                "label": "헌법에 '국가 채무 제동 장치(Schuldenbremse)' 명문화 결의",
                "expected_impact": "향후 재정적자를 원천 차단하는 철의 규율을 세웁니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 1000000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/deu_2008_10_hypo_real_estate.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })

    # --------------------------------------------------------------------------
    # 7. 영국 (GBR) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_gbr_2001_02_foot_and_mouth",
        "title": "영국 전역 구제역 대유행과 농촌 전면 봉쇄",
        "description": "2001년 2월, 영국 브렌트우드의 도축장에서 구제역이 확인된 이래 영국 전역으로 무섭게 번졌습니다. 600만 마리가 넘는 소와 양이 살처분되어 불태워졌고 시골 전역에 관광과 통행이 금지되어 총선이 연기되는 국가적 재난을 겪었습니다.",
        "category": "사회",
        "trigger": {"year": 2001, "month": 2, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_drastic_culling_firebreak",
                "label": "반경 3km 내 가축 전면 살처분 차단봉쇄 및 축산 농가 전액 보상",
                "expected_impact": "전염병을 최단기간에 종식시키나 참혹한 광경으로 국민 여론의 비탄을 삽니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -1500000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "gbr_vaccination_alternative",
                "label": "살처분 대신 긴급 링 백신 접종 도입 및 육류 수출 일시 포기",
                "expected_impact": "동물 생명을 보호하나 육류 청정국 지위 회복이 늦어집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "gbr_rural_tourism_bailout",
                "label": "시골 호텔·관광업 종사자 특별 구제 금융 및 농촌 부흥책",
                "expected_impact": "농촌 경제의 연쇄 파산을 방어합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -600000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/gbr_2001_02_foot_and_mouth.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_gbr_2003_02_stop_the_war_march",
        "title": "런던 100만 반전 대행진과 블레어의 참전 딜레마",
        "description": "2003년 2월 15일, 런던 하이드파크에 영국 역사상 최대 규모인 100만 명 이상의 시민들이 집결해 부시 행정부의 이라크 침공 반대와 영국의 불참을 외쳤습니다. 노동당 내부의 대규모 반란과 국민적 반전 여론 속에 토니 블레어 총리는 정치적 명운을 건 기로에 섰습니다.",
        "category": "정치",
        "trigger": {"year": 2003, "month": 2, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_special_relationship_priority",
                "label": "미영 '특수관계' 수호 및 의회 표결 설득으로 이라크 공동 참전 강행",
                "expected_impact": "워싱턴과의 최우선 동맹을 지켜내나 '부시의 푸들'이라는 영구적 정치적 낙인을 입습니다.",
                "state_modifiers": {"stability_delta": -5, "money_delta": -1200000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "gbr_un_second_resolution_condition",
                "label": "유엔 안보리 2차 결의안 없는 군사행동 불참 최후통첩",
                "expected_impact": "국민 여론을 존중하나 미국과의 동맹 관계가 전례 없는 위기에 봉착합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 500000000.0, "political_power_delta": -15}
            },
            {
                "choice_id": "gbr_middle_east_road_map_concession",
                "label": "이라크 참전의 대가로 미국의 이스라엘-팔레스타인 평화 로드맵 착수 관철",
                "expected_impact": "중동 평화 중재 지분을 획득하여 참전의 외교적 명분을 확보합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/gbr_2003_02_stop_the_war_march.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_gbr_2003_07_dr_kelly_affair",
        "title": "데이비드 켈리 박사 자살과 '이라크 첩보 조작(45분 위협)' 스캔들",
        "description": "2003년 7월 17일, 영국 정부의 이라크 WMD 보고서가 '이라크가 45분 내 WMD를 발사할 수 있다'며 과장 조작되었다는 BBC 보도의 정보원으로 지목되어 의회 청문회에서 추궁당한 생화학 무기 전문가 데이비드 켈리 박사가 옥스퍼드셔 숲에서 숨진 채 발견되었습니다. 허턴 진상조사위원회가 출범했습니다.",
        "category": "첩보",
        "trigger": {"year": 2003, "month": 7, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_full_independent_inquiry_hutton",
                "label": "허턴 사법조사위 전권 부여 및 내각 회의록 전면 공개",
                "expected_impact": "투명성을 증명하려 하나 총리실의 신인도와 도덕성에 치명적 상처를 입습니다.",
                "state_modifiers": {"stability_delta": -3, "money_delta": -200000000.0, "political_power_delta": -20}
            },
            {
                "choice_id": "gbr_blame_bbc_sensationalism",
                "label": "BBC 보도의 결함과 취재 윤리 집중 공격으로 미디어 전선 형성",
                "expected_impact": "BBC 회장과 사장의 사임을 이끌어내며 단기 위기를 넘깁니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 15}
            },
            {
                "choice_id": "gbr_mi6_intelligence_reorganization",
                "label": "합동정보위원회(JIC) 개혁 및 정치권의 첩보 왜곡 원천 차단 입법",
                "expected_impact": "국가 정보 시스템의 신뢰성을 재구축합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/gbr_2003_07_dr_kelly_affair.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_gbr_2006_08_liquid_bomb_plot",
        "title": "대서양 횡단 여객기 액체폭탄 테러 음모 적발과 공항 대혼란",
        "description": "2006년 8월 10일, MI5와 영국 경찰이 음료수병에 과산화수소 기반 액체폭발물을 숨겨 미국행 여객기 10대를 공중 폭파하려던 알카에다 연계 조직원 24명을 전격 체포했습니다. 기내 액체류 반입 전면 금지 조치가 전 세계 공항으로 확산되며 항공 보안 패러다임이 뒤바뀌었습니다.",
        "category": "첩보",
        "trigger": {"year": 2006, "month": 8, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_aviation_security_revolution",
                "label": "기내 100ml 액체류 제한 및 전신 투시 스캐너 공항 전면 도입",
                "expected_impact": "항공 테러를 완벽히 차단하나 승객 탑승 지연과 보안 비용이 폭증합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "gbr_prevent_counter_extremism_funding",
                "label": "지역사회 이슬람 청년 극단화 방지 '프리벤트(Prevent)' 프로그램 예산 3배 증액",
                "expected_impact": "자생적 테러 모의를 뿌리 뽑으나 무슬림 공동체 감시 논란을 부릅니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "gbr_intelligence_sharing_five_eyes",
                "label": "파이브 아이즈(Five Eyes) 5개국 통신 감청 실시간 공유 고도화",
                "expected_impact": "글로벌 첩보 동맹의 중심축으로서의 입지를 다집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -300000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/gbr_2006_08_liquid_bomb_plot.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "radar_ping"
    })
    events.append({
        "id": "event_gbr_2007_06_brown_succession",
        "title": "토니 블레어 총리 10년 만의 퇴진과 고든 브라운의 다우닝가 입성",
        "description": "2007년 6월 27일, 이라크 전쟁의 상처와 당내 권력 이양 압박 속에 10년간 집권했던 토니 블레어가 사임하고, 재무장관으로서 영국 최장기 호황을 이끌었던 고든 브라운이 총리직을 승계했습니다. '원칙주의자 브라운'의 새 시대가 열렸으나 곧 거대한 경제 폭풍이 다가오고 있었습니다.",
        "category": "정치",
        "trigger": {"year": 2007, "month": 6, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_brown_snap_election_gamble",
                "label": "취임 직후 높은 지지율 바탕 조기 총선 실시로 독자적 신임 획득",
                "expected_impact": "승리 시 5년의 안정적 임기를 확보하나 야당의 보수당 바람에 패배할 위험이 있습니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -300000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "gbr_brown_focus_on_governance",
                "label": "총선 연기 및 헌정 개혁과 보건의료(NHS) 공공서비스 쇄신 집중",
                "expected_impact": "차분한 국정 운영을 꾀하나 '우유부단한 지도자'라는 비판을 받습니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -600000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "gbr_brown_city_of_london_champion",
                "label": "런던 금융가(City of London) 규제 완화 및 글로벌 금융허브 강화",
                "expected_impact": "단기 금융 서비스업 호황을 구가하나 금융위기 취약성을 키웁니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 1500000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/gbr_2007_06_brown_succession.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_gbr_2007_09_northern_rock_run",
        "title": "노던록 뱅크런 사태와 140년 만의 영국 금융 공황",
        "description": "2007년 9월 14일, 영국 5위 주택담보대출 전문 은행 노던록이 글로벌 도매금융 경색으로 잉글랜드은행에 긴급 구제 대출을 신청하자, 예금자들이 지점 앞에 줄을 서서 며칠 만에 수십억 파운드를 인출하는 뱅크런이 터졌습니다. 1866년 오버랜드 거니 사태 이후 140년 만의 뱅크런이었습니다.",
        "category": "경제",
        "trigger": {"year": 2007, "month": 9, "target_country": "GBR"},
        "choices": [
            {
                "choice_id": "gbr_northern_rock_nationalization",
                "label": "노던록 은행 전격 국유화 및 예금 전액 정부 보증",
                "expected_impact": "패닉을 조기 차단하나 은행 부실 자산을 국가 세금으로 떠안게 됩니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -2500000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "gbr_market_private_buyer_sale",
                "label": "버진 그룹 등 민간 금융 컨소시엄에 매각 타결 유도",
                "expected_impact": "국유화 부담을 피하려 하나 협상이 표류하며 신용 불안이 지속됩니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -500000000.0, "political_power_delta": -10}
            },
            {
                "choice_id": "gbr_boe_liquidity_window_open",
                "label": "잉글랜드은행 할인창구 전면 개방 및 시중은행 유동성 무제한 공급",
                "expected_impact": "단기 자금 시장을 진정시킵니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1500000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/gbr_2007_09_northern_rock_run.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })

    # --------------------------------------------------------------------------
    # 8. 프랑스 (FRA) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_fra_2002_04_le_pen_runoff",
        "title": "2002 프랑스 대선 1차 투표 극우 장마리 르펜 결선 진출 충격",
        "description": "2002년 4월 21일, 프랑스 대통령 선거 1차 투표에서 극우 국민전선(FN)의 장마리 르펜 후보가 리오넬 조스팽 사회당 총리를 제치고 자크 시라크 대통령과 함께 결선에 진출했습니다. '프랑스 공화주의 가치의 위기'라며 좌우를 망라한 수백만 시민이 반극우 연대 시위를 벌였습니다.",
        "category": "정치",
        "trigger": {"year": 2002, "month": 4, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_republican_front_mobilize",
                "label": "좌파 정당들과의 '공화국 전선' 구축 및 압도적 결선 승리 견인",
                "expected_impact": "시라크가 82% 득표로 극우를 꺾으나 정권 지지층의 성격이 복잡해집니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 0.0, "political_power_delta": 30}
            },
            {
                "choice_id": "fra_law_and_order_immigration_reform",
                "label": "불법 이민 단속 및 치안 강경책 일부 수용으로 우파 표심 흡수",
                "expected_impact": "보수 유권자들을 만족시키나 좌파 진영의 반발을 삽니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -400000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "fra_social_fracture_remedy_fund",
                "label": "'사회적 분열(Fracture sociale)' 치유를 위한 청년 일자리 특별 예산",
                "expected_impact": "극우화의 근본 원인인 실업과 소외를 치유합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1000000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/fra_2002_04_le_pen_runoff.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_fra_2003_02_un_veto_speech",
        "title": "도미니크 드 빌팽 UN 안보리 연설과 미국의 거부권 위협",
        "description": "2003년 2월 14일, 도미니크 드 빌팽 프랑스 외무장관은 유엔 안전보장이사회에서 이라크 침공을 승인하는 결의안에 프랑스가 거부권을 행사할 것임을 시사하는 명연설을 펼쳤습니다. 전 세계 외교관들의 이례적인 기립박수를 받았으나 미국 내에서 '프렌치 프라이 불매 운동' 등 격렬한 반프랑스 정서가 폭발했습니다.",
        "category": "외교",
        "trigger": {"year": 2003, "month": 2, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_stand_firm_gaullist_sovereignty",
                "label": "드골주의 자주 외교 원칙 고수 및 부시 행정부의 일방주의 결사 저지",
                "expected_impact": "프랑스의 국제적 도덕적 위상을 최고조로 높이나 대미 무역 및 안보 제재를 감수합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": -500000000.0, "political_power_delta": 40}
            },
            {
                "choice_id": "fra_middle_ground_inspection_timeline",
                "label": "무기 사찰 기한 3개월 연장 및 평화적 해제를 위한 수정 결의안 중재",
                "expected_impact": "파국을 피하는 외교적 타협을 모색합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 0.0, "political_power_delta": 20}
            },
            {
                "choice_id": "fra_strengthen_francophonie_ties",
                "label": "프랑코포니(아프리카·중동) 동맹 결속 및 다극 체제 연대 확장",
                "expected_impact": "글로벌 남방 국가들과의 전략적 파트너십을 다집니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -300000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/fra_2003_02_un_veto_speech.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_fra_2003_08_heatwave",
        "title": "2003 유럽 살인 폭염과 프랑스 노인 1만 5천 명 사망 참사",
        "description": "2003년 8월, 낮 기온이 40도를 웃도는 기록적인 폭염이 2주간 프랑스 전역을 덮쳤습니다. 바캉스 시즌과 겹쳐 병원 인력이 부족하고 에어컨 보급이 낮았던 상황에서 15,000명의 노약자가 목숨을 잃었습니다. 국가 보건·복지 행정의 무능에 대한 국민적 공분이 폭발했습니다.",
        "category": "사회",
        "trigger": {"year": 2003, "month": 8, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_national_heatwave_plan",
                "label": "'카니퀼(폭염) 국가 비상 행동 계획' 수립 및 요양원 에어컨 설치 의무화",
                "expected_impact": "방재 체계를 현대화하여 미래 폭염 사망률을 원천 차단합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -800000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "fra_solidarity_day_working_holiday",
                "label": "연대의 날(공휴일 무급 근로) 제정으로 노인 복지 재원 20억 유로 확충",
                "expected_impact": "복지 재정을 안정적으로 마련하나 노동계의 휴일 박탈 반발에 직면합니다.",
                "state_modifiers": {"stability_delta": -1, "money_delta": 1500000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "fra_hospital_emergency_staff_surge",
                "label": "국립 공공병원 응급실 전담 간호·의료 인력 5,000명 긴급 증원",
                "expected_impact": "공공 의료 시스템의 붕괴를 막고 의료 신뢰를 회복합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1200000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/fra_2003_08_heatwave.webp",
        "image_fallback_key": "fallback_disaster",
        "sfx_cue": "radio_chirp"
    })
    events.append({
        "id": "event_fra_2004_11_bouake_crisis",
        "title": "코트디부아르 부아케 프랑스군 기지 공습과 '리코른 작전' 격돌",
        "description": "2004년 11월 6일, 코트디부아르 정부군 Su-25 전투기가 프랑스 평화유지군(리코른 부대) 부아케 기지를 폭격해 프랑스군 9명이 사망했습니다. 프랑스는 즉각 보복 작전을 감행해 코트디부아르 공군기를 전량 파괴했으나, 아비장에서 프랑스 교민을 겨냥한 폭동이 일어나 대탈출이 전개되었습니다.",
        "category": "군사",
        "trigger": {"year": 2004, "month": 11, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_evacuate_and_maintain_sovereignty",
                "label": "프랑스 교민 8,000명 긴급 공수 철수 및 항구 거점 방어선 사수",
                "expected_impact": "자국민을 안전하게 탈출시키며 아프리카 내 군사 거점을 지킵니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 15, "military_readiness_delta": 10}
            },
            {
                "choice_id": "fra_depose_gbagbo_regime",
                "label": "그바그보 정권에 대한 무력 제재 및 유엔 안보리 결의로 정권 교체 압박",
                "expected_impact": "아프리카에서 프랑스의 결단력을 과시하나 신식민주의 비판을 받습니다.",
                "state_modifiers": {"stability_delta": 0, "money_delta": -1000000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "fra_african_union_mediation_handover",
                "label": "아프리카연합(AU)에 평화유지 임무 조기 이양 및 군사 개입 점진 철수",
                "expected_impact": "아프리카 늪에서의 출구전략을 모색합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 200000000.0, "political_power_delta": 5}
            }
        ],
        "image_asset_path": "assets/events/fra_2004_11_bouake_crisis.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_fra_2005_05_eu_constitution_no",
        "title": "유럽 헌법 조약 국민투표 부결('Non')과 유럽 통합의 좌절",
        "description": "2005년 5월 29일, 프랑스 국민투표에서 유럽연합(EU) 헌법 조약 비준안이 54.7%의 반대로 부결되었습니다. '폴란드 배관공'으로 상징되는 신자유주의적 동유럽 확대에 대한 두려움과 주권 상실 우려가 좌우 양극단의 반대표를 결집하며 유럽 통합 기관차가 급정거했습니다.",
        "category": "정치",
        "trigger": {"year": 2005, "month": 5, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_cabinet_reshuffle_villepin",
                "label": "라파랭 총리 문책 사임 및 드 빌팽 총리 임명으로 국정 수습",
                "expected_impact": "정국을 신속히 재정비하나 국민적 분열을 근본 치유하기엔 역부족입니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -200000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "fra_simplified_lisbon_treaty_reboot",
                "label": "초국가적 상징(국가·국기)을 뺀 실무적 '리스본 미니 조약' 로드맵 제안",
                "expected_impact": "유럽 통합의 불씨를 되살려 독일과 함께 EU의 주도권을 되찾습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 0.0, "political_power_delta": 25}
            },
            {
                "choice_id": "fra_economic_patriotism_drive",
                "label": "국가 전략 산업 인수합병 차단('경제 애국주의') 법제화",
                "expected_impact": "자국 기간기업들을 보호하나 단일시장 원칙 위반 논란을 빚습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 500000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/fra_2005_05_eu_constitution_no.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_fra_2005_10_banlieue_riots",
        "title": "파리 교외 '방리유(Banlieue)' 대규모 소요와 국가비상사태",
        "description": "2005년 10월 27일, 파리 교외 클리시수부아에서 경찰을 피해 변전소에 숨었던 10대 소년 2명이 감전사한 사건을 계기로 프랑스 전역의 이민자 밀집 교외 지역에서 3주간 차량 1만 대가 불타고 공공건물이 방화되는 사상 최악의 소요가 터졌습니다. 1955년 알제리 전쟁 이후 50년 만에 본토에 국가비상사태가 선포되었습니다.",
        "category": "사회",
        "trigger": {"year": 2005, "month": 10, "target_country": "FRA"},
        "choices": [
            {
                "choice_id": "fra_banlieue_marshall_plan",
                "label": "교외 도시 재생 및 청년 고용 차별 철폐 '방리유 마셜 플랜' 50억 유로 투입",
                "expected_impact": "사회 통합의 근본 해결책을 마련하나 막대한 재정이 수반됩니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -2500000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "fra_banlieue_zero_tolerance_policing",
                "label": "사르코지 내무장관의 '고압청소기(Kärcher)' 무관용 치안 법집행 관철",
                "expected_impact": "폭동을 조기에 완전 진압하나 이민자 사회의 영구적 분노와 분열을 낳습니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -600000000.0, "political_power_delta": 15, "military_readiness_delta": 5}
            },
            {
                "choice_id": "fra_secular_republican_education_code",
                "label": "공립학교 라이시테(정교분리) 엄격 교육 및 공화국 시민 의무 강화",
                "expected_impact": "프랑스 공화주의 정체성을 수호합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/fra_2005_10_banlieue_riots.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })

    return events
