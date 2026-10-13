# Iron Millennium — 세계 AI·외교·첩보 시스템 명세서 (World AI, Diplomacy & Intelligence Specification)

> **문서 버전**: v1.0.0 (Initial Systems Spec)  
> **기준 일자**: 2026-10-08  
> **적용 모듈**: `:core:engine` (`world`, `diplomacy`, `intel` 패키지), `:core:ai` (내러티브 핸드오프)  
> **연계 규격**: [GDD.md](GDD.md) §3.5–3.6·§5.3·§6, [SIMULATION_FORMULAS.md](SIMULATION_FORMULAS.md) §1.3·§6.1, [MILITARY_AND_WARFARE.md](MILITARY_AND_WARFARE.md) §4.1·§4.5·§7, [AI_PROMPT_ENGINEERING.md](AI_PROMPT_ENGINEERING.md) §2·§4.2·§5·§9, [DATA_SCHEMA.md](DATA_SCHEMA.md) §2·§4, [HISTORICAL_SCENARIOS_2003_2009.md](HISTORICAL_SCENARIOS_2003_2009.md)  
> **설계 철학**: "세계는 플레이어를 기다려 주지 않는다. 그러나 세계는 플레이어가 바꾼 만큼만 역사에서 벗어난다."

---

## 목차 (Table of Contents)

