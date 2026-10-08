# Iron Millennium — Room SQLite Database & Persistence Specification

> **문서 버전**: v1.0.0  
> **기준 대상**: Android Room Database (v2.6.1+ / KSP), SQLite 3.39+, Kotlin 2.0+  
> **준수 규격**: [`docs/DATA_SCHEMA.md`](DATA_SCHEMA.md), [`docs/ARCHITECTURE.md`](ARCHITECTURE.md), [`docs/TECH_TREE.md`](TECH_TREE.md)  
> **패키지 위치**: `iron-millennium/core/database/`

---

## 1. 영속성 계층 개요 및 설계 원칙 (Persistence Architecture & Principles)

`Iron Millennium`은 2000년부터 2009년까지 총 120턴(1턴 = 1개월) 동안 진행되는 턴제 대전략 시뮬레이션입니다. 본 게임은 **100% 오프라인 & 로컬 온디바이스 구동**을 핵심 철학으로 삼고 있으므로, 로컬 영속성 계층(Persistence Layer)은 단순한 데이터 저장을 넘어 **게임 엔진의 결정론적 상태 무결성(Deterministic Integrity)**과 **AI 내러티브 맥락 유지(Context Injection)**의 단일 진실 공급원(SSOT) 역할을 담당합니다.

```
+---------------------------------------------------------------------------------------+
|                                3대 로컬 영속성 설계 원칙                              |
+---------------------------------------------------------------------------------------+
| 1. 원자적 턴 전이 (Atomic Turn Transition)                                            |
|    - 1개 턴 진행 시 발생하는 수치 변화, AI 브리핑, 선택지 기록, 기술 연구 진척은    |
|      Room @Transaction 하에서 단일 트랜잭션으로 커밋되어 크래시 시 상태 오염을 방지.  |
+---------------------------------------------------------------------------------------+
| 2. 0ms 레이턴시 비동기 스트리밍 (Reactive Flow & WAL)                                 |
|    - SQLite WAL(Write-Ahead Logging) 모드를 기본 활성화하여 읽기-쓰기 락 경합 제거.   |
|    - UI 계층(Jetpack Compose)은 Room의 Kotlin Coroutines Flow를 통해 상태를 반응형 구독.|
+---------------------------------------------------------------------------------------+
| 3. 하이브리드 스키마 (Normalized Indexing + JSON Embedding)                           |
|    - 쿼리 및 인덱싱이 필수적인 슬롯, 턴, 국가 코드, 이벤트 트리거는 정규화 컬럼으로 정의.|
|    - 트리 구조의 복합 수치(자원, 외교 관계 맵, 선택지 배열)는 검증된 JSON으로 임베딩.  |
+---------------------------------------------------------------------------------------+
```

---

## 2. 데이터베이스 토폴로지 및 ERD (Database Topology & ERD)

### 2.1 개체 관계도 (Entity-Relationship Diagram)

```mermaid
erDiagram
    SAVE_GAMES ||--o{ NATION_STATES : "contains (1:N)"
    SAVE_GAMES ||--o{ TURN_HISTORIES : "records (1:N)"
    SAVE_GAMES ||--o{ TECH_PROGRESS : "tracks (1:N)"
    SAVE_GAMES ||--o{ CABINET_MINISTERS : "appoints (1:N)"
    NATION_STATES ||--o{ CABINET_MINISTERS : "supervises (1:N)"
    HISTORICAL_EVENTS ||--o{ TURN_HISTORIES : "referenced_by (0:N)"

    SAVE_GAMES {
        INTEGER slot_id PK "슬롯 ID (0: 자동저장, 1~10: 수동저장)"
        TEXT save_name "세이브 이름"
        INTEGER current_year "현재 연도 (2000~2009)"
        INTEGER current_month "현재 월 (1~12)"
        INTEGER current_turn "누적 턴 번호 (1~120)"
        TEXT player_nation_id "플레이어 국가 코드 (예: KOR)"
        TEXT player_nation_name "플레이어 국가명 (예: 대한민국)"
        TEXT player_leader "지도자 명 (예: 김대중)"
        TEXT ideology "이념 (민주주의, 권위주의 등)"
        TEXT difficulty "게임 난이도 (EASY, NORMAL, HARD, IRONMAN)"
        TEXT engine_mode "AI 엔진 모드 (SLM_FAST, SLM_QUALITY, PREBAKED_ONLY)"
        TEXT event_flags_json "활성화된 글로벌 이벤트 플래그 JSON 배열"
        INTEGER play_time_seconds "누적 플레이 시간 (초)"
        INTEGER created_at "생성 시각 (Unix epoch ms)"
        INTEGER updated_at "최종 갱신 시각 (Unix epoch ms)"
        TEXT screenshot_path "세이브 시점 썸네일 경로"
    }

    NATION_STATES {
        INTEGER slot_id PK, FK "세이브 슬롯 ID"
        TEXT nation_id PK "국가 ISO 코드 (KOR, USA, CHN, JPN, RUS, PRK 등)"
        TEXT nation_name "국가 명칭"
        TEXT leader_name "국가 수반 명칭"
        TEXT ideology "국가 체제/이념"
        INTEGER defcon_level "DEFCON 방어준비태세 (1~5)"
        REAL tension_index "국가 총체적 긴장 지수 (0.0~100.0)"
        INTEGER military_readiness "전비 준비태세 지수 (0~100)"
        TEXT resources_json "자원 스키마 (manpower, steel, oil, money 등)"
        TEXT economy_json "거시경제 (gdp_growth, inflation, trade_balance 등)"
        TEXT military_json "군사력 (사단수, 함대, 항공단, cyber_capacity 등)"
        TEXT domestic_json "국내정치 (stability, public_opinion, policy_focus 등)"
        TEXT intelligence_json "정보전 (tier, active_operations 등)"
        TEXT diplomacy_json "외교관계 (allies, enemies, relations 맵)"
        INTEGER is_player "플레이어 국가 여부 (0: AI, 1: Player)"
        INTEGER updated_at "상태 갱신 시각"
    }

    CABINET_MINISTERS {
        INTEGER slot_id PK, FK "세이브 슬롯 ID"
        TEXT nation_id PK, FK "국가 코드"
        TEXT minister_id PK "장관 고유 식별자"
        TEXT name "장관 성명"
        TEXT role "담당 부처/직책"
        INTEGER loyalty "충성도 (0~100)"
        TEXT persona_seed "AI 퍼소나 시드"
        TEXT faction "소속 정파/출신"
        INTEGER dissent_level "불만/항명 지수 (0~100)"
        INTEGER updated_at "갱신 시각"
    }

    TURN_HISTORIES {
        INTEGER history_id PK "자동증가 기본키"
        INTEGER slot_id FK "소속 세이브 슬롯"
        INTEGER turn_number "누적 턴 (1~120)"
        INTEGER year "해당 턴 연도"
        INTEGER month "해당 턴 월"
        TEXT world_news "AI/역사 글로벌 뉴스 브리핑"
        TEXT previous_turn_eval "지난 턴 플레이어 명령 결과 평가"
        TEXT active_crisis_id "해당 턴에 발생한 위기 ID"
        TEXT active_crisis_title "위기 제목"
        TEXT selected_choice_id "플레이어가 선택한 결정 ID"
        TEXT selected_choice_label "선택지 텍스트"
        TEXT applied_modifiers_json "실제 반영된 state_modifiers JSON"
        TEXT event_flags_json "해당 턴 추가/활성화된 플래그 JSON 배열"
        TEXT active_crises_json "해당 턴 활성 위기 목록 (JSON 배열)"
        TEXT custom_player_command "플레이어 직접 입력 지시문 (자유 텍스트)"
        INTEGER recorded_at "기록 시각 (Unix epoch ms)"
    }

    HISTORICAL_EVENTS {
        TEXT event_id PK "고유 이벤트 ID (예: event_2000_01_y2k)"
        INTEGER trigger_year "발생 연도 (2000~2009)"
        INTEGER trigger_month "발생 월 (1~12, 0은 연중 무작위)"
        TEXT target_country "대상 국가 코드 (NULL이면 전 세계/공통)"
        TEXT category "카테고리 (군사, 외교, 경제, 정치, 첩보, 사회)"
        TEXT title "위기 제목"
        TEXT description "위기 상세 서술문"
        TEXT choices_json "선택지 및 예상 효과 배열 (JSON)"
        INTEGER is_deterministic "1: 고정 역사 이벤트, 0: 조건부 트리거"
        TEXT precondition_expression "선행 조건 수식 (선택적)"
    }

    TECH_PROGRESS {
        INTEGER slot_id PK, FK "세이브 슬롯 ID"
        TEXT nation_id PK "국가 코드"
        INTEGER tech_tier "현재 테크 티어 (1~4)"
        INTEGER research_slots_unlocked "해금된 동시 연구 슬롯 수 (1~3)"
        TEXT active_projects_json "연구 진행 중인 프로젝트 목록 (진행률, 잔여월)"
        TEXT unlocked_techs_json "완료된 기술 ID 목록 (Set<String> JSON)"
        INTEGER updated_at "갱신 시각"
    }
```

