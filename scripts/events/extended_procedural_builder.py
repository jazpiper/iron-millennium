#!/usr/bin/env python3
"""
Extended-reign procedural crisis templates (EXTENDED_RULE_PLAN.md §3.2, A4).

Writes data/events/events_extended_procedural.json with the generated (pre-rebalance) stability values, then
drops the file from index.json's rebalanced list so scripts/rebalance_events.py transforms it on its next run.

Templates are fictional (no post-2010 events or living persons) and appear only in the extended reign
(recurrence.extended_only). Money is a share of the nation's annual GDP (`money_gdp_share`), turned into
`money_delta` when the crisis is selected, so the same template fits KOR and USA.

Usage:
  python3 scripts/events/extended_procedural_builder.py && python3 scripts/rebalance_events.py
"""

import json
import os

OUT_FILE = "events_extended_procedural.json"
BASELINE_COOLDOWN = 36  # always-eligible templates (phase_extended) come back more slowly than situational ones
SITUATIONAL_COOLDOWN = 24
# WORLD_AI_DIPLOMACY_INTEL §3.5: every power-struggle choice opens 3 months of one diplomatic slot and halved relation shocks.
POWER_STRUGGLE_TURNS = 3


def choice(choice_id, label, impact, s, gdp_share, pp, readiness=None, struggle_turns=None):
    mods = {"stability_delta": s, "money_gdp_share": gdp_share, "political_power_delta": pp}
    if readiness is not None:
        mods["military_readiness_delta"] = readiness
    if struggle_turns is not None:
        mods["power_struggle_turns"] = struggle_turns
    return {"choice_id": choice_id, "label": label, "expected_impact": impact, "state_modifiers": mods}


def template(key, title, description, category, flags, fallback, sfx, choices):
    return {
        "id": f"event_proc_{key}",
        "title": title,
        "description": description,
        "category": category,
        "trigger": {"year": None, "month": None, "target_country": None, "required_flags": flags},
        "recurrence": {
            "cooldown_turns": BASELINE_COOLDOWN if flags == ["phase_extended"] else SITUATIONAL_COOLDOWN,
            "extended_only": True,
        },
        "choices": choices,
        "image_asset_path": f"assets/events/proc_{key}.webp",
        "image_fallback_key": fallback,
        "sfx_cue": sfx,
    }


BASE = ["phase_extended"]


