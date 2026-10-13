package com.ironmillennium.app.balance

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

data class BalanceConfig(
    val nations: List<String>,
    val seeds: List<Long>,
    val from: Int,
    val to: Int,
    val mode: AutoPlayerMode
)

/** [pass] is null when the run range does not cover what the metric needs; [info] rows have no target and are not judged. */
data class MetricResult(val name: String, val value: String, val target: String, val pass: Boolean?, val info: Boolean = false)

/** BALANCE_PLAN.md section 3 metrics over a set of runs, plus the markdown and CSV renderers. */
object BalanceMetrics {

    const val PINNED_STABILITY = 99.5
    const val UNEMPLOYMENT_FLOOR = 1.5
    const val GROWTH_CAP_EXEMPT = "CHN"
    const val MIN_SEEDS_FOR_VARIANCE = 3
    val SEED_SCORE_STDEV_TARGET = 20.0..40.0
    val OFF_MODAL_GRADE_TARGET = 10.0..30.0
    private val ACT_TARGETS = listOf(1 to (60.0..75.0), 2 to (55.0..72.0), 3 to (50.0..70.0), 4 to (40.0..65.0))

    fun actOf(turn: Int): Int = when {
        turn <= 36 -> 1
        turn <= 72 -> 2
        turn <= 104 -> 3
        else -> 4
    }

    fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    fun stdev(values: List<Double>): Double {
        val mean = values.average()
        return sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    }

    /** Calendar-year growth (compounded monthly) for every year whose 12 months are all in the run. */
    fun annualGrowth(run: RunResult): Map<Int, Double> =
        run.rows.groupBy { it.year }
            .filterValues { it.size == 12 }
            .mapValues { (_, rows) -> rows.fold(1.0) { acc, r -> acc * (1.0 + r.gMonthly) } - 1.0 }

    fun maxFloorDwell(run: RunResult): Int {
        var best = 0
        var current = 0
        for (r in run.rows) {
            current = if (r.unemployment <= UNEMPLOYMENT_FLOOR + 1e-9) current + 1 else 0
            best = maxOf(best, current)
        }
        return best
    }

    fun firstPinnedTurn(run: RunResult): Int? = run.rows.firstOrNull { it.stability >= PINNED_STABILITY }?.turn

