# Iron Millennium — UI/UX Design System, Visual Tension & Audio Specification

> **버전**: v1.0.0  
> **대상 플랫폼**: Android 10+ (API Level 29+), Target SDK 34+  
> **UI 툴킷**: Jetpack Compose 1.6+ (Material 3)  
> **사운드 파이프라인**: Procedural Wave Synthesis (Python stdlib `wave`/`struct`/`math`, `scripts/generate_sfx.py`), Android `SoundPool` & `Media3 / ExoPlayer`  
> **관련 문서**: [GDD.md](GDD.md), [ARCHITECTURE.md](ARCHITECTURE.md), [DATA_SCHEMA.md](DATA_SCHEMA.md), [AI_PROMPT_ENGINEERING.md](AI_PROMPT_ENGINEERING.md)

---

## 1. 개요 및 디자인 철학 (Overview & Design Vision)

### 1.1 벙커 작전상황실(War Room)의 분위기
*Iron Millennium*은 2000년 1월 1일 자정, 21세기의 문턱에서 국가 최고 통치권자가 되어 냉전 직후의 혼란, 닷컴 붕괴, 9·11 테러, 금융위기, 신냉전의 격랑을 헤쳐나가는 온디바이스 대전략 시뮬레이션입니다.

본 UI/UX 디자인 시스템의 핵심은 **"지하 50미터 최고사령부 NSC 벙커의 상황판(Situation Room Display)"**입니다.
- 밝고 가벼운 캐주얼 모바일 UI를 철저히 배제합니다.
- 어둡고 묵직한 **슬레이트 네이비(Slate Navy)** 배경 위에 아날로그 CRT 모니터의 **레이더 그린(Radar Phosphor Green)**과 **경고 앰버(Warning Amber)**, 위기 시 번쩍이는 **비상 레드(DEFCON 1 Red Alert)**를 통해 극한의 시각적 긴장감을 연출합니다.
- 고밀도 전술 데이터와 군사 기호, 비밀 등급(TOP SECRET) 스탬프, 타자기 통신 전문을 결합하여 플레이어가 실제 한 나라의 명운을 쥔 전시 내각 사령관의 자리에 앉아 있는 듯한 압도적 몰입감을 선사합니다.

### 1.2 UI/UX 4대 설계 기둥 (Pillars)
1. **극도의 긴장감 (Visual Tension & Audio Immersion)**:
   - 위기 상황(경제 위기, 군사 충돌, 안보 위협)이 감지되면 화면 전체가 앰버/레드로 고동치며(Pulsing Alert Tint), 심장 박동 메트로놈과 공습 사이렌이 플레이어의 판단을 촉박하게 압박합니다.
2. **하드코어 현실성 & 군사 규격 (Hard Geopolitical Realism)**:
   - NATO 군사 기호(Mil-Std-2525), 군사 통신 약어, 1급 기밀 스탬프, 관료주의적 결재 서류 폴더 질감을 적용하여 진지하고 권위 있는 분위기를 견지합니다.
3. **고밀도 정보 계층 (High-Density Hierarchy)**:
   - 모바일 화면의 제한된 공간 안에서 국고, 안정도, 전략 자원(철강/석유/희토류/반도체), 군사 준비태세를 한눈에 파악할 수 있도록 모노스페이스 수치 패널과 직관적 게이지를 배치합니다.
4. **턴 템포 최적화 (Optimized for 120-Turn Session)**:
   - 120턴(2시간) 세션 규칙에 맞추어 턴당 60~75초 내에 [브리핑 확인(20s) → 돌발 위기 선택(20s) → 부처 명령 하달(20s) → 턴 전환(5s)]이 막힘없이 흐르도록 원터치 스킵 및 명확한 시각적 차이점(Delta Badge)을 제공합니다.

---

## 2. 벙커 상황실 디자인 시스템 (War Room Design System)

### 2.1 컬러 팔레트 & 토큰 규격

벙커 상황실 환경을 표현하기 위한 기준 색상 체계는 딥 슬레이트 네이비와 고대비 형광 인광색의 조합으로 구성됩니다.

```mermaid
graph LR
    subgraph Background ["Base Environment (Bunker Slate)"]
        B0["Void Slate #070A0F"]
        B1["Deep Bunker Navy #0B111B"]
        B2["Panel Charcoal #121A27"]
        B3["Card Surface #1A2436"]
    end
    subgraph Accents ["Tactical Signals"]
        R1["Radar Phosphor #00FF66"]
        A1["Warning Amber #FFB300"]
        D1["DEFCON Red #FF1E27"]
        C1["Classified Crimson #C62828"]
    end
    subgraph Monospace ["Terminal Elements"]
        M1["CRT Amber #FFC107"]
        M2["Phosphor Glow #3300FF66"]
    end
```

#### 디자인 토큰 매트릭스 (Hex & Usage)

| 토큰 명칭 | Hex 코드 | 용도 및 의미 | Compose 토큰 매핑 |
| :--- | :--- | :--- | :--- |
| `BunkerVoid` | `#070A0F` | 최하단 스크린 베이스, 비네트 심연 | `MaterialTheme.colorScheme.background` |
| `BunkerNavy` | `#0B111B` | 상황판 기본 배경, 벙커 외벽 | `MaterialTheme.colorScheme.surface` |
| `PanelSurface` | `#121A27` | 대시보드 모듈, 정보 패널 프레임 | `MaterialTheme.colorScheme.surfaceVariant` |
| `CardElevated` | `#1A2436` | 선택지 카드, 팝업 컨테이너 | `MaterialTheme.colorScheme.surfaceBright` |
| `BorderTactical` | `#2A3B54` | 전술 패널 테두리, 그리드 선 | `MaterialTheme.colorScheme.outline` |
| `RadarGreen` | `#00FF66` | 정상 상태, 군사 좌표, 승인 지표 | `WarRoomColors.RadarGreen` |
| `RadarGreenGlow` | `#3300FF66` | 레이더 스캔 잔상, 인광 글로우 | `WarRoomColors.RadarGlow` |
| `AmberWarning` | `#FFB300` | 경제 경보, 자원 부족, DEFCON 3 | `WarRoomColors.AmberWarning` |
| `RedAlert` | `#FF1E27` | 비상사태, 군사 충돌, DEFCON 1/2 | `WarRoomColors.RedAlert` |
| `CrimsonStamp` | `#C62828` | TOP SECRET / 기밀 결재 스탬프 | `WarRoomColors.ClassifiedCrimson` |
| `TerminalAmber` | `#FFC107` | 타자기 텔레타이프 글자, 보고서 | `WarRoomColors.TerminalAmber` |
| `TextPrimary` | `#E0E6ED` | 고대비 정보 텍스트 (가독성 100%) | `MaterialTheme.colorScheme.onSurface` |
| `TextSecondary` | `#8C9BAE` | 라벨, 부처 명칭, 단위 표기 | `MaterialTheme.colorScheme.onSurfaceVariant` |
| `TextDim` | `#48596E` | 비활성 데이터, 보조 격자 좌표 | `WarRoomColors.TextDim` |

### 2.2 타이포그래피 시스템 (Typography)

군용 터미널의 기계적 명료함과 기밀문서의 공적 권위를 전달하기 위해 3종의 서체 계통을 분리하여 사용합니다.

1. **Terminal Monospace (`JetBrains Mono` / `Roboto Mono`)**:
   - 자원 수치, 날짜/시간(2000.01), 경제 변동폭(`+5.4%`), 위도/경도, 군사 편제 코드.
   - 모든 숫자는 고정폭(Tabular Numbers)으로 렌더링되어 턴 전환 시 흔들림 없는 시각적 안정성을 보장합니다.
2. **Tactical Stencil / Header (`Share Tech Mono` / `Chakra Petch`)**:
   - 화면 타이틀, 모달 헤드라인, DEFCON 등급 표시, 긴급 작전명.
   - 군용 콘솔 하드웨어에 음각된 스텐실 폰트 느낌을 재현.
3. **Executive Sans (`Inter` / `Roboto`)**:
   - 2~3문단의 월간 기밀 브리핑 본문, 위기 설명문, 정책 설명.
   - 모바일 환경에서 장시간 플레이 시 눈의 피로를 최소화하는 높은 판독성(Legibility).

```kotlin
// Android Jetpack Compose Typography Tokens
val WarRoomTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = 2.sp,
        color = Color(0xFFE0E6ED)
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = 1.5.sp,
        color = Color(0xFFFFB300)
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 0.5.sp,
        color = Color(0xFFE0E6ED)
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        color = Color(0xFFC0CAD5)
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        color = Color(0xFF8C9BAE)
    )
)
```

### 2.3 CRT 스캔라인 & 인광 오버레이 (CRT Scanline & Phosphor Overlay)

