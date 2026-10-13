package com.ironmillennium.android.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.StatFs
import com.ironmillennium.core.ai.catalog.DeviceSpec

object AndroidDeviceProbe {

    const val VULKAN_1_1_VERSION = 0x401000
    const val OPENGL_ES_3_1_VERSION = 0x30001

    fun probe(context: Context): DeviceSpec {
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo().apply {
            actManager?.getMemoryInfo(this)
        }
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt()

        val filesDir = context.filesDir
        if (!filesDir.exists()) {
            filesDir.mkdirs()
        }
        val statFs = StatFs(filesDir.absolutePath)
        val freeStorageMb = statFs.availableBytes / (1024L * 1024L)

        val hasVulkan11 = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,
            VULKAN_1_1_VERSION
        )
        val glEsVersion = actManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
        val hasOpenGlEs31 = glEsVersion >= OPENGL_ES_3_1_VERSION

        // Provisional GPU rule until real-device LiteRT-LM checks
        val gpuCompatible = hasVulkan11 || hasOpenGlEs31

        return DeviceSpec(
            totalRamMb = totalRamMb,
            gpuCompatible = gpuCompatible,
            freeStorageMb = freeStorageMb
        )
    }
}
