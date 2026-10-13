# Iron Millennium — Data Schema & Contract Specification

> **문서 버전**: v2.0.0 (Synchronized Overhaul)  
> **기준 일자**: 2026-10-08  
> **형식 규격**: JSON Schema (Draft-07) & Kotlin `@Serializable` Data Class Contract  
> **연계 규격**: [`docs/GDD.md`](GDD.md), [`docs/SIMULATION_FORMULAS.md`](SIMULATION_FORMULAS.md), [`docs/AI_PROMPT_ENGINEERING.md`](AI_PROMPT_ENGINEERING.md), [`docs/DATABASE_SCHEMA.md`](DATABASE_SCHEMA.md), [`docs/HISTORICAL_SCENARIOS_2003_2009.md`](HISTORICAL_SCENARIOS_2003_2009.md)

---

## 1. 개요 및 데이터 아키텍처 원칙 (Data Architecture Principles)

본 문서는 *Iron Millennium*의 결정론적 시뮬레이션 엔진(`:core:engine`), 온디바이스 SLM 내러티브 파이프라인(`:core:ai`), SQLite/Room 영속성 계층(`:core:database`), 그리고 지하 지휘 벙커 HUD(`:ui`) 간의 **단일 진실 공급원(Single Source of Truth, SSOT)** 데이터 계약입니다.

1. **상태 불변성과 정합성 (Deterministic State Integrity)**:
   - `NationState`는 매 턴 월간 틱(Monthly Tick) 종료 시 Kotlin 순수 함수에 의해 산출되는 엄격한 상태 스냅샷입니다.
   - 방어준비태세(`defcon`), 국가 위기 지수(`tension_index`), 전비 준비태세(`military_readiness`), 글로벌 나비효과 플래그(`event_flags`), 내각 5대 장관 성향(`cabinet`)이 완전하게 포함됩니다.
2. **SLM 입출력 완벽 동기화 (LLM Schema & GBNF Synchronization)**:
   - AI Game Master가 생성하는 `TurnNarrativeReport`는 `turn_report_v2.gbnf` 문법 제약과 100% 일치합니다.
   - 5대 퍼스널리티 한줄 논평(`minister_quip`), 막후 외교 배신 경보(`betrayal_alert`), 임계 돌파 블랙스완 플래그(`is_black_swan`)가 명세에 반영되어 있습니다.
3. **선택지 델타 손실 방지 (Lossless State Modifiers)**:
   - 역사적 시나리오 및 AI 위기에서 선택한 결과가 군사 준비태세(`military_readiness_delta`), 사상자(`casualty_count`), 후속 플래그(`event_flags`), 외교 관계도 증감(`diplomacy_relation_delta`), 전략 자원 증감(`resource_deltas`)에 누락 없이 전달됩니다.
   - `data/events`의 선택지 수치(`stability_delta`, `opinion_delta`, `opposition_delta`)와 선택지 순서는 `scripts/events/build_all.py`로 만든 뒤 `scripts/rebalance_events.py`로 조정한 값입니다(BALANCE_PLAN B2). 이벤트를 다시 생성하면 이 스크립트를 다시 돌려야 합니다. 스크립트는 적용한 리비전을 `index.json`의 `balance_revision`에, 적용한 파일 목록을 `balance_files`에 적는다. 그래서 다시 돌려도 바뀌는 것이 없고, 새로 생긴 파일만 따로 변환한다.
