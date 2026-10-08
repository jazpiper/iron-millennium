# Iron Millennium — 2003~2009 역사 및 대체역사 시나리오 마스터 블루프린트 (Acts 2·3·4 Master Blueprint)

> **문서 버전**: v2.0.0 (Synchronized 4-Act Calibration)  
> **적용 범위**: 제2막(37~72턴), 제3막(73~104턴), 제4막(105~120턴) — 총 84턴 (2003년 1월 ~ 2009년 12월 완결)  
> **연계 문서**: `docs/GDD.md`, `docs/DATA_SCHEMA.md`, `docs/SIMULATION_FORMULAS.md`, `docs/MILITARY_AND_WARFARE.md`  
> **핵심 엔진 규약**: 100% 온디바이스 결정론적 수치 처리(`NationState`) + On-Device SLM 내러티브 브리핑

---

## 1. 개요 및 120턴 타임라인 아키텍처 (Overview & Timeline Architecture)

본 문서는 **'Iron Millennium'**의 전체 120턴(10년) 캠페인 중 제2막부터 제4막(2003년 1월 ~ 2009년 12월, 37턴~120턴)에 이르는 전 세계적 사건과 대체역사 분기를 총괄하는 마스터 시나리오 블루프린트이다.

1턴은 정확히 1개월에 대응하며, 총 120턴은 달력 산술에 따라 엄격히 4대 지정학적 액트(Act)로 분할된다. 플레이어의 선택은 단순한 일회성 보상에 그치지 않고, 후속 턴의 이벤트 발동 여부를 결정짓는 **글로벌 플래그(Global Event Flags)**와 **나비효과 연쇄(Butterfly Effect Chaining)**, **배신 위험 지수(BHI)**를 형성한다.

```mermaid
timeline
    title Iron Millennium 120턴 대전략 로드맵 (2000 ~ 2009)
    section 제1막 밀레니엄 여명 (1~36턴: 2000.01~2002.12)
        2000 : Y2K 사후 수습 : 닷컴 버블 붕괴 : 6·15 남북정상회담
        2001 : 9·11 테러 : 아프간 침공 : 중국 WTO 가입
        2002 : 유로화 공식 유통 : 악의 축 선언 : 제2차 북핵 위기
    section 제2막 전선 확장 & 세력 경쟁 (37~72턴: 2003.01~2005.12)
        2003 : SARS 팬데믹 : 이라크 침공(충격과 공포) : 사담 후세인 생포
        2004 : 마드리드 열차 테러 : EU 동방 확대 : 인도양 쓰나미
        2005 : 교토의정서 발효 : 화평굴기 선언 : 런던 7·7 테러 : 9·19 공동성명
    section 제3막 대위기 & 체제 시험 (73~104턴: 2006.01~2008.08)
        2006 : 제2차 레바논 전쟁 : 북한 제1차 핵실험
        2007 : 서브프라임 균열 : 제2차 남북정상회담
        2008 : 유가 $147 쇼크 : 베이징 올림픽 : 러시아-조지아 전쟁 (5일 전쟁)
    section 제4막 신세계질서 & 최종 결산 (105~120턴: 2008.09~2009.12)
        2008 : 리먼 브라더스 파산 : 워싱턴 G20 출범 : 오바마 당선
        2009 : 미·러 리셋 : H1N1 신종플루 : 북한 2차 핵실험 : BRICs 정상회의 : 코펜하겐 기후총회 : 120턴 통치 총결산
```

---

## 2. 턴-연월 환산표 및 액트별 핵심 마일스톤

| 액트 | 턴 범위 | 연월 범위 (개월 수) | 시대적 테마 | 주요 글로벌 위기 축 |
| :--- | :---: | :---: | :--- | :--- |
| **제1막: 밀레니엄 여명 & 체제 정비** | **1 ~ 36턴** | 2000.01 ~ 2002.12 (36m) | 냉전 종식 후 낙관론의 붕괴, 비대칭 테러의 충격파 | 닷컴 버블 붕괴, 9·11 테러, 아프간 전쟁, 제2차 북핵 위기 |
| **제2막: 전선 확장 & 세력 경쟁** | **37 ~ 72턴** | 2003.01 ~ 2005.12 (36m) | 테러와의 전쟁 확산, 단극 패권의 균열, 중국의 부상 | 이라크 전쟁 및 게릴라전, SARS, 인도양 쓰나미, 런던 테러, 9·19 공동성명 |
| **제3막: 대위기 & 체제 시험** | **73 ~ 104턴** | 2006.01 ~ 2008.08 (32m) | 비대칭 군비경쟁, 지정학적 충돌, 금융 버블 붕괴 | 레바논 전쟁, 북한 1차 핵실험, 서브프라임 균열, 베이징 올림픽, 조지아 전쟁 |
| **제4막: 신세계질서 & 최종 결산** | **105 ~ 120턴** | 2008.09 ~ 2009.12 (16m) | 글로벌 금융대공황, 다자협력 체제 태동, 10년 결산 | 리먼 브라더스 파산, G20 정상회의, 오바마 행정부, 신종플루, 120턴 최종 결산 |

---

## 3. 제2막: 전선 확장과 세력 경쟁 (Expansion & Conflict / 2003–2005 / Turns 37–72)

### 3.1 [Turn 38 / 2003년 2월] SARS(사스) 신종 감염병 발발과 방역 안보 위기

```
ID: event_2003_02_sars_outbreak
분류: 사회 / 보건안보
트리거: year == 2003, month == 2, target_country == null (동아시아 및 글로벌)
선행 플래그: 없음
후속 플래그: flag_sars_quarantine_success, flag_bio_surveillance_network, flag_sars_economic_damage
```

#### 역사적 배경
2002년 말 중국 광둥성에서 시작된 중증급성호흡기증후군(SARS-CoV)이 2003년 초 홍콩을 거쳐 베트남, 싱가포르, 캐나다 등 전 세계 30여 개국으로 급속히 확산되었다. 높은 치명률(약 10%)과 전염력으로 인해 항공·관광·제조업 공급망이 마비되었으며, 중국 정부의 초기 정보 은폐가 국제적 비판을 받으며 글로벌 감염병 감시망 구축이 국가 안보의 핵심 의제로 부상했다.

#### 선택지 매트릭스

1. **[Moderate/다자주의] WHO 공조 기반 전면 국경 검역 및 공공의료 비상동원**
   - **설명**: 세계보건기구(WHO) 가이드라인을 준수하며 공항·항만 열감지 검역을 의무화하고 국립중앙의료원 중심의 격리 병상을 선제 확충합니다.
   - **예상 영향**: 감염병 유입을 조기 차단하여 국민 신뢰를 얻으나, 여행·소비 위축으로 단기 서비스업 타격이 발생합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-800000000.0` (-8억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `0`
   - **대체역사 전개**: `flag_sars_quarantine_success = true`. 후속 팬데믹(2009 H1N1) 발생 시 방역 대응 비용 30% 절감.

2. **[Hawkish/봉쇄주의] 중국 및 고위험국 입국 전면 차단 및 해외 교류 일시 단절**
   - **설명**: 감염 위험국으로부터의 모든 인적 교류와 항공편을 무기한 중단하고 군 병력을 국경 검역소에 배치합니다.
   - **예상 영향**: 자국 내 바이러스 유입은 완벽에 가깝게 차단하지만 대중국 외교 마찰과 수출 공급망의 치명적 병목을 초래합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-2500000000.0` (-25억 USD)
     - `political_power_delta`: `-5`
     - `military_readiness_delta`: `-5`
   - **대체역사 전개**: 대중 외교관계 -25 악화. 한중/미중 무역분쟁 플래그 조기 활성화.

3. **[Pragmatic/실용주의] 경제 우선 국경 유지 및 표적 발열자 선별 관리**
   - **설명**: 무역과 산업 가동률 유지를 최우선으로 하여 전면 입국 금지 대신 고열 의심자 위주의 선별 검진 체계를 가동합니다.
   - **예상 영향**: 무역과 생산 손실은 최소화되나 원내 집단감염 확산 위험과 보건당국 불신으로 인한 사회적 패닉 리스크가 상존합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-6`
     - `money_delta`: `-200000000.0` (-2억 USD)
     - `political_power_delta`: `-10`
     - `military_readiness_delta`: `-2`
   - **대체역사 전개**: `flag_sars_economic_damage = true`. 국내 감염자 폭증 시 추가 안정도 -10 페널티 롤.

4. **[Unilateral/자주적 기술개발] 질병관리본부 독립 승격 및 바이오 진단·방역 기술 대규모 국책 투자**
   - **설명**: 임시 땜질 처방을 넘어 방역 전담 독립청을 신설하고 민관 합동 분자진단 키트 및 백신 R&D 펀드를 긴급 조성합니다.
   - **예상 영향**: 막대한 재정 지출이 수반되나 국가 바이오 보건 안보 역량이 획기적으로 도약하여 훗날 글로벌 백신·진단 강국으로 발돋움합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-1500000000.0` (-15억 USD)
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `+2`
   - **대체역사 전개**: `flag_bio_surveillance_network = true`. 4막 바이오 테크 해금 가속.

---

### 3.2 [Turn 39 / 2003년 3월] 이라크 침공("충격과 공포" 작전)과 중동 전선 폭발

```
ID: event_2003_03_iraq_war_invasion
분류: 군사 / 외교
트리거: year == 2003, month == 3, target_country == null (글로벌 강대국 및 주요국)
선행 플래그: 없음 (역사 필연 이벤트)
후속 플래그: flag_iraq_coalition_partner, flag_un_multilateral_adherence, flag_middle_east_quagmire
```

#### 역사적 배경
2003년 3월 20일, 미국 조지 W. 부시 행정부는 사담 후세인 정권의 대량살상무기(WMD) 개발 의혹과 테러 지원을 명분으로 유엔 안보리 승인 없이 '이라크 자유 작전(Operation Iraqi Freedom)'을 개시했다. 정밀유도무기와 압도적 공중 화력으로 불과 3주 만에 바그다드를 함락시켰으나, 이는 탈냉전기 국제법 질서를 흔들고 범아랍권의 거센 반미 저항을 촉발했다.

#### 선택지 매트릭스

