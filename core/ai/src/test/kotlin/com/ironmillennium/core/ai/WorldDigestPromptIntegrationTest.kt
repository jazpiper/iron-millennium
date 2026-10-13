package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.PromptWorld
import com.ironmillennium.core.ai.prompt.PruneStage
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.prompt.WorldDigestMapper
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import com.ironmillennium.core.ai.testing.WordLevelTokenCounter
import com.ironmillennium.core.engine.world.DiplomaticDossier
import com.ironmillennium.core.engine.world.GravityBand
import com.ironmillennium.core.engine.world.NpcActionRecord
import com.ironmillennium.core.engine.world.RationaleTag
import com.ironmillennium.core.engine.world.Visibility
import com.ironmillennium.core.engine.world.WorldDigest
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/** The only test that builds engine world types; keep it that way so engine refactors touch one test. */
class WorldDigestPromptIntegrationTest {

    private val counter = TokenCounter.HEURISTIC

    private fun digest(
        records: List<NpcActionRecord>,
        dossier: DiplomaticDossier? = null,
        gravity: GravityBand = GravityBand.HISTORICAL
    ) = WorldDigest(turn = 5, records = records, dossier = dossier, gravityBand = gravity)

    @Test
    @DisplayName("Mapper renders compact records, drops SECRET actions and marks intercepted ones")
    fun testMapperRecordsAndFirewall() {
        val world = WorldDigestMapper.toPromptWorld(
            digest(
                listOf(
                    NpcActionRecord("USA", "SUSPEND_AID", "PRK", rationale = listOf(RationaleTag.NONPROLIF, RationaleTag.HISTORICAL_TREND)),
                    NpcActionRecord("CHN", "LEADER_CHANGE", leader = "후진타오"),
                    NpcActionRecord("RUS", "SIGINT_INTERCEPT", "GEO", visibility = Visibility.INTERCEPTED),
                    NpcActionRecord("JPN", "SECRET_BARGAIN", "USA", visibility = Visibility.SECRET)
                ),
                gravity = GravityBand.DRIFTING
            )
        )
        assertEquals(
            listOf("USA:SUSPEND_AID>PRK(NONPROLIF,HISTORICAL_TREND)", "CHN:LEADER_CHANGE(후진타오)", "RUS:SIGINT_INTERCEPT*>GEO"),
            world.records
        )
        assertEquals("[GRAVITY:DRIFTING]", world.gravityTag)
    }

    @Test
    @DisplayName("Dossier renders as ACTOR→COUNTERPART with Locale.ROOT BHI")
    fun testDossierFormat() {
        val world = WorldDigestMapper.toPromptWorld(
            digest(emptyList(), DiplomaticDossier("USA", "CHN", formalRelation = 85, bhi = 82.46, confidence = "B"))
        )
        assertEquals("[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB", world.dossier)
    }

    @Test
    @DisplayName("[WORLD] block is capped at 3 records and 25 tokens")
    fun testWorldBlockCaps() {
        val short = listOf("A:X", "B:Y", "C:Z", "D:W")
        val block = SystemPromptBuilder.formatWorldBlock(short, counter)
        assertEquals("[WORLD] A:X | B:Y | C:Z", block)

        val long = listOf("USA:SUSPEND_AID>PRK(NONPROLIF,HISTORICAL_TREND)", "JPN:DENOUNCE>PRK(DOMESTIC)")
        val capped = SystemPromptBuilder.formatWorldBlock(long, counter)
        assertTrue(counter.count(capped) <= SystemPromptBuilder.WORLD_MAX_TOKENS, "block '$capped' exceeds 25 tokens")
        assertEquals("[WORLD] USA:SUSPEND_AID>PRK(NONPROLIF,HISTORICAL_TREND)", capped)
    }

    @Test
    @DisplayName("AiGameMaster.buildTurnPrompt maps the engine digest and measures with the heuristic, never the engine")
    fun testBuildTurnPromptWithEngineDigest() = runTest {
        val fake = object : LlmEngine by GatedFakeLlmEngine() {
            override fun countTokens(text: String): Int = error("engine is owned by the inference thread")
        }
        val gm = AiGameMaster(fake, backgroundScope)
        val built = gm.buildTurnPrompt(
            PromptStateSnapshot(),
            digest(listOf(NpcActionRecord("USA", "DECLARE_SANCTIONS", "PRK"), NpcActionRecord("JPN", "SUMMIT_OFFER", "KOR")))
        )
        assertTrue(built.parts.dynamicSuffix.contains("[WORLD] USA:DECLARE_SANCTIONS>PRK | JPN:SUMMIT_OFFER>KOR"))
        assertTrue(built.parts.dynamicSuffix.contains("[GRAVITY:HISTORICAL]"))
        assertFalse(built.overBudget)
        assertEquals(counter.count(built.parts.stablePrefix) + counter.count(built.parts.dynamicSuffix), built.tokens)
        gm.shutdown()
    }

    @Test
    @DisplayName("Pruning cascade keeps heavy input <= 400 tokens and reports the stages applied")
    fun testPruningCascade() {
        val heavyWorld = PromptWorld(
            records = listOf("USA:MILITARY_EXERCISE>KOR(ALLIANCE_DUTY)", "RUS:BORDER_MOBILIZATION>GEO", "CHN:NAVAL_PATROL>TWN(TRADE)"),
            dossier = "[DOSSIER] " + "USA→CHN Rel+70 BHI85 CRIT ConfA ".repeat(12),
            gravityTag = "[GRAVITY:DIVERGED]"
        )
        val heavySnapshot = PromptStateSnapshot(
            lastPlayerOrder = "대규모 군사 훈련 및 대북 강경 억제책 전면 가동, 비무장지대 인근 화력 집중 배치 및 전시 작전 통제권 조기 전환 협의 긴급 지시 ".repeat(3),
            diplomaticDossier = "극비 외교 전문: ".repeat(30),
            diplomaticRelations = (1..10).associate { "NAT$it" to it * 5 },
            isBlackSwanTriggered = true
        )

        val tokenizer = WordLevelTokenCounter
        val built = SystemPromptBuilder.build(heavySnapshot, heavyWorld, AiPersona.HARDLINE_MILITARISTIC, tokenizer)
        assertTrue(built.tokens <= SystemPromptBuilder.INPUT_TOKEN_CEILING, "Pruned prompt must be <= 400 tokens, was ${built.tokens}")
        assertFalse(built.overBudget)
        assertEquals(PruneStage.WORLD_RECORDS, built.pruned.first(), "records are pruned first; pruned=${built.pruned}")
        assertTrue(PruneStage.DOSSIER in built.pruned, "pruned=${built.pruned}")
        assertEquals(tokenizer.count(built.parts.stablePrefix) + tokenizer.count(built.parts.dynamicSuffix), built.tokens)
    }

    @Test
    @DisplayName("A ceiling the cascade cannot meet is reported as overBudget instead of silently exceeded")
    fun testOverBudgetFlag() {
        val built = SystemPromptBuilder.build(PromptStateSnapshot(), null, AiPersona.SATIRICAL_CYNIC, counter = { 1_000 })
        assertTrue(built.overBudget)
        assertEquals(2_000, built.tokens)
        assertTrue(PruneStage.HARD_TRUNCATE in built.pruned)
    }
}
