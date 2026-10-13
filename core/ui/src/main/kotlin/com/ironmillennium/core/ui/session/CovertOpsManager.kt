package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.DecisionSlot
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import kotlin.math.max
import kotlin.math.min

/**
 * Multi-month covert operations launched from the intel console: launch validation and billing, monthly
 * progress, and the world-AI covert order each completed operation turns into.
 */
class CovertOpsManager {

    companion object {
        /** Intel console tier (1..5) → world-engine covert action resolved when the operation completes. */
        private val COVERT_TIER_ACTIONS = mapOf(
            1 to ActionKey.HUMINT_RECRUIT,
            2 to ActionKey.DISINFORMATION,
            3 to ActionKey.POLITICAL_INFLUENCE,
            4 to ActionKey.DECEPTION,
            5 to ActionKey.CYBER_INTRUSION
        )

        /** Concurrent covert operation cap (current tech tier, 1..5). */
        fun maxConcurrent(state: SimulationState): Int = state.techTier.coerceIn(1, 5)

        /** World-phase order for a covert [op] against [target]; null if [op] is overt or [target] is the player. */
        fun order(target: NationId, op: ActionKey, player: NationId): CandidateAction? {
            if (!op.isCovert || target == player) return null
            return CandidateAction(key = op, target = target, slot = DecisionSlot.COVERT, isSecret = true)
        }
    }

    private val ops = mutableListOf<ActiveCovertOpItem>()
    private var sequence = 0

    val activeOps: List<ActiveCovertOpItem> get() = ops.toList()

    fun clear() {
        ops.clear()
        sequence = 0
    }

    fun restore(saved: List<ActiveCovertOpItem>) {
        ops.clear()
        ops.addAll(saved)
        sequence = ops.size
    }

    /**
     * Launches a tier [tier] (1..5) operation against [target]: upfront cost now, monthly cost while running.
     * Refused without any state change on an invalid target/tier, a full roster or an empty treasury.
     */
    fun launch(state: SimulationState, playerId: String, target: String, tier: Int): ActionResult {
        val targetId = NationId.entries.firstOrNull { it.name.equals(target.trim(), ignoreCase = true) }
        if (targetId == null || targetId.name == playerId) {
            val valid = NationId.entries.map { it.name }.filter { it != playerId }
            return ActionResult(false, "잘못된 대상국 '$target'. 가능: ${valid.joinToString()}")
        }
        if (tier !in 1..5) return ActionResult(false, "잘못된 작전 등급 '$tier'. 1..5만 가능합니다.")
        val cap = maxConcurrent(state)
        if (ops.size >= cap) return ActionResult(false, "동시 첩보 작전 한도 초과 (${cap}건).")
        val upfrontCost = 100_000_000.0 * tier
        if (state.money < upfrontCost) return ActionResult(false, "국고 부족 (필요 $${(upfrontCost / 1e6).toInt()}M).")

        state.money -= upfrontCost
        val (opType, opNameKo, blowback) = when (tier) {
            1 -> Triple("SIGINT/HUMINT", "감청 및 휴민트 공작", "LOW")
            2 -> Triple("DISINFO", "전략 기만 및 여론전", "MED")
            3 -> Triple("COUP/INFLUENCE", "친한파 포섭 및 영향력 공작", "MED")
            4 -> Triple("FALSE_FLAG", "비정규 위장 침투", "HI")
            else -> Triple("CYBER_ATTACK", "국가 기간 전산망 마비 공격", "CRIT")
        }
        ops.add(
            ActiveCovertOpItem(
                opId = "op_${targetId.name.lowercase()}_t${tier}_T${state.turn}_${sequence++}",
                targetCountry = targetId.name,
                opNameKo = opNameKo,
                opType = opType,
                tier = tier,
                progressPercent = 0,
                remainingMonths = tier * 2,
                monthlyCost = 50_000_000.0 * tier,
                successRate = (50.0 + state.techTier * 5.0 - tier * 6.0).coerceIn(10.0, 95.0),
                detectionRisk = (5.0 + tier * 7.0).coerceIn(5.0, 80.0),
                blowbackSeverity = blowback,
                description = "${targetId.name} 대상 Tier $tier 비밀 안보 공작 착수"
            )
        )
        return ActionResult(true, "${targetId.name} 대상 첩보 작전 착수 (Tier $tier: $opType, 선지급 $${(upfrontCost / 1e6).toInt()}M)")
    }

    /** Bills one month of every running operation; returns the world-phase orders of the operations that completed. */
    fun advanceMonth(state: SimulationState, player: NationId): List<CandidateAction> {
        val completed = mutableListOf<CandidateAction>()
        for (i in ops.indices.reversed()) {
            val op = ops[i]
            val newRemaining = op.remainingMonths - 1
            state.money = max(0.0, state.money - op.monthlyCost)
            if (newRemaining <= 0) {
                ops.removeAt(i)
                state.stability = min(100.0, state.stability + 1.0)
                val target = NationId.entries.firstOrNull { it.name == op.targetCountry }
                val key = COVERT_TIER_ACTIONS[op.tier]
                if (target != null && key != null) order(target, key, player)?.let(completed::add)
            } else {
                val totalMonths = op.tier * 2
                ops[i] = op.copy(
                    remainingMonths = newRemaining,
                    progressPercent = ((totalMonths - newRemaining) * 100) / totalMonths
                )
            }
        }
        return completed
    }
}