상황실 모니터 화면 특유의 레트로 전술 디스플레이 질감을 Jetpack Compose `Canvas` 위에서 실시간으로 렌더링합니다. 별도의 비트맵 텍스처 없이 수학적 선 드로잉과 블렌드 모드로 구동되어 0MB의 텍스처 메모리를 유지합니다.

```kotlin
@Composable
fun CrtScanlineOverlay(
    modifier: Modifier = Modifier,
    scanlineAlpha: Float = 0.12f,
    lineSpacingDp: Dp = 4.dp,
    flickerAlpha: Float = 0.02f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "CrtFlicker")
    val flicker by infiniteTransition.animateFloat(
        initialValue = -flickerAlpha,
        targetValue = flickerAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(80, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FlickerAnim"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val spacingPx = lineSpacingDp.toPx()
        val totalLines = (size.height / spacingPx).toInt()
        val currentAlpha = (scanlineAlpha + flicker).coerceIn(0.01f, 0.3f)

        for (i in 0..totalLines) {
            val y = i * spacingPx
            drawLine(
                color = Color.Black.copy(alpha = currentAlpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.2f
            )
        }

        // 외곽 CRT 비네트 섀도우 (Vignette)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                center = center,
                radius = size.maxDimension * 0.7f
            )
        )
    }
}
```

### 2.4 군사 규격 기호 및 스탬프 시스템

1. **DEFCON 경계 태세 인디케이터**:
   - `DEFCON 5`: 안보 정상 (Radar Green `#00FF66`)
   - `DEFCON 4`: 정보 감시 강화 (Cyan Blue `#00D2FF`)
   - `DEFCON 3`: 공군 출격 대기 / 동원령 준비 (Amber Warning `#FFB300`)
   - `DEFCON 2`: 무장 충돌 임박 / 전군 비상 (Neon Orange `#FF6D00`)
   - `DEFCON 1`: 최고 전쟁 태세 / 핵전력 가동 (Red Alert Flashing `#FF1E27`)
2. **비밀 등급 결재 스탬프**:
   - `TOP SECRET // NOFORN` (1급 기밀 / 외국인 열람 금지)
   - `EYES ONLY FOR COMMANDER-IN-CHIEF` (통치권자 단독 열람)
   - `DECLASSIFIED` (기밀 해제 - 지난 턴 사후 평가)
   - 디자인: 24도 기울어진 굵은 사각 테두리, 거친 활자 질감, 붉은색 인주 번짐 효과.

---

## 3. 시각적 긴장감 및 이미지 연출 시스템 (Visual Tension System)

### 3.1 16:9 와이드 이벤트 일러스트 배너 규격

모든 돌발 사건, 월간 기밀 사건, 역사적 사건은 플레이어의 시야 상단을 장악하는 **16:9 와이드 배너**를 통해 보도사진 수준의 현장감을 제공합니다.

```
+-------------------------------------------------------------------+
| [TOP SECRET] DEPT. OF DEFENSE INTELLIGENCE SUMMARY    2001.09.11  |
| +---------------------------------------------------------------+ |
| |                                                               | |
| |               16:9 TACTICAL EVENT BANNER                      | |
| |              (1280 x 720 WebP Q82 Compressed)                 | |
| |               Grainy Reconnaissance Footage                   | |
| |                                                               | |
| | [REC] 09:14:22 UTC             GRID 40.7128° N, 74.0060° W    | |
| +---------------------------------------------------------------+ |
| >>> EVENT HEADLINE: 펜타곤 및 세계무역센터 긴급 테러 발생        |
+-------------------------------------------------------------------+
```

#### 배너 기술 사양 및 파이프라인
1. **스키마 매핑**:
   - 이벤트 데이터 모델 내 `image_asset_path: String` 필드와 1:1 매핑.
   - 예: `assets/events/2001_09_terror.webp`, `assets/events/2000_03_dotcom.webp`.
2. **해상도 및 압축 규격**:
   - 마스터 규격: `1920 x 1080` (16:9)
   - 앱 내 탑재 최적화 규격: `1280 x 720` (WebP 손실압축 Q82, 파일당 용량 ~80KB~120KB)
   - 모바일 썸네일 캐시 규격: `640 x 360`
3. **아트 디렉션 & 후처리 필터**:
   - **군용 감시 카메라 / 정찰 위성 룩**: 흑백 또는 저채도(Desaturated -40%), 필름 그레인(Film Grain 15%), 가장자리 비네팅.
   - **HUD 오버레이**: 좌측 상단 녹화 마크(`[REC] 00:00`), 우측 상단 위도/경도 그리드 좌표, 중앙 타겟팅 레티클 십자선(`+`).
4. **계층형 Fallback 파이프라인**:
   - `1단계`: 지정된 고유 이벤트 이미지(`image_asset_path`) 로드.
   - `2단계`: 파일 부재 시 카테고리별 정밀 전술 일러스트 로드 (`military_default.webp`, `economy_default.webp`, `diplomacy_default.webp`).
   - `3단계`: 이미지 에셋 완전 부재 시 Compose Canvas 기반 **프로시저럴 레이더 스캔 애니메이션** 자동 렌더링.

### 3.2 화면 틴트 & 경보 플래시 시스템 (Alert Tint & Flashing)

국가 지표 및 위기 심각도에 따라 전체 뷰포트의 경계와 표면이 실시간으로 반응하여 플레이어의 아드레날린을 자극합니다.

```mermaid
stateDiagram-v2
    [*] --> NormalSlate: 안정도 > 60% & 평시
    NormalSlate --> EconomicAmber: 인플레이션 > 8% OR 국고 적자 심각
    NormalSlate --> MilitaryRed: 교전 발발 OR DEFCON 1~2 OR 안정도 < 30%
    EconomicAmber --> MilitaryRed: 전시 선포
    MilitaryRed --> NormalSlate: 사태 수습
    MilitaryRed --> GameOverBlack: 국가 붕괴 / 수도 함락
```

#### 상태별 틴트 애니메이션 파라미터

| 상태 등급 | 틴트 컬러 | 애니메이션 주기 | Easing 곡선 | 시각 효과 |
| :--- | :--- | :--- | :--- | :--- |
| **Normal Slate** | `Color.Transparent` | 정적 (0 ms) | N/A | 깨끗한 상황판 슬레이트 네이비 |
| **Economic Amber** | `#33FFB300` (Alpha 20%) | 1,400 ms (느린 맥동) | `FastOutSlowInEasing` | 화면 가장자리 앰버 호흡 효과 |
| **DEFCON 1 Red Alert**| `#59FF1E27` (Alpha 35%) | 600 ms (급박한 섬광) | `LinearEasing` (Strobe) | 벙커 적색 비상등 점멸 + 경보음 동기화 |
| **Covert / Cyber Crisis** | `#3300FF66` (Alpha 20%) | 800 ms (글리치) | `FastOutLinearInEasing`| 레이더 인광 그린 수평 왜곡선 글리치 |

```kotlin
@Composable
fun VisualTensionScreenContainer(
    threatLevel: ThreatLevel,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "AlertPulse")
    
    val isReducedFlashMode = LocalReducedFlashMode.current // docs/PLAYER_EXPERIENCE.md §6 광과민성 안전 정책
    
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = when (threatLevel) {
            ThreatLevel.DEFCON_1_RED -> if (isReducedFlashMode) 0.15f else 0.35f
            ThreatLevel.AMBER_WARNING -> if (isReducedFlashMode) 0.12f else 0.22f
            ThreatLevel.CYBER_INTRUSION -> if (isReducedFlashMode) 0.12f else 0.25f
            ThreatLevel.NORMAL -> 0.0f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (threatLevel) {
                    ThreatLevel.DEFCON_1_RED -> if (isReducedFlashMode) 1200 else 600 // 600ms (1.67Hz) <= 3 flashes/sec 준수
                    ThreatLevel.AMBER_WARNING -> if (isReducedFlashMode) 1600 else 900
                    ThreatLevel.CYBER_INTRUSION -> if (isReducedFlashMode) 1000 else 500
                    ThreatLevel.NORMAL -> 1000
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseAlphaAnim"
    )

    val tintColor = when (threatLevel) {
        ThreatLevel.DEFCON_1_RED -> Color(0xFFFF1E27)
        ThreatLevel.AMBER_WARNING -> Color(0xFFFFB300)
        ThreatLevel.CYBER_INTRUSION -> Color(0xFF00FF66)
        ThreatLevel.NORMAL -> Color.Transparent
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF070A0F))) {
        // 메인 콘텐츠
        content()

        // 긴장감 틴트 오버레이 (화면 외곽 중심 방사형 비네트)
        if (threatLevel != ThreatLevel.NORMAL) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, tintColor.copy(alpha = pulseAlpha)),
                        center = center,
                        radius = size.maxDimension * 0.75f
                    )
                )
            }
        }

        // CRT 스캔라인 항시 오버레이
        CrtScanlineOverlay()
    }
}
```

