package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class GameDataOverrideTest {

    @AfterEach
    fun tearDown() {
        GameData.root = null
    }

    @Test
    fun testDefaultBehaviorWhenRootIsNull() {
        GameData.root = null
        val defaultDir = NationStateFactory.resolveNationsDir()
        assertTrue(defaultDir.exists() && File(defaultDir, "index.json").exists())
        assertTrue(LeaderSuccession.RULES.isNotEmpty())
    }

    @Test
    fun testOverrideDirectsToCustomDirectory(@TempDir tempDir: File) {
        val nationsDir = File(tempDir, "nations").apply { mkdirs() }
        val indexFile = File(nationsDir, "index.json")
        indexFile.writeText("""{"version":"1.0.0","nations":[]}""", Charsets.UTF_8)

        val leadersDir = File(tempDir, "leaders").apply { mkdirs() }
        val successionFile = File(leadersDir, "succession.json")
        successionFile.writeText(
            """
            {
              "nations": {
                "KOR": {
                  "system": "PRESIDENTIAL",
                  "names": ["CustomLeader"],
                  "termMonths": 60,
                  "termJitterMonths": 0,
                  "maxTerms": 1,
                  "firstElectionTurn": 121,
                  "ideologyMin": 0.5,
                  "ideologyMax": 0.5,
                  "ideologyDrift": 0.1,
                  "goals": []
                }
              }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )

        GameData.root = tempDir

        val resolved = NationStateFactory.resolveNationsDir()
        assertEquals(nationsDir.canonicalPath, resolved.canonicalPath)

        val rules = LeaderSuccession.RULES
        assertTrue(rules.containsKey(NationId.KOR))
        assertEquals(listOf("CustomLeader"), rules[NationId.KOR]?.names)
    }
}
