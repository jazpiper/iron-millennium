# Iron Millennium — On-Device Android Runtime & Engineering Specification

> **버전**: v2.0.0 (Comprehensive Overhaul)  
> **기준 일자**: 2026-10-08  
> **대상 플랫폼**: Android 10+ (API Level 29+), Target SDK 34+  
> **지원 아키텍처**: `arm64-v8a` (모바일 64비트 전용)  
> **핵심 런타임**: LiteRT-LM (Gemma 4 E2B, GPU — 평가 1순위), llama.cpp NDK JNI (C++17, Qwen2.5 0.5B CPU — 폴백/저사양)  
> **모델 라인업 정본**: Gemma 4 E2B(`.litertlm` 2.59 GB, Apache 2.0) + Qwen2.5 0.5B GGUF Q4_0(Apache 2.0). Llama 3.2 1B, Gemma 2 2B는 채택하지 않으며(비교 기준선으로만 표기) 라인업은 이 문서가 AI_PROMPT_ENGINEERING.md 등과 공유하는 단일 정본이다.  
> **수치 표기 규칙**: 벤더 공개 수치가 아니면 모든 속도·시간·메모리·배터리 수치는 추정치이며 실기기 벤치마크로 확정한다.  
> **준수 규격**: [ARCHITECTURE.md](ARCHITECTURE.md), [AI_PROMPT_ENGINEERING.md](AI_PROMPT_ENGINEERING.md), [DATA_SCHEMA.md](DATA_SCHEMA.md)

---

## 1. 개요 및 런타임 엔지니어링 목표 (Executive Overview & Engineering Goals)

*Iron Millennium*은 외부 클라우드 LLM API(OpenAI, Anthropic 등)나 중앙 서버 연동 없이, 사용자의 모바일 AP(SoC) 내에서 소형 언어 모델(SLM, 0.5B~2B급)을 로컬 구동하는 **Zero-Cost 오프라인 대전략 시뮬레이션 게임**입니다. 온디바이스 모델은 선택 사항입니다. 기본 설치에는 모델이 없고 게임은 Tier 3 템플릿만으로 끝까지 플레이할 수 있으며, 플레이어가 설정에서 모델을 고르면 그때만 한 번 다운로드합니다(§9). 모델을 받지 않으면 네트워크를 쓰지 않고, 받은 뒤의 게임플레이도 100% 오프라인입니다.

모바일 온디바이스 SLM 구동은 한정된 배터리, 엄격한 OS 메모리 제약(LMK: Low Memory Killer), 지속적인 발열 스로틀링(Thermal Throttling)이라는 가혹한 하드웨어 환경을 극복해야 합니다. v2.0.0 오버홀 명세는 초압축 프롬프트(<400 토큰)와 5대 동적 퍼스널리티 시드, 4단계 블랙스완 위기 사다리, 그리고 듀얼 GBNF 문법 체계를 지원하기 위해 다음 4대 엔지니어링 목표를 완수합니다:

```
+----------------------------------------------------------------------------------------------------+
| 1. 선행 생성: 히트 시 즉시, 미스 시 템플릿 폴백 (Pre-Generation Hit: Instant / Miss: Fallback)    |
|    - 플레이어가 고민하는 동안 가장 유력한 다음 분기 1건만 선행 생성 (턴 시작 시 1회).            |
|    - 히트: 캐시된 JSON을 즉시 렌더링. 미스: 대기 없이 템플릿 브리핑 (미스 사유 MissReason 기록). |
+----------------------------------------------------------------------------------------------------+
| 2. 초압축 토큰 예산 & 메모리 라이프사이클 (Strict Token Budget & Memory Lifecycle)                  |
|    - 입력 400 토큰 하드 실링(고정 약 285 + 가변 ≤ 55, 최악 339), 출력 400 토큰 하드 캡(MODERATE+ 300, 명령 160).  |
|    - 프리필 시간은 모델·기기에 따라 약 0.3 ~ 4초(추정치, 실기기 벤치마크 필요). 시드 교체 비용은 일반 턴과 동일.|
+----------------------------------------------------------------------------------------------------+
| 3. 이원화 GBNF 문법 강제 샘플링 (Dual GBNF Sampling: Turn Report v2 & Command Interpreter)         |
|    - llama.cpp 샘플러 체인에서 turn_report_v2.gbnf 및 command_interpreter.gbnf 강제 샘플링.        |
|    - 문법 이탈은 차단되나 출력 캡에 걸려 잘린 JSON은 JsonGuardFallbackParser가 복구 (LiteRT-LM 경로도 동일).|
+----------------------------------------------------------------------------------------------------+
| 4. 메모리 & 발열 거버넌스 (Memory & Multi-Stage Thermal Governance)                                |
|    - 백그라운드 전환 시 언로드(onTrimMemory UI_HIDDEN/BACKGROUND), 로드 전 availMem/lowMemory 점검.|
|    - 기기 온도에 따른 4단계 스케일링(히스테리시스 포함)으로 과열을 완화하고 CRITICAL에서 AI를 내린다.|
+----------------------------------------------------------------------------------------------------+
```

---

## 2. 추론 엔진 비교 및 아키텍처 결정 (Engine Comparison & Strategy)

### 2.1 Google MediaPipe GenAI Tasks vs llama.cpp (Android C++ NDK) 심층 비교

온디바이스 안드로이드 환경에서 SLM을 구동하는 대표적 양대 프레임워크인 **Google MediaPipe GenAI (LLM Inference API)**와 **llama.cpp (C++ NDK/JNI)**를 6대 핵심 엔지니어링 축에서 비교 분석합니다.

| 평가 항목 | Google MediaPipe GenAI Tasks | llama.cpp via JNI/C++ NDK | Iron Millennium 평가 및 최종 결정 |
| :--- | :--- | :--- | :--- |
| **모델 포맷 및 양자화** | 독점 `.bin` / `.task` 포맷 (MediaPipe Model Maker 변환 필요, INT4/INT8) | 오픈 표준 `GGUF` (Q4_K_M, Q4_0, Q5_K_M, IQ4_XS 등 매우 다양) | **llama.cpp 우위**: 오픈소스 커뮤니티의 Qwen 2.5 GGUF 가중치를 즉시 활용 가능. Gemma 4 E2B는 공식 `.litertlm` 배포본을 LiteRT-LM으로 구동. |
| **문법 제약 생성 (Grammar Decoding)** | ❌ 미지원 (자유 텍스트 생성 후 후처리 파싱 의존) | ✅ 강력한 `GBNF(GGML BNF)` 문법 파서 엔진 탑재 | **llama.cpp 절대적 우위**: 0.5B 모델의 `turn_report_v2` 및 `command_interpreter` 100% 준수를 위해 GBNF는 필수 불가결. |
| **하드웨어 가속 백엔드** | GPU (Vulkan / OpenCL TFLite Delegate 기반), CPU | CPU (ARM NEON 최적화), GPU (Vulkan backend / OpenCL), NPU (QNN/Hexagon 연동 가능) | **동등/상황별 차이**: MediaPipe는 모바일 GPU 가속이 용이하나, llama.cpp의 Vulkan 백엔드 및 ARM NEON CPU 멀티스레딩이 극도로 안정적. |
| **메모리 관리 (VRAM & RAM)** | TFLite 런타임 내부 버퍼 할당 (OS trim memory 세밀한 제어 제한적) | `mmap(MAP_SHARED)` 직접 제어 가능, KV 캐시 컨텍스트 크기 동적 재할당 용이 | **llama.cpp 우위**: 모델 언로드·컨텍스트 재할당을 C++ 레벨에서 직접 제어 가능. `mmap` 클린 페이지 보호는 CPU 경로에만 적용됨(§5.1). |
| **취소 및 선점 제어 (Cancellation)** | 비동기 호출 취소 API가 제한적이거나 블로킹 지연 발생 | C++ 추론 루프 내 `atomic_bool` 플래그를 매 토큰마다 확인해 중단 가능 | **llama.cpp 우위**: 플레이어의 행동 변경 시 선행 생성을 다음 토큰 경계(디코드 1스텝, 약 20~100ms)에서 취소 가능. |
| **바이너리 용량 및 라이브러리 종속** | AAR 의존성 (~30MB), 상대적으로 무거운 패키징 | 컴파일된 공유 라이브러리(`libllama-bridge.so`) 약 4~7MB (스트립 시 초경량) | **llama.cpp 우위**: APK 베이스 용량 오버헤드가 극히 적음. |

> **엔진 라인업 변경 안내**: Gemma 4 E2B 공식 배포본이 `.litertlm`(LiteRT-LM) 포맷이므로 Tier 1은 MediaPipe GenAI Tasks 대신 LiteRT-LM을 쓴다. 위 표의 MediaPipe 열은 LiteRT-LM에도 같은 성격(GBNF 미지원, GPU 가속 용이, 취소·메모리 제어 제한적)으로 가정해 적용한다. LiteRT-LM의 구조화 출력(constrained decoding) 지원 여부는 구현 전에 확인이 필요하며, 확인 전까지는 미지원으로 가정해 `JsonGuardFallbackParser`를 의무 통과시킨다.