### 3.3 기밀 보고서 타자기(Typewriter) 텍스트 스트리밍 엔진

월간 정세 보고서와 긴급 전문은 한 글자씩 타자기가 찍히는 듯한 전신 타자기(Teletype) 스트리밍 효과로 출력됩니다.

1. **스트리밍 속도**:
   - 일반 문자: 글자당 **22ms**
   - 구두점(`.`, `!`, `?`): 극적 긴장을 위한 **180ms 일시정지**
   - 쉼표(`,`): **80ms 일시정지**
2. **커서 애니메이션**:
   - 텍스트 끝에 붉은색 또는 앰버색 블록 커서(`█`)가 450ms 주기로 점멸.
3. **사용자 편의 인터랙션 (Skip on Tap)**:
   - 화면 아무 곳이나 터치하면 즉시 전체 텍스트가 0ms로 일괄 표출(Fast-Forward).
4. **오디오 동기화**:
   - 글자 출력 시 2~3글자마다 기계식 텔레타이프 스트라이커 클릭 SFX(`teletype_key.wav`)를 비동기로 트리거.
5. **라이브 생성 스트리밍 (자유 명령 응답)**:
   - 텍스트가 SLM에서 토큰 단위로 도착하는 경우(자유 명령 `official_report`. 선행 생성 캐시 미스는 스트리밍 없이 템플릿 브리핑으로 대체) 타자기는 도착한 글자를 버퍼에 쌓아 순서대로 찍는다. 글자당 22ms(약 45자/초)는 생성 속도(추정 25~50 tok/s, 한국어 약 1토큰/음절)와 비슷한 수준이므로 표시가 생성에 거의 붙어 간다.
   - 구두점·쉼표 일시정지는 버퍼에 다음 글자가 이미 쌓여 있을 때만 적용하고, 버퍼가 비면 생략한다. Skip on Tap은 지금까지 도착한 텍스트만 일괄 표출하고 이후 토큰은 즉시 이어 붙인다.
   - 첫 토큰이 3초(TTFT 데드라인) 안에 오지 않으면 Room DB 템플릿으로 전환한다 ([ONDEVICE_RUNTIME_SPEC §4.3](ONDEVICE_RUNTIME_SPEC.md)).

```kotlin
@Composable
fun ClassifiedTypewriterText(
    fullText: String,
    modifier: Modifier = Modifier,
    charDelayMs: Long = 22L,
    onComplete: () -> Unit = {},
    onCharEmitted: () -> Unit = {}
) {
    var displayedLength by remember(fullText) { mutableStateOf(0) }
    val isFinished = displayedLength >= fullText.length

    // 커서 점멸
    val transition = rememberInfiniteTransition(label = "CursorBlink")
    val cursorVisible by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CursorVisibility"
    )

    LaunchedEffect(fullText) {
        displayedLength = 0
        for (i in fullText.indices) {
            displayedLength = i + 1
            if (i % 3 == 0) onCharEmitted()

            val char = fullText[i]
            val delayTime = when (char) {
                '.', '!', '?' -> 180L
                ',' -> 80L
                '\n' -> 120L
                else -> charDelayMs
            }
            delay(delayTime)
        }
        onComplete()
    }

    // 탭 시 전체 즉시 노출
    Box(
        modifier = modifier.clickable {
            if (!isFinished) {
                displayedLength = fullText.length
                onComplete()
            }
        }
    ) {
        val visibleString = fullText.take(displayedLength)
        val cursor = if (!isFinished && cursorVisible > 0.5f) " █" else ""

        Text(
            text = visibleString + cursor,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFE0E6ED),
                lineHeight = 22.sp
            )
        )
    }
}
```

---

## 4. 절차적 오디오 시스템 명세 (Audio System Specification)

외부 상용 사운드 에셋이나 라이선스 비용 없이, **Python 표준 라이브러리(`wave` / `struct` / `math` / `random`)만 사용하는 100% 무손실 절차적 사운드 생성 파이프라인**을 제공합니다 (numpy 등 서드파티 의존성 0). 개발자는 `python3 scripts/generate_sfx.py`를 실행하여 16-bit 44.1kHz mono WAV 포맷의 군용 사운드를 `assets/audio/sfx/`에 직접 빌드할 수 있습니다.

### 4.1 절차적 사운드 신디사이저 레시피 (Python Script)

#### `scripts/generate_sfx.py` (정본 — 실제 생성 스크립트)
다음 파이썬 스크립트는 **표준 라이브러리만으로** 6종의 효과음/앰비언스를 수학적 함수(사인파 주파수 변조, tanh 소프트 클리핑, 지수 감쇄 엔벨로프, 화이트 노이즈 버스트)로 직접 합성하여 `assets/audio/sfx/`에 출력합니다. 빌드 시 Gradle 태스크 또는 수동 복사로 `app/src/main/res/raw/`에 배치합니다.

| 파일명 (`assets/audio/sfx/`) | 용도 | 길이 | 상태 |
| :--- | :--- | :--- | :--- |
| `alert_klaxon.wav` | DEFCON 1 / 적색 경보 사이렌 (850±250Hz 워블) | 2.0s | ✅ 생성됨 |
| `radar_ping.wav` | 레이더/소나 탐지 핑 (2.4kHz 지수 감쇄) | 1.5s | ✅ 생성됨 |
| `teletype_key.wav` | 텔레타이프 타건음 (브리핑 타자 효과) | 0.12s | ✅ 생성됨 |
| `radio_chirp.wav` | 전술 무전 PTT 처프 (1750→2100Hz) | 0.18s | ✅ 생성됨 |
| `classified_stamp.wav` | 극비 결재 스탬프 타격음 (75→40Hz 썸프) | 0.45s | ✅ 생성됨 |
| `bunker_ambient.wav` | 지하 벙커 환기 험 + 심장박동 펄스 (루프 BGM) | 4.0s | ✅ 생성됨 |

```python
#!/usr/bin/env python3
"""
Iron Millennium — Procedural SFX Synthesizer
Generates 16-bit 44.1kHz mono WAV sound effects using only the Python standard library.
"""

import math
import os
import random
import struct
import wave

SAMPLE_RATE = 44100
OUT_DIR = os.path.join(os.path.dirname(__file__), "..", "assets", "audio", "sfx")
os.makedirs(OUT_DIR, exist_ok=True)


def write_wav(filename: str, samples: list[float]):
    filepath = os.path.join(OUT_DIR, filename)
    with wave.open(filepath, "w") as wav_file:
        wav_file.setnchannels(1)  # Mono
        wav_file.setsampwidth(2)  # 16-bit
        wav_file.setframerate(SAMPLE_RATE)
        raw_data = bytearray()
        for s in samples:
            # Clamp between -1.0 and 1.0
            clamped = max(-1.0, min(1.0, s))
            int_val = int(clamped * 32767.0)
            raw_data.extend(struct.pack("<h", int_val))
        wav_file.writeframes(raw_data)
    print(f"Generated: {filepath} ({len(samples)} samples, {len(samples)/SAMPLE_RATE:.2f}s)")


def gen_red_alert_klaxon():
    """Defcon 1 Red Alert Siren (Wailing between 750Hz and 1100Hz)"""
    duration = 2.0  # 2 seconds
    total_samples = int(SAMPLE_RATE * duration)
    samples = []
    phase = 0.0

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # 1 Hz wailing frequency modulation
        freq = 850 + 250 * math.sin(2 * math.pi * 1.5 * t)
        phase += 2 * math.pi * freq / SAMPLE_RATE
        # Square-ish sine wave for retro alarm buzzer sound
        val = math.sin(phase)
        buzzer = math.tanh(val * 2.5) * 0.7
        samples.append(buzzer)
    write_wav("alert_klaxon.wav", samples)


def gen_radar_ping():
    """High-pitched submarine/radar sonar ping with exponential decay"""
    duration = 1.5
    total_samples = int(SAMPLE_RATE * duration)
    samples = []
    base_freq = 2400.0

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        envelope = math.exp(-3.5 * t)  # Exponential decay
        val = math.sin(2 * math.pi * base_freq * t) * envelope * 0.8
        samples.append(val)
    write_wav("radar_ping.wav", samples)


def gen_teletype_key():
    """Mechanical teletype/typewriter strike with ink impact snap"""
    duration = 0.12
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        noise = (random.random() * 2 - 1) * math.exp(-60 * t)
        click = math.sin(2 * math.pi * 800 * t) * math.exp(-40 * t)
        val = (noise * 0.6 + click * 0.4) * 0.8
        samples.append(val)
    write_wav("teletype_key.wav", samples)


def gen_radio_chirp():
    """Tactical radio start/end beep (Motorola/Harris chirp)"""
    duration = 0.18
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        if t < 0.08:
            freq = 1750
        elif t < 0.16:
            freq = 2100
        else:
            freq = 1200
        noise = (random.random() * 2 - 1) * 0.1
        tone = math.sin(2 * math.pi * freq * t) * 0.6
        samples.append(tone + noise)
    write_wav("radio_chirp.wav", samples)


def gen_classified_stamp():
    """Heavy low-frequency wooden stamp thud approving classified orders"""
    duration = 0.45
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # Low thud (75Hz dropping to 40Hz)
        freq = 75 - 35 * (t / duration)
        thud = math.sin(2 * math.pi * freq * t) * math.exp(-12 * t)
        snap = (random.random() * 2 - 1) * math.exp(-80 * t) * 0.5
        samples.append((thud * 0.8 + snap * 0.3))
    write_wav("classified_stamp.wav", samples)


def gen_bunker_ambient():
    """Dark low-frequency ventilation hum with subtle tension rhythm (4-second loop)"""
    duration = 4.0
    total_samples = int(SAMPLE_RATE * duration)
    samples = []

    for i in range(total_samples):
        t = i / SAMPLE_RATE
        # Deep 55Hz rumble + 110Hz harmonic
        rumble = math.sin(2 * math.pi * 55 * t) * 0.35 + math.sin(2 * math.pi * 110 * t) * 0.15
        # Subtle heartbeat pulse every 1 second
        beat_phase = (t % 1.0)
        pulse = math.exp(-15 * beat_phase) * 0.25 if beat_phase < 0.3 else 0.0
        # Air ventilation noise
        air = (random.random() * 2 - 1) * 0.04
        samples.append(rumble + pulse + air)
    write_wav("bunker_ambient.wav", samples)


if __name__ == "__main__":
    print("Synthesizing Iron Millennium procedural SFX pack...")
    gen_red_alert_klaxon()
    gen_radar_ping()
    gen_teletype_key()
    gen_radio_chirp()
    gen_classified_stamp()
    gen_bunker_ambient()
    print("All procedural SFX generated successfully in assets/audio/sfx/")
```

