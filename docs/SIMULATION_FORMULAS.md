# Iron Millennium — 시뮬레이션 수학 공식 및 밸런스 명세서 (Simulation Formulas & Balance Specification)

> **문서 버전**: v1.0.0  
> **엔진 타겟**: Android Native Kotlin (`:core:engine`), 100% 로컬 결정론적 연산  
> **세션 스코프**: 120턴 완결형 (2000년 1월 1일 ~ 2009년 12월 31일, 1턴 = 1개월)  
> **적용 규칙**: LLM 환각(Hallucination) 배제, 고정소수점/클램핑 방어, 0ms 레이턴시 결정론적 시뮬레이션  

---

## 목차 (Table of Contents)
1. [설계 원칙 및 시뮬레이션 프레임워크](#1-설계-원칙-및-시뮬레이션-프레임워크)
2. [거시 경제 및 재정 시뮬레이션 수식 (Macroeconomics & Fiscal)](#2-거시-경제-및-재정-시뮬레이션-수식)
3. [군사 및 전투 판정 공식 (Military & Combat Resolution)](#3-군사-및-전투-판정-공식)
4. [국내 정치 및 사회 안정도 동학 (Domestic Politics & Stability)](#4-국내-정치-및-사회-안정도-동학)
5. [양자 외교 및 국제 정세 함수 (Diplomatic Relations Dynamics)](#5-양자-외교-및-국제-정세-함수)
6. [Kotlin 시뮬레이션 엔진 참조 구현 (Kotlin Engine Reference)](#6-kotlin-시뮬레이션-엔진-참조-구현)
7. [120턴 밸런스 튜닝 및 초기 국가 매트릭스 (120-Turn Calibration Spec)](#7-120턴-밸런스-튜닝-및-초기-국가-매트릭스)

---

## 1. 설계 원칙 및 시뮬레이션 프레임워크

### 1.1 하이브리드 결정론 (Deterministic Engine Principle)
- **수치 무결성**: 자원, 세수, GDP, 전투 피해, 지지율, 외교 관계도는 **100% Kotlin 순수 함수(Pure Functions)**로 연산한다.
- **AI 격리**: 온디바이스 SLM(Qwen 2.5 / Gemma 2)은 엔진이 계산한 `NationState` 스냅샷을 읽고 서술(브리핑, 대화, 사건 묘사)만 수행하며, 수치를 직접 변경하지 못한다.
- **멱등성과 재현성**: 동일한 시드(Seed)와 플레이어 명령 입력 시 120턴 동안 동일한 상태 궤적을 보장한다.

### 1.2 수치 연산 및 클램핑 규약 (Numerical Sanity & Invariants)
모든 부동소수점 연산은 부동소수점 오차 누적을 방지하고 불가능한 상태(Division by Zero, NaN, 무한 발산)를 원천 차단하기 위해 엄격한 불변식을 적용한다.

| 지표 | 내부 저장 타입 | 허용 범위 (Bounds) | 오버플로/결손 처리 규약 |
| :--- | :--- | :--- | :--- |
| **안정도 (`stability`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **지지율 (`public_opinion`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **보급 수준 (`supply_level`)** | `Int` | `[0, 100]` | `coerceIn(0, 100)` |
| **양자 관계도 (`relations`)** | `Int` | `[-100, 100]` | `coerceIn(-100, 100)` |
| **전략 자원 비축량 (`stockpile`)**| `Double` | `[0.0, 10,000,000.0]` | 결손 시 0.0 고정 후 패널티 산출 |
| **국고 잔고 (`money`)** | `Double` | `[-100T, 1,000T]` | 마이너스 진입 시 국가 부도 카운트다운 |
| **GDP 성장률 (`gdp_growth`)** | `Double` | `[-30.0, 30.0]` | 월간 변동 폭 상한 $\pm 2.5\%$p 제한 |
| **인플레이션율 (`inflation`)** | `Double` | `[-10.0, 100.0]` | 극단적 디플레이션/초인플레이션 방어 |
| **실업률 (`unemployment`)** | `Double` | `[1.0, 40.0]` | 자연실업률 하한 1.0% 보장 |

### 1.3 월간 틱(Monthly Tick) 실행 파이프라인
매 턴(1개월)은 다음 순서로 엄격히 순차 실행된다:

```mermaid
flowchart TD
    A[Turn Start: t] --> B[Phase 1: 자원 생산 및 유지비 정산]
    B --> C[Phase 2: 거시경제 갱신 GDP, 실업, 물가, 세수]
    C --> D[Phase 3: 국정 운영 집중 정책 지연 효과 반영]
    D --> E[Phase 4: 군사 보급선 감쇄 및 전투 판정]
    E --> F[Phase 5: 국내 정치 지지율, 안정도 및 폭동 체크]
    F --> G[Phase 6: 외교 관계도 자연 표류 및 조약 정산]
    G --> H[Phase 7: 승리/패배 및 역사 이벤트 트리거 검증]
    H --> I[Turn Snapshot 생성 -> SLM 내러티브 큐 전달]
```

---

## 2. 거시 경제 및 재정 시뮬레이션 수식

### 2.1 월간 GDP 성장 동학 (Monthly GDP Dynamics)
연간 GDP(Gross Domestic Product)를 12개월에 걸쳐 현실적으로 성장/수축시키기 위해 잠재성장률($g^*$)과 단기 경기변동 충격 요소를 합성한다.

#### (1) 월간 성장률 산정식
월간 유효 GDP 성장률 $g_{m, t}$는 다음과 같이 정의된다:

$$g_{m, t} = \frac{g_{base}}{12} + \Delta g_{R\&D} + \Delta g_{Capital} + \Delta g_{Stability} + \Delta g_{Trade} - \Delta g_{Shock}$$

각 구성 항의 수학적 정의:
1. **기본 잠재성장률 항**:
   $$\frac{g_{base}}{12} \quad (g_{base} \in [0.015, 0.080] \text{ 국가별 고유 잠재치})$$
2. **기술 연구 기여도**:
   $$\Delta g_{R\&D} = 0.0005 \times \text{TechTier} + 0.0001 \times \min(\text{ActiveProjectsCount}, 3)$$
3. **인프라/설비 자본 투자 기여도**:
   $$\Delta g_{Capital} = 0.0015 \times \left( \frac{\text{InfraSpend}_t}{\text{BaselineSpend}} - 1.0 \right) \quad (\text{범위: } [-0.002, 0.003])$$
4. **사회 안정도 영향**:
   $$\Delta g_{Stability} = 0.0020 \times \left( \frac{\text{Stability}_t - 50}{50} \right)$$
5. **무역수지 기여도**:
   $$\Delta g_{Trade} = 0.0010 \times \frac{\text{TradeBalance}_t}{\text{MonthlyGDP}_{t-1}}$$
6. **돌발 경제 충격 (금융위기, 유가 폭등, 제재 등)**:
   $$\Delta g_{Shock} \ge 0$$

#### (2) 월간 명목 GDP 갱신
$$\text{GDP}_{t} = \text{GDP}_{t-1} \times (1.0 + g_{m, t})$$
$$\text{MonthlyGDP}_{t} = \frac{\text{GDP}_{t}}{12}$$

---

### 2.2 세수 및 재정 수지 (Tax Revenue & Fiscal Balance)

#### (1) 월간 조세 수입 공식
국가의 월간 세수 $R_{tax, t}$는 유효세율($\tau_{eff}$), 제도적 징세 효율성, 경제 안정도에 의해 결정된다:

$$R_{tax, t} = \text{MonthlyGDP}_t \times \tau_{eff} \times (1.0 - \text{EvasionRate}_t)$$

- **유효세율**: 기본 법정세율 $\tau_{base}$ (예: 대한민국 0.22, 미국 0.19, 북유럽 0.35)
- **탈세 및 징세 누수율 ($\text{EvasionRate}$)**:
  $$\text{EvasionRate}_t = \text{BaseEvasion} + 0.15 \times \left( 1.0 - \frac{\text{Stability}_t}{100} \right) + 0.05 \times \text{CorruptionTier}$$
  - $\text{BaseEvasion} \in [0.05, 0.25]$ (선진국 0.05, 개도국 0.15~0.25)
  - 안정도가 20%로 급락하면 탈세율이 최대 $+12\%$p 폭증하여 세수 급감.

#### (2) 국가 채무 및 이자 비용 (National Debt & Debt Service)
누적 국가 채무 $\text{Debt}_t$에 대한 월간 이자 지출 $Expense_{interest, t}$는 국가 부채 비율에 따른 신용 프리미엄을 반영한다:

$$\text{DebtRatio}_t = \frac{\text{Debt}_{t-1}}{\text{GDP}_{t-1}}$$

국채 연이율 $r_{debt, t}$:
$$r_{debt, t} = r_{sovereign\_base} + \text{CreditSpread}(\text{DebtRatio}_t)$$

$$\text{CreditSpread}(x) = 
\begin{cases} 
0.0 & \text{if } x \le 0.60 \\
0.03 \times (x - 0.60) & \text{if } 0.60 < x \le 1.00 \\
0.012 + 0.10 \times (x - 1.00)^2 & \text{if } x > 1.00 \quad (\text{비선형 가산금리 폭등})
\end{cases}$$

월간 이자 상환액:
$$Expense_{interest, t} = \text{Debt}_{t-1} \times \frac{r_{debt, t}}{12}$$

---

### 2.3 군사 유지비 및 국가 고정 지출 (Expenditures)

#### (1) 군사 유지비 산정식 ($Expense_{military}$)
각 군종 및 사령부 편제에 따른 월간 유지비는 기본 화폐 유지비와 전략 자원 소모로 구성된다:

$$\text{Expense}_{military, t} = \sum (\text{Count}_k \times \text{Cost}_k) \times \left( 0.7 + 0.3 \times \frac{\text{SupplyLevel}_t}{100} \right)$$

| 편제 단위 | 단위 명칭 | 기본 월간 비용 (USD) | 필수 자원 소모 (월간) |
| :--- | :--- | :--- | :--- |
| 육군 사단 | `army_divisions` | \$18,000,000 | 석유 2.0, 철강 1.5 |
| 해군 전단/함대 | `navy_fleets` | \$45,000,000 | 석유 5.0, 철강 4.0, 전자부품 1.5 |
| 전투비행단 | `air_wings` | \$35,000,000 | 석유 4.5, 전자부품 3.0, 희토류 1.0 |
| 특수작전 여단 | `special_forces` | \$12,000,000 | 석유 0.5, 전자부품 1.0 |
| 사이버전 역량 | `cyber_capacity` | $\text{Tier} \times \$8,000,000$ | 전자부품 $2.0 \times \text{Tier}$ |

> **전시 동원 상태 가산**: 전쟁 중(`is_at_war == true`)일 경우 작전 탄약 및 유류 소모로 인해 군사 유지비와 자원 소모량이 **$1.8\text{배}$**로 증가한다.

#### (2) 월간 총 국고 수지 ($\Delta Money_t$)
$$\Delta Money_t = R_{tax, t} + \text{TradeBalance}_t - Expense_{military, t} - Expense_{interest, t} - Expense_{admin} - Expense_{R\&D}$$

$$Money_t = Money_{t-1} + \Delta Money_t$$

- $Money_t < 0$ 발생 시:
  - 부족분은 국채로 자동 전환: $Debt_t = Debt_{t-1} + |\Delta Money_t|$
  - 만약 $Debt_t / GDP_t > 1.60$ (채무비율 160% 초과) 상태에서 $Money_t < -\$100\text{B}$ 도달 시 **국가 부도(Default) 카운트다운(3턴)** 진입.

---

### 2.4 인플레이션과 실업률 상충 동학 (Phillips Curve & Okun's Law)

#### (1) 오쿤의 법칙 (Okun's Law) 기반 실업률 갱신
경제 성장률이 잠재성장률보다 높으면 실업률이 하락하고, 미달하면 실업률이 상승한다:

$$\Delta Unemployment_t = -0.35 \times \left( g_{annualized, t} - g_{base} \right) + 0.05 \times (\text{Unemployment}_{t-1} - U^*)$$

- $g_{annualized, t} = g_{m, t} \times 12$
- $U^*$: 자연실업률 (기본값 3.5%)
- 상하한 제한: $\text{Unemployment}_t = \text{clamp}(\text{Unemployment}_{t-1} + \frac{\Delta Unemployment_t}{12}, 1.0, 40.0)$

#### (2) 수정 필립스 곡선 (Modified Phillips Curve) 물가 상승률
물가상승률 $\pi_t$는 화폐 공급 증가, 실업률 갭, 수입 물가(석유 쇼크)의 복합 함수이다:

$$\pi_t = \pi_{expected} - \beta \cdot (Unemployment_t - U^*) + \gamma \cdot \text{DeficitRatio}_t + \delta \cdot \text{OilShockFactor}_t$$

- $\beta = 0.25$ (실업률 하락 시 임금 주도 인플레이션 압력)
- $\gamma = 0.15$ (재정 적자의 화폐화 압력: $\text{DeficitRatio} = \max(0, -\Delta Money_t / \text{MonthlyGDP}_t)$)
- $\delta = 0.04$ (석유 자원 고갈 시 수입 물가 충격 승수: $\text{OilShockFactor} = \max(0, 1.0 - \text{OilStock}_t / \text{Demand})$)
- $\text{Inflation}_t = \text{clamp}(\pi_t, -5.0\%, 50.0\%)$

---

### 2.5 전략 자원 수급 및 결손 패널티 (Strategic Resources Equations)

#### (1) 자원별 월간 수지 방정식
각 전략 자원 $r \in \{\text{steel}, \text{oil}, \text{rare\_earth}, \text{electronics}\}$에 대해:

$$\text{Supply}_{r, t} = \text{Production}_{r, t} + \text{Imports}_{r, t}$$
$$\text{Demand}_{r, t} = \text{CivilianUse}_{r, t} + \text{MilitaryMaintenance}_{r, t} + \text{ProcurementUse}_{r, t} + \text{Exports}_{r, t}$$
$$\text{NetResource}_{r, t} = \text{Supply}_{r, t} - \text{Demand}_{r, t}$$
$$\text{Stockpile}_{r, t} = \max(0.0, \text{Stockpile}_{r, t-1} + \text{NetResource}_{r, t})$$

#### (2) 민간 경제 자원 소모량
- $\text{CivilianUse}_{steel} = 0.08 \times \text{IndustrialCapacityTier} \times (\text{MonthlyGDP}_t / 10^9)$
- $\text{CivilianUse}_{oil} = 0.12 \times (\text{MonthlyGDP}_t / 10^9)$
- $\text{CivilianUse}_{rare\_earth} = 0.02 \times \text{TechTier} \times (\text{MonthlyGDP}_t / 10^9)$
- $\text{CivilianUse}_{electronics} = 0.06 \times \text{TechTier} \times (\text{MonthlyGDP}_t / 10^9)$

#### (3) 자원 결손율 (Deficit Ratio) 및 디버프 매트릭스
$\text{Stockpile}_{r, t} == 0$ 이고 $\text{NetResource}_{r, t} < 0$ 인 경우, 자원 결손율 $\theta_r$이 발생한다:

$$\theta_r = \frac{|\text{NetResource}_{r, t}|}{\text{Demand}_{r, t}} \quad (\theta_r \in [0.0, 1.0])$$

| 결손 자원 | 주요 디버프 효과 (수학적 패널티) |
| :--- | :--- |
| **석유 (`oil`) 결손** | - 군사 전투 효율: $\times (1.0 - 0.60 \times \theta_{oil})$<br/>- 군 보급 감소: 월간 보급 수준 $-8.0 \times \theta_{oil}$<br/>- GDP 성장률: $-1.2\% \times \theta_{oil}$ |
| **철강 (`steel`) 결손** | - 군수품 생산/인프라 건설 속도: $-75\% \times \theta_{steel}$<br/>- 장비 보충률(Reinforcement Rate): $-50\% \times \theta_{steel}$ |
| **희토류 (`rare_earth`) 결손** | - 신규 첨단 연구(R&D) 진척 속도: $-60\% \times \theta_{rare\_earth}$<br/>- 스마트 탄약/정밀 유도무기 공급 불가 (공군 공격력 $-25\%$) |
| **전자부품 (`electronics`) 결손**| - 사이버전 역량 티어 1단계 임시 강등<br/>- 최첨단 비행단/함대 가동률 저하: 전투력 $-40\% \times \theta_{elec}$ |

---

## 3. 군사 및 전투 판정 공식

### 3.1 4대 전술 교리 상성 매트릭스 (Tactical Doctrine Affinity Matrix)

전투 교전 시 사령관이 선택한 교리에 따라 승수가 결정된다.

```mermaid
graph LR
    M[전격 기동 Maneuver] -->|우세 1.25x| DD[종심 방어 Deep Defense]
    DD -->|우세 1.25x| SO[특수전 침투 Special Ops]
    SO -->|우세 1.25x| FP[화력 집중 Firepower]
    FP -->|우세 1.25x| M
```

#### 전술 교리 상성 계수 표 ($M_{affinity}[Attacker, Defender]$)
| 공격측 \ 방어측 | 전격 기동 (`Maneuver`) | 화력 집중 (`Firepower`) | 특수전 침투 (`Special Ops`) | 종심 방어 (`Deep Defense`) |
| :--- | :---: | :---: | :---: | :---: |
| **전격 기동 (`Maneuver`)** | 1.00 | 0.80 | 1.10 | **1.25** |
| **화력 집중 (`Firepower`)** | **1.25** | 1.00 | 0.80 | 1.10 |
| **특수전 침투 (`Special Ops`)** | 0.90 | **1.25** | 1.00 | 0.80 |
| **종심 방어 (`Deep Defense`)** | 0.80 | 0.90 | **1.25** | 1.00 |

- 교리 숙련도($Proficiency \in [0.0, 0.30]$)가 추가될 경우:
  $$M_{tactical} = M_{affinity}[A, D] \times (1.0 + Proficiency_A - Proficiency_D)$$

---

### 3.2 보급 수준(Supply Level) 감쇄 및 전투 효율 곡선

#### (1) 보급 수준 월간 감쇄 및 충원 방정식
$$\text{Supply}_{t} = \text{clamp}\left( \text{Supply}_{t-1} + \Delta S_{replenish} - D_{decay}, 0, 100 \right)$$

- **월간 보급 소모 및 감쇄 요인 ($D_{decay}$)**:
  $$D_{decay} = D_{base} + D_{distance} + D_{interdiction} + D_{oil\_deficit}$$
  - $D_{base} = 3.0$ (평시 기본 소모) 또는 $8.0$ (전시 기본 소모)
  - $D_{distance} = 2.5 \times \text{OperationalRadiusTier}$ (원정 작전 반경 0~3)
  - $D_{interdiction} = 6.0 \times (1.0 - \text{AirDominance}) + 4.0 \times \text{EnemySpecialForcesThreat}$
  - $D_{oil\_deficit} = 15.0 \times \theta_{oil}$

- **보급선 충원 및 병참 요인 ($\Delta S_{replenish}$)**:
  $$\Delta S_{replenish} = 10.0 \times \left( \frac{\text{InfraLevel}}{5} \right) \times (1.0 - 0.5 \times \text{FrontlineContested})$$

#### (2) 보급 수준에 따른 유효 전투 효율 (Sigmoid Supply Factor)
보급이 50% 이하로 내려가면 장비 가동률과 탄약 부족으로 효율이 급격히 붕괴하는 시그모이드(Sigmoid) 곡선을 적용한다:

$$F_{supply}(S) = \frac{1.0}{1.0 + e^{-0.08 \times (S - 45)}}$$

- $S = 100 \implies F_{supply} \approx 0.987$ (최대 효율)
- $S = 80 \implies F_{supply} \approx 0.943$
- $S = 50 \implies F_{supply} \approx 0.598$
- $S = 30 \implies F_{supply} \approx 0.231$ (전투 불능 수준 붕괴)
- $S = 10 \implies F_{supply} \approx 0.063$

---

### 3.3 화력 지수 및 전투 교환비 계산 (Combat Power & Lanchester Exchange)

#### (1) 종합 전투력 (Combat Power, $CP$) 공식
각 교전 주체의 지상 총 전투력 $CP$는 다음과 같이 정의된다:

$$CP = \left[ \sum (\text{DivisionCount} \times \text{BaseStrength}) \times (1.0 + 0.15 \times \text{TechTier}) \right] \times F_{supply}(S) \times M_{tactical} \times M_{air} \times M_{naval}$$

- 사단 기본 위력 ($\text{BaseStrength}$): 보병사단 100, 기계화/기갑사단 220
- $M_{air}$: 공중 지원 승수 (1.0 ~ 1.35)
- $M_{naval}$: 해상 포격/봉쇄 지원 승수 (1.0 ~ 1.20)

#### (2) 란체스터 제곱법칙(Lanchester's Law) 기반 월간 피해 교환비
근현대 원거리 유도/화력전의 특성을 반영하여 란체스터 제곱법칙을 변형 적용한다:

$$\text{DamageDealt}_{A \to B} = K_{lethality} \times \frac{(CP_A)^{1.25}}{(CP_B)^{0.25} + \epsilon}$$
$$\text{DamageDealt}_{B \to A} = K_{lethality} \times \frac{(CP_B)^{1.25}}{(CP_A)^{0.25} + \epsilon}$$

- $K_{lethality} = 0.08$ (월간 소모율 조절 상수)
- $\epsilon = 1.0$ (0으로 나누기 방지)

#### (3) 인명 사상자(Casualties) 및 장비 손실(Equipment Loss) 분리
받은 피해량($Damage$)을 사상자와 기동 장비 손실로 세분화한다:

1. **병력 사상자 (천 명 단위)**:
   $$\text{Casualties} = Damage \times 0.65 \times (1.0 - 0.08 \times \text{MedicalTechTier})$$
2. **사단 내 중장비 손실률 (전차/야포)**:
   $$\text{EquipmentLossRatio} = \min\left(0.40, \frac{Damage}{\text{TotalStrength}} \times 1.20\right)$$
   - 손실률이 30%를 초과하는 사단은 전력 보충(Reinforcement) 전까지 전투력 $50\%$ 제한.

---

### 3.4 공중 및 해상 지원 승수 (Air/Naval Support Multipliers)

#### (1) 제공권 비율 (Air Superiority Ratio, $ASR$)
전역 내 비행단 수량 및 기술 티어에 기반한 제공권 지수:

$$ASR = \frac{\text{FriendlyAirWings} \times (1.0 + 0.25 \times \text{AirTechTier})}{\text{FriendlyAirWings} \times (1.0 + 0.25 \times \text{AirTechTier}) + \text{EnemyAirWings} \times (1.0 + 0.25 \times \text{EnemyAirTech}) + 0.01}$$

- **공중 지원 승수 ($M_{air}$)**:
  $$M_{air} = 0.75 + 0.60 \times ASR \quad (M_{air} \in [0.75, 1.35])$$
  - 적군이 완전한 제공권을 장악한 경우 ($ASR \to 0$): 아군 지상 전투력 **-25% 페널티** ($0.75$)
  - 아군이 완전한 제공권을 장악한 경우 ($ASR \to 1$): 아군 지상 전투력 **+35% 보너스** ($1.35$)

#### (2) 제해권 및 해상 포격 승수 ($M_{naval}$)
해안 전선 교전 시 해군 함대의 화력 투사:

$$M_{naval} = 1.0 + 0.04 \times \min(\text{CoastalFleetsCount}, 5) \times \text{NavalDominanceRatio} \quad (M_{naval} \in [1.0, 1.20])$$

- 해상 봉쇄(Blockade) 성공 시: 적국의 월간 무역수지 $\text{TradeBalance}$ **$-60\%$ 삭감**, 석유 수입량 **$0$** 강제.

---

## 4. 국내 정치 및 사회 안정도 동학

### 4.1 월간 안정도(Stability) 및 지지율(Public Opinion) 변동 방정식

#### (1) 국정 지지율 변동 방정식 ($\Delta PublicOpinion_t$)
국민 지지율은 경제 성과, 전쟁 상황, 물가 및 실업 고통에 즉각적으로 반응한다:

$$\Delta PO_t = \Delta PO_{econ} + \Delta PO_{war} + \Delta PO_{scandal} - \lambda_{reversion} \cdot (PO_{t-1} - PO_{baseline})$$

1. **경제 성과 기여 항**:
   $$\Delta PO_{econ} = 1.2 \times (g_{annualized, t} - 3.0) - 0.8 \times (\text{Inflation}_t - 2.5) - 1.5 \times (\text{Unemployment}_t - 4.0)$$
   - 예: 성장률 5%, 물가 2%, 실업률 3.5% $\implies \Delta PO_{econ} = 1.2(2) - 0.8(-0.5) - 1.5(-0.5) = +3.55\%$p.
2. **전시 상황 기여 항**:
   $$\Delta PO_{war} = 
   \begin{cases} 
   +4.0 & \text{전선 돌파 및 승전 턴} \\
   -6.0 & \text{영토 상실 및 대규모 패전 턴} \\
   -0.5 \times \text{WarMonths} & \text{전쟁 장기화에 따른 피로도 (매달 누적 감점)}
   \end{cases}$$
3. **부패/스캔들 페널티**: $\Delta PO_{scandal} \in [-15, 0]$ (돌발 이벤트 선택지 영향)
4. **평균 회귀 계수**: $\lambda_{reversion} = 0.05$ (극단치에서 기준 지지율 50%로 서서히 수렴)

$$PO_t = \text{clamp}(PO_{t-1} + \Delta PO_t, 0, 100)$$

#### (2) 국가 안정도 변동 방정식 ($\Delta Stability_t$)
사회 안정도는 국민 지지율, 야당의 적대성, 치안 예산 및 빈곤층 불만에 의해 결정된다:

$$\Delta Stability_t = 0.25 \times (PO_t - Stability_{t-1}) - 0.15 \times \text{OppositionStrength}_t + \text{PolicyFactor}_t - \text{RiotPenalty}_t$$

$$Stability_t = \text{clamp}(Stability_{t-1} + \Delta Stability_t, 0, 100)$$

---

### 4.2 파업, 시위, 체제 위기 트리거 (Strike & Crisis Triggers)

매 턴 종료 시 `Stability`와 `PublicOpinion` 수치에 따라 사회 위기 상태 머신이 즉시 발동한다.

```mermaid
stateDiagram-v2
    [*] --> Normal: Stability >= 50%
    Normal --> WorkerStrike: Stability < 50%
    WorkerStrike --> MassRiots: Stability < 35%
    MassRiots --> RegimeCrisis: Stability < 20%
    RegimeCrisis --> StateCollapse: 3턴 연속 Stability < 20%
    
    WorkerStrike --> Normal: Stability 회복
    MassRiots --> WorkerStrike: Stability 회복
    RegimeCrisis --> MassRiots: Stability 회복
```

| 위기 단계 | 발동 조건 | 시뮬레이션 영향 (결정론적 디버프) | 회복/해제 조건 |
| :--- | :--- | :--- | :--- |
| **1단계: 노동자 총파업 (`WorkerStrike`)** | `Stability < 50%` | - 월간 GDP 성장률 $-1.5\%$p<br/>- 세수 효율 $-10\%$ 누수<br/>- 철강/전자부품 생산량 $-30\%$ | `Stability >= 55%` 회복 시 해제 |
| **2단계: 전국 폭동 및 치안 마비 (`MassRiots`)** | `Stability < 35%` | - 국정 지지율 매달 $-3\%$p 강제 하락<br/>- 군 보급 감쇄율 $+10.0$ (물류망 봉쇄)<br/>- 정치력(PP) 월간 획득량 $0$ 고정 | `Stability >= 40%` 회복 시 해제 |
| **3단계: 정권 붕괴 위기 (`RegimeCrisis`)** | `Stability < 20%` | - 계엄령 선포 강제 선택지 팝업<br/>- 군부 쿠데타 또는 의회 탄핵 카운트다운 시작 (`collapse_counter = 3`) | `Stability >= 25%` 회복 시 카운터 초기화 |
| **최종: 국가 붕괴 (`StateCollapse`)** | 카운터 `0` 도달 | **게임 오버 (Game Over - 내전 또는 정권 전복)** | - |

---

### 4.3 국정 운영 초점(Policy Focus) 시차 지연 효과 (Exponential Smoothing)

플레이어가 이번 턴에 선택한 국정 중점(예: "반도체 벤처 육성", "복지망 확충", "방위비 증강")은 현실 정치를 반영하여 **즉각 반영되지 않고 3~6개월에 걸쳐 점진적으로 가시화**된다.

#### 1차 관성계 (First-Order Exponential Smoothing) 공식
$$E_t = \alpha \cdot TargetEffect + (1.0 - \alpha) \cdot E_{t-1}$$

- 평활 계수 $\alpha$:
  $$\alpha = 1.0 - e^{-\frac{1}{\tau_{lag}}}$$
- $\tau_{lag}$: 정책별 지연 시상수 (Time Constant, 개월 단위)
  - 경제/인프라 정책: $\tau_{lag} = 6.0$ ($\alpha \approx 0.153$) $\implies$ 약 4~6개월 후 63% 도달
  - 군비 증강 정책: $\tau_{lag} = 4.0$ ($\alpha \approx 0.221$) $\implies$ 약 3~4개월 후 63% 도달
  - 조세/긴급 복지: $\tau_{lag} = 2.0$ ($\alpha \approx 0.393$) $\implies$ 약 2개월 후 체감 효과 발생

#### 정책 전환 반동 비용 (Policy Switching Cost)
- 활성화된 Policy Focus를 중도 변경 시:
  $$\text{Penalty}_{switching} = 40 \text{ Political Power (PP) 소모} + \text{안정도 } -3\%$$
  - 정책의 일관성 없는 변경을 억제하고 장기 전략 수립을 유도한다.

---

## 5. 양자 외교 및 국제 정세 함수

### 5.1 양자 관계도(Bilateral Relations, -100 ~ +100) 변동 함수

국가 $i$와 국가 $j$ 간의 월간 관계도 변동량 $\Delta R_{i, j, t}$는 4대 축의 합으로 결정된다:

$$\Delta R_{i, j, t} = \Delta R_{ideology} + \Delta R_{trade} - \Delta R_{border} - \Delta R_{action} - \lambda_{decay} \cdot (R_{i, j, t-1} - R_{equilibrium})$$

#### (1) 이념적 거리 항 ($\Delta R_{ideology}$)
두 국가의 체제 이념 간 친화도 매트릭스:

| 국가 $i$ 체제 \ 국가 $j$ 체제 | 민주주의 (`Democracy`) | 권위주의 (`Authoritarian`) | 공산주의 (`Communist`) | 군사정권 (`MilitaryJunta`) |
| :--- | :---: | :---: | :---: | :---: |
| **민주주의** | $+0.40$ | $-0.20$ | $-0.40$ | $-0.30$ |
| **권위주의** | $-0.20$ | $+0.30$ | $+0.10$ | $+0.20$ |
| **공산주의** | $-0.40$ | $+0.10$ | $+0.50$ | $-0.10$ |
| **군사정권** | $-0.30$ | $+0.20$ | $-0.10$ | $+0.30$ |

#### (2) 상호 무역 의존도 기여 항 ($\Delta R_{trade}$)
두 국가 간의 월간 교역량이 클수록 상호 의존성에 의해 관계도가 개선된다:

$$\Delta R_{trade} = 1.5 \times \frac{\text{BilateralTradeVolume}_{i, j, t}}{\min(\text{MonthlyGDP}_i, \text{MonthlyGDP}_j)}$$
- 범위: $[0.0, +1.2]$ (월간 최대 $+1.2$점씩 자연 상승)

#### (3) 국경 군사 긴장도 감점 항 ($\Delta R_{border}$)
접경 지역에 전진 배치된 사단 수와 위협 수준:

$$\Delta R_{border} = 0.15 \times \max\left(0, \text{StationedBorderDivisions} - \text{ToleratedLimit}\right)$$
- 완충 지대 조약 없이 대규모 병력 집결 시 매달 $-1.5 \sim -3.0$점씩 관계 급랭.

#### (4) 외교적 조약 위반 및 첩보 공작 발각 충격 ($\Delta R_{action}$)
- 비밀 첩보 공작 적발: $-25 \text{ 점 즉각 삭감}$
- 불가침 조약 일방 파기: $-50 \text{ 점 즉각 삭감}$
- 경제 제재 선포: $-30 \text{ 점 즉각 삭감}$

---

### 5.2 외교적 상태 전이 임계값 (State Transition Thresholds)

양자 관계도 점수($R \in [-100, +100]$)에 따라 허용되는 외교 행위와 자동 조약 체결 상태가 변경된다:

```mermaid
stateDiagram-v2
    direction LR
    War: 전쟁 (-100 ~ -70)
    Hostile: 적대/냉전 (-69 ~ -30)
    Neutral: 중립/경쟁 (-29 ~ +29)
    Friendly: 우호/협력 (+30 ~ +69)
    Allied: 동맹/혈맹 (+70 ~ +100)

    War --> Hostile: 휴전 협정 체결
    Hostile --> War: 선전포고 / 국경 도발
    Hostile --> Neutral: 관계 개선 조약
    Neutral --> Hostile: 무역 마찰 / 제재
    Neutral --> Friendly: FTA / 문화 교류
    Friendly --> Neutral: 경쟁 심화
    Friendly --> Allied: 상호방위조약 체결
    Allied --> Friendly: 동맹 불이행
```

| 외교 등급 | 점수 범위 | 가능한 외교 명령 및 고유 혜택/제약 |
| :--- | :---: | :--- |
| **전쟁 (`War`)** | `[-100, -70]` | - 무역 전면 중단, 영공/영해 폐쇄, 전면 지상 침공 가능<br/>- 평화 협상 시 안정도 70% 이상 요구 |
| **적대 (`Hostile`)** | `[-69, -30]` | - 전략물자 금수 조치, 비자 발급 제한, 첩보 공작 성공률 $+20\%$ 가산 |
| **중립 (`Neutral`)** | `[-29, +29]` | - 기본 무역 가능, 통상 무역 협정 체결 가능 |
| **우호 (`Friendly`)** | `[+30, +69]` | - 자유무역협정(FTA) 체결 가능 (양국 무역 수익 $+20\%$ 증가)<br/>- 군사 무기/기술 라이선스 구매 가능 |
| **동맹 (`Allied`)** | `[+70, +100]` | - 상호방위조약(Mutual Defense Pact): 침공당할 시 자동 참전<br/>- 군사 첩보 및 레이더 정찰 정보 100% 공유 |

---

## 6. Kotlin 시뮬레이션 엔진 참조 구현

안드로이드 네이티브 엔진(`:core:engine`)에 직접 탑재되는 핵심 연산 순수 함수와 데이터 클래스 명세입니다.

```kotlin
package com.ironmillennium.core.engine.simulation

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// ==========================================
// 1. Data Contract Definitions
// ==========================================

data class ResourcePool(
    val manpower: Int,
    val steel: Double,
    val oil: Double,
    val rareEarth: Double,
    val electronics: Double,
    val money: Double,
    val politicalPower: Int
)

data class EconomicIndicators(
    val gdpGrowthAnnualized: Double,
    val nominalGdp: Double,
    val inflation: Double,
    val unemployment: Double,
    val tradeBalance: Double,
    val nationalDebt: Double
)

data class MilitaryForce(
    val armyDivisions: Int,
    val navyFleets: Int,
    val airWings: Int,
    val specialForces: Int,
    val cyberCapacity: Int,
    val supplyLevel: Int,
    val doctrineProficiency: Double = 0.10
)

data class DomesticPolitics(
    val stability: Int,
    val publicOpinion: Int,
    val policyFocus: String,
    val policyFocusProgress: Double,
    val oppositionStrength: Int,
    val strikeTurnsLeft: Int = 0
)

enum class TacticalDoctrine {
    MANEUVER, FIREPOWER, SPECIAL_OPS, DEEP_DEFENSE
}

// ==========================================
// 2. Pure Math Simulation Engine
// ==========================================

object SimulationMathEngine {

    // --- Macroeconomics Calculator ---

    fun calculateMonthlyGdpGrowth(
        basePotentialGrowth: Double,
        techTier: Int,
        stability: Int,
        tradeBalance: Double,
        nominalGdp: Double,
        crisisShock: Double = 0.0
    ): Double {
        val monthlyBase = basePotentialGrowth / 12.0
        val techContrib = 0.0005 * techTier
        val stabilityContrib = 0.0020 * ((stability - 50.0) / 50.0)
        val tradeContrib = 0.0010 * (tradeBalance / (nominalGdp / 12.0).coerceAtLeast(1.0))
        
        val netGrowth = monthlyBase + techContrib + stabilityContrib + tradeContrib - crisisShock
        return netGrowth.coerceIn(-0.025, 0.025) // 월간 최대 +-2.5%p 클램핑
    }

    fun calculateTaxRevenue(
        monthlyGdp: Double,
        baseTaxRate: Double,
        stability: Int,
        corruptionTier: Int
    ): Double {
        val evasion = (0.05 + 0.15 * (1.0 - stability / 100.0) + 0.05 * corruptionTier).coerceIn(0.05, 0.50)
        return monthlyGdp * baseTaxRate * (1.0 - evasion)
    }

    fun calculateMilitaryMaintenance(
        military: MilitaryForce,
        isAtWar: Boolean
    ): Double {
        val warMultiplier = if (isAtWar) 1.8 else 1.0
        val baseCost = (military.armyDivisions * 18_000_000.0) +
                       (military.navyFleets * 45_000_000.0) +
                       (military.airWings * 35_000_000.0) +
                       (military.specialForces * 12_000_000.0) +
                       (military.cyberCapacity * 8_000_000.0)
        val readinessFactor = 0.70 + 0.30 * (military.supplyLevel / 100.0)
        return baseCost * readinessFactor * warMultiplier
    }

    // --- Military & Combat Resolver ---

    private val DOCTRINE_MATRIX = mapOf(
        TacticalDoctrine.MANEUVER to mapOf(
            TacticalDoctrine.MANEUVER to 1.00,
            TacticalDoctrine.FIREPOWER to 0.80,
            TacticalDoctrine.SPECIAL_OPS to 1.10,
            TacticalDoctrine.DEEP_DEFENSE to 1.25
        ),
        TacticalDoctrine.FIREPOWER to mapOf(
            TacticalDoctrine.MANEUVER to 1.25,
            TacticalDoctrine.FIREPOWER to 1.00,
            TacticalDoctrine.SPECIAL_OPS to 0.80,
            TacticalDoctrine.DEEP_DEFENSE to 1.10
        ),
        TacticalDoctrine.SPECIAL_OPS to mapOf(
            TacticalDoctrine.MANEUVER to 0.90,
            TacticalDoctrine.FIREPOWER to 1.25,
            TacticalDoctrine.SPECIAL_OPS to 1.00,
            TacticalDoctrine.DEEP_DEFENSE to 0.80
        ),
        TacticalDoctrine.DEEP_DEFENSE to mapOf(
            TacticalDoctrine.MANEUVER to 0.80,
            TacticalDoctrine.FIREPOWER to 0.90,
            TacticalDoctrine.SPECIAL_OPS to 1.25,
            TacticalDoctrine.DEEP_DEFENSE to 1.00
        )
    )

    fun calculateSupplyFactor(supplyLevel: Int): Double {
        // Sigmoid degradation around 45% threshold
        return 1.0 / (1.0 + exp(-0.08 * (supplyLevel - 45.0)))
    }

    fun resolveCombatDamage(
        attackerPower: Double,
        defenderPower: Double,
        attackerSupply: Int,
        attackerDoctrine: TacticalDoctrine,
        defenderDoctrine: TacticalDoctrine
    ): Pair<Double, Double> {
        val doctrineMult = DOCTRINE_MATRIX[attackerDoctrine]?.get(defenderDoctrine) ?: 1.00
        val effectiveAttacker = attackerPower * calculateSupplyFactor(attackerSupply) * doctrineMult
        val effectiveDefender = defenderPower * calculateSupplyFactor(100) // 기본 기준

        val lethality = 0.08
        val damageToDefender = lethality * (effectiveAttacker.pow(1.25) / (effectiveDefender.pow(0.25) + 1.0))
        val damageToAttacker = lethality * (effectiveDefender.pow(1.25) / (effectiveAttacker.pow(0.25) + 1.0))

        return Pair(damageToDefender, damageToAttacker)
    }

    // --- Domestic Stability & Lag Smoothing ---

    fun smoothPolicyFocus(
        currentProgress: Double,
        targetValue: Double = 1.0,
        tauMonths: Double = 4.0
    ): Double {
        val alpha = 1.0 - exp(-1.0 / tauMonths)
        return currentProgress + alpha * (targetValue - currentProgress)
    }

    fun updateStabilityAndOpinion(
        currentStability: Int,
        currentOpinion: Int,
        gdpAnnualGrowth: Double,
        inflation: Double,
        unemployment: Double,
        opposition: Int
    ): Pair<Int, Int> {
        // 지지율 갱신
        val econDelta = 1.2 * (gdpAnnualGrowth - 3.0) - 0.8 * (inflation - 2.5) - 1.5 * (unemployment - 4.0)
        val meanReversion = 0.05 * (currentOpinion - 50.0)
        val newOpinion = (currentOpinion + econDelta - meanReversion).roundToInt().coerceIn(0, 100)

        // 안정도 갱신
        val stabDelta = 0.25 * (newOpinion - currentStability) - 0.15 * (opposition / 10.0)
        val newStability = (currentStability + stabDelta).roundToInt().coerceIn(0, 100)

        return Pair(newStability, newOpinion)
    }
}
```

---

## 7. 120턴 밸런스 튜닝 및 초기 국가 매트릭스

### 7.1 120턴(10개년) 4막 구조 경제/지정학 타임라인

120턴은 1턴=1개월로 진행되며, 플레이어가 지루함을 느끼지 않도록 30턴 주기마다 거시적 패러다임 전환과 위기가 발생한다.

```
+-----------------------------------------------------------------------------------------+
| [제1막: 1~30턴 (2000~2002)] 밀레니엄 여명 & 닷컴 거품 붕괴                              |
| - 세계 거시경제 호황 후 닷컴 버블 조정 (미국/한국 IT주 조정, gdp_growth -1.0%p)           |
| - 2000년 6월 남북정상회담 (한반도 긴장 완화, 대북 관계도 +35 보너스)                       |
| - 2001년 9월 9·11 테러 (미국 참전 및 중동 전선 개시, 유가 급등 OilPrice +40%)            |
+-----------------------------------------------------------------------------------------+
| [제2막: 31~70턴 (2002~2005)] 테러와의 전쟁 & 중국의 폭발적 부상                          |
| - 중국 WTO 가입 효과 본격화: 중국 연 9~11% 폭발적 성장, 전세계 원자재(철강/석유) 흡수      |
| - 이라크 전쟁 발발: 미국 재정적자 급증, 전세계 반전 시위 (민주주의 국가 Stability -10%)   |
| - 4G 무선통신 및 스마트 기술 R&D 테크 티어 2 전환기 개막                                  |
+-----------------------------------------------------------------------------------------+
| [제3막: 71~100턴 (2006~2008)] 원자재 슈퍼사이클 & 글로벌 금융위기                        |
| - 원유 배럴당 \$140 돌파: 산유국(러시아/중동) 국고 폭증 vs 수입국(한국/일본/유럽) 무역적자 |
| - 2008년 9월 리먼 브라더스 파산 & 서브프라임 금융위기: 글로벌 GDP 충격 -4.5%p 폭락      |
| - 대규모 구제금융 및 금리 인하 정책 집행 필요, 국가부채비율(DebtRatio) 급등              |
+-----------------------------------------------------------------------------------------+
| [제4막: 101~120턴 (2008~2009)] 10년 통치 총결산 & 최종 승패 판정                          |
| - G20 정상회의 체제 출범: 다자간 무역 및 통화 스와프 외교                                 |
| - 차세대 스텔스/드론 전력 및 양자/AI 기초 연구 선점 경쟁                                 |
| - 120턴 도달 시 최종 통치 종합 성적표(Ending Scorecard S~F) 산출                         |
+-----------------------------------------------------------------------------------------+
```

---

### 7.2 초기 10대 플레이 가능 국가 기준 데이터 매트릭스 (2000년 1월 1일 기준)

모든 국가는 실제 2000년 1월 역사적 데이터를 바탕으로 120턴 시뮬레이션용으로 정규화되었다.

| 국가코드 | 국가명 | 지도자 | 체제 | 초기 연간GDP (USD) | 국고 (USD) | 국가채무비율 | 육군(사단)/공군(단) | 초기 안정도/지지율 |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **KOR** | 대한민국 | 김대중 | 민주주의 | \$570 B | \$85 B | 18.5% | 28 / 12 | 75% / 68% |
| **USA** | 미국 | 빌 클린턴 | 민주주의 | \$10,250 B | \$450 B | 55.0% | 10 / 48 | 85% / 62% |
| **CHN** | 중국 | 장쩌민 | 공산주의 | \$1,210 B | \$160 B | 22.0% | 75 / 35 | 80% / 75% |
| **RUS** | 러시아 | 블라디미르 푸틴 | 권위주의 | \$260 B | \$12 B | 95.0% | 40 / 22 | 45% / 55% |
| **JPN** | 일본 | 오부치 게이조 | 민주주의 | \$4,880 B | \$320 B | 135.0% | 9 / 18 | 80% / 42% |
| **DEU** | 독일 | 슈뢰더 | 민주주의 | \$1,950 B | \$110 B | 59.0% | 8 / 14 | 82% / 58% |
| **GBR** | 영국 | 토니 블레어 | 민주주의 | \$1,660 B | \$95 B | 41.0% | 6 / 15 | 84% / 65% |
| **FRA** | 프랑스 | 자크 시라크 | 민주주의 | \$1,370 B | \$80 B | 58.0% | 7 / 16 | 78% / 52% |
| **IND** | 인도 | 바지파이 | 민주주의 | \$470 B | \$35 B | 68.0% | 35 / 18 | 60% / 60% |
| **BRA** | 브라질 | 카르도주 | 민주주의 | \$655 B | \$40 B | 65.0% | 12 / 8 | 58% / 48% |

---

### 7.3 승리 조건 및 120턴 최종 국정 결산 점수 (Ending Scorecard)

120턴(2009년 12월)에 생존하여 무사히 도달한 플레이어는 **통치 종합 성적(Total Governance Score, 0~1000점)**을 부여받는다.

$$\text{TotalScore} = S_{economy} + S_{military} + S_{stability} + S_{diplomacy} + S_{tech}$$

1. **경제 성과 점수 ($S_{economy}$, 최대 250점)**:
   $$S_{economy} = 100 \times \left( \frac{\text{GDP}_{120}}{\text{GDP}_0} \right) + 50 \times \left( \frac{\text{Money}_{120}}{\text{BaselineReserve}} \right) - 50 \times \max\left(0, \frac{\text{DebtRatio}_{120} - \text{DebtRatio}_0}{0.5}\right)$$
2. **군사 및 안보 점수 ($S_{military}$, 최대 200점)**:
   $$S_{military} = 50 \times \text{VictoryCount} - 100 \times \text{DefeatCount} + 50 \times \left( \frac{\text{SupplyLevel}_{avg}}{100} \right) + 50 \times (\text{TechTier} - 1)$$
3. **국정 안정 점수 ($S_{stability}$, 최대 250점)**:
   $$S_{stability} = 1.5 \times \text{Stability}_{avg} + 1.0 \times \text{PublicOpinion}_{avg} - 30 \times \text{RiotsOccurredCount}$$
4. **외교적 위상 점수 ($S_{diplomacy}$, 최대 150점)**:
   $$S_{diplomacy} = 30 \times \text{AlliesCount} + 0.5 \times \sum_{j} \max(0, R_{player, j, 120})$$
5. **첨단 기술 혁신 점수 ($S_{tech}$, 최대 150점)**:
   $$S_{tech} = 30 \times \text{Tier} + 10 \times \text{UnlockedTechsCount}$$

#### 등급 및 칭호 매핑 (Rank & Historical Title)
- **900점 이상 (S급 - 세기의 명군)**: *인류 역사의 흐름을 바꾼 불멸의 국부*
- **750 ~ 899점 (A급 - 위대한 정치가)**: *위기를 넘어 국가를 번영으로 이끈 위민 통치자*
- **600 ~ 749점 (B급 - 실용적 지도자)**: *격랑의 21세기 초반을 안정적으로 방어한 노련한 행정가*
- **450 ~ 599점 (C급 - 평범한 정권)**: *체제는 보존하였으나 성장이 정체된 미완의 통치자*
- **450점 미만 (D/F급 - 실패한 정권)**: *부채와 갈등을 후대에 남긴 실정의 지도자*

---

## 8. 결론 및 엔진 구현 체크리스트

1. **상태 불변성 검증**: 모든 턴 업데이트는 원본 객체를 직접 수정하지 않고 Kotlin `copy()` 메서드를 통한 새로운 불변 객체 반환을 보장할 것.
2. **0으로 나누기 방어**: 모든 분모에는 `.coerceAtLeast(1.0)` 또는 `+ epsilon`을 명시하여 안드로이드 앱의 크래시를 방지할 것.
3. **온디바이스 AI 인터페이스 일치**: `NationState`에서 직렬화된 요약 문자열은 최대 1,000자 이내로 압축되어 MediaPipe SLM 프롬프트에 주입될 것.
