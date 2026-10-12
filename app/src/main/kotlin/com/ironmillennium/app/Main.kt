package com.ironmillennium.app

import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import java.util.Locale
import java.util.Scanner

/**
 * Iron Millennium — Interactive Presentation Layer & Situation Room Terminal Harness.
 * Connects :core:ui, :core:engine, :core:ai, :core:database in a playable 120-turn loop.
 */
fun main(args: Array<String>) {
    // Parse CLI arguments
    if (args.contains("--help")) {
        printUsage()
        return
    }

    val nationArg = args.firstOrNull { it.startsWith("--nation=") }
        ?.removePrefix("--nation=")
        ?.trim()
        ?.uppercase() ?: "KOR"

    val nationSummary = NationStateFactory.listPlayableNations().firstOrNull { it.id.equals(nationArg, ignoreCase = true) }
    val nationDef = try { NationStateFactory.loadNationDefinition(nationArg) } catch (_: Exception) { null }

    val nationName = nationDef?.name ?: nationSummary?.name ?: when (nationArg) {
        "USA" -> "미국"
        "JPN" -> "일본"
        "CHN" -> "중국"
        "RUS" -> "러시아"
        "DEU" -> "독일"
        "GBR" -> "영국"
        "FRA" -> "프랑스"
        "IND" -> "인도"
        "BRA" -> "브라질"
        else -> "대한민국"
    }

    val leaderName = nationDef?.leader ?: nationSummary?.leader ?: when (nationArg) {
        "USA" -> "빌 클린턴"
        "JPN" -> "오부치 게이조"
        "CHN" -> "장쩌민"
        "RUS" -> "블라디미르 푸틴 (대행)"
        "DEU" -> "게르하르트 슈뢰더"
        "GBR" -> "토니 블레어"
        "FRA" -> "자크 시라크"
        "IND" -> "아탈 비하리 바지파이"
        "BRA" -> "페르난두 엔히키 카르도주"
        else -> "김대중"
    }

    val renderer = AnsiBunkerRenderer(enableAnsiColor = true)
    val controller = GameSessionController()
    controller.startSession(nationId = nationArg, nationName = nationName, leaderName = leaderName)

    val activeCovertOps = mutableListOf<ActiveCovertOpItem>()
    var isCrashProgramActive = false
    val researchManager = ResearchManager()

    val turnsArg = args.firstOrNull { it.startsWith("--turns=") }?.removePrefix("--turns=")?.toIntOrNull()
    if (args.contains("--playthrough") || turnsArg != null) {
        val maxTurns = turnsArg ?: 120
        runHeadlessPlaythrough(controller, renderer, maxTurns)
        return
    }

    // Interactive Loop
    println("===================================================================")
    println("           IRON MILLENNIUM: UNDERGROUND BUNKER SITUATION ROOM      ")
    println("===================================================================")

    val scanner = Scanner(System.`in`)
    var running = true

    while (running && !controller.sessionState.value.isGameOver) {
        renderCurrentScreen(controller, renderer, researchManager, activeCovertOps, isCrashProgramActive)


        print("\n[BUNKER-CMD] >>> ")
        System.out.flush()
        if (!scanner.hasNextLine()) break
        val input = scanner.nextLine().trim()
        if (input.isEmpty()) continue

        val parts = input.split("\\s+".toRegex(), limit = 2)
        val cmd = parts[0].lowercase()
        val arg = if (parts.size > 1) parts[1] else ""
        val activeView = controller.sessionState.value.activeView

        // Context-aware shortcuts for Command Console (tabs 1..5)
        if (activeView == WarRoomScreenView.COMMAND_CONSOLE && cmd in listOf("1", "2", "3", "4", "5")) {
            controller.selectMinistry(cmd)
            continue
        }

        // Context-aware shortcuts for Crisis Modal (options 1..4 or a..d)
        if (activeView == WarRoomScreenView.CRISIS_MODAL && cmd in listOf("1", "2", "3", "4", "a", "b", "c", "d")) {
            val choiceId = resolveChoiceId(controller, cmd)
            if (choiceId != null) {
                val ok = controller.selectCrisisChoice(choiceId)
                if (ok) {
                    println("[+] Crisis decision resolved: $choiceId")
                    controller.navigateTo(WarRoomScreenView.DASHBOARD)
                } else {
                    println("[-] Failed to apply crisis decision.")
                }
            } else {
                println("[-] Choice not found: $cmd")
            }
            continue
        }

        when (cmd) {
            "q", "quit", "exit" -> {
                println("Bunker console shutting down. State saved in autosave slot.")
                running = false
            }
            "1", "briefing" -> controller.navigateTo(WarRoomScreenView.BRIEFING)
            "2", "crisis" -> controller.navigateTo(WarRoomScreenView.CRISIS_MODAL)
            "3", "console" -> controller.navigateTo(WarRoomScreenView.COMMAND_CONSOLE)
            "d", "dashboard" -> controller.navigateTo(WarRoomScreenView.DASHBOARD)
            "s", "sign" -> {
                controller.signBriefing()
                println("[+] Briefing signed and acknowledged by Supreme Commander.")
            }
            "min", "ministry" -> {
                if (arg.isNotBlank()) {
                    controller.selectMinistry(arg)
                    println("[*] Switched to ministry: ${controller.commandState.value.selectedMinistry}")
                } else {
                    println("[-] Usage: min <1..5|DEFENSE|FINANCE|FOREIGN|INTEL|SCIENCE_TECH>")
                }
            }
            "p", "policy" -> {
                if (arg.isNotBlank()) {
                    handlePolicyCommand(controller, arg)
                } else {
                    println("[-] Usage: p <def|infra|rd|soc> <0.0..1.0 or %> (e.g. 'p def 0.30' or 'p 0.25 0.20 0.15 0.20')")
                }
            }
            "opt" -> {
                if (arg.isNotBlank()) {
                    val choiceId = resolveChoiceId(controller, arg)
                    if (choiceId != null) {
                        val ok = controller.selectCrisisChoice(choiceId)
                        if (ok) {
                            println("[+] Crisis decision resolved: $choiceId")
                            controller.navigateTo(WarRoomScreenView.DASHBOARD)
                        } else {
                            println("[-] Failed to apply crisis decision.")
                        }
                    } else {
                        println("[-] Unknown choice option: $arg")
                    }
                } else {
                    println("[-] Usage: opt <A|B|C|D>")
                }
            }
            "c", "cmd" -> {
                if (arg.isNotBlank()) {
                    val fb = controller.submitPlayerCommand(arg)
                    println("[*] Command evaluated by RealismFilter: ${fb.dispositionBadge}")
                    println("[*] ${fb.ministerTitle}: ${fb.officialReport}")
                } else {
                    println("[-] Usage: c <directive text>")
                }
            }
            "proj", "project" -> {
                if (arg.isNotBlank()) {
                    handleProjectCommand(controller, arg)
                } else {
                    handleProjectCommand(controller, "list")
                }
            }
            "dip", "diplomacy" -> controller.navigateTo(WarRoomScreenView.DIPLOMACY)
            "intel" -> {
                if (arg.isBlank()) {
                    controller.navigateTo(WarRoomScreenView.COVERT_OPS)
                } else {
                    handleIntelCommand(controller, arg, activeCovertOps)
                }
            }
            "tech" -> controller.navigateTo(WarRoomScreenView.TECH_TREE)
            "research" -> {
                if (arg.isNotBlank()) {
                    handleResearchCommand(controller, arg, researchManager)
                } else {
                    println("[-] Usage: research <nodeId>")
                }
            }
            "crash" -> {
                if (arg.isNotBlank()) {
                    isCrashProgramActive = handleCrashCommand(arg, researchManager)
                } else {
                    println("[-] Usage: crash <on|off>")
                }
            }
            "save" -> {
                if (arg.isNotBlank()) {
                    handleSaveCommand(controller, arg)
                } else {
                    println("[-] Usage: save <slot: 1..10> <name>")
                }
            }
            "load" -> {
                if (arg.isNotBlank()) {
                    handleLoadCommand(controller, arg)
                } else {
                    println("[-] Usage: load <slot: 0..10>")
                }
            }
            "saves" -> controller.navigateTo(WarRoomScreenView.SAVE_SLOTS)
            "n", "next" -> {
                // Ensure crisis is resolved or automatically pick option A if pending
                val pendingCrisis = controller.crisisState.value
                if (pendingCrisis != null && !pendingCrisis.isResolved) {
                    val defaultChoice = pendingCrisis.choices.firstOrNull()?.choiceId
                    if (defaultChoice != null) {
                        controller.selectCrisisChoice(defaultChoice)
                        println("[*] Automatically committed choice: $defaultChoice")
                    }
                }
                advanceTurnWithSubsystems(controller, researchManager, activeCovertOps)
                val nextTurn = controller.engine.state.turn
                val nextYear = 2000 + (nextTurn - 1) / 12
                val nextMonth = ((nextTurn - 1) % 12) + 1
                println(String.format(Locale.US, "[+] Advanced to Turn %d (Year %04d.%02d)", nextTurn, nextYear, nextMonth))
            }
            "auto" -> {
                val count = arg.toIntOrNull() ?: 12
                println("[*] Fast-forwarding $count turns...")
                for (i in 1..count) {
                    if (controller.sessionState.value.isGameOver) break
                    val pc = controller.crisisState.value
                    if (pc != null && !pc.isResolved) {
                        val ch = pc.choices.firstOrNull()?.choiceId
                        if (ch != null) controller.selectCrisisChoice(ch)
                    }
                    advanceTurnWithSubsystems(controller, researchManager, activeCovertOps)
                }
                println("[+] Fast-forward complete. Current Turn: ${controller.engine.state.turn}")
            }
            "help" -> printHelp()
            else -> {
                println("[-] Unrecognized command '$cmd'. Type 'help' for available commands.")
            }
        }
    }

    if (controller.sessionState.value.isGameOver) {
        val sc = controller.sessionState.value.finalScorecard
        if (sc != null) {
            println(renderer.renderScorecard(sc, controller.sessionState.value.turnsCompleted))
        }
    }
}

