package com.ironmillennium.core.ui.audio

/**
 * Procedural Audio Clip Identifiers for Iron Millennium.
 *
 * Represents all 6 procedural WAV files generated in assets/audio/sfx/:
 * - ALERT_KLAXON (2.0s): Red alert siren wailing between 750Hz and 1100Hz with soft-clipping overdrive.
 * - BUNKER_AMBIENT (4.0s): Deep 55Hz rumble + 110Hz harmonic + 1.0s periodic heartbeat decay loop.
 * - CLASSIFIED_STAMP (0.45s): Low-frequency pitch-drop thud (75Hz -> 40Hz) with high-decay snap.
 * - RADAR_PING (1.5s): Pure 2,400 Hz sonar/radar ping with exponential decay.
 * - RADIO_CHIRP (0.18s): Multi-frequency tactical PTT chirp (1750Hz -> 2100Hz -> 1200Hz).
 * - TELETYPE_KEY (0.12s): Mechanical typewriter key strike with ink impact snap.
 */
enum class AudioClipId(val fileName: String) {
    ALERT_KLAXON("alert_klaxon.wav"),
    BUNKER_AMBIENT("bunker_ambient.wav"),
    CLASSIFIED_STAMP("classified_stamp.wav"),
    RADAR_PING("radar_ping.wav"),
    RADIO_CHIRP("radio_chirp.wav"),
    TELETYPE_KEY("teletype_key.wav");

    companion object {
        /**
         * Resolves an audio clip from an event cue string, with comprehensive
         * fallback resolution for legacy cues and missing data.
         *
         * e.g. "alarm_siren" -> ALERT_KLAXON, null -> RADIO_CHIRP, unknown -> RADIO_CHIRP.
         */
        fun fromCue(cue: String?): AudioClipId {
            if (cue.isNullOrBlank()) {
                return RADIO_CHIRP
            }

            val cleaned = cue.trim().lowercase()

            // 1. Direct name or filename match
            for (clip in values()) {
                if (cleaned == clip.name.lowercase() || cleaned == clip.fileName.lowercase()) {
                    return clip
                }
            }

            // 2. Base name match without extension
            for (clip in values()) {
                val baseName = clip.fileName.removeSuffix(".wav").lowercase()
                if (cleaned == baseName) {
                    return clip
                }
            }

            // 3. Synonym and legacy alias mapping
            return when {
                cleaned.contains("siren") ||
                cleaned.contains("klaxon") ||
                cleaned.contains("alarm") ||
                cleaned.contains("red_alert") ||
                cleaned.contains("black_swan") ||
                cleaned.contains("defcon_1") ||
                cleaned.contains("defcon_2") -> ALERT_KLAXON

                cleaned.contains("ambient") ||
                cleaned.contains("drone") ||
                cleaned.contains("heartbeat") ||
                cleaned.contains("bunker") ||
                cleaned.contains("rumble") -> BUNKER_AMBIENT

                cleaned.contains("stamp") ||
                cleaned.contains("thud") ||
                cleaned.contains("seal") ||
                cleaned.contains("sign") ||
                cleaned.contains("approval") ||
                cleaned.contains("order") -> CLASSIFIED_STAMP

                cleaned.contains("radar") ||
                cleaned.contains("ping") ||
                cleaned.contains("sonar") ||
                cleaned.contains("intel") -> RADAR_PING

                cleaned.contains("typewriter") ||
                cleaned.contains("teletype") ||
                cleaned.contains("strike") ||
                cleaned.contains("briefing") ||
                cleaned.contains("dossier") -> TELETYPE_KEY

                cleaned.contains("chirp") ||
                cleaned.contains("radio") ||
                cleaned.contains("ptt") ||
                cleaned.contains("quip") ||
                cleaned.contains("comm") -> RADIO_CHIRP

                else -> RADIO_CHIRP
            }
        }
    }
}