1. **[Hawkish/미국 지지] 다국적 연합군 적극 참전 및 대규모 전투·공병 부대 즉각 파병**
   - **설명**: 한미상호방위조약 및 특별 동맹에 입각하여 연합군 일원으로 전투 사단 또는 평화재건 사단(예: 한국 자이툰 부대)을 조기 파견합니다.
   - **예상 영향**: 대미 동맹 신뢰도가 최상위로 격상되고 전후 이라크 유전 개발 및 재건 사업 지분을 확보하지만, 국내 반전 여론 폭발과 군수 재정 소모가 극심해집니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-8`
     - `money_delta`: `-2000000000.0` (-20억 USD)
     - `political_power_delta`: `-15`
     - `military_readiness_delta`: `+8` (실전 전투 경험 축적)
   - **대체역사 전개**: `flag_iraq_coalition_partner = true`. 미국과의 외교 관계도 +25, 중동 내 자국인 납치 및 테러 위협 노출도 급증.

2. **[Moderate/다자주의] UN 헌장 준수 및 인도주의적 의료·구호 자금 지원으로 한정**
   - **설명**: 무력 사용에 대한 유엔 안보리의 명시적 결의 부재를 지적하며, 군 병력 파병을 거부하고 전재민 구호 의약품과 긴급 재건 기금만 기여합니다.
   - **예상 영향**: 국내 반전 평화 여론과 국제사회의 도덕적 지지를 확보하지만, 워싱턴 네오콘의 분노를 사 안보 무임승차 비판과 통상 압박에 직면합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-500000000.0` (-5억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `-3`
   - **대체역사 전개**: `flag_un_multilateral_adherence = true`. 대미 관계도 -20, 대유럽/중동 관계도 +15.

3. **[Pragmatic/실용주의] 비전투 후방 지원(수송·의무) 파병 조건부 대미 안보 반대급부 쟁취**
   - **설명**: 전투부대 파병은 선을 긋되 C-130 수송단 및 국군의료지원단을 파견하는 대신 미사일 지침 완화, 차세대 전투기 기술 이전 등의 전략적 이권을 문서화합니다.
   - **예상 영향**: 사상자 위험을 억제하면서도 실질적 군 현대화 반대급부를 획득하는 고도의 실리외교를 구현합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `0`
     - `money_delta`: `-700000000.0` (-7억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+5`
   - **대체역사 전개**: 미사일 지침 사거리 제한 조기 해금 테크 트리 활성화.

4. **[Unilateral/비동맹] 침공 공식 규탄 및 중동 에너지 수입선 다변화·비축유 긴급 확충**
   - **설명**: 주권 침해 행위로 규정하여 불개입을 선언하고, 중동 정세 혼란에 따른 제3차 오일쇼크 가능성에 대비해 국가 전략 비축유를 풀가동합니다.
   - **예상 영향**: 에너지 안보 자립도를 확보하고 아랍권과의 독자적 우호 관계를 선점하나, 서방 진영 내에서 외교적 고립 위험을 자초합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-1800000000.0` (-18억 USD)
     - `political_power_delta`: `-5`
     - `military_readiness_delta`: `0`
   - **대체역사 전개**: `Oil` 자원 비축량 +30% 버프 부여, 대미 관계 -30.

---

### 3.3 [Turn 48 / 2003년 12월] 이라크 반군 게릴라전 수렁화와 사담 후세인 생포 (Operation Red Dawn)

```
ID: event_2003_12_iraq_insurgency_and_saddam
분류: 군사 / 첩보
트리거: year == 2003, month == 12, target_country == null
선행 플래그: event_2003_03_iraq_war_invasion 발동 이후
후속 플래그: flag_iraq_asymmetric_warfare, flag_intel_cooperation_boost
```

#### 역사적 배경
이라크 정규군 붕괴 이후 바트당 잔당과 수니파 무장세력, 알카에다 이라크 지부(AQI)가 급조폭발물(IED)과 자살폭탄 테러를 동원해 미군과 연합군을 상대로 유혈 반군 게릴라전을 본격화했다. 12월 미 특수부대의 '붉은 여명 작전(Operation Red Dawn)'으로 사담 후세인이 지하 은신처에서 생포되었으나, 종전 선언("Mission Accomplished")과 달리 중동은 끝없는 소모전의 늪에 빠져들었다.

#### 선택지 매트릭스

1. **[Hawkish/대테러 강화] 특수임무여단 증파 및 고강도 소탕·대인텔리전스 작전 감행**
   - **설명**: 최정예 특전사 및 무인정찰 자산을 작전 전면에 투입해 반군 지도부를 추적 참수하고 방호 차량(MRAP)을 긴급 조달합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `-1200000000.0` (-12억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+7`
   - **대체역사 전개**: 비대칭 대테러 특수전 교리 Tier 2 조기 획득.

2. **[Moderate/민군작전] 민사 심리전 및 현지 인프라 재건·병원 건립에 집중**
   - **설명**: 작전 반경을 평화 재건 기지 내부로 국한하고 상하수도 복구, 학교 및 직업훈련원 설립을 통해 현지 주민의 민심(Hearts & Minds)을 얻습니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-600000000.0` (-6억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `-2`
   - **대체역사 전개**: 현지 반군 피습률 -80% 감소, 국제 평화유지 모범국 지위 획득.

3. **[Pragmatic/정보동맹] 미 CIA 및 다국적 첩보망과의 실시간 테러 정보 공유 협정 체결**
   - **설명**: 대규모 지상 병력 대신 SIGINT(신호정보) 감청팀 및 정보 분석관을 파견하여 글로벌 테러 자금줄과 암호통신 추적에 기여합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-300000000.0` (-3억 USD)
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `+4`
   - **대체역사 전개**: `flag_intel_cooperation_boost = true`. 국가 첩보망 티어 +1 즉시 상승.

4. **[Unilateral/단계적 철수] 게릴라전 조기 종결 불능 판단 하에 단계적 파병 철회 선언**
   - **설명**: 베트남전의 악몽이 재현될 것으로 판단하고, 자국 장병의 무의미한 희생을 막기 위해 6개월 내 철수 계획을 발표합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+8`
     - `money_delta`: `+500000000.0` (+5억 USD, 유지비 절감)
     - `political_power_delta`: `-10`
     - `military_readiness_delta`: `-5`
   - **대체역사 전개**: 미국 네오콘과의 심각한 갈등 발생, 독자 방위력 구축 압박 가중.

---

### 3.4 [Turn 51 / 2004년 3월] 스페인 마드리드 열차 폭탄 테러와 서유럽 연합전선 균열

```
ID: event_2004_03_madrid_train_bombings
분류: 사회 / 안보
트리거: year == 2004, month == 3, target_country == null
선행 플래그: 없음
후속 플래그: flag_european_antiwar_shift, flag_homeland_transport_security
```

#### 역사적 배경
2004년 3월 11일 아침 출근 시간대, 스페인 마드리드 아토차역 인근 4대의 통근열차에서 알카에다 연계 조직의 동시다발 폭탄 테러가 발생하여 193명이 사망하고 2,000여 명이 부상당했다. 사흘 뒤 총선에서 이라크 참전을 주도한 집권 국민당이 패배하고 이라크 즉각 철군을 공약한 사회노동당 사파테로 후보가 당선되면서, '테러를 통한 외교정책 강제'라는 충격적 선례와 함께 반테러 국제 연대의 균열이 가시화되었다.

#### 선택지 매트릭스

1. **[Hawkish/철통안보] 국가 핵심 교통망 대테러 경계 최고조 격상 및 불심검문 합법화**
   - **설명**: 지하철, KTX, 공항에 폭발물 탐지견과 무장 경찰을 전진 배치하고 테러방지 특별법 제정을 밀어붙입니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+3`, `money_delta`: `-400000000.0`, `political_power_delta`: `-5`, `military_readiness_delta`: `+5`
2. **[Moderate/다자협력] 인터폴 및 유럽 경찰기구(Europol)와의 국경 월경 정보 공조 강화**
   - **설명**: 인권 침해 소지가 있는 일방적 감시 대신 국제 사법 공조를 통해 테러 용의자 출입국 데이터를 통합 관리합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+4`, `money_delta`: `-200000000.0`, `political_power_delta`: `+8`, `military_readiness_delta`: `+1`
3. **[Pragmatic/정치적 중립] 대외 분쟁과 자국민 안보의 철저한 분리 및 해외 위험지역 여행금지제 도입**
   - **설명**: 여권법을 개정하여 이라크 등 분쟁 지역을 여행금지구역으로 지정하고 자국민 피랍 및 보복 테러의 고리를 선제 차단합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+5`, `money_delta`: `-100000000.0`, `political_power_delta`: `+5`, `military_readiness_delta`: `0`
4. **[Unilateral/외교 재조정] 이라크 참전 정책의 국민투표 회부 또는 파병 규모 재검토 착수**
   - **설명**: 스페인 사태를 교훈 삼아 파병 연장안을 국회에서 재논의하고 주권자 의사에 기반한 출구 전략을 모색합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `-4`, `money_delta`: `+100000000.0`, `political_power_delta`: `-15`, `military_readiness_delta`: `-3`

---

### 3.5 [Turn 59 / 2004년 11월] 2004년 미국 대통령 선거와 '테러와의 전쟁' 연장

```
ID: event_2004_11_us_election_bush_kerry
분류: 정치 / 외교
트리거: year == 2004, month == 11, target_country == null
선행 플래그: 없음
후속 플래그: flag_bush_second_term_doctrine, flag_kerry_multilateral_pivot
```

#### 역사적 배경
이라크전의 정당성 논란과 아부그라이브 교도소 포로 학대 파문 속에서 치러진 2004년 미 대선에서 조지 W. 부시 대통령이 민주당 존 케리 후보를 꺾고 재선에 성공했다. 9·11 이후 형성된 전시대통령 이미지와 안보 결집표가 승리를 견인함으로써, 네오콘의 공세적 현실주의 독트린과 일방주의적 외교 노선이 향후 4년간 보장되었다.

#### 선택지 매트릭스

1. **[Hawkish/부시 공조] MD(미사일 방어) 체계 편입 가속 및 대미 군사 동맹 현대화 추진**
   - **설명**: 부시 2기 행정부의 이지스 BMDS 및 PAC-3 도입 요구에 적극 화답하여 한미/미일 동맹을 포괄적 전략 동맹으로 격상합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `-2`, `money_delta`: `-1800000000.0`, `political_power_delta`: `+5`, `military_readiness_delta`: `+10`
2. **[Moderate/다자적 균형] 주한미군 재배치 협상 개시 및 전략적 유연성 합의 도출**
   - **설명**: 용산 기지 평택 이전과 2사단 후방 배치를 수용하되, 동북아 지역 분쟁에 주한미군이 자동 개입되지 않도록 외교적 단서를 확보합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+4`, `money_delta`: `-1000000000.0`, `political_power_delta`: `+10`, `military_readiness_delta`: `+3`
3. **[Pragmatic/FTA 실리외교] 한미 자유무역협정(FTA) 공식 제안을 통한 경제-안보 빅딜 구상**
   - **설명**: 안보 동맹의 잡음을 경제적 상호의존으로 돌파하기 위해 거대 시장 미국과의 동시다발적 FTA 협상 테이블을 선제 개설합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `-5` (농민 반발), `money_delta`: `+2000000000.0` (장기 수출 잠재력), `political_power_delta`: `+12`, `military_readiness_delta`: `0`
4. **[Unilateral/자주국방] 전작권(전시작전통제권) 환수 로드맵 수립 및 국방개혁 2020 선언**
   - **설명**: 동맹 의존도를 낮추고 독자적 작전기획 능력과 차세대 C4I 체계를 완비하기 위한 자주국방 마스터플랜을 천명합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+2`, `money_delta`: `-2500000000.0`, `political_power_delta`: `+15`, `military_readiness_delta`: `+8`

---

### 3.6 [Turn 60 / 2004년 12월] 인도양 대지진·쓰나미 참사와 해양 인도주의 안보

```
ID: event_2004_12_indian_ocean_tsunami
분류: 사회 / 환경
트리거: year == 2004, month == 12, target_country == null
선행 플래그: 없음
후속 플래그: flag_quad_proto_cooperation, flag_tsunami_early_warning_system
```

#### 역사적 배경
2004년 12월 26일, 인도네시아 수마트라섬 앞바다에서 규모 9.1~9.3의 초대형 해저 지진이 발생했다. 사상 최악의 지진해일이 인도양 연안 14개국을 덮쳐 23만 명 이상이 목숨을 잃었다. 미국, 일본, 호주, 인도가 결성한 긴급 구호 조정 연합체(Tsunami Core Group)는 훗날 대중국 안보 협력체인 '쿼드(Quad)'의 기원이 되었으며, 자연재해가 안보와 직결됨을 증명했다.

#### 선택지 매트릭스

1. **[Moderate/인도주의 구호] 해군 대형 상륙함 및 긴급 의료지원단 최대 규모 급파**
   - **설명**: 인도네시아 아체주와 스리랑카에 구호함과 공군 C-130, 야전병원을 파견하고 1억 달러 규모의 무상 원조를 집행합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+6`, `money_delta`: `-500000000.0`, `political_power_delta`: `+15`, `military_readiness_delta`: `+3`
2. **[Hawkish/해양안보 결속] 핵심 4개국 구호 연합체 참여 및 인도양 해상 보급 거점 확보**
   - **설명**: 미·일·호주·인도 군사 연합 구호 작전에 정규 기동함대를 편입시켜 인도양 해상교통로(SLOC) 감시 파트너십을 다집니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+3`, `money_delta`: `-800000000.0`, `political_power_delta`: `+10`, `military_readiness_delta`: `+6`
3. **[Pragmatic/재난 인프라 수출] 동남아 조기경보 통신망 구축 ODA 사업 수주 연계**
   - **설명**: 자국의 첨단 IT·지진해일 모니터링 시스템을 원조 차관 패키지로 제공하여 향후 동남아 방재 인프라 시장을 선점합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+3`, `money_delta`: `-200000000.0`, `political_power_delta`: `+8`, `military_readiness_delta`: `0`
4. **[Unilateral/자국 방재 강화] 한반도 연안 쓰나미 대비 해일 경보 시스템 및 방파제 전면 개보수**
   - **설명**: 동해안 원자력 발전소와 항만 시설의 내진·해일 안전성을 전수 재점검하고 방재 콘크리트 인프라 확충에 예산을 집중 배정합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+5`, `money_delta`: `-700000000.0`, `political_power_delta`: `+5`, `military_readiness_delta`: `+1`

---

### 3.7 [Turn 63 / 2005년 3월] 중국의 '화평굴기(Peaceful Rise)' 교리와 반분열국가법 제정

```
ID: event_2005_03_china_peaceful_development_doctrine
분류: 외교 / 안보
트리거: year == 2005, month == 3, target_country == null
선행 플래그: 없음
후속 플래그: flag_china_peaceful_rise, flag_cross_strait_deterrence, flag_asia_economic_gravity
```

#### 역사적 배경
후진타오 국가주석 체제의 중국은 보아오 포럼 등을 통해 "중국의 성장은 세계에 위협이 아닌 기회"라는 '화평굴기(和平崛起)' 및 '조화세계(和諧世界)' 외교 노선을 공식화했다. 그러나 동시에 2005년 3월 전국인민대표대회에서 대만이 독립을 선포할 경우 "비평화적 수단(군사력)"을 사용할 수 있음을 명문화한 **반분열국가법(Anti-Secession Law)**을 만장일치로 통과시켜 양안 관계의 레드라인을 설정했다.

#### 선택지 매트릭스

1. **[Pragmatic/친중 경협] 거대 중국 내수 시장 공략 가속화 및 한중 FTA 공동 연구 착수**
   - **설명**: 정치적 이념 대립을 피하고 중국의 연평균 10%대 폭발적 경제 성장에 편승하여 대중 무역 흑자를 극대화합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+4`, `money_delta`: `+2500000000.0` (+25억 USD), `political_power_delta`: `+5`, `military_readiness_delta`: `-2`
2. **[Hawkish/견제 및 봉쇄] 대만해협 현상 유지 지지 성명 및 해상 봉쇄 거부 선언**
   - **설명**: 반분열국가법의 일방적 무력 사용 조항에 깊은 우려를 표명하고 대만과의 비공식 안보 정보 교류를 확대합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `-2`, `money_delta`: `-1000000000.0`, `political_power_delta`: `+10`, `military_readiness_delta`: `+5`
3. **[Moderate/전략적 동반자] 동북아 평화 번영 협의체 제안 및 6자회담 의장국 중국 지지**
   - **설명**: 북핵 문제 해결을 위한 중국의 중재 역할을 인정하고 한·중·일 3국 정상회의 상설 사무국 설립을 추진합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+5`, `money_delta`: `-300000000.0`, `political_power_delta`: `+12`, `military_readiness_delta`: `0`
4. **[Unilateral/핵심기술 안보] 대중국 첨단 기술 유출 방지법 제정 및 핵심 부품 자립화**
   - **설명**: 반도체, 디스플레이, 정밀화학 공정 기술이 중국에 무단 이전되는 것을 막기 위해 국가핵심기술보호법을 즉각 시행합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+2`, `money_delta`: `-600000000.0`, `political_power_delta`: `+10`, `military_readiness_delta`: `+4`

---

### 3.8 [Turn 67 / 2005년 7월] 런던 7·7 연쇄 폭탄 테러와 자생적 테러리즘(Homegrown)의 공포

```
ID: event_2005_07_london_bombings
분류: 사회 / 안보
트리거: year == 2005, month == 7, target_country == null
선행 플래그: 없음
후속 플래그: flag_homegrown_terror_defense, flag_cctv_mass_surveillance
```

#### 역사적 배경
2005년 7월 7일 아침, 영국 런던 시내 러셀스퀘어역 등 지하철 3곳과 타비스톡 광장의 2층 버스에서 영국 국적 무슬림 청년들에 의한 연쇄 자살폭탄 테러가 발생하여 52명이 사망하고 700여 명이 다쳤다. 외부 침투가 아닌 서구 사회 내부에서 자란 청년들이 극단화된 '외로운 늑대/자생적 테러리즘(Homegrown Terrorism)'의 서막이었으며, 다문화주의 정책에 대한 심각한 회의론과 전면적 감시 사회 논쟁을 불렀다.

#### 선택지 매트릭스

1. **[Hawkish/디지털 감시망] 전산망 IP 추적 및 전국 단위 지능형 CCTV 감시망 전면 확충**
   - **설명**: 영국식 '링 오브 스틸(Ring of Steel)'을 벤치마킹하여 도심 주요 시설에 안면인식 기술과 통신 빅데이터 패킷 감청을 의무화합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+5`, `money_delta`: `-900000000.0`, `political_power_delta`: `-10` (인권위 반발), `military_readiness_delta`: `+4`
2. **[Moderate/사회통합] 다문화 수용성 증진 및 이주민 청소년 교육·취업 복지 패키지 신설**
   - **설명**: 극단주의 사상의 토양이 되는 사회적 소외와 빈곤을 제거하기 위해 이민자 거주 지역에 복합 문화센터와 일자리 기금을 투입합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+6`, `money_delta`: `-700000000.0`, `political_power_delta`: `+8`, `military_readiness_delta`: `0`
3. **[Pragmatic/출입국 정밀화] 생체인식 전자여권(e-Passport) 조기 도입 및 비자 심사 강화**
   - **설명**: 전자칩 내장 여권과 지문 등록제를 신속히 통과시켜 위조 여권 입국을 원천 차단하고 합법적 관광객의 편의는 보장합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+3`, `money_delta`: `-300000000.0`, `political_power_delta`: `+5`, `military_readiness_delta`: `+2`
4. **[Unilateral/사이버 전담] 국가사이버안전센터(NCSC) 조직 확대 및 다크웹 극단주의 차단**
   - **설명**: 온·오프라인 극단주의 테러 선동 사이트를 차단하고 사이버 테러 대응 훈련을 국방·경찰 합동으로 연례화합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+2`, `money_delta`: `-400000000.0`, `political_power_delta`: `+6`, `military_readiness_delta`: `+6`

---

### 3.9 [Turn 69 / 2005년 9월] 제4차 6자회담 9·19 공동성명과 한반도 비핵화 타협 딜레마

```
ID: event_2005_09_six_party_joint_statement
분류: 외교 / 안보
트리거: year == 2005, month == 9, target_country == null
선행 플래그: 없음
후속 플래그: flag_919_joint_statement_signed, flag_bda_financial_crackdown, flag_light_water_reactor_aid
```

#### 역사적 배경
2005년 9월 19일 베이징에서 열린 제4차 6자회담에서 남·북·미·중·러·일 6개국은 "북한은 모든 핵무기와 현존하는 핵 계획을 포기하고 NPT 및 IAEA에 복귀하며, 미국은 북한에 대한 안전보장과 관계 정상화를 추진하고 경수로 제공을 적절한 시점에 논의한다"는 역사적인 **9·19 공동성명**에 서명했다. 그러나 합의 잉크가 마르기도 전, 미 재무부가 마카오 방코델타아시아(BDA)의 북한 계좌를 돈세탁 우려 대상으로 지정·동결하면서 성명은 출범 직후 최대의 파국 위기에 직면했다.

#### 선택지 매트릭스

1. **[Moderate/다자주의 합의] 9·19 성명 전면 수용 및 대북 200만kW 대북 중대제안(전력 직접 송전) 추진**
   - **설명**: 한반도 평화체제 정착을 위해 대북 직접 송전 인프라 계획을 공식화하고 경수로 제공 논의를 주도합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-1000000000.0` (-10억 USD)
     - `political_power_delta`: `+18`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_919_joint_statement_signed", "flag_light_water_reactor_aid"]`
   - **장관 논평 (`minister_quip`)**: 통일부 장관: '이 합의는 한반도 50년 냉전을 종식시킬 유일한 평화 번영의 이정표입니다.'
   - **대체역사 전개**: 남북 관계도 +35 개선, 대미 보수파와의 외교 마찰 증가 (BHI 미국 +10 상승).

2. **[Hawkish/BDA 공조] 미 재무부 BDA 금융 동결 전면 지지 및 대북 불법 자금 차단 동참**
   - **설명**: 비핵화 진정성이 검증되지 않은 평화선언은 기만에 불과하다고 보고 미국의 위조지폐·마약 밀매 금융 제재에 철저히 동조합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `-200000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+6`
     - `event_flags`: `["flag_bda_financial_crackdown"]`
   - **장관 논평 (`minister_quip`)**: 국가안보보좌관: '가짜 돈을 찍어내는 불량 정권과의 합의문은 서명하는 즉시 종잇조각이 될 뿐입니다.'
   - **대체역사 전개**: 북한 격렬 반발로 회담 무기한 결렬, 북한 1차 핵실험(Turn 82) 발동 가속.

3. **[Pragmatic/중국 중재 연대] 베이징 중재 채널을 통한 BDA 동결 해제 절충안 및 3단계 로드맵 제시**
   - **설명**: 중국 외교부와 긴밀히 공조하여 BDA 동결 자금 중 합법 무역 계좌를 선별 해제하고, '행동 대 행동' 원칙의 단계적 핵폐기 로드맵을 중재합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-400000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_pragmatic_beijing_mediation"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '워싱턴과 평양의 충돌을 중재할 유일한 지렛대는 베이징과의 전략적 공조입니다.'
   - **대체역사 전개**: 한중 외교관계 +20, 동북아 다자안보 중재자 지위 확립.

4. **[Unilateral/독자 안보태세] 6자회담 외교 쇼와 무관하게 전방 감시자산 확충 및 방어 태세 강화**
   - **설명**: 다자회담의 정치적 쇼에 안보를 맡길 수 없다고 판단하고, 차기 고고도 무인정찰기(글로벌호크) 도입과 공중조기경보통제기 소요를 확정합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+1`
     - `money_delta`: `-1800000000.0` (-18억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+14`
     - `event_flags`: `["flag_independent_recon_doctrine"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '외교관의 종이 협정문 뒤에 언제나 총검을 쥔 군대가 버티고 있어야 평화가 유지됩니다.'
   - **대체역사 전개**: C4ISR 군사 감시 티어 +1 즉시 상승, 전비 지수 대폭 강화.

---

## 4. 제3막: 대위기와 체제 시험 (The Great Unraveling & Trial / 2006–2008.08 / Turns 73–104)

### 4.1 [Turn 79 / 2006년 7월] 제2차 레바논 전쟁과 비대칭 로켓전의 충격

```
ID: event_2006_07_lebanon_war_asymmetric_shock
분류: 군사 / 외교
트리거: year == 2006, month == 7, target_country == null
선행 플래그: 없음
후속 플래그: flag_iron_dome_aps_rd, flag_asymmetric_rocket_threat
```

#### 역사적 배경
2006년 7월 12일, 헤즈볼라가 이스라엘 국경 순찰대를 기습하여 군인을 납치하자 이스라엘군이 레바논 전역을 폭격하고 지상군을 진격시켰다. 34일간 이어진 전쟁에서 헤즈볼라는 4,000발 이상의 카튜샤 로켓과 러시아제 코넷(Kornet) 대전차 미사일로 무적을 자랑하던 이스라엘 메르카바 전차들을 격파했다. 정규군이 비정규 무장조직의 비대칭 화력에 고전한 사건으로, 전 세계 기갑 전술과 미사일 방어 교리에 일대 혁신을 강제했다.

#### 선택지 매트릭스

1. **[Hawkish/방어체계 개발] 차세대 전차 능동방어체계(APS) 및 저고도 요격망 긴급 국책 과제 지정**
   - **설명**: 메르카바 격파 충격을 분석하여 전차용 하드킬(Hard-kill) 요격탄과 장사정포 요격체계(한국형 아이언돔) R&D를 전격 승인합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+2`, `money_delta`: `-1500000000.0`, `political_power_delta`: `+10`, `military_readiness_delta`: `+12`
   - **대체역사 전개**: `flag_iron_dome_aps_rd = true`. Tier 2 방호 무기 연구 기간 50% 단축.
2. **[Moderate/평화유지군 파견] UN 레바논 평화유지군(UNIFIL) 동명부대 파병 및 의료 지원**
   - **설명**: UN 결의안 1701호에 따라 레바논 남부에 정예 평화유지 특전부대를 파견하여 민간인 구호와 정전 감시 임무를 수행합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+4`, `money_delta`: `-400000000.0`, `political_power_delta`: `+15`, `military_readiness_delta`: `+4`
3. **[Pragmatic/중동 원전·건설 수주] 분쟁 종식 후 중동 전후 복구 사업 및 담수화 플랜트 진출**
   - **설명**: 군사 개입을 지양하고 종전 직후 시작될 레바논 및 인접 걸프 국가의 전후 재건 인프라 시장에 민간 건설 컨소시엄을 투입합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+3`, `money_delta`: `+1800000000.0`, `political_power_delta`: `+5`, `military_readiness_delta`: `-1`
4. **[Unilateral/장사정포 갱도 타격] 전방 북한 장사정포 갱도 진지 타격용 정밀유도탄(KTSSM) 조기 소요 제기**
   - **설명**: 헤즈볼라의 로켓 전술이 북한 수도권 위협과 동일함을 직시하고, 갱도 진지를 개전 초 5분 내 파괴할 전술지대지 탄도탄 개발에 착수합니다.
   - **수치 보정 (`state_modifiers`)**: `stability_delta`: `+1`, `money_delta`: `-1200000000.0`, `political_power_delta`: `+8`, `military_readiness_delta`: `+10`

---

### 4.2 [Turn 82 / 2006년 10월] 북한 제1차 지하 핵실험과 동북아 안보 지각변동

```
ID: event_2006_10_dprk_first_nuclear_test
분류: 군사 / 외교
트리거: year == 2006, month == 10, target_country == null
선행 플래그: 없음 (중대 역사 분기점)
후속 플래그: flag_dprk_nuclear_status, flag_extended_deterrence_formalized, flag_un_sanctions_1718
```

#### 역사적 배경
2006년 10월 9일, 북한 중앙통신은 함경북도 길주군 풍계리에서 제1차 지하 핵실험을 성공적으로 진행했다고 발표했다. 진도 3.9, 추정 폭발력 1kt 미만의 불완전 연소 핵실험이었으나, 한반도 비핵화 공동선언의 파탄과 함께 유엔 안보리 결의 1718호(대북 무기금수 및 금융제재)가 만장일치로 채택되었다. 동북아 안보 균형은 '북핵 억제'라는 새로운 냉전적 대치 국면으로 완전히 재편되었다.

#### 선택지 매트릭스

1. **[Hawkish/확장의지] 미국의 핵우산(확장억제) 법제화 및 킬체인(Kill-Chain) 선제타격 교리 수립**
   - **설명**: 한미 연례안보협의회(SCM)를 소집하여 핵우산 제공을 공약 문서화하고, 징후 포착 시 적 지휘부와 발사대를 선제 타격하는 킬체인 전력 구축을 선언합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-4` (긴장 고조)
     - `money_delta`: `-2500000000.0` (-25억 USD)
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `+15`
   - **대체역사 전개**: `flag_extended_deterrence_formalized = true`. 한미 연합 방위태세 게이지 극대화, 북한과의 긴장도 최고치 유지.

2. **[Moderate/다자제재] UN 안보리 1718호 전면 이행 및 6자회담 재개를 통한 핵동결 협상**
   - **설명**: 감정적 군사 대응을 자제하고 국제사회와 보조를 맞춰 북한 선박 검색 및 사치품 수출 금지 제재에 동참하되, 6자회담 외교 틀을 복원합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-500000000.0` (-5억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+2`
   - **대체역사 전개**: `flag_un_sanctions_1718 = true`. 후속 2·13 합의 유도 가능.

3. **[Pragmatic/경협지렛대] 개성공단·금강산 관광 유지 조건부 비핵화 연계 실용주의**
   - **설명**: 남북 대화 채널을 완전히 끊지 않고 개성공단을 완충지대로 유지하면서, 핵 폐기 시 대규모 대북 송전 및 경제 지원(비핵·개방 3000 구상 등)을 제안합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-2` (보수 여론 비판)
     - `money_delta`: `-300000000.0` (-3억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+1`
   - **대체역사 전개**: 남북 직통 채널 유지, 대미 외교적 긴장 조율 필요.

4. **[Unilateral/자체핵무장 검토] 독자적 핵연료 재처리 및 잠수함발사탄도미사일(SLBM) 잠재력 확보**
   - **설명**: 동맹의 안보 공약에만 의존할 수 없음을 선언하고, 비확산 규범의 경계선에서 원자력 협정 개정 요구와 우라늄 농축·재처리 R&D 비밀 준비를 지시합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-10` (국제 금융시장 동요)
     - `money_delta`: `-3000000000.0` (-30억 USD)
     - `political_power_delta`: `+25`
     - `military_readiness_delta`: `+20`
   - **대체역사 전개**: 미국·중국과의 외교 관계 급랭(-40), 독자 핵추진 잠수함 프로젝트 해금.

---

### 4.3 [Turn 86 / 2007년 2월] 서브프라임 모기지 사태 균열과 글로벌 유동성 경색 조짐

```
ID: event_2007_02_subprime_mortgage_cracks
분류: 경제 / 금융
트리거: year == 2007, month == 2, target_country == null
선행 플래그: 없음 (대공황 전조)
후속 플래그: flag_macroprudential_buffers, flag_subprime_early_warning, flag_liquidity_crisis_exposed
```

#### 역사적 배경
2007년 초, 미국 2위 서브프라임 모기지 대출업체인 뉴센추리 파이낸셜(New Century Financial)이 파산 위기에 몰리고 8월에는 프랑스 BNP 파리바가 모기지 연계 펀드의 환매를 동결하면서 월가의 부채담보부증권(CDO) 거품이 터지기 시작했다. 연방준비제도(Fed)의 저금리 기조가 낳은 비우량 부동산 투기가 전 세계 투자은행들의 장부를 오염시키며 1929년 대공황 이후 최대의 금융 재앙을 예고했다.

#### 선택지 매트릭스

1. **[Pragmatic/선제적 방어] LTV·DTI 대출 규제 강화 및 금융기관 위험자산 전수 스트레스 테스트**
   - **설명**: 월가발 위험 신호를 포착하고 시중은행의 부동산 주택담보대출 담보인정비율(LTV)과 총부채상환비율(DTI)을 즉시 조여 가계부채 뇌관을 해체합니다.
   - **예상 영향**: 부동산 경기 냉각으로 건설업계의 비명이 터져 나오나, 향후 글로벌 금융 쓰나미가 닥쳤을 때 국내 은행 시스템의 건전성을 지켜냅니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `-500000000.0` (-5억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `0`
   - **대체역사 전개**: `flag_macroprudential_buffers = true`. 2008년 리먼 사태 시 GDP 충격 50% 방어.

2. **[Moderate/외환 비축] 외환보유액 비상 확충 및 통화스왑 네트워크 선제 타진**
   - **설명**: 외국인 자본 유출에 대비해 경상수지 흑자 달러를 적극 매입하여 외환보유고를 2,500억 달러 이상으로 끌어올리고 미국·일본과의 통화스왑을 사전 조율합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-1000000000.0` (-10억 USD, 달러 매입 비용)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `0`
   - **대체역사 전개**: 국가 신용등급 강등 방어 버프 획득.

3. **[Hawkish/자유방임 확장] 경기 부양을 위한 금리 인하 및 금융 파생상품 규제 완화**
   - **설명**: 미국발 우려는 일시적 유동성 경련에 불과하다고 판단하여 저금리를 유지하고 금융 빅뱅(자본시장통합법 등)을 가속화합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4` (단기 부동산/증시 활황)
     - `money_delta`: `+1500000000.0` (+15억 USD)
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `-2`
   - **대체역사 전개**: `flag_liquidity_crisis_exposed = true`. 2008년 리먼 사태 시 피해 2배 폭증.

4. **[Unilateral/실물자산 전환] 금(Gold) 및 원자재 현물 비축 비중 확대와 국부펀드 긴급 방어 운용**
   - **설명**: 달러화 가치 폭락에 대비해 국부펀드의 해외 주식·채권 포트폴리오를 전량 매도하고 금, 원유, 희토류 등 안전 실물 자산으로 갈아탑니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+1`
     - `money_delta`: `-800000000.0` (-8억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+3`
   - **대체역사 전개**: 전략 자원(Steel, Oil, Rare Earth) 비축량 +25% 증가.

---

### 4.4 [Turn 94 / 2007년 10월] 제2차 남북정상회담과 서해평화협력특별지대 (2007 2nd Inter-Korean Summit & West Sea Special Zone)

```
ID: event_2007_10_inter_korean_summit_west_sea
분류: 외교 / 안보
트리거: year == 2007, month == 10, target_country == null
선행 플래그: flag_un_sanctions_1718 또는 flag_pragmatic_beijing_mediation
후속 플래그: flag_west_sea_peace_zone_ratified, flag_nll_sovereignty_uncompromised, flag_inter_korean_railway_link
```

#### 역사적 배경
2007년 10월 2일부터 4일까지 평양에서 제2차 남북정상회담이 열려 '남북관계 발전과 평화번영을 위한 선언(10·4 공동선언)'이 채택되었다. 서해 북방한계선(NLL) 일대의 군사 충돌을 근원적으로 종식하기 위한 '서해평화협력특별지대' 구상, 해주항 활용 및 공동 어로구역 설정, 문산-봉동 간 화물철도 개통 등 야심 찬 남북 경협 청사진이 합의되었다. 그러나 실질적 비핵화 로드맵의 부재와 NLL 무력화 논란, 정권 교체기 합의의 영속성을 둘러싸고 국내외에서 격렬한 보수·진보 대립이 촉발되었다.

#### 선택지 매트릭스

1. **[Moderate/평화경제 연대] 10·4 선언 전면 이행 및 서해평화협력특별지대 국회 비준 추진**
   - **설명**: NLL 일대를 평화수역으로 지정하여 공동어로구역을 조성하고, 개성공단 2단계 확장과 문산-봉동 화물철도 상시 운행을 승인하여 남북 평화공동체 기틀을 다집니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-1200000000.0` (-12억 USD 경협 지원)
     - `political_power_delta`: `+18`
     - `military_readiness_delta`: `-3`
     - `event_flags`: `["flag_west_sea_peace_zone_ratified"]`
   - **장관 논평 (`minister_quip`)**: 통일부 장관: '서해의 총성을 멈추고 공동 번영의 뱃길을 여는 것이야말로 영구 평화체제로 가는 가장 확실한 고속도로입니다.'
   - **대체역사 전개**: 남북 화해 무드 정착, 남북 교역액 급증, 서해 국지 도발 리스크 70% 감소.

2. **[Hawkish/NLL 사수] 서해 북방한계선 관할권 절대 양보 불가 및 CVID 비핵화 선행 원칙 천명**
   - **설명**: 평화수역 설정이 사실상 NLL 무력화와 안보 공백으로 직결될 수 있다는 군부의 우려를 수용하고, 북한의 가시적 핵시설 불능화 일정표 이행을 모든 경제 협력의 절대적 선결 조건으로 못박습니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-2`
     - `money_delta`: `-200000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+8`
     - `event_flags`: `["flag_nll_sovereignty_uncompromised"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '영토선의 실질적 변경을 수반하는 평화수역 구상은 적의 성동격서에 안보를 내주는 자충수가 될 수 있습니다.'
   - **대체역사 전개**: 군사적 경계 태세 완벽 방어, 북한의 반발로 후속 총리급 회담 무산.

3. **[Pragmatic/경원선·TKR 실리연계] 남북 철도·도로 연결을 통한 시베리아 횡단철도(TSR) 물류 대동맥 개척**
   - **설명**: 이념적 영토 논쟁을 우회하여 동해선·경의선 철도 개보수와 시베리아 횡단철도(TSR) 연계 사업에 집중함으로써 러시아·유럽으로 향하는 대륙 물류망 협정에 서명합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-800000000.0` (-8억 USD)
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_inter_korean_railway_link"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '한반도가 섬을 탈피해 유라시아 대륙 물류의 시발점이 되는 순간 코리아 디스카운트는 완전히 해소됩니다.'
   - **대체역사 전개**: 물류 수송 비용 25% 절감 버프, 유라시아 에너지·물류 협력 허브 지위 선점.

4. **[Unilateral/연합C4ISR 결속] 선언적 합의의 실효성 평가 절하 및 한미 첨단 감시자산 결속 강화**
   - **설명**: 정상선언의 선언적 합의에 과도한 기대를 걸지 않고, 워싱턴과의 정보 공조를 최우선하여 U-2 정찰기 및 주한미군 전술 정보망과의 실시간 C4ISR 연동망을 완비합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+1`
     - `money_delta`: `-500000000.0`
     - `political_power_delta`: `+6`
     - `military_readiness_delta`: `+14`
     - `event_flags`: `["flag_rok_us_c4isr_integration"]`
   - **장관 논평 (`minister_quip`)**: 국가안보보좌관: '외교적 유화 제스처가 평양의 비핵화를 유도한 선례는 없습니다. 감시자산 결속만이 유일한 현실적 보증수표입니다.'
   - **대체역사 전개**: 대북 전략 경보 시간 3배 단축, 조기경보 태세 티어 1단계 상승.

---

### 4.5 [Turn 103 / 2008년 7월] 배럴당 147달러 사상 최고 유가 충격과 자원 내셔널리즘 ($147/bbl Oil Shock & Resource Nationalism)

```
ID: event_2008_07_oil_price_spike_147
분류: 경제 / 에너지
트리거: year == 2008, month == 7, target_country == null
선행 플래그: 없음
후속 플래그: flag_strategic_petroleum_reserve_drawn, flag_aggressive_energy_acquisition, flag_renewable_energy_transition
```

#### 역사적 배경
2008년 7월 11일, 뉴욕상업거래소(NYMEX)에서 서부텍사스산원유(WTI) 선물 가격이 장중 배럴당 **147.27달러**라는 전대미문의 사상 최고치를 경신했다. 중국과 신흥국의 폭발적 에너지 수요, 중동 지정학적 불안, 그리고 월가 투기자본의 원자재 선물 몰림 현상이 결합된 결과였다. 원유 전량을 수입에 의존하는 제조업 강국들은 무역수지 적자 전환과 물가 폭등, 생산비 상승이라는 삼중고에 직면했으며, 자원 부국들의 '자원 내셔널리즘(Resource Nationalism)'이 세계 경제의 새로운 지배 규칙으로 부상했다.

#### 선택지 매트릭스

1. **[Pragmatic/유류세 인하 및 비축유 방출] 긴급 유류세 30% 감면 및 정부 전략 비축유 1,500만 배럴 방출**
   - **설명**: 물가 급등으로 인한 서민과 화물·물류업계의 연쇄 도산을 막기 위해 유류세를 한시 대폭 인하하고 국가 비축유를 시장에 긴급 공급합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-2500000000.0` (-25억 USD 세수 결손 및 비축유 비용)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `-2`
     - `event_flags`: `["flag_strategic_petroleum_reserve_drawn"]`
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '배럴당 150달러 육박은 전 국가적 스태그플레이션 위기입니다. 세수를 희생해서라도 물가 폭탄을 막아야 합니다.'
   - **대체역사 전개**: 단기 물가 진정 및 서민 민심 안정, 재정 수지 적자 악화.

2. **[Hawkish/자원자주개발 드라이브] 국부펀드 및 석유공사를 통한 해외 거대 유전·가스전 지분 공격적 M&A**
   - **설명**: 고유가 사태를 구조적 자원 쟁탈전으로 규정하고, 캐나다 오일샌드, 카자흐스탄 광구, 중동 해상유전 지분을 국책 자본으로 공격 매입하여 자원 자주개발률을 15% 이상으로 끌어올립니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `-5000000000.0` (-50억 USD 해외 투자)
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `+5`
     - `event_flags`: `["flag_aggressive_energy_acquisition"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '자원 민족주의 시대에 현금은 휴짓조각입니다. 실물 유전과 가스전을 사들이지 못하면 국가는 멈춰섭니다.'
   - **대체역사 전개**: 에너지 안보 자주도 대폭 상승, 향후 유가 폭락 시 투자 평가손 리스크 상존.

3. **[Moderate/신재생에너지 대전환] 녹색성장 종합 로드맵 발표 및 태양광·풍력·원전 국책 펀드 결성**
   - **설명**: 화석연료 고갈 시대의 도래를 선언하고 국가 에너지 포트폴리오를 원자력과 스마트그리드, 태양광 등 신재생으로 영구 재편하는 대규모 친환경 투자를 단행합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-2000000000.0` (-20억 USD R&D 투자)
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_renewable_energy_transition"]`
   - **장관 논평 (`minister_quip`)**: 과학기술부 장관: '고유가는 뼈아프지만, 청정 에너지 기술 패권을 선점할 수 있는 백년에 한 번 오는 천재일우의 기회입니다.'
   - **대체역사 전개**: 에너지 효율 15% 개선, Clean Tech 연구 진척도 +25%.

4. **[Unilateral/시장 가격 전가 및 에너지 절약령] 고유가 현실 수용, 승용차 요일제 강제 및 공공요금 현실화**
   - **설명**: 정부의 인위적 가격 보조를 차단하고 시장 충격을 흡수하기 위해 전기·가스 요금을 인상하며 국가 에너지 절약 10부제를 엄격 시행합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-8` (물가 부담으로 여론 악화)
     - `money_delta`: `+1000000000.0` (+10억 USD 정부 지출 절감)
     - `political_power_delta`: `-12`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_market_energy_discipline"]`
   - **장관 논평 (`minister_quip`)**: 기획예산처 장관: '인위적인 가격 왜곡은 국가 재정을 파탄 낼 뿐입니다. 뼈아픈 고통 분담만이 체질을 단련합니다.'
   - **대체역사 전개**: 국가 에너지 소비량 8% 긴급 감축, 단기 지지율 급락.

---

### 4.6 [Turn 104 / 2008년 8월] 베이징 올림픽 개막과 중화민족의 굴기(崛起)

```
ID: event_2008_08_beijing_olympics
분류: 사회 / 외교
트리거: year == 2008, month == 8, target_country == null
선행 플래그: 없음
후속 플래그: flag_china_superpower_arrival, flag_cultural_softpower_surge
```

#### 역사적 배경
2008년 8월 8일 저녁 8시 8분, 베이징 냐오차오(국립경기장)에서 제29회 하계 올림픽이 화려하게 개막했다. 총 400억 달러 이상의 인프라 투자가 집약된 개막식은 중국의 5천 년 문명과 현대 과학기술의 결합을 뽐내며 전 세계에 "중국의 슈퍼파워 귀환"을 공식 선포했다. 51개의 금메달로 미국을 제치고 종합 1위를 차지한 중국은 소프트파워와 하드파워 양면에서 미국과 대등한 G2 체제의 서막을 열었다.

#### 선택지 매트릭스

1. **[Moderate/정상외교] 올림픽 개막식 정상 참석 및 정상회담을 통한 한중 협력 강화**
   - **설명**: 국가원수가 직접 베이징을 방문하여 후진타오 주석과 단독 회담을 갖고 양국 관계를 '전략적 협력 동반자 관계'로 격상합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-200000000.0`
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_china_strategic_partnership"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '거대한 이웃의 굴기를 외면할 수는 없습니다. 전략적 동반자 관계야말로 우리 경제의 새 엔진입니다.'
2. **[Hawkish/가치외교] 티베트 인권 탄압 항의 및 올림픽 개막식 정치적 보이콧 연대**
   - **설명**: 3월 발생한 티베트 라싸 소요 사태에 대한 중국 당국의 강경 진압을 비판하며 개막식 참석을 거부하고 인권 성명을 발표합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `-1000000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_tibet_human_rights_protest"]`
   - **장관 논평 (`minister_quip`)**: 통일부 장관: '보편적 인권 가치를 희생한 번영은 위태롭습니다. 국제사회의 자유민주 연대에 동참해야 합니다.'
3. **[Pragmatic/올림픽 마케팅] 자국 글로벌 기업의 올림픽 톱 스폰서십 및 IT 수출 총력전**
   - **설명**: 올림픽 중계망과 스마트폰, 디지털 TV 시장을 선점하기 위해 국책 수출금융을 대대적으로 지원합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `+1200000000.0`
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_olympic_marketing_triumph"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '베이징의 거대한 무대는 자국 IT 제품과 브랜드를 전 세계 20억 시청자에게 각인시킬 절호의 기회입니다.'
4. **[Unilateral/동아시아 균형] 올림픽 계기 한·미·일 안보 공조 재확인 및 중국 군사투명성 요구**
   - **설명**: 올림픽 화려함 이면에 숨겨진 중국 해군 현대화(항모 건조 계획 등)를 경계하며 아태 해양 안보 모니터링을 강화합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+1`
     - `money_delta`: `-400000000.0`
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `+8`
     - `event_flags`: `["flag_pla_navy_monitoring"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '올림픽 축포 뒤편에서 중국 해군이 대양함대로 변모하고 있습니다. 서해와 남중국해 방비를 늦출 수 없습니다.'

---

### 4.7 [Turn 104 / 2008년 8월] 2008년 러시아-조지아 전쟁 (5일 전쟁)과 신냉전의 서막

```
ID: event_2008_08_russia_georgia_war
분류: 군사 / 지정학
트리거: year == 2008, month == 8, target_country == null
선행 플래그: 없음
후속 플래그: flag_russia_resurgent_expansion, flag_nato_expansion_halted
```

#### 역사적 배경
베이징 올림픽 개막일인 2008년 8월 8일, 친서방 조지아의 미헤일 사카슈빌리 대통령이 분리주의 친러 지역인 남오세티야를 기습 침공하자, 러시아 블라디미르 푸틴-메드베데프 정권은 제58군 정규군과 공수부대를 투입해 조지아군을 격멸하고 수도 트빌리시 턱밑까지 진격했다. 5일 만에 끝난 이 전쟁은 소련 해체 후 러시아가 국경 밖으로 정규군을 투입한 최초의 사례로, 나토(NATO)의 동진을 무력으로 저지하겠다는 러시아의 단호한 지정학적 반격이었다.

#### 선택지 매트릭스

1. **[Hawkish/나토 공조] 러시아의 주권 침해 침략 행위 규탄 및 조지아 긴급 방산 수출**
   - **설명**: 서방 진영과 함께 모스크바를 강력 규탄하고, 조지아 및 동유럽 국가들에 대공 미사일과 전술 통신망을 긴급 지원합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-2`
     - `money_delta`: `-500000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+8`
     - `event_flags`: `["flag_nato_solidarity_georgia"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '주권국에 대한 무력 침략을 묵인하면 다음 차례는 동유럽과 아시아의 소국들이 될 것입니다.'
   - **대체역사 전개**: 대러 외교 관계 -35 악화, 대미 동맹 신뢰도 +20.
2. **[Moderate/EU 중재 지지] 프랑스 사르코지 중재 평화 6개 조항 준수 촉구 및 난민 구호**
   - **설명**: 군사적 개입을 피하고 EU의 평화 중재 노력을 적극 지지하며 카프카스 난민 구호를 위한 인도적 기금을 집행합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-100000000.0`
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_eu_mediation_aid"]`
   - **장관 논평 (`minister_quip`)**: 국가안보보좌관: '무력 충돌이 확산되기 전에 외교적 중재로 불길을 잡는 것이 동유럽과 세계 안보를 지키는 길입니다.'
3. **[Pragmatic/자원 실리외교] 러시아 극동 가스관(PNG) 협상 유지 및 유라시아 철도 연계 지속**
   - **설명**: 흑해 분쟁과 동북아 실리를 철저히 분리하여 시베리아 천연가스 도입 및 한·러 경제 협력 파이프라인을 사수합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `+800000000.0`
     - `political_power_delta`: `-5`
     - `military_readiness_delta`: `-2`
     - `event_flags`: `["flag_russia_png_pipeline_pursuit"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '흑해의 총성과 시베리아의 가스관은 별개입니다. 에너지 안보를 위해서는 실리를 챙겨야 합니다.'
4. **[Unilateral/사이버·전자전 교훈] 하이브리드전(사이버 공격+정규군 결합) 대응 국방 교리 전면 개정**
   - **설명**: 러시아가 조지아 전산망을 마비시킨 DDoS 분산서비스거부 공격을 심층 분석하여 국가 핵심 인프라 방호 사령부를 신설합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-600000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `+10`
     - `event_flags`: `["flag_hybrid_warfare_doctrine"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '현대전은 미사일보다 키보드가 먼저 국가 기간망을 마비시킵니다. 사이버 총력 방어태세를 갖춰야 합니다.'

---

## 5. 제4막: 신세계질서와 최종 결산 (Crucible of Hegemony & Final Settlement / 2008.09–2009.12 / Turns 105–120)

### 5.1 [Turn 105 / 2008년 9월] 리먼 브라더스 파산과 글로벌 금융위기 대폭발

```
ID: event_2008_09_lehman_brothers_collapse
분류: 경제 / 금융 (초대형 위기)
트리거: year == 2008, month == 9, target_country == null
선행 플래그: 없음 (역사상 최대 경제 충격)
후속 플래그: flag_great_recession_active, flag_fed_currency_swap, flag_keynesian_fiscal_stimulus
```

#### 역사적 배경
2008년 9월 15일 새벽, 158년 역사를 자랑하던 미국 4대 투자은행 리먼 브라더스(Lehman Brothers)가 6,130억 달러(약 700조 원)의 부채를 감당하지 못하고 파산 보호를 신청했다. 미 재무부와 연준이 구제금융을 거부하자 글로벌 단기 자금시장은 순식간에 동결되었다. AIG, 메릴린치가 연쇄 붕괴 위기에 처하고 전 세계 증시가 반토막 났으며, 신용 경색은 실물 경제로 번져 1930년대 이래 최악의 '대침체(Great Recession)'를 촉발했다.

#### 선택지 매트릭스

1. **[Hawkish/미 연준 직통] 한미 통화스왑(Currency Swap) 300억 달러 긴급 체결 및 외환 방어**
   - **설명**: 원/달러 환율이 1,500원을 돌파하는 패닉을 진정시키기 위해 워싱턴과 백악관 라인을 가동해 무제한/한도형 통화스왑 계약을 성사시킵니다.
   - **예상 영향**: 환율 급등을 꺾고 국가 부도 위험지표(CDS 프리미엄)를 안정시키지만, 미국의 금융 정책 기조에 종속됩니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+6`
     - `money_delta`: `-1500000000.0` (-15억 USD)
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_fed_currency_swap"]`
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '외환 방파제가 무너지면 1997년의 악몽이 재현됩니다. 워싱턴 직통 달러 파이프라인만이 유일한 생명줄입니다.'
   - **대체역사 전개**: `flag_fed_currency_swap = true`. 외환위기 재발 위험 원천 차단.

2. **[Pragmatic/케인즈식 뉴딜] 초대형 슈퍼 추경 편성 및 녹색성장·SOC 인프라 경기 부양**
   - **설명**: 국채를 대규모 발행하여 총 GDP의 5%에 달하는 재정 지출을 집행, 중소기업 유동성을 지원하고 4대강/고속철도 등 대형 토목·녹색 인프라를 착공합니다.
   - **예상 영향**: 경기 침체 속에서도 플러스 성장을 방어하고 일자리를 보존하나, 국가 채무 비율이 급상승합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-4000000000.0` (-40억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `-3`
     - `event_flags`: `["flag_keynesian_fiscal_stimulus"]`
   - **장관 논평 (`minister_quip`)**: 기획예산처 장관: '불황의 골이 깊을 때는 국가가 돈을 풀어 유효수요를 창출해야 합니다. 미래 인프라에 아낌없이 투자해야 합니다.'
   - **대체역사 전개**: `flag_keynesian_fiscal_stimulus = true`. 차기 턴 GDP 성장률 방어 버프.

3. **[Moderate/다자공조] 아시아 치앙마이 이니셔티브(CMI) 다자화 및 한·중·일 통화 협력**
   - **설명**: 서방 금융에만 기대지 않고 한·중·일 및 아세안 간 역내 외환 유동성 공급망을 다자간 조약 체계로 격상합니다.
   - **예상 영향**: 아시아 금융 안전망의 자립도를 높이고 중국과의 통화스왑을 확대하지만, 단기 달러 결제 부족 해결에는 시간이 걸립니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-1000000000.0` (-10억 USD)
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_cmi_multilateralization"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '서방 금융 중심의 브레턴우즈 체제가 흔들리고 있습니다. 아시아 국가들이 뭉쳐 독자적 금융 방파제를 쌓아야 합니다.'
   - **대체역사 전개**: CMI 다자화 기금 출범, 위안화 국제화 초기 파트너 지위 확보.

4. **[Unilateral/시장 구조조정] 부실 한계기업 및 저축은행 즉각 정리와 건전성 개혁**
   - **설명**: 공적자금 투입을 통한 연명 치료를 거부하고, 뼈를 깎는 구조조정으로 부실 건설사, 저축은행을 퇴출시켜 시장 체질을 쇄신합니다.
   - **예상 영향**: 단기 실업률 폭등과 사회적 고통이 수반되나, 향후 부실 채권 누적으로 인한 장기 침체를 예방합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-12` (대규모 파업 및 시위)
     - `money_delta`: `+2000000000.0` (+20억 USD 구제금융 절감)
     - `political_power_delta`: `-20`
     - `military_readiness_delta`: `-5`
     - `event_flags`: `["flag_hard_market_restructuring"]`
   - **장관 논평 (`minister_quip`)**: 한국은행 총재: '부실 썩은 살을 도려내지 않고 미봉책으로 덮으면 일본식 잃어버린 20년의 늪에 빠질 뿐입니다.'
   - **대체역사 전개**: 국가 경제 체질 클린화, 지지율 폭락 리스크.

### 5.2 [Turn 107 / 2008년 11월] 워싱턴 G20 정상회의 출범과 세계 거버넌스 재편

```
ID: event_2008_11_g20_summit_emergence
분류: 외교 / 경제
트리거: year == 2008, month == 11, target_country == null
선행 플래그: event_2008_09_lehman_brothers_collapse 발동 이후
후속 플래그: flag_g20_chair_bid, flag_bretton_woods_ii_governance
```

#### 역사적 배경
2008년 11월 15일, 조지 W. 부시 미국 대통령의 소집으로 미국 워싱턴 국립건축박물관에서 사상 최초의 **G20 정상회의(G20 Leaders Summit)**가 개최되었다. 기존 서방 선진국 클럽이었던 G7만으로는 전 세계 금융위기를 수습할 수 없다는 현실을 인정하고, 한국, 중국, 인도, 브라질 등 신흥 경제국들이 세계 최상위 의사결정 기구의 정식 일원으로 승격된 역사적 전환점이었다.

#### 선택지 매트릭스

1. **[Moderate/다자주의 주도] 차기 G20 정상회의 유치 선언 및 신흥국-선진국 가교 외교**
   - **설명**: 대한민국(또는 자국)이 차기 G20 의장국을 수임하겠다고 전격 제안하여 글로벌 거버넌스 룰 메이커로 도약합니다.
   - **예상 영향**: 국가 브랜드 가치와 외교적 지평이 비약적으로 상승하며 개발도상국 지지와 선진국 신뢰를 동시에 확보합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+7`
     - `money_delta`: `-500000000.0` (-5억 USD, 외교 인프라 투자)
     - `political_power_delta`: `+25`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_g20_chair_bid"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '우리가 변방에서 중심 무대로 올라서는 순간입니다. 선진국과 신흥국을 잇는 가교가 되어 세계 질서를 설계해야 합니다.'
   - **대체역사 전개**: `flag_g20_chair_bid = true`. 2010년 서울 G20 정상회의 조기 확정.

2. **[Hawkish/보호무역 저지] 스탠드스틸(Standstill, 신규 무역장벽 도입 동결) 협약 강력 관철**
   - **설명**: 1930년대 스무트-홀리 관세법 같은 보호무역주의 회귀를 막기 위해 관세 인상 및 비관세 장벽 도입 금지 조항을 최종 성명에 관철합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `+1000000000.0` (+10억 USD, 수출 활로 확보)
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_g20_standstill_accord"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '보호무역주의의 빗장이 걸리면 수출 주도 국가의 숨통이 끊어집니다. 관세 장벽 동결을 최우선 사수해야 합니다.'
   - **대체역사 전개**: 무역 수지 지표 회복 가속화.

3. **[Pragmatic/IMF 개혁 연대] 신흥국 지분(Quota) 확대 요구 및 브릭스(BRICs)와의 연대**
   - **설명**: 서유럽 중심의 IMF/세계은행 지배구조를 비판하고 아시아·남미 신흥국의 투표권 확대를 조건으로 재원 확충에 동의합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-800000000.0` (-8억 USD)
     - `political_power_delta`: `+18`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_imf_quota_reform_bloc"]`
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '서방의 위기를 수습하기 위해 우리 돈을 투입하는 만큼, IMF 의결권 구조를 근본적으로 뜯어고쳐야 합니다.'
   - **대체역사 전개**: 신흥국 진영 내 외교적 위상 급상승.

4. **[Unilateral/자국 금융보호주의] 역외 헤지펀드 및 외국인 단기 투기자본(핫머니) 과세안 독자 도입**
   - **설명**: 다자간 합의를 기다리지 않고 자국 금융시장을 지키기 위해 외환건전성부담금(한국형 토빈세)을 즉시 입법화합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `+1500000000.0` (+15억 USD)
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_macroprudential_levy"]`
   - **장관 논평 (`minister_quip`)**: 한국은행 총재: '국경을 넘나드는 투기적 핫머니에 고삐를 죄지 않으면 우리 외환시장은 영원히 투기꾼의 놀이터로 남을 것입니다.'
   - **대체역사 전개**: 월가 투자은행들의 반발로 해외 차관 도입 금리 일시 상승.

---

### 5.3 [Turn 109 / 2009년 1월] 버락 오바마 미 행정부 출범과 글로벌 외교 '리셋(Reset)'

```
ID: event_2009_01_obama_presidency_reset
분류: 정치 / 외교
트리거: year == 2009, month == 1, target_country == null
선행 플래그: 없음
후속 플래그: flag_obama_smart_power, flag_strategic_patience, flag_prague_nuclear_free_vision
```

#### 역사적 배경
2009년 1월 20일, 미국 역사상 최초의 아프리카계 대통령 버락 오바마가 제44대 대통령으로 취임했다. 오바마는 취임사에서 부시 행정부의 일방주의와 결별하고 "내민 손을 맞잡겠다"는 스마트 파워(Smart Power)와 다자주의 외교를 선언했다. 러시아와의 외교관계 리셋, 이란·쿠바와의 대화 모색, 4월 프라하 연설에서의 "핵무기 없는 세계" 비전 제시 등 전 세계 외교안보 지형에 거대한 패러다임 전환이 일어났다.

#### 선택지 매트릭스

1. **[Moderate/다자주의 동맹] '스마트 파워' 기조 적극 호응 및 아프간 평화재건 지방재건팀(PRT) 파견**
   - **설명**: 오바마의 새로운 아프가니스탄 전략에 발맞추어 비전투 민간 중심의 차리카 재건팀(PRT)과 경비 병력을 파견합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-600000000.0`
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `+3`
     - `event_flags`: `["flag_afghan_prt_deployment"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '신임 미 행정부와의 첫 단추는 스마트 파워에 대한 공조입니다. 비전투 재건팀 파견이 가장 현명한 카드입니다.'
   - **대체역사 전개**: 백악관과의 최상급 유대 관계 형성.

2. **[Pragmatic/기후·신에너지 공조] 그린 뉴딜 정책 연대 및 2차전지·전기차 대미 수출 동맹**
   - **설명**: 오바마의 친환경 에너지 전환 경기부양책(ARRA)에 편승하여 자국 배터리, 태양광 패널의 미국 공장 증설을 전폭 지원합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `+2000000000.0` (+20억 USD)
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_green_new_deal_alliance"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '오바마의 그린 뉴딜 예산은 우리 2차전지와 친환경 기업들에게 수십조 원의 북미 시장을 열어줄 것입니다.'
   - **대체역사 전개**: 차세대 클린테크 Tier 3 연구 진척도 +30%.

3. **[Hawkish/대북 억지 견지] 오바마의 '전략적 인내(Strategic Patience)'를 유도하여 대북 압박 공조 유지**
   - **설명**: 북한의 무조건적 대화 제스처에 속지 않도록 설득하고, 완전하고 검증 가능하며 불가역적인 비핵화(CVID) 원칙을 대미 공조의 중심에 둡니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-2`
     - `money_delta`: `-300000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `+7`
     - `event_flags`: `["flag_strategic_patience_alignment"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '오바마 행정부의 유화적 이상주의가 평양의 오판을 부르지 않도록 한미 억지력의 원칙을 확고히 각인시켜야 합니다.'
   - **대체역사 전개**: 대북 안보 포위망 완성.

4. **[Unilateral/자주적 평화 주도] 북미 직접 대화 중재자 자임 및 남북정상회담 조기 타진**
   - **설명**: 오바마의 대화 의지를 지렛대 삼아 평양과 워싱턴 사이의 특사 외교를 주도하고 한반도 평화협정 협상을 주도적으로 발의합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+6`
     - `money_delta`: `-400000000.0`
     - `political_power_delta`: `+18`
     - `military_readiness_delta`: `-3`
     - `event_flags`: `["flag_independent_peace_mediator"]`
   - **장관 논평 (`minister_quip`)**: 통일부 장관: '워싱턴의 정권 교체는 평화 프로세스를 재가동할 결정적 기회입니다. 우리가 운전대를 잡아야 합니다.'
   - **대체역사 전개**: 독자적 평화 프로세스 개시, 코리아 디스카운트 해소.

---

### 5.4 [Turn 112 / 2009년 4월] H1N1 신종플루 대유행과 글로벌 보건안보 비상사태

```
ID: event_2009_04_h1n1_swine_flu_pandemic
분류: 사회 / 보건안보
트리거: year == 2009, month == 4, target_country == null
선행 플래그: 없음
후속 플래그: flag_h1n1_vaccine_self_sufficiency, flag_pandemic_containment_master
```

#### 역사적 배경
2009년 4월, 멕시코와 미국 캘리포니아에서 시작된 인플루엔자 A형 H1N1(신종플루) 바이러스가 전 세계로 폭발적으로 확산되었다. 세계보건기구(WHO)는 6월 11일, 1968년 홍콩독감 이후 41년 만에 인플루엔자 최고 경보 단계인 '판데믹(Pandemic, 대유행)'을 공식 선언했다. 항바이러스제 타미플루(Tamiflu) 확보 쟁탈전과 백신 접종 우선순위를 둘러싸고 각국 정부의 위기관리 능력이 시험대에 올랐다.

#### 선택지 매트릭스

1. **[Pragmatic/백신 국산화] 타미플루 강제실시권 검토 및 국내 백신 완제 공장 24시간 풀가동**
   - **설명**: 다국적 제약사의 특허 독점을 압박하며 국내 제약사(녹십자 등)에 원액 생산을 독려해 백신 자급률 100%를 달성합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+6`
     - `money_delta`: `-600000000.0`
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_h1n1_vaccine_self_sufficiency"]`
   - **장관 논평 (`minister_quip`)**: 보건복지부 장관: '국경이 봉쇄될 때 우리를 지켜주는 것은 자체 백신 생산 공장뿐입니다. 바이오 주권을 확립해야 합니다.'
   - **대체역사 전개**: `flag_h1n1_vaccine_self_sufficiency = true`. 국가 보건 인프라 영구 버프.

2. **[Moderate/국제배분 공조] WHO 글로벌 백신 기여 및 개도국 항바이러스제 무상 공여**
   - **설명**: 자국 물량을 확보함과 동시에 동남아 및 아프리카 이웃국들에 신속 진단 키트와 항바이러스제를 무상 지원합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-300000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_global_health_humanitarian"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '바이러스는 여권을 보지 않습니다. 주변국의 방역 구멍을 메워주는 것이 곧 자국 방역의 완성입니다.'

3. **[Hawkish/고강도 거리두기] 전국 학교 휴교령 및 대중 집회 전면 금지, 군 의료인력 차출**
   - **설명**: 전염 확산을 초기에 틀어막기 위해 엄격한 사회적 거리두기를 강제하고 군 야전병원과 의무병을 민간에 전면 투입합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3` (자영업 반발)
     - `money_delta`: `-800000000.0`
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `-5`
     - `event_flags`: `["flag_draconian_lockdown_protocol"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '보건 위기 또한 전면전의 일종입니다. 군 가용 의료자원을 총동원해 방역 방어선을 사수하겠습니다.'

4. **[Unilateral/시장 자율방역] 거점 병원 중심 치료 및 일상 경제 유지**
   - **설명**: 계절독감 수준의 치명률로 판단하여 과도한 국가 통제를 지양하고 고위험군 위주의 표적 치료로 경제 충격을 최소화합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-5` (공포 확산)
     - `money_delta`: `+200000000.0`
     - `political_power_delta`: `-8`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_targeted_flu_management"]`
   - **장관 논평 (`minister_quip`)**: 기획예산처 장관: '과도한 공포 마케팅으로 경제 활동을 멈출 수는 없습니다. 통제된 위험 속에서 일상을 유지해야 합니다.'

---

### 5.5 [Turn 113 / 2009년 5월] 북한 제2차 핵실험과 UN 안보리 1874호 전면 제재

```
ID: event_2009_05_dprk_second_nuclear_test
분류: 군사 / 외교
트리거: year == 2009, month == 5, target_country == null
선행 플래그: 없음
후속 플래그: flag_psi_full_accession, flag_dprk_complete_sanctions
```

#### 역사적 배경
2009년 5월 25일, 북한은 오바마 행정부의 유화 제스처를 비웃듯 풍계리에서 폭발력이 대폭 증강된(2~4kt급) 제2차 지하 핵실험을 단행했다. 이어 단거리 미사일들을 연쇄 발사하며 핵보유국 지위를 기정사실화하려 시도했다. 이에 반발한 유엔 안보리는 6월 12일, 화물 검색 강화와 금융 제재를 명문화한 **결의 1874호**를 상임이사국 전원(중국, 러시아 포함) 일치로 채택했다.

#### 선택지 매트릭스

1. **[Hawkish/PSI 전면참여] 대량살상무기 확산방지구상(PSI) 전면 정식 가입 및 대북 해상 차단**
   - **설명**: 그동안 북한의 반발을 의식해 유보해 온 PSI에 전면 가입하고, 의심 선박에 대한 영해 내 검문검색을 단호히 집행합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3` (국지 충돌 위협)
     - `money_delta`: `-500000000.0`
     - `political_power_delta`: `+15`
     - `military_readiness_delta`: `+12`
     - `event_flags`: `["flag_psi_full_accession"]`
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '핵을 머리에 이고 살 수는 없습니다. 공해상 대량살상무기 운송을 물리적으로 봉쇄해야 합니다.'
   - **대체역사 전개**: `flag_psi_full_accession = true`. 서방 동맹국들의 절대적 지지 획득.

2. **[Moderate/중국 지렛대] 대중 외교 총력전을 통한 유엔 제재 1874호 엄격 집행 견인**
   - **설명**: 북한의 생명줄을 쥔 베이징을 설득하여 대북 원유 공급 및 단둥 국경 밀무역 단속에 중국 당국이 실질적으로 동참하도록 유도합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `-200000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `+3`
     - `event_flags`: `["flag_china_leverage_sanctions"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '유엔 제재 1874호의 성공 열쇠는 베이징의 손에 있습니다. 중국을 움직여 북한의 돈줄과 기름줄을 쥐어야 합니다.'

3. **[Pragmatic/방산 수출 기회] 북핵 위협을 계기로 차세대 K-방산(K-9, T-50) 글로벌 수출 가속**
   - **설명**: 동북아의 고조된 안보 위기 속에서 입증된 자국 무기체계의 신뢰성을 무기로 동유럽, 중동, 동남아 방산 시장을 적극 공략합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `+1800000000.0` (+18억 USD)
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `+6`
     - `event_flags`: `["flag_defense_export_surge"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '안보 위기 속에서도 자국 명품 무기체계의 신뢰도를 입증해 대규모 방산 수주로 국익을 창출하겠습니다.'

4. **[Unilateral/한국형 3축 체계] 킬체인·한국형 미사일방어(KAMD)·대량응징보복(KMPR) 구축 공식화**
   - **설명**: 미국의 전술핵 재배치에 기대지 않고, 현무 탄도미사일과 사거리 1,500km급 순항미사일을 독자 개발하는 독자적 3축 타격체계를 출범시킵니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-2000000000.0`
     - `political_power_delta`: `+20`
     - `military_readiness_delta`: `+18`
     - `event_flags`: `["flag_triad_defense_doctrine"]`
   - **장관 논평 (`minister_quip`)**: 국가안보보좌관: '적의 미사일 발사 버튼을 누르기 전에 발사대를 분쇄하고 지휘부를 응징하는 3축 체계만이 영구적 억제력입니다.'

---

### 5.6 [Turn 114 / 2009년 6월] 제1차 브릭스(BRICs) 정상회의와 탈달러 신흥국 블록화

```
ID: event_2009_06_brics_first_summit
분류: 외교 / 경제
트리거: year == 2009, month == 6, target_country == null
선행 플래그: 없음
후속 플래그: flag_multipolar_currency_system, flag_brics_alignment
```

#### 역사적 배경
2009년 6월 16일, 러시아 예카테린부르크에서 브라질, 러시아, 인도, 중국 4개국 정상이 모여 제1차 브릭스(BRICs) 공식 정상회의를 개최했다. 전 세계 인구의 42%, 영토의 26%를 차지하는 이 거인들은 서방 금융위기로 흔들리는 달러 중심의 단일 기축통화 체제를 비판하고, 다극화된 국제 통화 체제와 신흥국 중심의 새로운 경제 질서를 건설하겠다고 선언했다.

#### 선택지 매트릭스

1. **[Pragmatic/신흥국 브릿지] 브릭스 국가들과의 통화스왑 및 자원 공동개발 파트너십 체결**
   - **설명**: 서방 진영에 속하면서도 브라질 철광석, 러시아 천연가스, 인도 IT 인재 풀을 선점하기 위한 '자원-기술 상호교환' 협정을 맺습니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `+1500000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_brics_pragmatic_bridge"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '서방과 신흥국의 중간에서 실리 자원을 확보해야 합니다. 브릭스는 미래 20년의 최대 원자재 공급처입니다.'
2. **[Hawkish/G7 결속] 브릭스의 탈달러 블록화 경계 및 서방 자유무역 규범 수호 연대**
   - **설명**: 권위주의 국가들이 주도하는 대안 금융 블록에 반대 입장을 표명하고 OECD 및 G7과의 규범적 결속을 공고히 합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-300000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_g7_western_solidarity"]`
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '자유무역과 시장경제라는 보편 가치를 공유하는 서방 동맹과의 결속이 국가 번영의 근본 뿌리입니다.'
3. **[Moderate/통화 다변화] 외환보유액 내 위안화·유로화 비중 점진적 확대**
   - **설명**: 단일 달러 의존 리스크를 줄이기 위해 외환보유고 포트폴리오를 다변화하여 환율 변동성 완충지대를 만듭니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `0.0`
     - `political_power_delta`: `+6`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_multicurrency_reserve_strategy"]`
   - **장관 논평 (`minister_quip`)**: 한국은행 총재: '한 바구니에 모든 달러를 담아서는 안 됩니다. 유로화와 위안화로 분산해 통화 충격을 완충해야 합니다.'
4. **[Unilateral/자원 주권] 해외 핵심 광산 지분 인수 및 자주개발률 30% 목표 달성**
   - **설명**: 자원 민족주의 파고에 대비해 리튬, 희토류, 유전 광구를 국부펀드로 직접 인수합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-2500000000.0`
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `+4`
     - `event_flags`: `["flag_resource_sovereignty_pursuit"]`
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '환율 전쟁의 끝은 결국 실물 광물과 에너지를 쥔 자가 승리합니다. 광산 지분을 사들여야 합니다.'

---

### 5.7 [Turn 119 / 2009년 11월] 두바이 쇼크와 그리스 국가신용등급 강등 (남유럽 재정위기 서막)

```
ID: event_2009_11_dubai_shock_and_greek_debt_crisis
분류: 경제 / 금융
트리거: year == 2009, month == 11, target_country == null
선행 플래그: 없음
후속 플래그: flag_eurozone_sovereign_debt_crisis, flag_fiscal_austerity_mastery
```

#### 역사적 배경
2009년 11월 25일, 중동 금융과 관광의 허브로 불리던 두바이 최대 국영기업 두바이월드(Dubai World)가 590억 달러에 달하는 채무 상환 유예(모라토리엄)를 선언했다. 곧이어 12월 8일, 국제신용평가사 피치(Fitch)가 그리스의 국가신용등급을 A-에서 BBB+로 전격 강등하고 은폐되었던 막대한 재정적자가 폭로되면서, 민간 금융위기가 유로존 정부들의 **국가 재정위기(Sovereign Debt Crisis)**로 번지는 서막이 올랐다.

#### 선택지 매트릭스

1. **[Pragmatic/남유럽 익스포저 차단] 유럽계 채권 보유분 조기 회수 및 손실 차단**
   - **설명**: PIGS(포르투갈, 아일랜드, 그리스, 스페인) 국채 및 금융채에 대한 자국 금융기관의 투자를 전면 회수하고 위험자산 충당금을 적립합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+4`
     - `money_delta`: `+500000000.0`
     - `political_power_delta`: `+8`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_euro_exposure_cutoff"]`
   - **장관 논평 (`minister_quip`)**: 금융감독위원장: '남유럽의 재정 불길이 번지기 전에 채권을 전량 회수하여 국내 금융권의 익스포저를 차단해야 합니다.'
2. **[Moderate/글로벌 재정공조] G20 및 IMF를 통한 긴급 유동성 지원 펀드 조성 참여**
   - **설명**: 유로존 붕괴가 초래할 2차 대공황을 막기 위해 IMF 특별인출권(SDR) 확충과 남유럽 구제금융 펀드에 출자합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+2`
     - `money_delta`: `-800000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_imf_euro_stabilization_fund"]`
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '유로존이 흔들리면 세계 무역이 동반 침체됩니다. IMF를 통한 다자간 안정화 펀드에 기여해야 합니다.'
3. **[Hawkish/건설 역발상 수주] 두바이 쇼크를 틈탄 부실 해외 메가 프로젝트 헐값 인수**
   - **설명**: 자금난에 빠진 중동의 랜드마크 건설 사업과 항만 운영권을 헐값에 매입해 장기 고수익 자산으로 편입합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-2`
     - `money_delta`: `-1500000000.0`
     - `political_power_delta`: `+5`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_dubai_distressed_asset_acquisition"]`
   - **장관 논평 (`minister_quip`)**: 건설교통부 장관: '위기는 곧 기회입니다. 중동 국부펀드가 자금난에 처했을 때 핵심 항만과 랜드마크 자산을 인수해야 합니다.'
4. **[Unilateral/국가 재정준칙 법제화] 국가채무비율 40% 상한제 도입 및 긴축 예산 편성**
   - **설명**: 그리스의 방만한 복지 포퓰리즘을 반면교사로 삼아 국가재정법에 엄격한 재정준칙을 신설합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-5` (복지 축소 반발)
     - `money_delta`: `+1200000000.0`
     - `political_power_delta`: `+10`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_fiscal_rule_40_percent"]`
   - **장관 논평 (`minister_quip`)**: 기획예산처 장관: '그리스의 몰락은 방만한 재정의 종착역을 보여줍니다. 국가채무 비율 40% 법제화로 재정 방파제를 세워야 합니다.'

---

### 5.8 [Turn 120 / 2009년 12월] 코펜하겐 기후변화협약 총회(COP15)와 포스트 교토 대격돌

```
ID: event_2009_12_copenhagen_cop15_accord
분류: 환경 / 외교
트리거: year == 2009, month == 12, target_country == null
선행 플래그: 없음
후속 플래그: flag_green_growth_pioneer, flag_carbon_border_tax_ready
```

#### 역사적 배경
2009년 12월 7일부터 18일까지 덴마크 코펜하겐에서 115개국 정상들이 참석한 가운데 제15차 기후변화협약 당사국총회(COP15)가 열렸다. 2012년 만료되는 교토의정서를 대체할 법적 구속력 있는 신기후체제 합의를 목표로 했으나, "역사적 배출 책임이 있는 선진국이 먼저 감축하라"는 중국·인도 등 개도국과 "신흥 배출국도 의무를 져야 한다"는 미국의 충돌로 결렬 위기에 처했다. 결국 구속력 없는 정치적 선언인 '코펜하겐 협정'에 그쳤으나, 향후 10년의 녹색 기술 패권 경쟁을 알렸다.

#### 선택지 매트릭스

1. **[Moderate/녹색 선도국] 자발적 온실가스 30% 감축 목표 발표 및 글로벌 녹색성장연구소(GGGI) 창설**
   - **설명**: 선진국과 개도국의 갈등 사이에서 비부속서 I 국가(개도국) 최초로 2020년 배출전망치 대비 30% 감축을 공약하고 국제기구 설립을 주도합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+5`
     - `money_delta`: `-800000000.0`
     - `political_power_delta`: `+25`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_green_growth_pioneer"]`
   - **장관 논평 (`minister_quip`)**: 환경부 장관: '선진국과 개도국이 팽팽히 맞설 때, 자발적 감축과 국제기구 설립으로 글로벌 기후 리더십을 장악해야 합니다.'
   - **대체역사 전개**: 글로벌 기후 외교의 리더국 지위 확보.

2. **[Pragmatic/신재생 산업화] 탄소배출권 거래제(ETS) 도입 및 2차전지·풍력 R&D 세제 지원**
   - **설명**: 기후 협약을 산업 재편의 계기로 삼아 탄소 시장을 개설하고 배터리·스마트그리드 산업에 국책 펀드를 집중 투자합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+3`
     - `money_delta`: `-1200000000.0`
     - `political_power_delta`: `+12`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_carbon_trading_pioneer"]`
   - **장관 논평 (`minister_quip`)**: 산업자원부 장관: '기후 규제는 산업의 위기가 아니라 배터리와 스마트그리드로 세계 시장을 제패할 신산업 기회입니다.'

3. **[Hawkish/제조업 보호] 개도국 무임승차 규탄 및 제조업 탄소 감축 의무 수용 유보**
   - **설명**: 철강, 석유화학, 자동차 등 자국 주력 제조업의 가격 경쟁력을 사수하기 위해 구속력 있는 감축 목표 제출을 거부합니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `-3`
     - `money_delta`: `+1500000000.0` (+15억 USD, 산업 비용 절감)
     - `political_power_delta`: `-10`
     - `military_readiness_delta`: `0`
     - `event_flags`: `["flag_industrial_carbon_shelter"]`
   - **장관 논평 (`minister_quip`)**: 기획예산처 장관: '자국 제조업이 원가 경쟁력을 잃으면 국가 기반이 무너집니다. 무리한 감축안에 섣불리 도장을 찍을 수 없습니다.'

4. **[Unilateral/원전 르네상스] 탄소 제로 원자력 발전소 대거 증설 및 아랍에미리트(UAE) 원전 수출 계약**
   - **설명**: 기후 위기의 유일한 현실적 대안으로 3세대 한국형 원전(APR1400)을 채택하고 사상 최대 규모의 해외 원전 수출을 성사시킵니다.
   - **수치 보정 (`state_modifiers`)**:
     - `stability_delta`: `+6`
     - `money_delta`: `+4000000000.0` (+40억 USD 수주 대박)
     - `political_power_delta`: `+20`
     - `military_readiness_delta`: `+2`
     - `event_flags`: `["flag_uae_nuclear_contract_won"]`
   - **장관 논평 (`minister_quip`)**: 과학기술부 장관: '기후 위기의 해법이자 차세대 수출 효자는 한국형 원전입니다. 중동 사막에 우리 원전을 우뚝 세우겠습니다.'

---

### 5.9 [Turn 120 / 2009년 12월] [최종 엔드게임] 밀레니엄 10년의 총결산 (Grand Finale)

```
ID: event_2009_12_turn_120_grand_finale
분류: 정치 / 총결산
트리거: year == 2009, month == 12, turn == 120, target_country == null
선행 플래그: 없음 (120턴 완결 필수 이벤트)
후속 플래그: flag_game_completed
```

#### 역사적 배경
2000년 1월 1일 자정의 Y2K 공포에서 시작된 21세기의 첫 10년이 마침내 2009년 12월 31일로 막을 내렸다. 9·11 테러, 이라크 전쟁, 북한의 핵실험, 미국발 글로벌 금융위기, 중국의 폭발적 부상, 판데믹과 기후 위기까지 인류사는 격동의 파도를 넘었다. 플레이어가 이끈 국가는 10년간의 수많은 결단과 희생, 승리를 거쳐 새로운 2010년대를 맞이한다.

#### 선택지 매트릭스 (플레이어 10년 통치 철학 최종 선언)

1. **[글로벌 번영의 중심] "세계 경제를 이끄는 개방형 기술 선진 강국으로의 도약"**
   - **설명**: 지난 10년간 다져온 IT 인프라, 첨단 제조업, 금융 건전성을 바탕으로 세계 무역의 선도국으로 영구 번영을 선언합니다.
   - **평가 초점**: GDP 성장 배율, 무역 수지 흑자, Tier 3 이상 기술 해금 여부.
   - **장관 논평 (`minister_quip`)**: 재정경제부 장관: '10년간의 헌신과 구조개혁으로 우리는 세계 10대 경제 대국으로 우뚝 섰습니다.'
2. **[철통의 안보 패권] "자주국방과 첨단 군사력으로 완성한 불멸의 자주평화"**
   - **설명**: 외풍에 흔들리지 않는 독자 타격체계와 강력한 방위산업, 동맹의 다변화를 통해 침략 불가능한 강대국 지위를 확립합니다.
   - **평가 초점**: 군사 준비태세, 육해공 전력 총량, 전승 기록.
   - **장관 논평 (`minister_quip`)**: 국방부 장관: '단 한 치의 영토와 영해도 침탈당하지 않는 불패의 강군을 완성했습니다.'
3. **[사회통합과 복지국가] "국민 모두가 안심하는 민주주의와 사회적 안전망의 완성"**
   - **설명**: 양극화와 위기 속에서도 국민적 단합과 높은 안정도를 수호하며 전 세계가 부러워하는 복지 선진 민주주의를 실현합니다.
   - **평가 초점**: 평균 국가 안정도(80% 이상), 국민 지지율, 빈곤율 감소.
   - **장관 논평 (`minister_quip`)**: 행정자치부 장관: '위기 속에서도 국민을 지켜낸 튼튼한 복지와 민주주의가 국가의 진정한 품격입니다.'
4. **[글로벌 외교의 중재자] "동서양과 선진·신흥국을 잇는 피스메이커(Peacemaker)"**
   - **설명**: 강대국 패권 충돌의 틈바구니에서 뛰어난 다자외교와 중재력으로 세계 평화의 균형추 역할을 완수합니다.
   - **평가 초점**: 양자 외교 관계도 총합, 국제 조약 체결 건수, G20 주도권.
   - **장관 논평 (`minister_quip`)**: 외교통상부 장관: '동서양을 잇는 중재자로서 인류 번영과 평화의 나침반이 되었습니다.'

---

## 6. 주요 10개국별 관점 및 전략적 포지셔닝 매트릭스 (Cross-National Matrix)

| 국가 (ID) | 2003~2005 (제2막) 주요 과제 | 2006~2008 (제3막) 주요 과제 | 2008~2009 (제4막) 주요 과제 |
| :--- | :--- | :--- | :--- |
| **대한민국 (KOR)** | 이라크 파병(자이툰), SARS 극복, 2004 탄핵 정국 및 정국 수습 | 북한 1차 핵실험 대응, 2차 남북정상회담, 서브프라임 모기지 방어선 구축 | 리먼 브라더스 외환위기 방어, 한미 통화스왑, G20 정상회의 유치, 녹색성장 |
| **미국 (USA)** | 이라크 침공 및 대테러 게릴라전 수렁, 부시 재선, 애국법 집행 | 북핵 6자회담 조율, 주택 버블 붕괴, 베어스턴스 구제금융 | 리먼 브라더스 파산, TARP 구제금융, 오바마 당선 및 스마트 파워 외교 |
| **중국 (CHN)** | SARS 은폐 위기 수습, 화평굴기 선언, 반분열국가법 통과 | 연 10%대 초고속 경제성장, 쓰촨성 대지진 수습, 베이징 올림픽 대성공 | 4조 위안 경기부양책 집행, G2 지위 확립, 브릭스 정상회의 주도, 코펜하겐 대치 |
| **러시아 (RUS)** | 베슬란 인질극, 올리가르히(유코스) 해체, 푸틴 권력 중앙집권화 | 뮌헨 안보연설(나토 비판), 고유가 에너지 호황, 조지아 5일 전쟁 승리 | 메드베데프-푸틴 탠덤 체제, 금융위기 루블화 방어, 미·러 리셋 수용 |
| **일본 (JPN)** | 고이즈미 총리 방북(일북선언), 자위대 이라크 파병(평화헌법 재해석) | 아베 1기 내각 출범과 퇴진, 금융 완화, 인구 고령화 심화 | 민주당 하토야마 내각 정권교체, 리먼 엔고 충격, 탈관료 개혁 시도 |
| **독일 (DEU)** | 이라크전 반대(슈뢰더-시라크 축), 아젠다 2010 노동개혁 | 앙겔라 메르켈 집권, 유로존 경제 엔진 역할, 하르츠 IV 안착 | 글로벌 경기침체 극복을 위한 폐차보조금, 그리스 재정위기 긴축 요구 |
| **영국 (GBR)** | 블레어 총리의 대미 참전 동맹, 런던 7·7 테러 참사 | 노동당 블레어-브라운 권력 이양, 노던록 은행 뱅크런 사태 | 런던 G20 정상회의 주최, 글로벌 양적완화 공조 주도, 파운드화 급락 |
| **프랑스 (FRA)** | 드빌팽 총리의 UN 이라크 침공 반대 연설, EU 헌법 부결 | 니콜라 사르코지 대통령 당선, 러시아-조지아 전쟁 평화 중재 | G20 금융규제 강화 주도, 탄소세 도입 추진, 지중해 연합 구상 |
| **인도 (IND)** | 인도양 쓰나미 수습, 만모한 싱 총리 집권, IT 아웃소싱 급성장 | 미·인도 민간 원자력 협정 체결, 북핵 규탄, 뭄바이 연쇄 테러 참사 | 브릭스 정상회의 참가, 파키스탄 국경 군사 대비태세 격상, 인프라 확충 |
| **브라질 (BRA)** | 룰라 다 시우바 대통령 당선, '볼사 파밀리아' 빈곤 퇴치 정책 | 심해 거대 유전(프레사우) 발견, 에탄올 바이오연료 붐, 원자재 호황 | "신이 브라질인이다" 경제 호황 선언, 브릭스 창설 주도, 리우 올림픽 유치 |

---

## 7. 동적 나비효과 및 상태 플래그 의존성 그래프 (Butterfly Effect Dependency Graph)

```mermaid
flowchart TD
    subgraph Act2_Flags ["제2막 핵심 결정"]
        A[2003 이라크 전쟁] -->|전투병 대규모 파병| A1[flag_iraq_coalition_partner]
        A -->|파병 거부/인도적 지원| A2[flag_un_multilateral_adherence]
        B[2003 SARS 사태] -->|질본 독립/바이오 투자| B1[flag_bio_surveillance_network]
        C[2005 화평굴기] -->|친중 경협 올인| C1[flag_asia_economic_gravity]
    end

    subgraph Act3_Flags ["제3막 연쇄 반응"]
        D[2006 북한 1차 핵실험] -->|킬체인/확장억제| D1[flag_extended_deterrence_formalized]
        D -->|자체 핵무장 검토| D2[flag_nuclear_sovereignty_pursuit]
        E[2007 서브프라임 균열] -->|LTV/DTI 선제규제| E1[flag_macroprudential_buffers]
        E -->|규제완화/금리인하| E2[flag_liquidity_crisis_exposed]
        F[2008 리먼 브라더스 파산]
    end

    subgraph Act4_Flags ["제4막 수렴 및 클라이맥스"]
        G[2008 워싱턴 G20]
        H[2009 H1N1 신종플루]
        I[120턴 최종 결산 평가]
    end

    A1 -->|동맹 프리미엄| F
    A2 -->|외교 마찰| F
    B1 -->|방역비용 30% 절감| H
    E1 -->|금융위기 피해 50% 완충| F
    E2 -->|외환위기/국가부도 위험| F
    F -->|글로벌 다자협력 필요| G
    G --> I
    D1 --> I
    D2 -->|외교적 고립 vs 절대안보| I
    C1 -->|대중국 무역 흑자 극대화| I
```

---

## 8. Kotlin 엔진 및 JSON 데이터 매핑 명세 (Integration Spec)

본 블루프린트의 모든 시나리오는 Android Native Kotlin 엔진의 `TurnManager` 및 `data/events/events_2003_2009.json` 파일과 완벽히 호환되도록 설계되었다.

### 8.1 JSON 스키마 필드 매핑 규칙

```json
{
  "id": "event_2008_09_lehman_brothers_collapse",
  "title": "리먼 브라더스 파산과 글로벌 금융위기 대폭발",
  "description": "2008년 9월 15일 미국 4대 투자은행 리먼 브라더스가 파산하면서 월가발 신용 경색이 전 세계 실물 경제로 번졌습니다.",
  "category": "경제",
  "trigger": {
    "year": 2008,
    "month": 9,
    "target_country": null,
    "required_flags": [],
    "excluded_flags": []
  },
  "choices": [
    {
      "choice_id": "lehman_us_fed_currency_swap",
      "label": "한미 통화스왑 300억 달러 긴급 체결 및 외환 방어",
      "expected_impact": "원/달러 환율 폭등을 억제하고 금융 외환시장을 조기 안정시킵니다.",
      "minister_quip": "재정경제부 장관: '외환 방파제가 무너지면 1997년의 악몽이 재현됩니다. 워싱턴 직통 달러 파이프라인만이 유일한 생명줄입니다.'",
      "set_flags": ["flag_fed_currency_swap"],
      "state_modifiers": {
        "stability_delta": 6,
        "money_delta": -1500000000.0,
        "political_power_delta": 15,
        "military_readiness_delta": 0,
        "defcon_delta": 0,
        "tension_delta": -5.0,
        "casualty_count": 0,
        "event_flags": ["flag_fed_currency_swap"],
        "diplomacy_relation_delta": {
          "USA": 25
        },
        "resource_deltas": {
          "oil": 0.0,
          "steel": 0.0,
          "rare_earth": 0.0
        }
      }
    }
  ]
}
```

### 8.2 Kotlin Data Class 인터페이스 바인딩

```kotlin
package com.ironmillennium.core.engine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HistoricalScenario(
    val id: String,
    val title: String,
    val description: String,
    val category: String, // "군사", "외교", "경제", "정치", "사회", "환경"
    val trigger: ScenarioTrigger,
    val choices: List<ScenarioChoice>
)

@Serializable
data class ScenarioTrigger(
    val year: Int,
    val month: Int,
    @SerialName("target_country")
    val targetCountry: String? = null,
    @SerialName("required_flags")
    val requiredFlags: List<String> = emptyList(),
    @SerialName("excluded_flags")
    val excludedFlags: List<String> = emptyList()
)

@Serializable
data class ScenarioChoice(
    @SerialName("choice_id")
    val choiceId: String,
    val label: String,
    @SerialName("expected_impact")
    val expectedImpact: String,
    @SerialName("minister_quip")
    val ministerQuip: String? = null,
    @SerialName("set_flags")
    val setFlags: List<String> = emptyList(),
    @SerialName("state_modifiers")
    val stateModifiers: ScenarioStateModifiers
)

@Serializable
data class ScenarioStateModifiers(
    @SerialName("stability_delta")
    val stabilityDelta: Int = 0,
    @SerialName("money_delta")
    val moneyDelta: Double = 0.0,
    @SerialName("political_power_delta")
    val politicalPowerDelta: Int = 0,
    @SerialName("military_readiness_delta")
    val militaryReadinessDelta: Int = 0,
    @SerialName("defcon_delta")
    val defconDelta: Int = 0,
    @SerialName("tension_delta")
    val tensionDelta: Double = 0.0,
    @SerialName("casualty_count")
    val casualtyCount: Int = 0,
    @SerialName("event_flags")
    val eventFlags: List<String> = emptyList(),
    @SerialName("diplomacy_relation_delta")
    val diplomacyRelationDelta: Map<String, Int> = emptyMap(),
    @SerialName("resource_deltas")
    val resourceDeltas: Map<String, Double> = emptyMap()
)
```

---

## 9. 120턴 만기 통치 결산 및 역사적 칭호 산정 체계 (Ending Scoring Matrix)

120턴(2009년 12월)에 최종 도달한 플레이어는 아래 기준에 따라 3개 영역(경제, 군사, 국정/안정)에서 S/A/B/C/D/F 등급을 부여받고, 국가 상태에 따른 종합 칭호를 수여받는다.

### 9.1 영역별 평가 기준 (Grading Thresholds)

| 등급 | 경제 지표 (GDP 성장배율 & 국고) | 군사 지표 (준비태세 & 무기 티어) | 국정/안정 지표 (평균 지지율 & 안정도) |
| :---: | :--- | :--- | :--- |
| **S** | 초기 대비 GDP 2.5배 이상 & 국고 1,500억$ 이상 | 준비태세 90% 이상 & Tier 3 기술 3개 이상 완제 | 안정도 85% 이상 & 지지율 75% 이상 유지 |
| **A** | 초기 대비 GDP 1.8배 이상 & 국고 1,000억$ 이상 | 준비태세 80% 이상 & Tier 2 기술 전 분야 해금 | 안정도 70% 이상 & 지지율 60% 이상 유지 |
| **B** | 초기 대비 GDP 1.4배 이상 & 국고 500억$ 이상 | 준비태세 70% 이상 & 국방 현대화 준공 | 안정도 55% 이상 & 지지율 45% 이상 유지 |
| **C** | 초기 대비 GDP 1.1배 이상 & 국고 100억$ 이상 | 준비태세 60% 이상 (부분적 보급 결손) | 안정도 40% 이상 (산발적 파업 발생) |
| **D** | GDP 정체 및 국고 적자 진입 | 준비태세 45% 이하 (장비 노후화) | 안정도 25% 이상 (대규모 반정부 시위) |
| **F** | 국가 부도 또는 IMF 구제금융 신청 | 전투력 붕괴 또는 국토 피탈 | 정권 붕괴, 쿠데타 또는 계엄령 실패 |

### 9.2 종합 역사적 칭호 매핑 (Historical Titles)

1. **경제·외교 패권형**:
   - `위대한 번영의 설계자 (Architect of the Golden Decade)`: 경제 S등급 + 외교 관계도 총합 +250 이상
   - `폭풍우를 뚫고 나아간 실용주의자 (The Pragmatic Helmsman)`: 리먼 금융위기 무피해 극복 + G20 의장국 수임
2. **군사·안보 패권형**:
   - `강철의 규율을 세운 불패의 수호자 (Iron Guardian of Sovereign Peace)`: 군사 S등급 + 킬체인 및 독자 전력 완성
   - `동아시아의 비수를 거둔 평화의 사도 (Apostle of De-escalation)`: 북핵 위기 평화적 동결 + 남북 평화체제 정착
3. **위기 극복형**:
   - `위기를 기회로 바꾼 기적의 통치자 (Master of Crisis and Rebirth)`: SARS, 서브프라임, 판데믹 3대 위기 최적 방어
   - `생존을 관철한 중견국 외교의 달인 (Maverick of Balance of Power)`: 미·중 패권 충돌 속 국익 극대화 달성

---

> **결론**: 본 문서는 'Iron Millennium'의 120턴 서사를 관통하는 완결된 역사적 골격을 완성하며, 플레이어에게 역사의 거대한 소용돌이 속에서 주권과 국익을 수호하는 깊이 있는 선택의 무게를 선사한다.