### 4.2 군용 무전 음성 필터 파이프라인 (Military Radio DSP Filter) — *planned (not yet generated)*

> **상태: planned (not yet generated)** — 현재 저장소에 이 필터의 구현 스크립트나 Radio VO 산출물은 없습니다. 구현 시에도 `scripts/generate_sfx.py`와 동일하게 Python 표준 라이브러리만 사용(IIR 필터는 직접 차분방정식으로 구현)하며, 오프라인 사전 베이킹 방식으로 생성합니다.

기본 TTS(Text-To-Speech) 음성 합성 출력물에 암호화 군용 전술 무전기(Tactical Encrypted VHF Radio)의 특성을 실시간 또는 사전 베이킹 단계에서 주입하는 DSP 파이프라인입니다.

```mermaid
graph LR
    CleanTTS["Clean TTS Audio<br/>(WAV 44.1kHz)"] --> Bandpass["Bandpass Filter<br/>(300Hz ~ 3,200Hz)"]
    Bandpass --> Bitcrush["Bitcrush & Decimation<br/>(8-bit Quant, 8kHz Rate)"]
    Bitcrush --> Overdrive["Harmonic Saturation<br/>(Soft-Clipping Tanh)"]
    Bitcrush --> HumNoise["White Noise &<br/>60Hz Hum Injection"]
    Overdrive & HumNoise --> Squelch["Squelch Lead-in / Out<br/>(PTT Chirp Burst)"]
    Squelch --> RadioVO["Authentic Military VO<br/>(Bunker Radio Broadcast)"]
```

#### 무전 필터 핵심 파라미터 규격
1. **대역 통과 필터 (Bandpass Filter)**:
   - 음성 주파수를 `300 Hz` ~ `3,200 Hz` (군용 전화/무전 표준 음성 통신 대역)로 엄격히 제한하여 초저역 웅웅거림과 초고역 청명함을 거칠게 깎아냄.
   - 4차 버터워스(Butterworth) IIR 필터 적용.
2. **비트크러시 및 다운샘플링 (Quantization & Decimation)**:
   - 동적 분해능을 8-bit로 양자화하여 양자화 왜곡 잡음(Quantization Noise Floor) 형성.
   - 샘플 레이트를 8,000Hz로 간이 다운샘플링 후 리샘플.
3. **새추레이션 (Soft-Clipping Overdrive)**:
   - $f(x) = \tanh(1.8 \times x)$ 수식을 통과시켜 아날로그 진공관 무전기 특유의 따뜻하고 거친 찌그러짐 유도.
4. **스퀠치 버스트 결합 (PTT Lead-in / Lead-out)**:
   - 음성 시작 전 **120ms 무전기 송신 개시음(Chirp)** 자동 병합.
   - 음성 종료 직후 **180ms 노이즈 스퀠치 꼬리(Squelch Tail)** 자동 병합.

### 4.3 벙커 앰비언트 드론 & 동적 심장박동 메트로놈 (Dynamic Heartbeat BGM)

상황실의 긴장감은 거대한 BGM 멜로디 대신, **지하 콘크리트 공조 시스템의 초저역 공명음**과 **국가 위기 수치에 동기화되는 심장박동 메트로놈**으로 연출됩니다.

1. **지하 벙커 저역 공명 앰비언트**:
   - **현재 생성됨**: `bunker_ambient.wav` — 55Hz 럼블 + 110Hz 하모닉 + 1초 주기 심장박동 펄스 + 환기 노이즈, **4초 심리스 루프** (`scripts/generate_sfx.py`의 `gen_bunker_ambient()`).
   - **planned (not yet generated)**: 45Hz ~ 55Hz 바이노럴 드론(48/52Hz 간섭), 30초 주기 확장 루프. 아래 코드는 설계 스케치이며, 실제 구현 시 stdlib(`math`/`random`) 루프로 이식한다.
   - 지하 깊은 벙커의 환기구 공기 흐름과 대형 서버 랙의 웅장한 진동음을 모사.
2. **동적 심장박동 메트로놈 (Dynamic Tension Heartbeat)**:
   - 플레이어의 현재 국가 안정도(`Stability`) 및 `DEFCON` 등급에 따라 분당 박자 수(BPM)가 부드럽게 가변:
     - `DEFCON 5 / 평화기` (안정도 70% 이상): **60 BPM** (묵직하고 느긋한 배경 펄스)
     - `DEFCON 4` (안정도 50%~69%): **72 BPM**
     - `DEFCON 3 / 경제 경보` (안정도 35%~49%): **88 BPM**
     - `DEFCON 2 / 군사 위기` (안정도 20%~34%): **108 BPM**
     - `DEFCON 1 / 핵전쟁 및 붕괴 직전` (안정도 20% 미만): **130 BPM** (가쁜 호흡, 긴박한 공포감 조성)

```python
# planned (not yet generated) — stdlib-only design sketch; reuses write_wav() from scripts/generate_sfx.py
def gen_bunker_ambient_drone(duration_sec=30.0):
    """
    30-second seamless loop bunker sound bed.
    48Hz / 52Hz binaural sub-bass beat + low-passed ventilation noise.
    """
    total = int(SAMPLE_RATE * duration_sec)
    samples = []
    lp = 0.0  # one-pole low-pass state for duct air noise
    for i in range(total):
        t = i / SAMPLE_RATE
        # 48Hz + 52Hz interference -> 4Hz beating pulse
        sub = 0.5 * math.sin(2 * math.pi * 48.0 * t) + 0.5 * math.sin(2 * math.pi * 52.0 * t)
        lp += 0.02 * ((random.random() * 2 - 1) * 0.08 - lp)
        samples.append((sub + lp) * 0.45)
    write_wav("bunker_ambient_drone.wav", samples)
```

### 4.4 안드로이드 오디오 아키텍처 (`SoundPool` & `Media3`)

모바일 환경에서 오디오 레이텐시를 15ms 이하로 억제하기 위해 이원화 아키텍처를 채택합니다.