### 2.2 3티어 계층형 런타임 라우팅 (Tiered Runtime Routing)

```mermaid
graph TD
    UserDevice["사용자 기기 스펙 검사 (RAM, SoC, GPU 드라이버, availMem)"] --> EnginePicker{"엔진 라우팅 디스패처"}
    
    EnginePicker -- "RAM 6GB+ & GPU 가속 지원 (평가 1순위)" --> Tier1["Tier 1: LiteRT-LM<br/>- Gemma 4 E2B .litertlm (2.59 GB)<br/>- GPU 가속<br/>- GBNF 미지원: JsonGuardFallbackParser 필수 연계"]
    EnginePicker -- "RAM 4~6GB 또는 GPU 미지원/로드 실패" --> Tier2["Tier 2: llama.cpp JNI Engine<br/>- Qwen2.5 0.5B GGUF Q4_0<br/>- CPU 전용 (ARM NEON)<br/>- GBNF 문법 강제 (v2 + 명령해석기)"]
    EnginePicker -- "기본값(모델 미선택), 저사양(RAM < 4GB), 발열 CRITICAL, 모델 미설치, availMem 부족" --> Tier3["Tier 3: Deterministic Rule Engine<br/>- Room DB 180개 내장 시나리오 (docs/CONTENT_PLAN.md)<br/>- 추가 네이티브 메모리 없음<br/>- AI 추론 배터리 소모 없음"]
```

1. **Tier 1 (평가 1순위 후보): `LiteRT-LM` + Gemma 4 E2B (GPU)**
   - 모델: 공식 `.litertlm` 2.59 GB, Apache 2.0. 벤더 공개 참고치(Galaxy S26 Ultra GPU, 플래그십 한정): decode ~52 tok/s, prefill ~3,800 tok/s, TTFT ~0.3초. 다른 SoC에는 일반화할 수 없으며 후보 확정은 실기기 벤치마크 후에 한다.
   - 문법: GBNF 미지원으로 가정. 프롬프트의 JSON 지시와 `JsonGuardFallbackParser` v2.0.0 복구에 의존한다.
2. **Tier 2 (폴백/저사양 엔진): `llama.cpp` via NDK/JNI + Qwen2.5 0.5B**
   - 모델: `Qwen 2.5 0.5B Instruct (GGUF Q4_0)`, Apache 2.0. ARM CPU에서는 Q4_0이 Q4_K_M보다 대체로 빠르다. RAM 4~6GB 단말에서는 이 모델을 CPU 전용으로만 쓴다(Tier 1 모델은 올리지 않는다). Tier 1 GPU 로드가 실패하거나 열 SEVERE로 강등될 때도 이 경로를 쓴다.
   - 문법: `turn_report_v2.gbnf` 및 `command_interpreter.gbnf` 강제 샘플링.
3. **Tier 3 (무결성 방어 엔진): `Pre-baked Room SQLite DB`**
   - **기본값**이다. 플레이어가 모델을 고르지 않았거나 모델이 설치되지 않았으면 이 티어로 진행한다. 4GB 미만 RAM 단말, 발열 CRITICAL, 로드 전 `availMem` 부족/`lowMemory` 시에는 SLM을 언로드(또는 로드하지 않고) 오프라인 시뮬레이션을 계속한다.

**플레이어 선호가 티어 상한을 정한다.** 위 라우팅은 설정에서 고른 모델(`NarrationModel`: NONE / QWEN2_5_0_5B / GEMMA4_E2B)을 넘는 티어를 쓰지 않는다. 선호가 NONE이면 기기가 Tier 1을 감당해도 Tier 3이다. 선호한 모델이 기기에서 쓸 수 없게 되면(기기 변경, 저장 공간 부족, 로드 실패) 쓸 수 있는 가장 높은 하위 옵션으로, 없으면 NONE으로 내려가며 한 줄 안내를 보인다. 저장된 선호값은 덮어쓰지 않으므로 조건이 돌아오면 다시 선호한 모델을 쓴다. 발열·메모리 런타임 강등은 선호와 별개로 위 규칙 그대로 동작한다.

선호값은 게임 세이브 DB가 아니라 앱 설정에 둔다(스키마 변경 없음). Android는 Jetpack DataStore, JVM CLI는 데이터 디렉터리의 `settings.properties`(`narration.model=<NarrationModel 이름>`)다. 파일이 없거나 깨지면 기본값(NONE)으로 시작하고 크래시하지 않는다. 옵션별 사용 가능 여부는 `DeviceSpec(totalRamMb, gpuCompatible, freeStorageMb)`로 판정하며(코드: `core/ai` `NarrationModelEligibility`), 조건은 §9.2 표를 따른다.

> **후보 티어(카탈로그 미포함): AICore Gemini Nano.** 시스템이 제공하는 모델이라 앱이 받을 파일이 없다. 실기기에서 안전 필터가 시뮬레이션 소재(전쟁·정치 서술)를 막지 않는지, 한국어 서술 품질이 충분한지 확인한 뒤에야 카탈로그에 넣을 수 있다. 확인 전까지는 옵션으로 노출하지 않는다.

---

## 3. 토큰 예산 & 모바일 메모리 라이프사이클 (Token Budget & Memory Lifecycle)

### 3.1 엄격한 토큰 예산 설계

| 세부 항목 | 토큰 수 (추정치 — 실토크나이저로 확정 필요) | 비고 |
| :--- | :--- | :--- |
| **시스템 프롬프트 (v2.0.0)** | **110 토큰** | 프롬프트 1번 블록. 고정 KV 캐시 프리픽스 |
| **동적 퍼스널리티 시드 태그** | **30 ~ 36 토큰** (상한 40) | 2번 블록(시스템 프롬프트 바로 뒤) |
| **국가 상태 스냅샷 (`[STATE]`)** | **약 139 토큰** (상한 150) | 경제, 군사, 외교, `Order:` 줄(목표 ≤ 30, 코드는 입력 400 초과 시에만 잘라냄. 최근 3턴 요약·턴 히스토리 주입 포함) |
| **고정 입력 소계** | **279 ~ 285 토큰** | |
| **가변 슬롯** | **최대 약 55 토큰** | `[BLACK_SWAN]` 6 + `[DOSSIER]` 17 + `[GRAVITY]` 7 + `[WORLD]` ≤ 25 (WORLD_AI_DIPLOMACY_INTEL §4.3). 최악 조합 339 토큰(T599 연장 구간 표기·가장 긴 퍼스널리티 기준 실측 캠페인 341, 연장 350) |
| **서사 블록 (NARRATIVE_PLAN §2)** | **`[CAST]` ≤ 30, `[MEMORY]` ≤ 40 토큰** | `[CAST]`는 인물 최대 3명, `[MEMORY]`는 관련도 순 줄을 상한까지 넣는다(뒤쪽 항목부터 버림). 기본 프롬프트에 둘을 다 채워도 285 → 346(연장 355)으로 잘라내지 않는다. 최악 조합에 더하면 `[MEMORY]`만 줄어든다. N1에서는 빈 입력으로 연결되어 있고 N2가 내용을 채운다 |
| **총 입력 토큰 (Total Input Tokens)** | **≤ 400 토큰 (하드 실링)** | 이전 문서의 374/389는 폐기. 초과 시 `[MEMORY]` 줄 → `[CAST]` 인물(2명, 이후 1명) → `[WORLD]` 레코드 → `[DOSSIER]` → `Order:` 문구 → 외교 목록(3개, 이후 1개) → 하드 잘라내기 순(`[BLACK_SWAN]`·`[GRAVITY]`는 유지). 토큰은 항상 `TokenCounter.HEURISTIC`으로 센다 |
| **출력 토큰 (Output Tokens)** | **하드 캡 400 (열 MODERATE+ 에서 300, 자유 명령 160)** | `n_predict` 기준. 이전 "~250 (최대 600)"은 한국어 정본 예시(약 650~900 토큰)와 맞지 않아 폐기 |
| **총 컨텍스트 윈도우 점유** | **최대 800 / 2,048 토큰** | 입력 400 + 출력 400. `n_ctx`를 1,024로 줄여도 들어간다 |

**컴팩트 턴 리포트 스키마**: 위기 1건 + 선택지 정확히 3개, `suggested_actions` 최대 2개, minified JSON(공백·줄바꿈 없음), 서술 필드(`world_news` → `previous_turn_evaluation` → `betrayal_alert`)를 JSON 앞쪽에 두어 생성되는 즉시 스트리밍한다. 캡에 걸려 끊긴 출력은 `JsonGuardFallbackParser`가 구출 가능한 필드만 살리고 나머지는 Room DB로 보완한다. 정본 예시와 GBNF는 AI_PROMPT_ENGINEERING.md §6, §7.1이다.