def templates():
    return [
        # ---- 경제 ----
        template("eco_recession", "경기 침체 경보와 성장률 급락",
                 "두 분기 연속 마이너스 성장이 확인되면서 경기 침체가 공식화됐습니다. 소비와 설비투자가 함께 얼어붙고 실업 수당 신청이 급증하고 있습니다.",
                 "경제", ["state_unemployment_high"], "fallback_economy", "radio_chirp", [
                     choice("recession_stimulus_package", "대규모 경기부양 추경 편성", "재정을 풀어 수요를 받치지만 국가 부채가 늘어납니다.", 3, -0.004, -5),
                     choice("recession_rate_cut_coordination", "중앙은행과 금리 인하 공조", "적은 재정으로 시간을 벌지만 효과가 늦게 나타납니다.", 1, -0.0005, -5),
                     choice("recession_austerity", "긴축 기조 유지와 구조 개혁 선언", "재정은 지키지만 실업자들의 반발이 거셉니다.", -2, 0.0, 10),
                 ]),
        template("eco_commodity_shock", "국제 원자재 가격 폭등",
                 "주요 산지의 생산 차질로 원유·곡물·비철금속 가격이 한 달 만에 40% 넘게 뛰었습니다. 수입 물가가 소비자 물가로 번지고 있습니다.",
                 "경제", ["state_inflation_high"], "fallback_economy", "radio_chirp", [
                     choice("commodity_strategic_release", "전략 비축분 방출과 유류세 한시 인하", "물가 충격을 누그러뜨리지만 세수와 비축분이 줄어듭니다.", 2, -0.002, 5),
                     choice("commodity_price_controls", "생필품 가격 상한제 도입", "당장 물가는 잡히지만 공급 부족과 암시장 우려가 커집니다.", -1, -0.0005, 10),
                     choice("commodity_market_pass_through", "시장 가격 반영 후 취약계층 바우처 지급", "가격 신호를 살리되 저소득층만 지원합니다.", 1, -0.001, -5),
                 ]),
        template("eco_bank_run", "대형 시중은행 유동성 위기",
                 "부실 대출이 드러난 대형 시중은행에서 예금 인출 행렬이 이어지고 있습니다. 은행 간 단기 자금 시장이 사실상 멈췄습니다.",
                 "경제", ["state_debt_ratio_high"], "fallback_economy", "alert_klaxon", [
                     choice("bank_full_bailout", "공적자금 투입과 예금 전액 보장", "금융 시스템은 지키지만 막대한 재정이 들고 도덕적 해이 비판을 받습니다.", 3, -0.006, -10),
                     choice("bank_orderly_resolution", "정리 절차 개시와 우량 자산 분리 매각", "부실을 정리하되 단기 충격을 감수합니다.", -1, -0.002, 5),
                     choice("bank_bail_in", "대주주·채권자 손실 분담 강제", "재정 부담은 적지만 금융 시장이 크게 흔들립니다.", -2, 0.0, 10),
                 ]),
        template("eco_currency_slide", "자국 통화 급락과 외화 유출",
                 "국고 여력이 바닥났다는 관측이 퍼지며 외국인 자금이 빠져나가고 환율이 연일 최고치를 경신하고 있습니다.",
                 "경제", ["state_treasury_low"], "fallback_economy", "alert_klaxon", [
                     choice("currency_reserve_defense", "외환보유액 투입으로 환율 방어", "시장을 진정시키지만 보유액이 빠르게 줄어듭니다.", 3, -0.003, 0),
                     choice("currency_swap_negotiation", "우방국과 통화스와프 긴급 협상", "안전판을 마련하는 대가로 외교적 양보가 필요합니다.", 1, -0.0005, -10),
                     choice("currency_capital_controls", "한시적 자본 유출입 규제", "유출은 막지만 국제 신인도가 떨어집니다.", -2, 0.0, 5),
                 ]),
        template("eco_property_bubble", "부동산 거품 붕괴 조짐",
                 "수도권 집값이 석 달 연속 떨어지고 분양 미달이 속출하고 있습니다. 건설사와 제2금융권의 연쇄 부실 우려가 커졌습니다.",
                 "경제", BASE, "fallback_economy", "radio_chirp", [
                     choice("property_soft_landing", "대출 규제 단계적 완화와 미분양 매입", "급락을 막지만 거품을 다시 키운다는 비판을 받습니다.", 1, -0.002, 0),
                     choice("property_let_correct", "시장 조정 용인과 세입자 보호 강화", "장기적으로 건전하지만 자산가 계층이 반발합니다.", -1, -0.0005, 5),
                     choice("property_builder_rescue", "건설사 회사채 보증 프로그램", "연쇄 부도를 막지만 특혜 논란이 일어납니다.", 2, -0.003, -5),
                 ]),
        template("eco_supply_chain", "핵심 부품 공급망 차질",
                 "해외 생산 거점의 화재와 물류 대란이 겹치며 반도체·배터리 핵심 부품 공급이 끊겼습니다. 자동차와 전자 공장이 감산에 들어갔습니다.",
                 "경제", BASE, "fallback_tech", "radio_chirp", [
                     choice("supply_domestic_reshoring", "국내 생산 이전 보조금 지급", "공급망을 다지지만 비용이 큽니다.", 3, -0.003, 0),
                     choice("supply_allied_sourcing", "우방국 공동 조달 협정 추진", "대체 공급처를 확보하되 협상력이 필요합니다.", 1, -0.0005, -5),
                     choice("supply_ration_priority", "방산·의료 우선 배분 행정명령", "핵심 분야를 지키지만 민간 산업이 타격을 입습니다.", -1, 0.0, 10),
                 ]),
        template("eco_credit_downgrade", "국가 신용등급 하향 경고",
                 "국제 신용평가사들이 재정 건전성 악화를 이유로 국가 신용등급 전망을 '부정적'으로 낮췄습니다. 국채 금리가 급등하고 있습니다.",
                 "경제", ["state_treasury_low"], "fallback_economy", "radio_chirp", [
                     choice("downgrade_fiscal_rule", "재정 준칙 법제화와 지출 동결", "신인도를 회복하지만 복지 축소 반발이 큽니다.", -2, 0.001, 10),
                     choice("downgrade_tax_reform", "고소득·법인 증세 패키지", "세수를 늘리되 기업계가 반발합니다.", 1, 0.002, -10),
                     choice("downgrade_investor_roadshow", "해외 투자자 설명회와 국채 만기 연장", "시간을 벌지만 근본 해결은 아닙니다.", 2, -0.0005, 0),
                 ]),
        template("eco_youth_jobs", "청년 실업률 사상 최고치",
                 "청년층 체감 실업률이 사상 최고치를 기록했습니다. 대학가와 온라인에서 '잃어버린 세대' 담론이 확산되고 있습니다.",
                 "경제", ["state_unemployment_high"], "fallback_domestic", "radio_chirp", [
                     choice("youth_public_jobs", "공공부문 청년 일자리 대량 창출", "단기 고용은 늘지만 재정 부담과 일자리 질 논란이 따릅니다.", 3, -0.002, 0),
                     choice("youth_hiring_tax_credit", "청년 고용 기업 세액공제 확대", "민간 고용을 유도하되 효과가 더딥니다.", 1, -0.001, 5),
                     choice("youth_labor_reform", "노동시장 유연화 법안 추진", "구조를 바꾸지만 노동계가 거세게 반발합니다.", -2, 0.0, 10),
                 ]),
        # ---- 사회 ----
        template("soc_earthquake", "규모 6.8 대지진 발생",
                 "남부 공업 도시 인근에서 규모 6.8의 강진이 발생해 건물 수백 동이 무너지고 이재민 수만 명이 생겼습니다. 여진이 계속되고 있습니다.",
                 "사회", BASE, "fallback_disaster", "alert_klaxon", [
                     choice("quake_national_disaster", "특별재난지역 선포와 군 구조대 총동원", "신속한 구조로 민심을 얻지만 비용이 큽니다.", 5, -0.003, 5, 5),
                     choice("quake_local_led_relief", "지방정부 주도 복구와 국비 매칭 지원", "재정을 아끼지만 복구가 늦다는 비판을 받습니다.", -1, -0.001, -5),
                     choice("quake_reconstruction_bond", "재건 국채 발행과 내진 설계 의무화", "장기 복구 기반을 마련하되 부채가 늘어납니다.", 2, -0.002, 0),
                 ]),
        template("soc_flood", "초대형 태풍과 하천 범람",
                 "기록적인 폭우를 동반한 초대형 태풍이 상륙해 주요 하천 제방이 무너졌습니다. 농경지와 도심 저지대가 잠겼습니다.",
                 "사회", BASE, "fallback_disaster", "alert_klaxon", [
                     choice("flood_emergency_evacuation", "대규모 대피령과 임시 주거 시설 확충", "인명 피해를 줄이지만 비용이 듭니다.", 3, -0.002, 5),
                     choice("flood_insurance_payout", "재해보험 조기 지급과 농가 융자", "피해 복구를 돕지만 사각지대가 남습니다.", 1, -0.001, 0),
                     choice("flood_blame_inquiry", "지자체 관리 책임 감사 착수", "책임을 묻지만 정쟁으로 번집니다.", -2, 0.0, -5),
                 ]),
        template("soc_epidemic", "신종 호흡기 감염병 확산 경보",
                 "원인 불명의 호흡기 감염병 환자가 수도권 병원 세 곳에서 잇따라 확인됐습니다. 공포가 번지며 마스크와 해열제 사재기가 시작됐습니다.",
                 "사회", BASE, "fallback_domestic", "alert_klaxon", [
                     choice("epidemic_strict_quarantine", "강력한 격리·이동 제한 조치", "확산은 막지만 경제 활동이 위축됩니다.", -1, -0.002, 10),
                     choice("epidemic_test_trace", "대규모 검사와 접촉자 추적 체계 가동", "경제를 덜 멈추며 확산을 관리합니다.", 5, -0.0015, 0),
                     choice("epidemic_downplay", "과잉 대응 자제와 일상 유지 권고", "단기 비용은 없지만 사태가 커지면 책임을 집니다.", -2, 0.0, -10),
                 ]),
        template("soc_refugee_wave", "국경 지대 대규모 난민 유입",
                 "인접 지역 무력 충돌을 피해 수만 명의 난민이 국경 검문소로 몰려들고 있습니다. 국경 마을의 수용 능력이 한계에 다다랐습니다.",
                 "사회", ["state_border_tension_high"], "fallback_domestic", "radio_chirp", [
                     choice("refugee_humanitarian_camps", "인도적 수용소 설치와 국제기구 공조", "국제 평판을 얻지만 국내 반발과 비용이 따릅니다.", -1, -0.0015, 10),
                     choice("refugee_border_closure", "국경 봉쇄와 송환 원칙 선언", "국내 여론 일부는 지지하지만 인권 비판을 받습니다.", 1, -0.0005, 0, 5),
                     choice("refugee_third_country", "제3국 재정착 분담 협상", "부담을 나누지만 시간이 걸립니다.", 3, -0.001, -5),
                 ]),
        template("soc_general_strike", "전국 단위 총파업",
                 "주요 산별 노조가 임금 체불과 구조조정에 항의해 무기한 총파업에 들어갔습니다. 항만과 철도 물류가 멈췄습니다.",
                 "사회", ["state_opposition_high"], "fallback_domestic", "radio_chirp", [
                     choice("strike_grand_bargain", "노사정 대타협 협상 주재", "파업을 끝내지만 임금 인상 부담이 큽니다.", 5, -0.0015, -5),
                     choice("strike_emergency_arbitration", "긴급조정권 발동", "물류를 되살리지만 노동계와 척을 집니다.", -2, 0.0, 10),
                     choice("strike_wait_out", "불개입 원칙 유지와 대체 물류 투입", "정부 부담은 적지만 사태가 길어집니다.", -1, -0.0005, 0),
                 ]),
        template("soc_industrial_blast", "석유화학 단지 대형 폭발 사고",
                 "해안 석유화학 단지에서 연쇄 폭발이 일어나 유독 가스가 인근 주거지로 퍼졌습니다. 안전 점검 부실 의혹이 제기되고 있습니다.",
                 "사회", BASE, "fallback_disaster", "alert_klaxon", [
                     choice("blast_full_investigation", "특별조사위원회 구성과 기업 처벌 강화", "책임을 분명히 하지만 산업계가 반발합니다.", 2, -0.0005, -5),
                     choice("blast_compensation_fund", "피해 주민 보상 기금 선지급", "주민을 달래지만 국고가 듭니다.", 3, -0.002, 0),
                     choice("blast_resume_operations", "조속한 가동 재개로 공급 차질 최소화", "경제 손실은 줄이지만 안전 경시 비판을 받습니다.", -2, 0.0, 5),
                 ]),
        template("soc_drought", "100년 만의 가뭄과 폭염",
                 "석 달째 비가 내리지 않아 저수율이 사상 최저로 떨어졌습니다. 폭염 사망자가 늘고 농작물 피해가 번지고 있습니다.",
                 "사회", BASE, "fallback_disaster", "radio_chirp", [
                     choice("drought_water_rationing", "제한 급수와 산업용수 감축", "식수를 지키지만 공장 가동이 줄어듭니다.", -1, -0.0005, 5),
                     choice("drought_emergency_irrigation", "긴급 관정 개발과 농가 직불금", "농촌을 지원하지만 비용이 큽니다.", 2, -0.002, 0),
                     choice("drought_cooling_shelters", "무더위 쉼터 확대와 취약계층 전력 요금 감면", "인명 피해를 줄입니다.", 3, -0.001, 0),
                 ]),
        template("soc_mass_protest", "수도 광장 대규모 반정부 시위",
                 "생활고와 정부 실정을 규탄하는 시위대 수십만 명이 수도 중심 광장을 메웠습니다. 일부 과격 시위대와 경찰의 충돌이 이어지고 있습니다.",
                 "사회", ["state_unrest_high"], "fallback_domestic", "alert_klaxon", [
                     choice("protest_dialogue_table", "시민 대표와 공개 대화 제안", "긴장을 낮추지만 지도력이 약하다는 비판을 받습니다.", 2, 0.0, -10),
                     choice("protest_police_crackdown", "경찰력 증원과 강제 해산", "질서는 회복하지만 거센 역풍이 붑니다.", -3, -0.0005, 10),
                     choice("protest_relief_measures", "생활물가 대책과 공공요금 동결 발표", "요구 일부를 수용해 민심을 달랩니다.", 3, -0.002, 0),
                 ]),
        # ---- 정치 ----
        template("pol_bribery_scandal", "정권 실세 뇌물 스캔들",
                 "대통령 측근인 정권 실세가 대형 건설 사업 인허가 대가로 거액을 받았다는 녹취록이 공개됐습니다. 검찰 수사 요구가 빗발치고 있습니다.",
                 "정치", BASE, "fallback_domestic", "radio_chirp", [
                     choice("scandal_independent_counsel", "특별검사 임명 수용", "투명성을 보여 주지만 정권 내부가 흔들립니다.", 3, -0.0002, -10),
                     choice("scandal_dismiss_aide", "측근 경질과 대국민 사과", "꼬리 자르기라는 비판 속에 사태를 수습합니다.", 1, 0.0, -5),
                     choice("scandal_deny_and_counter", "의혹 전면 부인과 언론 고소", "지지층은 결집하지만 의혹이 커집니다.", -2, 0.0, 10),
                 ]),
        template("pol_party_revolt", "집권당 내분과 탈당 사태",
                 "집권당 비주류 의원 수십 명이 지도부 퇴진을 요구하며 집단 탈당을 예고했습니다. 과반 의석이 위태롭습니다.",
                 "정치", ["state_opposition_high"], "fallback_domestic", "radio_chirp", [
                     choice("revolt_cabinet_reshuffle", "비주류 인사 입각을 통한 개각", "당을 봉합하지만 국정 기조가 흔들립니다.", 3, 0.0, -10),
                     choice("revolt_snap_confidence", "신임 투표 정면 돌파", "이기면 장악력이 커지지만 정국이 얼어붙습니다.", -2, 0.0, 15),
                     choice("revolt_coalition_deal", "군소 정당과 정책 연대 협약", "의석을 확보하되 정책 양보가 필요합니다.", 1, -0.0005, -5),
                 ]),
        template("pol_budget_deadlock", "예산안 국회 처리 교착",
                 "법정 시한을 넘기도록 예산안이 국회를 통과하지 못해 준예산 편성이 불가피해졌습니다. 신규 사업이 줄줄이 멈출 위기입니다.",
                 "정치", ["state_treasury_low"], "fallback_domestic", "radio_chirp", [
                     choice("deadlock_opposition_compromise", "야당 핵심 사업 반영으로 타협", "예산을 통과시키지만 지출이 늘어납니다.", 2, -0.0015, -5),
                     choice("deadlock_provisional_budget", "준예산 집행과 장기전 대비", "원칙을 지키지만 행정이 마비됩니다.", -2, 0.0, 5),
                     choice("deadlock_public_campaign", "대국민 담화로 야당 압박", "여론전을 벌이지만 정국이 더 경색됩니다.", -1, 0.0, 10),
                 ]),
        template("pol_election_dispute", "지방선거 부정 의혹 확산",
                 "접전 지역 개표 과정에서 투표지 분류기 오작동 의혹이 제기됐습니다. 낙선 후보 지지자들이 선관위 앞에서 연일 농성 중입니다.",
                 "정치", ["state_stability_low"], "fallback_domestic", "radio_chirp", [
                     choice("dispute_full_recount", "전면 수작업 재검표 실시", "신뢰를 회복하지만 시간과 비용이 듭니다.", 3, -0.0003, -5),
                     choice("dispute_court_ruling", "선거 소송 절차에 맡기기", "법적 절차를 존중하되 갈등이 길어집니다.", 1, 0.0, 0),
                     choice("dispute_dismiss_claims", "부정 의혹을 가짜뉴스로 규정", "논란을 차단하려 하지만 반발이 커집니다.", -2, 0.0, 5),
                 ]),
        # POLITICS_PLAN P3: only a non-democracy under its power-struggle threshold raises state_power_struggle.
        template("pol_power_struggle", "집권 세력 내부 권력 투쟁",
                 "통치 기반이 흔들리자 집권 세력 안의 파벌 대립이 공개적으로 터져 나왔습니다. 군 지휘부와 당 원로들이 서로 다른 후계 구도를 밀고 있고, 정상 외교 일정이 잇따라 미뤄지고 있습니다.",
                 "정치", ["state_power_struggle"], "fallback_domestic", "alert_klaxon", [
                     choice("struggle_purge", "반대 파벌 숙청과 친위 세력 결집", "지도부를 장악하지만 내부 반발과 국제 비난을 부릅니다.", -2, 0.0, 15,
                            struggle_turns=POWER_STRUGGLE_TURNS),
                     choice("struggle_elder_mediation", "원로 회의 중재로 권력 분점", "갈등을 봉합하는 대신 지도부의 결정이 느려집니다.", 2, 0.0, -10,
                            struggle_turns=POWER_STRUGGLE_TURNS),
                     choice("struggle_security_council", "안보 기구 중심의 비상 집단 지도 체제", "질서는 유지하지만 군의 발언권이 커집니다.", 1, -0.0005, 5,
                            readiness=5, struggle_turns=POWER_STRUGGLE_TURNS),
                 ]),
        template("pol_leader_health", "최고 지도자 건강 이상설",
                 "최고 지도자가 공식 일정을 잇따라 취소하자 중병설이 퍼지고 있습니다. 권력 공백을 노린 정치권의 움직임이 감지됩니다.",
                 "정치", BASE, "fallback_domestic", "radio_chirp", [
                     choice("health_transparent_briefing", "주치의 공개 브리핑", "의혹을 잠재우지만 약점이 드러납니다.", 3, 0.0, -5),
                     choice("health_public_appearance", "강행군 현장 행보로 건재 과시", "불안을 누르되 실제 건강이 걱정입니다.", 1, -0.0002, 5),
                     choice("health_rumor_crackdown", "유포자 수사 지시", "소문은 줄지만 언론 탄압 논란이 일어납니다.", -2, 0.0, 10),
                 ]),
        # ---- 첩보 ----
        template("int_cyber_attack", "국가 기반시설 사이버 공격",
                 "정체불명의 해커 집단이 전력망 관제 시스템과 주요 은행 전산망을 동시에 공격했습니다. 일부 지역이 정전되고 금융 거래가 멈췄습니다.",
                 "첩보", BASE, "fallback_intel", "alert_klaxon", [
                     choice("cyber_hardening_program", "국가 사이버 방어 체계 전면 강화", "재발을 막지만 비용이 큽니다.", 3, -0.0015, 5),
                     choice("cyber_attribution_retaliation", "배후 지목과 보복 사이버 작전", "억지력을 보이지만 확전 위험이 있습니다.", -1, -0.0005, 10, 5),
                     choice("cyber_quiet_recovery", "조용한 복구와 정보 비공개", "혼란은 줄이지만 은폐 비판을 받을 수 있습니다.", 1, -0.0005, -5),
                 ]),
        template("int_spy_ring", "첨단기술 산업 스파이 조직 적발",
                 "방첩 당국이 첨단 반도체 설계 자료를 해외로 빼돌리던 산업 스파이 조직을 적발했습니다. 배후에 외국 정보기관이 있다는 정황이 나왔습니다.",
                 "첩보", ["state_covert_active"], "fallback_intel", "radar_ping", [
                     choice("spy_public_expulsion", "외교관 신분 공작원 공개 추방", "단호함을 보이지만 외교 마찰을 부릅니다.", 1, 0.0, 10),
                     choice("spy_double_agent", "이중 첩자로 역이용", "정보 우위를 노리지만 위험이 큽니다.", -1, -0.0003, 5),
                     choice("spy_tech_security_law", "산업기술 보호법 강화", "재발을 막되 기업 부담이 늘어납니다.", 2, -0.0005, 0),
                 ]),
        template("int_disinformation", "대규모 허위정보 공작 포착",
                 "해외 서버에서 조직적으로 퍼뜨린 조작 영상과 가짜 계정 수만 개가 정부 불신을 부추기고 있습니다. 출처를 둘러싼 공방이 뜨겁습니다.",
                 "첩보", BASE, "fallback_intel", "radar_ping", [
                     choice("disinfo_platform_cooperation", "플랫폼 기업과 계정 삭제 공조", "확산을 막지만 검열 논란이 따릅니다.", 1, -0.0002, 0),
                     choice("disinfo_media_literacy", "팩트체크 기구 지원과 공개 반박", "신뢰를 쌓되 효과가 느립니다.", 2, -0.0005, -5),
                     choice("disinfo_emergency_law", "허위정보 처벌 긴급 입법", "강하게 대응하지만 표현의 자유 침해 비판을 받습니다.", -2, 0.0, 10),
                 ]),
        # ---- 군사 ----
        template("mil_border_clash", "국경 초소 무력 충돌",
                 "국경 분쟁 지역 초소에서 총격전이 벌어져 아군 병사 여러 명이 사상했습니다. 상대국은 아군이 먼저 발포했다고 주장합니다.",
                 "군사", ["state_border_tension_high"], "fallback_military", "alert_klaxon", [
                     choice("clash_proportional_response", "비례 대응 사격과 전방 증강", "억지력을 보이지만 확전 위험이 커집니다.", -1, -0.001, 15, 10),
                     choice("clash_joint_investigation", "제3국 참관 공동 조사 제안", "긴장을 낮추지만 유약하다는 비판을 받습니다.", 1, 0.0, -10),
                     choice("clash_buffer_zone", "완충 지대 설정과 감시 장비 증설", "재발을 막되 비용이 듭니다.", 3, -0.0015, 5, 5),
                 ]),
        template("mil_naval_incident", "분쟁 해역 함정 충돌 사고",
                 "분쟁 해역에서 아군 경비함과 상대국 해경선이 충돌해 양측 승조원이 다쳤습니다. 상대국이 함대를 증파하고 있습니다.",
                 "군사", ["state_defcon_le_3"], "fallback_military", "radar_ping", [
                     choice("naval_fleet_escort", "기동함대 호위 전개", "해양 주권을 지키지만 대치가 길어집니다.", 1, -0.0015, 10, 10),
                     choice("naval_hotline_talks", "해상 핫라인 가동과 사고 조사 협의", "충돌을 관리하지만 강경파가 반발합니다.", 3, 0.0, -10),
                     choice("naval_international_court", "국제 해양재판소 제소", "명분을 얻지만 실효는 늦습니다.", -1, -0.0003, 0),
                 ]),
        template("mil_arms_buildup", "주변국 군비 급증",
                 "관계가 틀어진 주변국이 국방비를 30% 늘리고 장거리 미사일 전력을 전진 배치했습니다. 군 수뇌부가 전력 공백을 경고합니다.",
                 "군사", ["state_relation_crisis"], "fallback_military", "radar_ping", [
                     choice("buildup_matching_spend", "맞대응 국방비 증액", "균형을 맞추지만 재정과 군비 경쟁 부담이 큽니다.", 3, -0.003, 10, 10),
                     choice("buildup_alliance_deterrence", "동맹 확장억제 공약 재확인", "비용을 아끼지만 동맹 의존이 커집니다.", 1, -0.0005, -5),
                     choice("buildup_arms_talks", "군비 통제 회담 제안", "긴장을 줄이려 하지만 거절될 수 있습니다.", -1, 0.0, -10),
                 ]),
        template("mil_depot_explosion", "탄약고 연쇄 폭발 사고",
                 "후방 탄약고에서 원인 미상의 연쇄 폭발이 일어나 주변 마을 주민이 대피했습니다. 노후 탄약 관리 부실이 도마에 올랐습니다.",
                 "군사", BASE, "fallback_military", "alert_klaxon", [
                     choice("depot_modernize_storage", "탄약고 전면 현대화 사업", "안전을 확보하지만 비용이 큽니다.", 3, -0.002, 0, 5),
                     choice("depot_command_accountability", "지휘 책임자 문책과 감찰", "기강을 세우되 군 사기가 떨어집니다.", 1, 0.0, 5, -5),
                     choice("depot_sabotage_probe", "적 공작 가능성 수사 지시", "의혹을 키워 책임을 돌리지만 신뢰를 잃을 수 있습니다.", -2, -0.0002, 10),
                 ]),
        # ---- 외교 ----
        template("dip_trade_war", "보복 관세 전쟁",
                 "관계가 악화된 주요 교역국이 아군 주력 수출품에 25% 보복 관세를 매겼습니다. 수출 기업 주가가 폭락했습니다.",
                 "외교", ["state_relation_crisis"], "fallback_diplomacy", "radio_chirp", [
                     choice("trade_counter_tariff", "맞보복 관세 부과", "강경함을 보이지만 물가와 수출이 함께 타격을 입습니다.", -2, 0.0, 10),
                     choice("trade_wto_negotiation", "국제 분쟁 해결 절차와 물밑 협상", "확전을 피하되 시간이 걸립니다.", 1, -0.0003, -5),
                     choice("trade_exporter_support", "수출 기업 긴급 유동성 지원", "피해를 줄이지만 재정이 듭니다.", 3, -0.002, 0),
                 ]),
        template("dip_embassy_siege", "해외 공관 피습과 외교관 억류",
                 "정정이 불안한 국가의 무장 세력이 아군 대사관을 습격해 외교관 여러 명을 억류했습니다. 몸값과 정치적 요구가 전달됐습니다.",
                 "외교", ["state_defcon_le_3"], "fallback_diplomacy", "alert_klaxon", [
                     choice("embassy_rescue_operation", "특수부대 구출 작전", "성공하면 위상이 오르지만 실패 위험이 큽니다.", -1, -0.001, 15, 5),
                     choice("embassy_mediated_talks", "제3국 중재 협상", "안전을 우선하되 오래 걸립니다.", 2, -0.0005, -5),
                     choice("embassy_quiet_ransom", "비공개 몸값 지불", "인질을 빨리 데려오지만 드러나면 역풍이 큽니다.", 1, -0.001, -10),
                 ]),
        template("dip_sanctions_pressure", "국제 제재 동참 압박",
                 "주요 동맹국들이 인권 문제를 일으킨 제3국에 대한 경제 제재에 동참하라고 요구하고 있습니다. 해당국은 아군의 주요 수출 시장입니다.",
                 "외교", BASE, "fallback_diplomacy", "radio_chirp", [
                     choice("sanctions_full_join", "제재 전면 동참", "동맹 신뢰를 얻지만 수출 손실이 큽니다.", 1, -0.0015, 5),
                     choice("sanctions_partial_join", "전략물자에 한정한 부분 동참", "절충하되 양쪽 모두에게 불만을 삽니다.", 3, -0.0005, -5),
                     choice("sanctions_abstain", "제재 불참과 독자 외교 노선", "시장을 지키지만 동맹과 마찰을 빚습니다.", -2, 0.0, 10),
                 ]),
        # ---- 기술 ----
        template("tech_network_outage", "전국 통신망 대규모 장애",
                 "통신사 핵심 데이터센터 화재로 휴대전화·인터넷·카드 결제가 이틀째 전국적으로 마비됐습니다. 응급 신고까지 끊기며 피해가 커지고 있습니다.",
                 "기술", BASE, "fallback_tech", "radio_chirp", [
                     choice("outage_redundancy_mandate", "기반 통신망 이중화 의무화", "재발을 막지만 업계 비용이 큽니다.", 2, -0.001, 0),
                     choice("outage_compensation_order", "통신사 피해 보상 명령", "이용자를 달래지만 기업과 갈등을 빚습니다.", 1, 0.0, 5),
                     choice("outage_state_takeover", "핵심 데이터센터 국가 관리 전환", "통제력을 높이지만 과잉 개입 비판을 받습니다.", -2, -0.002, 10),
                 ]),
    ]


