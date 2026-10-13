package com.ironmillennium.android.data

import android.content.Context
import android.content.res.AssetManager
import androidx.core.content.edit
import com.ironmillennium.core.engine.GameData
import java.io.File
import java.io.FileOutputStream

object DataBootstrap {

    const val PREFS_NAME = "iron_millennium_prefs"
    const val KEY_LAST_UPDATE_TIME = "installed_last_update_time"

    fun shouldCopyData(installedLastUpdateTime: Long, currentLastUpdateTime: Long): Boolean =
        installedLastUpdateTime != currentLastUpdateTime

    fun ensureDataInstalled(context: Context): File {
        val targetDir = File(context.filesDir, "data")
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val installedTime = prefs.getLong(KEY_LAST_UPDATE_TIME, -1L)
        val currentTime = getAppLastUpdateTime(context)
        val indexFile = File(targetDir, "nations/index.json")

        if (shouldCopyData(installedTime, currentTime) || !indexFile.exists()) {
            copyAssets(context.assets, context.filesDir, targetDir)
            prefs.edit { putLong(KEY_LAST_UPDATE_TIME, currentTime) }
        }

        GameData.root = targetDir
        return targetDir
    }

    private fun getAppLastUpdateTime(context: Context): Long {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return pInfo.lastUpdateTime
    }

    private fun copyAssets(assetManager: AssetManager, filesDir: File, targetDir: File) {
        val tempDir = File(filesDir, "data_temp")
        if (tempDir.exists()) {
            tempDir.deleteRecursively()
        }
        tempDir.mkdirs()

        val knownDirs = listOf("events", "leaders", "nations")
        for (dir in knownDirs) {
            val subList = assetManager.list(dir).orEmpty()
            if (subList.isNotEmpty()) {
                copyAssetFolder(assetManager, dir, File(tempDir, dir))
            }
        }

        val backupDir = File(filesDir, "data_backup")
        if (backupDir.exists()) {
            backupDir.deleteRecursively()
        }

        if (targetDir.exists()) {
            if (!targetDir.renameTo(backupDir)) {
                targetDir.deleteRecursively()
            }
        }

        if (!tempDir.renameTo(targetDir)) {
            if (backupDir.exists()) {
                backupDir.renameTo(targetDir)
            }
            throw IllegalStateException("Failed to rename temporary data directory to target directory")
        }

        backupDir.deleteRecursively()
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
