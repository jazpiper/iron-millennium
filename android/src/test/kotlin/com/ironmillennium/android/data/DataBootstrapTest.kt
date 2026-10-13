package com.ironmillennium.android.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataBootstrapTest {

    @Test
    fun testBootstrapNeededOnFirstInstall() {
        assertTrue(DataBootstrap.shouldCopyData(installedLastUpdateTime = -1L, currentLastUpdateTime = 1000L))
    }

    @Test
    fun testBootstrapSkippedWhenTimestampsMatch() {
        assertFalse(DataBootstrap.shouldCopyData(installedLastUpdateTime = 1000L, currentLastUpdateTime = 1000L))
        assertFalse(DataBootstrap.shouldCopyData(installedLastUpdateTime = 42L, currentLastUpdateTime = 42L))
    }

    @Test
    fun testBootstrapNeededOnUpdateOrReinstall() {
        assertTrue(DataBootstrap.shouldCopyData(installedLastUpdateTime = 1000L, currentLastUpdateTime = 2000L))
        assertTrue(DataBootstrap.shouldCopyData(installedLastUpdateTime = 2000L, currentLastUpdateTime = 3000L))
    }

    @Test
    fun testBootstrapNeededWhenTimestampDiffers() {
        assertTrue(DataBootstrap.shouldCopyData(installedLastUpdateTime = 2000L, currentLastUpdateTime = 1000L))
    }
}
