package com.ironmillennium.core.ai.catalog

import java.util.Locale
import kotlin.math.ceil

private const val STORAGE_MARGIN_MB = 512

/** What the device can offer; the platform layer measures it (Android: ActivityManager / StatFs / GPU probe). */
data class DeviceSpec(val totalRamMb: Int, val gpuCompatible: Boolean, val freeStorageMb: Long)

/**
 * Canonical narration lineup (ONDEVICE_RUNTIME_SPEC §2, §9). Declared lowest to highest quality: the ordinal
 * is the fallback order. [NONE] is the opt-out default and is always available.
 */
enum class NarrationModel(
    val displayNameKo: String,
    val downloadMb: Int,
    val summaryKo: String,
    val minRamMb: Int,
    val requiresGpu: Boolean,
    val requiredFreeMb: Int
) {
    NONE("AI 서술 끔 (기본 템플릿)", 0, "내장 템플릿으로 서술합니다. 다운로드·배터리 소모 없음", 0, false, 0),
    QWEN2_5_0_5B("Qwen2.5 0.5B (CPU)", 410, "가볍고 빠름, 서술 품질은 보통", 4096, false, 410 + STORAGE_MARGIN_MB),
    GEMMA4_E2B("Gemma 4 E2B (GPU)", 2652, "가장 자연스러운 서술, 다운로드와 발열이 큼", 6144, true, 2 * 2652 + STORAGE_MARGIN_MB);

    companion object {
        fun fromId(id: String?): NarrationModel? = entries.firstOrNull { it.name == id?.trim() }
    }
}

/** One catalog row for this device; [reason] is player-facing Korean, null when [available]. */
data class ModelOption(val model: NarrationModel, val available: Boolean, val reason: String?)

/** The model the session runs; [notice] is set only when it differs from the saved preference. */
data class EffectiveModel(val model: NarrationModel, val notice: String?)

object NarrationModelEligibility {

    fun evaluate(spec: DeviceSpec): List<ModelOption> = NarrationModel.entries.map { model ->
        val reasons = buildList {
            if (spec.totalRamMb < model.minRamMb) add("RAM ${model.minRamMb / 1024}GB 이상 필요")
            if (model.requiresGpu && !spec.gpuCompatible) add("GPU 가속 미지원")
            val shortfallMb = model.requiredFreeMb - spec.freeStorageMb
            if (shortfallMb > 0) add("저장 공간 ${formatGb(shortfallMb)} 부족")
        }
        ModelOption(model, reasons.isEmpty(), reasons.takeIf { it.isNotEmpty() }?.joinToString(", "))
    }

    /** Best available option ([NarrationModel.NONE] when no model fits). A hint only: the default selection stays NONE. */
    fun recommended(spec: DeviceSpec): NarrationModel = evaluate(spec).last { it.available }.model

    /** Falls back from [preferred] to the best eligible lower option, else NONE. The saved preference is not touched. */
    fun resolve(preferred: NarrationModel, spec: DeviceSpec): EffectiveModel {
        val options = evaluate(spec)
        val chosen = options.last { it.available && it.model.ordinal <= preferred.ordinal }.model
        if (chosen == preferred) return EffectiveModel(chosen, null)
        val reason = options.first { it.model == preferred }.reason
        val target = if (chosen == NarrationModel.NONE) "기본 템플릿" else chosen.displayNameKo
        return EffectiveModel(chosen, "${preferred.displayNameKo}을(를) 쓸 수 없어($reason) $target(으)로 진행합니다.")
    }

    private fun formatGb(mb: Long): String = String.format(Locale.US, "%.1fGB", ceil(mb / 102.4) / 10.0)
}
