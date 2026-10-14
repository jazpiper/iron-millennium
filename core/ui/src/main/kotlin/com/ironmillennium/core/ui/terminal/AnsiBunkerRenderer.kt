package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.SaveSlotMetadata

/**
 * ANSI Terminal Renderer that produces high-density War Room Situation Room displays.
 * Strictly conforms to ASCII wireframes in docs/UI_UX_SPEC.md §5 and DEFCON color standards.
 * Guarantees pixel/column border alignment across both ASCII and CJK characters.
 *
 * Facade over the per-screen renderers; text-fitting helpers live in [TerminalText].
 */
class AnsiBunkerRenderer(
    val enableAnsiColor: Boolean = true
) {
    private val palette = AnsiPalette(enableAnsiColor)

    private val dashboard = DashboardRenderer(palette)
    private val briefing = BriefingRenderer(palette)
    private val crisisModal = CrisisModalRenderer(palette)
    private val commandConsole = CommandConsoleRenderer(palette)
    private val scorecard = ScorecardRenderer(palette)
    private val diplomacyMatrix = DiplomacyMatrixRenderer(palette)
    private val covertOps = CovertOpsRenderer(palette)
    private val techTree = TechTreeRenderer(palette)
    private val saveSlots = SaveSlotsRenderer(palette)
    private val press = PressRenderer(palette)
    private val era = EraRenderer(palette)

    fun renderDashboard(state: DashboardUiState): String = dashboard.render(state)

    fun renderBriefing(state: BriefingReportState): String = briefing.render(state)

    fun renderCrisisModal(state: CrisisModalState?): String = crisisModal.render(state)

    fun renderPress(state: PressState): String = press.renderPress(state)

    fun renderLetters(state: LettersState): String = press.renderLetters(state)

    fun renderCommandConsole(state: CommandConsoleState): String = commandConsole.render(state)

    fun renderScorecard(
        result: ScorecardResult,
        turn: Int,
        phase: SessionPhase = SessionPhase.ENDED,
        difficulty: Difficulty = Difficulty.NORMAL,
        extended: ExtendedReign? = null,
        chapters: List<EraChapterState> = emptyList()
    ): String = scorecard.render(result, turn, phase, difficulty, extended, chapters)

    /** The `history` screen: chapter [index] (0-based) of [chapters], which must not be empty. */
    fun renderEraChapter(chapters: List<EraChapterState>, index: Int): String = era.render(chapters, index)

    fun renderDiplomacyMatrix(state: DiplomacyMatrixUiState): String = diplomacyMatrix.render(state)

    fun renderCovertOpsBoard(state: CovertOpsUiState): String = covertOps.render(state)

    fun renderTechTree(state: TechTreeUiState): String = techTree.render(state)

    fun renderSaveSlots(slots: List<SaveSlotMetadata>): String = saveSlots.render(slots)

    fun fitWidth(text: String, targetWidth: Int, padRight: Boolean = true): String =
        TerminalText.fitWidth(text, targetWidth, padRight)

    fun renderProgressBar(value: Double, max: Double, barLength: Int): String =
        TerminalText.bar(value, max, barLength)

    fun renderSlider(value: Double, max: Double, barLength: Int): String =
        TerminalText.slider(value, max, barLength)

    fun visibleWidth(str: String): Int = TerminalText.visibleWidth(str)

    fun boxLine(content: String, padRight: Boolean = true): String =
        TerminalText.boxLine(content, padRight)

    fun boxLine(content: String, innerWidth: Int): String =
        TerminalText.boxLine(content, innerWidth)

    fun wrapText(text: String, maxWidth: Int = 60): List<String> =
        TerminalText.wrapText(text, maxWidth)

    companion object {
        const val BORDER_LINE = TerminalText.BORDER_LINE
    }
}
