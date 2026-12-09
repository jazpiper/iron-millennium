"""
Act 1 Builder (2000 - 2002): 18 Fixed Historical Events
Includes the 14 baseline events from events_2000_2002.json plus the 4 canonical events
specified in docs/CONTENT_PLAN.md §1.3.
"""

import json
import os

def get_act1_events():
    repo_root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    base_file = os.path.join(repo_root, "data", "events", "events_2000_2002.json")
    with open(base_file, "r", encoding="utf-8") as f:
        events = json.load(f)

    # 4 Canonical additions per CONTENT_PLAN.md §1.3
    # 1. T10 (2000.10): USS Cole Bombing
    events.append({
        "id": "event_2000_10_uss_cole_bombing",
        "title": "USS 콜 함 자폭 테러와 알카에다의 비대칭 경고",
        "description": "2000년 10월 12일, 예멘 아덴 항에 급유차 정박 중이던 미 해군 알레이버크급 이지스 구축함 USS 콜(DDG-67)에 폭탄을 실은 소형 보트가 돌진하여 외벽에 거대한 구멍을 뚫었습니다. 승조원 17명이 전사하고 39명이 부상을 입었으며, 알카에다의 비대칭 테러 전술이 첨단 정규 해군 전력의 허점을 찔렀음을 입증했습니다.",
        "category": "첩보",
        "trigger": {
            "year": 2000,
            "month": 10,
            "target_country": None
        },
        "choices": [
            {
                "choice_id": "uss_cole_harbor_security",
                "label": "전 세계 항구 정박 함정 근접 방어 경계 및 대테러 수칙 최고조 격상",
                "expected_impact": "해군 함정의 해외 기항 보안을 강화하고 소형 선박 접근 통제 수칙을 신설합니다. 비대칭 공격 방어력은 상승하나 기항 비용과 전비 소모가 늘어납니다.",
                "state_modifiers": {
                    "stability_delta": 2,
                    "money_delta": -500000000.0,
                    "political_power_delta": 5,
                    "military_readiness_delta": 5
                }
            },
            {
                "choice_id": "uss_cole_intel_strike",
                "label": "예멘 정부 압박 및 배후 테러 조직 은신처 특수작전 정밀 타격",
                "expected_impact": "CIA 및 특수전사령부를 동원해 예멘 내 알카에다 세포 조직을 타격합니다. 중동 정세 긴장이 고조되나 억지력을 과시합니다.",
                "state_modifiers": {
                    "stability_delta": -1,
                    "money_delta": -1200000000.0,
                    "political_power_delta": 10,
                    "military_readiness_delta": 10
                }
            },
            {
                "choice_id": "uss_cole_multilateral_intel",
                "label": "국제 대테러 정보 공유망 신설 및 아덴만 연합 해상 안보 협의",
                "expected_impact": "인근 해역 국가들과 해적 및 테러 합동 감시 체계를 수립합니다. 외교적 지지를 확보하지만 직접적 응징력은 제한됩니다.",
                "state_modifiers": {
                    "stability_delta": 3,
                    "money_delta": -300000000.0,
                    "political_power_delta": 15
                }
            }
        ],
        "image_asset_path": "assets/events/2000_10_uss_cole_bombing.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })

    # 2. T18 (2001.06): SCO Founding
    events.append({
        "id": "event_2001_06_sco_founding",
        "title": "상하이협력기구(SCO) 공식 출범과 유라시아 안보 블록",
        "description": "2001년 6월 15일, 중국, 러시아, 카자흐스탄, 키르기스스탄, 타지키스탄, 우즈베키스탄 6개국 정상이 상하이에서 상하이협력기구(SCO) 창설 선언문에 서명했습니다. 중앙아시아 지역의 안보 안정과 '테러·분리주의·극단주의' 3대 악 척결을 명분으로 내세웠으나, 실질적으로는 미국의 단극 패권에 맞서는 유라시아 반서방 전략 연대의 신호탄입니다.",
        "category": "외교",
        "trigger": {
            "year": 2001,
            "month": 6,
            "target_country": None
        },
        "choices": [
            {
                "choice_id": "sco_counterbalance_western",
                "label": "대서양 동맹 결속 확인 및 중앙아시아 자원 외교 거점 선제 방어",
                "expected_impact": "서방 진영의 연대를 다지고 카스피해·중앙아시아 에너지 파이프라인 지분을 확보합니다. 중·러와의 외교 마찰이 커집니다.",
                "state_modifiers": {
                    "stability_delta": 1,
                    "money_delta": -800000000.0,
                    "political_power_delta": 10
                }
            },
            {
                "choice_id": "sco_pragmatic_engagement",
                "label": "실용주의적 에너지 파트너십 및 유라시아 육상 물류망 협상",
                "expected_impact": "SCO 회원국들과 철도·에너지 교역을 확대하여 경제적 실리를 추구합니다. 동맹국으로부터 안보 무임승차 우려를 삽니다.",
                "state_modifiers": {
                    "stability_delta": 2,
                    "money_delta": 1000000000.0,
                    "political_power_delta": -5
                }
            },
            {
                "choice_id": "sco_regional_hedging",
                "label": "다자주의 균형 외교 및 전략적 자율성 확보 선언",
                "expected_impact": "미국과 중·러 사이에서 중립적 줄타기를 통해 협상력을 극대화합니다. 정세 급변 시 고립 위험이 있습니다.",
                "state_modifiers": {
                    "stability_delta": 0,
                    "money_delta": 200000000.0,
                    "political_power_delta": 15
                }
            }
        ],
        "image_asset_path": "assets/events/2001_06_sco_founding.webp",
        "image_fallback_key": "fallback_diplomacy",
        "sfx_cue": "teletype_key"
    })

    # 3. T24 (2001.12): Argentina Default
    events.append({
        "id": "event_2001_12_argentina_default",
        "title": "아르헨티나 사상 최대 국가 디폴트와 신흥국 자본 탈출",
        "description": "2001년 12월 말, 극심한 경제난과 대규모 폭동에 직면한 아르헨티나 정부가 1,320억 달러 규모의 대외 채무 불이행(디폴트)과 페소화 달러 페그제 폐지를 선언했습니다. 라틴아메리카 전역에 금융 패닉이 번지며 신흥국 국채 스프레드가 급등하고 글로벌 투자 자본의 안전자산 도피 현상이 격화되었습니다.",
        "category": "경제",
        "trigger": {
            "year": 2001,
            "month": 12,
            "target_country": None
        },
        "choices": [
            {
                "choice_id": "argentina_foreign_exchange_firewall",
                "label": "외환보유액 긴급 방파제 구축 및 단기 외화 유동성 규제 강화",
                "expected_impact": "외환시장 변동성을 흡수하고 투기 자본 유출을 차단합니다. 금융시장 자율성이 일시 위축되나 외환위기 전이를 막습니다.",
                "state_modifiers": {
                    "stability_delta": 4,
                    "money_delta": -1000000000.0,
                    "political_power_delta": 10
                }
            },
            {
                "choice_id": "argentina_fire_sale_opportunity",
                "label": "신흥국 우량 국책 자산 및 원자재 인프라 염가 인수 펀드 가동",
                "expected_impact": "남미의 저평가된 광산과 농축산 인프라를 공격적으로 매입합니다. 높은 리턴을 노릴 수 있으나 채무국 부도 리스크에 노출됩니다.",
                "state_modifiers": {
                    "stability_delta": -2,
                    "money_delta": -1800000000.0,
                    "political_power_delta": 5
                }
            },
            {
                "choice_id": "argentina_imf_reform_push",
                "label": "IMF 구제금융 조건 엄격화 요구 및 국제 채권단 질서 재편",
                "expected_impact": "글로벌 금융질서의 모럴해저드를 성토하고 채권자 회수율 보장을 관철합니다. 외교적 발언권이 높아집니다.",
                "state_modifiers": {
                    "stability_delta": 1,
                    "money_delta": 300000000.0,
                    "political_power_delta": 15
                }
            }
        ],
        "image_asset_path": "assets/events/2001_12_argentina_default.webp",
        "image_fallback_key": "fallback_economy",
        "sfx_cue": "alert_klaxon"
    })

    # 4. T34 (2002.10): Bali Bombing
    events.append({
        "id": "event_2002_10_bali_bombing",
        "title": "발리 쿠타 나이트클럽 연쇄 폭탄 테러",
        "description": "2002년 10월 12일 밤, 인도네시아 휴양지 발리의 나이트클럽 2곳에서 제마 이슬라미야(JI)에 의한 대규모 연쇄 차량 폭탄 테러가 발생해 호주인 88명을 포함한 202명이 숨졌습니다. 동남아시아가 알카에다 연계 조직의 '제2전선'으로 변모했음을 알린 참극입니다.",
        "category": "첩보",
        "trigger": {
            "year": 2002,
            "month": 10,
            "target_country": None
        },
        "choices": [
            {
                "choice_id": "bali_counter_terror_intelligence",
                "label": "아시아·태평양 대테러 정보 합동 태스크포스 파견 및 감시 강화",
                "expected_impact": "동남아 정보기관과의 공조로 테러 세포 조직을 추적합니다. 첩보 역량이 대폭 신장되나 해외 작전 예산이 소요됩니다.",
                "state_modifiers": {
                    "stability_delta": 3,
                    "money_delta": -600000000.0,
                    "political_power_delta": 10
                }
            },
            {
                "choice_id": "bali_travel_advisory_lockdown",
                "label": "동남아 고위험 지역 여행금지령 및 재외국민 철수 권고",
                "expected_impact": "추가 민간인 피격을 원천 차단하지만 해당국과의 관광·교역 관계가 급랭합니다.",
                "state_modifiers": {
                    "stability_delta": 1,
                    "money_delta": -200000000.0,
                    "political_power_delta": -5
                }
            },
            {
                "choice_id": "bali_security_assistance",
                "label": "인도네시아 경찰 특공대 육성 장비 지원 및 지역 안보 주도",
                "expected_impact": "지역 맹주국에 치안 지원을 제공하여 아태 역내 외교적 영향력을 공고히 합니다.",
                "state_modifiers": {
                    "stability_delta": 2,
                    "money_delta": -400000000.0,
                    "political_power_delta": 15
                }
            }
        ],
        "image_asset_path": "assets/events/2002_10_bali_bombing.webp",
        "image_fallback_key": "fallback_intel",
        "sfx_cue": "alert_klaxon"
    })

    return events
