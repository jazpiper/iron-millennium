# Iron Millennium — 콘텐츠 제작 계획서 (Content Production Plan)

> **문서 성격**: 이벤트·이미지·사운드 콘텐츠의 **정본(canonical) 예산서이자 제작 매니페스트**. 다른 문서가 이벤트 개수·에셋 목록을 언급할 때는 이 문서를 참조한다.
> **연관 문서**: [GDD.md](./GDD.md) (4막 구조·국가 딜레마) · [DATA_SCHEMA.md](./DATA_SCHEMA.md) (이벤트 JSON 스키마) · [UI_UX_SPEC.md](./UI_UX_SPEC.md) (16:9 배너·Fallback·오디오 아키텍처) · [HISTORICAL_SCENARIOS_2003_2009.md](./HISTORICAL_SCENARIOS_2003_2009.md) (Act 2~4 시나리오 원안) · [PLAYER_EXPERIENCE.md](./PLAYER_EXPERIENCE.md) (민감성·플레이어 경험 가이드, 병행 작성 문서)
> **원천 데이터**: `data/events/events_2000_2002.json`, `assets/audio/sfx/*.wav`

---

## 0. 요약 (TL;DR)

| 항목 | 목표 | 현재 | 갭 |
| :--- | ---: | ---: | ---: |
| 사전 제작(pre-baked) 이벤트 총량 | **180** | JSON 14 / 기획 문서 25 | JSON 166 |
| ├ 고정 역사 이벤트 (Fixed Historical) | 60 | JSON 14 + 기획 25 = 39 | 신규 기획 21, JSON 46 |
| ├ 국가 고유 이벤트 (Nation-Unique, 국가당 6) | 60 | 0 | 60 |
| └ 조건부 범용 풀 (Conditional Generic) | 60 | 0 | 60 |
| 이벤트 고유 이미지 (16:9 WebP) | 런칭 최소 50 / 최종 ~130 | 0 (커버 아트 1장만 존재) | 전량 |
| 범용 Fallback 이미지 | 7 키 × 3 변형 = 21 | 0 | 21 |
| 사운드 에셋 | SFX 6 + 신규 24 = 30 | 6 | 24 |

핵심 원칙 3가지:
1. **이미지 없는 이벤트는 없다** — 모든 이벤트는 고유 이미지 → 범용 Fallback(7 키) → 프로시저럴 레이더 애니메이션 3단계 중 하나를 반드시 표시한다 ([UI_UX_SPEC.md §3.1](./UI_UX_SPEC.md)).
2. **런타임 생성 없음** — 이미지는 개발 단계에서 에이전트의 `image-generator`로 생성·큐레이션하고 APK에 번들한다. 디바이스 온보드 이미지 생성은 하지 않는다. 사운드도 `scripts/generate_procedural_sfx.py` 등으로 사전 렌더링한다.
3. **10개국 모두 "내 나라 이야기"가 있다** — 국가당 6개 고유 이벤트 + 승리 목표 + 시그니처 딜레마로 리플레이성을 확보한다.

---

## 1. 콘텐츠 예산 (Canonical Content Budget)

### 1.1 180 이벤트 구성

| 버킷 | 개수 | `trigger` 패턴 | ID 규칙 | 설명 |
| :--- | ---: | :--- | :--- | :--- |
| 고정 역사 (Fixed) | 60 | `year`+`month` 고정, `target_country: null` | `event_{YYYY}_{MM}_{slug}` | 모든 국가가 같은 시점에 맞는 세계사 앵커. 국가별 선택지 텍스트는 `minister_quip`·선택지 분기로 차별화 |
| 국가 고유 (Nation-Unique) | 60 | `target_country: "{ISO}"` + 선택적 `required_flags` | `event_{iso}_{YYYY}_{MM}_{slug}` | 해당 국가 플레이 시에만 발동. 10개국 × 6 |
| 조건부 범용 (Generic Pool) | 60 | `year/month` 없음 또는 윈도우, `required_flags`(상태 파생 플래그) | `event_gen_{cat}_{slug}` | 상태(안정도·DEFCON·채무 등) 조건을 만족하면 가중치 추첨. 6 카테고리 × 10 |

> [!NOTE]
> 범용 풀의 상태 조건은 스키마 변경 없이 **엔진이 매 턴 계산하는 상태 파생 플래그**(예: `state_stability_low`, `state_defcon_le_2`, `state_debt_ratio_high`)를 `required_flags`에 넣는 방식으로 표현한다. `required_flags`/`excluded_flags`는 [HISTORICAL_SCENARIOS_2003_2009.md §8.1](./HISTORICAL_SCENARIOS_2003_2009.md)의 매핑 규칙을 따른다.

턴 환산식: `turn = (year - 2000) × 12 + month` (예: 2008년 9월 = T105).

### 1.2 액트별 인벤토리 vs 목표 갭

막 경계는 [GDD.md §4](./GDD.md) 기준: **Act1 = T1~36, Act2 = T37~72, Act3 = T73~104, Act4 = T105~120**.

| 막 | 고정 목표 | 고정 현재 (JSON / 기획만) | 고정 갭 (신규 기획) | 국가 고유 목표 (§2 배치 기준) | 국가 고유 현재 | 범용 풀 가중 | 막 합계 목표 |
| :--- | ---: | :--- | ---: | ---: | ---: | :--- | ---: |
| Act 1 | 18 | 14 / 0 | 4 | 21 | 0 | 기본 1.0× | 39 + 풀 |
| Act 2 | 18 | 0 / 9 | 9 | 24 | 0 | 기본 1.0× | 42 + 풀 |
| Act 3 | 14 | 0 / 7 | 7 | 12 | 0 | 위기 카테고리 1.3× | 26 + 풀 |
| Act 4 | 10 | 0 / 9 | 1 | 3 | 0 | 위기 카테고리 1.6× | 13 + 풀 |
| **합계** | **60** | **14 / 25** | **21** | **60** | **0** | 60 (막 비귀속) | **120 + 60** |

> [!IMPORTANT]
> Act4는 국가 고유 이벤트가 3개로 얇다. 이는 의도적이다 — Act4는 리먼·G20·북핵 2차 등 고정 이벤트가 밀집하고 [GDD.md §4](./GDD.md)의 "AI 도발 빈도 3배" 법칙이 작동하므로 범용 풀(군사·첩보·사회불안) 가중치를 1.6×로 올려 밀도를 맞춘다.

### 1.3 고정 역사 이벤트 신규 기획 21건 (갭 해소안)

기존 14건(JSON)과 25건(시나리오 문서)에 추가해 60을 채운다. 국가 고유 이벤트(§2)와 중복되지 않게 배치했다.

