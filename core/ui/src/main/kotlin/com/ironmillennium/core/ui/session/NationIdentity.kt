package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.nation.NationDefinition
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.MinisterProfileState
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter

/** Nation presentation identity: seal, theater and cabinet derived from the nation definition, not KOR constants. */
data class NationIdentity(
    val sealLabel: String,
    val theaterLabel: String,
    val ministers: Map<String, MinisterProfileState>,
    /** False when the KOR display-fallback cabinet stands in for a nation without its own (never persisted). */
    val persistCabinet: Boolean
) {
    companion object {
        private const val DEFAULT_THEATER = "동아시아"

        val DEFAULT = NationIdentity("대한민국 (KOR)", DEFAULT_THEATER, CommandConsolePresenter.DEFAULT_MINISTERS, true)

        fun loadDefinition(iso: String): NationDefinition? =
            runCatching { NationStateFactory.loadNationDefinition(iso) }.getOrNull()

        fun of(iso: String, nationName: String, def: NationDefinition?): NationIdentity {
            val ownCabinet = def?.cabinet.orEmpty()
            val ministers = if (ownCabinet.isNotEmpty()) {
                ownCabinet.associate { c ->
                    c.ministryKey to MinisterProfileState(
                        ministryKey = c.ministryKey,
                        ministryTitle = c.ministryTitle,
                        ministerName = c.ministerName,
                        quote = c.quote,
                        loyalty = c.loyalty,
                        stance = c.stance,
                        personaSeed = c.personaSeed
                    )
                }
            } else {
                CommandConsolePresenter.DEFAULT_MINISTERS
            }
            return NationIdentity(
                sealLabel = "${def?.name?.takeIf { it.isNotBlank() } ?: nationName} ($iso)",
                theaterLabel = NationId.fromString(iso)?.region?.displayName ?: DEFAULT_THEATER,
                ministers = ministers,
                persistCabinet = ownCabinet.isNotEmpty() || iso == "KOR"
            )
        }
    }
}
