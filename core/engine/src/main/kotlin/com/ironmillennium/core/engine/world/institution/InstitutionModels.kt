package com.ironmillennium.core.engine.world.institution

import com.ironmillennium.core.engine.world.NationId

enum class ResolutionType {
    SANCTIONS_TARGETED,
    SANCTIONS_COMPREHENSIVE,
    SANCTIONS_RESOLUTION,
    USE_OF_FORCE_AUTHORIZATION,
    PEACEKEEPING_MISSION,
    CONDEMNATION
}

enum class VoteChoice {
    YES,
    NO,
    ABSTAIN
}

data class UnResolution(
    val id: String,
    val title: String = "",
    val type: ResolutionType = ResolutionType.SANCTIONS_RESOLUTION,
    val sponsor: NationId,
    val target: NationId?,
    val turnIntroduced: Int = 1,
    val description: String = title
)

data class VoteOutcome(
    val resolutionId: String,
    val resolutionType: ResolutionType,
    val sponsor: NationId,
    val target: NationId?,
    val passed: Boolean,
    val yesVotes: Int,
    val noVotes: Int,
    val abstainVotes: Int,
    val vetoedBy: List<NationId>,
    val p5Votes: Map<NationId, VoteChoice>,
    val e10YesVotes: Int,
    val message: String
)