fun renderCurrentScreen(
    controller: GameSessionController,
    renderer: AnsiBunkerRenderer,
    researchManager: ResearchManager = globalResearchManager,
    activeOps: List<ActiveCovertOpItem> = globalActiveOps,
    isCrashActive: Boolean = globalCrashActive
) {
    when (controller.sessionState.value.activeView) {
        WarRoomScreenView.DASHBOARD -> println(renderer.renderDashboard(controller.dashboardState.value))
        WarRoomScreenView.BRIEFING -> println(renderer.renderBriefing(controller.briefingState.value))
        WarRoomScreenView.CRISIS_MODAL -> println(renderer.renderCrisisModal(controller.crisisState.value))
        WarRoomScreenView.COMMAND_CONSOLE -> println(renderer.renderCommandConsole(controller.commandState.value))
        WarRoomScreenView.DIPLOMACY -> println(renderer.renderDiplomacyMatrix(presentDiplomacyState(controller)))
        WarRoomScreenView.COVERT_OPS -> println(renderer.renderCovertOpsBoard(presentCovertOpsState(controller, activeOps)))
        WarRoomScreenView.TECH_TREE -> println(renderer.renderTechTree(presentTechTreeState(controller, researchManager, isCrashActive)))
        WarRoomScreenView.SAVE_SLOTS -> println(renderer.renderSaveSlots(controller.listSaveSlots()))
        WarRoomScreenView.SCORECARD -> {
            val sc = controller.sessionState.value.finalScorecard
            if (sc != null) {
                println(renderer.renderScorecard(sc, controller.sessionState.value.turnsCompleted))
            }
        }
    }
}


