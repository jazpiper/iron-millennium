package com.ironmillennium.core.engine.nation

object NationMacroeconomicTable {

    private val TABLE: Map<String, MacroeconomicBaseline> = mapOf(
        "USA" to MacroeconomicBaseline(
            iso = "USA",
            gdp = 10_250_000_000_000.0,
            debt = 5_637_500_000_000.0,
            debtRatio = 0.550,
            baseGrowth = 0.032
        ),
        "JPN" to MacroeconomicBaseline(
            iso = "JPN",
            gdp = 4_880_000_000_000.0,
            debt = 6_588_000_000_000.0,
            debtRatio = 1.350,
            baseGrowth = 0.014
        ),
        "DEU" to MacroeconomicBaseline(
            iso = "DEU",
            gdp = 1_950_000_000_000.0,
            debt = 1_150_500_000_000.0,
            debtRatio = 0.590,
            baseGrowth = 0.020
        ),
        "GBR" to MacroeconomicBaseline(
            iso = "GBR",
            gdp = 1_660_000_000_000.0,
            debt = 680_600_000_000.0,
            debtRatio = 0.410,
            baseGrowth = 0.025
        ),
        "FRA" to MacroeconomicBaseline(
            iso = "FRA",
            gdp = 1_370_000_000_000.0,
            debt = 794_600_000_000.0,
            debtRatio = 0.580,
            baseGrowth = 0.022
        ),
        "CHN" to MacroeconomicBaseline(
            iso = "CHN",
            gdp = 1_210_000_000_000.0,
            debt = 266_200_000_000.0,
            debtRatio = 0.220,
            baseGrowth = 0.078
        ),
        "BRA" to MacroeconomicBaseline(
            iso = "BRA",
            gdp = 655_000_000_000.0,
            debt = 425_750_000_000.0,
            debtRatio = 0.650,
            baseGrowth = 0.030
        ),
        "KOR" to MacroeconomicBaseline(
            iso = "KOR",
            gdp = 570_000_000_000.0,
            debt = 105_450_000_000.0,
            debtRatio = 0.185,
            baseGrowth = 0.052
        ),
        "IND" to MacroeconomicBaseline(
            iso = "IND",
            gdp = 470_000_000_000.0,
            debt = 319_600_000_000.0,
            debtRatio = 0.680,
            baseGrowth = 0.058
        ),
        "RUS" to MacroeconomicBaseline(
            iso = "RUS",
            gdp = 260_000_000_000.0,
            debt = 247_000_000_000.0,
            debtRatio = 0.950,
            baseGrowth = 0.045
        )
    )

    fun getBaseline(nationId: String): MacroeconomicBaseline {
        val key = nationId.trim().uppercase()
        return TABLE[key] ?: TABLE["KOR"]!!
    }

    fun contains(nationId: String): Boolean = TABLE.containsKey(nationId.trim().uppercase())

    fun getAllBaselines(): Map<String, MacroeconomicBaseline> = TABLE
}
