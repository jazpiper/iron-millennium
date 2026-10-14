package com.ironmillennium.app

import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.cast.CastRules
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.ui.audio.createDefaultAudioService
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.ConstitutionalAmendment
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.ProjectStartResult
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import java.nio.file.Paths
import java.util.Locale
import java.util.Scanner
import kotlin.system.exitProcess

/**
 * Iron Millennium — Interactive Presentation Layer & Situation Room Terminal Harness.
 * Connects :core:ui, :core:engine, :core:ai, :core:database in a playable 120-turn campaign (plus the extended reign).
 */
fun main(args: Array<String>) {
    val validNations = NationStateFactory.listPlayableNations().map { it.id.uppercase() }
    val cli = when (val parsed = CliArgs.parse(args.toList(), validNations)) {
        is CliArgs.ParseResult.Error -> {
            System.err.println("[-] ${parsed.message}")
            exitProcess(CliArgs.EXIT_USAGE)
        }
        is CliArgs.ParseResult.Ok -> parsed.args
    }
    if (cli.help) {
        printUsage()
        return
    }

    val repository = openRepository(cli.dbPath)
    try {
        val dataDir = (cli.dbPath?.let { Paths.get(it) } ?: GameStateRepository.defaultDbPath()).toAbsolutePath().parent
        val narration = NarrationSettings(
            NarrationSettingsStore(dataDir.resolve(NarrationSettingsStore.FILE_NAME)),
            DeviceProbe.detect(dataDir, cli)
        )
        val wiring = NarrationEngines.wire(narration.effective.model, cli.mockLlm)
        println("[*] AI 서술: ${wiring.label}")
        narration.effective.notice?.let { println("[*] $it") }
        val controller = GameSessionController(
            gameStateRepository = repository,
            // The effective model keys the generation budget; --mock-llm keeps the unthrottled default tier.
            aiGameMaster = AiGameMaster(wiring.engine).apply { if (!cli.mockLlm) narrationModel = narration.effective.model },
            audioService = createDefaultAudioService()
        )
        try {
            val scanner = Scanner(System.`in`)
            startOrResume(controller, cli, scanner)
            val renderer = AnsiBunkerRenderer(enableAnsiColor = true)
            val driver = TurnDriver(controller, debug = cli.debug)
            if (cli.headless) {
                runHeadlessPlaythrough(controller, renderer, cli.headlessTurns, driver)
            } else {
                runInteractive(controller, renderer, driver, scanner, narration)
            }
            println(saveStatusMessage(controller))
        } finally {
            controller.close() // AI worker + audio service
        }
    } finally {
        repository.close()
    }
}

/** File database at `--db` or the default path; falls back to an unsaved in-memory session if it cannot be opened. */
private fun openRepository(dbPath: String?): GameStateRepository = runCatching {
    if (dbPath != null) GameStateRepository.openFile(Paths.get(dbPath)) else GameStateRepository.openFile()
}.getOrElse { e ->
    System.err.println("[-] 저장 DB를 열 수 없습니다 (${e.message}). 이번 세션은 저장되지 않습니다.")
    GameStateRepository(GameStateRepository.IN_MEMORY_URL)
}

/**
 * `--resume` loads the autosave; an interactive start without it offers to continue an existing autosave.
 * An ended session is never offered: `--resume` opens its scorecard, otherwise a new game starts. A completed
 * campaign (T120 scorecard) resumes on its scorecard with the continue/retire choice.
 */
fun startOrResume(controller: GameSessionController, cli: CliArgs, scanner: Scanner) {
    val autosave = controller.getSaveSlot(SaveGameRecord.AUTOSAVE_SLOT)
    val ended = autosave?.phase == SessionPhase.ENDED
    if (ended) println("[*] 자동 저장된 캠페인은 이미 종료되었습니다 (턴 ${autosave?.turnNumber}).")
    val resume = when {
        autosave == null -> {
            if (cli.resume) println("[*] 자동 저장이 없어 새 게임을 시작합니다.")
            false
        }
        cli.resume -> true
        cli.headless || ended -> false
        else -> {
            print("이전 자동 저장(턴 ${autosave.turnNumber})을 이어서 할까요? (y/n) ")
            System.out.flush()
            scanner.hasNextLine() && scanner.nextLine().trim().lowercase() in setOf("y", "yes", "ㅛ", "예")
        }
    }
    if (resume && controller.loadSession(SaveGameRecord.AUTOSAVE_SLOT)) {
        val session = controller.sessionState.value
        controller.lastLoadNotice?.let { println("[*] $it") }
        when (session.phase) {
            SessionPhase.ENDED ->
                println("[*] 종료된 캠페인의 결과 보고서를 엽니다: ${session.playerNationName} (${session.playerNationId}), 턴 ${session.currentTurn}")
            SessionPhase.CAMPAIGN_COMPLETE ->
                println("[*] 120턴 결과 보고서를 엽니다: ${session.playerNationName} (${session.playerNationId}). 'continue'로 계속 통치, 'retire'로 은퇴합니다.")
            else ->
                println("[+] 자동 저장을 불러왔습니다: ${session.playerNationName} (${session.playerNationId}), ${TurnClock.turnLabel(controller.engine.state.turn)}")
        }
        val saved = controller.engine.difficulty
        if (saved != cli.difficulty) println("[*] 저장된 캠페인의 난이도(${saved.labelKo})를 유지합니다. --difficulty 는 새 게임에만 적용됩니다.")
        return
    }
    if (resume) println("[-] 자동 저장을 불러오지 못해 새 게임을 시작합니다.${controller.lastLoadNotice?.let { " ($it)" }.orEmpty()}")
    controller.startSession(nationId = cli.nation, difficulty = cli.difficulty)
    println("[+] 새 캠페인: ${controller.sessionState.value.playerNationName} (${cli.nation}), 난이도 ${cli.difficulty.labelKo}")
}