```mermaid
graph TD
    UI_Events["UI 상호작용 / 타자기 / 경보 발령"] --> SFX_Router{"사운드 성격 판별"}
    
    subgraph LowLatencyPool ["저지연 효과음 (< 15ms)"]
        SFX_Router -- "짧은 단발음 (클릭, 핑, 타자기, 스탬프)" --> SoundPoolManager["Android SoundPool<br/>- 최대 8개 동시 스트림<br/>- 메모리 사전 로드<br/>- Zero Garbage Collection"]
    end
    
    subgraph StreamingEngine ["장기 스트리밍 & BGM"]
        SFX_Router -- "긴 루프 / 음성 브리핑" --> ExoPlayerManager["Jetpack Media3 / ExoPlayer<br/>- 벙커 앰비언트 루프 재생<br/>- 심장박동 동적 템포 조정<br/>- Radio VO 브리핑 음성 스트림"]
    end
    
    SoundPoolManager --> AudioTrackOut["안드로이드 시스템 오디오 믹서"]
    ExoPlayerManager --> AudioTrackOut
```

1. **`SoundPool` (단발성 인터랙션)**:
   - 타자기 타건음(`teletype_key.wav`), 버튼 클릭, 결재 스탬프 타격(`classified_stamp.wav`), 레이더 핑(`radar_ping.wav`), 경보(`alert_klaxon.wav`), 무전 처프(`radio_chirp.wav`).
   - 게임 시작 시 메모리에 바이트 버퍼로 상주하여 GC 발생 없이 무지연 재생.
2. **`ExoPlayer` / `Media3` (앰비언트 & 음성 브리핑)**:
   - 벙커 공조 앰비언트 BGM 및 라디오 통신 음성 파일 재생.
   - 무전 음성 브리핑 재생 시 앰비언트 BGM 볼륨을 자동으로 40% 덕킹(Audio Ducking).

---

## 5. 화면 와이어프레임 및 Jetpack Compose 컴포넌트

게임의 핵심 4대 뷰에 대한 ASCII 와이어프레임과 실제 작동 가능한 Jetpack Compose 프로덕션 컴포넌트 코드입니다.

---

### 5.1 뷰 1: 국가 상황판 대시보드 (`NationalDashboardScreen`)

국정의 모든 핵심 지표(자원, 지지율, 안정도, 군사력, DEFCON)와 세계 정세를 한눈에 통제하는 중심 작전 화면입니다.

#### ASCII 와이어프레임
```
+-------------------------------------------------------------------+
| [KOR] 대한민국 | 2000년 03월 (Turn 3/120) | DEFCON [3] | PP: 145 (+15)|
+-------------------------------------------------------------------+
| [안정도] [████████░░] 78%   |   [지지율] [███████░░░] 65%         |
+-------------------------------------------------------------------+
|  [자원 수급 현황 (월간 밸런스)]                                   |
|  인력: 5,200K  | 철강: 140 (+12)  | 석유: 62 (-4!)                |
|  희토류: 18    | 반도체: 74 (+8)  | 국고: $84.2B (-$1.2B)         |
+-------------------------------------------------------------------+
|                                                                   |
|                   한반도 및 동아시아 작전 지도                    |
|             (NATO 기호 전술 부대 배치 & 작전선)                   |
|                                                                   |
|   [육군 28사단]     [기동함대 7전단]     [공군 12비행단]          |
|   보급태세: 85%     해상초계: 정상       초계비행: 즉각대응       |
|                                                                   |
+-------------------------------------------------------------------+
| [외교 정세 요약]  USA: +85 (동맹) | JPN: +60 | CHN: +45 | PRK: -75 |
+-------------------------------------------------------------------+
| [월간 브리핑 열람] | [내각 결재 콘솔] | >>> [턴 종료 및 결재] >>> |
+-------------------------------------------------------------------+
```

**헤더 체제·지도자 줄(POLITICS_PLAN P5).** CLI 대시보드 헤더의 DEFCON 줄 아래에 `체제: 민주주의 | 지도자: 김대중 (Kim Dae-jung) · 성향 온건`이 붙는다. 값은 `DashboardHeaderState.governmentLabel`(체제 한국어 이름), `leaderName`(`WorldState.leaders`의 현직), `leaderLeaning`(정부 성향 온건·중도·강경, 없으면 생략)이다. 체제가 바뀌거나(체제 전환 위기·개헌) 지도자가 교체되면 같은 턴에 바뀐다. 줄이 화면 폭을 넘으면 다른 헤더 줄처럼 잘린다.

#### Jetpack Compose 구현 코드
```kotlin
@Composable
fun NationalDashboardScreen(
    nationState: NationState,
    onOpenBriefing: () -> Unit,
    onOpenCabinet: () -> Unit,
    onEndTurn: () -> Unit,
    modifier: Modifier = Modifier
) {
    VisualTensionScreenContainer(
        threatLevel = when {
            nationState.domestic.stability < 30 -> ThreatLevel.DEFCON_1_RED
            nationState.economy.inflation > 7.0 -> ThreatLevel.AMBER_WARNING
            else -> ThreatLevel.NORMAL
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            // 1. 최상단 전술 상황 바
            TopTacticalStatusBar(nationState)

            Spacer(modifier = Modifier.height(8.dp))

            // 2. 안정도 & 지지율 듀얼 게이지
            StabilityAndOpinionGauges(
                stability = nationState.domestic.stability,
                publicOpinion = nationState.domestic.publicOpinion
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3. 6대 전략 자원 수급 티커 패널
            ResourceTickerPanel(nationState.resources)

            Spacer(modifier = Modifier.height(10.dp))

            // 4. 중앙 작전지도 및 군사 배치 뷰포트
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF2A3B54), RoundedCornerShape(4.dp))
                    .background(Color(0xFF0D1420))
            ) {
                TacticalMapCanvas(military = nationState.military)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5. 하단 작전 명령 도크
            BottomCommandDock(
                onOpenBriefing = onOpenBriefing,
                onOpenCabinet = onOpenCabinet,
                onEndTurn = onEndTurn
            )
        }
    }
}

@Composable
fun TopTacticalStatusBar(state: NationState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF121A27), RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "[${state.playerNation.id}] ${state.playerNation.name}",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF00FF66)
        )
        Text(
            text = "${state.turn.year}년 ${state.turn.month}월 (Turn ${calculateTurnNumber(state.turn)}/120)",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE0E6ED)
        )
        DefconBadge(level = calculateDefcon(state))
    }
}
```

---

### 5.2 뷰 2: 월간 기밀 정세 보고서 (`ClassifiedBriefingScreen`)

새로운 턴(월)이 시작될 때 최고 통치권자 책상 위에 올라오는 **미 국립문서보관소(NARA) 스타일의 기밀문서 철(Dossier Folder)**입니다.

#### ASCII 와이어프레임
```
+-------------------------------------------------------------------+
|  [FOLDER: NSC-2000-03-CONFIDENTIAL]               [AUDIO: ■ PLAY] |
| +---------------------------------------------------------------+ |
| |  TOP SECRET // EYES ONLY FOR PRESIDENT                        | |
| |  국가안전보장회의(NSC) 월간 정세 및 첩보 종합 브리핑         | |
| |  -----------------------------------------------------------  | |
| |  [1] 세계 정세 및 나비효과 (World News Briefing)             | |
| |  █ 2000년 3월 10일, 미국 나스닥 지수가 5,048pt 최고점을      | |
| |  기록한 후 급락하기 시작했습니다. 실리콘밸리 벤처 기업들의     | |
| |  도산 우려가 확산되며 우리 코스닥 및 IT 벤처 시장에도        | |
| |  직격탄이 예상됩니다...                                       | |
| |                                                               | |
| |  [2] 지난달 통치 명령 사후 감사 (Declassified Audit)         | |
| |  - "전국 초고속 통신망 투자": 생산성 +3% 반영 시작.          | |
| |  - "재벌 부채비율 200% 규제": 전경련 유감 표명 (안정도 -2)   | |
| |                                                               | |
| |                 [ SEAL: REPUBLIC OF KOREA ]                   | |
| +---------------------------------------------------------------+ |
| [ 탭하여 본문 전체 즉시 열람 ]               [ 결재 완료 및 서명 ]|
+-------------------------------------------------------------------+
```

#### Jetpack Compose 구현 코드
```kotlin
@Composable
fun ClassifiedBriefingScreen(
    report: TurnNarrativeReport,
    onSignAndDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F))
            .padding(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(2.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF141D2B)),
            border = BorderStroke(1.5.dp, Color(0xFF384B66)),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // 기밀 등급 헤더 및 사선 스탬프
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = "TOP SECRET // EYES ONLY",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFFC62828),
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "국가안전보장회의 월간 종합 정세 평가",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE0E6ED)
                        )
                    }
                    ClassifiedRedStamp(
                        text = "TOP SECRET",
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }

                Divider(
                    color = Color(0xFF2A3B54),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // 타자기 텍스트 스트리밍 영역
                Text(
                    text = "[국제 정세 및 전략 환경 보고]",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFB300)
                )
                Spacer(modifier = Modifier.height(6.dp))

                ClassifiedTypewriterText(
                    fullText = report.worldNews,
                    charDelayMs = 20L
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 지난 턴 정책 감사 리포트
                Text(
                    text = "[전월 통치 명령 집행 및 사후 평가]",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00FF66)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = report.previousTurnEvaluation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB0BDCC)
                )

                Spacer(modifier = Modifier.weight(1f))

                // 결재 승인 버튼
                Button(
                    onClick = onSignAndDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FF66)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "통치권자 열람 완료 및 결재 서명",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF070A0F)
                    )
                }
            }
        }
        // CRT 주사선 오버레이
        CrtScanlineOverlay()
    }
}
```

