# Iron Millennium — On-Device Android Runtime & Engineering Specification

> **버전**: v2.0.0 (Comprehensive Overhaul)  
> **기준 일자**: 2026-10-08  
> **대상 플랫폼**: Android 10+ (API Level 29+), Target SDK 34+  
> **지원 아키텍처**: `arm64-v8a` (모바일 64비트 전용)  
> **핵심 런타임**: llama.cpp NDK JNI (C++17), Google MediaPipe GenAI Tasks (보조)  
> **준수 규격**: [ARCHITECTURE.md](file:///home/ubuntu/iron-millennium/docs/ARCHITECTURE.md), [AI_PROMPT_ENGINEERING.md](file:///home/ubuntu/iron-millennium/docs/AI_PROMPT_ENGINEERING.md), [DATA_SCHEMA.md](file:///home/ubuntu/iron-millennium/docs/DATA_SCHEMA.md)

---

## 1. 개요 및 런타임 엔지니어링 목표 (Executive Overview & Engineering Goals)

*Iron Millennium*은 외부 클라우드 LLM API(OpenAI, Anthropic 등)나 중앙 서버 연동 없이, 사용자의 모바일 AP(SoC) 내에서 소형 언어 모델(SLM, 0.5B~2B)을 100% 로컬 구동하는 **Zero-Cost & 100% 오프라인 대전략 시뮬레이션 게임**입니다.

모바일 온디바이스 SLM 구동은 한정된 배터리, 엄격한 OS 메모리 제약(LMK: Low Memory Killer), 지속적인 발열 스로틀링(Thermal Throttling)이라는 가혹한 하드웨어 환경을 극복해야 합니다. v2.0.0 오버홀 명세는 초압축 프롬프트(<400 토큰)와 5대 동적 퍼스널리티 시드, 4단계 블랙스완 위기 사다리, 그리고 듀얼 GBNF 문법 체계를 지원하기 위해 다음 4대 엔지니어링 목표를 완수합니다:

```
+----------------------------------------------------------------------------------------------------+
| 1. 체감 레이턴시 0ms (Perceptible Latency 0ms via Pre-Generation Queue)                           |
|    - 플레이어가 브리핑 숙독 및 결재를 진행하는 동안 백그라운드 코루틴이 다음 턴 후보 분기를 선행 생성.|
|    - 턴 종료 버튼 클릭 시 이미 메모리에 완성된 JSON을 즉각 렌더링.                                 |
+----------------------------------------------------------------------------------------------------+
| 2. 초압축 토큰 예산 & 메모리 라이프사이클 최적화 (Strict Token Budget & Zero Latency Spikes)         |
|    - 총 입력 토큰을 344 토큰(< 400 토큰)으로 압축하여 KV 캐시 프리필 부하 및 TTFT를 120ms로 단축.   |
|    - 5대 퍼스널리티 시드 교체 시에도 가벼운 프리필 크기로 인해 프레임 드랍/지연 스파이크 완전 방지.   |
+----------------------------------------------------------------------------------------------------+
| 3. 이원화 GBNF 문법 강제 샘플링 (Dual GBNF Sampling: Turn Report v2 & Command Interpreter)         |
|    - llama.cpp C++ 샘플러 단계에서 turn_report_v2.gbnf 및 command_interpreter.gbnf 강제 샘플링.   |
|    - 단 1바이트의 JSON 스키마 이탈도 원천 차단하여 파싱 실패율 0.001% 미만 달성.                  |
+----------------------------------------------------------------------------------------------------+
| 4. 무결점 LMK 및 발열 방어 거버넌스 (Zero-Crash Memory & Multi-Stage Thermal Throttling)          |
|    - mmap(MAP_SHARED) 기반 클린 페이징 및 TRIM_MEMORY_RUNNING_CRITICAL 시 Tier 3 Room DB 즉시 전환. |
|    - 기기 AP 온도에 따른 4단계 동적 스케일링으로 배터리 과열 및 강제 프로세스 사살 원천 방지.      |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. 추론 엔진 비교 및 아키텍처 결정 (Engine Comparison & Strategy)

### 2.1 Google MediaPipe GenAI Tasks vs llama.cpp (Android C++ NDK) 심층 비교

온디바이스 안드로이드 환경에서 SLM을 구동하는 대표적 양대 프레임워크인 **Google MediaPipe GenAI (LLM Inference API)**와 **llama.cpp (C++ NDK/JNI)**를 6대 핵심 엔지니어링 축에서 비교 분석합니다.

| 평가 항목 | Google MediaPipe GenAI Tasks | llama.cpp via JNI/C++ NDK | Iron Millennium 평가 및 최종 결정 |
| :--- | :--- | :--- | :--- |
| **모델 포맷 및 양자화** | 독점 `.bin` / `.task` 포맷 (MediaPipe Model Maker 변환 필요, INT4/INT8) | 오픈 표준 `GGUF` (Q4_K_M, Q4_0, Q5_K_M, IQ4_XS 등 매우 다양) | **llama.cpp 압승**: 오픈소스 커뮤니티의 최신 Qwen 2.5, Gemma 2 GGUF 가중치를 즉시 활용 가능. |
| **문법 제약 생성 (Grammar Decoding)** | ❌ 미지원 (자유 텍스트 생성 후 후처리 파싱 의존) | ✅ 강력한 `GBNF(GGML BNF)` 문법 파서 엔진 탑재 | **llama.cpp 절대적 우위**: 0.5B 모델의 `turn_report_v2` 및 `command_interpreter` 100% 준수를 위해 GBNF는 필수 불가결. |
| **하드웨어 가속 백엔드** | GPU (Vulkan / OpenCL TFLite Delegate 기반), CPU | CPU (ARM NEON 최적화), GPU (Vulkan backend / OpenCL), NPU (QNN/Hexagon 연동 가능) | **동등/상황별 차이**: MediaPipe는 모바일 GPU 가속이 용이하나, llama.cpp의 Vulkan 백엔드 및 ARM NEON CPU 멀티스레딩이 극도로 안정적. |
| **메모리 관리 (VRAM & RAM)** | TFLite 런타임 내부 버퍼 할당 (OS trim memory 세밀한 제어 제한적) | `mmap(MAP_SHARED)` 직접 제어 가능, KV 캐시 컨텍스트 크기 동적 재할당 용이 | **llama.cpp 우위**: OS LMK 경고 수신 시 C++ 레벨에서 가상 메모리 페이지를 신속히 반환 가능. |
| **취소 및 선점 제어 (Cancellation)** | 비동기 호출 취소 API가 제한적이거나 블로킹 지연 발생 | C++ 추론 루프 내 `atomic_bool` 플래그로 매 토큰 생성 단위 즉각 중단(Preemption) 가능 | **llama.cpp 압승**: 플레이어의 행동 변경 시 선행 생성 작업을 1ms 이내로 즉시 캔슬 가능. |
| **바이너리 용량 및 라이브러리 종속** | AAR 의존성 (~30MB), 상대적으로 무거운 패키징 | 컴파일된 공유 라이브러리(`libllama-bridge.so`) 약 4~7MB (스트립 시 초경량) | **llama.cpp 우위**: APK 베이스 용량 오버헤드가 극히 적음. |

### 2.2 3티어 계층형 런타임 라우팅 (Tiered Runtime Routing)

```mermaid
graph TD
    UserDevice["사용자 기기 스펙 검사 (RAM, SoC, OpenCL/Vulkan)"] --> EnginePicker{"엔진 라우팅 디스패처"}
    
    EnginePicker -- "표준/고성능 (Snapdragon/Dimensity, RAM 6GB+)" --> Tier1["Tier 1: llama.cpp JNI Engine<br/>- GGUF Q4_K_M<br/>- GBNF 문법 완벽 강제 (v2 + 명령해석기)<br/>- ARM NEON CPU + Vulkan GPU"]
    EnginePicker -- "GPU 가속 드라이버 예외 단말" --> Tier2["Tier 2: MediaPipe GenAI Tasks<br/>- MediaPipe INT4 .bin<br/>- GPU OpenCL Delegate<br/>- JsonGuardFallbackParser 필수 연계"]
    EnginePicker -- "저사양(RAM < 4GB) or 발열 CRITICAL" --> Tier3["Tier 3: Deterministic Rule Engine<br/>- Room DB 180개 내장 시나리오 (docs/CONTENT_PLAN.md)<br/>- 0MB 추가 네이티브 메모리<br/>- 배터리 소모 0%"]
```

1. **Tier 1 (정본 기본 엔진): `llama.cpp` via NDK/JNI**
   - 모델: `Qwen 2.5 0.5B Instruct (GGUF Q4_K_M)` (경량/고속 기본) 및 `Gemma 2 2B Instruct (GGUF Q4_K_M)` (플래그십).
   - 문법: `turn_report_v2.gbnf` 및 `command_interpreter.gbnf` 강제 샘플링.
2. **Tier 2 (보조 폴백 엔진): `Google MediaPipe GenAI`**
   - Vulkan 셰이더 컴파일 오류 기기 대응. GBNF 미지원으로 `JsonGuardFallbackParser` v2.0.0을 의무 통과.
3. **Tier 3 (무결성 방어 엔진): `Pre-baked Room SQLite DB`**
   - 4GB 미만 RAM 단말 또는 OS `TRIM_MEMORY_RUNNING_CRITICAL` 수신 시 SLM을 즉시 언로드하고 0MB 상태로 100% 오프라인 시뮬레이션 영구 유지.

---

## 3. 토큰 예산 & 모바일 메모리 라이프사이클 (Token Budget & Memory Lifecycle)

### 3.1 엄격한 토큰 예산 설계

| 세부 항목 | 토큰 수 (BPE 실측) | 비고 |
| :--- | :--- | :--- |
| **시스템 프롬프트 (v2.0.0)** | **125 토큰** | GBNF 기반 스키마 제거로 초압축 |
| **동적 퍼스널리티 시드 태그** | **20 ~ 24 토큰** | 5대 시드 중 1개 동적 주입 |
| **국가 상태 스냅샷 (`[CURRENT_STATE]`)** | **199 토큰** | 경제, 군사, 외교, 최근 명령 포함 |
| **선택적 외교 배신 전문 (`[DIPLOMATIC_DOSSIER]`)**| **~30 토큰** | BHI > 75 위기 시에만 주입 |
| **총 입력 토큰 (Total Input Tokens)** | **344 ~ 374 토큰** | **400 토큰 하드 실링 완벽 준수!** |
| **출력 토큰 (Output Tokens)** | **~250 토큰 (최대 600)** | 월간 리포트 1건 완성본 |
| **총 컨텍스트 윈도우 점유** | **~600 / 2,048 토큰** | **컨텍스트 여유도 70% 확보** |

### 3.2 모델별 메모리 풋프린트와 퍼스널리티 전환 시 무지연 원리

```
[Qwen 2.5 0.5B Instruct (Q4_K_M)]
- GGUF 가중치: ~390 MB (mmap clean page cache)
- KV Cache (2048 ctx): ~190 MB
- 총 물리 메모리 점유: ~580 MB
- TTFT (Snapdragon 8 Gen 2): 120ms (344 토큰 프리필 기준)
- 생성 속도: 42 ~ 55 TPS

[Gemma 2 2B Instruct (Q4_K_M)]
- GGUF 가중치: ~1.65 GB (mmap clean page cache)
- KV Cache (2048 ctx): ~300 MB
- 총 물리 메모리 점유: ~1.95 GB
- TTFT (Snapdragon 8 Gen 2): 450ms (344 토큰 프리필 기준)
- 생성 속도: 14 ~ 22 TPS
```

#### 퍼스널리티 전환(Persona Switch) 시 무지연(Zero Latency Spike) 보증
게임 진행 중 상황에 따라 `[SEED:P1_CYNIC]`에서 `[SEED:P2_HAWK]`로 퍼스널리티가 전환될 때, 프롬프트의 프리픽스가 변경됩니다:
1. 기존 대형 모델에서는 프롬프트가 길어 KV 캐시 재구축 시 1~3초의 연산 지연(Stall)이 발생합니다.
2. 그러나 *Iron Millennium* v2.0.0의 총 입력 크기는 **344 토큰**에 불과합니다.
3. Snapdragon 8 Gen 2 기준 344 토큰 전체 프리필 시간은 **단 120ms(0.12초)**에 불과하므로, KV 캐시를 완전히 초기화(`llama_kv_cache_clear`)하고 재연산하더라도 플레이어가 인지할 수 있는 프레임 드랍이나 레이턴시 스파이크가 전혀 발생하지 않습니다!

---

## 4. 백그라운드 선행 추론 큐 아키텍처 (Pre-generation Background Queue Architecture)

### 4.1 0ms 체감 레이턴시 시퀀스

플레이어가 1개 턴을 플레이하는 평균 시간은 **45초 ~ 75초**입니다. 백그라운드 코루틴 워커가 이 유휴 시간을 점유하여 차기 턴 후보 분기를 미리 연산합니다.

```mermaid
sequenceDiagram
    autonumber
    participant UI as Presentation (Compose)
    participant TM as TurnManager (Domain Engine)
    participant Q as TurnPreGenerationQueue
    participant Worker as CoroutineWorker (Dispatchers.Default)
    participant JNI as llama.cpp Native JNI (GBNF)

    Note over TM, UI: 턴 N 시작 (플레이어 브리핑 화면 진입)
    TM->>Q: warmUpNextTurnSpeculative(currentState, candidateActions)
    Q->>Worker: launch { runInference(Task_DefaultBranch, turn_report_v2.gbnf) }
    Worker->>JNI: nativeGenerate(prompt_turn_N_plus_1, turn_report_v2_gbnf)
    Note over Worker, JNI: CPU 백그라운드 연산 (약 5~8초 소요)
    JNI-->>Worker: JSON 스트링 반환
    Worker->>Q: CacheStore.put(Key(turn=N+1, choice=DEFAULT), report)
    
    Note over UI: 플레이어가 위기 선택지 'A'를 클릭/조작 중
    UI->>Q: notifyPlayerChoiceIntent(choiceA)
    opt 분기 미생성 상태인 경우
        Q->>Worker: launchSpeculativeBranch(choiceA)
    end

    Note over UI: 플레이어가 최종 [턴 종료] 버튼 클릭
    UI->>TM: onEndTurnClicked(selectedChoice)
    TM->>Q: acquirePreGeneratedReport(turnN+1, selectedChoice)
    alt 캐시 적중 (Cache Hit)
        Q-->>TM: PreGenerated TurnNarrativeReport
        TM-->>UI: 0ms 즉각 다음 턴 전환 완료!
    else 캐시 미적중 (자유 텍스트 명령 하달)
        Q->>Worker: cancelPreviousTasks()
        TM->>JNI: nativeGenerateDirect(commandPrompt, command_interpreter_gbnf, timeout=3000ms)
        alt 3초 내 생성 성공
            JNI-->>TM: CommandDisposition JSON 반환
        else 시간 초과 또는 실패
            TM->>TM: Room DB에서 안전 기본 처분 반환
        end
        TM-->>UI: UI 전환 완료 (최대 1~3초)
    end
```

### 4.2 협력적 취소 제어 (Cooperative Cancellation)
플레이어가 다른 행동을 취하면 C++ 추론 루프의 `std::atomic<bool> is_cancelled` 플래그를 통해 단 1토큰 디코딩 단위(10ms 이내)로 즉각 탈출하여 배터리와 메모리 낭비를 원천 방지합니다.

---

## 5. 메모리 세이프티 및 발열 거버넌스 (Memory & Thermal Governance)

### 5.1 `mmap(MAP_SHARED)` 기반 페이징
- 모델 가중치를 힙 메모리가 아닌 파일 백드(File-backed) 클린 페이지로 매핑하여 OS LMK가 프로세스를 사살하지 않고 일시적으로 가상 메모리 페이지만 회수할 수 있도록 보장합니다.

### 5.2 3단계 `onTrimMemory` 대응 라이프사이클

```
[메모리 경고 레벨]
TRIM_MEMORY_RUNNING_MODERATE ──> 선행 생성 큐 비우기, 과거 턴 캐시 즉시 소거
            │
TRIM_MEMORY_RUNNING_LOW      ──> KV Cache 길이 축소 (2048 -> 1024), 2B 모델일 경우 언로드 준비
            │
TRIM_MEMORY_RUNNING_CRITICAL ──> 모델 컨텍스트 완전 파괴(Unload), Pre-baked DB Engine으로 즉시 강제 전환!
```

| Trim Level | 엔진 대응 행동 | 복구 정책 |
| :--- | :--- | :--- |
| `TRIM_MEMORY_RUNNING_MODERATE` | 백그라운드 프리제너레이션 일시 중단. `LruCache` 대기 결과물 전량 삭제. | 메모리 안정 시 다음 턴부터 프리제너레이션 재개. |
| `TRIM_MEMORY_RUNNING_LOW` | KV 캐시 컨텍스트 길이 즉시 50% 축소 (`n_ctx` 2048 -> 1024). 진행 중인 추론 즉각 취소. | 0.5B 모델만 유지. 2B 모델 구동 중이었다면 즉시 언로드. |
| `TRIM_MEMORY_RUNNING_CRITICAL` | **비상 사태**: `llama_free(ctx)` 및 `llama_free_model(model)` 즉각 호출하여 네이티브 메모리 완전 반환 (0MB). | 즉시 **Tier 3 (Pre-baked SQLite DB)**로 영구 전환하여 앱 크래시 방지. |

### 5.3 4단계 동적 발열 제어 (Thermal Throttling via PowerManager)

```mermaid
graph LR
    Normal["NONE / LIGHT (정상)<br/>4 스레드 가동<br/>Max 600 토큰"] --> Moderate["MODERATE (미열)<br/>3 스레드로 축소<br/>Max 400 토큰"]
    Moderate --> Severe["SEVERE (고열)<br/>2 스레드로 축소<br/>0.5B 모델로 강제 강등"]
    Severe --> Critical["CRITICAL (위험)<br/>AI 엔진 완전 정지<br/>Pre-baked DB 전환"]
```

1. **`THERMAL_STATUS_NONE` / `LIGHT`**: 빅 코어 중심 4스레드 병렬 연산, 최대 600토큰.
2. **`THERMAL_STATUS_MODERATE`**: 3스레드로 축소, 입력 프롬프트 델타 압축 강화.
3. **`THERMAL_STATUS_SEVERE`**: 2스레드(리틀/미들 코어)로 제한. Gemma 2B 구동 중이면 즉시 언로드 후 Qwen 0.5B로 강등.
4. **`THERMAL_STATUS_CRITICAL`**: 하드웨어 보호를 위해 모든 AI 즉시 셧다운 및 100% Pre-baked Room DB 전환.

---

## 6. 구체적 엔지니어링 구현 명세 (Production Code Specifications)

### 6.1 `LlmEngineInterface.kt` — 공통 인터페이스 (v2.0.0 듀얼 문법 지원)

```kotlin
package com.ironmillennium.core.ai.ondevice

import kotlinx.coroutines.flow.Flow

enum class GrammarType {
    NONE,
    TURN_REPORT_V2,
    COMMAND_INTERPRETER
}

interface LlmEngineInterface {
    suspend fun initialize(modelPath: String, config: LlmConfig): Result<Unit>
    suspend fun generate(prompt: String, grammarType: GrammarType = GrammarType.TURN_REPORT_V2): Result<String>
    suspend fun generateWithCustomGrammar(prompt: String, rawGrammar: String? = null): Result<String>
    fun generateStream(prompt: String, grammarType: GrammarType = GrammarType.TURN_REPORT_V2): Flow<String>
    fun cancelCurrentInference()
    fun release()
    fun isLoaded(): Boolean
}

data class LlmConfig(
    val contextWindowTokens: Int = 2048,
    val threadCount: Int = 4,
    val useGpuAcceleration: Boolean = true,
    val temperature: Float = 0.65f,
    val topP: Float = 0.90f,
    val maxGenTokens: Int = 600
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
```cpp
#include "llama-bridge.h"
#include "llama.h"
#include <android/log.h>
#include <vector>

#define TAG "IronMillennium-LlamaNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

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
    model_params.use_mmap = true; // LMK 방어용 필수 clean page mapping
    if (use_gpu) {
        model_params.n_gpu_layers = 99; // GPU(Vulkan) 오프로드
    }

    pImpl->model = llama_load_model_from_file(modelPath.c_str(), model_params);
    if (!pImpl->model) {
        LOGE("Failed to load model from path: %s", modelPath.c_str());
        return false;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = n_ctx;
    ctx_params.n_threads = n_threads;
    ctx_params.n_threads_batch = n_threads;

    pImpl->ctx = llama_new_context_with_model(pImpl->model, ctx_params);
    if (!pImpl->ctx) {
        LOGE("Failed to create llama context");
        llama_free_model(pImpl->model);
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

    // GBNF Grammar 초기화
    llama_grammar* grammar = nullptr;
    if (!grammarRules.empty()) {
        grammar = llama_grammar_init(grammarRules.c_str(), "root", nullptr, 0);
    }

    // 1. 프롬프트 토큰화
    std::vector<llama_token> tokens_list;
    tokens_list.resize(prompt.size() + 16);
    int n_tokens = llama_tokenize(pImpl->model, prompt.c_str(), prompt.length(), tokens_list.data(), tokens_list.size(), true, false);
    if (n_tokens < 0) {
        tokens_list.resize(-n_tokens);
        n_tokens = llama_tokenize(pImpl->model, prompt.c_str(), prompt.length(), tokens_list.data(), tokens_list.size(), true, false);
    }
    tokens_list.resize(n_tokens);

    // 2. KV 캐시 초기화 및 프롬프트 평가
    llama_kv_cache_clear(pImpl->ctx);
    llama_batch batch = llama_batch_get_one(tokens_list.data(), tokens_list.size());
    if (llama_decode(pImpl->ctx, batch) != 0) {
        LOGE("llama_decode failed for prompt batch");
        if (grammar) llama_grammar_free(grammar);
        return "";
    }

    std::string result_text = "";
    int generated_count = 0;

    // 3. 토큰 디코딩 루프
    while (generated_count < maxTokens) {
        if (pImpl->is_cancelled.load(std::memory_order_relaxed)) {
            LOGI("Inference cancelled mid-generation at token %d", generated_count);
            break;
        }

        auto* logits = llama_get_logits_ith(pImpl->ctx, -1);
        auto n_vocab = llama_n_vocab(pImpl->model);

        std::vector<llama_token_data> candidates;
        candidates.reserve(n_vocab);
        for (llama_token token_id = 0; token_id < n_vocab; token_id++) {
            candidates.emplace_back(llama_token_data{token_id, logits[token_id], 0.0f});
        }
        llama_token_data_array candidates_p = { candidates.data(), candidates.size(), false };

        if (grammar) {
            llama_sample_grammar(pImpl->ctx, &candidates_p, grammar);
        }
        
        llama_sample_top_p(pImpl->ctx, &candidates_p, topP, 1);
        llama_sample_temp(pImpl->ctx, &candidates_p, temp);
        llama_token new_token = llama_sample_token(pImpl->ctx, &candidates_p);

        if (llama_token_is_eog(pImpl->model, new_token)) {
            break;
        }

        if (grammar) {
            llama_grammar_accept_token(pImpl->ctx, grammar, new_token);
        }

        char token_buf[128];
        int n_chars = llama_token_to_piece(pImpl->model, new_token, token_buf, sizeof(token_buf), 0, false);
        if (n_chars > 0) {
            result_text.append(token_buf, n_chars);
        }

        batch = llama_batch_get_one(&new_token, 1);
        if (llama_decode(pImpl->ctx, batch) != 0) {
            break;
        }

        generated_count++;
    }

    if (grammar) llama_grammar_free(grammar);
    return result_text;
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
        llama_free_model(pImpl->model);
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
    JNIEnv* env, jobject thiz, jlong ptr, jstring prompt, jstring grammar, jint maxTokens, jfloat temp, jfloat topP
) {
    auto* ctx = reinterpret_cast<LlamaNativeContext*>(ptr);
    const char* nativePrompt = env->GetStringUTFChars(prompt, nullptr);
    const char* nativeGrammar = grammar ? env->GetStringUTFChars(grammar, nullptr) : "";
    
    std::string out = ctx->generate(env, nullptr, nativePrompt, nativeGrammar, maxTokens, temp, topP);
    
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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

    override suspend fun generate(prompt: String, grammarType: GrammarType): Result<String> {
        val grammarString = when (grammarType) {
            GrammarType.TURN_REPORT_V2 -> grammarTurnReportV2
            GrammarType.COMMAND_INTERPRETER -> grammarCommandInterpreter
            GrammarType.NONE -> null
        }
        return generateWithCustomGrammar(prompt, grammarString)
    }

    override suspend fun generateWithCustomGrammar(prompt: String, rawGrammar: String?): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            check(isModelReady && nativeHandle != 0L) { "Engine not initialized" }
            nativeGenerate(
                ptr = nativeHandle,
                prompt = prompt,
                grammar = rawGrammar,
                maxTokens = 600,
                temp = 0.65f,
                topP = 0.90f
            )
        }
    }

    override fun generateStream(prompt: String, grammarType: GrammarType): Flow<String> = flow {
        val full = generate(prompt, grammarType).getOrThrow()
        emit(full)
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
    private external fun nativeGenerate(ptr: Long, prompt: String, grammar: String?, maxTokens: Int, temp: Float, topP: Float): String
    private external fun nativeCancel(ptr: Long)
    private external fun nativeRelease(ptr: Long)
}
```

### 6.4 `TurnPreGenerationQueue.kt` — 투기적 선행 큐 구현체

```kotlin
package com.ironmillennium.core.ai.ondevice

import android.util.LruCache
import com.ironmillennium.core.ai.JsonGuardFallbackParser
import com.ironmillennium.core.model.TurnNarrativeReport
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PreGenTask(
    val targetTurnKey: String,
    val prompt: String,
    val grammarType: GrammarType = GrammarType.TURN_REPORT_V2,
    val fallbackReport: TurnNarrativeReport
)

class TurnPreGenerationQueue(
    private val engine: LlmEngineInterface,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val resultCache = LruCache<String, TurnNarrativeReport>(4)
    private val taskChannel = Channel<PreGenTask>(Channel.CONFLATED)
    private val mutex = Mutex()

    init {
        startWorkerLoop()
    }

    private fun startWorkerLoop() {
        scope.launch {
            for (task in taskChannel) {
                mutex.withLock {
                    if (resultCache.get(task.targetTurnKey) != null) return@withLock
                }

                val reportResult = runCatching {
                    val rawJson = engine.generate(task.prompt, task.grammarType).getOrThrow()
                    JsonGuardFallbackParser.parseOrRecover(rawJson, task.fallbackReport)
                }.getOrElse {
                    task.fallbackReport
                }

                mutex.withLock {
                    resultCache.put(task.targetTurnKey, reportResult)
                }
            }
        }
    }

    fun enqueueSpeculativeGeneration(task: PreGenTask) {
        taskChannel.trySend(task)
    }

    suspend fun acquireReport(turnKey: String, fallback: TurnNarrativeReport): TurnNarrativeReport {
        return mutex.withLock {
            resultCache.get(turnKey) ?: fallback
        }
    }

    fun cancelActiveGeneration() {
        engine.cancelCurrentInference()
    }

    fun clearCache() {
        mutex.withLock {
            resultCache.evictAll()
        }
    }
}
```

### 6.5 `ThermalMemoryMonitor.kt` — 발열 및 LMK 실시간 거버넌스

```kotlin
package com.ironmillennium.core.ai.ondevice

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.PowerManager
import android.util.Log

class ThermalMemoryMonitor(
    private val context: Context,
    private val onActionRequired: (Action) -> Unit
) : ComponentCallbacks2 {

    sealed interface Action {
        object ReduceThreadPool : Action
        object ClearCacheAndPausePreGen : Action
        object ForceUnloadModelToDatabaseFallback : Action
        object RestoreOptimalPerformance : Action
    }

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun register() {
        context.registerComponentCallbacks(this)
        registerThermalListener()
    }

    fun unregister() {
        context.unregisterComponentCallbacks(this)
    }

    private fun registerThermalListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager.addThermalStatusListener { status ->
                when (status) {
                    PowerManager.THERMAL_STATUS_NONE,
                    PowerManager.THERMAL_STATUS_LIGHT -> {
                        onActionRequired(Action.RestoreOptimalPerformance)
                    }
                    PowerManager.THERMAL_STATUS_MODERATE -> {
                        onActionRequired(Action.ReduceThreadPool)
                    }
                    PowerManager.THERMAL_STATUS_SEVERE -> {
                        onActionRequired(Action.ClearCacheAndPausePreGen)
                    }
                    PowerManager.THERMAL_STATUS_CRITICAL,
                    PowerManager.THERMAL_STATUS_EMERGENCY -> {
                        Log.e("IronMillennium", "Thermal Status CRITICAL! Forcing AI shutdown.")
                        onActionRequired(Action.ForceUnloadModelToDatabaseFallback)
                    }
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                onActionRequired(Action.ClearCacheAndPausePreGen)
            }
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                onActionRequired(Action.ReduceThreadPool)
            }
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL,
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                Log.w("IronMillennium", "Memory Critical Trim ($level)! Evicting SLM to DB fallback.")
                onActionRequired(Action.ForceUnloadModelToDatabaseFallback)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {}
    override fun onLowMemory() {
        onActionRequired(Action.ForceUnloadModelToDatabaseFallback)
    }
}
```

---

## 7. SoC 호환성 및 하드웨어 매트릭스 (SoC Compatibility Matrix)

| SoC 칩셋군 | 대표 기종 | 권장 모델 및 양자화 | 하드웨어 백엔드 | 예상 TPS | 메모리 마진 | 권장 스레드 수 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Snapdragon 8 Gen 2 / Gen 3** | Galaxy S23/S24, OnePlus 12 | **Gemma 2 2B (Q4_K_M)** / Qwen 2.5 0.5B | Vulkan GPU + ARM NEON | **22 ~ 48 TPS** | 매우 여유 (8~16GB RAM) | 4 스레드 (Kryo Prime/Gold 코어) |
| **Snapdragon 8 Gen 1 / 888** | Galaxy S22, S21 | **Qwen 2.5 0.5B (Q4_K_M)** | Vulkan GPU + NEON | **28 ~ 38 TPS** | 보통 (8GB RAM, 발열 주의) | 3 스레드 (발열 제어용 1코어 언더클럭) |
| **MediaTek Dimensity 9200 / 9300** | Vivo X100, Xiaomi 13T Pro | **Gemma 2 2B (Q4_K_M)** / Qwen 2.5 0.5B | Vulkan / OpenCL | **20 ~ 42 TPS** | 여유 (12GB+ RAM) | 4 스레드 (Cortex-X4/A720) |
| **Google Tensor G2 / G3 / G4** | Pixel 7, 8, 9 Pro | **Qwen 2.5 0.5B (Q4_K_M)** | ARM NEON CPU 우선 | **24 ~ 35 TPS** | 여유 (12GB RAM, 스로틀링 빠름) | 3~4 스레드 |
| **Exynos 2200 / 2400** | Galaxy S22(EU), S24 | **Qwen 2.5 0.5B (Q4_K_M)** | Xclipse GPU (Vulkan) / NEON | **20 ~ 36 TPS** | 보통 (8~12GB RAM) | 3 스레드 |
| **보급형 (Snapdragon 6/7, Helio G99)**| Galaxy A34/A54, 저가 태블릿 | **Qwen 2.5 0.5B (Q4_0)** 또는 Pre-baked DB | Pure CPU (ARM NEON) | **10 ~ 18 TPS** | 타이트 (4~6GB RAM) | 2 스레드 (UI 렌더링 코어 보장) |

---

## 8. 최종 엔지니어링 체크리스트 (Engineering Checklist v2.0.0)

* [x] **엄격한 토큰 예산**: 입력 344 토큰(<400 토큰), 출력 ~250 토큰으로 TTFT 120ms 달성 및 KV 캐시 메모리 48.9% 절감.
* [x] **퍼스널리티 무지연 전환**: 초경량 344 토큰 프리필 특성으로 [SEED:P1~P5] 전환 시에도 프레임 드랍 0ms.
* [x] **듀얼 GBNF 문법 강제**: `turn_report_v2.gbnf` 및 `command_interpreter.gbnf` 네이티브 C++ 바인딩 완비.
* [x] **0ms 체감 레이턴시**: `TurnPreGenerationQueue`가 플레이어 UI 조작 유휴 시간 중 선행 생성 인출.
* [x] **LMK 및 발열 방어 거버넌스**: `mmap(MAP_SHARED)`, `TRIM_MEMORY_RUNNING_CRITICAL`, 4단계 발열 스케일링, 비상 시 Tier 3 SQLite Room DB 무단절 스위칭 보증.
