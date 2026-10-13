# Iron Millennium — Android App Module

> **상태**: v0.2 Prototype (Model Selection & Runtime Probe Slice)  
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
│   │   │   │   ├── AndroidDeviceProbe.kt            # 기기 스펙(RAM/저장공간/GPU) 프로브
│   │   │   │   ├── DataBootstrap.kt                 # lastUpdateTime 감지 및 임시 디렉터리 원자적 복사
│   │   │   │   └── SettingsRepository.kt            # Jetpack DataStore 기반 모델 선호 및 힌트 영속화
│   │   │   └── ui/
│   │   │       ├── dashboard/                       # 대시보드 화면, 뷰모델 및 비모달 첫 세션 힌트
│   │   │       │   ├── DashboardScreen.kt
│   │   │       │   └── DashboardViewModel.kt
│   │   │       ├── picker/                          # 국가 선택 화면 및 ViewModel
│   │   │       │   ├── NationPickerScreen.kt
│   │   │       │   └── NationPickerViewModel.kt
│   │   │       ├── settings/                        # AI 서술 모델 설정 화면 및 ViewModel
│   │   │       │   ├── SettingsScreen.kt
│   │   │       │   └── SettingsViewModel.kt
│   │   │       ├── theme/                           # UI_UX_SPEC 기반 벙커/터미널 테마 토큰
│   │   │       │   ├── Color.kt
│   │   │       │   └── Theme.kt
│   │   │       └── title/                           # 타이틀 화면 및 ViewModel (설정 진입 포함)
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
│           │   └── DataBootstrapTest.kt             # 타임스탬프 비교 부트스트랩 판정 단위 테스트
│           └── ui/
│               ├── dashboard/
│               │   └── DashboardViewModelTest.kt    # DEFCON/국가명 캐싱/첫 세션 힌트 단위 테스트
│               └── settings/
│                   └── SettingsViewModelTest.kt     # 기기 스펙 매핑/선호 파싱/힌트 해제 단위 테스트
```

---

## 2. 빌드 환경 및 명령어

### 요구 규격
- **Android Gradle Plugin (AGP)**: `8.10.0` (compileSdk 36 공식 지원, `android.suppressUnsupportedCompileSdk` 불필요)
- **Gradle Wrapper**: `8.11.1`
- **Kotlin**: `1.9.22` (모든 모듈 통일, JVM 모듈 유지)
- **Compose Compiler Extension**: `1.5.10`
- **Compose BOM**: `2024.04.01` (Compose 1.6.6 / Material3 1.2.1)
- **Jetpack DataStore**: `1.1.1` (Preferences DataStore)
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

Android SDK가 있는 환경에서만 `:android` 모듈을 빌드 트리에 넣습니다. `local.properties`의 `sdk.dir`, 환경변수 `ANDROID_HOME`, `ANDROID_SDK_ROOT` 중 하나가 실제 디렉터리를 가리키면 `include(":android")`가 켜집니다. SDK가 없으면 기존 JVM 모듈(`:app`, `:core:*`)만 빌드·테스트합니다.

---

## 4. 게임 데이터 부트스트랩

1. **APK 에셋 매핑**: 저장소 루트 `data/`를 assets 소스로 직접 매핑합니다(`assets.srcDirs(file("${rootDir}/data"))`). 그래서 에셋 루트에 `events/`, `leaders/`, `nations/`가 바로 놓입니다.
2. **런타임 복사** (`DataBootstrap`): 패키지 `lastUpdateTime`이 저장된 값과 다르거나 `nations/index.json`이 없으면 다시 복사합니다. 설치·업데이트마다 값이 바뀌므로 versionCode가 같은 개발 빌드를 다시 설치해도 데이터가 갱신됩니다.
3. **원자적 교체**: `filesDir/data_temp`에 먼저 복사한 뒤 rename으로 `filesDir/data`를 바꿉니다. 복사 중 앱이 죽어도 반쯤 복사된 디렉터리가 남지 않고, 이전 복사본에만 있던 파일도 함께 사라집니다.
4. **엔진 훅**: `:core:engine`의 `GameData.root`를 `filesDir/data`로 설정합니다. `NationStateFactory.resolveNationsDir()`와 `LeaderSuccession.load()`가 이 값을 먼저 봅니다. 값이 `null`인 JVM 환경에서는 기존 상대 경로 탐색이 그대로 동작합니다.

---

## 5. 백업 제외 정책

`docs/ONDEVICE_RUNTIME_SPEC.md` §9.3에 따라 모델 파일(`files/models/`)은 클라우드 백업과 기기 간 전송에서 빠집니다.
- `android:allowBackup="true"`, `android:dataExtractionRules="@xml/data_extraction_rules"`, `android:fullBackupContent="@xml/backup_rules"`
- `android:hasFragileUserData` 미사용
- `INTERNET` 권한 없음 (오프라인 게임 원칙)

---

## 6. AI 서술 모델 설정

- 타이틀 화면과 대시보드의 첫 세션 안내에서 설정 화면으로 들어갑니다.
- `AndroidDeviceProbe`가 `DeviceSpec`을 만듭니다. RAM은 `ActivityManager.MemoryInfo.totalMem`, 여유 저장공간은 `StatFs(filesDir).availableBytes`에서 읽습니다.
- 모델 목록, 사용 가능 여부와 사유, 추천, 실제 적용 모델은 모두 `:core:ai`의 `NarrationModelEligibility`(`evaluate`/`recommended`/`resolve`)가 정합니다. Android 쪽은 화면 매핑만 합니다.
- 선택값은 Preferences DataStore 키 `narration.model`에 enum 이름으로 저장합니다. 값이 없거나 모르는 값이면 `NONE`입니다.
- 실제 LLM 엔진과 다운로더가 아직 없어서 모델을 고르면 "다운로드: 아직 지원되지 않음 (이 빌드는 기본 템플릿으로 진행)"을 표시합니다.
- 첫 세션 안내(UI_UX_SPEC §6.4): 대시보드에 비모달 한 줄 "AI 서술은 설정에서 켤 수 있습니다"를 띄웁니다. 설정을 한 번 열거나 [닫기]를 누르면 DataStore에 기록되고 다시 나오지 않습니다.

### GPU 판정은 잠정 규칙

Vulkan 하드웨어 버전 1.1 이상(`FEATURE_VULKAN_HARDWARE_VERSION`, `0x401000`)이거나 OpenGL ES 3.1 이상(`reqGlEsVersion >= 0x30001`)이면 GPU 호환으로 봅니다. 실기기에서 LiteRT-LM GPU 로드를 확인하기 전까지 쓰는 임시 기준이며, 확인 결과에 따라 바뀔 수 있습니다.

---

## 7. 아직 없는 것

1. **게임 세이브 영속성 (Persistence)**: Android용 Room DB 또는 경량 SQLite 세이브/로드 구현 (JVM SQLite `:core:database` 대체).
2. **온디바이스 LLM 실제 런타임**: llama.cpp NDK JNI 및 LiteRT-LM 네이티브 바이너리 결합 (`:core:ai` 엔진 구현체 주입).
3. **모델 다운로더 파이프라인**: Google Play On-demand / Fast-follow 분할 에셋 팩 다운로드, SHA-256 검증 및 병합 처리.
4. **위기 모달 및 콘솔 흐름**: 4단계 위기 모달(`CrisisDirector`) 및 자유 텍스트 명령 콘솔(`CommandDirector`).
5. **오디오 파이프라인**: Media3 / ExoPlayer 및 SoundPool 연동 (`generate_sfx.py` 기반 절차적 사운드 재생).
