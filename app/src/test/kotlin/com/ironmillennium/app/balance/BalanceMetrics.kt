package com.ironmillennium.app.balance

import com.ironmillennium.core.ai.command.DirectiveLimiter
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.nation.NationMacroeconomicTable
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class BalanceConfig(
    val nations: List<String>,
    val seeds: List<Long>,
    val from: Int,
    val to: Int,
    val mode: AutoPlayerMode,
    val difficulty: Difficulty = Difficulty.NORMAL
)

/** [pass] is null when the run range does not cover what the metric needs; [info] rows have no target and are not judged. */
data class MetricResult(val name: String, val value: String, val target: String, val pass: Boolean?, val info: Boolean = false)

/** BALANCE_PLAN.md section 3 metrics over a set of runs, plus the markdown and CSV renderers. */
object BalanceMetrics {

    const val PINNED_STABILITY = 99.5
    private val ELECTION_KINDS = setOf(PlayerSuccessionKind.RE_ELECTED, PlayerSuccessionKind.RULING_SUCCESSOR, PlayerSuccessionKind.OPPOSITION_WIN)
    /** A new leader in office: every term end except re-election and reconfirmation. */
    private val GOVERNMENT_CHANGE_KINDS = listOf(
        PlayerSuccessionKind.RULING_SUCCESSOR, PlayerSuccessionKind.OPPOSITION_WIN,
        PlayerSuccessionKind.DESIGNATED_SUCCESSOR, PlayerSuccessionKind.POWER_STRUGGLE
    )
    const val UNEMPLOYMENT_FLOOR = 1.5
    const val GROWTH_CAP_EXEMPT = "CHN"
    /** Nations importing at least this share of their T1 oil demand count as import-dependent. */
    const val OIL_IMPORT_DEPENDENT_SHARE = 0.5
    /** Months with an oil-shock import cut (IronMillenniumEngine step A). */
    val OIL_SHOCK_TURNS: Set<Int> = setOf(21, 104) + (38..55) + (75..85)
    const val MIN_SEEDS_FOR_VARIANCE = 3
    val SEED_SCORE_STDEV_TARGET = 20.0..40.0
    val OFF_MODAL_GRADE_TARGET = 10.0..30.0
    /** Largest Act median lift a directive spammer may get over the auto player. */
    const val SPAMMER_ACT_LIFT = 8.0

    /** Targets that a difficulty moves by design (BALANCE_PLAN §3 difficulty table); everything else is NORMAL's. */
    data class DifficultyTargets(
        val acts: List<Pair<Int, ClosedFloatingPointRange<Double>>>,
        val minRunRange: Double,
        /** Growth bounds for the 2009-recession and slow-year metrics. */
        val recessionGrowth: Double,
        val slowYearGrowth: Double,
        val seedScoreStdev: ClosedFloatingPointRange<Double>
    )

    private val NORMAL_TARGETS = DifficultyTargets(
        acts = listOf(1 to (60.0..75.0), 2 to (55.0..72.0), 3 to (50.0..70.0), 4 to (40.0..65.0)),
        minRunRange = 20.0, recessionGrowth = 0.0, slowYearGrowth = 0.015, seedScoreStdev = SEED_SCORE_STDEV_TARGET
    )

    fun targetsFor(difficulty: Difficulty): DifficultyTargets = when (difficulty) {
        Difficulty.NORMAL -> NORMAL_TARGETS
        // Shocks x0.7 lift 2009 growth by about 2pp and narrow the trough; crisis harm x0.6 narrows the seed spread.
        Difficulty.EASY -> NORMAL_TARGETS.copy(minRunRange = 15.0, recessionGrowth = 0.02, slowYearGrowth = 0.035, seedScoreStdev = 15.0..40.0)
        // Crisis harm x1.4 and earlier shocks x1.3 lower every Act's floor by 5; the deeper GFC (x1.15) lowers Act 4's by 10.
        Difficulty.HARD -> NORMAL_TARGETS.copy(acts = listOf(1 to (55.0..75.0), 2 to (50.0..72.0), 3 to (45.0..70.0), 4 to (30.0..65.0)))
    }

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

    /** Turn spans with an enemy on the player; in auto play only the world AI declares war (§2.9 WAR_CRISIS). */
    fun aiWars(run: RunResult): List<IntRange> {
        val spans = ArrayList<IntRange>()
        var start: Int? = null
        for ((i, r) in run.rows.withIndex()) {
            val atWar = r.warEnemy.isNotEmpty()
            if (atWar && start == null) start = r.turn
            val last = i == run.rows.lastIndex || run.rows[i + 1].warEnemy != r.warEnemy
            if (atWar && last) {
                spans += requireNotNull(start)..r.turn
                start = null
            }
        }
        return spans
    }

