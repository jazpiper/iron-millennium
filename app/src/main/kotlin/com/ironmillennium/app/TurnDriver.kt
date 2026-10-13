package com.ironmillennium.app

import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.session.GameSessionController

/** Why an `auto` run ended. */
enum class AutoStopReason { COMPLETED, PENDING_CRISIS, RESOURCE_DEFICIT, DEFCON_CHANGED, GAME_OVER }

data class AutoRunResult(
    val requested: Int,
    val allowed: Int,
    val turnsAdvanced: Int,
    val stopReason: AutoStopReason,
    val defconBefore: Int,
    val defconAfter: Int
)

sealed interface NextResult {
    data class Advanced(val snapshot: TurnSnapshot) : NextResult
    data object BlockedByCrisis : NextResult
    data object GameOver : NextResult
}

/**
 * The single turn-advance path shared by `n`, `auto N` and the headless playthrough.
 * Interactive advances never resolve a crisis for the player; only [playthrough] auto-resolves.
 */
class TurnDriver(private val controller: GameSessionController, private val debug: Boolean = false) {

    companion object {
        const val AUTO_CAP = 3

        /** Stop rule evaluated after each `auto` step; null = keep going. */
        fun stopReasonAfterStep(gameOver: Boolean, crisisPending: Boolean, deficit: Boolean, defconBefore: Int, defconAfter: Int): AutoStopReason? =
            when {
                gameOver -> AutoStopReason.GAME_OVER
                defconAfter != defconBefore -> AutoStopReason.DEFCON_CHANGED
                deficit -> AutoStopReason.RESOURCE_DEFICIT
                crisisPending -> AutoStopReason.PENDING_CRISIS
                else -> null
            }
    }

    fun hasPendingCrisis(): Boolean = controller.crisisState.value?.let { !it.isResolved } ?: false

    /** Any dashboard gauge below its reserve threshold, or an unmet oil/steel demand in the last engine step. */
    fun hasResourceDeficit(): Boolean {
        if (controller.dashboardState.value.resources.any { it.isDeficit }) return true
        val last = controller.engine.history.lastOrNull() ?: return false
        return last.oilDeficitRatio > 0.0 || last.steelDeficitRatio > 0.0
    }

    fun maxAutoTurns(): Int = if (debug) Int.MAX_VALUE else AUTO_CAP

    /** One turn; refused while a crisis awaits the player's decision. */
    fun next(): NextResult {
        if (controller.sessionState.value.isGameOver) return NextResult.GameOver
        if (hasPendingCrisis()) return NextResult.BlockedByCrisis
        return NextResult.Advanced(controller.advanceTurn())
    }

    /**
     * Up to [requested] turns (capped at [AUTO_CAP] unless debug). Never resolves crises: stops before a pending
     * crisis, and after any turn that ends with a resource deficit or a DEFCON change.
     */
    fun auto(requested: Int): AutoRunResult {
        val allowed = requested.coerceAtMost(maxAutoTurns())
        val startDefcon = controller.calculateDefcon()
        var advanced = 0
        var reason = AutoStopReason.COMPLETED
        withAudioSuppressed {
            if (controller.sessionState.value.isGameOver) {
                reason = AutoStopReason.GAME_OVER
                return@withAudioSuppressed
            }
            if (hasPendingCrisis()) {
                reason = AutoStopReason.PENDING_CRISIS
                return@withAudioSuppressed
            }
            while (advanced < allowed) {
                val before = controller.calculateDefcon()
                controller.advanceTurn()
                advanced++
                val stop = stopReasonAfterStep(
                    gameOver = controller.sessionState.value.isGameOver,
                    crisisPending = hasPendingCrisis(),
                    deficit = hasResourceDeficit(),
                    defconBefore = before,
                    defconAfter = controller.calculateDefcon()
                )
                if (stop != null) {
                    reason = stop
                    break
                }
            }
        }
        return AutoRunResult(requested, allowed, advanced, reason, startDefcon, controller.calculateDefcon())
    }

    /**
     * Headless campaign of up to [maxTurns] turns: signs every briefing, auto-resolves crises, issues a yearly
     * directive and starts an affordable national project; [onTurn] sees every completed turn. Only a run asked for
     * more than a campaign's turns continues past the T120 scorecard into the extended reign; a collapse ends it.
     */
    fun playthrough(maxTurns: Int, onTurn: (index: Int, snapshot: TurnSnapshot) -> Unit = { _, _ -> }): Int {
        var played = 0
        val extend = maxTurns > GameSessionController.CAMPAIGN_TURNS
        withAudioSuppressed {
            for (t in 1..maxTurns) {
                if (extend && controller.sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) controller.continueCampaign()
                if (controller.sessionState.value.isGameOver) break
                controller.signBriefing()
                autoResolveCrisis()
                if (t % 12 == 1) {
                    controller.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")
                    controller.getAvailableProjects()
                        .firstOrNull { it.monthlyCost * 12.0 <= controller.engine.state.money }
                        ?.let { controller.startProject(it.id) }
                }
                val snapshot = controller.advanceTurn()
                played++
                onTurn(t, snapshot)
            }
        }
        return played
    }

    /**
     * Resolves a pending crisis with its first affordable choice, else the one with the least negative money delta.
     * The modal's affordability flag can be stale, so the controller's live check decides; returns the applied id or null.
     */
    fun autoResolveCrisis(): String? {
        val modal = controller.crisisState.value?.takeIf { !it.isResolved } ?: return null
        val (flagged, rest) = modal.choices.partition { it.isAffordable }
        val order = flagged + rest.sortedByDescending { (it.rawModifiers["money_delta"] as? Number)?.toDouble() ?: 0.0 }
        return order.firstOrNull { controller.selectCrisisChoice(it.choiceId) }?.choiceId
    }

    private inline fun withAudioSuppressed(block: () -> Unit) {
        val audio = controller.audioService
        val previous = audio.suppressPlayback
        audio.suppressPlayback = true
        try {
            block()
        } finally {
            audio.suppressPlayback = previous
        }
    }
}