def get_extended_procedural():
    return templates()


def index_entry(ev):
    return {"id": ev["id"], "title": ev["title"], "category": ev["category"], "trigger": ev["trigger"],
            "image_fallback_key": ev["image_fallback_key"], "choices_count": len(ev["choices"])}


def main():
    """Regenerates only this file (build_all.py regenerates every file, this one included)."""
    from build_all import validate_event

    repo_root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    events_dir = os.path.join(repo_root, "data", "events")
    events = get_extended_procedural()
    for i, ev in enumerate(events):
        validate_event(ev, i, "Extended Procedural")
    with open(os.path.join(events_dir, OUT_FILE), "w", encoding="utf-8") as f:
        json.dump(events, f, ensure_ascii=False, indent=2)

    index_path = os.path.join(events_dir, "index.json")
    with open(index_path, encoding="utf-8") as f:
        index = json.load(f)
    ids = {ev["id"] for ev in events}
    index["events"] = [e for e in index["events"] if e["id"] not in ids] + [index_entry(ev) for ev in events]
    assert len({e["id"] for e in index["events"]}) == len(index["events"]), "duplicate event id across files"
    index["counts"]["extended_procedural"] = len(events)
    index["total_events"] = len(index["events"])
    if "balance_files" in index:
        index["balance_files"] = [n for n in index["balance_files"] if n != OUT_FILE]
    with open(index_path, "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, indent=2)
    print(f"Wrote {len(events)} procedural templates to {OUT_FILE}; run scripts/rebalance_events.py next.")


if __name__ == "__main__":
    main()