| 막 | 턴 | 연월 | 제안 ID | 제목 | 카테고리 |
| :--- | ---: | :--- | :--- | :--- | :--- |
| 1 | T10 | 2000.10 | `event_2000_10_uss_cole_bombing` | USS 콜 함 자폭 테러와 알카에다의 예고 | 첩보 |
| 1 | T18 | 2001.06 | `event_2001_06_sco_founding` | 상하이협력기구(SCO) 출범 — 유라시아 블록 | 외교 |
| 1 | T24 | 2001.12 | `event_2001_12_argentina_default` | 아르헨티나 디폴트와 신흥국 자본 탈출 | 경제 |
| 1 | T34 | 2002.10 | `event_2002_10_bali_bombing` | 발리 나이트클럽 폭탄 테러 | 첩보 |
| 2 | T37 | 2003.01 | `event_2003_01_dprk_npt_withdrawal` | 북한 NPT 탈퇴 선언 | 군사 |
| 2 | T44 | 2003.08 | `event_2003_08_first_six_party_talks` | 제1차 6자회담 개막 | 외교 |
| 2 | T53 | 2004.05 | `event_2004_05_eu_big_bang_enlargement` | EU 10개국 동시 가입 (빅뱅 확장) | 외교 |
| 2 | T57 | 2004.09 | `event_2004_09_beslan_school_siege` | 베슬란 학교 인질 참사 | 첩보 |
| 2 | T59 | 2004.11 | `event_2004_11_orange_revolution` | 우크라이나 오렌지 혁명 | 정치 |
| 2 | T62 | 2005.02 | `event_2005_02_kyoto_protocol_in_force` | 교토의정서 발효와 탄소 비용 | 경제 |
| 2 | T67 | 2005.07 | `event_2005_07_yuan_depeg` | 위안화 달러 페그 폐지 | 경제 |
| 2 | T68 | 2005.08 | `event_2005_08_hurricane_katrina` | 허리케인 카트리나와 초강대국의 민낯 | 사회 |
| 2 | T70 | 2005.10 | `event_2005_10_kashmir_earthquake` | 카슈미르 대지진 | 사회 |
| 3 | T73 | 2006.01 | `event_2006_01_russia_ukraine_gas_dispute` | 러-우 가스 분쟁과 유럽 에너지 안보 | 경제 |
| 3 | T84 | 2006.12 | `event_2006_12_saddam_execution` | 사담 후세인 처형 | 정치 |
| 3 | T85 | 2007.01 | `event_2007_01_china_asat_test` | 중국 위성요격(ASAT) 시험 | 군사 |
| 3 | T88 | 2007.04 | `event_2007_04_estonia_cyberattack` | 에스토니아 국가 사이버 공격 | 첩보 |
| 3 | T93 | 2007.09 | `event_2007_09_operation_orchard` | 시리아 원자로 정밀 폭격 (오처드 작전) | 군사 |
| 3 | T98 | 2008.02 | `event_2008_02_kosovo_independence` | 코소보 독립 선언과 승인 전쟁 | 외교 |
| 3 | T100 | 2008.04 | `event_2008_04_global_food_crisis` | 세계 식량가격 폭등과 곡물 수출 금지 | 경제 |
| 4 | T108 | 2008.12 | `event_2008_12_gaza_war` | 가자 전쟁 (캐스트 리드 작전) | 군사 |

> [!NOTE]
> 기존 시나리오 문서 25건에는 리먼(`event_2008_09_lehman_brothers_collapse`) 외에 ID가 확정돼 있지 않다. JSON 저작 시 `event_{YYYY}_{MM}_{slug}` 규칙으로 부여하고, §3.4 이미지 매니페스트의 제안 ID를 그대로 사용한다.

---

## 2. 국가 고유 콘텐츠 (Nation-Unique Content)

각 국가: **국가 승리 목표**(120턴 결산 [GDD.md §8](./GDD.md) 보너스 조건) · **시그니처 딜레마** · **고유 이벤트 6건**. 모든 이벤트는 `target_country`가 해당 ISO 코드이며, 표기된 플래그는 `required_flags` 예시다.

> [!IMPORTANT]
> **고정 이벤트 오버라이드 규칙**: 국가 고유 이벤트가 고정 이벤트와 같은 사건을 다루는 경우(예: CHN 반분열국가법), 해당 국가 플레이 시 고정 이벤트는 `excluded_flags`에 `flag_override_{iso}_{slug}`를 넣어 대체한다. 한 턴에 같은 사건이 두 번 뜨지 않게 한다.

### 2.1 대한민국 (KOR)
- **승리 목표 — "한강의 평화 배당"**: 120턴까지 한반도 전면전 미발생 + GDP 세계 10위권 + 안정도 ≥ 60, 그리고 `flag_peace_regime` 또는 `flag_deterrence_superiority` 중 하나 달성.
- **시그니처 딜레마**: ① 햇볕정책(남북 경협) vs 한미동맹 결속 ② 이라크 파병 국익론 vs 반전 여론 ③ 한미 FTA 성장 vs 농민·먹거리 주권 촛불.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T8 | `event_kor_2000_08_family_reunion` | 8·15 이산가족 상봉과 비전향 장기수 송환 | 6·15 정상회담에서 화해 선택지 선택 시 (`flag_sunshine_summit`) |
| 2 | T36 | `event_kor_2002_12_candlelight_election` | 효순·미선 촛불과 16대 대선 | 2002년 12월 고정, 반미 여론 지수에 따라 선택지 가변 |
| 3 | T42 | `event_kor_2003_06_kaesong_groundbreaking` | 개성공단 착공 | `flag_sunshine_policy` 유지 & 2차 북핵 위기 미폭발 |
| 4 | T50 | `event_kor_2004_02_zaytun_dispatch` | 자이툰 부대 이라크 파병 국회 표결 | 이라크 침공(T39) 이후, 대미 관계 ≥ 0 |
| 5 | T91 | `event_kor_2007_07_afghan_hostage_crisis` | 아프간 샘물교회 피랍 사태 | 아프간 파병·지원 플래그 보유 시 |
| 6 | T101 | `event_kor_2008_05_beef_candlelight` | 미국산 쇠고기 수입 촛불시위 | `flag_korus_fta_signed` 보유 시 (미보유 시 미발동) |

### 2.2 미국 (USA)
- **승리 목표 — "단극의 수호자"**: 종합 국력 1위 유지 + 채무비율 ≤ 90% + 120턴 시점 해외 장기 전선(수렁 플래그) 0~1개.
- **시그니처 딜레마**: ① 이라크 선제공격 vs 국제적 정당성 ② 애국법 안보 vs 시민 자유 ③ 월가 구제금융 vs 도덕적 해이·포퓰리즘 반발.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T22 | `event_usa_2001_10_patriot_act` | 애국법(USA PATRIOT Act) 표결 | 9·11 이벤트(T21) 발생 직후 |
| 2 | T24 | `event_usa_2001_12_enron_collapse` | 엔론 파산과 회계 신뢰 붕괴 | 닷컴 붕괴(T3) 이후 고정 |
| 3 | T34 | `event_usa_2002_10_iraq_aumf` | 이라크 무력사용 승인 결의 | `flag_axis_of_evil` 보유 시 |
| 4 | T52 | `event_usa_2004_04_abu_ghraib` | 아부그라이브 포로 학대 폭로 | 이라크 점령 플래그(`flag_iraq_occupation`) 보유 |
| 5 | T85 | `event_usa_2007_01_the_surge` | 이라크 증파(The Surge) 결단 | 이라크 반군 수렁 지수 ≥ 임계 |
| 6 | T106 | `event_usa_2008_10_tarp_bailout` | TARP 7천억 달러 구제금융 표결 | 리먼 파산(T105) 직후 |

