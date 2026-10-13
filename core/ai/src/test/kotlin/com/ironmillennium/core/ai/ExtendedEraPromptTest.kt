package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.ActiveCrisis
import com.ironmillennium.core.ai.model.CrisisChoice
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.NarrativeReportValidator
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.pregen.PreGenKey
import com.ironmillennium.core.ai.prompt.PromptEra
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.testing.Fixtures
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/** EXTENDED_RULE_PLAN §3.5 (A7): the T121+ stable prefix, its cache identity and the real-leader deny-list. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtendedEraPromptTest {

    private val t121 = PromptStateSnapshot(year = 2010, month = 1, turnNumber = 121)

    @Test
    @DisplayName("The era swaps only the stable prefix; the pre-generation key changes with it")
    fun testEraSwapsPrefixAndCacheKey() {
        val counter = TokenCounter.HEURISTIC
        val campaign = SystemPromptBuilder.build(t121, null, AiPersona.SATIRICAL_CYNIC, counter, PromptEra.CAMPAIGN)
        val extended = SystemPromptBuilder.build(t121, null, AiPersona.SATIRICAL_CYNIC, counter, PromptEra.EXTENDED)

        assertEquals(SystemPromptBuilder.BASE_SYSTEM_PROMPT, campaign.parts.stablePrefix)
        assertEquals(SystemPromptBuilder.EXTENDED_SYSTEM_PROMPT, extended.parts.stablePrefix)
        assertTrue(extended.parts.stablePrefix.startsWith("Iron Millennium GM (2010+, alternate history). Write in Korean."))
        assertTrue(extended.parts.stablePrefix.contains("post-2010"))
        assertEquals(campaign.parts.dynamicSuffix, extended.parts.dynamicSuffix)

        val keyCampaign = PreGenKey.of(1, 122, Candidate("opt_a", campaign.parts))
        val keyExtended = PreGenKey.of(1, 122, Candidate("opt_a", extended.parts))
        assertNotEquals(keyCampaign.promptHash, keyExtended.promptHash, "a stale prefix must never hit the cache")
    }

    @Test
    @DisplayName("Switching promptEra re-primes once: old-prefix briefings go STALE, re-setting the same era keeps the cache")
    fun testEraSwitchInvalidatesOnce() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val campaignCandidate = Candidate("opt_a", gm.buildTurnPrompt(t121).parts)
        gm.speculate(121, listOf(campaignCandidate))
        runCurrent()
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()

        gm.promptEra = PromptEra.CAMPAIGN
        assertTrue(gm.briefing(121, campaignCandidate) is Briefing.Generated, "same era: no invalidation")

        gm.promptEra = PromptEra.EXTENDED
        assertEquals(MissReason.STALE, (gm.briefing(121, campaignCandidate) as Briefing.Fallback).reason)
        assertEquals(SystemPromptBuilder.EXTENDED_SYSTEM_PROMPT, gm.buildTurnPrompt(t121).parts.stablePrefix)
        gm.shutdown()
    }

    @Test
    @DisplayName("Pre-generation keeps working at T121+ on the extended prefix")
    fun testPreGenerationAtTurn121() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        gm.promptEra = PromptEra.EXTENDED
        val candidate = Candidate("opt_a", gm.buildTurnPrompt(PromptStateSnapshot(year = 2010, month = 2, turnNumber = 122)).parts)

        assertEquals(listOf("opt_a"), gm.speculate(122, listOf(candidate)).accepted)
        runCurrent()
        assertEquals(SystemPromptBuilder.EXTENDED_SYSTEM_PROMPT, fake.lastRequest().prompt.stablePrefix)
        assertTrue(fake.lastRequest().prompt.dynamicSuffix.contains("[STATE] 2010-02 T122"))
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertTrue(gm.briefing(122, candidate) is Briefing.Generated)
        gm.shutdown()
    }

    @Test
    @DisplayName("A generated briefing naming a denied real leader falls back to the template (DENIED_NAME)")
    fun testDeniedNameFallsBack() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val candidate = Candidate("opt_a", gm.buildTurnPrompt(t121).parts)
        gm.speculate(121, listOf(candidate))
        runCurrent()
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON.replace("남북정상회담이", "Barack Obama 대통령과의 정상회담이"))
        runCurrent()

        assertTrue(gm.briefing(121, candidate) is Briefing.Generated, "empty deny-list (campaign) passes")
        gm.deniedNames = setOf("버락 오바마", "barack  OBAMA")
        val denied = gm.briefing(121, candidate)
        assertEquals(MissReason.DENIED_NAME, (denied as Briefing.Fallback).reason)
        gm.deniedNames = setOf("조지 W. 부시")
        assertTrue(gm.briefing(121, candidate) is Briefing.Generated)
        gm.shutdown()
    }

    @Test
    @DisplayName("Model-written command feedback naming a denied leader is deferred")
    fun testDeniedNameDefersCommand() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        gm.deniedNames = setOf("후진타오")
        val pending = async { gm.interpretCommand("서해 NLL 초계 강화") }
        runCurrent()
        fake.complete(
            fake.lastRequest().id,
            """{"disposition":"APPROVED_DIRECT","minister_title":"국방부","official_report":"후진타오 주석이 우려를 표명했습니다",
               "immediate_modifiers":{"stability_delta":1,"money_delta":0,"political_power_delta":0}}"""
        )
        runCurrent()
        assertTrue(pending.await().deferred)
        gm.shutdown()
    }

    @Test
    @DisplayName("deniedName scans every narrative field, ignoring case and whitespace")
    fun testDeniedNameScansAllFields() {
        val report = TurnNarrativeReport(
            worldNews = "정세 안정",
            previousTurnEvaluation = "",
            activeCrises = listOf(
                ActiveCrisis(
                    id = "c", title = "t", description = "d", category = "외교",
                    choices = listOf(CrisisChoice("a", "협상", "impact", ministerQuip = "블라디미르푸틴 이 웃었습니다"))
                )
            )
        )
        assertEquals("블라디미르 푸틴", NarrativeReportValidator.deniedName(report, setOf("블라디미르 푸틴")))
        assertNull(NarrativeReportValidator.deniedName(report, setOf("Vladimir Putin")))
        assertNull(NarrativeReportValidator.deniedName(report, emptySet()))
    }
}