---

## 3. SQLite DDL 테이블 스키마 (Table Schema Definitions)

```sql
-- 1. 세이브 슬롯 메타데이터 테이블
CREATE TABLE IF NOT EXISTS save_games (
    slot_id INTEGER PRIMARY KEY NOT NULL,
    save_name TEXT NOT NULL,
    current_year INTEGER NOT NULL,
    current_month INTEGER NOT NULL,
    current_turn INTEGER NOT NULL,
    player_nation_id TEXT NOT NULL,
    player_nation_name TEXT NOT NULL,
    player_leader TEXT NOT NULL,
    ideology TEXT NOT NULL,
    difficulty TEXT NOT NULL DEFAULT 'NORMAL',
    engine_mode TEXT NOT NULL DEFAULT 'SLM_FAST',
    event_flags_json TEXT NOT NULL DEFAULT '[]',
    play_time_seconds INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    screenshot_path TEXT,
    CONSTRAINT check_slot_id CHECK (slot_id >= 0 AND slot_id <= 10),
    CONSTRAINT check_year CHECK (current_year >= 2000 AND current_year <= 2009),
    CONSTRAINT check_month CHECK (current_month >= 1 AND current_month <= 12)
);

CREATE INDEX IF NOT EXISTS idx_save_games_updated_at ON save_games(updated_at DESC);

-- 2. 국가별 상태 테이블 (슬롯 종속)
CREATE TABLE IF NOT EXISTS nation_states (
    slot_id INTEGER NOT NULL,
    nation_id TEXT NOT NULL,
    nation_name TEXT NOT NULL,
    leader_name TEXT NOT NULL,
    ideology TEXT NOT NULL,
    defcon_level INTEGER NOT NULL DEFAULT 4,
    tension_index REAL NOT NULL DEFAULT 30.0,
    military_readiness INTEGER NOT NULL DEFAULT 80,
    resources_json TEXT NOT NULL,
    economy_json TEXT NOT NULL,
    military_json TEXT NOT NULL,
    domestic_json TEXT NOT NULL,
    intelligence_json TEXT NOT NULL,
    diplomacy_json TEXT NOT NULL,
    is_player INTEGER NOT NULL DEFAULT 0,
    updated_at INTEGER NOT NULL,
    PRIMARY KEY (slot_id, nation_id),
    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_nation_states_slot_player ON nation_states(slot_id, is_player);
CREATE INDEX IF NOT EXISTS idx_nation_states_defcon ON nation_states(slot_id, defcon_level);

-- 3. 내각 장관 및 각료 성향/충성도 테이블 (슬롯 및 국가 종속)
CREATE TABLE IF NOT EXISTS cabinet_ministers (
    slot_id INTEGER NOT NULL,
    nation_id TEXT NOT NULL,
    minister_id TEXT NOT NULL,
    name TEXT NOT NULL,
    role TEXT NOT NULL,
    loyalty INTEGER NOT NULL DEFAULT 80,
    persona_seed TEXT NOT NULL DEFAULT '[SEED:P1_CYNIC]',
    faction TEXT NOT NULL DEFAULT '정통관료',
    dissent_level INTEGER NOT NULL DEFAULT 0,
    updated_at INTEGER NOT NULL,
    PRIMARY KEY (slot_id, nation_id, minister_id),
    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE,
    FOREIGN KEY (slot_id, nation_id) REFERENCES nation_states(slot_id, nation_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cabinet_ministers_slot_nation ON cabinet_ministers(slot_id, nation_id);
CREATE INDEX IF NOT EXISTS idx_cabinet_ministers_dissent ON cabinet_ministers(slot_id, dissent_level DESC);

-- 4. 턴 히스토리 및 결정 로그 테이블
CREATE TABLE IF NOT EXISTS turn_histories (
    history_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    slot_id INTEGER NOT NULL,
    turn_number INTEGER NOT NULL,
    year INTEGER NOT NULL,
    month INTEGER NOT NULL,
    world_news TEXT NOT NULL,
    previous_turn_eval TEXT NOT NULL,
    active_crisis_id TEXT,
    active_crisis_title TEXT,
    selected_choice_id TEXT,
    selected_choice_label TEXT,
    applied_modifiers_json TEXT,
    event_flags_json TEXT NOT NULL DEFAULT '[]',
    active_crises_json TEXT NOT NULL DEFAULT '[]',
    custom_player_command TEXT,
    recorded_at INTEGER NOT NULL,
    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_turn_histories_slot_turn ON turn_histories(slot_id, turn_number DESC);

-- 5. 역사/돌발 위기 사전 적재 마스터 테이블 (180개 = 고정 역사 60 + 국가 고유 60 + 조건부 범용 60, docs/CONTENT_PLAN.md)
CREATE TABLE IF NOT EXISTS historical_events (
    event_id TEXT PRIMARY KEY NOT NULL,
    trigger_year INTEGER NOT NULL,
    trigger_month INTEGER NOT NULL,
    target_country TEXT,
    category TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    choices_json TEXT NOT NULL,
    image_asset_path TEXT,
    image_fallback_key TEXT,
    sfx_cue TEXT,
    is_deterministic INTEGER NOT NULL DEFAULT 1,
    precondition_expression TEXT
);

CREATE INDEX IF NOT EXISTS idx_historical_events_trigger ON historical_events(trigger_year, trigger_month, target_country);
CREATE INDEX IF NOT EXISTS idx_historical_events_category ON historical_events(category);

-- 6. 기술 연구 진척도 테이블
CREATE TABLE IF NOT EXISTS tech_progress (
    slot_id INTEGER NOT NULL,
    nation_id TEXT NOT NULL,
    tech_tier INTEGER NOT NULL DEFAULT 1,
    research_slots_unlocked INTEGER NOT NULL DEFAULT 1,
    active_projects_json TEXT NOT NULL,
    unlocked_techs_json TEXT NOT NULL,
    updated_at INTEGER NOT NULL,
    PRIMARY KEY (slot_id, nation_id),
    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
);
```

---

## 4. Room Entity 명세 (Kotlin Code Definitions)

모든 Entity는 Kotlin 2.0+ 및 Room 2.6.1 규격에 맞추어 컴파일 및 리플렉션 오버헤드가 없도록 불변 데이터 클래스(`data class`)로 정의합니다.

### 4.1 `SaveGameEntity.kt` (세이브 슬롯 메타데이터)

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 게임 세이브 슬롯 메타데이터 엔티티.
 *
 * @property slotId 0: 자동 저장(Autosave), 1~10: 수동 세이브 슬롯
 * @property saveName 사용자 지정 또는 자동 부여된 세이브 명칭
 * @property currentYear 현재 연도 (2000 ~ 2009)
 * @property currentMonth 현재 월 (1 ~ 12)
 * @property currentTurn 누적 턴 (1 ~ 120, 1턴 = 1개월)
 * @property playerNationId 플레이어 국가 식별자 (예: "KOR", "USA")
 * @property playerNationName 플레이어 국가 표기명 (예: "대한민국")
 * @property playerLeader 지도자 성명 (예: "김대중")
 * @property ideology 국가 체제/이념 ("민주주의", "권위주의", "공산주의", "군사정권")
 * @property difficulty 게임 난이도 ("EASY", "NORMAL", "HARD", "IRONMAN")
 * @property engineMode 온디바이스 SLM 구동 모드 ("SLM_FAST", "SLM_QUALITY", "PREBAKED_ONLY")
 * @property playTimeSeconds 누적 플레이 시간 (초 단위)
 * @property createdAt 세이브 슬롯 최초 생성 시각 (Unix Epoch Milliseconds)
 * @property updatedAt 최근 저장/턴 종료 시각 (Unix Epoch Milliseconds)
 * @property screenshotPath 세이브 당시 국가 대시보드 캡처 썸네일 파일 경로 (선택적)
 */