### 2.3 중국 (CHN)
- **승리 목표 — "평화굴기"**: GDP 세계 2위 진입 + 안정도 ≥ 55 + 대만 해협 전쟁 미발생 + `flag_taiwan_status_quo` 또는 `flag_cross_strait_integration`.
- **시그니처 딜레마**: ① 대만 독립 움직임에 대한 무력 위협 수위 ② 개방·성장 vs 체제 안정(시위·소수민족) ③ 대일 민족주의 동원 vs 경제 상호의존.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T3 | `event_chn_2000_03_chen_shuibian_elected` | 대만 천수이볜 당선 — 정권교체 충격 | 2000년 3월 고정 |
| 2 | T46 | `event_chn_2003_10_shenzhou5` | 선저우 5호 첫 유인 우주비행 | 우주 기술 Tier 진척도 ≥ 기준 |
| 3 | T63 | `event_chn_2005_03_anti_secession_vote` | 반분열국가법 표결 — 비평화적 수단 조항 수위 | 2005년 3월, 고정 3.7 이벤트를 CHN에서 오버라이드 |
| 4 | T64 | `event_chn_2005_04_anti_japan_protests` | 반일 대시위와 역사교과서 갈등 | 대일 관계 ≤ -10 또는 `flag_yasukuni_visit` |
| 5 | T99 | `event_chn_2008_03_tibet_unrest` | 티베트 소요와 올림픽 성화 봉송 항의 | 올림픽 준비 플래그 보유 |
| 6 | T101 | `event_chn_2008_05_sichuan_earthquake` | 쓰촨 대지진 — 체제의 재난 대응 시험 | 2008년 5월 고정 |

### 2.4 러시아 (RUS)
- **승리 목표 — "강대국 부활"**: 채무비율 ≤ 30% + 안정도 ≥ 60 + 근외(Near Abroad) 영향권 국가 수 유지 + NATO 추가 동진 저지 또는 대응 완료.
- **시그니처 딜레마**: ① 체첸 철권 진압 vs 테러 보복 악순환 ② 올리가르히 숙청(국가 통제) vs 외국 투자 이탈 ③ 서방과의 협력 vs 신냉전 재무장.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T2 | `event_rus_2000_02_grozny_falls` | 그로즈니 함락과 2차 체첸 전쟁 | 2000년 2월 고정 |
| 2 | T6 | `event_rus_2000_06_ntv_media_seizure` | 구신스키 체포와 NTV 장악 | 2000년 6월 고정 |
| 3 | T46 | `event_rus_2003_10_yukos_arrest` | 호도르콥스키 체포와 유코스 해체 | 올리가르히 영향력 지수 ≥ 기준 |
| 4 | T83 | `event_rus_2006_11_litvinenko_poisoning` | 런던 폴로늄 독살 사건 | 대영 관계 ≤ 0 또는 공작 작전 실행 이력 |
| 5 | T86 | `event_rus_2007_02_munich_speech` | 뮌헨 안보회의 연설 — 단극질서 거부 | NATO 동진 플래그 보유 |
| 6 | T101 | `event_rus_2008_05_tandem_succession` | 메드베데프 승계와 탠덤 체제 | 2008년 5월, 집권 안정도 ≥ 45 |

### 2.5 일본 (JPN)
- **승리 목표 — "정상국가와 재정 재건"**: 채무비율 증가폭 ≤ +20%p + 자위대 역할 확대 플래그 + 대중·대한 관계 ≥ -20 유지.
- **시그니처 딜레마**: ① 구조개혁(우정 민영화) vs 자민당 파벌·지방 표밭 ② 야스쿠니 참배(보수 결집) vs 동아시아 외교 ③ 자위대 해외 파견 vs 평화헌법.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T4 | `event_jpn_2000_04_obuchi_stroke` | 오부치 총리 쓰러짐과 밀실 승계 | 2000년 4월 고정 |
| 2 | T16 | `event_jpn_2001_04_koizumi_rise` | 고이즈미 돌풍 — "자민당을 부수겠다" | 안정도 ≤ 55 또는 정권 지지율 저하 |
| 3 | T20 | `event_jpn_2001_08_yasukuni_visit` | 8·15 전후 야스쿠니 참배 결단 | `flag_koizumi_cabinet` 보유 |
| 4 | T33 | `event_jpn_2002_09_pyongyang_summit` | 평양 정상회담과 납치 피해자 문제 | 2002년 9월 고정 |
| 5 | T49 | `event_jpn_2004_01_samawah_dispatch` | 육상자위대 사마와 파견 | 이라크 침공(T39) 이후, 대미 관계 ≥ 10 |
| 6 | T69 | `event_jpn_2005_09_postal_election` | 우정 민영화 해산 총선 | `flag_koizumi_cabinet` & 우정법안 참의원 부결 |

### 2.6 독일 (DEU)
- **승리 목표 — "유럽의 엔진"**: 실업률 최종치 < 초기치 + EU 영향력 1위 + 에너지 단일 공급원 의존도 ≤ 40%.
- **시그니처 딜레마**: ① 복지국가 개혁(하르츠) vs 노조·좌파 이탈 ② 러시아 가스 파이프라인 vs 동유럽 동맹 신뢰 ③ 대미 동맹 vs 반전 여론.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T32 | `event_deu_2002_08_elbe_flood` | 엘베강 대홍수 | 2002년 8월 고정 |
| 2 | T33 | `event_deu_2002_09_antiwar_election` | 이라크 반전 노선 총선 | `flag_iraq_aumf` 또는 이라크 긴장 지수 ≥ 기준 |
| 3 | T39 | `event_deu_2003_03_agenda_2010` | 아젠다 2010 구조개혁 선언 | 실업률 ≥ 9% |
| 4 | T61 | `event_deu_2005_01_hartz_iv` | 하르츠 IV 시행과 월요시위 | `flag_agenda_2010` 보유 |
| 5 | T69 | `event_deu_2005_09_nord_stream_deal` | 노르트스트림 협정과 대연정 정국 | 대러 관계 ≥ 0 |
| 6 | T106 | `event_deu_2008_10_hypo_real_estate` | 히포 리얼에스테이트 구제와 예금 전액 보장 | 리먼 파산(T105) 직후 |

### 2.7 영국 (GBR)
- **승리 목표 — "대서양의 가교"**: 대미·대EU 관계 동시 ≥ 20 + 런던 금융허브 지수 유지 + 정권 지지율 붕괴(불신임) 회피.
- **시그니처 딜레마**: ① 미국 특수관계(이라크 참전) vs 국내 반전 여론 ② 정보기관 신뢰(첩보 문서) vs 정부 정당성 ③ 금융 자유화 vs 뱅크런 위험.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T14 | `event_gbr_2001_02_foot_and_mouth` | 구제역 대유행과 농촌 봉쇄 | 2001년 2월 고정 |
| 2 | T38 | `event_gbr_2003_02_stop_the_war_march` | 런던 반전 100만 대행진 | 이라크 참전 준비 플래그 보유 |
| 3 | T43 | `event_gbr_2003_07_dr_kelly_affair` | 켈리 박사 사망과 '부풀린 문서' 의혹 | 이라크 참전 실행 시 |
| 4 | T80 | `event_gbr_2006_08_liquid_bomb_plot` | 대서양 횡단 여객기 액체폭탄 음모 적발 | 7·7 테러(T67) 이후, 국내 정보 역량 ≥ 기준 |
| 5 | T90 | `event_gbr_2007_06_brown_succession` | 블레어 퇴진, 브라운 승계 | 정권 지지율 ≤ 40 또는 집권 10년 경과 |
| 6 | T93 | `event_gbr_2007_09_northern_rock_run` | 노던록 뱅크런 | 서브프라임 균열(T86) 이후 |

