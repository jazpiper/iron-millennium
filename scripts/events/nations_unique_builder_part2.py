"""
Nation-Unique Event Builder Part 2: Russia (RUS) & Japan (JPN) - 12 Events
Strictly adheres to docs/CONTENT_PLAN.md §2.4, §2.5 and docs/DATA_SCHEMA.md.
"""

def get_nations_unique_part2():
    events = []

    # --------------------------------------------------------------------------
    # 4. 러시아 (RUS) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_rus_2000_02_grozny_falls",
        "title": "그로즈니 함락과 제2차 체첸 전쟁의 전환점",
        "description": "2000년 2월 6일, 러시아 연방군이 치열한 포격전 끝에 체첸 반군의 본거지 그로즈니를 완전 장악하고 러시아 국기를 게양했습니다. 블라디미르 푸틴 대통령 권한대행의 단호한 전쟁 지도력이 국민적 지지를 얻으며 대선 승리의 굳건한 발판을 놓았습니다.",
        "category": "군사",
        "trigger": {"year": 2000, "month": 2, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_install_kadyrov_regime",
                "label": "체첸의 체첸화(카디로프 일가 지원) 및 친모스크바 자치정권 수립",
                "expected_impact": "정규군 희생을 줄이며 치안을 안정화하나 현지 사병화 위험을 떠안습니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -800000000.0, "political_power_delta": 25, "military_readiness_delta": 10}
            },
            {
                "choice_id": "rus_federal_direct_rule",
                "label": "연방 직접 군정 통치 및 반군 잔당 전면 소탕",
                "expected_impact": "연방 통제권을 확고히 세우나 장기 게릴라전에 군비가 소모됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -1500000000.0, "political_power_delta": 20, "military_readiness_delta": 15}
            },
            {
                "choice_id": "rus_caucasus_reconstruction_fund",
                "label": "북캅카스 경제 재건 펀드 가동 및 유전 인프라 국유화",
                "expected_impact": "에너지 자원을 확보하여 전비 부담을 상쇄합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 500000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/rus_2000_02_grozny_falls.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_rus_2000_06_ntv_media_seizure",
        "title": "구신스키 체포와 NTV 방송사 국영화 통제",
        "description": "2000년 6월, 올리가르히 블라디미르 구신스키 미디어-모스트 회장이 사기 혐의로 전격 체포되고, 체첸 전쟁 비판 보도를 주도하던 민영방송 NTV의 경영권이 국영 가스프롬으로 넘어갔습니다. 크렘린궁의 언론 및 올리가르히 통제 서막이 열렸습니다.",
        "category": "정치",
        "trigger": {"year": 2000, "month": 6, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_consolidate_state_media",
                "label": "국가 미디어 지주회사 설립 및 공공 TV 방송망 연방 통제 일원화",
                "expected_impact": "국정 지지도를 굳건히 다지나 서방의 언론 탄압 비판을 받습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -400000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "rus_pact_with_loyal_oligarchs",
                "label": "정치 불개입을 조건으로 순응하는 올리가르히들의 기득권 인정",
                "expected_impact": "경제 혼란을 방지하나 재벌과의 타협이라는 한계를 남깁니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 600000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "rus_independent_press_window",
                "label": "일부 인쇄 매체 및 인터넷 독립 언론의 비판 활동 허용",
                "expected_impact": "대외적 명분을 일부 유지하며 사회적 불만을 배출합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 0.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/rus_2000_06_ntv_media_seizure.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_rus_2003_10_yukos_arrest",
        "title": "미하일 호도르콥스키 체포와 유코스 석유 재벌 해체",
        "description": "2003년 10월 25일, 시베리아 노보시비르스크 공항에서 러시아 최대 부호이자 유코스 회장인 호도르콥스키가 조세 포탈 혐의로 특수부대에 체포되었습니다. 야당 정치자금 지원과 미국 석유 메이저에의 매각 시도에 대한 크렘린의 철퇴였습니다.",
        "category": "경제",
        "trigger": {"year": 2003, "month": 10, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_rosneft_energy_nationalization",
                "label": "유코스 핵심 자산 로스네프트 흡수 합병 및 에너지 국가 통제 완성",
                "expected_impact": "국가 에너지 패권을 쥐고 국고 수입을 극대화하나 외국인 투자 기피를 낳습니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 4000000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "rus_compromise_tax_settlement",
                "label": "체납 세금 전액 징수 후 경영권 유지 허용하는 조건부 타협",
                "expected_impact": "외국인 투자 신뢰를 지키나 올리가르히 굴복의 상징성이 퇴색합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": 2000000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "rus_stabilization_fund_transfer",
                "label": "에너지 초과 수익 전액 국가안정화기금(국부펀드)으로 적립",
                "expected_impact": "외환위기 방파제를 쌓고 미래 세대를 위한 재정 안전판을 구축합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": 1500000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/rus_2003_10_yukos_arrest.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_rus_2006_11_litvinenko_poisoning",
        "title": "런던 전직 FSB 요원 리트비넨코 방사능 폴로늄 독살 사건",
        "description": "2006년 11월, 영국으로 망명해 크렘린을 비판하던 전직 FSB 요원 알렉산드르 리트비넨코가 런던 한 호텔에서 차를 마신 뒤 방사성 물질 폴로늄-210 중독으로 사망했습니다. 대영·대서방 외교 관계가 급랭하고 첩보전 갈등이 표면화되었습니다.",
        "category": "첩보",
        "trigger": {"year": 2006, "month": 11, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_deny_extradition_sovereignty",
                "label": "헌법상 자국민 해외 인도 불가 원칙 고수 및 혐의 전면 부인",
                "expected_impact": "국가 주권과 정보기관을 보호하나 영국과의 외교관 맞추방 사태를 맞습니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "rus_fsb_foreign_operation_tighten",
                "label": "해외 정보작전 내부 통제 규찰 및 비공식 물밑 외교 수습",
                "expected_impact": "서방과의 파국을 피하며 첩보망 노출을 차단합니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -100000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "rus_asymmetric_cyber_response",
                "label": "대서방 비대칭 사이버 정보 수집망 확충 및 방첩망 강화",
                "expected_impact": "서방의 정보전에 맞설 디지털 방어선을 굳건히 구축합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -600000000.0, "political_power_delta": 15, "military_readiness_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/rus_2006_11_litvinenko_poisoning.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_rus_2007_02_munich_speech",
        "title": "푸틴의 뮌헨 안보회의 연설과 '단극질서 거부' 선언",
        "description": "2007년 2월 10일, 블라디미르 푸틴 대통령은 뮌헨 안보회의 연설에서 미국의 단극 패권, NATO의 동진, 동유럽 미사일방어(MD) 배치를 직설적으로 맹비난하며 국제법 준수와 다극 체제로의 복귀를 선언했습니다. 신냉전의 시작을 알리는 역사적 연설이었습니다.",
        "category": "외교",
        "trigger": {"year": 2007, "month": 2, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_suspend_cfe_treaty",
                "label": "유럽재래식무기감축조약(CFE) 이행 유예 선언 및 서부국경 재무장",
                "expected_impact": "NATO의 팽창에 강력한 군사적 제동을 걸며 대러 억지력을 재확립합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1500000000.0, "political_power_delta": 30, "military_readiness_delta": 20}
            },
            {
                "choice_id": "rus_pipeline_diplomacy_europe",
                "label": "노르트스트림 가스관 추진으로 독일·서유럽과의 경제적 결속 가속",
                "expected_impact": "유럽을 에너지 상호의존으로 묶어 NATO 내부의 균열을 유도합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 2000000000.0, "political_power_delta": 20}
            },
            {
                "choice_id": "rus_strategic_partnership_china",
                "label": "중국과의 군사 합동훈련 확대 및 포괄적 전략 파트너십 결속",
                "expected_impact": "동방의 든든한 후방을 확보하여 양면 전선 압박을 해소합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/rus_2007_02_munich_speech.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_rus_2008_05_tandem_succession",
        "title": "메드베데프 대통령 취임과 푸틴 총리의 '탠덤(Tandem)' 권력 승계",
        "description": "2008년 5월 7일, 드미트리 메드베데프가 러시아 3대 대통령으로 취임하고, 헌법상 3연임 제한을 마친 푸틴이 총리로 임명되며 역사상 유례없는 탠덤(쌍두마차) 권력 구조가 출범했습니다. 자유주의적 근대화 공약과 안보·에너지 실권 장악의 절묘한 균형이 시작되었습니다.",
        "category": "정치",
        "trigger": {"year": 2008, "month": 5, "target_country": "RUS"},
        "choices": [
            {
                "choice_id": "rus_tandem_modernization_drive",
                "label": "스콜코보 첨단 하이테크 단지 조성 및 법치주의·경제 다변화 드라이브",
                "expected_impact": "원자재 의존을 탈피하는 기술 혁신을 꾀하며 지식인층을 포용합니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -1800000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "rus_tandem_security_continuity",
                "label": "국방·외교·정보기관에 대한 총리실의 확고한 통수권 유지",
                "expected_impact": "정권의 연속성과 강대국 정책을 흔들림 없이 수호합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -500000000.0, "political_power_delta": 25, "military_readiness_delta": 10}
            },
            {
                "choice_id": "rus_tandem_welfare_spending",
                "label": "국가 연금 30% 전격 인상 및 공공부문 임금 인상으로 민심 결집",
                "expected_impact": "대중적 지지를 굳건히 다지나 재정 지출 부담이 증가합니다.",
                "state_modifiers": {"stability_delta": 5, "money_delta": -2500000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/rus_2008_05_tandem_succession.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })

    # --------------------------------------------------------------------------
    # 5. 일본 (JPN) - 6 Events
    # --------------------------------------------------------------------------
    events.append({
        "id": "event_jpn_2000_04_obuchi_stroke",
        "title": "오부치 게이조 총리 뇌경색 쓰러짐과 '밀실 5인방' 모리 내각 출범",
        "description": "2000년 4월 2일, 오부치 게이조 총리가 과로로 인한 뇌경색으로 갑작스럽게 혼수상태에 빠졌습니다. 자민당 중진 5인방이 밀실 협의를 통해 모리 요시로를 후임 총리로 추대했으나, 파벌 야합 논란과 연이은 실언으로 내각 지지율이 바닥으로 곤두박질쳤습니다.",
        "category": "정치",
        "trigger": {"year": 2000, "month": 4, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_early_general_election",
                "label": "국회 조기 해산 및 총선거를 통한 국민적 정당성 신속 확보",
                "expected_impact": "정치적 정통성을 세우나 의석수 감소의 정치적 타격을 감수해야 합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -300000000.0, "political_power_delta": 15}
            },
            {
                "choice_id": "jpn_fiscal_stimulus_spending",
                "label": "공공사업 중심의 초대형 보정예산 편성으로 지방 경기 부양",
                "expected_impact": "자민당 전통 표밭을 결집하나 국가 재정적자가 악화됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -2000000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "jpn_it_basic_law_push",
                "label": "IT 기본법 제정 및 초고속 광통신망 전국 조기 보급 착수",
                "expected_impact": "미래 산업의 기틀을 마련하며 위기를 혁신의 기회로 바꿉니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1000000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/jpn_2000_04_obuchi_stroke.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_jpn_2001_04_koizumi_rise",
        "title": "고이즈미 준이치로 돌풍과 '성역 없는 구조개혁' 선언",
        "description": "2001년 4월, '자민당을 부수겠다'는 파격적 구호를 내건 고이즈미 준이치로가 당내 파벌의 벽을 깨고 제87대 총리로 선출되었습니다. 사상 초유의 80%대 지지율을 기록하며 부실채권 정리, 우정 민영화, 재정 긴축을 골자로 하는 '성역 없는 구조개혁'에 돌입했습니다.",
        "category": "정치",
        "trigger": {"year": 2001, "month": 4, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_bad_debt_disposal",
                "label": "대형 은행 부실채권 전면 외과수술 정리 및 공적자금 투입",
                "expected_impact": "금융 시스템을 건전화하나 단기 기업 도산과 실업이 증가합니다.",
                "state_modifiers": {"stability_delta": -2, "money_delta": -3000000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "jpn_postal_privatization_blueprint",
                "label": "우정 3사업(우편·저금·간이보험) 민영화 로드맵 법제화 추진",
                "expected_impact": "관료 독점 금융을 민간에 풀어 경제 활력을 불어넣으나 당내 저항이 격화됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 1000000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "jpn_safety_net_compromise",
                "label": "구조개혁 속도 조절 및 고령화 사회 복지 안전망 예산 배려",
                "expected_impact": "사회적 충격을 누그러뜨리나 개혁의 참신함이 퇴색합니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -1200000000.0, "political_power_delta": 10}
            }
        ],
        "image_asset_path": "assets/events/jpn_2001_04_koizumi_rise.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_jpn_2001_08_yasukuni_visit",
        "title": "총리의 야스쿠니 신사 참배 결단과 동아시아 외교 파동",
        "description": "2001년 8월 13일, 고이즈미 총리가 전범이 합사된 야스쿠니 신사를 전격 참배했습니다. 일본 유족회 등 보수층은 환호했으나 한국과 중국 정부가 정상회담을 거부하고 거세게 반발하며 동아시아 외교가 빙하기로 접어들었습니다.",
        "category": "외교",
        "trigger": {"year": 2001, "month": 8, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_yasukuni_annual_ritual",
                "label": "내정 간섭 불수용 원칙 및 매년 정례 참배 공약 관철",
                "expected_impact": "보수 결집을 극대화하나 중·한과의 고위급 외교 채널이 완전 단절됩니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 25}
            },
            {
                "choice_id": "jpn_chidorigafuchi_alternative",
                "label": "국립 치도리가후치 전몰자 묘원 참배로 대체 및 무종교 추도시설 검토",
                "expected_impact": "이웃국들과의 외교 갈등을 진정시키나 당내 우파 세력의 반발을 삽니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -200000000.0, "political_power_delta": -10}
            },
            {
                "choice_id": "jpn_economic_decoupling_diplomacy",
                "label": "정치와 경제를 분리하는 정경분리 노선으로 통상 관계 보호",
                "expected_impact": "수출입 무역 피해를 최소화하는 현실주의적 줄타기를 시도합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": 500000000.0, "political_power_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/jpn_2001_08_yasukuni_visit.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "alert_klaxon"
    })
    events.append({
        "id": "event_jpn_2002_09_pyongyang_summit",
        "title": "고이즈미 총리 평양 전격 방문과 북일 납치 피해자 인정 충격",
        "description": "2002년 9월 17일, 고이즈미 총리가 평양을 전격 방문해 김정일 국방위원장과 첫 북일 정상회담을 가졌습니다. 김정일이 일본인 납치 사실을 전격 시인하고 사과하면서 5명의 생존자가 귀국했으나, 8명의 사망 발표로 일본 열도가 거대한 충격과 분노에 휩싸였습니다.",
        "category": "외교",
        "trigger": {"year": 2002, "month": 9, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_pyongyang_declaration_normalization",
                "label": "조일평양선언 이행 및 수교 협상 지속 추진 (경제협력 차관 제공)",
                "expected_impact": "동북아 외교의 대돌파구를 마련하려 하나 유족회와 여론의 격렬한 분노에 부딪힙니다.",
                "state_modifiers": {"stability_delta": -5, "money_delta": -1500000000.0, "political_power_delta": -20}
            },
            {
                "choice_id": "jpn_abduction_priority_sanctions",
                "label": "납치 문제 미해결 시 수교 불가 및 독자 대북 제재 법안 제정",
                "expected_impact": "국민적 여론을 대변하며 정치적 지지를 굳히나 북일 관계가 장기 동결됩니다.",
                "state_modifiers": {"stability_delta": 4, "money_delta": -200000000.0, "political_power_delta": 30}
            },
            {
                "choice_id": "jpn_multilateral_six_party_link",
                "label": "납치 문제를 6자회담 의제로 공식 상정하여 국제적 압박망 공조",
                "expected_impact": "미국 등 우방국의 공식 지지를 확보하여 협상 지렛대를 높입니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": -100000000.0, "political_power_delta": 20}
            }
        ],
        "image_asset_path": "assets/events/jpn_2002_09_pyongyang_summit.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })
    events.append({
        "id": "event_jpn_2004_01_samawah_dispatch",
        "title": "육상자위대 이라크 사마와 인도부흥지원군 파견",
        "description": "2004년 1월, 이라크 특별조치법에 의거하여 육상자위대 제1진이 이라크 남부 사마와에 전격 전개되었습니다. 2차 대전 패전 이후 최초로 자위대가 미합중국 군대의 전장에 배치된 사건으로, 평화헌법 9조 개정 논란과 대미 동맹 충실성을 둘러싼 역사적 기로였습니다.",
        "category": "군사",
        "trigger": {"year": 2004, "month": 1, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_samawah_water_purification_aid",
                "label": "비전투 인도적 급수·의료 활동 엄수 및 네덜란드군 경호 연계",
                "expected_impact": "헌법 위반 논란을 회피하고 단 한 명의 사상자도 없이 동맹에 기여합니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -1000000000.0, "political_power_delta": 20, "military_readiness_delta": 10}
            },
            {
                "choice_id": "jpn_peace_constitution_defense_recall",
                "label": "치안 악화 시 즉각 철수 수칙 수립 및 자위대 파견 조기 종료",
                "expected_impact": "헌법 평화주의 가치를 수호하나 워싱턴의 깊은 실망을 부릅니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 300000000.0, "political_power_delta": -15}
            },
            {
                "choice_id": "jpn_defense_agency_ministry_upgrade",
                "label": "자위대 활동 확대를 계기로 방위청의 '방위성' 승격 법안 통과",
                "expected_impact": "국가안보 거버넌스를 보통국가 체제로 한 단계 격상시킵니다.",
                "state_modifiers": {"stability_delta": 1, "money_delta": -500000000.0, "political_power_delta": 25, "military_readiness_delta": 15}
            }
        ],
        "image_asset_path": "assets/events/jpn_2004_01_samawah_dispatch.webp",
        "image_fallback_key": "fallback_military",
        "sfx_cue": "classified_stamp"
    })
    events.append({
        "id": "event_jpn_2005_09_postal_election",
        "title": "우정 민영화 참의원 부결과 중의원 '자객 공천' 해산 총선",
        "description": "2005년 8월, 우정 민영화 법안이 자민당 반대파의 반란으로 참의원에서 부결되자, 고이즈미 총리는 주저 없이 중의원을 해산했습니다. 반대파 의원들의 지역구에 이른바 '자객' 개혁 후보들을 공천하며 국민투표 성격의 총선에서 296석 압승이라는 신화를 썼습니다.",
        "category": "정치",
        "trigger": {"year": 2005, "month": 9, "target_country": "JPN"},
        "choices": [
            {
                "choice_id": "jpn_postal_privatization_all_out",
                "label": "총선 압승 바탕 우정공사 4분할 민영화 법안 원안 강행 통과",
                "expected_impact": "350조 엔 규모의 우정 금융 자금을 시장에 개방하여 국가 개혁의 정점을 찍습니다.",
                "state_modifiers": {"stability_delta": 6, "money_delta": 2500000000.0, "political_power_delta": 40}
            },
            {
                "choice_id": "jpn_postal_reconcile_rebels",
                "label": "당내 반대파 복당 허용 및 지방 우체국 네트워크 보존 타협안",
                "expected_impact": "지방 민심의 이탈을 막으나 개혁 동력이 약화됩니다.",
                "state_modifiers": {"stability_delta": 2, "money_delta": -500000000.0, "political_power_delta": 10}
            },
            {
                "choice_id": "jpn_fiscal_reconstruction_target",
                "label": "기초재정수지(Primary Balance) 흑자화 국가 목표 법제화",
                "expected_impact": "국채 발행을 억제하고 세계 최고 수준의 국가부채 비율을 안정화시킵니다.",
                "state_modifiers": {"stability_delta": 3, "money_delta": 1200000000.0, "political_power_delta": 25}
            }
        ],
        "image_asset_path": "assets/events/jpn_2005_09_postal_election.webp",
        "image_fallback_key": "fallback_domestic",
        "sfx_cue": "classified_stamp"
    })

    return events
