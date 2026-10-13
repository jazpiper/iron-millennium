# 연장 통치 모드 계획 (A안: 120턴 이후 계속 플레이)

작성 2026-10-13 · 상태: A1 완료(§5.1), A2 완료(§5.2), A3 지도자 승계·막 구조 완료(§5.3, 라이벌 위협 상한은 별도), A4 완료(§5.4), A5~A8 계획 · 선행 조건: [BALANCE_PLAN.md](BALANCE_PLAN.md) B0~B5 완료

## 1. 목표와 범위

본 캠페인(2000.01~2009.12, 120턴)은 그대로 둔다. 120턴을 마치면 지금처럼 결과 보고서가 나오고, 플레이어가 원하면 같은 세계를 이어서 통치한다. 2010년 이후는 실제 역사가 아니라 **대체 역사**다. 역사 이벤트·실존 지도자 없이 조건부 이벤트, 절차형 위기, 월드 AI, LLM 서사로 굴러간다.

- 공식 등급은 120턴 시점에 확정하고 이후 바뀌지 않는다. 연장 모드는 별도 기록만 남긴다.
- 턴 상한은 두지 않는다. 다만 성능·저장 크기 검증은 T600(50년)까지 한다.
- 2010년대 실제 역사 시나리오는 이 문서 범위가 아니다(§9 B안 DLC).

밸런스 계획이 먼저 끝나야 하는 이유: 지금은 모든 국가가 24~36턴 안에 안정도 100%에 붙고 GDP가 직선으로 오른다. 이 상태로 턴만 늘리면 의미 없는 턴이 늘어날 뿐이다.

## 2. 지금 120턴에 묶여 있는 곳

| 구분 | 위치 | 121턴부터 생기는 문제 |
|---|---|---|
| 종료 판정 | `GameSessionController.kt:61` `MAX_TURNS`, `:400` `campaignOver` | 120턴에서 무조건 게임 종료 |
| 저장 클램프 | `SaveSlotService.kt:227-229` `coerceIn(2000,2009)`, `coerceIn(1,120)` | T121 저장이 조용히 T120/2009로 기록됨 |
| DB 검증 | `DatabaseModels.kt:69-71` `require(year in 2000..2009)`, `require(turn in 1..120)` / `Schema.kt:88,156` CHECK `year ≤ 2009` | 121턴 저장 시 예외 |
| 자동 저장 이름 | `GameSessionController.kt:726` `coerceAtMost(2009)` | 연도 표기 고정 |
| CLI | `CliArgs.kt:28,52` `--turns` 1..120 | 헤드리스 연장 검증 불가 |
| UI 하드코딩 | `DashboardPresenter.kt:58`, `SessionState.kt:24`, `DashboardState.kt:12`, `ScorecardRenderer.kt:26`, `Main.kt:341,413` | "N/120" 표기 |
| 지도자 | `LeaderProfile.kt:265` `coerceIn(1,120)`, 재임 구간 다수가 `..120` | 2009년 지도자가 영구 집권, 선거 없음(`WorldAiEngine.kt:686`) |
| 막 구조 | `DomainModels.kt:7-11` Act 1~4, `IronMillenniumEngine.kt:28-33` | T121 이후 계속 Act 4 |
| 막 충격 | `IronMillenniumEngine.kt:81-126` (마지막 T112~113) | 거시 충격이 사라짐 |
| 이벤트 | `CrisisDirector.selectEvent`: 미해결 이벤트만, 한 번 해결하면 재등장 없음 | 날짜 이벤트 60건 소진, 조건부 60건도 곧 소진 → 위기 없음 |
| 역사 앵커 | `HistoricalAnchor.kt:196` 창이 T110에 끝남 | 이후 앵커 없음(문제는 아님) |
| 라이벌 위협 | `SimulationFormulas.kt:200` `calculateRivalThreatIndex` 턴에 비례, 상한 없음 | 장기전에서 위협 지수가 끝없이 커짐 |
| 기술 | `Discipline.kt:20` Tier 4 = T105~120이 마지막 | 연구할 것이 없음 |
| 기록 증가 | `engine.history` 전체를 `session_extras_json`에 매 저장마다 기록(턴당 약 1KB) / `turn_histories` 행 무제한, 행마다 누적 `eventFlags` 전체 | 저장 크기 선형, 누적 쓰기량 제곱 증가 |
| 조약 | 만료 조약을 목록에서 지우지 않음(`isExpired`로 읽을 때만 거름) | 목록이 계속 늘어남. `WorldAiEngine.kt:285`가 만료 조약까지 중복 검사에 넣어 같은 조약 재체결을 막는지 확인 필요 |
| LLM | `SystemPromptBuilder.kt:67` "(2000-2010)" 고정, `AiBriefingCoordinator.kt:119` `turn >= maxTurns`면 선행 생성 중단 | 연장 구간 서사 시대 착오, 선행 생성 꺼짐 |