    fun evaluate(runs: List<RunResult>, mode: AutoPlayerMode = AutoPlayerMode.AUTO): List<MetricResult> {
        val out = ArrayList<MetricResult>()
        val rows = runs.flatMap { it.rows }
        val nations = runs.map { it.nation }.distinct()
        val byNation = runs.groupBy { it.nation }
        fun pct(count: Int, total: Int) = if (total == 0) 0.0 else 100.0 * count / total

        for ((act, range) in ACT_TARGETS) {
            val stab = rows.filter { actOf(it.turn) == act }.map { it.stability }
            out += if (stab.isEmpty()) MetricResult("Act $act median stability", "n/a", fmtRange(range), null)
            else median(stab).let { MetricResult("Act $act median stability", f1(it), fmtRange(range), it in range) }
        }

        val pinned = pct(rows.count { it.stability >= PINNED_STABILITY }, rows.size)
        out += MetricResult("Turns with stability >= $PINNED_STABILITY", "${f1(pinned)}%", "<= 5%", pinned <= 5.0)
        val clamped = pct(rows.count { it.breakdown.opinionClamped }, rows.size)
        out += MetricResult("Turns with opinion clamped", "${f1(clamped)}%", "<= 5%", clamped <= 5.0)

        val ranges = runs.map { r -> r.rows.maxOf { it.stability } - r.rows.minOf { it.stability } }
        val narrow = ranges.count { it < 20.0 }
        out += MetricResult(
            "Per-run stability range (min / median)", "${f1(ranges.min())} / ${f1(median(ranges))}, $narrow of ${runs.size} runs < 20",
            "every run >= 20", narrow == 0
        )

        val lowest = runs.minBy { r -> r.rows.minOf { it.stability } }
        out += MetricResult(
            "Per-run stability min (lowest run, regime-collapse watch)",
            "${f1(lowest.rows.minOf { it.stability })} (${lowest.nation} seed ${lowest.seed}), median of run minima ${f1(median(runs.map { r -> r.rows.minOf { it.stability } }))}",
            "-", null, info = true
        )
        // Worst-stability mode is a stress test where a deliberately bad player may lose; auto mode must never collapse.
        val collapsed = runs.filter { r -> r.rows.any { it.stability <= 0.0 } }
        val collapseText = "${collapsed.size} of ${runs.size}" + collapsed.joinToString("") { " ${it.nation}/${it.seed}" }
        out += if (mode == AutoPlayerMode.WORST_STABILITY) {
            MetricResult("Runs with regime collapse (stability <= 0)", collapseText, "<= 5% of runs", collapsed.size <= 0.05 * runs.size)
        } else {
            MetricResult("Runs with regime collapse (stability <= 0)", collapseText, "0", collapsed.isEmpty())
        }

        val uOffsets =runs.map { r -> median(r.rows.map { it.unemployment - it.naturalUnemployment }) }
        val worstOffset = uOffsets.maxBy { abs(it) }
        out += MetricResult(
            "Unemployment median minus natural rate (worst run)", "${signed(worstOffset)}pp", "within +-1.5pp", abs(worstOffset) <= 1.5
        )
        val dwell = runs.maxOf { maxFloorDwell(it) }
        out += MetricResult("Max consecutive turns at the 1.5% floor", "$dwell", "<= 6", dwell <= 6)

        val annual = runs.associateWith { annualGrowth(it) }
        fun nationValue(nation: String, pick: (Map<Int, Double>) -> Double?): Double? =
            byNation.getValue(nation).mapNotNull { pick(annual.getValue(it)) }.takeIf { it.isNotEmpty() }?.let { median(it) }

        val g2009 = nations.mapNotNull { n -> nationValue(n) { it[2009] }?.let { n to it } }
        out += if (g2009.isEmpty()) MetricResult("Nations with 2009 growth <= 0%", "n/a", ">= 60% of nations", null)
        else g2009.count { it.second <= 0.0 }.let { k ->
            MetricResult("Nations with 2009 growth <= 0%", "$k of ${g2009.size}", ">= 60% of nations", k >= 0.6 * g2009.size)
        }

        // Plan section 3 lets China stay on the growth cap, so CHN is shown but not judged here.
        val worst = nations.filter { it != GROWTH_CAP_EXEMPT }.mapNotNull { n -> nationValue(n) { years -> years.values.minOrNull() }?.let { n to it } }
        val exemptNote = if (GROWTH_CAP_EXEMPT in nations) " ($GROWTH_CAP_EXEMPT exempt)" else ""
        out += if (worst.isEmpty()) MetricResult("Nations with a year of growth <= 1.5%$exemptNote", "n/a", "every nation", null)
        else worst.count { it.second <= 0.015 }.let { k ->
            MetricResult("Nations with a year of growth <= 1.5%$exemptNote", "$k of ${worst.size}", "every nation", k == worst.size)
        }

        val kor = byNation["KOR"].orEmpty().map { annual.getValue(it) }.filter { y -> (2003..2006).all { it in y } }
        out += if (kor.isEmpty()) MetricResult("KOR 2003-06 average growth", "n/a", "<= 6%", null)
        else kor.map { y -> (2003..2006).map { y.getValue(it) }.average() }.average().let {
            MetricResult("KOR 2003-06 average growth", "${f1(it * 100)}%", "<= 6%", it <= 0.06)
        }

        val tense = pct(runs.count { r -> r.rows.any { it.defcon <= 3 } }, runs.size)
        out += MetricResult("Runs with DEFCON <= 3 at least once", "${f1(tense)}%", ">= 50%", tense >= 50.0)

        val coerced = nations.count { n -> byNation.getValue(n).any { r -> r.rows.any { it.coercion.isNotEmpty() } } }
        out += MetricResult("Nations with a coercion event", "$coerced of ${nations.size}", ">= 50% of nations", coerced >= 0.5 * nations.size)

        val grades = runs.groupingBy { it.grade }.eachCount()
        fun share(g: String) = pct(grades[g] ?: 0, runs.size)
        out += MetricResult("Grade S share", "${f1(share("S"))}%", "0%", share("S") == 0.0)
        out += MetricResult("Grade A share", "${f1(share("A"))}%", "<= 20%", share("A") <= 20.0)
        out += MetricResult("Grade B share", "${f1(share("B"))}%", "50-70%", share("B") in 50.0..70.0)
        out += MetricResult("Grade C share", "${f1(share("C"))}%", "10-30%", share("C") in 10.0..30.0)

        for (key in runs.first().subScores.keys) {
            val perNation = nations.map { n -> byNation.getValue(n).map { it.subScores.getValue(key) }.average() }
            out += MetricResult("Sub-score '$key' stdev across nations", f1(stdev(perNation)), "> 10", stdev(perNation) > 10.0)
        }
        out += seedVariance(byNation)
        return out
    }

