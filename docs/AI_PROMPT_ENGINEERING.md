# Iron Millennium — On-Device AI Prompt Engineering & Grammar Specification

> **버전**: v1.0.0  
> **대상 플랫폼**: Android Native (Offline On-Device AI)  
> **대상 모델**: Qwen 2.5 0.5B Instruct (초경량/고속), Gemma 2 2B / Llama 3.2 1B Instruct (표준/내러티브)  
> **엔진 프레임워크**: llama.cpp (Android C++ NDK), Google MediaPipe GenAI LLM API  
> **준수 규격**: [DATA_SCHEMA.md](file:///home/ubuntu/iron-millennium/docs/DATA_SCHEMA.md), [GDD.md](file:///home/ubuntu/iron-millennium/docs/GDD.md), [ARCHITECTURE.md](file:///home/ubuntu/iron-millennium/docs/ARCHITECTURE.md)

---

## 1. 개요 및 온디바이스 SLM 구동 철학 (Overview & SLM Architecture)

### 1.1 모바일 온디바이스 SLM의 현실적 제약
*Iron Millennium*은 외부 클라우드 API 호출 및 서버 비용이 전혀 없는 **100% 오프라인 온디바이스 대전략 시뮬레이션**입니다. 모바일 하드웨어(스마트폰 NPU/GPU/CPU)에서 구동되는 0.5B~2B 파라미터 규모의 소형 언어 모델(SLM)은 다음과 같은 물리적 제약을 가집니다:

1. **엄격한 토큰 예산 (Token Budget)**:
   - 컨텍스트 윈도우가 길어질수록 KV 캐시 메모리 사용량과 시간당 연산량이 비례하여 급증합니다.
   - 시스템 프롬프트는 **400 토큰 이하**, 입력 상태 스냅샷은 **250 토큰 이하**, 생성 출력은 **600 토큰 이하**로 통제하여 전체 컨텍스트 길이를 1,500 토큰 이내로 유지해야 합니다.
2. **환각(Hallucination) 및 구문 오류 민감도**:
   - 0.5B~2B 급 모델은 복잡한 다중 지시문(Multiple Nested Instructions)을 수행할 때 JSON 닫는 괄호 누락, 따옴표 탈출 실패, 지정되지 않은 임의 필드 생성 등의 오류를 빈번히 일으킵니다.
   - 따라서 **GBNF(GGML BNF) 문법 제약(Grammar Sampling)**을 1차 방어선으로, **정규식 복구 파서(Regex Fallback Recovery)**를 2차 방어선으로 구축합니다.
3. **Hearts of Iron 풍의 정통 역사/지정학 톤앤매너**:
   - 게임의 몰입감을 극대화하기 위해 AI는 가벼운 챗봇 말투("안녕하세요!", "도움이 필요하신가요?")를 철저히 배제하고, **냉전 직후 2000년대 국가안보회의(NSC) 기밀 정보 보고서 및 전쟁사 총서** 수준의 건조하고 비장하며 권위 있는 어조를 유지합니다.

---

## 2. 월간 내러티브 생성 시스템 프롬프트 (Monthly Narrative System Prompt)

### 2.1 토큰 최적화 시스템 프롬프트 템플릿 (< 350 Tokens)
불필요한 미사여구를 제거하고 역할, 톤, 출력 JSON 제약, 인과관계 원칙만을 고밀도로 압축한 정본 프롬프트입니다.

```text
You are the Grand Strategy AI Game Master for 'Iron Millennium' (2000-2010 geopolitical simulation).
Generate monthly intelligence reports and historical crises based strictly on provided nation state data.

[Core Guidelines]
1. TONE: Serious, realistic, geopolitical, authoritative (Hearts of Iron / Declassified NSC Dossier style). Avoid conversational filler or enthusiasm.
2. CAUSALITY: Evaluate player previous turn orders realistically. Every action causes domestic or foreign butterfly effects (economic ripples, diplomatic pushback, military friction).
3. HARD REALISM: No magic breakthroughs. Modern military/industrial changes require years of R&D and capital. Reflect authentic 2000s historical context (Dot-com volatility, War on Terror, China's WTO entry, Subprime crisis).
4. SCHEMA: Output ONLY valid JSON matching TurnNarrativeReport schema. No markdown backticks, no explanations.

[JSON Schema Requirement]
{
  "world_news": "1-2 paragraphs of major international affairs impacting player",
  "previous_turn_evaluation": "Outcome and unintended consequences of previous player orders",
  "active_crises": [
    {
      "id": "crisis_unique_slug",
      "title": "Crisis Headline",
      "description": "2-3 sentences explaining immediate crisis and strategic dilemma",
      "category": "군사|외교|경제|정치|첩보|사회",
      "choices": [
        {
          "choice_id": "opt_1",
          "label": "Action label",
          "expected_impact": "1-sentence summary of long/short term consequence",
          "state_modifiers": {"stability_delta": 0, "money_delta": 0, "political_power_delta": 0}
        }
      ]
    }
  ],
  "suggested_actions": [{"category": "분야", "action_text": "단기 조치 권고"}]
}
```

### 2.2 입력 상태 스냅샷 압축 양식 (State Snapshot Compact Input)
장황한 원본 `NationState` JSON을 그대로 주입하면 입력 토큰이 1,000개를 초과합니다. 턴 전환 시 엔진은 핵심 지표와 최근 명령만을 선별한 압축 YAML/Compact 텍스트로 변환하여 프롬프트에 주입합니다 (~180 토큰).

```text
[CURRENT_STATE]
Turn: 2000-06 (Turn 6/120) | Nation: KOR (대한민국, 김대중)
Resources: Money=$84.2B (Net +$1.1B/mo) | PP=145 | Oil=65 | Steel=120 | Electronics=65
Econ: GDP_Growth=6.2% | Inflation=2.4% | Unemp=3.9% | Trade=+$1.4B
Mil: Army=28 div | Navy=7 flt | Air=12 wg | Spec=3 bde | Supply=82% | Cyber=Tier1
Dom: Stability=74% | Approval=66% | Opposition=36% | Focus=it_venture_and_chaebol_reform
Tech: Active="초고속 CDMA 무선망 확충 (80%, 잔여 1개월)"
Diplomacy: USA=+85 (Ally) | JPN=+60 | CHN=+45 | RUS=+40 | PRK=-65
Recent_Player_Order: "대북 4대 경협 합의 추진 및 현대아산 금강산 육로관광 사전 협의 착수"
```

---

## 3. 고품질 퓨샷 예시 (Few-Shot Exemplars)

본 예시들은 120턴 4막 구조의 핵심 분기점에서 모델이 생성해야 하는 이상적인 출력 데이터입니다. 세부 수치 변동(`state_modifiers`)은 게임 엔진의 밸런스 공식과 100% 호환됩니다.

### 3.1 [퓨샷 1] 제1막 (2000년 6월): 대한민국 남북정상회담 및 벤처 열풍

```json
{
  "world_news": "2000년 여름, 평양 순안공항에서 남북 정상이 사상 최초로 마주하며 한반도에 역사적인 해빙 무드가 조성되고 있습니다. 워싱턴 클린턴 행정부는 북미 대화 진전을 기대하며 신중한 지지를 표명했으나, 도쿄와 미 의회 내 보수 진영은 북한의 대량살상무기 검증 없는 유화책이라며 우려를 제기하고 있습니다. 한편 미국 나스닥 시장에서는 수익성이 검증되지 않은 닷컴 기술주들의 급락세가 이어지며 글로벌 금융시장의 유동성 긴축 경고음이 울리기 시작했습니다.",
  "previous_turn_evaluation": "지난달 단행된 '대북 4대 경협 합의 추진' 정책은 남북 간 군사적 긴장 완화에 즉각 기여하여 한반도 코리아 디스카운트를 일시적으로 완화했습니다. 그러나 보수 야당과 재향군인회는 국회 동의 없는 일방적 대북 유화 조치라며 강하게 반발해 국내 정치적 양극화가 심화되고 있습니다.",
  "active_crises": [
    {
      "id": "crisis_2000_sunan_summit_followup",
      "title": "6·15 공동선언 후속 대북 투자와 대북 송금 사법 리스크",
      "description": "평양 정상회담의 결실로 개성공단 개발과 철도 연결 프로젝트가 급물살을 타고 있습니다. 그러나 국가정보원과 현대그룹의 비밀 송금 정황이 야당 감찰망에 포착되었으며, 대북 경제지원의 투명성을 둘러싸고 정국이 격화되고 있습니다.",
      "category": "외교",
      "choices": [
        {
          "choice_id": "opt_summit_transparent",
          "label": "대북 송금 전모를 국회에 선제 공개하고 정면 돌파",
          "expected_impact": "단기 정국 혼란과 지지율 하락을 감내하고 장기적 정책 정당성 및 투명성 확보",
          "state_modifiers": {
            "stability_delta": -4,
            "money_delta": 0,
            "political_power_delta": -25
          }
        },
        {
          "choice_id": "opt_summit_economic_focus",
          "label": "개성공단 착공과 민간 경협 실무 합의를 최우선 속도전 집행",
          "expected_impact": "대외 신인도 제고 및 북한 비핵화 견인 토대 마련, 대신 국고 지출 증가",
          "state_modifiers": {
            "stability_delta": 2,
            "money_delta": -250000000,
            "political_power_delta": -10
          }
        },
        {
          "choice_id": "opt_summit_security_reciprocity",
          "label": "군사분계선 직통전화 개설 및 NLL 우발충돌 방지를 조건부 연계",
          "expected_impact": "보수층과 군부 지지 확보, 북한의 일시적 반발로 대화 창구 일시 냉각",
          "state_modifiers": {
            "stability_delta": 5,
            "money_delta": 0,
            "political_power_delta": 15
          }
        },
        {
          "choice_id": "opt_summit_international_guarantee",
          "label": "한미일 3국 대북조율그룹(TCOG)을 통한 국제적 다자 보증 추진",
          "expected_impact": "동맹 공조 강화로 안보 리스크 분산, 독자적 대북 협상 재량 축소",
          "state_modifiers": {
            "stability_delta": 3,
            "money_delta": -50000000,
            "political_power_delta": 5
          }
        }
      ]
    }
  ],
  "suggested_actions": [
    {
      "category": "경제",
      "action_text": "나스닥 닷컴 거품 붕괴에 대비해 국내 벤처 자금 회수 점검 및 외환보유고 방어선 강화"
    },
    {
      "category": "군사",
      "action_text": "서해 해상 완충구역 내 해군 참수리 고속정 편대의 작전 예규 재점검"
    }
  ]
}
```

---

### 3.2 [퓨샷 2] 제2막 (2003년 4월): 미국 바그다드 함락과 전후 수렁

```json
{
  "world_news": "연합군이 바그다드 중심부 페르도스 광장에 진입하며 사담 후세인 동상이 철거되었습니다. 주요 전투는 종결 단계에 접어들었으나, 대량살상무기(WMD) 수색은 명확한 물증을 확보하지 못한 채 난항을 겪고 있습니다. 유엔 안전보장이사회에서는 프랑스와 러시아가 전후 이라크 통치 권한을 유엔으로 이양할 것을 강력히 촉구하고 있으며, 중동 전역의 반미 여론 고조와 함께 국제 유가는 배럴당 35달러 선을 위협하고 있습니다.",
  "previous_turn_evaluation": "지난달 의회를 통과한 '전비 긴급 추가경정예산 790억 달러 편성'으로 미군의 초기 화력 투사와 병참선 확보는 완벽히 수행되었습니다. 그러나 비군사적 민생 복지 예산 삭감으로 인해 노동계의 반발이 거세지고 연방 재정 적자가 가파르게 확대되기 시작했습니다.",
  "active_crises": [
    {
      "id": "crisis_2003_iraq_civil_administration",
      "title": "바그다드 치안 공백과 바트당 해체(De-Ba'athification)의 딜레마",
      "description": "연합군 임시행정처(CPA)는 사담 후세인 정권의 핵심 부역자 척결을 위해 이라크 군경과 바트당 관료 전원 해체를 건의했습니다. 그러나 40만 명에 달하는 무장 군인들이 하루아침에 실직할 경우 통제 불능의 무장 반군 세력으로 유입될 위험이 극도로 높습니다.",
      "category": "군사",
      "choices": [
        {
          "choice_id": "opt_cpa_purge_all",
          "label": "바트당 및 군경 전면 해체 강행 (철저한 탈후세인화)",
          "expected_impact": "강경 네오콘 지지층 결집, 그러나 이라크 전역에 수니파 게릴라 반군 확산 위험 폭증",
          "state_modifiers": {
            "stability_delta": -6,
            "money_delta": -1200000000,
            "political_power_delta": 10
          }
        },
        {
          "choice_id": "opt_cpa_reintegrate_officers",
          "label": "기술 관료 및 하급 군경의 선별적 사면과 조기 경찰력 재통합",
          "expected_impact": "치안 공백 조기 수습 및 전비 절감, 국내 강경파로부터 유화책이라는 비난 직면",
          "state_modifiers": {
            "stability_delta": 4,
            "money_delta": -400000000,
            "political_power_delta": -15
          }
        },
        {
          "choice_id": "opt_cpa_multinational_peacekeeping",
          "label": "나토(NATO) 및 우방국에 전후 치안 유지군 파견 전면 요청",
          "expected_impact": "미군 사상자 부담 분산, 대신 전후 재건 이권에 대한 우방국 지분 분배 불가피",
          "state_modifiers": {
            "stability_delta": 2,
            "money_delta": -200000000,
            "political_power_delta": -5
          }
        }
      ]
    }
  ],
  "suggested_actions": [
    {
      "category": "첩보",
      "action_text": "이라크-시리아 국경 간 외국인 무장 지하디스트 침투로 차단 공작 개시"
    },
    {
      "category": "외교",
      "action_text": "영국 토니 블레어 총리와의 비밀 회담을 통해 다자간 전후 복구 기금 결의안 사전 조율"
    }
  ]
}
```

---

### 3.3 [퓨샷 3] 제3막 (2008년 9월): 중국 월가발 금융위기 충격과 4조 위안 부양책

```json
{
  "world_news": "미국 투자은행 리먼 브라더스가 파산보호를 신청하면서 글로벌 금융 시스템이 1929년 대공황 이후 최대의 마비 상태에 직면했습니다. 뉴욕과 런던의 신용 경색은 즉각 유럽과 아시아 신흥국으로 전이되고 있으며, 글로벌 무역 물동량이 급감하고 원자재 가격이 곤두박질치고 있습니다. 성공적으로 베이징 올림픽을 마무리한 중국 지도부는 미국발 수출 쇼크가 광둥성과 저장성의 연안 수출 제조업 지대를 강타할 것을 직시하고 긴급 비상대책 회의를 소집했습니다.",
  "previous_turn_evaluation": "지난 분기 단행된 '외환보유고 다변화 및 국유 상업은행 자본 확충' 정책 덕분에 서방 금융기관 부실 파생상품에 대한 직접 노출은 최소화되었습니다. 그러나 글로벌 바이어들의 수주 취소로 인해 동남 연안 공장 지대에서 조업 중단과 농민공 해고가 급증하고 있습니다.",
  "active_crises": [
    {
      "id": "crisis_2008_china_stimulus_dilemma",
      "title": "수출 절벽 대응: 대규모 국가 주도 인프라 부양책의 명암",
      "description": "국가발전개혁위원회(NDRC)는 경제 성장률 8% 마지노선(保八) 사수를 위해 4조 위안(약 5,800억 달러) 규모의 고속철도, 도로, 전력망 경기부양 패키지를 제안했습니다. 이는 성장률 방어에는 확실하지만, 지방정부의 그림자 금융 부채와 산업 과잉 공급을 유발할 위험을 내포합니다.",
      "category": "경제",
      "choices": [
        {
          "choice_id": "opt_stimulus_massive_infra",
          "label": "4조 위안 전액 승인 및 전국 고속철·송전망 대역사 착공",
          "expected_impact": "GDP 성장률 급반등 및 고용 흡수, 중장기 지방 부채 및 국유기업 비효율 누적",
          "state_modifiers": {
            "stability_delta": 8,
            "money_delta": -2500000000,
            "political_power_delta": 20
          }
        },
        {
          "choice_id": "opt_stimulus_balanced_consumption",
          "label": "농촌 가전하향(家電下鄕) 보조금 지급 및 내수 소비 중심으로 규모 축소 집행",
          "expected_impact": "부채 리스크 완화 및 소득 격차 해소, 단기 공장 가동률 저하 및 실업률 소폭 상승",
          "state_modifiers": {
            "stability_delta": 3,
            "money_delta": -900000000,
            "political_power_delta": -5
          }
        },
        {
          "choice_id": "opt_stimulus_global_ma",
          "label": "주가 폭락한 서방 에너지·광산 기업 및 첨단기술 자산 국외 인수 공세",
          "expected_impact": "핵심 전략 자원 선점 및 기술 도약, 서방 국가들의 안보 투자 심사 강화 및 마찰",
          "state_modifiers": {
            "stability_delta": 1,
            "money_delta": -1800000000,
            "political_power_delta": 10
          }
        },
        {
          "choice_id": "opt_stimulus_market_adjustment",
          "label": "한계 중소 수출기업 구조조정 유도 및 첨단 녹색·IT 산업으로 체질 전환",
          "expected_impact": "산업 고도화 달성, 단기적 사회 불안정 및 연안 지역 노동쟁의 빈발 감내",
          "state_modifiers": {
            "stability_delta": -7,
            "money_delta": -300000000,
            "political_power_delta": -15
          }
        }
      ]
    }
  ],
  "suggested_actions": [
    {
      "category": "정치",
      "action_text": "귀향 농민공 대상 긴급 재취업 훈련 프로그램 가동으로 도시 불안정 요인 선제 차단"
    },
    {
      "category": "외교",
      "action_text": "G20 긴급 정상회의 개최를 계기로 위안화 무역 결제 및 IMF 특별인출권(SDR) 발언권 확대 추진"
    }
  ]
}
```

---

## 4. GBNF 문법 명세 (llama.cpp Grammar Specification)

온디바이스 llama.cpp 추론 시 모델이 단 1바이트라도 JSON 구문을 이탈하지 못하도록 강제하는 정식 GBNF 명세입니다. 파일명은 `turn_report.gbnf`로 패키징됩니다.

### 4.1 `turn_report.gbnf` 전체 명세

```ebnf
# ==============================================================================
# Iron Millennium — TurnNarrativeReport GBNF Grammar Specification
# Compatible with llama.cpp grammar-constrained decoding
# ==============================================================================

root ::= "{" ws "\"world_news\":" ws string "," ws "\"previous_turn_evaluation\":" ws string "," ws "\"active_crises\":" ws crises_array "," ws "\"suggested_actions\":" ws actions_array ws "}"

# --- Crises List Definition ---
crises_array ::= "[" ws (crisis ("," ws crisis)*)? ws "]"

crisis ::= "{" ws "\"id\":" ws string "," ws "\"title\":" ws string "," ws "\"description\":" ws string "," ws "\"category\":" ws category_enum "," ws "\"choices\":" ws choices_array ws "}"

category_enum ::= "\"군사\"" | "\"외교\"" | "\"경제\"" | "\"정치\"" | "\"첩보\"" | "\"사회\""

# --- Choices List Definition (3 to 4 choices) ---
choices_array ::= "[" ws choice ("," ws choice) ("," ws choice) ("," ws choice)? ws "]"

choice ::= "{" ws "\"choice_id\":" ws string "," ws "\"label\":" ws string "," ws "\"expected_impact\":" ws string ("," ws "\"state_modifiers\":" ws state_modifiers)? ws "}"

state_modifiers ::= "{" ws (
    modifier_pair ("," ws modifier_pair)*
)? ws "}"

modifier_pair ::= 
    ("\"stability_delta\":" ws integer) |
    ("\"money_delta\":" ws number) |
    ("\"political_power_delta\":" ws integer)

# --- Suggested Actions ---
actions_array ::= "[" ws (action_item ("," ws action_item)*)? ws "]"

action_item ::= "{" ws "\"category\":" ws string "," ws "\"action_text\":" ws string ws "}"

# --- Basic Primitives ---
string ::= "\"" ([^"\\\x00-\x1F] | escape)* "\""
escape ::= "\\" (["\\/bfnrt] | "u" [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F])

integer ::= "-"? [0-9]+
number  ::= "-"? [0-9]+ ("." [0-9]+)? ([eE] [+-]? [0-9]+)?

ws ::= [ \t\n\r]*
```

### 4.2 GBNF 적용 시의 모바일 최적화 규칙
1. **Choice 수량 강제**: `choices_array` 룰에서 최소 2개가 아닌 `choice ("," ws choice) ("," ws choice)`를 적용하여 **최소 3개, 최대 4개**의 전략적 선택지가 생성되도록 토큰 레벨에서 통제합니다.
2. **카테고리 Enum 강제**: `category_enum`을 한국어 6대 분야로 한정하여 다른 임의 텍스트 생성을 차단합니다.
3. **CPU 오버헤드 주의점**: GBNF 샘플러는 매 토큰 생성 시 어휘 사전(Vocabulary) 확률 마스크를 계산합니다. 모바일에서는 어휘가 큰 Gemma(256k)보다 Qwen(151k)에서 더 가볍게 작동하므로, 저전력 코어 점유율을 줄이기 위해 단순한 구조의 룰셋을 유지합니다.

---

## 5. 정규식 기반 폴백 복구 파서 (Regex Fallback Recovery Parser)

MediaPipe GenAI 프레임워크나 일부 경량 런타임은 GBNF 제약 샘플링을 기본 지원하지 않거나, 배터리 절약 모드에서 문법 검사기가 꺼질 수 있습니다. 또한 0.5B 모델이 턴 도중 컨텍스트 한계나 발열 스로틀링으로 출력을 조기 종료(Truncation)할 경우, JSON이 중간에 끊기게 됩니다.

아래는 비정형 또는 손상된 AI 출력에서 핵심 내러티브 데이터를 안전하게 구출해내는 **프로덕션 레벨 Kotlin 구현체**입니다.

### 5.1 Kotlin 구현체 (`JsonGuardFallbackParser.kt`)

```kotlin
package com.ironmillennium.core.ai

import com.ironmillennium.core.model.TurnNarrativeReport
import com.ironmillennium.core.model.ActiveCrisis
import com.ironmillennium.core.model.CrisisChoice
import com.ironmillennium.core.model.StateModifiers
import com.ironmillennium.core.model.SuggestedAction
import org.json.JSONArray
import org.json.JSONObject
import java.util.regex.Pattern

object JsonGuardFallbackParser {

    private val MARKDOWN_CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```")
    private val WORLD_NEWS_PATTERN = Pattern.compile("\"world_news\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val PREV_EVAL_PATTERN = Pattern.compile("\"previous_turn_evaluation\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val CRISIS_BLOCK_PATTERN = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"description\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"category\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"choices\"\\s*:\\s*\\[([\\s\\S]*?)\\]\\s*\\}")
    private val CHOICE_ITEM_PATTERN = Pattern.compile("\\{\\s*\"choice_id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"label\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"expected_impact\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"(?:[\\s\\S]*?\"state_modifiers\"\\s*:\\s*\\{([\\s\\S]*?)\\})?\\s*\\}")

    /**
     * 메인 파싱 진입점.
     * 1단계: 온전한 JSON 파싱 시도
     * 2단계: 마크다운 래핑 탈피 후 재시도
     * 3단계: 정규식 필드별 구출 및 불완전 괄호 자동 보정(Healing)
     */
    fun parseOrRecover(rawOutput: String, fallbackReport: TurnNarrativeReport): TurnNarrativeReport {
        val sanitized = stripMarkdown(rawOutput).trim()

        // 1차 표준 파서 시도
        try {
            return parseStrictJson(sanitized)
        } catch (_: Exception) {
            // 표준 파싱 실패 시 복구 파이프라인 진행
        }

        // 2차 정규식 기반 구출 시도
        return try {
            recoverViaRegex(sanitized, fallbackReport)
        } catch (e: Exception) {
            // 완전 파괴 시 기본 사전 생성(Pre-baked) 리포트 안전 반환
            fallbackReport
        }
    }

    private fun stripMarkdown(input: String): String {
        val matcher = MARKDOWN_CODE_BLOCK_PATTERN.matcher(input)
        return if (matcher.find()) matcher.group(1) ?: input else input
    }

    private fun parseStrictJson(jsonStr: String): TurnNarrativeReport {
        val obj = JSONObject(jsonStr)
        val worldNews = obj.getString("world_news")
        val prevEval = obj.getString("previous_turn_evaluation")

        val crises = mutableListOf<ActiveCrisis>()
        val crisesArray = obj.getJSONArray("active_crises")
        for (i in 0 until crisesArray.length()) {
            val cObj = crisesArray.getJSONObject(i)
            val choices = mutableListOf<CrisisChoice>()
            val choicesArr = cObj.getJSONArray("choices")
            for (j in 0 until choicesArr.length()) {
                val chObj = choicesArr.getJSONObject(j)
                val modifiers = if (chObj.has("state_modifiers")) {
                    val mObj = chObj.getJSONObject("state_modifiers")
                    StateModifiers(
                        stabilityDelta = mObj.optInt("stability_delta", 0),
                        moneyDelta = mObj.optDouble("money_delta", 0.0),
                        politicalPowerDelta = mObj.optInt("political_power_delta", 0)
                    )
                } else null

                choices.add(
                    CrisisChoice(
                        choiceId = chObj.getString("choice_id"),
                        label = chObj.getString("label"),
                        expectedImpact = chObj.getString("expected_impact"),
                        stateModifiers = modifiers
                    )
                )
            }
            crises.add(
                ActiveCrisis(
                    id = cObj.getString("id"),
                    title = cObj.getString("title"),
                    description = cObj.getString("description"),
                    category = cObj.getString("category"),
                    choices = choices
                )
            )
        }

        val suggested = mutableListOf<SuggestedAction>()
        if (obj.has("suggested_actions")) {
            val sArr = obj.getJSONArray("suggested_actions")
            for (i in 0 until sArr.length()) {
                val sObj = sArr.getJSONObject(i)
                suggested.add(
                    SuggestedAction(
                        category = sObj.optString("category", "일반"),
                        actionText = sObj.optString("action_text", "")
                    )
                )
            }
        }

        return TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            activeCrises = crises,
            suggestedActions = suggested
        )
    }

    private fun recoverViaRegex(raw: String, fallback: TurnNarrativeReport): TurnNarrativeReport {
        // 1. world_news 구출
        val newsMatcher = WORLD_NEWS_PATTERN.matcher(raw)
        val worldNews = if (newsMatcher.find()) unescapeJsonString(newsMatcher.group(1)) else fallback.worldNews

        // 2. previous_turn_evaluation 구출
        val evalMatcher = PREV_EVAL_PATTERN.matcher(raw)
        val prevEval = if (evalMatcher.find()) unescapeJsonString(evalMatcher.group(1)) else fallback.previousTurnEvaluation

        // 3. active_crises 구출
        val crises = mutableListOf<ActiveCrisis>()
        val crisisMatcher = CRISIS_BLOCK_PATTERN.matcher(raw)
        while (crisisMatcher.find()) {
            val id = crisisMatcher.group(1) ?: "crisis_salvaged"
            val title = unescapeJsonString(crisisMatcher.group(2) ?: "정세 긴급 현안")
            val desc = unescapeJsonString(crisisMatcher.group(3) ?: "현장 보고가 집계 중입니다.")
            val cat = crisisMatcher.group(4) ?: "정치"
            val rawChoices = crisisMatcher.group(5) ?: ""

            val choices = mutableListOf<CrisisChoice>()
            val choiceMatcher = CHOICE_ITEM_PATTERN.matcher(rawChoices)
            while (choiceMatcher.find()) {
                val cId = choiceMatcher.group(1) ?: "opt_default"
                val label = unescapeJsonString(choiceMatcher.group(2) ?: "현상 유지")
                val impact = unescapeJsonString(choiceMatcher.group(3) ?: "추가 사태를 관망합니다.")
                val rawMods = choiceMatcher.group(4)

                val mods = parseModifiersFromRaw(rawMods)
                choices.add(CrisisChoice(cId, label, impact, mods))
            }

            if (choices.isNotEmpty()) {
                crises.add(ActiveCrisis(id, title, desc, cat, choices))
            }
        }

        val finalCrises = if (crises.isNotEmpty()) crises else fallback.activeCrises

        return TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            activeCrises = finalCrises,
            suggestedActions = fallback.suggestedActions
        )
    }

    private fun parseModifiersFromRaw(rawMods: String?): StateModifiers? {
        if (rawMods.isNullOrBlank()) return null
        return try {
            val stab = extractNumber("\"stability_delta\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt() ?: 0
            val money = extractNumber("\"money_delta\"\\s*:\\s*(-?[\\d\\.]+)", rawMods)?.toDouble() ?: 0.0
            val pp = extractNumber("\"political_power_delta\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt() ?: 0
            StateModifiers(stab, money, pp)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractNumber(patternStr: String, text: String): String? {
        val p = Pattern.compile(patternStr)
        val m = p.matcher(text)
        return if (m.find()) m.group(1) else null
    }

    private fun unescapeJsonString(s: String?): String {
        if (s == null) return ""
        return s.replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }
}
```

---

## 6. 플레이어 자유 텍스트 명령 해석기 & 현실성 필터 (Command Interpreter & Realism Filter)

*Iron Millennium*에서는 정형화된 선택지 외에도 플레이어가 콘솔에 직접 국정 지시사항을 자연어 텍스트로 하달할 수 있습니다. 

### 6.1 2단계 검증 파이프라인 (Two-Tier Validation Architecture)
비현실적인 치트(예: "1달 안에 스텔스 전투기 100대 생산해라", "북한에 핵폭탄 투하")를 방어하기 위해 **규칙 기반 선제 필터(Heuristic Blocker)**와 **SLM 의도 해석기(Intent Interpreter)**를 연계합니다.

```mermaid
graph TD
    UserText["플레이어 자유 명령 입력<br/>('스텔스기 100대 즉시 생산')"] --> Tier1{"1단계: 결정론적 규칙 검증<br/>(자원, 테크 티어, 국제조약)"}
    
    Tier1 -- "기술 미해금 / 자원 완전 결핍" --> AutoAdapt["선제적 변환 룰 적용<br/>(장기 연구 프로젝트 큐로 전환)"]
    Tier1 -- "물리적 불가/헌법 위배" --> HardReject["즉시 기각 & 수석비서관 경고 보고"]
    Tier1 -- "검증 통과 또는 모호한 문맥" --> Tier2["2단계: SLM 현실성 필터 프롬프트"]
    
    Tier2 --> ModelEval["SLM 의도 분석 및 행정적 정제"]
    ModelEval --> DecisionKind{처분 결정}
    
    DecisionKind -- APPROVED --> ExecDirect["즉시 반영 (국고/정치력 차감 + 효과 큐)"]
    DecisionKind -- ADAPTED_PROJECT --> ExecProject["다년도 연구개발(R&D)/획득 사업 전환"]
    DecisionKind -- REJECTED_IMPOSSIBLE --> FeedbackReject["장관 보고서 형태로 현실적 기각 통보"]
    DecisionKind -- COUNTER_EFFECT --> ExecBackfire["무리한 강행 (치명적 반작용 발생)"]
```

---

### 6.2 현실성 필터 4대 처리 유형 (Disposition Rules)

| 처분 유형 | 판정 기준 | 게임 엔진 처리 | 플레이어 대상 보고 (내러티브) |
| :--- | :--- | :--- | :--- |
| **`APPROVED_DIRECT`** | 현재 국력과 예산, 기술 수준에서 1~3개월 내 즉각 집행 가능한 현실적 행정 명령 | 정치력(PP)과 국고(Money) 차감 후 즉각 수치/태세 변경 | "국방부와 기획예산처가 대통령 지시사항을 접수하여 부대 이동 및 보급 편성을 완료했습니다." |
| **`ADAPTED_PROJECT`** | 장기적으로 가능하나 즉각 완성은 불가능한 거대 프로젝트 (예: 신형 무기 도입, 고속철망 구축) | 즉시 배치를 기각하고 **다년도 R&D 및 연차 예산 프로젝트**로 자동 변환 | "국방과학연구소(ADD) 보고: 현 기술력으로 즉시 양산은 불가하나, 5개년 탐색개발 프로젝트(KF-X)로 전환하여 착수합니다." |
| **`REJECTED_IMPOSSIBLE`** | 물리법칙, 헌법, 국제 조약(NPT 등), 당시 시대상(2000년대 기술 부재)에 비추어 완전 불가능한 명령 | 수치 변동 없음 (정치력 5만 소모 - 정책 검토 낭비) | "외교안보수석 경고: 본 조치는 NPT 위반 및 미국의 즉각적 경제 제재를 촉발하므로 내각 회의에서 전원 만장일치 부결되었습니다." |
| **`COUNTER_EFFECT`** | 비현실적이고 극단적이나 지도자가 강제로 밀어붙일 수는 있는 폭거 (예: 계엄령 선포, 중앙은행 폐지) | 명령 자체는 강행 처리되나 **안정도/지지율 급락 및 대규모 폭동, 동맹 단절** 발생 | "내무부 및 군부 반발: 무리한 명령 집행으로 인해 전국적 총파업이 발생하고 국가 신용등급이 강등되었습니다." |

---

### 6.3 명령 해석기 전용 시스템 프롬프트 (< 250 Tokens)

```text
You are the Executive Cabinet & Reality Filter for 'Iron Millennium'.
Translate the Head of State's free-text command into realistic government policy.

[Realism Laws]
1. Time & Physics: High-tech military platforms (stealth fighters, nuclear subs, carriers) take 5-15 years of R&D and billions of dollars. They CANNOT be built in months.
2. Geopolitics & Treaties: Rogue actions (unprovoked nuclear breakout, attacking allies) trigger immediate international sanctions and isolation.
3. Bureaucracy: Transform grandiose unrealistic orders into authentic historical multi-stage programs (ADAPTED_PROJECT) or reject them with ministerial advisory (REJECTED_IMPOSSIBLE).

[Output Schema: JSON ONLY]
{
  "disposition": "APPROVED_DIRECT|ADAPTED_PROJECT|REJECTED_IMPOSSIBLE|COUNTER_EFFECT",
  "minister_title": "기획예산처 장관|국방부 장관|외교통상부 장관|국가정보원장",
  "official_report": "Realistic ministerial briefing explaining why and how this order is handled",
  "project_conversion": {
    "project_name": "Name of adapted multi-year project or null",
    "duration_months": 0,
    "monthly_cost": 0,
    "required_tech_tier": 1
  },
  "immediate_modifiers": {
    "stability_delta": 0,
    "money_delta": 0,
    "political_power_delta": -15
  }
}
```

---

### 6.4 명령 해석기 퓨샷 예시 (Command Interpreter Exemplars)

#### 예시 A: 비현실적 무기 도입 명령의 현실적 R&D 사업 변환 (`ADAPTED_PROJECT`)
* **플레이어 입력**: `"스텔스 전투기 100대 당장 생산해서 실전 배치해라."`
* **모델 해석 출력**:
```json
{
  "disposition": "ADAPTED_PROJECT",
  "minister_title": "국방부 장관 및 방위사업청 기획단",
  "official_report": "각하, 현재 대한민국 항공산업은 초음속 훈련기(T-50) 개발 단계에 머물러 있어 5세대 스텔스 전투기를 즉각 독자 양산하는 것은 물리적으로 불가능합니다. 또한 미 국무부는 핵심 항전 장비의 해외 직수출을 강력히 제한하고 있습니다. 본 명령을 '차세대 한국형 전투기(KF-X) 8개년 탐색개발 및 해외 기술협력 추진 사업'으로 재편하여 연차적 R&D로 집행하겠습니다.",
  "project_conversion": {
    "project_name": "KF-X 차세대 전투기 장기 개발 계획",
    "duration_months": 72,
    "monthly_cost": 45000000,
    "required_tech_tier": 2
  },
  "immediate_modifiers": {
    "stability_delta": 0,
    "money_delta": -100000000,
    "political_power_delta": -20
  }
}
```

#### 예시 B: 국제 조약 위반 및 자살적 극단 명령의 단호한 기각 (`REJECTED_IMPOSSIBLE`)
* **플레이어 입력**: `"원자력 발전소의 플루토늄을 전량 회수해서 3개월 안에 전술핵 50발을 제조하라."`
* **모델 해석 출력**:
```json
{
  "disposition": "REJECTED_IMPOSSIBLE",
  "minister_title": "외교통상부 장관 및 국가정보원장 합동 보고",
  "official_report": "각하, 영변 및 국내 원전 사찰을 담당하는 IAEA 사찰단이 상주 중인 상황에서 비밀 재처리는 2주 이내에 100% 발각됩니다. 발각 즉시 한미원자력협정 파기, 주한미군 철수 검토, 유엔 안보리의 전면 대미 무역 제재가 발동되어 원유 수입이 전면 차단되고 국가 부도에 직면하게 됩니다. 헌법 및 국가안보상 본 명령은 집행할 수 없으며 전면 재고를 간곡히 진언합니다.",
  "project_conversion": null,
  "immediate_modifiers": {
    "stability_delta": -2,
    "money_delta": 0,
    "political_power_delta": -50
  }
}
```

#### 예시 C: 무리한 대중영합적 경제 명령 강행과 부작용 집행 (`COUNTER_EFFECT`)
* **플레이어 입력**: `"법인세를 0%로 전면 폐지하고 모든 국민에게 매달 100만 원씩 기본소득을 지급하라."`
* **모델 해석 출력**:
```json
{
  "disposition": "COUNTER_EFFECT",
  "minister_title": "재정경제부 장관 비상 보고",
  "official_report": "각하의 긴급 명령에 따라 조세 감면 법안과 기본소득 행정명령을 강행 발동했습니다. 그러나 세입 기반이 완전히 붕괴한 상태에서 천문학적인 재정 적자가 발생하여 국채 금리가 폭등하고 원화 가치가 일주일 만에 35% 폭락했습니다. 무디스와 S&P는 국가 신용등급을 즉각 투기등급(Junk)으로 3단계 강등 조치했습니다.",
  "project_conversion": null,
  "immediate_modifiers": {
    "stability_delta": -18,
    "money_delta": -4500000000,
    "political_power_delta": -40
  }
}
```

#### 예시 D: 합리적 인프라 투자 명령의 즉각 승인 집행 (`APPROVED_DIRECT`)
* **플레이어 입력**: `"전국 주요 대도시를 잇는 초고속 광케이블망 구축 사업에 정부 매칭 펀드를 긴급 투입하라."`
* **모델 해석 출력**:
```json
{
  "disposition": "APPROVED_DIRECT",
  "minister_title": "정보통신부 장관",
  "official_report": "각하의 혜안에 감사드립니다. 통신 3사 및 벤처 기업들과의 매칭 펀드 조성을 즉시 완료했습니다. 향후 6개월에 걸쳐 전국 백본망 대역폭이 10배 확대되며, IT 벤처 창업과 전자상거래 활성화로 연간 경제성장률에 긍정적인 파급효과가 기대됩니다.",
  "project_conversion": {
    "project_name": "전국 초고속 광대역 인터넷 인프라 조기 확충",
    "duration_months": 6,
    "monthly_cost": 25000000,
    "required_tech_tier": 1
  },
  "immediate_modifiers": {
    "stability_delta": 3,
    "money_delta": -150000000,
    "political_power_delta": -15
  }
}
```

---

## 7. 안드로이드 모바일 최적화 및 벤치마크 가이드 (Mobile SLM Optimization)

### 7.1 대상 모델별 모바일 벤치마크 지표

| 지표 | Qwen 2.5 0.5B Instruct (Q4_K_M) | Gemma 2 2B Instruct (Q4_K_M) |
| :--- | :--- | :--- |
| **GGUF 파일 크기** | ~390 MB | ~1.65 GB |
| **추론 메모리 (RAM)** | ~580 MB (KV Cache 2048 포함) | ~1.95 GB |
| **TTFT (초기 지연시간)** | Snapdragon 8 Gen 2 기준 **120ms** | Snapdragon 8 Gen 2 기준 **450ms** |
| **생성 속도 (TPS)** | **42 ~ 55 tokens/sec** | **14 ~ 22 tokens/sec** |
| **500토큰 생성 총 시간** | **약 10.5초** | **약 28.5초** |
| **배터리 소모 (120턴 완주)** | 완주 시 총 배터리 약 4~6% 소모 | 완주 시 총 배터리 약 12~15% 소모 |
| **권장 용도** | 보급형 기기 기본 모드, 백그라운드 선행 생성 | 플래그십 기기, 중요 역사 분기점 서술 특화 |

---

### 7.2 백그라운드 프리제너레이션 큐 (Pre-generation Queue) 프로토콜
*Iron Millennium*의 목표 턴당 템포는 **60~75초**입니다. 만약 턴 종료 버튼을 누른 후 10~25초 동안 로딩 인디케이터가 돈다면 대전략 게임의 호흡이 끊어집니다. 

따라서 코루틴 백그라운드 워커를 통해 **"0ms 체감 레이턴시"**를 구현합니다:

```
[플레이어 타임라인]
0초 ----------------- 25초 ----------------- 50초 ----------------- 65초 [턴 종료 클릭]
│                     │                      │                     │
├─ 브리핑 리포트 숙독 ─┼─ 위기 모달 선택지 고심 ─┼─ 국정 명령 조율 ─────┼─ 즉시 다음 턴 전환 (0ms!)
│                     │                      │                     │
▼                     ▼                      ▼                     ▼
[백그라운드 AI 워커]
턴 시작 즉시          A/B 분기 예측          다음 턴 리포트        선행 생성 결과 인출
작업 시작             프리제너레이션 시작     생성 완료 & 메모리 캐시
```

1. **분기 예측 선행 생성**: 플레이어가 돌발 위기 모달을 열면, 가장 선택 확률이 높은 1번/2번 선택지의 결과를 가정한 다음 턴 리포트 2건을 백그라운드 스레드(`Dispatchers.Default`)에서 미리 추론합니다.
2. **선택 일치 시 0ms 인출**: 플레이어가 해당 선택지를 클릭하고 턴을 종료하면, 이미 완료된 JSON이 캐시에서 즉시 렌더링됩니다.
3. **선택 불일치 시 Fallback DB 즉시 전환**: 예측하지 못한 자유 텍스트 명령이 입력된 경우, 2초 이내 경량 파싱을 수행하고 지연이 길어지면 Room DB의 사전 생성된 역사 이벤트 팩(Pre-baked Pack)을 우선 화면에 띄워 끊김 없는 플레이를 보장합니다.

---

### 7.3 컨텍스트 다이어트: 델타 압축 프로토콜 (Delta Compression)
120턴(10년) 게임이 진행되더라도 AI 컨텍스트에 120개월 치의 히스토리를 누적하지 않습니다.
- **히스토리 압축**: 직전 3턴의 선택 결과 요약(총 80단어) + 현재 수치 스냅샷만을 유지합니다.
- **장기 기억 주입**: 국가의 중대한 체제 변화(예: "2002년 한미동맹 파기", "2005년 IMF 조기상환 완료")는 `NationState.key_historical_flags` 배열에 1줄짜리 태그로 등록하여 필요할 때만 1~2개 선별 주입합니다.
- 이 규칙을 통해 1턴부터 120턴 완결 시점까지 **입력 프롬프트 크기는 항상 400 토큰 이하로 영구 고정**됩니다.