**토큰 추정기 규칙**: 사전 추정기(프롬프트 조립 단계)는 숫자와 구두점을 1자 = 약 1토큰으로 센다. 최종 검증은 조립된 프롬프트를 실제 토크나이저로 센 값으로 하며, 모델마다 토크나이저가 다르므로 한국어 토큰 수는 모델별로 따로 측정한다.

### 3.2 모델별 메모리·속도 추정과 퍼스널리티 전환 비용

모든 수치는 Gemma 4 E2B의 벤더 공개 참고치를 제외하고 **추정치 — 실기기 벤치마크로 확정 필요**이다(기준 단말: Snapdragon 8 Gen 2급 플래그십, 프롬프트 350~400 토큰).

```
[Gemma 4 E2B (LiteRT-LM, GPU) — 평가 1순위]
- 모델 파일: .litertlm 2.59 GB (공식 배포본, Apache 2.0)
- 가중치는 GPU 버퍼에 상주 (커널이 회수할 수 없음, §5.1). 총 메모리 점유: 실기기 측정 필요
- 벤더 공개 참고치 (Galaxy S26 Ultra GPU, 플래그십 한정): decode ~52 tok/s, prefill ~3,800 tok/s, TTFT ~0.3초

[Qwen 2.5 0.5B Instruct (GGUF Q4_0, llama.cpp CPU) — 폴백/저사양]
- GGUF 가중치: ~0.35 ~ 0.4 GB (CPU 경로는 mmap 클린 페이지)
- KV Cache + 런타임 버퍼 포함 총 물리 메모리 점유: ~0.6 GB (추정치)
- TTFT: 약 0.5 ~ 1.2초 (프리필 ~350 ~ 800 tok/s)
- 생성 속도: 25 ~ 45 TPS

[참고: 2B급 GGUF Q4_0, llama.cpp CPU — 비교 기준선, 미채택]
- GGUF 가중치: ~1.5 ~ 1.7 GB, 총 물리 메모리 점유: ~2 GB
- TTFT: 약 1.5 ~ 4초 (프리필 ~100 ~ 250 tok/s). 이전 문서의 120ms/450ms는 llama.cpp CPU 기준 3~6배 낙관적이어서 폐기
- 생성 속도: 8 ~ 15 TPS (이전 문서의 14~22와 22~48 TPS는 서로 모순이어서 폐기)
```

ARM CPU에서는 Q4_0이 Q4_K_M보다 대체로 빠르므로 CPU 경로의 기본 양자화는 Q4_0이다.

#### 퍼스널리티 전환(Persona Switch)과 KV 캐시 프리픽스
프롬프트 순서는 `[시스템 프롬프트 110] → [퍼스널리티 시드 30~36] → [스냅샷 139] → [가변 블록]`이다. 시스템 프롬프트가 맨 앞의 고정 블록이므로 턴과 시드가 바뀌어도 그 약 110 토큰의 KV 캐시는 재사용할 수 있다(전체 초기화 대신 공통 프리픽스 길이 뒤쪽만 `llama_memory_seq_rm(mem, 0, prefix_len, -1)`로 삭제).
1. 퍼스널리티 시드가 시스템 프롬프트보다 앞에 오면 시드 교체 때마다 프리픽스 전체가 무효가 되므로 시드는 반드시 시스템 프롬프트 뒤에 둔다.
2. 스냅샷은 매 턴 바뀌므로 시드 교체는 일반 턴보다 비싸지 않다. 시드 뒤쪽 약 140~195 토큰(스냅샷 139 + 가변 블록 최대 55)을 다시 프리필하며, 시간은 0.5B CPU 약 0.2 ~ 0.6초, 2B급 CPU 약 0.6 ~ 2.0초(추정치)이다.
3. 이 프리필은 선행 생성 큐(§4) 안에서 일어나므로 플레이어는 보통 보지 못한다(자유 명령은 FOREGROUND 레인이라 선행 생성을 선점하므로 명령 TTFT에 프리필이 더해진다). "프레임 드랍이 전혀 없다"는 보증은 하지 않으며, 추론 스레드를 성능 코어 2~3개로 제한하고 UI 스레드용 코어를 비우는 것으로 위험을 줄인다(프레임 속도는 실기기에서 측정할 목표).

---

## 4. 백그라운드 선행 추론 큐 아키텍처 (Pre-generation Background Queue Architecture)

### 4.1 선행 생성 시퀀스 (히트: 즉시 / 미스: 템플릿 폴백)

플레이어가 1개 턴을 플레이하는 평균 시간은 **45초 ~ 75초**입니다. 이 시간 동안 `SpeculativePreGenQueue`가 SPECULATIVE 레인에서 미리 생성합니다. 큐는 후보 최대 8건(`cacheCapacity`)을 받아 하나씩 순서대로 돌릴 수 있지만, 세션(`AiBriefingCoordinator`)은 **가장 유력한 다음 분기 1건만**(첫 번째로 감당 가능한 선택지, 없으면 돈이 덜 드는 선택지) 넣습니다. 병렬 생성은 없습니다.

- **시작 시점**: 턴이 시작될 때 `beginSpeculation`을 1회 호출한다(큐 안에 debounce는 없다). 이 호출이 이전 라운드 전체를 무효화한다.
- **캐시 키**: `(generation, turn, choiceId, promptHash)`. `promptHash`는 프롬프트 접두·접미와 문법 종류의 64비트 FNV-1a 해시라서 프롬프트가 달라지면 히트하지 않고(`STALE`), `invalidate()`는 generation을 올려 대기·진행·캐시 결과를 모두 버린다. 완료 결과는 generation이 그대로일 때만 기록한다.
- **엔진 단일 소유자**: `InferenceScheduler`가 엔진을 소유하고 FOREGROUND(자유 명령)·SPECULATIVE(선행 생성) 레인으로 직렬화한다. FOREGROUND 요청은 실행 중인 SPECULATIVE 작업을 선점하며, 선점된 작업은 취소되지 않고 레인 맨 앞에 다시 대기한다. 병렬 추론은 하지 않는다.
- **소요 시간**: 400토큰 캡 기준 Gemma 4 E2B GPU 약 8초(벤더 참고치), Qwen 0.5B CPU 약 9~17초, 2B급 CPU 약 28~54초(모두 추정치). 2B급 CPU는 45~75초 창 안에 간신히 들어오므로 선행 생성 대상으로 권장하지 않는다.
- **결과**: 히트 → 즉시 렌더링. 미스 → `acquire`는 대기하지 않고 엔진도 건드리지 않으며 `Briefing.Fallback(reason)`을 돌려주고, 세션은 템플릿 브리핑을 쓴다(`MissReason`: `NOT_REQUESTED`/`QUEUED`/`IN_FLIGHT`/`FAILED`/`STALE`/`PAUSED`/`CLOSED`/`OVER_BUDGET`). 진행 중인 작업의 토큰 미리보기만 `streamInFlight`로 볼 수 있다. 입력이 400 토큰을 넘는 프롬프트는 모델에 보내지 않고 `OVER_BUDGET`으로 처리한다. "0ms"는 보증하지 않는다.

```mermaid
sequenceDiagram
    autonumber
    participant UI as Presentation (Compose)
    participant TM as GameSessionController (Session)
    participant Q as SpeculativePreGenQueue
    participant S as InferenceScheduler (엔진 단일 소유자)
    participant Eng as LlmEngine (llama.cpp / LiteRT-LM)

    Note over TM, UI: 턴 N 시작 (플레이어 브리핑 화면 진입)
    TM->>Q: beginSpeculation(N+1, [likelyChoice]) [이전 라운드 invalidate 후 enqueue]
    Q->>S: submit(prompt_turn_N_plus_1, TURN_REPORT_V2, SPECULATIVE)
    S->>Eng: stream(request, cap=400)
    Eng-->>Q: JSON
    Q->>Q: put(Key(generation, turn=N+1, choiceId, promptHash), report)

    Note over UI: 플레이어가 선택지를 확정하거나 자유 명령을 입력
    UI->>TM: choiceResolved / interpretCommand
    TM->>Q: prioritize(choiceId)
    TM->>S: submit(command, COMMAND_INTERPRETER, FOREGROUND)
    S->>S: 실행 중인 SPECULATIVE 작업 선점, 레인 맨 앞에 재대기

    Note over UI: 플레이어가 [턴 종료] 버튼 클릭
    TM->>Q: acquire(turn=N+1, candidate) [비중단, 엔진 접근 없음]
    alt 캐시 히트
        Q-->>TM: Briefing.Generated
        TM-->>UI: 즉시 AI 브리핑 렌더링
    else 캐시 미스
        Q-->>TM: Briefing.Fallback(reason)
        TM-->>UI: 템플릿 브리핑 렌더링
    end
```

### 4.2 협력적 취소 제어 (Cooperative Cancellation)
플레이어가 다른 행동을 취하면 C++ 추론 루프의 `std::atomic<bool> is_cancelled` 플래그를 매 토큰 디코딩 후 확인해 **다음 토큰 경계(≈ 디코드 1스텝, 20~100ms)**에서 탈출합니다. 프리필 도중에는 토큰 경계가 없으므로 `llama_set_abort_callback`으로 배치 단위 중단을 건다. 취소 시 중간 결과는 버려 배터리·메모리 낭비를 줄이며, "1ms 이내" 같은 보증은 하지 않는다.