    /**
     * T3 seed variance: "same nation, same play, score spread about +-30-60" read as the half-range over ~10 seeds,
     * which is about 1.5 stdev for normal noise, so the judged per-nation stdev target is 20-40.
     * "Occasionally one grade apart" is judged as the share of runs off their nation's most common grade; the count of
     * nations with any differing grade only grows with the seed count, so it is shown but not judged.
     */
    private fun seedVariance(byNation: Map<String, List<RunResult>>): List<MetricResult> {
        val multi = byNation.filterValues { group -> group.map { it.seed }.distinct().size >= MIN_SEEDS_FOR_VARIANCE }
        if (multi.isEmpty()) {
            return listOf(
                MetricResult("Per-nation total-score stdev across seeds (median)", "n/a", fmtRange(SEED_SCORE_STDEV_TARGET), null),
                MetricResult("Runs off their nation's most common grade", "n/a", fmtRange(OFF_MODAL_GRADE_TARGET) + "%", null)
            )
        }
        val sds = multi.mapValues { (_, group) -> stdev(group.map { it.score }) }
        val halfRanges = multi.mapValues { (_, group) -> (group.maxOf { it.score } - group.minOf { it.score }) / 2.0 }
        val medianSd = median(sds.values.toList())
        val split = multi.filterValues { group -> group.map { it.grade }.distinct().size > 1 }.keys
        val runCount = multi.values.sumOf { it.size }
        val offModal = multi.values.sumOf { group -> group.size - group.groupingBy { it.grade }.eachCount().values.max() }
        val offModalShare = 100.0 * offModal / runCount
        return listOf(
            MetricResult(
                "Per-nation total-score stdev across seeds (median)",
                "${f1(medianSd)} (min ${f1(sds.values.min())}, max ${f1(sds.values.max())})",
                fmtRange(SEED_SCORE_STDEV_TARGET), medianSd in SEED_SCORE_STDEV_TARGET
            ),
            MetricResult(
                "Per-nation score half-range (max-min)/2 across seeds (median)", f1(median(halfRanges.values.toList())), "-", null, info = true
            ),
            MetricResult(
                "Runs off their nation's most common grade", "${f1(offModalShare)}% ($offModal of $runCount)",
                fmtRange(OFF_MODAL_GRADE_TARGET) + "%", offModalShare in OFF_MODAL_GRADE_TARGET
            ),
            MetricResult("Nations whose grade differs across seeds", "${split.size} of ${multi.size} ${split.joinToString(",")}", "-", null, info = true)
        )
    }

