package com.ironmillennium.core.engine.world

/**
 * Unique identifiers for all 16 nations modeled in Iron Millennium.
 * Major nations (ordinal 0..9): KOR, USA, CHN, RUS, JPN, DEU, GBR, FRA, IND, BRA.
 * Scripted minor actors (ordinal 10..15): PRK, TWN, PAK, IRQ, IRN, GEO.
 */
enum class NationId(val displayName: String, val region: Region) {
    KOR("대한민국", Region.EAST_ASIA),
    USA("미국", Region.AMERICAS),
    CHN("중국", Region.EAST_ASIA),
    RUS("러시아", Region.EUROPE),
    JPN("일본", Region.EAST_ASIA),
    DEU("독일", Region.EUROPE),
    GBR("영국", Region.EUROPE),
    FRA("프랑스", Region.EUROPE),
    IND("인도", Region.SOUTH_ASIA),
    BRA("브라질", Region.AMERICAS),

    PRK("북한", Region.EAST_ASIA),
    TWN("대만", Region.EAST_ASIA),
    PAK("파키스탄", Region.SOUTH_ASIA),
    IRQ("이라크", Region.MIDDLE_EAST),
    IRN("이란", Region.MIDDLE_EAST),
    GEO("조지아", Region.EUROPE);

    val isMajor: Boolean get() = ordinal <= 9
    val isMinor: Boolean get() = ordinal > 9
    val isP5: Boolean get() = this == USA || this == CHN || this == RUS || this == GBR || this == FRA
    /** Authoritarian / communist regimes: counter-intel RegimeBonus +0.5 (§6.1). */
    val isAuthoritarian: Boolean
        get() = this == CHN || this == RUS || this == PRK || this == IRQ || this == IRN || this == PAK

    companion object {
        val MAJOR_NATIONS: List<NationId> = entries.filter { it.isMajor }
        val MINOR_ACTORS: List<NationId> = entries.filter { it.isMinor }
        val P5_NATIONS: Set<NationId> = setOf(USA, CHN, RUS, GBR, FRA)

        fun fromString(str: String): NationId? = entries.firstOrNull {
            it.name.equals(str, ignoreCase = true) || it.displayName.equals(str, ignoreCase = true)
        }
    }
}

/**
 * 5 Regional geopolitical theaters used for regional divergence clustering.
 */
enum class Region(val displayName: String) {
    EAST_ASIA("동아시아"),
    EUROPE("유럽"),
    MIDDLE_EAST("중동"),
    SOUTH_ASIA("남아시아"),
    AMERICAS("미주");

    val members: Set<NationId> get() = NationId.entries.filter { it.region == this }.toSet()
}