---

### 5.3 뷰 3: 돌발 위기 및 기회 선택 모달 (`CrisisChoiceDialog`)

국가의 진로를 뒤흔드는 돌발 위기 발생 시 팝업되며, 16:9 와이드 비주얼 배너와 수치 증감 예측 배지가 포함된 고긴장 모달입니다.

#### ASCII 와이어프레임
```
+-------------------------------------------------------------------+
| ! 긴급 국가안보 위기 경보 (CRISIS ALERT) !          [남은시간: 20s] |
+-------------------------------------------------------------------+
| +---------------------------------------------------------------+ |
| |                                                               | |
| |            16:9 EVENT BANNER (image_asset_path)               | |
| |            "닷컴 버블 붕괴 및 IT 벤처 연쇄 부도 위기"         | |
| |                                                               | |
| +---------------------------------------------------------------+ |
| 카테고리: [경제 위기] | 발생 일시: 2000년 03월                           |
| 내용: 실리콘밸리 발 주가 폭락으로 국내 코스닥 IT 벤처 기업들의   |
| 자금 조달이 마비되었습니다. 대규모 실업과 연쇄 도산이 우려됩니다.|
+-------------------------------------------------------------------+
| [선택지 A] 공적자금 긴급 투입 및 정부 주도 벤처 펀드 조성        |
|  >> 예상 효과: IT 생태계 붕괴 저지. 국고 소모 극심.               |
|  [안정도 +5%]  [국고 -$1.5B]  [정치력 +10]                        |
+-------------------------------------------------------------------+
| [선택지 B] 부실 벤처 과감한 구조조정 및 시장 자율 정상화 유도     |
|  >> 예상 효과: 재정 절감 및 건전화. 단기 실업률 폭등 및 여론 악화. |
|  [안정도 -4%]  [국고 +$0.5B]  [정치력 -15]                        |
+-------------------------------------------------------------------+
| [선택지 C] 기간망 통신 인프라 국유화 전환                        |
|  [안정도 +2%]  [국고 -$0.8B]  [정치력 +5]                         |
+-------------------------------------------------------------------+
```

**감당 불가 선택지 규칙** (`CrisisDirector`): 감당 가능한 선택지가 하나라도 있으면 감당 불가 선택지는 거부한다. 모두 감당 불가면 어떤 선택지든 "강행"으로 적용하며, 부족한 국고는 국채로 메우고 정치력은 −100까지 내려갈 수 있다. 위기 때문에 턴 진행이 막히는 일은 없다. 예외는 아래 체제 전환 위기 하나다.

**체제 전환 위기** (`RegimeTransition`, 연장 구간 전용, POLITICS_PLAN §3.3). 연장 구간에서 정권이 붕괴하면(안정도 0 이하, 또는 T127부터 20 미만 3턴 연속) 다음 턴 브리핑 뒤에 같은 모달로 뜬다. 이벤트 저장소에서 뽑지 않고 코드에서 만들며, 그 달의 일반 위기를 대신한다. 결단하기 전에는 컨트롤러가 턴 진행을 거부하고 CLI의 `n`·`auto`도 멈춘다. 선택지는 비용 때문에 거부되지 않는다(국고 감소는 비율로 적용).

```
| 체제 전환 위기 | 카테고리: 정치                                     |
| [선택지 A] 군부 집권: 군 지휘부에 정부를 넘긴다                    |
|  >> 체제 민주주의 → 군정, 새 지도자 취임. 안정도 40, 지지율 최소 40, |
|     모든 주요국과의 관계 −15, 야당 압력 0.                          |
|     (민주국가와의 관계 추가 −10, 이후에도 악화)                     |
| [선택지 B] 혁명 정부 수립: 재야 세력이 새 체제를 세운다            |
|  >> 체제 민주주의 → 일당제, 새 지도자 취임. 안정도 35, 지지율 최소 35,|
|     국고 −10%, 6개월간 성장률 −1%p.                                |
| [선택지 C] 체제 유지: 계엄을 선포하고 강경 진압한다                |
|  >> 현 체제와 지도자 유지. 안정도 25, 야당 압력 +20.               |
|     다음 체제 위기에서는 고를 수 없습니다.                          |
```

혁명은 민주주의면 일당제로, 그 밖의 체제면 민주주의로 간다. 계엄을 한 번 쓰면 다음 위기는 A·B 두 개만 나온다. 위기는 연장 통치 한 번에 최대 2회이고 세 번째 붕괴는 종료(결산 화면)다. 다음 턴 브리핑 "직전 조치 평가"에 `- 체제 전환(군부 집권): 민주주의 → 군정, 지도자 <이름>.` 줄이 붙고, 결산 화면 [통치 기록]에 `체제 전환 위기: N회 (최대 2회)`와 전환 이력이 한 줄씩 나온다. 헤드리스 자동 플레이어는 첫 선택지(군부 집권)를 고른다. 위기가 걸린 달 브리핑에는 임기 말 선거 예고 줄을 붙이지 않는다. 군부 집권·혁명 정부는 새 임기로 선거 일정을 바꾸고, 계엄이면 밀린 선거를 그 달 말에 치른다.

수동 확인: 연장 구간 세션에서 안정도를 0으로 만든 뒤 `n` → 브리핑 서명 → 모달에 선택지 3개가 보이는지 확인 → 결단 없이 `n`을 누르면 위기 대기로 멈춘다 → `A` 선택 → `n`으로 다음 달 진행, 브리핑에 체제 전환 줄이 보인다.

#### Jetpack Compose 구현 코드
```kotlin
@Composable
fun CrisisChoiceDialog(
    crisis: ActiveCrisis,
    onChoiceSelected: (Choice) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFF0F1724),
            border = BorderStroke(1.5.dp, Color(0xFFFF1E27)),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // 상단 위기 타이틀 바
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CRISIS ALERT: ${crisis.category}",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF1E27),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "DEFCON 2",
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFFFB300),
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 16:9 와이드 비주얼 배너
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF05080E))
                        .border(1.dp, Color(0xFF2A3B54))
                ) {
                    // 실제 환경에서는 AsyncImage(model = crisis.imageAssetPath) 사용
                    Box(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "[RECON FOOTAGE: ${crisis.title}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C9BAE),
                            modifier = Modifier.align(Alignment.Center)
                        )
                        // 배너 상단 감시 카메라 HUD
                        Text(
                            text = "● REC 00:24:11",
                            color = Color(0xFFFF1E27),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = crisis.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE0E6ED)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = crisis.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF8C9BAE)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 결단 선택지 리스트
                crisis.choices.forEach { choice ->
                    ChoiceActionCard(
                        choice = choice,
                        onClick = { onChoiceSelected(choice) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun ChoiceActionCard(
    choice: Choice,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(2.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF182232)),
        border = BorderStroke(1.dp, Color(0xFF2E4057)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = choice.label,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = Color(0xFF00FF66)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = choice.expectedImpact,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = Color(0xFFB0BDCC)
            )
            Spacer(modifier = Modifier.height(8.dp))

            // 수치 증감 변동 델타 칩
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                choice.stateModifiers?.let { mod ->
                    if (mod.stabilityDelta != 0) {
                        ModifierDiffChip(
                            label = "안정도",
                            delta = mod.stabilityDelta,
                            unit = "%"
                        )
                    }
                    if (mod.moneyDelta != 0.0) {
                        ModifierDiffChip(
                            label = "국고",
                            delta = (mod.moneyDelta / 100_000_000).toInt(),
                            unit = "억$"
                        )
                    }
                    if (mod.politicalPowerDelta != 0) {
                        ModifierDiffChip(
                            label = "정치력",
                            delta = mod.politicalPowerDelta,
                            unit = "PP"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModifierDiffChip(label: String, delta: Int, unit: String) {
    val isPositive = delta > 0
    val color = if (isPositive) Color(0xFF00FF66) else Color(0xFFFF1E27)
    val prefix = if (isPositive) "+" else ""

    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
            .border(0.8.dp, color.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "$label $prefix$delta$unit",
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
```

---

### 5.4 뷰 4: 국무회의 및 부처 정책 콘솔 (`MinistryCouncilScreen`)

