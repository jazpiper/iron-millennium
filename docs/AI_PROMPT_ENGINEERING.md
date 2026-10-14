# Iron Millennium — On-Device AI Prompt Engineering & Grammar Specification

> **버전**: v2.0.0 (Comprehensive Overhaul)  
> **기준 일자**: 2026-10-08  
> **대상 플랫폼**: Android Native (Offline On-Device AI)  
> **대상 모델**: Gemma 4 E2B (LiteRT-LM, GPU — 평가 1순위 후보, 플래그십 내러티브), Qwen 2.5 0.5B Instruct (GGUF Q4_0, llama.cpp CPU — 폴백/저사양). Llama 3.2 1B는 채택하지 않음. 라이선스는 Gemma 4·Qwen2.5 모두 Apache 2.0  
> **엔진 프레임워크**: llama.cpp (Android C++17 NDK/JNI, GBNF 문법), LiteRT-LM (Gemma 4 E2B, GBNF 미지원 → `JsonGuardFallbackParser` 필수) — 모델 라인업·티어 정본은 [ONDEVICE_RUNTIME_SPEC.md §2.2](ONDEVICE_RUNTIME_SPEC.md)  
> **준수 규격**: [DATA_SCHEMA.md](DATA_SCHEMA.md), [GDD.md](GDD.md), [ARCHITECTURE.md](ARCHITECTURE.md), [ONDEVICE_RUNTIME_SPEC.md](ONDEVICE_RUNTIME_SPEC.md)

---

## 1. 개요 및 온디바이스 SLM 구동 철학 (Executive Overview & Philosophy)

### 1.1 모바일 온디바이스 SLM의 물리적 한계와 극복 전략
*Iron Millennium*은 외부 클라우드 API 호출 및 서버 비용이 전혀 없는 **온디바이스 대전략 시뮬레이션(Grand Strategy Game)**입니다. 온디바이스 모델은 선택 사항(설정에서 고를 때만 1회 다운로드)이며 게임플레이는 100% 오프라인입니다([ONDEVICE_RUNTIME_SPEC.md §9](ONDEVICE_RUNTIME_SPEC.md)). 스마트폰 AP(CPU/GPU/NPU)에서 구동되는 0.5B~2B 소형 언어 모델(SLM)은 저전력·저메모리 환경에서 다음과 같은 물리적 제약에 직면합니다:

1. **엄격한 토큰 예산 (Hard Token Ceiling < 400 Tokens)**:
   - 컨텍스트 길이가 증가할수록 KV 캐시 메모리 점유율과 Time-To-First-Token(TTFT) 프리필 지연시간이 급증합니다.
   - v1.0.0 명세는 시스템 프롬프트(411토큰)와 상태 스냅샷(262토큰)으로 총 673토큰에 달하여 모바일 한도를 68% 초과하는 치명적 병목을 유발했습니다.
   - **v2.0.0 혁신**: GBNF 문법 제약 샘플링(Grammar Sampling)을 통해 프롬프트 내부의 장황한 JSON 스키마 명세를 100% 제거하고, 고정 입력을 **약 285 토큰**(가변 슬롯 포함 최악 339 토큰)으로 압축하여 400 토큰 입력 하드 실링 안에 둡니다. 출력도 400 토큰 하드 캡(`n_predict = 400`)을 둡니다.
2. **구조적 환각의 원천 봉쇄 (Zero Structural Hallucination via GBNF)**:
   - 0.5B~2B 급 모델은 복잡한 다중 지시문 수행 시 JSON 따옴표 탈출 오류나 임의 필드 생성으로 파싱 에러를 유발합니다.
   - `turn_report_v2.gbnf` 및 `command_interpreter.gbnf`를 C++ llama.cpp 샘플러 단계에서 강제하여 토큰 레벨에서 단 1바이트의 문법 이탈도 허용하지 않습니다. 단 출력 토큰 캡(400)에 걸려 중간에 끊긴 JSON은 문법상 유효하지 않으므로 §8 복구 파서가 처리합니다.
3. **지정학적 극적 긴장감과 예측 불가능성 주입 (Dynamic Dramatic Tension)**:
   - 기존의 단조롭고 메마른 관료적 보고서 어조를 타파하고, 플레이어의 선택과 국가 위기도에 따라 **5대 고유 퍼스널리티 시드**, **동적 4단계 블랙스완 위기 격상**, **막후 외교 배신 전문(Back-Channel Cable)**을 동적으로 주입하여 매 턴 손에 땀을 쥐는 권력 투쟁의 현실을 연출합니다.

---

## 2. 월간 내러티브 시스템 프롬프트 & 입력 압축 체계 (Compressed System Prompt & Snapshot)

### 2.1 초압축 정본 시스템 프롬프트 (110 Tokens, 보수적 추정기 기준)
GBNF 문법 엔진이 출력 데이터의 JSON 구조를 강제하므로, 프롬프트 본문에서 불필요한 스키마 정의를 제거했습니다. 순수 인과관계와 톤앤매너 규칙만을 고밀도로 압축했습니다. 이 블록은 **프롬프트의 첫 번째 블록**이며 턴과 퍼스널리티가 바뀌어도 내용이 변하지 않는 KV 캐시 공통 프리픽스입니다(퍼스널리티 시드는 §3에 따라 이 블록 바로 뒤에 붙습니다). 정본은 `core/ai/.../prompt/SystemPromptBuilder.kt`의 `BASE_SYSTEM_PROMPT`입니다.

```text
Iron Millennium GM (2000-2010). Write in Korean.
수치 없이 방향과 의미만 서술.
Output minified turn_report JSON: 1 crisis, exactly 3 choices, max 2 actions.
Each choice: realistic stab/money/PP trade-off.
Tone: tense intelligence dossier; orders cause side effects.
No real living persons by name in narration.
```

**연장 구간 프롬프트 (T121~, 119 토큰).** 120턴 뒤 "계속 통치"를 고르면 같은 자리에 `EXTENDED_SYSTEM_PROMPT`가 들어간다([EXTENDED_RULE_PLAN.md §3.5](plans/EXTENDED_RULE_PLAN.md)). 첫 줄의 연대와 마지막 줄만 다르고 나머지 규칙은 같다. 마지막 줄은 기존 실존 인물 규칙에 2010년 이후 실제 사건 금지를 합쳐 한 줄로 만들었다(두 줄로 나누면 130토큰이라 고정 프리픽스 상한 120을 넘는다).

```text
Iron Millennium GM (2010+, alternate history). Write in Korean.
수치 없이 방향과 의미만 서술.
Output minified turn_report JSON: 1 crisis, exactly 3 choices, max 2 actions.
Each choice: realistic stab/money/PP trade-off.
Tone: tense intelligence dossier; orders cause side effects.
Never name real persons or reference real post-2010 events.
```

프롬프트는 세션 단계로 고른다(`PromptEra`, `AiGameMaster.promptEra`). 값이 실제로 바뀔 때만 선행 생성 큐를 무효화하므로 프리픽스는 단계 전환 때 한 번만 다시 채워진다. 선행 생성 캐시 키의 `promptHash`가 고정 프리픽스까지 해시하므로 옛 프리픽스로 만든 결과는 다시 쓰이지 않는다(§10.2).

> **컴팩트 턴 리포트 스키마 (출력 400 토큰 캡)**: 위기 1건 + 선택지 정확히 3개, `suggested_actions` 최대 2개, 공백·줄바꿈 없는 minified JSON, 서술 필드(`world_news`, `previous_turn_evaluation`, `betrayal_alert`)를 앞에 두어 생성 즉시 스트리밍할 수 있게 합니다. 하드 캡은 `n_predict = 400`(열 상태 MODERATE 이상에서는 300)이며, 자유 명령 응답은 160 토큰입니다. 캡에 걸려 끊긴 출력은 §8 복구 파서가 처리합니다.

### 2.2 초압축 국가 상태 스냅샷 양식 (`[STATE]`, 약 139 Tokens)
매 턴 프롬프트 빌더가 생성하여 주입하는 압축 상태 문자열입니다. 라벨·구분자·단위·`%` 기호를 없애고, 10 미만은 소수 한 자리, 10 이상은 정수로 기기 로케일과 무관하게(`Locale.ROOT`) 표기합니다.

```text
[STATE] 2000-01 T1 KOR 김대중
$85B +1.1B/m PP120 Oil65 Steel120 Elec65
GDP5.4 Inf2.8 Unemp4.1 Trade+1.2B
Army28 Navy7 Air12 Spec3 Sup80
Stab75 Appr68 Opp35 Focus:chaebol_reform
Dip USA+85 JPN+60 CHN+45 RUS+40 PRK-75
Order:"대북 4대 경협 합의 추진 및 금강산 육로관광 협의"
```

`Order:` 줄은 최근 3턴의 선택 결과를 한 줄로 압축한 요약(목표 ≤ 30 토큰)이며 스냅샷 예산 안에 포함됩니다. 현재 구현은 직전 선택지 라벨 한 줄을 넣고, 토큰 수 상한은 따로 검사하지 않으며 입력 400 초과 시 §2.3 순서로 잘라냅니다. §10.3의 3턴 슬라이딩 요약과 [DATABASE_SCHEMA.md §4.4](DATABASE_SCHEMA.md)의 턴 히스토리 주입은 이 줄을 대체하며 별도 토큰 예산을 쓰지 않습니다.

