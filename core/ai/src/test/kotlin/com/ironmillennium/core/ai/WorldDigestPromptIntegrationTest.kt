package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.prompt.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class WorldDigestPromptIntegrationTest {

    @Test
    @DisplayName("WorldDigest formats into compact single-line [WORLD] record string")
    fun testWorldDigestSingleLineFormat() {
        val records = listOf(
            NpcActionRecord(
                actor = "USA",
                action = "SUSPEND_AID",
                target = "PRK",
                rationale = listOf(RationaleTag.NONPROLIF, RationaleTag.HISTORICAL_TREND)
            ),
            NpcActionRecord(
                actor = "CHN",
                action = "LEADER_CHANGE",
                leader = "후진타오"
            ),
            NpcActionRecord(
                actor = "JPN",
                action = "DENOUNCE",
                target = "PRK",
                rationale = listOf(RationaleTag.DOMESTIC)
            )
        )
        val digest = WorldDigest(turn = 5, records = records)
        val formatted = SystemPromptBuilder.formatWorldDigest(digest)

        assertTrue(formatted.startsWith("[WORLD] "))
        assertTrue(formatted.contains("USA:SUSPEND_AID>PRK(NONPROLIF,HISTORICAL_TREND)"))
        assertTrue(formatted.contains("CHN:LEADER_CHANGE(후진타오)"))
        assertTrue(formatted.contains("JPN:DENOUNCE>PRK(DOMESTIC)"))
    }

    @Test
    @DisplayName("Intercepted covert intelligence actions mark asterisk in [WORLD] block")
    fun testInterceptedActionMark() {
        val record = NpcActionRecord(
            actor = "RUS",
            action = "SIGINT_INTERCEPT",
            target = "GEO",
            visibility = Visibility.INTERCEPTED
        )
        val digest = WorldDigest(turn = 10, records = listOf(record))
        val formatted = SystemPromptBuilder.formatWorldDigest(digest)

        assertTrue(formatted.contains("RUS:SIGINT_INTERCEPT*>GEO"))
    }

    @Test
    @DisplayName("Diplomatic dossier formats BHI and intercepted cable into structured block")
    fun testDiplomaticDossierFormat() {
        val dossier = DiplomaticDossier(
            actor = "USA",
            counterpart = "CHN",
            formalRelation = 85,
            bhi = 82.5,
            interceptedCable = "미 국무부-베이징 밀실 접촉 확인."
        )
        val formatted = SystemPromptBuilder.formatDiplomaticDossier(dossier)

        assertTrue(formatted.contains("[DIPLOMATIC_DOSSIER]"))
        assertTrue(formatted.contains("USA: Formal=+85"))
        assertTrue(formatted.contains("BHI=82.5 (CRITICAL)"))
        assertTrue(formatted.contains("미 국무부-베이징 밀실 접촉 확인."))
    }

    @Test
    @DisplayName("4-stage pruning cascade sequentially reduces tokens to strictly stay < 400")
    fun test4StagePruningCascade() {
        val builder = SystemPromptBuilder(AiPersona.HARDLINE_MILITARISTIC)

        // Create an intentionally heavy state snapshot
        val heavyRecords = listOf(
            NpcActionRecord("USA", "MILITARY_EXERCISE", "KOR", rationale = listOf(RationaleTag.ALLIANCE_DUTY)),
            NpcActionRecord("RUS", "BORDER_MOBILIZATION", "GEO", rationale = listOf(RationaleTag.REGIONAL_STABILITY)),
            NpcActionRecord("CHN", "NAVAL_PATROL", "TWN", rationale = listOf(RationaleTag.TRADE))
        )
        val heavyDossier = DiplomaticDossier(
            actor = "USA",
            counterpart = "CHN",
            formalRelation = 70,
            bhi = 85.0,
            interceptedCable = "극비 감청: 한반도 유사시 미 해군 제7함대 전개 속도 조절 논의 정황 포착."
        )
        val heavyDigest = WorldDigest(turn = 15, records = heavyRecords, dossier = heavyDossier)

        val heavySnapshot = PromptStateSnapshot(
            lastPlayerOrder = "대규모 군사 훈련 및 대북 강경 억제책 전면 가동, 비무장지대 인근 화력 집중 배치 및 전시 작전 통제권 조기 전환 협의 긴급 지시",
            diplomaticRelations = mapOf(
                "USA" to 80, "JPN" to 60, "CHN" to 40, "RUS" to 30, "PRK" to -80,
                "GBR" to 70, "DEU" to 65, "FRA" to 60, "IND" to 55
            ),
            isBlackSwanTriggered = true,
            worldDigest = heavyDigest
        )

        val prompt = builder.buildSystemPrompt(heavySnapshot)
        val tokens = SystemPromptBuilder.estimateTokenCount(prompt)

        assertTrue(tokens <= SystemPromptBuilder.HARD_TOKEN_CEILING, "Pruned prompt must be <= 400 tokens, was $tokens")
        assertTrue(builder.isWithinTokenBudget(prompt))
    }

    @Test
    @DisplayName("Extreme pathological stress input is guaranteed strictly < 400 tokens")
    fun testExtremePathologicalStressTokenCeiling() {
        val builder = SystemPromptBuilder(AiPersona.SATIRICAL_CYNIC)

        // Massive player order (1,000 chars)
        val massiveOrder = "초대형 국정 개혁 지시안: ".repeat(50)
        val massiveDossier = "극비 외교 전문: ".repeat(30)
        val massiveRecords = (1..6).map {
            NpcActionRecord("ACT$it", "ACTION_$it", "TGT$it", rationale = listOf(RationaleTag.NONPROLIF))
        }
        val digest = WorldDigest(turn = 20, records = massiveRecords, dossier = DiplomaticDossier("USA", "RUS", 10, 90.0, interceptedCable = massiveDossier))

        val snapshot = PromptStateSnapshot(
            lastPlayerOrder = massiveOrder,
            diplomaticDossier = massiveDossier,
            diplomaticRelations = (1..10).associate { "NAT$it" to it * 5 },
            isBlackSwanTriggered = true,
            worldDigest = digest
        )

        val prompt = builder.buildSystemPrompt(snapshot)
        val tokens = SystemPromptBuilder.estimateTokenCount(prompt)

        assertTrue(tokens < 400, "Extreme stress input must strictly satisfy < 400 tokens ceiling, got $tokens")
    }
}