fun resolveChoiceId(controller: GameSessionController, key: String): String? {
    val crisis = controller.crisisState.value ?: return null
    val upper = key.trim().uppercase()
    val idx = when (upper) {
        "A", "1" -> 0
        "B", "2" -> 1
        "C", "3" -> 2
        "D", "4" -> 3
        else -> -1
    }
    return if (idx in crisis.choices.indices) {
        crisis.choices[idx].choiceId
    } else {
        crisis.choices.firstOrNull { it.choiceId.equals(key, ignoreCase = true) }?.choiceId
    }
}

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

fun runHeadlessPlaythrough(controller: GameSessionController, renderer: AnsiBunkerRenderer, maxTurns: Int) {
    val nationId = controller.sessionState.value.playerNationId
    val nationName = controller.sessionState.value.playerNationName
    println("[*] Launching Automated Grand Strategy Playthrough for $nationName ($nationId) (Turns 1..$maxTurns)...")
    for (t in 1..maxTurns) {
        // Step 1: Sign briefing
        controller.signBriefing()

        // Step 2: Resolve crisis if active
        val crisis = controller.crisisState.value
        if (crisis != null && !crisis.isResolved) {
            val choice = crisis.choices.firstOrNull { it.isAffordable } ?: crisis.choices.first()
            controller.selectCrisisChoice(choice.choiceId)
        }

        // Step 3: Issue balanced policy directive periodically and start national projects
        if (t % 12 == 1) {
            controller.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")
            val avail = controller.getAvailableProjects()
            val affordable = avail.firstOrNull { it.monthlyCost * 12.0 <= controller.engine.state.money }
            if (affordable != null) {
                controller.startProject(affordable.id)
            }
        }

        // Step 4: Advance turn
        val snap = controller.advanceTurn()
        val curTurn = controller.engine.state.turn
        val curYear = 2000 + (curTurn - 1) / 12
        val curMonth = ((curTurn - 1) % 12) + 1
        if (t % 12 == 0 || t == maxTurns) {
            println(String.format(Locale.US, "  Turn %3d/120: Year %04d.%02d | GDP $%.1fB | Stab %.1f%% | Defcon %d | CP %.0f",
                snap.turn, curYear, curMonth, snap.gdp / 1e9, snap.stability, if (snap.isAtWar) 1 else 4, snap.combatPower))
        }

        if (controller.sessionState.value.isGameOver) break
    }

    val sc = controller.sessionState.value.finalScorecard
    if (sc != null) {
        println(renderer.renderScorecard(sc, controller.sessionState.value.turnsCompleted))
    }
}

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
                println("[-] Usage: proj <list|start <ID>|cancel <ID>>")
            }
        }
    }
}

