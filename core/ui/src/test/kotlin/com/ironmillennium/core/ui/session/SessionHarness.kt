package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.atomic.AtomicInteger
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.ui.audio.AudioEngineService
import com.ironmillennium.core.ui.audio.NoOpAudioEngineService
import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/** Register with `@JvmField @RegisterExtension`: builds session controllers and closes them and their repositories after each test. */
class SessionHarness : AfterEachCallback {

    private val opened = mutableListOf<AutoCloseable>()

    fun controller(
        events: EventRepository = EventRepository(),
        repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL),
        ai: AiGameMaster = AiGameMaster(MockLlmEngine()),
        audio: AudioEngineService = NoOpAudioEngineService()
    ): GameSessionController =
        GameSessionController(eventRepository = events, gameStateRepository = repo, aiGameMaster = ai, audioService = audio)
            .also { opened += it; opened += repo }

    override fun afterEach(context: ExtensionContext) {
        opened.reversed().forEach { runCatching { it.close() } }
        opened.clear()
    }
}

/** [MockLlmEngine] that also counts turn-report (briefing) prompts apart from the N2 chronicle/cast narration. */
class BriefingCountingEngine(val mock: MockLlmEngine = MockLlmEngine()) : LlmEngine by mock {
    val briefingCalls = AtomicInteger(0)

    override fun stream(request: LlmRequest): Flow<LlmEvent> {
        if ("[STATE]" in request.prompt.dynamicSuffix) briefingCalls.incrementAndGet()
        return mock.stream(request)
    }
}

/** An event repository holding one crisis [id] that fires in [year]-[month] (T1 by default) with [choices]. */
fun singleCrisisRepo(
    id: String,
    vararg choices: EventChoice,
    year: Int = 2000,
    month: Int = 1,
    category: String = "사회",
    isBlackSwan: Boolean = false,
    sfxCue: String? = null
): EventRepository = EventRepository().apply {
    loadEvents(
        listOf(
            HistoricalEvent(
                id = id,
                title = "검증용 위기 $id",
                description = "테스트 위기.",
                category = category,
                trigger = EventTrigger(year = year, month = month),
                choices = choices.toList(),
                sfxCue = sfxCue,
                isBlackSwan = isBlackSwan
            )
        )
    )
}