### 4.3 자유 명령 응답 스트리밍 (Command Reply Path)

자유 텍스트 명령 응답은 선행 생성 대상이 아니며(플레이어가 방금 입력한 문장에 의존), 200~300 토큰 응답을 3초 안에 끝내는 것은 불가능하다. 따라서 3초 타임아웃을 **첫 토큰 데드라인(TTFT)**으로 바꾼다.

| 항목 | 값 |
| :--- | :--- |
| 출력 캡 | 160 토큰 (minified JSON, `official_report` 2문장 · 약 90음절 이내) |
| 표시 방식 | 토큰 단위로 타자기 UI에 스트리밍 (UI_UX_SPEC §3.3, 22ms/글자 ≈ 생성 속도). `disposition`, `minister_title`, `official_report` 순으로 도착 |
| TTFT 데드라인 | ≤ 3초. 첫 토큰이 3초 안에 오지 않으면 취소하고 보류(`deferred`) 결과로 대체. 수치 변동 0, `deferred = true`, 처분은 `REJECTED_IMPOSSIBLE`(UI는 DEFERRED로 표시) |
| 전체 생성 소프트 캡 | 12초(`COMMAND_SOFT_CAP_MS`, 3초 데드라인 포함). 초과 시 생성을 취소하고 같은 보류 결과로 대체. `MAX_TOKENS`로 끊긴 출력은 엄격 파싱만 허용하고 실패하면 보류 |
| 폴백 비율 KPI | PLAYER_EXPERIENCE §8.2 "SLM 폴백 비율 ≤ 10%"는 이 TTFT 데드라인·소프트 캡 초과(와 필터 교체) 비율로 센다 |

명령은 FOREGROUND 레인으로 제출되어 실행 중인 SPECULATIVE 선행 생성을 선점한다(선점된 작업은 취소되지 않고 다시 대기).

---

## 5. 메모리 세이프티 및 발열 거버넌스 (Memory & Thermal Governance)

### 5.1 `mmap` 기반 페이징 (CPU 경로 한정)
- llama.cpp **CPU 경로**는 모델 가중치를 힙이 아닌 파일 백드(File-backed) 클린 페이지로 매핑하므로, 커널이 메모리 압박 때 프로세스를 사살하기 전에 가상 메모리 페이지만 회수할 수 있다.
- **GPU 오프로드 경로**(LiteRT-LM의 Gemma 4 E2B, llama.cpp `n_gpu_layers > 0`)는 가중치가 GPU 버퍼로 복사되어 상주하며 커널이 회수할 수 없다. 이 경로에는 `mmap` 보호가 없으므로 §5.2의 로드 전 점검과 언로드 정책이 유일한 방어선이다.
- 이전 문서의 "LMK 사살 위험 90% 차단"은 근거가 없어 삭제했다. LMK 위험은 실기기 메모리 압박 테스트로 측정한다.

### 5.2 메모리 라이프사이클: 백그라운드 언로드 + `availMem` 폴링

`TRIM_MEMORY_RUNNING_MODERATE / LOW / CRITICAL` 레벨은 deprecated이며 API 34+ 타깃에서는 전달되지 않으므로 의존하지 않는다. 대신 다음 두 가지를 쓴다.

| 신호 | 엔진 대응 행동 | 복구 정책 |
| :--- | :--- | :--- |
| `onTrimMemory(TRIM_MEMORY_UI_HIDDEN)` | 선행 생성 취소, 캐시 폐기, 진행 중인 추론 취소. | 화면 복귀 시 다음 턴부터 선행 생성 재개. |
| `onTrimMemory(TRIM_MEMORY_BACKGROUND)` (이후 `MODERATE`/`COMPLETE`도 동일) | `llama_free(ctx)`·`llama_model_free(model)` 또는 LiteRT-LM 엔진 해제로 모델을 언로드. | 복귀 시 지연 재로드. 재로드 완료 전 턴은 Tier 3 템플릿 (재로드는 5분에 최대 1회, §5.3 히스테리시스). |
| 모델 로드 전 `ActivityManager.getMemoryInfo()`의 `availMem` / `lowMemory` | `availMem`이 모델 예상 풋프린트(§3.2)에 여유분(권장 +30%, 실기기로 조정)을 더한 값보다 작거나 `lowMemory`이면 로드하지 않고 한 단계 아래 티어로 진행 (Tier 1 → Tier 2 → Tier 3). | 다음 턴 시작 시 다시 점검(턴당 1회 폴링, 비용 무시 가능). |

### 5.3 4단계 동적 발열 제어 (Thermal Throttling via PowerManager)

```mermaid
graph LR
    Normal["NONE / LIGHT (정상)<br/>최대 4 스레드 (성능 코어 ≤3 + UI 코어 비움)<br/>Max 400 토큰"] --> Moderate["MODERATE (미열)<br/>3 스레드로 축소<br/>Max 300 토큰"]
    Moderate --> Severe["SEVERE (고열)<br/>선행 생성 중단<br/>소형 모델(Qwen 0.5B)로 전환"]
    Severe --> Critical["CRITICAL (위험)<br/>모델 언로드<br/>Pre-baked DB만 사용"]
```

1. **`THERMAL_STATUS_NONE` / `LIGHT`**: 최대 4스레드(성능 코어 2~3개 + 중간 코어, UI 스레드용 코어는 비움), 출력 캡 400토큰.
2. **`THERMAL_STATUS_MODERATE`**: 3스레드, 출력 캡 300토큰.
3. **`THERMAL_STATUS_SEVERE`**: 선행 생성(pregen) 중단, 소형 모델(Qwen 0.5B CPU)로 전환. 큰 모델 구동 중이면 언로드 후 소형 모델 로드.
4. **`THERMAL_STATUS_CRITICAL`**(및 `EMERGENCY`/`SHUTDOWN`): 모델 언로드, 사전 제작 Room DB만 사용.

**히스테리시스**: 레벨이 올라갈 때는 즉시 적용하고, 내려갈 때는 낮은 레벨이 **60초 연속 유지된 뒤에만** 한 단계씩 내린다. 모델 재로드는 **5분에 최대 1회**로 제한한다(SEVERE ↔ MODERATE를 오가며 모델을 반복 로드·언로드하는 진동 방지). 이 표가 §6.5 코드 샘플과 같은 정책의 단일 정본이다.

---

## 6. 구체적 엔지니어링 구현 명세 (Production Code Specifications)

> 구현 현황: `:core:ai`의 엔진 계약은 `LlmEngine`(`engine/LlmEngine.kt`, `stream(LlmRequest)`)과 `InferenceScheduler`이고 선행 큐는 §6.4의 `SpeculativePreGenQueue`다. §6.1·§6.3의 `LlmEngineInterface`/`LlamaCppJniEngine`은 아직 구현되지 않은 JNI 엔진의 설계안이다.

### 6.1 `LlmEngineInterface.kt` — 공통 인터페이스 (v2.0.0 듀얼 문법 지원)

```kotlin
package com.ironmillennium.core.ai.ondevice

import kotlinx.coroutines.flow.Flow

enum class GrammarType {
    NONE,
    TURN_REPORT_V2,
    COMMAND_INTERPRETER
}

/** 토큰 조각 콜백 (JNI에서 호출). 조각은 항상 완결된 UTF-8 문자열이다. */
fun interface TokenCallback {
    fun onToken(piece: String)
}

interface LlmEngineInterface {
    suspend fun initialize(modelPath: String, config: LlmConfig): Result<Unit>
    suspend fun generate(prompt: String, grammarType: GrammarType = GrammarType.TURN_REPORT_V2): Result<String>
    suspend fun generateWithCustomGrammar(prompt: String, rawGrammar: String? = null, maxTokens: Int): Result<String>
    /** 토큰 단위 스트리밍. 수집이 취소되면 `cancelCurrentInference()`가 호출된다. */
    fun generateStream(prompt: String, grammarType: GrammarType = GrammarType.TURN_REPORT_V2): Flow<String>
    fun cancelCurrentInference()
    fun release()
    fun isLoaded(): Boolean
}

data class LlmConfig(
    val contextWindowTokens: Int = 2048,
    val threadCount: Int = 4,                 // 성능 코어 ≤3 + 중간 코어, UI용 코어는 비움 (§5.3)
    val useGpuAcceleration: Boolean = false,  // llama.cpp CPU 경로 기본값. GPU는 LiteRT-LM 엔진 구현이 담당
    val temperature: Float = 0.65f,
    val topP: Float = 0.90f,
    val maxGenTokens: Int = 400,              // 턴 리포트 하드 캡. 열 MODERATE+ 에서는 300
    val maxCommandTokens: Int = 160           // 자유 명령 응답 하드 캡
)
```

### 6.2 C++ JNI 브릿지 (`llama-bridge.h` & `llama-bridge.cpp`)

