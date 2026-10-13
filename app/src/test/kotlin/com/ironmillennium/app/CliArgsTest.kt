package com.ironmillennium.app

import com.ironmillennium.core.engine.model.Difficulty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CliArgsTest {

    private val nations = listOf("KOR", "USA", "JPN", "RUS", "CHN")

    private fun ok(vararg args: String): CliArgs {
        val result = CliArgs.parse(args.toList(), nations)
        assertTrue(result is CliArgs.ParseResult.Ok, "expected Ok, got $result")
        return (result as CliArgs.ParseResult.Ok).args
    }

    private fun error(vararg args: String): String {
        val result = CliArgs.parse(args.toList(), nations)
        assertTrue(result is CliArgs.ParseResult.Error, "expected Error, got $result")
        return (result as CliArgs.ParseResult.Error).message
    }

    @Test
    fun defaultsAreInteractiveKorWithoutModel() {
        val args = ok()
        assertEquals(CliArgs(), args)
        assertEquals("KOR", args.nation)
        assertFalse(args.headless)
        assertFalse(args.mockLlm)
        assertNull(args.dbPath)
    }

    @Test
    fun parsesDeviceOverrides() {
        val args = ok("--device-ram-mb=6144", "--device-gpu", "--device-free-mb=9000")
        assertEquals(6144, args.deviceRamMb)
        assertEquals(true, args.deviceGpu)
        assertEquals(9000L, args.deviceFreeMb)
        assertEquals(false, ok("--device-gpu=false").deviceGpu)
        assertNull(ok().deviceGpu)
        assertTrue(error("--device-ram-mb=lots").contains("--device-ram-mb"))
        assertTrue(error("--device-free-mb=-1").contains("--device-free-mb"))
        assertTrue(error("--device-gpu=maybe").contains("--device-gpu"))
    }

    @Test
    fun parsesEveryOption() {
        val args = ok("--nation=usa", "--turns=36", "--debug", "--db=/tmp/x.db", "--resume", "--mock-llm")
        assertEquals("USA", args.nation)
        assertEquals(36, args.turns)
        assertTrue(args.headless)
        assertEquals(36, args.headlessTurns)
        assertTrue(args.debug)
        assertEquals("/tmp/x.db", args.dbPath)
        assertTrue(args.resume)
        assertTrue(args.mockLlm)

        val playthrough = ok("--playthrough")
        assertTrue(playthrough.headless)
        assertEquals(120, playthrough.headlessTurns)
        // Past 120 the headless run continues into the extended reign, up to T600.
        assertEquals(360, ok("--playthrough", "--turns=360").headlessTurns)
        assertEquals(600, ok("--turns=600").headlessTurns)
        assertTrue(ok("--help").help)
    }

    @Test
    fun unknownNationListsValidCodes() {
        val message = error("--nation=XYZ")
        assertTrue(message.contains("XYZ"))
        nations.forEach { assertTrue(message.contains(it), "valid code $it must be listed: $message") }
        assertEquals(2, CliArgs.EXIT_USAGE)
    }

    @Test
    fun invalidValuesAndUnknownFlagsAreRejected() {
        error("--turns=abc")
        error("--turns=0")
        error("--turns=601")
        error("--db=")
        error("--frobnicate")
    }

    @Test
    fun difficultyDefaultsToNormalAndParsesCaseInsensitively() {
        assertEquals(Difficulty.NORMAL, ok().difficulty)
        assertEquals(Difficulty.EASY, ok("--difficulty=easy").difficulty)
        assertEquals(Difficulty.NORMAL, ok("--difficulty=Normal").difficulty)
        assertEquals(Difficulty.HARD, ok("--difficulty=HARD", "--playthrough").difficulty)
    }

    @Test
    fun unknownDifficultyIsRejected() {
        val message = error("--difficulty=brutal")
        assertTrue(message.contains("brutal") && message.contains("easy, normal, hard"), message)
        error("--difficulty=")
    }
}