### 2.8 프랑스 (FRA)
- **승리 목표 — "독자 노선의 위대함"**: EU 영향력 상위 2위 + 아프리카 영향권 유지 + 사회 통합 지수 ≥ 50 (방리유 소요 진압 후 회복).
- **시그니처 딜레마**: ① 대미 거부권 행사 vs 대서양 동맹 비용 ② 유럽 통합 심화 vs 주권주의 여론 ③ 이민자 통합 vs 치안 강경론.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T28 | `event_fra_2002_04_le_pen_runoff` | 대선 1차 충격 — 극우 결선 진출 | 사회 통합 지수 ≤ 55 |
| 2 | T38 | `event_fra_2003_02_un_veto_speech` | 빌팽 UN 안보리 연설과 거부권 위협 | 이라크 침공 준비 지수 ≥ 기준 |
| 3 | T44 | `event_fra_2003_08_heatwave` | 2003 폭염 참사와 공공의료 위기 | 2003년 8월 고정 |
| 4 | T59 | `event_fra_2004_11_bouake_crisis` | 코트디부아르 부아케 공습과 리코른 작전 | 아프리카 주둔군 플래그 보유 |
| 5 | T65 | `event_fra_2005_05_eu_constitution_no` | EU 헌법조약 국민투표 부결 | 2005년 5월 고정, 실업률에 따라 부결 확률 가변 |
| 6 | T70 | `event_fra_2005_10_banlieue_riots` | 방리유 소요와 국가비상사태 | 사회 통합 지수 ≤ 45 |

### 2.9 인도 (IND)
- **승리 목표 — "신흥 핵강국의 부상"**: 연평균 성장률 ≥ 7% + 대파키스탄 전면전 미발생(억지 유지) + `flag_nuclear_recognition`(핵 협정 등) 달성.
- **시그니처 딜레마**: ① 테러 보복 동원(강압 외교) vs 핵 확전 위험 ② 성장 우선("인디아 샤이닝") vs 농촌 빈곤층 표심 ③ 전략적 자율 vs 대미 핵 협정.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T13 | `event_ind_2001_01_gujarat_earthquake` | 구자라트 대지진 | 2001년 1월 고정 |
| 2 | T24 | `event_ind_2001_12_parliament_attack` | 국회의사당 테러 공격 | 2001년 12월 고정 |
| 3 | T25 | `event_ind_2002_01_operation_parakram` | 파라크람 작전 — 50만 병력 국경 동원 | `flag_parliament_attack` 처리 시 동원 선택지 선택 |
| 4 | T53 | `event_ind_2004_05_india_shining_election` | '인디아 샤이닝' 총선 심판 | 농촌 안정도 ≤ 50이면 정권교체 분기 |
| 5 | T67 | `event_ind_2005_07_us_nuclear_deal` | 미-인도 민간 핵협력 공동성명 | 대미 관계 ≥ 15 |
| 6 | T107 | `event_ind_2008_11_mumbai_attacks` | 뭄바이 동시다발 테러 | 2008년 11월 고정, 대파 긴장 지수로 선택지 가변 |

### 2.10 브라질 (BRA)
- **승리 목표 — "남미의 거인"**: 남미 영향력 1위 + 빈곤율(사회 지수) 개선 + 에너지 자급 플래그(`flag_presalt_developed`) 달성.
- **시그니처 딜레마**: ① 시장 신뢰(긴축) vs 사회 개혁 공약 ② 아마존 개발 vs 국제 환경 압박 ③ 연정 매수 정치 vs 반부패.

| # | 턴 | 제안 ID | 제목 | 트리거 한 줄 |
| ---: | ---: | :--- | :--- | :--- |
| 1 | T18 | `event_bra_2001_06_apagao` | 전력 대란 '아파가웅'과 강제 절전 | 에너지 인프라 투자 부족 시 |
| 2 | T34 | `event_bra_2002_10_lula_election` | 룰라 당선과 시장 패닉('룰라 리스크') | 2002년 10월 고정 |
| 3 | T46 | `event_bra_2003_10_bolsa_familia` | 볼사 파밀리아 출범 | `flag_lula_government` 보유 |
| 4 | T54 | `event_bra_2004_06_minustah_haiti` | 아이티 UN 평화유지군(MINUSTAH) 지휘 | UNSC 상임이사국 진출 의지 플래그 |
| 5 | T66 | `event_bra_2005_06_mensalao` | 멘살랑(의원 매수) 스캔들 | 연정 유지 선택 이력 |
| 6 | T95 | `event_bra_2007_11_tupi_presalt` | 투피 심해 프리솔트 유전 발견 | 해양 에너지 기술 ≥ 기준 |

### 2.11 조건부 범용 풀 60 (카테고리 × 10)

| 카테고리 (`category`) | 대표 상태 조건 플래그 | 이벤트 테마 10건 (slug) |
| :--- | :--- | :--- |
| 군사 (`mil`) | `state_defcon_le_3`, `state_border_tension_high` | border_skirmish, naval_standoff, airspace_violation, missile_test_neighbor, base_accident, mutiny_rumor, arms_embargo, pow_exchange, friendly_fire, emergency_mobilization |
| 외교 (`dip`) | `state_relation_crisis`, `state_unsc_vote_pending` | ambassador_expelled, unsc_resolution_vote, summit_invitation, alliance_burden_demand, refugee_wave_request, sanctions_coalition, hostage_negotiation, embassy_attack, treaty_renewal, defector_asylum |
| 경제 (`eco`) | `state_debt_ratio_high`, `state_inflation_high` | currency_attack, bond_auction_fail, general_strike, sovereign_downgrade, commodity_spike, bank_run_local, imf_offer, trade_war_tariff, tech_export_ban, budget_deadlock |
| 정치 (`pol`) | `state_stability_low`, `state_pp_low` | cabinet_scandal, no_confidence_vote, minister_resignation, coup_rumor, election_early_call, constitutional_court, media_leak, party_split, succession_crisis, corruption_probe |
| 첩보 (`int`) | `state_intel_exposed`, `state_covert_active` | mole_discovered, cyber_intrusion, assassination_plot, satellite_anomaly, double_agent_offer, leaked_cables, sabotage_refinery, terror_cell_tip, defector_scientist, disinformation_campaign |
| 사회 (`soc`) | `state_unrest_high`, `state_disaster_window` | mass_protest, student_uprising, ethnic_riot, epidemic_outbreak, earthquake_regional, flood_major, industrial_disaster, food_shortage, heatwave, labor_migration_crisis |

> [!TIP]
> 범용 이벤트는 `title`/`description`에 `{country_name}`, `{rival_country}` 같은 토큰을 쓰지 않는다(사전 제작 원칙). 대신 국가 무관 서술로 작성하고, 국가 맥락은 엔진이 `minister_quip` 슬롯에서만 보강한다.