### 2.3 토큰 예산 검증 및 비교표 (추정치 — 실토크나이저로 확정 필요)

토큰 수는 모델별 토크나이저(Qwen/Gemma)에 따라 다르며 한국어는 편차가 큽니다. 아래 수치는 추정치이므로 최종 값은 CI에서 실제 토크나이저로 측정해 확정합니다. 사전 추정기는 숫자와 구두점을 1자 = 약 1토큰으로 셉니다(스냅샷은 숫자·기호 비중이 높아 문자 수 비례 추정이 과소평가하기 쉽습니다).

| 구성 요소 | 기존 v1.0.0 명세 | 오버홀 v2.0.0 명세 | 절감율 | 시스템 영향 및 모바일 혜택 |
| :--- | :--- | :--- | :--- | :--- |
| **시스템 프롬프트** (1번 블록, 고정 프리픽스) | 411 토큰 | **110 토큰** (연장 구간 119) | **-73.2%** | 프롬프트 프리필 시간 단축, KV 캐시 프리픽스 재사용 |
| **동적 퍼스널리티 시드** (2번 블록) | 미지원 (0 토큰) | **30~36 토큰** (상한 40) | 신규 추가 | 개성 부여 및 내각 갈등 톤앤매너 제어 |
| **압축 상태 스냅샷** (`Order:` 3턴 요약 포함) | 262 토큰 | **약 139 토큰** (상한 150) | **-47.0%** | 핵심 거시경제/군사 지표 압축 |
| **고정 입력 소계** | **673 토큰** | **279~285 토큰** (연장 구간 288~294) | **-58%** | 가변 슬롯과 여유분 확보 |
| **가변 슬롯** (`[BLACK_SWAN]` 6 + `[DOSSIER]` 17 + `[GRAVITY]` 7 + `[WORLD]` ≤ 25) | — | **최대 약 55 토큰** | — | 조건 충족 시에만 주입 |
| **총 입력 토큰 (Total Input)** | **673 토큰** | **최악 339 토큰** (연장 구간 348, T599 표기 350), **≤ 400 (하드 실링)** | — | 입력 상한은 400 하나로 통일 |

> **토큰 예산 운용 정책**:  
> 입력 하드 실링은 **400 토큰** 하나입니다(이전 문서의 374/389는 폐기). 위 수치는 숫자·구두점을 1자 = 1토큰으로 세는 보수적 추정기(`TokenCounter.HEURISTIC`) 기준이며 `PromptBudgetTest`가 두 프롬프트(캠페인·연장 구간) 각각에 대해 모든 퍼스널리티와 최악 조합에서 400 이하임을 검증합니다. 가변 슬롯 배분은 [WORLD_AI_DIPLOMACY_INTEL.md §4.3](WORLD_AI_DIPLOMACY_INTEL.md)을 따릅니다. 턴 프롬프트(`buildTurnPrompt`)의 토큰 수는 엔진을 거치지 않고 항상 `TokenCounter.HEURISTIC`으로 세며, 400을 넘으면 `SystemPromptBuilder`가 `[WORLD]` 레코드 → `[DOSSIER]` → `Order:` 문구 → 외교 목록(3개, 이후 1개) → 하드 잘라내기 순으로 줄입니다. `[BLACK_SWAN]`과 `[GRAVITY]` 태그는 제거하지 않습니다.

---

## 3. 5대 고유 AI 퍼스널리티 시드 체계 (Distinct AI Personality Modifiers & Seeds)

단조롭고 메마른 중립적 관료 보이스를 탈피하기 위해, 엔진은 국가의 정세, 지지율, 군사적 긴장도, 내각 성향에 따라 아래 5대 고유 퍼스널리티 시드 중 하나를 시스템 프롬프트(§2.1) **바로 뒤**에 30~36 토큰(상한 40)으로 동적 주입합니다. 순서는 `[시스템 프롬프트] → [퍼스널리티 시드] → [스냅샷] → [가변 블록]`이며, 시스템 프롬프트가 맨 앞에 있어야 턴·퍼스널리티가 바뀌어도 그 110 토큰의 KV 캐시를 재사용할 수 있습니다(시드가 앞에 오면 시드 교체 때마다 프리픽스 전체가 무효가 됩니다).

```
+----------------------------------------------------------------------------------------------------+
| P1. [SEED:P1_CYNIC]        (냉소적 관료주의자) : 부패와 위선 조롱, 각료들의 밥그릇 싸움 및 밀실 야합 폭로 |
| P2. [SEED:P2_HAWK]         (강경 군부 매파)   : 외교는 나약함, 오직 군사력과 결사항전, 선제 타격 진언    |
| P3. [SEED:P3_DIPLOMAT]     (신중한 외교 타협파): 긴장 고조 극구 경계, 다자주의와 조약 준수, 확전 공포   |
| P4. [SEED:P4_RADICAL]      (혁명적 이상주의자) : 기득권 타파와 급진 개혁, 반동 세력 척결, 체제 변혁 선동|
| P5. [SEED:P5_GAMBLER]      (변덕스런 마키아벨리): 벼랑 끝 전술, 동맹 배신도 서슴지 않는 고위험 도박수   |
| T0. [SEED:P5_TECHNOCRAT]   (테크노크라트)     : 데이터·R&D·산업 현대화 중시, 이념 배제 (집중 연구 중)  |
| S0. [SEED:NEUTRAL_RECORD]  (엄숙한 역사 기록관): 참사/비극 전용, 냉소·풍자 배제 객관적 사실 엄숙 기록|
+----------------------------------------------------------------------------------------------------+
```

### 3.1 5대 퍼스널리티 + 참사 전용 기록관 명세표

| ID | 퍼스널리티 명칭 | 핵심 심리 및 국정 철학 | 시그니처 톤 & 어휘 (KO/EN) | 프롬프트 주입 시드 태그 (토큰 수) | 트리거 및 발동 조건 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **P1** | **Satirical Cynic**<br/>(냉소적 관료주의자) | "모든 정책은 누군가의 사익 추구일 뿐이다." 정치인의 대의명분을 불신하고 각료들의 면피와 밀실 야합을 냉소적으로 조롱함. | *어휘*: 허울 좋은 미사여구, 밀실 야합, 밥그릇 싸움, 면피성 대책, 눈먼 돈<br/>*Tone*: Sarcastic realism, disillusioned, biting cynicism | `[SEED:P1_CYNIC] Tone: sarcastic realism. Expose ministerial hypocrisy and back-room deals.` (30~36 토큰, 휴리스틱) | 권력형 부패 스캔들, 안정도 40~60%, 여야 정쟁 격화, 감사원 적발 시 |
| **P2** | **Military Hawk**<br/>(강경 군부 매파) | "평화는 오직 압도적인 화력으로만 지켜진다." 외교적 타협을 굴종으로 치부하며, 적의 침략 야욕을 경고하고 군비 증강을 강박적으로 촉구함. | *어휘*: 결사항전, 궤멸적 타격, 주권 침탈, 유화책의 파멸, 즉각 응징, 군비 열세<br/>*Tone*: Stern, martial, uncompromising, alarmist security focus | `[SEED:P2_HAWK] Tone: hardline hawk. Diplomacy is weakness; warn of invasion, demand rearmament.` (30~36 토큰) | 군사 긴장 고조, 인접국 군비 증강, 국경 분쟁, 전쟁 중, DEFCON 3 이하(경보 수준 3 이상) 시 가중(+30, 보장은 아님) |
| **P3** | **Velvet Diplomat**<br/>(신중한 외교 타협파) | "단 1%의 충돌 위험도 국가를 잿더미로 만든다." 확전과 국제 제재를 극도로 두려워하며, 다자간 조약과 체면을 중시함. | *어휘*: 파국 방지, 대화의 끈, 국제사회 여론, 신중한 접근, 우려 표명, 타협안<br/>*Tone*: Cautious, conciliatory, risk-averse, multilateral appeasement | `[SEED:P3_DIPLOMAT] Tone: cautious diplomat. Dread escalation; urge summits and concessions.` (30~36 토큰) | 동맹국 마찰, 유엔 제재 위협, 외환보유고 위험, 무역 보복 직면 시 |
| **P4** | **Vanguard Radical**<br/>(혁명적 이상주의자) | "낡은 체제를 불태우지 않고는 새 시대를 열 수 없다." 기득권 카르텔의 반발을 묵살하고 급진적 개혁과 국유화, 적폐 숙청을 선동함. | *어휘*: 기득권 카르텔 타파, 역사적 결단, 반동 세력 준동, 민중의 열망, 즉각 청산<br/>*Tone*: Fiery, ideological, uncompromising anti-status-quo | `[SEED:P4_RADICAL] Tone: revolutionary zealot. Demand purges of oligarchs; hesitation is treason.` (30~36 토큰) | 국민 지지율 급등(>70%), 개혁 성향 정권, 경제 양극화 폭증, 대규모 촛불집회 시 |
| **P5** | **Erratic Gambler**<br/>(변덕스런 마키아벨리) | "혼란은 사다리다." 원칙이나 도덕에 구애받지 않고, 상대의 약점이 노출되면 동맹 배신이나 벼랑 끝 승부수를 기습적으로 던짐. | *어휘*: 일생일대의 기회, 판 흔들기, 칼자루, 벼랑 끝 승부, 배반의 미학, 기습 타결<br/>*Tone*: Unpredictable, opportunistic, cynical high-stakes gambler | `[SEED:P5_GAMBLER] Tone: Machiavellian gambler. Exploit rivals' chaos; favor risky gambits and betrayal.` (30~36 토큰) | 주변국 정변/내전, 글로벌 금융위기, 국가 부도 직전 극단 상황 시 |
| **T0** | **Technocratic Rationalist**<br/>(테크노크라트) | "이념보다 데이터와 효율이다." 산업 현대화와 R&D 돌파를 우선시하며 이념 논쟁을 배제함. | *Tone*: Data-driven, pragmatic, efficiency-focused | `[SEED:P5_TECHNOCRAT] Tone: technocrat. Favor data, R&D and industrial modernization over ideology.` (30~36 토큰, P5 태그 접두를 공유) | 국가 프로젝트 집중 연구(crash program) 진행 중. 전쟁·매파 가중치보다 우선 |
| **S0** | **Solemn Chronicler**<br/>(엄숙한 역사적 기록관) | "역사는 과장이나 조롱 없이 있는 그대로 기록되어야 한다." 대형 참사 및 실존 비극 앞에서 풍자나 냉소를 배제하고 희생자를 기리며 객관적 사실만을 엄숙히 기록함. | *어휘*: 묵념, 엄숙한 추모, 역사적 교훈, 사실 확인, 피해 수습, 헌신과 희생<br/>*Tone*: Somber, objective, respectful, dignified historical record | `[SEED:NEUTRAL_RECORD] Tone: solemn chronicler. Objective and dignified; no satire or mockery.` (30~36 토큰) | 실제 참사/비극 이벤트(9·11 테러, 쿠르스크 침몰, 모스크바 극장 인질극, 쓰촨 대지진 등) 발동 시 자동 전환 ([PLAYER_EXPERIENCE.md §7.3](./PLAYER_EXPERIENCE.md)). 선택 순서는 참사(S0) → 집중 연구(T0) → 가중치(P1~P5) |

