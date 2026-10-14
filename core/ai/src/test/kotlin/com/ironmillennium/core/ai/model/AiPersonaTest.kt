package com.ironmillennium.core.ai.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class AiPersonaTest {

    @Test
    @DisplayName("AiPersona.fromSeedTag resolves bracketless, prefixed, and enum names flexibly")
    fun testFromSeedTagResilience() {
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("[SEED:P2_HAWK]"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("SEED:P2_HAWK"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("P2_HAWK"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("HARDLINE_MILITARISTIC"))
        assertEquals(AiPersona.TECHNOCRATIC, AiPersona.fromSeedTag("[SEED:P5_TECHNOCRAT]"))
        assertEquals(AiPersona.TECHNOCRATIC, AiPersona.fromSeedTag("P5_TECHNOCRAT"))
        assertEquals(AiPersona.SATIRICAL_CYNIC, AiPersona.fromSeedTag(null))
        assertEquals(AiPersona.SATIRICAL_CYNIC, AiPersona.fromSeedTag("non_existent_seed"))
    }
}
