# Iron Millennium — System Architecture Document

> **버전**: v2.0.0 (Comprehensive Overhaul)  
> **기준 일자**: 2026-10-08  
> **대상 플랫폼**: Android 10+ (API Level 29+), Target SDK 34+  
> **핵심 언어/도구**: Kotlin 1.9+, Android C++17 NDK, Jetpack Compose, Coroutines/Flow, llama.cpp (GGUF / GBNF Grammar Sampling), LiteRT-LM (Gemma 4 E2B, GPU)  
> **준수 규격**: [GDD.md](GDD.md), [SIMULATION_FORMULAS.md](SIMULATION_FORMULAS.md), [AI_PROMPT_ENGINEERING.md](AI_PROMPT_ENGINEERING.md), [ONDEVICE_RUNTIME_SPEC.md](ONDEVICE_RUNTIME_SPEC.md), [DATA_SCHEMA.md](DATA_SCHEMA.md)

---

## 1. 아키텍처 핵심 원칙 (Architectural Principles)

```
+----------------------------------------------------------------------------------------------------+
| 1. 결정론적 분리와 안전 (Separation of Concerns: Deterministic Core vs Local SLM)                 |
|    - 숫자와 규칙(거시경제, 란체스터 전투, 자원 수급, 국채 금리)은 100% 결정론적 Kotlin 엔진이 계산.|
|    - 언어 모델(SLM)은 수치를 조작하지 않으며, 상황에 의미를 부여하고 극적 딜레마를 서술하는 역할만 수행. |
+----------------------------------------------------------------------------------------------------+
| 2. 오프라인 플레이 & Zero-Cost 불변성 (Offline Gameplay & Free On-Device Execution)                |
|    - 외부 클라우드 LLM API 호출 0건, 과금 위험 0원. 게임플레이 중 서버 통신 0바이트.               |
|    - 모델은 선택 사항. 기본은 템플릿(네트워크 0). 설정에서 모델을 고를 때만 1회 다운로드하고 이후 오프라인.|
|      모델 전달 방식·용량 한도는 ONDEVICE_RUNTIME_SPEC.md §9.                                       |
+----------------------------------------------------------------------------------------------------+
| 3. 초압축 토큰 예산 & GBNF 구조 강제 (Strict <400 Token Input & Dual GBNF Sampling)                |
|    - 시스템 프롬프트(110) + 퍼스널리티(≤40) + 스냅샷(≤150) + 가변 슬롯(≤55), 최악 339 ≤ 400 하드 실링.|
|    - 출력도 400 토큰 하드 캡(자유 명령 160). 토큰 수는 추정치이며 실토크나이저로 확정.            |
|    - C++ 샘플러 단계에서 turn_report_v2.gbnf 및 command_interpreter.gbnf로 구조 이탈 차단.         |
+----------------------------------------------------------------------------------------------------+
| 4. 단일 분기 선행 생성 큐 (Single-Branch Pre-Generation, Hit: Instant / Miss: Fallback)            |
|    - 플레이어가 고민하는 45~75초 동안, 턴 시작 시 가장 유력한 분기 1건만 선행 생성.               |
|    - 캐시 키 (generation, turn, choiceId, promptHash). 무효화되면 결과 폐기. 추론은 InferenceScheduler가 직렬화.|
|    - 히트 시 즉시 렌더링, 미스 시 대기 없이 템플릿 브리핑 (MissReason 기록).                      |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. 전체 시스템 구조도 (System Topology)

```mermaid
graph TB
    subgraph UI_Layer ["Presentation Layer (Jetpack Compose & Skia)"]
        DashboardScreen["국가 대시보드 화면<br/>(거시지표, DEFCON 게이지, 자원 현황)"]
        ReportScreen["월간 기밀 브리핑 화면<br/>(헤드라인, 지난달 성과, 배신 경보)"]
        EventModal["돌발 위기 모달<br/>(A/B/C 선택지, 장관 한줄 논평, 블랙스완)"]
        CommandScreen["국정 명령 콘솔<br/>(자유 텍스트 명령 & 4대 행정 처분)"]
    end

    subgraph Domain_Engine ["Deterministic Core Simulation Engine (:core:engine)"]
        TurnManager["턴 오케스트레이터 (1턴 = 1개월, 총 120턴 4막)"]
        EconomicMath["거시경제/자원 연산기 (수용력 제한 GDP, 오쿤 법칙)"]
        MilitaryResolver["란체스터 전투 판정기 (사상자 스케일링, 보급선)"]
        CrisisCascadeEngine["위기 사다리 엔진 (긴장도 4단계, BHI 연산)"]
        TechTreeManager["연구/기술 트리 관리자 (시대별 슬롯 게이팅)"]
        SnapshotBuilder["압축 상태 스냅샷 조립기 (≤150 Tokens, 약 139)"]
    end

    subgraph AI_Layer ["On-Device AI Game Master (:core:ai)"]
        AIManager["AI 오케스트레이터"]
        PersonaSelector["5대 퍼스널리티 시드 선택기<br/>([SEED:P1_CYNIC] ~ [SEED:P5_GAMBLER])"]
        DossierBuilder["막후 외교 배신 전문 조립기<br/>(BHI > 75 감청 전문 주입)"]
        PromptBuilder["프롬프트 조립기 (입력 ≤ 400 Tokens 하드 실링, 시스템 프롬프트 → 시드 → 스냅샷 순)"]
        PreGenQueue["단일 분기 선행 추론 큐 (generation counter 무효화, 단일 엔진 소유자)"]
        
        subgraph Native_Runtime ["하이브리드 3티어 런타임"]
            LiteRtLm["Tier 1: LiteRT-LM (평가 1순위)<br/>- Gemma 4 E2B .litertlm, GPU<br/>- GBNF 미지원 → JsonGuard 필수"]
            LlamaBridge["Tier 2: llama.cpp C++17 JNI Native Bridge<br/>- GGUF Q4_0 (Qwen2.5 0.5B)<br/>- ARM NEON CPU 전용"]
            GBNFSampler["듀얼 GBNF 문법 샘플러<br/>(turn_report_v2 & command_interpreter)"]
            PrebakedRoomDB["Pre-baked Room SQLite DB (Tier 3 비상 안전망)"]
        end

        JsonGuard["JSON 정합성 가드 & Regex Fallback 복구기"]
    end

    subgraph Storage_Layer ["Data & Persistence Layer (:core:database)"]
        RoomDB[("Room Database<br/>- 세이브 슬롯 (120턴 진행 상태)<br/>- 180개 사전 베이킹 이벤트<br/>(고정 역사 60 + 국가 고유 60 + 조건부 범용 60)<br/>- 테크 트리 및 유닛 정의")]
        Prefs[("DataStore<br/>- 디바이스 하드웨어 프로파일 및 환경설정")]
    end

    UI_Layer --> Domain_Engine
    Domain_Engine --> Storage_Layer
    Domain_Engine <--> AI_Layer
    
    AIManager --> PersonaSelector
    AIManager --> DossierBuilder
    AIManager --> PromptBuilder
    PromptBuilder --> PreGenQueue
    PreGenQueue --> LiteRtLm
    PreGenQueue --> LlamaBridge
    LlamaBridge --> GBNFSampler
    GBNFSampler --> JsonGuard
    LiteRtLm --> JsonGuard
    JsonGuard --> TurnManager

    LiteRtLm -. "GPU 비호환 / RAM 부족 시" .-> LlamaBridge
    LlamaBridge -. "RAM 부족 / 발열 CRITICAL 시" .-> PrebakedRoomDB
    LiteRtLm -. "발열 SEVERE 시 소형 모델 강등" .-> LlamaBridge
