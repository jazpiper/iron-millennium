package com.ironmillennium.core.ui.theme

/**
 * Bunker Situation Room (War Room) Design System Color Tokens & Palette
 * Strictly adheres to docs/UI_UX_SPEC.md §2.1.
 */
object BunkerColors {
    // Base Environment
    const val VoidSlate = 0xFF070A0F
    const val DeepBunkerNavy = 0xFF0B111B
    const val PanelCharcoal = 0xFF121A27
    const val CardSurface = 0xFF1A2436
    const val BorderTactical = 0xFF2A3B54

    // Tactical Signals & Accents
    const val RadarPhosphor = 0xFF00FF66
    const val RadarGreenGlow = 0x3300FF66
    const val WarningAmber = 0xFFFFB300
    const val DefconRed = 0xFFFF1E27
    const val ClassifiedCrimson = 0xFFC62828
    const val TerminalAmber = 0xFFFFC107

    // High Contrast Typography
    const val TextPrimary = 0xFFE0E6ED
    const val TextSecondary = 0xFF8C9BAE
    const val TextDim = 0xFF48596E

    /**
     * Resolves the primary alert color associated with DEFCON level (1 to 5).
     */
    fun resolveDefconColor(defcon: Int): Long {
        return when (defcon) {
            1 -> DefconRed
            2 -> DefconRed
            3 -> WarningAmber
            4 -> WarningAmber
            else -> RadarPhosphor
        }
    }

    /**
     * Resolves the status color for stability or public opinion (0 to 100).
     */
    fun resolveStatusColor(metric: Double): Long {
        return when {
            metric < 30.0 -> DefconRed
            metric < 60.0 -> WarningAmber
            else -> RadarPhosphor
        }
    }

    /**
     * Helper to compute relative luminance for WCAG contrast ratio calculations.
     */
    fun calculateLuminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0

        fun srgbToLin(c: Double): Double =
            if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

        return 0.2126 * srgbToLin(r) + 0.7152 * srgbToLin(g) + 0.0722 * srgbToLin(b)
    }

    /**
     * Calculates the WCAG 2.1 contrast ratio between two ARGB colors.
     */
    fun calculateContrastRatio(foreground: Long, background: Long): Double {
        val lum1 = calculateLuminance(foreground)
        val lum2 = calculateLuminance(background)
        val brightest = maxOf(lum1, lum2)
        val darkest = minOf(lum1, lum2)
        return (brightest + 0.05) / (darkest + 0.05)
    }
}
