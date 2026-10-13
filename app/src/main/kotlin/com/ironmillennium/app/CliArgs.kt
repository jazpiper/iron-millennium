package com.ironmillennium.app

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.ui.session.GameSessionController

/** Validated command-line options. [turns] or [playthrough] selects the headless run. */
data class CliArgs(
    val nation: String = "KOR",
    val turns: Int? = null,
    val playthrough: Boolean = false,
    val debug: Boolean = false,
    val dbPath: String? = null,
    val resume: Boolean = false,
    val mockLlm: Boolean = false,
    val help: Boolean = false,
    /** Device-spec overrides for testing the narration model options; null = measure on this JVM. */
    val deviceRamMb: Int? = null,
    val deviceGpu: Boolean? = null,
    val deviceFreeMb: Long? = null,
    /** Applies to a new campaign only; a resumed save keeps the difficulty it was started with. */
    val difficulty: Difficulty = Difficulty.NORMAL
) {
    val headless: Boolean get() = playthrough || turns != null

    /** Turns to run headless: `--turns=N` (past 120 it continues into the extended reign), else the full campaign. */
    val headlessTurns: Int get() = turns ?: GameSessionController.CAMPAIGN_TURNS

    sealed interface ParseResult {
        data class Ok(val args: CliArgs) : ParseResult

        /** [message] is printed to stderr and the process exits with [EXIT_USAGE]. */
        data class Error(val message: String) : ParseResult
    }

    companion object {
        const val EXIT_USAGE = 2
        /** Headless cap: performance and save size are verified up to T600 (50 years). */
        const val MAX_TURNS = 600

        /** [validNations]: playable nation codes (upper case); `--nation` must be one of them. */
        fun parse(args: List<String>, validNations: Collection<String>): ParseResult {
            var result = CliArgs()
            for (raw in args) {
                val arg = raw.trim()
                result = when {
                    arg == "--help" || arg == "-h" -> result.copy(help = true)
                    arg == "--playthrough" -> result.copy(playthrough = true)
                    arg == "--debug" -> result.copy(debug = true)
                    arg == "--resume" -> result.copy(resume = true)
                    arg == "--mock-llm" -> result.copy(mockLlm = true)
                    arg == "--device-gpu" -> result.copy(deviceGpu = true)
                    arg.startsWith("--device-gpu=") -> {
                        val text = arg.removePrefix("--device-gpu=").trim().lowercase()
                        val gpu = when (text) {
                            "true", "on" -> true
                            "false", "off" -> false
                            else -> return ParseResult.Error("--device-gpu 값은 true 또는 false 여야 합니다: '$text'")
                        }
                        result.copy(deviceGpu = gpu)
                    }
                    arg.startsWith("--device-ram-mb=") -> {
                        val n = arg.removePrefix("--device-ram-mb=").trim().toIntOrNull()
                        if (n == null || n < 0) return ParseResult.Error("--device-ram-mb 값은 0 이상의 정수(MB)여야 합니다: '${arg.removePrefix("--device-ram-mb=")}'")
                        result.copy(deviceRamMb = n)
                    }
                    arg.startsWith("--device-free-mb=") -> {
                        val n = arg.removePrefix("--device-free-mb=").trim().toLongOrNull()
                        if (n == null || n < 0) return ParseResult.Error("--device-free-mb 값은 0 이상의 정수(MB)여야 합니다: '${arg.removePrefix("--device-free-mb=")}'")
                        result.copy(deviceFreeMb = n)
                    }
                    arg.startsWith("--nation=") -> {
                        val code = arg.removePrefix("--nation=").trim().uppercase()
                        if (code !in validNations) {
                            return ParseResult.Error(
                                "알 수 없는 국가 코드 '$code'. 가능한 코드: ${validNations.sorted().joinToString(", ")}"
                            )
                        }
                        result.copy(nation = code)
                    }
                    arg.startsWith("--turns=") -> {
                        val n = arg.removePrefix("--turns=").trim().toIntOrNull()
                        if (n == null || n !in 1..MAX_TURNS) {
                            return ParseResult.Error("--turns 값은 1..$MAX_TURNS 정수여야 합니다: '${arg.removePrefix("--turns=")}'")
                        }
                        result.copy(turns = n)
                    }
                    arg.startsWith("--difficulty=") -> {
                        val text = arg.removePrefix("--difficulty=")
                        val difficulty = Difficulty.parse(text)
                            ?: return ParseResult.Error("--difficulty 값은 easy, normal, hard 중 하나여야 합니다: '$text'")
                        result.copy(difficulty = difficulty)
                    }
                    arg.startsWith("--db=") -> {
                        val path = arg.removePrefix("--db=").trim()
                        if (path.isEmpty()) return ParseResult.Error("--db 경로가 비어 있습니다.")
                        result.copy(dbPath = path)
                    }
                    else -> return ParseResult.Error("알 수 없는 옵션 '$arg'. --help 로 사용법을 확인하세요.")
                }
            }
            return ParseResult.Ok(result)
        }
    }
}