## 3. 설계

### 3.1 세션 단계

`gameOver: Boolean`을 세션 단계로 바꾼다.

```
CAMPAIGN (T1~120) ──120턴 완료──▶ CAMPAIGN_COMPLETE ──"계속 통치"──▶ EXTENDED (T121~)
       │                               │                                │
       └──정권 붕괴/안정도 0──▶ ENDED ◀──"종료"────────┘◀──붕괴 또는 "은퇴"──┘
```

- `CAMPAIGN_COMPLETE`: 결과 보고서 화면. 공식 점수를 이 시점에 고정해 저장한다.
- 기존 저장의 `gameOver=true`는 120턴 이상이면 `CAMPAIGN_COMPLETE`로, 그보다 이르면 `ENDED`로 읽는다. 값은 `session_extras_json`에 들어가므로 스키마는 바뀌지 않는다.
- `MAX_TURNS`는 `CAMPAIGN_TURNS = 120`으로 이름을 바꾸고 "공식 점수 확정 시점"이라는 뜻으로만 쓴다.
- CLI: 결과 보고서에서 `continue`(계속 통치), `retire`(은퇴). `--turns` 상한은 600으로 올린다.

### 3.2 연장 구간 콘텐츠

**절차형 위기.** 이벤트 데이터에 `recurrence` 필드를 추가한다(`cooldownTurns`, `extendedOnly`). 연장 구간에서는 조건부 이벤트가 쿨다운(기본 24턴)이 지나면 다시 나온다. 여기에 경기 침체, 원자재 충격, 국경 분쟁, 금융 위기, 대규모 재해, 정권 스캔들 같은 템플릿형 위기 약 30종을 더한다. 선택지 수치는 국가 규모(GDP·예산)에 비례하도록 데이터에 계수로 적는다. LLM은 서사만 쓰고 숫자는 정하지 않는다는 원칙은 그대로다.

**거시 충격.** 밸런스 계획에서 넣는 경기 순환·확률형 충격 생성기를 연장 구간에서도 그대로 쓴다. 막 충격(T112~113까지)을 대신한다.

**지도자 승계.** 국가별 임기(대통령제 48·60개월, 의원내각제 평균 45개월 등)를 데이터로 두고, 임기가 끝나면 선거 또는 승계를 굴린다. 결과는 게임 시드에서 나온 턴별 RNG와 해당 국가의 안정도·대외 관계로 정한다. 후임은 **가상 인물**이다. 국가별 가상 이름 풀과 이념 변동폭을 데이터로 두어 실존 인물이 등장하지 않게 한다. 구글플레이 정책 위험도 이렇게 줄인다.

**막 구조.** `Act.EXTENDED`("Act 5: 대체 역사") 하나를 추가한다. 막 체크포인트 슬롯(11~13)은 그대로 두고 연장 구간에는 만들지 않는다.

**라이벌 위협 상한.** `calculateRivalThreatIndex`의 턴 항을 T120 값에서 멈추고, 연장 구간에는 월드 AI 상태(전쟁·긴장도)에서 나온 항만 움직이게 한다.

**기술.** Tier 4 이후에는 분야별 **반복 연구**(레벨마다 비용 1.25배, 효과 체감, 기존 GDP 보너스 상한 0.008 유지)를 연다. 새 기술 노드는 만들지 않는다. Tier 5 콘텐츠는 B안 몫이다.

### 3.3 점수

- **공식 등급:** 120턴 시점의 `getEndingScorecard()` 결과를 저장하고 이후 고치지 않는다.
- **연장 기록:** 최근 120턴 창으로 같은 공식(`SimulationFormulas.kt:236-295`)을 다시 계산해 "최근 10년 통치 평가"로 보여 준다. 창을 고정하는 이유는 영역별 상한(250/200/250/150/150)이 누적 평균에서 포화되지 않게 하려는 것이다. 추가로 통치 기간, 최고 GDP, 최장 평화 기간을 기록한다.
- 이를 위해 `getEndingScorecard()`가 전체 `history` 평균 대신 창 범위를 받도록 바꾼다.

### 3.4 기록 증가 상한

| 대상 | 지금 | 바꿀 방식 |
|---|---|---|
| `engine.history` | 전체 저장 | 최근 120개만 유지 + 공식 점수 계산용 누적 합계는 120턴에 고정 저장 |
| `turn_histories` | 무제한 | 슬롯당 최근 240행 유지, `commitTurn` 트랜잭션 안에서 오래된 행 삭제 |
| `turn_histories.eventFlags` | 행마다 누적 전체 | 그 턴에 추가된 플래그만 저장(읽을 때 누적) |
| 만료 조약 | 목록에 남음 | 턴 처리 때 만료 조약 제거. 재체결 차단 여부를 먼저 테스트로 확인 |