```

---

## 3. 계층별 상세 설계 및 데이터 계약 (Layer Specifications)

### 3.1 결정론적 시뮬레이션 엔진 계층 (`:core:engine`)

인공지능 모델의 고질적 한계인 **숫자 계산 오류, 환각(Hallucination), 상태 기억 상실**을 근본적으로 차단하기 위해, 국가의 모든 수치 변동은 Kotlin 순수 수학 공식으로 집행됩니다.

1. **상태 계산의 불변성**:
   - `NationState`는 불변(Immutable) 데이터 클래스로 관리되며, 매 턴 순수 함수 `TurnEvaluator.tick(state, orders)`를 통해 차기 상태로 전이됩니다.
2. **거시경제 수식 보증**:
   - GDP 성장은 로지스틱 수용 한계($g \le +0.8\%$/월)로 제어되어 120턴 동안 19배 폭증하는 스노우볼링을 방지합니다.
   - 오쿤의 법칙 부호 정규화를 통해 실업률과 자연실업률의 안정적 수렴을 보장합니다.
3. **란체스터 전투 및 보급 공식**:
   - 보급선 연결 여부 및 제해권/제공권에 따라 전투 효율이 결정되며, 월간 사상자는 $2,000 \sim 8,000$명 범위로 정규화됩니다.

### 3.2 AI 내러티브 및 이벤트 파이프라인 (`:core:ai`)

AI는 수치를 결정하는 주체가 아니라, **"엔진이 계산한 수치 상태를 해석하여 지정학적 내러티브와 딜레마를 연출하는 게임 마스터"**입니다.

```mermaid
sequenceDiagram
    autonumber
    participant Engine as 시뮬레이션 엔진 (TurnManager)
    participant AI as AIManager
    participant Selector as PersonaSelector
    participant Builder as PromptBuilder
    participant Queue as PreGenQueue
    participant Native as llama.cpp JNI (GBNF)
    participant Guard as JsonGuardFallbackParser
    participant UI as Presentation (Compose)

    Note over Engine: 턴 시작 (수치 계산 완료 상태)
    Engine->>AI: requestTurnBriefing(currentState, previousOrders)
    AI->>Selector: evaluatePersonaSeed(currentState)
    Selector-->>AI: [SEED:P1_CYNIC] (30~36 tokens)
    opt BHI > 75 (외교 배신 징후 포착)
        AI->>AI: buildDiplomaticDossier() (~30 tokens)
    end
    AI->>Builder: assemblePrompt(seed, snapshot, dossier)
    Note over Builder: 총 입력 크기 검증: ≤ 400 Tokens (실토크나이저 카운트, 초과 시 가변 블록 제거)
    Builder-->>Queue: Candidate(choiceId, prompt) → key=(generation, turn, choiceId, promptHash), GrammarType.TURN_REPORT_V2
    Queue->>Native: nativeGenerate(prompt, turn_report_v2.gbnf)
    Native-->>Queue: Raw JSON (GBNF 제약 샘플링 완료)
    Queue->>Guard: parseOrRecover(rawJson, fallbackReport)
    Guard-->>AI: Structured TurnNarrativeReport
    AI-->>Engine: deliverNarrativeReport(report)
    Engine-->>UI: 기밀 브리핑 및 딜레마 렌더링