#### 헤더 파일 (`llama-bridge.h`)
```cpp
#pragma once

#include <jni.h>
#include <string>
#include <atomic>
#include <memory>

class LlamaNativeContext {
public:
    LlamaNativeContext();
    ~LlamaNativeContext();

    bool loadModel(const std::string& modelPath, int n_ctx, int n_threads, bool use_gpu);
    std::string generate(
        JNIEnv* env,
        jobject callbackObj,
        const std::string& prompt,
        const std::string& grammarRules,
        int maxTokens,
        float temp,
        float topP
    );
    void cancel();
    void release();
    bool isModelLoaded() const;

private:
    struct Impl;
    std::unique_ptr<Impl> pImpl;
};
```

#### 구현 파일 (`llama-bridge.cpp`)

샘플러는 현재 llama.cpp의 샘플러 체인 API(`llama_sampler_chain_init` + `llama_sampler_init_top_k` / `top_p` / `temp` / `dist`, 문법은 `llama_sampler_init_grammar`)를 쓴다. 이전 샘플은 매 토큰 전체 어휘 후보 배열을 만들어 grammar를 top-p보다 먼저 적용했고, 제거된 `llama_sample_*` API를 호출했다. 현재 구성은 저렴한 top-k 샘플을 먼저 하고 grammar는 그 토큰을 검증할 때만 쓰며, 거부된 경우에만 전체 어휘에 grammar를 적용한다. 토큰 조각은 UTF-8 경계에 맞춰 `TokenCallback`으로 스트리밍한다.

```cpp
#include "llama-bridge.h"
#include "llama.h"
#include <android/log.h>
#include <cmath>
#include <vector>

#define TAG "IronMillennium-LlamaNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

// 문자열 끝의 미완성 UTF-8 멀티바이트 시퀀스를 제외한 길이 (JNI NewStringUTF에 깨진 바이트를 넘기지 않기 위함)
static size_t utf8_complete_len(const std::string& s) {
    size_t i = s.size();
    int cont = 0;
    while (i > 0 && cont < 3 && (static_cast<unsigned char>(s[i - 1]) & 0xC0) == 0x80) { i--; cont++; }
    if (i == 0) return s.size();
    unsigned char lead = static_cast<unsigned char>(s[i - 1]);
    int need = lead >= 0xF0 ? 4 : lead >= 0xE0 ? 3 : lead >= 0xC0 ? 2 : 1;
    return need > cont + 1 ? i - 1 : s.size();
}

struct LlamaNativeContext::Impl {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    std::atomic<bool> is_cancelled{false};
    int threads = 4;
};

LlamaNativeContext::LlamaNativeContext() : pImpl(std::make_unique<Impl>()) {}

LlamaNativeContext::~LlamaNativeContext() {
    release();
}

bool LlamaNativeContext::loadModel(const std::string& modelPath, int n_ctx, int n_threads, bool use_gpu) {
    pImpl->threads = n_threads;
    pImpl->is_cancelled.store(false);

    llama_backend_init();

    llama_model_params model_params = llama_model_default_params();
    model_params.use_mmap = true; // CPU 경로 한정: 파일 백드 클린 페이지 (GPU 오프로드 시 가중치는 GPU 버퍼로 복사되어 이 보호가 없음, §5.1)
    if (use_gpu) {
        model_params.n_gpu_layers = 99; // 기기별 편차가 커서 기본 비활성 (LlmConfig.useGpuAcceleration = false)
    }

    pImpl->model = llama_model_load_from_file(modelPath.c_str(), model_params);
    if (!pImpl->model) {
        LOGE("Failed to load model from path: %s", modelPath.c_str());
        return false;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = n_ctx;
    ctx_params.n_threads = n_threads;
    ctx_params.n_threads_batch = n_threads;

    pImpl->ctx = llama_init_from_model(pImpl->model, ctx_params);
    if (!pImpl->ctx) {
        LOGE("Failed to create llama context");
        llama_model_free(pImpl->model);
        pImpl->model = nullptr;
        return false;
    }

    LOGI("Model successfully loaded with mmap: %s", modelPath.c_str());
    return true;
}

std::string LlamaNativeContext::generate(
    JNIEnv* env,
    jobject callbackObj,
    const std::string& prompt,
    const std::string& grammarRules,
    int maxTokens,
    float temp,
    float topP
) {
    if (!pImpl->ctx || !pImpl->model) return "";
    pImpl->is_cancelled.store(false);

    const llama_vocab* vocab = llama_model_get_vocab(pImpl->model);

    // 샘플러: 체인(top_k → top_p → temp → dist) + 별도 grammar 샘플러.
    // 문법을 전체 어휘(수만~15만 후보)에 매 토큰 적용하면 모바일 CPU에서 비싸므로,
    // 체인으로 먼저 샘플한 뒤 문법이 허용하는지만 확인하고 거부될 때만 전체 어휘에 grammar를 적용한다
    // (llama.cpp common_sampler의 grammar-after-sampling 방식).
    llama_sampler* chain = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(chain, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(chain, llama_sampler_init_top_p(topP, 1));
    llama_sampler_chain_add(chain, llama_sampler_init_temp(temp));
    llama_sampler_chain_add(chain, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    llama_sampler* grammar = grammarRules.empty()
        ? nullptr
        : llama_sampler_init_grammar(vocab, grammarRules.c_str(), "root");
    auto cleanup = [&]() {
        llama_sampler_free(chain);
        if (grammar) llama_sampler_free(grammar);
    };

    // 1. 프롬프트 토큰화
    std::vector<llama_token> tokens_list(prompt.size() + 16);
    int n_tokens = llama_tokenize(vocab, prompt.c_str(), prompt.length(), tokens_list.data(), tokens_list.size(), true, false);
    if (n_tokens < 0) {
        tokens_list.resize(-n_tokens);
        n_tokens = llama_tokenize(vocab, prompt.c_str(), prompt.length(), tokens_list.data(), tokens_list.size(), true, false);
    }
    tokens_list.resize(n_tokens);

    // 2. KV 캐시 초기화 및 프롬프트 평가 (공통 프리픽스 재사용 최적화는 §3.2 참조)
    llama_memory_clear(llama_get_memory(pImpl->ctx), true);
    llama_batch batch = llama_batch_get_one(tokens_list.data(), tokens_list.size());
    if (llama_decode(pImpl->ctx, batch) != 0) {
        LOGE("llama_decode failed for prompt batch");
        cleanup();
        return "";
    }

    // 스트리밍 콜백 (nullable). 토큰 조각이 UTF-8 문자 중간에서 끊길 수 있으므로 완결된 부분만 전달한다.
    jmethodID onToken = callbackObj
        ? env->GetMethodID(env->GetObjectClass(callbackObj), "onToken", "(Ljava/lang/String;)V")
        : nullptr;
    std::string result_text, pending;
    std::vector<llama_token_data> candidates; // 거부 경로에서만 채운다
    int generated_count = 0;

    // 3. 토큰 디코딩 루프 (maxTokens가 하드 캡)
    while (generated_count < maxTokens) {
        if (pImpl->is_cancelled.load(std::memory_order_relaxed)) {
            LOGI("Inference cancelled mid-generation at token %d", generated_count);
            break;
        }

        llama_token new_token = llama_sampler_sample(chain, pImpl->ctx, -1);

        if (grammar) {
            llama_token_data single{new_token, 1.0f, 0.0f};
            llama_token_data_array single_p = { &single, 1, -1, false };
            llama_sampler_apply(grammar, &single_p);
            if (single.logit == -INFINITY) { // 문법 거부: 드문 경로, 전체 어휘에 grammar 적용 후 재샘플
                const float* logits = llama_get_logits_ith(pImpl->ctx, -1);
                const int n_vocab = llama_vocab_n_tokens(vocab);
                candidates.resize(n_vocab);
                for (llama_token id = 0; id < n_vocab; id++) candidates[id] = {id, logits[id], 0.0f};
                llama_token_data_array full_p = { candidates.data(), candidates.size(), -1, false };
                llama_sampler_apply(grammar, &full_p);
                llama_sampler_apply(chain, &full_p);
                new_token = full_p.data[full_p.selected].id;
            }
        }

        if (llama_vocab_is_eog(vocab, new_token)) {
            break;
        }
        if (grammar) {
            llama_sampler_accept(grammar, new_token);
        }

        char token_buf[128];
        int n_chars = llama_token_to_piece(vocab, new_token, token_buf, sizeof(token_buf), 0, false);
        if (n_chars > 0) {
            pending.append(token_buf, n_chars);
            size_t n_ok = utf8_complete_len(pending);
            if (n_ok > 0) {
                std::string piece = pending.substr(0, n_ok);
                pending.erase(0, n_ok);
                result_text += piece;
                if (onToken) {
                    jstring js = env->NewStringUTF(piece.c_str());
                    env->CallVoidMethod(callbackObj, onToken, js);
                    env->DeleteLocalRef(js);
                }
            }
        }

        batch = llama_batch_get_one(&new_token, 1);
        if (llama_decode(pImpl->ctx, batch) != 0) {
            break;
        }

        generated_count++;
    }

    cleanup();
    return result_text; // 캡에 걸려 끊긴 JSON일 수 있음 → JsonGuardFallbackParser가 복구
}

void LlamaNativeContext::cancel() {
    pImpl->is_cancelled.store(true);
}

void LlamaNativeContext::release() {
    if (pImpl->ctx) {
        llama_free(pImpl->ctx);
        pImpl->ctx = nullptr;
    }
    if (pImpl->model) {
        llama_model_free(pImpl->model);
        pImpl->model = nullptr;
    }
    llama_backend_free();
}

bool LlamaNativeContext::isModelLoaded() const {
    return pImpl->ctx != nullptr && pImpl->model != nullptr;
}

// JNI 외부 함수 바인딩
extern "C" JNIEXPORT jlong JNICALL
Java_com_ironmillennium_core_ai_ondevice_LlamaCppJniEngine_nativeInit(JNIEnv* env, jobject thiz) {
    auto* ctx = new LlamaNativeContext();
    return reinterpret_cast<jlong>(ctx);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_ironmillennium_core_ai_ondevice_LlamaCppJniEngine_nativeLoad(
    JNIEnv* env, jobject thiz, jlong ptr, jstring path, jint n_ctx, jint n_threads, jboolean use_gpu
) {
    auto* ctx = reinterpret_cast<LlamaNativeContext*>(ptr);
    const char* nativePath = env->GetStringUTFChars(path, nullptr);
    bool ok = ctx->loadModel(nativePath, n_ctx, n_threads, use_gpu);
    env->ReleaseStringUTFChars(path, nativePath);
    return ok;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ironmillennium_core_ai_ondevice_LlamaCppJniEngine_nativeGenerate(
    JNIEnv* env, jobject thiz, jlong ptr, jstring prompt, jstring grammar, jint maxTokens, jfloat temp, jfloat topP, jobject callback
) {
    auto* ctx = reinterpret_cast<LlamaNativeContext*>(ptr);
    const char* nativePrompt = env->GetStringUTFChars(prompt, nullptr);
    const char* nativeGrammar = grammar ? env->GetStringUTFChars(grammar, nullptr) : "";
    
    std::string out = ctx->generate(env, callback, nativePrompt, nativeGrammar, maxTokens, temp, topP);
    
    env->ReleaseStringUTFChars(prompt, nativePrompt);
    if (grammar) env->ReleaseStringUTFChars(grammar, nativeGrammar);
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_ironmillennium_core_ai_ondevice_LlamaCppJniEngine_nativeCancel(JNIEnv* env, jobject thiz, jlong ptr) {
    auto* ctx = reinterpret_cast<LlamaNativeContext*>(ptr);
    if (ctx) ctx->cancel();
}

extern "C" JNIEXPORT void JNICALL
Java_com_ironmillennium_core_ai_ondevice_LlamaCppJniEngine_nativeRelease(JNIEnv* env, jobject thiz, jlong ptr) {
    auto* ctx = reinterpret_cast<LlamaNativeContext*>(ptr);
    if (ctx) {
        delete ctx;
    }
}
```