---

## 3. 이미지 에셋 매니페스트 (Image Asset Manifest)

### 3.1 스타일 가이드

| 항목 | 규격 |
| :--- | :--- |
| 화풍 A — 시대 보도사진 (Period Photojournalism) | 2000년대 초 필름/초기 디지털 보도사진 질감, 저채도(-40%), 필름 그레인 15%, 비네팅. 실제 사건 장소·분위기 재현 |
| 화풍 B — 작전상황실 일러스트 (War-Room Illustration) | 어두운 벙커, CRT 인광 녹색·호박색, 상황판·지도·레이더. 화면(screen)과 범용 Fallback에 주로 사용 |
| 해상도 | 마스터 1920×1080 → 번들 **1280×720 (16:9) WebP Q82**, 파일당 80~120KB; 썸네일 640×360 |
| HUD 오버레이 | 이미지에 굽지 않는다. `[REC]`·좌표·레티클은 Compose 런타임 오버레이 ([UI_UX_SPEC.md §3.1](./UI_UX_SPEC.md)) |
| 텍스트 | 이미지 내 판독 가능한 글자·로고·실제 언론사 워터마크 금지 (현지화·저작권 리스크) |
| 실존 인물 | 식별 가능한 실존 정치인 얼굴 묘사 금지 — 실루엣·뒷모습·원경·연단만 |
| 희생자 묘사 | 시신·부상자·유혈 직접 묘사 금지. 참사는 연기 기둥, 빈 거리, 구조 장비, 촛불 등 **간접 상징**으로 표현 |
| 구도 | 하단 25%는 헤드라인 텍스트 오버레이 영역 → 핵심 피사체는 상단 2/3 배치 |

### 3.2 파일 네이밍 규칙 (`image_asset_path`)

```
assets/events/{slug}.webp                 # 이벤트 고유 이미지, slug = event id에서 "event_" 접두사 제거
  예) event_2001_09_september_11_attacks → assets/events/2001_09_september_11_attacks.webp
  예) event_kor_2003_06_kaesong_groundbreaking → assets/events/kor_2003_06_kaesong_groundbreaking.webp
assets/events/fallback/{key}_default.webp # 범용 Fallback 대표 (UI_UX_SPEC 2단계와 동일 파일명)
assets/events/fallback/{key}_{01..02}.webp# Fallback 변형 (반복 노출 완화용, 랜덤 선택)
assets/screens/{screen}.webp              # 화면 배경·엔딩
```

- **해석 순서**: ① 이벤트 JSON의 `image_asset_path`가 있으면 사용 → ② 없으면 규칙 경로 `assets/events/{slug}.webp` 존재 여부 확인 → ③ `image_fallback_key`(없으면 카테고리 기본 매핑)의 Fallback → ④ 프로시저럴 레이더 애니메이션.
- 규칙 경로 해석 덕분에 기존 14건 JSON은 `image_asset_path`를 백필하지 않아도 이미지가 연결된다.
- 카테고리 → Fallback 키 기본 매핑: 군사→`fallback_military`, 경제→`fallback_economy`, 외교→`fallback_diplomacy`, 첩보→`fallback_intel`, 정치/사회→`fallback_domestic`, 재난→`fallback_disaster`, 기술→`fallback_tech`.

> [!NOTE]
> **스키마 반영 완료**: [DATA_SCHEMA.md](./DATA_SCHEMA.md)의 `active_crises` 스키마에 선택적(optional) 필드 `image_asset_path: string`, `image_fallback_key: enum(fallback_military, fallback_economy, fallback_diplomacy, fallback_domestic, fallback_intel, fallback_disaster, fallback_tech)`, `sfx_cue: string`이 공식 반영되어 100% 호환된다.

### 3.3 범용 Fallback 이미지 (모든 이벤트의 안전망) — 전량 P0

| Enum 키 (`image_fallback_key`) | 대표 파일 (`image_asset_path`) | 화풍 | 생성 프롬프트 (요약) |
| :--- | :--- | :--- | :--- |
| `fallback_military` | `assets/events/fallback/military_default.webp` (+`_01`,`_02`) | A | Armored column on a dusty road at dawn, desaturated early-2000s photojournalism, film grain, no insignia readable |
| `fallback_economy` | `assets/events/fallback/economy_default.webp` (+2) | A | Trading floor at night with red-glowing ticker boards, blurred traders' silhouettes, 2000s film look |
| `fallback_diplomacy` | `assets/events/fallback/diplomacy_default.webp` (+2) | A | Empty summit hall with long table, rows of unmarked flags, cold fluorescent light, camera flashes |
| `fallback_domestic` | `assets/events/fallback/domestic_default.webp` (+2) | A | Night street protest, crowd silhouettes with candles and placards (blank), riot police line in distance |
| `fallback_intel` | `assets/events/fallback/intel_default.webp` (+2) | B | Dim war room, CRT monitors with satellite imagery, redacted dossiers stamped, green phosphor glow |
| `fallback_disaster` | `assets/events/fallback/disaster_default.webp` (+2) | A | Aftermath of a flood/earthquake, collapsed buildings at distance, rescue helicopter, overcast sky, no victims |
| `fallback_tech` | `assets/events/fallback/tech_default.webp` (+2) | B | Server farm and glowing telecom fiber switches, technicians silhouettes, blue/amber terminal screens |

### 3.4 우선순위별 필수 이미지 목록 (49건)

**P0** = 런칭 필수(첫 30분 체험·막 대표 장면) / **P1** = 런칭 권장(고정 이벤트 핵심) / **P2** = 업데이트(국가 고유·신규 고정). 국가 고유 이미지가 없으면 Fallback으로 출시 가능.