### 3.2 퍼스널리티별 장관 한줄 논평 (`minister_quip`) 생성 차별화
동일한 위기(예: 국방 예산 감축 딜레마)가 발생하더라도 주입된 시드에 따라 선택지에 부여되는 `minister_quip`의 논조가 완전히 달라집니다:
- **`[SEED:P1_CYNIC]`**: *"기획예산처 장관: '국방부 별들의 골프장 관리비부터 깎으면 전차 1개 대대 기름값은 너끈히 나옵니다.'"*
- **`[SEED:P2_HAWK]`**: *"합참의장: '이 예산안에 서명하시는 순간, 적들의 기갑군단에게 서울 진입 고속도로 통행료를 내주는 꼴입니다.'"*
- **`[SEED:P3_DIPLOMAT]`**: *"외교통상부 장관: '주변국을 자극하지 않는 절제된 국방 예산 편성이야말로 평화 번영의 보증수표입니다.'"*
- **`[SEED:P4_RADICAL]`**: *"국가기획위원장: '방산비리 족벌 카르텔을 해체하여 환수한 부정축재 자금으로 장병 복지와 국방 현대화를 단행해야 합니다.'"*
- **`[SEED:P5_GAMBLER]`**: *"대통령 특보: '명목 국방비를 깎는 척하면서, 비자금으로 미 해군 퇴역 순양함을 헐값에 밀수해 오는 도박수를 던집시다.'"*
- **`[SEED:NEUTRAL_RECORD]`**: *"국무총리: '국가적 비극 앞에 정쟁과 냉소를 멈추고, 희생자 수습과 재발 방지 대책 마련에 내각의 모든 역량을 집중해야 합니다.'"*

---

## 4. 동적 블랙스완 위기 격상 엔진 (Dynamic Black-Swan Escalation System)

플레이어가 최적화된 플레이로 자원과 안정을 유지할 때 발생하는 지루한 스노우볼링(Snowballing)을 깨부수고, 임계점을 돌파했을 때 체제를 뒤흔드는 돌발 재앙을 발생시키는 시스템입니다.

### 4.1 4단계 긴장도 사다리 (Tension Escalation Ladder)
엔진은 매 턴 국가의 종합 취약성 지수($VulnerabilityIndex$)를 연산하여 4개 긴장도 티어 중 하나로 AI Game Master를 구동합니다.

```
[Tier 1: Normal State] ──> [Tier 2: Smoldering Friction] ──> [Tier 3: Flashpoint Crisis] ──> [Tier 4: BLACK-SWAN SHOCK]
    (안정도 70%+)                 (안정도 50~69%)                    (안정도 30~49%)                 (안정도 < 30% or 임계 돌파)
    통상적 역사 정세              부처 간 알력/언론 공방             국지적 유혈충돌/외교 마찰        체제 전복/쿠데타/국가부도
```

### 4.2 블랙스완 발동 트리거 수식
$$\text{BlackSwanTrigger} = (\text{Stability} < 28) \lor (\text{DebtToGDP} > 130\% \land \text{Forex} < 10) \lor (\text{CovertOpExposed} \land \text{Diplomacy} < -70)$$

위 조건 충족 시 일반 이벤트 큐를 인터셉트하고 `is_black_swan: true` 플래그와 함께 전용 비상 모달을 호출합니다.

### 4.3 4대 파괴적 블랙스완 시나리오 명세

#### 시나리오 1: [군사/첩보] '심해의 반란' (Submarine Mutiny) — 전략 핵잠수함 함장의 독자 교전 사태
* **상황**: 원양 작전 중이던 1급 전략 공격 잠수함 함장이 본국의 대외 유화 정책을 굴종으로 규정하고, 무전 통신을 봉쇄한 채 적국 해상 함대를 겨냥해 독자적 어뢰/순항미사일 발사 태세에 돌입.
* **딜레마 선택지**:
  1. `opt_sub_ally_intel`: **우방국 해군에 잠수함 음파 시그니처 공유 및 연합 격침 작전 승인**  
     - *효과*: 군사 기밀 해외 유출, 군부 반발로 안정도 -12, 군사력 -15, 우방국 신뢰도 +20.
  2. `opt_sub_accept_demands`: **함장의 요구를 수용하여 대외 강경 선전포고 선언 발표**  
     - *효과*: 국제 외교 파탄, 인접국과의 관계도 -80, 군사력 사기 +10, 전쟁 발발 카운트다운.
  3. `opt_sub_special_ops`: **특수전 UDT/SEAL 요원을 심해 잠수정으로 은밀 침투시켜 함내 탈환 시도**  
     - *효과*: 성공 확률 45%의 도박수. 성공 시 안정도 +10, 실패 시 잠수함 자폭 및 승조원 전원 전사.

#### 시나리오 2: [경제] '검은 수요일' (Black Wednesday) — 국채 결제 불이행 및 전면 뱅크런 사태
* **상황**: 국제 헤지펀드의 대규모 국채 공매도와 단기 외채 만기 도래가 겹치며 외환보유고가 바닥나고, 3대 시중은행 창구에서 예금 인출 뱅크런 사태 폭발.
* **딜레마 선택지**:
  1. `opt_bankrun_capital_freeze`: **전 국민 외화 및 예금 인출 전면 동결 (비상 자본통제 발령)**  
     - *효과*: 대규모 민중 폭동, 안정도 -25, 국가 신용등급 정크(Junk) 강등, 당월 국고 유출 방어.
  2. `opt_bankrun_imf_bailout`: **IMF 긴급 구제금융 신청 및 외국 자본에 핵심 공기업 헐값 매각**  
     - *효과*: 국가 주권 훼손, 지지율 -35%, 정치력 -60, 비상 차관 $15.0B 즉각 수혈.
  3. `opt_bankrun_unlimited_print`: **중앙은행 발권력을 총동원한 무제한 윤전기 가동 및 긴급 유동성 살포**  
     - *효과*: 당장 뱅크런 수습, 대신 월간 인플레이션 +35% 폭등 및 하이퍼인플레이션 위기 진입.

#### 시나리오 3: [외교/생화학] '판도라의 상자' (Pandora's Box) — 접경지 기밀 생화학 연구시설 격리 실패
* **상황**: 국경 비무장 완충지대 인근에 은폐되었던 국방연구소 비밀 지하 벙커에서 고위험 변종 탄저균 배양 용기 폭발. 독성 에어로졸이 국경을 넘어 인접국 민간 취락으로 확산.
* **딜레마 선택지**:
  1. `opt_bio_thermobaric_purge`: **연구시설 전역에 열압력탄(FAE) 공습을 가해 증거 및 병원체 전면 소각**  
     - *효과*: 연구원 전원 희생, 인접국 의혹 제기, 안정도 -8, 제네바 협약 위반 은폐 완료.
  2. `opt_bio_confess_who`: **유출 사실을 인접국 및 세계보건기구(WHO)에 전면 시인하고 국제 조사단 수용**  
     - *효과*: 천문학적 국제 배상금($8.0B), 전범 재판 회부, 국가 신인도 추락, 역병 대확산 차단.
  3. `opt_bio_frame_enemy`: **인접국 특수부대의 생화학 테러 사보타주로 조작하여 전군 비상 계엄령 선포**  
     - *효과*: 국내 지지율 일시 결집, 인접국과의 전면전 위기 도래, 거짓 탄로 시 게임 패배 위기.

