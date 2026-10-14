package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class WorldDigestAssemblerTest {

    @Test
    fun testInformationFirewallFiltersUndetectedSecrets() {
        val records = listOf(
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.USA,
                actionType = "SUSPEND_AID",
                target = NationId.PRK,
                justification = "대북 중유 지원 중단",
                isHistorical = true,
                visibility = Visibility.PUBLIC,
                magnitude = 3,
                rationale = listOf(RationaleTag.NONPROLIF, RationaleTag.HISTORICAL_TREND),
                leaderName = "조지 W. 부시",
                quoteSeed = "[SEED:P2_HAWK]"
            ),
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.JPN,
                actionType = "SECRET_BARGAIN",
                target = NationId.CHN,
                justification = "비밀 이면 합의 체결",
                isHistorical = false,
                visibility = Visibility.SECRET, // UNDETECTED SECRET! Must be dropped!
                magnitude = 3,
                rationale = listOf(RationaleTag.OPPORTUNISM),
                leaderName = "고이즈미",
                quoteSeed = "[SEED:P1_CYNIC]"
            ),
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.CHN,
                actionType = "SIGINT_INTERCEPTED_MEMO",
                target = NationId.PRK,
                justification = "감청된 비공개 외교 메모",
                isHistorical = false,
                visibility = Visibility.INTERCEPTED, // Intercepted secret! Can be included!
                magnitude = 2,
                rationale = listOf(RationaleTag.REGIONAL_STABILITY),
                leaderName = "후진타오",
                quoteSeed = "[SEED:P5_TECHNOCRAT]"
            )
        )

        val digest = WorldDigestAssembler.assemble(
            turn = 34,
            observerNation = NationId.KOR,
            candidateRecords = records,
            globalGravity = 0.85
        )

        assertEquals(GravityBand.HISTORICAL, digest.gravityBand)

        // Verify Information Firewall
        assertEquals(2, digest.records.size)
        val actions = digest.records.map { it.actionType }
        assertTrue(actions.contains("SUSPEND_AID"))
        assertTrue(actions.contains("SIGINT_INTERCEPTED_MEMO"))
        assertFalse(actions.contains("SECRET_BARGAIN"), "미감청된 비밀 이면합의는 WorldDigest에 절대 포함되어서는 안 됨 (정보 방화벽)")
    }

    @Test
    fun testPrioritizationAndTopThreeCap() {
        val manyRecords = (1..10).map { idx ->
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.FRA,
                actionType = "ACTION_$idx",
                target = NationId.DEU,
                justification = "유럽 통합 조치 $idx",
                isHistorical = false,
                visibility = Visibility.PUBLIC,
                magnitude = if (idx == 7) 3 else 1,
                rationale = listOf(RationaleTag.TRADE),
                leaderName = "시라크",
                quoteSeed = "[SEED:P3_DIPLOMAT]"
            )
        }

        val digest = WorldDigestAssembler.assemble(
            turn = 20,
            observerNation = NationId.KOR,
            candidateRecords = manyRecords
        )

        assertEquals(3, digest.records.size, "WorldDigest는 최대 3개 레코드만 유지해야 함")
        assertEquals("ACTION_7", digest.records.first().actionType, "가장 높은 magnitude(3)를 가진 레코드가 1위로 정렬되어야 함")
    }

    @Test
    fun testDiplomaticDossierCreatedOnlyWhenBhiHighAndIntercepted() {
        // High BHI (80.0) but NOT intercepted -> No dossier
        val digestUnintercepted = WorldDigestAssembler.assemble(
            turn = 50,
            observerNation = NationId.KOR,
            candidateRecords = emptyList(),
            alliedBhi = 80.0,
            bhiCounterpart = NationId.CHN,
            isBhiIntercepted = false
        )
        assertNull(digestUnintercepted.dossier, "감청에 성공하지 못한 경우 BHI가 높아도 도시에가 생성되어서는 안 됨")

        // High BHI (80.0) AND intercepted -> Dossier created!
        val digestIntercepted = WorldDigestAssembler.assemble(
            turn = 50,
            observerNation = NationId.KOR,
            candidateRecords = emptyList(),
            alliedBhi = 80.0,
            bhiCounterpart = NationId.CHN,
            isBhiIntercepted = true
        )
        assertNotNull(digestIntercepted.dossier)
        assertEquals(80.0, digestIntercepted.dossier!!.bhi, 1e-6)
    }

    @Test
    fun testCompactPromptFormatting() {
        val digest = WorldDigest(
            turn = 34,
            records = listOf(
                NpcActionRecord(
                    actor = "USA",
                    actionType = "SUSPEND_AID",
                    target = "PRK",
                    visibility = Visibility.PUBLIC,
                    rationale = listOf(RationaleTag.NONPROLIF, RationaleTag.HISTORICAL_TREND)
                ),
                NpcActionRecord(
                    actor = "CHN",
                    actionType = "UN_OPPOSE",
                    target = "PRK",
                    visibility = Visibility.INTERCEPTED,
                    rationale = listOf(RationaleTag.REGIONAL_STABILITY)
                )
            ),
            dossier = null,
            gravityBand = GravityBand.HISTORICAL
        )

        val compact = WorldDigestAssembler.formatCompactSummary(digest)
        assertTrue(compact.startsWith("[WORLD] "))
        assertTrue(compact.contains("USA:SUSPEND_AID>PRK"))
        assertTrue(compact.contains("CHN:UN_OPPOSE>PRK*")) // Intercepted indicator '*'
    }
}