| # | 우선순위 | 이벤트 ID / 화면 | 화풍 | 생성 프롬프트 (요약, 영문) |
| ---: | :---: | :--- | :---: | :--- |
| 1 | P0 | `screens/title` | B | 기존 `docs/assets/iron_millennium_cover.png` 재사용 → 1280×720 WebP 변환 |
| 2 | P0 | `screens/warroom_dashboard_bg` | B | Underground bunker command room, wall of CRT world maps, amber/green glow, empty chairs |
| 3 | P0 | `screens/nation_select_globe` | B | Night globe on war-room table, 10 glowing capital markers, pinned dossiers |
| 4 | P0 | `screens/ending_victory` | A | Dawn over a capital skyline, flags at full mast, calm crowds at distance |
| 5 | P0 | `screens/ending_collapse` | A | Government building at night surrounded by protest fires and armored vehicles |
| 6 | P0 | `screens/ending_nuclear` | B | War room under red emergency lighting, DEFCON 1 board, abandoned headsets |
| 7 | P0 | `event_2000_03_dotcom_crash` | A | Deserted tech office, crashed stock chart on CRT, cardboard boxes, 2000 |
| 8 | P0 | `event_2000_06_inter_korean_summit` | A | Airport tarmac in Pyongyang, two motorcades, long-lens crowd with flowers, figures unidentifiable |
| 9 | P0 | `event_2001_09_september_11_attacks` | A | Distant Manhattan skyline with a massive smoke plume, viewed from across the river, no people |
| 10 | P0 | `event_2001_10_war_in_afghanistan` | A | Night-vision green, special forces silhouettes and mountains, bombing flashes on horizon |
| 11 | P0 | `event_2002_10_second_dprk_nuclear_crisis` | B | Satellite recon image of a reactor complex, analyst markings, grainy |
| 12 | P0 | `event_2003_03_iraq_invasion` | A | Baghdad night sky lit by anti-aircraft tracers and explosions, long exposure |
| 13 | P0 | `event_2006_10_dprk_first_nuclear_test` | B | Seismograph spike on monitor in war room, red alert lighting, map of Korean peninsula |
| 14 | P0 | `event_2008_08_russia_georgia_war` | A | Tank column through Caucasus mountain road, smoke, summer haze |
| 15 | P0 | `event_2008_09_lehman_brothers_collapse` | A | Office workers' silhouettes leaving skyscraper with boxes, rainy night, police tape |
| 16 | P0 | `event_2009_12_grand_finale` | B | War room lights dimming, decade timeline on wall screen, single desk lamp |
| 17 | P1 | `event_2000_08_kursk_submarine_disaster` | A | Grey Barents Sea, rescue vessels in storm, no bodies |
| 18 | P1 | `event_2000_11_us_presidential_election` | A | Ballot recount room, punched ballots under magnifier, Florida 2000 |
| 19 | P1 | `event_2001_04_hainan_island_incident` | A | Damaged reconnaissance aircraft on island airfield, soldiers guarding at distance |
| 20 | P1 | `event_2001_11_china_wto_accession` | A | Container port at dusk, endless cranes, Shanghai-like skyline |
| 21 | P1 | `event_2002_01_euro_currency_introduction` | A | New euro banknotes and coins on cafe counter, queues at ATM |
| 22 | P1 | `event_2002_01_axis_of_evil_speech` | A | Capitol chamber wide shot, standing ovation silhouettes, podium spotlight |
| 23 | P1 | `event_2002_06_world_cup_and_yeonpyeong` | A | Split mood: red-clad stadium crowd vs grey naval patrol boat at sea |
| 24 | P1 | `event_2002_10_moscow_theater_crisis` | A | Theater exterior at night, special forces, ambulances, gas haze |
| 25 | P1 | `event_2003_02_sars_outbreak` | A | Hospital corridor, masked medical staff, thermal scanner at airport |
| 26 | P1 | `event_2003_12_saddam_capture` | A | Desert farm at night, spider-hole cover, soldiers' flashlights |
| 27 | P1 | `event_2004_03_madrid_train_bombings` | A | Empty commuter train platform with candles and flowers at dawn |
| 28 | P1 | `event_2004_12_indian_ocean_tsunami` | A | Coastline devastation, uprooted palm trees, relief ships offshore |
| 29 | P1 | `event_2005_03_anti_secession_law` | A | Great Hall interior wide shot, voting tally board, delegates in rows |
| 30 | P1 | `event_2005_07_london_bombings` | A | London street cordon, red bus silhouette at distance, emergency lights |
| 31 | P1 | `event_2005_09_six_party_joint_statement` | A | Hexagonal negotiation table, six empty chairs, Beijing guesthouse |
| 32 | P1 | `event_2006_07_lebanon_war` | A | Rocket trails over hills at night, city lights below |
| 33 | P1 | `event_2007_02_subprime_cracks` | A | Suburban street lined with foreclosure signs, overcast |
| 34 | P1 | `event_2007_10_second_inter_korean_summit` | A | Military demarcation line crossing point, yellow line on road, motorcade |
| 35 | P1 | `event_2008_07_oil_shock_147` | A | Gas station price board spinning digits, long car queue, heat haze |
| 36 | P1 | `event_2008_08_beijing_olympics` | A | Stadium fireworks from afar, bird's-nest-like lattice silhouette |
| 37 | P1 | `event_2008_11_g20_summit` | A | Circular summit table of 20 seats, flags blurred, press gallery |
| 38 | P1 | `event_2009_04_h1n1_pandemic` | A | Airport arrivals with masked travelers, thermal camera monitor |
| 39 | P1 | `event_2009_05_dprk_second_nuclear_test` | B | UN Security Council chamber vote board, red alert overlay space |
| 40 | P1 | `event_2009_06_brics_summit` | A | Yekaterinburg-like conference hall, four flags blurred, snow outside |
| 41 | P1 | `event_2009_12_copenhagen_cop15` | A | Snowy conference center, protest banners (blank), police lines |
| 42 | P2 | `event_kor_2003_06_kaesong_groundbreaking` | A | Groundbreaking ceremony in barren field near DMZ, excavators, mountains |
| 43 | P2 | `event_usa_2007_01_the_surge` | A | Convoy of MRAPs entering Baghdad district, dust, watchtower |
| 44 | P2 | `event_chn_2008_05_sichuan_earthquake` | A | Mountain town collapsed buildings, PLA rescue teams, rain |
| 45 | P2 | `event_rus_2003_10_yukos_arrest` | A | Private jet on snowy Siberian airstrip surrounded by FSB vehicles at night |
| 46 | P2 | `event_jpn_2005_09_postal_election` | A | Tokyo election night, campaign trucks, rows of paper lanterns |
| 47 | P2 | `event_ind_2001_12_parliament_attack` | A | Domed parliament building cordoned, armored vehicles, smoke at distance |
| 48 | P2 | `event_bra_2002_10_lula_election` | A | Sao Paulo avenue sea of red flags at night (blank), confetti |
| 49 | P2 | `event_fra_2005_10_banlieue_riots` | A | Burning cars at night among tower blocks, riot police silhouettes |