fun printUsage() {
    println("Usage: ./gradlew :app:run [--args='<options>']")
    println("Options:")
    println("  --nation=<code>     Select playable nation (USA, JPN, KOR, CHN, RUS, DEU, GBR, FRA, IND, BRA, default: KOR)")
    println("  --playthrough       Run automated 120-turn playthrough")
    println("  --turns=N           Run automated N turns (e.g. --turns=36)")
    println("  --help              Display this help message")
}

fun printHelp() {
    println("""
        =================== SITUATION ROOM COMMANDS ===================
        1, briefing       - View Monthly Confidential Intelligence Briefing
        2, crisis         - View Active Crisis Choice Modal
        3, console        - Open Ministry Council & Command Console
        d, dashboard      - Return to National Situation Room Dashboard
        dip, diplomacy    - View 10-Nation Global Diplomacy & Treaty Matrix
        intel [target] [t]- Inspect or launch Covert Intelligence Operations (1..5)
        tech              - Browse Advanced Strategic Technology Tree
        research <id>     - Assign tech node to active research slot
        crash <on|off>    - Toggle Crash Program research acceleration
        save <1-10> <name>- Save game state to manual slot 1..10
        load <0-10>       - Restore game state from save slot (0: autosave)
        saves             - List all 0..10 save slots and metadata
        s, sign           - Sign & approve monthly briefing
        opt <A|B|C|D>     - Select crisis resolution choice
        c <directive>     - Issue natural language presidential directive
        min <1..5|name>   - Switch ministry tab in council console
        p <sector> <val>  - Adjust budget policy shares (def, inf, rd, soc)
        proj [cmd]        - Manage multi-year megaprojects (list|start <id>|cancel <id>)
        n, next           - Advance to next monthly turn (1..120)
        auto <N>          - Fast-forward N turns automatically
        q, quit           - Exit Situation Room
        ===============================================================
    """.trimIndent())
}