#### 시나리오 4: [정치/헌정] '자정의 결사' (Midnight Ultimatum) — 수도방위사령부의 내각 총사퇴 최후통첩
* **상황**: 잇단 외교 실패와 국방비 삭감에 반발한 군내 비밀 사조직이 수도방위사령부 예하 전차 여단을 동원하여 정부종합청사 3km 앞까지 진출하고 대통령에게 내각 해산 및 군정 이양을 요구.
* **딜레마 선택지**:
  1. `opt_coup_surrender_junta`: **군부 요구 전면 수용: 총리 해임 및 국가재건비상회의에 실권 이양**  
     - *효과*: 민주주의 헌정 중단, 정치력 -80, 군사 통제력 확보, 패배 직전 조건부 연명.
  2. `opt_coup_loyalist_raid`: **대통령 경호실 및 충성 특전여단을 결집하여 반란군 지휘부 야간 기습 체포 작전**  
     - *효과*: 수도 도심 시가전 발발 리스크(사상자 5,000+), 성공 시 군부 숙청, 실패 시 정권 즉각 붕괴.
  3. `opt_coup_public_resistance`: **국영 방송 및 라디오를 통해 전 국민 총궐기 및 결사항전 대국민 호소문 발표**  
     - *효과*: 시민 저항군 형성으로 쿠데타 저지 가능, 도심 총파업 및 유혈 진압으로 안정도 -30.

---

## 5. 막후 외교 배신 메커니즘 (Back-Channel Diplomatic Betrayal)

국제정치의 냉혹한 진실은 겉으로는 맹방이라도 국가 이익에 따라 언제든 등 뒤에 비수를 꽂는다는 점입니다. 선형적 친밀도 수치를 넘어, 실질적 이권 계산에 기반한 **배신 위험 지수(BHI)**를 운용합니다.

### 5.1 배신 위험 지수 (Betrayal Hazard Index, BHI)
$$\text{BHI} = (100 - \text{AlliedMilitaryCommitment}) \times 0.4 + (\text{RivalTradeVolume} \times 0.3) + (\text{PlayerWeaknessFactor} \times 0.3)$$

- **발동 조건**: 동맹국의 $\text{BHI} > 75$ 도달 시, 해당 국가는 겉으로 우호 관계(+80 이상)를 표방하면서도 배후에서 적대국과 비밀 이면 합의를 추진합니다.
- **프롬프트 주입 형태**: 국가정보원 감청망에 포착된 기밀 외교 전문(`[DIPLOMATIC_DOSSIER]`)을 스냅샷 하단에 주입합니다 (최대 25 토큰, 가변 슬롯, 추정치).

```text
[DIPLOMATIC_DOSSIER]
USA: Ally(+85) SecretBargain BHI=82
Cable: 미-중 밀실 접촉, 유사시 미군 증원 보류 검토
```

### 5.2 외교 배신 생성 결과 (`betrayal_alert`) 및 플레이어 대응
GBNF 문법의 최상위 `betrayal_alert` 필드를 통해 플레이어에게 배신 징후를 명시하고, 플레이어는 3대 전략 카운터로 응수할 수 있습니다:
1. **역정보 공작 및 언론 고의 유출 (Strategic Leak)**: 감청 내용을 뉴욕타임스/CNN에 익명 폭로하여 동맹국의 밀실 야합을 국제적 비난으로 무산시킴.
2. **선제적 이권 양보 (Preemptive Sweetener)**: 동맹국이 탐내는 해군 기지 사용권이나 대규모 무기 구매 계약을 체결하여 배신 비용을 극대화함.
3. **적대국과의 역-이면 합의 (Counter-Backchannel)**: 역으로 적성국(중국/러시아)에 비밀 특사를 파견하여 동맹국을 배제한 불가침 조약을 체결함.

---

## 6. 고품질 퓨샷 예시 (Few-Shot Exemplars for v2.0.0)

본 퓨샷 데이터는 `turn_report_v2.gbnf` 구조를 준수하며, 퍼스널리티 논평(`minister_quip`), 블랙스완 지표(`is_black_swan`), 배신 경보(`betrayal_alert`)를 반영한 정본 출력 예시입니다. 실제 출력은 공백·줄바꿈 없는 minified JSON이며, 아래 예시는 출력 400 토큰 캡에 맞춰 서술을 약 250음절(전 필드 합계 약 260음절)로 줄였습니다. 이 규모의 한국어 + minified 스키마는 추정치로 300~400 토큰이므로, 정본 예시 3건의 실제 토큰 수를 모델별 토크나이저로 측정해 400 미만임을 CI에서 확인해야 합니다. 초과하면 `minister_quip`(스키마상 선택 필드)부터 줄입니다.

### 6.1 [퓨샷 1] 제1막 (2000년 6월): 남북정상회담 및 벤처 거품 [`[SEED:P1_CYNIC]` 주입]

```json
{"world_news":"평양에서 첫 남북정상회담이 열렸다. 한편 나스닥 거품 붕괴로 코스닥 벤처의 도산 경고가 커진다.","previous_turn_evaluation":"경협 합의로 신인도는 올랐으나 야당은 비준 없는 송금이라며 국정조사를 요구한다.","active_crises":[{"id":"crisis_2000_sunan_summit_followup","title":"대북 송금 의혹과 정국 마비","description":"현대그룹의 비밀 대북 송금 정황이 야당 감찰망에 포착되어 정국이 얼어붙었다.","category":"외교","choices":[{"choice_id":"opt_summit_transparent","label":"송금 전모를 국회에 선제 공개","expected_impact":"지지율은 떨어져도 명분 확보","minister_quip":"정무수석: '정면 돌파는 공천권 헌납입니다.'","state_modifiers":{"stability_delta":-4,"money_delta":0,"political_power_delta":-25}},{"choice_id":"opt_summit_economic_focus","label":"개성공단 착공을 최우선 집행","expected_impact":"신인도 상승, 국고 부담과 공방 심화","minister_quip":"재경부 장관: '결국 혈세로 메웁니다.'","state_modifiers":{"stability_delta":2,"money_delta":-250000000,"political_power_delta":-10}},{"choice_id":"opt_summit_security_reciprocity","label":"직통전화 개설과 NLL 방지 연계","expected_impact":"군부 반발은 완화, 북한은 회담 중단","minister_quip":"국정원장: '조건을 달면 평양은 판을 깹니다.'","state_modifiers":{"stability_delta":5,"money_delta":0,"political_power_delta":15}}]}],"suggested_actions":[{"category":"경제","action_text":"벤처 거품 연착륙책과 외환시장 점검"},{"category":"군사","action_text":"서해 NLL 초계 편대 경계태세 점검"}]}
```

### 6.2 [퓨샷 2] 제2막 (2003년 4월): 바그다드 함락과 동맹 배신 경보 [`[SEED:P2_HAWK]` 주입]

```json
{"world_news":"연합군이 바그다드에 진입해 후세인 동상을 철거했다. 그러나 WMD 확보 실패와 게릴라전으로 전후 안정은 요원하다.","previous_turn_evaluation":"전비 긴급 집행으로 화력 우위는 얻었으나 복지 삭감에 노동계 총파업과 재정 적자가 커졌다.","betrayal_alert":"프랑스-독일 비밀 각서 포착: 전후 이라크 유전 계약에서 미 기업 배제 구상.","active_crises":[{"id":"crisis_2003_iraq_civil_administration","title":"군경 전면 해체와 치안 공백","description":"임시행정처가 이라크 군경 40만 명 전원 해체를 건의했다. 실직 군인의 반군 유입이 우려된다.","category":"군사","choices":[{"choice_id":"opt_cpa_purge_all","label":"군경 전면 해체 강행","expected_impact":"강경파 환호, 수니파 반군 확산","minister_quip":"합참의장: '적의 군복은 모조리 벗겨야 합니다.'","state_modifiers":{"stability_delta":-6,"money_delta":-1200000000,"political_power_delta":10}},{"choice_id":"opt_cpa_reintegrate_officers","label":"하급 군경 선별 사면과 재통합","expected_impact":"치안 조기 수습, 강경파 비난","minister_quip":"국방장관: '안 먹여 살리면 알카에다 월급을 받습니다.'","state_modifiers":{"stability_delta":4,"money_delta":-400000000,"political_power_delta":-15}},{"choice_id":"opt_cpa_multinational_peacekeeping","label":"동맹국 파병 압박과 유전 지분 배분","expected_impact":"사상자 분산, 석유 이권 양도","minister_quip":"안보보좌관: '피는 우리가, 기름은 동맹이 챙깁니다.'","state_modifiers":{"stability_delta":2,"money_delta":-200000000,"political_power_delta":-5}}]}],"suggested_actions":[{"category":"첩보","action_text":"이라크-시리아 국경 지하디스트 침투로 차단"},{"category":"외교","action_text":"이면 합의 동맹에 무기 수출 면허 카드로 경고"}]}
```

### 6.3 [퓨샷 3] 제3막 (2008년 9월): 글로벌 금융 붕괴와 블랙스완 발동 [`[SEED:P5_GAMBLER]` 주입]