나머지(국가 고유 50건, 신규 고정 21건, 미열거 고정 이벤트)는 P2로 일괄 등록하며, 미완 시 §3.3 Fallback으로 출시한다. 대표 ID 확정 전 고정 이벤트(#12, #25 등)의 ID는 §1.3 규칙에 따른 제안값이다.

### 3.5 이미지 예산

| 단계 | 장수 | 용량 (≈100KB/장) |
| :--- | ---: | ---: |
| 런칭 최소 (P0 16 + Fallback 21 + P1 25) | 62 | ~6.2MB |
| 최종 (고정 60 + 국가 60 + 화면 6 + Fallback 21) | 147 | ~14.7MB |

> [!NOTE]
> 이미지는 개발 단계에서 메인 에이전트가 `image-generator` 서브에이전트에 §3.1 스타일 가이드 + 표의 프롬프트를 전달해 생성하고, 사람이 큐레이션·후처리(WebP 변환, 크롭)한다. 디바이스에서의 런타임 이미지 생성은 **없다**.

### 3.6 모델 전달 예산 (Model Delivery Budget)

위 이미지 예산(~15MB)에는 온디바이스 모델이 **포함되지 않는다**. 모델은 선택 사항이라 기본 설치에는 들어 있지 않고, 플레이어가 설정에서 고를 때 Google Play on-demand 에셋 팩으로 받는다. 모델이 없으면 180개 내장 이벤트(Tier 3)가 서술을 맡는다. 팩 분할, Play 용량 한도, 디스크 여유 요건, 다운로드 실패·취소·삭제 동작은 [ONDEVICE_RUNTIME_SPEC.md §9](ONDEVICE_RUNTIME_SPEC.md)가 정본이다.

| 구성 | 용량 | 전달 경로 |
| :--- | ---: | :--- |
| 베이스 모듈 (코드, `libllama-bridge.so` 4~7MB, 이미지 ~15MB, 오디오, 180개 이벤트 DB) | 수십 MB (500MB 한도 이내) | Play 기본 설치 |
| 선택 모델 없음 (기본, 템플릿 서술) | 0 | 해당 없음 |
| Qwen2.5 0.5B GGUF Q4_0 (선택, RAM 4GB+) | 약 0.4GB | 설정에서 선택 시 on-demand 팩 1개 |
| Gemma 4 E2B `.litertlm` (선택, RAM 6GB+ & GPU, 평가 1순위) | 2.59GB | 설정에서 선택 시 on-demand 팩 2개 분할 또는 Play for On-device AI AI 팩(베타, 기기 타깃팅) |

모델을 받지 않으면 네트워크를 쓰지 않는다. 모델 선택 시의 다운로드가 유일한 네트워크 사용이며 받은 뒤에는 100% 오프라인이다.

---

## 4. 오디오 에셋 매니페스트 (Audio Asset Manifest)

### 4.1 기존 에셋 → 게임 순간 매핑 (`assets/audio/sfx/`)

| 파일 | 엔진 | 게임 순간 (Trigger) |
| :--- | :--- | :--- |
| `alert_klaxon.wav` | SoundPool | `is_black_swan` 이벤트 진입, DEFCON 2→1 하락, 전쟁 선포 수신, 패배 임박 경고 |
| `radar_ping.wav` | SoundPool | 신규 첩보 보고 도착, 지도에서 적 병력 이동 탐지, 범용 풀 첩보 이벤트 진입 |
| `teletype_key.wav` | SoundPool | 기밀 보고서 타자기 스트리밍 2~3글자당 1회 ([UI_UX_SPEC.md §3.3](./UI_UX_SPEC.md)), 월간 브리핑 헤드라인 |
| `radio_chirp.wav` | SoundPool | 장관 `minister_quip` 표시 직전, 군 작전 명령 하달, 무전 VO 시작/종료 |
| `classified_stamp.wav` | SoundPool | 선택지 확정(결재), 턴 종료 버튼, 법안/작전 승인 |
| `bunker_ambient.wav` | Media3 (루프) | 상황실 기본 앰비언트 사운드베드 (Act 공통) |

> [!WARNING]
> **네이밍 불일치**: [UI_UX_SPEC.md §4.1](./UI_UX_SPEC.md) 생성 스크립트는 `sfx_red_alert_klaxon.wav`, `sfx_stamp_thud.wav`, `sfx_sonar_ping.wav` 등 `sfx_` 접두사 이름을 출력하지만 실제 디스크 파일은 `alert_klaxon.wav`, `classified_stamp.wav`, `radar_ping.wav`이다. **디스크의 실제 파일명을 정본**으로 보고 스크립트·코드 상수를 맞추는 정리 작업이 필요하다.

### 4.2 신규 필요 사운드

포맷: 단발 SFX = WAV 16-bit 44.1kHz mono (SoundPool) / 루프·BGM·앰비언스 = OGG Vorbis q5 stereo (Media3). 경로: `assets/audio/{sfx|bgm|amb|stinger|vo}/`.

| # | 우선순위 | 파일 | 용도 / 트리거 | 제작 방식 |
| ---: | :---: | :--- | :--- | :--- |
| 1 | P0 | `bgm/act1_fragile_dawn.ogg` | Act1 기본 BGM 레이어 — 저역 드론 + 희미한 신스 패드, 낙관과 불안 공존 | 프로시저럴 + 수작업 믹스 |
| 2 | P0 | `bgm/act2_overstretch.ogg` | Act2 — 드론에 군악풍 스네어 펄스 추가 | 〃 |
| 3 | P0 | `bgm/act3_unraveling.ogg` | Act3 — 불협 현악 클러스터, 템포 불안정 | 〃 |
| 4 | P0 | `bgm/act4_crucible.ogg` | Act4 — 최고 긴장, 저역 타악 오스티나토 | 〃 |
| 5 | P0 | `amb/heartbeat_loop.wav` | DEFCON/안정도 연동 심장박동 메트로놈(60~130 BPM, 재생속도 가변) — UI_UX_SPEC §4.3에 정의됐으나 파일 없음 | 프로시저럴 |
| 6 | P0 | `stinger/victory.ogg` | 승리 엔딩·국가 승리 목표 달성 (4~6초 상행 브라스 코드) | 수작업/프로시저럴 |
| 7 | P0 | `stinger/defeat.ogg` | 게임오버(쿠데타·파산·핵) (하강 저역 + 테이프 정지 효과) | 〃 |
| 8 | P0 | `stinger/news_bulletin.ogg` | 고정 역사 이벤트 진입 "속보" 징글 (텔레타이프 + 3음 모티프, 2초) | 〃 |
| 9 | P0 | `amb/crowd_protest_loop.ogg` | 사회불안 이벤트·안정도 < 35 상태 앰비언스 레이어 | 라이선스 프리 소스 가공 |
| 10 | P0 | `sfx/ui_tap.wav` | 일반 버튼 탭 (스탬프보다 가벼운 금속 클릭) | 프로시저럴 |
| 11 | P0 | `sfx/defcon_shift.wav` | DEFCON 단계 변경 (기계식 릴레이 + 저역 쿵) | 프로시저럴 |
| 12 | P1 | `sfx/red_phone_ring.wav` | 정상 핫라인 외교 이벤트 (구형 전화 벨) | 프로시저럴 |
| 13 | P1 | `sfx/explosion_distant.wav` | 공습·테러 이벤트 배너 등장 (원거리 저역 폭음) | 프로시저럴 |
| 14 | P1 | `sfx/air_raid_siren.ogg` | 본토 공격·전면전 개시 (클랙슨과 구분되는 상승·하강 사이렌) | 프로시저럴 |
| 15 | P1 | `amb/trading_floor.ogg` | 경제 위기 이벤트 앰비언스 (웅성임 + 전화) | 소스 가공 |
| 16 | P1 | `amb/storm_rain.ogg` | 재난(홍수·쓰나미·태풍) 이벤트 앰비언스 | 소스 가공 |
| 17 | P1 | `sfx/earthquake_rumble.wav` | 지진 이벤트 진입 (화면 셰이크와 동기) | 프로시저럴 |
| 18 | P1 | `amb/helicopter_flyover.ogg` | 군사 작전·구조 이벤트 | 소스 가공 |
| 19 | P1 | `sfx/gavel_vote.wav` | 의회 표결 이벤트 결과 공개 | 소스 가공 |
| 20 | P1 | `amb/crowd_cheer.ogg` | 선거 승리·올림픽·월드컵 등 긍정 이벤트 | 소스 가공 |
| 21 | P1 | `sfx/paper_shuffle.wav` | 브리핑 화면 전환·문서 넘김 | 프로시저럴 |
| 22 | P2 | `sfx/morse_burst.wav` | 첩보 암호 통신 수신 | 프로시저럴 |
| 23 | P2 | `vo/briefing_{category}_{01..03}.ogg` | 카테고리별 무전 VO 브리핑(무전 DSP 필터, UI_UX_SPEC §4.2) | 개발 단계 TTS → DSP 사전 렌더 |
| 24 | P2 | `bgm/nation_motif_{iso}.ogg` (10) | 국가 선택·국가 승리 엔딩 모티프 (국가(國歌) 직접 인용 금지, 분위기 모티프만) | 수작업 |

### 4.3 믹싱 규칙 (긴장감 설계)
- 레이어 구조: `bunker_ambient`(상시) + `bgm/act{n}`(막 전환 시 4초 크로스페이드) + `heartbeat_loop`(DEFCON ≤ 3에서 페이드인) + 상황 앰비언스(이벤트 카테고리별, 이벤트 모달 동안만).
- VO·`news_bulletin` 재생 시 BGM 40% 덕킹 ([UI_UX_SPEC.md §4.4](./UI_UX_SPEC.md)).
- 동시 SoundPool 스트림 ≤ 8; `teletype_key`는 최소 간격 40ms로 스로틀.
- 사용자 설정: 마스터/BGM/SFX/VO 개별 볼륨 + "경보음 완화" 토글(클랙슨·사이렌을 저강도 대체음으로) — 접근성 사항은 [PLAYER_EXPERIENCE.md](./PLAYER_EXPERIENCE.md)를 따른다.

---

## 5. 콘텐츠 제작 파이프라인 & QA 체크리스트

### 5.1 파이프라인

```mermaid
flowchart LR
    A["1. 기획 시트<br/>ID, 턴, 트리거, 카테고리"] --> B["2. 역사 사실 검증<br/>날짜, 인물, 수치"]
    B --> C["3. JSON 저작<br/>3~4 선택지, modifiers"]
    C --> D["4. 스키마 검증<br/>DATA_SCHEMA"]
    D --> E["5. 밸런스 시뮬<br/>헤드리스 120턴"]
    E --> F["6. 에셋 생성<br/>image-generator, SFX"]
    F --> G["7. 민감성 리뷰<br/>PLAYER_EXPERIENCE"]
    G --> H["8. 통합 QA<br/>디바이스 확인"]
    H --> I["9. 머지 & 매니페스트 갱신"]
```

| 단계 | 산출물 | 담당 | 완료 조건 |
| :--- | :--- | :--- | :--- |
| 1 기획 | 본 문서 §1.3/§2 표 행 | 기획 | ID·턴·트리거·카테고리 확정 |
| 2 사실 검증 | 출처 2개 이상 메모(PR 설명) | 기획/리서치 에이전트 | 날짜·지명·수치 교차 확인 |
| 3 JSON 저작 | `data/events/events_{YYYY}_{YYYY}.json`, `data/events/nation_{iso}.json`, `data/events/generic_pool.json` | 작가/에이전트 | 선택지 3~4개, 각 선택지에 트레이드오프 존재 |
| 4 스키마 검증 | CI 로그 | 자동 | 오류 0 |
| 5 밸런스 | 헤드리스 시뮬 리포트 | 자동 | 단일 선택지 지배율 < 60% |
| 6 에셋 | `assets/events/*.webp`, `assets/audio/**` | 아트/에이전트 | §3.1·§4.2 규격 충족 |
| 7 민감성 | 리뷰 체크 서명 | 리뷰어 | §5.2-D 전 항목 통과 |
| 8 통합 QA | 디바이스 스크린샷 | QA | 배너·사운드·Fallback 정상 |

### 5.2 QA 체크리스트

**A. 스키마 (자동)**
- [ ] [DATA_SCHEMA.md](./DATA_SCHEMA.md) 필수 필드(`id`, `title`, `description`, `category`, `choices`) 존재, `category` ∈ {군사, 외교, 경제, 정치, 첩보, 사회}
- [ ] `choices` 3~4개, `choice_id` 전역 유일, `id`가 §1.1 ID 규칙과 일치
- [ ] `trigger.target_country`는 `null` 또는 10개국 ISO 중 하나; 국가 고유 이벤트는 반드시 ISO 지정
- [ ] `required_flags`에 쓰인 플래그가 어딘가의 `set_flags`/`event_flags` 또는 엔진 상태 파생 플래그 목록에 존재 (고아 플래그 0)
- [ ] 턴-연월 일치: `turn = (year-2000)*12 + month` 범위 1~120
- [ ] 이미지 해석 경로(§3.2)가 실제 파일 또는 유효 Fallback 키로 귀결

**B. 역사 사실**
- [ ] 사건 날짜(월 단위)·장소·관련국이 실제와 일치; 대체역사 분기는 `description`에서 "만약"이 아니라 선택지 결과로만 발생
- [ ] 2000.01 시점 지도자·체제가 [GDD.md §2](./GDD.md) 표와 일치
- [ ] 수치(사상자·금액)는 근사치 명시 또는 생략; 과장 금지

**C. 게임플레이**
- [ ] 모든 선택지에 비용이 있음(무비용 정답 금지), 국가 승리 목표(§2)와 연결된 선택지 1개 이상
- [ ] 같은 턴 동시 발동 이벤트 ≤ 2 (오버라이드 규칙 적용 후)
- [ ] 텍스트 길이: `title` ≤ 40자, `description` ≤ 350자, `label` ≤ 45자 (모바일 모달 기준, [UI_UX_SPEC.md §5.3](./UI_UX_SPEC.md))

**D. 민감성 리뷰 훅 ([PLAYER_EXPERIENCE.md](./PLAYER_EXPERIENCE.md) 연계)**
- [ ] 실제 테러·재난 희생자를 게임적 보상 수단으로 묘사하지 않음 (예: "참사를 이용해 지지율 확보"는 비용·도덕적 대가와 함께만 제시)
- [ ] 특정 민족·종교 집단을 일반화한 적대 서술 없음; 테러 주체는 조직명으로 특정
- [ ] 이미지: 식별 가능한 실존 인물 얼굴·희생자·유혈 없음 (§3.1)
- [ ] 콘텐츠 경고 대상(테러·학살·핵) 이벤트에 `content_warning` 태그 후보 표기 — 표시 방식은 PLAYER_EXPERIENCE.md 정책을 따름
- [ ] 영토 분쟁 지명은 중립 표기 원칙 준수 (예: 카슈미르, 대만 해협 — 국가 시점 선택지에서만 해당국 표현)
- [ ] 경보음·점멸 강도는 "경보음 완화"·광과민 옵션으로 낮출 수 있음

**E. 에셋**
- [ ] WebP 1280×720, ≤ 120KB, 하단 25% 텍스트 영역 확보
- [ ] 오디오 피크 ≤ -1 dBFS, 루프 이음새 클릭 없음, LUFS 기준(BGM -20, SFX -14) 충족
- [ ] 모든 에셋이 본 문서 매니페스트(§3.3/§3.4/§4.2)에 등록되고 상태 갱신됨

### 5.3 진행 추적
- 매니페스트 상태 값: `planned` → `fact_checked` → `authored` → `validated` → `asset_ready` → `reviewed` → `shipped`.
- 마일스톤 제안: **M1** Act1 18건 완성 + P0 이미지·P0 오디오 → **M2** 고정 60 + P1 이미지 → **M3** 국가 고유 60 → **M4** 범용 풀 60 + P2 에셋.
