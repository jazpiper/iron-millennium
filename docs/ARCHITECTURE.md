# Iron Millennium — System Architecture Document

> **버전**: v1.0.0  
> **대상 플랫폼**: Android 10+ (API Level 29+), Target SDK 34+  
> **핵심 언어/도구**: Kotlin, Jetpack Compose, Coroutines/Flow, Google MediaPipe GenAI / llama.cpp, Google Gemini API

---

## 1. 아키텍처 핵심 원칙 (Architectural Principles)

```
+-------------------------------------------------------------------+
|               1. 분리와 안전 (Separation of Concerns)              |
|   숫자와 룰(자원, 전투, GDP)은 코드가, 이야기와 돌발은 AI가 쓴다. |
+-------------------------------------------------------------------+
|               2. 100% 오프라인 구동성 (Offline First)             |
|  비행기 모드에서도 온디바이스 SLM 및 사전생성 이벤트로 완벽 동작.  |
+-------------------------------------------------------------------+
|               3. 0ms 레이턴시 경험 (Background Queue)              |
|     플레이어가 생각하는 동안 다음 이벤트는 백그라운드에서 완성.     |
+-------------------------------------------------------------------+
```

---

## 2. 전체 시스템 구조도 (System Topology)

```mermaid
graph TB
    subgraph UI_Layer ["Presentation Layer (Jetpack Compose)"]
        DashboardScreen["국가 대시보드 화면<br/>(자원, 지표, 군사력 게이지)"]
        ReportScreen["월간 기밀 브리핑 화면<br/>(뉴스 헤드라인 & 지난 턴 성과)"]
        EventModal["돌발 위기 모달<br/>(A/B/C 선택지 & 자유 지시문 입력)"]
        CommandScreen["국정 명령 콘솔<br/>(장관 보고 & 정책 집행)"]
    end

    subgraph Domain_Engine ["Core Simulation Engine (Deterministic)"]
        TurnManager["턴 오케스트레이터 (1턴 = 1개월)"]
        EconomicMath["경제/자원 연산기 (GDP, 세수, 자원수급)"]
        MilitaryResolver["군사/전투 판정기 (보급, 전술 상성)"]
        TechTreeManager["연구/기술 트리 관리자"]
        EventQueue["이벤트 큐 & 히스토리 트래커"]
    end

    subgraph AI_Layer ["AI Game Master (Narrative & Crisis Engine)"]
        AIManager["AI Router (온디바이스 / 클라우드 하이브리드)"]
        PromptBuilder["프롬프트 조립기 (상태 요약 + Few-shot)"]
        JsonGuard["JSON 정합성 파서 & Fallback 복구기"]
        
        subgraph Engine_Providers ["엔진 공급자"]
            MediaPipeSLM["On-Device SLM (MediaPipe / Gemma 2B, Qwen 0.5B)"]
            CloudUltra["Cloud LLM (Gemini 1.5 Pro / Ultra)"]
            PrebakedPack["Pre-baked History Pack (Ultra로 사전생성된 DB)"]
        end
    end

    subgraph Storage_Layer ["Data & Persistence Layer"]
        RoomDB[("Room Database<br/>- Save Games<br/>- 500+ Historical Events<br/>- Tech Tree")]
        Prefs[("DataStore<br/>- Settings & AI Model Preference")]
    end

    UI_Layer --> Domain_Engine
    Domain_Engine --> Storage_Layer
    Domain_Engine <--> AI_Layer
    AIManager --> MediaPipeSLM
    AIManager --> CloudUltra
    AIManager --> PrebakedPack
```

---

## 3. 모듈별 상세 설계

### 3.1 로컬 결정론적 시뮬레이션 엔진 (`:core:engine`)
LLM의 고질적 문제인 **숫자 계산 실수 및 상태 기억 상실(Hallucination)**을 근본적으로 차단하기 위해, 모든 상태 수치는 Kotlin 코드 안에서 수학적으로 계산된다.

1. **경제 수식**:
   $$\Delta \text{Money} = (\text{TaxRate} \times \text{GDP}) - \text{MilitaryMaintenance} - \text{RD\_Spend} + \text{TradeBalance}$$
2. **보급 패널티**:
   $$\text{CombatEfficiency} = \text{BaseEfficiency} \times \left( \frac{\text{SupplyLevel}}{100} \right) \times (\text{OilStock} > 0 ? 1.0 : 0.4)$$