```

### 3.3 플레이어 자유 명령 검증 파이프라인 (Command Pipeline)

플레이어가 국정 콘솔에 자연어 텍스트를 입력했을 때 치트성 명령을 방어하는 2단계 아키텍처입니다:

```
[사용자 자유 텍스트 명령 입력]
          │
          ▼
[1단계: 규칙 기반 선제 필터 (Deterministic Heuristics)]
  - 정책 금지·자국 핵 제조/사용·불가능한 물리 키워드, 대형 무기/인프라 키워드, 세금 폐지류 (키워드·정규식만)
  ├─> 즉시 기각 or 자동 R&D 변환 (SLM 추론 생략)
  └─> 유효 문맥 통과
          │
          ▼
[2단계: SLM 현실성 필터 (command_interpreter.gbnf)]
  - llama.cpp NDK가 5대 행정 처분 중 1개 강제:
    1) APPROVED_DIRECT (즉시 집행)
    2) ADAPTED_PROJECT (다년도 R&D 전환)
    3) REJECTED_IMPOSSIBLE (장관 경고 및 불가 판정, 정치력 -5 고정)
    4) COUNTER_EFFECT (폭거 강행 시 국가신용 강등/폭동)
    5) POLICY_PROHIBITED (반인도적 명령 거부, 비용 0)
  - 응답은 토큰 단위로 타자기 UI에 스트리밍 (출력 상한 160 토큰, 전체 소프트 캡 12초).
  - 3초는 전체 응답이 아니라 첫 토큰(TTFT) 데드라인: 초과 또는 12초 소프트 캡 초과 시 보류(deferred, 수치 변동 0) 결과로 대체.