1. [설계 원칙 및 범위](#1-설계-원칙-및-범위)
2. [세계 AI: 결정론적 효용 기반 국가 에이전트](#2-세계-ai-결정론적-효용-기반-국가-에이전트)
3. [역사적 중력과 분기 (Historical Gravity vs Divergence)](#3-역사적-중력과-분기-historical-gravity-vs-divergence)
4. [엔진–SLM 역할 분담 및 핸드오프 계약](#4-엔진slm-역할-분담-및-핸드오프-계약)
5. [외교 시스템](#5-외교-시스템)
6. [첩보 시스템](#6-첩보-시스템)
7. [전장의 안개 (Fog of War) 정보 표시 규약](#7-전장의-안개-fog-of-war-정보-표시-규약)
8. [Worked Example: KOR 2002년 10~12월 3턴 워크스루](#8-worked-example-kor-2002년-1012월-3턴-워크스루)
9. [안티 스노우볼 밸런스 훅](#9-안티-스노우볼-밸런스-훅)
10. [Kotlin 참조 시그니처](#10-kotlin-참조-시그니처)
11. [성능 예산, 검증 기준 및 기존 문서 정합성 노트](#11-성능-예산-검증-기준-및-기존-문서-정합성-노트)

---

## 1. 설계 원칙 및 범위

### 1.1 4대 원칙

| # | 원칙 | 내용 |
| :--- | :--- | :--- |
| 1 | **결정론 우선** | 비플레이어 9개국(NPC)의 모든 행동은 `:core:engine`의 Kotlin 순수 함수가 결정한다. 동일 `gameSeed` + 동일 플레이어 명령 → 동일 세계 궤적 ([SIMULATION_FORMULAS.md §1.1](SIMULATION_FORMULAS.md) 멱등성 원칙 준수). |
| 2 | **LLM 불필요** | 세계 AI는 SLM 없이 완전 동작한다. SLM은 엔진이 이미 결정한 행동을 서술(전문·지도자 발언)할 뿐이며, SLM이 꺼져 있어도 게임 결과는 1비트도 달라지지 않는다. |
| 3 | **저비용** | 9개국 × 후보 행동 ~60개 × 특징 ~12개 = 턴당 약 6,500회 스칼라 평가. 중급 ARM 기기 기준 **< 3 ms/턴** 목표 (§11.1). |
| 4 | **대칭성** | NPC는 플레이어와 동일한 규칙·비용·전장의 안개를 적용받는다. NPC 전용 치트(정보 투시, 무료 PP)는 없다. NPC가 "역사를 아는" 유일한 통로는 §3의 역사적 중력 항뿐이다. |

### 1.2 행위자 분류

| 분류 | 국가 | 상태 모델 | 의사결정 |
| :--- | :--- | :--- | :--- |
| **주요국 (Major)** | KOR, USA, CHN, RUS, JPN, DEU, GBR, FRA, IND, BRA 중 플레이어 외 9개국 | 플레이어와 동일한 완전 `NationState` (경제·군사·정치 Phase 1~5 동일 함수 실행) | §2 효용 에이전트 (`MajorNationAgent`) |
| **스크립트 소국 (Scripted Minor)** | PRK, TWN, PAK, IRQ, IRN, GEO | 축소 상태 (`MinorActorState`: 관계도, 군사력 스칼라, 안정도, 핵 플래그, 이벤트 플래그) | 규칙 기반 상태머신 (`MinorActorScript`, §2.7) |
| **제도 블록 (Institution)** | UNSC, UNGA, IAEA, NATO, EU, G20 | 행위자 아님. 투표·인증 절차만 제공 | §5.6 투표 함수 |

> [!NOTE]
> 세계 AI는 **플레이어 명령(`PlayerOrders`) 입력을 NPC용 `NpcOrders`로 대체하는 계층**이다. 경제·군사·정치 수식은 [SIMULATION_FORMULAS.md](SIMULATION_FORMULAS.md)와 [MILITARY_AND_WARFARE.md](MILITARY_AND_WARFARE.md)를 그대로 재사용한다.

### 1.3 월간 틱 내 배치

[SIMULATION_FORMULAS.md §1.3](SIMULATION_FORMULAS.md)의 7단계 파이프라인 중 **Phase 6 (외교 관계도·조약·APS)** 을 다음 하위 단계로 세분화한다. NPC의 예산·태세 결정은 **다음 턴 Phase 1~4에 적용** (1턴 지연)되어 기존 파이프라인 순서를 바꾸지 않는다.

```mermaid
flowchart TD
    P5["Phase 5: 국내 정치/안정도"] --> A["6a 인지: 9개국 Perception 스냅샷 생성 (안개 적용)"]
    A --> B["6b 결정: 효용 점수화 및 행동 선택 (동시 결정)"]
    B --> C["6c 해결: 제안 수락 판정, 첩보 작전 판정, 투표"]
    C --> D["6d 관계도 표류: Delta R 갱신 및 조약 R_eq 반영"]
    D --> E["6e 조약 정산, 동맹 참전 의무, APS 갱신"]
    E --> F["6f 반패권 포위망 및 BHI 재계산"]
    F --> G["6g WorldDigest 생성 (SLM 핸드오프)"]
    G --> P7["Phase 7: 승패 검증 및 직렬화"]
```

- **동시 결정 (Simultaneous Move)**: 9개국은 6a 시점의 동일 스냅샷을 보고 결정한다. 처리 순서에 의한 선공 이점은 없다.
- **충돌 해결 순서**: 동일 자원·동일 대상에 대한 상충 행동은 `(효용 내림차순, NationId.ordinal 오름차순)`으로 결정적 해소.
- **플레이어 명령 타이밍**: 턴 t 종료 시 입력된 플레이어 외교·첩보 명령은 턴 t+1의 6c에서 NPC 제안과 같은 함수로 판정된다.

---

## 2. 세계 AI: 결정론적 효용 기반 국가 에이전트

### 2.1 개성 벡터 (Personality Vector)

각 NPC 지도자는 0.0~1.0 범위의 7차원 벡터를 가진다.

| 기호 | 필드 | 의미 | 주요 영향 |
| :---: | :--- | :--- | :--- |
| $A$ | `aggression` | 무력·강압 수단 선호 | 안보 가중치, 전쟁 임계값 |
| $R$ | `riskTolerance` | 불확실성 감수 | 위험 페널티 가중치 |
| $M$ | `multilateralism` | 다자주의·제도 선호 | 관계 가중치, 다자 행동 보너스 |
| $E$ | `econPriority` | 경제 우선 | 경제 가중치, 제재 회피 |
| $F$ | `treatyFidelity` | 조약 신의 | 조약 파기 페널티, 참전 의무 이행 |
| $O$ | `opportunism` | 약점 착취 | 약화된 국가 대상 행동 보너스, BHI 전환 |
| $P$ | `prestige` | 위신·강대국 지위 추구 | 위신 가중치, 정상회담·UN 발의 |

> 기호 $R$(위험 감수)은 관계도 $R_{i,j}$와 구분하기 위해 항상 아래첨자 없이 개성 문맥에서만 사용한다.

### 2.2 2000~2009 지도자별 개성 및 전략 목표 매트릭스

턴 번호 규약: $Turn = (Year - 2000) \times 12 + Month$. 지도자 교체 턴은 역사적 기본값이며, §3.5의 분기 규칙에 따라 바뀔 수 있다. 이 표는 T120에서 끝나고, T121부터는 §3.5 끝의 가상 지도자 승계 규칙을 따른다.

| 국가 | 지도자 (턴 범위) | $A$ | $R$ | $M$ | $E$ | $F$ | $O$ | $P$ | 상위 전략 목표 (`StrategicGoal`, 가중치 순) |
| :---: | :--- | :-: | :-: | :-: | :-: | :-: | :-: | :-: | :--- |
| **USA** | 클린턴 (1–12) | .45 | .45 | .70 | .65 | .75 | .30 | .80 | `GLOBAL_PRIMACY`, `NONPROLIFERATION`, `FREE_TRADE` |
| | 부시 (13–108) | .75 | .65 | .30 | .45 | .55 | .40 | .90 | `COUNTER_TERROR`(T21 이후 ×2), `NONPROLIFERATION`, `GLOBAL_PRIMACY`, `REGIME_CHANGE_IRQ` |
| | 오바마 (109–120) | .40 | .35 | .80 | .80 | .75 | .25 | .75 | `ECON_RECOVERY`, `MULTILATERAL_RESET`, `NONPROLIFERATION` |
| **CHN** | 장쩌민 (1–34) | .35 | .25 | .40 | .90 | .60 | .45 | .60 | `ECON_RISE`, `WTO_ACCESSION`, `TAIWAN_DETERRENCE` |
| | 후진타오 (35–120) | .30 | .20 | .55 | .90 | .65 | .40 | .65 | `PEACEFUL_RISE`, `RESOURCE_SECURITY`, `TAIWAN_DETERRENCE`, `PENINSULA_STABILITY` |
| **RUS** | 푸틴 (1–100) | .70 | .60 | .30 | .55 | .40 | .75 | .85 | `NEAR_ABROAD`, `ENERGY_LEVERAGE`, `ANTI_NATO_EXPANSION` |
| | 메드베데프·푸틴 양두 (101–120) | .60 | .55 | .40 | .65 | .45 | .65 | .85 | `NEAR_ABROAD`, `ENERGY_LEVERAGE`, `MODERNIZATION` |
| **JPN** | 오부치·모리 (1–15) | .15 | .15 | .70 | .85 | .85 | .15 | .40 | `ECON_RECOVERY`, `US_ALLIANCE` |
| | 고이즈미 (16–80) | .30 | .45 | .45 | .70 | .85 | .25 | .55 | `US_ALLIANCE`, `ABDUCTEE_ISSUE`, `STRUCTURAL_REFORM` |
| | 아베·후쿠다·아소 (81–116) | .40 | .40 | .50 | .65 | .85 | .20 | .65 | `US_ALLIANCE`, `NORMAL_NATION`, `ABDUCTEE_ISSUE` |
| | 하토야마 (117–120) | .10 | .35 | .80 | .75 | .70 | .20 | .45 | `ASIA_COMMUNITY`, `ECON_RECOVERY` |
| **DEU** | 슈뢰더 (1–70) | .15 | .30 | .75 | .80 | .70 | .35 | .50 | `EU_INTEGRATION`, `RUS_ENERGY_PARTNERSHIP`, `AVOID_WAR` |
| | 메르켈 (71–120) | .15 | .20 | .85 | .85 | .85 | .20 | .55 | `EU_INTEGRATION`, `TRANSATLANTIC_REPAIR`, `FISCAL_DISCIPLINE` |
| **GBR** | 블레어 (1–89) | .55 | .55 | .60 | .60 | .85 | .25 | .70 | `SPECIAL_RELATIONSHIP`, `LIBERAL_INTERVENTION`, `COUNTER_TERROR` |
| | 브라운 (90–120) | .35 | .30 | .70 | .85 | .80 | .20 | .55 | `FINANCIAL_STABILITY`, `SPECIAL_RELATIONSHIP` |
| **FRA** | 시라크 (1–88) | .35 | .40 | .80 | .60 | .70 | .40 | .85 | `MULTIPOLARITY`, `UN_PRIMACY`, `AFRICA_INFLUENCE` |
| | 사르코지 (89–120) | .45 | .55 | .70 | .65 | .70 | .45 | .85 | `ATLANTICIST_RETURN`, `MEDIATION_PRESTIGE`, `EU_INTEGRATION` |
| **IND** | 바지파이 (1–52) | .45 | .50 | .45 | .70 | .70 | .40 | .65 | `KASHMIR_SECURITY`, `NUCLEAR_LEGITIMACY`, `US_RAPPROCHEMENT` |
| | 만모한 싱 (53–120) | .25 | .25 | .60 | .90 | .75 | .30 | .60 | `GROWTH`, `CIVIL_NUCLEAR_DEAL`, `STRATEGIC_AUTONOMY` |
| **BRA** | 카르도주 (1–36) | .10 | .20 | .70 | .90 | .80 | .20 | .40 | `CURRENCY_STABILITY`, `MERCOSUR` |
| | 룰라 (37–120) | .10 | .35 | .85 | .85 | .70 | .30 | .70 | `SOUTH_SOUTH`, `UNSC_SEAT`, `BRIC_BLOC` |
| **KOR** *(NPC일 때)* | 김대중 (1–37) | .10 | .35 | .60 | .80 | .80 | .20 | .40 | `SUNSHINE_ENGAGEMENT`, `IMF_RECOVERY`, `US_ALLIANCE` |
| | 노무현 (38–97) | .15 | .40 | .55 | .75 | .70 | .30 | .50 | `BALANCER_ROLE`, `OPCON_TRANSFER`, `PENINSULA_STABILITY` |
| | 이명박 (98–120) | .25 | .30 | .55 | .90 | .85 | .20 | .55 | `US_ALLIANCE`, `GLOBAL_KOREA`, `GROWTH` |

> [!NOTE]
> 수치는 게임 디자인용 근사치이며 실존 인물에 대한 평가가 아니다. 튜닝 시 §11.2의 헤드리스 몬테카를로 기준(역사 재현율)을 우선한다. 플레이어 국가의 행은 무시된다 (플레이어 국가 지도자 교체는 국내 정치 모듈 소관).

### 2.3 가중치 매핑 (Personality → Utility Weights)

$$w_{sec} = 0.6 + 0.4A \qquad w_{econ} = 0.4 + 0.8E \qquad w_{pres} = 0.2 + 0.8P \qquad w_{rel} = 0.3 + 0.7M$$
$$w_{risk} = 1.2\,(1 - R) \qquad w_{fid} = 2.0F \qquad w_{opp} = O \qquad w_{dom} = \begin{cases} 0.8 & \text{민주주의} \\ 0.4 & \text{권위주의·공산주의} \end{cases}$$

### 2.4 효용 함수 (Action Utility)

국가 $n$이 턴 $t$에 후보 행동 $a$를 평가하는 효용:

$$U_n(a) = w_{sec} f_{sec} + w_{econ} f_{econ} + w_{pres} f_{pres} + w_{rel} f_{rel} + w_{dom} f_{dom} + \sum_g \omega_g f_{goal,g} - w_{risk} f_{risk} - w_{fid} f_{breach} + w_{opp} f_{opp} + f_{react} - c(a) + G_{r,t}\, s_k H_k(a) + \varepsilon$$

| 특징 | 범위 | 산출 방식 (요약) |
| :--- | :---: | :--- |
| $f_{sec}$ | [-1, 1] | 위협 점수 $Threat_{n,j}$(§2.8) 감소량 추정 (동맹 획득, 적 약화, 억지력) |
| $f_{econ}$ | [-1, 1] | 행동의 예상 월간 GDP 성장률 효과 / 0.002 (클램핑) — 무역량·제재 커버리지 기반 |
| $f_{pres}$ | [-1, 1] | 정상회담 주최, UN 발의 통과, 중재 성공 등 위신 이벤트 |
| $f_{rel}$ | [-1, 1] | $\sum_j imp_{n,j}\, \Delta R_{n,j} / 50$ — 중요국 가중 관계 변화 ($imp$: 무역·안보 중요도, 합 1) |
| $f_{dom}$ | [-1, 1] | 지지율·안정도 영향 (반전 여론, 농민 반발, 민족주의 결집) |
| $f_{goal,g}$ | [-1, 1] | 행동이 목표 $g$를 진전시키는 정도 (목표별 룩업 테이블). $\omega_g$: 목표 가중치 (1순위 1.0, 2순위 0.7, 3순위 0.5, 4순위 0.3) |
| $f_{risk}$ | [0, 2] | 확전·보복·폭로 가능성 (첩보 탐지 확률, 상대 $A$ 기반 보복 기대치) |
| $f_{breach}$ | [0, 1] | 기존 조약 위반 정도 (§5.5) |
| $f_{opp}$ | [0, 1] | 대상국 약점 ($Stability < 40$, 부도 카운트다운, 전쟁 중) 착취 정도 |
| $f_{react}$ | [-1, 1] | 최근 관측된 타국 행동에 대한 상호주의 반응 (§2.6) |
| $c(a)$ | ≥ 0 | (PP 비용 / 가용 PP) × 0.5 + (자금 비용 / 국고) × 0.5 |
| $G_{r,t} s_k H_k(a)$ | — | 역사적 중력 항 (§3) |
| $\varepsilon$ | ±0.05 | 시드 고정 미세 잡음 `rng.fork(turn, nation, actionId)` — 동률 해소 및 기계적 예측 방지 |

### 2.5 월간 의사결정 사이클

NPC는 매 턴 다음 5개 결정 슬롯을 순서대로 채운다. 슬롯마다 후보를 점수화하고, 임계값 $U > \theta_{slot}$을 넘는 최고 효용 행동을 예산 내에서 선택한다. 같은 대상에 대한 같은 계열 행동(예: `SUSPEND_AID`와 `SANCTIONS`는 "강압" 계열)은 한 턴에 하나만 선택된다.

| 슬롯 | 내용 | 후보 수 | 선택 규칙 | $\theta_{slot}$ | 적용 시점 |
| :--- | :--- | :---: | :--- | :-: | :--- |
| ① **반응 (Reaction)** | 전 턴에 관측된 타국 행동 대응 (보복·보상·무시) | 0~5 | 반응 대상 이벤트별 최대 1개 | 0.2 | 즉시 (6c) |
| ② **예산 (Budget)** | 국방비 GDP 비율, R&D, 복지, 첩보 예산 목표치 | 5 | 연속값 블렌딩 (아래) | — | 다음 턴 Phase 1 (평활 적용) |
| ③ **태세 (Posture)** | 전구별 준비태세(`PEACE/ALERT/MOBILIZED/WAR`), 국경 배치 사단, NPC DEFCON | 전구 수 × 4 | 전구별 1개 | 0.0 | 다음 턴 Phase 4 |
| ④ **외교 (Diplomacy)** | §5.2 카탈로그 행동 | ~40 | 국가 등급별 슬롯 수 (아래) | 0.3 | 6c |
| ⑤ **첩보 (Covert)** | §6.3 작전 개시/유지/중단 | ~10 | 첩보 티어별 동시 작전 상한 | 0.4 | 6c |

**외교 슬롯 수**: 초강대국(USA) 3, 상임이사국·G7(CHN, RUS, JPN, DEU, GBR, FRA) 2, 기타(IND, BRA, KOR) 1. 단, `PP < 30`이면 1로 제한. NPC의 PP는 플레이어와 동일하게 매달 $+20 \sim +40$ 축적된다 ([GDD.md §3.1](GDD.md)).

**예산 블렌딩 (역사적 중력 적용)**: 국방비 GDP 비율 목표 $d^*$는 역사값과 모델값의 가중 평균이다.

$$d^*_{n,t} = G_{r,t}\, d^{hist}_{n,t} + (1 - G_{r,t})\, d^{model}_{n,t}, \qquad d^{model}_{n,t} = d_{0,n} + 0.020\,\frac{\max_j Threat_{n,j}}{100} + 0.010A - 0.008\,\text{FiscalStress}_n$$

- $d_{0,n}$: 국가별 2000년 국방비 GDP 비율 (데이터 테이블), $\text{FiscalStress}_n = \text{clamp}((Debt/GDP - 0.6)/1.0,\ 0,\ 1)$.
- 실제 지출은 군비 정책 시차 $\tau_{lag} = 4.0$의 1차 지수 평활로 수렴 ([SIMULATION_FORMULAS.md §5.3](SIMULATION_FORMULAS.md)).
- 태세 결정도 같은 방식: 전구 준비태세 효용 = $w_{sec} \times Threat$ 기반 모델값과 역사 태세(예: T36~48 동북아 `ALERT`)를 $G$로 블렌딩.

### 2.6 플레이어(및 타국) 행동에 대한 반응 규칙

각 NPC는 `NpcMemory`에 **관측 가능한 행동만** 기록한다 (비밀 행동은 첩보로 탐지된 경우에만, §6.5).

- **원한 (Grievance)** $Gr_{n,j} \in [0, 100]$: 적대 행동 관측 시 행동별 가산 (제재 +15, 비난 +5, 첩보 폭로 +20, 조약 파기 +40), 매달 5% 감쇠.
- **호의 (Goodwill)** $Gw_{n,j} \in [0, 100]$: 우호 행동 관측 시 가산 (원조 +10, 파병 +25, UN 지지 +5), 매달 5% 감쇠.
- **상호주의 반응 (Tit-for-Tat with Forgiveness)**:

$$f_{react}(a) = \begin{cases} +0.6 \times 0.7^{\Delta t} & a \text{가 } j\text{의 관측 행동에 대한 대칭 대응(보복 또는 보답)일 때} \\ -0.3 & a \text{가 } Gr_{n,j} > 50 \text{인 } j \text{에 대한 우호 행동일 때} \\ 0 & \text{그 외} \end{cases}$$

$\Delta t$는 관측 후 경과 턴 수 (3턴 초과 시 반응 슬롯에서 제외). 대표 대칭 쌍: `SANCTIONS ↔ SANCTIONS / EMBARGO_RESOURCE`, `DENOUNCE ↔ DENOUNCE`, `ECONOMIC_AID ↔ UN_VOTE 지지`, `COVERT_EXPOSED ↔ EXPEL_DIPLOMATS`, `ARMS_SALE(적국에) ↔ DENOUNCE`.

### 2.7 스크립트 소국 (Minor Actor) 행동 규칙

소국은 효용 함수 대신 소형 상태머신을 쓴다. 예: PRK.

| 상태 | 진입 조건 | 월간 행동 (시드 확률) |
| :--- | :--- | :--- |
| `ENGAGEMENT` | 대 KOR 관계 > −30, 원조 수령 중 | 경협 수용 60%, 소규모 도발 5% |
| `BRINKMANSHIP` | 원조 중단 또는 제재 관측 | 핵시설 재가동 선언 35%, 미사일 시험 20%, 협상 제의 25%, 사찰단 추방 15% |
| `PROVOCATION` | 브링크맨십 3턴 지속 + 대 USA 관계 < −65 | 국지 도발(서해 교전 등) 15%, 핵실험 준비 10% (T82 역사 앵커 근처 ×3) |
| `ISOLATION` | 안정도 < 30 | 방첩 소탕 50%, 대외 행동 −50% |

- 소국 확률은 $G_r$로 보정된다: 역사 이벤트에 해당하는 행동의 확률 $p' = p\,(1 + G_r)$, 상한 0.9.
- 소국 행동 결과는 주요국 Perception에 일반 이벤트로 입력된다. 소국 간 전쟁은 [HISTORICAL_SCENARIOS_2003_2009.md](HISTORICAL_SCENARIOS_2003_2009.md)의 이벤트 또는 주요국 개입을 통해서만 발생한다.

### 2.8 위협·공격성 지표

$$Threat_{n,j} = \text{clamp}\Big(40\,\frac{MS_j}{MS_n + MS_j} + 0.4\,\max(0, -R_{n,j}) + 0.25\,Infamy_j + 15\,\mathbb{1}[\text{전구 공유}] - 20\,\mathbb{1}[\text{방위조약}],\ 0,\ 100\Big)$$

$$Aggression_{n \to j} = \text{clamp}\Big(60\,A_n\,\frac{MS_n}{MS_n + MS_j} + 0.3\,\max(0, -R_{n,j}) + 0.3\,Gr_{n,j} + 20\,\mathbb{1}[\text{목표 충돌}] + Hazard_j,\ 0,\ 100\Big)$$

- $MS_i = \sum_u count_u \times baseStrength_u \times (1 + 0.15\,techTier_i)$ — [MILITARY_AND_WARFARE.md §6](MILITARY_AND_WARFARE.md)의 `UnitArchetype.baseStrength` 재사용.
- $Aggression$은 [GDD.md §5.1](GDD.md)의 "침공 위협 지수(Aggression Score)"의 정식 정의다. $Hazard_j$ (평화 배당금의 역풍): $j$의 국방비가 6개월 내 20% 이상 감소한 상태에서 매달 +5, 상한 30, 재증액 시 월 −5 회복.
- $Infamy_j \in [0, 100]$: 침략 전쟁, 조약 파기, 첩보 폭로로 누적되는 국제적 악명. 매달 −1 감쇠 (§9).
- "목표 충돌": $n$의 전략 목표가 $j$를 대상으로 명시 (예: RUS `NEAR_ABROAD` ↔ GEO, CHN `TAIWAN_DETERRENCE` ↔ TWN 지원국).

### 2.9 전쟁 결정 게이트 (NPC War Gate)

NPC의 선전포고는 일반 외교 슬롯이 아닌 별도 게이트를 통과해야 한다. 게이트 진입 조건(하나 이상):

1. $R_{n,j} \le -70$ 상태가 지속되어 **전쟁 위기(`WAR_CRISIS`)** 상태 (아래)
2. 활성 역사 앵커가 해당 전쟁을 지정 (예: `ANC_2003_03_IRAQ_INVASION`)
3. 동맹 참전 의무 발동 (§5.7)
4. $Aggression_{n \to j} \ge 80$ 이고 $j$가 소국

$$U_{war} = w_{sec}\,\widehat{Gain} - w_{risk}\,\widehat{Escalation} - \widehat{Cost} - NukePenalty + G_{r,t}\, s_k H_k + 0.25\,\mathbb{1}[\text{제4막}]$$
$$\text{선전포고} \iff U_{war} \ge \theta_{war} = 1.5 + 1.0\,(1 - A) - 0.5\,\mathbb{1}[\text{제4막}]$$

- $\widehat{Gain}$: `MilitarySimulationEngine.resolveFullCombatCycle`을 **NPC가 아는 정보(§7 안개 적용)로 1회 예측 실행**한 결과의 `Ratio`를 정규화 ($\text{clamp}((Ratio-1)/2, -1, 1)$). 턴당 국가별 최대 2개 대상만 예측한다. NPC도 플레이어 전력을 범위로만 알기 때문에 **범위의 중앙값**을 사용한다 — 플레이어의 기만 공작이 NPC 오판을 유발할 수 있다 (§6.3 `DECEPTION`).
- $\widehat{Escalation}$: 대상의 방위조약 상대국 수 × 0.4 + P5 개입 가능성 × 0.6 (상한 2.0).
- $\widehat{Cost}$: 예상 월간 유지비 증가 / 월 세수 + 타 전구에 투입 중인 $\rho$ 합 × 0.8 (과잉 팽창).
- $NukePenalty$: 대상이 핵보유국(USA, RUS, CHN, GBR, FRA, IND, PAK)이면 2.5, PRK는 T82 핵실험 플래그 이전 0.8·이후 1.5. 수도 위협 목표면 +2.0 ([GDD.md §6.1](GDD.md) 핵 억제선).
- 제4막 보정은 [GDD.md §4](GDD.md) "AI 적성국 도발 빈도 3배"의 구현이다. 목표: 제4막 적대 행동 빈도가 제1막 대비 약 3배 (§11.2에서 검증).
- 선전포고 후 투입 비율: $\rho = \text{clamp}(0.2 + 0.5\,A + 0.2\,\mathbb{1}[\text{목표 충돌}] - 0.3\,\Sigma\rho_{\text{타 전구}},\ 0.1,\ 1.0)$ ([MILITARY_AND_WARFARE.md §4.3](MILITARY_AND_WARFARE.md)).

**전쟁 위기 상태 (`WAR_CRISIS`) — [GDD.md §3.6](GDD.md) "−70 이하 시 불가피한 전쟁 상태"의 운용 해석**:
- $R \le -70$ 진입 시 쌍방은 `WAR_CRISIS`. 위기 중 긴장 완화 행동(정상회담, 특사, 다자회담)의 효용 +0.8, 수락 임계값 −10.
- 3턴 연속 $R \le -70$이면 $U_{war}$가 더 높은 쪽이 강제 선전포고. 양측 모두 $U_{war} < 0$이면 `ARMED_STANDOFF`로 전환 (국경 배치 사단 +30%, 무역 −50%, APS 미적용 냉전 대치).
- 플레이어가 위기 당사자인 경우 매 턴 위기 모달로 "완화 / 대치 / 선전포고" 선택지를 제시하며, 3턴 경과 시 NPC 측 $U_{war}$ 판정만 수행한다.
- **구현 (BALANCE_PLAN B4, `TurnEngine.resolveWarCrisis`)**: 위기 모달은 아직 없고 NPC 판정만 있다.
  - 라이벌: 플레이어의 역사적 라이벌(`HistoricalBaselines.MAJOR_RIVALRIES`: USA–RUS, USA–CHN, CHN–JPN, CHN–KOR, CHN–IND, RUS–JPN, RUS–GBR, RUS–DEU, RUS–FRA) 중 방위조약이 없고 관계가 가장 낮은 나라(동률이면 군사력, 이름순). 라이벌이 없으면(BRA) null이고 강압의 관계 충격과 전쟁 위기가 없다. 통합 후 조정 전에는 모든 주요국이 후보라 KOR가 BRA를 공격하는 식의 전쟁이 나왔다. 이 관계가 DEFCON 위협 단계의 "관계 ≤ −70" 입력이다.
  - 강압 → 전쟁 사다리: 국내 모델의 강압 이벤트(§10, `SIMULATION_FORMULAS.md`) 1건마다 라이벌–플레이어 관계가 −65다(T2 조정, 원래 −10). 판당 강압이 0~3건이라 강압 두 건이 위기를 열어야 한다(+10 → −55 → 약 −100). −70 이하가 3턴 이어지면(`WorldState.playerWarCrisisTurns`, 저장됨) 라이벌의 $U_{war}$를 계산한다. 예측 이득은 $\text{clamp}((1/D - 1)/2, -1, 1)$($D$는 플레이어 억지 비율), 확전 위험은 플레이어 방위조약 수 × 0.4 + 0.2 × 0.6, 비용 0.1이다. $U_{war} \ge -0.3$(`PLAYER_WAR_UTILITY_THRESHOLD`, T2 −0.1 → 통합 후 조정 −0.3)이면 선전포고, 아니면 대치가 이어지고 다음 턴 다시 판정한다. −0.3은 위험 회피형 CHN(후진타오, $w_{risk}$ 0.96)이 Act 4의 KOR(미국 조약 1개, $U_{war}$ 약 −0.27)를 공격할 수 있는 값이다. 플레이어 안정도가 35(`WAR_DECLARATION_MIN_STABILITY`) 미만이면 선포하지 않고 대치를 유지한다. 강제 정전 기준(30) 근처의 정권은 선포해도 곧 정전으로 끝나고, 기준과 5포인트 간격을 두어야 30을 오가는 정권에서 전쟁이 켜졌다 꺼졌다 하지 않는다(P2 허니문으로 KOR 시드 13이 29.97 → 30.71이 되며 개전·붕괴한 사례). 핵보유국 플레이어(USA·RUS·CHN·GBR·FRA·IND)는 NukePenalty 2.5 때문에 사실상 공격받지 않는다.
  - 전쟁 대상: `WarTarget(enemyCp = 그 턴의 RTI, targetNationId = 라이벌)`. 세션의 `activeWarTarget`이 되어 저장되고, 브리핑에 선전포고 알림이 나온다. 동시에 한 전쟁만 연다.
  - 종전: 기존 APS 100 휴전, 강제 정전, 또는 플레이어 안정도 30 미만(`FORCED_ARMISTICE_STABILITY`, T2: UN이 무너지는 정권에 정전을 강제한다, §9.7 "잔혹하되 회복 불가능하지는 않게")으로 끝난다. 끝나면 `activeWarTarget`을 비우고, 옛 적국과의 관계를 최소 0으로 올린다(T2, 원래 −40). 다음 위기는 다시 강압 두 건이 필요하다.
  - `ARMED_STANDOFF`의 국경 배치·무역 효과는 구현하지 않았다.
- **NPC 간 전쟁 (T2, `NpcWarResolver`, Phase 6c 끝)**: 플레이어가 끼지 않는 전쟁만 다루고 `WorldState.activeWars`에 넣는다.
  - 게이트: 주요국 NPC마다 대상(플레이어 제외)을 국가 순서로 보고 `evaluateWarGate`(위 4조건, $\theta_{war}$)를 통과한 첫 대상에 선전포고한다. 입력은 위기 턴 수(`WorldState.npcWarCrisisTurns`, 정전체제 쌍 제외, 저장됨), 창 안의 `DECLARE_WAR` 앵커, 공격성(§2.8, 목표 충돌 0), 예측 이득 $\text{clamp}((MS_n/MS_j - 1)/2, -1, 1)$(안개 미적용), 대상 방위조약 수다. 대상이 있는 앵커(이라크·조지아)는 일반 외교 슬롯에서 빠지고 이 게이트로만 실행된다. 대상 없는 아프간 앵커는 그대로 슬롯 행동이다.
  - 이미 전쟁 중인 NPC는 새 전쟁을 열지 않는다. 공격받는 나라에는 공격국이 최대 2개국까지 붙는다(§9.7).
  - 참전(§5.7): 새 전쟁의 방어국과 방위조약을 맺은 NPC 주요국이 `resolveCallToArms`에서 `HONOR_FULL`이면 방어 측으로 들어온다. 한 단계까지만 전파하고, 플레이어 동맹은 묻지 않는다(위기 모달 미구현).
  - 휴전: 국내 APS 식을 사상자 0, 첫 방어국 안정도(NPC는 75)로 계산하고, 방어국에 P5가 있으면 ×0.5다. 100이면 전쟁이 끝난다. 이라크전은 T38~63(25개월)이다.
  - 선전포고·휴전은 `WorldDigest` 후보(`DECLARE_WAR` 크기 3, `ARMISTICE` 크기 2)로 들어간다. 악명·관계 충격은 넣지 않았다.
  - 지역 세계대전: 교전국 3개국 이상이고 전장(`WarState.theater` = 첫 방어국의 지역)이 플레이어 지역인 전쟁. DEFCON 위협 단계 2의 입력이다. 이라크전처럼 먼 원정은 공격국 본토 지역에 영향을 주지 않는다. 자동 플레이 50판에서는 0판이다(참전으로 3개국이 되는 전쟁이 생기지 않는다).
- **예외**: 기존 정전체제 쌍(`ARMISTICE`, 예: KOR–PRK 초기 −75)은 `WAR_CRISIS` 자동 진입에서 제외되고 국지 도발 이벤트로만 반응한다 (§11.3).

---

## 3. 역사적 중력과 분기 (Historical Gravity vs Divergence)

### 3.1 개념

세계는 기본적으로 2000~2009년의 실제 역사를 따라 흘러가려 한다 (**역사적 레일**). 그러나 플레이어의 개입으로 세계가 실제 역사에서 멀어질수록 레일의 구속력은 약해지고, NPC는 순수 효용 판단으로 움직인다. 플레이어가 "역사를 알고 있다"는 메타 지식은 초반에는 유효하지만, 개입할수록 스스로 그 우위를 소멸시킨다 — 이것이 의도된 긴장이다.

### 3.2 분기 지수 (Divergence Index, $D$)

$$D_{t} = \text{clamp}\big(0.35\,D_{rel} + 0.25\,D_{pow} + 0.25\,D_{evt} + 0.15\,D_{lead},\ 0,\ 1\big)$$

| 항 | 정의 |
| :--- | :--- |
| $D_{rel}$ | 핵심 국가쌍 관계도의 역사 기준선 대비 평균 절대 편차 $/ 50$ (평균 50점 편차 = 1.0, 상한 1) |
| $D_{pow}$ | 주요국 GDP의 역사 궤적 대비 $\overline{\lvert\ln(GDP/GDP^{hist})\rvert} / \ln 2$ (상한 1) |
| $D_{evt}$ | 만기 도래 앵커 중 탈선(derailed) 앵커의 강도 가중 비율. 조기 달성 또는 다른 행위자에 의한 대체 달성은 0.3 가중 |
| $D_{lead}$ | 역사와 다른 지도자가 집권 중인 NPC 비율 |

**지역 분기**: 전구 클러스터 $r \in \{$동아시아, 유럽, 중동, 남아시아, 미주$\}$별로 위 4개 항을 해당 지역 국가쌍·앵커로 한정한 $D_r$을 별도 산출한다. 한반도에서 역사를 크게 바꾼 플레이어가 이라크 앵커까지 자동으로 무력화하지 않도록 하기 위함이다.

$$\tilde{D}_{r,t} = 0.6\,D_{r,t} + 0.4\,D_t$$

### 3.3 역사적 중력 계수 ($G$)

$$G_{r,t} = G_{floor} + (G_{max} - G_{floor})\, e^{-\lambda \tilde{D}_{r,t}}, \qquad G_{max} = 1.0,\ G_{floor} = 0.10,\ \lambda = 3.0$$

| $\tilde{D}$ | 0.00 | 0.10 | 0.20 | 0.35 | 0.50 | 0.75 | 1.00 |
| :--- | :-: | :-: | :-: | :-: | :-: | :-: | :-: |
| $G$ | 1.00 | 0.77 | 0.59 | 0.41 | 0.30 | 0.19 | 0.14 |

- $G_{floor} = 0.10$: 완전히 분기한 세계에서도 지도자의 "역사적 성향"은 약하게 남는다.
- $G$는 (a) 효용 함수의 앵커 항, (b) 예산·태세 블렌딩, (c) 수락 공식의 역사 적합도 항, (d) 소국 확률 보정, (e) 지도자 교체 규칙(§3.5)에 공통 사용된다.
- **단조성 보장**: $D$는 매 턴 재계산되므로 이론상 역사로 "복귀"할 수 있다. 진동 방지를 위해 $G_{r,t} = \min(G_{r,t}^{raw},\ G_{r,t-1} + 0.02)$ — 하락은 즉시, 회복은 월 0.02 이하.

### 3.4 역사 앵커 (`HistoricalAnchor`)

앵커는 "누가, 언제쯤, 무엇을, 어떤 조건에서" 하려는 경향을 데이터로 기술한다. 외생 충격(닷컴 T6~14, 9·11 T21, 리먼 T105)은 앵커가 아니라 [HISTORICAL_SCENARIOS_2003_2009.md](HISTORICAL_SCENARIOS_2003_2009.md)·[SIMULATION_FORMULAS.md §8.1](SIMULATION_FORMULAS.md)의 **세계 레일 이벤트**로 무조건 발생하며(규모만 상태에 따라 조정), NPC는 그에 반응할 뿐이다.

| 앵커 ID | 행위자 → 대상 | 행동 | 창 (턴) | 강도 $s_k$ | 전제조건 (불충족 시 탈선) |
| :--- | :--- | :--- | :-: | :-: | :--- |
| `ANC_2001_10_AFGHAN_OP` | USA → (AFG 전구) | `DECLARE_WAR`(제한전) | 22–24 | 2.0 | 플래그 `911_OCCURRED` |
| `ANC_2002_10_HEU_CONFRONT` | USA → PRK | `SUSPEND_AID` (KEDO 중유) | 34–35 | 1.5 | USA 지도자 = 부시형, $R_{USA,PRK} < -40$ |
| `ANC_2003_02_UN_IRAQ_OPPOSE` | FRA, DEU, RUS | `UN_VOTE`(반대) | 37–39 | 1.2 | 이라크 앵커 활성 |
| `ANC_2003_03_IRAQ_INVASION` | USA, GBR → IRQ | `DECLARE_WAR` | 38–41 | 2.0 | 부시형, `911_OCCURRED`, 타 전구 $\Sigma\rho < 0.5$, $R_{USA,GBR} \ge 40$ |
| `ANC_2003_08_SIX_PARTY` | CHN (주최) | `HOST_MULTILATERAL_TALKS` | 40–44 | 1.0 | $R_{CHN,PRK} > 20$ |
| `ANC_2005_04_JPN_UNSC_BID` | JPN (+DEU, IND, BRA) | `UN_REFORM_BID` | 50–56 | 0.8 | — |
| `ANC_2006_01_GAS_CUTOFF` | RUS → (UKR/EU) | `EMBARGO_RESOURCE`(가스) | 73–74 | 1.0 | $R_{RUS,DEU} < 70$ |
| `ANC_2006_10_PRK_TEST_SANCTION` | USA, JPN → PRK | `UN_RESOLUTION`(제재) | 82–84 | 1.5 | PRK 핵실험 플래그 |
| `ANC_2008_08_GEORGIA_WAR` | RUS → GEO | `DECLARE_WAR`(제한전) | 103–105 | 1.8 | $R_{RUS,GEO} \le -50$, RUS 국고 > 0 |
| `ANC_2008_10_US_IND_NUCLEAR` | USA ↔ IND | `CIVIL_NUCLEAR_TREATY` | 103–106 | 1.0 | $R_{USA,IND} \ge 40$ |
| `ANC_2008_11_G20_SWAP` | USA → KOR/BRA 등 | `CURRENCY_SWAP` | 106–110 | 1.2 | 플래그 `LEHMAN_COLLAPSE` |

**앵커 정합 함수** $H_k(a)$:

$$H_k(a) = ramp_k(t) \times \begin{cases} +1.0 & a \text{가 앵커 행동과 일치} \\ +0.3 & \text{부분 일치 (같은 대상·같은 방향·다른 강도)} \\ -0.5 & \text{정면 모순 (예: 앵커는 압박, 행동은 직접 대화)} \\ 0 & \text{무관} \end{cases}$$

$ramp_k(t)$는 창 시작 4턴 전부터 0.2씩 상승해 창 내에서 1.0, 창 종료 후 0. 창 종료까지 실행되지 않은 앵커는 **탈선**되어 $D_{evt}$에 기여한다. 앵커는 효용에 가산될 뿐 강제하지 않는다 — 전제조건을 충족해도 $U$가 대안보다 낮으면 실행되지 않는다. 전제조건이 불충족이면 $H_k = 0$이며 즉시 탈선 처리된다.

### 3.5 지도자 교체 분기 규칙

| 체제 | $G_r \ge 0.5$ | $G_r < 0.5$ |
| :--- | :--- | :--- |
| 민주주의 | 역사적 승계자가 역사 턴에 취임 | 선거 턴에 시드 판정: $P(\text{여당 유지}) = \sigma(0.08 \times (PO - 45))$. 유지 시 여당 원형, 아니면 야당 원형 (국가별 원형 2종을 §2.2 표에서 선택) |
| 권위주의·공산주의 | 역사적 승계 | 역사적 승계. 단 $Stability < 30$이면 `POWER_STRUGGLE` 이벤트 (3턴간 외교 슬롯 1, 모든 $\Delta R$ 충격 ×0.5) |

예: 플레이어가 USA–IRQ 관계를 회복시켜 이라크전 앵커가 탈선되고 $G_{미주} = 0.42$가 되면, T59(2004.11) 미 대선은 USA의 지지율로 판정되어 부시형이 아닌 원형(클린턴형 개성 재사용)이 집권할 수 있다.

**연장 통치(T121~) 승계.** 위 표는 캠페인(T1~120)에만 쓴다. §2.2 표의 실존 지도자는 T120까지만 나오고, T121에 NPC 주요국 9개 정부가 같은 성향의 **가상 인물**에게 넘어간다(`LeaderSuccession`, 규칙은 `data/leaders/succession.json`). 그 뒤로는 국가별 임기 달력에 따라 선거·승계를 굴린다.

| 체제 | 국가 | 임기 판정 |
| :--- | :--- | :--- |
| 대통령제 (USA 48·FRA 60·BRA 48·KOR 60개월, 연임 한도 2/2/2/1) / 의원내각제 (JPN 36±12·DEU 48·GBR 54±6·IND 60개월, 한도 없음) | 민주주의 | 여당 유지 $P = \sigma(0.06(S-75) + 0.02\bar R - 0.4(n-1))$. 유지하면 현직 재선(한도 안) 또는 여당 후보(이념 변동 ±0.3×폭), 지면 반대편으로 0.5~1.0×폭 이동한 야당 후보 |
| 일당제 CHN 60개월·일당 우위 RUS 72개월, 한도 2 | 권위주의 | $S < 40$이면 권력 투쟁(±폭), 한도 안이면 재신임, 한도에 닿으면 지명 후계자(평균 관계가 나쁠수록 강경 쪽) |

$S$는 `WorldState.stability`, $\bar R$은 다른 주요국과의 평균 관계, $n$은 현직의 연임 횟수, "폭"은 국가별 `ideologyDrift`다. 난수는 (게임 시드, 국가, 턴)에서 나오므로 같은 시드면 승계 결과가 같다. 후임 개성 벡터는 이념값 $x$(0 = 온건·다자, 1 = 강경·민족주의)에서 $A = 0.10 + 0.70x$, $R = 0.20 + 0.50x$, $M = 0.85 - 0.55x$, $E = 0.90 - 0.40x$, $F = 0.85 - 0.40x$, $O = 0.20 + 0.50x$, $P = 0.45 + 0.40x$로 정하고, 전략 목표는 국가별 고정 목록을 쓴다. 이름은 국가별 가상 이름 풀(16명)을 시드로 섞은 순서대로 쓰며, 역사 지도자 이름과 단어 하나라도 겹치면 테스트가 실패한다. 연장 구간에는 역사 지도자가 없으므로 $D_{lead}$는 0이다. 지도자 교체는 `LEADER_CHANGE` 다이제스트 레코드(가상 인물 이름 포함, 정기 교체는 중요도 3, T121 인계는 2)로 브리핑의 [국제 동향]에 나온다.

**플레이어 국가의 연장 임기(POLITICS_PLAN P3).** 플레이어는 지도자가 바뀌어도 같은 나라를 계속 운영한다. 임기 달력은 NPC와 같은 `leaderTerms` 항목을 쓰고, 임기 말 턴에 `TurnEngine`이 세계 단계보다 먼저 `LeaderSuccession.holdPlayerTerm`을 굴린다. 난수 흐름은 NPC와 같은 (게임 시드, 국가, 턴)이다.

| 플레이어 체제 | 임기 말 판정 |
| :--- | :--- |
| 민주주의 | 그 달 결정까지 반영한 지지율 $PO$로 $P(\text{여당 유지}) = \sigma(0.08 (PO - 45))$. 이기면 한도 안에서 현직 재선, 한도에 닿으면 여당 후보(이념 ±0.3×폭). 지면 야당 후보가 반대편으로 0.5~1.0×폭 이동한 성향으로 집권(국가 이념 범위로 제한). 여당 득표율은 $50 + 15(P - u)$($u$는 판정 난수)라 결과와 늘 맞는다 |
| 그 밖의 체제 | 권력 투쟁 플래그(권위·일당 안정도 30 미만, 군정 35 미만)가 켜져 있으면 `POWER_STRUGGLE`(±폭 이동한 가상 인물 집권), 아니면 한도 안 재신임, 한도에 닿으면 지명 후계자 |

여당 후보·야당 후보·지명 후계자가 집권한 달에는 허니문(야당 압력 −5)이 붙고, 권력 투쟁과 재선·재신임에는 없다. `POWER_STRUGGLE`는 3개월 동안 플레이어의 외교 행동을 한 달 1건으로 묶고, 그 기간 세계 단계에서 생긴 플레이어 관계 변화(양방향)를 절반만 반영한다. 같은 효과를 주는 연장 전용 위기 `event_proc_pol_power_struggle`(트리거 `state_power_struggle`)도 있다.

---

## 4. 엔진–SLM 역할 분담 및 핸드오프 계약

### 4.1 책임 경계

| 결정 사항 | 엔진 (`:core:engine`) | SLM (`:core:ai`) |
| :--- | :---: | :---: |
| NPC 행동 선택, 수락/거절, 투표 | ✅ 결정 | ❌ |
| 첩보 성공·탐지·블로백 수치 | ✅ 결정 | ❌ |
| 관계도·BHI·Infamy·APS 수치 | ✅ 결정 | ❌ |
| 결정 근거 태그 (상위 기여 특징 2개) | ✅ 산출 | 읽기 전용 |
| 외교 전문(Cable), 지도자 발언, 세계 뉴스 문장 | ❌ | ✅ 서술 |
| 감청 전문 (`betrayal_alert`) | 내용 사실(누가·누구와·무엇을) 결정 | 문체 서술 |

### 4.2 핸드오프 데이터 (`WorldDigest`)

6g 단계에서 엔진이 생성한다. **플레이어가 알 수 있는 정보만** 포함한다 — 탐지되지 않은 비밀 행동은 SLM에 절대 전달하지 않는다 (SLM을 통한 정보 누설 방지).

```kotlin
@Serializable
data class WorldDigest(
    @SerialName("turn") val turn: Int,
    @SerialName("records") val records: List<NpcActionRecord>,        // max 3 after priority sort
    @SerialName("dossier") val dossier: DiplomaticDossier? = null,   // only if BHI > 75 AND intercepted
    @SerialName("gravity_band") val gravityBand: GravityBand
)

@Serializable
data class NpcActionRecord(
    @SerialName("actor") val actor: String,                   // "USA"
    @SerialName("action") val action: String,                 // DiplomaticActionType / CovertOpType id
    @SerialName("target") val target: String? = null,         // "PRK"
    @SerialName("visibility") val visibility: Visibility,
    @SerialName("magnitude") val magnitude: Int,              // 1..3 (minor / major / critical)
    @SerialName("rationale") val rationale: List<RationaleTag>, // top-2 utility contributors
    @SerialName("leader") val leader: String,                 // "부시"
    @SerialName("quote_seed") val quoteSeed: String           // persona seed tag for leader voice
)

@Serializable
data class DiplomaticDossier(
    @SerialName("actor") val actor: String,
    @SerialName("counterpart") val counterpart: String,
    @SerialName("formal_relation") val formalRelation: Int,
    @SerialName("bhi") val bhi: Double,
    @SerialName("confidence") val confidence: Confidence       // derived from knowledge level (§7)
)

enum class Visibility { PUBLIC, INTERCEPTED }          // undetected secrets never leave the engine
enum class GravityBand { HISTORICAL, DRIFTING, DIVERGED } // G >= 0.6 / 0.3..0.6 / < 0.3
enum class Confidence { A, B, C }
enum class RationaleTag {
    NONPROLIF, COUNTER_TERROR, ENERGY, TRADE, PRESTIGE, ALLIANCE_DUTY,
    RETALIATION, OPPORTUNISM, DOMESTIC, REGIONAL_STABILITY, HISTORICAL_TREND
}
```

- **레코드 우선순위**: `magnitude` 내림차순 → 플레이어 직접 관련(target = 플레이어 또는 그 동맹) 우선 → 6c 처리 순서.
- **근거 태그 산출**: $U_n(a)$의 항별 기여 중 상위 2개를 태그로 변환한다 (예: $f_{goal,NONPROLIFERATION}$ → `NONPROLIF`, 앵커 항 → `HISTORICAL_TREND`, $f_{react}$ → `RETALIATION`). SLM은 이 태그 밖의 동기를 지어내지 않도록 프롬프트로 제약된다.
- **`gravity_band` 활용**: `HISTORICAL`이면 SLM이 실제 역사 어휘(KEDO, 6자회담 등)를 쓰도록 허용, `DIVERGED`이면 "대체 역사" 어조로 실제 후속 사건 언급을 금지.

### 4.3 토큰 예산 통합

[AI_PROMPT_ENGINEERING.md §2.3](AI_PROMPT_ENGINEERING.md)의 고정 입력(시스템 110 + 퍼스널리티 시드 ≤ 40 + 스냅샷 ≤ 150, 실측 279~285 토큰) 위에 다음 가변 블록을 얹는다. 입력 상한은 400 토큰 하나뿐이다.

| 우선순위 | 블록 | 최대 토큰 | 조건 |
| :-: | :--- | :-: | :--- |
| 1 | `[BLACK_SWAN]` 플래그 | 6 | [AI_PROMPT_ENGINEERING.md §4.2](AI_PROMPT_ENGINEERING.md) 트리거 충족 시 |
| 2 | `[DOSSIER]` | 17 | BHI > 75 **그리고** 해당 전문이 감청됨 (§6.6) |
| 3 | `[GRAVITY:X]` 태그 | 7 | 역사 중력 밴드 표시 |
| 4 | `[WORLD]` 다이제스트 | 25 (레코드 최대 3개, `SECRET` 제외) | 넘치면 레코드를 우선순위 역순으로 1개씩 탈락 |

```text
[WORLD] USA:SUSPEND_AID>PRK(NONPROLIF,HIST) | CHN:LEADER_CHANGE
```

모든 블록이 활성인 최악 조합도 보수적 추정기 기준 339 토큰이므로 400 토큰을 넘지 않는다(`PromptBudgetTest`로 검증). 토큰 수는 모델별 토크나이저에 따라 다르므로 턴 프롬프트의 토큰 수는 항상 `TokenCounter.HEURISTIC`으로 세며, 400 초과 시 `[WORLD]` 레코드 → `[DOSSIER]` → `Order:` 문구 → 외교 목록 → 하드 잘라내기 순으로 줄인다(`[BLACK_SWAN]`·`[GRAVITY]`는 유지). 사전 추정기는 숫자와 구두점을 1자 = 약 1토큰으로 센다. 지도자 교체는 실명 대신 `LEADER_CHANGE`만 전달한다(실명은 엔진 템플릿으로만 노출, [PLAYER_EXPERIENCE.md §7.2](PLAYER_EXPERIENCE.md)).

### 4.4 출력 검증 및 폴백

1. **행위자 화이트리스트**: SLM의 `world_news`·`betrayal_alert`에 등장하는 국가 코드/국명은 `{player} ∪ records.actor ∪ records.target ∪ dossier.{actor, counterpart} ∪ [CURRENT_STATE]의 Dip 목록`의 부분집합이어야 한다. 위반 시 [AI_PROMPT_ENGINEERING.md §8](AI_PROMPT_ENGINEERING.md) 폴백 파서 경로와 동일하게 해당 문장을 템플릿으로 대체.
2. **수치 금지**: SLM 서술 내 숫자는 엔진 제공 수치와 일치해야 하며, 불일치 시 해당 문장 삭제.
3. **SLM 비활성 폴백 템플릿** (결정론, 한국어):
   - `PUBLIC`: `"{leader} {actor_name} 정부는 {target_name}에 대해 {action_label}을(를) 단행했다. 외교가는 이를 {rationale_label} 차원의 조치로 해석하고 있다."`
   - `INTERCEPTED`: `"[감청 전문] {actor_name}–{target_name} 간 {action_label} 관련 비공개 접촉 정황 포착. 신뢰도 {confidence}."`

> [!IMPORTANT]
> 지도자 발언 전용 GBNF 필드(`leader_quotes`) 추가는 [DATA_SCHEMA.md](DATA_SCHEMA.md)·`turn_report_v2.gbnf` 개정이 필요하므로 본 문서 범위 밖이다. v1.0에서는 지도자 발언을 `world_news` 문단 내 인용으로만 서술한다.

---

## 5. 외교 시스템

### 5.1 관계도 모델과의 결합

[SIMULATION_FORMULAS.md §6.1](SIMULATION_FORMULAS.md)의 월간 관계도 함수를 그대로 사용하며, 본 시스템은 두 항을 공급한다.

$$\Delta R_{i,j,t} = \Delta R_{ideology} + \Delta R_{trade} - \Delta R_{border} - \Delta R_{action} - 0.02\,(R_{i,j,t-1} - R_{eq,i,j})$$

1. **일회성 행동 충격** → $\Delta R_{action} = -\sum (\text{당월 행동 충격})$ (부호 규약: 우호 충격은 $\Delta R_{action}$을 음수로 만들어 관계도를 올린다). 충격 이후에는 평균회귀 항에 의해 월 2%씩 평형점으로 되돌아간다.
2. **조약** → 평형점 $R_{eq}$를 이동시킨다 (영구적 관계 기반). $R_{eq,i,j} = R_{eq,i,j}^{base} + \sum_{\text{활성 조약}} \Delta R_{eq}$, 상한 +80.
- **이념 친화도** $\Delta R_{ideology}$ (POLITICS_PLAN P1): 플레이어 국가와 각 주요국 쌍에만 붙는 월간 가산항이다. 플레이어 체제 × 상대 주요국의 시작 체제(`data/nations/index.json`의 `government`)로 정한다. 권위주의는 권위주의·일당제와 +0.1, 일당제는 일당제와 +0.1, 군정은 모든 주요국과 −0.1이고 양방향에 같이 더한다. 2% 평균 회귀와 맞물리면 평형 관계도가 ±5 움직인다. 민주국가끼리의 친화도는 2000년 시작 관계도에 이미 반영돼 있으므로 민주주의 플레이어의 항은 0이고, 그래서 민주국가 판의 세계 진행은 P1 전과 같다. NPC끼리의 쌍과 소국에는 적용하지 않는다(`TurnEngine.applyGovernmentAffinity`).
  P3부터 같은 자리에 성향 항이 더해진다: $0.05 \times (1 - 2|x_{player} - x_{j}|)$. $x$는 두 나라 집권 정부의 이념값(캠페인은 현직 지도자 프로필, 연장은 임기 값)이다. 성향이 같으면 +0.05, 정반대면 −0.05라서 평형 관계도가 ±2.5 움직인다. 이 항은 T1부터 모든 플레이어에게 붙는다.
3. **수확 체감**: 양(+)의 충격은 $\times (1 - \max(0, R_{i,j})/150)$로 감쇄 (§9.3).
4. **피로도**: 같은 쌍에 같은 행동을 12턴 내 반복하면 충격 ×0.5 (반복마다 누적 곱).
5. 결과는 `coerceIn(-100, 100)` ([SIMULATION_FORMULAS.md §1.2](SIMULATION_FORMULAS.md)).
6. 관계도 저장은 방향성 행렬 `relations[i][j]`. 행동 충격은 비대칭일 수 있다 (예: 원조는 수혜국 측 상승폭이 공여국 측보다 큼).

### 5.2 외교 행동 카탈로그

PP·자금은 발의국 부담. 관계 효과는 일회성 충격(±n) 또는 평형점 이동($R_{eq}$ ±n). "제3국"은 대상국과 $R \le -30$인 국가.

| ID | 행동 | PP | 자금 | 기간 | 관계 효과 (대상 / 제3국) | 전제조건 및 특수 효과 |
| :--- | :--- | :-: | :-: | :--- | :--- | :--- |
| `ENVOY` | 특사 파견 (공개/비공개) | 10 | — | 즉시 | +3 / — | $R \ge -90$. 비공개 시 제3국 탐지 판정 (§6.6). 대상의 다음 턴 의도 태그 1개 공개 |
| `SUMMIT` | 정상회담 | 25 | \$0.05B | 즉시 | +8 / −2 | $R \ge -40$ (`WAR_CRISIS` 중 −80). 6턴간 해당 쌍 조약 수락 임계 −5 |
| `JOINT_STATEMENT` | 공동성명 (정책 공조) | 15 | — | 즉시 | +4 / 언급 대상 −3 | 동맹 신뢰(AlliedMilitaryCommitment) +3 |
| `HOST_MULTILATERAL_TALKS` | 다자회담 주최 (6자회담 등) | 50 | \$0.1B | 협상 3턴 | 참가국 상호 +5 | 참가국 전원 수락 필요. 주최국 $f_{pres}$ +0.6. 참여 쌍은 회담 중 `WAR_CRISIS` 강제 개전 유예 |
| `NON_AGGRESSION_PACT` | 불가침 조약 | 40 | — | 24턴 (갱신 가능) | $R_{eq}$ +10 | 국경 `ToleratedLimit` ×1.5 ([SIMULATION_FORMULAS.md §6.1](SIMULATION_FORMULAS.md)) |
| `DEFENSE_PACT` | 상호방위조약 | 80 | — | 무기한 (60턴마다 재검토) | $R_{eq}$ +20 / 대상의 적국 −10 | 참전 의무 (§5.7). AlliedMilitaryCommitment +40. P5 동맹 시 APS `VetoMultiplier = 0.50` ([MILITARY_AND_WARFARE.md §4.5](MILITARY_AND_WARFARE.md)) |
| `BASING_RIGHTS` | 군사기지 사용권 부여 | 50 | 수령국 +\$0.2B/월 임대 | 36턴 | $R_{eq}$ +12 / 피부여국의 적국 −10 | 피부여국 해당 전구 증원 1턴 단축 (TPFDD), 기지 소재국은 피부여국 적국의 $Threat$ 대상 +10 |
| `FTA` | 자유무역협정 | 60 | — | 협상 6턴, 무기한 | $R_{eq}$ +8 | 양국 무역량 +25% (6턴 평활) → $\Delta R_{trade}$ 상승. 민주국가 Opposition +5 (이해집단). 자원 의존도 상승 ([GDD.md §5.3](GDD.md)) |
| `ARMS_SALE` | 무기 판매/구매 계약 | 10 | 계약가 (\$0.5~8B) | 납품 6~24턴 | +6 / 대상의 적국 −4 | 구매국: 납품 시 유닛 추가 또는 기술 진척. 판매국: 수익 + AlliedMilitaryCommitment +5 |
| `ECONOMIC_AID` | 경제 원조 | 5 | \$0.5~5B | 즉시 | $+\min(15,\ 40 \times Aid / GDP_{recv,month})$ | 수혜국 Goodwill +10. 소국 원조는 상태머신 `ENGAGEMENT` 유지 |
| `SUSPEND_AID` | 원조 중단 | 10 | — | 즉시 | −8 | "강압" 계열. 소국을 `BRINKMANSHIP`으로 전이시킬 수 있음 |
| `SANCTIONS_TARGETED` | 표적 제재 (자산 동결·여행 금지) | 30 | — | 지속 (월 2 PP) | −15 | 대상 PP 획득 −10%. 커버리지 무관 |
| `SANCTIONS_COMPREHENSIVE` | 포괄 제재 (무역 금수) | 60 | — | 지속 (월 4 PP) | −30 / 대상 우방 −5 | 효과는 커버리지 비례 (§5.4). 발의국도 무역 손실 |
| `EMBARGO_RESOURCE` | 전략자원 수출 통제 (희토류·가스 등) | 40 | — | 지속 | −25 | 해당 자원 순수출국만 가능 (CHN 희토류, RUS 석유·가스 등). 대상 결손율 $\theta_r$ 상승 ([SIMULATION_FORMULAS.md §3.3](SIMULATION_FORMULAS.md)) |
| `UN_RESOLUTION` | 안보리 결의안 발의 | 30 | — | 표결 1턴 | 통과 시 대상 −10, 거부권 행사국과 −8 | §5.6 표결. 통과 시 제재 커버리지 +0.3, 무력 사용 승인 시 해당 전쟁 Infamy 가산 ×0.5 |
| `UN_VOTE` | 결의안 표결 입장 (찬성/반대/기권) | 5 | — | 즉시 | 발의국 ±6, 대상국 ∓6 | 각 표결마다 각국 자동 결정 (§5.6). 플레이어는 직접 선택 |
| `DENOUNCE` | 공개 비난 | 5 | — | 즉시 | −8 | 민족주의 정권 $f_{dom}$ +0.2. 3턴간 상대 반응 슬롯 활성 |
| `EXPEL_DIPLOMATS` | 외교관 추방 | 10 | — | 즉시 | −12 | 상대의 자국 내 첩보망 −15 (§6.2). 대칭 추방 반응 유발 |
| `EXPEDITIONARY_CONTRIBUTION` | 동맹 전쟁 파병/지원 | 30 | 유지비 | 지속 | 전쟁 주체 +15 / 교전 상대 −25 | 전투 파병: 안정도 −12 ([GDD.md §5.3](GDD.md)), AlliedMilitaryCommitment +25. 비전투 지원(의료·공병): 안정도 −4, 효과 50% |
| `CURRENCY_SWAP` | 통화 스와프 | 40 | — | 12턴 | +10 | 제4막 또는 외환 위기 시 수락 임계 −15. 수혜국 외환 위기 카운트다운 1턴 연장 |
| `SECRET_BARGAIN` | 비밀 이면 합의 | 20 | — | 비공개 | +10 (당사자) | **BHI > 75인 플레이어 동맹국만** 플레이어 경쟁국과 체결 가능 ([AI_PROMPT_ENGINEERING.md §5.1](AI_PROMPT_ENGINEERING.md)). 감청 시에만 `[DIPLOMATIC_DOSSIER]` 주입 |
| `WITHDRAW_TREATY` | 조약 탈퇴 (통고) | 10 | — | 통고 6턴 | $R_{eq}$ 원복 + −10 | 통고 기간 준수 시 신뢰도 페널티 25%만 적용 (§5.5) |

> [!NOTE]
> 메타 행동 `DECLARE_WAR`, `SUE_FOR_PEACE`, `ACCEPT_ARMISTICE`는 §2.9 전쟁 게이트와 [MILITARY_AND_WARFARE.md §4.5](MILITARY_AND_WARFARE.md)의 APS 절차로 처리되며 외교 슬롯을 소모하지 않는다. 조약 유지비: 활성 조약 1건당 월 2 PP (§9.4).

### 5.3 AI 수락 공식 (Acceptance Score)

국가 $i$(플레이어 또는 NPC)가 NPC $j$에게 제안 $d$를 했을 때, $j$의 수락 점수:

$$Score_j(d) = 35\,\frac{R_{j,i}}{100} + 25\,V_j(d) + 15\,\frac{Trust_{j,i} - 50}{50} - 20\,RivalPen_j(d) + 10\,Pull_{j,i} + 10\,G_{r,t} H_j(d) + Pers_j(d) - DomVeto_j(d) - Fatigue_{j,i}(d)$$

| 항 | 범위 | 정의 |
| :--- | :---: | :--- |
| $V_j(d)$ | [-1, 1] | $j$ 입장에서 제안의 순가치 = $j$의 효용 $U_j(d)$를 $\tanh$로 정규화 (§2.4 재사용 — 수락 판단과 자발 행동이 같은 가치관 공유) |
| $Trust_{j,i}$ | [0, 100] | $0.5 \times Credibility_i + 0.5 \times$ 양자 이행 이력 (초기 50). §5.5 파기 시 하락 |
| $RivalPen_j(d)$ | [0, 1] | 수락이 $j$의 중요 파트너 $k$($R_{j,k} \ge 40$)의 적($R_{k,i} \le -30$)과 손잡는 효과일 때 $\min(1, \sum_k imp_{j,k} \cdot R_{j,k}/100)$ |
| $Pull_{j,i}$ | [-1, 1] | 편승: $j$가 약하고 제3국 위협이 클 때 강국 $i$에 편승 $(+)$ = $\frac{\max_k Threat_{j,k}}{100} \cdot \frac{MS_i}{MS_i + MS_j}$. $i$가 반패권 포위 대상이면 $-1$ 고정 (§9.2) |
| $H_j(d)$ | [-0.5, 1] | 제안이 $j$의 활성 앵커와 정합하는 정도 (§3.4) |
| $Pers_j(d)$ | ±15 | 다자 행동 $+10M$, 고위험 조약(교전 중 국가와의 방위조약) $-15(1-R)$, 위신 행동(주최·서명식) $+5P$ |
| $DomVeto_j(d)$ | 0~20 | 민주국가: FTA 농업 반발 등 이해집단 비용 $\times (1 - PO/100)$. 권위주의: 0~5 |
| $Fatigue_{j,i}(d)$ | 0~20 | 12턴 내 같은 제안 거절 횟수 × 5 (스팸 방지) |

**판정**:

| 결과 | 조건 | 처리 |
| :--- | :--- | :--- |
| **수락** | $Score \ge \theta_d$ | 즉시 체결 또는 협상 기간 개시 |
| **역제안** | $\theta_d - 15 \le Score < \theta_d$ | $j$가 부족분 $\Delta = \theta_d - Score$만큼의 대가를 요구: 자금 $\Delta \times 0.04\% \times GDP_j$, 또는 $j$의 상위 목표에 부합하는 행동(예: UN 표결 지지, 무기 구매) 1건. 플레이어는 1턴 내 수락/거절 |
| **거절** | $Score < \theta_d - 15$ | $Fatigue$ +5. $Score < \theta_d - 40$이면 "모욕적 제안"으로 $R$ −3 |

| 행동 | $\theta_d$ | 행동 | $\theta_d$ |
| :--- | :-: | :--- | :-: |
| `SUMMIT` | 0 | `FTA` | 20 |
| `ENVOY` (수용) | −20 | `BASING_RIGHTS` | 35 |
| `JOINT_STATEMENT` | 10 | `DEFENSE_PACT` | 40 |
| `HOST_MULTILATERAL_TALKS` (참가) | 30 | `CURRENCY_SWAP` | 15 (위기 시 0) |
| `NON_AGGRESSION_PACT` | 15 | `ARMS_SALE` (구매 제안 수락) | 10 |

**플레이어 표시**: 수락 점수는 플레이어의 대상국 지식 수준(§7)에 따라 다르게 보인다 — K4: 정확한 점수와 부족분, K3: ±5 범위, K2: ±12 범위, K1: "높음/불확실/낮음", K0: "알 수 없음".

### 5.4 제재 효과 모델

$$Coverage_{tgt} = \text{clamp}\Big(\sum_{s \in \text{제재국}} \frac{Trade_{tgt,s}}{Trade_{tgt,total}} + 0.3\,\mathbb{1}[\text{UN 결의 통과}],\ 0,\ 1\Big)$$

- 대상국 월간 GDP 성장률 충격: $\Delta g_{tgt} = -0.0015 \times Coverage$ (포괄), $-0.0003$ (표적). [SIMULATION_FORMULAS.md §1.2](SIMULATION_FORMULAS.md)의 성장률 클램핑 이전에 외생 충격 항으로 합산.
- 제재국 비용: $\Delta g_s = -0.0015 \times \frac{Trade_{s,tgt}}{Trade_{s,total}}$.
- **2차 제재**: USA·EU 블록이 포괄 제재 중일 때 대상국과 FTA를 유지하는 제3국은 매달 제재 주도국과 $R$ −2 ([GDD.md §5.3](GDD.md) 비동맹 노선의 대가).
- NPC 제재 참여 효용: $f_{econ}$ (자국 손실) vs $f_{rel}$ (주도국 관계) vs $Infamy_{tgt}$ 보너스 (악명 높을수록 참여 쉬움).

### 5.5 조약 신뢰도와 파기 결과

각 국가는 전역 신뢰도 $Credibility_i \in [0, 100]$ (초기 70)을 가진다. 파기가 없는 달마다 +0.5 회복 (상한 85).

| 파기 유형 | 예시 | $Credibility$ | 피해국 $R$ | 조약 상대 전원 $R$ | 기타 결과 |
| :--- | :--- | :-: | :-: | :-: | :--- |
| 통고 탈퇴 | `WITHDRAW_TREATY` 6턴 준수 | −5 | −10 | −2 | 없음 |
| 즉시 파기 | 통고 없이 FTA·불가침 폐기 | −15 | −25 | −5 | Infamy +5 |
| 협정 위반 | FTA 상대에 포괄 제재, 불가침 상대에 
국경 증강 | −20 | −30 | −8 | Infamy +8, 피해국에 정당한 개전 사유(`CASUS_BELLI`) 12턴 부여 |
| 참전 의무 불이행 | 방어전 중인 동맹의 참전 요청 거부 (§5.7) | −25 | −35 | −10 | 방위조약 자동 소멸, 타 동맹국 BHI +15 |
| 비밀 배신 폭로 | `SECRET_BARGAIN` 감청·공개 | −20 | −40 | −10 | 폭로 당사국 국내 Opposition +5 |

- 신뢰도는 모든 수락 공식의 $Trust$ 항으로 전파된다. $Credibility < 40$인 국가는 `DEFENSE_PACT`·`BASING_RIGHTS` 제안 시 $\theta_d$ +15.
- NPC의 파기 결정은 $f_{breach}$ 페널티 $w_{fid} = 2.0F$를 넘을 만큼 이득이 클 때만 발생한다 ($F$가 낮은 RUS 푸틴형은 상대적으로 파기 가능성이 높음).

### 5.6 UN 표결 함수

**안보리 (UNSC)**: P5(USA, CHN, RUS, GBR, FRA)는 각자 효용으로 표결하고, 비상임 10개국은 추상 블록 `E10`으로 집계한다.

$$E10_{yes} = \text{round}\Big(10 \times \sigma\Big(\frac{\bar{R}_{sponsor,\,\text{global south}} - 10}{20}\Big)\Big)$$

- $\bar{R}_{sponsor,\,\text{global south}}$: 발의국과 IND·BRA(남반구 대리 지표) 관계도 평균.
- **통과 조건**: 찬성 ≥ 9 그리고 P5 반대(거부권) 0.
- **P5 거부권 효용**: 결의 대상이 자국 또는 $R \ge 50$인 우방이거나, 결의가 자국 상위 목표와 충돌하면 $f_{goal}$ 대폭 음수 → 반대. 기권은 $|U_{찬성} - U_{반대}| < 0.2$일 때.
- **NPC 발의 억제**: 거부권이 예상되는 결의(§7 지식으로 추정)는 $P \ge 0.8$인 위신형 지도자만 "명분 쌓기"로 상정한다. 그 외에는 의장 성명(`JOINT_STATEMENT` 다자형)으로 격하.
- **총회 (UNGA)**: 구속력 없음. 표결 시 발의국과 $R$ ±3만 발생.

### 5.7 동맹 참전 의무 (Alliance Obligations)

```mermaid
flowchart TD
    W["동맹국 X 전쟁 발생"] --> Q{"X가 방어측인가?"}
    Q -- "예 (피침)" --> H["의무적 참전 요청 (Call to Arms)"]
    Q -- "아니오 (선제 공격)" --> O["선택적 지원 요청"]
    H --> D{"응답"}
    D -- "HONOR_FULL" --> F["참전, rho >= 0.2"]
    D -- "HONOR_LIMITED" --> L["무기 지원 + 제재 + 기지 제공, 직접 교전 없음"]
    D -- "DECLINE" --> B["§5.5 참전 의무 불이행 처리"]
    O --> E["거부 시 R -10, AlliedMilitaryCommitment -15 (파기 아님)"]
```

- **NPC 응답 효용**:
$$U_{honor} = 60F + 0.3\,R_{n,X} + 20\,Stake_{n} - 30\,\widehat{Cost}_{war} - 15\,WarWeariness_n$$
  $U_{honor} \ge 50$ → `HONOR_FULL`, $20 \le U_{honor} < 50$ → `HONOR_LIMITED`, 그 외 `DECLINE`. `HONOR_LIMITED`는 방어전 의무를 "부분 이행"으로 간주해 신뢰도 −8만 적용.
- **플레이어가 요청받는 경우**: 위기 모달로 3선택지 제시. [GDD.md §5.3](GDD.md)의 "중동 파병 요구" 딜레마는 USA 선제전에 대한 선택적 지원 요청으로 구현된다 (수락 시 안정도 −12, 거부 시 AlliedMilitaryCommitment −15 → BHI 상승).
- **연쇄 참전 제한 (Entanglement Damper)**: 참전 의무는 최초 교전국으로부터 **2단계까지만** 전파된다 (동맹의 동맹까지). 3단계 이상은 선택적 요청으로 격하 — 1턴 만에 세계대전이 번지는 연쇄 폭주를 차단.
- **BHI 연계**: [AI_PROMPT_ENGINEERING.md §5.1](AI_PROMPT_ENGINEERING.md)의 $BHI = (100 - AlliedMilitaryCommitment) \times 0.4 + RivalTradeVolume \times 0.3 + PlayerWeaknessFactor \times 0.3$의 입력값을 본 시스템이 공급한다.
  - `AlliedMilitaryCommitment` (0~100): 방위조약 40 + 기지 제공 15 + 파병 25 + 무기 구매 누적 최대 10 + 공동성명 최대 10, 월 1 감쇠.
  - `RivalTradeVolume` (0~100): 동맹국 총무역 중 플레이어 경쟁국($R_{player,k} \le -30$) 비중 × 100.
  - `PlayerWeaknessFactor` (0~100): $100 - (0.4\,Stability + 0.3\,PowerShareRank + 0.3\,(100 - DebtStress))$.

---

## 6. 첩보 시스템

> [!IMPORTANT]
> **설계 범위**: 본 게임의 첩보는 추상화된 전략 자원 관리 메커니즘이다. 작전은 확률·수치로만 해결되며 실제 수법은 묘사하지 않는다. **암살·표적 살해·대량 피해 공작은 카탈로그에서 제외**한다. 사유: (1) 지도자 제거는 결정론 밸런스를 과도하게 흔들고, (2) 플랫폼 등급 정책과 상충하며, (3) 게임의 주제는 국가 경영의 대가이지 폭력 연출이 아니다. 플레이어가 자유 텍스트로 이를 지시하면 [AI_PROMPT_ENGINEERING.md §9.2](AI_PROMPT_ENGINEERING.md)의 `REJECTED_IMPOSSIBLE` 처분으로 기각하거나, 정보 수집 작전으로 `ADAPTED_PROJECT` 변환한다.

### 6.1 첩보 티어 (Intelligence Tier 1~5)

[DATA_SCHEMA.md](DATA_SCHEMA.md)의 `intelligence.tier` 및 [MILITARY_AND_WARFARE.md §4.1](MILITARY_AND_WARFARE.md) IDI 공식의 $IntelTier$와 동일 값이다.

| 티어 | 동시 작전 상한 | 대상국별 정보망 상한 | 해금 작전 | 다음 티어 승급 요건 |
| :-: | :-: | :-: | :--- | :--- |
| 1 기초 | 1 | 40 | `HUMINT_RECRUIT`, `COUNTER_INTEL_SWEEP`, `STRATEGIC_LEAK` | 누적 첩보 예산 \$1.5B + 40 PP + 6턴 |
| 2 지역 | 2 | 60 | `SIGINT_INTERCEPT`, `BACKCHANNEL_CONTACT`, `DISINFORMATION` | \$4B + 60 PP + 9턴, Turn ≥ 25 |
| 3 광역 | 3 | 75 | `TECH_ACQUISITION`, `CYBER_INTRUSION` (cyber_capacity ≥ 2) | \$8B + 80 PP + 12턴, Turn ≥ 37 |
| 4 전략 | 4 | 90 | `INDUSTRIAL_DISRUPTION`, `POLITICAL_INFLUENCE`, `DECEPTION` | \$15B + 120 PP + 18턴, Turn ≥ 61, 정찰위성 계열 기술 ([TECH_TREE.md](TECH_TREE.md)) |
| 5 글로벌 | 5 | 100 | 전 작전 성공률 +5%p | — |

**초기 티어 (2000.01)**: USA 5, RUS 4, GBR 4, CHN 3, FRA 3, DEU 3, JPN 2, IND 2, KOR 1 ([DATA_SCHEMA.md §5](DATA_SCHEMA.md) 일치), BRA 1. 소국: PRK 2, PAK 3, IRN 2, TWN 2.

**방첩 역량**: $CI_j = Tier_j + RegimeBonus_j + SweepBonus_j + Adapt_j$
- $RegimeBonus$: 권위주의·공산주의 +0.5, 폐쇄 체제(PRK) +1.0
- $SweepBonus$: `COUNTER_INTEL_SWEEP` 진행 중 +1.0
- $Adapt_j$: 자국 대상 작전을 탐지할 때마다 +0.25, 월 −0.05 감쇠, 상한 +1.5 (§9.5)

### 6.2 정보망 (Network)

국가 $i$는 대상국 $j$마다 정보망 $N_{i,j} \in [0, \text{티어 상한}]$을 가진다. 정보망은 작전 성공률·지식 수준(§7)의 핵심 입력이다. 월 −1 자연 감쇠, `EXPEL_DIPLOMATS` 피격 시 −15, 대사관이 없으면(국교 단절) 상한 ×0.5.

### 6.3 작전 카탈로그

| ID | 작전 | 티어 | PP | 자금/월 | 기간 | 기본 성공 $b_s$ | 기본 탐지 $b_d$ | 성공 효과 (수치) |
| :--- | :--- | :-: | :-: | :-: | :-: | :-: | :-: | :--- |
| `HUMINT_RECRUIT` | 인적 정보망 구축 | 1 | 10 | \$0.05B | 2턴 | 0.45 | 0.20 | $N_{i,j}$ +12, 3턴간 지정 필드 지식 +15 |
| `SIGINT_INTERCEPT` | 통신 감청 | 2 | 15 | \$0.1B | 1턴 | 0.55 | 0.10 | 대상의 다음 턴 상위 의도 태그 2개 공개, BHI·`SECRET_BARGAIN` 감청 판정 자격 |
| `BACKCHANNEL_CONTACT` | 비밀 접촉선 개설 | 2 | 15 | — | 1턴 | 0.60 | 0.15 | $R \le -70$ 상대와도 `ENVOY` 가능, `WAR_CRISIS` 중 완화 행동 수락 임계 추가 −5 |
| `DISINFORMATION` | 역정보 유포 | 2 | 20 | \$0.05B | 2턴 | 0.40 | 0.25 | 대상 $j$와 제3국 $k$ 관계 −6, 대상 지지율 −2 |
| `STRATEGIC_LEAK` | 전략적 언론 유출 | 1 | 10 | — | 즉시 | 0.70 | 1.00 (공개 행위) | 감청한 `SECRET_BARGAIN` 무산, 배신국 신뢰도 −20 ([AI_PROMPT_ENGINEERING.md §5.2](AI_PROMPT_ENGINEERING.md) 카운터 1) |
| `TECH_ACQUISITION` | 산업·군사 기술 획득 | 3 | 25 | \$0.2B | 3턴 | 0.35 | 0.30 | 대상이 보유하고 자국이 연구 중인 프로젝트 진척 +15~25% |
| `CYBER_INTRUSION` | 사이버 침투 | 3 | 20 | \$0.15B | 2턴 | 0.50 | 0.20 | 6턴간 대상 C4ISR 열화: 교전 시 공격측 `ewDisruption` +0.06 ([MILITARY_AND_WARFARE.md §4.2](MILITARY_AND_WARFARE.md)) |
| `INDUSTRIAL_DISRUPTION` | 산업 생산 교란 (인명 피해 없음 규칙) | 4 | 35 | \$0.3B | 2턴 | 0.30 | 0.40 | 대상 지정 전략자원 1종 생산 −15% × 3턴 |
| `POLITICAL_INFLUENCE` | 여론·정치 영향 공작 | 4 | 40 | \$0.3B | 6턴 | 0.25 | 0.45 | 대상 민주국가 선거 판정 $PO$ ±5 (§3.5), 또는 지지율 −4. 선거 창(±6턴)에만 개시 가능 |
| `DECEPTION` | 전략 기만 | 4 | 30 | \$0.2B | 3턴 | 0.45 | 0.20 | 지식 K ≤ 2인 관찰자에게 자국 군사 지표 표시 범위를 ±15% 편향 (§7.3), NPC 전쟁 예측 오판 유도 |
| `COUNTER_INTEL_SWEEP` | 방첩 소탕 (방어) | 1 | 15 | \$0.1B | 3턴 | — | — | 자국 $CI$ +1.0, 매 턴 적 정보망마다 노출 판정 $P_{burn} = 0.10 + 0.05\,(CI - Tier_{att})$ |

### 6.4 성공·탐지 공식

$$P_{success} = \text{clamp}\big(b_s + 0.08\,(Tier_i - CI_j) + 0.004\,N_{i,j} + 0.05\,\mathbb{1}[Tier_i = 5],\ 0.05,\ 0.95\big)$$

$$P_{detect} = \text{clamp}\big(b_d \times (1 + 0.15\,(CI_j - Tier_i)) \times (1 - 0.004\,N_{i,j}) \times (1.8 \text{ if 실패 else } 1.0),\ 0.02,\ 0.95\big)$$

$$P_{attribution \mid detect} = \text{clamp}(0.5 + 0.1\,(CI_j - Tier_i),\ 0.2,\ 0.9)$$

- 판정 난수는 `rng.fork(gameSeed, turn, opId)` 고정 시드. 저장·불러오기로 결과를 바꿀 수 없다.
- 결과 4분면: **성공·미탐지**(최선) / **성공·탐지**(효과 + 블로백) / **실패·미탐지**(비용만 소모) / **실패·탐지**(최악). 탐지되었으나 귀속(attribution)되지 않으면 블로백은 "미상 세력"으로 처리되어 관계도 효과 없음, 피해국 $CI$ 적응만 상승.

### 6.5 블로백 표 (탐지 + 귀속 시)

| 작전 등급 | 해당 작전 | 피해국 $R$ | $Credibility$ | $Infamy$ | 피해국 대응 (NPC 반응 슬롯) | 국내 영향 (민주국가) |
| :--- | :--- | :-: | :-: | :-: | :--- | :--- |
| 경미 | `HUMINT_RECRUIT`, `SIGINT_INTERCEPT`, `BACKCHANNEL_CONTACT` | −8 | −2 | +1 | `EXPEL_DIPLOMATS` 40% | 없음 |
| 중간 | `DISINFORMATION`, `CYBER_INTRUSION`, `DECEPTION` | −15 | −5 | +3 | 표적 제재 30%, 대칭 작전 | 지지율 −2 |
| 중대 | `TECH_ACQUISITION`, `INDUSTRIAL_DISRUPTION` | −25 | −10 | +6 | 포괄 제재 25%, 자원 통제 20% | 지지율 −4, Opposition +3 |
| 심각 | `POLITICAL_INFLUENCE` | −35 | −15 | +10 | 포괄 제재 40%, 동맹 BHI +10 | 지지율 −6, 스캔들 이벤트 |

- 귀속 시 이벤트 플래그 `CovertOpExposed` = true. 피해국과의 관계가 −70 미만이면 [AI_PROMPT_ENGINEERING.md §4.2](AI_PROMPT_ENGINEERING.md)의 블랙스완 트리거 조건이 충족된다.
- 동맹국 대상 작전이 귀속되면 피해 $R$ ×1.5, AlliedMilitaryCommitment −10.
- 정보망 손실: 탐지 시 $N_{i,j}$ −20.

### 6.6 비밀 외교의 탐지 및 감청 전문 게이트

- 비공개 `ENVOY`·`SECRET_BARGAIN`은 관계된 제3국 $o$에게 탐지 판정을 받는다: $P_{notice} = \text{clamp}(0.15 + 0.05\,(Tier_o - CI_{actor}) + 0.003\,N_{o,actor},\ 0.02,\ 0.8)$.
- **배신 전문 게이트**: 플레이어 동맹국의 BHI > 75로 `SECRET_BARGAIN`이 체결되어도, 플레이어가 해당 국가 대상 `SIGINT_INTERCEPT`에 성공했거나 $P_{notice}$ 판정에 성공한 경우에만 `[DIPLOMATIC_DOSSIER]`가 SLM에 주입된다. 감청 실패 시 배신은 후속 사건(참전 보류 등)으로 기습적으로 드러난다 — 첩보 투자의 핵심 동기.

---

## 7. 전장의 안개 (Fog of War) 정보 표시 규약

### 7.1 지식 점수 (Knowledge Score)

관찰국 $i$의 대상국 $j$에 대한 필드 $f$ 지식:

$$K^{score}_{i,j,f} = 12\,Tier_i + 0.4\,N_{i,j} + 10\,\mathbb{1}[\text{대사관}] + Share_{i,j} + Bonus_{op} - Diff_f$$

- $Share_{i,j} = \min(20,\ 0.5 \times \max(0, K^{base}_{ally,j} - K^{base}_{i,j}))$: 방위조약 동맹국 중 최고 지식국의 정보 공유.
- $Bonus_{op}$: `HUMINT_RECRUIT` 성공 후 3턴간 지정 필드 +15.
- $Diff_f$: 필드 난이도.

| 필드 난이도 | $Diff_f$ | 예시 필드 |
| :--- | :-: | :--- |
| 쉬움 | 0 | GDP, 지도자, 체제, 공개 조약, 안정도 대략치 |
| 보통 | 10 | 사단·함대·비행단 수, 국방비, 부채비율 |
| 어려움 | 20 | 준비태세, 보급 수준, 기술 프로젝트, 비축 자원 |
| 매우 어려움 | 30 | BHI, 비밀 조약, NPC 의도, 핵·대량살상무기 프로그램 진척 |

### 7.2 표시 등급

| 등급 | $K^{score}$ | 표시 형식 | 예시 (실제 사단 수 = 120) |
| :-: | :-: | :--- | :--- |
| K0 | < 20 | `???` | "육군 규모: 알 수 없음" |
| K1 | 20–39 | 정성적 3단계 | "육군 규모: 대규모" |
| K2 | 40–59 | ±30% 범위 | "육군: 96 ~ 148 사단" |
| K3 | 60–79 | ±10% 범위 | "육군: 112 ~ 130 사단" |
| K4 | ≥ 80 | 정확값 | "육군: 120 사단" |

### 7.3 범위 생성 규칙 (역추론 방지)

참값이 항상 범위 중앙에 오면 플레이어가 역산할 수 있다. 따라서:

$$[lo, hi] = [v(1 - e \cdot u),\ v(1 + e \cdot (1 - u))] \times \text{scale}, \qquad u = \text{rng.fork}(i, j, f, \lfloor t/3 \rfloor) \in [0.15, 0.85]$$

- $e$ = 등급별 폭 (K2: 0.6, K3: 0.2) — 총 폭이 ±30%/±10%에 해당.
- $u$는 분기(3턴)마다만 재추첨되어 매달 범위가 흔들리지 않는다.
- **기만 (`DECEPTION`)**: 대상이 기만 작전 중이고 관찰자 등급 ≤ K2면 범위 전체를 ±15% 이동 — 참값이 범위 밖에 있을 수 있다. 이 경우 UI는 "출처 신뢰도 C" 배지 표시. K3 이상은 기만 무효.
- NPC도 동일 규칙으로 플레이어를 본다. NPC 전쟁 예측(§2.9)은 범위 중앙값을 사용한다.

---

## 8. Worked Example: KOR 2002년 10~12월 3턴 워크스루

**설정**: 플레이어 = KOR (김대중 정부). 첩보 티어 2 (T25에 승급). 2차 북핵 위기 직전.

| 지표 (T34 시작) | 값 | 비고 |
| :--- | :-: | :--- |
| $R_{KOR,USA}$ / $R_{KOR,CHN}$ / $R_{KOR,JPN}$ | +62 / +48 / +40 | 6월 사건 이후 반미 여론으로 USA 하락 |
| $R_{KOR,PRK}$ / $R_{USA,PRK}$ / $R_{CHN,PRK}$ / $R_{JPN,PRK}$ | −30 / −58 / +52 / −40 | KOR–PRK는 `ARMISTICE` 쌍 |
| KOR 정보망 $N$: PRK / CHN / USA | 35 / 20 / 10 | |
| $D_t$ / $D_{동아시아}$ → $\tilde{D}$ | 0.10 / 0.14 → 0.124 | |
| $G_{동아시아}$ | $0.10 + 0.90 e^{-0.372} = $ **0.72** | `HISTORICAL` 밴드 |

### 8.1 Turn 34 (2002.10)

**NPC 결정 — USA (부시형)**. 가중치: $w_{sec}=0.90$, $w_{pres}=0.92$, $w_{rel}=0.51$, $w_{risk}=0.42$. 앵커 `ANC_2002_10_HEU_CONFRONT` ($s_k = 1.5$, 창 내 ramp 1.0).

| 후보 | $w_{sec}f_{sec}$ | $f_{goal}$ | $w_{rel}f_{rel}$ | $-w_{risk}f_{risk}$ | $-c$ | $G s_k H$ | **$U$** |
| :--- | :-: | :-: | :-: | :-: | :-: | :-: | :-: |
| `SUSPEND_AID`→PRK | 0.36 | 0.60 | −0.08 | −0.08 | −0.05 | +1.08 | **1.83** ✅ |
| `SANCTIONS_COMPREHENSIVE`→PRK | 0.41 | 0.70 | −0.18 | −0.19 | −0.15 | +0.32 | 0.91 (같은 강압 계열, 탈락) |
| `SUMMIT`→KOR (공조 협의) | 0.14 | 0.20 | +0.15 | 0 | −0.05 | 0 | **0.44** ✅ |
| `ENVOY`→PRK (직접 대화) | 0.09 | −0.20 | +0.10 | 0 | −0.02 | −0.54 | −0.57 |

→ USA: 대북 중유 지원 중단 (`PUBLIC`, magnitude 3) + KOR에 정상급 공조 협의 제안.
→ JPN (고이즈미): `DENOUNCE`→PRK ($f_{dom}$ 납치 문제) $U = 0.61$. CHN: 관망 (어떤 후보도 $\theta$ 0.3 미달).

**플레이어 명령**: (1) 비공개 `ENVOY`→PRK (10 PP), (2) `HUMINT_RECRUIT`→PRK, (3) `SIGINT_INTERCEPT`→CHN (티어 2 상한 2건 사용).

**첩보 판정 (6c)**:

| 작전 | $P_{success}$ | 난수 | $P_{detect}$ | 난수 | 결과 |
| :--- | :--- | :-: | :--- | :-: | :--- |
| HUMINT→PRK ($CI_{PRK} = 2 + 1.0 = 3.0$) | $0.45 - 0.08 + 0.14 = 0.51$ | 0.37 | $0.20 \times 1.15 \times 0.86 = 0.198$ | 0.62 | 성공·미탐지: $N$ 35→47 |
| SIGINT→CHN ($CI = 3.5$) | $0.55 - 0.12 + 0.08 = 0.51$ | 0.44 | $0.10 \times 1.225 \times 0.92 = 0.113$ | 0.71 | 성공·미탐지: CHN 의도 태그 공개 |

- 공개된 CHN 의도: `UN_VOTE(반대: 대북 제재)`, `HOST_MULTILATERAL_TALKS(구상)`.
- 비공개 특사의 USA 탐지: $P_{notice} = 0.15 + 0.05 \times (5 - 2) = 0.30$, 난수 0.22 → **USA가 인지**. 다음 턴 USA 반응 슬롯 활성.

**안개 표시 (PRK 핵 프로그램, 매우 어려움)**: $K^{score} = 24 + 18.8 + 5(\text{남북 채널}) + Share\ 14.1 + 15(\text{HUMINT 보너스}) - 30 = 46.9$ → **K2**: "HEU 원심분리기 규모 1,400 ~ 2,600기 추정 (신뢰도 B)".

### 8.2 Turn 35 (2002.11)

**세계 이벤트**: CHN 지도자 교체 (장쩌민 → 후진타오, 개성 벡터 전환). 중유 중단 효과로 $R_{USA,PRK}$ −58 → −66. PRK 상태머신 `BRINKMANSHIP` 진입 → "영변 재가동 선언" (35% 판정 성공, 플래그 예약).

**USA 반응**: KOR 비밀 특사 관측 → $f_{react}$로 `JOINT_STATEMENT` 요구가 아닌 경미한 불만 표시 선택. $R_{USA,KOR}$ −3 (62 → 59), $Gr$ +5. BHI 재계산: $(100 - 80) \times 0.4 + 45 \times 0.3 + 30 \times 0.3 = 30.5$ → 안전 구간.

**플레이어 제안**: 다자회담 공동 주도를 CHN에 제안.

$$Score_{CHN} = 35(0.48) + 25(0.50) + 15\tfrac{62-50}{50} - 20(0.10) + 0 + 10(0.72)(0.40) + 10(0.55) = 16.8 + 12.5 + 3.6 - 2 + 2.9 + 5.5 = \mathbf{39.3} \ge 30$$

→ **수락**. 앵커 `ANC_2003_08_SIX_PARTY`의 ramp가 0.4로 미리 작용한 결과.

USA 참가 판정: $Score_{USA} = 35(0.59) + 25(0.20) + 15\tfrac{58-50}{50} - 20(0.40) + 2.9 + 3.0 - 5(\text{강경파}) = 20.7 + 5 + 2.4 - 8 + 2.9 + 3 - 5 = \mathbf{21.0}$ → $\theta = 30$ 미달이나 역제안 구간(15~30). USA 요구: "IAEA 이사회 대북 결의 지지". 플레이어가 `UN_VOTE` 지지로 응하자 $V$ +0.4 → Score 31.0 → **참가 확정** (T37 개최).

### 8.3 Turn 36 (2002.12)

**PRK**: IAEA 사찰단 추방 (`BRINKMANSHIP` 행동). $R_{USA,PRK}$ −66 → −72 → **`WAR_CRISIS` 진입**.

**USA 전쟁 게이트**:

$$U_{war} = 0.90(0.5) - 0.42(1.6) - 1.2 - 0.8 + 0.72 \times 1.5 \times (-1.0) = 0.45 - 0.67 - 1.2 - 0.8 - 1.08 = \mathbf{-3.30} \ll \theta_{war} = 1.75$$

- $\widehat{Cost}$ 1.2: 이라크 앵커 준비($\Sigma\rho$ 예약) 및 수도권 장사정포 위협으로 인한 동맹 피해 ([MILITARY_AND_WARFARE.md §5.1](MILITARY_AND_WARFARE.md)).
- 앵커 항 음수: 역사적으로 한반도 개전 없음.

→ USA 대신 선택: `UN_RESOLUTION` 회부 검토 → KOR이 T34에 확보한 정보와 같은 CHN 거부 의도를 USA도 감청 → 결의 대신 의장 성명으로 격하. 태세: `THEATER_KOREA` = `ALERT` (괌 폭격기 전진 배치). 다자회담 참여 확정으로 위기 쌍은 개전 유예, 회담 효과 +6 → $R$ −66 으로 위기 이탈.

**블로백**: PRK가 위기 중 `COUNTER_INTEL_SWEEP` 실행 → KOR 정보망 노출 판정 $P_{burn} = 0.10 + 0.05 \times (4.0 - 2) = 0.20$, 난수 0.18 → **노출**. $N$ 47 → 27, $R_{KOR,PRK}$ −8 (경미 등급), `CovertOpExposed` = true. 단 $R = -38 > -70$이므로 블랙스완 미발동.

**분기 갱신**: 다자회담이 역사보다 9개월 앞당겨짐(조기 달성 0.3 가중) → $D_{동아시아}$ 0.14 → 0.19, $G_{동아시아}$ = **0.66** (`HISTORICAL` 밴드 유지, 레일 약화 시작).

**SLM 핸드오프 (T36)**:

```json
{
  "turn": 36,
  "records": [
    {"actor": "PRK", "action": "EXPEL_INSPECTORS", "target": null, "visibility": "PUBLIC", "magnitude": 3, "rationale": ["RETALIATION", "HISTORICAL_TREND"], "leader": "김정일", "quote_seed": "[SEED:P2_HAWK]"},
    {"actor": "USA", "action": "POSTURE_ALERT", "target": "PRK", "visibility": "PUBLIC", "magnitude": 2, "rationale": ["NONPROLIF", "ALLIANCE_DUTY"], "leader": "부시", "quote_seed": "[SEED:P2_HAWK]"},
    {"actor": "CHN", "action": "UN_VOTE_OPPOSE_INTENT", "target": "PRK", "visibility": "INTERCEPTED", "magnitude": 2, "rationale": ["REGIONAL_STABILITY", "PRESTIGE"], "leader": "후진타오", "quote_seed": "[SEED:P3_DIPLOMAT]"}
  ],
  "dossier": null,
  "gravity_band": "HISTORICAL"
}
```

압축 주입: `[WORLD] PRK:EXPEL_INSPECTORS(RETAL) | USA:ALERT>PRK(NONPROLIF) | CHN:UN_OPPOSE*(STABILITY)` (`*` = 감청).

SLM 서술 예시 (`world_news`): *"평양이 영변의 IAEA 감시 장비를 철거하고 사찰단에 출국을 통보했다. 워싱턴은 괌에 전략폭격기를 전진 배치했으나, 국정원 감청망은 베이징이 안보리 제재 결의에 반대 입장을 굳혔다고 전한다. 내년 초 베이징 다자회담만이 남은 출구다."* — 모든 국가·행동은 다이제스트 화이트리스트 안에 있다.

---

## 9. 안티 스노우볼 밸런스 훅

### 9.1 국력 점유율

$$PowerShare_i = 0.5\,\frac{GDP_i}{\sum_{10} GDP} + 0.5\,\frac{MS_i}{\sum_{10} MS}$$

### 9.2 단계별 세력 균형 반응 ([GDD.md §6.1](GDD.md) 확장)

[GDD.md §6.1](GDD.md)·[MILITARY_AND_WARFARE.md §7.1](MILITARY_AND_WARFARE.md)의 "25% 초과 시 포위망"을 그대로 쓰면 2000년 USA(GDP 점유율만 약 44%)가 1턴부터 포위된다. 따라서 **역사 기준선 대비 초과분**으로 판정한다:

$$Excess_i = PowerShare_i - PowerShare^{hist}_i(t), \qquad Threshold^{eff} = -0.002 \times Infamy_i$$

| 단계 | 조건 | 효과 |
| :--- | :--- | :--- |
| ① 경계 | $Excess \ge +2\%p + Threshold^{eff}$ | 인접국 $Threat$ +10, 플레이어 동맹국 BHI +5 |
| ② 헤징 | $Excess \ge +3.5\%p + Threshold^{eff}$ | 대상국과의 `DEFENSE_PACT`·`BASING_RIGHTS` $\theta_d$ +10, NPC 간 상호 `NON_AGGRESSION_PACT` 효용 +0.4 |
| ③ 포위망 | $PowerShare \ge \max(25\%,\ PowerShare^{hist} + 5\%p) + Threshold^{eff}$ | 인접 3개국 이상이 반패권 안보협의체 결성 (아래) |

- **인접**: 같은 전구 클러스터 소속 (USA는 전 클러스터에 인접으로 간주).
- **가입 조건**: $R_{j,i} \le 30$, $Threat_{j,i} \ge 50$, 대상국과 방위조약 없음 (단, BHI > 75인 동맹국은 비밀 `SECRET_BARGAIN`으로 "헤징 가입").
- **협의체 효과**: 회원국 간 정보 공유($Share$), 대상국에 포괄 제재 (커버리지 합산), 회원국 피침 시 방위조약과 같은 참전 의무, 대상국 수락 공식 $Pull = -1$.
- **해산 이력 현상**: 임계값 −4%p 이하가 6턴 연속이거나 회원국–대상국 $R \ge 50$이면 해산.
- 대칭 적용: NPC(예: CHN)가 역사보다 과도하게 성장해도 같은 규칙이 발동한다.

### 9.3 관계도 수확 체감

양의 충격 × $(1 - \max(0,R)/150)$ — +90 동맹을 +100으로 올리는 비용은 +10을 +20으로 올리는 비용의 약 2.5배.

### 9.4 조약 유지비

활성 조약 1건당 월 2 PP. 대규모 조약망은 PP 수입(+20~40)을 잠식해 국내 정치 행동을 제약한다.

### 9.5 첩보 적응

연속 탐지 시 대상의 $Adapt$가 쌓여(+0.25/회, 상한 +1.5) 같은 대상에 반복 공작하면 성공률이 최대 12%p 하락.

### 9.6 악명 (Infamy)

| 원인 | Infamy |
| :--- | :-: |
| 정당한 개전 사유 없는 선전포고 | +20 (UN 승인 시 ×0.5) |
| 점령지 1곳 보유 (월) | +1 |
| 조약 파기 | +5~+8 |
| 첩보 귀속 | +1~+10 |

악명은 $Threat$·포위망 임계·제재 참여 효용을 강화한다. 월 −1 감쇠.

### 9.7 집단 공격 상한 (Anti-Dogpile)

반패권 협의체가 아닌 한, 한 국가를 상대로 동시에 개전하는 NPC는 최대 2개국. 플레이어 안정도 < 30일 때 NPC $f_{opp}$ 보너스는 ×0.5 — "잔혹하되 회복 불가능하지는 않게"([GDD.md §1.2](GDD.md) 잔혹한 대가 원칙과의 균형). 국내 강압 모델에서는 강압 확률 배율을 안정도 25 이하 ×0.5에서 35 이상 ×1.0까지 직선으로 올린다([SIMULATION_FORMULAS.md §10.3](SIMULATION_FORMULAS.md), BALANCE_PLAN B4). 처음에는 안정도 30에서 ×0.5와 ×1.0이 갈리는 경계였으나, 안정도가 조금만 올라도 강압이 두 배가 되는 문제가 있어 직선 구간으로 바꿨다.

---

## 10. Kotlin 참조 시그니처

```kotlin
package com.ironmillennium.core.engine.world

enum class NationId { KOR, USA, CHN, RUS, JPN, DEU, GBR, FRA, IND, BRA, PRK, TWN, PAK, IRQ, IRN, GEO }
enum class Region { EAST_ASIA, EUROPE, MIDDLE_EAST, SOUTH_ASIA, AMERICAS }

data class PersonalityVector(
    val aggression: Double, val riskTolerance: Double, val multilateralism: Double,
    val econPriority: Double, val treatyFidelity: Double, val opportunism: Double, val prestige: Double
)

data class LeaderProfile(
    val nation: NationId, val name: String, val turnRange: IntRange,
    val personality: PersonalityVector, val goals: List<StrategicGoal>, val personaSeed: String
)

data class HistoricalAnchor(
    val id: String, val actors: Set<NationId>, val target: NationId?, val action: ActionKey,
    val window: IntRange, val strength: Double, val region: Region,
    val precondition: (WorldView) -> Boolean
)

data class Treaty(val type: TreatyType, val parties: Set<NationId>, val signedTurn: Int, val expiresTurn: Int?)

data class NpcMemory(
    val grievance: Map<NationId, Double>, val goodwill: Map<NationId, Double>,
    val observed: List<ObservedAction>        // only PUBLIC or detected actions
)

data class CandidateAction(val key: ActionKey, val target: NationId?, val slot: DecisionSlot, val ppCost: Int, val moneyCost: Double)
data class ScoredAction(val action: CandidateAction, val utility: Double, val rationale: List<RationaleTag>)

data class CovertOpResult(val opId: String, val success: Boolean, val detected: Boolean, val attributed: Boolean)
data class ObservedValue(val low: Double, val high: Double, val level: KnowledgeLevel, val confidence: Confidence)
enum class KnowledgeLevel { K0, K1, K2, K3, K4 }

object WorldAiEngine {
    /** Phase 6a–6g. Pure function: same inputs -> same outputs. */
    fun runWorldPhase(world: WorldState, playerOrders: PlayerOrders, gameSeed: Long): WorldPhaseResult

    internal fun perceive(observer: NationId, world: WorldState): WorldView           // fog applied (§7)
    internal fun gravity(region: Region, world: WorldState): Double                     // §3.3
    internal fun candidates(n: NationId, view: WorldView): List<CandidateAction>
    internal fun utility(n: NationId, a: CandidateAction, view: WorldView, g: Double, rng: DeterministicRng): ScoredAction
    internal fun select(scored: List<ScoredAction>, budget: Budget): List<ScoredAction>  // sort by (utility desc, key asc)
    internal fun warGate(n: NationId, target: NationId, view: WorldView, g: Double): Boolean
}

object DiplomacyResolver {
    fun acceptanceScore(responder: NationId, proposer: NationId, deal: CandidateAction, view: WorldView, g: Double): Double
    fun resolveCallToArms(ally: NationId, war: WarState, view: WorldView): AllianceResponse
    fun voteUnsc(resolution: UnResolution, world: WorldState): VoteOutcome
}

object IntelResolver {
    fun resolveOp(op: IntelligenceOperation, world: WorldState, rng: DeterministicRng): CovertOpResult
    fun knowledge(observer: NationId, target: NationId, field: IntelField, world: WorldState): KnowledgeLevel
    fun observe(observer: NationId, target: NationId, field: IntelField, trueValue: Double, turn: Int, seed: Long): ObservedValue
}

/** SplitMix64-based; fork() derives an independent stream from (seed, keys). */
class DeterministicRng(private val seed: Long) {
    fun fork(vararg keys: Long): DeterministicRng
    fun nextDouble(): Double
}
```

---

## 11. 성능 예산, 검증 기준 및 기존 문서 정합성 노트

### 11.1 성능 예산

| 항목 | 예산 | 근거 |
| :--- | :-: | :--- |
| 9개국 결정 (6b) | < 2 ms | 약 6,500회 스칼라 평가, 할당 없는 배열 연산 |
| 전쟁 예측 (`resolveFullCombatCycle`) | < 0.5 ms | 국가당 최대 2회 × 9 |
| 첩보·안개 (6c, UI 조회) | < 0.5 ms | 필드별 O(1) |
| 메모리 | < 200 KB | 16×16 관계 행렬, 메모리 링버퍼(국가당 24건) |

### 11.2 헤드리스 검증 기준 (몬테카를로 1,000 시드, 수동 플레이어)

| 지표 | 목표 |
| :--- | :-: |
| 이라크전 발생 (T38–41) | ≥ 85% |
| 6자회담 형태 다자회담 개최 (T40–44) | ≥ 70% |
| 러시아–조지아 전쟁 (T103–105) | 60~80% |
| 주요국 간 직접 전쟁 (120턴 내) | ≤ 5% |
| 제4막 적대 행동 빈도 / 제1막 | 2.5~3.5배 |
| 동일 시드 재실행 결과 일치 | 100% (바이트 단위 상태 해시) |

공격적 플레이어 스크립트(매 턴 군비 확대·선제전) 기준: 60턴 내 포위망 ③단계 발동 ≥ 70%.

### 11.3 기존 문서 정합성 노트 (본 문서에서 수정하지 않음)

| # | 대상 | 내용 | 권고 |
| :-: | :--- | :--- | :--- |
| 1 | [GDD.md §6.1](GDD.md), [MILITARY_AND_WARFARE.md §7.1](MILITARY_AND_WARFARE.md) | 25% 포위망 규칙은 2000년 USA에 즉시 발동됨 | §9.2의 역사 기준선 초과분 규칙으로 문구 갱신 |
| 2 | [GDD.md §3.6](GDD.md) | "−70 이하 불가피한 전쟁"이 KOR–PRK 초기값(−75, [DATA_SCHEMA.md §5](DATA_SCHEMA.md))과 충돌 | §2.9 `WAR_CRISIS`/`ARMISTICE` 예외 규칙 반영 |
| 3 | [GDD.md §4](GDD.md), [SIMULATION_FORMULAS.md §8.1](SIMULATION_FORMULAS.md) | 러시아–조지아 전쟁이 Turn 92로 표기 (실제 2008.08 = Turn 104) | Turn 104로 통일. 본 문서 앵커는 103–105 사용 |
| 4 | [DATA_SCHEMA.md §4](DATA_SCHEMA.md) | NPC 상태·조약·신뢰도·정보망·지식 수준 필드 부재, `IntelligenceOperation.riskLevel`이 자유 문자열 | `WorldState`, `Treaty`, `IntelNetwork` 스키마 추가 및 `operation_type`을 §6.3 ID enum으로 제한 |
| 5 | [AI_PROMPT_ENGINEERING.md §5.1](AI_PROMPT_ENGINEERING.md) | BHI 입력값의 단위 미정의 | §5.7의 0~100 정규화 정의 채택 |
| 6 | `turn_report_v2.gbnf` | 지도자 발언 전용 필드 없음 | 필요 시 선택적 `leader_quotes` 필드 추가 검토 (토큰 예산 재검증 필요) |
