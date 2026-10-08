# Iron Millennium — Data Schema & Contract Specification

> **버전**: v1.0.0  
> **형식**: JSON Schema 및 Kotlin Data Class 매핑 명세

---

## 1. 국가 상태 스키마 (`NationState`)

게임 엔진이 내부적으로 보관하고 관리하는 단일 진실 공급원(Single Source of Truth)입니다.

```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "title": "NationState",
  "type": "object",
  "required": [
    "turn",
    "player_nation",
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
      "required": ["year", "month"],
      "properties": {
        "year": { "type": "integer", "minimum": 2000 },
        "month": { "type": "integer", "minimum": 1, "maximum": 12 }
      }
    },
    "player_nation": {
      "type": "object",
      "required": ["id", "name", "leader", "ideology"],
      "properties": {
        "id": { "type": "string", "example": "KOR" },
        "name": { "type": "string", "example": "대한민국" },
        "leader": { "type": "string", "example": "김대중" },
        "ideology": { "type": "string", "enum": ["민주주의", "권위주의", "공산주의", "군사정권"] }
      }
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
      "required": ["gdp_growth", "inflation", "unemployment", "trade_balance"],
      "properties": {
        "gdp_growth": { "type": "number", "description": "전년 대비 GDP 성장률 (%)" },
        "inflation": { "type": "number", "description": "물가상승률 (%)" },
        "unemployment": { "type": "number", "description": "실업률 (%)" },
        "trade_balance": { "type": "number", "description": "월간 무역 수지 (USD)" }
      }
    },
    "military": {
      "type": "object",
      "required": ["army_divisions", "navy_fleets", "air_wings", "special_forces", "cyber_capacity", "supply_level"],
      "properties": {
        "army_divisions": { "type": "integer", "description": "육군 사단 수" },
        "navy_fleets": { "type": "integer", "description": "기동 전단/함대 수" },
        "air_wings": { "type": "integer", "description": "전투비행단 수" },
        "special_forces": { "type": "integer", "description": "특수작전 여단 수" },
        "cyber_capacity": { "type": "integer", "minimum": 1, "maximum": 5, "description": "사이버전 역량 티어" },
        "supply_level": { "type": "integer", "minimum": 0, "maximum": 100, "description": "군 보급/준비태세 (%)" }
      }
    },
    "domestic": {
      "type": "object",
      "required": ["stability", "public_opinion", "policy_focus", "opposition_strength"],
      "properties": {
        "stability": { "type": "integer", "minimum": 0, "maximum": 100, "description": "국가 안정도 (%)" },
        "public_opinion": { "type": "integer", "minimum": 0, "maximum": 100, "description": "국정 지지율 (%)" },
        "policy_focus": { "type": "string", "description": "현재 국정 운영 집중 과제" },
        "opposition_strength": { "type": "integer", "minimum": 0, "maximum": 100, "description": "야당/반대세력 강도 (%)" }
      }
    },
    "tech": {
      "type": "object",
      "properties": {
        "tier": { "type": "integer", "minimum": 1, "maximum": 4 },
        "active_projects": {
          "type": "array",
          "items": {
            "type": "object",
            "properties": {
              "id": { "type": "string" },
              "name": { "type": "string" },
              "progress": { "type": "integer", "minimum": 0, "maximum": 100 },
              "remaining_months": { "type": "integer" }
            }
          }
        },
        "unlocked": { "type": "array", "items": { "type": "string" } }
      }
    },
    "intelligence": {
      "type": "object",
      "properties": {
        "tier": { "type": "integer", "minimum": 1, "maximum": 5 },
        "active_operations": {
          "type": "array",
          "items": {
            "type": "object",
            "properties": {
              "id": { "type": "string" },
              "target_country": { "type": "string" },
              "operation_type": { "type": "string" },
              "risk_level": { "type": "string" }
            }
          }
        }
      }
    },
    "diplomacy": {
      "type": "object",
      "properties": {
        "allies": { "type": "array", "items": { "type": "string" } },
        "enemies": { "type": "array", "items": { "type": "string" } },
        "relations": {
          "type": "object",
          "additionalProperties": { "type": "integer", "minimum": -100, "maximum": 100 }
        }
      }
    }
  }
}
```

---

## 2. AI 월간 브리핑 & 이벤트 스키마 (`TurnNarrativeReport`)

매 턴 AI Game Master가 생성하여 반환해야 하는 JSON 규격입니다.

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
      "description": "세계 주요 사건 및 플레이어 국가에 미치는 영향을 서술한 1~2문단 브리핑"
    },
    "previous_turn_evaluation": {
      "type": "string",
      "description": "지난달 플레이어 명령의 집행 결과 및 의외의 나비효과 서술"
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
          "choices": {
            "type": "array",
            "items": {
              "type": "object",
              "required": ["choice_id", "label", "expected_impact"],
              "properties": {
                "choice_id": { "type": "string" },
                "label": { "type": "string", "description": "선택지 문구" },
                "expected_impact": { "type": "string", "description": "예상되는 단기/장기 영향 요약" },
                "state_modifiers": {
                  "type": "object",
                  "description": "엔진에 반영할 수치 증감치 (선택적)",
                  "properties": {
                    "stability_delta": { "type": "integer" },
                    "money_delta": { "type": "number" },
                    "political_power_delta": { "type": "integer" }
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

## 3. 대한민국 (2000년 1월) 초기 데이터 예시

```json
{
  "turn": { "year": 2000, "month": 1 },
  "player_nation": {
    "id": "KOR",
    "name": "대한민국",
    "leader": "김대중",
    "ideology": "민주주의"
  },
  "resources": {
    "manpower": 5200,
    "steel": 120,
    "oil": 65,
    "rare_earth": 15,
    "electronics": 60,
    "money": 85000000000,
    "political_power": 120
  },
  "economy": {
    "gdp_growth": 5.4,
    "inflation": 2.8,
    "unemployment": 4.1,
    "trade_balance": 12000000000
  },
  "military": {
    "army_divisions": 28,
    "navy_fleets": 7,
    "air_wings": 12,
    "special_forces": 3,
    "cyber_capacity": 1,
    "supply_level": 80
  },
  "domestic": {
    "stability": 75,
    "public_opinion": 68,
    "policy_focus": "it_venture_and_chaebol_reform",
    "opposition_strength": 35
  },
  "tech": {
    "tier": 1,
    "active_projects": [
      {
        "id": "tech_cdma_infra",
        "name": "전국 초고속 CDMA 무선망 확충",
        "progress": 40,
        "remaining_months": 5
      }
    ],
    "unlocked": ["기본 정밀가공", "초기 반도체 D램 생산라인"]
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
    }
  }
}
```