/** Quit/exit line reflecting whether this session's last autosave commit actually succeeded. */
fun saveStatusMessage(controller: GameSessionController): String = when (controller.lastCommitSucceeded) {
    true -> "[+] 자동 저장 완료 (턴 ${controller.sessionState.value.turnsCompleted}까지 기록)."
    false -> "[-] 마지막 턴 자동 저장에 실패했습니다. 직전에 성공한 저장 지점까지만 남아 있습니다."
    null -> "[*] 이번 세션에서 저장된 턴이 없습니다."
}

fun runInteractive(
    controller: GameSessionController,
    renderer: AnsiBunkerRenderer,
    driver: TurnDriver,
    scanner: Scanner,
    narration: NarrationSettings? = null
) {
    println("===================================================================")
    println("           IRON MILLENNIUM: UNDERGROUND BUNKER SITUATION ROOM      ")
    println("===================================================================")

    // CAMPAIGN_COMPLETE stays in the loop: the scorecard waits for continue / retire.
    while (controller.sessionState.value.phase != SessionPhase.ENDED) {
        renderCurrentScreen(controller, renderer)
        print("\n[BUNKER-CMD] >>> ")
        System.out.flush()
        if (!scanner.hasNextLine()) break
        val command = CliCommandParser.parse(
            scanner.nextLine(),
            controller.sessionState.value.activeView,
            driver.hasPendingCrisis()
        ) ?: continue
        if (command == CliCommand.Quit) {
            println("Bunker console shutting down.")
            break
        }
        executeCommand(controller, renderer, driver, command, narration)
    }

    if (controller.sessionState.value.phase == SessionPhase.ENDED) {
        scorecardScreen(controller, renderer)?.let(::println)
    }
}

fun executeCommand(
    controller: GameSessionController,
    renderer: AnsiBunkerRenderer,
    driver: TurnDriver,
    command: CliCommand,
    narration: NarrationSettings? = null
) {
    when (command) {
        CliCommand.Quit -> Unit
        CliCommand.Help -> printHelp()
        is CliCommand.Navigate -> controller.navigateTo(command.view)
        CliCommand.Sign -> {
            controller.signBriefing()
            println("[+] Briefing signed and acknowledged by Supreme Commander.")
        }
        is CliCommand.SelectMinistry -> {
            controller.selectMinistry(command.key)
            println("[*] Switched to ministry: ${controller.commandState.value.selectedMinistry}")
        }
        is CliCommand.Policy -> handlePolicyCommand(controller, command.args)
        is CliCommand.ChooseCrisis -> handleCrisisChoice(controller, command.key)
        CliCommand.NoPendingCrisis -> println("[-] 결단을 기다리는 위기가 없습니다.")
        is CliCommand.Directive -> {
            val fb = controller.submitPlayerCommand(command.text)
            println("[*] Command evaluated by RealismFilter: ${fb.dispositionBadge}")
            println("[*] ${fb.ministerTitle}: ${fb.officialReport}")
        }
        is CliCommand.Project -> handleProjectCommand(controller, command.args)
        is CliCommand.Intel -> handleIntelCommand(controller, command.args)
        is CliCommand.Research -> handleResearchCommand(controller, command.techId)
        is CliCommand.Crash -> handleCrashCommand(controller, command.arg)
        is CliCommand.Save -> handleSaveCommand(controller, command.args)
        is CliCommand.Load -> handleLoadCommand(controller, command.args)
        is CliCommand.Settings -> println(
            narration?.let { if (command.arg.isEmpty()) it.render() else it.choose(command.arg) } ?: "[-] 설정을 사용할 수 없습니다."
        )
        CliCommand.Next -> reportingTurnFailure { handleNextCommand(controller, driver) }
        is CliCommand.Auto -> reportingTurnFailure { handleAutoCommand(controller, driver, command.turns) }
        CliCommand.Continue -> handleContinueCommand(controller)
        CliCommand.Retire -> handleRetireCommand(controller)
        is CliCommand.Report -> handleReportCommand(controller, command)
        is CliCommand.ReportHistory -> handleReportHistoryCommand(controller, command)
        CliCommand.Cast -> println(castScreen(controller))
        CliCommand.Press -> println(renderer.renderPress(controller.press()))
        CliCommand.Letters -> println(renderer.renderLetters(controller.letters()))
        is CliCommand.Diplomacy -> {
            val fb = controller.sendDiplomaticMessage(command.target, command.text)
            if (fb.delivered) println("[*] 외교부: '${fb.action}'(으)로 해석 (${if (fb.byModel) "모델" else "키워드"})")
            println(if (fb.delivered) "[+] ${fb.report}" else "[-] ${fb.report}")
        }
        is CliCommand.History -> println(historyScreen(controller, renderer, command.arg))
        CliCommand.ReportCount -> println("[*] 접수된 AI 콘텐츠 신고: ${controller.gameStateRepository.aiContentReports.count()}건")
        is CliCommand.ReportExport -> handleReportsExport(controller, command.path)
        is CliCommand.Usage -> println(command.message)
        is CliCommand.Unknown -> println("[-] Unrecognized command '${command.raw}'. Type 'help' for available commands.")
    }
}