// -----------------------------------------------------------------------------
// Milestone M4 CLI State Holders & Command Handlers
// -----------------------------------------------------------------------------

val globalResearchManager = ResearchManager()
val globalActiveOps = mutableListOf<ActiveCovertOpItem>()
var globalCrashActive = false

val VALID_INTEL_TARGETS = setOf(
    "USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR",
    "PRK", "TWN", "PAK", "IRQ", "IRN", "GEO"
)

fun advanceTurnWithSubsystems(
    controller: GameSessionController,
    researchManager: ResearchManager,
    activeCovertOps: MutableList<ActiveCovertOpItem>
) {
    controller.advanceTurn()

    // 1. Advance tech research
    if (researchManager.activeProjects.isNotEmpty()) {
        val tickResult = researchManager.tickMonth(
            turn = controller.engine.state.turn,
            treasuryMoney = controller.engine.state.money,
            globalGdpRank = 1
        )
        if (tickResult.completedTechIds.isNotEmpty()) {
            controller.engine.state.unlockedTechs += tickResult.completedTechIds.size
            println(String.format(Locale.US, "[*] Technology research completed: %s", tickResult.completedTechIds.joinToString()))
        }
    }

    // 2. Advance active covert operations
    for (i in activeCovertOps.indices.reversed()) {
        val op = activeCovertOps[i]
        val newRemaining = op.remainingMonths - 1
        controller.engine.state.money = kotlin.math.max(0.0, controller.engine.state.money - op.monthlyCost)
        if (newRemaining <= 0) {
            activeCovertOps.removeAt(i)
            controller.engine.state.stability = kotlin.math.min(100.0, controller.engine.state.stability + 1.0)
            println(String.format(Locale.US, "[+] Covert operation completed against %s (%s)", op.targetCountry, op.opNameKo))
        } else {
            val totalMonths = op.tier * 2
            val progress = ((totalMonths - newRemaining) * 100) / totalMonths
            activeCovertOps[i] = op.copy(remainingMonths = newRemaining, progressPercent = progress)
        }
    }
}