### 6.3 `LlamaCppJniEngine.kt` — Kotlin 런타임 구현체 (듀얼 GBNF 바인딩)

```kotlin
package com.ironmillennium.core.ai.ondevice

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class LlamaCppJniEngine : LlmEngineInterface {

    private var nativeHandle: Long = 0L
    private var isModelReady: Boolean = false

    private val grammarTurnReportV2: String by lazy { loadGrammarFromAssets("turn_report_v2.gbnf") }
    private val grammarCommandInterpreter: String by lazy { loadGrammarFromAssets("command_interpreter.gbnf") }

    companion object {
        init {
            System.loadLibrary("llama-bridge")
        }
    }

    override suspend fun initialize(modelPath: String, config: LlmConfig): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(modelPath)
            require(file.exists() && file.length() > 0) { "Model file not found or empty: $modelPath" }

            if (nativeHandle == 0L) {
                nativeHandle = nativeInit()
            }
            this@LlamaCppJniEngine.config = config

            val success = nativeLoad(
                ptr = nativeHandle,
                path = modelPath,
                nCtx = config.contextWindowTokens,
                nThreads = config.threadCount,
                useGpu = config.useGpuAcceleration
            )

            if (!success) {
                throw IllegalStateException("llama.cpp failed to load model from $modelPath")
            }

            isModelReady = true
        }
    }

    private var config = LlmConfig()

    private fun grammarFor(type: GrammarType): String? = when (type) {
        GrammarType.TURN_REPORT_V2 -> grammarTurnReportV2
        GrammarType.COMMAND_INTERPRETER -> grammarCommandInterpreter
        GrammarType.NONE -> null
    }

    // 자유 명령은 160, 턴 리포트는 400(열 MODERATE+ 에서는 호출 측이 config.maxGenTokens를 300으로 낮춤)
    private fun capFor(type: GrammarType): Int =
        if (type == GrammarType.COMMAND_INTERPRETER) config.maxCommandTokens else config.maxGenTokens

    override suspend fun generate(prompt: String, grammarType: GrammarType): Result<String> =
        generateWithCustomGrammar(prompt, grammarFor(grammarType), capFor(grammarType))

    override suspend fun generateWithCustomGrammar(prompt: String, rawGrammar: String?, maxTokens: Int): Result<String> =
        withContext(Dispatchers.Default) {
            runCatching {
                check(isModelReady && nativeHandle != 0L) { "Engine not initialized" }
                nativeGenerate(nativeHandle, prompt, rawGrammar, maxTokens, config.temperature, config.topP, null)
            }
        }

    // 토큰 조각을 JNI 콜백으로 받아 흘려보낸다. 수집 취소(플레이어 행동 변경) 시 다음 토큰 경계에서 중단.
    override fun generateStream(prompt: String, grammarType: GrammarType): Flow<String> = callbackFlow {
        check(isModelReady && nativeHandle != 0L) { "Engine not initialized" }
        val job = launch(Dispatchers.Default) {
            runCatching {
                nativeGenerate(nativeHandle, prompt, grammarFor(grammarType), capFor(grammarType),
                    config.temperature, config.topP, TokenCallback { trySend(it) })
            }
            close()
        }
        awaitClose {
            cancelCurrentInference()
            job.cancel()
        }
    }

    override fun cancelCurrentInference() {
        if (nativeHandle != 0L) {
            nativeCancel(nativeHandle)
        }
    }

    override fun release() {
        if (nativeHandle != 0L) {
            nativeRelease(nativeHandle)
            nativeHandle = 0L
            isModelReady = false
        }
    }

    override fun isLoaded(): Boolean = isModelReady

    private fun loadGrammarFromAssets(fileName: String): String {
        return javaClass.classLoader?.getResourceAsStream("assets/grammars/$fileName")?.bufferedReader()?.use { it.readText() } ?: ""
    }

    private external fun nativeInit(): Long
    private external fun nativeLoad(ptr: Long, path: String, nCtx: Int, nThreads: Int, useGpu: Boolean): Boolean
    private external fun nativeGenerate(ptr: Long, prompt: String, grammar: String?, maxTokens: Int, temp: Float, topP: Float, callback: TokenCallback?): String
    private external fun nativeCancel(ptr: Long)
    private external fun nativeRelease(ptr: Long)
}
```

### 6.4 `SpeculativePreGenQueue.kt` — 선행 큐 구현체 (엔진은 `InferenceScheduler`가 단일 소유)

```kotlin
package com.ironmillennium.core.ai.pregen

sealed interface Briefing {
    val report: TurnNarrativeReport
    data class Generated(override val report: TurnNarrativeReport, val strict: Boolean) : Briefing
    data class Fallback(override val report: TurnNarrativeReport, val reason: MissReason) : Briefing
}

enum class MissReason { NOT_REQUESTED, QUEUED, IN_FLIGHT, FAILED, STALE, PAUSED, CLOSED, OVER_BUDGET }

data class Candidate(val choiceId: String, val prompt: PromptParts, val priority: Int = 0)

data class PreGenKey(val generation: Long, val turn: Int, val choiceId: String, val promptHash: Long)

class SpeculativePreGenQueue(
    private val scheduler: InferenceScheduler,     // FOREGROUND/SPECULATIVE 레인으로 엔진 호출을 직렬화
    private val fallbackProvider: (turn: Int, choiceId: String) -> TurnNarrativeReport,
    @Volatile var profile: SamplingParams,         // 발열 하향 시 다음 작업부터 적용
    val cacheCapacity: Int = 8,
    private val bounds: ModifierBounds = ModifierBounds()
) : AutoCloseable {
    /** 이전 라운드를 invalidate한 뒤 고유 후보를 최대 cacheCapacity건 큐에 넣는다. 400 토큰 초과 프롬프트는 OVER_BUDGET. */
    fun beginSpeculation(turn: Int, candidates: List<Candidate>): EnqueueResult
    /** 대기 중인 후보를 다른 모든 후보보다 앞으로 옮긴다. */
    fun prioritize(choiceId: String)
    /** 비중단·엔진 접근 없음. 히트면 Generated, 미스면 사유가 붙은 Fallback. */
    fun acquire(turn: Int, candidate: Candidate): Briefing
    /** 지금 생성 중인 후보의 토큰 미리보기. */
    fun streamInFlight(turn: Int, candidate: Candidate): Flow<String>?
    /** generation++ 후 대기·진행·캐시 결과를 모두 버린다. 늦게 끝난 옛 generation 결과는 기록되지 않는다. */
    fun invalidate()
    /** 새 작업 시작을 멈추고 진행 중 작업을 취소해 다시 대기시킨다. resume()으로 재개. */
    fun pause()
    fun resume()
}
```