4. **이벤트 재등장과 절차형 위기 (EXTENDED_RULE_PLAN §3.2, A4)**:
   - 이벤트 최상위의 선택 필드 `recurrence`: `{"cooldown_turns": 정수, "extended_only": 불리언}`. 코드에서는 `EventRecurrence(cooldownTurns, extendedOnly)`이고, SQLite에서는 `precondition_expression` JSON의 `recurrence` 키로 보존된다.
   - 연장 구간(`SessionPhase.EXTENDED`)에서 날짜·국가 조건이 없는 조건부 이벤트는 마지막으로 해결한 턴부터 `cooldown_turns`(필드가 없으면 24)가 지나면 다시 나온다. 날짜 이벤트와 국가 고유 이벤트는 다시 나오지 않는다. `extended_only: true`인 이벤트는 120턴 캠페인에 나오지 않는다.
   - 마지막 해결 턴은 `session_extras_json`의 `eventLastResolved`(`{이벤트 id: 턴}`)에 저장한다. 이 키가 없는 옛 저장은 기록이 없는 것으로 보고 해결된 조건부 이벤트를 바로 다시 낼 수 있다.
   - 절차형 위기 33종은 `data/events/events_extended_procedural.json`에 있다(`scripts/events/extended_procedural_builder.py`가 만들고 `rebalance_events.py`가 B2 규칙으로 조정). 돈은 `money_delta` 대신 `money_gdp_share`(연간 GDP 대비 비율)로 적는다. 위기를 고를 때 그 나라 GDP를 곱해 100만 달러 단위로 반올림한 `money_delta`로 바꾸고, 난이도 배율은 그 다음에 건다.
   - 연장 구간 전용 트리거 플래그: `phase_extended`(연장 구간 매 턴), `state_unemployment_high`(실업률 ≥ 자연실업률 + 1pp), `state_treasury_low`(국고 < GDP의 2%), `state_opposition_high`(야당 압력 ≥ 15), `state_power_struggle`(비민주 체제가 권력 투쟁 임계 미만, 템플릿 `event_proc_pol_power_struggle`). 뒤의 네 플래그는 캠페인에서도 계산하지만 이 플래그를 요구하는 이벤트가 연장 전용 템플릿뿐이라 캠페인 선택은 바뀌지 않는다.

---