목표: T600 저장 파일이 T120 저장의 2배를 넘지 않고, 턴 처리 시간이 T120과 같다.

### 3.5 LLM

- 연장 구간용 고정 프롬프트를 따로 둔다: `Iron Millennium GM (2010+, alternate history). Write in Korean.` 그리고 "2010년 이후 실제 사건·인물을 언급하지 않는다" 한 줄을 더한다. 프롬프트 캐시는 단계가 바뀔 때 한 번만 다시 채운다. 입력 400토큰 상한은 `PromptBudgetTest`로 다시 검증한다.
- `AiBriefingCoordinator.kt:119`의 선행 생성 중단 조건은 세션 단계 기준으로 바꾼다.
- `[STATE]`의 연도 표기는 `TurnClock`을 그대로 쓴다(상한 없음).

## 4. 스키마 변경 (승인 필요)

`Schema.kt:88,156`의 CHECK `year ≤ 2009`와 `DatabaseModels.kt:69-71`의 `require`를 풀어야 한다. SQLite는 CHECK를 수정할 수 없으므로 v3→v4 마이그레이션에서 `save_games`·`turn_histories`를 다시 만든다(v3 마이그레이션과 같은 방식). DB 스키마 변경이므로 구현 전에 따로 승인을 받는다. → 2026-10-13 승인, A1에서 구현(`turn_histories`에는 연도 CHECK가 없어 `save_games`만 다시 만든다).

## 5. 작업 단계

| 단계 | 내용 | 주요 파일 | 완료 기준 |
|---|---|---|---|
| A1 (완료, §5.1) | 세션 단계, `continue`/`retire`, 클램프·하드코딩 제거, 스키마 v4 | `GameSessionController`, `SaveSlotService`, `DatabaseModels`, `Schema`, `CliArgs`, `Main`, 화면 3종 | T121 저장·로드·재개 왕복 테스트 통과, 기존 v3 저장이 그대로 열림 |
| A2 (완료, §5.2) | 기록 상한(§3.4), 만료 조약 정리 | `IronMillenniumEngine`, `TurnStateCodec`, `TurnHistoryDao`, `WorldAiEngine` | T600 헤드리스 진행에서 저장 크기·턴 시간 목표 충족 |
| A3 (지도자·막 완료, §5.3) | 지도자 승계, 라이벌 위협 상한, `Act.EXTENDED` | `LeaderProfile`, `WorldAiEngine`, `SimulationFormulas`, `DomainModels`, 데이터 파일 | 같은 시드면 승계 결과 동일, 실존 인물 이름이 연장 구간에 나오지 않음 |
| A4 (완료, §5.4) | 이벤트 재등장, 절차형 위기 30종 | `CrisisDirector`, `data/events/*`, `DATA_SCHEMA.md` | T121~240 동안 위기 없는 턴 비율 ≤ 50% |
| A5 | 반복 연구 | `ResearchManager`, `TechCatalog` | 반복 연구 효과가 상한 안에 머묾 |
| A6 | 점수 창, 연장 기록 화면 | `IronMillenniumEngine.getEndingScorecard`, `ScorecardRenderer` | 120턴 공식 등급이 연장 후에도 그대로 |
| A7 | LLM 연장 프롬프트 | `SystemPromptBuilder`, `AiBriefingCoordinator` | `PromptBudgetTest` 통과, 선행 생성이 T121 이후에도 동작 |
| A8 | 문서·테스트 정리 | 아래 §6 | 전체 테스트 통과 |

A1과 A2를 먼저 하고, A3~A7은 서로 독립이라 병렬로 진행할 수 있다.

### 5.1 A1 결과 (2026-10-13 완료)