> 자유 명령은 큐를 거치지 않는다. `AiGameMaster.interpretCommand`가 FOREGROUND 레인에 제출하고 첫 토큰을 `withTimeoutOrNull(3_000)`으로 기다려 TTFT 데드라인을, 전체 `withTimeoutOrNull(12_000)`로 소프트 캡을 적용하며 초과 시 보류 결과를 돌려준다(§4.3). 워커는 `Throwable`에도 죽지 않고(해당 작업만 `FAILED`), 스케줄러는 자기 scope가 취소되면 대기 작업을 `CANCELLED`로 끝낸다.

### 6.5 `ThermalMemoryMonitor.kt` — 발열 및 메모리 실시간 거버넌스

발열 정책은 §5.3 표와 동일하다(MODERATE → 3스레드 + 출력 캡 300, SEVERE → 선행 생성 중단 + 소형 모델, CRITICAL → 언로드 + Room DB만). 레벨 상승은 즉시, 하강은 60초 유지 후 한 단계씩, 모델 재로드는 5분에 최대 1회.

```kotlin
package com.ironmillennium.core.ai.ondevice

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

class ThermalMemoryMonitor(
    private val context: Context,
    private val onActionRequired: (Action) -> Unit
) : ComponentCallbacks2 {

    enum class Level { NORMAL, MODERATE, SEVERE, CRITICAL }

    sealed interface Action {
        data class Throttle(val level: Level) : Action  // NORMAL: 4스레드·캡 400 / MODERATE: 3스레드·캡 300
        object PausePreGenAndUseSmallModel : Action     // SEVERE
        object UnloadModelToDatabaseFallback : Action   // CRITICAL, 백그라운드, availMem 부족
        object ClearPreGenCache : Action                // TRIM_MEMORY_UI_HIDDEN
    }

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val handler = Handler(Looper.getMainLooper())

    private var applied = Level.NORMAL
    private var lastStatus = PowerManager.THERMAL_STATUS_NONE
    private var lastModelReloadMs = Long.MIN_VALUE / 2

    fun register() {
        context.registerComponentCallbacks(this)
        powerManager.addThermalStatusListener { status ->
            lastStatus = status
            reevaluate()
        }
    }

    fun unregister() {
        context.unregisterComponentCallbacks(this)
        handler.removeCallbacksAndMessages(null)
    }

    private fun Int.toLevel() = when {
        this >= PowerManager.THERMAL_STATUS_CRITICAL -> Level.CRITICAL
        this == PowerManager.THERMAL_STATUS_SEVERE -> Level.SEVERE
        this == PowerManager.THERMAL_STATUS_MODERATE -> Level.MODERATE
        else -> Level.NORMAL // NONE, LIGHT
    }

    // 상승은 즉시, 하강은 낮은 레벨이 60초 유지된 뒤에만 한 단계씩 (히스테리시스)
    private fun reevaluate() {
        handler.removeCallbacksAndMessages(null)
        val target = lastStatus.toLevel()
        when {
            target > applied -> apply(target)
            target < applied -> handler.postDelayed({
                val stepDown = Level.values()[applied.ordinal - 1]
                if (lastStatus.toLevel() <= stepDown && canReloadModel()) apply(stepDown)
                reevaluate()
            }, 60_000L)
        }
    }

    // 모델 재로드는 5분에 최대 1회 (SEVERE <-> MODERATE 진동 방지)
    private fun canReloadModel(): Boolean =
        SystemClock.elapsedRealtime() - lastModelReloadMs >= 5 * 60_000L

    private fun apply(level: Level) {
        val modelChanges = (applied == Level.SEVERE || applied == Level.CRITICAL) || level >= Level.SEVERE
        applied = level
        if (modelChanges) lastModelReloadMs = SystemClock.elapsedRealtime()
        onActionRequired(
            when (level) {
                Level.NORMAL, Level.MODERATE -> Action.Throttle(level)
                Level.SEVERE -> Action.PausePreGenAndUseSmallModel
                Level.CRITICAL -> Action.UnloadModelToDatabaseFallback
            }
        )
    }

    /** 모델 로드 전 호출: availMem이 필요 풋프린트(+여유분)보다 작거나 lowMemory이면 false → 한 단계 아래 티어로. */
    fun hasMemoryFor(requiredBytes: Long): Boolean {
        val info = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        return !info.lowMemory && info.availMem >= requiredBytes
    }

    // TRIM_MEMORY_RUNNING_* 는 deprecated이며 API 34+ 에서 전달되지 않으므로 사용하지 않는다.
    override fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> // BACKGROUND / MODERATE / COMPLETE
                onActionRequired(Action.UnloadModelToDatabaseFallback)
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ->
                onActionRequired(Action.ClearPreGenCache)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {}
    override fun onLowMemory() {
        onActionRequired(Action.UnloadModelToDatabaseFallback)
    }
}
```

---

## 7. SoC 호환성 및 하드웨어 매트릭스 (SoC Compatibility Matrix)

TPS는 모두 **추정치 — 실기기 벤치마크로 확정 필요**이다. Gemma 4 E2B GPU는 벤더 공개 참고치(Galaxy S26 Ultra, ~52 tok/s)만 있으며 아래 SoC별 값은 없다(실측 전까지 "평가 대상"으로 표기). 스레드 수는 성능 코어 최대 2~3개 + 필요 시 중간 코어이고 UI 스레드용 코어를 최소 1개 비운다.

| SoC 칩셋군 | 대표 기종 | 권장 모델 (엔진) | 하드웨어 백엔드 | 예상 TPS (추정치) | 메모리 마진 | 권장 스레드 수 (CPU 경로) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Snapdragon 8 Gen 2 / Gen 3** | Galaxy S23/S24, OnePlus 12 | Gemma 4 E2B (LiteRT-LM) 평가 / 폴백 Qwen 2.5 0.5B Q4_0 | GPU / ARM NEON | E2B: 실측 필요 · 0.5B CPU: 25 ~ 45 | 여유 (8~16GB RAM) | 3~4 (성능 코어 ≤3) |
| **Snapdragon 8 Gen 1 / 888** | Galaxy S22, S21 | Qwen 2.5 0.5B Q4_0 (llama.cpp) | ARM NEON CPU | 18 ~ 35 | 보통 (8GB RAM, 발열 주의) | 3 |
| **MediaTek Dimensity 9200 / 9300** | Vivo X100, Xiaomi 13T Pro | Gemma 4 E2B (LiteRT-LM) 평가 / 폴백 Qwen 2.5 0.5B Q4_0 | GPU / ARM NEON | E2B: 실측 필요 · 0.5B CPU: 22 ~ 42 | 여유 (12GB+ RAM) | 3~4 (Cortex-X4/A720 중 성능 코어 ≤3) |
| **Google Tensor G2 / G3 / G4** | Pixel 7, 8, 9 Pro | Qwen 2.5 0.5B Q4_0 (llama.cpp) | ARM NEON CPU | 15 ~ 30 | 여유 (12GB RAM, 스로틀링 빠름) | 3 |
| **Exynos 2200 / 2400** | Galaxy S22(EU), S24 | Qwen 2.5 0.5B Q4_0 (llama.cpp) | ARM NEON CPU | 15 ~ 30 | 보통 (8~12GB RAM) | 3 |
| **보급형 (Snapdragon 6/7, Helio G99)**| Galaxy A34/A54, 저가 태블릿 | **4~6GB RAM 티어**: Qwen 2.5 0.5B Q4_0, CPU 전용 (또는 Pre-baked DB) | Pure CPU (ARM NEON) | 8 ~ 15 | 타이트 (4~6GB RAM) | 2 (UI 렌더링 코어 보장) |

---

## 8. 최종 엔지니어링 체크리스트 (Engineering Checklist v2.0.0)