fun handleIntelCommand(
    controller: GameSessionController,
    args: String,
    activeOps: MutableList<ActiveCovertOpItem> = globalActiveOps
): Boolean {
    val tokens = args.trim().split("\\s+".toRegex())
    if (tokens.isEmpty() || tokens[0].isBlank()) {
        controller.navigateTo(WarRoomScreenView.COVERT_OPS)
        return true
    }

    val target = tokens[0].uppercase()
    if (target !in VALID_INTEL_TARGETS || target == controller.sessionState.value.playerNationId) {
        println("[-] Invalid target country '$target'. Valid: ${(VALID_INTEL_TARGETS - controller.sessionState.value.playerNationId).joinToString()}")
        return false
    }

    val tier = tokens.getOrNull(1)?.toIntOrNull() ?: 1
    if (tier !in 1..5) {
        println("[-] Invalid tier '$tier'. Covert operations support Tiers 1..5.")
        return false
    }

    val maxOps = controller.engine.state.techTier.coerceIn(1, 5)
    if (activeOps.size >= maxOps) {
        println("[-] Maximum concurrent covert operations reached (Tier $maxOps limit: $maxOps).")
        return false
    }

    val upfrontCost = 100_000_000.0 * tier
    if (controller.engine.state.money < upfrontCost) {
        println(String.format(Locale.US, "[-] Insufficient treasury funds ($%.0fM needed, available $%.0fM).", upfrontCost / 1e6, controller.engine.state.money / 1e6))
        return false
    }

    controller.engine.state.money -= upfrontCost

    val opType = when (tier) {
        1 -> "SIGINT/HUMINT"
        2 -> "DISINFO"
        3 -> "COUP/INFLUENCE"
        4 -> "FALSE_FLAG"
        else -> "CYBER_ATTACK"
    }
    val opNameKo = when (tier) {
        1 -> "감청 및 휴민트 공작"
        2 -> "전략 기만 및 여론전"
        3 -> "친한파 포섭 및 영향력 공작"
        4 -> "비정규 위장 침투"
        else -> "국가 기간 전산망 마비 공격"
    }
    val blowback = when (tier) {
        1 -> "LOW"
        2, 3 -> "MED"
        4 -> "HI"
        else -> "CRIT"
    }

    val newOp = ActiveCovertOpItem(
        opId = "op_${target.lowercase()}_t${tier}_${System.currentTimeMillis()}",
        targetCountry = target,
        opNameKo = opNameKo,
        opType = opType,
        tier = tier,
        progressPercent = 0,
        remainingMonths = tier * 2,
        monthlyCost = 50_000_000.0 * tier,
        successRate = (50.0 + controller.engine.state.techTier * 5.0 - tier * 6.0).coerceIn(10.0, 95.0),
        detectionRisk = (5.0 + tier * 7.0).coerceIn(5.0, 80.0),
        blowbackSeverity = blowback,
        description = "${target} 대상 Tier ${tier} 비밀 안보 공작 착수"
    )

    activeOps.add(newOp)
    println(String.format(Locale.US, "[+] Covert operation initiated against %s (Tier %d: %s, upfront $%.0fM deducted)", target, tier, opType, upfrontCost / 1e6))
    return true
}

fun handleResearchCommand(
    controller: GameSessionController,
    args: String,
    researchManager: ResearchManager = globalResearchManager
): Boolean {
    val tokens = args.trim().split("\\s+".toRegex())
    if (tokens.isEmpty() || tokens[0].isBlank()) {
        println("[-] Usage: research <nodeId> (e.g. 'research tech_mil_t1_jdam')")
        return false
    }

    val requestedId = tokens[0]
    val nodeEntry = TechCatalog.ALL_NODES.entries.firstOrNull {
        it.key.equals(requestedId, ignoreCase = true) ||
        it.key.removePrefix("tech_").equals(requestedId.removePrefix("tech_"), ignoreCase = true)
    }

    if (nodeEntry == null) {
        println("[-] Unknown technology node: $requestedId. Type 'tech' to view valid IDs.")
        return false
    }

    val node = nodeEntry.value
    if (researchManager.completedTechs.contains(node.id)) {
        println("[-] Technology ${node.id} (${node.nameKo}) is already researched.")
        return false
    }

    if (researchManager.activeProjects.containsKey(node.id)) {
        println("[-] Technology ${node.id} is already in progress.")
        return false
    }

    val maxSlots = researchManager.getMaxSlots(controller.engine.state.turn, 1)
    if (researchManager.activeProjects.size >= maxSlots) {
        println("[-] All research slots occupied ($maxSlots/$maxSlots).")
        return false
    }

    if (!researchManager.tree.canResearch(node.id, researchManager.completedTechs)) {
        val missing = node.prerequisites.filter { !researchManager.completedTechs.contains(it) }
        println("[-] Prerequisite technologies not met for ${node.id}: ${missing.joinToString()}")
        return false
    }

    val started = researchManager.startResearch(node.id, controller.engine.state.turn, 1)
    if (started) {
        println("[+] Research slot assigned: ${node.id} (${node.nameKo})")
        return true
    } else {
        println("[-] Failed to start research on ${node.id}.")
        return false
    }
}

