package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.ResolutionType
import com.ironmillennium.core.engine.world.institution.UnResolution
import com.ironmillennium.core.engine.world.institution.VoteChoice
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class InstitutionVotingTest {

    @Test
    fun testP5IndividualVetoDefeatsResolution() {
        val resolution = UnResolution(
            id = "RES_SANCTION_PRK",
            sponsor = NationId.USA,
            target = NationId.PRK,
            type = ResolutionType.SANCTIONS_COMPREHENSIVE,
            turnIntroduced = 82
        )

        val relations = mutableMapOf<Pair<NationId, NationId>, Double>(
            (NationId.USA to NationId.CHN) to 30.0,
            (NationId.USA to NationId.RUS) to 20.0,
            (NationId.USA to NationId.GBR) to 85.0,
            (NationId.USA to NationId.FRA) to 60.0,
            (NationId.USA to NationId.IND) to 50.0,
            (NationId.USA to NationId.BRA) to 45.0,
            // China is close ally of PRK (R >= 50) -> China will VETO!
            (NationId.CHN to NationId.PRK) to 60.0,
            (NationId.RUS to NationId.PRK) to 40.0
        )

        val outcome = InstitutionVoting.voteUnsc(resolution, turn = 82, relations = relations)
        assertFalse(outcome.passed, "중국의 거부권(Veto)으로 인해 결의안은 부결되어야 함")
        assertTrue(outcome.vetoedBy.contains(NationId.CHN), "중국이 거부권 행사국에 포함되어야 함")
        assertEquals(VoteChoice.NO, outcome.p5Votes[NationId.CHN])
    }

    @Test
    fun testSanctionsPassWhenNoP5MemberProtectsTheTarget() {
        val resolution = UnResolution(
            id = "RES_SANCTIONS_BORDER",
            sponsor = NationId.USA,
            target = NationId.PRK,
            type = ResolutionType.SANCTIONS_COMPREHENSIVE
        )
        val relations = mapOf(
            (NationId.USA to NationId.GBR) to 90.0,
            (NationId.USA to NationId.FRA) to 80.0,
            (NationId.USA to NationId.RUS) to 50.0,
            (NationId.USA to NationId.IND) to 60.0,
            (NationId.USA to NationId.BRA) to 60.0,
            (NationId.CHN to NationId.PRK) to -30.0
        )
        val outcome = InstitutionVoting.voteUnsc(resolution, turn = 40, relations = relations)
        assertTrue(outcome.vetoedBy.isEmpty(), "No P5 member should veto when the target is hostile to all of them")
        assertTrue(outcome.passed, "Resolution must pass with no vetoes and >= 9 yes votes")
    }

    @Test
    fun testP5VetoWhenTargetIsSelf() {
        val resolution = UnResolution(
            id = "RES_CONDEMN_RUSSIA",
            sponsor = NationId.GBR,
            target = NationId.RUS,
            type = ResolutionType.CONDEMNATION,
            turnIntroduced = 104
        )

        val relations = mapOf(
            (NationId.GBR to NationId.IND) to 40.0,
            (NationId.GBR to NationId.BRA) to 40.0
        )

        val outcome = InstitutionVoting.voteUnsc(resolution, turn = 104, relations = relations)
        assertFalse(outcome.passed)
        assertTrue(outcome.vetoedBy.contains(NationId.RUS), "러시아는 자국 대상 결의안에 무조건 거부권을 행사해야 함")
    }

    @Test
    fun testE10VotingAndSuccessfulResolutionPassage() {
        val resolution = UnResolution(
            id = "RES_COUNTER_TERROR_AFG",
            sponsor = NationId.USA,
            target = null,
            type = ResolutionType.USE_OF_FORCE_AUTHORIZATION,
            turnIntroduced = 22
        )

        // Post-9/11 high international consensus
        val relations = mutableMapOf<Pair<NationId, NationId>, Double>(
            (NationId.USA to NationId.IND) to 65.0,
            (NationId.USA to NationId.BRA) to 60.0,
            (NationId.USA to NationId.GBR) to 85.0,
            (NationId.USA to NationId.FRA) to 70.0,
            (NationId.USA to NationId.DEU) to 70.0,
            (NationId.USA to NationId.RUS) to 55.0,
            (NationId.USA to NationId.CHN) to 45.0
        )

        val outcome = InstitutionVoting.voteUnsc(resolution, turn = 22, relations = relations)
        assertTrue(outcome.e10YesVotes >= 8, "글로벌 사우스와의 우호적 관계 하에서 E10 찬성표는 8표 이상이어야 함: ${outcome.e10YesVotes}")
        assertTrue(outcome.passed, "거부권 없이 찬성 9표 이상 획득 시 안보리 결의안은 채택되어야 함")
        assertTrue(outcome.vetoedBy.isEmpty())
    }

    @Test
    fun testSanctionsEconomicImpactFormula() {
        // Targeted sanctions without UN resolution
        val targetedShock = InstitutionVoting.calculateSanctionsImpact(
            target = NationId.PRK,
            sanctioners = setOf(NationId.USA, NationId.JPN),
            unscResolutionPassed = false,
            isComprehensive = false
        )
        assertTrue(targetedShock in -0.00015..0.0)

        // Comprehensive sanctions with UN resolution (+0.30 coverage boost)
        val compShock = InstitutionVoting.calculateSanctionsImpact(
            target = NationId.PRK,
            sanctioners = setOf(NationId.USA, NationId.JPN, NationId.GBR, NationId.FRA, NationId.DEU),
            unscResolutionPassed = true,
            isComprehensive = true
        )
        // coverage = 0.5 + 0.3 = 0.8 -> shock = -0.0015 * 0.8 = -0.0012
        assertTrue(compShock <= -0.0010, "UN 결의 통과 포괄 제재는 심각한 경제 충격을 주어야 함: $compShock")
    }
}
