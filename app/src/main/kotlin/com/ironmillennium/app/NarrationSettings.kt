package com.ironmillennium.app

import com.ironmillennium.core.ai.catalog.DeviceSpec
import com.ironmillennium.core.ai.catalog.EffectiveModel
import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.catalog.NarrationModelEligibility
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.Properties

/**
 * App-level settings file (not the game save DB, no schema change). Android maps this to DataStore.
 * A missing, unreadable or corrupt file yields the defaults; the file is never required.
 */
class NarrationSettingsStore(private val path: Path) {

    fun load(): NarrationModel = runCatching {
        val props = Properties()
        Files.newBufferedReader(path).use(props::load)
        NarrationModel.fromId(props.getProperty(KEY_MODEL))
    }.getOrNull() ?: NarrationModel.NONE

    /** False when the file cannot be written; the choice then only lasts for this session. */
    fun save(model: NarrationModel): Boolean = runCatching {
        Files.createDirectories(path.toAbsolutePath().parent)
        val props = Properties().apply { setProperty(KEY_MODEL, model.name) }
        Files.newBufferedWriter(path).use { props.store(it, "Iron Millennium settings") }
    }.isSuccess

    companion object {
        const val FILE_NAME = "settings.properties"
        private const val KEY_MODEL = "narration.model"
    }
}

object DeviceProbe {

    /** JVM stand-in for the Android probe: GPU is unknown (false); [cli] device flags override each measurement. */
    fun detect(dataDir: Path, cli: CliArgs): DeviceSpec = DeviceSpec(
        totalRamMb = cli.deviceRamMb ?: totalRamMb(),
        gpuCompatible = cli.deviceGpu ?: false,
        freeStorageMb = cli.deviceFreeMb ?: usableMb(dataDir)
    )

    private fun totalRamMb(): Int {
        val bean = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean ?: return 0
        return (bean.totalMemorySize / (1024 * 1024)).toInt()
    }

    private fun usableMb(dir: Path): Long {
        var existing: Path? = dir.toAbsolutePath()
        while (existing != null && !Files.exists(existing)) existing = existing.parent
        return (existing?.toFile()?.usableSpace ?: 0L) / (1024 * 1024)
    }
}

/** The engine for this launch plus the one-line startup message saying which narration path is in use. */
data class NarrationWiring(val engine: LlmEngine, val label: String)

object NarrationEngines {

    /** No real on-device engine exists yet: `--mock-llm` is the dev override, otherwise every choice runs on templates. */
    fun wire(effective: NarrationModel, mockLlm: Boolean): NarrationWiring = when {
        mockLlm -> NarrationWiring(MockLlmEngine(), "개발용 Mock 엔진 (--mock-llm)")
        effective == NarrationModel.NONE -> NarrationWiring(UnavailableLlmEngine(), "기본 템플릿 (AI 서술 끔)")
        else -> NarrationWiring(UnavailableLlmEngine(), "${effective.displayNameKo} 선택됨 — 이 빌드에는 실제 엔진이 없어 기본 템플릿으로 진행")
    }
}

/** Settings-screen logic for the narration model: list, choose by number, persist. */
class NarrationSettings(private val store: NarrationSettingsStore, val spec: DeviceSpec) {

    var preferred: NarrationModel = store.load()
        private set

    val effective: EffectiveModel get() = NarrationModelEligibility.resolve(preferred, spec)

    /** Lines for the `settings` command. */
    fun render(): String {
        val options = NarrationModelEligibility.evaluate(spec)
        val recommended = NarrationModelEligibility.recommended(spec)
        val effectiveModel = effective.model
        return buildString {
            appendLine("===== 설정: AI 서술 모델 =====")
            options.forEachIndexed { i, option ->
                val model = option.model
                val tags = buildList {
                    if (model == preferred) add("선택됨")
                    if (model == effectiveModel && model != preferred) add("현재 사용")
                    if (model == recommended && model != NarrationModel.NONE) add("추천")
                }
                append("${i + 1}. ${model.displayNameKo}  [${sizeLabel(model)}]")
                if (tags.isNotEmpty()) append("  (${tags.joinToString(", ")})")
                appendLine()
                appendLine("     ${model.summaryKo}")
                if (!option.available) appendLine("     사용 불가: ${option.reason}")
            }
            effective.notice?.let { appendLine("[*] $it") }
            append("번호로 선택: settings <1..${options.size}>  (다음 실행부터 적용)")
        }
    }

    /** Applies `settings <n>`; returns the lines to print. An unavailable or unknown option leaves the choice unchanged. */
    fun choose(arg: String): String {
        val options = NarrationModelEligibility.evaluate(spec)
        val option = arg.trim().toIntOrNull()?.let { options.getOrNull(it - 1) }
            ?: return "[-] 1..${options.size} 중에서 고르세요. (settings 로 목록 확인)"
        if (!option.available) return "[-] ${option.model.displayNameKo}: 사용할 수 없습니다 (${option.reason})."
        preferred = option.model
        val saved = store.save(option.model)
        return buildString {
            append("[+] AI 서술 모델: ${option.model.displayNameKo}. 다음 실행부터 적용됩니다.")
            if (!saved) append("\n[-] 설정 파일을 저장하지 못했습니다. 이번 세션에만 유지됩니다.")
        }
    }

    private fun sizeLabel(model: NarrationModel): String =
        if (model.downloadMb == 0) "다운로드 없음" else String.format(Locale.US, "%.2f GB", model.downloadMb / 1024.0)
}