fun handleCrashCommand(
    args: String,
    researchManager: ResearchManager = globalResearchManager
): Boolean {
    val token = args.trim().lowercase()
    return when (token) {
        "on", "enable", "true", "1" -> {
            for (p in researchManager.activeProjects.values) {
                p.isAccelerated = true
            }
            println("[+] Crash Program ACTIVATED (300% cost surge, monthly burnout risk)")
            true
        }
        "off", "disable", "false", "0" -> {
            for (p in researchManager.activeProjects.values) {
                p.isAccelerated = false
                p.consecutiveAcceleratedMonths = 0
            }
            println("[+] Crash Program DEACTIVATED (normal 1x research pace restored)")
            false
        }
        else -> {
            println("[-] Usage: crash <on|off>")
            false
        }
    }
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
        println("[-] Usage: load <slot: 0..10>")
        return false
    }

    val slot = tokens[0].toIntOrNull()
    if (slot == null || slot !in 0..10) {
        println("[-] Invalid slot number. Available slots are 0..10 (0: autosave).")
        return false
    }

    val ok = controller.loadSession(slot)
    if (ok) {
        val turn = controller.engine.state.turn
        val year = 2000 + (turn - 1) / 12
        val month = ((turn - 1) % 12) + 1
        println(String.format(Locale.US, "[+] Game restored from Slot %d! (Turn %d, Year %04d.%02d)", slot, turn, year, month))
    } else {
        println("[-] Save slot $slot is empty or failed to load.")
    }
    return ok
}

fun handleSavesCommand(controller: GameSessionController, renderer: AnsiBunkerRenderer) {
    val slots = controller.listSaveSlots()
    println(renderer.renderSaveSlots(slots))
}

fun presentDiplomacyState(controller: GameSessionController): DiplomacyMatrixUiState {
    val turn = controller.engine.state.turn
    val year = 2000 + (turn - 1) / 12
    val month = ((turn - 1) % 12) + 1
    val baseRel = controller.engine.state.bilateralRelations

    val relations = listOf(
        NationRelationItem("USA", "미국", (baseRel + 20.0).coerceIn(-100.0, 100.0), if (baseRel >= 50.0) "ALLIANCE" else "FRIENDLY", listOf("상호방위조약", "한미연합사"), 15.2, "LOW"),
        NationRelationItem("JPN", "일본", (baseRel - 10.0).coerceIn(-100.0, 100.0), "FRIENDLY", listOf("비공개 정보공유약정"), 28.4, "MED"),
        NationRelationItem("CHN", "중국", (baseRel - 25.0).coerceIn(-100.0, 100.0), "NEUTRAL", listOf("전략적 협력 동반자"), 42.0, "MED"),
        NationRelationItem("RUS", "러시아", (baseRel - 35.0).coerceIn(-100.0, 100.0), "NEUTRAL", listOf("에너지 경협 협정"), 38.5, "MED"),
        NationRelationItem("DEU", "독일", 60.0, "FRIENDLY", listOf("기술협력 양해각서"), 10.5, "LOW"),
        NationRelationItem("GBR", "영국", 70.0, "FRIENDLY", listOf("다자 안보공조 협정"), 12.0, "LOW"),
        NationRelationItem("FRA", "프랑스", 55.0, "FRIENDLY", listOf("문화 및 방산 협력"), 14.0, "LOW"),
        NationRelationItem("IND", "인도", 40.0, "NEUTRAL", listOf("포괄적 경제협정"), 22.0, "MED"),
        NationRelationItem("BRA", "브라질", 30.0, "NEUTRAL", listOf("자원 수급 양해각서"), 18.0, "LOW"),
        NationRelationItem("PRK", "북한", -65.0, "HOSTILE", listOf("정전협정 (비무장지대)"), 85.0, "CRIT")
    )

    val unRes = if (turn >= 12) {
        listOf(UnResolutionItem("UNSC Res. 1718", "대북 안보리 제재 결의", "통과 (PASSED)", 78.0))
    } else {
        emptyList()
    }

    val vetoes = mapOf(
        "USA" to 0,
        "RUS" to (if (turn > 24) 1 else 0),
        "CHN" to 0,
        "GBR" to 0,
        "FRA" to 0
    )

    return DiplomacyMatrixUiState(
        playerNationId = controller.sessionState.value.playerNationId,
        playerNationName = controller.sessionState.value.playerNationName,
        dateFormatted = String.format(Locale.US, "%04d.%02d", year, month),
        relations = relations,
        unResolutions = unRes,
        p5VetoCount = vetoes
    )
}