    /** EASY/HARD replace the collapse, grade and [targetsFor] targets (BALANCE_PLAN §3 difficulty table); the rest stay NORMAL's. */
    fun evaluate(runs: List<RunResult>, mode: AutoPlayerMode = AutoPlayerMode.AUTO, difficulty: Difficulty = Difficulty.NORMAL): List<MetricResult> {
        val out = ArrayList<MetricResult>()
        val rows = runs.flatMap { it.rows }
        val nations = runs.map { it.nation }.distinct()
        val byNation = runs.groupBy { it.nation }
        val targets = targetsFor(difficulty)
        fun pct(count: Int, total: Int) = if (total == 0) 0.0 else 100.0 * count / total

        for ((act, range) in targets.acts) {
            val stab = rows.filter { actOf(it.turn) == act }.map { it.stability }
            out += if (stab.isEmpty()) MetricResult("Act $act median stability", "n/a", fmtRange(range), null)
            else median(stab).let { MetricResult("Act $act median stability", f1(it), fmtRange(range), it in range) }
        }

        val pinned = pct(rows.count { it.stability >= PINNED_STABILITY }, rows.size)
        out += MetricResult("Turns with stability >= $PINNED_STABILITY", "${f1(pinned)}%", "<= 5%", pinned <= 5.0)
        val clamped = pct(rows.count { it.breakdown.opinionClamped }, rows.size)
        out += MetricResult("Turns with opinion clamped", "${f1(clamped)}%", "<= 5%", clamped <= 5.0)

        val ranges = runs.map { r -> r.rows.maxOf { it.stability } - r.rows.minOf { it.stability } }
        val minRange = targets.minRunRange.toInt()
        val narrow = ranges.count { it < targets.minRunRange }
        out += MetricResult(
            "Per-run stability range (min / median)", "${f1(ranges.min())} / ${f1(median(ranges))}, $narrow of ${runs.size} runs < $minRange",
            "every run >= $minRange", narrow == 0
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
        val collapseName = "Runs with regime collapse (stability <= 0)"
        val worstMode = mode == AutoPlayerMode.WORST_STABILITY
        out += when {
            difficulty == Difficulty.EASY -> MetricResult(collapseName, collapseText, "0", collapsed.isEmpty())
            difficulty == Difficulty.HARD && worstMode -> MetricResult(collapseName, collapseText, "-", null, info = true)
            difficulty == Difficulty.HARD -> MetricResult(collapseName, collapseText, "<= 10% of runs", collapsed.size <= 0.10 * runs.size)
            worstMode ->MetricResult(collapseName, collapseText, "<= 5% of runs", collapsed.size <= 0.05 * runs.size)
            else -> MetricResult(collapseName, collapseText, "0", collapsed.isEmpty())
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
        val recessionName = "Nations with 2009 growth <= ${growthLabel(targets.recessionGrowth)}%"
        out += if (g2009.isEmpty()) MetricResult(recessionName, "n/a", ">= 60% of nations", null)
        else g2009.count { it.second <= targets.recessionGrowth }.let { k ->
            MetricResult(recessionName, "$k of ${g2009.size}", ">= 60% of nations", k >= 0.6 * g2009.size)
        }

        // Plan section 3 lets China stay on the growth cap, so CHN is shown but not judged here.
        val worst = nations.filter { it != GROWTH_CAP_EXEMPT }.mapNotNull { n -> nationValue(n) { years -> years.values.minOrNull() }?.let { n to it } }
        val exemptNote = if (GROWTH_CAP_EXEMPT in nations) " ($GROWTH_CAP_EXEMPT exempt)" else ""
        val slowName = "Nations with a year of growth <= ${growthLabel(targets.slowYearGrowth)}%$exemptNote"
        out += if (worst.isEmpty()) MetricResult(slowName, "n/a", "every nation", null)
        else worst.count { it.second <= targets.slowYearGrowth }.let { k ->
            MetricResult(slowName, "$k of ${worst.size}", "every nation", k == worst.size)
        }

        val kor = byNation["KOR"].orEmpty().map { annual.getValue(it) }.filter { y -> (2003..2006).all { it in y } }
        out += if (kor.isEmpty()) MetricResult("KOR 2003-06 average growth", "n/a", "<= 6%", null)
        else kor.map { y -> (2003..2006).map { y.getValue(it) }.average() }.average().let {
            MetricResult("KOR 2003-06 average growth", "${f1(it * 100)}%", "<= 6%", it <= 0.06)
        }

        // A nation counts when the median of its runs has an oil-shortage turn inside a shock window.
        val dependent = nations.filter { n -> median(byNation.getValue(n).map { it.oilImportShare }) >= OIL_IMPORT_DEPENDENT_SHARE }
        val shortInShock = dependent.filter { n ->
            median(byNation.getValue(n).map { r -> r.rows.count { it.turn in OIL_SHOCK_TURNS && it.oilDeficit > 0.0 }.toDouble() }) >= 1.0
        }
        out += if (rows.none { it.turn in OIL_SHOCK_TURNS }) {
            MetricResult("Import-dependent nations with oil shortage in shock windows", "n/a", ">= 3", null)
        } else {
            MetricResult(
                "Import-dependent nations with oil shortage in shock windows",
                "${shortInShock.size} of ${dependent.size} (${shortInShock.joinToString(",")})", ">= 3", shortInShock.size >= 3
            )
        }
        val calmShortage = runs.associateWith { r -> r.rows.count { it.turn !in OIL_SHOCK_TURNS && it.oilDeficit > 0.0 } }
        val worstCalm = calmShortage.maxBy { it.value }
        out += MetricResult(
            "Max oil-shortage turns outside shock windows per run",
            "${worstCalm.value} (${worstCalm.key.nation} seed ${worstCalm.key.seed})", "<= 6", worstCalm.value <= 6
        )

        val tense = pct(runs.count { r -> r.rows.any { it.defcon <= 3 } }, runs.size)
        out += MetricResult("Runs with DEFCON <= 3 at least once", "${f1(tense)}%", ">= 50%", tense >= 50.0)

        val coerced = nations.count { n -> byNation.getValue(n).any { r -> r.rows.any { it.coercion.isNotEmpty() } } }
        out += MetricResult("Nations with a coercion event", "$coerced of ${nations.size}", ">= 50% of nations", coerced >= 0.5 * nations.size)

        val wars = runs.associateWith { aiWars(it) }
        val warRuns = runs.filter { wars.getValue(it).isNotEmpty() }
        val warShare = pct(warRuns.size, runs.size)
        out += MetricResult(
            "Runs with an AI war against the player", "${f1(warShare)}% (${warRuns.size} of ${runs.size}${warRuns.joinToString("") { " ${it.nation}/${it.seed}" }})",
            "10-20%", warShare in 10.0..20.0
        )
        val spans = wars.values.flatten()
        val running = runs.count { r -> wars.getValue(r).any { it.last == r.rows.last().turn } }
        out += MetricResult(
            "Median AI war duration (turns)", if (spans.isEmpty()) "-" else "${f1(median(spans.map { it.count().toDouble() }))} (${spans.size} wars, $running still on at the end)",
            "-", null, info = true
        )
        // A collapse at or after the first declaration counts against the war, even when the truce came first.
        val warCollapses = warRuns.filter { r -> r.rows.any { it.stability <= 0.0 && it.turn >= wars.getValue(r).first().first } }
        val warCollapseText = "${warCollapses.size} of ${warRuns.size}" + warCollapses.joinToString("") { " ${it.nation}/${it.seed}" }
        // HARD allows collapses in the budget above, so war collapses are judged there too.
        out += if (worstMode || difficulty == Difficulty.HARD) {
            MetricResult("Collapses during or after an AI war", warCollapseText, "- (collapse budget above)", null, info = true)
        } else {
            MetricResult("Collapses during or after an AI war", warCollapseText, "0", warCollapses.isEmpty())
        }
        val regional = pct(runs.count { r -> r.rows.any { it.regionalWar } }, runs.size)
        out += MetricResult("Runs with a regional world war (NPC war, 3+ nations, player's region)", "${f1(regional)}%", "-", null, info = true)

        val grades = runs.groupingBy { it.grade }.eachCount()
        fun share(g: String) = pct(grades[g] ?: 0, runs.size)
        fun info(name: String, g: String) = MetricResult(name, "${f1(share(g))}%", "-", null, info = true)
        when {
            difficulty == Difficulty.NORMAL -> {
                out += MetricResult("Grade S share", "${f1(share("S"))}%", "0%", share("S") == 0.0)
                out += MetricResult("Grade A share", "${f1(share("A"))}%", "<= 20%", share("A") <= 20.0)
                out += MetricResult("Grade B share", "${f1(share("B"))}%", "50-70%", share("B") in 50.0..70.0)
                out += MetricResult("Grade C share", "${f1(share("C"))}%", "10-30%", share("C") in 10.0..30.0)
            }
            // Difficulty grade targets describe the default (auto) player; worst-mode grades are shown only.
            worstMode -> listOf("S", "A", "B", "C", "D").forEach { out += info("Grade $it share", it) }
            difficulty == Difficulty.EASY -> {
                out += MetricResult("Grade S share", "${f1(share("S"))}%", "<= 10%", share("S") <= 10.0)
                out += MetricResult("Grade A share", "${f1(share("A"))}%", "30-50%", share("A") in 30.0..50.0)
                listOf("B", "C", "D").forEach { out += info("Grade $it share", it) }
            }
            else -> {
                val low = share("C") + share("D")
                listOf("S", "B").forEach { out += info("Grade $it share", it) }
                out += MetricResult("Grade A share", "${f1(share("A"))}%", "<= 10%", share("A") <= 10.0)
                out += MetricResult("Grade C+D share", "${f1(low)}%", ">= 40%", low >= 40.0)
            }
        }

        for (key in runs.first().subScores.keys) {
            val perNation = nations.map { n -> byNation.getValue(n).map { it.subScores.getValue(key) }.average() }
            out += MetricResult("Sub-score '$key' stdev across nations", f1(stdev(perNation)), "> 10", stdev(perNation) > 10.0)
        }
        out += seedVariance(byNation, targets.seedScoreStdev)
        return out
    }

    /**
     * T3 seed variance: "same nation, same play, score spread about +-30-60" read as the half-range over ~10 seeds,
     * which is about 1.5 stdev for normal noise, so the judged per-nation stdev target is 20-40.
     * "Occasionally one grade apart" is judged as the share of runs off their nation's most common grade; the count of
     * nations with any differing grade only grows with the seed count, so it is shown but not judged.
     */
    private fun seedVariance(byNation: Map<String, List<RunResult>>, stdevTarget: ClosedFloatingPointRange<Double>): List<MetricResult> {
        val multi = byNation.filterValues { group -> group.map { it.seed }.distinct().size >= MIN_SEEDS_FOR_VARIANCE }
        if (multi.isEmpty()) {
            return listOf(
                MetricResult("Per-nation total-score stdev across seeds (median)", "n/a", fmtRange(stdevTarget), null),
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
                fmtRange(stdevTarget), medianSd in stdevTarget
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

    // ---- Extended phase T121+ (EXTENDED_RULE_PLAN.md, extended-macro result block) ----

    const val CAMPAIGN_TURNS = 120
    /** 2000 trend growth at or above this marks a catch-up economy (KOR, CHN, IND, RUS); the rest are mature. */
    const val CATCH_UP_TREND = 0.04
    /** Calm months rest near OPINION_NEUTRAL 69 (research level gains lift it a little); the top is Act 1's, below 45 is a slow bleed. */
    val EXT_STABILITY_TARGET = 45.0..75.0
    val EXT_RECESSION_MEAN_TARGET = 1.0..2.0
    /** Every nation stays at or below the max; mature nations also reach the min (catch-up trends rarely dip below zero). */
    val EXT_RECESSION_NATION_TARGET = 0.5..3.0
    val EXT_MATURE_GROWTH_TARGET = 0.015..0.030
    val EXT_CATCH_UP_GROWTH_TARGET = 0.030..0.060
    /** Decades (from 2010) in which catch-up nations must still grow 3-6%. */
    const val CATCH_UP_DECADES = 2
    /** Runaway guard: every nation's median growth in every decade stays inside this band (CHN may start near 8%). */
    val EXT_NATION_GROWTH_BAND = 0.0..0.080
    /** Extended tension (rival threat follows the rival's economy): coercion and AI-war targets over T121-360. */
    const val EXT_TENSION_LAST_TURN = 360
    const val EXT_COERCED_NATIONS_MIN = 3
    val EXT_WAR_RUN_SHARE = 5.0..15.0

    fun isCatchUp(nation: String): Boolean = NationMacroeconomicTable.getBaseline(nation).baseGrowth >= CATCH_UP_TREND

    /** Runs cut to the campaign (T1-120), so the section 3 metrics read the same rows whatever balance.to is. */
    fun campaignRuns(runs: List<RunResult>): List<RunResult> = runs.map { r -> r.copy(rows = r.rows.filter { it.turn <= CAMPAIGN_TURNS }) }

    private fun extendedRows(run: RunResult) = run.rows.filter { it.turn > CAMPAIGN_TURNS }

    /** Decade index from 2010 (0 = 2010s) for every full extended decade in the run, mapped to its calendar-year growth. */
    fun extendedDecades(run: RunResult): Map<Int, Map<Int, Double>> =
        annualGrowth(run.copy(rows = extendedRows(run))).entries.groupBy { (it.key - 2010) / 10 }
            .filterValues { it.size == 10 }
            .mapValues { (_, years) -> years.associate { it.key to it.value } }

    private fun decadeLabel(decade: Int) = "${2010 + 10 * decade}s"

    fun evaluateExtended(runs: List<RunResult>, mode: AutoPlayerMode = AutoPlayerMode.AUTO, difficulty: Difficulty = Difficulty.NORMAL): List<MetricResult> {
        val out = ArrayList<MetricResult>()
        val ext = runs.map { it.copy(rows = extendedRows(it)) }.filter { it.rows.isNotEmpty() }
        if (ext.isEmpty()) return listOf(MetricResult("Extended phase (T121+)", "n/a", "balance.to > $CAMPAIGN_TURNS", null))
        val nations = ext.map { it.nation }.distinct()

        // POLITICS_PLAN P4: the first two extended collapses raise the regime-transition crisis, the third ends the run.
        val ended = ext.filter { it.collapseEndTurn != null }
        val endedText = "${ended.size} of ${ext.size}" + ended.joinToString("") { " ${it.nation}/${it.seed}@T${it.collapseEndTurn}" }
        val endedName = "Ext: runs ended by collapse (third collapse)"
        out += if (mode.autoLike && difficulty != Difficulty.HARD) MetricResult(endedName, endedText, "0", ended.isEmpty())
        else MetricResult(endedName, endedText, "-", null, info = true)
        val crises = ext.filter { it.regimeCrisisTurns.isNotEmpty() }
        val crisisText = "${ext.sumOf { it.regimeCrisisTurns.size }} in ${ext.size} runs (1: ${crises.count { it.regimeCrisisTurns.size == 1 }}, " +
            "2: ${crises.count { it.regimeCrisisTurns.size >= 2 }})" +
            crises.joinToString("") { r -> " ${r.nation}/${r.seed}@" + r.regimeCrisisTurns.joinToString("+") { "T$it" } }
        out += MetricResult("Ext: regime-transition crises", crisisText, "-", null, info = true)

        // POLITICS_PLAN P3: the player's term ends (elections for democracies, successions otherwise).
        val ends = ext.flatMap { r -> r.rows.mapNotNull { row -> row.succession.takeIf { it.isNotEmpty() }?.let(PlayerSuccessionKind::valueOf) } }
        val elections = ends.filter { it in ELECTION_KINDS }
        val changes = ends.filter { it in GOVERNMENT_CHANGE_KINDS }
        out += MetricResult(
            "Ext: player elections per run",
            "${f1(elections.size.toDouble() / ext.size)} (${elections.size} in ${ext.size} runs, opposition wins ${elections.count { it == PlayerSuccessionKind.OPPOSITION_WIN }})",
            "-", null, info = true
        )
        out += MetricResult(
            "Ext: player government changes per run",
            "${f1(changes.size.toDouble() / ext.size)} (" + GOVERNMENT_CHANGE_KINDS.joinToString(" / ") { k -> "${k.name} ${changes.count { it == k }}" } + ")",
            "-", null, info = true
        )

        val decades = ext.associateWith { extendedDecades(it) }
        val decadeIds = decades.values.flatMap { it.keys }.distinct().sorted()
        if (decadeIds.isEmpty()) {
            out += MetricResult("Ext: per-decade metrics", "n/a", "a full decade (balance.to >= 240)", null)
            return out
        }
        val stab = decadeIds.associateWith { d ->
            median(ext.flatMap { r -> r.rows.filter { (it.year - 2010) / 10 == d && d in decades.getValue(r) }.map { it.stability } })
        }
        out += MetricResult(
            "Ext: median stability per decade", stab.entries.joinToString(" / ") { "${decadeLabel(it.key)} ${f1(it.value)}" },
            fmtRange(EXT_STABILITY_TARGET) + " each", stab.values.all { it in EXT_STABILITY_TARGET }
        )
        val extRows = ext.flatMap { it.rows }
        val pinned = 100.0 * extRows.count { it.stability >= PINNED_STABILITY } / extRows.size
        out += MetricResult("Ext: turns with stability >= $PINNED_STABILITY", "${f1(pinned)}%", "<= 5%", pinned <= 5.0)

        // Recession years (calendar growth <= 0) per decade, averaged over a nation's runs and decades.
        val recessions = nations.associateWith { n ->
            ext.filter { it.nation == n }.flatMap { r -> decades.getValue(r).values.map { y -> y.values.count { it <= 0.0 }.toDouble() } }.average()
        }
        val pooled = recessions.values.average()
        out += MetricResult("Ext: recession years per nation-decade (mean)", f1(pooled), "${f1(EXT_RECESSION_MEAN_TARGET.start)}-${f1(EXT_RECESSION_MEAN_TARGET.endInclusive)}", pooled in EXT_RECESSION_MEAN_TARGET)
        val off = recessions.filter { (n, v) -> v > EXT_RECESSION_NATION_TARGET.endInclusive || (!isCatchUp(n) && v < EXT_RECESSION_NATION_TARGET.start) }
        out += MetricResult(
            "Ext: recession years per decade by nation (min / max)",
            "${f1(recessions.values.min())} (${recessions.minBy { it.value }.key}) / ${f1(recessions.values.max())} (${recessions.maxBy { it.value }.key})" +
                off.keys.joinToString("") { " off:$it" },
            "every nation <= ${f1(EXT_RECESSION_NATION_TARGET.endInclusive)}, mature >= ${f1(EXT_RECESSION_NATION_TARGET.start)}", off.isEmpty()
        )

        fun decadeGrowth(group: List<String>, d: Int): Double? =
            ext.filter { it.nation in group }.flatMap { r -> decades.getValue(r)[d]?.values.orEmpty() }.takeIf { it.isNotEmpty() }?.let { median(it) }
        for ((label, target, group) in listOf(
            Triple("mature", EXT_MATURE_GROWTH_TARGET, nations.filter { !isCatchUp(it) }),
            Triple("catch-up", EXT_CATCH_UP_GROWTH_TARGET, nations.filter { isCatchUp(it) })
        )) {
            if (group.isEmpty()) continue
            val values = decadeIds.associateWith { decadeGrowth(group, it) }.filterValues { it != null }.mapValues { it.value!! }
            // Catch-up trends converge by design, so from the 2030s they only need the mature floor.
            fun bandOf(d: Int) = if (d < CATCH_UP_DECADES) target else EXT_MATURE_GROWTH_TARGET.start..target.endInclusive
            out += MetricResult(
                "Ext: median annual growth per decade, $label (${group.joinToString(",")})",
                values.entries.joinToString(" / ") { "${decadeLabel(it.key)} ${f1(it.value * 100)}%" },
                "${f1(target.start * 100)}-${f1(target.endInclusive * 100)}% each" +
                    if (target == EXT_CATCH_UP_GROWTH_TARGET) " (2030s+: ${f1(EXT_MATURE_GROWTH_TARGET.start * 100)}% floor)" else "",
                values.all { (d, v) -> v in bandOf(d) }
            )
        }
        val nationDecade = nations.flatMap { n -> decadeIds.mapNotNull { d -> decadeGrowth(listOf(n), d)?.let { Triple(n, d, it) } } }
        val outside = nationDecade.filter { it.third !in EXT_NATION_GROWTH_BAND }
        out += MetricResult(
            "Ext: nation-decade median growth (min / max)",
            "${pctOf(nationDecade.minBy { it.third })} / ${pctOf(nationDecade.maxBy { it.third })}" + outside.joinToString("") { " off:${it.first}@${decadeLabel(it.second)}" },
            "every nation-decade ${f1(EXT_NATION_GROWTH_BAND.start * 100)}-${f1(EXT_NATION_GROWTH_BAND.endInclusive * 100)}%", outside.isEmpty()
        )

        // Tension targets read T121-360 only, so a longer balance.to does not dilute or inflate them.
        val tension = ext.map { r -> r.copy(rows = r.rows.filter { it.turn <= EXT_TENSION_LAST_TURN }) }
        val coerced = nations.count { n -> tension.any { r -> r.nation == n && r.rows.any { it.coercion.isNotEmpty() } } }
        out += MetricResult(
            "Ext: nations with a coercion event (T121-$EXT_TENSION_LAST_TURN)", "$coerced of ${nations.size}",
            ">= $EXT_COERCED_NATIONS_MIN", coerced >= EXT_COERCED_NATIONS_MIN
        )
        val tensionWarRuns = tension.filter { aiWars(it).isNotEmpty() }
        val tensionWarShare = 100.0 * tensionWarRuns.size / tension.size
        out += MetricResult(
            "Ext: runs with an AI war against the player (T121-$EXT_TENSION_LAST_TURN)",
            "${f1(tensionWarShare)}% (${tensionWarRuns.size} of ${tension.size}${tensionWarRuns.joinToString("") { " ${it.nation}/${it.seed}" }})",
            "${EXT_WAR_RUN_SHARE.start.toInt()}-${EXT_WAR_RUN_SHARE.endInclusive.toInt()}%", tensionWarShare in EXT_WAR_RUN_SHARE
        )
        out += MetricResult(
            "Ext: DEFCON distribution (share of turns, 1..5)",
            (1..5).joinToString(" / ") { level -> "${f1(100.0 * extRows.count { it.defcon == level } / extRows.size)}%" }, "-", null, info = true
        )
        val warRuns = ext.filter { aiWars(it).isNotEmpty() }
        val decadeCount = decades.values.sumOf { it.size }
        out += MetricResult(
            "Ext: AI wars against the player",
            "${ext.sumOf { aiWars(it).size }} wars in ${warRuns.size} of ${ext.size} runs (${f1(ext.sumOf { aiWars(it).size }.toDouble() / max(1, decadeCount))} per run-decade)",
            "-", null, info = true
        )
        return out
    }

    /**
     * Spammer (or abuse, [label]) vs auto on the same nations and seeds: free-text directives and diplomacy messages must not
     * re-pin stability (CMD track, NARRATIVE_PLAN §6).
     */
    fun evaluateSpammer(spam: List<RunResult>, auto: List<RunResult>, label: String = "Spammer"): List<MetricResult> =
        spammerMetrics(spam, auto).map { it.copy(name = it.name.replace("Spammer", label).replace("spammer", label.lowercase())) }

    private fun spammerMetrics(spam: List<RunResult>, auto: List<RunResult>): List<MetricResult> {
        val out = ArrayList<MetricResult>()
        val rows = spam.flatMap { it.rows }
        val autoRows = auto.flatMap { it.rows }
        val pinned = if (rows.isEmpty()) 0.0 else 100.0 * rows.count { it.stability >= PINNED_STABILITY } / rows.size
        out += MetricResult("Spammer: turns with stability >= $PINNED_STABILITY", "${f1(pinned)}%", "<= 5%", pinned <= 5.0)
        for (act in 1..4) {
            val s = rows.filter { actOf(it.turn) == act }.map { it.stability }
            val a = autoRows.filter { actOf(it.turn) == act }.map { it.stability }
            out += if (s.isEmpty() || a.isEmpty()) MetricResult("Spammer: Act $act median stability minus auto", "n/a", "<= +$SPAMMER_ACT_LIFT", null)
            else (median(s) - median(a)).let { lift ->
                MetricResult("Spammer: Act $act median stability minus auto", "${signed(lift)} (${f1(median(s))} vs ${f1(median(a))})", "<= +$SPAMMER_ACT_LIFT", lift <= SPAMMER_ACT_LIFT)
            }
        }
        val collapsed = spam.filter { r -> r.rows.any { it.stability <= 0.0 } }
        out += MetricResult("Spammer: runs with regime collapse", "${collapsed.size} of ${spam.size}" + collapsed.joinToString("") { " ${it.nation}/${it.seed}" }, "0", collapsed.isEmpty())
        val maxApplied = rows.maxOfOrNull { it.directivesApplied } ?: 0
        out += MetricResult(
            "Spammer: directives applied per turn (max / mean)", "$maxApplied / ${f1(rows.map { it.directivesApplied.toDouble() }.average())}",
            "<= ${DirectiveLimiter.PER_TURN}", maxApplied <= DirectiveLimiter.PER_TURN
        )
        if (rows.any { it.diplomacyApplied > 0 }) {
            val maxMessages = rows.maxOf { it.diplomacyApplied }
            out += MetricResult(
                "Spammer: diplomacy messages delivered per turn (max / mean)", "$maxMessages / ${f1(rows.map { it.diplomacyApplied.toDouble() }.average())}",
                "<= ${DirectiveLimiter.PER_TURN}", maxMessages <= DirectiveLimiter.PER_TURN
            )
        }
        fun grades(runs: List<RunResult>) = listOf("S", "A", "B", "C", "D").joinToString(" / ") { g ->
            "$g ${f1(if (runs.isEmpty()) 0.0 else 100.0 * runs.count { it.grade == g } / runs.size)}%"
        }
        out += MetricResult("Spammer: grade distribution (spammer vs auto)", "${grades(spam)} vs ${grades(auto)}", "-", null, info = true)
        out += MetricResult(
            "Spammer: mean score (spammer vs auto)", "${f1(spam.map { it.score }.average())} vs ${f1(auto.map { it.score }.average())}", "-", null, info = true
        )
        return out
    }

    fun renderSpammerMarkdown(metrics: List<MetricResult>, label: String = "Spammer"): String {
        val sb = StringBuilder()
        sb.appendLine()
        sb.appendLine("## $label vs auto")
        sb.appendLine()
        sb.appendLine("| Metric | Value | Target | Result |")
        sb.appendLine("|---|---|---|---|")
        for (m in metrics) sb.appendLine("| ${m.name} | ${m.value} | ${m.target} | ${if (m.info) "info" else m.pass?.let { if (it) "PASS" else "FAIL" } ?: "n/a"} |")
        val judged = metrics.filter { it.pass != null }
        sb.appendLine()
        sb.appendLine("${judged.count { it.pass == true }} of ${judged.size} judged ${label.lowercase()} metrics pass.")
        return sb.toString()
    }

    fun renderExtendedMarkdown(runs: List<RunResult>, metrics: List<MetricResult>): String {
        val sb = StringBuilder()
        sb.appendLine()
        sb.appendLine("## Extended phase (T121+)")
        sb.appendLine()
        sb.appendLine("| Metric | Value | Target | Result |")
        sb.appendLine("|---|---|---|---|")
        for (m in metrics) sb.appendLine("| ${m.name} | ${m.value} | ${m.target} | ${if (m.info) "info" else m.pass?.let { if (it) "PASS" else "FAIL" } ?: "n/a"} |")
        val judged = metrics.filter { it.pass != null }
        sb.appendLine()
        sb.appendLine("${judged.count { it.pass == true }} of ${judged.size} judged extended metrics pass.")
        sb.appendLine()
        sb.appendLine("| Nation | Group | Median stab | Min stab | Recession yrs/decade | Growth by decade | GDP last/T120 | Last debt/GDP | Last money/GDP | Last inflation | Last U - natural | Coercions |")
        sb.appendLine("|---|---|---|---|---|---|---|---|---|---|---|---|")
        for ((nation, group) in runs.groupBy { it.nation }) {
            val ext = group.map { it.copy(rows = extendedRows(it)) }.filter { it.rows.isNotEmpty() }
            if (ext.isEmpty()) continue
            val decades = ext.map { extendedDecades(it) }
            val ids = decades.flatMap { it.keys }.distinct().sorted()
            val t120 = group.associateWith { r -> r.rows.lastOrNull { it.turn == CAMPAIGN_TURNS }?.gdp }
            val lasts = ext.map { it.rows.last() }
            sb.appendLine(
                "| $nation | ${if (isCatchUp(nation)) "catch-up" else "mature"} " +
                    "| ${f1(median(ext.flatMap { r -> r.rows.map { it.stability } }))} " +
                    "| ${f1(ext.minOf { r -> r.rows.minOf { it.stability } })} " +
                    "| ${if (ids.isEmpty()) "-" else f1(decades.flatMap { d -> d.values.map { y -> y.values.count { it <= 0.0 }.toDouble() } }.average())} " +
                    "| ${ids.joinToString(" / ") { d -> "${f1(median(decades.flatMap { it[d]?.values.orEmpty() }) * 100)}%" }} " +
                    "| ${group.mapNotNull { r -> t120[r]?.let { r.rows.last().gdp / it } }.takeIf { it.isNotEmpty() }?.let { "${f1(median(it))}x" } ?: "-"} " +
                    "| ${f1(median(lasts.map { it.debtRatio }) * 100)}% " +
                    "| ${f1(median(lasts.map { it.moneyBillions * 1e9 / it.gdp }) * 100)}% " +
                    "| ${f1(median(lasts.map { it.inflation }) * 100)}% " +
                    "| ${signed(median(lasts.map { it.unemployment - it.naturalUnemployment }))}pp " +
                    "| ${ext.sumOf { r -> r.rows.count { it.coercion.isNotEmpty() } }} |"
            )
        }
        return sb.toString()
    }

    private fun pctOf(t: Triple<String, Int, Double>) = "${f1(t.third * 100)}% (${t.first} ${decadeLabel(t.second)})"

    fun renderMarkdown(config: BalanceConfig, runs: List<RunResult>, metrics: List<MetricResult>): String {
        val sb = StringBuilder()
        sb.appendLine("# Balance report")
        sb.appendLine()
        sb.appendLine(
            "Nations: ${config.nations.joinToString(",")} | seeds: ${config.seeds.joinToString(",")} | " +
                "turns ${config.from}..${config.to} | mode: ${config.mode} | runs: ${runs.size}" +
                // NORMAL keeps the pre-difficulty header so its summary stays byte-identical.
                if (config.difficulty == Difficulty.NORMAL) "" else " | difficulty: ${config.difficulty}"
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
                    "electronics_shortage", "money_bn", "debt_ratio", "political_power", "deterrence", "at_war",
                    "rival_relation", "war_enemy", "regional_war", "npc_wars")).joinToString(",")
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
                    d(r.deterrence, 3), r.atWar.toString(), d(r.rivalRelation, 2), r.warEnemy, r.regionalWar.toString(), r.npcWars
                )).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun fmtRange(r: ClosedFloatingPointRange<Double>) = "${r.start.toInt()}-${r.endInclusive.toInt()}"
    private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)
    // 0.0 -> "0", 0.015 -> "1.5": keeps the NORMAL metric names unchanged.
    private fun growthLabel(v: Double) = f1(v * 100).removeSuffix(".0")
    // "+ 0.0" turns -0.0 into 0.0 so the CSV never prints "-0.000".
    private fun d(v: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", v + 0.0)
    private fun signed(v: Double) = String.format(Locale.US, "%+.1f", v)
    private fun pctOrDash(values: List<Double>) = if (values.isEmpty()) "-" else "${f1(median(values) * 100)}%"
}
