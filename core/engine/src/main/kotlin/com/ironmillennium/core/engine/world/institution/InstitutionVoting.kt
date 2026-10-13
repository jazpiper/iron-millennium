package com.ironmillennium.core.engine.world.institution

import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfile
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.StrategicGoal
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * UN Security Council (15-seat) and General Assembly voting simulator.
 * Formulated in docs/WORLD_AI_DIPLOMACY_INTEL.md §5.6.
 */
object InstitutionVoting {

    private fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x))

    /**
     * Tally E10 (10 elected non-permanent members) block voting:
     * E10_yes = round(10 * sigma((R_bar_{sponsor, global_south} - 10.0) / 20.0))
     * where R_bar is average relations between sponsor and IND/BRA.
     */
    fun calculateE10YesVotes(
        sponsor: NationId,
        relations: Map<Pair<NationId, NationId>, Double>
    ): Int {
        val rInd = relations[sponsor to NationId.IND] ?: relations[NationId.IND to sponsor] ?: 0.0
        val rBra = relations[sponsor to NationId.BRA] ?: relations[NationId.BRA to sponsor] ?: 0.0
        val rBar = (rInd + rBra) / 2.0
        val sigInput = (rBar - 10.0) / 20.0
        val count = (10.0 * sigmoid(sigInput)).roundToInt()
        return count.coerceIn(0, 10)
    }

    /**
     * Evaluates a P5 nation's vote on a resolution; [leader] defaults to the historical schedule (extended turns pass the ruler).
     */
    fun evaluateP5Vote(
        p5: NationId,
        resolution: UnResolution,
        turn: Int,
        relations: Map<Pair<NationId, NationId>, Double>,
        leader: LeaderProfile = LeaderProfileCatalog.getProfile(p5, turn)
    ): VoteChoice {
        val target = resolution.target

        // 0. A sponsor never vetoes its own resolution
        if (p5 == resolution.sponsor) return VoteChoice.YES

        // 1. Target is self -> Veto (NO)
        if (target == p5) return VoteChoice.NO

        // 2. Target is a close ally (R >= 50) -> Veto (NO)
        if (target != null) {
            val rTarget = relations[p5 to target] ?: relations[target to p5] ?: 0.0
            if (rTarget >= 50.0) return VoteChoice.NO
        }

        // 3. Contradicts top strategic goal
        val topGoal = leader.goals.firstOrNull()
        if (topGoal != null) {
            if (resolution.type == ResolutionType.USE_OF_FORCE_AUTHORIZATION && topGoal == StrategicGoal.AVOID_WAR) {
                return VoteChoice.NO
            }
            if (target == NationId.TWN && topGoal == StrategicGoal.TAIWAN_DETERRENCE && resolution.type == ResolutionType.CONDEMNATION) {
                return VoteChoice.NO
            }
            if (target == NationId.IRQ && p5 in setOf(NationId.FRA, NationId.RUS) && turn in 37..41 && resolution.type == ResolutionType.USE_OF_FORCE_AUTHORIZATION) {
                return VoteChoice.NO // Historical Iraq war opposition
            }
        }

        // 4. Utility scoring on resolution
        val rSponsor = relations[p5 to resolution.sponsor] ?: relations[resolution.sponsor to p5] ?: 0.0
        val uYes = 0.50 + 0.40 * (rSponsor / 100.0) + (leader.personality.multilateralism * 0.30)
        val uNo = 0.50 - 0.40 * (rSponsor / 100.0)

        return when {
            kotlin.math.abs(uYes - uNo) < 0.20 -> VoteChoice.ABSTAIN
            uYes >= uNo -> VoteChoice.YES
            else -> VoteChoice.NO
        }
    }

    /**
     * Conducts a full UNSC vote on an introduced resolution.
     * Passes iff Total YES >= 9 AND P5 Vetoes == 0.
     * [p5Overrides] replaces the AI vote of a P5 member (the player's own choice when it holds a permanent seat).
     */
    fun voteUnsc(
        resolution: UnResolution,
        turn: Int,
        relations: Map<Pair<NationId, NationId>, Double>,
        p5Overrides: Map<NationId, VoteChoice> = emptyMap(),
        leaders: Map<NationId, LeaderProfile> = emptyMap()
    ): VoteOutcome {
        val e10Yes = calculateE10YesVotes(resolution.sponsor, relations)
        val e10No = 10 - e10Yes

        val p5Votes = mutableMapOf<NationId, VoteChoice>()
        val vetoes = mutableListOf<NationId>()
        var p5Yes = 0
        var p5No = 0
        var p5Abstain = 0

        for (p5 in NationId.P5_NATIONS) {
            val choice = p5Overrides[p5]
                ?: evaluateP5Vote(p5, resolution, turn, relations, leaders[p5] ?: LeaderProfileCatalog.getProfile(p5, turn))
            p5Votes[p5] = choice
            when (choice) {
                VoteChoice.YES -> p5Yes++
                VoteChoice.NO -> {
                    p5No++
                    vetoes.add(p5) // Permanent member NO is a veto
                }
                VoteChoice.ABSTAIN -> p5Abstain++
            }
        }

        val totalYes = e10Yes + p5Yes
        val totalNo = e10No + p5No
        val totalAbstain = p5Abstain

        val passed = (totalYes >= 9) && (vetoes.isEmpty())

        val msg = if (passed) {
            "UN 안보리 결의안 채택 (찬성 $totalYes, 반대 $totalNo, 기권 $totalAbstain)"
        } else if (vetoes.isNotEmpty()) {
            "UN 안보리 결의안 부결 (거부권 행사국: ${vetoes.joinToString { it.name }})"
        } else {
            "UN 안보리 결의안 부결 (의결 정족수 9표 미달: 찬성 $totalYes, 반대 $totalNo)"
        }

        return VoteOutcome(
            resolutionId = resolution.id,
            resolutionType = resolution.type,
            sponsor = resolution.sponsor,
            target = resolution.target,
            passed = passed,
            yesVotes = totalYes,
            noVotes = totalNo,
            abstainVotes = totalAbstain,
            vetoedBy = vetoes,
            p5Votes = p5Votes,
            e10YesVotes = e10Yes,
            message = msg
        )
    }

    /**
     * Conducts a non-binding UN General Assembly vote across all 10 major nations.
     * Each member votes YES if bilateral relation with sponsor > 0.
     */
    fun voteUnga(
        resolution: UnResolution,
        relations: Map<Pair<NationId, NationId>, Double>
    ): Pair<Boolean, Map<NationId, VoteChoice>> {
        val votes = mutableMapOf<NationId, VoteChoice>()
        var yesCount = 0

        for (nation in NationId.MAJOR_NATIONS) {
            if (nation == resolution.sponsor) {
                votes[nation] = VoteChoice.YES
                yesCount++
                continue
            }
            val r = relations[nation to resolution.sponsor] ?: relations[resolution.sponsor to nation] ?: 0.0
            if (r > 0.0) {
                votes[nation] = VoteChoice.YES
                yesCount++
            } else if (r < -20.0) {
                votes[nation] = VoteChoice.NO
            } else {
                votes[nation] = VoteChoice.ABSTAIN
            }
        }

        val passed = (yesCount >= (NationId.MAJOR_NATIONS.size / 2 + 1))
        return passed to votes
    }

    /**
     * Computes trade coverage of multilateral sanctions and resultant GDP growth penalty.
     */
    fun calculateSanctionsImpact(
        target: NationId,
        sanctioners: Set<NationId>,
        unscResolutionPassed: Boolean,
        isComprehensive: Boolean
    ): Double {
        val unscBonus = if (unscResolutionPassed) 0.30 else 0.0
        val baseCoverage = (sanctioners.size.toDouble() / 10.0)
        val coverage = (baseCoverage + unscBonus).coerceIn(0.0, 1.0)

        // Target Monthly GDP Growth Penalty
        return if (isComprehensive) {
            -0.0015 * coverage
        } else {
            -0.0003 * coverage
        }
    }
}
