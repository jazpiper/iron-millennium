package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.engine.world.DiplomaticDossier
import com.ironmillennium.core.engine.world.NpcActionRecord
import com.ironmillennium.core.engine.world.Visibility
import com.ironmillennium.core.engine.world.WorldDigest

/** The engine digest as seen by core/ai. This file is the only core/ai code that names engine world types. */
typealias EngineWorldDigest = WorldDigest

/** Render-ready, information-firewalled view of the engine digest. */
data class PromptWorld(
    val records: List<String>,
    val dossier: String? = null,
    val gravityTag: String? = null
)

object WorldDigestMapper {

    private const val BHI_CRITICAL = 75.0

    fun toPromptWorld(digest: EngineWorldDigest): PromptWorld = PromptWorld(
        records = digest.records.filter { it.visibility != Visibility.SECRET }.map(::renderRecord),
        dossier = digest.dossier?.let(::renderDossier),
        gravityTag = "[GRAVITY:${digest.gravityBand.name}]"
    )

    /** `ACTOR:ACTION[*]>TARGET(detail)`; `*` marks an intercepted covert action. */
    private fun renderRecord(record: NpcActionRecord): String {
        val intercepted = if (record.visibility == Visibility.INTERCEPTED) "*" else ""
        val target = record.target?.takeIf { it.isNotBlank() }?.let { ">$it" } ?: ""
        val detail = when {
            record.actionType.contains("LEADER_CHANGE") && record.leader.isNotBlank() -> "(${record.leader})"
            record.rationale.isNotEmpty() -> "(${record.rationale.take(2).joinToString(",")})"
            record.justification.isNotBlank() -> "(${record.justification.take(12)})"
            else -> ""
        }
        return "${record.actor}:${record.actionType}$intercepted$target$detail"
    }

    /** `[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB` */
    private fun renderDossier(dossier: DiplomaticDossier): String {
        val level = if (dossier.bhi > BHI_CRITICAL) "CRIT" else "WARN"
        return "[DOSSIER] ${dossier.actor}→${dossier.counterpart} Rel${dossier.formalRelation.signed()}" +
            " BHI${Math.round(dossier.bhi)} $level Conf${dossier.confidence}"
    }
}
