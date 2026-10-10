package com.ironmillennium.app

import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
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
        renderCurrentScreen(controller, renderer)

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
                controller.advanceTurn()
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
                    controller.advanceTurn()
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

fun renderCurrentScreen(controller: GameSessionController, renderer: AnsiBunkerRenderer) {
    when (controller.sessionState.value.activeView) {
        WarRoomScreenView.DASHBOARD -> println(renderer.renderDashboard(controller.dashboardState.value))
        WarRoomScreenView.BRIEFING -> println(renderer.renderBriefing(controller.briefingState.value))
        WarRoomScreenView.CRISIS_MODAL -> println(renderer.renderCrisisModal(controller.crisisState.value))
        WarRoomScreenView.COMMAND_CONSOLE -> println(renderer.renderCommandConsole(controller.commandState.value))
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