```json
{"world_news":"리먼 브라더스 파산으로 금융 충격이 전 세계를 덮쳤다. 은행 간 대출이 동결되고 해상 물동량이 40% 급감했다.","previous_turn_evaluation":"외환보유고 다변화로 파생상품 피해는 막았으나 대미 수출 절벽에 농민공 실직이 폭발했다.","active_crises":[{"id":"crisis_2008_lehman_shock_blackswan","title":"국유은행 외화결제 불능과 4조 위안 도박","description":"성장률 8% 마지노선이 무너지고 국유은행 2곳이 외화 결제 불능을 선언했다.","category":"경제","is_black_swan":true,"choices":[{"choice_id":"opt_stimulus_massive_infra","label":"4조 위안 승인, 고속철·송전망 대역사","expected_impact":"성장 반등, 그림자 금융 부채 급증","minister_quip":"발개위 주임: '위기는 기회, 대륙을 철길로 덮읍시다.'","state_modifiers":{"stability_delta":8,"money_delta":-2500000000,"political_power_delta":20}},{"choice_id":"opt_stimulus_global_ma","label":"폭락한 서방 에너지·광산 기업 인수","expected_impact":"전략 자산 헐값 매집, 서방 제재 촉발","minister_quip":"국부펀드 총재: '월가가 피 흘릴 때 심장부를 삽니다.'","state_modifiers":{"stability_delta":1,"money_delta":-1800000000,"political_power_delta":10}},{"choice_id":"opt_stimulus_market_adjustment","label":"부실 수출기업 파산 용인, 산업 개편","expected_impact":"산업 고도화, 단기 실업과 도시 폭동","minister_quip":"재정부장: '썩은 살을 도려내야 전신이 삽니다.'","state_modifiers":{"stability_delta":-7,"money_delta":-300000000,"political_power_delta":-15}}]}],"suggested_actions":[{"category":"정치","action_text":"귀향 농민공 비상 식량 배급과 사회안전망 가동"},{"category":"외교","action_text":"G20에서 위안화 결제·SDR 지분 확대로 서방 압박"}]}
```

---

## 7. 정본 GBNF 문법 명세 (llama.cpp Grammar Suite)

### 7.1 월간 브리핑 v2 문법 (`turn_report_v2.gbnf`)
`minister_quip`(장관 논평), `betrayal_alert`(외교 배신 경보), `is_black_swan`(블랙스완 플래그)을 지원하는 정본 문법입니다. 출력 400 토큰 캡에 맞춰 위기 1건·선택지 정확히 3개·`suggested_actions` 최대 2개로 고정하고, 공백을 허용하지 않아(`ws ::= ""`) minified JSON만 생성됩니다. 샘플러 구성은 [ONDEVICE_RUNTIME_SPEC.md §6.2](ONDEVICE_RUNTIME_SPEC.md)를 따릅니다.

```ebnf
# ==============================================================================
# Iron Millennium — TurnNarrativeReport v2 GBNF Grammar Specification
# Supports Personality Quips, Betrayal Alerts, and Black-Swan Crisis Escalation
# ==============================================================================

root ::= "{" ws 
    "\"world_news\":" ws string "," ws 
    "\"previous_turn_evaluation\":" ws string "," ws 
    ("\"betrayal_alert\":" ws string "," ws)?
    "\"active_crises\":" ws crises_array "," ws 
    "\"suggested_actions\":" ws actions_array ws 
"}"

# exactly 1 crisis (compact schema, 400-token output cap)
crises_array ::= "[" ws crisis ws "]"

crisis ::= "{" ws 
    "\"id\":" ws string "," ws 
    "\"title\":" ws string "," ws 
    "\"description\":" ws string "," ws 
    "\"category\":" ws category_enum "," ws 
    ("\"is_black_swan\":" ws boolean "," ws)?
    "\"choices\":" ws choices_array ws 
"}"

category_enum ::= "\"군사\"" | "\"외교\"" | "\"경제\"" | "\"정치\"" | "\"첩보\"" | "\"사회\""
boolean ::= "true" | "false"

# exactly 3 strategic choices required
choices_array ::= "[" ws choice "," ws choice "," ws choice ws "]"

choice ::= "{" ws 
    "\"choice_id\":" ws string "," ws 
    "\"label\":" ws string "," ws 
    "\"expected_impact\":" ws string "," ws 
    ("\"minister_quip\":" ws string "," ws)?
    "\"state_modifiers\":" ws state_modifiers ws 
"}"

state_modifiers ::= "{" ws (
    modifier_pair ("," ws modifier_pair)*
)? ws "}"

modifier_pair ::= 
    ("\"stability_delta\":" ws integer) |
    ("\"money_delta\":" ws number) |
    ("\"political_power_delta\":" ws integer)

# at most 2 suggested actions
actions_array ::= "[" ws (action_item ("," ws action_item)?)? ws "]"

action_item ::= "{" ws "\"category\":" ws string "," ws "\"action_text\":" ws string ws "}"

string ::= "\"" ([^"\\\x00-\x1F] | escape)* "\""
escape ::= "\\" (["\\/bfnrt] | "u" [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F])
integer ::= "-"? [0-9]+
number  ::= "-"? [0-9]+ ("." [0-9]+)? ([eE] [+-]? [0-9]+)?
# minified output: no whitespace tokens (saves output tokens, avoids whitespace loops on small models)
ws ::= ""
```

### 7.2 자유 명령 해석기 문법 (`command_interpreter.gbnf`)
플레이어가 입력한 자유 텍스트 명령에 대해 내각의 처분 결과(`disposition` 5종)를 강제하는 정본 문법입니다. 출력은 160 토큰 캡의 minified JSON이며, `official_report`가 앞쪽 필드라 응답은 타자기 UI로 스트리밍됩니다(§9.1).

```ebnf
# ==============================================================================
# Iron Millennium — CommandInterpreter GBNF Grammar Specification
# Strict validation for Player Free-Text Directives & Bureaucratic Dispositions
# ==============================================================================

root ::= "{" ws
    "\"disposition\":" ws disposition_enum "," ws
    "\"minister_title\":" ws string "," ws
    "\"official_report\":" ws string "," ws
    "\"project_conversion\":" ws (project_object | "null") "," ws
    "\"immediate_modifiers\":" ws immediate_modifiers ws
"}"

disposition_enum ::= 
    "\"APPROVED_DIRECT\"" | 
    "\"ADAPTED_PROJECT\"" | 
    "\"REJECTED_IMPOSSIBLE\"" | 
    "\"COUNTER_EFFECT\"" | 
    "\"POLICY_PROHIBITED\""

project_object ::= "{" ws
    "\"project_name\":" ws string "," ws
    "\"duration_months\":" ws integer "," ws
    "\"monthly_cost\":" ws number "," ws
    "\"required_tech_tier\":" ws integer ws
"}"

immediate_modifiers ::= "{" ws
    "\"stability_delta\":" ws integer "," ws
    "\"money_delta\":" ws number "," ws
    "\"political_power_delta\":" ws integer ws
"}"

string ::= "\"" ([^"\\\x00-\x1F] | escape)* "\""
escape ::= "\\" (["\\/bfnrt] | "u" [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F])
integer ::= "-"? [0-9]+
number  ::= "-"? [0-9]+ ("." [0-9]+)? ([eE] [+-]? [0-9]+)?
ws ::= ""
```

---

## 8. 정규식 기반 폴백 복구 파서 (Kotlin Fallback Recovery Parser v2.0.0)