## 2. 국가 상태 JSON 스키마 (`NationState`)

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "title": "NationState",
  "type": "object",
  "required": [
    "turn",
    "player_nation",
    "defcon",
    "tension_index",
    "event_flags",
    "resources",
    "economy",
    "military",
    "domestic",
    "tech",
    "intelligence",
    "diplomacy"
  ],
  "properties": {
    "turn": {
      "type": "object",
      "required": ["year", "month", "turn_number"],
      "properties": {
        "year": { "type": "integer", "minimum": 2000, "maximum": 2009 },
        "month": { "type": "integer", "minimum": 1, "maximum": 12 },
        "turn_number": { "type": "integer", "minimum": 1, "maximum": 120, "description": "누적 턴 수 (1~120)" }
      }
    },
    "player_nation": {
      "type": "object",
      "required": ["id", "name", "leader"],
      "properties": {
        "id": { "type": "string", "example": "KOR" },
        "name": { "type": "string", "example": "대한민국" },
        "leader": { "type": "string", "example": "김대중" },
        "government": { "type": "string", "enum": ["DEMOCRACY", "AUTHORITARIAN", "ONE_PARTY", "MILITARY"], "default": "DEMOCRACY" }
      }
    },
    "defcon": {
      "type": "integer",
      "minimum": 1,
      "maximum": 5,
      "description": "국가 방어준비태세 등급 (5: 평시 그린, 4: 정상, 3: 앰버 경계, 2: 비상 레드, 1: 전면전/핵 위기)"
    },
    "tension_index": {
      "type": "number",
      "minimum": 0.0,
      "maximum": 100.0,
      "description": "국가 총체적 긴장 지수 (0~100)"
    },
    "event_flags": {
      "type": "array",
      "items": { "type": "string" },
      "description": "현재 활성화된 글로벌 나비효과 및 연대기 이벤트 플래그 목록"
    },
    "resources": {
      "type": "object",
      "required": ["manpower", "steel", "oil", "rare_earth", "electronics", "money", "political_power"],
      "properties": {
        "manpower": { "type": "integer", "description": "가용 예비 인력 (천 명 단위)" },
        "steel": { "type": "integer", "description": "철강 비축량/생산지수" },
        "oil": { "type": "integer", "description": "전략 비축유 지수" },
        "rare_earth": { "type": "integer", "description": "희토류/핵심광물 지수" },
        "electronics": { "type": "integer", "description": "반도체/전자부품 지수" },
        "money": { "type": "number", "description": "국고 잔고 (USD 단위)" },
        "political_power": { "type": "integer", "minimum": 0, "description": "정치력 (PP)" }
      }
    },
    "economy": {
      "type": "object",
      "required": ["gdp", "gdp_growth", "inflation", "unemployment", "trade_balance", "debt_to_gdp"],
      "properties": {
        "gdp": { "type": "number", "description": "명목 GDP (십억 USD 단위)" },
        "gdp_growth": { "type": "number", "description": "월간 GDP 성장률 (%)" },
        "inflation": { "type": "number", "description": "물가상승률 (%)" },
        "unemployment": { "type": "number", "description": "실업률 (%)" },
        "trade_balance": { "type": "number", "description": "월간 무역 수지 (USD 단위)" },
        "trade_exposure": { "type": "number", "minimum": 0.5, "maximum": 1.3, "description": "선택. 세계 경제 충격 배율 = clamp(√(2008 무역 개방도/0.6), 0.5, 1.3), 없으면 1.0 (SIMULATION_FORMULAS.md §2.1)" },
        "oil_self_sufficiency": { "type": "number", "minimum": 0, "description": "선택. 2000년 원유 생산/소비 비율. 국내 석유 생산 = 이 값 × T1 석유 수요(1 초과면 순수출국), 없으면 0 (SIMULATION_FORMULAS.md §3.1)" },
        "debt_to_gdp": { "type": "number", "description": "GDP 대비 국가 채무 비율 (%)" }
      }
    },
    "military": {
      "type": "object",
      "required": ["army_divisions", "navy_fleets", "air_wings", "special_forces", "cyber_capacity", "supply_level", "military_readiness"],
      "properties": {
        "army_divisions": { "type": "integer", "description": "육군 사단 수" },
        "navy_fleets": { "type": "integer", "description": "기동 전단/함대 수" },
        "air_wings": { "type": "integer", "description": "전투비행단 수" },
        "special_forces": { "type": "integer", "description": "특수작전 여단 수" },
        "cyber_capacity": { "type": "integer", "minimum": 1, "maximum": 5, "description": "사이버전 역량 티어 (1~5)" },
        "supply_level": { "type": "integer", "minimum": 0, "maximum": 100, "description": "군수 보급선 상태 (%)" },
        "military_readiness": { "type": "integer", "minimum": 0, "maximum": 100, "description": "전군 전투 준비태세 지수 (%)" }
      }
    },
    "domestic": {
      "type": "object",
      "required": ["stability", "public_opinion", "policy_focus", "opposition_strength", "cabinet"],
      "properties": {
        "stability": { "type": "integer", "minimum": 0, "maximum": 100, "description": "국가 안정도 (%)" },
        "public_opinion": { "type": "integer", "minimum": 0, "maximum": 100, "description": "국정 지지율 (%)" },
        "policy_focus": { "type": "string", "description": "현재 국정 운영 집중 과제" },
        "opposition_strength": { "type": "integer", "minimum": 0, "maximum": 100, "description": "야당/반대세력 강도 (%)" },
        "cabinet": {
          "type": "array",
          "description": "5대 핵심 부처 장관 배열",
          "items": {
            "type": "object",
            "required": ["id", "name", "role", "loyalty", "persona_seed", "faction", "dissent_level"],
            "properties": {
              "id": { "type": "string", "example": "min_defense_01" },
              "name": { "type": "string", "example": "조성태" },
              "role": { "type": "string", "enum": ["국방부 장관", "재정경제부 장관", "외교통상부 장관", "국가정보원장", "과학기술부 장관"] },
              "loyalty": { "type": "integer", "minimum": 0, "maximum": 100, "description": "장관 충성도 (%)" },
              "persona_seed": { 
                "type": "string", 
                "enum": ["[SEED:P1_CYNIC]", "[SEED:P2_HAWK]", "[SEED:P3_DIPLOMAT]", "[SEED:P4_RADICAL]", "[SEED:P5_GAMBLER]"] 
              },
              "faction": { "type": "string", "description": "소속 정파/출신 성향" },
              "dissent_level": { "type": "integer", "minimum": 0, "maximum": 100, "description": "불만/항명 위험도 (%)" }
            }
          }
        }
      }
    },
    "tech": {
      "type": "object",
      "required": ["tier", "research_slots_unlocked", "active_projects", "unlocked"],
      "properties": {
        "tier": { "type": "integer", "minimum": 1, "maximum": 4 },
        "research_slots_unlocked": { "type": "integer", "minimum": 1, "maximum": 3 },
        "active_projects": {
          "type": "array",
          "items": {
            "type": "object",
            "required": ["id", "name", "progress", "remaining_months", "is_accelerated"],
            "properties": {
              "id": { "type": "string" },
              "name": { "type": "string" },
              "progress": { "type": "integer", "minimum": 0, "maximum": 100 },
              "remaining_months": { "type": "integer" },
              "is_accelerated": { "type": "boolean", "description": "Crash Program 가속 여부" }
            }
          }
        },
        "unlocked": { "type": "array", "items": { "type": "string" } }
      }
    },
    "intelligence": {
      "type": "object",
      "required": ["tier", "active_operations"],
      "properties": {
        "tier": { "type": "integer", "minimum": 1, "maximum": 5 },
        "active_operations": {
          "type": "array",
          "items": {
            "type": "object",
            "required": ["id", "target_country", "operation_type", "risk_level"],
            "properties": {
              "id": { "type": "string" },
              "target_country": { "type": "string" },
              "operation_type": { "type": "string" },
              "risk_level": { 
                "type": "string",
                "enum": ["LOW", "MODERATE", "HIGH", "CRITICAL"],
                "description": "작전 발각 위험도 등급"
              }
            }
          }
        }
      }
    },
    "diplomacy": {
      "type": "object",
      "required": ["allies", "enemies", "relations", "betrayal_risk"],
      "properties": {
        "allies": { "type": "array", "items": { "type": "string" } },
        "enemies": { "type": "array", "items": { "type": "string" } },
        "relations": {
          "type": "object",
          "additionalProperties": { "type": "integer", "minimum": -100, "maximum": 100 }
        },
        "betrayal_risk": {
          "type": "object",
          "additionalProperties": { "type": "number", "minimum": 0.0, "maximum": 100.0 },
          "description": "국가별 배신 위험 지수 (BHI, 0~100)"
        },
        "treaties": {
          "type": "array",
          "items": { "type": "string" },
          "description": "체결된 상호방위/FTA/군축 조약 식별자 목록 (docs/WORLD_AI_DIPLOMACY_INTEL.md)"
        },
        "trust": {
          "type": "object",
          "additionalProperties": { "type": "integer", "minimum": 0, "maximum": 100 },
          "description": "국가별 상호 신뢰도/신용 등급 (0~100)"
        },
        "intel_network": {
          "type": "object",
          "additionalProperties": { "type": "integer", "minimum": 0, "maximum": 100 },
          "description": "대상국 내 구축된 첩보 침투망 지수 (0~100%)"
        }
      }
    }
  }
}
```

**체제 `player_nation.government`** (POLITICS_PLAN P1). 예전 표시용 문자열 `ideology`를 대신한다. 엔진은 `Government` enum으로 읽고(값이 없거나 모르는 값이면 `DEMOCRACY`), 화면·저장 메타데이터에는 한국어 이름(민주주의/권위주의/일당제/군정)을 쓴다. 저장 파일은 `domestic_json.government`에 넣고, 이 키가 없는 예전 저장은 국가 데이터의 시작 체제로 읽는다. `index.json`의 각 국가 항목에도 같은 필드가 있으며 NPC 주요국의 이념 친화도 계산에 쓰인다. 2000년 1월 기준 시작 체제는 다음과 같다.

| 국가 | 체제 | 근거 |
|---|---|---|
| KOR·USA·JPN·DEU·GBR·FRA·IND | `DEMOCRACY` | 정기 경쟁 선거와 평화적 정권 교체가 자리 잡은 의회·대통령제 민주국가 |
| BRA | `DEMOCRACY` | 1985년 민정 이양 뒤 1994·1998년 직선 대선을 치른 민주국가 |
| CHN | `ONE_PARTY` | 공산당 단일 집권, 지도부는 당내 승계로 교체 |
| RUS | `AUTHORITARIAN` | 선거는 있으나 1999.12 옐친 사임 뒤 푸틴 대행이 후계로 지명돼 집권, 권력 집중 진행 |

---

## 3. 월간 AI 브리핑 및 위기 스키마 (`TurnNarrativeReport`)

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "title": "TurnNarrativeReport",
  "type": "object",
  "required": [
    "world_news",
    "previous_turn_evaluation",
    "active_crises",
    "suggested_actions"
  ],
  "properties": {
    "world_news": {
      "type": "string",
      "description": "세계 주요 정세 브리핑 (1문단)"
    },
    "previous_turn_evaluation": {
      "type": "string",
      "description": "지난 턴 플레이어 명령의 집행 결과 및 반작용 나비효과"
    },
    "betrayal_alert": {
      "type": "string",
      "description": "BHI > 75 도달 시 감청된 동맹국의 막후 배신/밀실 야합 경보 (선택적)"
    },
    "active_crises": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["id", "title", "description", "category", "choices"],
        "properties": {
          "id": { "type": "string" },
          "title": { "type": "string" },
          "description": { "type": "string" },
          "category": { "type": "string", "enum": ["군사", "외교", "경제", "정치", "첩보", "사회"] },
          "image_asset_path": {
            "type": "string",
            "description": "16:9 정찰/현장 일러스트 파일 경로 (예: assets/events/y2k_aftermath.webp, docs/CONTENT_PLAN.md)"
          },
          "image_fallback_key": {
            "type": "string",
            "enum": [
              "fallback_military",
              "fallback_economy",
              "fallback_diplomacy",
              "fallback_domestic",
              "fallback_intel",
              "fallback_disaster",
              "fallback_tech"
            ],
            "description": "전용 일러스트 부재 시 표시할 7대 범용 폴백 키"
          },
          "sfx_cue": {
            "type": "string",
            "description": "위기 팝업 시 재생할 사운드 식별자 (alert_klaxon, radar_ping, radio_chirp 등)"
          },
          "is_black_swan": { 
            "type": "boolean", 
            "description": "4단계 임계 돌파 시스템 블랙스완 비상 위기 여부 (선택적)" 
          },
          "choices": {
            "type": "array",
            "minItems": 3,
            "maxItems": 4,
            "items": {
              "type": "object",
              "required": ["choice_id", "label", "expected_impact", "state_modifiers"],
              "properties": {
                "choice_id": { "type": "string" },
                "label": { "type": "string", "description": "선택지 결단 텍스트" },
                "expected_impact": { "type": "string", "description": "예상되는 대내외 손익 요약" },
                "minister_quip": { 
                  "type": "string", 
                  "description": "퍼스널리티 시드에 따른 장관의 신랄한 한줄 논평 (선택적)" 
                },
                "state_modifiers": {
                  "type": "object",
                  "description": "결정론 엔진에 즉각 반영되는 수치 증감치",
                  "properties": {
                    "stability_delta": { "type": "integer", "description": "안정도 일시 변동치 (매달 25%씩 여론 쪽으로 되돌아감)" },
                    "opinion_delta": { "type": "integer", "description": "여론 변동치 (선택적, data/events 전용). 평균 회귀(k_O = 0.10) 때문에 효과가 약 10개월 남으므로 데이터 전체 평균은 약 0으로 둔다" },
                    "opposition_delta": { "type": "integer", "description": "야당 압력 누적값 변동치 (선택적, data/events 전용). 어려운 선택의 비용으로 +5~+15. 매달 5%씩 줄고 안정도를 월 0.05×누적값만큼 끌어내린다. 비용(+)은 정부 성향과 같은 쪽 선택이면 ×0.7, 반대쪽이면 ×1.3 (POLITICS_PLAN §5.3)" },
                    "power_struggle_turns": { "type": "integer", "description": "권력 투쟁 개월 수 (선택적, data/events 전용). 그동안 외교 행동은 한 달 1건, 플레이어 관계 변화는 절반" },
                    "money_delta": { "type": "number", "description": "국고 변동치 (USD)" },
                    "political_power_delta": { "type": "integer", "description": "정치력 변동치 (PP)" },
                    "military_readiness_delta": { "type": "integer", "description": "전비 준비태세 변동치 (%)" },
                    "casualty_count": { "type": "integer", "description": "발생 사상자 수" },
                    "event_flags": {
                      "type": "array",
                      "items": { "type": "string" },
                      "description": "선택 시 활성화될 나비효과 플래그 목록"
                    },
                    "diplomacy_relation_delta": {
                      "type": "object",
                      "additionalProperties": { "type": "integer" },
                      "description": "양자 관계도 변동 맵"
                    },
                    "resource_deltas": {
                      "type": "object",
                      "properties": {
                        "manpower": { "type": "integer" },
                        "steel": { "type": "integer" },
                        "oil": { "type": "integer" },
                        "rare_earth": { "type": "integer" },
                        "electronics": { "type": "integer" }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    "suggested_actions": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["category", "action_text"],
        "properties": {
          "category": { "type": "string" },
          "action_text": { "type": "string" }
        }
      }
    }
  }
}
```