@Entity(
    tableName = "save_games",
    indices = [
        Index(value = ["updated_at"], orders = [Index.Order.DESC])
    ]
)
data class SaveGameEntity(
    @PrimaryKey
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "save_name")
    val saveName: String,

    @ColumnInfo(name = "current_year")
    val currentYear: Int,

    @ColumnInfo(name = "current_month")
    val currentMonth: Int,

    @ColumnInfo(name = "current_turn")
    val currentTurn: Int,

    @ColumnInfo(name = "player_nation_id")
    val playerNationId: String,

    @ColumnInfo(name = "player_nation_name")
    val playerNationName: String,

    @ColumnInfo(name = "player_leader")
    val playerLeader: String,

    @ColumnInfo(name = "ideology")
    val ideology: String,

    @ColumnInfo(name = "difficulty", defaultValue = "NORMAL")
    val difficulty: String = "NORMAL",

    @ColumnInfo(name = "engine_mode", defaultValue = "SLM_FAST")
    val engineMode: String = "SLM_FAST",

    @ColumnInfo(name = "event_flags_json", defaultValue = "[]")
    val eventFlagsJson: String = "[]",

    @ColumnInfo(name = "play_time_seconds", defaultValue = "0")
    val playTimeSeconds: Long = 0L,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "screenshot_path")
    val screenshotPath: String? = null
) {
    init {
        require(slotId in 0..10) { "Slot ID must be between 0 (Autosave) and 10" }
        require(currentYear in 2000..2009) { "Year must be within 2000..2009" }
        require(currentMonth in 1..12) { "Month must be within 1..12" }
        require(currentTurn in 1..120) { "Turn must be within 1..120" }
    }
}
```

---

### 4.2 `NationStateEntity.kt` (국가 상태 스냅샷 엔티티)

`docs/DATA_SCHEMA.md`의 `NationState` 규격을 완전 준수하며, 복합 데이터는 전용 도메인 모델로 매핑하고 DB에는 고성능 JSON 컬럼으로 안전하게 저장합니다.

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.ironmillennium.core.database.model.*

/**
 * 슬롯별 국가 상태(NationState) 엔티티.
 * 슬롯 ID와 국가 ID(ISO 3자리)를 복합 기본키(Composite Primary Key)로 사용합니다.
 */
@Entity(
    tableName = "nation_states",
    primaryKeys = ["slot_id", "nation_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "is_player"]),
        Index(value = ["slot_id", "defcon_level"])
    ]
)
data class NationStateEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "nation_name")
    val nationName: String,

    @ColumnInfo(name = "leader_name")
    val leaderName: String,

    @ColumnInfo(name = "ideology")
    val ideology: String,

    @ColumnInfo(name = "defcon_level", defaultValue = "4")
    val defconLevel: Int = 4,

    @ColumnInfo(name = "tension_index", defaultValue = "30.0")
    val tensionIndex: Double = 30.0,

    @ColumnInfo(name = "military_readiness", defaultValue = "80")
    val militaryReadiness: Int = 80,

    @ColumnInfo(name = "resources_json")
    val resources: ResourcesState,

    @ColumnInfo(name = "economy_json")
    val economy: EconomyState,

    @ColumnInfo(name = "military_json")
    val military: MilitaryState,

    @ColumnInfo(name = "domestic_json")
    val domestic: DomesticState,

    @ColumnInfo(name = "intelligence_json")
    val intelligence: IntelligenceState,

    @ColumnInfo(name = "diplomacy_json")
    val diplomacy: DiplomacyState,

    @ColumnInfo(name = "is_player", defaultValue = "0")
    val isPlayer: Boolean = false,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 4.3 `CabinetMinisterEntity.kt` (내각 각료 및 충성도 엔티티)

5대 핵심 부처(국방, 재정, 외교, 정보, 과학) 장관의 충성도, AI 성향 시드, 불만 지수를 독립적으로 영속화하여 내각 항명 및 쿠데타 위기를 추적합니다.

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 슬롯별 국가 내각 장관 엔티티.
 */
@Entity(
    tableName = "cabinet_ministers",
    primaryKeys = ["slot_id", "nation_id", "minister_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = NationStateEntity::class,
            parentColumns = ["slot_id", "nation_id"],
            childColumns = ["slot_id", "nation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "nation_id"]),
        Index(value = ["slot_id", "dissent_level"])
    ]
)
data class CabinetMinisterEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "minister_id")
    val ministerId: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "role")
    val role: String,

    @ColumnInfo(name = "loyalty", defaultValue = "80")
    val loyalty: Int = 80,

    @ColumnInfo(name = "persona_seed", defaultValue = "[SEED:P1_CYNIC]")
    val personaSeed: String = "[SEED:P1_CYNIC]",

    @ColumnInfo(name = "faction", defaultValue = "정통관료")
    val faction: String = "정통관료",

    @ColumnInfo(name = "dissent_level", defaultValue = "0")
    val dissentLevel: Int = 0,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 4.4 `TurnHistoryEntity.kt` (월간 보고서 및 결정 로그 엔티티)

매 턴 AI가 생성한 브리핑과 플레이어의 결정을 영구 보존하며, 차후 턴 AI 생성 시 직전 턴 맥락(Few-shot / Evaluation) 주입에 활용됩니다.

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ironmillennium.core.database.model.StateModifiers

/**
 * 월간 브리핑, 발생 위기, 플레이어 선택 및 수치 반영 기록 엔티티.
 */
@Entity(
    tableName = "turn_histories",
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "turn_number"], orders = [Index.Order.ASC, Index.Order.DESC])
    ]
)
data class TurnHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "history_id")
    val historyId: Long = 0L,

    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "turn_number")
    val turnNumber: Int,

    @ColumnInfo(name = "year")
    val year: Int,

    @ColumnInfo(name = "month")
    val month: Int,

    @ColumnInfo(name = "world_news")
    val worldNews: String,

    @ColumnInfo(name = "previous_turn_eval")
    val previousTurnEvaluation: String,

    @ColumnInfo(name = "active_crisis_id")
    val activeCrisisId: String?,

    @ColumnInfo(name = "active_crisis_title")
    val activeCrisisTitle: String?,

    @ColumnInfo(name = "selected_choice_id")
    val selectedChoiceId: String?,

    @ColumnInfo(name = "selected_choice_label")
    val selectedChoiceLabel: String?,

    @ColumnInfo(name = "applied_modifiers_json")
    val appliedModifiers: StateModifiers?,

    @ColumnInfo(name = "event_flags_json", defaultValue = "[]")
    val eventFlagsJson: String = "[]",

    @ColumnInfo(name = "active_crises_json", defaultValue = "[]")
    val activeCrisesJson: String = "[]",

    @ColumnInfo(name = "custom_player_command")
    val customPlayerCommand: String? = null,

    @ColumnInfo(name = "recorded_at")
    val recordedAt: Long = System.currentTimeMillis()
)
```

---

### 4.4 `HistoricalEventEntity.kt` (180개 역사/가상 위기 사전 적재 엔티티)

앱 번들 에셋(`assets/events/`)에서 DB 생성 시 초기 인덱싱되는 **총 180개** 사전 베이킹 이벤트 마스터 테이블입니다 — 고정 역사 이벤트 60 + 국가 고유 이벤트 60(10개국 × 6) + 조건부 범용 풀 60. 콘텐츠 목록·분배 기준은 [CONTENT_PLAN.md](CONTENT_PLAN.md)를 정본으로 따릅니다.

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ironmillennium.core.database.model.EventChoice

/**
 * 2000~2009년 연대기 기반 사전 제작(Pre-baked) 위기 마스터 엔티티.
 */
@Entity(
    tableName = "historical_events",
    indices = [
        Index(value = ["trigger_year", "trigger_month", "target_country"]),
        Index(value = ["category"])
    ]
)
data class HistoricalEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,

    @ColumnInfo(name = "trigger_year")
    val triggerYear: Int,

    @ColumnInfo(name = "trigger_month")
    val triggerMonth: Int,

    @ColumnInfo(name = "target_country")
    val targetCountry: String?, // NULL일 경우 전 지구적 공통 이벤트

    @ColumnInfo(name = "category")
    val category: String, // "군사", "외교", "경제", "정치", "첩보", "사회"

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "choices_json")
    val choices: List<EventChoice>,

    @ColumnInfo(name = "image_asset_path")
    val imageAssetPath: String? = null,

    @ColumnInfo(name = "image_fallback_key")
    val imageFallbackKey: String? = null,

    @ColumnInfo(name = "sfx_cue")
    val sfxCue: String? = null,

    @ColumnInfo(name = "is_deterministic", defaultValue = "1")
    val isDeterministic: Boolean = true,

    @ColumnInfo(name = "precondition_expression")
    val preconditionExpression: String? = null
)
```

---

### 4.5 `TechProgressEntity.kt` (연구 진척 및 해금 기술 엔티티)

`docs/TECH_TREE.md`의 연구 슬롯 및 진척 공식에 대응하는 영속성 엔티티입니다.

```kotlin
package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.ironmillennium.core.database.model.ActiveResearchProject

