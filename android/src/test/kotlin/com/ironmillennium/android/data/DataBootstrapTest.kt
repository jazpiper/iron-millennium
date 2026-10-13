package com.ironmillennium.android.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataBootstrapTest {

    @Test
    fun testBootstrapNeededOnFirstInstall() {
        assertTrue(DataBootstrap.shouldCopyData(installedVersion = -1L, currentVersion = 1L))
    }

    @Test
    fun testBootstrapSkippedWhenVersionsMatch() {
        assertFalse(DataBootstrap.shouldCopyData(installedVersion = 1L, currentVersion = 1L))
        assertFalse(DataBootstrap.shouldCopyData(installedVersion = 42L, currentVersion = 42L))
    }

    @Test
    fun testBootstrapNeededOnAppUpgrade() {
        assertTrue(DataBootstrap.shouldCopyData(installedVersion = 1L, currentVersion = 2L))
        assertTrue(DataBootstrap.shouldCopyData(installedVersion = 2L, currentVersion = 3L))
    }

    @Test
    fun testBootstrapSkippedOnDowngrade() {
        assertFalse(DataBootstrap.shouldCopyData(installedVersion = 2L, currentVersion = 1L))
    }
}