* [x] **엄격한 토큰 예산**: 입력 400 토큰 하드 실링(고정 약 285 + 가변 ≤ 55, 최악 339), 출력 400 토큰 하드 캡(MODERATE+ 300, 명령 160). 토큰 수와 TTFT는 추정치이며 실토크나이저·실기기로 확정.
* [x] **퍼스널리티 전환 비용**: 시스템 프롬프트를 맨 앞 고정 프리픽스로 두고 시드는 그 뒤에 배치. 전환 비용은 일반 턴 프리필과 같다(프레임 속도는 실기기에서 측정할 목표).
* [x] **듀얼 GBNF 문법 강제**: `turn_report_v2.gbnf` 및 `command_interpreter.gbnf`를 llama.cpp 샘플러 체인으로 적용(LiteRT-LM 경로는 JsonGuard).
* [x] **선행 생성 큐**: 단일 분기(세션 기준)·generation 무효화·`InferenceScheduler` 단일 소유자(FOREGROUND가 SPECULATIVE 선점). 히트 즉시, 미스 템플릿 폴백. 자유 명령은 TTFT ≤ 3초 + 160토큰 캡 + 12초 소프트 캡(초과 시 보류).
* [x] **메모리 및 발열 거버넌스**: 백그라운드 언로드(`TRIM_MEMORY_UI_HIDDEN/BACKGROUND`), 로드 전 `availMem`/`lowMemory` 점검, 4단계 발열 스케일링(히스테리시스 60초, 재로드 5분 1회), 비상 시 Tier 3 Room DB 전환.
* [x] **모델 전달**: 선택 사항. 기본 설치에는 모델이 없고(Tier 3), 설정에서 고를 때만 온디맨드로 받는다. 선택하지 않으면 네트워크를 쓰지 않는다(§9).
* [ ] **백업 제외**: 모델 경로를 자동 백업·기기 간 이전에서 제외(§9.3). Android 앱 모듈 생성 시 적용.

---

## 9. 모델 전달 및 다운로드 예산 (Model Delivery & Download Budget)

[CONTENT_PLAN.md §3.6](CONTENT_PLAN.md)와 [ARCHITECTURE.md §4.3](ARCHITECTURE.md)이 이 절을 참조한다. **모델은 선택 사항이다.** APK와 설치 직후에는 모델이 없고, 플레이어가 설정(UI_UX_SPEC 모델 설정 화면)에서 모델을 고를 때만 온디맨드로 받는다. 이 다운로드가 유일한 네트워크 사용이며, 받지 않으면 네트워크를 쓰지 않는다.

### 9.1 Google Play 한도 (2026-10-12 Play Console 도움말 기준 확인값)

| 항목 | 한도 |
| :--- | :--- |
| 베이스 모듈 | 500 MB |
| 에셋 팩 1개 | 1.5 GB |
| install-time 팩 합계 | 4 GB |
| fast-follow / on-demand 팩 합계 | 30 GB |

install-time 팩은 설치 시 팩 크기의 약 2배 디스크 여유가 필요하다(이 게임은 install-time 팩에 모델을 넣지 않는다). 한도는 정책 변경 가능성이 있으므로 출시 전에 다시 확인한다.

### 9.2 모델별 전달 방식과 사용 조건

| 옵션 | 용량 | 사용 조건 | 전달 |
| :--- | ---: | :--- | :--- |
| NONE — AI 서술 끔 (기본 템플릿) | 0 | 항상 가능. **기본 선택** | 없음 |
| Qwen 2.5 0.5B GGUF Q4_0 (llama.cpp, CPU) | 약 0.4 GB | 총 RAM 4 GB 이상, 여유 저장 공간 0.4 GB + 0.5 GB 여유분 | on-demand 팩 1개 (1.5 GB 한도 이내) |
| Gemma 4 E2B `.litertlm` (LiteRT-LM, GPU) | 2.59 GB | 총 RAM 6 GB 이상, GPU 가속 호환, 여유 저장 공간 2 × 2.59 GB + 0.5 GB 여유분 | 팩 1개 한도(1.5 GB)를 넘으므로 **on-demand 팩 2개로 분할**(각 약 1.3 GB, 앱에서 병합 후 SHA-256 검증) 또는 **Play for On-device AI의 AI 팩(기기 타깃팅, 베타)** 사용. AI 팩은 베타라 한도·정책을 별도로 확인 |

- 옵션 목록은 이 기기가 실행할 수 있는 것만 선택 가능하게 둔다. 쓸 수 없는 옵션은 숨기지 않고 사유("RAM 6GB 이상 필요", "GPU 가속 미지원", "저장 공간 N GB 부족")를 붙여 비활성으로 보인다. 추천은 쓸 수 있는 옵션 중 가장 높은 것이지만 선택 상태는 항상 NONE에서 시작한다(옵트인).
- 병합 시 분할 팩 원본과 병합 결과가 동시에 디스크에 있으므로 일시적으로 모델 크기의 약 2배(Gemma 4 E2B는 약 5.2 GB) 여유가 필요하다. 이미 설치된 모델은 이 저장 공간 조건을 다시 검사하지 않는다.
- 전달은 앱 설치 직후가 아니라 **설정에서 모델을 선택한 시점**에 시작한다. 스크립트 고정 턴(PLAYER_EXPERIENCE §1.2)은 다운로드 시간을 덮는 용도가 아니다. 다운로드 중이거나 실패한 동안에도 게임은 중단 없이 Tier 3 템플릿으로 진행하고, 설치가 끝나 로드에 성공하면 다음 턴부터 모델을 쓴다.

### 9.3 백업 제외

모델 파일은 Android 자동 백업과 기기 간 이전에서 뺀다. 클라우드 백업은 앱당 25 MB 한도라서 모델이 포함되면 세이브까지 백업되지 않는다. 기기 간 이전은 용량 제한이 없어 2.6 GB를 그대로 복사한다. 모델은 설정에서 다시 받을 수 있으므로 백업할 이유가 없다. 세이브 DB는 계속 백업 대상으로 둔다.

- 앱이 직접 쓰는 모델 파일(분할 팩 병합 결과 등)은 `files/models/` 아래에만 둔다.
- Play 에셋 팩 경로는 구현 시 `AssetPackLocation.assetsPath()`로 실제 위치를 확인하고, 앱 데이터 영역 안이면 아래 규칙에 그 경로를 추가한다.

`AndroidManifest.xml`의 `<application>`에 `android:dataExtractionRules="@xml/data_extraction_rules"`(Android 12+)와 `android:fullBackupContent="@xml/backup_rules"`(Android 11 이하)를 지정한다. `android:hasFragileUserData`는 켜지 않는다. 켜면 앱 삭제 시 "데이터 유지"를 고를 수 있어 모델이 남는다.

`res/xml/data_extraction_rules.xml`:

```xml
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="file" path="models/" />
    </cloud-backup>
    <device-transfer>
        <exclude domain="file" path="models/" />
    </device-transfer>
</data-extraction-rules>
```

`res/xml/backup_rules.xml`:

```xml
<full-backup-content>
    <exclude domain="file" path="models/" />
</full-backup-content>
```

### 9.4 라이선스

Gemma 4와 Qwen2.5는 모두 Apache 2.0이다. 앱 정보 화면에 라이선스 고지(NOTICE)를 포함한다.

### 9.5 설정 화면의 다운로드 흐름 (Android 구현 명세)

코드 범위는 플랫폼 독립 코어(카탈로그·사용 가능 판정·선호 해소)까지다. 다운로드 매니저는 Android 모듈에서 구현한다. 옵션 행마다 아래 상태를 가진다.

| 상태 | 표시 | 가능한 동작 |
| :--- | :--- | :--- |
| 미설치 | 용량 + 사용 가능 여부/사유 | 선택(다운로드 시작) |
| 다운로드 중 | 진행률 n% | 취소 |
| 설치됨 | 설치됨 (선택 중이면 "사용 중") | 선택, 삭제 |
| 실패 | 실패 사유 한 줄 | 다시 시도 |

- **저장 공간 사전 검사**: 시작 전에 `StatFs`로 §9.2 조건을 확인한다. 부족하면 시작하지 않고 부족한 양("저장 공간 N GB 부족")을 보인다.
- **셀룰러 확인**: Wi-Fi가 아닌 연결이면 용량을 알리는 확인 대화상자를 한 번 거친다. 거부하면 다운로드하지 않고 선호는 바뀌지 않는다. 앱 자체는 서버와 통신하지 않으며 다운로드는 Play 전달 API로만 한다.
- **취소와 실패**: 취소·실패는 게임 진행을 막지 않는다(Tier 3 유지). 중단된 다운로드는 Play 에셋 전달이 재개한다. 실패가 반복돼도 선호값은 유지하고 §2.2의 해소 규칙대로 하위 옵션이나 NONE으로 진행하며 한 줄 안내를 보인다.
- **모델 삭제**: 설치된 모델 행의 삭제 동작으로 `files/models/`(및 Play 팩 경로의 앱 소유 사본)를 지워 공간을 돌려받는다. 사용 중인 모델을 지우면 선호가 NONE으로 바뀌고 다음 턴부터 템플릿으로 진행한다.
- **선택 변경 시점**: 설치된 모델을 고르면 다음 턴 경계에서 로드하고, 설치되지 않은 모델을 고르면 다운로드를 시작한다. 진행 중인 추론은 끊지 않는다.