fun renderCurrentScreen(controller: GameSessionController, renderer: AnsiBunkerRenderer) {
    when (controller.sessionState.value.activeView) {
        WarRoomScreenView.DASHBOARD -> println(renderer.renderDashboard(controller.dashboardState.value))
        WarRoomScreenView.BRIEFING -> println(renderer.renderBriefing(controller.briefingState.value))
        WarRoomScreenView.CRISIS_MODAL -> println(renderer.renderCrisisModal(controller.crisisState.value))
        WarRoomScreenView.COMMAND_CONSOLE -> println(renderer.renderCommandConsole(controller.commandState.value))
        WarRoomScreenView.DIPLOMACY -> println(renderer.renderDiplomacyMatrix(controller.diplomacyState()))
        WarRoomScreenView.COVERT_OPS -> println(renderer.renderCovertOpsBoard(controller.covertOpsState()))
        WarRoomScreenView.TECH_TREE -> println(renderer.renderTechTree(controller.techTreeState()))
        WarRoomScreenView.SAVE_SLOTS -> println(renderer.renderSaveSlots(controller.listSaveSlots()))
        WarRoomScreenView.SCORECARD -> println(
            scorecardScreen(controller, renderer) ?: "[*] 공식 통치 평가는 Turn ${GameSessionController.CAMPAIGN_TURNS} 완료 시 확정됩니다."
        )
    }
}

/** The `cast` view: each member's role, leaning, speech, loyalty/influence and background, then recent chronicle lines. */
fun castScreen(controller: GameSessionController): String {
    val roster = controller.castRoster()
    if (roster.members.isEmpty()) {
        return CastRules.loadFailure?.let { "[-] 등장인물 데이터를 읽지 못해 꺼져 있습니다 ($it)." } ?: "[-] 등장인물 데이터가 없습니다."
    }
    val members = roster.members.joinToString("\n") { m ->
        "  [${m.role}] ${m.name} · ${m.leaning} · 충성도 ${m.loyalty} · 영향력 ${m.influence}\n      ${m.speech} | ${m.background}"
    }
    val chronicle = roster.chronicle.ifEmpty { listOf("(아직 기록된 사건이 없습니다)") }.joinToString("\n", "\n[최근 연대기]\n") { "  $it" }
    return "[등장인물]\n$members$chronicle"
}

/**
 * The frozen official scorecard plus, past T120, the recent-window grade and reign records, then the latest era chapter
 * and the chapter list; null before T120.
 */
fun scorecardScreen(controller: GameSessionController, renderer: AnsiBunkerRenderer): String? {
    val session = controller.sessionState.value
    val official = session.finalScorecard ?: return null
    return renderer.renderScorecard(
        official, session.turnsCompleted, session.phase, controller.engine.difficulty, controller.extendedReign(), controller.eraChapters()
    )
}

/** The `history` view: chapter [arg] (1-based, default the latest) or why there is none yet. */
fun historyScreen(controller: GameSessionController, renderer: AnsiBunkerRenderer, arg: String): String {
    val chapters = controller.eraChapters()
    if (chapters.isEmpty()) {
        return "[-] 아직 쓰인 역사책 장이 없습니다. 첫 장은 ${TurnClock.dotted(GameSessionController.CAMPAIGN_TURNS)}(120턴)이 끝나면 쓰이고, 이후 10년마다 한 장씩 더해집니다."
    }
    val number = if (arg.isBlank()) chapters.size else arg.trim().toIntOrNull()
    if (number == null || number !in 1..chapters.size) return "[-] Usage: history [1..${chapters.size}] (역사)"
    return renderer.renderEraChapter(chapters, number - 1)
}

