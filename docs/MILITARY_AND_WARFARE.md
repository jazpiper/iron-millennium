# Iron Millennium — 군사 편제, 전쟁 교리 및 전술 해결 명세서 (Military Formations, Warfare Doctrine & Tactical Resolution Specification)

> **문서 버전**: v1.0.0  
> **엔진 타겟**: Android Native Kotlin (`:core:engine`), 100% 로컬 결정론적 연산  
> **세션 스코프**: 120턴 완결형 (2000년 1월 1일 ~ 2009년 12월 31일, 1턴 = 1개월)  
> **상위 연계 규격**: `docs/GDD.md`, `docs/SIMULATION_FORMULAS.md`, `docs/DATA_SCHEMA.md`, `docs/TECH_TREE.md`  
> **설계 철학**: 하드코어 밀리터리 현실성(Hardcore Realism), 수학적 결정론(Deterministic Math), 다영역 합동작전(JADO)

---

## 목차 (Table of Contents)
1. [설계 원칙 및 전역 시뮬레이션 프레임워크](#1-설계-원칙-및-전역-시뮬레이션-프레임워크)
2. [전군 유닛 아키타입 체계 (Unit Taxonomy & Profiles)](#2-전군-유닛-아키타입-체계)
3. [초기 10대 플레이 가능 국가 전력 편제 (Initial 10 Nations Order of Battle)](#3-초기-10대-플레이-가능-국가-전력-편제)
4. [5단계 전투 해결 라이프사이클 (5-Stage Combat Resolution Lifecycle)](#4-5단계-전투-해결-라이프사이클)
   - [Phase 1: 정찰 및 정보 획득 단계 (Reconnaissance & Intelligence)](#41-phase-1-정찰-및-정보-획득-단계)
   - [Phase 2: 원거리 타격 및 방공/전자전 단계 (Stand-off Strike & EW)](#42-phase-2-원거리-타격-및-방공전자전-단계)
   - [Phase 3: 기동 및 제병합동 교전 단계 (Maneuver & Combined Arms)](#43-phase-3-기동-및-제병합동-교전-단계)
   - [Phase 4: 병참 소모 및 보급선 차단 단계 (Logistics & Supply Attrition)](#44-phase-4-병참-소모-및-보급선-차단-단계)
   - [Phase 5: 전과 확대 및 휴전/항복 협상 단계 (Exploitation & Ceasefire)](#45-phase-5-전과-확대-및-휴전항복-협상-단계)
5. [5대 전구 전쟁 화약고 시나리오 (5 Great Theater Flashpoints)](#5-5대-전구-전쟁-화약고-시나리오)
   - [시나리오 1: 한반도 전면전 (Korean Peninsula High-Intensity Conflict)](#51-시나리오-1-한반도-전면전)
   - [시나리오 2: 대만 해협 양안 위기 (Taiwan Strait Crisis)](#52-시나리오-2-대만-해협-양안-위기)
   - [시나리오 3: NATO-러시아 동유럽 국경 분쟁 (NATO-Russia Frontier Tension)](#53-시나리오-3-nato-러시아-동유럽-국경-분쟁)
   - [시나리오 4: 남중국해 항행의 자유 무력 충돌 (South China Sea Clash)](#54-시나리오-4-남중국해-항행의-자유-무력-충돌)
   - [시나리오 5: 인도-파키스탄 카슈미르 분쟁 (India-Pakistan Border Skirmish)](#55-시나리오-5-인도-파키스탄-카슈미르-분쟁)
6. [Kotlin 시뮬레이션 엔진 참조 구현 (`:core:engine`)](#6-kotlin-시뮬레이션-엔진-참조-구현)
7. [밸런스 튜닝 및 스노우볼링 방지 메커니즘 (Balance Calibration)](#7-밸런스-튜닝-및-스노우볼링-방지-메커니즘)

---

## 1. 설계 원칙 및 전역 시뮬레이션 프레임워크

### 1.1 하이브리드 군사 결정론 (Deterministic Military Resolution)
*Iron Millennium*의 군사 시스템은 21세기 초반(2000~2009년)의 지정학적 무력 충돌을 엄밀한 수학적 모델로 재현한다.
1. **Zero-Hallucination 판정**: 교전 결과, 사상자 수, 함정 침몰, 공중전 손실률, 전선 이동 거리는 100% 로컬 Kotlin 순수 함수로 연산되며 SLM(온디바이스 소형 언어 모델)의 개입을 완전히 차단한다.
2. **AI 내러티브 결합**: SLM은 엔진이 도출한 `BattleRecord` 스냅샷(투입 사단, 피해량, 기습 여부, 전선 돌파 상태 등)을 기반으로 워싱턴 포스트, 로이터, 국방부 일일 기밀 브리핑 형태의 몰입형 텍스트를 생성한다.
3. **다영역 합동작전 (Joint All-Domain Operations, JADO)**: 지상군 단독의 단순 수치 비교를 배제하고 지상(Land), 해상(Sea), 공중(Air), 우주/사이버(Cyber/Space)의 4개 영역이 서로를 증폭/상쇄하는 결합 승수 모델을 적용한다.

```mermaid
flowchart TD
    subgraph JADO ["다영역 합동작전 (JADO) 매트릭스"]
        Cyber[사이버/전자전<br/>C4ISR 교란 & 레이더 무력화] -->|공중 침투로 확보| Air[공중 우세<br/>SEAD & 근접항공지원 CAS]
        Air -->|대함 유도탄 공격| Sea[해상 제해권<br/>SLOC 확보 & 상륙지원]
        Sea -->|함포사격 & 토마호크 타격| Land[지상 기동전<br/>기갑 돌파 & 종심 점령]
        Land -->|레이더 기지/비행장 점령| Cyber
    end
```

### 1.2 군사 시스템 상위 연계 규칙
- **SIMULATION_FORMULAS.md 연계**:
  - 란체스터 제곱법칙(Lanchester's Power Law, 지수 1.25/0.25) 기반 월간 화력 교환비.
  - 시그모이드(Sigmoid) 보급 계수 ($F_{supply}(S) = \frac{1}{1 + e^{-0.08(S - 45)}}$).
  - 4대 전술 교리 상성 매트릭스 ($M_{affinity}$: Maneuver, Firepower, Special Ops, Deep Defense).
  - 석유(`oil`), 철강(`steel`), 희토류(`rare_earth`), 전자부품(`electronics`) 결손에 따른 전력 디버프.
- **TECH_TREE.md 연계**:
  - Tier 1 (2000~2005): 정밀유도무기(JDAM), 이지스 Baseline 6, 3세대 전차 개량.
  - Tier 2 (2006~2012): 5세대 스텔스 전투기, 능동방어시스템(APS), 사이버전 사령부.
  - Tier 3 (2013+): 극초음속 타격체, 무인기 군집(Swarm), 통합 센서-슈터 네트워크.

---

## 2. 전군 유닛 아키타입 체계

게임 내 모든 군사 자산은 4개 대분류(육군 사단, 해군 기동전단, 공군 비행단, 비대칭 전력)의 12대 아키타입으로 정규화된다. 

### 2.1 아키타입 데이터 구조 및 표준 속성
모든 유닛 아키타입은 다음과 같은 하드웨어 파라미터를 갖는다:
- **기본 전투력 (Base Combat Strength, $STR_{base}$)**: 온전한 상태에서의 화력 및 방호 지수.
- **병력 규모 (Manpower, $MP$)**: 편제 정원 (천 명 단위).
- **월간 유지비 (Monthly Maintenance Cost)**: 평시 미화(USD) 기준 유지비.
- **필수 자원 소모 (Resource Upkeep)**: 월간 석유, 철강, 전자부품, 희토류 요구량.
- **작전 기동성 (Mobility Index, $Mob \in [1, 5]$)**: 전선 전개 및 포위 회피 속도.
- **방호/방공 지수 (Armor & Air Defense Rating)**: 직사 화력 및 공중 공격에 대한 피해 감소율.

### 2.2 12대 유닛 아키타입 상세 명세표

| 영역 | 아키타입 명칭 | 영문 식별자 | 기본 위력 ($STR$) | 인원 (명) | 월간 유지비 (USD) | 자원 소모 (월간) | 기동성 / 사거리 | 특수 기능 및 역할 |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- | :---: | :--- |
| **육군** | **보병사단** | `INFANTRY_DIV` | 100 | 14,000 | \$12,000,000 | 석유 1.0, 철강 1.0 | 2 / 단거리 | 험지/도시 방어 보너스 +35%, 참호 구축 가속 |
| | **기계화보병사단** | `MECHANIZED_DIV` | 180 | 12,000 | \$18,000,000 | 석유 2.5, 철강 2.0, 전자 0.5 | 4 / 중거리 | 화력과 기동성의 균형, 대전차 미사일 네트워크 탑재 |
| | **기갑사단** | `ARMORED_DIV` | 240 | 10,000 | \$25,000,000 | 석유 4.0, 철강 3.5, 전자 1.0 | 5 / 중거리 | 전선 돌파 쐐기(Spearhead), 기동 교리 시 전투력 +25% |
| | **공중강습/공수여단** | `AIR_ASSAULT_BGD`| 130 | 5,000 | \$15,000,000 | 석유 2.0, 전자 1.0, 희토 0.5 | 5 / 원거리 | 전선 우회 공중 투하, 적 보급로 차단 및 요충지 기습 |
| | **해병대원정여단** | `MARINE_BGD` | 140 | 6,500 | \$16,000,000 | 석유 2.0, 철강 1.5, 전자 0.5 | 4 / 해안 | 상륙작전 전용, 해안 거점 확보 시 상륙 디버프 80% 무효화 |
| **해군** | **항공모함타격전단** | `CARRIER_STRIKE_GROUP`| 450 | 7,500 | \$65,000,000 | 석유 8.0, 철강 5.0, 전자 3.0, 희토 1.5 | 4 / 전역급 | 원거리 정밀 투사, 전구 내 공군 없이도 $ASR$ +0.40 제공 |
| | **수상전투전단(이지스)**| `SURFACE_ACTION_GROUP`| 280 | 3,200 | \$35,000,000 | 석유 4.5, 철강 3.5, 전자 2.0 | 4 / 원거리 | 함대 방공 우산 제공, 토마호크/대함미사일 일제사격 |
| | **공격잠수함전대** | `SUBMARINE_SQUADRON` | 220 | 800 | \$28,000,000 | 석유 1.5(원자력 0), 철강 2.0, 전자 2.0 | 3 / 원거리 | 은밀 침투, 적 해상 보급선(SLOC) 파괴, 항모 킬러 |
| **공군** | **제공전투비행단** | `AIR_SUPERIORITY_WING`| 200 | 1,800 | \$30,000,000 | 석유 4.0, 전자 2.5, 희토 1.0 | 5 / 원거리 | 제공권($ASR$) 장악 주력 (F-15, Su-27, Eurofighter) |
| | **스텔스 타격비행단** | `STEALTH_STRIKE_WING` | 320 | 1,200 | \$55,000,000 | 석유 3.5, 전자 4.0, 희토 2.5 | 5 / 전략급 | 방공망 무시 적 C4I 및 지휘부 종심 핀포인트 폭격 |
| | **해상초계/대잠비행단**| `MARITIME_PATROL_WING`| 110 | 1,000 | \$18,000,000 | 석유 2.5, 전자 2.5, 희토 0.5 | 4 / 해양 | 잠수함 탐지율 +60%, 해상 조기경보 및 기뢰 부설 |
| | **전략폭격비행단** | `STRATEGIC_BOMBER_WING`| 300 | 2,200 | \$48,000,000 | 석유 6.0, 철강 2.5, 전자 2.0 | 5 / 대륙간 | 후방 산업단지 및 인프라 초토화, 핵 투발 플랫폼 |
| **비대칭**| **특수작전여단 (SOF)** | `SPECIAL_FORCES_BGD` | 150 | 2,500 | \$14,000,000 | 석유 0.5, 전자 1.5, 희토 0.5 | 5 / 은밀 | 적 레이더/미사일 기지 기습 파괴, 포격/공습 유도 |
| | **사이버전 공격단** | `CYBER_OFFENSIVE_UNIT`| 120 | 500 | \$10,000,000 | 전자 3.0, 희토 1.0 | 즉각 / 전역 | 적 지휘통제망(C4ISR) 마비, 조기경보 레이더 블라인드 |
| | **통합방공/BMD여단** | `BMD_AIR_DEFENSE_BGD`| 160 | 1,500 | \$22,000,000 | 철강 2.0, 전자 3.5, 희토 1.5 | 고정 / 광역 | 탄도탄 요격 및 적 순항미사일/항공기 거부 (A2/AD) |

---

## 3. 초기 10대 플레이 가능 국가 전력 편제 (Initial 10 Nations Order of Battle)

2000년 1월 1일 기준 실제 역사적 군사 배치와 무기 체계를 120턴 밸런스에 맞추어 모델링한 국가별 초기 편제(OOB, Order of Battle) 매트릭스이다.

```mermaid
graph TB
    subgraph GlobalMilitaryOrder ["2000년 세계 10대 군사 강국 초기 역량"]
        USA["미국 (USA)<br/>초강대국 / 글로벌 투사 / 스텔스 선점"]
        RUS["러시아 (RUS)<br/>소련 유산 기갑·미사일 / 체첸 재정비"]
        CHN["중국 (CHN)<br/>인민해방군 양적 대군 / 현대화 과도기"]
        KOR["대한민국 (KOR)<br/>고밀도 화력·기계화 군단 / 북한 대치"]
        JPN["일본 (JPN)<br/>첨단 8·8 해상자위대 / 전수방위 제약"]
        EUR["유럽 3국 (GBR/DEU/FRA)<br/>NATO 연합 방위 / 정예화 원정군"]
        IND["인도 (IND)<br/>대규모 지상군 / 양면 전선 억제"]
        BRA["브라질 (BRA)<br/>남미 최대 군사력 / 정글 작전 특화"]
    end
```

### 3.1 국가별 군사 데이터 매트릭스 (2000.01 기준)

| 국가코드 | 국가명 | 육군 사단/여단 | 해군 전단 | 공군 비행단 | 비대칭/특수전 (SOF / Cyber / BMD) | 주요 핵심 보유 장비 |
| :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **KOR** | 대한민국 | 보병 18, 기계화 6, 기갑 2, 해병 2 (총 28) | 7 (기동전단 3, 잠수함전대 4) | 12 (제공 10, 초계 2) | SOF 3여단, Cyber Tier 1, BMD 1여단 | K1/K1A1 전차, K-9 자주포, 장보고급 잠수함, KF-16 |
| **USA** | 미국 | 보병 2, 기계화 4, 기갑 2, 공수 1, 해병 1 (총 10) | 24 (CSG 11, SAG 8, SSN 5) | 48 (제공 32, 스텔스 4, 폭격 8, 초계 4) | SOF 8여단, Cyber Tier 3, BMD 6여단 | M1A2 에이브람스, 니미츠급 항모, F-22A(선행), B-2 스텔스 |
| **CHN** | 중국 | 보병 50, 기계화 18, 기갑 5, 해병 2 (총 75) | 18 (SAG 10, 잠수함전대 8) | 35 (제공 30, 폭격 5) | SOF 4여단, Cyber Tier 2, BMD 4여단 (제2포병) | Type 96/99 전차, 소브레멘니급 구축함, Su-27SK, DF-21 |
| **RUS** | 러시아 | 보병 20, 기계화 12, 기갑 6, 공수 2 (총 40) | 15 (CSG 1, SAG 8, SSN 6) | 22 (제공 16, 폭격 4, 초계 2) | SOF 5여단, Cyber Tier 2, BMD 5여단 (S-300) | T-80U/T-90, 쿠즈네초프 항모, 아쿨라급 SSN, Su-27/30, Tu-160 |
| **JPN** | 일본 | 기동보병 6, 기갑 1, 공수 1, 수륙기동 1 (총 9) | 14 (호위대군 10, 잠수함전대 4) | 18 (제공 14, 초계 4) | SOF 1여단, Cyber Tier 1, BMD 3여단 | 90식 전차, 콩고급 이지스 구축함, 오야시오급, F-15J |
| **DEU** | 독일 | 기계화 4, 기갑 3, 공수 1 (총 8) | 5 (SAG 3, 잠수함전대 2) | 14 (제공 14) | SOF 2여단 (KSK), Cyber Tier 1, BMD 2여단 | 레오파르트 2A5/A6, PzH 2000 자주포, Type 212A, 토네이도 |
| **GBR** | 영국 | 기계화 3, 기갑 2, 해병 1 (총 6) | 8 (경항모 2, SAG 3, SSN 3) | 15 (제공 12, 초계 3) | SOF 3여단 (SAS/SBS), Cyber Tier 2, BMD 2여단 | 챌린저 2 전차, 인빈시블급 경항모, 트라팔가급 SSN, 유로파이터 |
| **FRA** | 프랑스 | 기계화 3, 기갑 2, 외인부대 1, 해병 1 (총 7) | 8 (원자력항모 1, SAG 4, SSN 3) | 16 (제공 14, 폭격 2) | SOF 2여단, Cyber Tier 1, BMD 2여단 | 르클레르 전차, 샤를 드골 항모, 뤼비급 SSN, 미라주 2000-5 |
| **IND** | 인도 | 보병 22, 산악 6, 기갑 5, 공수 2 (총 35) | 10 (경항모 1, SAG 6, 잠수함 3) | 18 (제공 16, 초계 2) | SOF 3여단, Cyber Tier 1, BMD 2여단 | T-72M1/T-90S, 비라트 항모, Su-30MKI, 프렌치 미라주 2000 |
| **BRA** | 브라질 | 보병 7, 정글 3, 기갑 1, 해병 1 (총 12) | 4 (경항모 1, SAG 2, 잠수함 1) | 8 (제공 6, 초계 2) | SOF 1여단, Cyber Tier 1, BMD 0여단 | 레오파르트 1A5, 상파울루 항모, F-5M 타이거 II, 슈퍼투카노 |

---

## 4. 5단계 전투 해결 라이프사이클 (5-Stage Combat Resolution Lifecycle)

두 국가 간 국경 충돌, 전면 침공, 해상 봉쇄 등의 교전 명령이 하달되면, 엔진은 1턴(1개월) 내에 다음 **5단계 파이프라인(5-Stage Pipeline)**을 엄격히 순차 실행하여 결과를 도출한다.

```mermaid
sequenceDiagram
    autonumber
    participant A as 공격국 (Attacker)
    participant Engine as 로컬 결정론 엔진 (:core:engine)
    participant D as 방어국 (Defender)

    Note over Engine: Phase 1: Reconnaissance & Intelligence
    Engine->>Engine: C4ISR/위성/첩보망 대조 -> 기습 계수 (Surprise Multiplier) 산출
    
    Note over Engine: Phase 2: Stand-off Strike & EW
    Engine->>Engine: 사이버전 마비 -> 탄도/순항미사일 일제사격 vs BMD 요격망 대결
    
    Note over Engine: Phase 3: Maneuver & Combined Arms
    Engine->>Engine: 제공권(ASR) 공중전 -> 제해권 함대결전 -> 지상 제병합동 화력교환 (란체스터)
    
    Note over Engine: Phase 4: Logistics & Supply Attrition
    Engine->>Engine: 진격 심도 계산 -> 보급선 감쇄(D_decay) 및 결손 패널티 적용
    
    Note over Engine: Phase 5: Exploitation & Ceasefire
    Engine->>Engine: 사기 붕괴/수도 위협 체크 -> 전선 이동 거리 확정 및 외교적 휴전 압력 갱신
```

---

### 4.1 Phase 1: 정찰 및 정보 획득 단계 (Reconnaissance & Intelligence)

교전 개시 직전, 양국의 첩보 수준(Intelligence Tier, 1~5)과 정찰 자산(조기경보기, 정찰위성, 특수부대 침투)에 따라 전장의 안개(Fog of War)와 **전술적 기습 계수 ($\kappa_{surprise}$)**가 결정된다.

#### (1) 정보 우위 지수 (Information Dominance Index, $IDI$)
$$IDI = \frac{IntelTier_A \times 1.5 + AEW_A \times 0.5 + SpecOps_A \times 0.3}{IntelTier_D \times 1.5 + AEW_D \times 0.5 + SpecOps_D \times 0.3 + 0.01}$$
- $AEW$: 조기경보통제기 및 해상초계비행단 수
- $SpecOps$: 적 후방에 침투한 특수작전여단 수

#### (2) 기습 성공 판정 및 기습 계수 ($\kappa_{surprise}$)
$$IDI \ge 1.8 \implies \text{완전 기습 (Ambush/Surprise Attack)}$$
$$0.6 < IDI < 1.8 \implies \text{정규 조우전 (Standard Engagement)}$$
$$IDI \le 0.6 \implies \text{역기습 및 매복 피습 (Counter-Ambushed)}$$

$$\kappa_{surprise} = \text{clamp}(0.75 + 0.25 \times IDI, 0.70, 1.45)$$
- **기습 성공 시 ($IDI \ge 1.8$)**: 공격측 Phase 2 원거리 타격력 **+45%**, 방어측 초기 반응 지연으로 방공망 요격 확률 **-30% 페널티**.

---

### 4.2 Phase 2: 원거리 타격 및 방공/전자전 단계 (Stand-off Strike & EW)

지상군 및 함대가 물리적으로 격돌하기 전, 미사일 전력과 사이버/전자전 부대가 적의 지휘부, 활주로, 레이더 통신망을 타격한다.

#### (1) 사이버 및 전자전 마비율 ($EW_{disruption}$)
공격측 사이버 역량($CyberTier_A$)과 방어측 사이버 방어력($CyberTier_D$)의 격차:
$$EW_{disruption} = \max\left(0.0, 0.12 \times (CyberTier_A - CyberTier_D)\right)$$
- 전자전 마비율이 $0.24$ 이상일 경우 방어측 통합방공망(IAD)의 요격 효율이 **$24\%$ 하락**하고 공군 출격률이 저하된다.

#### (2) 원거리 탄도/순항미사일 일제사격 (Salvo Math)
발사된 스탠드오프 미사일 총 화력 $MissileSalvo$:
$$MissileSalvo = \sum (\text{SAGCount} \times 40 + \text{BomberCount} \times 60 + \text{MissileBrigades} \times 80)$$

방어측 통합방공/BMD 여단의 복합 요격 확률 ($P_{intercept}$):
$$P_{intercept} = 1.0 - \prod_{k=1}^{BMD} \left( 1.0 - P_{single, k} \times (1.0 - EW_{disruption}) \right)$$
- $P_{single}$: 패트리어트 PAC-3 / S-300급 요격체계 단일 포대 명중률 (기준값 0.65).
- 통과된 잔여 탄두는 적 비행단과 병참 허브를 파괴하여 **Phase 3 적 공군 가용 비행단 수의 10~30%를 사전 무력화**한다.

---

### 4.3 Phase 3: 기동 및 제병합동 교전 단계 (Maneuver & Combined Arms)

본 단계는 전역의 핵심 화력 교환 단계로, 제공권 경쟁 $\to$ 해상 제해권 결전 $\to$ 지상 제병합동 돌파의 순서로 계산된다.

#### (1) 제공권 비율 ($ASR$) 및 공중 지원 승수 ($M_{air}$)
$$ASR = \frac{Wings_A \times (1.0 + 0.25 \times TechTier_A) \times \kappa_{surprise}}{Wings_A \times (1.0 + 0.25 \times TechTier_A) + Wings_D \times (1.0 + 0.25 \times TechTier_D) + 0.01}$$
$$M_{air} = 0.75 + 0.60 \times ASR \quad (M_{air} \in [0.75, 1.35])$$

#### (2) 제해권 및 해상 화력 투사 ($M_{naval}$)
해안 또는 군도 지형인 경우 함대의 토마호크 및 함포 지원 반영:
$$M_{naval} = 1.0 + 0.04 \times \min(Fleets_{coastal}, 5) \times NavalDominance \quad (M_{naval} \in [1.0, 1.20])$$

#### (3) 란체스터 제곱법칙 기반 화력 교환 공식
지상 제병합동 유효 전투력 $CP_A, CP_D$:
$$CP_A = \left[ \sum (Count_{A, k} \times STR_k) \times (1.0 + 0.15 \times TechTier_A) \right] \times F_{supply}(S_A) \times M_{affinity}[A, D] \times M_{air} \times M_{naval}$$
$$CP_D = \left[ \sum (Count_{D, k} \times STR_k) \times (1.0 + 0.15 \times TechTier_D) \right] \times F_{supply}(S_D) \times TerrainBonus_D \times M_{affinity}[D, A]$$

- **상호 피해량 (Damage Exchange)**:
$$\text{Damage}_{A \to D} = 0.08 \times \frac{(CP_A)^{1.25}}{(CP_D)^{0.25} + 1.0}$$
$$\text{Damage}_{D \to A} = 0.08 \times \frac{(CP_D)^{1.25}}{(CP_A)^{0.25} + 1.0}$$

- **지형 방호 보너스 ($TerrainBonus_D$)**:
  - 평원(Plains): $1.00$
  - 산악(Mountains): $1.45$ (방어측 화력 45% 증폭, 기갑 기동력 50% 삭감)
  - 도시/요새화 지역(Urban/Fortified): $1.60$ (보병 방호력 극대화)
  - 정글(Jungle): $1.35$ (차량 기동 불가, 근접전 강제)

---

### 4.4 Phase 4: 병참 소모 및 보급선 차단 단계 (Logistics & Supply Attrition)

전투가 진행됨에 따라 전선이 이동하고 탄약과 연료가 급격히 소모된다.

#### (1) 전진 심도 및 병참선 연장 감쇄 ($D_{distance}$)
공격군이 적 영토로 전진한 거리($DistanceKm$):
$$D_{distance} = 2.5 \times \left( \frac{DistanceKm}{100} \right)$$

#### (2) 보급선 차단 및 자원 고갈 패널티
$$D_{decay} = D_{base}(전시 8.0) + D_{distance} + 6.0 \times (1.0 - ASR) + 4.0 \times SpecOps_{infiltrated} + 15.0 \times \theta_{oil}$$

- **시그모이드 보급 붕괴**: 보급 지수 $S$가 $40\%$ 미만으로 떨어질 경우, 사단의 장비 가동률이 급락하여 **부대 탈주 및 비전투 손실률이 매달 8%씩 가산**된다.
- **인명 손실과 장비 손실의 분리 정산**:
  - 전사/부상자($Casualties$): $Damage \times 0.65 \times (1.0 - 0.08 \times MedicalTier)$
  - 전차/장갑차 파괴($EquipmentLoss$): $\min(0.40, \frac{Damage}{TotalSTR} \times 1.20)$

---

### 4.5 Phase 5: 전과 확대 및 휴전/항복 협상 단계 (Exploitation & Ceasefire)

교전의 승패가 갈린 후, 패주 부대에 대한 전과 확대(Exploitation)와 외교적 정전 조건이 산출된다.

```mermaid
stateDiagram-v2
    direction LR
    Engaged: 격전 중 (Active Frontline)
    Breakthrough: 전선 돌파 (Breakthrough)
    Encirclement: 적 주력 포위 섬멸 (Pocket Trapped)
    Collapse: 전선 붕괴 및 항복 (Surrender / Armistice)

    Engaged --> Breakthrough: 피해비 2.5:1 이상 달성
    Breakthrough --> Encirclement: 기갑/공수 쐐기 기동 성공
    Encirclement --> Collapse: 보급 15% 미만 & 사기 고갈
    Engaged --> Collapse: 수도 함락 또는 정권 안정도 0%
```

#### (1) 부대 사기 및 항복 임계치 (Morale & Surrender)
각 사단은 누적 피해율이 50%를 초과하고 보급이 단절될 경우 자율 전투력을 상실하고 항복(Disarmed) 상태로 전환된다.

#### (2) 외교적 휴전 압력 점수 (Armistice Pressure Score, $APS$)
국제사회(UN 안보리)와 국내 여론이 전쟁을 중단하도록 압박하는 수치:
$$APS = 0.5 \times Casualties_{total} + 2.0 \times WarDurationMonths + 0.8 \times (100 - Stability) + InternationalSanctionsPenalty$$
- $APS \ge 100$ 도달 시, 양국에 **강제 휴전 협정(UN Ceasefire Resolution)** 이벤트가 팝업되며 거부 시 국가 안정도가 매턴 $-15\%$씩 폭락한다.

---

## 5. 5대 전구 전쟁 화약고 시나리오 (5 Great Theater Flashpoints)

2000년대 동아시아, 유럽, 중동, 남아시아에서 발생 가능한 대표적인 5대 지정학적 발화점의 전장 환경, 대립 세력, 초기 작전계획 및 승리 조건을 규정한다.

---

### 5.1 시나리오 1: 한반도 전면전 (Korean Peninsula High-Intensity Conflict)

> **전장 코드**: `THEATER_KOREA`  
> **관련 국가**: 대한민국(KOR), 미국(USA) vs 북한(PRK), 중국(CHN 잠재적 개입)  
> **지형 특성**: 수도권 초밀집 고층건물군, 중부 전선 산악 요새화 진지, 서해/동해 천해 및 기뢰 지대

```mermaid
graph TD
    PRK_Artillery[북한 갱도포병 전방 기습 포격<br/>170mm 곡산포 / 240mm 방사포] -->|수도권 불바다 위협| Seoul_Defense[수도권 방공 및 대화력전 수행]
    KOR_USA_Counter[한미연합군 작전계획 5027 반격<br/>K-9/MLRS 대화력전 & 공중폭격] -->|DMZ 돌파| North_Advance[평양-원산선 종심 진격]
    US_Marines[제3해병기동군 한미 연합 상륙<br/>원산 / 남포 양면 상륙작전] -->|퇴로 차단| Encircle_Pyongyang[북한군 주력 포위]
    China_Intervention{중국 인민해방군 개입 여부<br/>북부전구 3개 집단군 압록강 월경} -->|개입 시| World_War_3[제3차 대전 확전]
    China_Intervention -->|불개입 시| Korean_Unification[자유민주주의 한반도 통일]
```

#### (1) 전구 고유 교전 메커니즘
1. **북한 장사정포 수도권 위협 지수 ($\Theta_{artillery}$)**:
   - 개전 첫 달(Turn 1), 북한의 1,000여 문 장사정포 일제사격으로 대한민국 산업 인프라 파괴:
     $$\Delta Money_{damage} = -\$15\text{B}, \quad \Delta Stability = -12\%, \quad \text{민간 사상자 } 80,000\text{명}$$
   - 플레이어가 **대화력전(Counter-Battery Fire)** 및 공중 타격을 집중하지 않을 경우 매달 서울 경제 피해 지속.
2. **미군 증원 전력 지연 공식 (TPFDD Flow)**:
   - 미 본토 및 주일미군의 해상/공중 증원군은 즉시 도착하지 않고 3단계로 전개:
     - $Turn + 0$: 주한미군 2사단 및 7공군 (상시 가용)
     - $Turn + 1$: 주일미군 해병대 및 제7함대 항모타격전단(CSG) 2개 전개
     - $Turn + 2$: 미 본토 기동육군 4개 사단 및 중폭격기 전단 전구 전개 완료

#### (2) 승리 및 종결 조건
- **한미 연합 승리 (완전 통일)**: 평양 점령 + 북한 전술핵 시설 무력화 + 중국 국경선에서 안정적 완충선 확보.
- **정전/분단 지속**: 군사분계선 부근에서 교착 상태 진입 후 UN 주도 휴전 협정 체결.
- **패배**: 수도 서울 함락 및 한미동맹 붕괴.

---

### 5.2 시나리오 2: 대만 해협 양안 위기 (Taiwan Strait Crisis)

> **전장 코드**: `THEATER_TAIWAN_STRAIT`  
> **관련 국가**: 중국(CHN) vs 대만(TWN), 미국(USA), 일본(JPN 후방기지 지원)  
> **지형 특성**: 폭 160km의 거친 해협, 조수간만의 차가 큰 갯벌, 타이베이 도시화 산악 지형

```mermaid
flowchart LR
    A[중국 인민해방군<br/>DF-21 대함탄도탄 & 공습] --> B[대만 해안/비행장 초토화<br/>해상 봉쇄망 구축]
    B --> C{미 해군 CSG 개입<br/>제1도련선 돌파 시도}
    C -->|A2/AD 차단 성공| D[중국 대규모 합동상륙작전<br/>타이베이 포위]
    C -->|이지스 요격 및 보급선 파괴| E[중국 상륙선단 해상 격침<br/>양안 침공 실패]
```

#### (1) 전구 고유 교전 메커니즘
1. **반접근/지역거부 (Anti-Access/Area-Denial, A2/AD) 지수**:
   - 중국 동부전구의 해안 대함미사일 기지(ASBM DF-21D 및 YJ-12)로 인해 대만 반경 800km 내 미 해군 항모 진입 시 매 턴 **함대 피해 확률 35% 발생**.
   - 미군은 스텔스 폭격기(B-2) 및 원자력 잠수함(SSN)으로 해안 미사일 포대를 선제 파괴(SEAD)해야 안전한 항모 전개 가능.
2. **해협 도하 상륙 소모율 ($\Omega_{amphibious}$)**:
   - 160km 해협을 건너는 중국 수송선단은 대만 해협의 제해권과 제공권을 80% 이상 장악하지 못할 경우:
     $$\text{상륙사단 손실률} = 1.0 - (0.4 \times ASR + 0.6 \times NavalDominance)$$
     - 제해권 미확보 도하 시 상륙 병력의 **최대 60%가 바다에서 수장**.

#### (2) 승리 및 종결 조건
- **중국 승리 (양안 통일)**: 타이베이 및 주요 항만 3곳 점령, 대만 지도부 투항.
- **대만/미국 승리 (현상 유지)**: 중국 상륙함대의 70% 이상 격침, 해상 봉쇄 와해.

---

### 5.3 시나리오 3: NATO-러시아 동유럽 국경 분쟁 (NATO-Russia Frontier Tension)

> **전장 코드**: `THEATER_EASTERN_EUROPE`  
> **관련 국가**: 러시아(RUS), 벨라루스 vs NATO(미국, 독일, 영국, 프랑스, 폴란드)  
> **지형 특성**: 수발키 회랑(Suwalki Gap), 발트해 얕은 수심, 폴란드 대평원, 벨라루스 삼림 습지대

#### (1) 전구 고유 교전 메커니즘
1. **수발키 회랑 봉쇄 위협 (Suwalki Chokepoint)**:
   - 칼리닌그라드 역외영토와 벨라루스를 잇는 65km 회랑이 러시아 기갑부대에 의해 차단될 경우, 발트 3국(에스토니아, 라트비아, 리투아니아)의 육상 보급선이 $100\%$ 단절되어 발트 전구 NATO 주둔군의 **보급 수준이 매달 $-20$씩 급감**.
2. **칼리닌그라드 A2/AD 버블**:
   - 러시아의 S-300/400 방공체계와 이스칸데르-M 미사일이 발트해 상공 전역을 장악하여 NATO의 근접항공지원(CAS)을 강력히 거부.

#### (2) 승리 및 종결 조건
- **러시아 승리**: 수발키 회랑 완전 장악 + 발트 3국 수도 점령 및 NATO 분열 유도.
- **NATO 승리**: 수발키 회랑 방어선 고수 + 칼리닌그라드 무력화 + 러시아 지상군 국경선 밖 격퇴.

---

### 5.4 시나리오 4: 남중국해 항행의 자유 무력 충돌 (South China Sea Clash)

> **전장 코드**: `THEATER_SOUTH_CHINA_SEA`  
> **관련 국가**: 중국(CHN) vs 미국(USA), 동남아 연안국(베트남, 필리핀 등)  
> **지형 특성**: 스프래틀리/파라셀 군도, 산호초 인공섬 요새, 말라카 해협 해상교통로(SLOC)

#### (1) 전구 고유 교전 메커니즘
1. **인공섬 불침항모 기지화**:
   - 피어리 크로스, 수비 환초 등의 활주로와 레이더망이 중국 해상초계기 및 대함미사일 발사 플랫폼으로 기능.
2. **말라카 해협 원유 수송로 봉쇄 (The Malacca Dilemma)**:
   - 미 해군이 말라카 해협을 봉쇄할 경우 중국의 월간 원유 수입량 **-80% 강제 차단**, 3턴 지속 시 중국 경제성장률 $-6.0\%$p 폭락.

#### (2) 승리 및 종결 조건
- **중국 승리**: 남중국해 9단선 내 미 해군 완전 축출, 주요 군도 군사기지화 완수.
- **미국/동맹국 승리**: 인공섬 요새 전면 비무장화, 항행의 자유(FONOP) 보장 협정 체결.

---

### 5.5 시나리오 5: 인도-파키스탄 카슈미르 분쟁 (India-Pakistan Border Skirmish)

> **전장 코드**: `THEATER_KASHMIR`  
> **관련 국가**: 인도(IND) vs 파키스탄(PAK), 중국(동태적 지원)  
> **지형 특성**: 해발 5,000m 이상의 시아첸 빙하, 히말라야 험애 협곡, 펀자브 반건조 평원

#### (1) 전구 고유 교전 메커니즘
1. **콜드 스타트 교리 (Cold Start Doctrine)**:
   - 인도의 8개 통합 전투단(IBG)이 선전포고 72시간 내에 파키스탄 국경을 15~30km 돌파하여 보복 타격 수행.
2. **전술핵 무기 에스컬레이션 사다리 (Nuclear Threshold)**:
   - 파키스탄 정규군 전선이 붕괴 직전에 도달할 경우 저위력 전술핵(Nasr) 사용 위험도 급증. 전술핵 사용 시 전 세계 안정도 $-25\%$p 폭락 및 즉각적 국제 제재 발동.

#### (2) 승리 및 종결 조건
- **인도 승리**: 카슈미르 실질통제선(LoC) 안정화 및 테러 침투 루트 완전 봉쇄.
- **파키스탄 승리**: 인도군 진격 저지 및 국제사회 카슈미르 자결권 공론화 성공.

---

## 6. Kotlin 시뮬레이션 엔진 참조 구현 (`:core:engine`)

엔진 내부에서 군사 작전 및 5단계 교전을 연산하는 불변 데이터 클래스와 순수 결정론적 파이프라인 구현체이다.

```kotlin
package com.ironmillennium.core.engine.military

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// --- 군사 도메인 열거형 및 기본 모델 ---

enum class MilitaryBranch { ARMY, NAVY, AIR_FORCE, ASYMMETRIC }

enum class UnitArchetype(
    val branch: MilitaryBranch,
    val baseStrength: Double,
    val manpowerRequired: Int,
    val baseMonthlyCost: Double,
    val oilUpkeep: Double,
    val steelUpkeep: Double,
    val electronicsUpkeep: Double
) {
    INFANTRY_DIV(MilitaryBranch.ARMY, 100.0, 14000, 12_000_000.0, 1.0, 1.0, 0.0),
    MECHANIZED_DIV(MilitaryBranch.ARMY, 180.0, 12000, 18_000_000.0, 2.5, 2.0, 0.5),
    ARMORED_DIV(MilitaryBranch.ARMY, 240.0, 10000, 25_000_000.0, 4.0, 3.5, 1.0),
    AIR_ASSAULT_BGD(MilitaryBranch.ARMY, 130.0, 5000, 15_000_000.0, 2.0, 0.5, 1.0),
    MARINE_BGD(MilitaryBranch.ARMY, 140.0, 6500, 16_000_000.0, 2.0, 1.5, 0.5),

    CARRIER_STRIKE_GROUP(MilitaryBranch.NAVY, 450.0, 7500, 65_000_000.0, 8.0, 5.0, 3.0),
    SURFACE_ACTION_GROUP(MilitaryBranch.NAVY, 280.0, 3200, 35_000_000.0, 4.5, 3.5, 2.0),
    SUBMARINE_SQUADRON(MilitaryBranch.NAVY, 220.0, 800, 28_000_000.0, 1.5, 2.0, 2.0),

    AIR_SUPERIORITY_WING(MilitaryBranch.AIR_FORCE, 200.0, 1800, 30_000_000.0, 4.0, 0.5, 2.5),
    STEALTH_STRIKE_WING(MilitaryBranch.AIR_FORCE, 320.0, 1200, 55_000_000.0, 3.5, 0.5, 4.0),
    MARITIME_PATROL_WING(MilitaryBranch.AIR_FORCE, 110.0, 1000, 18_000_000.0, 2.5, 0.5, 2.5),
    STRATEGIC_BOMBER_WING(MilitaryBranch.AIR_FORCE, 300.0, 2200, 48_000_000.0, 6.0, 2.5, 2.0),

    SPECIAL_FORCES_BGD(MilitaryBranch.ASYMMETRIC, 150.0, 2500, 14_000_000.0, 0.5, 0.2, 1.5),
    CYBER_OFFENSIVE_UNIT(MilitaryBranch.ASYMMETRIC, 120.0, 500, 10_000_000.0, 0.0, 0.0, 3.0),
    BMD_AIR_DEFENSE_BGD(MilitaryBranch.ASYMMETRIC, 160.0, 1500, 22_000_000.0, 0.5, 2.0, 3.5)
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
    val intelTier: Int = 1
)

data class CombatResult(
    val stage1SurpriseMultiplier: Double,
    val stage2MissileInterceptionRate: Double,
    val stage3AttackerAirSuperiority: Double,
    val damageDealtToDefender: Double,
    val damageDealtToAttacker: Double,
    val defenderCasualties: Int,
    val attackerCasualties: Int,
    val frontlineAdvanceKm: Double,
    val isBreakthrough: Boolean,
    val armisticePressureIncrease: Double
)

// --- 순수 결정론적 전투 파이프라인 ---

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
        // [Phase 1: Reconnaissance & Intelligence]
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

        // [Phase 3: Combined Arms Firepower & ASR]
        val attWings = (attacker.units[UnitArchetype.AIR_SUPERIORITY_WING] ?: 0) +
                       (attacker.units[UnitArchetype.STEALTH_STRIKE_WING] ?: 0)
        val defWings = (defender.units[UnitArchetype.AIR_SUPERIORITY_WING] ?: 0) +
                       (defender.units[UnitArchetype.STEALTH_STRIKE_WING] ?: 0)

        val asr = ((attWings * (1.0 + 0.25 * attacker.techTier) * surpriseMultiplier) /
            ((attWings * (1.0 + 0.25 * attacker.techTier)) +
             (defWings * (1.0 + 0.25 * defender.techTier)) + 0.01)).coerceIn(0.0, 1.0)

        val mAirAttacker = 0.75 + 0.60 * asr
        val mAirDefender = 0.75 + 0.60 * (1.0 - asr)

        val doctrineMultAtt = DOCTRINE_AFFINITY[attacker.doctrine]?.get(defender.doctrine) ?: 1.00
        val doctrineMultDef = DOCTRINE_AFFINITY[defender.doctrine]?.get(attacker.doctrine) ?: 1.00

        var rawAttackerPower = attacker.units.entries.sumOf { (arch, count) ->
            count * arch.baseStrength * (1.0 + 0.15 * attacker.techTier)
        }
        var rawDefenderPower = defender.units.entries.sumOf { (arch, count) ->
            count * arch.baseStrength * (1.0 + 0.15 * defender.techTier)
        }

        val effAttacker = rawAttackerPower * calculateSigmoidSupplyFactor(attacker.supplyLevel) *
                          doctrineMultAtt * mAirAttacker * surpriseMultiplier
        val effDefender = rawDefenderPower * calculateSigmoidSupplyFactor(defender.supplyLevel) *
                          doctrineMultDef * mAirDefender * terrain.defenseBonus

        // 란체스터 제곱 법칙 (Lanchester Power Law Exchange)
        val lethality = 0.08
        val damageToDefender = lethality * (effAttacker.pow(1.25) / (effDefender.pow(0.25) + 1.0))
        val damageToAttacker = lethality * (effDefender.pow(1.25) / (effAttacker.pow(0.25) + 1.0))

        val defCasualties = (damageToDefender * 0.65 * 100).roundToInt()
        val attCasualties = (damageToAttacker * 0.65 * 100).roundToInt()

        // [Phase 4 & 5: Attrition & Breakthrough]
        val ratio = damageToDefender / (damageToAttacker + 0.01)
        val isBreakthrough = ratio >= 2.2
        val frontlineAdvance = if (isBreakthrough) {
            max(0.0, 25.0 * (ratio - 1.5))
        } else if (ratio >= 1.0) {
            5.0 * ratio
        } else {
            -10.0 * (1.0 / ratio)
        }

        val armisticePressure = (attCasualties + defCasualties) / 2000.0 + (if (isBreakthrough) 8.0 else 2.0)

        return CombatResult(
            stage1SurpriseMultiplier = surpriseMultiplier,
            stage2MissileInterceptionRate = interceptionRate,
            stage3AttackerAirSuperiority = asr,
            damageDealtToDefender = damageToDefender,
            damageDealtToAttacker = damageToAttacker,
            defenderCasualties = defCasualties,
            attackerCasualties = attCasualties,
            frontlineAdvanceKm = frontlineAdvance,
            isBreakthrough = isBreakthrough,
            armisticePressureIncrease = armisticePressure
        )
    }
}
```

---

## 7. 밸런스 튜닝 및 스노우볼링 방지 메커니즘 (Balance Calibration)

강대국(미국, 중국 등)의 일방적 독주나 급격한 게임오버를 방지하고 전략적 긴장감을 120턴 내내 유지하기 위해 다음과 같은 3대 음의 피드백(Negative Feedback) 억제 장치를 가동한다.

### 7.1 종심 방어 및 저항선 강화 (Anti-Snowballing)
1. **병참선 신장 페널티**: 적 본토 깊숙이 진격할수록($DistanceKm \uparrow$) 월간 유류 소모가 지수함수적으로 증가하고 보급선 차단 위험이 극대화된다.
2. **비정규 파르티잔 저항**: 점령지 주민 안정도가 낮을수록 점령군 사단 유지비가 **+50% 급증**하며 후방 비행단/보급고 사보타주가 빈번히 발생한다.

### 7.2 전쟁 피로도 (War Weariness Escalation)
- 교전이 6개월 이상 장기화될 경우:
  $$\Delta Stability_{war\_weariness} = -1.5 \times (WarMonths - 5)$$
  $$\Delta PublicOpinion_{protest} = -2.0 \times (WarMonths - 5)$$
- 아무리 군사적으로 승리하고 있더라도 국내 반전 시위와 지지율 폭락으로 인해 정권 전복 위기에 몰리므로, 플레이어는 속전속결 후 유리한 조건의 강화를 도모해야 한다.

### 7.3 초강대국의 국제 제재 및 연합 포위망
- 플레이어가 침략 전쟁을 개시하고 타국 수도를 위협할 경우, 타 AI 국가들 간의 양자 관계도가 개선되며 반(反)침략 동맹(Coalition)이 자동 결성된다.
- UN 안보리 제재로 인해 국제 무역수지가 **$-70\%$ 차단**되어 군수 공장 가동에 필요한 희토류 및 석유 수입이 전면 동결된다.
