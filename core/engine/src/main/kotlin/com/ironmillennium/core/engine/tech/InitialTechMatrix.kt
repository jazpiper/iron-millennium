package com.ironmillennium.core.engine.tech

/**
 * Historical starting technology unlocks at Turn 1 (2000.01) for all 10 playable nations.
 * Authoritative source: docs/TECH_TREE.md §6.
 */
object InitialTechMatrix {

    val INITIAL_UNLOCKS: Map<String, List<String>> = mapOf(
        "KOR" to listOf(
            "tech_it_t1_gigabit_fiber",
            "tech_mat_t1_composite_armor",
            "tech_mat_t1_lithium_battery"
        ),
        "USA" to listOf(
            "tech_mil_t1_jdam",
            "tech_mil_t1_c4i_tactical",
            "tech_aero_t1_aegis_bmd",
            "tech_aero_t1_recon_uav",
            "tech_mat_t1_ram_coating"
        ),
        "CHN" to listOf(
            "tech_mat_t1_composite_armor",
            "tech_it_t1_cluster_supercomp"
        ),
        "RUS" to listOf(
            "tech_mat_t1_composite_armor",
            "tech_mat_t2_high_temp_alloy",
            "tech_mil_t1_c4i_tactical"
        ),
        "JPN" to listOf(
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_lithium_battery",
            "tech_aero_t1_aegis_bmd"
        ),
        "GBR" to listOf(
            "tech_mil_t1_specops",
            "tech_mil_t1_jdam",
            "tech_it_t1_gigabit_fiber"
        ),
        "DEU" to listOf(
            "tech_mat_t1_composite_armor",
            "tech_mat_t2_fuelcell_aip",
            "tech_it_t1_gigabit_fiber"
        ),
        "FRA" to listOf(
            "tech_mil_t1_c4i_tactical",
            "tech_mat_t1_ram_coating",
            "tech_aero_t1_sar_satellite"
        ),
        "IND" to listOf(
            "tech_it_t1_gigabit_fiber",
            "tech_it_t1_cluster_supercomp"
        ),
        "BRA" to listOf(
            "tech_mat_t1_lithium_battery"
        )
    )

    fun getInitialTechs(nationCode: String): Set<String> {
        val upper = nationCode.uppercase()
        return INITIAL_UNLOCKS[upper]?.toSet()
            ?: throw IllegalArgumentException("Unknown playable nation code for initial tech matrix: $nationCode")
    }
}