fun resolveChoiceId(controller: GameSessionController, key: String): String? {
    val crisis = controller.crisisState.value ?: return null
    val idx = when (key.trim().uppercase()) {
        "A", "1" -> 0
        "B", "2" -> 1
        "C", "3" -> 2
        "D", "4" -> 3
        else -> -1
    }
    return if (idx in crisis.choices.indices) {
        crisis.choices[idx].choiceId
    } else {
        crisis.choices.firstOrNull { it.choiceId.equals(key.trim(), ignoreCase = true) }?.choiceId
    }
}

fun handleCrisisChoice(controller: GameSessionController, key: String): Boolean {
    val choiceId = resolveChoiceId(controller, key)
    if (choiceId == null) {
        println("[-] Unknown choice option: $key")
        return false
    }
    val forced = controller.crisisState.value?.choices
        ?.none { CrisisModalPresenter.isAffordable(it.rawModifiers, controller.engine.state) } == true
    val ok = controller.selectCrisisChoice(choiceId)
    if (ok) {
        if (forced) println("[*] 감당 가능한 선택지가 없어 강행합니다: 부족한 국고는 국채로 충당하고 정치력은 비용만큼 깎입니다.")
        println("[+] Crisis decision resolved: $choiceId")
        controller.navigateTo(WarRoomScreenView.DASHBOARD)
    } else {
        println("[-] 결단을 적용할 수 없습니다 (국고 부족 등): $choiceId")
    }
    return ok
}

/** advanceTurn already rolled the session back to the turn start, so the CLI reports the failure and stays up. */
fun reportingTurnFailure(block: () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        println("[-] 턴 진행에 실패해 이번 턴 시작 시점으로 되돌렸습니다: ${e.message ?: e::class.simpleName}")
    }
}

fun handleNextCommand(controller: GameSessionController, driver: TurnDriver) {
    when (driver.next()) {
        NextResult.BlockedByCrisis -> println("[-] 위기 결단 필요 (opt A-D)")
        NextResult.GameOver -> println(haltedMessage(controller))
        is NextResult.Advanced -> {
            val turn = controller.engine.state.turn
            println(String.format(Locale.US, "[+] Advanced to %s (Year %s)", TurnClock.turnLabel(turn), TurnClock.dotted(turn)))
        }
    }
}

private fun haltedMessage(controller: GameSessionController): String =
    if (controller.sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) {
        "[-] 120턴 캠페인이 끝났습니다. 'continue'로 계속 통치하거나 'retire'로 은퇴하세요."
    } else {
        "[-] 캠페인이 종료되었습니다."
    }

fun handleContinueCommand(controller: GameSessionController): Boolean {
    val ok = controller.continueCampaign()
    if (ok) {
        val turn = controller.engine.state.turn
        println("[+] 연장 통치를 시작합니다: ${TurnClock.dotted(turn)} (${TurnClock.turnLabel(turn)}). 공식 평가는 120턴 결과로 확정되었습니다.")
    } else {
        println("[-] 'continue'는 120턴 결과 보고서에서만 선택할 수 있습니다.")
    }
    return ok
}

fun handleRetireCommand(controller: GameSessionController): Boolean {
    val ok = controller.retire()
    if (ok) {
        println("[+] 은퇴했습니다. 통치 기록을 보관합니다 (공식 평가는 120턴 결과).")
    } else {
        println("[-] 'retire'는 120턴 결과 보고서나 연장 통치 중에만 선택할 수 있습니다.")
    }
    return ok
}

fun handleAutoCommand(controller: GameSessionController, driver: TurnDriver, requested: Int) {
    val result = driver.auto(requested)
    if (result.allowed < result.requested) println("[*] auto 는 최대 ${result.allowed}턴까지 진행합니다 (--debug 로 해제).")
    val reason = when (result.stopReason) {
        AutoStopReason.COMPLETED -> "요청한 턴 진행 완료"
        AutoStopReason.PENDING_CRISIS -> "위기 결단 필요 (opt A-D)"
        AutoStopReason.RESOURCE_DEFICIT -> "전략 자원 부족 발생"
        AutoStopReason.DEFCON_CHANGED -> "DEFCON 변동 (${result.defconBefore} → ${result.defconAfter})"
        AutoStopReason.GAME_OVER ->
            if (controller.sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) "120턴 결과 보고서 (continue / retire)" else "캠페인 종료"
    }
    println("[+] ${result.turnsAdvanced}턴 진행, 현재 턴 ${controller.engine.state.turn} — 정지 사유: $reason")
}

