package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.institution.VoteOutcome
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.ui.model.*

/** Diplomacy matrix, covert-ops board and tech tree states built from the live world state and research manager. */
object WorldScreensPresenter {

    private val TREATY_LABELS = mapOf(
        TreatyType.DEFENSE_PACT to "상호방위조약",
        TreatyType.NON_AGGRESSION_PACT to "불가침조약",
        TreatyType.BASING_RIGHTS to "기지사용협정",
        TreatyType.FTA to "자유무역협정",
        TreatyType.CURRENCY_SWAP to "통화스와프",
        TreatyType.ARMISTICE to "정전협정"
    )

    /** Rows: every other major nation plus North Korea; never the player's own nation. */
    fun presentDiplomacy(
        world: WorldState,
        player: NationId,
        playerNationName: String,
        turn: Int,
        lastUnOutcomes: List<VoteOutcome>
    ): DiplomacyMatrixUiState {
        val counterparts = (NationId.MAJOR_NATIONS + NationId.PRK).filter { it != player }
        val rows = counterparts.map { other ->
            val relation = world.getRelation(player, other)
            val treaties = world.activeTreaties.filter { it.involves(player) && it.involves(other) && !it.isExpired(world.turn) }
            val atWar = world.activeWars.any {
                (player in it.aggressors && other in it.defenders) || (player in it.defenders && other in it.aggressors)
            }
            NationRelationItem(
                nationId = other.name,
                nationNameKo = other.displayName,
                relationScore = relation,
                statusLabel = when {
                    atWar -> "CRISIS"
                    treaties.any { it.type == TreatyType.DEFENSE_PACT } -> "ALLIANCE"
                    relation >= 30.0 -> "FRIENDLY"
                    relation >= -20.0 -> "NEUTRAL"
                    else -> "HOSTILE"
                },
                treaties = treaties.mapNotNull { TREATY_LABELS[it.type] }.distinct(),
                betrayalRisk = ((100.0 - relation) / 2.0).coerceIn(0.0, 100.0),
                threatLevel = when {
                    atWar || relation <= -50.0 -> "CRIT"
                    relation <= -20.0 -> "HI"
                    relation < 20.0 -> "MED"
                    else -> "LOW"
                }
            )
        }
        val resolutions = lastUnOutcomes.map { o ->
            UnResolutionItem(
                resId = o.resolutionId,
                title = o.message,
                status = if (o.passed) "통과 (PASSED)" else "거부 (VETOED)",
                globalCoverage = 100.0 * o.yesVotes / maxOf(1, o.yesVotes + o.noVotes + o.abstainVotes)
            )
        }
        val vetoes = NationId.P5_NATIONS.associate { p5 -> p5.name to lastUnOutcomes.count { p5 in it.vetoedBy } }
        return DiplomacyMatrixUiState(
            playerNationId = player.name,
            playerNationName = playerNationName,
            dateFormatted = TurnClock.dotted(turn),
            relations = rows,
            unResolutions = resolutions,
            p5VetoCount = vetoes
        )
    }

    fun presentCovertOps(
        world: WorldState,
        player: NationId,
        activeOps: List<ActiveCovertOpItem>,
        maxConcurrentOps: Int,
        isSweepActive: Boolean
    ): CovertOpsUiState {
        val intelTier = (world.intelTiers[player] ?: 1).coerceIn(1, 5)
        val cap = CovertOpsEngine.getNetworkCap(intelTier)
        val networks = world.intelNetworks.filterKeys { it.first == player }
            .map { (pair, strength) ->
                IntelNetworkItem(
                    targetCountry = pair.second.name,
                    networkStrength = strength,
                    maxStrength = cap,
                    statusLabel = when {
                        strength >= cap -> "MAX"
                        strength >= cap * 0.66 -> "HI"
                        strength >= cap * 0.33 -> "MED"
                        else -> "LOW"
                    }
                )
            }
            .sortedByDescending { it.networkStrength }
        return CovertOpsUiState(
            playerNationId = player.name,
            intelTier = intelTier,
            maxConcurrentOps = maxConcurrentOps,
            counterIntelLevel = 2.0 + 0.5 * intelTier,
            isSweepActive = isSweepActive,
            activeOps = activeOps,
            networks = networks
        )
    }

    fun presentTechTree(
        research: ResearchManager,
        turn: Int,
        currentTier: Int,
        isCrashProgramActive: Boolean
    ): TechTreeUiState {
        val activeProjectsDisplay = research.activeProjects.values.map { p ->
            val node = research.projectNode(p.techId)
            ActiveResearchDisplayItem(
                techId = p.techId,
                techNameKo = node?.nameKo ?: p.techId,
                discipline = node?.discipline?.name ?: "TECH",
                progressPercent = research.getProgressPercent(p.techId),
                remainingMonths = node?.let { (it.baseDurationMonths - p.progressMonths.toInt()).coerceAtLeast(1) } ?: 1,
                monthlyCost = node?.let { it.costMoneyUsd.toDouble() / it.baseDurationMonths } ?: 0.0,
                isAccelerated = p.isAccelerated
            )
        }
        val nodesByDisc = TechCatalog.ALL_NODES.values.groupBy { it.discipline.name }.mapValues { (_, nodes) ->
            nodes.map { node ->
                val status = when {
                    research.completedTechs.contains(node.id) -> TechNodeStatus.RESEARCHED
                    research.activeProjects.containsKey(node.id) -> TechNodeStatus.IN_PROGRESS
                    research.tree.canResearch(node.id, research.completedTechs) -> TechNodeStatus.AVAILABLE
                    else -> TechNodeStatus.LOCKED
                }
                TechNodeDisplayItem(
                    nodeId = node.id,
                    discipline = node.discipline.name,
                    tier = node.tier.level,
                    nameKo = node.nameKo,
                    status = status,
                    baseDurationMonths = node.baseDurationMonths,
                    costMoneyUsd = node.costMoneyUsd,
                    prerequisites = node.prerequisites
                )
            }
        }
        return TechTreeUiState(
            currentTier = currentTier,
            activeSlotsCount = research.activeProjects.size,
            maxSlotsAvailable = research.getMaxSlots(turn, 1),
            isCrashProgramActive = isCrashProgramActive,
            activeProjects = activeProjectsDisplay,
            nodesByDiscipline = nodesByDisc,
            totalResearchedCount = research.completedTechs.size,
            totalNodeCount = TechCatalog.ALL_NODES.size,
            repeatables = Discipline.values()
                .filter { research.repeatableLevel(it) > 0 || research.isRepeatableUnlocked(it, turn) }
                .map { d ->
                    val next = research.nextRepeatableNode(d)
                    RepeatableResearchDisplayItem(
                        techId = next.id,
                        discipline = d.name,
                        level = research.repeatableLevel(d),
                        isInProgress = research.activeProjects.containsKey(next.id),
                        nextCostMoneyUsd = next.costMoneyUsd,
                        nextDurationMonths = next.baseDurationMonths
                    )
                }
        )
    }
}