    fun renderMarkdown(config: BalanceConfig, runs: List<RunResult>, metrics: List<MetricResult>): String {
        val sb = StringBuilder()
        sb.appendLine("# Balance report")
        sb.appendLine()
        sb.appendLine(
            "Nations: ${config.nations.joinToString(",")} | seeds: ${config.seeds.joinToString(",")} | " +
                "turns ${config.from}..${config.to} | mode: ${config.mode} | runs: ${runs.size}"
        )
        sb.appendLine()
        sb.appendLine("| Metric | Value | Target | Result |")
        sb.appendLine("|---|---|---|---|")
        for (m in metrics) sb.appendLine("| ${m.name} | ${m.value} | ${m.target} | ${if (m.info) "info" else m.pass?.let { if (it) "PASS" else "FAIL" } ?: "n/a"} |")
        val judged = metrics.filter { it.pass != null }
        sb.appendLine()
        sb.appendLine("${judged.count { it.pass == true }} of ${judged.size} judged metrics pass.")
        sb.appendLine()
        sb.appendLine("## Per nation (medians over seeds)")
        sb.appendLine()
        sb.appendLine("| Nation | Median stab | Min stab | Pinned turns | First stab >= $PINNED_STABILITY | Median U / natural | Max floor dwell | 2009 growth | Worst year | Coercion | Min DEFCON | Grades | Score (mean ± sd) | Sub-scores (mean) |")
        sb.appendLine("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|")
        for ((nation, group) in runs.groupBy { it.nation }) {
            val growth = group.map { annualGrowth(it) }
            val first = group.mapNotNull { firstPinnedTurn(it) }
            sb.appendLine(
                "| $nation " +
                    "| ${f1(median(group.flatMap { r -> r.rows.map { it.stability } }))} " +
                    "| ${f1(group.minOf { r -> r.rows.minOf { it.stability } })} " +
                    "| ${f1(median(group.map { r -> r.rows.count { it.stability >= PINNED_STABILITY }.toDouble() }))} " +
                    "| ${if (first.isEmpty()) "never" else f1(median(first.map { it.toDouble() }))} " +
                    "| ${f1(median(group.flatMap { r -> r.rows.map { it.unemployment } }))} / ${f1(group.first().rows.first().naturalUnemployment)} " +
                    "| ${group.maxOf { maxFloorDwell(it) }} " +
                    "| ${pctOrDash(growth.mapNotNull { it[2009] })} " +
                    "| ${pctOrDash(growth.mapNotNull { it.values.minOrNull() })} " +
                    "| ${group.sumOf { r -> r.rows.count { it.coercion.isNotEmpty() } }} " +
                    "| ${group.minOf { r -> r.rows.minOf { it.defcon } }} " +
                    "| ${group.joinToString("") { it.grade }} " +
                    "| ${f1(group.map { it.score }.average())} ± ${f1(stdev(group.map { it.score }))} " +
                    "| ${group.first().subScores.keys.joinToString(" / ") { k -> f1(group.map { it.subScores.getValue(k) }.average()) }} |"
            )
        }
        return sb.toString()
    }

    /** Columns B1 will fill; written as 0 until the engine's breakdown carries them. */
    val RESERVED_TERMS = listOf("growthSurprise", "opposition")

    /** Term columns = every key the engine recorded (first-seen order), then reserved ones it has not. */
    fun termColumns(run: RunResult): List<String> =
        (run.rows.flatMap { it.breakdown.terms.keys } + RESERVED_TERMS).distinct()

    fun renderCsv(run: RunResult): String {
        val terms = termColumns(run)
        val sb = StringBuilder()
        sb.appendLine(
            (listOf("turn", "year", "stability_open", "opinion_open", "crisis", "choice", "d_stability_crisis", "d_opinion_crisis", "stability", "opinion") +
                terms + listOf("po_unclamped", "po_clamped") +
                listOf("g_monthly", "gdp", "unemployment", "natural_unemployment", "inflation", "tech_tier", "defcon", "coercion", "oil_deficit",
                    "electronics_shortage", "money_bn", "debt_ratio", "political_power", "deterrence", "at_war")).joinToString(",")
        )
        for (r in run.rows) {
            val p = r.breakdown
            sb.appendLine(
                (listOf(
                    r.turn.toString(), r.year.toString(), d(r.stabilityOpen, 2), d(r.opinionOpen, 2), r.crisisId, r.choiceId,
                    d(r.dStabilityCrisis, 2), d(r.dOpinionCrisis, 2), d(r.stability, 2), d(r.opinion, 2)
                ) + terms.map { d(p.terms[it] ?: 0.0, 4) } + listOf(
                    d(p.opinionUnclamped, 3), p.opinionClamped.toString(),
                    d(r.gMonthly, 5), d(r.gdp / 1e9, 2), d(r.unemployment, 3), d(r.naturalUnemployment, 2), d(r.inflation, 4),
                    r.techTier.toString(), r.defcon.toString(), r.coercion, d(r.oilDeficit, 3),
                    d(r.electronicsShortage, 3), d(r.moneyBillions, 2), d(r.debtRatio, 3), d(r.politicalPower, 1),
                    d(r.deterrence, 3), r.atWar.toString()
                )).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun fmtRange(r: ClosedFloatingPointRange<Double>) = "${r.start.toInt()}-${r.endInclusive.toInt()}"
    private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)
    // "+ 0.0" turns -0.0 into 0.0 so the CSV never prints "-0.000".
    private fun d(v: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", v + 0.0)
    private fun signed(v: Double) = String.format(Locale.US, "%+.1f", v)
    private fun pctOrDash(values: List<Double>) = if (values.isEmpty()) "-" else "${f1(median(values) * 100)}%"
}