- **세션 단계:** `SessionPhase`(`CAMPAIGN`·`CAMPAIGN_COMPLETE`·`EXTENDED`·`ENDED`)가 `gameOver`를 대신한다. `SessionState.isGameOver`는 "턴을 진행할 수 없는 단계"를 뜻하는 계산 속성으로만 남겼다. 공식 점수는 `CAMPAIGN_COMPLETE`(또는 붕괴) 때 한 번 계산해 extras `officialScorecard`에 저장하고 다시 계산하지 않는다. `GameSessionController.continueCampaign()`/`retire()`가 단계를 바꾸고 자동 저장에 기록한다. `MAX_TURNS`는 `CAMPAIGN_TURNS = 120`(`TurnClock.CAMPAIGN_TURNS`)으로 바꿨다.
- **클램프·하드코딩:** 저장 연도·턴 클램프, 자동 저장 이름의 2009 상한, `SaveGameRecord`의 상한 검사를 지웠다. 화면 턴 표기는 `TurnClock.turnLabel`(`Turn n/120` → `연장 N년차 (Turn n)`)로 모았다. `AiBriefingCoordinator`의 선행 생성 중단은 `CAMPAIGN` 단계의 120턴에만 걸린다.
- **스키마 v4:** `save_games`를 다시 만들어 `check_year`를 `current_year >= 2000`으로 바꿨다. v3 재생성과 같은 함수(`Schema.rebuildSaveGames`)를 쓰고 한 트랜잭션 안에서 끝난다. 옛 코드로 만든 실제 v3 파일(`core/ui/src/test/resources/fixtures/v3_legacy_saves.db`)로 마이그레이션과 단계 판정(T120 완료 → `CAMPAIGN_COMPLETE`, T6 붕괴 → `ENDED`)을 검사한다.
- **CLI:** 결과 보고서에서 `continue`/`retire`를 받는다. `--turns` 상한은 600이고, 120보다 큰 값만 결과 보고서 뒤에 자동으로 계속 통치한다(기본 `--playthrough`는 지금처럼 결과 보고서에서 멈춤). `--resume`으로 `CAMPAIGN_COMPLETE` 세이브를 열면 결과 보고서와 선택지가 나온다.
- **연장 구간 동작:** 지금 규칙 그대로 계속 진행한다. 지도자는 2009년 인물이 남고(`LeaderProfile` 클램프), 막은 Act 4에 머물며 날짜 이벤트는 더 나오지 않는다. 이 부분은 A3~A7 몫이다.
- **검증:** 전체 테스트 596개 통과. `:app:balanceReport` 요약과 50개 실행 CSV가 변경 전과 바이트 단위로 같다(T1~120 밸런스 불변). KOR 헤드리스(시드 무작위, JVM 기동 포함) 기준선은 아래와 같다. A2의 비교 기준으로 쓴다.

| 턴 | 실행 시간 | DB 파일 | 슬롯 0 extras | 슬롯 0 world | 슬롯 0 `turn_histories` |
|---|---|---|---|---|---|
| T120 | 3.4초 | 1.53MB | 111KB | 40KB | 120행, 56KB |
| T240 | 2.3초 | 1.87MB | 216KB | 40KB | 240행, 125KB |
| T360 | 3.5초 | 2.20MB | 321KB | 40KB | 360행, 199KB |

extras는 턴당 약 0.9KB(`engineHistory`), 히스토리 행은 누적 플래그 때문에 행당 크기가 점점 커진다. §3.4의 상한이 이 두 가지를 겨냥한다.

### 5.2 A2 결과 (2026-10-13 완료)

- **엔진 히스토리 창:** `IronMillenniumEngine.history`는 최근 120개(`HISTORY_WINDOW`)만 남기고, extras `engineHistory`도 그만큼만 저장한다. 120개보다 긴 옛 저장은 불러올 때 마지막 120개만 쓴다. 창 크기가 캠페인 길이와 같아서 T1~120에서는 전체 히스토리와 똑같고, 점수표·밸런스 하네스 결과도 바뀌지 않는다. T121부터 `getEndingScorecard()`는 자연히 최근 120턴 평균이 된다(A6의 "최근 10년 통치 평가"가 이 창을 쓴다). 공식 등급은 A1의 `officialScorecard`가 이미 고정하므로 §3.4의 "누적 합계 고정 저장"은 따로 만들지 않았다. 통치 기간·최고 GDP·최장 평화 기간 같은 연장 기록 집계는 A6에서 정한다.
- **`turn_histories` 상한:** 슬롯당 최근 240행(`GameStateRepository.MAX_TURN_HISTORIES`)만 남긴다. `commitTurn`·`recordTurnHistory`·`saveGameWithHistories`·`copyTurnHistories`가 같은 트랜잭션 안에서 오래된 행을 지운다. 옛 저장에 240행을 넘는 슬롯이 있으면 다음 쓰기 때 정리된다.
- **플래그 증분 저장:** `event_flags_json`에 그 턴에 추가된 플래그만 `{"added":[...]}`로 쓰고, 읽을 때 턴 순서로 누적해 지금처럼 전체 목록을 돌려준다. JSON 배열은 "그 턴의 전체 목록"으로 읽으므로 누적 배열이 든 옛 행도 그대로 맞게 읽힌다. 형식은 첫 글자(`[`/`{`)로 가르고 스키마는 바꾸지 않았다(v4 유지). 정리로 맨 앞 행이 바뀌거나 중간 턴을 다시 쓰면 다음 행을 전체 배열로 다시 써서 누적이 끊기지 않는다.
- **만료 조약:** 먼저 테스트로 확인한 결과 `WorldAiEngine.kt:285`의 중복 검사는 이미 `!isExpired(turn)`로 만료 조약을 빼고 있어 재체결을 막지 않았다(`TreatyExpiryTest`). 월드 단계 시작 때 만료 조약을 `activeTreaties`에서 지우도록 바꿨다. 지금 코드에는 `expiresTurn`을 넣는 곳이 없어 모든 조약이 무기한이므로 이 정리는 현재 실행 결과에 영향을 주지 않는다.
- **검증:** 전체 테스트 606개 통과(새 테스트: 플래그 증분·옛 누적 행·240행 상한·복사 정리·중간 턴 교체, 조약 만료 2건, T121·T300 저장/로드 재현과 히스토리 창, 긴 옛 `engineHistory` 로드). `:app:balanceReport` 요약과 50개 실행 CSV가 변경 전과 바이트 단위로 같다.