국방부, 재정경제부, 외교통상부, 국가정보원, 과학기술부 5대 핵심 부처의 장관들이 보고를 올리고, 통치권자가 예산 배분과 국정 중점을 하달하는 콘솔입니다.

#### ASCII 와이어프레임
```
+-------------------------------------------------------------------+
| [국무회의 콘솔] 가용 정치력(PP): 145 PP | 내각 지지도: 72%          |
+-------------------------------------------------------------------+
| [국방부]  |  [재정경제부]  |  [외교부]  |  [국정원]  |  [과학기술부]  |
+-------------------------------------------------------------------+
| [장관 프로필]                                                     |
| [사진: 국방장관 조성태]  "적 도발 시 즉각 응징할 화력 태세 완비" |
| 충성도: [████████░░] 82% | 부처 성향: [강경 억제책]               |
+-------------------------------------------------------------------+
| [핵심 정책 슬라이더 조정]                                         |
| 1. 국방비 지출 비중:       [====●=======] 2.8% of GDP ($14.2B)    |
| 2. 첨단 R&D 기술 예산:     [=======●====] 3.5% of GDP ($17.8B)    |
| 3. 법인세율 정책:          [=====●======] 27.0% (세수 균형)       |
+-------------------------------------------------------------------+
| [부처별 특별 행정 명령 하달 (소모 PP)]                            |
| [*] 비무장지대(DMZ) 열영상 감시체계 긴급 보강       (소모: 25 PP) |
| [ ] 방위산업체 특화 벤처 특별 세제 혜택             (소모: 15 PP) |
| [ ] 해외 스텔스 무기도입 협상단 급파               (소모: 30 PP) |
+-------------------------------------------------------------------+
| [명령 취소]                                  [행정명령 즉각 서명 집행] |
+-------------------------------------------------------------------+
```

자유 텍스트 명령의 분야는 보고한 장관의 부처로 기록하고, 직함이 5개 부처 어디에도 맞지 않을 때만 선택된 부처 탭을 쓴다. 모델이 해석하는 명령은 턴당 1건이고, 같은 분야를 12개월 안에 반복하면 이로운 즉시 효과가 회당 절반이 된다. 한도를 넘긴 두 번째 명령에는 `[이번 달 지시 한도 소진]` 배지와 비서실장 반려문을 표시하고 수치는 바꾸지 않는다. 수치 규칙은 [AI_PROMPT_ENGINEERING §9.5](./AI_PROMPT_ENGINEERING.md)를 따른다.

#### Jetpack Compose 구현 코드
```kotlin
@Composable
fun MinistryCouncilScreen(
    politicalPower: Int,
    onExecuteOrders: (List<ExecutiveOrder>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMinistry by remember { mutableStateOf(MinistryType.DEFENSE) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0E17))
            .padding(14.dp)
    ) {
        // 상단 내각 현황 바
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "내각 정책 콘솔 (CABINET DIRECTIVE)",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFE0E6ED)
            )
            Text(
                text = "보유 정치력: $politicalPower PP",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFB300)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 5대 부처 탭바
        ScrollableTabRow(
            selectedTabIndex = selectedMinistry.ordinal,
            containerColor = Color(0xFF111824),
            contentColor = Color(0xFF00FF66),
            edgePadding = 0.dp
        ) {
            MinistryType.values().forEach { ministry ->
                Tab(
                    selected = selectedMinistry == ministry,
                    onClick = { selectedMinistry = ministry },
                    text = {
                        Text(
                            text = ministry.koreanTitle,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 선택된 부처 장관 브리핑 카드
        MinisterDossierCard(ministry = selectedMinistry)

        Spacer(modifier = Modifier.height(14.dp))

        // 정책 슬라이더 조정 패널
        PolicyAdjustmentSliders(ministry = selectedMinistry)

        Spacer(modifier = Modifier.weight(1f))

        // 하단 집행 버튼
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(2.dp),
                border = BorderStroke(1.dp, Color(0xFF48596E))
            ) {
                Text("대시보드 복귀", color = Color(0xFF8C9BAE), fontFamily = FontFamily.Monospace)
            }

            Button(
                onClick = { onExecuteOrders(emptyList()) },
                modifier = Modifier.weight(2f).height(46.dp),
                shape = RoundedCornerShape(2.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FF66))
            ) {
                Text(
                    text = "국정 명령 서명 및 즉각 집행",
                    color = Color(0xFF0A0E17),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
```

---

## 6. 120턴 세션 페이싱 & 마이크로 인터랙션 (120-Turn Session Pacing)

120턴(2000년 1월 ~ 2009년 12월) 완결형 대전략 세션 규칙에 따라, 플레이어가 지루함을 느끼지 않고 약 2시간(턴당 60~75초 × 120턴)의 긴 여정을 긴장감 속에 완주하도록 UI/UX 템포를 수학적으로 안배합니다.

### 6.1 4막 극적 긴장 곡선 (4-Act Tension Arc)

```mermaid
xychart-beta
    title "120턴 4막 시각/음향 긴장도 추이 (Visual & Audio Tension Level)"
    x-axis ["T1 (1막 시작)", "T36 (1막 끝)", "T72 (2막 끝)", "T104 (3막 끝)", "T120 (4막 끝)"]
    y-axis "Tension Index (0 - 100)" 0 --> 100
    line [25, 45, 68, 95, 70]
```

1. **[1막: T1~36] 밀레니엄 여명 & 체제 정비 (2000.01~2002.12)**:
   - *긴장 지수*: 20 ~ 45
   - *주요 테마*: Y2K 사후 수습, 닷컴 거품 붕괴, 남북정상회담, 9·11 테러의 충격.
   - *UI/오디오 룩*: 차분한 슬레이트 네이비 중심, 60 BPM 심장박동, 정적 정세 분석.
2. **[2막: T37~72] 전선 확장 & 세력 경쟁 (2003.01~2005.12)**:
   - *긴장 지수*: 45 ~ 68
   - *주요 테마*: 테러와의 전쟁, 이라크 침공, 중국의 폭발적 산업화, 첨단 군 현대화.
   - *UI/오디오 룩*: 앰버 경고 빈도 증가, 72~88 BPM, 국지적 군사 충돌 모달 발생.
3. **[3막: T73~104] 대위기 & 체제 시험 (2006.01~2008.08)**:
   - *긴장 지수*: 68 ~ 95 (세션 최고조)
   - *주요 테마*: 원자재 슈퍼사이클, 북핵 실험(2006), 서브프라임 모기지 사태(2007), 신냉전의 태동.
   - *UI/오디오 룩*: 앰버 & 레드 스트로브 점멸 빈발, 108~130 BPM 메트로놈, 비상 국가부도 경보.
4. **[4막: T105~120] 최종 결전 & 10년 통치 총결산 (2008.09~2009.12)**:
   - *긴장 지수*: 95 → 엔딩 결산
   - *주요 테마*: 리먼 사태발 글로벌 금융위기, G20 체제 개막, 국가 패권 확정, 최종 10년 통치 평가서 수여.
   - *UI/오디오 룩*: 차분하고 웅장한 금빛 승리/패배 브리핑, 최종 국정 성적표(S~F 등급) 공개.
   - *결과 보고서 이후*: 성적표 하단에 `[continue] 계속 통치` / `[retire] 은퇴` 두 선택지를 둔다. 계속 통치하면 같은 세계로 T121(2010.01)부터 이어지고, 헤더 턴 표기는 `Turn n/120` 대신 `연장 N년차 (Turn n)`이 된다. 연장 구간이 끝나 다시 여는 성적표는 120턴 공식 등급에 `공식 평가 T120 확정 · 연장 통치 N턴`을 붙여 보여 준다([EXTENDED_RULE_PLAN.md](plans/EXTENDED_RULE_PLAN.md) §3.1).
   - *연장 통치 성적표*: T121부터는 성적표 맨 위에 `공식 통치 평가`(T120 고정 등급·점수·5대 영역)를 그대로 두고, 그 아래에 두 블록을 붙인다(69열 박스, [EXTENDED_RULE_PLAN.md](plans/EXTENDED_RULE_PLAN.md) §3.3·A6).
     - `[최근 10년 통치 평가] T241~T360 (2020.01~2029.12)`: 최근 120턴 창으로 다시 매긴 등급·칭호, 총점, 5대 영역 점수(한 줄에 셋, 다음 줄에 둘).
     - `[통치 기록]`: 통치 기간(`30년 (360턴) · 연장 20년`), 최고 GDP와 그 달(`$2,316.5B (2029.12, T360)`), 최장 평화 기간과 지금 평화가 몇 턴째인지(전쟁 중이면 `현재 전쟁 중`).
     - 하단 선택지: 연장 통치 중 `score`로 열면 `[1] 브리핑으로 복귀  [retire] 은퇴하고 기록 보관`, 은퇴·붕괴로 끝난 뒤에는 `[ENTER] 세션 종료 및 기록 보관`. 은퇴하거나 정권이 붕괴하면 이 성적표가 최종 요약으로 한 번 더 나온다.
     - CLI `score`(`scorecard`)는 어느 단계에서나 성적표 화면으로 간다. T120 전에는 "공식 통치 평가는 Turn 120 완료 시 확정됩니다."만 출력한다.