fun presentCovertOpsState(controller: GameSessionController, activeOps: List<ActiveCovertOpItem> = globalActiveOps): CovertOpsUiState {
    val tier = controller.engine.state.techTier.coerceIn(1, 5)
    val networks = listOf(
        IntelNetworkItem("PRK", 48, 60, "MED"),
        IntelNetworkItem("CHN", 35, 60, "MED"),
        IntelNetworkItem("JPN", 58, 60, "HI"),
        IntelNetworkItem("USA", 25, 60, "LOW"),
        IntelNetworkItem("RUS", 20, 60, "LOW")
    )
    return CovertOpsUiState(
        playerNationId = controller.sessionState.value.playerNationId,
        intelTier = tier,
        maxConcurrentOps = tier.coerceAtLeast(1),
        counterIntelLevel = 2.0 + 0.5 * tier,
        isSweepActive = controller.activeEventFlags.contains("state_intel_exposed"),
        activeOps = activeOps,
        networks = networks
    )
}

fun presentTechTreeState(
    controller: GameSessionController,
    researchManager: ResearchManager = globalResearchManager,
    isCrashActive: Boolean = globalCrashActive
): TechTreeUiState {
    val activeProjectsDisplay = researchManager.activeProjects.values.map { p ->
        val node = TechCatalog.ALL_NODES[p.techId]
        val progress = researchManager.getProgressPercent(p.techId)
        val remaining = node?.let { (it.baseDurationMonths - p.progressMonths.toInt()).coerceAtLeast(1) } ?: 1
        val cost = node?.let { it.costMoneyUsd.toDouble() / it.baseDurationMonths } ?: 0.0
        ActiveResearchDisplayItem(
            techId = p.techId,
            techNameKo = node?.nameKo ?: p.techId,
            discipline = node?.discipline?.name ?: "TECH",
            progressPercent = progress,
            remainingMonths = remaining,
            monthlyCost = cost,
            isAccelerated = p.isAccelerated
        )
    }

    val nodesByDisc = TechCatalog.ALL_NODES.values.groupBy { it.discipline.name }.mapValues { (_, nodes) ->
        nodes.map { node ->
            val status = when {
                researchManager.completedTechs.contains(node.id) -> TechNodeStatus.RESEARCHED
                researchManager.activeProjects.containsKey(node.id) -> TechNodeStatus.IN_PROGRESS
                researchManager.tree.canResearch(node.id, researchManager.completedTechs) -> TechNodeStatus.AVAILABLE
                else -> TechNodeStatus.LOCKED
            }
            TechNodeDisplayItem(
                nodeId = node.id,
                discipline = node.discipline.name,
                tier = node.tier.level,
                nameKo = node.nameKo,
                status = status,
                baseDurationMonths = node.baseDurationMonths,
                costMoneyUsd = node.costMoneyUsd,
                prerequisites = node.prerequisites
            )
        }
    }

    val maxSlots = researchManager.getMaxSlots(controller.engine.state.turn, 1)

    return TechTreeUiState(
        currentTier = controller.engine.state.techTier,
        activeSlotsCount = researchManager.activeProjects.size,
        maxSlotsAvailable = maxSlots,
        isCrashProgramActive = isCrashActive,
        activeProjects = activeProjectsDisplay,
        nodesByDiscipline = nodesByDisc,
        totalResearchedCount = researchManager.completedTechs.size,
        totalNodeCount = TechCatalog.ALL_NODES.size
    )
}