헤드리스 측정(`--playthrough --mock-llm --turns=N`, 시드 무작위, JVM 기동 약 0.5초 포함). A1 열은 같은 장비에서 A1 커밋을 빌드해 함께 잰 값이다. 히스토리 크기는 슬롯 0 행의 텍스트 컬럼 길이 합이라 §5.1 표와 재는 방법이 다르다.

| KOR | 실행 시간 (A1 → A2) | DB 파일 | 슬롯 0 extras | 슬롯 0 `turn_histories` |
|---|---|---|---|---|
| T120 | 1.78초 → 1.64초 | 1.37MB → 1.36MB | 111KB → 111KB | 120행 39KB → 120행 32KB |
| T240 | 2.06초 → 2.07초 | 1.71MB → 1.44MB | 216KB → 107KB | 240행 108KB → 240행 71KB |
| T360 | 3.18초 → 2.71초 | 2.05MB → 1.45MB | 321KB → 106KB | 360행 183KB → 240행 77KB |
| T600 | 6.42초 → 3.97초 | 2.72MB → 1.46MB | 535KB → 109KB | 600행 332KB → 240행 78KB |

- **저장 크기 목표 충족:** T600 DB는 T120의 1.08배다(목표 2배 이하). T240 이후로는 extras·히스토리가 거의 늘지 않는다. world 상태는 두 버전 모두 약 40KB로 일정하다.
- **턴 시간 목표 충족:** 턴당 한계 시간은 T1~120 약 6~7ms, T120~600 약 5~6ms, T360~600 약 5ms다. A1은 T120~600이 약 11ms였다(저장마다 커지는 extras 직렬화와 누적 플래그 행 때문).
- **USA:** T120 1.16초·1.37MB, T240 1.90초·1.45MB(extras 112KB, 240행), T360 2.52초·1.46MB. `--turns=600`은 세 번 모두 T389~419에서 정권 붕괴로 끝났고 DB는 1.46MB였다. A1도 T417에서 붕괴했다(2.22MB). 붕괴 자체는 연장 구간 밸런스 문제로 A2 범위 밖이다. KOR도 A1 측정 중 한 번 T571에서 붕괴했다.

### 5.3 A3 결과: 지도자 승계와 막 구조 (2026-10-13 완료)

라이벌 위협 상한은 다른 작업 갈래가 맡아 이 절에 넣지 않았다.