---

## 4. Kotlin `@Serializable` 데이터 클래스 정본 계약

엔진(`:core:engine`), 직렬화(`kotlinx.serialization`), Room 저장소(`:core:database`) 간 완전한 타입 안전성을 보장하는 Kotlin 데이터 클래스 정의입니다.

```kotlin
package com.ironmillennium.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 국가의 단일 진실 공급원 (Single Source of Truth)
 */
@Serializable
data class NationState(
    @SerialName("turn") val turn: TurnSnapshot,
    @SerialName("player_nation") val playerNation: PlayerNation,
    @SerialName("defcon") val defcon: Int,
    @SerialName("tension_index") val tensionIndex: Double,
    @SerialName("event_flags") val eventFlags: List<String> = emptyList(),
    @SerialName("resources") val resources: ResourcesState,
    @SerialName("economy") val economy: EconomyState,
    @SerialName("military") val military: MilitaryState,
    @SerialName("domestic") val domestic: DomesticState,
    @SerialName("tech") val tech: TechState,
    @SerialName("intelligence") val intelligence: IntelligenceState,
    @SerialName("diplomacy") val diplomacy: DiplomacyState
)

@Serializable
data class TurnSnapshot(
    @SerialName("year") val year: Int,
    @SerialName("month") val month: Int,
    @SerialName("turn_number") val turnNumber: Int
)

@Serializable
data class PlayerNation(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("leader") val leader: String,
    @SerialName("government") val government: String = "DEMOCRACY" // Government enum name
)

@Serializable
data class ResourcesState(
    @SerialName("manpower") val manpower: Int,
    @SerialName("steel") val steel: Int,
    @SerialName("oil") val oil: Int,
    @SerialName("rare_earth") val rareEarth: Int,
    @SerialName("electronics") val electronics: Int,
    @SerialName("money") val money: Double,
    @SerialName("political_power") val politicalPower: Int
)

@Serializable
data class EconomyState(
    @SerialName("gdp") val gdp: Double,
    @SerialName("gdp_growth") val gdpGrowth: Double,
    @SerialName("inflation") val inflation: Double,
    @SerialName("unemployment") val unemployment: Double,
    @SerialName("trade_balance") val tradeBalance: Double,
    @SerialName("debt_to_gdp") val debtToGdp: Double
)

@Serializable
data class MilitaryState(
    @SerialName("army_divisions") val armyDivisions: Int,
    @SerialName("navy_fleets") val navyFleets: Int,
    @SerialName("air_wings") val airWings: Int,
    @SerialName("special_forces") val specialForces: Int,
    @SerialName("cyber_capacity") val cyberCapacity: Int,
    @SerialName("supply_level") val supplyLevel: Int,
    @SerialName("military_readiness") val militaryReadiness: Int
)

@Serializable
data class DomesticState(
    @SerialName("stability") val stability: Int,
    @SerialName("public_opinion") val publicOpinion: Int,
    @SerialName("policy_focus") val policyFocus: String,
    @SerialName("opposition_strength") val oppositionStrength: Int,
    @SerialName("cabinet") val cabinet: List<CabinetMinister> = emptyList()
)

@Serializable
data class CabinetMinister(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("role") val role: String,
    @SerialName("loyalty") val loyalty: Int,
    @SerialName("persona_seed") val personaSeed: String,
    @SerialName("faction") val faction: String,
    @SerialName("dissent_level") val dissentLevel: Int = 0
)

@Serializable
data class TechState(
    @SerialName("tier") val tier: Int,
    @SerialName("research_slots_unlocked") val researchSlotsUnlocked: Int,
    @SerialName("active_projects") val activeProjects: List<TechProject> = emptyList(),
    @SerialName("unlocked") val unlocked: List<String> = emptyList()
)

@Serializable
data class TechProject(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("progress") val progress: Int,
    @SerialName("remaining_months") val remainingMonths: Int,
    @SerialName("is_accelerated") val isAccelerated: Boolean = false
)

@Serializable
data class IntelligenceState(
    @SerialName("tier") val tier: Int,
    @SerialName("active_operations") val activeOperations: List<IntelligenceOperation> = emptyList()
)

@Serializable
data class IntelligenceOperation(
    @SerialName("id") val id: String,
    @SerialName("target_country") val targetCountry: String,
    @SerialName("operation_type") val operationType: String,
    @SerialName("risk_level") val riskLevel: String
)

@Serializable
data class DiplomacyState(
    @SerialName("allies") val allies: List<String> = emptyList(),
    @SerialName("enemies") val enemies: List<String> = emptyList(),
    @SerialName("relations") val relations: Map<String, Int> = emptyMap(),
    @SerialName("betrayal_risk") val betrayalRisk: Map<String, Double> = emptyMap()
)

// ==============================================================================
// SLM 월간 내러티브 리포트 모델 (turn_report_v2.gbnf 준수)
// ==============================================================================

@Serializable
data class TurnNarrativeReport(
    @SerialName("world_news") val worldNews: String,
    @SerialName("previous_turn_evaluation") val previousTurnEvaluation: String,
    @SerialName("betrayal_alert") val betrayalAlert: String? = null,
    @SerialName("active_crises") val activeCrises: List<ActiveCrisis> = emptyList(),
    @SerialName("suggested_actions") val suggestedActions: List<SuggestedAction> = emptyList()
)

@Serializable
data class ActiveCrisis(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String,
    @SerialName("category") val category: String,
    @SerialName("is_black_swan") val isBlackSwan: Boolean? = null,
    @SerialName("choices") val choices: List<CrisisChoice>
)

@Serializable
data class CrisisChoice(
    @SerialName("choice_id") val choiceId: String,
    @SerialName("label") val label: String,
    @SerialName("expected_impact") val expectedImpact: String,
    @SerialName("minister_quip") val ministerQuip: String? = null,
    @SerialName("state_modifiers") val stateModifiers: StateModifiers
)

@Serializable
data class StateModifiers(
    @SerialName("stability_delta") val stabilityDelta: Int? = null,
    @SerialName("money_delta") val moneyDelta: Double? = null,
    @SerialName("political_power_delta") val politicalPowerDelta: Int? = null,
    @SerialName("military_readiness_delta") val militaryReadinessDelta: Int? = null,
    @SerialName("casualty_count") val casualtyCount: Int? = null,
    @SerialName("event_flags") val eventFlags: List<String>? = null,
    @SerialName("diplomacy_relation_delta") val diplomacyRelationDelta: Map<String, Int>? = null,
    @SerialName("resource_deltas") val resourceDeltas: Map<String, Int>? = null
)

@Serializable
data class SuggestedAction(
    @SerialName("category") val category: String,
    @SerialName("action_text") val actionText: String
)
```

