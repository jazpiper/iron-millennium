# Iron Millennium — 시뮬레이션 수학 공식 및 밸런스 명세서 (Simulation Formulas & Balance Specification)

> **문서 버전**: v2.0.0 (Core Engine Math & Bounded Simulation Overhaul)  
> **엔진 타겟**: Android Native Kotlin (`:core:engine`), 100% 로컬 결정론적 연산  
> **세션 스코프**: 120턴 완결형 (2000년 1월 1일 ~ 2009년 12월 31일, 1턴 = 1개월)  
> **적용 규칙**: LLM 환각(Hallucination) 배제, 고정소수점/클램핑 방어, LLM 비의존 저지연 순수 함수 결정론  
> **상위 연계**: `docs/GDD.md`, `docs/MILITARY_AND_WARFARE.md`, `docs/DATA_SCHEMA.md`

---

## 목차 (Table of Contents)
1. [설계 원칙 및 시뮬레이션 프레임워크](#1-설계-원칙-및-시뮬레이션-프레임워크)
2. [거시 경제 및 재정 시뮬레이션 수식 (Macroeconomics & Fiscal)](#2-거시-경제-및-재정-시뮬레이션-수식)
3. [전략 자원 생산, 비축 및 결손 동학 (Strategic Resources & Logistics)](#3-전략-자원-생산-비축-및-결손-동학)
4. [군사 편제 유지비 및 란체스터 전투 판정 (Military Maintenance & Combat)](#4-군사-편제-유지비-및-란체스터-전투-판정)
5. [국내 정치 및 사회 안정도 동학 (Domestic Politics & Stability)](#5-국내-정치-및-사회-안정도-동학)
6. [양자 외교 및 국제 정세 함수 (Diplomatic Relations Dynamics)](#6-양자-외교-및-국제-정세-함수)
7. [Kotlin 시뮬레이션 엔진 참조 구현 (Kotlin Engine Reference)](#7-kotlin-시뮬레이션-엔진-참조-구현)
8. [120턴 4막 밸런스 튜닝 및 초기 국가 매트릭스 (120-Turn Calibration Spec)](#8-120턴-4막-밸런스-튜닝-및-초기-국가-매트릭스)
9. [결론 및 엔진 구현 체크리스트](#9-결론-및-엔진-구현-체크리스트)
10. [외부 위협 및 억지력 모델 (External Pressure & Deterrence)](#10-외부-위협-및-억지력-모델-external-pressure--deterrence)

---

## 1. 설계 원칙 및 시뮬레이션 프레임워크

### 1.1 하이브리드 결정론 (Deterministic Engine Principle)
- **수치 무결성**: 자원 수급, 세수, GDP 성장, 전투 피해 및 사상자, 지지율, 외교 관계도는 **100% Kotlin 순수 함수(Pure Functions)**로 연산된다.
- **AI 격리**: 온디바이스 SLM(Gemma 4 E2B / Qwen 2.5 0.5B)은 엔진이 계산한 `NationState` 스냅샷을 읽고 오직 상황 브리핑, 배신 전문, 이벤트 대화 서술만 수행하며, 수치를 직접 변경하지 못한다.
- **멱등성과 재현성**: 동일한 시드(Seed)와 플레이어 명령 입력 시 120턴 동안 동일한 상태 궤적을 보장한다.

### 1.2 수치 연산 및 클램핑 규약 (Numerical Sanity & Invariants)
모든 부동소수점 연산은 부동소수점 오차 누적을 방지하고 불가능한 상태(Division by Zero, NaN, 무한 복리 발산)를 원천 차단하기 위해 엄격한 불변식을 적용한다.

| 지표 | 내부 저장 타입 | 허용 범위 (Bounds) | 오버플로/결손 처리 규약 |
| :--- | :--- | :--- | :--- |
| **안정도 (`stability`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **지지율 (`public_opinion`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **보급 수준 (`supply_level`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **양자 관계도 (`relations`)** | `Int` | `[-100, 100]` | `coerceIn(-100, 100)` |
| **전략 자원 비축량 (`stockpile`)**| `Double` | `[0.0, 2,000,000.0]` | 결손 시 0.0 고정 후 결손율 $\theta_r$ 산출 |
| **국고 잔고 (`money`)** | `Double` | `[-100T, 1,000T]` | 마이너스 진입 시 국채 전환, $Debt/GDP > 1.6$ 시 부도 카운트다운 |
| **월간 GDP 성장률 (`gdp_growth`)**| `Double` | `[-0.015, 0.008]` | **수용량 제한 로지스틱 감쇄, 월간 [-1.5%, +0.8%] 클램핑** |
| **인플레이션율 (`inflation`)** | `Double` | `[-0.05, 0.30]` | 연간 -5.0% ~ 30.0% 한계치 방어 |
| **실업률 (`unemployment`)** | `Double` | `[1.5, 35.0]` (퍼센트 단위) | 국가별 자연실업률 `naturalUnemployment`(= 초기 실업률) 기준 1.5% ~ 35.0% 클램핑 |
| **휴전 압력 점수 (`APS`)** | `Double` | `[0.0, 100.0]` | Reaching 100.0 forces UN Armistice, 월간 축적 $\le 5.0$ 제한 |

### 1.3 월간 틱(Monthly Tick) 실행 파이프라인
매 턴(1개월)은 다음 7단계 순서로 엄격히 순차 실행된다:

```mermaid
flowchart TD
    A[Turn Start: Month t] --> B[Phase 1: 전략자원 생산, 비축 감가상각 및 유지비 소모]
    B --> C[Phase 2: 거시경제 갱신 - 로지스틱 GDP, 오쿤 실업률, 필립스 물가, 세수]
    C --> D[Phase 3: 국정 운영 집중 Policy Focus 1차 지수 평활 지연 효과 반영]
    D --> E[Phase 4: 전역 군사 보급선 감쇄 및 정규화 란체스터 전투 해결]
    E --> F[Phase 5: 국내 정치 지지율, 안정도 및 사회 위기 머신 파업/폭동]
    F --> G[Phase 6: 외교 관계도 자연 표류, 조약 정산 및 APS 휴전 압력 갱신]
    G --> H[Phase 7: 승리/패배 조건 검증 및 Turn Snapshot 직렬화]
    H --> I[SLM Geopolitical Game Master 큐 전달 <400 Tokens]
```

---

## 2. 거시 경제 및 재정 시뮬레이션 수식

### 2.1 용량 제한 로지스틱 월간 GDP 성장 동학 (Capacity-Bounded Logistic GDP Growth)
기존 가산형 모델에서 발생하던 월 2.5% compounding 발산(120턴 후 19.3배 폭증)을 완전히 박멸하고, 현실적인 경제 규모 수렴(중국 10년 2.6배, 선진국 1.2~1.4배)을 구현하기 위해 **잠재 GDP 수용량(Potential GDP Capacity) 감쇄 로지스틱 수식**을 적용한다.

#### (1) 월간 유효 GDP 성장률 $g_{m, t}$ 공식
$$g_{m, t} = \text{clamp}\left( g_{base\_monthly} + \Delta g_{R\&D} + \Delta g_{Stability} + \Delta g_{Trade} + \Delta g_{manpower} - \Delta g_{Shock}, -0.015, 0.008 \right)$$

1. **잠재 수용량 감쇄 기본 성장률 ($g_{base\_monthly}$)**:
   $$\text{CapacityRatio}_t = \min\left(1.5, \frac{\text{GDP}_{t-1}}{\max(1.0, \text{PotentialGDP}_t)}\right)$$
   $$\text{Dampening}_t = \max\left(0.20, 1.0 - 0.50 \times \max(0.0, \text{CapacityRatio}_t - 0.80)\right)$$
   $$g_{base\_monthly} = \left(\frac{g_{base}}{12}\right) \times \text{Dampening}_t$$
   - $g_{base}$: 국가별 고유 기본 잠재성장률 ($0.015 \sim 0.080$).
   - 경제 규모가 잠재 상한의 80%를 초과할수록 자본 수확 체감에 의해 기본 성장이 둔화된다(CapacityRatio 상한 1.5에서 0.65배).
   - **잠재 GDP**(BALANCE_PLAN B3): 시작값은 $\text{PotentialGDP}_0 = 1.0 \times \text{GDP}_0$(`POTENTIAL_GDP_START_MULTIPLIER`)이고, 매달 $\text{PotentialGDP} \leftarrow \text{PotentialGDP} \times (1 + g_{base}/12)$로 구조 성장률만큼만 자란다. 시작부터 Dampening이 0.9이고, 기술·프로젝트 보너스로 GDP가 잠재치를 앞지르면 기본 성장이 더 깎인다. 추세 성장 안의 효과라 여론의 성장 서프라이즈에는 잡히지 않는다(예전 2.5배 시작값에서는 감쇄가 사실상 걸리지 않았다).

2. **기술 연구 기여도 ($\Delta g_{R\&D}$)**:
   $$\Delta g_{R\&D} = 0.0003 \times (\text{TechTier} - \text{StartTechTier})$$
   - 시작 티어는 $g_{base}$에 이미 들어 있으므로 시작 이후 올린 티어만 센다. `startTechTier`는 국가 데이터의 티어와 시작 기술의 최고 티어 중 큰 값이며 저장 파일에 함께 저장된다(없는 옛 저장은 국가 기본값).

3. **사회 안정도 기여도 ($\Delta g_{Stability}$)**:
   $$\Delta g_{Stability} = 0.0015 \times \left( \frac{\text{Stability}_t - 69.0}{40.0} \right) \quad (\text{범위: } [-0.0026, +0.0012])$$
   - 중심은 평시 평형점 `OPINION_NEUTRAL` = 69(§5.1)다. 평시 GDP에는 안정도 보너스가 붙지 않는다(BALANCE_PLAN B1).

4. **무역수지 기여도 ($\Delta g_{Trade}$)**:
   $$\text{TradeRatio}_t = \frac{\text{TradeBalance}_t}{\max(1.0, \text{MonthlyGDP}_{t-1})}$$
   $$\Delta g_{Trade} = 0.0008 \times \text{clamp}(\text{TradeRatio}_t, -0.50, 0.50)$$

5. **청년 노동력 유출 잠식 ("총과 버터" 딜레마, $\Delta g_{manpower}$)**:
   $$\Delta g_{manpower} = -0.00015 \times \left( \frac{\text{TotalActiveTroops}_t}{100,000} \right)$$
   - 현역 군인 10만 명 증원 시마다 민간 생산 인구 감소로 연간 $-0.15\%$p의 성장률 손실이 영구 부과된다.

6. **돌발 경제 충격 ($\Delta g_{Shock}$)**: 세계 충격의 월간 성장 감소분과 무역수지 손실은 국가별 무역 의존도 $E$(`tradeExposure`)를 곱한다.
   - 닷컴 붕괴(턴 6~14) $0.002E$, 9·11(턴 21) $0.003E$, 서브프라임(턴 85~95) $0.002E$, 리먼 금융위기(턴 105~113) $0.012E$(`SHOCK_GFC_MONTHLY`), G20 부양(턴 112~113) $-0.003E$. 경제 강압(§10.3)의 $0.002$는 세계 충격이 아니라서 곱하지 않는다.
   - 같은 구간의 무역수지 손실(닷컴·원자재·서브프라임·금융위기의 월 GDP 대비 비율)도 $E$를 곱한다. 석유 충격은 $E$ 대신 수입 제한(§3.2)으로 작동한다.
   - $E = \text{clamp}\left(\sqrt{\text{2008 무역 개방도}/0.6},\ 0.5,\ 1.3\right)$(개방도 = 수출입/GDP, 세계은행 근사치, 0.6은 10개국 중앙값 근처). 제곱근을 써서 개방도가 낮은 미국·일본도 금융 경로로 위기를 맞게 했다. 국가 파일 `economy.trade_exposure`에 둔다(없으면 1.0).

     | KOR | DEU | GBR | CHN | FRA | RUS | IND | JPN | USA | BRA |
     | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
     | 개방도 107% → **1.30** | 88% → **1.21** | 59% → **0.99** | 58% → **0.98** | 56% → **0.97** | 53% → **0.94** | 53% → **0.94** | 35% → **0.76** | 30% → **0.71** | 27% → **0.67** |
   - **난이도(BALANCE_PLAN §7 T4).** 위 식의 $E$ 자리에는 $E \times$ `shockMul`(쉬움 0.7, 보통 1.0, 어려움 1.3)이 들어간다. 아래 시드 배율이 있으면 셋을 곱한다. 충격 크기 $= E \times \text{shockMul} \times U$이고, 금융위기에는 $U$가 없다. 금융위기의 `shockMul`은 1.15에서 자른다(어려움 1.3 → 1.15). 보통에서 이미 붕괴 직전까지 가도록 맞춘 저점이라, 1.3배면 RUS가 10판 중 5판 붕괴했다(BALANCE_PLAN §7 통합 후 조정).
   - **시드 변동(BALANCE_PLAN §7 T3, 세션만 해당).** 세션은 게임 시드를 넘기고, 엔진 단독 실행(시드 없음)에는 아래 두 항이 없다.
     - 금융위기를 뺀 세계 충격(닷컴·9·11·원자재·서브프라임)의 크기에 판마다 $U(0.9,\ 1.1)$ 배율을 곱한다(`SHOCK_MAGNITUDE_JITTER`). 날짜는 그대로다.
     - 경기 순환 $c_t$(연율): 국가별 AR(1), $c_t = 0.9\,c_{t-1} + \varepsilon_t$, 정상 표준편차 1.0pp(`BUSINESS_CYCLE_SD_ANNUAL`). 저장 상태 없이 (시드, 국가, 턴) 난수로 최근 36개월을 합해 계산한다. 실제 성장에만 $+c_t/12$로 들어가고 추세 성장에는 없으므로 §2.3의 성장 서프라이즈가 된다. 금융위기 구간(턴 105~113)에는 0이다.

#### (2) 명목 GDP 갱신
$$\text{GDP}_t = \text{GDP}_{t-1} \times (1.0 + g_{m, t})$$
$$\text{MonthlyGDP}_t = \frac{\text{GDP}_t}{12}$$

---

### 2.2 세수 및 재정 수지 (Tax Revenue & Fiscal Balance)

#### (1) 월간 조세 수입 공식
$$R_{tax, t} = \text{MonthlyGDP}_t \times \tau_{eff} \times (1.0 - \text{EvasionRate}_t)$$

- **유효 법정세율 ($\tau_{eff}$)**: 기준 법정세율 $\tau_{base} \in [0.15, 0.35]$.
- **탈세 및 징세 누수율 ($\text{EvasionRate}_t$)**:
  $$\text{EvasionRate}_t = \text{clamp}\left( 0.08 + 0.15 \times \left(1.0 - \frac{\text{Stability}_t}{100.0}\right) + 0.05 \times \text{CorruptionTier}, 0.05, 0.50 \right)$$
  - 안정도가 0%로 추락하면 탈세율이 50%까지 치솟아 세수의 절반이 증발한다.

#### (2) 국가 채무 및 비선형 가산금리 (Sovereign Debt & Debt Service)
누적 국가 채무 $\text{Debt}_t$에 대한 월간 이자 비용 $Expense_{interest, t}$:

$$\text{DebtRatio}_t = \frac{\text{Debt}_{t-1}}{\text{GDP}_{t-1}}$$

국채 연이율 $r_{debt, t}$:
$$r_{debt, t} = r_{sovereign\_base} + \text{CreditSpread}(\text{DebtRatio}_t)$$

$$\text{CreditSpread}(x) = 
\begin{cases} 
0.0 & \text{if } x \le 0.60 \\
0.03 \times (x - 0.60) & \text{if } 0.60 < x \le 1.00 \\
\min\left(0.18,\ 0.012 + 0.10 \times (\min(3.0, x - 1.00))^2\right) & \text{if } x > 1.00 \quad (\text{비선형 가산금리 폭등})
\end{cases}$$

- 초과분 $(x - 1.00)$은 3.0에서, 가산금리는 0.18에서 상한을 건다. $r_{sovereign\_base} = 0.035$.

월간 이자 상환액:
$$Expense_{interest, t} = \text{Debt}_{t-1} \times \frac{r_{debt, t}}{12}$$

- **국가 부도(Default) 트리거** (엔진·`verify_game_balance.py` 공통 구현):
  - $\text{DebtRatio}_t > 1.60$ 이고 국고 잔고 $Money_t \le 0$ 이면 같은 턴에 즉시 채무 재조정이 발동한다.
  - 효과: 부채 $35\%$ 탕감($\text{Debt} \leftarrow 0.65 \times \text{Debt}$), 안정도 $-15$ (하한 10), 지지율 $-20$ (하한 10). 카운트다운이나 선택지는 없다.
- **연구비 결제**: 기술 프로젝트의 자금 비용은 R&D 예산 항목($Expense_{R\&D}$, 세수 × R&D 비중)에서 먼저 쓰고, 그 항목을 넘는 초과분(`researchOverflow`, 예: 가속 연구)만 추가 지출로 더한다. 연구에 필요한 자원이 비축보다 모자라면 부족분을 같은 $\text{UnitCost}_r$로 사서 `researchImportExpense`로 지출에 더한다.
- 적자는 국고 잔고로 먼저 메우고, 잔고로 못 메운 나머지만 채무로 넘어간다(필립스 곡선의 $\text{DeficitRatio}$는 이 채무 전환분만 쓴다).

---

### 2.3 오쿤의 법칙 및 수정 필립스 곡선 (Okun's Law & Phillips Curve)

#### (1) 성장 서프라이즈 오쿤의 법칙 (Okun's Law on the Growth Surprise)
실업률은 실제 성장과 추세 성장의 차이(성장 서프라이즈)에만 반응하고, 연 0.30의 속도로 자연실업률에 돌아간다(BALANCE_PLAN B1). 예전 식은 격차를 $g_{base}$ 기준으로 재서 안정도·기술·프로젝트 보너스가 늘 격차로 잡혔고, 평균 회귀 0.05(반감기 약 14년)로는 실업률이 하한 1.5%까지 내려갔다.

$$\Delta Unemployment_t = -0.35 \times \text{Surprise}_t - 0.30 \times (\text{Unemployment}_{t-1} - U^*)$$

$$\text{Surprise}_t = 12 \times (g_{m, t} - g^{trend}_{m, t}) \quad (\text{연율, \%p})$$

- $g^{trend}_{m, t}$는 같은 달의 성장률 식(§2.1)을 충격 $\Delta g_{Shock}$·석유 결손 페널티 없이, 무역 항은 `baseTradeBalanceMonthly + bonusTradeMonthly`로 다시 계산한 값이다. 같은 클램프를 쓰므로 평시에는 서프라이즈가 0이고, 성장 상한에 붙은 중국도 평시에 음수가 되지 않는다. 안정도·기술·프로젝트 보너스는 추세 안에 있어 실업과 여론에 다시 잡히지 않는다(코드: `IronMillenniumEngine.step`의 `gTrendMonthly`, `UNEMPLOYMENT_MEAN_REVERSION`).
- $U^*$ = 국가별 `naturalUnemployment` $=$ 초기 실업률 (퍼센트 단위, 한국 4.1%). 시작부터 실업 항이 여론을 끌어내리지 않게 한다(BALANCE_PLAN B2). 실업률은 코드에서 퍼센트 단위(예: 3.5)로 다루며 아래 식의 $0.015 \sim 0.35$는 $1.5 \sim 35.0$에 해당한다.
- 월간 실업률 갱신:
  $$\text{Unemployment}_t = \text{clamp}\left( \text{Unemployment}_{t-1} + \frac{\Delta Unemployment_t}{12}, 0.015, 0.35 \right)$$

#### (2) 수정 필립스 곡선 물가 동학 (Modified Phillips Curve)
$$\pi_t = \text{clamp}\left( \pi_{expected} - 0.25 \times (\text{Unemployment}_t - U^*) + \text{FiscalPush}_t + 0.04 \times \max(\text{OilDeficitRatio}_t, \text{OilShockFactor}_t), -0.05, 0.30 \right)$$

$$\text{FiscalPush}_t = \min(0.04,\ 0.15 \times \text{DeficitRatio}_t)$$

- $U^*$는 국가별 `naturalUnemployment`다. $\pi_{expected} = 0.025$.
- 재정 압력 상한 4%p(`FISCAL_PUSH_CAP`, BALANCE_PLAN B1). 상한이 없으면 국고가 바닥난 약한 재정 국가(RUS·BRA·IND)에서 물가가 15%p 오르고 여론이 월 −12까지 떨어져 정권이 무너졌다.
- $\text{DeficitRatio}_t = \min\left(1.0, \frac{\text{국고로 못 메워 채무로 넘어간 적자}}{\text{MonthlyGDP}_t}\right)$ (국고 잔고로 메운 적자와 흑자 달은 0)
- $\text{OilDeficitRatio}_t = \theta_{oil}$ (§3.3, 비축이 바닥나 생긴 석유 결손율). $\text{OilShockFactor}_t$는 시나리오 일정의 외부 충격 상수로, 턴 21은 0.25, 턴 38~55는 0.35, 턴 75~85는 0.50, 턴 104는 0.20이고 그 외는 0이다.
- 인플레이션율은 연 $-5.0\% \sim 30.0\%$ 사이로 관리된다.

### 2.4 연장 구간(T121~) 거시 경제 (EXTENDED_RULE_PLAN §3.2)

막 충격 일정은 T113에서 끝난다. T121부터는 아래 규칙이 성장 식(§2.1)과 서프라이즈(§2.3)를 바꾼다. T1~120은 그대로다.

- **잠재 GDP 재기준.** T121 첫 달에 `potentialGdp = gdp`로 맞춘다. 캠페인 추세(예: KOR 5.2%)로 자란 잠재 GDP와 실제 GDP의 격차(KOR 약 19%)를 연장 구간으로 가져가지 않는다.
- **추세 수렴.** $g^{trend}_t = g^* + (g_{base} - g^*)\,e^{-(t-121)/240}$, $g^* = \min(g_{base},\ 1.5\%)$(`EXT_TREND_STEADY_ANNUAL`, `EXT_TREND_CONVERGENCE_TURNS`). CHN 7.8% → 2020년대 평균 약 4.5% → T600 약 2.4%. JPN(1.4%)처럼 이미 낮은 국가는 그대로다. 성장 식의 $g_{base}$ 자리와 잠재 GDP 성장률이 모두 $g^{trend}_t$다.
- **산출 갭 복원.** 실제 성장에 $-\kappa/12 \cdot \ln(\text{GDP}/\text{Potential})$를 더한다($\kappa = 1.5$/년, `EXT_GAP_CORRECTION_ANNUAL`). 기술·프로젝트·티어 보너스(합계 최대 약 5.7%p/년)는 영구 성장률이 아니라 약 $B/\kappa$만큼의 수준 효과가 된다. 이 항이 없을 때는 보너스가 캐퍼시티 감쇠 하한(0.65)을 넘어 USA가 T360까지 연 7~9%로 자랐다($13T → $58T).
- **서프라이즈 기준.** 연장 구간의 $g^{trend}_{m,t}$는 잠재 성장 $g^{trend}_t/12$다. 서프라이즈의 누적은 $\ln(\text{GDP}/\text{Potential})$의 변화와 같아 유계이고, 오래가는 손실(석유 결손 등)은 처음 몇 달만 서프라이즈로 잡힌 뒤 낮아진 수준으로 남는다. 충격 뒤 반등은 양의 서프라이즈라 실업과 여론도 회복한다.
- **확률형 충격(`ExtendedMacroShocks`).** 2010년부터 매년 (게임 시드, 종류, 국가, 연도) 난수로 세 가지를 굴린다. 저장 상태가 필요 없고 엔진 단독 실행은 고정 시드(`EXTERNAL_PRESSURE_SEED`)를 쓴다. 시작 달은 그해 1~12월 중 하나, 기간은 최대 12개월이다.

  | 종류 | 연 확률 | 기간 | 크기 | 배율 |
  | :--- | :---: | :---: | :---: | :--- |
  | 세계 침체 (게임 내 모든 국가 공통) | 0.15 | 6~12개월 | 월 성장 −0.007 ~ −0.014, 무역 손실 = 크기 × 금융위기 비율(1.27) | $E \times$ `shockMul` |
  | 국가 침체 | 0.15 | 4~9개월 | 월 성장 −0.006 ~ −0.012 | `shockMul`만 |
  | 원자재(석유) 충격 | 0.08 | 6~12개월 | `oilShockFactor` 0.25 ~ 0.50, 무역 손실 원자재 충격과 같음 | 무역 손실만 $E \times$ `shockMul` |

  T3 경기 순환($c_t$)은 연장 구간에도 그대로 돈다.

---

## 3. 전략 자원 생산, 비축 및 결손 동학 (Strategic Resources & Logistics)

본 명세서는 기존 문서에서 완전히 누락되었던 **자원 생산 함수(Production Function)**와 **비축량 감가상각 및 보관 비용(Storage Cost)**을 명시적으로 수식화한다.

### 3.1 4대 전략 자원 월간 생산 방정식
자원 $r \in \{\text{steel}, \text{oil}, \text{rare\_earth}, \text{electronics}\}$의 월간 생산량 $\text{Production}_{r, t}$:

$$\text{Production}_{r, t} = BaseProd_r$$

엔진은 국가별 `baseProduction` 값을 그대로 쓰며 인프라·산업 티어·파업 승수는 적용하지 않는다(이전 문서의 $(1+0.08\,Infra)(1+0.05\,IndustrialTier)(1-0.3\,Strike)$ 승수는 구현되지 않아 폐기).

| 자원 | 기본 생산량 ($BaseProd_r$) 기준 | 주요 생산국 | 용도 |
| :--- | :--- | :--- | :--- |
| **석유 (`oil`)** | `oil_self_sufficiency` × T1 석유 수요(민간 $0.12 \times$ 월 GDP(10억 달러) + 부대 유지비). 2000년 생산/소비 비율: RUS 2.50, GBR 1.55, CHN 0.70, BRA 0.62, USA 0.40, IND 0.33, DEU 0.04, FRA 0.02, KOR·JPN 0 | 산유국 편중 | 군 기동, 물류 운송, 산업 연료 |
| **철강 (`steel`)** | 중국 110, 미국 60, 한국 45, 독일 40, 러시아 50 | 중공업 선진국 | 무기 생산, 전차/함정 건조, 인프라 |
| **희토류 (`rare_earth`)** | 중국 95, 미국 15, 러시아 20, 한국 0, 독일 0 | 중국 독점적 우위 | 정밀 유도무기, 스텔스, 반도체 R&D |
| **전자부품 (`electronics`)**| 미국 90, 일본 85, 한국 75, 독일 60, 중국 40 | 첨단 IT 제조국 | C4ISR, 사이버전, 미사일 유도장치 |

### 3.2 월간 자원 소비량 및 비축량 방정식
$$\text{Supply}_{r, t} = \text{Production}_{r, t} + \text{Imports}_{r, t}$$
$$\text{Demand}_{r, t} = \text{CivilianUse}_{r, t} + \text{MilitaryMaintenance}_{r, t} + \text{ProcurementUse}_{r, t} + \text{Exports}_{r, t}$$
$$\text{NetResource}_{r, t} = \text{Supply}_{r, t} - \text{Demand}_{r, t}$$

- **민간 경제 자원 소모량**:
  - $\text{CivilianUse}_{steel} = 0.08 \times \text{IndustrialTier} \times (\text{MonthlyGDP}_t / 10^9)$
  - $\text{CivilianUse}_{oil} = 0.12 \times (\text{MonthlyGDP}_t / 10^9)$
  - $\text{CivilianUse}_{rare\_earth} = 0.02 \times \text{TechTier} \times (\text{MonthlyGDP}_t / 10^9)$
  - $\text{CivilianUse}_{electronics} = 0.06 \times \text{TechTier} \times (\text{MonthlyGDP}_t / 10^9)$

#### 비축량 갱신 및 감가상각 (Depreciation & Carrying Cost)
무제한 사재기를 방지하기 위해 비축량 상한 $2,000,000$과 월 $0.5\%$의 자연 감가상각 및 보관 비용을 부과한다:

$$\text{Stockpile}_{r, t} = \text{clamp}\left( \text{Stockpile}_{r, t-1} \times (1.0 - 0.005) + \text{NetResource}_{r, t}, 0.0, 2,000,000.0 \right)$$

월간 전략 비축 보관 비용:
$$Expense_{storage, t} = \sum_{r} \left( 0.005 \times \text{Stockpile}_{r, t} \times \text{UnitCost}_r \right)$$
- $\text{UnitCost}$: 석유 \$1,200, 철강 \$800, 희토류 \$5,000, 전자 \$3,500.
- 정책 수입량(석유·철강)은 같은 $\text{UnitCost}$로 매달 국고에서 지출한다: $Expense_{import, t} = \sum_r \text{Imports}_{r, t} \times \text{UnitCost}_r$.
- **석유 충격 수입 제한**(BALANCE_PLAN B3): 실제로 들어오는 석유 수입은 $\text{Imports}_{oil} = \text{OilImportTarget} \times (1 - 0.2 \times \text{OilShockFactor}_t)$(`OIL_SHOCK_IMPORT_CUT` 0.2)이고, 들어온 양만 지출한다. 계획의 0.5와 0.3에서는 검증 기준 군국주의 런(고정 수입 150)의 10년 GDP 배수가 0.96·0.99배로 A3(≥ 1.0배)을 깼다.
- **기본 수입 계획**(BALANCE_PLAN T1, `DefaultPolicy.withDemandImports`): 플레이어가 수입량을 직접 정하기 전까지 세션은 매 턴 엔진 스텝 직전에 석유·철강 수입량을 다시 잡는다.
  - 석유: $\text{OilImportTarget} = \max\left(0,\ D_{oil} - \text{Production}_{oil} + \frac{0.5 \cdot D_{oil} - \text{Stockpile}_{oil}}{12}\right)$. $D_{oil}$은 엔진과 같은 수요(민간 $0.12 \times$ 월 GDP(10억 달러) + 부대 유지비, 전시 ×1.8)다. 비축 목표는 수요의 0.5개월치(`OIL_COVER_MONTHS`)이고, 목표와의 차이를 12개월(`OIL_REFILL_MONTHS`)에 걸쳐 메운다.
  - 시작 비축은 이 식으로 목표까지 줄어든다. KOR(약 12개월치)은 약 3년, 비축이 큰 USA는 약 7년이 걸린다. 그 뒤 석유 충격 달에는 수입이 7~10% 덜 들어와 비축이 먼저 바닥나고 $\theta_{oil}$이 0.06 안팎으로 뜬다. 충격이 끝나면 차이를 다시 메우므로 평시 결손은 없고, 수요가 GDP와 함께 늘어도 수입이 따라간다.
  - 철강: $\max(35,\ 1.1 \times (D_{steel} - \text{Production}_{steel}))$를 같은 시점에 다시 계산한다.
  - 엔진 쪽 비축 상한은 그대로 2,000,000이다. 수요에 묶은 상한은 비축을 일부러 쌓는 플레이(군국주의 런의 전쟁 전 비축)까지 막아 A3를 깨므로, 비축 목표는 기본 계획에만 둔다.
- 희토류·전자부품은 수입 정책 슬라이더가 없다. 국내 생산이 수요보다 적으면 모자란 양($\max(0, \text{Demand} - \text{Production})$)을 매달 국제시장에서 자동 수입하고 같은 단가로 국고에서 낸다. **충격 달**(예정된 세계 충격 또는 석유 충격이 걸린 달)에는 그중 70%(`SHOCK_WORLD_MARKET_PURCHASE_SHARE`)만 살 수 있어서, 나머지는 비축에서 빠지고 비축이 바닥나면 $\theta$가 0.3 근처로 뜬다. 평시에는 사들인 양이 부족분과 같아 비축이 다시 차지 않으므로, 한 번 바닥난 국가는 이후 충격 달마다 결손 디버프를 받는다. 연구가 쓰는 전자부품·희토류·철강이 비축보다 모자랄 때도 같은 단가로 사 오며, 충격 달의 희토류·전자부품은 같은 70%만 사고 나머지는 들어오지 않는다.

### 3.3 자원 결손율 ($\theta_r$) 및 비대칭 디버프 매트릭스
$\text{Stockpile}_{r, t} == 0$ 이고 $\text{NetResource}_{r, t} < 0$ 인 경우:

$$\theta_r = \frac{|\text{NetResource}_{r, t}|}{\max(1.0, \text{Demand}_{r, t})} \quad (\theta_r \in [0.0, 1.0])$$

- **긴급 민간 배급제 (Emergency Rationing Buffer)**:
  - 결손 발생 시 플레이어는 긴급 배급제를 선포하여 결손율을 절반($\theta_r \leftarrow 0.5 \times \theta_r$)으로 완충할 수 있다. (대가: 매달 국가 안정도 $-5\%$p 폭락).

| 결손 자원 | 주요 디버프 효과 (수학적 패널티) |
| :--- | :--- |
| **석유 (`oil`) 결손** | - 군사 전투 효율: $\times (1.0 - 0.60 \times \theta_{oil})$<br/>- 보급선 감쇄 가산: 평시 $+8.0 \times \theta_{oil}$, 전시 $+15.0 \times \theta_{oil}$<br/>- 월간 GDP 성장률: $-1.2\% \times \theta_{oil}$ |
| **철강 (`steel`) 결손** | - 신규 장비 생산 속도 $-75\% \times \theta_{steel}$<br/>- 전력 보충률(Reinforcement Rate) $-50\% \times \theta_{steel}$ |
| **희토류 (`rare_earth`) 결손** | - 신규 첨단 연구(R&D) 진척 속도 $-60\% \times \theta_{rare\_earth}$<br/>- 정밀유도무기 공급 차단으로 공군 타격력 $-25\% \times \theta_{rare\_earth}$ |
| **전자부품 (`electronics`) 결손**| - 사이버전 역량 티어 1단계 임시 강등<br/>- 비행단/항모전단 전투력 $-40\% \times \theta_{electronics}$ |

---

## 4. 군사 편제 유지비 및 란체스터 전투 판정

### 4.1 12대 유닛 아키타입 기반 월간 유지비 ($Expense_{military}$)
시뮬레이션 엔진은 전군을 12대 표준 아키타입(15개 세부 편제)으로 집계하여 유지비와 자원을 정산한다.

$$Expense_{military, t} = \sum_{k=1}^{15} \left( \text{Count}_k \times \text{BaseCost}_k \right) \times \left(0.70 + 0.30 \times \frac{\text{SupplyLevel}_t}{100.0}\right) \times (\text{if AtWar } 1.8 \text{ else } 1.0)$$

| 영역 | 아키타입 식별자 | 기본 위력 ($STR$) | 필요 인원 (명) | 기본 월간 비용 (USD) | 필수 월간 자원 소모 |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **육군** | `INFANTRY_DIV` | 100 | 14,000 | \$12,000,000 | 석유 1.0, 철강 1.0 |
| | `MECHANIZED_DIV` | 180 | 12,000 | \$18,000,000 | 석유 2.5, 철강 2.0, 전자 0.5 |
| | `ARMORED_DIV` | 240 | 10,000 | \$25,000,000 | 석유 4.0, 철강 3.5, 전자 1.0 |
| | `AIR_ASSAULT_BGD`| 130 | 5,000 | \$15,000,000 | 석유 2.0, 철강 0.5, 전자 1.0 |
| | `MARINE_BGD` | 140 | 6,500 | \$16,000,000 | 석유 2.0, 철강 1.5, 전자 0.5 |
| **해군** | `CARRIER_STRIKE_GROUP`| 450 | 7,500 | \$65,000,000 | 석유 8.0, 철강 5.0, 전자 3.0, 희토 1.5 |
| | `SURFACE_ACTION_GROUP`| 280 | 3,200 | \$35,000,000 | 석유 4.5, 철강 3.5, 전자 2.0 |
| | `SUBMARINE_SQUADRON` | 220 | 800 | \$28,000,000 | 석유 1.5, 철강 2.0, 전자 2.0 |
| **공군** | `AIR_SUPERIORITY_WING`| 200 | 1,800 | \$30,000,000 | 석유 4.0, 철강 0.5, 전자 2.5, 희토 1.0 |
| | `STEALTH_STRIKE_WING` | 320 | 1,200 | \$55,000,000 | 석유 3.5, 철강 0.5, 전자 4.0, 희토 2.5 |
| | `MARITIME_PATROL_WING`| 110 | 1,000 | \$18,000,000 | 석유 2.5, 철강 0.5, 전자 2.5, 희토 0.5 |
| | `STRATEGIC_BOMBER_WING`| 300 | 2,200 | \$48,000,000 | 석유 6.0, 철강 2.5, 전자 2.0 |
| **비대칭**| `SPECIAL_FORCES_BGD` | 150 | 2,500 | \$14,000,000 | 석유 0.5, 철강 0.2, 전자 1.5, 희토 0.5 |
| | `CYBER_OFFENSIVE_UNIT`| 120 | 500 | \$10,000,000 | 전자 3.0, 희토 1.0 |
| | `BMD_AIR_DEFENSE_BGD`| 160 | 1,500 | \$22,000,000 | 석유 0.5, 철강 2.0, 전자 3.5, 희토 1.5 |

---

### 4.2 전역 투입 비율 및 유효 전투력 ($CP$)
국경 국지전에 국가 총전력이 통째로 투입되어 1달 만에 전멸하는 결함을 방지하기 위해 **전역 투입 비율(Theater Commitment Ratio, $\rho \in [0.1, 1.0]$)**을 강제 적용한다.

$$CP_{theater} = \left[ \sum (\rho \times \text{Count}_k \times STR_k) \times (1.0 + 0.15 \times \text{TechTier}) \right] \times F_{supply}(S) \times M_{affinity} \times M_{air} \times M_{naval}$$

- **시그모이드 보급 계수 ($F_{supply}$)**:
  $$F_{supply}(S) = \frac{1.0}{1.0 + e^{-0.08 \times (S - 45.0)}}$$
- **4대 전술 교리 상성 매트릭스 ($M_{affinity}$)**:
  - 기동(`Maneuver`) $\to$ 종심방어(`Deep Defense`): $1.25$
  - 화력(`Firepower`) $\to$ 기동(`Maneuver`): $1.25$
  - 특수전(`Special Ops`) $\to$ 화력(`Firepower`): $1.25$
  - 종심방어(`Deep Defense`) $\to$ 특수전(`Special Ops`): $1.25$
  - 역상성: $0.80$, 비대칭 페어: $0.90 \sim 1.10$.

---

### 4.3 정규화 란체스터 제곱법칙 및 현실적 사상자 스케일
기존 수식의 1턴 47만 명 사상자 폭발을 **월간 $2,000 \sim 8,000$명(10개 사단 격전 기준)**으로 엄밀히 정규화한다.

#### (1) 정규화 화력 교환 공식
$$Damage_{A \to D} = 0.06 \times \frac{(CP_A)^{1.15}}{(CP_D)^{0.15} + 10.0}$$
$$Damage_{D \to A} = 0.06 \times \frac{(CP_D)^{1.15}}{(CP_A)^{0.15} + 10.0}$$

#### (2) 월간 실제 사상자(명) 연산
$$Casualties_{def} = \text{round}\left( Damage_{A \to D} \times 85 \times (1.0 - 0.08 \times MedicalTier) \right)$$
$$Casualties_{att} = \text{round}\left( Damage_{D \to A} \times 85 \times (1.0 - 0.08 \times MedicalTier) \right)$$

- 10개 사단(총 $STR \approx 1,800$, $CP \approx 2,000$) 격돌 시:
  $$Damage \approx 0.06 \times \frac{2000^{1.15}}{2000^{0.15} + 10.0} \approx 0.06 \times \frac{6240}{3.14 + 10.0} \approx 28.5$$
  $$Casualties \approx 28.5 \times 85 \approx 2,422\text{ 명}$$
- 보급 시그모이드 $F_{supply}$는 교전 공식 안에서 양측에 한 번만 적용한다. 엔진은 보급 항이 빠진 원시 전투력에 석유 결손 감쇄 $(1 - 0.6\theta_{oil})$와 교리 상성 $M_{affinity}[자국, 적]$을 곱해 넘긴다.
- 이로써 대규모 야전이 1턴 만에 전군 전멸로 끝나지 않고, 수개월간 지속되는 현실적 전역으로 귀결된다.

---

### 4.4 휴전 압력 점수 ($APS$) 및 UN 안보리 거부권 메커니즘
전투 1~2턴 만에 $APS \ge 100$에 도달하여 전쟁이 2개월 만에 강제 종료되는 결함을 수정한다.

$$APS_t = \min\left(100,\ APS_{t-1} + \Delta APS_t\right)$$
$$\Delta APS_t = \text{clamp}\left( 0.0004 \times (Casualties_{att} + Casualties_{def}) + 0.25 \times WarMonths_t + 0.04 \times (100 - Stability_t),\ 0.5,\ 5.0 \right) \times VetoMultiplier$$

- 평시에는 $APS_t = \max(0, APS_{t-1} - 1.5)$로 감쇠한다.
- **안보리 상임이사국 거부권 ($VetoMultiplier$)**:
  - 교전 상대(`WarTarget.targetNationId`)가 UN 안보리 상임이사국(P5: 미국, 중국, 러시아, 영국, 프랑스)인 경우 클램프된 월간 증가분에 곱한다:
    $$VetoMultiplier = 0.50 \quad (\text{월 증가분 } 0.25 \sim 2.5)$$
  - 그 외 분쟁: $VetoMultiplier = 1.00$. (P5의 조약 동맹국 확장은 아직 구현되지 않았다.)
- $APS \ge 100.0$ 도달 시(또는 `forcePeace`) UN 강제 휴전 결의안이 발동해 전쟁이 즉시 끝나고 $APS$는 0으로 초기화된다. 거부 선택과 거부 시 안정도 $-15\%$p 폭락은 **미구현**이다.

---

## 5. 국내 정치 및 사회 안정도 동학

국내 모델(BALANCE_PLAN B1)의 수준을 정하는 상수는 `OPINION_NEUTRAL` = 69 하나다. 나머지 평시 항은 기본 정책(사회 예산 비중 20%)에서 모두 0이므로, 위기가 없는 달에는 여론과 안정도가 69로 수렴한다. 평형점에서 벗어나면 그 원인이 항상 이름 붙은 항으로 드러난다(밸런스 하네스 CSV의 `po_*`·`st_*` 열). 실제 플레이에서는 위기 선택 비용과 경제 충격이 안정도를 약 8 낮춰 중앙값이 60~62(DEFCON 4 구간)가 된다.

### 5.1 국정 지지율 변동 방정식 ($\Delta PublicOpinion_t$)
$$\Delta PO_t = \Delta PO_{econ} + \Delta PO_{social} + \Delta PO_{war} - 0.10 \times (PO_{t-1} - 69)$$

1. **경제 성과 항**(모두 %p 단위):
   $$\Delta PO_{econ} = 0.3 \times \text{Surprise}_t - 0.8 \times (100\pi_t - 2.5) - 1.0 \times (\text{Unemployment}_t - U^*)$$
   - $\text{Surprise}_t$는 §2.3의 성장 서프라이즈(실제 − 추세, 연율 %p)다. 성장 수준이 아니라 충격만 여론에 들어가므로 안정도 → 성장 → 여론 고리의 이득이 0이다. 안정도가 낮으면 GDP와 세수는 줄지만 여론이 그것을 한 번 더 벌주지 않는다.
   - 계수: 서프라이즈 0.3(`OPINION_GROWTH_SURPRISE_COEF`), 물가 0.8, 실업 격차 1.0. 예전 계수(1.2/pp, 1.5)로는 금융위기 한 번에 모든 나라의 여론이 0에 닿았다.
   - $U^*$는 국가별 `naturalUnemployment`(시작 실업률)다. 예전 식의 `+0.5` 여유는 없앴다.
2. **사회 결속 항**: $\Delta PO_{social} = 1.0 \times (\text{SocialShare} / 0.20 - 1)$. 기본 비중 20%에서 0이다.
3. **평균 회귀**: 계수 0.10(`OPINION_MEAN_REVERSION`), 기준 `OPINION_NEUTRAL` = 69. 여론에 들어간 값은 평형점을 $1/0.10 = 10$배로 움직인다. 62에서 69로 올린 근거는 BALANCE_PLAN B2 결과다.
4. **위기 선택지**: 이벤트의 `opinion_delta`는 여론에, `opposition_delta`는 야당 압력(§5.2)에 바로 더한다(`CrisisDirector.applyStateModifiers`).
5. **전시 상황 항**:
   $$\Delta PO_{war} = -\min(1.5,\ 0.5 \times \text{WarMonths})$$
   - 전선 돌파 +4.0·영토 상실 −6.0 항은 **미구현**이다(엔진에 전선 개념이 없다).
   - 전쟁 피로 상한 1.5(`WAR_WEARINESS_CAP`, BALANCE_PLAN B4). 여론 평균 회귀 0.10에서 피로 $w$는 여론 평형점을 $10w$ 낮추고, 전시 야당 유입 2.0은 안정도 평형점을 8 더 낮춘다. 상한 1.5면 전시 안정도 평형점이 $69 - 15 - 8 = 46$이다. 계획 초안의 상한 6.0은 $69 - 60 - 8 = 1$로, 긴 전쟁이 곧 정권 붕괴가 된다.

$$PO_t = \text{clamp}(PO_{t-1} + \Delta PO_t, 0, 100)$$

---

### 5.2 국가 안정도 변동 방정식 ($\Delta Stability_t$)
$$\Delta Stability_t = 0.25 \times (PO_t - Stability_{t-1}) - 0.05 \times Opp_t + 0.35 \times (\text{SocialShare} / 0.20 - 1)$$

$$Stability_t = \text{clamp}(Stability_{t-1} + \Delta Stability_t, 0, 100)$$

- **야당 압력 누적값** $Opp_t$(`SimulationState.opposition`, 저장 파일에 들어간다): 0에서 시작해 매달 5% 줄고(`OPPOSITION_DECAY_MONTHLY`), 전쟁 중에는 매달 2.0이 들어온다(`OPPOSITION_WAR_INFLOW`). 긴 전쟁이면 $2.0 / 0.05 = 40$에 수렴해 예전 전시 상수 40과 같다. 예전의 평시 상수 20(안정도 월 −0.3)은 없앴다.
  $$Opp_t = 0.95 \times (Opp_{t-1} + \text{유입}_t) + 2.0 \cdot [\text{전쟁 중}]$$
- 유입은 위기 선택지의 `opposition_delta`(+5~+15, 어려운 선택의 비용)와 KOR 6·15 남북정상회담(턴 6, +15, `OPPOSITION_KOR_SUMMIT`)이다. 안정도 계수 0.05(`OPPOSITION_STABILITY_COEF`)에서 야당 +15는 안정도 평형점을 −3 낮추고 약 20개월에 걸쳐 사라진다.
- 사회 결속 항 0.35(`STABILITY_SOCIAL_COEF`)는 기본 비중 20%에서 0이다.
- 안정도 25 미만인 턴은 폭동 1회로 센다(`riotsCount`). 안정도가 0에 닿으면 정권 붕괴로 게임이 끝난다.
- **체제 배율** (POLITICS_PLAN P1, `Government`, `SimulationState.government`): 체제는 위 식의 두 항에만 곱해진다. 여론 반영 항은 $0.25 \times m_{gov} \times (PO_t - Stability_{t-1})$, 야당 감쇠는 $1 - d_{gov}$다. 민주주의는 $m = 1.0$, $d = 0.05$라 위 식과 비트 단위로 같다.

  | 체제 | $m_{gov}$ (여론 반영) | $d_{gov}$ (야당 감쇠/월) | 권력 투쟁 플래그 |
  |---|---|---|---|
  | 민주주의 `DEMOCRACY` | 1.0 | 0.05 | 없음 |
  | 권위주의 `AUTHORITARIAN` | 0.6 | 0.08 | 안정도 < 30 |
  | 일당제 `ONE_PARTY` | 0.5 | 0.10 | 안정도 < 30 |
  | 군정 `MILITARY` | 0.4 | 0.12 | 안정도 < 35 (역쿠데타) |

  여론 반영이 약하면 안정도가 여론을 천천히 따라가고, 야당 압력의 안정도 평형점 효과는 $0.05 \cdot Opp / (0.25 m)$로 커진다. 감쇠가 빠르면 같은 유입의 누적값은 작아진다. 권력 투쟁 플래그(`SimulationState.powerStruggleRisk`)는 이벤트 트리거 `state_power_struggle`로 노출한다. 연장 구간에서는 이 플래그가 권력 투쟁 위기(`event_proc_pol_power_struggle`)와 임기 말 권력 투쟁 승계를 연다(POLITICS_PLAN §5.3).
  위기 선택의 야당 압력 비용(+)은 정부 성향과 같은 쪽 선택이면 ×0.7, 반대쪽이면 ×1.3이다. 선택의 쪽은 군 준비태세 부호, 없으면 정치력 부호로 정한다(+ 강경, − 온건). 정부 성향은 이념값 0.6 이상이 강경, 0.4 이하가 온건이고 그 사이는 배율이 없다.

---

### 5.3 국정 운영 집중(Policy Focus) 시차 지연 효과 (Exponential Smoothing)
$$E_t = \alpha \cdot TargetEffect + (1.0 - \alpha) \cdot E_{t-1}$$
$$\alpha = 1.0 - e^{-\frac{1}{\tau_{lag}}}$$
- 경제 정책: $\tau_{lag} = 6.0$ ($\alpha \approx 0.153$, 6개월 수렴)
- 군비 정책: $\tau_{lag} = 4.0$ ($\alpha \approx 0.221$, 4개월 수렴)
- 조세/복지: $\tau_{lag} = 2.0$ ($\alpha \approx 0.393$, 2개월 수렴)
- 중도 변경 페널티: $40$ PP 소모 및 안정도 $-3\%$.

---

## 6. 양자 외교 및 국제 정세 함수

### 6.1 양자 관계도 ($R_{i, j, t} \in [-100, 100]$) 변동 함수
$$\Delta R_{i, j, t} = \Delta R_{ideology} + \Delta R_{trade} - \Delta R_{border} - \Delta R_{action} - 0.02 \times (R_{i, j, t-1} - R_{eq})$$

1. **이념 친화도 항 ($\Delta R_{ideology}$)**: 플레이어 국가의 체제와 상대 주요국의 시작 체제로 정한다(`Government.affinityWith`, 양방향, 월 ±0.1). 2% 평균 회귀와 맞물려 평형 관계도를 ±5 옮긴다. 민주주의끼리의 친화도는 2000년 시작 관계도에 이미 들어 있으므로 민주주의 플레이어의 항은 0이다. 권위주의는 권위주의·일당제 국가와 +0.1, 일당제는 일당제 국가와 +0.1, 군정은 모든 주요국과 −0.1이다. 소국은 체제 데이터가 없어 대상에서 빠진다. 구현은 `TurnEngine.applyGovernmentAffinity`(세계 단계 직후)다.
2. **무역 의존도 항 ($\Delta R_{trade}$)**:
   $$\Delta R_{trade} = 1.5 \times \frac{\text{TradeVolume}_{i, j, t}}{\min(\text{MonthlyGDP}_i, \text{MonthlyGDP}_j)} \quad (\text{최대 } +1.2/\text{월})$$
3. **국경 배치 긴장도 ($\Delta R_{border}$)**:
   $$\Delta R_{border} = 0.15 \times \max\left(0, \text{StationedBorderDivisions} - \text{ToleratedLimit}\right)$$

---

## 7. Kotlin 시뮬레이션 엔진 참조 구현

안드로이드 네이티브 엔진(`:core:engine`)에 직접 탑재되는 수치적으로 엄밀한 순수 함수 및 데이터 모델 명세입니다.

```kotlin
package com.ironmillennium.core.engine.simulation

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// =========================================================================
// 1. Data Contracts (12 Archetypes, Resources & State)
// =========================================================================

enum class MilitaryBranch { ARMY, NAVY, AIR_FORCE, ASYMMETRIC }

enum class UnitArchetype(
    val branch: MilitaryBranch,
    val baseStrength: Double,
    val manpowerRequired: Int,
    val baseMonthlyCost: Double,
    val oilUpkeep: Double,
    val steelUpkeep: Double,
    val electronicsUpkeep: Double,
    val rareEarthUpkeep: Double = 0.0
) {
    INFANTRY_DIV(MilitaryBranch.ARMY, 100.0, 14000, 12_000_000.0, 1.0, 1.0, 0.0),
    MECHANIZED_DIV(MilitaryBranch.ARMY, 180.0, 12000, 18_000_000.0, 2.5, 2.0, 0.5),
    ARMORED_DIV(MilitaryBranch.ARMY, 240.0, 10000, 25_000_000.0, 4.0, 3.5, 1.0),
    AIR_ASSAULT_BGD(MilitaryBranch.ARMY, 130.0, 5000, 15_000_000.0, 2.0, 0.5, 1.0),
    MARINE_BGD(MilitaryBranch.ARMY, 140.0, 6500, 16_000_000.0, 2.0, 1.5, 0.5),

    CARRIER_STRIKE_GROUP(MilitaryBranch.NAVY, 450.0, 7500, 65_000_000.0, 8.0, 5.0, 3.0, 1.5),
    SURFACE_ACTION_GROUP(MilitaryBranch.NAVY, 280.0, 3200, 35_000_000.0, 4.5, 3.5, 2.0),
    SUBMARINE_SQUADRON(MilitaryBranch.NAVY, 220.0, 800, 28_000_000.0, 1.5, 2.0, 2.0),

    AIR_SUPERIORITY_WING(MilitaryBranch.AIR_FORCE, 200.0, 1800, 30_000_000.0, 4.0, 0.5, 2.5, 1.0),
    STEALTH_STRIKE_WING(MilitaryBranch.AIR_FORCE, 320.0, 1200, 55_000_000.0, 3.5, 0.5, 4.0, 2.5),
    MARITIME_PATROL_WING(MilitaryBranch.AIR_FORCE, 110.0, 1000, 18_000_000.0, 2.5, 0.5, 2.5, 0.5),
    STRATEGIC_BOMBER_WING(MilitaryBranch.AIR_FORCE, 300.0, 2200, 48_000_000.0, 6.0, 2.5, 2.0),

    SPECIAL_FORCES_BGD(MilitaryBranch.ASYMMETRIC, 150.0, 2500, 14_000_000.0, 0.5, 0.2, 1.5, 0.5),
    CYBER_OFFENSIVE_UNIT(MilitaryBranch.ASYMMETRIC, 120.0, 500, 10_000_000.0, 0.0, 0.0, 3.0, 1.0),
    BMD_AIR_DEFENSE_BGD(MilitaryBranch.ASYMMETRIC, 160.0, 1500, 22_000_000.0, 0.5, 2.0, 3.5, 1.5)
}

enum class TacticalDoctrine { MANEUVER, FIREPOWER, SPECIAL_OPS, DEEP_DEFENSE }

data class StrategicResourcePool(
    val steel: Double,
    val oil: Double,
    val rareEarth: Double,
    val electronics: Double
)

data class EconomicIndicators(
    val nominalGdp: Double,
    val potentialGdp: Double,
    val monthlyGrowth: Double,
    val inflation: Double,
    val unemployment: Double,
    val nationalDebt: Double,
    val tradeBalance: Double
)

// =========================================================================
// 2. Pure Math Simulation Engine
// =========================================================================

object SimulationMathEngine {

    // --- (1) Bounded Logistic GDP Growth Calculator ---
    fun calculateMonthlyGdpGrowth(
        basePotentialAnnual: Double,
        techTiersGained: Int,
        stability: Int,
        tradeBalance: Double,
        currentGdp: Double,
        potentialGdp: Double,
        totalActiveTroops: Int,
        crisisShock: Double = 0.0
    ): Double {
        val monthlyGdp = (currentGdp / 12.0).coerceAtLeast(1.0)
        val capacityRatio = min(1.5, currentGdp / max(potentialGdp, 1.0))
        val dampening = max(0.20, 1.0 - 0.50 * max(0.0, capacityRatio - 0.80))
        val baseMonthly = (basePotentialAnnual / 12.0) * dampening

        val techContrib = 0.0003 * techTiersGained
        val stabilityContrib = 0.0015 * ((stability - 69.0) / 40.0)
        val tradeRatio = (tradeBalance / monthlyGdp).coerceIn(-0.50, 0.50)
        val tradeContrib = 0.0008 * tradeRatio
        val manpowerDrain = -0.00015 * (totalActiveTroops / 100_000.0)

        val netGrowth = baseMonthly + techContrib + stabilityContrib + tradeContrib + manpowerDrain - crisisShock
        return netGrowth.coerceIn(-0.015, 0.008) // Strict Clamping: [-1.5%/mo, +0.8%/mo]
    }

    // --- (2) Okun's Law on the Growth Surprise (§2.3) ---
    fun calculateUnemployment(
        currentUnemployment: Double,
        growthSurpriseAnnual: Double,       // (g_m − g_trend_m) × 12
        naturalUnemployment: Double = 3.5   // 퍼센트 단위, 국가별 state.naturalUnemployment
    ): Double {
        val meanReversion = -0.30 * (currentUnemployment - naturalUnemployment)
        val deltaU = -0.35 * (growthSurpriseAnnual * 100.0) + meanReversion
        val newU = currentUnemployment + (deltaU / 12.0)
        return newU.coerceIn(1.5, 35.0)
    }

    // --- (3) Modified Phillips Curve Inflation ---
    fun calculateInflation(
        currentUnemployment: Double,        // 퍼센트 단위
        naturalUnemployment: Double,
        deficitRatio: Double,               // 채무로 넘어간 적자 / 월 GDP
        oilDeficitRatio: Double,
        oilShockFactor: Double = 0.0,
        expectedInflation: Double = 0.025
    ): Double {
        val uGap = (currentUnemployment - naturalUnemployment) / 100.0
        val fiscalPush = min(0.04, 0.15 * deficitRatio.coerceIn(0.0, 1.0))
        val pi = expectedInflation - 0.25 * uGap + fiscalPush + 0.04 * max(oilDeficitRatio, oilShockFactor)
        return pi.coerceIn(-0.05, 0.30)
    }

    // --- (4) Tax Revenue & Evasion ---
    fun calculateTaxRevenue(
        monthlyGdp: Double,
        baseTaxRate: Double,
        stability: Int,
        corruptionTier: Int
    ): Double {
        val evasion = (0.08 + 0.15 * (1.0 - stability / 100.0) + 0.05 * corruptionTier).coerceIn(0.05, 0.50)
        return monthlyGdp * baseTaxRate * (1.0 - evasion)
    }

    // --- (5) Strategic Resource Production & Storage Expense ---
    // 엔진은 state.baseProduction을 그대로 쓴다 (인프라·산업 티어·파업 승수 없음, §3.1)
    fun calculateResourceProduction(baseProd: Double): Double = baseProd

    fun calculateStorageCost(stockpiles: StrategicResourcePool): Double {
        val steelCost = 0.005 * stockpiles.steel * 800.0
        val oilCost = 0.005 * stockpiles.oil * 1200.0
        val rareEarthCost = 0.005 * stockpiles.rareEarth * 5000.0
        val elecCost = 0.005 * stockpiles.electronics * 3500.0
        return steelCost + oilCost + rareEarthCost + elecCost
    }

    // --- (6) Military Maintenance (Harmonized to 12 Archetypes) ---
    fun calculateMilitaryMaintenance(
        units: Map<UnitArchetype, Int>,
        supplyLevel: Int,
        isAtWar: Boolean
    ): Pair<Double, StrategicResourcePool> {
        val warMult = if (isAtWar) 1.8 else 1.0
        val readinessFactor = 0.70 + 0.30 * (supplyLevel.coerceIn(0, 100) / 100.0)

        var totalCash = 0.0
        var totalOil = 0.0
        var totalSteel = 0.0
        var totalElec = 0.0
        var totalRare = 0.0

        for ((arch, count) in units) {
            totalCash += count * arch.baseMonthlyCost
            totalOil += count * arch.oilUpkeep
            totalSteel += count * arch.steelUpkeep
            totalElec += count * arch.electronicsUpkeep
            totalRare += count * arch.rareEarthUpkeep
        }

        val netCash = totalCash * readinessFactor * warMult
        val netResources = StrategicResourcePool(
            steel = totalSteel * warMult,
            oil = totalOil * warMult,
            electronics = totalElec * warMult,
            rareEarth = totalRare * warMult
        )
        return Pair(netCash, netResources)
    }

    // --- (7) Normalized Lanchester Combat & Casualties ---
    fun calculateCombatExchange(
        attackerCp: Double,
        defenderCp: Double,
        attackerSupply: Int,
        defenderSupply: Int,
        isAttackerP5: Boolean = false,
        isDefenderP5: Boolean = false
    ): Pair<Int, Int> {
        val fAtt = 1.0 / (1.0 + exp(-0.08 * (attackerSupply.coerceIn(0, 100) - 45.0)))
        val fDef = 1.0 / (1.0 + exp(-0.08 * (defenderSupply.coerceIn(0, 100) - 45.0)))

        val effAtt = max(1.0, attackerCp * fAtt)
        val effDef = max(1.0, defenderCp * fDef)

        val lethality = 0.06
        val dmgDef = lethality * (effAtt.pow(1.15) / (effDef.pow(0.15) + 10.0))
        val dmgAtt = lethality * (effDef.pow(1.15) / (effAtt.pow(0.15) + 10.0))

        val casDef = (dmgDef * 8.5).roundToInt()
        val casAtt = (dmgAtt * 8.5).roundToInt()

        return Pair(casDef, casAtt)
    }

    // --- (8) Domestic Stability & Public Opinion (§5, IronMillenniumEngine.step Step G) ---
    fun updateStabilityAndOpinion(
        currentStability: Double,
        currentOpinion: Double,
        growthSurpriseAnnual: Double,       // (g_m − g_trend_m) × 12
        inflation: Double,                  // 소수 (0.025 = 2.5%)
        unemployment: Double,               // 퍼센트 단위
        naturalUnemployment: Double,
        socialShare: Double,
        opposition: Double,                 // 이번 달 감쇠·전시 유입을 반영한 누적값
        warMonths: Int = 0
    ): Pair<Double, Double> {
        val econDelta = 0.3 * (growthSurpriseAnnual * 100.0) - 0.8 * (inflation * 100.0 - 2.5) - 1.0 * (unemployment - naturalUnemployment)
        val social = socialShare / 0.20 - 1.0
        val warWeariness = if (warMonths > 0) min(1.5, 0.5 * warMonths) else 0.0
        val meanReversion = 0.10 * (currentOpinion - 69.0)   // OPINION_NEUTRAL
        val newOpinion = (currentOpinion + econDelta + 1.0 * social - warWeariness - meanReversion).coerceIn(0.0, 100.0)

        val stabDelta = 0.25 * (newOpinion - currentStability) - 0.05 * opposition + 0.35 * social
        val newStability = (currentStability + stabDelta).coerceIn(0.0, 100.0)

        return Pair(newStability, newOpinion)
    }
}
```

---

## 8. 120턴 4막 밸런스 튜닝 및 초기 국가 매트릭스

### 8.1 120턴 4막 구조 지정학 타임라인

```
+----------------------------------------------------------------------------------------------------+
| [제1막: 1~36턴 (2000.01 ~ 2002.12)] 밀레니엄 여명 & 파열 (Fragile Dawn)                            |
| - 닷컴 버블 붕괴 (Turn 6~14): 글로벌 IT 주가 폭락, 미국/한국 IT 수익 -30%, gdp_growth -0.3%p       |
| - 6·15 남북정상회담 (Turn 6): 한반도 긴장 완화, 대북 관계도 +35, 보수 야당 반발 (Opposition +15)   |
| - 9·11 테러 충격 (Turn 21): 미국의 아프간 침공, 글로벌 항공/물류 마비, 원유 가격 +40% 급등         |
+----------------------------------------------------------------------------------------------------+
| [제2막: 37~72턴 (2003.01 ~ 2005.12)] 제국의 과잉 팽창 & 붉은 용의 부상 (Imperial Overstretch)      |
| - 이라크 침공 (Turn 38~55): 미국 국채 급팽창, 전세계 반전 시위 (민주 국가 Stability -10%)          |
| - 중국 WTO 폭발: 중국 연 9~10% 성장, 세계 철강/석유 블랙홀 흡수, 서방 제조업 공동화                |
| - 2차 북핵 위기 & 6자회담 (Turn 36~48): 동북아 군비 경쟁, 테크 Tier 2 전환기 개막                  |
+----------------------------------------------------------------------------------------------------+
| [제3막: 73~104턴 (2006.01 ~ 2008.08)] 원자재 슈퍼사이클 & 대붕괴 (The Great Unraveling)           |
| - 원유 배럴당 $140 슈퍼 스파이크 (Turn 75~85): 수입국 스태그플레이션, 산유국(러시아) 국고 급증     |
| - 서브프라임 모기지 균열 (Turn 85~95): 월가 신용 경색, 국채 가산금리 스프레드 1.5배 급등           |
| - 러시아-조지아 전쟁 (Turn 104, 2008.08): 신냉전 무력 충돌, 동유럽 전구 긴장 최고조                |
+----------------------------------------------------------------------------------------------------+
| [제4막: 105~120턴 (2008.09 ~ 2009.12)] 패권의 용광로 & 10년 총결산 (Crucible of Hegemony)          |
| - 리먼 브라더스 파산 (Turn 105~113): 월 성장 -1.2%p × 무역 의존도(§2.1), 2009년 6개국 이상 역성장  |
| - G20 긴급 체제 개막 (Turn 112~113): 통화 스와프 외교, 대규모 구제금융 및 양적완화 인플레이션 압력   |
| - 패권 억지력 시험 (Turn 108~115): 경쟁국 위협지수(RTI) ×1.20 급등 → §10 강압 이벤트 판정          |
| - 120턴 만기 도달: 5대 영역 종합 성적표(S~F) 및 불멸의 역사적 칭호 산출                           |
+----------------------------------------------------------------------------------------------------+
```

### 8.2 초기 10대 플레이 가능 국가 데이터 매트릭스 (2000.01.01 기준)

| 국가코드 | 국가명 | 지도자 | 체제 | 초기 연간 GDP | 국고 잔고 | 부채비율 | 잠재성장률 ($g_{base}$) | 초기 안정도 / 지지율 |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **KOR** | 대한민국 | 김대중 | 민주주의 | \$570 B | \$85 B | 18.5% | 5.2% | 75% / 68% |
| **USA** | 미국 | 빌 클린턴 | 민주주의 | \$10,250 B | \$450 B | 55.0% | 3.2% | 85% / 62% |
| **CHN** | 중국 | 장쩌민 | 공산주의 | \$1,210 B | \$160 B | 22.0% | 7.8% | 80% / 75% |
| **RUS** | 러시아 | 블라디미르 푸틴 | 권위주의 | \$260 B | \$12 B | 95.0% | 4.5% | 45% / 55% |
| **JPN** | 일본 | 오부치 게이조 | 민주주의 | \$4,880 B | \$320 B | 135.0% | 1.4% | 80% / 42% |
| **DEU** | 독일 | 슈뢰더 | 민주주의 | \$1,950 B | \$110 B | 59.0% | 2.0% | 82% / 58% |
| **GBR** | 영국 | 토니 블레어 | 민주주의 | \$1,660 B | \$95 B | 41.0% | 2.5% | 84% / 65% |
| **FRA** | 프랑스 | 자크 시라크 | 민주주의 | \$1,370 B | \$80 B | 58.0% | 2.2% | 78% / 52% |
| **IND** | 인도 | 바지파이 | 민주주의 | \$470 B | \$35 B | 68.0% | 5.8% | 60% / 60% |
| **BRA** | 브라질 | 카르도주 | 민주주의 | \$655 B | \$40 B | 65.0% | 3.0% | 58% / 48% |

---

## 9. 결론 및 엔진 구현 체크리스트

1. **로지스틱 성장 불변식**: `calculateMonthlyGdpGrowth` 반환값은 항상 `[-0.015, 0.008]` 범위로 클램핑되어 120턴 후 GDP 폭주가 수학적으로 차단됨을 보장할 것.
2. **실업률 평균 회귀**: 오쿤의 법칙 실업률 갱신 함수의 평균 회귀 항은 음수($-0.30$)로 자연실업률에 돌아가야 하고, 하한 1.5%에 연속 6턴을 넘겨 머물지 않음을 검증할 것(`BalanceCalibrationTest`, `[A15]`).
3. **평형점 확인**: 기본 정책의 평시 달에는 여론·안정도 식의 항이 모두 0이라 69(`OPINION_NEUTRAL`)로 수렴해야 하고, 안정도 99.5 이상인 턴이 5%를 넘지 않음을 검증할 것(`BalanceCalibrationTest`, `[A12]`).
4. **사상자 정규화 확인**: 란체스터 화력 교환 결과가 월간 $2,000 \sim 8,000$명 단위로 연산되어 1달 만에 전군이 소멸하지 않음을 보장할 것.
5. **억지력 공백 확인**: 군비 축소는 반드시 §10 외부 강압 비용을 동반해야 하며, 단일 축(순수 군사/순수 평화) 전략이 무위험 S등급을 받지 못함을 `[A10]` 어설션으로 검증할 것.

---

## 10. 외부 위협 및 억지력 모델 (External Pressure & Deterrence)

> **도입 배경**: v2.0 검증에서 Capitalist/Pacifist 런이 전군 해체 후에도 안정도 100% · 지지율 100% · Grade S를 무위험으로 달성했다. 원인은 시뮬레이션에 외부 위협/억지 모델이 없어 군축 비용이 0이었기 때문이다. 본 장은 이를 해소하는 결정론적(시드 고정) 외부 압력 메커니즘을 정의한다. 구현: `scripts/verify_game_balance.py` Step B2 (`calculate_rival_threat_index`, `calculate_deterrence_ratio`, `calculate_coercion_probability`, `calculate_security_dilemma_drift`). 연계: §4.2 유효 전투력($CP$), §6.1 양자 관계도, §8.1 4막 타임라인.

### 10.1 경쟁국 위협지수 (Rival Threat Index, RTI)

$$RTI_t = RTI_0 \times (1 + 0.008 \times (t - 1)) \times M_{crisis}(t), \quad RTI_0 = 0.9 \times CP_{T1}$$

$RTI_0$은 국가마다 다르다(BALANCE_PLAN B4). 엔진을 만들 때 그 나라의 시작 전투력에 0.9를 곱해 `rivalThreatBase`로 저장하고, 저장 파일에 들어간다(`RIVAL_THREAT_START_RATIO`). 이전에는 모든 국가가 7,500이라 억지 비율이 늘 1을 넘었다. 성장률 0.004로는 기술 티어로 늘어나는 전투력이 위협을 따라잡아 자동 플레이 억지 비율 평균이 1.1에 머물렀고 강압 이벤트가 1개국에서만 나왔다. 0.008(T120에 1.95배)에서 평균 약 0.93, 7개국에서 강압 이벤트가 나온다. 2막 북핵 위기(턴 36~48)의 안정도 −0.5/월 조건도 고정값 `CP < 1500` 대신 `CP < RTI_t`다.

| 구간 | $M_{crisis}$ | 근거 |
| :--- | :---: | :--- |
| Turn 36~48 | ×1.15 | 2차 북핵 위기 / 6자회담 |
| Turn 108~115 | ×1.20 | 제4막 패권 억지력 시험 (리먼 이후 권력 공백) |
| 그 외 | ×1.00 | — |

**연장 구간 상한(EXTENDED_RULE_PLAN §3.2).** 턴 항은 T120 값($1 + 0.008 \times 119 = 1.952$)에서 멈춘다. T121부터는 플레이어 지역에 지역 세계대전(`regionalWar`, NPC 3개국 이상 전쟁)이 있는 달에만 ×1.15가 붙는다. 이 조건은 T1~120에는 쓰지 않는다. 상한이 없을 때는 전투력이 T180 이후 멈춘 채 위협만 자라 T450 무렵부터 억지 비율이 1 아래로 내려가고 강압 이벤트가 이어졌다.

**연장 구간 경제 가중치(EXTENDED_RULE_PLAN §5.9).** 멈춘 위협에 라이벌 경제 가중치 $W$를 곱한다(지역 세계대전 ×1.15는 그 위에 곱한다).

$$W_t = \text{clamp}\left(\left(\frac{I_R(t)}{I_P(t)} \cdot \frac{Y^{pot}_t}{GDP_t}\right)^{3},\ 1,\ 2.2\right),\qquad I_X(t) = \prod_{s=121}^{t-1}\left(1 + \frac{g^{ext}_X(s)}{12}\right)$$

$g^{ext}_X$는 §2.4의 연장 추세 성장(`extendedTrendGrowth`)이고 $R$은 월드 결합이 고른 현재 라이벌(`WorldState.rivalOf`), $P$는 플레이어다. T121에 잠재 GDP를 실제 GDP로 맞추므로 $I_P \cdot GDP_t / Y^{pot}_t$는 T120 이후 플레이어의 실제 GDP 성장이다. 즉 괄호 안은 "T120 이후 라이벌 추세 성장 / 플레이어 실제 성장"이다. 라이벌이 없거나(BRA, 엔진 단독 실행) T121 이하이면 $W=1$이다. 하한 1은 라이벌보다 빨리 크는 나라(CHN·RUS)의 위협을 지금 값 아래로 내리지 않아 과잉 억지의 안보 딜레마 표류를 늘리지 않으려는 것이다. 지수 3과 상한 2.2는 하네스로 맞췄다(탄력 2·상한 1.6에서는 억지 비율이 1.1 아래로 내려가지 않아 강압이 0건이었다). 라이벌 GDP로 `WorldState.gdp`를 쓰지 않은 이유: NPC GDP는 2000년대 역사 성장률(CHN 9.5%)로 끝없이 자라 비율이 유계가 아니다.

단위는 §4.2 $CP$와 동일하다 (T1 기준 모든 국가 $D \approx 1/0.9 \approx 1.11$, 동맹 우산 제외).

### 10.2 억지 비율 (Deterrence Ratio)

$$D_t = \frac{CP_t + Allies_t \times 900 \times \max(0, R_t)/100}{RTI_t}$$

- $CP_t$: 군 편제 조정(Step B) 직후의 유효 전투력.
- 동맹 우산(Extended Deterrence): 동맹 1개당 관계도 100 기준 최대 900 CP.
- $D \ge 1.0$: 신뢰할 수 있는 억지. $D < 1.0$: 억지 공백 (연속 개월 수 `deterrence_gap_months` 누적). $D < 0.5$: 심각 공백 (`severe_gap_months` 누적).

### 10.3 강압 이벤트 확률 및 판정

$$p_t = \min\left(0.35,\ 0.5 \times \max(0, 1 - D_t)^{1.5}\right) \times \left(0.5 + 0.5 \cdot \text{clamp}\left(\frac{Stability_{t-1} - 25}{10},\ 0,\ 1\right)\right)$$

뒤쪽 배율은 [WORLD_AI_DIPLOMACY_INTEL.md §9.7](WORLD_AI_DIPLOMACY_INTEL.md)의 집단 공격 상한이다(`SimulationFormulas.coercionDamping`). 안정도 25 이하에서 0.5, 35 이상에서 1.0이고 그 사이는 직선으로 잇는다. 예전에는 안정도 30에서 0.5와 1.0이 갈렸는데, 이 경계 때문에 안정도가 30을 조금만 넘어도 강압 확률이 두 배가 됐다([POLITICS_PLAN.md §5.2](plans/POLITICS_PLAN.md)).

세션에서는 매 턴 `(gameSeed, turn, 0x50524553)`, 엔진 단독 실행에서는 `(20000101, turn, 0x50524553)`으로 시드한 결정론적 난수열에서 **정확히 2회** 추첨한다. 시드가 다르면 강압 이벤트가 다른 턴에 나오고, 같은 시드는 같은 결과를 낸다. 세 번째 키는 같은 `(gameSeed, turn)` 스트림을 쓰는 월드 AI의 솔트(1~3)와 겹치지 않게 한다 ($u_1$: 발생 여부, $u_2$: 유형). 턴마다 새 스트림이라 저장·불러오기 뒤에도 같은 결과가 나오고, 분기 여부와 무관하게 추첨 횟수가 고정되므로 아키타입이 달라도 같은 턴에는 같은 난수를 쓴다 (공정한 A/B 비교, 완전 재현 가능). `scripts/verify_game_balance.py` 하니스는 단일 `random.Random(20000101)` 스트림과 고정 무역수지 −\$1.5B를 쓴다(엔진과 구현이 다르다).

$u_1 < p_t$이면 강압 이벤트 1건 발생:

| $u_2$ 구간 | 이벤트 | 효과 |
| :---: | :--- | :--- |
| $u_2 \ge 0.80$ **AND** 동맹 > 0 **AND** 연속 공백 ≥ 12개월 | **동맹 이탈 (Alliance Abandonment)** | 동맹 수 −1, 관계도 −15, 안정도 −3, 지지율 −4. 세계 쪽에서는 이탈 1건마다 방위조약 파트너를 정확히 1곳 제거한다(관계도 최저, 동률은 이름순). 다자 조약이면 플레이어가 탈퇴하고 나머지 가맹국과 양자 조약 `<pactId>_<플레이어>_<파트너>`를 새로 맺는다 |
| $0.45 \le u_2 < 0.80$ | **경제 강압 / 무역 제재 (Trade Extortion)** | 당월 무역수지 −(1.5/63) × 월 GDP(한국 기준 약 \$1.5B), `crisis_shock` +0.002, 국고 조공 $\min(Money, 0.004 \times GDP)$, 안정도 −1.5 |
| 그 외 (동맹 이탈 조건 미충족 시 포함) | **국경 도발 (Border Provocation)** | 안정도 −5, 지지율 −6 |

### 10.4 안보 딜레마 (순수 군국주의 비용)

$$\Delta R_t = -\min\left(0.5,\ 0.25 \times (D_t - 1.5)\right) \quad \text{if } D_t > 1.5 \text{ else } 0$$

압도적 과잉 무장은 주변국의 경계를 유발해 양자 관계도를 월 최대 −0.5씩 잠식한다 (외교 점수 및 동맹 우산 축소로 연결). 순수 군사 런의 기존 비용(전쟁 피로, Guns-vs-Butter 인력 유출, 지지율 붕괴)에 더해지는 완만한 추가 비용이다.

### 10.5 성적표 (BALANCE_PLAN B5)

다섯 영역 모두 국가의 출발점 대비로 잰다. 살아남기만 해도 상한에 닿던 이전 공식(경제 $100 \cdot gdpMult + 50 \cdot \min(2, reserveMult)$, 기술 $30 \cdot Tier + 10 \cdot unlocks$, 안정도 $1.5\bar S + \bar{PO} - 30 \cdot riots$)을 대체한다. 코드: `SimulationFormulas.economyScore`·`militaryScore`·`stabilityScore`·`diplomacyScore`·`techScore`.

$$S_{econ} = \text{clamp}\left(\text{clamp}(150 + 200 \ln \tfrac{GDP_T}{Y^{pot}_T},\ 0,\ 200) + 50 \cdot \text{clamp}\left(\tfrac{Money_T / GDP_T}{0.5}, 0, 1\right) - 50 \cdot \max\left(0, \tfrac{\Delta(Debt/GDP)}{0.5}\right),\ 0,\ 250\right)$$

- $Y^{pot}$는 시작 GDP에서 출발해 `baseGrowth`로 자라는 잠재 GDP(§2.1)다. 그래서 $GDP_T / Y^{pot}_T = gdpMult / trendMult$이고, 고성장국(CHN 7.8%)과 저성장국(JPN 1.4%)이 같은 잣대로 평가된다. 저장 파일의 `potentialGdp`만 쓰므로 불러온 게임에서도 값이 같다.
- 기울기 200은 추세 대비 −10%가 약 −21점이다. 계획 초안의 400은 RUS처럼 금융위기 저점에서 끝나는 나라의 경제 점수를 10점대로 떨어뜨려 마지막 몇 달이 점수를 좌우했다.
- 국고는 절대액이 아니라 GDP 대비 비율로 본다. GDP의 50%면 만점이다.

$$S_{mil} = \text{clamp}\left(125 \cdot share(D_t \ge 1) + 50 \cdot \tfrac{\overline{Supply}}{100} + 50 V - 100 L,\ 0,\ 200\right)$$

- 라이벌 위협이 국가별 전투력에 맞춰 자라므로(§10.1, B4) 평균 억지 비율의 신뢰도 상한 $\min(1, \bar D)$는 거의 모든 국가에서 같은 값이 된다(국가 간 표준편차 5.1). 억지 비율 1 이상을 유지한 턴의 비율은 위협 성장(턴당 0.8%)을 전력 증강으로 따라잡았는지를 그대로 보여준다(자동 플레이 DEU·RUS 0.92~0.93, GBR 0.65, KOR·USA·JPN 0.23~0.27). 기술 티어 항은 기술 점수와 중복이라 뺐다.

$$S_{stab} = \text{clamp}\left(\tfrac{250}{N} \sum_{t=1}^{N} w(S_t),\ 0,\ 250\right),\quad w(S) = \begin{cases} 1 & 50 \le S \le 85 \\ 0.5 & S > 85 \\ 0.25 & 35 \le S < 50 \\ -0.5 & 25 \le S < 35 \\ -1 & S < 25\ (\text{폭동}) \end{cases}$$

- 평균 대신 구간 체류 시간을 쓰므로 상한 100에 붙는 것이 이득이 아니다(100 고정이면 125점).
- 폭동 턴당 −30점은 폭동 턴의 가중치 −1로 바뀌었다. 폭동 1턴은 안정 구간 1턴보다 약 4.2점 낮다. 9턴 폭동으로 끝나는 판은 270점이 아니라 37.5점을 잃고, 120턴 중 60턴이 폭동이면 0점이다. 폭동이 언제 났는지는 점수에 영향이 없다.

$$S_{diplo} = \text{clamp}(30 \cdot Allies + 0.5 \max(0, Relations),\ 0,\ 150)\quad(\text{변경 없음})$$

$$S_{tech} = \text{clamp}(50 \cdot (Tier_T - Tier_{start}) + 1 \cdot researched,\ 0,\ 150)$$

- $Tier_{start}$는 저장 파일의 `startTechTier`(DEU·RUS 2, 나머지 1)이고, $researched$는 시작 기술 묶음 밖에서 완료한 연구 수다. 자동 플레이는 모든 국가가 티어 3, 연구 14~15건으로 끝나므로 차이는 시작 티어에서 나온다(티어 1 국가 114점, DEU·RUS 64점).

등급 기준(900/750/600/450)은 그대로다. 10개국 × 시드 5개 자동 플레이 결과는 S 0%, A 20%(USA·GBR), B 60%, C 20%(RUS·IND)다(`BALANCE_PLAN.md` B5).

#### 연장 통치의 "최근 10년 통치 평가" (EXTENDED_RULE_PLAN A6)

공식 등급은 T120에 한 번 계산해 저장하고 다시 계산하지 않는다. T121부터 `getEndingScorecard()`는 같은 다섯 공식을 엔진 히스토리 창(최근 120턴)에 다시 적용한다. 출발점은 캠페인 시작 대신 창의 첫 스냅숏 $b$(T−119 턴 종료 시점)이다. T1~120에서는 창이 캠페인 시작을 포함하므로 지금까지와 같은 경로로 계산하고 결과도 바이트 단위로 같다.

| 항목 | 캠페인 (T≤120) | 창 (T>120) |
|---|---|---|
| 경제 추세비 | $\frac{GDP_T}{Y^{pot}_T} \cdot m$ ($m$ = 시작 배수, 시작 시 1) | $\left(\frac{GDP_T}{Y^{pot}_T} \cdot m\right) / \left(\frac{GDP_b}{Y^{pot}_b} \cdot m\right)$: 창 시작 때의 추세 대비 위치를 1로 본다. 창 시작 스냅숏이 T121 이전(T241 이전에 끝나는 창)이면 분모를 1로 둔다. T121에 잠재 GDP를 실제 GDP로 다시 맞추므로 리셋 직후의 위치가 1이기 때문이다 |
| 경제 부채 기준 | 시작 부채비율 | $Debt_b / GDP_b$ |
| 군사 $V$, $L$ | 누적 승패 | $V_T - V_b$, $L_T - L_b$ (창 밖 승패 제외) |
| 군사 억지 비율·보급, 안정도 | 히스토리 평균 | 같은 식(히스토리가 곧 창) |
| 외교 | 현재 동맹·관계 | 같음 |
| 기술 | $Tier_T - Tier_{start}$, 시작 묶음 밖 연구 수 | $Tier_T - Tier_b$, $researched_T - researched_b$ |

$$S_{tech} = \text{clamp}\left(50 \cdot \Delta Tier + 1 \cdot \Delta researched + \min(100,\ 5 \cdot \Delta level_{rep}),\ 0,\ 150\right)$$

- $\Delta level_{rep}$는 반복 연구(A5)로 창 안에서 올린 레벨 수, 곧 네 트랙 레벨 합의 $level_T - level_b$다. 상한 100은 반복 연구만으로 기술 만점에 닿지 않게 하려는 값이다. 레벨마다 기간이 약 20개월로 고정이라 한 창에서 오를 수 있는 레벨은 네 트랙 합쳐 24 안팎이고, 자동 연구는 16~18레벨을 올린다(80~90점). A5가 제안한 30점 상한은 6레벨(창의 4분의 1)에서 차서, 노드를 다 끝낸 T264 이후 기술 영역이 거의 움직이지 않는다.
- 창 기준값은 스냅숏마다 저장한다(`TurnSnapshot.potentialGdp`·`victories`·`defeats`·`techTier`·`techsResearched`·`repeatableLevels`). A6 이전 저장에서 불러온 스냅숏은 앞의 다섯 값이 −1이라 기준으로 쓰지 않는다. `repeatableLevels`가 없는 스냅숏은 반복 연구 이전에 쓴 것이므로 0으로 읽는다. 기준은 값이 있는 가장 오래된 스냅숏이므로 그런 세이브는 불러온 뒤 플레이한 턴만 평가하다가 120턴이 지나면 정상 창이 된다.
- 창 평균(안정도·억지·보급)은 120턴, 변화량(GDP 추세·승패·기술)은 119개월 간격이다. 창에서 빠진 턴의 스냅숏은 저장하지 않기 때문이다.

### 10.6 심각 취약성(Severe Vulnerability) 판정 기준

아래 중 하나라도 충족하면 해당 런은 "문서화된 심각 취약성"을 가진다:

| 트리거 | 임계값 |
| :--- | :--- |
| `COERCED` | 120턴 누적 강압 이벤트 ≥ 6건 |
| `ALLIES_LOST` | 동맹 이탈 ≥ 1건 |
| `D<0.5` | $D < 0.5$ 누적 ≥ 24개월 |
| `RIOTS` | 안정도 최저치 < 25% 또는 폭동 발생 ≥ 1회 |
| `DEBT` | 최종 부채비율 > 100% |

**검증 어설션**:
- **[A10] No Risk-Free Pure Strategy**: 순수 Militarist·순수 Pacifist 런은 각각 Grade S 미만이거나 §10.6 트리거를 1개 이상 보유해야 한다. (Balanced 런은 혼합 전략이므로 A11로 제약.)
- **[A11] Balanced Best-or-Tied**: Balanced 런 총점 ≥ max(Militarist, Pacifist).

밸런스 형태 어설션(BALANCE_PLAN B6):
- **[A12] 고착 없음**: 세 런 모두 안정도 99.5 이상인 턴이 5% 이하.
- **[A13] 2009년 침체**: Balanced 런의 2009년 성장률(월 성장 복리) ≤ 0%.
- **[A14] 엄격한 등급**: Balanced 런은 A 또는 B(S 아님).
- **[A15] 실업률 하한 체류**: 세 런 모두 실업률 1.5%에 연속 6턴 이하로 머문다.

### 10.7 검증 결과 (2026-10-13 실측, `python3 scripts/verify_game_balance.py`, Exit 0)

| 지표 | Militarist | Capitalist/Pacifist | Balanced |
| :--- | :---: | :---: | :---: |
| 억지 비율 $D$ (최저/평균) | 0.70 / 1.03 | 0.04 / 0.08 | 0.74 / 1.02 |
| 강압 이벤트 (도발/제재) | 1 (0/1) | 41 (27/12) | 1 (0/1) |
| 동맹 이탈 / 조공 | 0 / \$2.4 B | 2 / \$31.5 B | 0 / \$2.8 B |
| 안정도 (최저/최고/종료) | 15.1 / 73.2 / 17.7 | 13.9 / 68.2 / 20.1 | 33.9 / 73.6 / 35.2 |
| 점수 (경제/군사/안정/외교/기술, B5 채점) | 121/200/118/92/0 | 117/50/34/18/150 | 147/178/227/92/104 |
| 총점 · 등급 (B5 채점) | 531.4 · **C** | 368.0 · **D** | 748.4 · **B** |
| 심각 취약성 | RIOTS x10 | COERCED x41, ALLIES_LOST x2, D<0.5 120mo, RIOTS x11 | NONE |

A12~A15: 고착 턴 0/0/0, Balanced 2009년 성장률 −2.3%, Balanced 등급 B(748.4), 하한 체류 0/0/0턴. A1~A15 모두 통과.