- **T121 인계:** T120까지는 지금과 같은 역사 일정(§3.5 분기 포함)을 쓴다. T121에 NPC 주요국 9개 정부가 T120 정부와 같은 성향의 가상 인물에게 넘어간다. 인수 표의 "실존 인물 이름이 연장 구간에 나오지 않음"을 지키려고 임기 끝까지 실존 인물을 두지 않았다. 인계받은 지도자는 실제 다음 선거 달력(GBR 2010.05, JPN 2010.06, BRA 2011.01, RUS·FRA 2012.05, CHN 2012.11, USA 2013.01, KOR 2013.02, DEU 2013.09, IND 2014.05)까지 집권한다.
- **데이터:** `data/leaders/succession.json`에 국가별 체제, 임기(개월)와 변동폭, 연임 한도, 첫 선거 턴, 이념 범위·변동폭, 전략 목표, 가상 이름 16개를 둔다. 파일이 없거나 깨지면 현직이 그대로 남는다(턴 처리는 실패하지 않음).
- **판정:** 임기가 끝난 턴에 (게임 시드, 국가, 턴)으로 난수를 만들고 안정도와 다른 주요국과의 평균 관계를 넣어 선거·승계를 정한다. 식과 체제별 규칙은 [WORLD_AI_DIPLOMACY_INTEL.md §3.5](../WORLD_AI_DIPLOMACY_INTEL.md) 끝에 적었다. 후임 개성 벡터는 이념값 하나에서 만들고, 이름은 시드로 섞은 순서대로 써서 16명을 다 쓰기 전에는 반복되지 않는다.
- **저장:** 지도자 이름은 지금처럼 `WorldState.leaders`(국가 → 이름)에 있고, 연장 구간 NPC의 임기 정보(이름, 이념값, 이름 순번, 연임 횟수, 다음 선거 턴)는 새 필드 `WorldState.leaderTerms`에 `leaderTerms` 키로 저장한다. 이 키가 없는 T121 이후 옛 저장은 다음 월드 단계에서 `leaders`의 현직을 기준으로 인계해 임기를 만든다(선거 턴은 달력에서 다음 차례). 캠페인 동안 `leaderTerms`는 비어 있다.
- **플레이어:** GDD·PLAYER_EXPERIENCE에 연장 구간 플레이어 선거 규칙이 없고, WORLD_AI_DIPLOMACY_INTEL §2.2는 플레이어 국가 지도자 교체를 국내 정치 모듈 몫으로 둔다. 그래서 플레이어는 선거 없이 계속 집권하고, 플레이어 국가의 `leaders` 항목은 손대지 않는다.
- **다른 판정의 지도자:** T121부터 UN 표결, 거부권 예상, 외교 제안 수락, NPC 전쟁 판정이 모두 집권 중인 가상 지도자의 프로필을 쓴다. `LeaderProfileCatalog.getProfile`의 `coerceIn(1,120)` 고정을 지우고, 역사 일정만 돌려주는 `historicalProfile`(T121부터 null)을 따로 두었다. 연장 구간의 $D_{lead}$는 0이다.
- **표시:** 교체는 `LEADER_CHANGE` 다이제스트 레코드로 남고 브리핑 [국제 동향]에 `• USA 지도자 교체: 이름 (사유)`로 나온다. 헤드리스 진행은 T121부터 교체마다 `[지도자]` 줄을 찍는다.
- **막 구조:** `Act.EXTENDED`("Act 5: 대체 역사")를 더했고 T121부터 쓴다. 막 체크포인트(11~13)는 37·73·105턴에만 있어 연장 구간에는 생기지 않는다.
- **검증:** 전체 테스트 653개 통과. 새 테스트는 데이터 적재와 이름 검사(역사 지도자 이름과 단어 단위로도 겹치지 않음), 캠페인 동안 임기 없음, T121 인계와 플레이어 유지, 임기 달력과 연임 한도, 같은 시드 재현과 다른 시드 차이, T200 코덱 왕복 재현, 임기 없는 옛 T300 저장의 임기 유도, 프로필 범위, 막 전환, 그리고 세션 저장·로드(T200 저장 → T260까지 같은 후임)다. `:app:balanceReport` 요약과 100개 실행 CSV가 변경 전과 바이트 단위로 같다(T1~120 불변). KOR·USA·JPN `--playthrough --mock-llm --turns=360`이 모두 T360까지 진행했고 국가마다 교체가 27~30회 나왔다.

KOR 헤드리스 승계 기록 일부(시드 무작위):

```
[지도자] 2010.01 USA: 버락 오바마 (Barack Obama) → 다이앤 코벌리 (Diane Coverley)
[지도자] 2012.05 FRA: 앙투안 브레비에르 (Antoine Breviere) → 마리클레르 보주르 (Marie-Claire Beaujour) (선거로 정권 교체)
[지도자] 2013.01 USA: 다이앤 코벌리 (Diane Coverley) → 새뮤얼 트렌섬 (Samuel Trentham) (선거로 정권 교체)
[지도자] 2017.11 CHN: 줘원한 (Zhuo Wenhan) → 위안즈헝 (Yuan Zhiheng) (지명 후계자 승계)
[지도자] 2018.05 RUS: 바딤 스베틀로프 (Vadim Svetlov) → 마리나 콜체바 (Marina Koltseva) (지명 후계자 승계)
[지도자] 2021.01 USA: 새뮤얼 트렌섬 (Samuel Trentham) → 조너선 레이크먼 (Jonathan Rakeman) (여당 후보 당선)
```

- **남은 문제:** NPC 안정도(`WorldState.stability`)는 지금 75로 고정이라 승계 판정에서는 관계 항과 연임 피로만 실제로 움직인다. NPC 안정도를 움직이는 일은 이 단계 범위 밖이다. 가상 이름 풀은 알려진 정치인 이름을 피해 골랐지만 출시 전 사람이 한 번 더 검수해야 한다(§7).

### 5.4 A4 결과 (2026-10-13 완료)