fun handleReportCommand(controller: GameSessionController, command: CliCommand.Report): Long? {
    val id = controller.reportGeneratedContent(command.reason, command.note)
    if (id == null) println("[-] 신고할 AI 생성 콘텐츠가 아직 없습니다.") else println("[+] 신고가 접수되었습니다 (#$id)")
    return id
}

/** `report history [N]`: chapter N as `history` numbers it (default the latest); its other paragraphs are templates. */
fun handleReportHistoryCommand(controller: GameSessionController, command: CliCommand.ReportHistory): Long? {
    val chapters = controller.eraChapters()
    if (chapters.isEmpty()) {
        println("[-] 아직 쓰인 역사책 장이 없습니다.")
        return null
    }
    val number = command.chapter ?: chapters.size
    if (number > chapters.size) {
        println("[-] Usage: report history [1..${chapters.size}] <사유> [메모] (신고 역사)")
        return null
    }
    val id = controller.reportEraChapter(command.reason, command.note, number)
    if (id == null) println("[-] 역사책 제${chapters[number - 1].number}장에는 신고할 AI 생성 문단이 없습니다.") else println("[+] 신고가 접수되었습니다 (#$id)")
    return id
}

fun handleReportsExport(controller: GameSessionController, path: String): Int? = runCatching {
    controller.exportContentReports(Paths.get(path))
}.fold(
    onSuccess = { n ->
        println("[+] 신고 ${n}건을 내보냈습니다: $path")
        n
    },
    onFailure = { e ->
        println("[-] 신고 내보내기 실패: ${e.message}")
        null
    }
)

fun handlePolicyCommand(controller: GameSessionController, args: String) {
    val tokens = args.trim().split("\\s+".toRegex())
    if (tokens.isEmpty()) return

    // Case 1: 4 numbers "0.25 0.20 0.15 0.20"
    if (tokens.size >= 4 && tokens.all { it.toDoubleOrNull() != null }) {
        val d = tokens[0].toDouble().coerceIn(0.05, 0.60)
        val inf = tokens[1].toDouble().coerceIn(0.05, 0.60)
        val rd = tokens[2].toDouble().coerceIn(0.05, 0.60)
        val soc = tokens[3].toDouble().coerceIn(0.05, 0.60)
        controller.updatePolicy(defenseShare = d, infraShare = inf, rdShare = rd, socialShare = soc)
        println(String.format(Locale.US, "[+] Policy updated: Def %.1f%%, Inf %.1f%%, RD %.1f%%, Soc %.1f%%", d * 100, inf * 100, rd * 100, soc * 100))
        return
    }

    // Case 2: Named sector and value, e.g. "def 0.30" or "rd 20%"
    if (tokens.size >= 2) {
        val key = tokens[0].lowercase()
        val rawVal = tokens[1].removeSuffix("%").toDoubleOrNull()
        if (rawVal != null) {
            val ratio = if (rawVal > 1.0) rawVal / 100.0 else rawVal
            when {
                key.startsWith("def") -> {
                    controller.updatePolicy(defenseShare = ratio.coerceIn(0.05, 0.60))
                    println(String.format(Locale.US, "[+] Defense expenditure updated to %.1f%% of Tax Rev", ratio * 100))
                }
                key.startsWith("inf") -> {
                    controller.updatePolicy(infraShare = ratio.coerceIn(0.05, 0.60))
                    println(String.format(Locale.US, "[+] Infrastructure investment updated to %.1f%% of Tax Rev", ratio * 100))
                }
                key.startsWith("rd") || key.startsWith("tech") || key.startsWith("sci") -> {
                    controller.updatePolicy(rdShare = ratio.coerceIn(0.05, 0.60))
                    println(String.format(Locale.US, "[+] R&D technology allocation updated to %.1f%% of Tax Rev", ratio * 100))
                }
                key.startsWith("soc") || key.startsWith("wel") -> {
                    controller.updatePolicy(socialShare = ratio.coerceIn(0.05, 0.60))
                    println(String.format(Locale.US, "[+] Social welfare spending updated to %.1f%% of Tax Rev", ratio * 100))
                }
                else -> println("[-] Unknown policy sector '$key'. Valid: def, inf, rd, soc")
            }
            return
        }
    }

    println("[-] Usage: p <def|inf|rd|soc> <0.0..1.0 or %> (e.g. 'p def 0.30' or 'p 0.25 0.20 0.15 0.20')")
}