### 6.2 턴당 60~75초 마이크로 인터랙션 타임라인

한 턴의 플레이 타임은 엄격히 60~75초 단위로 쾌속 진행될 수 있도록 설계되었습니다.

```
0s                  20s                 40s                 60s         65s
|-------------------|-------------------|-------------------|-----------|
  Phase 1: 기밀보고     Phase 2: 돌발위기     Phase 3: 부처명령     Phase 4:
  - 텔레타이프 브리핑   - 16:9 배너 확인      - 정책 슬라이더       - 히트: 즉시 전환 / 미스: 템플릿 폴백
  - 전월 나비효과 확인  - A/B/C 선택지 결단   - 특명 집행 서명      - 백그라운드 프리젠
  (스킵 탭 지원)        (수치 델타 칩 비교)   (정치력 PP 소모)      다음 턴 로드
```

### 6.3 햅틱 피드백 규격 (Android `VibrationEffect`)

시각과 음향에 이어 스마트폰 진동 모터를 통한 물리적 촉각(Tactile Feedback)으로 최종 긴장감을 완성합니다.

| 인터랙션 이벤트 | 햅틱 패턴 규격 | 시간 / 진폭 | 체감 느낌 |
| :--- | :--- | :--- | :--- |
| **기밀 스탬프 날인** | `VibrationEffect.createOneShot(80, 255)` | 80ms (최대 진폭) | 묵직한 고무 스탬프가 책상을 치는 충격 |
| **타자기 타건** | `createPredefined(EFFECT_TICK)` | 5ms 미세 펄스 | 기계식 키보드가 가볍게 눌리는 틱 |
| **RED ALERT 경보** | `createWaveform(longArrayOf(0, 100, 80, 100), intArrayOf(0, 220, 0, 220), -1)` | 더블 펄스 180ms | 심장을 두드리는 비상 경보 박동 |
| **선택지 결단 클릭** | `createPredefined(EFFECT_CLICK)` | 15ms 표준 | 전술 토글스위치를 젖히는 기계적 피드백 |

### 6.4 설정 화면: AI 서술 모델 선택 (`NarrationModelSettingsScreen`)

온디바이스 모델은 선택 사항이다. 기본 설치에는 모델이 없고 게임은 템플릿 서술로 끝까지 플레이된다([ONDEVICE_RUNTIME_SPEC §9](ONDEVICE_RUNTIME_SPEC.md)). 설정의 `AI 서술` 항목에서 플레이어가 쓸 모델을 고른다. 선택값은 게임 세이브가 아니라 앱 설정(DataStore)에 저장하므로 캠페인을 바꿔도 유지된다.

```
+-------------------------------------------------------------------+
|  설정 > AI 서술                                                    |
|-------------------------------------------------------------------|
|  (●) AI 서술 끔 (기본 템플릿)                    다운로드 없음    |
|      내장 템플릿으로 서술합니다. 배터리 소모 없음                 |
|  ( ) Qwen2.5 0.5B (CPU)   [추천]                      0.40 GB     |
|      가볍고 빠름, 서술 품질은 보통        [ 미설치 ]              |
|  ( ) Gemma 4 E2B (GPU)                                2.59 GB     |
|      가장 자연스러운 서술, 다운로드와 발열이 큼                   |
|      사용 불가: RAM 6GB 이상 필요                                 |
+-------------------------------------------------------------------+
```

- **옵션 목록**: 옵션마다 한국어 이름, 다운로드 용량, 품질·속도 한 줄을 보인다. 이 기기가 쓸 수 없는 옵션은 숨기지 않고 비활성으로 두고 사유 한 줄을 붙인다(`RAM 6GB 이상 필요`, `GPU 가속 미지원`, `저장 공간 N GB 부족`). `추천` 표시는 쓸 수 있는 옵션 중 가장 높은 것에 붙이지만 선택 상태는 항상 `AI 서술 끔`에서 시작한다.
- **상태와 동작**: 옵션 행은 `미설치` / `다운로드 중 n%` / `설치됨` / `실패` 중 하나를 보인다. 미설치 옵션을 고르면 저장 공간 사전 검사 후 다운로드를 시작하고(Wi-Fi가 아니면 용량을 알리는 확인 대화상자 1회), 진행 중에는 진행률 바와 `취소`를 보인다. 설치된 옵션에는 `삭제`가 있어 모델 파일을 지우고 공간을 돌려받는다. 다운로드 중·실패 중에도 게임은 템플릿으로 계속된다.
- **대체 안내**: 고른 모델을 쓸 수 없게 되면(기기 변경, 저장 공간 부족, 로드 실패) 가능한 하위 옵션이나 `AI 서술 끔`으로 진행하고 이 화면 상단에 한 줄로 이유를 보인다. 저장된 선택값은 바꾸지 않는다.
- **첫 세션 힌트**: 첫 세션에 모델 선택 안내를 한 번만 보인다. 대시보드 하단 비모달 토스트(`AI 서술은 설정에서 켤 수 있습니다`, 탭하면 이 화면으로 이동)이며 3초 뒤 사라진다. 게임 진행을 막는 모달이나 튜토리얼 단계로 만들지 않고, 한 번 보인 뒤(또는 이 화면을 연 뒤)에는 다시 띄우지 않는다.
- **CLI**: `settings`(또는 `모델`)로 같은 목록을 보고 `settings <번호>`로 고른다. `--device-ram-mb` `--device-gpu` `--device-free-mb`로 기기 사양을 덮어써 옵션별 사용 가능 여부를 시험한다.

---

## 7. 안드로이드 리소스 구조 & 검증 체크리스트

### 7.1 프로젝트 리소스 디렉터리 레이아웃
```
app/src/main/
├── assets/
│   └── events/                       # 16:9 이벤트 와이드 배너 WebP 에셋 (1280x720)
│       ├── event_2000_01_y2k.webp
│       ├── event_2000_03_dotcom.webp
│       └── event_2001_09_terror.webp
└── res/
    ├── raw/                          # 절차적 합성 사운드 WAV (16-bit 44.1kHz mono)
    │   │                             # 원본: assets/audio/sfx/ ← scripts/generate_sfx.py (stdlib 전용)
    │   ├── alert_klaxon.wav
    │   ├── radar_ping.wav
    │   ├── teletype_key.wav
    │   ├── radio_chirp.wav
    │   ├── classified_stamp.wav
    │   └── bunker_ambient.wav
    └── values/
        └── colors.xml                # 상황실 컬러 토큰 정의
```

### 7.2 UI/UX 완성도 검증 체크리스트 (Verification Checklist)
- [x] **상황실 룩앤필**: 딥 슬레이트 네이비(`#070A0F`), 레이더 그린(`#00FF66`), 경고 앰버(`#FFB300`), 비상 레드(`#FF1E27`) 팔레트 완전 준수.
- [x] **CRT 셰이더 연출**: 비트맵 이미지 없이 Jetpack Compose `Canvas` 라인 및 비네팅으로 0MB GPU 메모리 오버헤드 달성.
- [x] **16:9 와이드 비주얼 배너**: `image_asset_path` 기반 WebP 규격 및 3단계 Fallback(고유→카테고리→프로시저럴 레이더) 확립.
- [x] **화면 틴트 & 플래시**: 정상, 경제 위기, DEFCON 1 비상사태 간 실시간 반응형 맥동 애니메이션 명세.
- [x] **타자기 스트리밍**: 22ms 글자 스트리밍, 구두점 지연, 깜빡이는 블록 커서, 원터치 즉시 스킵 인터랙션 구현.
- [x] **무비용 오디오 파이프라인**: 외부 라이선스 없는 Python 표준 라이브러리(`wave`/`struct`/`math`) 전용 신디사이저(`scripts/generate_sfx.py`)로 6종 WAV 생성 완료. 군용 라디오 DSP 필터·30초 바이노럴 드론은 *planned (not yet generated)*.
- [x] **4대 메인 뷰 완성**: 국가 대시보드, 기밀 보고서, 위기 모달, 국무회의 콘솔 와이어프레임 및 실기 Compose 코드 제공.
- [x] **120턴 2시간 페이싱**: 4막(T1~36 / T37~72 / T73~104 / T105~120) 드라마틱 텐션 커브, 턴당 60~75초 타임라인, 물리적 햅틱 피드백 스펙 동기화.