- **재등장:** 이벤트 데이터에 선택 필드 `recurrence`(`cooldown_turns`, `extended_only`)를 더했다. JSON 키는 기존 데이터처럼 snake_case다. 연장 구간에서는 날짜·국가 조건이 없는 조건부 이벤트가 마지막 해결 턴부터 쿨다운(필드가 없으면 24턴)이 지나면 다시 나온다. 날짜 이벤트와 국가 고유 이벤트는 다시 나오지 않는다. 다시 뽑힌 이벤트는 해결 목록에서 빠지므로 `resolve()`가 또 받아 준다. 마지막 해결 턴은 extras `eventLastResolved`에 저장하고, 이 키가 없는 옛 저장은 기록이 없는 것으로 본다. 캠페인에서도 해결 턴을 기록하므로 T110에 해결한 이벤트는 T134부터 다시 나올 수 있다.
- **절차형 위기 32종:** `data/events/events_extended_procedural.json`, 모두 `extended_only: true`다. 경제 8(경기 침체, 원자재 폭등, 은행 유동성 위기, 통화 급락, 부동산 거품, 공급망 차질, 신용등급 하향, 청년 실업), 사회 8(대지진, 태풍·범람, 감염병, 난민, 총파업, 화학단지 폭발, 가뭄·폭염, 반정부 시위), 정치 5(뇌물 스캔들, 집권당 내분, 예산 교착, 선거 부정 의혹, 지도자 건강 이상설), 첩보 3(사이버 공격, 산업 스파이, 허위정보 공작), 군사 4(국경 충돌, 함정 충돌, 주변국 군비 증강, 탄약고 폭발), 외교 3(보복 관세, 공관 피습, 제재 동참 압박), 기술 1(통신망 장애)이다. 모두 가상 상황이며 2010년 이후 실제 사건이나 실존 인물은 나오지 않는다. 14종은 `phase_extended`만 요구하고(쿨다운 36턴) 나머지 18종은 상황 플래그를 요구한다(24턴).
- **규모 계수:** 선택지의 돈은 `money_gdp_share`(연 GDP 대비 비율, −0.006~+0.002)로 적는다. `CrisisDirector`가 위기를 고를 때 그 나라 GDP를 곱해 `money_delta`로 바꾸고, 난이도 배율은 그 다음에 건다. 모달, 지불 가능 판정, 적용값이 같은 숫자를 본다.
- **수치 규칙:** `scripts/events/extended_procedural_builder.py`가 원래 안정도 값으로 파일을 만들고 `rebalance_events.py`가 B2 규칙을 적용한다. 스크립트는 `index.json`의 `balance_files`에 변환한 파일을 기록하므로 새 파일만 변환하고 다시 돌려도 바뀌는 것이 없다. 32종 통계: 안정도 평균 −1.09, 여론 평균 −0.16, 야당 압력 평균 2.09(선택지의 38%), 첫 선택지 편향 −0.14(종합 효과 −0.28sd). 전체 212건은 안정도 −0.84, 종합 편향 +0.07sd다. `EventChoiceBalanceTest`가 연장 전용 여부, GDP 계수, 평균 범위를 함께 검사한다.
- **선택:** 연장 구간에서는 `phase_extended` 플래그가 켜지고, 후보마다 가중치 `1 + 2 × (상황 플래그 수)`로 뽑는다. 상황에 맞는 위기가 기본 위기보다 세 배 자주 나온다. 같은 게임 시드·턴이면 결과가 같다. 새 상황 플래그는 `state_unemployment_high`, `state_treasury_low`, `state_opposition_high`다.
- **월간 위기 확률 0.65(계획에 없던 추가):** 처음 구현에서는 후보가 늘 있어서 T121~240 동안 매달 위기가 나왔다(위기 없는 턴 0%). 그 결과 KOR 시드 42의 야당 압력이 48까지 쌓였다. 캠페인 하네스(10개국 × 시드 10)에서는 위기 없는 턴이 평균 36%(24~50%)였다. 그래서 연장 구간에서 위기가 나올 확률을 그 값에 맞춘 0.65로 두었다(`CrisisDirector.EXTENDED_CRISIS_CHANCE`, 같은 시드 RNG).
- **측정 (T121~240 위기 없는 턴 비율, 목표 ≤ 50%):**

| 측정 | KOR | USA | BRA | JPN | IND | DEU |
|---|---|---|---|---|---|---|
| `ExtendedCrisisFrequencyTest`(시드 42) | 34.2% | 34.2% | 34.2% | – | – | – |
| `--playthrough --turns=240`(시드 무작위, 슬롯 0 `turn_histories`) | 39.2% | – | – | 40.8% | 40.0% | 31.7% |

  절차형 위기는 연장 구간 위기의 약 40%다(시드 42: KOR 31/79, USA 35/79, BRA 33/79). 시드 42의 T121 이후 최저 안정도는 KOR 20.2(T120에 이미 21), USA 45.3, BRA 28.8이고 붕괴는 없었다. 헤드리스 4개국 모두 T240까지 갔다.