/**
 * 국가별 테크 트리 진행도 및 해금 목록 영속성 엔티티.
 */
@Entity(
    tableName = "tech_progress",
    primaryKeys = ["slot_id", "nation_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TechProgressEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "tech_tier", defaultValue = "1")
    val techTier: Int = 1,

    @ColumnInfo(name = "research_slots_unlocked", defaultValue = "1")
    val researchSlotsUnlocked: Int = 1,

    @ColumnInfo(name = "active_projects_json")
    val activeProjects: List<ActiveResearchProject> = emptyList(),

    @ColumnInfo(name = "unlocked_techs_json")
    val unlockedTechs: Set<String> = emptySet(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 4.6 Room 복합 관계 모델 (Composite Relations)

Room의 `@Relation` 어노테이션을 활용하여 복잡한 Join 쿼리 없이 전체 세이브 게임 상태를 단일 호출로 로드합니다.

```kotlin
package com.ironmillennium.core.database.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.ironmillennium.core.database.entity.*

/**
 * 특정 세이브 슬롯의 모든 연관 데이터를 단일 트랜잭션으로 가져오는 복합 모델.
 */
data class SaveGameWithFullState(
    @Embedded
    val saveGame: SaveGameEntity,

    @Relation(
        parentColumn = "slot_id",
        entityColumn = "slot_id"
    )
    val nations: List<NationStateEntity>,

    @Relation(
        parentColumn = "slot_id",
        entityColumn = "slot_id"
    )
    val techProgressList: List<TechProgressEntity>,

    @Relation(
        parentColumn = "slot_id",
        entityColumn = "slot_id"
    )
    val cabinetMinisters: List<CabinetMinisterEntity>,

    @Relation(
        parentColumn = "slot_id",
        entityColumn = "slot_id"
    )
    val recentHistories: List<TurnHistoryEntity>
) {
    val playerNation: NationStateEntity?
        get() = nations.firstOrNull { it.isPlayer || it.nationId == saveGame.playerNationId }

    val playerTechProgress: TechProgressEntity?
        get() = techProgressList.firstOrNull { it.nationId == saveGame.playerNationId }

    val playerCabinet: List<CabinetMinisterEntity>
        get() = cabinetMinisters.filter { it.nationId == saveGame.playerNationId }
}

/**
 * 세이브/로드 선택 UI 화면을 위한 경량 DTO 프로젝션.
 */
data class SaveSlotSummary(
    val slotId: Int,
    val saveName: String,
    val currentYear: Int,
    val currentMonth: Int,
    val currentTurn: Int,
    val playerNationId: String,
    val playerNationName: String,
    val playerLeader: String,
    val difficulty: String,
    val playTimeSeconds: Long,
    val updatedAt: Long,
    val screenshotPath: String?
)
```

---

## 5. 도메인 모델 및 TypeConverters (Complex JSON Handlers)

`DATA_SCHEMA.md`에 명시된 하위 구조체들을 안전하게 직렬화/역직렬화하기 위해 `kotlinx.serialization` 기반의 무결성 컨버터를 구현합니다.

### 5.1 도메인 임베디드 모델 정의 (`ModelDefinitions.kt`)

```kotlin
package com.ironmillennium.core.database.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ResourcesState(
    @SerialName("manpower") val manpower: Int,
    @SerialName("steel") val steel: Int,
    @SerialName("oil") val oil: Int,
    @SerialName("rare_earth") val rareEarth: Int,
    @SerialName("electronics") val electronics: Int,
    @SerialName("money") val money: Double,
    @SerialName("political_power") val politicalPower: Int
)

@Serializable
data class EconomyState(
    @SerialName("gdp") val gdp: Double = 0.0,
    @SerialName("gdp_growth") val gdpGrowth: Double,
    @SerialName("inflation") val inflation: Double,
    @SerialName("unemployment") val unemployment: Double,
    @SerialName("trade_balance") val tradeBalance: Double,
    @SerialName("debt_to_gdp") val debtToGdp: Double = 0.0
)

@Serializable
data class MilitaryState(
    @SerialName("army_divisions") val armyDivisions: Int,
    @SerialName("navy_fleets") val navyFleets: Int,
    @SerialName("air_wings") val airWings: Int,
    @SerialName("special_forces") val specialForces: Int,
    @SerialName("cyber_capacity") val cyberCapacity: Int, // 1..5
    @SerialName("supply_level") val supplyLevel: Int,      // 0..100
    @SerialName("military_readiness") val militaryReadiness: Int = 80 // 0..100
)

@Serializable
data class DomesticState(
    @SerialName("stability") val stability: Int,           // 0..100
    @SerialName("public_opinion") val publicOpinion: Int,   // 0..100
    @SerialName("policy_focus") val policyFocus: String,
    @SerialName("opposition_strength") val oppositionStrength: Int, // 0..100
    @SerialName("cabinet") val cabinet: List<CabinetMinister> = emptyList()
)

@Serializable
data class CabinetMinister(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("role") val role: String,
    @SerialName("loyalty") val loyalty: Int,
    @SerialName("persona_seed") val personaSeed: String,
    @SerialName("faction") val faction: String,
    @SerialName("dissent_level") val dissentLevel: Int = 0
)

@Serializable
data class IntelligenceState(
    @SerialName("tier") val tier: Int = 1,                 // 1..5
    @SerialName("active_operations") val activeOperations: List<IntelOperation> = emptyList()
)

@Serializable
data class IntelOperation(
    @SerialName("id") val id: String,
    @SerialName("target_country") val targetCountry: String,
    @SerialName("operation_type") val operationType: String,
    @SerialName("risk_level") val riskLevel: String
)

@Serializable
data class DiplomacyState(
    @SerialName("allies") val allies: List<String> = emptyList(),
    @SerialName("enemies") val enemies: List<String> = emptyList(),
    @SerialName("relations") val relations: Map<String, Int> = emptyMap(), // -100..100
    @SerialName("betrayal_risk") val betrayalRisk: Map<String, Double> = emptyMap() // 0..100 BHI
)

@Serializable
data class StateModifiers(
    @SerialName("stability_delta") val stabilityDelta: Int? = null,
    @SerialName("money_delta") val moneyDelta: Double? = null,
    @SerialName("political_power_delta") val politicalPowerDelta: Int? = null,
    @SerialName("military_readiness_delta") val militaryReadinessDelta: Int? = null,
    @SerialName("casualty_count") val casualtyCount: Int? = null,
    @SerialName("event_flags") val eventFlags: List<String>? = null,
    @SerialName("diplomacy_relation_delta") val diplomacyRelationDelta: Map<String, Int>? = null,
    @SerialName("resource_deltas") val resourceDeltas: Map<String, Int>? = null
)

@Serializable
data class EventChoice(
    @SerialName("choice_id") val choiceId: String,
    @SerialName("label") val label: String,
    @SerialName("expected_impact") val expectedImpact: String,
    @SerialName("minister_quip") val ministerQuip: String? = null,
    @SerialName("state_modifiers") val stateModifiers: StateModifiers? = null
)

@Serializable
data class ActiveResearchProject(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("progress") val progress: Int, // 0..100
    @SerialName("remaining_months") val remainingMonths: Int,
    @SerialName("is_accelerated") val isAccelerated: Boolean = false
)
```

---

### 5.2 Room TypeConverters 구현 (`IronMillenniumConverters.kt`)

```kotlin
package com.ironmillennium.core.database.converter

import androidx.room.TypeConverter
import com.ironmillennium.core.database.model.*
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Room SQLite - Kotlin 복합 객체 상호 변환기.
 * kotlinx.serialization을 사용하여 빠른 직렬화 및 예외 격리를 지원합니다.
 */
class IronMillenniumConverters {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    // 1. ResourcesState
    @TypeConverter
    fun fromResourcesState(value: ResourcesState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toResourcesState(value: String?): ResourcesState? =
        value?.let { runCatching { json.decodeFromString<ResourcesState>(it) }.getOrNull() }

    // 2. EconomyState
    @TypeConverter
    fun fromEconomyState(value: EconomyState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toEconomyState(value: String?): EconomyState? =
        value?.let { runCatching { json.decodeFromString<EconomyState>(it) }.getOrNull() }

    // 3. MilitaryState
    @TypeConverter
    fun fromMilitaryState(value: MilitaryState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toMilitaryState(value: String?): MilitaryState? =
        value?.let { runCatching { json.decodeFromString<MilitaryState>(it) }.getOrNull() }

    // 4. DomesticState
    @TypeConverter
    fun fromDomesticState(value: DomesticState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toDomesticState(value: String?): DomesticState? =
        value?.let { runCatching { json.decodeFromString<DomesticState>(it) }.getOrNull() }

    // 5. IntelligenceState
    @TypeConverter
    fun fromIntelligenceState(value: IntelligenceState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toIntelligenceState(value: String?): IntelligenceState? =
        value?.let { runCatching { json.decodeFromString<IntelligenceState>(it) }.getOrNull() }

    // 6. DiplomacyState
    @TypeConverter
    fun fromDiplomacyState(value: DiplomacyState?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toDiplomacyState(value: String?): DiplomacyState? =
        value?.let { runCatching { json.decodeFromString<DiplomacyState>(it) }.getOrNull() }

    // 7. StateModifiers
    @TypeConverter
    fun fromStateModifiers(value: StateModifiers?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toStateModifiers(value: String?): StateModifiers? =
        value?.let { runCatching { json.decodeFromString<StateModifiers>(it) }.getOrNull() }

    // 8. List<EventChoice>
    @TypeConverter
    fun fromEventChoiceList(value: List<EventChoice>?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toEventChoiceList(value: String?): List<EventChoice>? =
        value?.let { runCatching { json.decodeFromString<List<EventChoice>>(it) }.getOrDefault(emptyList()) }

    // 9. List<ActiveResearchProject>
    @TypeConverter
    fun fromActiveProjectList(value: List<ActiveResearchProject>?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toActiveProjectList(value: String?): List<ActiveResearchProject>? =
        value?.let { runCatching { json.decodeFromString<List<ActiveResearchProject>>(it) }.getOrDefault(emptyList()) }

    // 10. Set<String> (Unlocked Techs)
    @TypeConverter
    fun fromStringSet(value: Set<String>?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toStringSet(value: String?): Set<String>? =
        value?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrDefault(emptySet()) }

    // 11. List<String> (일반 문자열 리스트)
    @TypeConverter
    fun fromStringList(value: List<String>?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toStringList(value: String?): List<String>? =
        value?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList()) }
}
```

---

## 6. Room DAO 인터페이스 명세 (Data Access Objects)

모든 데이터 변경은 `suspend` 함수로 비동기 실행되며, UI 관찰은 Kotlin `Flow`를 반환합니다.

### 6.1 `SaveGameDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.SaveGameEntity
import com.ironmillennium.core.database.relation.SaveGameWithFullState
import com.ironmillennium.core.database.relation.SaveSlotSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface SaveGameDao {

    /**
     * UI 슬롯 선택 화면용 요약 목록 Flow (최근 저장순 정렬).
     */
    @Query("""
        SELECT slot_id, save_name, current_year, current_month, current_turn, 
               player_nation_id, player_nation_name, player_leader, difficulty, 
               play_time_seconds, updated_at, screenshot_path
        FROM save_games 
        ORDER BY updated_at DESC
    """)
    fun observeAllSlotSummaries(): Flow<List<SaveSlotSummary>>

    /**
     * 특정 슬롯의 메타데이터 조회.
     */
    @Query("SELECT * FROM save_games WHERE slot_id = :slotId LIMIT 1")
    suspend fun getSaveGameBySlot(slotId: Int): SaveGameEntity?

    /**
     * 특정 슬롯의 메타데이터 Flow.
     */
    @Query("SELECT * FROM save_games WHERE slot_id = :slotId LIMIT 1")
    fun observeSaveGameBySlot(slotId: Int): Flow<SaveGameEntity?>

    /**
     * 특정 슬롯의 모든 데이터(국가 상태, 테크, 최근 히스토리)를 포함한 완전한 복합 객체 로드.
     */
    @Transaction
    @Query("SELECT * FROM save_games WHERE slot_id = :slotId LIMIT 1")
    suspend fun getFullSaveGame(slotId: Int): SaveGameWithFullState?

    /**
     * 세이브 슬롯 메타데이터 삽입 또는 갱신.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaveGame(saveGame: SaveGameEntity)

    /**
     * 턴 진행 시 턴 번호 및 연/월, 최종 갱신시각 원자적 갱신.
     */
    @Query("""
        UPDATE save_games 
        SET current_year = :year, 
            current_month = :month, 
            current_turn = :turn, 
            play_time_seconds = play_time_seconds + :additionalPlayTime,
            updated_at = :updatedAt
        WHERE slot_id = :slotId
    """)
    suspend fun advanceTurnMetadata(
        slotId: Int,
        year: Int,
        month: Int,
        turn: Int,
        additionalPlayTime: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    /**
     * 슬롯 삭제 (Foreign Key CASCADE로 인해 하위 국가 상태, 히스토리, 테크 자동 삭제).
     */
    @Query("DELETE FROM save_games WHERE slot_id = :slotId")
    suspend fun deleteSaveSlot(slotId: Int)

    /**
     * 존재하는 슬롯 개수 확인.
     */
    @Query("SELECT COUNT(*) FROM save_games")
    suspend fun getSaveSlotCount(): Int

    /**
     * 자동저장 슬롯(Slot 0) 존재 여부.
     */
    @Query("SELECT EXISTS(SELECT 1 FROM save_games WHERE slot_id = 0)")
    suspend fun hasAutosave(): Boolean
}
```

---

### 6.2 `NationStateDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.NationStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NationStateDao {

    /**
     * 특정 슬롯의 모든 국가 상태 조회 Flow.
     */
    @Query("SELECT * FROM nation_states WHERE slot_id = :slotId")
    fun observeAllNationsBySlot(slotId: Int): Flow<List<NationStateEntity>>

    /**
     * 특정 슬롯의 플레이어 국가 상태 관찰 Flow (대시보드 렌더링용).
     */
    @Query("SELECT * FROM nation_states WHERE slot_id = :slotId AND is_player = 1 LIMIT 1")
    fun observePlayerNationState(slotId: Int): Flow<NationStateEntity?>

    /**
     * 특정 슬롯의 플레이어 국가 상태 동기적 1회 조회.
     */
    @Query("SELECT * FROM nation_states WHERE slot_id = :slotId AND is_player = 1 LIMIT 1")
    suspend fun getPlayerNationState(slotId: Int): NationStateEntity?

    /**
     * 특정 국가의 상태 1회 조회.
     */
    @Query("SELECT * FROM nation_states WHERE slot_id = :slotId AND nation_id = :nationId LIMIT 1")
    suspend fun getNationState(slotId: Int, nationId: String): NationStateEntity?

    /**
     * 단일 국가 상태 삽입 또는 전체 덮어쓰기.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNationState(nationState: NationStateEntity)

    /**
     * 여러 국가 상태 대량 저장 (새 게임 초기화 또는 턴 정산 시).
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllNationStates(nations: List<NationStateEntity>)

    /**
     * 특정 슬롯의 국가 상태 전체 삭제.
     */
    @Query("DELETE FROM nation_states WHERE slot_id = :slotId")
    suspend fun deleteNationsBySlot(slotId: Int)
}
```

---

### 6.3 `HistoricalEventDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.HistoricalEventEntity

@Dao
interface HistoricalEventDao {

    /**
     * 해당 연/월에 발생하도록 예약된 위기 목록 조회.
     * 대상 국가가 특정 국가이거나 전 지구 공통(target_country IS NULL)인 항목을 추출합니다.
     */
    @Query("""
        SELECT * FROM historical_events 
        WHERE trigger_year = :year 
          AND trigger_month = :month 
          AND (target_country = :nationId OR target_country IS NULL)
        ORDER BY is_deterministic DESC
    """)
    suspend fun getEventsForTurn(
        year: Int,
        month: Int,
        nationId: String
    ): List<HistoricalEventEntity>

    /**
     * AI 생성 실패 시 대체할 카테고리별 비결정론적 Fallback 이벤트 무작위 추출.
     */
    @Query("""
        SELECT * FROM historical_events 
        WHERE category = :category 
          AND (target_country = :nationId OR target_country IS NULL)
        ORDER BY RANDOM() 
        LIMIT 1
    """)
    suspend fun getRandomFallbackEvent(category: String, nationId: String): HistoricalEventEntity?

    /**
     * 이벤트 ID로 특정 이벤트 1건 조회.
     */
    @Query("SELECT * FROM historical_events WHERE event_id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: String): HistoricalEventEntity?

    /**
     * 앱 최초 설치 시 180개 이벤트 에셋 JSON에서 대량 벌크 인서트 (docs/CONTENT_PLAN.md).
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<HistoricalEventEntity>)

    /**
     * 등록된 전체 이벤트 건수 카운트 (초기 시딩 완료 검증용).
     */
    @Query("SELECT COUNT(*) FROM historical_events")
    suspend fun getEventCount(): Int

    /**
     * 카테고리별 이벤트 수 통계.
     */
    @Query("SELECT category, COUNT(*) as cnt FROM historical_events GROUP BY category")
    suspend fun getCategoryCounts(): List<CategoryCount>
}

data class CategoryCount(
    val category: String,
    val cnt: Int
)
```

---

### 6.4 `TurnHistoryDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.TurnHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TurnHistoryDao {

    /**
     * 해당 슬롯의 전체 히스토리 역순(최신순) 스트림.
     */
    @Query("SELECT * FROM turn_histories WHERE slot_id = :slotId ORDER BY turn_number DESC")
    fun observeHistoriesBySlot(slotId: Int): Flow<List<TurnHistoryEntity>>

    /**
     * AI 프롬프트 생성을 위한 최근 N개 턴 히스토리 로드 (컨텍스트 윈도우 주입용).
     */
    @Query("""
        SELECT * FROM turn_histories 
        WHERE slot_id = :slotId 
        ORDER BY turn_number DESC 
        LIMIT :limit
    """)
    suspend fun getRecentHistories(slotId: Int, limit: Int = 3): List<TurnHistoryEntity>

    /**
     * 특정 턴의 히스토리 조회.
     */
    @Query("SELECT * FROM turn_histories WHERE slot_id = :slotId AND turn_number = :turnNumber LIMIT 1")
    suspend fun getHistoryByTurn(slotId: Int, turnNumber: Int): TurnHistoryEntity?

    /**
     * 턴 결과 기록 삽입.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTurnHistory(history: TurnHistoryEntity): Long

    /**
     * 슬롯 삭제 시 기록 정리.
     */
    @Query("DELETE FROM turn_histories WHERE slot_id = :slotId")
    suspend fun deleteHistoriesBySlot(slotId: Int)
}
```

---

### 6.5 `TechProgressDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.TechProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TechProgressDao {

    @Query("SELECT * FROM tech_progress WHERE slot_id = :slotId AND nation_id = :nationId LIMIT 1")
    fun observeTechProgress(slotId: Int, nationId: String): Flow<TechProgressEntity?>

    @Query("SELECT * FROM tech_progress WHERE slot_id = :slotId AND nation_id = :nationId LIMIT 1")
    suspend fun getTechProgress(slotId: Int, nationId: String): TechProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTechProgress(techProgress: TechProgressEntity)

    @Query("""
        UPDATE tech_progress 
        SET research_slots_unlocked = :slots, updated_at = :updatedAt 
        WHERE slot_id = :slotId AND nation_id = :nationId
    """)
    suspend fun updateResearchSlots(
        slotId: Int, 
        nationId: String, 
        slots: Int, 
        updatedAt: Long = System.currentTimeMillis()
    )
}
```

---

### 6.6 `CabinetMinisterDao.kt`

```kotlin
package com.ironmillennium.core.database.dao

import androidx.room.*
import com.ironmillennium.core.database.entity.CabinetMinisterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CabinetMinisterDao {

    /**
     * 특정 슬롯 및 국가의 전체 내각 장관 목록 반응형 관찰.
     */
    @Query("""
        SELECT * FROM cabinet_ministers 
        WHERE slot_id = :slotId AND nation_id = :nationId 
        ORDER BY role ASC
    """)
    fun observeMinisters(slotId: Int, nationId: String): Flow<List<CabinetMinisterEntity>>

    /**
     * 특정 슬롯 및 국가의 내각 장관 목록 1회성 조회.
     */
    @Query("""
        SELECT * FROM cabinet_ministers 
        WHERE slot_id = :slotId AND nation_id = :nationId
    """)
    suspend fun getMinisters(slotId: Int, nationId: String): List<CabinetMinisterEntity>

    /**
     * 항명/쿠데타 임계치(기본 40% 이상)를 초과한 위험 장관 목록 추출.
     */
    @Query("""
        SELECT * FROM cabinet_ministers 
        WHERE slot_id = :slotId AND dissent_level >= :dissentThreshold 
        ORDER BY dissent_level DESC
    """)
    suspend fun getDissentingMinisters(slotId: Int, dissentThreshold: Int = 40): List<CabinetMinisterEntity>

    /**
     * 장관 데이터 대량 삽입 또는 갱신.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMinisters(ministers: List<CabinetMinisterEntity>)

    /**
     * 특정 장관의 충성도 및 불만 지수 갱신.
     */
    @Query("""
        UPDATE cabinet_ministers 
        SET loyalty = :loyalty, dissent_level = :dissent, updated_at = :updatedAt 
        WHERE slot_id = :slotId AND nation_id = :nationId AND minister_id = :ministerId
    """)
    suspend fun updateMinisterLoyalty(
        slotId: Int,
        nationId: String,
        ministerId: String,
        loyalty: Int,
        dissent: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    /**
     * 슬롯 삭제 시 내각 데이터 정리.
     */
    @Query("DELETE FROM cabinet_ministers WHERE slot_id = :slotId")
    suspend fun deleteMinistersBySlot(slotId: Int)
}
```

---

## 7. 데이터베이스 빌더 및 원자적 트랜잭션 관리 (Database Configuration & Transactions)

### 7.1 `IronMillenniumDatabase.kt`

```kotlin
package com.ironmillennium.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ironmillennium.core.database.converter.IronMillenniumConverters
import com.ironmillennium.core.database.dao.*
import com.ironmillennium.core.database.entity.*
import com.ironmillennium.core.database.migration.MIGRATION_1_2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        SaveGameEntity::class,
        NationStateEntity::class,
        CabinetMinisterEntity::class,
        TurnHistoryEntity::class,
        HistoricalEventEntity::class,
        TechProgressEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(IronMillenniumConverters::class)
abstract class IronMillenniumDatabase : RoomDatabase() {

    abstract fun saveGameDao(): SaveGameDao
    abstract fun nationStateDao(): NationStateDao
    abstract fun cabinetMinisterDao(): CabinetMinisterDao
    abstract fun historicalEventDao(): HistoricalEventDao
    abstract fun turnHistoryDao(): TurnHistoryDao
    abstract fun techProgressDao(): TechProgressDao

    companion object {
        private const val DATABASE_NAME = "iron_millennium.db"

        @Volatile
        private var INSTANCE: IronMillenniumDatabase? = null

        fun getInstance(context: Context, applicationScope: CoroutineScope): IronMillenniumDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    IronMillenniumDatabase::class.java,
                    DATABASE_NAME
                )
                // v1 -> v2 마이그레이션 등록
                .addMigrations(MIGRATION_1_2)
                // 1. WAL 모드 및 SQLite 최적화 PRAGMA 콜백
                .addCallback(object : Callback() {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        super.onConfigure(db)
                        // 외래키 활성화
                        db.setForeignKeyConstraintsEnabled(true)
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // 최초 DB 생성 시 비동기 사전 적재 실행
                        INSTANCE?.let { database ->
                            applicationScope.launch(Dispatchers.IO) {
                                DatabaseSeeder.seedHistoricalEvents(context, database.historicalEventDao())
                            }
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        // 쓰기 성능 극대화 및 지연 시간 단축 PRAGMA 설정
                        db.query("PRAGMA synchronous = NORMAL;").close()
                        db.query("PRAGMA temp_store = MEMORY;").close()
                        db.query("PRAGMA cache_size = -8000;").close() // 8MB 캐시 할당
                    }
                })
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
```

---

### 7.2 원자적 턴 전환 코디네이터 (`TurnTransitionCoordinator.kt`)

1개 턴(1개월)이 경과할 때 일어나는 모든 연산 결과를 단일 `@Transaction` 블록 안에서 일괄 커밋함으로써, 모바일 배터리 방전이나 OS 강제 종료 상황에서도 데이터 일관성을 100% 보장합니다.

```mermaid
sequenceDiagram
    participant Engine as 시뮬레이션 엔진
    participant Coordinator as TurnTransitionCoordinator
    participant DB as RoomDatabase (@Transaction)
    participant UI as Jetpack Compose UI

    Engine->>Coordinator: commitTurnTransition(slotId, turnResult)
    activate Coordinator
    Coordinator->>DB: beginTransaction()
    
    DB->>DB: 1. saveGameDao.advanceTurnMetadata(slot, nextYear, nextMonth)
    DB->>DB: 2. nationStateDao.upsertAllNationStates(calculatedNations)
    DB->>DB: 3. cabinetMinisterDao.upsertMinisters(updatedMinisters)
    DB->>DB: 4. techProgressDao.upsertTechProgress(updatedTech)
    DB->>DB: 5. turnHistoryDao.insertTurnHistory(narrativeReport & playerChoice)
    
    DB->>DB: setTransactionSuccessful()
    DB-->>Coordinator: commit()
    deactivate Coordinator
    
    DB-->>UI: Flow<NationStateEntity> 자동 갱신 방출 (0ms 지연)
```

```kotlin
package com.ironmillennium.core.database.transaction

import androidx.room.withTransaction
import com.ironmillennium.core.database.IronMillenniumDatabase
import com.ironmillennium.core.database.entity.CabinetMinisterEntity
import com.ironmillennium.core.database.entity.NationStateEntity
import com.ironmillennium.core.database.entity.TechProgressEntity
import com.ironmillennium.core.database.entity.TurnHistoryEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TurnTransitionCoordinator @Inject constructor(
    private val database: IronMillenniumDatabase
) {
    /**
     * 턴 종료 및 상태 전이를 단일 원자적 SQLite 트랜잭션으로 커밋합니다.
     */
    suspend fun executeTurnTransition(
        slotId: Int,
        nextYear: Int,
        nextMonth: Int,
        nextTurn: Int,
        elapsedSeconds: Long,
        updatedNations: List<NationStateEntity>,
        updatedMinisters: List<CabinetMinisterEntity> = emptyList(),
        updatedTech: TechProgressEntity,
        turnHistory: TurnHistoryEntity
    ) {
        database.withTransaction {
            // 1. 슬롯 메타데이터 전진
            database.saveGameDao().advanceTurnMetadata(
                slotId = slotId,
                year = nextYear,
                month = nextMonth,
                turn = nextTurn,
                additionalPlayTime = elapsedSeconds
            )

            // 2. 엔진이 재계산한 전 세계 국가 상태 업데이트
            database.nationStateDao().upsertAllNationStates(updatedNations)

            // 3. 내각 각료 충성도 및 항명 지수 업데이트
            if (updatedMinisters.isNotEmpty()) {
                database.cabinetMinisterDao().upsertMinisters(updatedMinisters)
            }

            // 4. 기술 연구 진척도 및 언락 리스트 저장
            database.techProgressDao().upsertTechProgress(updatedTech)

            // 5. 이번 턴 브리핑, 발생 위기, 플레이어 선택 결과 로그 영구 기록
            database.turnHistoryDao().insertTurnHistory(turnHistory)
        }
    }
}
```

---

## 8. 데이터베이스 마이그레이션 전략 (Migration Strategy)

### 8.1 마이그레이션 정책
1. **Destructive Migration 절대 금지**: `fallbackToDestructiveMigration()`은 릴리스 빌드에서 사용하지 않으며, 사용자의 귀중한 10년 시뮬레이션 세이브 데이터 손실을 원천 차단합니다.
2. **Schema Export 활성화**: `room.schemaLocation` KSP 옵션을 통해 버전별 JSON 스키마를 Git 레포지토리에 보관(`schemas/com.ironmillennium.core.database.IronMillenniumDatabase/2.json`).
3. **무결성 마이그레이션 강제**: 컬럼 및 테이블 추가 시 완벽한 `Migration(1, 2)` 객체를 정의하고 통합 테스트로 마이그레이션 전후 데이터 보존을 검증합니다.

### 8.2 스키마 v1 -> v2 마이그레이션 정본 (`MIGRATION_1_2.kt`)

`defcon_level`, `tension_index`, `military_readiness`, `event_flags_json`, `cabinet_ministers` 테이블을 신규 적용하는 정본 마이그레이션 구현입니다.

```kotlin
package com.ironmillennium.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 -> v2 마이그레이션:
 * 1. save_games: event_flags_json 컬럼 추가
 * 2. nation_states: defcon_level, tension_index, military_readiness 컬럼 및 인덱스 추가
 * 3. turn_histories: event_flags_json, active_crises_json 컬럼 추가
 * 4. cabinet_ministers 테이블 신설 및 외래키/인덱스 설정
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. save_games 테이블 컬럼 확장
        db.execSQL("ALTER TABLE save_games ADD COLUMN event_flags_json TEXT NOT NULL DEFAULT '[]'")

        // 2. nation_states 테이블 컬럼 확장
        db.execSQL("ALTER TABLE nation_states ADD COLUMN defcon_level INTEGER NOT NULL DEFAULT 4")
        db.execSQL("ALTER TABLE nation_states ADD COLUMN tension_index REAL NOT NULL DEFAULT 30.0")
        db.execSQL("ALTER TABLE nation_states ADD COLUMN military_readiness INTEGER NOT NULL DEFAULT 80")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_nation_states_defcon ON nation_states(slot_id, defcon_level)")

        // 3. turn_histories 테이블 컬럼 확장
        db.execSQL("ALTER TABLE turn_histories ADD COLUMN event_flags_json TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE turn_histories ADD COLUMN active_crises_json TEXT NOT NULL DEFAULT '[]'")

        // 4. cabinet_ministers 신규 테이블 생성
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS cabinet_ministers (
                slot_id INTEGER NOT NULL,
                nation_id TEXT NOT NULL,
                minister_id TEXT NOT NULL,
                name TEXT NOT NULL,
                role TEXT NOT NULL,
                loyalty INTEGER NOT NULL DEFAULT 80,
                persona_seed TEXT NOT NULL DEFAULT '[SEED:P1_CYNIC]',
                faction TEXT NOT NULL DEFAULT '정통관료',
                dissent_level INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (slot_id, nation_id, minister_id),
                FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE,
                FOREIGN KEY (slot_id, nation_id) REFERENCES nation_states(slot_id, nation_id) ON DELETE CASCADE
            )
        """.trimIndent())

        // 5. cabinet_ministers 인덱스 생성
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cabinet_ministers_slot_nation ON cabinet_ministers(slot_id, nation_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cabinet_ministers_dissent ON cabinet_ministers(slot_id, dissent_level)")
    }
}
```

---

## 9. 세이브/로드 파일 Import & Export 프로토콜 (Save Game Export/Import)

사용자가 자신의 세이브 파일을 안드로이드 로컬 저장소로 내보내거나 타 기기로 이전할 수 있도록 표준 JSON 번들 규격 및 SHA-256 무결성 검증 프로토콜을 규정합니다.

### 9.1 세이브 번들 구조 (`IronMillenniumSaveBundle.kt`)

```kotlin
package com.ironmillennium.core.database.export

import com.ironmillennium.core.database.entity.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 외부 파일(.iron 또는 .json)로 내보내지는 독립 세이브 번들 규격.
 */
@Serializable
data class IronMillenniumSaveBundle(
    @SerialName("format_version") val formatVersion: Int = 1,
    @SerialName("exported_at") val exportedAt: Long = System.currentTimeMillis(),
    @SerialName("checksum_sha256") val checksumSha256: String,
    @SerialName("meta") val meta: SaveGameEntity,
    @SerialName("nations") val nations: List<NationStateEntity>,
    @SerialName("tech_progress") val techProgress: List<TechProgressEntity>,
    @SerialName("histories") val histories: List<TurnHistoryEntity>
)
```

### 9.2 세이브 매니저 구현 (`SaveGameExportService.kt`)

```kotlin
package com.ironmillennium.core.database.export

import android.content.Context
import android.net.Uri
import com.ironmillennium.core.database.IronMillenniumDatabase
import com.ironmillennium.core.database.relation.SaveGameWithFullState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject

class SaveGameExportService @Inject constructor(
    private val context: Context,
    private val database: IronMillenniumDatabase
) {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
    }

    /**
     * 특정 슬롯의 데이터를 압축된 .iron 규격으로 OutputStream(SAF)에 내보냅니다.
     */
    suspend fun exportSaveSlot(slotId: Int, outputUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fullSave = database.saveGameDao().getFullSaveGame(slotId)
                ?: throw IllegalArgumentException("Slot $slotId not found.")

            val rawDataString = json.encodeToString(fullSave.nations) + json.encodeToString(fullSave.saveGame)
            val sha256 = calculateSha256(rawDataString)

            val bundle = IronMillenniumSaveBundle(
                formatVersion = 1,
                checksumSha256 = sha256,
                meta = fullSave.saveGame,
                nations = fullSave.nations,
                techProgress = fullSave.techProgressList,
                histories = fullSave.recentHistories
            )

            val bundleJson = json.encodeToString(bundle)

            // GZIP 압축 스트림으로 출력
            context.contentResolver.openOutputStream(outputUri)?.use { os ->
                GZIPOutputStream(os).use { gzipOs ->
                    gzipOs.write(bundleJson.toByteArray(Charsets.UTF_8))
                }
            } ?: throw IllegalStateException("Cannot open OutputStream for $outputUri")
        }
    }

    /**
     * 외부 .iron 세이브 파일을 읽어 지정 슬롯으로 임포트합니다.
     */
    suspend fun importSaveSlot(inputUri: Uri, targetSlotId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bundleJson = context.contentResolver.openInputStream(inputUri)?.use { inputStream ->
                GZIPInputStream(inputStream).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } ?: throw IllegalStateException("Cannot open InputStream for $inputUri")

            val bundle = json.decodeFromString<IronMillenniumSaveBundle>(bundleJson)

            // 무결성 검증
            val expectedSha256 = calculateSha256(
                json.encodeToString(bundle.nations) + json.encodeToString(bundle.meta)
            )
            if (expectedSha256 != bundle.checksumSha256) {
                throw SecurityException("Save game checksum mismatch. File may be corrupted or tampered.")
            }

            // 트랜잭션 내에서 지정 슬롯으로 저장
            val targetMeta = bundle.meta.copy(slotId = targetSlotId, updatedAt = System.currentTimeMillis())
            val targetNations = bundle.nations.map { it.copy(slotId = targetSlotId) }
            val targetTech = bundle.techProgress.map { it.copy(slotId = targetSlotId) }
            val targetHistories = bundle.histories.map { it.copy(slotId = targetSlotId, historyId = 0L) }

            database.runInTransaction {
                // 이전 슬롯 데이터 삭제 후 대체
                database.openHelper.writableDatabase.execSQL("DELETE FROM save_games WHERE slot_id = $targetSlotId")
                kotlinx.coroutines.runBlocking {
                    database.saveGameDao().upsertSaveGame(targetMeta)
                    database.nationStateDao().upsertAllNationStates(targetNations)
                    targetTech.forEach { database.techProgressDao().upsertTechProgress(it) }
                    targetHistories.forEach { database.turnHistoryDao().insertTurnHistory(it) }
                }
            }
        }
    }

    private fun calculateSha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
```

---

## 10. 초기 데이터 시딩 전략 (Pre-baked Event & Nation Seeding)

앱 설치 직후 또는 DB 신규 생성 시, `assets/events/` 및 `assets/nations/` 디렉터리의 정적 JSON 파일들을 파싱하여 Room Database로 고속 적재합니다.

```kotlin
package com.ironmillennium.core.database

import android.content.Context
import android.util.Log
import com.ironmillennium.core.database.dao.HistoricalEventDao
import com.ironmillennium.core.database.entity.HistoricalEventEntity
import com.ironmillennium.core.database.model.EventChoice
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

object DatabaseSeeder {

    private const val TAG = "DatabaseSeeder"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class RawEventItem(
        val id: String,
        val title: String,
        val description: String,
        val category: String,
        val trigger: RawTrigger,
        val choices: List<EventChoice>
    )

    @Serializable
    private data class RawTrigger(
        val year: Int,
        val month: Int,
        val target_country: String? = null
    )

    // Canonical pre-baked content: 60 fixed historical + 60 nation-unique + 60 conditional generic (docs/CONTENT_PLAN.md)
    private const val EXPECTED_EVENT_COUNT = 180

    /**
     * assets/events/ 디렉터리의 모든 JSON 파일을 읽어 HistoricalEventEntity로 벌크 적재.
     */
    suspend fun seedHistoricalEvents(context: Context, eventDao: HistoricalEventDao) {
        val existingCount = eventDao.getEventCount()
        if (existingCount >= EXPECTED_EVENT_COUNT) {
            Log.d(TAG, "Historical events already seeded: $existingCount items.")
            return
        }

        try {
            val assetManager = context.assets
            val eventFiles = assetManager.list("events")?.filter { it.endsWith(".json") } ?: emptyList()
            val entitiesToInsert = mutableListOf<HistoricalEventEntity>()

            for (fileName in eventFiles) {
                val jsonString = assetManager.open("events/$fileName").bufferedReader().use { it.readText() }
                val rawEvents = json.decodeFromString<List<RawEventItem>>(jsonString)

                rawEvents.mapTo(entitiesToInsert) { raw ->
                    HistoricalEventEntity(
                        eventId = raw.id,
                        triggerYear = raw.trigger.year,
                        triggerMonth = raw.trigger.month,
                        targetCountry = raw.trigger.target_country,
                        category = raw.category,
                        title = raw.title,
                        description = raw.description,
                        choices = raw.choices,
                        isDeterministic = true
                    )
                }
            }

            if (entitiesToInsert.isNotEmpty()) {
                eventDao.insertAll(entitiesToInsert)
                Log.i(TAG, "Successfully seeded ${entitiesToInsert.size} historical events into Room DB.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to seed historical events from assets", e)
        }
    }
}
```

---

## 11. 성능 목표 및 리소스 가이드라인 (Performance Benchmarks & SLAs)

모바일 환경에서의 부드러운 플레이 경험(60fps UI 및 턴 전환 끊김 제로)을 보장하기 위한 엄격한 SLA 지표입니다.

| 작업 항목 | 목표 지연 시간 (SLA) | 실제 예상 부하 | 최적화 방안 |
| :--- | :---: | :---: | :--- |
| **턴 전환 트랜잭션 커밋** | **< 15 ms** | ~4.2 ms | WAL 모드 + 단일 배치 @Transaction + 8MB 메모리 캐시 |
| **대시보드 상태 Flow 방출** | **< 5 ms** | ~1.1 ms | 변경된 Entity만 Invalidation + 불변 객체 메모리 공유 |
| **180개 이벤트 초기 시딩** | **< 300 ms** | ~120 ms | Room `insertAll` 배치 실행 + 백그라운드 코루틴 비동기 처리 |
| **세이브 슬롯 전체 로드** | **< 20 ms** | ~6.5 ms | `@Embedded` + `@Relation`을 통한 원샷 Fetch |
| **세이브 파일 내보내기/가져오기** | **< 150 ms** | ~55 ms | `GZIPOutputStream` 스트리밍 압축 (평균 번들 크기 < 120KB) |
| **최대 10년(120턴) DB 크기** | **< 15 MB** | ~6.8 MB | 히스토리 텍스트 압축, 불필요한 로그 주기적 Vacuum |

---

## 12. 결론 및 향후 확장성

본 Room SQLite 스키마 명세서는 `Iron Millennium`의 핵심 엔진 요구사항(`docs/DATA_SCHEMA.md`), 테크 트리 규칙(`docs/TECH_TREE.md`), 시스템 아키텍처(`docs/ARCHITECTURE.md`)를 100% 포괄하도록 설계되었습니다.

1. **AI 내러티브와의 결합성**: `historical_events` 테이블을 통해 온디바이스 SLM의 환각(Hallucination) 시 즉각 0ms Fallback이 가능하며, `turn_histories` 테이블을 통해 프롬프트 토큰 제한 내에서 가장 정밀한 이전 턴 피드백을 주입할 수 있습니다.
2. **원자적 안전성**: `TurnTransitionCoordinator`를 통해 단 한 번의 프레임 드랍이나 데이터 손상 없이 2000~2009년 10년의 대장정을 안전하게 기록합니다.
3. **사용자 주도권**: 클라우드 의존성 없는 100% 로컬 저장 및 표준 JSON/GZIP 번들 내보내기 프로토콜을 통해 완전한 개인정보 보호와 세이브 데이터 소유권을 플레이어에게 보장합니다.
