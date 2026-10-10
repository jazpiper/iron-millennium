package com.ironmillennium.core.engine.tech

/**
 * 4 Canonical Technology Disciplines in Iron Millennium.
 */
enum class Discipline(val code: String, val displayNameKo: String, val displayNameEn: String) {
    MIL("MIL", "군사 무기 및 작전 교리", "Military Weaponry & Doctrine"),
    IT("IT", "IT / 사이버 / 인공지능", "IT, Cyber & AI"),
    MAT("MAT", "에너지 및 첨단 소재", "Energy & Advanced Materials"),
    AERO("AERO", "항공우주 및 C4ISR", "Aerospace & C4ISR")
}

/**
 * 4 Chronological Tiers spanning the 120-turn simulation (2000-2009).
 */
enum class TechTier(val level: Int, val turnsRange: IntRange, val historicalPeriod: String) {
    TIER_1(1, 1..36, "2000-2002 (밀레니엄 여명기)"),
    TIER_2(2, 37..72, "2003-2005 (비대칭 및 기동 혁신)"),
    TIER_3(3, 73..104, "2006-2008.08 (차세대 하이테크 격돌)"),
    TIER_4(4, 105..120, "2008.09-2009.12 (미래 전장의 서막)")
}
