package com.ironmillennium.app.balance

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Balance measurement, excluded from `test`; run with `./gradlew :app:balanceReport`.
 * Parameters: -Pbalance.nations=KOR,USA -Pbalance.seeds=1,7 -Pbalance.from=1 -Pbalance.to=120 -Pbalance.mode=auto|worstStability|spammer|abuse
 * -Pbalance.difficulty=easy|normal|hard. balance.to up to 600 continues past the T120 scorecard and adds the extended section.
 */
@Tag("balance")
class BalanceReportTest {

    private fun prop(key: String): String? = System.getProperty("balance.$key")?.takeIf { it.isNotBlank() }

    private fun config(): BalanceConfig {
        val nations = prop("nations")?.takeIf { !it.equals("all", ignoreCase = true) }?.split(",")?.map { it.trim().uppercase() }
            ?: NationStateFactory.listPlayableNations().map { it.id.uppercase() }
        val seeds = prop("seeds")?.split(",")?.map { it.trim().toLong() } ?: listOf(1L, 7L, 42L, 99L, 2026L, 3L, 13L, 256L, 777L, 1234L)
        return BalanceConfig(
            nations, seeds, prop("from")?.toInt() ?: 1, prop("to")?.toInt() ?: 120,
            AutoPlayerMode.parse(prop("mode") ?: "auto"),
            prop("difficulty")?.let { text ->
                requireNotNull(Difficulty.parse(text)) { "balance.difficulty must be easy, normal or hard, got '$text'" }
            } ?: Difficulty.NORMAL
        )
    }

    @Test
    fun report() {
        val config = config()
        val outDir = File(prop("outDir") ?: "build/balance").also { it.mkdirs() }
        outDir.listFiles { f -> f.name.startsWith("run_") }?.forEach { it.delete() }
        val started = System.nanoTime()
        val runs = config.nations.flatMap { nation ->
            config.seeds.map { seed -> BalanceRunner.run(nation, seed, config.from, config.to, config.mode, config.difficulty) }
        }
        for (run in runs) {
            File(outDir, "run_${run.nation}_${run.seed}_${config.mode.name.lowercase()}.csv").writeText(BalanceMetrics.renderCsv(run))
        }
        // Section 3 metrics read T1-120 only; balance.to > 120 appends the extended-phase section.
        val campaign = BalanceMetrics.campaignRuns(runs)
        val campaignSummary = if (campaign.any { it.rows.isEmpty() }) "# Balance report\n\n(no campaign turns in range)\n"
        else BalanceMetrics.renderMarkdown(config, campaign, BalanceMetrics.evaluate(campaign, config.mode, config.difficulty))
        val summary = campaignSummary + (if (config.to <= BalanceMetrics.CAMPAIGN_TURNS) "" else
            BalanceMetrics.renderExtendedMarkdown(runs, BalanceMetrics.evaluateExtended(runs, config.mode, config.difficulty))) +
            if (!config.mode.spams) "" else {
                // The spammer (and the abuse player) is judged against the auto player on the same nations and seeds.
                val auto = BalanceMetrics.campaignRuns(config.nations.flatMap { nation ->
                    config.seeds.map { seed -> BalanceRunner.run(nation, seed, config.from, minOf(config.to, BalanceMetrics.CAMPAIGN_TURNS), AutoPlayerMode.AUTO, config.difficulty) }
                })
                val label = if (config.mode == AutoPlayerMode.ABUSE) "Abuse" else "Spammer"
                BalanceMetrics.renderSpammerMarkdown(BalanceMetrics.evaluateSpammer(campaign, auto, label), label)
            }
        File(outDir, "summary.md").writeText(summary)
        File(outDir, "aftermath.md").writeText(aftermathSection(runs))
        println(summary)
        println("Balance report: ${runs.size} runs in ${(System.nanoTime() - started) / 1_000_000_000}s, written to ${outDir.absolutePath}")
        assertTrue(runs.all { it.rows.isNotEmpty() }, "a run recorded no turns; check balance.from/balance.to")
    }

    /** N3 firing distribution (info only, kept out of summary.md so the judged report stays comparable): per run and by category. */
    private fun aftermathSection(runs: List<RunResult>): String {
        fun phase(name: String, rows: (RunResult) -> List<TurnRow>): String {
            val scheduled = runs.map { r -> rows(r).sumOf { it.aftermathScheduled } }
            val fired = runs.map { r -> rows(r).count { it.followup } }
            val byCategory = runs.flatMap { r -> rows(r).filter { it.followup }.map { it.crisisCategory } }.groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }.joinToString(" / ") { "${it.key} ${it.value}" }
            return "| $name | ${"%.1f".format(scheduled.average())} (${scheduled.minOrNull()}-${scheduled.maxOrNull()}) | " +
                "${"%.1f".format(fired.average())} (${fired.minOrNull()}-${fired.maxOrNull()}) | $byCategory |"
        }
        val campaign = phase("T1-120") { r -> r.rows.filter { it.turn <= BalanceMetrics.CAMPAIGN_TURNS } }
        val extended = phase("T121+") { r -> r.rows.filter { it.turn > BalanceMetrics.CAMPAIGN_TURNS } }
        return "# Aftermath (N3)\n\n${runs.size} runs\n\n| Phase | Scheduled per run (min-max) | Fired per run (min-max) | Fired by category (total) |\n" +
            "|---|---|---|---|\n$campaign\n$extended\n"
    }
}