/** Headless campaign through [TurnDriver.playthrough] (crises auto-resolved, audio suppressed). */
fun runHeadlessPlaythrough(
    controller: GameSessionController,
    renderer: AnsiBunkerRenderer,
    maxTurns: Int,
    driver: TurnDriver = TurnDriver(controller)
) {
    val session = controller.sessionState.value
    println("[*] Launching Automated Grand Strategy Playthrough for ${session.playerNationName} (${session.playerNationId}) (Turns 1..$maxTurns)...")
    var leaders = controller.worldState.leaders
    driver.playthrough(maxTurns) { t, snap ->
        val session = controller.sessionState.value
        // Extended-reign successions (fictional leaders); campaign output stays as before.
        val nextLeaders = controller.worldState.leaders
        if (snap.turn > GameSessionController.CAMPAIGN_TURNS) {
            val causes = controller.lastWorldPhase?.worldDigest?.records.orEmpty()
                .filter { it.actionType == "LEADER_CHANGE" }.associate { it.actor to it.justification }
            for ((nation, name) in nextLeaders) {
                if (leaders[nation] == name) continue
                println("  [지도자] ${TurnClock.dotted(snap.turn)} ${nation.name}: ${leaders[nation]} → $name${causes[nation.name]?.let { " ($it)" }.orEmpty()}")
            }
        }
        leaders = nextLeaders
        if (t % 12 == 0 || t == maxTurns || session.isGameOver) {
            val curTurn = controller.engine.state.turn
            println(String.format(Locale.US, "  %s: Year %s | GDP $%.1fB | Stab %.1f%% | Defcon %d | CP %.0f",
                TurnClock.turnLabel(snap.turn), TurnClock.dotted(curTurn), snap.gdp / 1e9, snap.stability, controller.calculateDefcon(), snap.combatPower))
        }
        // The official scorecard is shown once at T120; the run then continues into the extended reign.
        if (session.phase == SessionPhase.CAMPAIGN_COMPLETE && t < maxTurns && maxTurns > GameSessionController.CAMPAIGN_TURNS) {
            awaitChapters(controller)
            scorecardScreen(controller, renderer)?.let(::println)
            println("[*] 남은 ${maxTurns - t}턴은 연장 통치로 계속 진행합니다.")
        }
    }
    awaitChapters(controller)
    scorecardScreen(controller, renderer)?.let(::println)
}

/** Headless output has no reader to come back later: let a chapter still being written finish (bounded) before printing it. */
private fun awaitChapters(controller: GameSessionController) {
    controller.aiGameMaster.awaitIdle(CHAPTER_WAIT_MS)
}

private const val CHAPTER_WAIT_MS = 10_000L

fun handleProjectCommand(controller: GameSessionController, args: String) {
    val tokens = args.trim().split("\\s+".toRegex())
    val subCmd = tokens.firstOrNull()?.lowercase() ?: "list"
    when (subCmd) {
        "list", "ls", "" -> {
            println("=== ACTIVE PROJECTS ===")
            if (controller.activeProjects.isEmpty()) {
                println("  (None)")
            } else {
                controller.activeProjects.forEach { p ->
                    println("  - [${p.projectId}] ${p.projectName}: ${p.progressPercent}% (${p.remainingMonths} mo left, $${p.monthlyCost / 1e6}M/mo)")
                }
            }
            println("=== AVAILABLE PROJECTS ===")
            val avail = controller.getAvailableProjects()
            if (avail.isEmpty()) {
                println("  (None available for current Tech Tier ${controller.engine.state.techTier})")
            } else {
                avail.forEach { p ->
                    println("  - [${p.id}] ${p.name} (Tier ${p.requiredTier}, ${p.durationMonths} mo, $${p.monthlyCost / 1e6}M/mo)")
                }
            }
            val targets = controller.amendmentTargets()
            if (targets.isNotEmpty()) {
                println("=== 개헌 (proj amend <체제>) ===")
                println("  현재 ${controller.government.labelKo} → 가능: ${targets.joinToString(", ") { "${it.name}(${it.labelKo})" }}")
                println("  ${ConstitutionalAmendment.DURATION_MONTHS}개월, 정치력 ${ConstitutionalAmendment.POLITICAL_POWER_COST.toInt()}, " +
                    "$${ConstitutionalAmendment.MONTHLY_COST / 1e6}M/mo, 진행 중 야당 압력 월 +${ConstitutionalAmendment.OPPOSITION_MONTHLY.toInt()}")
            }
        }
        "amend" -> {
            val target = Government.parse(tokens.getOrNull(1))
            if (target == null) {
                println("[-] Usage: proj amend <${Government.entries.joinToString("|") { it.name }}>")
            } else {
                val result = controller.startAmendment(target)
                if (result == ProjectStartResult.STARTED) {
                    println("[+] 개헌 착수: ${controller.government.labelKo} → ${target.labelKo} (${ConstitutionalAmendment.DURATION_MONTHS}개월)")
                } else {
                    println("[-] 개헌 불가: ${ConstitutionalAmendment.refusalKo(result)}")
                }
            }
        }
        "start" -> {
            val projId = tokens.getOrNull(1)
            if (projId != null) {
                val ok = controller.startProject(projId)
                if (ok) {
                    println("[+] Successfully initiated national project: $projId")
                } else {
                    println("[-] Failed to start project $projId (check tier, treasury, or max 3 concurrent limit)")
                }
            } else {
                println("[-] Usage: proj start <PROJECT_ID>")
            }
        }
        "cancel" -> {
            val projId = tokens.getOrNull(1)
            if (projId != null) {
                val ok = controller.cancelProject(projId)
                if (ok) {
                    println("[+] Cancelled project: $projId (partial refund applied)")
                } else {
                    println("[-] Project $projId not found in active projects")
                }
            } else {
                println("[-] Usage: proj cancel <PROJECT_ID>")
            }
        }
        else -> {
            val ok = controller.startProject(tokens[0])
            if (ok) {
                println("[+] Successfully initiated national project: ${tokens[0]}")
            } else {
                println("[-] Usage: proj <list|start <ID>|cancel <ID>|amend <GOVERNMENT>>")
            }
        }
    }
}

