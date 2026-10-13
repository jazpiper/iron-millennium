# Iron Millennium — 군사 편제, 전쟁 교리 및 전술 해결 명세서 (Military Formations, Warfare Doctrine & Tactical Resolution Specification)

> **문서 버전**: v2.0.0 (Tactical Balance & Normalized Combat Resolution Overhaul)  
> **엔진 타겟**: Android Native Kotlin (`:core:engine`), 100% 로컬 결정론적 연산  
> **세션 스코프**: 120턴 완결형 (2000년 1월 1일 ~ 2009년 12월 31일, 1턴 = 1개월)  
> **상위 연계 규격**: `docs/GDD.md`, `docs/SIMULATION_FORMULAS.md`, `docs/DATA_SCHEMA.md`, `docs/TECH_TREE.md`  
> **설계 철학**: 하드코어 밀리터리 현실성(Hardcore Realism), 수학적 결정론(Deterministic Math), 다영역 합동작전(JADO)

---

## 목차 (Table of Contents)
1. [설계 원칙 및 전역 시뮬레이션 프레임워크](#1-설계-원칙-및-전역-시뮬레이션-프레임워크)
2. [전군 12대 유닛 아키타입 체계 (Unit Taxonomy & Profiles)](#2-전군-12대-유닛-아키타입-체계)
3. [초기 10대 플레이 가능 국가 전력 편제 (Initial 10 Nations Order of Battle)](#3-초기-10대-플레이-가능-국가-전력-편제)
4. [5단계 전투 해결 라이프사이클 (5-Stage Combat Resolution Lifecycle)](#4-5단계-전투-해결-라이프사이클)
   - [Phase 1: 정찰 및 정보 우위 단계 (Reconnaissance & IDI)](#41-phase-1-정찰-및-정보-우위-단계)
   - [Phase 2: 원거리 타격 및 방공/전자전 단계 (Stand-off Strike & EW)](#42-phase-2-원거리-타격-및-방공전자전-단계)
   - [Phase 3: 기동 및 정규화 란체스터 제병합동 교전 (Normalized Lanchester Combat)](#43-phase-3-기동-및-정규화-란체스터-제병합동-교전)
   - [Phase 4: 병참 소모 및 보급선 차단 단계 (Logistics & Supply Attrition)](#44-phase-4-병참-소모-및-보급선-차단-단계)
   - [Phase 5: 전과 확대 및 UN 휴전 압력 정산 (Exploitation & APS Rebalance)](#45-phase-5-전과-확대-및-un-휴전-압력-정산)
5. [5대 전구 전쟁 화약고 시나리오 (5 Great Theater Flashpoints)](#5-5대-전구-전쟁-화약고-시나리오)
   - [시나리오 1: 한반도 전면전 (Korean Peninsula High-Intensity Conflict)](#51-시나리오-1-한반도-전면전)
   - [시나리오 2: 대만 해협 양안 위기 (Taiwan Strait Crisis)](#52-시나리오-2-대만-해협-양안-위기)
   - [시나리오 3: NATO-러시아 동유럽 국경 분쟁 (NATO-Russia Frontier Tension)](#53-시나리오-3-nato-러시아-동유럽-국경-분쟁)
   - [시나리오 4: 남중국해 항행의 자유 무력 충돌 (South China Sea Clash)](#54-시나리오-4-남중국해-항행의-자유-무력-충돌)
   - [시나리오 5: 인도-파키스탄 카슈미르 분쟁 (India-Pakistan Border Skirmish)](#55-시나리오-5-인도-파키스탄-카슈미르-분쟁)
6. [Kotlin 시뮬레이션 엔진 참조 구현 (`:core:engine`)](#6-kotlin-시뮬레이션-엔진-참조-구현)
7. [밸런스 튜닝 및 스노우볼링 방지 메커니즘 (Balance Calibration & Anti-Stalemate)](#7-밸런스-튜닝-및-스노우볼링-방지-메커니즘)

---

## 1. 설계 원칙 및 전역 시뮬레이션 프레임워크

### 1.1 하이브리드 군사 결정론 (Deterministic Military Resolution)
*Iron Millennium*의 군사 시스템은 21세기 초반(2000~2009년)의 지정학적 무력 충돌을 엄밀한 수학적 모델로 재현한다.
1. **Zero-Hallucination 판정**: 교전 결과, 사상자 수, 함정 침몰, 공중전 손실률, 전선 이동 거리는 100% 로컬 Kotlin 순수 함수로 연산되며 SLM(온디바이스 소형 언어 모델)의 개입을 완전히 차단한다.
2. **AI 내러티브 결합**: SLM은 엔진이 도출한 `CombatResult` 스냅샷(투입 사단, 피해량, 기습 여부, 전선 돌파 상태 등)을 기반으로 워싱턴 포스트, 로이터, 국방부 일일 기밀 브리핑 형태의 몰입형 텍스트를 생성한다.
3. **다영역 합동작전 (Joint All-Domain Operations, JADO)**: 지상군 단독의 단순 수치 비교를 배제하고 지상(Land), 해상(Sea), 공중(Air), 우주/사이버(Cyber/Space)의 4개 영역이 서로를 증폭/상쇄하는 결합 승수 모델을 적용한다.

```mermaid
flowchart TD
    subgraph JADO ["다영역 합동작전 (JADO) 매트릭스"]
        Cyber[사이버/전자전<br/>C4ISR 교란 & 조기경보 레이더 무력화] -->|공중 침투로 확보| Air[공중 우세 ASR<br/>SEAD 방공망 제압 & 근접항공지원 CAS]
        Air -->|대함 유도탄 공격| Sea[해상 제해권<br/>해상교통로 확보 & 상륙 화력지원]
        Sea -->|함포사격 & 토마호크 타격| Land[지상 기동전<br/>기갑 돌파 & 종심 거점 점령]
        Land -->|레이더 기지/비행장 점령| Cyber
    end
```

### 1.2 군사 시스템 상위 연계 규칙
- **SIMULATION_FORMULAS.md 연계**:
  - 정규화 란체스터 제곱법칙(Lanchester Power Law, 지수 1.15/0.15, 분모 +10.0) 기반 화력 교환비.
  - 사상자 정규화: 10개 사단 격전 시 월간 $2,000 \sim 8,000$명 사상자 발생 (기존 47만 명 폭발 버그 완전 해결).
  - 시그모이드(Sigmoid) 보급 계수 ($F_{supply}(S) = \frac{1}{1 + e^{-0.08(S - 45)}}$).
  - 전역 투입 비율 ($\rho \in [0.1, 1.0]$) 강제로 본토 잔여 병력 보존.
  - UN 안보리 상임이사국(P5) 거부권 행사 시 휴전 압력 점수($APS$) 누적 속도 50% 감쇄.
- **TECH_TREE.md 연계**:
  - Tier 1 (2000~2005): 정밀유도무기(JDAM), 이지스 Baseline 6, 3세대 전차 개량.
  - Tier 2 (2006~2012): 5세대 스텔스 전투기, 능동방어시스템(APS), 사이버전 사령부.
  - Tier 3 (2013+): 극초음속 타격체, 무인기 군집(Swarm), 통합 센서-슈터 네트워크.

---

## 2. 전군 12대 유닛 아키타입 체계

게임 내 모든 군사 자산은 4개 대분류(육군, 해군, 공군, 비대칭 전력)의 12대 표준 아키타입(15개 세부 편제)으로 정규화된다. 모든 유닛의 속성, 유지비 및 자원 소모량은 `SIMULATION_FORMULAS.md`와 100% 일치한다.

| 영역 | 아키타입 명칭 | 영문 식별자 | 기본 위력 ($STR$) | 인원 (명) | 월간 유지비 (USD) | 필수 월간 자원 소모 | 기동성 / 사거리 | 특수 기능 및 전략적 역할 |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- | :---: | :--- |
| **육군** | **보병사단** | `INFANTRY_DIV` | 100 | 14,000 | \$12,000,000 | 석유 1.0, 철강 1.0 | 2 / 단거리 | 험지/도시 방어 보너스 +35%, 참호 진지 구축 가속 |
| | **기계화보병사단** | `MECHANIZED_DIV` | 180 | 12,000 | \$18,000,000 | 석유 2.5, 철강 2.0, 전자 0.5 | 4 / 중거리 | 화력과 기동성의 균형, 대전차 미사일 네트워크 탑재 |
| | **기갑사단** | `ARMORED_DIV` | 240 | 10,000 | \$25,000,000 | 석유 4.0, 철강 3.5, 전자 1.0 | 5 / 중거리 | 전선 돌파 쐐기(Spearhead), 기동 교리 시 전투력 +25% |
| | **공중강습/공수여단** | `AIR_ASSAULT_BGD`| 130 | 5,000 | \$15,000,000 | 석유 2.0, 철강 0.5, 전자 1.0 | 5 / 원거리 | 전선 우회 공중 투하, 적 보급로 차단 및 요충지 기습 |
| | **해병대원정여단** | `MARINE_BGD` | 140 | 6,500 | \$16,000,000 | 석유 2.0, 철강 1.5, 전자 0.5 | 4 / 해안 | 상륙작전 전용, 해안 거점 확보 시 상륙 디버프 80% 무효화 |
| **해군** | **항공모함타격전단** | `CARRIER_STRIKE_GROUP`| 450 | 7,500 | \$65,000,000 | 석유 8.0, 철강 5.0, 전자 3.0, 희토 1.5 | 4 / 전역급 | 원거리 정밀 투사, 전구 내 육상 공군 없이도 $ASR$ +0.40 제공 |
| | **수상전투전단(이지스)**| `SURFACE_ACTION_GROUP`| 280 | 3,200 | \$35,000,000 | 석유 4.5, 철강 3.5, 전자 2.0 | 4 / 원거리 | 함대 방공 우산 제공, 토마호크/대함미사일 일제사격 |
| | **공격잠수함전대** | `SUBMARINE_SQUADRON` | 220 | 800 | \$28,000,000 | 석유 1.5, 철강 2.0, 전자 2.0 | 3 / 원거리 | 은밀 침투, 적 해상 보급로(SLOC) 차단, 대형 항모 킬러 |
| **공군** | **제공전투비행단** | `AIR_SUPERIORITY_WING`| 200 | 1,800 | \$30,000,000 | 석유 4.0, 철강 0.5, 전자 2.5, 희토 1.0 | 5 / 원거리 | 제공권($ASR$) 장악 주력 (F-15, Su-27, Eurofighter) |
| | **스텔스 타격비행단** | `STEALTH_STRIKE_WING` | 320 | 1,200 | \$55,000,000 | 석유 3.5, 철강 0.5, 전자 4.0, 희토 2.5 | 5 / 전략급 | 방공망 무시 적 C4ISR 및 지휘부 종심 핀포인트 폭격 |
| | **해상초계/대잠비행단**| `MARITIME_PATROL_WING`| 110 | 1,000 | \$18,000,000 | 석유 2.5, 철강 0.5, 전자 2.5, 희토 0.5 | 4 / 해양 | 잠수함 탐지율 +60%, 해상 조기경보 및 기뢰 부설 |
| | **전략폭격비행단** | `STRATEGIC_BOMBER_WING`| 300 | 2,200 | \$48,000,000 | 석유 6.0, 철강 2.5, 전자 2.0 | 5 / 대륙간 | 후방 산업단지 및 인프라 초토화, 핵 투발 플랫폼 |
| **비대칭**| **특수작전여단 (SOF)** | `SPECIAL_FORCES_BGD` | 150 | 2,500 | \$14,000,000 | 석유 0.5, 철강 0.2, 전자 1.5, 희토 0.5 | 5 / 은밀 | 적 레이더/미사일 기지 기습 파괴, 포격/공습 유도 |
| | **사이버전 공격단** | `CYBER_OFFENSIVE_UNIT`| 120 | 500 | \$10,000,000 | 전자 3.0, 희토 1.0 | 즉각 / 전역 | 적 지휘통제망(C4ISR) 마비, 조기경보 레이더 블라인드 |
| | **통합방공/BMD여단** | `BMD_AIR_DEFENSE_BGD`| 160 | 1,500 | \$22,000,000 | 석유 0.5, 철강 2.0, 전자 3.5, 희토 1.5 | 고정 / 광역 | 탄도탄 요격 및 적 순항미사일/항공기 거부 (A2/AD) |

---

## 3. 초기 10대 플레이 가능 국가 전력 편제 (Initial 10 Nations Order of Battle)

2000년 1월 1일 기준 실제 역사적 전력 배치를 12대 아키타입으로 정밀 정규화한 국가별 초기 편제(OOB, Order of Battle) 매트릭스이다.

| 국가코드 | 국가명 | 육군 사단/여단 | 해군 전단 (CSG / SAG / SSN) | 공군 비행단 (제공/스텔스/폭격/초계) | 비대칭/특수전 (SOF / Cyber / BMD) | 핵심 대표 보유 무기체계 |
| :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **KOR** | 대한민국 | 보병 18, 기계화 6, 기갑 2, 해병 2 (총 28) | 7 (SAG 3, 잠수함 4) | 12 (제공 10, 초계 2) | SOF 3여단, Cyber Tier 1, BMD 1여단 | K1/K1A1 전차, K-9 자주포, 장보고급 잠수함, KF-16 |
| **USA** | 미국 | 보병 2, 기계화 4, 기갑 2, 공수 1, 해병 1 (총 10) | 24 (CSG 11, SAG 8, SSN 5) | 48 (제공 32, 스텔스 4, 폭격 8, 초계 4) | SOF 8여단, Cyber Tier 3, BMD 6여단 | M1A2 에이브람스, 니미츠급 원자력항모, B-2 스텔스, F-15/22 |
| **CHN** | 중국 | 보병 50, 기계화 18, 기갑 5, 해병 2 (총 75) | 18 (SAG 10, 잠수함 8) | 35 (제공 30, 폭격 5) | SOF 4여단, Cyber Tier 2, BMD 4여단 | Type 96/99 전차, 소브레멘니급 구축함, Su-27SK, DF-21 |
| **RUS** | 러시아 | 보병 20, 기계화 12, 기갑 6, 공수 2 (총 40) | 15 (CSG 1, SAG 8, SSN 6) | 22 (제공 16, 폭격 4, 초계 2) | SOF 5여단, Cyber Tier 2, BMD 5여단 | T-80U/T-90, 쿠즈네초프 항모, 아쿨라급 SSN, Su-27/30, S-300 |
| **JPN** | 일본 | 기동보병 6, 기갑 1, 공수 1, 해병 1 (총 9) | 14 (SAG 10, 잠수함 4) | 18 (제공 14, 초계 4) | SOF 1여단, Cyber Tier 1, BMD 3여단 | 90식 전차, 콩고급 이지스 구축함, 오야시오급, F-15J |
| **DEU** | 독일 | 기계화 4, 기갑 3, 공수 1 (총 8) | 5 (SAG 3, 잠수함 2) | 14 (제공 14) | SOF 2여단 (KSK), Cyber Tier 1, BMD 2여단 | 레오파르트 2A5/A6, PzH 2000 자주포, Type 212A 잠수함 |
| **GBR** | 영국 | 기계화 3, 기갑 2, 해병 1 (총 6) | 8 (CSG 2, SAG 3, SSN 3) | 15 (제공 12, 초계 3) | SOF 3여단 (SAS/SBS), Cyber Tier 2, BMD 2여단 | 챌린저 2 전차, 인빈시블급 경항모, 트라팔가급 SSN, 유로파이터 |
| **FRA** | 프랑스 | 기계화 3, 기갑 2, 외인 1, 해병 1 (총 7) | 8 (CSG 1, SAG 4, SSN 3) | 16 (제공 14, 폭격 2) | SOF 2여단, Cyber Tier 1, BMD 2여단 | 르클레르 전차, 샤를 드골 원자력항모, 뤼비급 SSN, 미라주 2000 |
| **IND** | 인도 | 보병 22, 산악 6, 기갑 5, 공수 2 (총 35) | 10 (CSG 1, SAG 6, 잠수함 3) | 18 (제공 16, 초계 2) | SOF 3여단, Cyber Tier 1, BMD 2여단 | T-72M1/T-90S, 비라트 항모, Su-30MKI, 미라주 2000 |
| **BRA** | 브라질 | 보병 7, 정글 3, 기갑 1, 해병 1 (총 12) | 4 (CSG 1, SAG 2, 잠수함 1) | 8 (제공 6, 초계 2) | SOF 1여단, Cyber Tier 1, BMD 0여단 | 레오파르트 1A5, 상파울루 항모, F-5M 타이거 II, 슈퍼투카노 |

---

## 4. 5단계 전투 해결 라이프사이클 (5-Stage Combat Resolution Lifecycle)

교전 명령이 하달되면 1턴(1개월) 동안 다음 5단계 파이프라인을 엄밀히 순차 실행한다.

```mermaid
sequenceDiagram
    autonumber
    participant A as 공격국 (Attacker)
    participant Engine as 로컬 엔진 (:core:engine)
    participant D as 방어국 (Defender)

    Note over Engine: Phase 1: Reconnaissance & Intelligence
    Engine->>Engine: C4ISR/위성/첩보망 대조 -> 기습 계수 (kappa_surprise) 산출
    
    Note over Engine: Phase 2: Stand-off Strike & EW
    Engine->>Engine: 사이버전 마비 -> 탄도/순항미사일 일제사격 vs BMD 요격 대결
    
    Note over Engine: Phase 3: Maneuver & Combined Arms
    Engine->>Engine: 전역 투입 비율 rho 적용 -> 제공권 ASR -> 정규화 란체스터 화력 교환
    
    Note over Engine: Phase 4: Logistics & Supply Attrition
    Engine->>Engine: 진격 심도 계산 -> 보급선 감쇄 D_decay 및 석유 결손 패널티 적용
    
    Note over Engine: Phase 5: Exploitation & Ceasefire
    Engine->>Engine: 전선 이동 거리 확정 -> P5 Veto 적용 Armistice Pressure Score (APS) 갱신
```

---

### 4.1 Phase 1: 정찰 및 정보 우위 단계 (Reconnaissance & IDI)

양국의 첩보 수준(Intelligence Tier, 1~5)과 정찰 자산(조기경보기 AEW, 정찰위성, 침투 특수부대)에 따라 전술적 기습 계수($\kappa_{surprise}$)를 결정한다.

#### (1) 정보 우위 지수 (Information Dominance Index, $IDI$)
$$IDI = \frac{IntelTier_A \times 1.5 + AEW_A \times 0.5 + SpecOps_A \times 0.3}{IntelTier_D \times 1.5 + AEW_D \times 0.5 + SpecOps_D \times 0.3 + 0.01}$$

#### (2) 기습 성공 판정 및 기습 계수 ($\kappa_{surprise}$)
$$\kappa_{surprise} = \text{clamp}(0.75 + 0.25 \times IDI, 0.70, 1.45)$$
- **완전 기습 ($IDI \ge 1.8$)**: 공격측 Phase 2 미사일 타격력 **+45%**, 방어측 방공망 요격 확률 **-30% 페널티**.

---

### 4.2 Phase 2: 원거리 타격 및 방공/전자전 단계 (Stand-off Strike & EW)

#### (1) 사이버 및 전자전 마비율 ($EW_{disruption}$)
$$EW_{disruption} = \max\left(0.0, 0.12 \times (CyberTier_A - CyberTier_D)\right)$$
- $EW_{disruption} \ge 0.24$ 시 방어측 통합방공망(IAD)의 요격 효율이 **$24\%$ 하락**하고 비행단 출격률이 저하된다.

#### (2) 원거리 미사일 일제사격 및 BMD 복합 요격 (Salvo Math)
$$MissileSalvo = \sum (\text{SAGCount} \times 40 + \text{BomberCount} \times 60 + \text{BMDCount} \times 80)$$
$$P_{intercept} = 1.0 - \prod_{k=1}^{BMD} \left( 1.0 - 0.65 \times (1.0 - EW_{disruption}) \right)$$
- 요격을 뚫고 도달한 미사일 탄두는 방어측 활주로를 파괴하여 **Phase 3 방어측 가용 비행단의 10~30%를 사전 무력화**한다.

---

### 4.3 Phase 3: 기동 및 정규화 란체스터 제병합동 교전 (Normalized Lanchester Combat)

본 단계는 전역의 핵심 화력 교환 단계이다. 국가 총전력이 통째로 소모되는 결함을 방지하기 위해 **전역 투입 비율 ($\rho \in [0.1, 1.0]$)**을 적용한다.

#### (1) 제공권 비율 ($ASR$) 및 공중 지원 승수 ($M_{air}$)
$$ASR = \frac{Wings_A \times (1.0 + 0.25 \times TechTier_A) \times \kappa_{surprise}}{Wings_A \times (1.0 + 0.25 \times TechTier_A) + Wings_D \times (1.0 + 0.25 \times TechTier_D) + 0.01}$$
$$M_{air} = 0.75 + 0.60 \times ASR \quad (M_{air} \in [0.75, 1.35])$$

#### (2) 전역 투입 유효 전투력 ($CP_{theater}$)
$$CP_A = \left[ \sum (\rho_A \times Count_{A, k} \times STR_k) \times (1.0 + 0.15 \times TechTier_A) \right] \times F_{supply}(S_A) \times M_{affinity}[A, D] \times M_{air} \times M_{naval}$$
$$CP_D = \left[ \sum (\rho_D \times Count_{D, k} \times STR_k) \times (1.0 + 0.15 \times TechTier_D) \right] \times F_{supply}(S_D) \times TerrainBonus_D \times M_{affinity}[D, A]$$

- **지형 방호 보너스 ($TerrainBonus_D$)**:
  - 평원(Plains): $1.00$, 산악(Mountains): $1.45$, 도시/요새(Urban): $1.60$, 정글(Jungle): $1.35$.

#### (3) 정규화 란체스터 화력 교환 공식
$$Damage_{A \to D} = 0.06 \times \frac{(CP_A)^{1.15}}{(CP_D)^{0.15} + 10.0}$$
$$Damage_{D \to A} = 0.06 \times \frac{(CP_D)^{1.15}}{(CP_A)^{0.15} + 10.0}$$

#### (4) 정규화 사상자(명) 연산
$$Casualties_{def} = \text{round}\left( Damage_{A \to D} \times 85 \times (1.0 - 0.08 \times MedicalTier_D) \right)$$
$$Casualties_{att} = \text{round}\left( Damage_{D \to A} \times 85 \times (1.0 - 0.08 \times MedicalTier_A) \right)$$
- 10개 사단 교전 시 월간 사상자는 **$2,000 \sim 8,000$명**으로 수렴하여 전역이 수개월간 지속되는 하드코어 현실성을 보장한다.

---

### 4.4 Phase 4: 병참 소모 및 보급선 차단 단계 (Logistics & Supply Attrition)

전투가 진행됨에 따라 전선이 이동하고 탄약과 유류가 소모된다.

#### (1) 병참선 연장 감쇄 ($D_{distance}$) 및 월간 보급 감쇄 ($D_{decay}$)
$$D_{distance} = 2.5 \times \left( \frac{DistanceKm}{100} \right)$$
$$D_{decay} = D_{base}(전시 8.0) + D_{distance} + 6.0 \times (1.0 - ASR) + 4.0 \times SpecOps_{infiltrated} + D_{oil\_deficit}$$
- **석유 결손 보급 감쇄**: 평시 $+8.0 \times \theta_{oil}$, 전시 $+15.0 \times \theta_{oil}$.
- **시그모이드 보급 붕괴**: $S < 40\%$ 도달 시 비전투 손실률 매달 $+8\%$ 가산.

#### (2) 사단 중장비 손실률
$$EquipmentLossRatio = \min\left(0.40, \frac{Damage}{TotalSTR_{theater}} \times 1.20\right)$$
- 손실률이 $30\%$를 초과하는 부대는 보충 완료 전까지 전투력 $50\%$ 제한.

---

### 4.5 Phase 5: 전과 확대 및 UN 휴전 압력 정산 (Exploitation & APS Rebalance)

#### (1) 전선 돌파 판정 및 진격 거리
$$\text{Ratio} = \frac{Damage_{A \to D}}{Damage_{D \to A} + 0.01}$$
- $\text{Ratio} \ge 2.2 \implies \text{Breakthrough (전선 돌파 성공)}$:
  $$AdvanceKm = \max(0.0, 25.0 \times (\text{Ratio} - 1.5))$$
- $\text{Ratio} < 2.2$ 및 $\ge 1.0 \implies AdvanceKm = 5.0 \times \text{Ratio}$
- $\text{Ratio} < 1.0 \implies AdvanceKm = -10.0 \times (1.0 / \text{Ratio})$ (격퇴 및 후퇴)

#### (2) 재조정된 휴전 압력 점수 ($APS$) 및 UN 안보리 거부권
전투가 2개월 만에 강제 종료되는 결함을 막기 위해 $APS$ 증가 속도를 재조정하고 안보리 거부권(Veto) 메커니즘을 적용한다.

$$\Delta APS_t = \text{clamp}\left( 0.0004 \times (Casualties_{att} + Casualties_{def}) + 0.25 \times WarMonths_t + 0.04 \times (100 - Stability_t),\ 0.5,\ 5.0 \right) \times VetoMultiplier$$
$$APS_t = \text{clamp}(APS_{t-1} + \Delta APS_t, 0.0, 100.0)$$

- 위 식은 `:core:engine`과 `scripts/verify_game_balance.py`가 공통으로 쓰는 구현이다. 평시에는 매달 $-1.5$씩 감쇠한다.
- **안보리 상임이사국(P5) 거부권 ($VetoMultiplier$)**:
  - 교전 상대가 미국, 중국, 러시아, 영국, 프랑스인 경우 클램프된 월 증가분에 곱한다 (조약 동맹국 확장은 미구현):
    $$VetoMultiplier = 0.50 \quad (\text{월 증가분 } 0.25 \sim 2.5)$$
  - 이로써 대규모 전쟁도 6~12개월간 충분한 전략적 목표를 달성할 수 있는 전역 기간이 확보된다.
- **$APS \ge 100.0$ 도달 시**(또는 `forcePeace`, 또는 그 턴 시작 안정도 < 30 — `FORCED_ARMISTICE_STABILITY`, BALANCE_PLAN T2): UN 안보리 강제 정전 결의안이 발동해 전쟁이 즉시 끝나고 $APS$는 0으로 초기화된다. 플레이어가 결의안을 거부하는 선택은 없고, 거부 시 안정도 $-15\%$p·무역 제재는 **미구현**이다(P5 동맹국 확장과 같이 후속 과제).

---

## 5. 5대 전구 전쟁 화약고 시나리오 (5 Great Theater Flashpoints)

### 5.1 시나리오 1: 한반도 전면전 (Korean Peninsula High-Intensity Conflict)
- **전장 코드**: `THEATER_KOREA`
- **대립 구도**: 대한민국(KOR), 미국(USA) vs 북한(PRK), 중국(CHN 잠재적 개입)
- **전구 특성**: 수도권 초밀집 고층건물군, 휴전선 산악 요새화 진지, 서해/동해 천해 및 기뢰 지대.
- **고유 교전 메커니즘**:
  - 북한 갱도포병 장사정포 수도권 위협: 개전 첫 달 대한민국 산업 피해 $-\$15\text{B}$, 안정도 $-12\%$. 대화력전(Counter-Battery) 및 공습 집중 필수.
  - 미군 시차별 증원 전개(TPFDD): $Turn + 0$(주한미군), $Turn + 1$(주일미군 해병/7함대 항모 2척), $Turn + 2$(미 본토 4개 사단).
- **종결 조건**: 평양 점령 및 한반도 통일 vs 군사분계선 교착 정전 vs 서울 함락 패배.

### 5.2 시나리오 2: 대만 해협 양안 위기 (Taiwan Strait Crisis)
- **전장 코드**: `THEATER_TAIWAN_STRAIT`
- **대립 구도**: 중국(CHN) vs 대만(TWN), 미국(USA), 일본(JPN)
- **전구 특성**: 폭 160km 해협, 조수간만의 차, 타이베이 도시화 산악 지형.
- **고유 교전 메커니즘**:
  - 중국 A2/AD 반접근 거부망: DF-21D 대함탄도탄 기지로 인해 대만 반경 800km 내 미 해군 항모 진입 시 매턴 함대 피해 확률 35%. 스텔스 폭격기(B-2) 및 잠수함(SSN) 선제 타격 필수.
  - 해협 도하 상륙 소모율: 중국 상륙선단은 해협 제해권과 제공권을 80% 이상 장악하지 못할 시 병력의 최대 60%가 바다에서 수장.
- **종결 조건**: 타이베이 점령(양안 통일) vs 중국 상륙선단 70% 격침(현상 유지).

### 5.3 시나리오 3: NATO-러시아 동유럽 국경 분쟁 (NATO-Russia Frontier Tension)
- **전장 코드**: `THEATER_EASTERN_EUROPE`
- **대립 구도**: 러시아(RUS), 벨라루스 vs NATO(미국, 독일, 영국, 프랑스, 폴란드)
- **전구 특성**: 수발키 회랑(Suwalki Gap), 발트해 얕은 수심, 폴란드 대평원 기갑로.
- **고유 교전 메커니즘**:
  - 수발키 회랑 차단 위협: 회랑이 차단될 경우 발트 3국의 육상 보급선이 100% 단절되어 NATO 주둔군 보급 수준이 매달 $-20$씩 급감.
  - 칼리닌그라드 A2/AD 요새: S-300/400 및 이스칸데르 미사일이 발트해 상공 제공권을 차단.
- **종결 조건**: 수발키 장악 및 발트 점령 vs 칼리닌그라드 무력화 및 러시아군 격퇴.

### 5.4 시나리오 4: 남중국해 항행의 자유 무력 충돌 (South China Sea Clash)
- **전장 코드**: `THEATER_SOUTH_CHINA_SEA`
- **대립 구도**: 중국(CHN) vs 미국(USA), 동남아 연안국
- **전구 특성**: 스프래틀리/파라셀 군도, 산호초 인공섬 요새, 말라카 해협 해상교통로.
- **고유 교전 메커니즘**:
  - 인공섬 불침항모 기지: 활주로와 레이더망이 중국 대함미사일 발사 플랫폼으로 기능.
  - 말라카 해협 봉쇄 (말라카 딜레마): 미 해군이 해협을 봉쇄할 시 중국 원유 수입량 $-80\%$ 강제 차단, 3턴 지속 시 중국 GDP 성장률 $-6.0\%$p 폭락.
- **종결 조건**: 9단선 내 미군 축출 vs 인공섬 요새 전면 비무장화.

### 5.5 시나리오 5: 인도-파키스탄 카슈미르 분쟁 (India-Pakistan Border Skirmish)
- **전장 코드**: `THEATER_KASHMIR`
- **대립 구도**: 인도(IND) vs 파키스탄(PAK), 중국(외교적 지원)
- **전구 특성**: 해발 5,000m 시아첸 빙하, 히말라야 험애 협곡, 펀자브 평원.
- **고유 교전 메커니즘**:
  - 인도 콜드 스타트 교리 (Cold Start): 8개 통합전투단(IBG)이 선전포고 72시간 내 국경을 돌파.
  - 전술핵 무기 에스컬레이션 사다리: 파키스탄 정규군 전선 붕괴 직전 시 저위력 전술핵(Nasr) 사용 위험도 급증. 사용 시 전 세계 안정도 $-25\%$p 폭락.
- **종결 조건**: 실질통제선(LoC) 안정화 vs 파키스탄의 국제 공론화 성공.

---

## 6. Kotlin 시뮬레이션 엔진 참조 구현 (`:core:engine`)

```kotlin
package com.ironmillennium.core.engine.military

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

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

enum class TheaterTerrain(val defenseBonus: Double) {
    PLAINS(1.00),
    MOUNTAINS(1.45),
    URBAN(1.60),
    JUNGLE(1.35),
    COASTAL(1.10)
}

data class ForceComposition(
    val units: Map<UnitArchetype, Int>,
    val techTier: Int = 1,
    val supplyLevel: Int = 100,
    val doctrine: TacticalDoctrine = TacticalDoctrine.MANEUVER,
    val cyberTier: Int = 1,
    val intelTier: Int = 1,
    val theaterCommitmentRatio: Double = 0.50, // rho in [0.1, 1.0]
    val isUNSCPermanentMember: Boolean = false
)

data class CombatResult(
    val surpriseMultiplier: Double,
    val interceptionRate: Double,
    val airSuperiorityRatio: Double,
    val damageToDefender: Double,
    val damageToAttacker: Double,
    val defenderCasualties: Int,
    val attackerCasualties: Int,
    val frontlineAdvanceKm: Double,
    val isBreakthrough: Boolean,
    val armisticePressureIncrease: Double
)

object MilitarySimulationEngine {

    private val DOCTRINE_AFFINITY = mapOf(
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

    fun calculateSigmoidSupplyFactor(supplyLevel: Int): Double {
        val clamped = supplyLevel.coerceIn(0, 100).toDouble()
        return 1.0 / (1.0 + exp(-0.08 * (clamped - 45.0)))
    }

    fun resolveFullCombatCycle(
        attacker: ForceComposition,
        defender: ForceComposition,
        terrain: TheaterTerrain
    ): CombatResult {
        // [Phase 1: Reconnaissance & IDI]
        val idi = (attacker.intelTier * 1.5 + 1.0) / (defender.intelTier * 1.5 + 1.0)
        val surpriseMultiplier = (0.75 + 0.25 * idi).coerceIn(0.70, 1.45)

        // [Phase 2: Stand-off Strike & EW]
        val ewDisruption = max(0.0, 0.12 * (attacker.cyberTier - defender.cyberTier))
        val bmdUnits = defender.units[UnitArchetype.BMD_AIR_DEFENSE_BGD] ?: 0
        val singleBatteryP = 0.65 * (1.0 - ewDisruption)
        val interceptionRate = if (bmdUnits > 0) {
            1.0 - (1.0 - singleBatteryP).pow(bmdUnits.coerceAtMost(6))
        } else {
            0.10
        }

        // [Phase 3: Air Superiority & Combined Arms]
        val rhoAtt = attacker.theaterCommitmentRatio.coerceIn(0.1, 1.0)
        val rhoDef = defender.theaterCommitmentRatio.coerceIn(0.1, 1.0)

        val attWings = ((attacker.units[UnitArchetype.AIR_SUPERIORITY_WING] ?: 0) +
                        (attacker.units[UnitArchetype.STEALTH_STRIKE_WING] ?: 0)) * rhoAtt
        val defWings = ((defender.units[UnitArchetype.AIR_SUPERIORITY_WING] ?: 0) +
                        (defender.units[UnitArchetype.STEALTH_STRIKE_WING] ?: 0)) * rhoDef

        val asr = ((attWings * (1.0 + 0.25 * attacker.techTier) * surpriseMultiplier) /
            ((attWings * (1.0 + 0.25 * attacker.techTier)) +
             (defWings * (1.0 + 0.25 * defender.techTier)) + 0.01)).coerceIn(0.0, 1.0)

        val mAirAttacker = 0.75 + 0.60 * asr
        val mAirDefender = 0.75 + 0.60 * (1.0 - asr)

        val doctrineMultAtt = DOCTRINE_AFFINITY[attacker.doctrine]?.get(defender.doctrine) ?: 1.00
        val doctrineMultDef = DOCTRINE_AFFINITY[defender.doctrine]?.get(attacker.doctrine) ?: 1.00

        val rawAttPower = attacker.units.entries.sumOf { (arch, count) ->
            rhoAtt * count * arch.baseStrength * (1.0 + 0.15 * attacker.techTier)
        }
        val rawDefPower = defender.units.entries.sumOf { (arch, count) ->
            rhoDef * count * arch.baseStrength * (1.0 + 0.15 * defender.techTier)
        }

        val effAtt = max(1.0, rawAttPower * calculateSigmoidSupplyFactor(attacker.supplyLevel) *
                               doctrineMultAtt * mAirAttacker * surpriseMultiplier)
        val effDef = max(1.0, rawDefPower * calculateSigmoidSupplyFactor(defender.supplyLevel) *
                               doctrineMultDef * mAirDefender * terrain.defenseBonus)

        // 정규화 란체스터 화력 교환 (Normalized Lanchester Dynamics)
        val lethality = 0.06
        val dmgDef = lethality * (effAtt.pow(1.15) / (effDef.pow(0.15) + 10.0))
        val dmgAtt = lethality * (effDef.pow(1.15) / (effAtt.pow(0.15) + 10.0))

        // 정규화 사상자 (인원수 기준: 10개 사단 교전 시 2,000 ~ 8,000명)
        val defCasualties = (dmgDef * 8.5).roundToInt()
        val attCasualties = (dmgAtt * 8.5).roundToInt()

        // [Phase 4 & 5: Breakthrough & APS Calculation]
        val ratio = dmgDef / (dmgAtt + 0.01)
        val isBreakthrough = ratio >= 2.2
        val frontlineAdvance = if (isBreakthrough) {
            max(0.0, 25.0 * (ratio - 1.5))
        } else if (ratio >= 1.0) {
            5.0 * ratio
        } else {
            -10.0 * (1.0 / ratio)
        }

        // P5 안보리 거부권 적용 (50% 감쇄)
        val vetoMultiplier = if (attacker.isUNSCPermanentMember || defender.isUNSCPermanentMember) 0.50 else 1.00
        val rawApsDelta = ((attCasualties + defCasualties) / 8000.0) + (if (isBreakthrough) 3.0 else 1.0)
        val armisticePressureDelta = (rawApsDelta * vetoMultiplier).coerceIn(0.5, 5.0)

        return CombatResult(
            surpriseMultiplier = surpriseMultiplier,
            interceptionRate = interceptionRate,
            airSuperiorityRatio = asr,
            damageToDefender = dmgDef,
            damageToAttacker = dmgAtt,
            defenderCasualties = defCasualties,
            attackerCasualties = attCasualties,
            frontlineAdvanceKm = frontlineAdvance,
            isBreakthrough = isBreakthrough,
            armisticePressureIncrease = armisticePressureDelta
        )
    }
}
```

---

## 7. 밸런스 튜닝 및 스노우볼링 방지 메커니즘 (Balance Calibration & Anti-Stalemate)

### 7.1 안티 스노우볼링 (Negative Feedback Loops)
1. **병참 한계선과 점령지 유지비**:
   - 국경을 넘어 진격할수록 병참선 연장 감쇄 $D_{distance}$가 가산되어 보급선이 자동으로 차단된다.
   - 점령지 안정도가 낮을수록 점령군 사단 유지비가 **+50% 급증**하여 군사적 팽창에 비례하는 재정 적자를 강제한다.
2. **역사 기준선 초과 연합 포위망 (Baseline-Excess Coalition Dynamics, `docs/WORLD_AI_DIPLOMACY_INTEL.md` §9)**:
   - 2000년 미국의 기존 패권(세계 전력의 ~40%)에 즉각 포위망이 발동되는 오류를 방지하기 위해, **각 국가의 2000년 역사적 초기 점유율 기준선 대비 초과분($\Delta \text{PowerShare}$)**으로 판정:
     - **1단계 경계 (Alert, $\Delta \ge +15\%p$)**: 인접 경쟁국들의 군비 증강 가속화 및 정찰 첩보 강화.
     - **2단계 헤징 (Hedging, $\Delta \ge +25\%p$)**: 제3국과의 상호방위조약 체결 및 무기 금수 결의 추진.
     - **3단계 포위망 (Encirclement, $\Delta \ge +35\%p$)**: 플레이어국을 겨냥한 다자간 군사 동맹 결성 및 무역 제재 발동.
3. **핵 억제선 (Nuclear Redline)**:
   - 핵보유국의 수도를 지상군으로 직접 포위 시, DEFCON 1 전술핵 발사 위협이 팝업되어 전진 한계선을 강제한다.

### 7.2 교착 타개 메커니즘 (Anti-Stalemate Breakthroughs)
1. **전선 고착 기습 보너스**:
   - 전선이 3턴 이상 이동하지 않고 고착될 경우, '전격 기동' 또는 '스텔스 타격' 교리를 선포한 진영에 **+35% 관통력 보너스**를 부여하여 참호전을 강제 분쇄한다.
2. **외교적 정전 데드라인**:
   - $APS$가 100에 도달하기 전이라도 교착 상태가 12개월 이상 지속되면 국제사회의 현 국경선 기준 강제 휴전 협정이 발동된다(엔진은 `forcePeace` 플래그만 받으며 12개월 교착 판정은 미구현).