3. **안정도 변동**:
   $$\Delta \text{Stability} = \text{PolicyFactor} - (2 \times \text{UnemploymentFactor}) - \text{ScandalPenalty}$$

### 3.2 AI 내러티브 및 이벤트 파이프라인 (`:core:ai`)

AI는 **"상태를 바꾸는 주체"**가 아니라 **"상태에 의미를 부여하고, 새로운 선택지를 제시하는 서술자"** 역할을 맡는다.

```mermaid
sequenceDiagram
    participant Engine as 시뮬레이션 엔진
    participant AI as AIManager
    participant LLM as SLM (On-device)
    participant UI as 플레이어 UI

    Note over Engine: 2000년 3월 턴 시작
    Engine->>AI: generateMonthlyReport(stateSnapshot)
    AI->>LLM: 프롬프트 (JSON 형식 강제 + 이전 턴 플레이어 액션)
    LLM-->>AI: 정형화된 JSON 반환 (뉴스, 지난달 결과, 1개 돌발 이벤트)
    alt JSON 파싱 성공
        AI-->>Engine: StructuredTurnReport
    else JSON 깨짐
        AI->>AI: Regex 구출 시도 -> 실패 시 Prebaked DB에서 대체 이벤트 인출
        AI-->>Engine: FallbackTurnReport
    end
    Engine->>UI: 화면 렌더링
```

### 3.3 백그라운드 프리제너레이션 큐 (Pre-generation Queue)
- 플레이어가 모달을 읽거나 UI를 조작하는 동안, 코루틴 백그라운드 워커가 **"다음 턴에 일어날 수 있는 서브 이벤트 2개"**를 미리 추론하여 메모리 큐에 대기시킨다.
- 플레이어가 [턴 종료] 버튼을 눌렀을 때, 대기 중이던 결과가 있으면 **체감 지연 시간은 0ms**가 된다.

---

## 4. 모델 운용 전략 (Model Strategy)

| 모드 | 사용 엔진 | 필요 리소스 | 특징 |
| :--- | :--- | :--- | :--- |
| **모드 A (초경량 오프라인)** | Qwen 2.5 0.5B (GGUF Q4) | RAM ~600MB | 초당 30~50토큰. 배터리 소모 극소화, 완벽한 포맷 준수. |
| **모드 B (표준 온디바이스)** | Gemma 2 2B / Llama 3.2 1B | RAM ~1.5GB | 풍부한 문학적 묘사와 복잡한 국제정세 서술 가능. |
| **모드 C (클라우드 하이엔드)** | Gemini Ultra / Flash | API 네트워크 필요 | 극도로 치밀한 지정학적 추론과 방대한 대체역사 서사 전개. |
| **모드 D (노-AI 제로 리소스)** | Pre-baked DB Only | 0 MB 추가 메모리 | AI 연산 없이 사전 빌드된 500여 개 역사 이벤트로 100% 정통 시뮬레이션 구동. |

---

## 5. 안드로이드 프로젝트 패키지 구조

```
iron-millennium/
├── docs/                      # 프로젝트 설계 및 데이터 명세 문서
│   ├── GDD.md
│   ├── ARCHITECTURE.md
│   └── DATA_SCHEMA.md
├── app/                       # 안드로이드 앱 메인 진입점 및 테마 설정
├── core/
│   ├── model/                 # 불변 데이터 모델 (NationState, Event, Order 등)
│   ├── engine/                # 수치 계산 엔진, 턴 매니저, 규칙 집행기
│   ├── ai/                    # LLM 인터페이스, 프롬프트 빌더, 파서
│   │   ├── ondevice/          # MediaPipe / llama.cpp 추론기
│   │   ├── cloud/             # Gemini API 클라이언트
│   │   └── prompt/            # 턴 리포트 및 이벤트 생성 프롬프트
│   └── database/              # Room DB (시나리오, 저장 데이터, 사전 생성 이벤트)
└── feature/
    ├── dashboard/             # 메인 국가 상태 대시보드
    ├── report/                # 월간 정세 기밀 보고서 뷰
    ├── event/                 # 돌발 이벤트 팝업 및 선택지 처리
    └── command/               # 정책/군사/외교/연구 명령 콘솔
```
