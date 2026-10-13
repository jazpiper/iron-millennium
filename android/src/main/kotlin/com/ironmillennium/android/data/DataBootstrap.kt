package com.ironmillennium.android.data

import android.content.Context
import android.content.res.AssetManager
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import com.ironmillennium.core.engine.GameData
import java.io.File
import java.io.FileOutputStream

object DataBootstrap {

    const val PREFS_NAME = "iron_millennium_prefs"
    const val KEY_DATA_VERSION = "installed_data_version"

    fun shouldCopyData(installedVersion: Long, currentVersion: Long): Boolean =
        installedVersion < currentVersion

    fun ensureDataInstalled(context: Context): File {
        val targetDir = File(context.filesDir, "data")
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val installedVersion = prefs.getLong(KEY_DATA_VERSION, -1L)
        val currentVersion = getAppVersionCode(context)
        val indexFile = File(targetDir, "nations/index.json")

        if (shouldCopyData(installedVersion, currentVersion) || !indexFile.exists()) {
            copyAssets(context.assets, targetDir)
            prefs.edit { putLong(KEY_DATA_VERSION, currentVersion) }
        }

        GameData.root = targetDir
        return targetDir
    }

    private fun getAppVersionCode(context: Context): Long {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(pInfo)
        } catch (_: Exception) {
            1L
        }
    }

    private fun copyAssets(assetManager: AssetManager, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        // Check if assets are grouped under data/ or located at root
        val topList = assetManager.list("data").orEmpty()
        if (topList.isNotEmpty()) {
            copyAssetFolder(assetManager, "data", targetDir)
        } else {
            val knownDirs = listOf("events", "leaders", "nations")
            for (dir in knownDirs) {
                val subList = assetManager.list(dir).orEmpty()
                if (subList.isNotEmpty()) {
                    copyAssetFolder(assetManager, dir, File(targetDir, dir))
                }
            }
        }
    }

    private fun copyAssetFolder(assetManager: AssetManager, assetPath: String, destDir: File) {
        val files = assetManager.list(assetPath).orEmpty()
        if (files.isEmpty()) {
            destDir.parentFile?.mkdirs()
            assetManager.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output ->
                    input.copyTo(output)
                }
            }
        } else {
            if (!destDir.exists()) destDir.mkdirs()
            for (child in files) {
                val childAssetPath = if (assetPath.isEmpty()) child else "$assetPath/$child"
                val childDest = File(destDir, child)
                copyAssetFolder(assetManager, childAssetPath, childDest)
            }
        }
    }
}