```

---

## 4. 하드웨어 라이프사이클 및 안전 거버넌스 (Hardware Governance)

안드로이드 모바일 기기에서의 120턴 안정적 완주를 위해 3중 안전 방어선을 구축합니다.

### 4.1 메모리 라이프사이클
1. **`mmap` 클린 페이징 (CPU 경로 한정)**:
   - llama.cpp CPU 경로는 가중치를 힙 대신 파일 백드 클린 페이지로 적재하므로 커널이 메모리 압박 시 페이지를 회수할 수 있다.
   - GPU 오프로드(LiteRT-LM 포함) 경로는 가중치가 GPU 버퍼에 상주하며 커널이 회수할 수 없으므로 이 보호가 적용되지 않는다. 이전 문서의 "LMK 사살 위험 90% 차단"은 근거가 없어 삭제했다.
2. **언로드 트리거**:
   - `TRIM_MEMORY_RUNNING_*` 레벨은 deprecated이며 API 34+ 타깃에서는 전달되지 않으므로 의존하지 않는다.
   - 앱이 백그라운드로 가면 `onTrimMemory(TRIM_MEMORY_UI_HIDDEN / TRIM_MEMORY_BACKGROUND)`에서 모델을 언로드한다. 모델 로드 전에는 `ActivityManager.MemoryInfo`의 `availMem` / `lowMemory`를 확인하고, 부족하면 Tier 3(Pre-baked Room DB)로 진행한다. 상세는 [ONDEVICE_RUNTIME_SPEC.md §5](ONDEVICE_RUNTIME_SPEC.md).

### 4.2 퍼스널리티 전환과 프리필 비용
- 프롬프트 순서는 `[시스템 프롬프트] → [퍼스널리티 시드] → [스냅샷] → [가변 블록]`이다. 시스템 프롬프트(약 110 토큰)가 맨 앞의 고정 프리픽스라 KV 캐시를 재사용할 수 있다.
- 스냅샷은 매 턴 바뀌므로 퍼스널리티 전환은 일반 턴보다 비싸지 않다. 시드 뒤쪽 약 140~195 토큰의 프리필 시간은 CPU 기준 추정 0.2 ~ 2.0초(0.5B ~ 2B급, 추정치 — 실기기 벤치마크로 확정 필요)로 일반 턴의 프리필과 같다. 모델 로드·재로드 때만 별도 비용이 든다.
- 추론은 성능 코어 최대 2~3개만 사용하고 UI/렌더 스레드용 코어를 비워 둔다. 60fps는 보장이 아니라 실기기에서 측정할 목표다.

### 4.3 모델 전달 (Model Delivery)
- 모델은 선택 사항이다. APK/베이스 모듈과 기본 설치에는 모델이 없고 게임은 Tier 3 템플릿만으로 완결된다. 플레이어가 설정에서 모델(Qwen2.5 0.5B 또는 Gemma 4 E2B)을 고르면 그때 Google Play on-demand 에셋 팩(또는 기기 타깃팅 AI 팩)으로 받는다. 선택 목록은 기기가 실행할 수 있는 옵션만 활성화하고, 선택값은 게임 세이브 DB가 아닌 앱 설정(DataStore)에 저장한다. 이 다운로드가 유일한 네트워크 사용이며 받은 뒤에는 100% 오프라인이다. 팩 분할(Gemma 4 E2B 2.59GB), Play 한도, 디스크 여유, 취소·삭제, 다운로드 중 폴백은 [ONDEVICE_RUNTIME_SPEC.md §9](ONDEVICE_RUNTIME_SPEC.md)가 정본이다.

### 4.4 Google Play 배포 정책 준수
- AI 생성 콘텐츠 앱 내 신고(`ai_content_reports`), 실존 인물·민감 사건 처리, IARC 등급은 [PLAYER_EXPERIENCE.md §7.8](PLAYER_EXPERIENCE.md)을 따른다.

---

## 5. 안드로이드 모듈 및 패키지 구조

```
iron-millennium/
├── docs/                                  # 시스템 정본 설계 문서 (12개 정본)
│   ├── GDD.md                             # 게임 디자인 & 120턴 4막 구조
│   ├── SIMULATION_FORMULAS.md             # 거시경제 & 수치 시뮬레이션 공식
│   ├── MILITARY_AND_WARFARE.md            # 란체스터 전투 & 부대 편제
│   ├── AI_PROMPT_ENGINEERING.md           # SLM 프롬프트 & GBNF 문법 v2.0.0
│   ├── ONDEVICE_RUNTIME_SPEC.md           # 모바일 NDK 런타임 & 하드웨어 스펙 v2.0.0
│   ├── ARCHITECTURE.md                    # 전체 시스템 아키텍처 v2.0.0
│   ├── TECH_TREE.md                       # 3티어 기술 트리 & 시대별 슬롯
│   ├── DATA_SCHEMA.md                     # JSON 및 불변 데이터 모델 스키마
│   ├── DATABASE_SCHEMA.md                 # Room SQLite 영속성 엔티티 스키마
│   ├── HISTORICAL_SCENARIOS_2003_2009.md  # 10년 역사 시나리오 데이터
│   ├── CONTENT_PLAN.md                    # 180개 사전 베이킹 이벤트 콘텐츠 계획 (60+60+60)
│   └── UI_UX_SPEC.md                      # 기밀 벙커 HUD & CRT 셰이더 테마
├── app/                                   # 메인 안드로이드 애플리케이션 모듈
├── core/
│   ├── model/                             # 불변 도메인 모델 (NationState, TurnNarrativeReport 등)
│   ├── engine/                            # 결정론적 시뮬레이션 엔진 (:core:engine)
│   │   ├── TurnManager.kt                 # 120턴 라이프사이클 제어
│   │   ├── EconomicEvaluator.kt           # 거시경제, 인플레이션, 수용력 계산
│   │   ├── LanchesterCombatResolver.kt    # 전투 사상자 및 전선 돌파 계산
│   │   └── CrisisCascadeEngine.kt         # 긴장도 4단계 사다리 및 BHI 배신 판정
│   ├── ai/                                # 온디바이스 AI 오케스트레이션 (:core:ai)
│   │   ├── service/AiGameMaster.kt        # AI 워크플로 총괄 (퍼스널리티·선행 큐·명령 해석)
│   │   ├── persona/PersonaOrchestrator.kt # 퍼스널리티 시드 선택기 (재난 → 집중 연구 → 가중치)
│   │   ├── parser/                        # JsonGuardFallbackParser(정규식 복구), NarrativeReportValidator
│   │   ├── engine/                        # LlmEngine 계약, InferenceScheduler(엔진 단일 소유자), Mock/Unavailable 엔진
│   │   │                                  # (llama.cpp JNI 엔진·ThermalMemoryMonitor는 미구현 설계안)
│   │   ├── pregen/SpeculativePreGenQueue.kt # 단일 분기 선행 생성 큐
│   │   ├── command/                       # RealismFilter, CommandInterpreterPromptBuilder
│   │   └── prompt/                        # 초압축 프롬프트 & 스냅샷 빌더
│   └── database/                          # SQLite Room DB (세이브 & 180개 이벤트, docs/CONTENT_PLAN.md)
└── feature/
    ├── dashboard/                         # 국가 종합 대시보드 화면
    ├── report/                            # 월간 기밀 정세 보고서 화면
    ├── event/                             # 돌발 위기 및 딜레마 선택지 화면
    └── command/                           # 자연어 국정 지시 콘솔 화면
