# Iron Millennium — Android App Module (v0)

> **상태**: v0 Prototype (Vertical Slice Engine Verification)  
> **모듈 경로**: `:android` (`android/`)  
> **패키지 / Application ID**: `com.ironmillennium.android`

---

## 1. 모듈 구조 (Module Layout)

```
android/
├── build.gradle.kts
├── src/
│   ├── main/
│   │   ├── AndroidManifest.xml
│   │   ├── kotlin/com/ironmillennium/android/
│   │   │   ├── MainActivity.kt                      # Single Activity & Compose 화면 전환 라우팅
│   │   │   ├── data/
│   │   │   │   └── DataBootstrap.kt                 # 버전 감지 및 assets -> filesDir/data 복사
│   │   │   └── ui/
│   │   │       ├── dashboard/                       # 대시보드 스모크 화면 및 ViewModel
│   │   │       │   ├── DashboardScreen.kt
│   │   │       │   └── DashboardViewModel.kt
│   │   │       ├── picker/                          # 국가 선택 화면 및 ViewModel
│   │   │       │   ├── NationPickerScreen.kt
│   │   │       │   └── NationPickerViewModel.kt
│   │   │       ├── theme/                           # UI_UX_SPEC 기반 벙커/터미널 테마 토큰
│   │   │       │   ├── Color.kt
│   │   │       │   └── Theme.kt
│   │   │       └── title/                           # 타이틀 화면 및 ViewModel
│   │   │           ├── TitleScreen.kt
│   │   │           └── TitleViewModel.kt
│   │   └── res/
│   │       ├── values/
│   │       │   ├── strings.xml
│   │       │   └── themes.xml
│   │       └── xml/
│   │           ├── backup_rules.xml                 # Android 11 이하 백업 제외 규칙
│   │           └── data_extraction_rules.xml        # Android 12+ 백업 제외 규칙
│   └── test/
│       └── kotlin/com/ironmillennium/android/
│           ├── data/
│           │   └── DataBootstrapTest.kt             # 버전 비교 부트스트랩 판정 단위 테스트
│           └── ui/dashboard/
│               └── DashboardViewModelTest.kt        # DEFCON/기본 정책/초기 상태 매핑 단위 테스트
```

---

## 2. 빌드 환경 및 명령어

### 요구 규격
- **Android Gradle Plugin (AGP)**: `8.9.0`
- **Gradle Wrapper**: `8.11.1`
- **Kotlin**: `1.9.22` (모든 모듈 통일, JVM 모듈 유지)
- **Compose Compiler Extension**: `1.5.10`
- **Compose BOM**: `2024.04.01` (Compose 1.6.6 / Material3 1.2.1)
- **SDK**: `minSdk 26`, `compileSdk 36`, `targetSdk 36`

### 빌드 및 검증 명령어
```bash
# 디버그 APK 빌드
./gradlew :android:assembleDebug

# 안드로이드 단위 테스트 실행
./gradlew :android:testDebugUnitTest

# 정적 분석 (Lint)
./gradlew :android:lintDebug

# 전체 JVM 모듈 및 안드로이드 회귀 테스트
./gradlew cleanTest test
```

---

## 3. SDK 감지 규칙 (`settings.gradle.kts`)

Android SDK가 설정된 환경에서만 `:android` 모듈을 빌드 트리에 포함합니다.
1. `local.properties`의 `sdk.dir` 경로 존재 여부 확인
2. 환경변수 `ANDROID_HOME` 디렉터리 존재 여부 확인
3. 환경변수 `ANDROID_SDK_ROOT` 디렉터리 존재 여부 확인

위 조건 중 하나라도 충족되면 `include(":android")`가 활성화되며, SDK가 없는 환경에서는 기존 JVM 모듈(`:app`, `:core:*`)만 독립적으로 빌드/테스트됩니다.

---

## 4. 게임 데이터 부트스트랩 파이프라인

1. **APK 에셋 매핑**: 저장소 루트의 `data/` 디렉터리를 APK assets로 직접 매핑(`assets.srcDirs(file("${rootDir}/data"))`).
2. **런타임 복사**: 앱 최초 구동 시 또는 버전 코드 상향 시 `assets/**`를 앱 내부 저장소 `context.filesDir/data/`로 복사(`DataBootstrap`).
3. **엔진 훅 오버라이드**: `:core:engine`의 `com.ironmillennium.core.engine.GameData.root`를 `filesDir/data`로 설정.
   - `NationStateFactory.resolveNationsDir()` 및 `LeaderSuccession.load()`가 `GameData.root`를 최우선 조회.
   - `GameData.root == null`인 순수 JVM 환경에서는 기존 상대 경로 탐색이 그대로 동작.

---

## 5. 백업 제외 정책

`docs/ONDEVICE_RUNTIME_SPEC.md` §9.3에 따라 분할 모델 파일(`files/models/`)이 클라우드 백업 및 기기 간 전송에 포함되지 않도록 설정되었습니다.
- `android:allowBackup="true"`
- `android:dataExtractionRules="@xml/data_extraction_rules"`
- `android:fullBackupContent="@xml/backup_rules"`
- `android:hasFragileUserData` 미사용
- 네트워크 권한(`INTERNET`) 제외 (오프라인 게임 원칙)

---

## 6. v0 범위 및 후속 과업 (Next Steps)

### v0 포함 항목
- Jetpack Compose + Material 3 기반 벙커/터미널 스타일 화면 (TitleScreen, NationPickerScreen, DashboardScreen).
- 결정론적 코어 엔진(`:core:engine`) 및 AI 기본 타입(`:core:ai`)의 안드로이드 런타임 결합.
- 비동기 코루틴(`Dispatchers.Default`) 기반 월간 턴 진행(`TurnEngine.step(policy)`), UI 반응성 유지 및 에러 처리.
- 순수 JVM 단위 테스트 (부트스트랩 버전 판정, DEFCON 및 뷰모델 상태 매핑).

### v0 미포함 항목 (후속 구현 과업)
1. **영속성 계층 (Persistence)**: Android용 Room DB 또는 경량 SQLite 세이브/로드 구현 (JVM SQLite `:core:database` 대체).
2. **온디바이스 LLM 런타임**: llama.cpp NDK JNI 및 LiteRT-LM 연동 (`:core:ai` 구현체 주입).
3. **모델 다운로드 & 설정 UI**: Google Play 에셋 전달(Fast-follow) 및 하드웨어 프로파일링 설정 화면.
4. **오디오 파이프라인**: Media3 / ExoPlayer 및 SoundPool 연동 (`generate_sfx.py` 기반 프로시저럴 음원 재생).
5. **위기 모달 및 명령 콘솔**: 4단계 위기 모달(`CrisisDirector`) 및 자유 텍스트 명령 콘솔(`CommandDirector`).
