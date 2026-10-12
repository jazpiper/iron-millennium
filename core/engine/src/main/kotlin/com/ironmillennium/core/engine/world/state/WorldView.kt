package com.ironmillennium.core.engine.world.state

import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.Region
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.WarState
import com.ironmillennium.core.engine.world.intel.IntelField
import com.ironmillennium.core.engine.world.intel.KnowledgeLevel

/**
 * Nation-specific perception snapshot under Fog of War generated during Phase 6a.
 */
data class WorldView(
    val observer: NationId,
    val turn: Int,
    val perceivedRelations: Map<NationId, Double>,
    val perceivedMilitaryStrength: Map<NationId, Double>,
    val knowledgeLevels: Map<NationId, Map<IntelField, KnowledgeLevel>>,
    val activeTreaties: List<Treaty>,
    val globalGravity: Double,
    val regionalGravity: Map<Region, Double>,
    val activeWars: List<WarState> = emptyList(),
    val flags: Set<String> = emptySet()
) {
    fun getRelation(other: NationId): Double = perceivedRelations[other] ?: 0.0
    fun getMilitaryStrength(other: NationId): Double = perceivedMilitaryStrength[other] ?: 500.0
    fun getKnowledgeLevel(other: NationId, field: IntelField): KnowledgeLevel =
        knowledgeLevels[other]?.get(field) ?: KnowledgeLevel.K0
    fun hasFlag(flag: String): Boolean = flags.contains(flag)
}