```

---

## 6. 결론 및 아키텍처 적합성 확인 (Architectural Compliance)

* [x] **완전한 관심사 분리(Strict Separation)**: 수치 연산과 룰 집행은 100% 결정론적 Kotlin 코드가 전담하며, SLM은 내러티브 서술 및 딜레마 생성만을 전담하여 수치 환각을 원천 차단.
* [x] **초압축 프롬프트 & 듀얼 GBNF**: 입력 400 토큰 하드 실링, 출력 400 토큰 캡, `turn_report_v2.gbnf` / `command_interpreter.gbnf` 적용으로 프리필 부담을 줄이고 구조적 파싱 에러를 크게 줄임(캡에 걸려 끊긴 출력은 JsonGuard가 복구).
* [x] **선행 생성 큐**: 단일 분기 선행 생성으로 캐시 히트 시 즉시 렌더링, 미스 시 템플릿 브리핑으로 폴백. 추론은 성능 코어 최대 2~3개로 제한해 UI 스레드를 비우며, 60fps는 실기기에서 측정할 목표.
* [x] **오프라인 플레이 & Zero-Cost**: 기본 설치는 외부 네트워크 통신 없이 템플릿으로 완결. 선택 모델 다운로드(Google Play)를 고른 경우에만 1회 통신.