---

## 5. 대한민국 (KOR) 2000년 1월 (Turn 1) 초기 데이터 정본 예시

```json
{
  "turn": {
    "year": 2000,
    "month": 1,
    "turn_number": 1
  },
  "player_nation": {
    "id": "KOR",
    "name": "대한민국",
    "leader": "김대중",
    "government": "DEMOCRACY"
  },
  "defcon": 4,
  "tension_index": 28.5,
  "event_flags": [
    "flag_imf_workout_in_progress",
    "flag_venture_boom_active"
  ],
  "resources": {
    "manpower": 5200,
    "steel": 120,
    "oil": 65,
    "rare_earth": 15,
    "electronics": 60,
    "money": 85000000000.0,
    "political_power": 120
  },
  "economy": {
    "gdp": 570.0,
    "gdp_growth": 5.4,
    "inflation": 2.8,
    "unemployment": 4.1,
    "trade_balance": 1200000000.0,
    "debt_to_gdp": 18.5
  },
  "military": {
    "army_divisions": 28,
    "navy_fleets": 7,
    "air_wings": 12,
    "special_forces": 3,
    "cyber_capacity": 1,
    "supply_level": 80,
    "military_readiness": 85
  },
  "domestic": {
    "stability": 75,
    "public_opinion": 68,
    "policy_focus": "chaebol_reform_and_venture_boom",
    "opposition_strength": 35,
    "cabinet": [
      {
        "id": "min_def_kor",
        "name": "조성태",
        "role": "국방부 장관",
        "loyalty": 85,
        "persona_seed": "[SEED:P2_HAWK]",
        "faction": "육사 강경파",
        "dissent_level": 10
      },
      {
        "id": "min_fin_kor",
        "name": "이헌재",
        "role": "재정경제부 장관",
        "loyalty": 80,
        "persona_seed": "[SEED:P1_CYNIC]",
        "faction": "정통 경제관료",
        "dissent_level": 15
      },
      {
        "id": "min_for_kor",
        "name": "홍순영",
        "role": "외교통상부 장관",
        "loyalty": 90,
        "persona_seed": "[SEED:P3_DIPLOMAT]",
        "faction": "외무고시 정통파",
        "dissent_level": 5
      },
      {
        "id": "min_nis_kor",
        "name": "천용택",
        "role": "국가정보원장",
        "loyalty": 88,
        "persona_seed": "[SEED:P5_GAMBLER]",
        "faction": "대북 특임 정보라인",
        "dissent_level": 12
      },
      {
        "id": "min_sci_kor",
        "name": "서정욱",
        "role": "과학기술부 장관",
        "loyalty": 92,
        "persona_seed": "[SEED:P4_RADICAL]",
        "faction": "국책 R&D 혁신파",
        "dissent_level": 5
      }
    ]
  },
  "tech": {
    "tier": 1,
    "research_slots_unlocked": 1,
    "active_projects": [
      {
        "id": "tech_cdma_infra",
        "name": "전국 초고속 CDMA 무선망 확충",
        "progress": 40,
        "remaining_months": 5,
        "is_accelerated": false
      }
    ],
    "unlocked": [
      "tech_mat_t1_composite_armor",
      "tech_it_t1_gigabit_fiber"
    ]
  },
  "intelligence": {
    "tier": 1,
    "active_operations": []
  },
  "diplomacy": {
    "allies": ["USA"],
    "enemies": ["PRK"],
    "relations": {
      "USA": 85,
      "JPN": 60,
      "CHN": 45,
      "RUS": 40,
      "PRK": -75
    },
    "betrayal_risk": {
      "USA": 18.0,
      "JPN": 32.5,
      "CHN": 65.0,
      "RUS": 55.0,
      "PRK": 95.0
    },
    "treaties": [
      "treaty_mutual_defense_us_rok",
      "treaty_armistice_korean_war"
    ],
    "trust": {
      "USA": 90,
      "JPN": 65,
      "CHN": 40,
      "RUS": 45,
      "PRK": 10
    },
    "intel_network": {
      "USA": 35,
      "JPN": 40,
      "CHN": 25,
      "RUS": 20,
      "PRK": 60
    }
  }
}
```