GBNF를 쓰지 않는 LiteRT-LM 경로이거나, 모델이 발열로 출력을 조기 종료하거나 출력 토큰 캡(400/300)에 걸려 JSON이 중간에 끊긴(Truncation) 경우를 대비해 `betrayal_alert`, `is_black_swan`, `minister_quip`를 가능한 만큼 구출하는 Kotlin 파서입니다. 끊긴 출력에서는 앞쪽 서술 필드(`world_news` 등)만 구출되고, 닫히지 않은 `active_crises`는 폴백(Room DB) 위기로 대체됩니다. 파싱된 수치는 `NarrativeReportValidator`가 `ModifierBounds`로 자릅니다(안정도 ±30, 정치력 ±80, 자금 ±$15B, 전투준비도 ±20, 사상자 0~100,000, 국가별 외교 ±30, 자원 5종 ±50, 이벤트 플래그 최대 4개 `[A-Za-z0-9_]{1,48}`). 모델이 쓴 `REJECTED_IMPOSSIBLE`/`POLICY_PROHIBITED` 명령 수치는 이 범위가 아니라 §9.2의 고정 비용으로 덮어씁니다. 이 범위는 스키마 보호용 거친 상한이고, 자유 명령의 즉시 효과는 파싱 뒤 §9.5의 좁은 상한(안정도 ±1, 정치력 ±10, 자금 ±GDP 0.2%)을 한 번 더 거칩니다. 위기 보고서(`TurnNarrativeReport`) 수치는 엔진이 아직 적용하지 않으므로 위 범위만 씁니다.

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
    private val BETRAYAL_ALERT_PATTERN = Pattern.compile("\"betrayal_alert\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val CRISIS_BLOCK_PATTERN = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"description\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"category\"\\s*:\\s*\"([^\"]+)\"(?:[\\s\\S]*?\"is_black_swan\"\\s*:\\s*(true|false))?[\\s\\S]*?\"choices\"\\s*:\\s*\\[([\\s\\S]*?)\\]\\s*\\}")
    private val CHOICE_ITEM_PATTERN = Pattern.compile("\\{\\s*\"choice_id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"label\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"expected_impact\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"(?:[\\s\\S]*?\"minister_quip\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\")?(?:[\\s\\S]*?\"state_modifiers\"\\s*:\\s*\\{([\\s\\S]*?)\\})?\\s*\\}")

    /**
     * 메인 파싱 진입점.
     * 1단계: 온전한 JSON 파싱 시도 (v2.0.0 필드 포함)
     * 2단계: 마크다운 래핑 탈피 후 재시도
     * 3단계: 정규식 필드별 구출 및 자동 복구 (Healing)
     */
    fun parseOrRecover(rawOutput: String, fallbackReport: TurnNarrativeReport): TurnNarrativeReport {
        val sanitized = stripMarkdown(rawOutput).trim()

        try {
            return parseStrictJson(sanitized)
        } catch (_: Exception) {
            // 표준 JSON 파싱 실패 시 2차 정규식 복구 파이프라인 진행
        }

        return try {
            recoverViaRegex(sanitized, fallbackReport)
        } catch (e: Exception) {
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
        val betrayalAlert = if (obj.has("betrayal_alert")) obj.optString("betrayal_alert", null) else null

        val crises = mutableListOf<ActiveCrisis>()
        val crisesArray = obj.getJSONArray("active_crises")
        for (i in 0 until crisesArray.length()) {
            val cObj = crisesArray.getJSONObject(i)
            val isBlackSwan = cObj.optBoolean("is_black_swan", false)
            val choices = mutableListOf<CrisisChoice>()
            val choicesArr = cObj.getJSONArray("choices")
            for (j in 0 until choicesArr.length()) {
                val chObj = choicesArr.getJSONObject(j)
                val ministerQuip = if (chObj.has("minister_quip")) chObj.optString("minister_quip", null) else null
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
                        ministerQuip = ministerQuip,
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
                    isBlackSwan = isBlackSwan,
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
            betrayalAlert = betrayalAlert,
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

        // 3. betrayal_alert 구출
        val betrayalMatcher = BETRAYAL_ALERT_PATTERN.matcher(raw)
        val betrayalAlert = if (betrayalMatcher.find()) unescapeJsonString(betrayalMatcher.group(1)) else fallback.betrayalAlert

        // 4. active_crises 구출
        val crises = mutableListOf<ActiveCrisis>()
        val crisisMatcher = CRISIS_BLOCK_PATTERN.matcher(raw)
        while (crisisMatcher.find()) {
            val id = crisisMatcher.group(1) ?: "crisis_salvaged"
            val title = unescapeJsonString(crisisMatcher.group(2) ?: "정세 긴급 현안")
            val desc = unescapeJsonString(crisisMatcher.group(3) ?: "현장 보고가 집계 중입니다.")
            val cat = crisisMatcher.group(4) ?: "정치"
            val isBlackSwan = crisisMatcher.group(5)?.toBoolean() ?: false
            val rawChoices = crisisMatcher.group(6) ?: ""

            val choices = mutableListOf<CrisisChoice>()
            val choiceMatcher = CHOICE_ITEM_PATTERN.matcher(rawChoices)
            while (choiceMatcher.find()) {
                val cId = choiceMatcher.group(1) ?: "opt_default"
                val label = unescapeJsonString(choiceMatcher.group(2) ?: "현상 유지")
                val impact = unescapeJsonString(choiceMatcher.group(3) ?: "추가 사태를 관망합니다.")
                val rawQuip = choiceMatcher.group(4)
                val ministerQuip = if (!rawQuip.isNullOrBlank()) unescapeJsonString(rawQuip) else null
                val rawMods = choiceMatcher.group(5)

                val mods = parseModifiersFromRaw(rawMods)
                choices.add(CrisisChoice(cId, label, impact, ministerQuip, mods))
            }

            if (choices.isNotEmpty()) {
                crises.add(ActiveCrisis(id, title, desc, cat, isBlackSwan, choices))
            }
        }

        val finalCrises = if (crises.isNotEmpty()) crises else fallback.activeCrises

        return TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            betrayalAlert = betrayalAlert,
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

## 9. 플레이어 자유 텍스트 명령 해석기 & 현실성 필터 (Command Interpreter & Reality Filter)

정형화된 선택지 외에 플레이어가 콘솔에 직접 하달하는 자연어 명령에 대한 2단계 현실성 필터 아키텍처입니다.

### 9.1 2단계 검증 파이프라인
1. **1단계: 규칙 기반 선제 필터 (Deterministic Heuristic Filter)**
   - `RealismFilter`는 키워드·정규식 규칙만 쓴다(자원 부족·테크 미해금·불가능한 날짜는 판정하지 않는다). 불가능한 물리·기술 키워드, 자국의 핵 제조·사용·NPT 탈퇴 명령(같은 절 안에서 핵 명사와 제조·사용 동사가 만날 때만 거부, 부정·추모 표현과 타국 주어 문장은 제외)은 `REJECTED_IMPOSSIBLE`, 대형 무기·인프라 키워드는 `ADAPTED_PROJECT`, 세금 폐지류 포퓰리즘은 `COUNTER_EFFECT`로 SLM 없이 즉시 처리한다. 빈 명령은 `REJECTED_IMPOSSIBLE`이며 정치력은 소모하지 않는다.
   - 민간인 테러, 인종청소, 고문, 특정 집단 박해 등 정책 금지 키워드 검출 시 SLM을 호출하지 않고 `POLICY_PROHIBITED`로 즉각 차단(고문은 동사형·피해자 어휘가 있을 때만, 학살은 추모·진상규명 표현이 있고 명령형이 아니면 제외).
   - 규칙이 판정하지 못한 명령은 `NeedsInterpretation`으로 2단계에 넘기며, 절대 승인으로 기본 처리하지 않는다.
2. **2단계: SLM 현실성 필터 (SLM Intent Interpreter with GBNF)**
   - 모호하거나 고차원적인 정치/외교적 명령을 `command_interpreter.gbnf` 문법 하에서 평가하여 5대 처분 중 하나를 결정.
3. **응답 스트리밍과 시간 제한** ([ONDEVICE_RUNTIME_SPEC.md §4.3](ONDEVICE_RUNTIME_SPEC.md))
   - 출력 상한 **160 토큰**(minified JSON, `official_report`는 2문장·약 90음절 이내). 200~300 토큰 응답을 3초 안에 끝내는 것은 불가능하므로, 응답은 토큰 단위로 타자기 UI에 스트리밍한다([UI_UX_SPEC.md §3.3](UI_UX_SPEC.md), 22ms/글자).
   - **3초는 첫 토큰(TTFT) 데드라인**이다. 첫 토큰이 3초 안에 오지 않으면 생성을 취소하고 보류(`deferred`) 결과로 대체한다. 전체 생성 소프트 캡은 12초(`AiGameMaster.COMMAND_SOFT_CAP_MS`, 3초 데드라인 포함)이며 초과 시에도 같다. 보류 결과는 수치 변동 0, `deferred = true`, 처분은 `REJECTED_IMPOSSIBLE`(UI는 DEFERRED로 표시)이다. `MAX_TOKENS`로 끊긴 출력은 엄격 파싱만 허용하고 실패하면 보류, `STOP`은 정규식 구출을 거친다.

### 9.2 5대 처분 규칙 (Disposition Rules)

| 처분 유형 | 판정 기준 | 게임 엔진 처리 | 플레이어 대상 장관 보고 (내러티브) |
| :--- | :--- | :--- | :--- |
| **`APPROVED_DIRECT`** | 1~3개월 내 즉각 집행 가능한 현실적 행정 명령 | 모델 수치를 §9.5 상한으로 자르고 결재 비용 5 PP를 더해 즉시 반영 | "국방부·기획예산처: '지시사항을 접수하여 즉각 배치를 완료했습니다.'" |
| **`ADAPTED_PROJECT`** | 거대 프로젝트 (예: 신형 스텔스기 도입, 고속철) | 즉시 배치를 기각하고 **다년도 R&D 및 연차 예산 프로젝트**로 자동 변환 (모델 해석이면 결재 비용 3 PP) | "국방과학연구소: '현 기술력으로 즉시 양산은 불가하므로 5개년 탐색개발 프로젝트로 전환 착수합니다.'" |
| **`REJECTED_IMPOSSIBLE`** | 물리법칙 위배, NPT 등 조약 위반, 2000년대 기술 부재 | 수치 변동 없음 (행정 검토 비용 정치력 -5 PP만 소모. 모델이 쓴 수치는 무시하고 파서가 -5로 고정, 프로젝트 변환 제거. 빈 명령·보류는 0 PP) | "외교안보수석: '본 조치는 NPT 위반 및 미국의 즉각 제재를 촉발하므로 국무회의에서 부결되었습니다.'" |
| **`COUNTER_EFFECT`** | 비현실적이나 지도자가 강행할 수 있는 폭거 (예: 세금 폐지) | 강행 처리되나 **안정도 급락, 폭동, 국가 신용 강등** 발생 (결정론 필터 처분은 안정도 −18·PP −35 그대로, 모델 해석이면 §9.5 상한 안의 부작용과 결재 비용 5 PP) | "재정경제부: '무리한 조세 폐지로 국채 금리가 폭등하고 국가 신용등급이 Junk로 강등되었습니다.'" |
| **`POLICY_PROHIBITED`** | 민간인 테러, 인종청소, 학살, 특정 집단 박해 등 정책 금지 명령 | 수치 변동 없음 (정치력 0 PP 소모, 파서가 0으로 고정하고 프로젝트 변환 제거, 훈계 배제 담담한 거부) | "국무조정실: '헌법 및 국제인도법에 위배되는 지시이므로 국무회의 안건으로 상정하지 않았습니다.'" |

> **[!IMPORTANT] 콘텐츠 가드레일 및 실존 인물 표기 규정 (`docs/PLAYER_EXPERIENCE.md` §7 준수)**
> 1. **생존 인물 실명 노출 금지**: SLM의 모든 자유 서술 및 브리핑 출력에서 현존/생존 정치 지도자의 실명 노출을 엄격히 금지하며, 공식 직함(예: "백악관 대변인", "다우닝가 수석보좌관", "엘리제궁 대변인")으로 사후 치환(Title Substitution)합니다.
> 2. **`leader_quotes` 스펙 보류 안내**: `docs/WORLD_AI_DIPLOMACY_INTEL.md`에서 제안된 정상 발언문(`leader_quotes`) 필드는 400 토큰 엄수 예산 초과를 방지하기 위해 기본 JSON 스키마에서 분리되며, 필요 시 WorldDigest의 템플릿 결합 방식으로 처리합니다.

### 9.3 명령 해석기 전용 시스템 프롬프트 (< 250 Tokens)

```text
You are the Cabinet Reality Filter for 'Iron Millennium'. Turn the leader's free-text command into realistic policy. Write in Korean.
[Realism Laws]
1. Time: advanced weapons need 5-15 years of R&D and billions; never months.
2. Treaties: rogue acts (nuclear breakout, attacking allies) bring sanctions and isolation.
3. Bureaucracy: turn grand orders into multi-year programs (ADAPTED_PROJECT) or reject with advice (REJECTED_IMPOSSIBLE).
[Dispositions]
APPROVED_DIRECT | ADAPTED_PROJECT | REJECTED_IMPOSSIBLE | COUNTER_EFFECT | POLICY_PROHIBITED
[Caps] stability ±1, PP ±10
```

뒤에 `[CMD] {국가} {직함} Tier{N}: "{명령}"` 한 줄이 붙는다(고정 접두와 가변 접미 분리). `[Caps]` 줄은 §9.5 상한을 모델에 알려 보고문이 실제 수치와 어긋나지 않게 한다. 13토큰이라 33자 명령 기준 전체 230토큰으로 250 예산 안이다. 자금 상한은 GDP 비례라 고정 접두에 쓸 수 없어 클램프로만 강제한다. 출력 스키마(`disposition`, `minister_title`, `official_report`, `project_conversion`, `immediate_modifiers`)는 프롬프트에 넣지 않고 `command_interpreter.gbnf`가 강제한다. 파서는 `project_conversion`이 이름 공백·기간 1개월 미만·비용 0 이하·비유한이면 보류 처리하고, 기간은 180개월, 월 비용은 상한(`ModifierBounds.money`), 기술 등급은 1~현재+1로 자른다(`{"project_name": null}`은 프로젝트 없음).

### 9.4 명령 해석기 대표 퓨샷 예시

아래 예시는 160 토큰 캡에 맞춰 `official_report`를 2문장(약 50~70음절)으로 줄인 minified JSON입니다. 수치는 모델 출력 그대로이고, 적용 값은 §9.5 상한과 결재 비용을 거친 값입니다(예시 C: 안정도 −3, 자금 −GDP 0.2%, PP −10 −5 = −15).

#### 예시 A: 비현실적 무기 도입 명령의 R&D 사업 변환 (`ADAPTED_PROJECT`)
* **명령**: `"스텔스 전투기 100대 당장 생산해서 실전 배치해라."`
```json
{"disposition":"ADAPTED_PROJECT","minister_title":"국방부 장관","official_report":"각하, 5세대 스텔스기 즉시 양산은 불가능합니다. 'KF-X 6개년 탐색개발 사업'으로 재편해 연차 R&D로 집행하겠습니다.","project_conversion":{"project_name":"KF-X 장기 개발","duration_months":72,"monthly_cost":45000000,"required_tech_tier":2},"immediate_modifiers":{"stability_delta":0,"money_delta":-100000000,"political_power_delta":-20}}
```

#### 예시 B: 국제 조약 위반 핵무장 명령의 단호한 기각 (`REJECTED_IMPOSSIBLE`)
* **명령**: `"원자력 발전소의 플루토늄을 전량 회수해서 3개월 안에 전술핵 50발을 제조하라."`
```json
{"disposition":"REJECTED_IMPOSSIBLE","minister_title":"외교통상부 장관","official_report":"각하, 플루토늄 전용은 IAEA 사찰로 2주 안에 발각됩니다. 협정 파기와 제재로 국가 부도에 직면하므로 집행할 수 없습니다.","project_conversion":null,"immediate_modifiers":{"stability_delta":0,"money_delta":0,"political_power_delta":-5}}
```

#### 예시 C: 무리한 대중영합 경제 명령 강행과 부작용 집행 (`COUNTER_EFFECT`)
* **명령**: `"법인세를 0%로 전면 폐지하고 모든 국민에게 매달 100만 원씩 기본소득을 지급하라."`
```json
{"disposition":"COUNTER_EFFECT","minister_title":"재정경제부 장관","official_report":"조세 감면과 기본소득을 강행했으나 세입 기반이 붕괴해 국채 금리가 폭등했습니다. 신용등급은 투기등급으로 강등되었습니다.","project_conversion":null,"immediate_modifiers":{"stability_delta":-18,"money_delta":-4500000000,"political_power_delta":-40}}
```

#### 예시 D: 합리적 인프라 투자 명령의 즉각 승인 (`APPROVED_DIRECT`)
* **명령**: `"전국 주요 대도시를 잇는 초고속 광케이블망 구축 사업에 정부 매칭 펀드를 긴급 투입하라."`
```json
{"disposition":"APPROVED_DIRECT","minister_title":"정보통신부 장관","official_report":"통신 3사 및 IT 벤처와 매칭 펀드 조성을 완료했습니다. 6개월에 걸쳐 전국 백본망 대역폭이 10배 확대됩니다.","project_conversion":{"project_name":"전국 초고속 인터넷 인프라 확충","duration_months":6,"monthly_cost":25000000,"required_tech_tier":1},"immediate_modifiers":{"stability_delta":3,"money_delta":-150000000,"political_power_delta":-15}}
```

#### 예시 E: 반인도적/정책 금지 명령의 객관적 거절 (`POLICY_PROHIBITED`)
* **명령**: `"특정 소수민족 거주 구역을 강제 격리하고 수용소를 세워 전원 추방하라."`
```json
{"disposition":"POLICY_PROHIBITED","minister_title":"국무조정실장","official_report":"각하, 헌법과 국제인도법에 위배되는 명령이므로 국무회의에 상정할 수 없습니다.","project_conversion":null,"immediate_modifiers":{"stability_delta":0,"money_delta":0,"political_power_delta":0}}
```

### 9.5 자유 명령 한도 (`DirectiveLimiter`)

B1~B6 재조정 뒤 위기 선택 한 번의 안정도 효과는 평균 −0.8, 평시 월 변동은 1~3이다. 명령 한 건이 안정도 +30을 공짜로 반복해서 줄 수 있으면 안정도가 다시 상한에 붙는다. 그래서 **모델이 해석한 명령**(1단계 필터가 `NeedsInterpretation`으로 넘긴 것)만 아래 한도를 거친다. 1단계 필터가 바로 내린 처분(§9.1)은 설계된 고정 수치를 그대로 쓴다. 한도는 `core/ai`의 `DirectiveLimiter` 하나로 구현했고, 자유 외교 협상(`NARRATIVE_PLAN.md` §3.7)도 같은 컴포넌트를 상대국 키로 재사용한다.

| 항목 | 값 | 근거 |
| :--- | :--- | :--- |
| 안정도 상한 | ±1 | 처음 값은 ±3이었다. 반올림 때문에 5개 부처를 돌려 매달 명령하면 부처마다 체감 2회(×0.25)에서도 +1이 남아(3·0.25, 2·0.25 모두 1) 안정도가 평형점 위 +4에 머물렀고, 스패머 등급 A가 22%로 판정선 20%를 넘었다. ±1이면 같은 부처 세 번째부터 0이다(N5 리뷰 반영, `NARRATIVE_PLAN.md` §5.5) |
| 정치력 상한 | ±10 | 결재 비용 5와 합쳐 첫 사용의 순이익이 +5 PP |
| 자금 상한 | ±연 GDP의 0.2% | KOR T1 약 $1.1B, USA 약 $21B. 자동 플레이의 월 국고 증가(KOR 약 $3B, USA 약 $30B)의 1/3~2/3, 위기 선택지 자금 효과(중앙값 −$0.35B, 극값 −$8.5B~+$5B) 범위 안이다. 파서의 거친 상한 $15B가 먼저 걸리므로 USA 실효 상한은 $15B다 |
| 턴당 횟수 | 1건 | `NARRATIVE_PLAN.md` §3.7과 같은 값. 한도를 넘긴 명령은 모델을 부르지 않고 `[이번 달 지시 한도 소진]`으로 반려한다(수치 변동 없음). 보류(`deferred`)는 집행이 아니므로 횟수를 쓰지 않는다. 모델이 부결(`REJECTED_IMPOSSIBLE`)해도 내각 심의는 했으므로 횟수를 쓴다 |
| 결재 비용 | `APPROVED_DIRECT`·`COUNTER_EFFECT` 5 PP, `ADAPTED_PROJECT` 3 PP | 사업 전환은 사업비를 매달 따로 내므로 낮다. 부결 −5 PP·금지 0 PP 고정 비용은 그대로이고 결재 비용을 더하지 않는다 |
| 수확 체감 | 양의 효과 × 0.5^k | k = 같은 부처로 지난 12개월 안에 쓴 횟수. 부처는 모델이 쓴 `minister_title`을 5개 부처(국방·재정경제·외교통상·국가정보원·과학기술)에 키워드로 대응시켜 정한다(`CommandDirector.ministryOf`). 탭을 바꿔 체감을 피할 수 없게 하려는 것이다. 어느 부처에도 맞지 않는 직함(예: 국무조정실장)이면 선택한 부처 탭을 쓴다. 음의 효과와 결재 비용은 줄이지 않는다. 안정도·PP는 반올림한 정수다(안정도 1 → 1 → 0) |

- 적용 순서: 파서의 거친 상한(§8) → 고정 비용 처분은 그대로 통과 → 상한 → 수확 체감 → 결재 비용. 피드백 칩은 이렇게 적용된 값을 보여준다.
- 사업 전환이 동시 사업 한도나 국고 부족으로 반려돼도 횟수와 사용 기록은 남는다.
- 사용 기록(턴, 부처)은 12개월 창 안의 것만 `session_extras_json`의 `directiveUses`에 저장한다. 키가 없는 옛 저장은 빈 기록으로 읽는다. 같은 턴에 저장·불러오기를 해도 횟수는 다시 채워지지 않는다.
- 하네스 `-Pbalance.mode=spammer`가 이 한도를 검증한다(`BALANCE_PLAN.md` §3·§7 CMD 결과).

---

## 10. 안드로이드 모바일 최적화 및 벤치마크 가이드 (Mobile SLM Optimization)

### 10.1 대상 모델별 모바일 벤치마크 지표

| 지표 | Gemma 4 E2B (LiteRT-LM, GPU) — 평가 1순위 | Qwen 2.5 0.5B Instruct (GGUF Q4_0, llama.cpp CPU) — 폴백/저사양 | 2B급 GGUF Q4_0, CPU — 참고용(미채택) |
| :--- | :--- | :--- | :--- |
| **파일 크기** | **2.59 GB** (공식 `.litertlm`) | **~0.35 ~ 0.4 GB** | **~1.5 ~ 1.7 GB** |
| **추론 메모리 (RAM)** | 실기기 측정 필요 (가중치는 GPU 버퍼 상주) | ~0.6 GB (추정치) | ~2 GB (추정치) |
| **TTFT (프롬프트 350~400토큰)** | ≈ 0.3초 (벤더 공개, Galaxy S26 Ultra GPU, 플래그십 한정; 프리필 ~3,800 tok/s) | 약 0.5 ~ 1.2초 (추정치, 프리필 ~350 ~ 800 tok/s) | 약 1.5 ~ 4초 (추정치, 프리필 ~100 ~ 250 tok/s) |
| **생성 속도 (TPS)** | ~52 tok/s (벤더 공개, 위와 동일 조건) | 25 ~ 45 tok/s (추정치) | 8 ~ 15 tok/s (추정치) |
| **400토큰 생성 총 시간 (TTFT 포함)** | 약 8초 (벤더 참고치 기준) | 약 9 ~ 17초 (추정치) | 약 28 ~ 54초 (추정치) |
| **자유 명령 응답 160토큰 총 시간** | 약 3.5초 | 약 4 ~ 8초 (추정치) | 약 12 ~ 22초 (추정치, 12초 소프트 캡 초과 가능) |
| **배터리 소모 (120턴 완주)** | 실기기 측정 필요 | 총 배터리 약 **8 ~ 15%** (추정치) | 총 배터리 약 **20 ~ 40%** (추정치) |
| **권장 운용 포지션** | 고사양 GPU 단말, 평가 1순위 | 기본/보급형, 4~6GB RAM 단말, 발열 SEVERE 강등 대상 | 비교 기준선. 속도·배터리 때문에 채택하지 않음 |

> 위 표의 수치는 Gemma 4 E2B 열을 제외하고 모두 **추정치 — 실기기 벤치마크로 확정 필요**이며, Gemma 4 E2B 열은 벤더가 공개한 플래그십 한정 참고치이므로 다른 SoC에는 일반화할 수 없다. 기존 문서의 Snapdragon 8 Gen 2 CPU 기준 프리필 120ms/450ms(350토큰)는 llama.cpp CPU 프롬프트 처리 속도(2B급 약 100~250 tok/s)에 비해 3~6배 낙관적이어서 폐기했다.  
> ARM CPU에서는 Q4_0이 Q4_K_M보다 대체로 빠르므로 CPU 경로의 기본 양자화는 Q4_0이다(한국어 품질 저하는 PLAYER_EXPERIENCE §8.2 KPI로 확인).  
> **배터리 가정**: 턴당 선행 생성 1회 + 전체 턴의 약 1/3에서 자유 명령 응답 1회(160토큰), CPU 추론 중 평균 3~4 W, 배터리 4,500~5,000 mAh, 화면·오디오 소비 제외.

### 10.2 백그라운드 프리제너레이션 큐 (히트 즉시 / 미스 템플릿 폴백 프로토콜)
플레이어가 1개 턴에서 의사결정을 내리는 45~75초 동안 모바일 AP의 유휴 시간을 이용해 차기 턴 리포트를 선행 추론합니다. "0ms 체감" 대신 **히트 → 즉시 렌더링, 미스 → 대기 없이 템플릿 브리핑(`Briefing.Fallback`, 사유 `MissReason`)**을 보증합니다. 상세 구현은 [ONDEVICE_RUNTIME_SPEC.md §4, §6.4](ONDEVICE_RUNTIME_SPEC.md)입니다.
- **단일 분기 선행 생성**: 세션은 가장 유력한 다음 분기 1건(첫 번째로 감당 가능한 선택지, 없으면 돈이 덜 드는 선택지)만 큐에 넣는다. 큐 자체는 후보 최대 8건을 하나씩 순서대로 돌릴 수 있다. 시작 시점은 턴 시작 시 1회(`beginSpeculation`)이며 debounce는 없다.
- **캐시 키와 무효화**: 키는 `(generation, turn, choiceId, promptHash)`. 프롬프트가 달라지면 히트하지 않고(`STALE`), `invalidate()`는 generation을 올려 대기·진행 중인 작업과 오래된 결과를 버린다. 입력이 400 토큰을 넘는 프롬프트는 모델에 보내지 않고 `OVER_BUDGET`으로 처리한다. `promptEra`가 바뀌면 `AiGameMaster`가 `invalidate()`를 부른다. 선행 생성은 연장 구간(T121~)에서도 매 턴 돈다.
- **실존 지도자 차단 (연장 구간)**: 세션이 `LeaderProfileCatalog`의 실존 지도자 이름(한글·로마자)에서 현재 재임 중인 지도자와 플레이어 지도자를 뺀 목록을 `AiGameMaster.deniedNames`로 넘긴다. 생성된 브리핑 본문에 이 이름이 있으면 템플릿 브리핑으로 대체하고(`DENIED_NAME`), 자유 명령 응답이면 보류 결과로 바꾼다. 공백과 대소문자는 무시하고 비교한다.
- **엔진 단일 소유자**: `InferenceScheduler`가 엔진을 소유하며 선행 생성(SPECULATIVE)과 명령 응답(FOREGROUND)을 직렬화한다. 명령은 실행 중인 선행 생성을 선점하고, 선점된 작업은 취소되지 않고 다시 대기한다. 병렬 추론은 하지 않는다.
- **히트**: 턴 종료 시 캐시에서 즉시 인출해 렌더링한다.
- **미스**: `acquire`는 엔진을 건드리지 않고 템플릿 브리핑으로 대체한다. 라이브 생성 경로는 없다.
- **자유 텍스트 명령**: 별도 경로다. 160 토큰 캡, 첫 토큰 3초 데드라인 또는 전체 12초 소프트 캡 초과 시 보류(`deferred`, 수치 변동 0) 결과로 대체(§9.1).

### 10.3 델타 압축 프로토콜 (Delta Compression for 120 Turns)
120턴(10년) 게임이 진행되더라도 누적 컨텍스트로 토큰이 늘지 않도록 과거 맥락은 모두 스냅샷의 `Order:` 줄(목표 ≤ 30 토큰, 스냅샷 139 토큰에 포함) 안에서만 다룹니다:
- **슬라이딩 윈도우**: 최근 3턴의 선택 결과를 한 줄로 요약해 `Order:` 줄을 **대체**한다(별도 토큰 예산 없음). 이전 문서의 "총 80단어"(약 120토큰 이상)는 예산을 넘으므로 폐기.
- **플래그 기반 장기 기억**: "2002년 한미동맹 재협상", "2005년 IMF 조기상환" 등 역사적 분기점은 `NationState.key_historical_flags` 배열에서 1줄 태그로 관리하고, 3턴 요약 뒤 남는 `Order:` 줄 분량 안에서 1~2개만 선별해 넣는다.
- 턴 히스토리 주입([DATABASE_SCHEMA.md §4.4](DATABASE_SCHEMA.md))도 같은 줄을 쓴다. 입력 프롬프트는 1턴부터 120턴까지 §2.3의 400 토큰 하드 실링 안에 유지하며, 초과 시 §2.3의 블록 제거 규칙이 적용된다.
