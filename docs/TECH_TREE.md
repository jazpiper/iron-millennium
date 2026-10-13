# Iron Millennium — Technology Tree Specification Document

> **문서 버전**: v1.0.0  
> **기준 타임라인**: 2000년 1월 ~ 2009년 12월 (총 120턴, 1턴 = 1개월)  
> **적용 엔진**: `:core:engine` (`TechTreeManager`), Room Database (`tech_nodes`)  
> **상태 매핑**: [`NationState.tech`](DATA_SCHEMA.md#L92-L110) 및 관련 전투/경제 수치 모델

---

## 1. 개요 및 설계 철학 (Overview & Design Philosophy)

### 1.1 기술 트리의 역할
`Iron Millennium`에서 기술(Technology)은 단순한 공격력/방어력 증가용 패시브 버프가 아닙니다.
21세기 초반 10년(2000~2009)은 군사·사회·경제가 아날로그-디지털 과도기에서 **초연결 네트워크 중심전(NCW)**과 **무인/스텔스/정밀타격 혁명**으로 도약하던 격변기였습니다.

본 기술 트리는 다음 3대 철학을 엄격히 준수합니다:
1. **현실적 개발 주기 (Realistic Pacing & Opportunity Cost)**:
   - 총 120턴 중 단일 국가가 모든 기술을 마스터하는 것은 불가능합니다.
   - 플레이어는 10년간 약 18~25개 내외의 기술만 선별 연구할 수 있으므로, 국가의 전략적 생존 방향(스텔스 항공패권 vs 사이버·정보전 vs 기갑 방호망 vs 첨단 IT 경제)을 명확히 선택해야 합니다.
2. **다분야 융합 의존성 (Cross-Disciplinary Synergies)**:
   - 현대 첨단 무기는 단일 분야 연구만으로 완성되지 않습니다. 예를 들어 능동방어체계(APS)는 *신소재 복합장갑*과 *고속 연산 칩/레이더* 기술이 교차 결합되어야 해금됩니다.
3. **결정론적 수치 변경 (Deterministic State Modifiers)**:
   - 모든 기술 언락 효과는 `NationState` 스키마(`DATA_SCHEMA.md`)에 명시된 자원 수급, 경제 성장률, 사이버 전력 티어, 전투 효율성 계수에 즉시·영구적으로 반영됩니다.

---

## 2. 4대 핵심 분야 (4 Technology Disciplines)

```mermaid
graph TD
    subgraph D1 ["1. 군사 무기 및 작전 교리 (Military Weaponry & Doctrine)"]
        D1_Desc["정밀유도탄, 능동방어, 무장 드론, 극초음속, 현대 시가전 및 네트워크 교리"]
    end
    subgraph D2 ["2. IT / 사이버 / 인공지능 (IT, Cyber & AI)"]
        D2_Desc["3G/4G 통신망, 슈퍼컴퓨팅, 사이버 사령부, 전장 빅데이터 융합, 양자 암호"]
    end
    subgraph D3 ["3. 에너지 및 첨단 소재 (Energy & Advanced Materials)"]
        D3_Desc["복합장갑, 리튬이온, 탄소나노튜브, 초고온 세라믹(UHTC), 차세대 원자력"]
    end
    subgraph D4 ["4. 항공우주 및 C4ISR (Aerospace & C4ISR)"]
        D4_Desc["이지스 시스템, 중고도 UAV, AESA 레이더, 5세대 스텔스, 유무인 복합 편대"]
    end

    D2 -.->|"고속 연산망 공급"| D1
    D3 -.->|"경량 내열 복합재 공급"| D4
    D4 -.->|"위성 및 공중 감시 데이터"| D1
    D3 -.->|"방호재 및 펄스 전원"| D1
    D2 -.->|"전장 C4I 융합"| D4
```

1. **군사 무기 및 교리 (Military Weaponry & Doctrine - `MIL`)**:
   지상·해상·공중의 직접 타격 수단, 방호 장비, 교전 교리 현대화.
2. **IT / 사이버 / 인공지능 (IT, Cyber & AI - `IT`)**:
   국가 통신 인프라, 암호학, 사이버 공격/방어 사령부, 전장 자동화 및 인공지능.
3. **에너지 및 첨단 소재 (Energy & Advanced Materials - `MAT`)**:
   고밀도 전력원, 복합 탄소소재, 초고온 내열 합금, 스텔스 전파흡수 도료.
4. **항공우주 및 C4ISR (Aerospace & C4ISR - `AERO`)**:
   스텔스 항공역학, 능동전자주사배열(AESA), 군사정찰위성, 지휘통제(C4ISR) 네트워크.

---

## 3. 4대 연대기적 티어 및 120턴 밸런스 구조 (Chronological Tiers & Pacing)

| 티어 | 역사적 시기 | 턴 구간 | 분야별 평균 연구 기간 | 연구 비용 가중치 | 슬롯 운영 및 시대적 테마 |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **Tier 1** | **2000 ~ 2002** | 1 ~ 36턴 | **4 ~ 6개월** | $1.5B ~ $3.0B / 전자 5~10 | **밀레니엄 여명기 (제1막)**: 기본 1슬롯 운용. 3G 개막, JDAM 정밀폭격 실용화, 이지스 구축함, 초기 정찰 UAV |
| **Tier 2** | **2003 ~ 2005** | 37 ~ 72턴 | **8 ~ 12개월** | $4.0B ~ $8.0B / 전자 15~25 | **비대칭 및 기동 혁신 (제2막)**: Turn 37+ 하드 게이트. 사이버 사령부 완제+조건 충족 시 제2슬롯 해금. 4G, 능동방어체계(APS), 스텔스기 |
| **Tier 3** | **2006 ~ 2008.08** | 73 ~ 104턴 | **12 ~ 16개월** | $10.0B ~ $18.0B / 전자 30~45 | **차세대 하이테크 격돌 (제3막)**: Turn 73+ 하드 게이트. 클라우드 SOC 완제+Top 7 GDP 시 제3슬롯 해금. 드론 스웜, 극초음속, 전장 AI |
| **Tier 4** | **2008.09 ~ 2009.12** | 105 ~ 120턴 | **18 ~ 24개월** | $20.0B ~ $35.0B / 전자 50~70 | **미래 전장의 서막 (제4막)**: Turn 105+ 하드 게이트. 양자암호 프로토타입, 6세대 유무인 복합기(CCA), 전구급 통합 AI 지휘망 |

### 3.1 연구 슬롯 운영 및 시대적 게이팅 (Anti-Snowball Slot Expansion)
- **기본 연구 슬롯**: 모든 국가는 턴 1(2000.01) 시작 시 기본 **1개의 활성 연구 프로젝트** 슬롯을 보유합니다.
- **제2 연구 슬롯 해금 조건 (Slot #2 Anti-Rushing Gate)**:
  - 선행 기술 `tech_it_t2_cyber_command` 연구 완료.
  - **[시대적 하드 게이트]**: 현재 게임 진행이 **Turn 37 이상 (제2막 진입)**일 것.
  - **[기초 연구 요건]**: Tier 1 기술을 최소 **4개 이상 완료**했을 것.
  - *기획 의도*: IT 트리를 맹목적으로 직진하여 15턴(2001년 초)만에 2슬롯을 확보하는 조기 스노우볼링을 원천 차단.
- **제3 연구 슬롯 해금 조건 (Slot #3 Anti-Rushing Gate)**:
  - 선행 기술 `tech_it_t3_cloud_soc` 연구 완료.
  - **[시대적 하드 게이트]**: 현재 게임 진행이 **Turn 73 이상 (제3막 진입)**일 것.
  - **[국가 국력 요건]**: 세계 GDP 랭킹 **Top 7 이내** 진입.
  - **[심화 연구 요건]**: Tier 2 기술을 최소 **3개 이상 완료**했을 것.
  - *기획 의도*: 초강대국 경제력과 다분야 연구 기반이 갖춰진 후반부에만 최대 슬롯(3개)을 허용하여 소국/개발도상국의 기술 독점 파탄 방지.

### 3.2 예산 집중 가속 및 연구 피로도 메커니즘 (Crash Program & Burnout Dynamics)
- **가속 슬라이더 가동 비용**:
  - 기본 월간 연구비의 **+200% 추가 투입** (총 300% 국고 비용 소모).
  - 연구 자금 비용은 R&D 예산 항목(세수 × R&D 비중)에서 먼저 결제하고, 초과분(`researchOverflow`, 가속 연구 등)만 추가 지출로 더한다. 전자부품·희토류·철강이 비축보다 모자라면 부족분을 세계 시장 단가로 사 온다.
  - 필요 자원(전자부품/철강 등)의 월간 소모량 +100% 가중.
- **수확 체감 (Diminishing Speed Returns)**:
  - 가속 1개월차: 프로젝트 진행도 **+30% 단축 가속**.
  - 가속 2개월차: 프로젝트 진행도 **+25% 가속**.
  - 가속 3개월차 이상 연속 유지 시: 프로젝트 진행도 **+15% 가속 (체감 상한선)**.
- **연구 번아웃 및 부작용 페널티 (Research Burnout Penalties)**:
  - **사회 안정도 소모**: 가속 유지 매월마다 **안정도 -1 (Domestic Stability)** 차감 (연구진 과로사, 학계 총파업, 군사화 반대 시위).
  - **연구 실패 리스크 (Research Failure Risk)**: 연속 가속 3개월차부터 매월 **5% 확률(최대 25%)**로 '연구소 화재/데이터 결손 돌발사고' 발생 $\to$ 해당 프로젝트 진행도 2개월분(Turn) 강제 소실.
  - **민간 R&D 구축 효과 (Crowding Out)**: 2개 슬롯 동시 가속 또는 6개월 이상 연속 가속 시, 국가 잠재 경제성장률 **연율 -0.1%p 둔화 디버프**(월 성장률에는 12로 나눠 반영). 기술 GDP 성장 보너스(`gdp_growth`)도 연율이며 12로 나눠 월 성장률에 더하고, 월 성장률은 +0.8%로 상한이 걸린다.
- **자동 서킷 브레이커 (Emergency Circuit-Breaker)**:
  - 국고 잔고($Money$)가 월 가속 연구비의 150% 미만으로 떨어지면, 엔진이 자동으로 Crash Program을 **즉시 강제 해제**하고 1x 표준 연구 모드로 복귀시켜 **국고 마이너스 파산 버그를 원천 차단**합니다.

### 3.3 120턴 R&D 페이싱 수학 모델 (Mathematical Pacing Proof)
- **총 가용 연구 용량 (Slot-Months Budget)**:
  - **1막 (Turns 1~36, 1슬롯)**: $36 \times 1 = 36$ 슬롯-개월 $\to$ Tier 1 기술(평균 5개월) **6~7개** 완료.
  - **2막 (Turns 37~72, 사이버 사령부 9개월 후 2슬롯 활성화)**:
    $9 \times 1 + 27 \times 2 = 63$ 슬롯-개월 $\to$ Tier 2 기술(평균 10개월) **6~7개** 완료.
  - **3막 (Turns 73~104, 클라우드 SOC 13개월 후 3슬롯 활성화)**:
    $13 \times 2 + 19 \times 3 = 83$ 슬롯-개월 $\to$ Tier 3 기술(평균 14개월) **5~6개** 완료.
  - **4막 (Turns 105~120, 16턴, 3슬롯 유지)**:
    $16 \times 3 = 48$ 슬롯-개월 $\to$ Tier 4 기술(평균 20개월) **2~3개** 완료.
- **120턴 최종 완료 기술 수 수렴**:
  $$\text{Total Completed Techs} = (6 \sim 7) + (6 \sim 7) + (5 \sim 6) + (2 \sim 3) = \mathbf{19 \sim 23\text{ 개}}$$
  전체 44개 기술 중 약 **43% ~ 52%**에 정확히 수렴하여, 플레이어의 전략적 특화(스텔스 항공패권 vs 사이버 정보전 vs 정밀 기갑 방호)가 필수적이도록 보장합니다.

### 3.4 Tier 4 이후 반복 연구 (연장 통치 모드, `RepeatableResearch`)
연장 구간(121턴~)에는 새 노드 대신 분야마다 반복 연구 트랙 하나(`tech_repeat_mil`/`_it`/`_mat`/`_aero`)가 열린다. 근거와 측정값은 [EXTENDED_RULE_PLAN.md §5.5](plans/EXTENDED_RULE_PLAN.md).

- **열리는 조건:** 121턴 이후이고, 그 분야의 Tier 4 노드 2개를 모두 끝냈을 것. 120턴 캠페인 안에서는 열리지 않는다.
- **비용:** N레벨 = 그 분야 Tier 4 노드 평균 비용(국고·전자부품·희토류·철강) × 1.25^(N−1). 기간은 Tier 4 평균(MIL·IT·AERO 21개월, MAT 20개월)으로 고정이라 월 비용도 레벨마다 1.25배가 된다. 기존 연구처럼 R&D 예산에서 먼저 내고 넘치는 만큼만 추가 지출이 되며, 크래시 프로그램도 똑같이 적용된다.
- **효과(체감):** N레벨이 1레벨 효과의 0.8^(N−1)배를 더한다. L레벨까지 누적하면 1레벨 효과 × (1 − 0.8^L) / 0.2라서 한 트랙의 효과는 1레벨의 5배를 넘지 못한다.

| 분야 | 1레벨 효과 | 누적 상한 |
|---|---|---|
| MIL | GDP 성장 +0.03%p(연율), 전투 효율 +0.02 | +0.15%p, +0.10 |
| IT | GDP 성장 +0.08%p | +0.40%p |
| MAT | GDP 성장 +0.06%p, 장갑 방호 +0.02 | +0.30%p, +0.10 |
| AERO | GDP 성장 +0.03%p, 공중 우세 +0.02 | +0.15%p, +0.10 |

- **상한:** 네 트랙을 합친 GDP 보너스는 연율 0.010(월 0.00083) 미만이다. 다른 기술 보너스와 같이 12로 나눠 월 성장률에 더하고, 월 성장률 상한 +0.8%(0.008)는 그대로 걸린다. 지금 엔진에서 실제로 움직이는 효과는 GDP 성장뿐이다. 전투 효율·장갑·공중 우세는 다른 노드와 마찬가지로 합산만 되고 전투 계산에는 쓰이지 않는다.
- **점수:** 반복 연구는 `completedTechs`·최고 티어·완료 수에 들어가지 않는다. 그래서 120턴 공식 등급에는 영향이 없다. 연장 구간의 "최근 10년 통치 평가"에서는 창 안에서 오른 레벨마다 기술 점수 5점(최대 100점)을 준다([SIMULATION_FORMULAS.md §10.5](SIMULATION_FORMULAS.md)).
- **자동 연구(헤드리스·자동 플레이):** 캠페인에서는 지금처럼 진행 중인 연구가 없을 때 하나만 시작한다. 연장 구간에서는 빈 슬롯을 모두 채우는데, 시작할 수 있는 일반 노드가 먼저이고 남은 노드가 없을 때만 반복 연구를 고른다. 반복 연구는 레벨이 가장 낮은 트랙을 고르고(같으면 주력 분야, 그다음 enum 순서), 진행 중인 연구의 월 비용과 합쳐 그달 추정 R&D 예산(세수 × R&D 비중)을 넘지 않아야 한다.
- **조작·표시:** `research repeat_it`(또는 `tech_repeat_it`)으로 배정한다. 기술 트리 화면에는 열린 트랙만 분야 아래에 `연구 반복 Lv.N`과 다음 레벨 비용·기간으로 나온다.
- **저장:** 레벨은 연구 JSON의 `repeatLevels`(`{"IT":3,...}`)에 들어간다. 레벨이 하나도 없으면 키를 쓰지 않으며, 키가 없는 옛 저장은 모든 트랙을 0레벨로 읽는다.

---

## 4. 전체 테크 트리 흐름도 (Mermaid Progression Tree)

```mermaid
flowchart TD
    %% TIER 1 (2000-2002)
    subgraph T1 ["Tier 1 : 2000-2002 (밀레니엄 여명)"]
        MIL_T1_JDAM["tech_mil_t1_jdam<br/>JDAM 정밀유도폭탄"]
        MIL_T1_C4I["tech_mil_t1_c4i_tactical<br/>전술 C4I 연동망"]
        MIL_T1_SPECOPS["tech_mil_t1_specops<br/>대테러 특수작전 교리"]
        
        IT_T1_3G["tech_it_t1_3g_mobile<br/>3G 이동통신망"]
        IT_T1_FIBER["tech_it_t1_gigabit_fiber<br/>초고속 광통신망"]
        IT_T1_CLUSTER["tech_it_t1_cluster_supercomp<br/>클러스터 슈퍼컴퓨팅"]
        
        MAT_T1_COMPOSITE["tech_mat_t1_composite_armor<br/>세라믹 복합장갑"]
        MAT_T1_LI_ION["tech_mat_t1_lithium_battery<br/>고밀도 리튬이온 전지"]
        MAT_T1_RAM["tech_mat_t1_ram_coating<br/>1세대 전파흡수 도료"]
        
        AERO_T1_AEGIS["tech_aero_t1_aegis_bmd<br/>이지스 전투체계"]
        AERO_T1_UAV["tech_aero_t1_recon_uav<br/>중고도 무인정찰기"]
        AERO_T1_SAR["tech_aero_t1_sar_satellite<br/>군용 SAR 정찰위성"]
    end

    %% TIER 2 (2003-2005)
    subgraph T2 ["Tier 2 : 2003-2005 (비대칭 및 기동 혁신)"]
        MIL_T2_APS["tech_mil_t2_aps_armor<br/>능동방어체계 (APS)"]
        MIL_T2_CRUISE["tech_mil_t2_standoff_cruise<br/>장거리 정밀순항미사일"]
        MIL_T2_URBAN["tech_mil_t2_urban_doctrine<br/>현대 시가전 교리"]
        
        IT_T2_4G["tech_it_t2_4g_lte<br/>4G LTE/WiMAX"]
        IT_T2_CYBER["tech_it_t2_cyber_command<br/>국가 사이버 사령부"]
        IT_T2_GRID["tech_it_t2_data_grid<br/>분산 그리드 컴퓨팅"]
        
        MAT_T2_CNT["tech_mat_t2_carbon_nanotube<br/>구조용 탄소나노튜브"]
        MAT_T2_SUPERALLOY["tech_mat_t2_high_temp_alloy<br/>특수 내열초합금"]
        MAT_T2_FUELCELL["tech_mat_t2_fuelcell_aip<br/>AIP 연료전지 체계"]
        
        AERO_T2_STEALTH["tech_aero_t2_stealth_airframe<br/>5세대 스텔스 기체"]
        AERO_T2_AESA["tech_aero_t2_aesa_radar<br/>AESA 위상배열 레이더"]
        AERO_T2_LINK16["tech_aero_t2_link16_datalink<br/>고속 전술데이터링크"]
    end

    %% TIER 3 (2006-2008)
    subgraph T3 ["Tier 3 : 2006-2008 (차세대 하이테크)"]
        MIL_T3_SWARM["tech_mil_t3_armed_drone_swarm<br/>무장 드론 스웜 전술"]
        MIL_T3_LASER["tech_mil_t3_high_power_laser<br/>고출력 지향성 레이저"]
        MIL_T3_HGV_CON["tech_mil_t3_hypersonic_concept<br/>극초음속 활공 공력연구"]
        
        IT_T3_CLOUD["tech_it_t3_cloud_soc<br/>국방 클라우드 & SOC"]
        IT_T3_AI_FUSION["tech_it_t3_battlefield_ai<br/>전장 빅데이터 AI 융합"]
        IT_T3_SCADA["tech_it_t3_scada_cyberweapon<br/>기간시설 타격 사이버무기"]
        
        MAT_T3_GRAPHENE["tech_mat_t3_graphene_synth<br/>대면적 그래핀 합성"]
        MAT_T3_UHTC["tech_mat_t3_uhtc_ceramics<br/>초고온 세라믹스 (UHTC)"]
        MAT_T3_PULSE["tech_mat_t3_pulse_supercap<br/>대용량 펄스전원"]
        
        AERO_T3_C4ISR["tech_aero_t3_automated_c4isr<br/>자동화 전구 C4ISR"]
        AERO_T3_UCAV["tech_aero_t3_stealth_ucav<br/>스텔스 무인전투기"]
        AERO_T3_ASAT["tech_aero_t3_asat_bmd<br/>고고도 BMD & 위성요격"]
    end

    %% TIER 4 (2009+)
    subgraph T4 ["Tier 4 : 2009+ (미래 전장 개막)"]
        MIL_T4_THEATER_AI["tech_mil_t4_theater_ai_net<br/>전구급 AI 결심지원망"]
        MIL_T4_RAILGUN["tech_mil_t4_railgun_proto<br/>초고속 전자기 레일건"]
        
        IT_T4_QUANTUM["tech_it_t4_quantum_crypto<br/>양자 암호통신 프로토"]
        IT_T4_AUTONOMOUS["tech_it_t4_autonomous_agent<br/>자율 다중에이전트망"]
        
        MAT_T4_SPINTRONICS["tech_mat_t4_spintronics<br/>스핀트로닉스 신소자"]
        MAT_T4_SELF_HEAL["tech_mat_t4_self_heal_armor<br/>자가치유 생체모방복합재"]
        
        AERO_T4_WINGMAN["tech_aero_t4_loyal_wingman<br/>6세대 유무인 협업기"]
        AERO_T4_HGV_OP["tech_aero_t4_hypersonic_glide<br/>실전배치형 극초음속 활공체"]
    end

    %% Key Prerequisites & Cross-Discipline Links
    MIL_T1_JDAM --> MIL_T2_CRUISE
    AERO_T1_AEGIS --> MIL_T2_APS
    MAT_T1_COMPOSITE --> MIL_T2_APS
    IT_T1_FIBER --> IT_T2_CYBER
    IT_T1_CLUSTER --> IT_T2_GRID
    MAT_T1_RAM --> AERO_T2_STEALTH
    AERO_T1_UAV --> AERO_T2_LINK16

    MIL_T2_APS --> MIL_T3_LASER
    MAT_T2_SUPERALLOY --> MIL_T3_HGV_CON
    AERO_T2_STEALTH --> AERO_T3_UCAV
    AERO_T2_AESA --> AERO_T3_ASAT
    IT_T2_CYBER --> IT_T3_SCADA
    IT_T2_GRID --> IT_T3_AI_FUSION
    AERO_T2_LINK16 --> AERO_T3_C4ISR
    AERO_T1_UAV --> MIL_T3_SWARM
    IT_T2_4G --> MIL_T3_SWARM

    MIL_T3_SWARM --> AERO_T4_WINGMAN
    AERO_T3_UCAV --> AERO_T4_WINGMAN
    MIL_T3_HGV_CON --> AERO_T4_HGV_OP
    MAT_T3_UHTC --> AERO_T4_HGV_OP
    IT_T3_AI_FUSION --> MIL_T4_THEATER_AI
    AERO_T3_C4ISR --> MIL_T4_THEATER_AI
    IT_T3_CLOUD --> IT_T4_QUANTUM
    MAT_T3_PULSE --> MIL_T4_RAILGUN
```

---

## 5. 분야별 기술 상세 명세 (Detailed Technology Catalog)

---

### 5.1 군사 무기 및 작전 교리 (Military Weaponry & Doctrine)

#### [Tier 1 : 2000-2002]

##### 1. `tech_mil_t1_jdam` : JDAM 정밀유도폭탄 (Joint Direct Attack Munition)
- **개요**: 재래식 자유낙하 폭탄에 GPS/INS 유도 키트를 장착하여 저비용 전천후 정밀타격 무기로 개조하는 체계.
- **선행 기술**: 없음 (기본 연구 가능)
- **연구 비용**: 국고 `$2,000,000,000` | 전자부품 지수 `10`
- **기본 소요 기간**: **5개월 (5턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.supply_level`: +5 (정밀 타격으로 탄약 소모율 감소)
  - `air_wings_precision_bonus`: +25% (공군 지상 지원 효율 대폭 상승)
- **해금 효과**:
  - 작전 지시 시 전술 작전 `정밀 공중 공습 (Precision Air Strike)` 선택 가능.
  - 부수적 민간인 피해(Collateral Damage) 70% 감소 -> 외교적 패널티 방어.

##### 2. `tech_mil_t1_c4i_tactical` : 전술 C4I 연동망 (Tactical C4I Network)
- **개요**: 연대/대대급 부대 간 음성 통신을 탈피하고 전술 단말기를 통해 아군 위치와 적 표적을 실시간 공유하는 디지털 전술 지휘망.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,500,000,000` | 전자부품 지수 `12`
- **기본 소요 기간**: **6개월 (6턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.combat_efficiency`: +10% (육군 사단 기본 전투력 상승)
  - `domestic.stability`: +2
- **해금 효과**:
  - 육군 사단 기동 작전 시 조우전(Meeting Engagement) 기습 확률 50% 삭감.

##### 3. `tech_mil_t1_specops` : 대테러 특수작전 교리 (Counter-Terrorism & Asymmetric Warfare Doctrine)
- **개요**: 정규전 중심 편제에서 탈피하여 소규모 고가치 표적 무력화, 인질 구출, 적 심장부 정밀 타격을 전담하는 특수교리.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$1,500,000,000` | 정치력 `25 PP`
- **기본 소요 기간**: **4개월 (4턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.special_forces`: 상한 및 효과 +30%
  - `intelligence.active_operations_risk`: -15% (작전 발각률 하락)
- **해금 효과**:
  - 첩보 공작 시 `요인 암살/체포 (Target Decapitation)` 공작 잠금 해제.

---

#### [Tier 2 : 2003-2005]

##### 4. `tech_mil_t2_aps_armor` : 능동방어체계 (Active Protection Systems - APS)
- **개요**: 대전차 미사일(ATGM) 및 RPG 접근을 탐지하여 마이크로 요격탄으로 요격하는 하드킬(Hard-kill) 방호 시스템 (Trophy, Arena, K-APS 계열).
- **선행 기술**: `tech_mat_t1_composite_armor`, `tech_aero_t1_aegis_bmd`
- **연구 비용**: 국고 `$5,500,000,000` | 전자부품 지수 `20` | 철강 `30`
- **기본 소요 기간**: **10개월 (10턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.army_divisions_armor_defense`: +35% (시가전 및 개활지 전차 생존성 대폭 향상)
  - `military.supply_level`: +5
- **해금 효과**:
  - 적의 휴대용 대전차화기 매복 이벤트 발생 시 사상자 60% 경감.

##### 5. `tech_mil_t2_standoff_cruise` : 장거리 정밀순항미사일 체계 (Stand-off Precision Cruise Missiles)
- **개요**: 지상/수상/잠수함에서 발사하여 지형 대조 유도(TERCOM)와 GPS로 1,000km 이상 원거리 고가치 표적을 타격하는 체계 (토마호크 Block IV, 현무-3, 칼리브르).
- **선행 기술**: `tech_mil_t1_jdam`
- **연구 비용**: 국고 `$6,000,000,000` | 전자부품 지수 `22`
- **기본 소요 기간**: **11개월 (11턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.standoff_strike_range`: +1000km
  - `diplomacy.deterrence_power`: +15 (주변 적대국 선제공격 억제)
- **해금 효과**:
  - 전면전 돌입 시 적국 방공 레이더망 선제 무력화 작전 가능.

##### 6. `tech_mil_t2_urban_doctrine` : 현대 시가전 및 비정규전 교리 (Modern Urban Combat & MOUT Doctrine)
- **개요**: 이라크·체첸 등 도심지 전투 교훈을 반영한 제병협동 시가전, 소부대 드론 수색, 방탄장구 현대화 교리.
- **선행 기술**: `tech_mil_t1_specops`
- **연구 비용**: 국고 `$3,500,000,000` | 정치력 `40 PP`
- **기본 소요 기간**: **8개월 (8턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.urban_combat_penalty`: -40% (도시 지역 침공 시 패널티 상쇄)
  - `domestic.public_opinion`: 군 사상자 급증에 따른 지지율 하락 저항력 +20%

---

#### [Tier 3 : 2006-2008]

##### 7. `tech_mil_t3_armed_drone_swarm` : 무장 드론 스웜 전술 (Tactical Armed Drone Swarms)
- **개요**: 단일 고가 무인기를 넘어 자폭 드론 및 소형 무장 무인기 편대가 집단 네트워킹을 통해 적 방공망을 포화 공격하는 전술.
- **선행 기술**: `tech_aero_t1_recon_uav`, `tech_it_t2_4g_lte`
- **연구 비용**: 국고 `$12,000,000,000` | 전자부품 지수 `35`
- **기본 소요 기간**: **14개월 (14턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.combat_efficiency`: +20%
  - `military.asymmetric_strike_power`: +40%
  - `resources.manpower`: 사상 위험 인력 손실 25% 절감
- **해금 효과**:
  - 방공망이 두터운 적 요충지에 드론 군집 타격(Saturation Swarm Strike) 수행 가능.

##### 8. `tech_mil_t3_high_power_laser` : 고출력 지향성에너지 방어체계 (DEW High-Power Laser Defense)
- **개요**: 화학/고체 레이저 빔을 연속 조사하여 적의 로켓, 포탄, 박격포(C-RAM) 및 드론을 공중 파괴하는 차세대 방호 체계.
- **선행 기술**: `tech_mil_t2_aps_armor`, `tech_mat_t3_pulse_supercap`
- **연구 비용**: 국고 `$14,000,000,000` | 희토류 `40` | 전자부품 지수 `35`
- **기본 소요 기간**: **15개월 (15턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.air_base_defense`: +50% (기지 방호력)
  - `military.supply_consumption_cost`: 요격 미사일 대비 탄약비 30% 절감
- **해금 효과**:
  - 적의 미사일/로켓 포격 기습 이벤트 발생 시 피해 무효화 확률 40% 획득.

##### 9. `tech_mil_t3_hypersonic_concept` : 극초음속 활공체 공력 연구 (Hypersonic Glide Concepts & Aero-Thermodynamics)
- **개요**: 마하 5 이상의 고속 비행 환경에서 기체 표면의 공력 가열을 견디고 양력을 발생시키는 웨이브라이더(Waverider) 형상 기초 연구.
- **선행 기술**: `tech_mat_t2_high_temp_alloy`, `tech_aero_t2_stealth_airframe`
- **연구 비용**: 국고 `$15,000,000,000` | 희토류 `35` | 전자부품 지수 `30`
- **기본 소요 기간**: **16개월 (16턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `diplomacy.superpower_prestige`: +15
  - `tech.tier`: Tier 4 극초음속 실전 배치를 위한 필수 선행 플래그 설정.

---

#### [Tier 4 : 2009+]

##### 10. `tech_mil_t4_theater_ai_net` : 전구급 AI 지휘의사결정망 (Theater AI Tactical Decision Network)
- **개요**: 위성, 드론, 감청, 부대 위치 데이터를 단일 AI 코어로 융합하여 사령관에게 최적의 교전 방책과 타격 우선순위를 밀리초 단위로 추천하는 전구 지휘 인공지능.
- **선행 기술**: `tech_it_t3_battlefield_ai`, `tech_aero_t3_automated_c4isr`
- **연구 비용**: 국고 `$28,000,000,000` | 전자부품 지수 `60` | 희토류 `45`
- **기본 소요 기간**: **20개월 (20턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.combat_efficiency`: 전 병과 +30% 영구 부여
  - `military.cyber_capacity`: +1
  - `domestic.opposition_strength`: -15% (완벽한 작전 성공률로 정치적 반발 억제)
- **해금 효과**:
  - 모든 군사 작전 시 적의 작전 방책을 사전 예측하여 아군 방어 보너스 +50% 획득.

##### 11. `tech_mil_t4_railgun_proto` : 전자기 레일건 / 초고속 탄도체 프로토타입 (Electromagnetic Railgun & HVP)
- **개요**: 화약 대신 전자기력을 이용해 극초음속(마하 7)으로 포탄을 투사, 미사일보다 저렴한 비용으로 200km 밖 표적을 파괴하는 해군/지상 함포 체계.
- **선행 기술**: `tech_mat_t3_pulse_supercap`, `tech_mil_t3_high_power_laser`
- **연구 비용**: 국고 `$25,000,000,000` | 전자부품 지수 `55` | 철강 `60`
- **기본 소요 기간**: **22개월 (22턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.navy_fleets_firepower`: +40%
  - `coastal_bombardment_efficiency`: +60%

---

### 5.2 IT / 사이버 / 인공지능 (IT, Cyber & AI)

#### [Tier 1 : 2000-2002]

##### 12. `tech_it_t1_3g_mobile` : 3G 이동통신 및 패킷망 (Early 3G & WCDMA/CDMA2000)
- **개요**: 음성 중심 이동통신을 넘어 모바일 무선 인터넷 패킷 전송을 지원하는 3세대 국가 통신망 표준화.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,000,000,000` | 전자부품 지수 `10`
- **기본 소요 기간**: **5개월 (5턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.gdp_growth`: +0.4%
  - `domestic.public_opinion`: +3
  - `resources.electronics`: 월간 생산량 +5

##### 13. `tech_it_t1_gigabit_fiber` : 국가 초고속 광통신망 (National Gigabit Optical Fiber Backbone)
- **개요**: 전국 주요 거점과 행정망, 군사시설을 기가비트급 광섬유망으로 연결하여 닷컴 벤처 붐과 전자정부의 토대를 완성.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,500,000,000` | 전자부품 지수 `12`
- **기본 소요 기간**: **6개월 (6턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.gdp_growth`: +0.6%
  - `domestic.stability`: +3
  - `economy.trade_balance`: +$500,000,000/월

##### 14. `tech_it_t1_cluster_supercomp` : 클러스터 병렬 슈퍼컴퓨팅 (Beowulf Linux Cluster Supercomputing)
- **개요**: 고가의 단일 슈퍼컴퓨터를 대체하는 COTS(상용 기성품) 서버 클러스터링 병렬 연산 체계. 암호해독 및 기상/핵 시뮬레이션용.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$1,800,000,000` | 전자부품 지수 `15`
- **기본 소요 기간**: **5개월 (5턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `tech_research_speed`: 전 분야 연구 속도 +5%
  - `intelligence.tier`: +1 진입 가속

---

#### [Tier 2 : 2003-2005]

##### 15. `tech_it_t2_4g_lte` : 4G 광대역 무선망 및 스마트 그리드 (4G WiMAX & Early LTE Precursors)
- **개요**: 스마트 디바이스 폭증을 감당할 수 있는 OFDM 기반 초고속 대용량 모바일 데이터망 인프라.
- **선행 기술**: `tech_it_t1_3g_mobile`, `tech_it_t1_gigabit_fiber`
- **연구 비용**: 국고 `$6,000,000,000` | 전자부품 지수 `20`
- **기본 소요 기간**: **10개월 (10턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.gdp_growth`: +0.8%
  - `economy.trade_balance`: IT 수출 호조로 +$1,200,000,000/월
  - `domestic.stability`: +4

##### 16. `tech_it_t2_cyber_command` : 국가 사이버 사령부 교리 (National Cyber Command & Warfare Doctrine)
- **개요**: 군사·행정 망을 통합 방어하고, 적국의 지휘통제소 및 전력망을 해킹으로 교란하는 독립 사이버전 사령부 창설.
- **선행 기술**: `tech_it_t1_gigabit_fiber`
- **[시대적 하드 게이트]**: **Turn 37 이상 (제2막: 2003.01~) + Tier 1 기술 최소 4개 완료 필수** (조기 1막 스노우볼 차단).
- **연구 비용**: 국고 `$4,500,000,000` | 전자부품 지수 `18` | 정치력 `50 PP`
- **기본 소요 기간**: **9개월 (9턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.cyber_capacity`: **+1단계 상승 (Tier 1 -> Tier 2)**
  - `intelligence.active_operations_risk`: 사이버 침투 공작 시 -25%
- **특별 해금 효과**:
  - **제2 연구 슬롯 정식 해금 (Concurrent Research Slot #2 Unlocked)**: Turn 37(제2막) 진입 및 본 연구 완료 시 동시 연구 슬롯이 2개로 확장.
  - 전면전 돌입 전 적국 전산망 마비 공격(DDOS & Rootkit Attack) 작전 가능.

##### 17. `tech_it_t2_data_grid` : 분산 컴퓨팅 및 데이터 그리드 (Distributed Grid Computing & SAN)
- **개요**: 물리적으로 떨어진 서버들의 연산력과 스토리지를 단일 가상 컴퓨터처럼 묶어 대규모 국방 암호분석을 수행하는 시스템.
- **선행 기술**: `tech_it_t1_cluster_supercomp`
- **연구 비용**: 국고 `$5,000,000,000` | 전자부품 지수 `20`
- **기본 소요 기간**: **9개월 (9턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `tech_research_speed`: 전 분야 연구 속도 +8%
  - `intelligence.target_country_readiness_reveal`: 적 군사 이동 포착 확률 +30%

---

#### [Tier 3 : 2006-2008.08]

##### 18. `tech_it_t3_cloud_soc` : 국방 클라우드 인프라 및 보안관제 (Defense Cloud & Automated SOC)
- **개요**: 군사 기밀 데이터와 군수 보급망을 통합하는 프라이빗 클라우드 및 24시간 실시간 침입을 능동 차단하는 AI 보안관제 센터.
- **선행 기술**: `tech_it_t2_cyber_command`, `tech_it_t2_data_grid`
- **[시대적 하드 게이트]**: **Turn 73 이상 (제3막: 2006.01~) + Tier 2 기술 최소 3개 완료 필수**.
- **연구 비용**: 국고 `$11,000,000,000` | 전자부품 지수 `35`
- **기본 소요 기간**: **13개월 (13턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.cyber_capacity`: **+1단계 상승 (Tier 2 -> Tier 3)**
  - `economy.gdp_growth`: +0.5%
- **특별 해금 효과**:
  - **제3 연구 슬롯 해금 (Concurrent Research Slot #3 Unlocked)**: Turn 73(제3막) 이후 본 연구 완료 + **세계 GDP 랭킹 Top 7 이내** 진입 시 활성화.
  - 적국의 사이버 공격 이벤트 발생 시 80% 확률로 무력화.

##### 19. `tech_it_t3_battlefield_ai` : 전장 빅데이터 AI 융합 (Battlefield Data Fusion & Heuristic AI)
- **개요**: 레이더 신호, 위성 사진, 감청 녹취록 등 방대한 이종 데이터를 기계학습 모델로 실시간 분석하여 적 잠수함/미사일 발사대를 탐지.
- **선행 기술**: `tech_it_t2_data_grid`
- **연구 비용**: 국고 `$13,500,000,000` | 전자부품 지수 `40`
- **기본 소요 기간**: **15개월 (15턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.combat_efficiency`: +15%
  - `intelligence.tier`: +1단계 상승
  - `air_wings_recon_efficiency`: +40%

##### 20. `tech_it_t3_scada_cyberweapon` : 기간시설 타격 사이버 무기 (Deep-Penetration SCADA Cyber Weaponry)
- **개요**: 외부 인터넷과 격리된 적성국의 원자력 농축 시설, 방공 레이더 전력망을 USB/내부자 침투 경로로 물리적 파괴하는 고도화 악성코드(Stuxnet 모티프).
- **선행 기술**: `tech_it_t2_cyber_command`
- **연구 비용**: 국고 `$12,000,000,000` | 전자부품 지수 `35` | 정치력 `60 PP`
- **기본 소요 기간**: **14개월 (14턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.cyber_capacity`: 공격 작전 성공률 +50%
- **해금 효과**:
  - 첩보 명령에 `적국 원자력/전력망 물리적 사보타주 (Stuxnet Operation)` 해금.
  - 전쟁 없이 적국의 핵개발 진척도를 2년 후퇴시키는 비군사적 타격 가능.

---

#### [Tier 4 : 2009+]

##### 21. `tech_it_t4_quantum_crypto` : 양자 암호통신 프로토타입 (Quantum Key Distribution - QKD)
- **개요**: 단일 광자의 양자 얽힘과 불확정성 원리를 이용하여 도청 시도가 즉각 감지되는 완벽한 도청 불가능 군사 전략 통신망.
- **선행 기술**: `tech_it_t3_cloud_soc`
- **연구 비용**: 국고 `$24,000,000,000` | 전자부품 지수 `55` | 희토류 `40`
- **기본 소요 기간**: **20개월 (20턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.cyber_capacity`: **최고 등급 도달 (Tier 5 - 완전 방어)**
  - `intelligence.defense_against_foreign_spies`: 95% (외국 첩보 침투 완전 차단)
  - `domestic.stability`: +5

##### 22. `tech_it_t4_autonomous_agent` : 자율 다중에이전트 지휘망 (Autonomous Swarm Multi-Agent Networks)
- **개요**: 통신이 두절되거나 전파 방해(Jamming)가 극심한 전장에서도 무인기/무인 차량들이 자체 협상을 통해 임무를 재분배하고 완수하는 분산 에이전트 인공지능.
- **선행 기술**: `tech_it_t3_battlefield_ai`, `tech_mil_t3_armed_drone_swarm`
- **연구 비용**: 국고 `$26,000,000,000` | 전자부품 지수 `60`
- **기본 소요 기간**: **22개월 (22턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.electronic_warfare_immunity`: +80% (재밍 저항력)
  - `military.combat_efficiency`: 무인 전력 전투력 +40%

---

### 5.3 에너지 및 첨단 소재 (Energy & Advanced Materials)

#### [Tier 1 : 2000-2002]

##### 23. `tech_mat_t1_composite_armor` : 세라믹 복합장갑 및 티타늄 성형 (Ceramic Composite Armor & Titanium Casting)
- **개요**: 탄화규소(SiC) 세라믹과 티타늄 합금을 다층 적층하여 대전차 성형작약탄(HEAT)과 날탄(APFSDS)의 관통력을 흡수하는 장갑 기술.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,200,000,000` | 철강 `30` | 희토류 `15`
- **기본 소요 기간**: **5개월 (5턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.army_divisions_armor_defense`: +20%
  - `resources.steel`: 가공 효율화로 생산성 +10%

##### 24. `tech_mat_t1_lithium_battery` : 고밀도 리튬이온 전지 (High-Density Lithium-Ion Battery Cells)
- **개요**: 니켈-카드뮴 전지를 대체하는 고에너지 밀도 리튬 전지. 휴대용 군용 통신 장비 경량화 및 IT 모바일 기기 혁신의 핵심.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$1,800,000,000` | 전자부품 지수 `8` | 희토류 `10`
- **기본 소요 기간**: **4개월 (4턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.gdp_growth`: +0.3%
  - `resources.oil`: 군수 유류 소모 효율 개선으로 소비량 5% 절감

##### 25. `tech_mat_t1_ram_coating` : 1세대 전파흡수 도료 (1st Gen Radar-Absorbent Material - RAM Coatings)
- **개요**: 페라이트 자성 입자를 도포하여 레이더 전파를 열에너지로 흡수 변환하는 항공기용 도료 기술.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,800,000,000` | 희토류 `20`
- **기본 소요 기간**: **6개월 (6턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.air_wings_stealth_factor`: +15%
  - 항공기 유지비(소모 자원) +5%

---

#### [Tier 2 : 2003-2005]

##### 26. `tech_mat_t2_carbon_nanotube` : 구조용 탄소나노튜브 및 탄소섬유 (Carbon Nanotubes & CFRP)
- **개요**: 강철의 100배 인장강도와 알루미늄보다 가벼운 탄소섬유 복합재료(CFRP)를 항공기 및 미사일 기체에 대규모 적용.
- **선행 기술**: `tech_mat_t1_composite_armor`
- **연구 비용**: 국고 `$5,000,000,000` | 희토류 `25`
- **기본 소요 기간**: **9개월 (9턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.trade_balance`: 첨단 항공/자동차 소재 수출로 +$800,000,000/월
  - `military.supply_level`: 차량/기체 경량화로 보급 효율 +5

##### 27. `tech_mat_t2_high_temp_alloy` : 특수 내열초합금 (Nickel-Base Superalloys & Thermal Barrier Coatings)
- **개요**: 제트 엔진 터빈 블레이드가 1,500℃ 이상의 고온 연소가스를 견디도록 하는 단결정 니켈 기반 초합금 및 세라믹 열차폐 코팅.
- **선행 기술**: `tech_mat_t1_composite_armor`
- **연구 비용**: 국고 `$5,500,000,000` | 희토류 `30` | 철강 `40`
- **기본 소요 기간**: **10개월 (10턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.air_wings_thrust_performance`: 애프터버너 효율 및 기동력 +20%
  - 극초음속 및 차세대 전투기 개발의 필수 모듈.

##### 28. `tech_mat_t2_fuelcell_aip` : 잠수함용 AIP 공기불요추진 연료전지 (Fuel Cell Air-Independent Propulsion)
- **개요**: 수소와 산소를 반응시키는 무소음 연료전지를 통해 디젤 잠수함이 스노클링 없이 수 주간 잠항할 수 있게 하는 비핵 잠수함 기술.
- **선행 기술**: `tech_mat_t1_lithium_battery`
- **연구 비용**: 국고 `$6,500,000,000` | 전자부품 지수 `20` | 희토류 `25`
- **기본 소요 기간**: **11개월 (11턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.navy_fleets_subsurface_stealth`: 잠수함 은밀성 +50%
  - 연안 초계 및 기습 봉쇄 작전 성공률 대폭 향상.

---

#### [Tier 3 : 2006-2008]

##### 29. `tech_mat_t3_graphene_synth` : 대면적 그래핀 합성 (Scalable Graphene & 2D Nanomaterials)
- **개요**: 원자 1개 두께의 탄소 동소체인 그래핀을 롤투롤 방식으로 대량 합성하여 투명 전극, 초고속 트랜지스터, 방열판에 적용.
- **선행 기술**: `tech_mat_t2_carbon_nanotube`
- **연구 비용**: 국고 `$11,500,000,000` | 희토류 `35` | 전자부품 지수 `30`
- **기본 소요 기간**: **13개월 (13턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `resources.electronics`: 월간 생산량 +15 지수 증가
  - `economy.gdp_growth`: +0.6%

##### 30. `tech_mat_t3_uhtc_ceramics` : 초고온 세라믹스 복합재 (Ultra-High Temperature Ceramics - UHTC)
- **개요**: 붕화지르코늄(ZrB2), 탄화하프늄(HfC) 기반 소재로 2,000℃ 이상의 극초음속 대기 재돌입 열차폐를 가능케 하는 핵심 방열재.
- **선행 기술**: `tech_mat_t2_high_temp_alloy`
- **연구 비용**: 국고 `$14,000,000,000` | 희토류 `45`
- **기본 소요 기간**: **15개월 (15턴)**
- **국가 상태 반영 (State Modifiers)**:
  - 극초음속 무기(`tech_aero_t4_hypersonic_glide`) 연구 완료의 필수 조건 충족.
  - 전략 탄도미사일 요격 회피 계수 +30%.

##### 31. `tech_mat_t3_pulse_supercap` : 고방전 펄스전원 및 슈퍼커패시터 (Pulse Power & Solid-State Supercapacitors)
- **개요**: 메가와트급 전기에너지를 밀리초 단위로 방출할 수 있는 대용량 펄스 파워팩. 레이저포 및 레일건의 심장.
- **선행 기술**: `tech_mat_t1_lithium_battery`
- **연구 비용**: 국고 `$12,500,000,000` | 전자부품 지수 `35` | 희토류 `30`
- **기본 소요 기간**: **14개월 (14턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `tech_mil_t3_high_power_laser` 및 `tech_mil_t4_railgun_proto` 개발 요건 잠금 해제.
  - 전력망 효율화로 `economy.unemployment` -0.3%.

---

#### [Tier 4 : 2009+]

##### 32. `tech_mat_t4_spintronics` : 스핀트로닉스 및 비실리콘 신소자 (Spintronics & Post-Silicon Substrates)
- **개요**: 전자의 스핀(자기적 성질)을 정보처리에 활용하여 실리콘 반도체의 집적 한계를 돌파하는 극초저전력 양자 트랜지스터 기술.
- **선행 기술**: `tech_mat_t3_graphene_synth`
- **연구 비용**: 국고 `$27,000,000,000` | 전자부품 지수 `65` | 희토류 `50`
- **기본 소요 기간**: **21개월 (21턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `economy.gdp_growth`: +1.2% (국가 반도체/전자 산업 세계 1위 패권)
  - `economy.trade_balance`: +$3,000,000,000/월
  - `resources.electronics`: 월 생산량 +30

##### 33. `tech_mat_t4_self_heal_armor` : 자가치유 생체모방 복합 방탄재 (Self-Healing Bio-Synthetic Armor Matrix)
- **개요**: 피탄 시 균열 부위에 미세 캡슐화된 폴리머 중합체가 방출되어 수 분 내에 균열을 스스로 봉합하는 차세대 장갑.
- **선행 기술**: `tech_mat_t2_carbon_nanotube`, `tech_mat_t1_composite_armor`
- **연구 비용**: 국고 `$23,000,000,000` | 희토류 `40` | 철강 `50`
- **기본 소요 기간**: **19개월 (19턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.army_divisions_armor_defense`: +45%
  - 야전 수리 및 전투 지속력 계수 +50%

---

### 5.4 항공우주 및 C4ISR (Aerospace & C4ISR)

#### [Tier 1 : 2000-2002]

##### 34. `tech_aero_t1_aegis_bmd` : 이지스 전투체계 및 초기 해상 BMD (Aegis Combat System & Baseline BMD)
- **개요**: SPY-1D 4면 고정형 레이더와 컴퓨터 지휘망을 통해 100개 이상의 공중/미사일 표적을 동시 추적·요격하는 수상함 전투체계.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$3,000,000,000` | 전자부품 지수 `15` | 철강 `20`
- **기본 소요 기간**: **6개월 (6턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.navy_fleets_air_defense`: 함대 방공력 +40%
  - 대함미사일 요격 성공률 75% 부여.

##### 35. `tech_aero_t1_recon_uav` : 중고도 장기체공 무인정찰기 (MALE Reconnaissance UAVs - Predator/Global Hawk)
- **개요**: 위성 통신 링크를 통해 수천 km 원거리에서 24시간 이상 체공하며 고해상도 전자광학/적외선(EO/IR) 정찰을 수행하는 UAV.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,200,000,000` | 전자부품 지수 `12`
- **기본 소요 기간**: **5개월 (5턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `intelligence.target_country_military_clarity`: 적군 이동 정보 정확도 +35%
  - 조기경보 및 기습 침공 방지 확률 +30%

##### 36. `tech_aero_t1_sar_satellite` : 군용 SAR 레이더 정찰위성망 (Military Synthetic Aperture Radar Satellites)
- **개요**: 구름과 야간에도 지표면을 센티미터 단위로 투시할 수 있는 우주 기반 전천후 정찰위성 배치.
- **선행 기술**: 없음
- **연구 비용**: 국고 `$2,800,000,000` | 전자부품 지수 `14`
- **기본 소요 기간**: **6개월 (6턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `intelligence.tier`: +1 진입 촉진
  - 야간/악천후 군사 작전 시 명중률 패널티 완전 삭제.

---

#### [Tier 2 : 2003-2005]

##### 37. `tech_aero_t2_stealth_airframe` : 5세대 스텔스 기체 공력 및 내부무장창 (5th Gen Stealth Airframes)
- **개요**: 형상 제어(V자 꼬리날개, 톱니형 노즐, 내부 무장창)를 통해 레이더 반사 면적(RCS)을 골프공 크기(0.0001㎡) 이하로 줄인 기체 (F-22, F-35 모티프).
- **선행 기술**: `tech_mat_t1_ram_coating`
- **연구 비용**: 국고 `$8,000,000,000` | 희토류 `30` | 전자부품 지수 `25`
- **기본 소요 기간**: **12개월 (12턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.air_wings_stealth_factor`: +60% (적 대공망 침투 자유화)
  - `air_superiority_bonus`: 적 전투기와의 공대공 교환비 5:1 우위 확보.
- **특별 효과**:
  - 적 영공 침투 및 억제 전략 비행단 편제 해금.

##### 38. `tech_aero_t2_aesa_radar` : 능동위상배열(AESA) 레이더 (AESA Fire-Control Radar)
- **개요**: 수천 개의 송수신 모듈(TRM)을 전자적으로 제어하여 기계식 회전 없이 다수의 공중·지상 표적을 동시 추적하고 전파 방해를 무력화하는 레이더.
- **선행 기술**: `tech_aero_t1_aegis_bmd`
- **연구 비용**: 국고 `$7,000,000,000` | 전자부품 지수 `25` | 희토류 `25`
- **기본 소요 기간**: **11개월 (11턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.air_wings_bvr_combat`: BVR(시계외 교전) 승률 +40%
  - 전자전 저항력 +35%

##### 39. `tech_aero_t2_link16_datalink` : 고속 전술데이터링크망 (Link-16 Tactical Data Link)
- **개요**: 조기경보기, 전투기, 이지스함, 지상 레이더 간 표적 정보를 지연 없이 공유하여 조기경보기가 본 적을 아군 전투기가 레이더를 끄고 미사일로 타격하는 망.
- **선행 기술**: `tech_aero_t1_recon_uav`, `tech_mil_t1_c4i_tactical`
- **연구 비용**: 국고 `$5,500,000,000` | 전자부품 지수 `20`
- **기본 소요 기간**: **9개월 (9턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `military.combat_efficiency`: 공군/해군 합동 작전 시 +25%
  - 아군 오폭(Friendly Fire) 사고율 0%로 제거.

---

#### [Tier 3 : 2006-2008]

##### 40. `tech_aero_t3_automated_c4isr` : 자동화 전구 C4ISR 통합 지휘체계 (Automated Theater-wide C4ISR & COP)
- **개요**: 국가 지휘 통제소부터 야전 지휘관까지 전 전장의 우군/적군 위치를 실시간 단일전장상황도(COP)로 동기화하는 자동화 지휘체계.
- **선행 기술**: `tech_aero_t2_link16_datalink`, `tech_it_t2_cyber_command`
- **연구 비용**: 국고 `$15,000,000,000` | 전자부품 지수 `40`
- **기본 소요 기간**: **15개월 (15턴)**
- **국가 상태 반영 (State Modifiers)**:
  - 전군 반응 속도(Reaction Time) 계수 +40% (선제 타격권 확보)
  - `military.supply_level`: 병참 분배 자동화로 유지비 15% 절감.

##### 41. `tech_aero_t3_stealth_ucav` : 스텔스 무인전투기 (Penetrating Stealth UCAV - X-47B/nEUROn)
- **개요**: 조종사 없이 고위험 적 중심 방공망을 뚫고 들어가 정밀 타격 및 정찰 임무를 완수하고 귀환하는 전익기형 무인 스텔스 폭격기.
- **선행 기술**: `tech_aero_t2_stealth_airframe`, `tech_aero_t1_recon_uav`
- **연구 비용**: 국고 `$16,000,000,000` | 희토류 `40` | 전자부품 지수 `38`
- **기본 소요 기간**: **16개월 (16턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `air_wings_deep_penetration`: 적 수도 및 지휘부 종심 타격 성공률 +50%
  - 조종사 전사 리스크 제거로 국내 지지율 하락 방어.

##### 42. `tech_aero_t3_asat_bmd` : 고고도 미사일 방어 및 위성요격체계 (Direct-Ascent ASAT & Upper-tier BMD)
- **개요**: SM-3 블록 IA 및 THAAD 체계를 활용하여 성층권 및 저궤도 우주에서 적의 탄도미사일을 직접 충돌(Hit-to-Kill)로 요격하고 적 첩보위성을 격추.
- **선행 기술**: `tech_aero_t2_aesa_radar`, `tech_aero_t1_aegis_bmd`
- **연구 비용**: 국고 `$17,000,000,000` | 전자부품 지수 `45` | 희토류 `35`
- **기본 소요 기간**: **16개월 (16턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `domestic.stability`: 적 탄도탄 위협 완화로 +6
  - `diplomacy.nuclear_blackmail_resistance`: 90% (적 핵 위협에 굴복하지 않음)
- **해금 효과**:
  - 적국 정찰위성 요격(ASAT Strike) 공작 가능.

---

#### [Tier 4 : 2009+]

##### 43. `tech_aero_t4_loyal_wingman` : 6세대 유무인 협업 편대기 (Loyal Wingman / CCA)
- **개요**: 유인 스텔스 전투기 1기가 3~4대의 인공지능 자율 무인 전투기(CCA)를 지휘하여 센서 확장, 전자전 재밍, 미사일 대리 발사를 수행하는 차세대 항공 교리.
- **선행 기술**: `tech_aero_t3_stealth_ucav`, `tech_mil_t3_armed_drone_swarm`
- **연구 비용**: 국고 `$30,000,000,000` | 전자부품 지수 `65` | 희토류 `50`
- **기본 소요 기간**: **22개월 (22턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `air_superiority_bonus`: +70%
  - `military.air_wings_attrition_rate`: 손실률 80% 격감
  - 공중 우세(Air Superiority) 세계 최강 판정 획득.

##### 44. `tech_aero_t4_hypersonic_glide` : 실전배치형 극초음속 활공체 (Operational Hypersonic Glide Vehicles - HGV)
- **개요**: 탄도미사일 부스터로 발사된 후 성층권 상부에서 분리되어 불규칙 회피 기동을 하며 마하 10 이상으로 목표를 타격하는 현존 방공망 요격 불가 무기.
- **선행 기술**: `tech_mil_t3_hypersonic_concept`, `tech_mat_t3_uhtc_ceramics`
- **연구 비용**: 국고 `$32,000,000,000` | 희토류 `55` | 전자부품 지수 `60`
- **기본 소요 기간**: **24개월 (24턴)**
- **국가 상태 반영 (State Modifiers)**:
  - `strategic_strike_unstoppable`: 적국 모든 미사일 방어망의 요격 확률을 5% 이하로 무력화.
  - `diplomacy.global_superpower_projection`: +25
  - 게임 내 군사 패권 승리 조건의 최종 핵심 기술.

---

## 6. 국가별 2000년 1월 초기 해금 기술 매트릭스 (Initial Tech Unlock Matrix)

게임 시작 시점(2000년 1월 1일)에 각 국가가 보유한 기술 상태는 역사적 현실을 철저히 반영합니다.

| 국가 | 초기 해금 기술 목록 | 초기 연구 특화 및 전략 방향 |
| :--- | :--- | :--- |
| **대한민국 (KOR)** | `tech_it_t1_gigabit_fiber`, `tech_mat_t1_composite_armor`, `tech_mat_t1_lithium_battery` | 초고속 통신망과 IT 반도체 강국. 부족한 국방 C4I 및 이지스 체계를 미국의 안보 동맹 또는 국산화로 채워야 함. |
| **미국 (USA)** | `tech_mil_t1_jdam`, `tech_mil_t1_c4i_tactical`, `tech_aero_t1_aegis_bmd`, `tech_aero_t1_recon_uav`, `tech_mat_t1_ram_coating` | 압도적 군사·항공 기술 선두. Tier 2 스텔스(F-22) 및 4G 선점 최유력. 막대한 유지비 관리가 관건. |
| **중국 (CHN)** | `tech_mat_t1_composite_armor`, `tech_it_t1_cluster_supercomp` | 풍부한 자원(희토류/철강)과 인력을 바탕으로 빠른 추격 연구 가능. 첩보를 통한 기술 탈취 활용에 유리. |
| **러시아 (RUS)** | `tech_mat_t1_composite_armor`, `tech_mat_t2_high_temp_alloy` (선행 보유), `tech_mil_t1_c4i_tactical` | 로켓 추진체 및 중금속 합금 분야의 소련 유산 보유. 전자부품 지수 및 자금 부족으로 서방 대비 IT가 지체됨. |
| **일본 (JPN)** | `tech_it_t1_3g_mobile`, `tech_mat_t1_lithium_battery`, `tech_aero_t1_aegis_bmd` | 첨단 전자부품 생산력 세계 1위. 헌법 제약으로 직접 공격 무기 연구에 페널티가 있으나 방어/소재는 최강. |
| **영국 (GBR)** | `tech_mil_t1_specops`, `tech_mil_t1_jdam`, `tech_it_t1_gigabit_fiber` | 특수작전 및 대테러 선두. 미국과의 연구 동맹으로 미국의 최신 기술 공유 보너스 획득 가능. |
| **독일 (DEU)** | `tech_mat_t1_composite_armor`, `tech_mat_t2_fuelcell_aip` (선행 보유), `tech_it_t1_gigabit_fiber` | 잠수함 AIP 및 정밀 기계가공의 절대 강자. 탄탄한 경제력으로 Tier 2 기갑/소재 돌파 빠름. |
| **프랑스 (FRA)** | `tech_mil_t1_c4i_tactical`, `tech_mat_t1_ram_coating`, `tech_aero_t1_sar_satellite` | 독자적인 항공우주 및 핵전력 체계. 다소 고립된 독자 연구선으로 인해 자금 분배가 핵심 과제. |
| **인도 (IND)** | `tech_it_t1_gigabit_fiber`, `tech_it_t1_cluster_supercomp` | 소프트웨어 IT 엔지니어 풀 풍부. 방위산업 제조 인프라 부족으로 기술 국산화까지 시간이 소요됨. |
| **브라질 (BRA)** | `tech_mat_t1_lithium_battery` | 풍부한 광물 자원과 신흥 항공기(엠브라에르) 산업 기반. 재정 안정이 기술 투자의 선결 과제. |

---

## 7. 데이터 구조 및 엔진 계약 명세 (Engine Integration Contract)

본 기술 트리는 안드로이드 `:core:engine` 모듈과 Room Database에 아래 Kotlin Data Class 및 JSON 형태로 직렬화되어 바인딩됩니다.

### 7.1 Kotlin Data Model Contract

```kotlin
package com.ironmillennium.core.model.tech

/**
 * 기술 트리 단일 노드 명세
 */
data class TechNode(
    val id: String,                         // 예: "tech_mil_t1_jdam"
    val discipline: TechDiscipline,         // MILITARY, IT_CYBER_AI, MATERIALS_ENERGY, AEROSPACE_C4ISR
    val tier: Int,                          // 1, 2, 3, 4
    val nameKo: String,                     // 한국어 명칭
    val nameEn: String,                     // 영어 명칭
    val description: String,                // 배경 설명 및 효과 요약
    val prerequisites: List<String>,        // 선행 기술 ID 목록
    val costMoneyUsd: Long,                 // 소모 국고 (USD)
    val costElectronics: Int,               // 소모 전자부품 지수
    val costRareEarth: Int = 0,             // 소모 희토류 지수 (선택)
    val costSteel: Int = 0,                 // 소모 철강 지수 (선택)
    val costPoliticalPower: Int = 0,        // 소모 정치력 (선택)
    val baseDurationMonths: Int,            // 기본 소요 개월 수 (턴 수)
    val modifiers: TechModifiers            // 언락 시 적용될 확정 수치
)

enum class TechDiscipline {
    MILITARY,
    IT_CYBER_AI,
    MATERIALS_ENERGY,
    AEROSPACE_C4ISR
}

/**
 * 기술 완료 시 NationState에 영구 반영되는 수치
 */
data class TechModifiers(
    val gdpGrowthBonus: Double = 0.0,
    val monthlyTradeBalanceBonus: Long = 0L,
    val monthlyElectronicsDelta: Int = 0,
    val stabilityDelta: Int = 0,
    val publicOpinionDelta: Int = 0,
    val combatEfficiencyBonus: Double = 0.0,
    val armorDefenseBonus: Double = 0.0,
    val airSuperiorityBonus: Double = 0.0,
    val stealthFactorBonus: Double = 0.0,
    val cyberCapacityDelta: Int = 0,
    val intelligenceTierDelta: Int = 0,
    val unlocksResearchSlot: Boolean = false,
    val specialActionFlags: List<String> = emptyList()
)
```

### 7.2 JSON DB 스냅샷 규격 예시 (`tech_nodes.json`)

```json
{
  "id": "tech_mil_t2_aps_armor",
  "discipline": "MILITARY",
  "tier": 2,
  "name_ko": "능동방어체계 (APS)",
  "name_en": "Active Protection System",
  "prerequisites": ["tech_mat_t1_composite_armor", "tech_aero_t1_aegis_bmd"],
  "cost": {
    "money": 5500000000,
    "electronics": 20,
    "steel": 30,
    "rare_earth": 0,
    "political_power": 0
  },
  "base_duration_months": 10,
  "modifiers": {
    "combat_efficiency_bonus": 0.15,
    "armor_defense_bonus": 0.35,
    "special_action_flags": ["UNLOCK_APS_ARMOR_PROTECTION"]
  }
}
```

---

## 8. 120턴 완결을 위한 게임 밸런스 검증 (Turn Pacing Verification)

1. **시간 자원 제약 및 4막 연구 궤적 (Turn Budget & 4-Act Trajectory)**:
   - 플레이어는 120개월 동안 다음과 같은 연구 궤적을 밟게 됩니다:
     - **제1막 (턴 1~36, 2000.01~2002.12)**: 기본 1슬롯(36 슬롯-개월)으로 Tier 1 기술 **6~7개** 완료.
     - **제2막 (턴 37~72, 2003.01~2005.12)**: Turn 37 진입 후 사이버 사령부 완제 시 제2슬롯 해금. 63 슬롯-개월로 Tier 2 기술 **6~7개** 완료.
     - **제3막 (턴 73~104, 2006.01~2008.08)**: Turn 73 진입 후 클라우드 SOC 완제+Top 7 GDP 시 제3슬롯 해금. 83 슬롯-개월로 Tier 3 기술 **5~6개** 완료.
     - **제4막 (턴 105~120, 2008.09~2009.12)**: 국가 운명을 가를 최종 결전기(48 슬롯-개월). Tier 4 정점 기술 **2~3개** 완료.
   - 총 언락 가능 기술: **정확히 19 ~ 23개 (전체 44개 기술의 약 43~52%)**로 수렴하여 18~25개 밸런스 목표를 완벽히 달성.
2. **선택과 집중의 딜레마 (Strategic Dilemma)**:
   - 전자부품 지수와 국고는 첨단 무기(스텔스기, 이지스함) 생산 및 군대 유지비와 직접 경쟁하므로, 무리한 첨단 연구는 군사 보급 부족이나 국고 위기를 초래합니다.
   - 단일 분야(예: 군사 MIL 올인 시 IT 인프라 낙후로 경제성장 둔화, IT 올인 시 재래식 란체스터 화력 열세로 국경 침공 취약) 독점을 불가능하게 하여 매 회차 손에 땀을 쥐는 전략적 양자택일을 강제합니다.