fun printUsage() {
    val codes = NationStateFactory.listPlayableNations().joinToString(", ") { it.id.uppercase() }
    println("Usage: ./gradlew :app:run [--args='<options>']  |  app/build/install/app/bin/app <options>")
    println("Options:")
    println("  --nation=<code>     Playable nation ($codes; default: KOR)")
    println("  --playthrough       Run an automated 120-turn playthrough")
    println("  --turns=N           Run an automated N-turn playthrough (1..${CliArgs.MAX_TURNS}; past 120 continues into the extended reign)")
    println("  --difficulty=<lvl>  easy | normal | hard (default: normal; new games only)")
    println("  --resume            Continue from the autosave (slot 0) if one exists")
    println("  --db=<path>         Save database file (default: ~/.iron-millennium/iron_millennium.db)")
    println("  --mock-llm          Use the development mock AI engine (English canned text)")
    println("  --device-ram-mb=N   Override detected total RAM (MB) for the narration model options")
    println("  --device-gpu[=bool] Override GPU compatibility (default: false, unknown on JVM)")
    println("  --device-free-mb=N  Override free storage (MB) at the data directory")
    println("  --debug             Lift the 3-turn cap of 'auto N'")
    println("  --help              Display this help message")
}

fun printHelp() {
    println("""
        =================== SITUATION ROOM COMMANDS ===================
        1, briefing       - View Monthly Confidential Intelligence Briefing
        2, crisis         - View Active Crisis Choice Modal (with the advisors' debate)
        3, console        - Open Ministry Council & Command Console
        d, dashboard      - Return to National Situation Room Dashboard
        dip, diplomacy    - View 10-Nation Global Diplomacy & Treaty Matrix
        intel [target] [t]- Inspect or launch Covert Intelligence Operations (1..5)
        tech              - Browse Advanced Strategic Technology Tree
        research <id>     - Assign tech node to active research slot (2010+: repeat_<mil|it|mat|aero> repeatable)
        crash <on|off>    - Toggle Crash Program research acceleration
        save <1-10> <name>- Save game state to manual slot 1..10
        load <0-13>       - Restore game state from save slot (0: autosave, 11-13: act checkpoints)
        saves             - List all save slots and metadata
        settings [N]      - AI narration model options (default: off, templates); choose by number (모델 / 설정)
        score             - View the official T120 scorecard (+ recent 10-year grade, records, latest era chapter)
        history [N], 역사 - Era chronicle chapter N (default: latest); written at T120, then every 10 years
        cast, 인물        - Show the cast (ministers, opposition, reporter, rival) and recent chronicle lines
        press, 신문       - This month's press: outlets' headlines and editorials, engine poll numbers
        letters, 서한     - This month's summit letters from foreign leaders
        diplo <ISO> <글>  - Send a message to a major nation's leader, 1 per month (외교); answer next month
        s, sign           - Sign & approve monthly briefing
        opt <A|B|C|D>     - Select crisis resolution choice (1-4 also work in the crisis view)
        c <directive>     - Issue natural language presidential directive
        min <1..5|name>   - Switch ministry tab in council console
        p <sector> <val>  - Adjust budget policy shares (def, inf, rd, soc)
        proj [cmd]        - Manage multi-year megaprojects (list|start <id>|cancel <id>|amend <government>, T121+)
        n, next           - Advance to next monthly turn (blocked while a crisis awaits a decision)
        auto <N>          - Advance up to N turns (max 3); stops on crisis, resource deficit or DEFCON change
        continue          - After the Turn 120 scorecard: keep ruling into the extended reign (2010+)
        retire            - From the Turn 120 scorecard or the extended reign: end the session
        report <사유> [메모]- Report the latest AI-generated text shown (신고; offensive|hateful|sexual|violent|
                            misinformation|real_person|other / 불쾌|혐오|선정|폭력|허위|실존인물|기타)
        report history [N] <사유> [메모]
                          - Report the AI paragraphs of era chapter N (default: latest; 신고 역사 [N])
        reports           - Show the number of submitted AI content reports
        reports export <p>- Export all AI content reports as JSONL to path <p>
        q, quit           - Exit Situation Room
        ===============================================================
    """.trimIndent())
}

