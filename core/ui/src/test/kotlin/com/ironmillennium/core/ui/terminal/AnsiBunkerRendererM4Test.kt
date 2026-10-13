package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.RepeatableResearch
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import com.ironmillennium.core.ui.model.ActiveResearchDisplayItem
import com.ironmillennium.core.ui.model.CovertOpsUiState
import com.ironmillennium.core.ui.model.DiplomacyMatrixUiState
import com.ironmillennium.core.ui.model.IntelNetworkItem
import com.ironmillennium.core.ui.model.NationRelationItem
import com.ironmillennium.core.ui.model.TechNodeDisplayItem
import com.ironmillennium.core.ui.model.TechNodeStatus
import com.ironmillennium.core.ui.model.TechTreeUiState
import com.ironmillennium.core.ui.model.UnResolutionItem
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.wireframe.WorldScreensPresenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AnsiBunkerRendererM4Test {

    private fun stripAnsi(text: String): String {
        return text.replace(Regex("\u001B\\[[;\\d]*m"), "")
    }

    private fun calculateVisualWidth(line: String): Int {
        var w = 0
        for (ch in line) {
            val code = ch.code
            val isWide = (code in 0x1100..0x11FF || code in 0x2E80..0x9FFF ||
                code in 0xAC00..0xD7AF || code in 0xF900..0xFAFF ||
                code in 0xFE30..0xFE4F)
            w += if (isWide) 2 else 1
        }
        return w
    }

    @Test
    fun testFitWidthCalculations() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)

        // ASCII truncation and padding
        assertEquals("USA ", renderer.fitWidth("USA", 4))
        assertEquals("ABCD", renderer.fitWidth("ABCDEFG", 4))

        // CJK characters (2 visual columns each)
        // "대한민국" is 8 visual columns
        assertEquals("대한", renderer.fitWidth("대한민국", 4))
        assertEquals("대한민국", renderer.fitWidth("대한민국", 8))
        assertEquals("대한민국  ", renderer.fitWidth("대한민국", 10))

        // Mixed ASCII + CJK
        val mixed = renderer.fitWidth("KOR한국", 6) // KOR (3) + 한 (2) = 5, 국 would exceed 6 -> "KOR한 "
        assertEquals(6, calculateVisualWidth(mixed))
    }

    @Test
    fun testRenderDiplomacyMatrixLayoutAndContent() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = true)

        val relations = listOf(
            NationRelationItem("USA", "미국", 75.0, "ALLIANCE", listOf("상호방위조약", "한미연합사"), 12.0, "LOW"),
            NationRelationItem("JPN", "일본", 30.0, "FRIENDLY", listOf("정보공유약정"), 25.0, "MED"),
            NationRelationItem("CHN", "중국", -10.0, "NEUTRAL", listOf("전략적협력"), 45.0, "MED"),
            NationRelationItem("RUS", "러시아", -20.0, "NEUTRAL", listOf("경협협정"), 35.0, "MED"),
            NationRelationItem("DEU", "독일", 60.0, "FRIENDLY", listOf("기술협력"), 10.0, "LOW"),
            NationRelationItem("GBR", "영국", 70.0, "FRIENDLY", listOf("안보공조"), 11.0, "LOW"),
            NationRelationItem("FRA", "프랑스", 55.0, "FRIENDLY", listOf("문화방산협력"), 15.0, "LOW"),
            NationRelationItem("IND", "인도", 40.0, "NEUTRAL", listOf("경제협정"), 20.0, "MED"),
            NationRelationItem("BRA", "브라질", 30.0, "NEUTRAL", listOf("자원수급"), 18.0, "LOW"),
            NationRelationItem("PRK", "북한", -70.0, "HOSTILE", listOf("정전협정"), 88.0, "CRIT")
        )

        val unRes = listOf(
            UnResolutionItem("UNSC Res. 1718", "대북 제재 결의", "통과", 82.0)
        )

        val p5Vetoes = mapOf("USA" to 0, "RUS" to 1, "CHN" to 0, "GBR" to 0, "FRA" to 0)

        val state = DiplomacyMatrixUiState(
            playerNationId = "KOR",
            playerNationName = "대한민국",
            dateFormatted = "2000.01",
            relations = relations,
            unResolutions = unRes,
            p5VetoCount = p5Vetoes
        )

        val rendered = renderer.renderDiplomacyMatrix(state)
        val clean = stripAnsi(rendered)

        assertTrue(clean.contains("GLOBAL DIPLOMACY"))
        assertTrue(clean.contains("UN 안보리 및 국제기구 제재 결의안 현황"))
        assertTrue(clean.contains("UNSC Res. 1718"))
        assertTrue(clean.contains("RUS(1)"))
        assertTrue(clean.contains("USA"))
        assertTrue(clean.contains("PRK"))

        // Verify line widths do not blow up beyond 67 columns
        clean.lines().filter { it.isNotBlank() }.forEach { line ->
            val w = calculateVisualWidth(line)
            assertTrue(w <= 69, "Line visual width $w exceeds 69: '$line'")
        }
    }

    @Test
    fun testRenderCovertOpsBoardEmptyAndActive() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)

        // 1. Empty state
        val emptyState = CovertOpsUiState(
            intelTier = 1,
            counterIntelLevel = 50.0,
            activeOps = emptyList(),
            networks = emptyList(),
            maxConcurrentOps = 2,
            isSweepActive = false
        )
        val emptyRendered = renderer.renderCovertOpsBoard(emptyState)
        assertTrue(emptyRendered.contains("NATIONAL INTELLIGENCE SERVICE: COVERT OPS"))
        assertTrue(emptyRendered.contains("현재 전개 중인 비밀 대외 공작 없음"))
        assertTrue(emptyRendered.contains("대기 (STANDBY)"))

        // 2. Populated active state
        val activeOps = listOf(
            ActiveCovertOpItem(
                opId = "op_prk_t1",
                targetCountry = "PRK",
                opNameKo = "휴민트 공작",
                opType = "SIGINT/HUMINT",
                tier = 1,
                progressPercent = 50,
                remainingMonths = 2,
                monthlyCost = 50_000_000.0,
                successRate = 65.0,
                detectionRisk = 12.0,
                blowbackSeverity = "LOW",
                description = "북한 군사 통신망 감청 거점 확보"
            ),
            ActiveCovertOpItem(
                opId = "op_chn_t3",
                targetCountry = "CHN",
                opNameKo = "친한파 포섭",
                opType = "COUP/INFLUENCE",
                tier = 3,
                progressPercent = 20,
                remainingMonths = 6,
                monthlyCost = 150_000_000.0,
                successRate = 45.0,
                detectionRisk = 26.0,
                blowbackSeverity = "MED",
                description = "정무 고위급 인맥 라포 형성"
            )
        )

        val networks = listOf(
            IntelNetworkItem("PRK", 48, 60, "MED"),
            IntelNetworkItem("CHN", 35, 60, "MED")
        )

        val populatedState = CovertOpsUiState(
            intelTier = 2,
            counterIntelLevel = 75.5,
            activeOps = activeOps,
            networks = networks,
            maxConcurrentOps = 3,
            isSweepActive = true
        )

        val popRendered = renderer.renderCovertOpsBoard(populatedState)
        val cleanPop = stripAnsi(popRendered)

        assertTrue(cleanPop.contains("[PRK] 휴민트 공작 (SIGINT/HUMINT) [TIER 1]"))
        assertTrue(cleanPop.contains("[CHN] 친한파 포섭 (COUP/INFLUENCE) [TIER 3]"))
        assertTrue(cleanPop.contains("SWEEP ACTIVE"))

        cleanPop.lines().filter { it.isNotBlank() }.forEach { line ->
            val w = calculateVisualWidth(line)
            assertTrue(w <= 69, "Covert ops line width $w exceeds 69: '$line'")
        }
    }

    @Test
    fun testRenderTechTreeDisciplinesAndCrashProgram() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = true)

        val activeProjects = listOf(
            ActiveResearchDisplayItem(
                techId = "tech_mil_t1_jdam",
                techNameKo = "정밀유도합동직격탄",
                discipline = "MIL",
                progressPercent = 60.0,
                remainingMonths = 4,
                monthlyCost = 50_000_000.0,
                isAccelerated = true
            )
        )

        val nodesByDisc = mapOf(
            "MIL" to listOf(
                TechNodeDisplayItem("tech_mil_t1_jdam", "MIL", 1, "JDAM 정밀유도키트", TechNodeStatus.IN_PROGRESS, 10, 500_000_000L, emptyList()),
                TechNodeDisplayItem("tech_mil_t2_k2", "MIL", 2, "차세대 K2 전차", TechNodeStatus.AVAILABLE, 18, 1_200_000_000L, listOf("tech_mil_t1_jdam"))
            ),
            "IT" to listOf(
                TechNodeDisplayItem("tech_it_t1_cdma", "IT", 1, "CDMA 상용화", TechNodeStatus.RESEARCHED, 12, 400_000_000L, emptyList())
            ),
            "MAT" to listOf(
                TechNodeDisplayItem("tech_mat_t3_cnt", "MAT", 3, "탄소나노튜브 복합재", TechNodeStatus.LOCKED, 24, 2_000_000_000L, listOf("tech_mat_t2_nano"))
            ),
            "AERO" to emptyList()
        )

        val techState = TechTreeUiState(
            currentTier = 2,
            activeSlotsCount = 1,
            maxSlotsAvailable = 2,
            isCrashProgramActive = true,
            activeProjects = activeProjects,
            nodesByDiscipline = nodesByDisc
        )

        val rendered = renderer.renderTechTree(techState)
        val clean = stripAnsi(rendered)

        assertTrue(clean.contains("ADVANCED STRATEGIC TECHNOLOGY TREE"))
        assertTrue(clean.contains("ON: 가속"))
        assertTrue(clean.contains("tech_mil_t1_jdam"))
        assertTrue(clean.contains("CDMA 상용화"))
        assertTrue(clean.contains("(완료)"))
        assertTrue(clean.contains("차세대 K2 전차"))
        assertTrue(clean.contains("(연구 가능)"))
        assertTrue(clean.contains("탄소나노튜브"))
        assertTrue(clean.contains("(선행 미충족)"))
        assertTrue(clean.contains("노드 카탈로그 로드 대기 중"))

        clean.lines().filter { it.isNotBlank() }.forEach { line ->
            val w = calculateVisualWidth(line)
            assertTrue(w <= 69, "Tech tree line width $w exceeds 69: '$line'")
        }
    }

    @Test
    fun testRenderTechTreeRepeatableResearchLevels() {
        val all = TechCatalog.ALL_NODES.keys
        val research = ResearchManager.restore(all, emptyList(), repeatableLevels = mapOf(Discipline.IT to 2))
        assertTrue(research.startResearch(RepeatableResearch.idOf(Discipline.MAT), 121))

        assertTrue(WorldScreensPresenter.presentTechTree(research, 120, 4, false).repeatables.size == 1)
        val state = WorldScreensPresenter.presentTechTree(research, 121, 4, false)
        assertEquals(listOf("MIL", "IT", "MAT", "AERO"), state.repeatables.map { it.discipline })
        assertEquals("MAT 연구 반복 Lv.1", state.activeProjects.single().techNameKo)

        val clean = stripAnsi(AnsiBunkerRenderer(enableAnsiColor = true).renderTechTree(state))
        assertTrue(clean.contains("tech_repeat_it") && clean.contains("연구 반복 Lv.2 (연구 가능)"))
        assertTrue(clean.contains("연구 반복 Lv.0 (연구 중)"))
        assertTrue(clean.contains("다음 Lv.3 비용"))
        clean.lines().filter { it.isNotBlank() }.forEach { line ->
            val w = calculateVisualWidth(line)
            assertTrue(w <= 69, "Tech tree line width $w exceeds 69: '$line'")
        }
    }

    @Test
    fun testRenderSaveSlotsListingAndDefconBadges() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = true)

        val slots = listOf(
            SaveSlotMetadata(
                slotId = 0,
                saveName = "AUTOSAVE",
                savedAtTimestamp = 1700000000000L,
                nationCode = "KOR",
                turnNumber = 14,
                defconLevel = 4,
                treasuryBillions = 85.0,
                domesticStability = 75.0
            ),
            SaveSlotMetadata(
                slotId = 1,
                saveName = "Pre-War-Prep",
                savedAtTimestamp = 1700001000000L,
                nationCode = "KOR",
                turnNumber = 25,
                defconLevel = 2,
                treasuryBillions = 92.5,
                domesticStability = 62.0
            ),
            SaveSlotMetadata(
                slotId = 5,
                saveName = "DEFCON-1-Crisis",
                savedAtTimestamp = 1700002000000L,
                nationCode = "KOR",
                turnNumber = 42,
                defconLevel = 1,
                treasuryBillions = 45.0,
                domesticStability = 38.0
            )
        )

        val rendered = renderer.renderSaveSlots(slots)
        val clean = stripAnsi(rendered)

        assertTrue(clean.contains("WAR ROOM STRATEGIC ARCHIVES & SAVE SLOTS"))
        assertTrue(clean.contains("[ 0]*"))
        assertTrue(clean.contains("AUTOSAVE"))
        assertTrue(clean.contains("Pre-War-Prep"))
        assertTrue(clean.contains("DEFCON-1-Crisis"))
        assertTrue(clean.contains("[DEFCON 1]"))
        assertTrue(clean.contains("[DEFCON 2]"))
        assertTrue(clean.contains("[DEFCON 4]"))
        assertTrue(clean.contains("[EMPTY]"))

        clean.lines().filter { it.isNotBlank() }.forEach { line ->
            val w = calculateVisualWidth(line)
            assertTrue(w <= 69, "Save slots line width $w exceeds 69: '$line'")
        }
    }
}
