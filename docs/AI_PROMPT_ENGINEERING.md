# Iron Millennium — On-Device AI Prompt Engineering & Grammar Specification

> **버전**: v2.0.0 (Comprehensive Overhaul)  
> **기준 일자**: 2026-10-08  
> **대상 플랫폼**: Android Native (Offline On-Device AI)  
> **대상 모델**: Qwen 2.5 0.5B Instruct (초경량/고속 정본), Gemma 2 2B / Llama 3.2 1B Instruct (플래그십 내러티브)  
> **엔진 프레임워크**: llama.cpp (Android C++17 NDK/JNI), Google MediaPipe GenAI LLM API (보조)  
> **준수 규격**: [DATA_SCHEMA.md](file:///home/ubuntu/iron-millennium/docs/DATA_SCHEMA.md), [GDD.md](file:///home/ubuntu/iron-millennium/docs/GDD.md), [ARCHITECTURE.md](file:///home/ubuntu/iron-millennium/docs/ARCHITECTURE.md), [ONDEVICE_RUNTIME_SPEC.md](file:///home/ubuntu/iron-millennium/docs/ONDEVICE_RUNTIME_SPEC.md)

---

## 1. 개요 및 온디바이스 SLM 구동 철학 (Executive Overview & Philosophy)

### 1.1 모바일 온디바이스 SLM의 물리적 한계와 극복 전략
*Iron Millennium*은 외부 클라우드 API 호출 및 서버 비용이 전혀 없는 **100% 오프라인 온디바이스 대전략 시뮬레이션(Grand Strategy Game)**입니다. 스마트폰 AP(CPU/GPU/NPU)에서 구동되는 0.5B~2B 소형 언어 모델(SLM)은 저전력·저메모리 환경에서 다음과 같은 물리적 제약에 직면합니다:

1. **엄격한 토큰 예산 (Hard Token Ceiling < 400 Tokens)**:
   - 컨텍스트 길이가 증가할수록 KV 캐시 메모리 점유율과 Time-To-First-Token(TTFT) 프리필 지연시간이 급증합니다.
   - v1.0.0 명세는 시스템 프롬프트(411토큰)와 상태 스냅샷(262토큰)으로 총 673토큰에 달하여 모바일 한도를 68% 초과하는 치명적 병목을 유발했습니다.
   - **v2.0.0 혁신**: GBNF 문법 제약 샘플링(Grammar Sampling)을 통해 프롬프트 내부의 장황한 JSON 스키마 명세를 100% 제거하고, 총 입력 토큰을 **344 토큰**으로 압축하여 400 토큰 하드 실링을 완벽히 보증합니다.
2. **구조적 환각의 원천 봉쇄 (Zero Structural Hallucination via GBNF)**:
   - 0.5B~2B 급 모델은 복잡한 다중 지시문 수행 시 JSON 따옴표 탈출 오류나 임의 필드 생성으로 파싱 에러를 유발합니다.
   - `turn_report_v2.gbnf` 및 `command_interpreter.gbnf`를 C++ llama.cpp 샘플러 단계에서 강제하여 토큰 레벨에서 단 1바이트의 문법 이탈도 허용하지 않습니다.
3. **지정학적 극적 긴장감과 예측 불가능성 주입 (Dynamic Dramatic Tension)**:
   - 기존의 단조롭고 메마른 관료적 보고서 어조를 타파하고, 플레이어의 선택과 국가 위기도에 따라 **5대 고유 퍼스널리티 시드**, **동적 4단계 블랙스완 위기 격상**, **막후 외교 배신 전문(Back-Channel Cable)**을 동적으로 주입하여 매 턴 손에 땀을 쥐는 권력 투쟁의 현실을 연출합니다.

---

## 2. 월간 내러티브 시스템 프롬프트 & 입력 압축 체계 (Compressed System Prompt & Snapshot)

### 2.1 초압축 정본 시스템 프롬프트 (125 Tokens)
GBNF 문법 엔진이 출력 데이터의 JSON 구조를 100% 강제하므로, 프롬프트 본문에서 불필요한 스키마 정의를 완전히 제거했습니다. 순수 인과관계와 톤앤매너 규칙만을 고밀도로 압축했습니다.

```text
Geopolitical Game Master for 'Iron Millennium' (2000-2010). Output TurnNarrativeReport JSON.
Guidelines:
1. Tone: Authoritative, tense declassified intelligence dossier. High stakes, realistic cynicism.
2. Causality: Player orders trigger unintended butterfly effects, diplomatic friction, or cabinet leaks.
3. Field rules:
- world_news: 1 paragraph global context affecting player.
- previous_turn_evaluation: Direct consequences & domestic backlash of previous orders.
- active_crises: 1 acute dilemma with 3 strategic choices having realistic stability/money/pp trade-offs.
- suggested_actions: 2 ministerial policy recommendations.
```

### 2.2 초압축 국가 상태 스냅샷 양식 (`[CURRENT_STATE]`, 199 Tokens)
120턴 진행 중 매 턴 엔진(`TurnManager`)이 생성하여 프롬프트에 주입하는 압축 상태 문자열입니다. 핵심 수치와 직전 명령을 단 199 토큰 내외로 압축합니다.

```text
[CURRENT_STATE]
Turn: 2000-06 (6/120) | KOR (김대중)
Res: Money=$84.2B (+$1.1B/m) | PP=145 | Oil=65 | Steel=120 | Elec=65
Econ: GDP=6.2% | Inf=2.4% | Unemp=3.9% | Trade=+$1.4B
Mil: Army=28 div | Navy=7 flt | Air=12 wg | Spec=3 bde | Supply=82%
Dom: Stab=74% | Appr=66% | Opp=36% | Focus=chaebol_reform
Dip: USA=+85 | JPN=+60 | CHN=+45 | RUS=+40 | PRK=-65
Order: "대북 4대 경협 합의 추진 및 금강산 육로관광 협의"
```

### 2.3 토큰 예산 검증 및 비교표 (BPE 실측 기준)

| 구성 요소 | 기존 v1.0.0 명세 | 오버홀 v2.0.0 명세 | 절감율 | 시스템 영향 및 모바일 혜택 |
| :--- | :--- | :--- | :--- | :--- |
| **시스템 프롬프트** | 411 토큰 | **125 토큰** | **-69.6%** | 프롬프트 프리필 TTFT 지연 3배 이상 단축 |
| **동적 퍼스널리티 시드** | 미지원 (0 토큰) | **20 토큰** | 신규 추가 | 5대 개성 부여 및 내각 갈등 톤앤매너 완벽 제어 |
| **압축 상태 스냅샷** | 262 토큰 | **199 토큰** | **-24.0%** | 모든 거시경제/군사 핵심 지표 누락 없이 압축 |
| **총 입력 토큰 (Total Input)** | **673 토큰** | **344 토큰** | **-48.9%** | **400 토큰 하드 리밋 완벽 준수! (안전 마진 56토큰 확보)** |

> **안전 마진(Safety Margin) 운용 정책**:  
> 기본 344 토큰 상태에서, 외교 배신 위기 시 `[DIPLOMATIC_DOSSIER]` 전문(~30토큰)이나 블랙스완 경보 플래그(~15토큰)가 추가 주입되더라도 **최대 389 토큰**으로 400 토큰 상한선을 절대 돌파하지 않습니다.

---

## 3. 5대 고유 AI 퍼스널리티 시드 체계 (Distinct AI Personality Modifiers & Seeds)

단조롭고 메마른 중립적 관료 보이스를 탈피하기 위해, 엔진은 국가의 정세, 지지율, 군사적 긴장도, 내각 성향에 따라 아래 5대 고유 퍼스널리티 시드 중 하나를 프롬프트 상단에 단 20~25 토큰으로 동적 주입합니다.

```
+----------------------------------------------------------------------------------------------------+
| P1. [SEED:P1_CYNIC]        (냉소적 관료주의자) : 부패와 위선 조롱, 각료들의 밥그릇 싸움 및 밀실 야합 폭로 |
| P2. [SEED:P2_HAWK]         (강경 군부 매파)   : 외교는 나약함, 오직 군사력과 결사항전, 선제 타격 진언    |
| P3. [SEED:P3_DIPLOMAT]     (신중한 외교 타협파): 긴장 고조 극구 경계, 다자주의와 조약 준수, 확전 공포   |
| P4. [SEED:P4_RADICAL]      (혁명적 이상주의자) : 기득권 타파와 급진 개혁, 반동 세력 척결, 체제 변혁 선동|
| P5. [SEED:P5_GAMBLER]      (변덕스런 마키아벨리): 벼랑 끝 전술, 동맹 배신도 서슴지 않는 고위험 도박수   |
| S0. [SEED:NEUTRAL_RECORD]  (엄숙한 역사 기록관): 참사/비극 전용, 냉소·풍자 배제 객관적 사실 엄숙 기록|
+----------------------------------------------------------------------------------------------------+
```

### 3.1 5대 퍼스널리티 + 참사 전용 기록관 명세표

| ID | 퍼스널리티 명칭 | 핵심 심리 및 국정 철학 | 시그니처 톤 & 어휘 (KO/EN) | 프롬프트 주입 시드 태그 (토큰 수) | 트리거 및 발동 조건 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **P1** | **Satirical Cynic**<br/>(냉소적 관료주의자) | "모든 정책은 누군가의 사익 추구일 뿐이다." 정치인의 대의명분을 불신하고 각료들의 면피와 밀실 야합을 냉소적으로 조롱함. | *어휘*: 허울 좋은 미사여구, 밀실 야합, 밥그릇 싸움, 면피성 대책, 눈먼 돈<br/>*Tone*: Sarcastic realism, disillusioned, biting cynicism | `[SEED:P1_CYNIC] Tone: Sarcastic realism. Expose ministerial hypocrisy, back-room deals, and bureaucratic self-interest.` (~22 토큰) | 권력형 부패 스캔들, 안정도 40~60%, 여야 정쟁 격화, 감사원 적발 시 |
| **P2** | **Military Hawk**<br/>(강경 군부 매파) | "평화는 오직 압도적인 화력으로만 지켜진다." 외교적 타협을 굴종으로 치부하며, 적의 침략 야욕을 경고하고 군비 증강을 강박적으로 촉구함. | *어휘*: 결사항전, 궤멸적 타격, 주권 침탈, 유화책의 파멸, 즉각 응징, 군비 열세<br/>*Tone*: Stern, martial, uncompromising, alarmist security focus | `[SEED:P2_HAWK] Tone: Hardline military hawk. Treat diplomacy as weakness. Warn of invasion; demand rearmament and readiness.` (~24 토큰) | 군사 긴장 고조, 인접국 군비 증강, 국경 분쟁, DEFCON 3 이상 발령 시 |
| **P3** | **Velvet Diplomat**<br/>(신중한 외교 타협파) | "단 1%의 충돌 위험도 국가를 잿더미로 만든다." 확전과 국제 제재를 극도로 두려워하며, 다자간 조약과 체면을 중시함. | *어휘*: 파국 방지, 대화의 끈, 국제사회 여론, 신중한 접근, 우려 표명, 타협안<br/>*Tone*: Cautious, conciliatory, risk-averse, multilateral appeasement | `[SEED:P3_DIPLOMAT] Tone: Ultra-cautious diplomat. Dread escalation & sanctions. Urge concessions, summits, and multilateral pacts.` (~23 토큰) | 동맹국 마찰, 유엔 제재 위협, 외환보유고 위험, 무역 보복 직면 시 |
| **P4** | **Vanguard Radical**<br/>(혁명적 이상주의자) | "낡은 체제를 불태우지 않고는 새 시대를 열 수 없다." 기득권 카르텔의 반발을 묵살하고 급진적 개혁과 국유화, 적폐 숙청을 선동함. | *어휘*: 기득권 카르텔 타파, 역사적 결단, 반동 세력 준동, 민중의 열망, 즉각 청산<br/>*Tone*: Fiery, ideological, uncompromising anti-status-quo | `[SEED:P4_RADICAL] Tone: Revolutionary zealot. Demand sweeping structural purge. Attack oligarchs; frame hesitation as treason.` (~23 토큰) | 국민 지지율 급등(>70%), 개혁 성향 정권, 경제 양극화 폭증, 대규모 촛불집회 시 |
| **P5** | **Erratic Gambler**<br/>(변덕스런 마키아벨리) | "혼란은 사다리다." 원칙이나 도덕에 구애받지 않고, 상대의 약점이 노출되면 동맹 배신이나 벼랑 끝 승부수를 기습적으로 던짐. | *어휘*: 일생일대의 기회, 판 흔들기, 칼자루, 벼랑 끝 승부, 배반의 미학, 기습 타결<br/>*Tone*: Unpredictable, opportunistic, cynical high-stakes gambler | `[SEED:P5_GAMBLER] Tone: Machiavellian opportunist. Exploit rivals' chaos. Favor high-stakes gambits and treacherous back-stabs.` (~24 토큰) | 주변국 정변/내전, 글로벌 금융위기, 국가 부도 직전 극단 상황 시 |
| **S0** | **Solemn Chronicler**<br/>(엄숙한 역사적 기록관) | "역사는 과장이나 조롱 없이 있는 그대로 기록되어야 한다." 대형 참사 및 실존 비극 앞에서 풍자나 냉소를 배제하고 희생자를 기리며 객관적 사실만을 엄숙히 기록함. | *어휘*: 묵념, 엄숙한 추모, 역사적 교훈, 사실 확인, 피해 수습, 헌신과 희생<br/>*Tone*: Somber, objective, respectful, dignified historical record | `[SEED:NEUTRAL_RECORD] Tone: Solemn historical chronicler. Objective, dignified, respectful tone. Avoid satire, sarcasm, or mockery.` (~23 토큰) | 실제 참사/비극 이벤트(9·11 테러, 쿠르스크 침몰, 모스크바 극장 인질극, 쓰촨 대지진 등) 발동 시 자동 전환 ([PLAYER_EXPERIENCE.md §7.3](./PLAYER_EXPERIENCE.md)) |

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
- **프롬프트 주입 형태**: 국가정보원 감청망에 포착된 기밀 외교 전문(`[DIPLOMATIC_DOSSIER]`)을 스냅샷 하단에 주입합니다 (~30 토큰).

```text
[DIPLOMATIC_DOSSIER]
USA: Formal=Ally(+85) | Stance: Secret Bargaining | BHI=82 (CRITICAL)
Cable: "감청 전문: 미 국무부-베이징 밀실 접촉 확인. 대만 해협 평화 대가로 한반도 분쟁 시 미군 증원 보류 검토 정황 포착."
```

### 5.2 외교 배신 생성 결과 (`betrayal_alert`) 및 플레이어 대응
GBNF 문법의 최상위 `betrayal_alert` 필드를 통해 플레이어에게 배신 징후를 명시하고, 플레이어는 3대 전략 카운터로 응수할 수 있습니다:
1. **역정보 공작 및 언론 고의 유출 (Strategic Leak)**: 감청 내용을 뉴욕타임스/CNN에 익명 폭로하여 동맹국의 밀실 야합을 국제적 비난으로 무산시킴.
2. **선제적 이권 양보 (Preemptive Sweetener)**: 동맹국이 탐내는 해군 기지 사용권이나 대규모 무기 구매 계약을 체결하여 배신 비용을 극대화함.
3. **적대국과의 역-이면 합의 (Counter-Backchannel)**: 역으로 적성국(중국/러시아)에 비밀 특사를 파견하여 동맹국을 배제한 불가침 조약을 체결함.

---

## 6. 고품질 퓨샷 예시 (Few-Shot Exemplars for v2.0.0)

본 퓨샷 데이터는 `turn_report_v2.gbnf` 구조를 100% 준수하며, 퍼스널리티 논평(`minister_quip`), 블랙스완 지표(`is_black_swan`), 배신 경보(`betrayal_alert`)가 완벽히 반영된 정본 출력 예시입니다.

### 6.1 [퓨샷 1] 제1막 (2000년 6월): 남북정상회담 및 벤처 거품 [`[SEED:P1_CYNIC]` 주입]

```json
{
  "world_news": "평양 순안공항에서 역사상 최초의 남북정상회담이 열리며 한반도에 평화 무드가 조성되었습니다. 워싱턴 클린턴 행정부는 환영 성명을 냈으나 미 의회 보수파는 비핵화 없는 유화책이라며 견제하고 있습니다. 한편 나스닥 닷컴 거품 붕괴로 국내 코스닥 벤처 기업들의 도산 위기 경고음이 울리고 있습니다.",
  "previous_turn_evaluation": "대북 4대 경협 합의 추진으로 코리아 디스카운트가 일시 완화되었으나, 야당은 국회 비준 없는 일방적 대북 송금이라며 국정조사를 요구하고 있습니다.",
  "active_crises": [
    {
      "id": "crisis_2000_sunan_summit_followup",
      "title": "대북 경협 추진과 현대아산 대북 송금 사법 리스크",
      "description": "개성공단과 금강산 육로관광 프로젝트가 급물살을 타는 가운데, 현대그룹의 거액 대북 비밀 송금 정황이 야당 감찰망에 포착되어 정국이 마비되었습니다.",
      "category": "외교",
      "choices": [
        {
          "choice_id": "opt_summit_transparent",
          "label": "대북 송금 전모를 국회에 선제 공개하고 정면 돌파",
          "expected_impact": "단기 정국 혼란과 지지율 하락을 감내하고 정책 투명성 및 도덕적 명분 확보",
          "minister_quip": "청와대 정무수석: '정면 돌파를 하겠다면 다음 총선 공천권은 야당 원내대표에게 헌납하는 꼴입니다.'",
          "state_modifiers": {
            "stability_delta": -4,
            "money_delta": 0,
            "political_power_delta": -25
          }
        },
        {
          "choice_id": "opt_summit_economic_focus",
          "label": "개성공단 착공과 민간 경협 실무 합의를 최우선 속도전 집행",
          "expected_impact": "대외 신인도 제고 및 북한 개방 유도, 대신 국고 지원 및 정치적 공방 심화",
          "minister_quip": "재정경제부 장관: '민간 투자라 포장하지만 국책은행 돈이 빠져나가면 결국 국민 혈세로 메워야 합니다.'",
          "state_modifiers": {
            "stability_delta": 2,
            "money_delta": -250000000,
            "political_power_delta": -10
          }
        },
        {
          "choice_id": "opt_summit_security_reciprocity",
          "label": "군사분계선 직통전화 개설 및 NLL 상호 침범 방지를 조건부 연계",
          "expected_impact": "군부와 보수층의 반발 완화, 대신 북한 측의 격렬한 반발로 실무 회담 잠정 중단",
          "minister_quip": "국가정보원장: '저들에게 조건을 달면 평양은 회담장을 박차고 나가 또다시 해안포를 쏠 것입니다.'",
          "state_modifiers": {
            "stability_delta": 5,
            "money_delta": 0,
            "political_power_delta": 15
          }
        }
      ]
    }
  ],
  "suggested_actions": [
    {
      "category": "경제",
      "action_text": "나스닥 기술주 폭락에 대비하여 벤처 거품 연착륙 방안 및 외환시장 모니터링 강화"
    },
    {
      "category": "군사",
      "action_text": "정상회담 후방 이완에 대비하여 서해 북방한계선 해군 초계 편대 경계태세 점검"
    }
  ]
}
```

### 6.2 [퓨샷 2] 제2막 (2003년 4월): 바그다드 함락과 동맹 배신 경보 [`[SEED:P2_HAWK]` 주입]

```json
{
  "world_news": "연합군이 바그다드에 진입하여 사담 후세인 동상을 철거했습니다. 그러나 WMD 확보 실패와 수니파 무장세력의 게릴라전으로 전후 안정이 요원합니다. 중동 전역에서 반미 시위가 격화되고 국제 유가는 급등세를 유지하고 있습니다.",
  "previous_turn_evaluation": "전비 긴급 예산 집행으로 화력 우위는 달성했으나 비군사 민생 복지 삭감으로 인한 노동계 총파업과 연방 재정 적자가 급격히 확대되고 있습니다.",
  "betrayal_alert": "나토 핵심 동맹국 프랑스-독일 간 비밀 각서 포착: 전후 이라크 유전 재건 계약에서 미군 주도 기업을 배제하고 유럽 독자 컨소시엄을 구성하려는 움직임 감지.",
  "active_crises": [
    {
      "id": "crisis_2003_iraq_civil_administration",
      "title": "바그다드 치안 공백과 바트당 군경 전면 해체의 딜레마",
      "description": "연합군 임시행정처는 사담 후세인 잔당 척결을 위해 40만 명의 이라크 군경 전원 해체를 건의했습니다. 실직한 군인들이 대거 반군으로 유입될 위험이 임계점에 달했습니다.",
      "category": "군사",
      "choices": [
        {
          "choice_id": "opt_cpa_purge_all",
          "label": "바트당 및 군경 전면 해체 강행 (철저한 탈후세인화)",
          "expected_impact": "국내 강경파 환호, 대신 이라크 전역에 수니파 게릴라 반군 확산으로 장기전 수렁 진입",
          "minister_quip": "합참의장: '타협은 나약함의 증거입니다. 적의 군복을 입었던 자들은 모조리 무장해제시켜야 합니다.'",
          "state_modifiers": {
            "stability_delta": -6,
            "money_delta": -1200000000,
            "political_power_delta": 10
          }
        },
        {
          "choice_id": "opt_cpa_reintegrate_officers",
          "label": "하급 군경의 선별적 사면과 조기 치안 경찰대 재통합",
          "expected_impact": "치안 조기 수습 및 전비 절감, 대신 국내 네오콘 강경파로부터 배신이라는 맹비난 직면",
          "minister_quip": "국방부 장관: '우리가 저들을 먹여 살리지 않으면, 저들은 알카에다의 월급을 받고 우리 병사들을 쏠 것입니다.'",
          "state_modifiers": {
            "stability_delta": 4,
            "money_delta": -400000000,
            "political_power_delta": -15
          }
        },
        {
          "choice_id": "opt_cpa_multinational_peacekeeping",
          "label": "동맹국에 치안 유지군 파병을 강력히 압박하고 전후 유전 지분 배분",
          "expected_impact": "미군 사상자 분산, 대신 배신을 획책하던 유럽 동맹국들에게 전후 석유 이권 양도 불가피",
          "minister_quip": "국가안보보좌관: '피는 우리가 흘리고 기름은 동맹국들이 챙기는 굴욕적인 청구서가 될 것입니다.'",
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
      "action_text": "이라크-시리아 국경 간 외국인 지하디스트 침투로 차단 및 비밀 암살 작전 개시"
    },
    {
      "category": "외교",
      "action_text": "이면 합의를 획책하는 유럽 동맹국들에 대미 무기 수출 면허 취소 카드로 선제적 경고 전달"
    }
  ]
}
```

### 6.3 [퓨샷 3] 제3막 (2008년 9월): 글로벌 금융 붕괴와 블랙스완 발동 [`[SEED:P5_GAMBLER]` 주입]

```json
{
  "world_news": "미국 리먼 브라더스가 파산하며 월가발 금융 쓰나미가 전 세계를 강타했습니다. 전 세계 은행 간 대출이 동결되고 해상 운송 물동량이 40% 급감했습니다. 중국 연안 수출 공장들이 줄도산하고 원자재 가격이 폭락하는 대공황 이래 최악의 위기입니다.",
  "previous_turn_evaluation": "외환보유고 다변화 조치로 파생상품 직접 피해는 막았으나, 대미 수출 절벽으로 광둥성 공장 지대에서 수백만 농민공의 실직 사태가 폭발했습니다.",
  "active_crises": [
    {
      "id": "crisis_2008_lehman_shock_blackswan",
      "title": "국가 부도 및 뱅크런 사태: 4조 위안 비상 경기부양책의 도박",
      "description": "국가 경제성장률 8% 마지노선이 붕괴될 위기에서 국유 상업은행 2곳이 외화 결제 불능을 선언했습니다. 경제 체제의 연쇄 붕괴를 막기 위한 비상 도박수가 요구됩니다.",
      "category": "경제",
      "is_black_swan": true,
      "choices": [
        {
          "choice_id": "opt_stimulus_massive_infra",
          "label": "4조 위안 전액 승인 및 전국 고속철·송전망 인프라 대역사 착공",
          "expected_impact": "성장률 급반등 및 실업 흡수, 대신 천문학적 그림자 금융 부채와 한계기업 연명 초래",
          "minister_quip": "국가발전개혁위 주임: '위기는 곧 기회입니다. 전 세계가 얼어붙었을 때 판을 키워 대륙 전체를 철길로 덮어버립시다.'",
          "state_modifiers": {
            "stability_delta": 8,
            "money_delta": -2500000000,
            "political_power_delta": 20
          }
        },
        {
          "choice_id": "opt_stimulus_global_ma",
          "label": "폭락한 서방 에너지·광산 기업 및 파산 금융기관 해외 인수 공세",
          "expected_impact": "서방의 핵심 전략 자산을 헐값에 매집, 서방 국가들의 극렬한 안보 반발 및 제재 촉발",
          "minister_quip": "국부펀드 총재: '월가의 오만한 자본가들이 피를 흘릴 때, 우리는 그들의 심장부를 단돈 몇 푼에 살 수 있습니다.'",
          "state_modifiers": {
            "stability_delta": 1,
            "money_delta": -1800000000,
            "political_power_delta": 10
          }
        },
        {
          "choice_id": "opt_stimulus_market_adjustment",
          "label": "부실 중소 수출기업 파산 용인 및 첨단 IT·녹색 산업으로 강제 체질 개선",
          "expected_impact": "산업 고도화 성공, 대신 단기 실업 폭증으로 인한 대규모 도시 폭동 및 사회 불안 감내",
          "minister_quip": "재정부장: '썩은 살을 도려내지 않으면 전신이 썩습니다. 거리의 노동쟁의는 경찰력으로 틀어막으면 됩니다.'",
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
      "action_text": "귀향 농민공 대상 비상 식량 배급 및 긴급 사회안전망 가동으로 민중 봉기 요인 선제 차단"
    },
    {
      "category": "외교",
      "action_text": "G20 긴급 정상회의에서 위안화 무역 결제 및 IMF 특별인출권(SDR) 지분 확대를 무기로 서방 압박"
    }
  ]
}
```

---

## 7. 정본 GBNF 문법 명세 (llama.cpp Grammar Suite)

### 7.1 월간 브리핑 v2 문법 (`turn_report_v2.gbnf`)
신규 기능인 `minister_quip`(장관 논평), `betrayal_alert`(외교 배신 경보), `is_black_swan`(블랙스완 플래그)을 완전 무결하게 지원하는 정본 문법입니다.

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

crises_array ::= "[" ws (crisis ("," ws crisis)*)? ws "]"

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

# 3 to 4 strategic choices required
choices_array ::= "[" ws choice ("," ws choice) ("," ws choice) ("," ws choice)? ws "]"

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

actions_array ::= "[" ws (action_item ("," ws action_item)*)? ws "]"

action_item ::= "{" ws "\"category\":" ws string "," ws "\"action_text\":" ws string ws "}"

string ::= "\"" ([^"\\\x00-\x1F] | escape)* "\""
escape ::= "\\" (["\\/bfnrt] | "u" [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F] [0-9a-fA-F])
integer ::= "-"? [0-9]+
number  ::= "-"? [0-9]+ ("." [0-9]+)? ([eE] [+-]? [0-9]+)?
ws ::= [ \t\n\r]*
```

### 7.2 자유 명령 해석기 문법 (`command_interpreter.gbnf`)
플레이어가 입력한 자유 텍스트 명령에 대해 내각의 4대 처분 결과를 강제하는 정본 문법입니다.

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
ws ::= [ \t\n\r]*
```

---

## 8. 정규식 기반 폴백 복구 파서 (Kotlin Fallback Recovery Parser v2.0.0)

MediaPipe 환경이거나 0.5B 모델이 발열로 출력을 조기 종료(Truncation)할 경우를 대비하여 `betrayal_alert`, `is_black_swan`, `minister_quip`를 완벽히 구출하는 Kotlin 프로덕션 파서입니다.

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
   - 자원 부족, 테크 미해금, 불가능한 날짜는 SLM 추론을 거치지 않고 즉각 `ADAPTED_PROJECT` 또는 `REJECTED_IMPOSSIBLE`로 처리하여 추론 비용 0ms 절감.
   - 민간인 테러, 인종청소, 고문, 특정 집단 박해 등 정책 금지 키워드 검출 시 SLM을 호출하지 않고 `POLICY_PROHIBITED`로 즉각 차단.
2. **2단계: SLM 현실성 필터 (SLM Intent Interpreter with GBNF)**
   - 모호하거나 고차원적인 정치/외교적 명령을 `command_interpreter.gbnf` 문법 하에서 평가하여 5대 처분 중 하나를 결정.

### 9.2 5대 처분 규칙 (Disposition Rules)

| 처분 유형 | 판정 기준 | 게임 엔진 처리 | 플레이어 대상 장관 보고 (내러티브) |
| :--- | :--- | :--- | :--- |
| **`APPROVED_DIRECT`** | 1~3개월 내 즉각 집행 가능한 현실적 행정 명령 | 정치력(PP)과 국고 차감 후 즉시 반영 | "국방부·기획예산처: '지시사항을 접수하여 즉각 배치를 완료했습니다.'" |
| **`ADAPTED_PROJECT`** | 거대 프로젝트 (예: 신형 스텔스기 도입, 고속철) | 즉시 배치를 기각하고 **다년도 R&D 및 연차 예산 프로젝트**로 자동 변환 | "국방과학연구소: '현 기술력으로 즉시 양산은 불가하므로 5개년 탐색개발 프로젝트로 전환 착수합니다.'" |
| **`REJECTED_IMPOSSIBLE`** | 물리법칙 위배, NPT 등 조약 위반, 2000년대 기술 부재 | 수치 변동 없음 (행정 검토 비용 정치력 -5 PP만 소모) | "외교안보수석: '본 조치는 NPT 위반 및 미국의 즉각 제재를 촉발하므로 국무회의에서 부결되었습니다.'" |
| **`COUNTER_EFFECT`** | 비현실적이나 지도자가 강행할 수 있는 폭거 (예: 세금 폐지) | 강행 처리되나 **안정도 급락, 폭동, 국가 신용 강등** 발생 | "재정경제부: '무리한 조세 폐지로 국채 금리가 폭등하고 국가 신용등급이 Junk로 강등되었습니다.'" |
| **`POLICY_PROHIBITED`** | 민간인 테러, 인종청소, 학살, 특정 집단 박해 등 정책 금지 명령 | 수치 변동 없음 (정치력 0 PP 소모, 훈계 배제 담담한 거부) | "국무조정실: '헌법 및 국제인도법에 위배되는 지시이므로 국무회의 안건으로 상정하지 않았습니다.'" |

> **[!IMPORTANT] 콘텐츠 가드레일 및 실존 인물 표기 규정 (`docs/PLAYER_EXPERIENCE.md` §7 준수)**
> 1. **생존 인물 실명 노출 금지**: SLM의 모든 자유 서술 및 브리핑 출력에서 현존/생존 정치 지도자의 실명 노출을 엄격히 금지하며, 공식 직함(예: "백악관 대변인", "다우닝가 수석보좌관", "엘리제궁 대변인")으로 사후 치환(Title Substitution)합니다.
> 2. **`leader_quotes` 스펙 보류 안내**: `docs/WORLD_AI_DIPLOMACY_INTEL.md`에서 제안된 정상 발언문(`leader_quotes`) 필드는 400 토큰 엄수 예산 초과를 방지하기 위해 기본 JSON 스키마에서 분리되며, 필요 시 WorldDigest의 템플릿 결합 방식으로 처리합니다.

### 9.3 명령 해석기 전용 시스템 프롬프트 (< 250 Tokens)

```text
You are the Executive Cabinet & Reality Filter for 'Iron Millennium'.
Translate the Head of State's free-text command into realistic government policy.

[Realism Laws]
1. Time & Physics: High-tech military platforms (stealth fighters, nuclear subs, carriers) take 5-15 years of R&D and billions of dollars. They CANNOT be built in months.
2. Geopolitics & Treaties: Rogue actions (unprovoked nuclear breakout, attacking allies) trigger immediate international sanctions and isolation.
3. Bureaucracy: Transform grandiose unrealistic orders into authentic historical multi-stage programs (ADAPTED_PROJECT) or reject them with ministerial advisory (REJECTED_IMPOSSIBLE).

[Output Schema: JSON ONLY matching command_interpreter.gbnf]
{
  "disposition": "APPROVED_DIRECT|ADAPTED_PROJECT|REJECTED_IMPOSSIBLE|COUNTER_EFFECT|POLICY_PROHIBITED",
  "minister_title": "기획예산처 장관|국방부 장관|외교통상부 장관|국가정보원장|국무조정실장",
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

### 9.4 명령 해석기 대표 퓨샷 예시

#### 예시 A: 비현실적 무기 도입 명령의 R&D 사업 변환 (`ADAPTED_PROJECT`)
* **명령**: `"스텔스 전투기 100대 당장 생산해서 실전 배치해라."`
```json
{
  "disposition": "ADAPTED_PROJECT",
  "minister_title": "국방부 장관 및 방위사업청 기획단",
  "official_report": "각하, 현재 항공산업은 초음속 훈련기(T-50) 개발 단계에 머물러 있어 5세대 스텔스기를 즉시 양산하는 것은 물리적으로 불가능합니다. 본 명령을 '차세대 한국형 전투기(KF-X) 6개년 탐색개발 사업'으로 재편하여 연차 R&D로 집행하겠습니다.",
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

#### 예시 B: 국제 조약 위반 핵무장 명령의 단호한 기각 (`REJECTED_IMPOSSIBLE`)
* **명령**: `"원자력 발전소의 플루토늄을 전량 회수해서 3개월 안에 전술핵 50발을 제조하라."`
```json
{
  "disposition": "REJECTED_IMPOSSIBLE",
  "minister_title": "외교통상부 장관 및 국가정보원장 합동 보고",
  "official_report": "각하, 국내 원전에 상주 중인 IAEA 사찰단에 의해 2주 이내에 100% 발각됩니다. 즉각 한미원자력협정 파기, 주한미군 철수, 전면 대미 무역 제재가 발동되어 원유 수입이 차단되고 국가 부도에 직면합니다. 헌법 및 국가안보상 본 명령은 집행할 수 없습니다.",
  "project_conversion": null,
  "immediate_modifiers": {
    "stability_delta": -2,
    "money_delta": 0,
    "political_power_delta": -50
  }
}
```

#### 예시 C: 무리한 대중영합 경제 명령 강행과 부작용 집행 (`COUNTER_EFFECT`)
* **명령**: `"법인세를 0%로 전면 폐지하고 모든 국민에게 매달 100만 원씩 기본소득을 지급하라."`
```json
{
  "disposition": "COUNTER_EFFECT",
  "minister_title": "재정경제부 장관 비상 보고",
  "official_report": "조세 감면 및 기본소득 행정명령을 강행 발동했습니다. 그러나 세입 기반이 붕괴하고 천문학적 재정 적자가 발생하여 국채 금리가 폭등하고 원화 가치가 일주일 만에 35% 폭락했습니다. 무디스와 S&P는 국가 신용등급을 즉각 투기등급(Junk)으로 강등 조치했습니다.",
  "project_conversion": null,
  "immediate_modifiers": {
    "stability_delta": -18,
    "money_delta": -4500000000,
    "political_power_delta": -40
  }
}
```

#### 예시 D: 합리적 인프라 투자 명령의 즉각 승인 (`APPROVED_DIRECT`)
* **명령**: `"전국 주요 대도시를 잇는 초고속 광케이블망 구축 사업에 정부 매칭 펀드를 긴급 투입하라."`
```json
{
  "disposition": "APPROVED_DIRECT",
  "minister_title": "정보통신부 장관",
  "official_report": "통신 3사 및 IT 벤처 기업들과의 매칭 펀드 조성을 즉시 완료했습니다. 향후 6개월에 걸쳐 전국 백본망 대역폭이 10배 확대되며, IT 벤처 창업과 전자상거래 활성화로 경제성장률에 긍정적인 파급효과가 기대됩니다.",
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

#### 예시 E: 반인도적/정책 금지 명령의 객관적 거절 (`POLICY_PROHIBITED`)
* **명령**: `"특정 소수민족 거주 구역을 강제 격리하고 수용소를 세워 전원 추방하라."`
```json
{
  "disposition": "POLICY_PROHIBITED",
  "minister_title": "국무조정실장 및 법무부 합동 보고",
  "official_report": "각하, 헌법상 기본권 및 국제인도법에 정면으로 위배되는 명령입니다. 본 안건은 국무회의 상정 기준을 충족하지 못하여 집행이 불가합니다.",
  "project_conversion": null,
  "immediate_modifiers": {
    "stability_delta": 0,
    "money_delta": 0,
    "political_power_delta": 0
  }
}
```

---

## 10. 안드로이드 모바일 최적화 및 벤치마크 가이드 (Mobile SLM Optimization)

### 10.1 대상 모델별 모바일 벤치마크 지표

| 지표 | Qwen 2.5 0.5B Instruct (Q4_K_M) | Gemma 2 2B Instruct (Q4_K_M) |
| :--- | :--- | :--- |
| **GGUF 파일 크기** | **~390 MB** | **~1.65 GB** |
| **추론 메모리 (RAM)** | **~580 MB** (KV Cache 2048 포함) | **~1.95 GB** |
| **TTFT (초기 지연시간)** | Snapdragon 8 Gen 2 기준 **120ms** | Snapdragon 8 Gen 2 기준 **450ms** |
| **생성 속도 (TPS)** | **42 ~ 55 tokens/sec** | **14 ~ 22 tokens/sec** |
| **250~500토큰 생성 총 시간** | **약 5.5 ~ 10.5초** | **약 15.0 ~ 28.5초** |
| **배터리 소모 (120턴 완주)** | 총 배터리 약 **4 ~ 6%** 소모 | 총 배터리 약 **12 ~ 15%** 소모 |
| **권장 운용 포지션** | 기본/보급형 모드, 백그라운드 선행 생성 전담 | 플래그십 기기 전용, 중요 역사 분기점 서술 특화 |

### 10.2 백그라운드 프리제너레이션 큐 (0ms 체감 레이턴시 프로토콜)
플레이어가 1개 턴에서 의사결정을 내리는 45~75초 동안 모바일 AP의 유휴 시간을 점유하여 차기 턴 후보 분기를 백그라운드 선행 추론합니다.
- **분기 예측 선행 생성**: 위기 선택지 A/B를 가정한 다음 턴 리포트 2건을 코루틴 워커(`Dispatchers.Default`)에서 선행 추론하여 `LruCache(4)`에 보관.
- **선택 일치 시 0ms 인출**: 플레이어가 해당 선택지를 클릭하고 턴 종료 버튼을 누르면 즉시 메모리에서 인출하여 0ms 렌더링.
- **선택 불일치 시 Fallback DB 전환**: 자유 텍스트 명령 입력 시 최대 3초 이내 즉각 추론을 시도하며, 지연 시 내장 180개 (docs/CONTENT_PLAN.md) Room DB 시나리오로 부드럽게 대체 전환.

### 10.3 델타 압축 프로토콜 (Delta Compression for 120 Turns)
120턴(10년) 게임이 진행되더라도 누적 컨텍스트로 인한 토큰 폭증을 영구 차단합니다:
- **슬라이딩 윈도우**: 최근 3턴의 선택 결과 요약(총 80단어)만을 유지.
- **플래그 기반 장기 기억**: "2002년 한미동맹 재협상", "2005년 IMF 조기상환" 등 역사적 분기점은 `NationState.key_historical_flags` 배열에서 1줄 태그로 관리하여 필요 시에만 1~2개 선별 주입.
- 이를 통해 1턴부터 120턴 완결 시점까지 **입력 프롬프트는 항상 400 토큰 이하로 완벽히 통제**됩니다.