// -----------------------------------------------------------------------------
// Milestone M4 CLI command handlers (thin parsers over GameSessionController)
// -----------------------------------------------------------------------------

fun handleIntelCommand(controller: GameSessionController, args: String): Boolean {
    val tokens = args.trim().split("\\s+".toRegex())
    if (tokens.isEmpty() || tokens[0].isBlank()) {
        controller.navigateTo(WarRoomScreenView.COVERT_OPS)
        return true
    }
    val tier = tokens.getOrNull(1)?.toIntOrNull() ?: 1
    val result = controller.launchCovertOp(tokens[0], tier)
    println(if (result.success) "[+] ${result.message}" else "[-] ${result.message}")
    return result.success
}

fun handleResearchCommand(controller: GameSessionController, args: String): Boolean {
    val techId = args.trim().split("\\s+".toRegex()).firstOrNull().orEmpty()
    if (techId.isBlank()) {
        println("[-] Usage: research <nodeId> (e.g. 'research tech_mil_t1_jdam')")
        return false
    }
    val result = controller.startResearch(techId)
    println(if (result.success) "[+] ${result.message}" else "[-] ${result.message}")
    return result.success
}

/** Returns the resulting crash-program state; an unrecognised argument changes nothing. */
fun handleCrashCommand(controller: GameSessionController, args: String): Boolean {
    when (args.trim().lowercase()) {
        "on", "enable", "true", "1" -> {
            controller.setCrashProgram(true)
            println("[+] Crash Program ACTIVATED (300% cost surge, monthly burnout risk)")
        }
        "off", "disable", "false", "0" -> {
            controller.setCrashProgram(false)
            println("[+] Crash Program DEACTIVATED (normal 1x research pace restored)")
        }
        else -> println("[-] Usage: crash <on|off>")
    }
    return controller.crashProgramActive
}

fun handleSaveCommand(controller: GameSessionController, args: String): Boolean {
    val tokens = args.trim().split("\\s+".toRegex(), limit = 2)
    if (tokens.isEmpty() || tokens[0].isBlank()) {
        println("[-] Usage: save <slot: 1..10> <saveName>")
        return false
    }

    val slot = tokens[0].toIntOrNull()
    if (slot == null || slot !in 1..10) {
        if (slot == 0) {
            println("[-] Slot 0 is reserved for autosave. Use manual slots 1..10.")
        } else {
            println("[-] Invalid slot number '$slot'. Manual save slots are 1..10.")
        }
        return false
    }

    val name = if (tokens.size > 1 && tokens[1].isNotBlank()) tokens[1].trim() else "Slot$slot-Save"
    val ok = controller.saveSession(slot, name)
    if (ok) {
        println("[+] Game saved to Slot $slot ('$name')")
    } else {
        println("[-] Failed to save game to Slot $slot.")
    }
    return ok
}

fun handleLoadCommand(controller: GameSessionController, args: String): Boolean {
    val tokens = args.trim().split("\\s+".toRegex())
    if (tokens.isEmpty() || tokens[0].isBlank()) {
        println("[-] Usage: load <slot: 0..13>")
        return false
    }

    val slot = tokens[0].toIntOrNull()
    if (slot == null || slot !in 0..SaveSlotMetadata.MAX_SLOT_ID) {
        println("[-] Invalid slot number. Available slots are 0..${SaveSlotMetadata.MAX_SLOT_ID} (0: autosave).")
        return false
    }

    val ok = controller.loadSession(slot)
    if (ok) {
        controller.lastLoadNotice?.let { println("[*] $it") }
        val session = controller.sessionState.value
        if (session.phase == SessionPhase.CAMPAIGN_COMPLETE) {
            println("[*] Slot $slot holds a completed campaign; showing its scorecard ('continue' or 'retire').")
        } else if (session.isGameOver) {
            println("[*] Slot $slot holds a finished campaign (Turn ${session.currentTurn}); showing its scorecard.")
        } else {
            val turn = controller.engine.state.turn
            println(String.format(Locale.US, "[+] Game restored from Slot %d! (Turn %d, Year %s)", slot, turn, TurnClock.dotted(turn)))
        }
    } else {
        println("[-] ${controller.lastLoadNotice ?: "Save slot $slot is empty or failed to load."}")
    }
    return ok
}

fun handleSavesCommand(controller: GameSessionController, renderer: AnsiBunkerRenderer) {
    println(renderer.renderSaveSlots(controller.listSaveSlots()))
}