- **검증:** 전체 테스트 652개 통과(새 테스트: `CrisisRecurrenceTest` 7건, `ExtendedCrisisFrequencyTest`, `EventChoiceBalanceTest`·`DatabaseModuleTest` 확장). `:app:balanceReport` 요약과 CSV 100개가 변경 전과 바이트 단위로 같다(T1~120 불변).
- **남은 것:** 연장 구간 안정도는 BRA가 30대에 머무는 등 캠페인 후반보다 조금 낮다. 연장 구간 밸런스 하네스가 생기면 확률 0.65와 쿨다운을 다시 본다. 이벤트 일러스트(`assets/events/proc_*.webp`)는 아직 없고 폴백 키로 표시된다.

## 6. 테스트

- **120을 가정하는 기존 테스트(24개 파일)를 검토한다:** `CliArgsTest`, `PresentationIntegrationTest`, `Tier1/2/4 Phase3*`, `PromptBudgetTest`, `EngineCalibrationTest`, `StateSerializationTest`, `WorldPhaseBehaviorTest`, `GameBalanceSimulationTest`, `DatabaseModuleTest`, `TurnEngineCouplingTest`, `WorldAiE2ETest`, `ScreenPresentersTest`, `TurnEngineIntegrationTest`, `GameSessionControllerTest`, `MajorNationAgentTest`, `Adversarial*StressTest`, `AnsiBunkerRendererLayoutTest`, `CovertOpsEngineTest`, `GameSessionControllerProjectsAndAudioTest`. 120턴 종료 동작은 `CAMPAIGN_COMPLETE` 기준으로 바꾸고 나머지는 그대로 둔다.
- **새 테스트:**
  - T120에서 `continue` 후 T121 저장·로드 결정성
  - T600 헤드리스 진행(저장 크기, 턴 시간, 정권 붕괴 시 종료)
  - 승계 결정성
  - 이벤트 쿨다운
  - 공식 등급 고정
  - v3 저장의 v4 마이그레이션
- **헤드리스 검증:** 10개국 `--playthrough --turns=360`.

## 7. 위험과 결정할 것

- **스키마 v4 승인(§4):** 구현 전에 받아야 한다.
- **이벤트 콘텐츠 분량:** 절차형 위기 30종이 연장 구간을 버틸 만큼인지는 A4 뒤 플레이테스트로 판단한다. 부족하면 템플릿을 늘린다. LLM이 수치를 정하게 하는 방식은 쓰지 않는다.
- **가상 지도자 이름:** 실존 인물과 우연히 같은 이름이 나오지 않도록 이름 풀을 검수한다.
- **턴 상한:** 상한 없이 가되, T600 이후 문제가 보이면 상한을 둘지 다시 정한다.
- **밸런스 의존:** 밸런스 계획의 안정도·GDP 개선이 연장 구간에도 효과가 있어야 한다. 밸런스 검증 지표에 T121~240 구간을 추가한다.

## 8. 하지 않는 것

- 2010년 이후 실제 역사 이벤트·실존 지도자
- 새 기술 티어
- 연장 구간용 막 체크포인트 슬롯
- 120턴 공식 등급의 재계산

## 9. 후속 작업: B안 DLC (2010~2019 역사 시나리오)

A안과 별개로 2010년대 실제 역사를 다루는 확장을 출시 후 DLC로 남긴다.

**범위**
- 2010.01~2019.12 역사 이벤트 약 140건
- 2010년대 실존 지도자 프로필
- Tier 5 기술
- 5·6막과 해당 체크포인트 슬롯
- 시나리오 시작점 두 가지: 2009년 결과에서 이어하기, 2010년 새로 시작
- 밸런스 재검증(T240)

**정책 위험.** 사건이 최근일수록 생존 인물과 민감한 사건이 늘어난다. 구글플레이 생성형 AI 정책(앱 안 신고 기능), 실존 인물·민감 사건 조항, IARC 등급을 다시 검토해야 한다. LLM 프롬프트의 실존 인물 금지 규칙과 사실성 필터 규칙도 2010년대 사건에 맞게 늘려야 한다.

**배포.** 이벤트·지도자·기술 데이터는 Play 에셋 팩(on-demand)으로 분리한다. 모델 파일과 같은 팩 한도 안에서 관리한다.

**A안과의 관계**
- B안을 위해 A안에서 미리 만드는 것은 없다. 시나리오 팩 추상화 같은 구조는 B안 착수 때 만든다.
- 다만 A안에서 지도자 임기, 막 정의, 이벤트 재등장 규칙을 코드 상수가 아니라 데이터로 두기 때문에, B안은 대부분 데이터 추가로 끝날 가능성이 높다.
- A안의 2010년 이후 대체 역사와 B안의 실제 역사는 서로 다른 갈래다. B안 시나리오를 고르면 연장 모드 대신 B안 콘텐츠로 이어진다.

**착수 조건**
- A안이 출시되어 있을 것
- 2010년대 콘텐츠 제작 인력·일정이 확보되어 있을 것
- 정책 검토가 끝나 있을 것
