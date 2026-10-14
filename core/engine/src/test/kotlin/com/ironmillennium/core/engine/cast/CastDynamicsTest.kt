package com.ironmillennium.core.engine.cast

import com.ironmillennium.core.engine.GameData
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** NARRATIVE_PLAN N2 §3.1: the seeded draw, loyalty rules, threshold events and government replacements. */
class CastDynamicsTest {

    private val rules = requireNotNull(CastRules.CURRENT) { "data/cast/cast.json must load" }
    private val seeds = listOf(1L, 7L, 42L, 99L, 2026L, 3L, 13L, 256L, 777L, 1234L)

    private fun draw(seed: Long, nation: NationId = NationId.KOR) = requireNotNull(CastDynamics.draw(nation, seed, rules))

    @Test
    fun everyMajorDrawsSevenDistinctMembersWithTheirRivalsFigure() {
        for (nation in NationId.MAJOR_NATIONS) {
            val cast = draw(5L, nation)
            assertEquals(CastRole.entries.toSet(), cast.members.map { it.role }.toSet(), "$nation")
            assertEquals(7, cast.members.map { it.name }.toSet().size)
            val rival = cast.member(CastRole.RIVAL)!!
            assertEquals(rules.rivals.getValue(nation), rival.nation)
            assertTrue(rival.name in LeaderSuccession.RULES.getValue(rival.nation).castNames)
            for (m in cast.members.filter { it.role != CastRole.RIVAL }) {
                assertTrue(m.name in LeaderSuccession.RULES.getValue(nation).castNames, m.name)
                assertTrue(m.loyalty in rules.loyalty.start && m.influence in rules.loyalty.influence)
            }
        }
    }

    @Test
    fun sameSeedDrawsTheSameCastAndSeedsSpreadTheNames() {
        assertEquals(draw(42L), draw(42L))
        val casts = seeds.map { draw(it).members.map { m -> m.name }.toSet() }
        assertEquals(seeds.size, casts.toSet().size, "every seed draws a different cast")
        val pairs = casts.indices.flatMap { i -> (i + 1 until casts.size).map { j -> casts[i] to casts[j] } }
        val overlap = pairs.map { (a, b) -> (a intersect b).size.toDouble() / a.size }.average()
        println("[N2] KOR cast name overlap across ${seeds.size} seeds: mean pairwise ${"%.3f".format(overlap)}")
        assertTrue(overlap < 0.4, "overlap $overlap")
    }

    @Test
    fun theCastPoolNeverContainsAHistoricalLeaderOrALeaderPoolName() {
        val pool = CastDynamics.poolNameForms()
        val historical = LeaderProfileCatalog.PROFILES.flatMap { CastDynamics.nameForms(it.name) }
        val leaderPool = LeaderSuccession.RULES.values.flatMap { it.names }.flatMap(CastDynamics::nameForms)
        fun squash(s: String) = s.filterNot(Char::isWhitespace).lowercase()
        for (name in pool) {
            for (real in historical + leaderPool) {
                assertTrue(!squash(name).contains(squash(real)) && !squash(real).contains(squash(name)), "$name vs $real")
            }
        }
    }

    @Test
    fun alignedChoicesRaiseLoyaltyAndOpposedOnesLowerItMostInTheMinistersDomain() {
        val base = draw(3L)
        val hawk = base.ministers.first().copy(role = CastRole.DEFENSE, leaning = Leaning.HAWKISH, loyalty = 60.0, loyaltyAnchor = 60.0)
        val dove = hawk.copy(id = 99, role = CastRole.FINANCE, leaning = Leaning.DOVISH, name = "x")
        val cast = base.copy(members = listOf(hawk, dove))
        val after = CastDynamics.applyTurn(cast, CastTurnInput(turn = 2, choice = Leaning.HAWKISH, crisisCategory = "군사"), 1L, rules).cast
        // The choice moves loyalty, then it reverts toward the anchor (60) by the reversion rate.
        fun expected(delta: Double) = (60.0 + delta).let { it + rules.loyalty.reversion * (60.0 - it) }
        assertEquals(expected(rules.loyalty.alignedChoice * rules.loyalty.domainMultiplier), after.member(CastRole.DEFENSE)!!.loyalty, 0.006)
        assertEquals(expected(rules.loyalty.opposedChoice), after.member(CastRole.FINANCE)!!.loyalty, 0.006)
    }

    @Test
    fun takenAdviceRaisesLoyaltyPassedOverAdviceLowersItAndBothAreRecorded() {
        val base = draw(3L)
        val taken = base.ministers.first().copy(role = CastRole.DEFENSE, leaning = Leaning.CENTRIST, loyalty = 60.0, loyaltyAnchor = 60.0)
        val passed = taken.copy(id = 98, role = CastRole.FINANCE, name = "y")
        val silent = taken.copy(id = 97, role = CastRole.INTEL, name = "z")
        val cast = base.copy(members = listOf(taken, passed, silent))
        val input = CastTurnInput(turn = 4, choice = Leaning.HAWKISH, advice = mapOf(taken.id to true, passed.id to false))
        val after = CastDynamics.applyTurn(cast, input, 1L, rules).cast
        fun expected(delta: Double) = (60.0 + delta).let { it + rules.loyalty.reversion * (60.0 - it) }
        assertTrue(rules.loyalty.adviceFollowed > 0.0 && rules.loyalty.adviceIgnored < 0.0, "cast.json sets both advice deltas")
        assertEquals(expected(rules.loyalty.adviceFollowed), after.member(CastRole.DEFENSE)!!.loyalty, 0.006)
        assertEquals(expected(rules.loyalty.adviceIgnored), after.member(CastRole.FINANCE)!!.loyalty, 0.006)
        assertEquals(60.0, after.member(CastRole.INTEL)!!.loyalty, 0.006, "a centrist without advice is untouched")
        assertEquals(AdviceRecord(4, true), after.member(CastRole.DEFENSE)!!.lastAdvice)
        assertEquals(AdviceRecord(4, false), after.member(CastRole.FINANCE)!!.lastAdvice)
        assertNull(after.member(CastRole.INTEL)!!.lastAdvice)
        val later = CastDynamics.applyTurn(after, CastTurnInput(turn = 5), 1L, rules).cast
        assertEquals(AdviceRecord(4, false), later.member(CastRole.FINANCE)!!.lastAdvice, "the record outlives turns without advice")
    }

    @Test
    fun sameSeedGivesTheSameLoyaltyTrajectoryAndEvents() {
        fun run(seed: Long): List<Any> {
            var cast = draw(seed)
            val log = mutableListOf<Any>()
            for (turn in 2..120) {
                val choice = listOf(Leaning.HAWKISH, Leaning.DOVISH, null)[(turn * 7 + seed.toInt()) % 3]
                val result = CastDynamics.applyTurn(cast, CastTurnInput(turn, choice = choice, crisisCategory = "군사", opinionDelta = 1.0), seed, rules)
                cast = result.cast
                log.add(cast)
                log.addAll(result.events)
            }
            return log
        }
        assertEquals(run(9L), run(9L))
        assertNotEquals(run(9L), run(10L))
    }

    @Test
    fun aDisloyalMinisterResignsAndAFormerMinisterReturnsOnALaterVacancy() {
        val start = draw(11L)
        val defense = start.member(CastRole.DEFENSE)!!
        // Influential and disloyal: the threshold roll decides when, the influence decides resignation over dismissal.
        var cast = start.copy(members = start.members.map {
            if (it.id == defense.id) it.copy(loyalty = 20.0, loyaltyAnchor = 20.0, influence = 50.0, influenceAnchor = 50.0) else it
        })
        var resigned: CastEvent? = null
        var turn = 2
        while (resigned == null && turn < 60) {
            val result = CastDynamics.applyTurn(cast, CastTurnInput(turn), 11L, rules)
            cast = result.cast
            resigned = result.events.firstOrNull { it.member.id == defense.id }
            turn++
        }
        assertNotNull(resigned)
        assertEquals(CastEventKind.RESIGNATION, resigned!!.kind)
        assertEquals(mapOf("opinion_delta" to -1.0), resigned.modifiers)
        assertNotEquals(defense.id, cast.member(CastRole.DEFENSE)!!.id)
        assertTrue(cast.former.any { it.member.id == defense.id && it.reason == CastEventKind.RESIGNATION })

        // Push the successor out long after: the resigned minister may come back to the vacancy.
        var returned: CastEvent? = null
        val later = turn + rules.thresholds.returnAfterTurns
        var t = later
        while (returned == null && t < later + 200) {
            val successor = cast.member(CastRole.DEFENSE)!!
            val pushed = cast.copy(members = cast.members.map { if (it.id == successor.id) it.copy(loyalty = 5.0, loyaltyAnchor = 5.0) else it })
            val result = CastDynamics.applyTurn(pushed, CastTurnInput(t), 11L, rules)
            cast = result.cast
            returned = result.events.firstOrNull { it.kind == CastEventKind.RETURN }
            t++
        }
        assertNotNull(returned, "a vacancy must eventually bring the resigned minister back")
        assertEquals(defense.id, returned!!.member.id, "the same person returns, keeping their stored background")
        assertEquals(defense.id, cast.member(CastRole.DEFENSE)!!.id)
        assertEquals(rules.thresholds.returnLoyalty, cast.member(CastRole.DEFENSE)!!.loyalty, 1e-9)
    }

    @Test
    fun lowInfluenceMinistersAreDismissedAndInfluentialTraitorsDefect() {
        val start = draw(17L)
        fun firstEvent(loyalty: Double, influence: Double): CastEventKind {
            var cast = start.copy(members = start.members.map {
                if (it.role == CastRole.INTEL) it.copy(loyalty = loyalty, loyaltyAnchor = loyalty, influence = influence, influenceAnchor = influence) else it
            })
            for (turn in 2..200) {
                val result = CastDynamics.applyTurn(cast, CastTurnInput(turn), 17L, rules)
                result.events.firstOrNull { it.member.role == CastRole.INTEL }?.let { return it.kind }
                cast = result.cast
            }
            error("no event")
        }
        assertEquals(CastEventKind.DISMISSAL, firstEvent(loyalty = 20.0, influence = 30.0))
        assertEquals(CastEventKind.BETRAYAL, firstEvent(loyalty = 5.0, influence = 80.0))
    }

    @Test
    fun aNewGovernmentReplacesEveryMinisterAndAnOppositionWinDrawsANewOppositionLeader() {
        val cast = draw(21L)
        val replaced = CastDynamics.replaceCabinet(cast, 38, 21L, Leaning.DOVISH, emptySet(), rules)
        val newMinisters = replaced.cast.ministers
        assertEquals(4, newMinisters.size)
        assertTrue(newMinisters.none { m -> cast.ministers.any { it.id == m.id || it.name == m.name } })
        assertTrue(newMinisters.all { it.joinedTurn == 38 })
        assertEquals(4, replaced.events.count { it.kind == CastEventKind.CABINET_CHANGE })
        assertEquals(cast.member(CastRole.OPPOSITION), replaced.cast.member(CastRole.OPPOSITION), "the opposition is not part of the cabinet")
        assertEquals(7, replaced.cast.members.map { it.name }.toSet().size)

        val leader = cast.member(CastRole.OPPOSITION)!!
        val won = CastDynamics.oppositionTookPower(replaced.cast, 158, 21L, Leaning.CENTRIST, emptySet(), rules)
        val next = won.cast.member(CastRole.OPPOSITION)!!
        assertNotEquals(leader.name, next.name)
        assertEquals(CastEventKind.TOOK_POWER, won.events.single().kind)
        assertNull(won.cast.members.firstOrNull { it.id == leader.id })
    }

    @Test
    fun anOppositionElectionWinSeatsTheCastsOppositionLeader() {
        val kor = LeaderSuccession.RULES.getValue(NationId.KOR)
        val term = LeaderTerm(name = "가상 현직", ideology = 0.1, generation = 0, termsServed = 1, nextElectionTurn = 158)
        val leader = draw(4L).member(CastRole.OPPOSITION)!!.name
        val losses = (1L..60L).map {
            LeaderSuccession.holdPlayerTerm(kor, term, 158, it, democracy = true, opinion = 5.0, powerStruggle = false, meanRelation = 0.0, oppositionLeader = leader)
        }.filter { it.kind == PlayerSuccessionKind.OPPOSITION_WIN }
        assertTrue(losses.isNotEmpty())
        assertTrue(losses.all { it.next.name == leader && it.next.generation == 1 })
    }

    @Test
    fun theChallengerIdeologyIsTheOneAnOppositionWinGovernsWith() {
        for (nation in listOf(NationId.KOR, NationId.USA, NationId.GBR)) {
            val rule = LeaderSuccession.RULES.getValue(nation)
            for (ideology in listOf(rule.ideologyMin, (rule.ideologyMin + rule.ideologyMax) / 2.0, rule.ideologyMax)) {
                for (seed in seeds) {
                    val term = LeaderTerm(name = "가상 현직", ideology = ideology, generation = 0, termsServed = 1, nextElectionTurn = 150 + seed.toInt() % 40)
                    val held = LeaderSuccession.holdPlayerTerm(rule, term, term.nextElectionTurn, seed, democracy = true, opinion = 0.0, powerStruggle = false, meanRelation = 0.0)
                    if (held.kind != PlayerSuccessionKind.OPPOSITION_WIN) continue
                    assertEquals(held.next.ideology, LeaderSuccession.challengerIdeology(rule, term, seed), 1e-12, "$nation $ideology $seed")
                }
            }
        }
        val aligned = CastDynamics.alignOpposition(draw(4L), Leaning.HAWKISH)
        assertEquals(Leaning.HAWKISH, aligned.member(CastRole.OPPOSITION)!!.leaning)
        assertEquals(draw(4L).members.filter { it.role != CastRole.OPPOSITION }, aligned.members.filter { it.role != CastRole.OPPOSITION })
    }

    @Test
    fun theScienceMinisterIsAFreePoolNameRedrawnWithEachCabinetAndKeptAsPast() {
        val cast = draw(21L)
        val science = requireNotNull(cast.science)
        assertTrue(science in LeaderSuccession.RULES.getValue(NationId.KOR).castNames)
        assertTrue(cast.members.none { it.name == science })
        val replaced = CastDynamics.replaceCabinet(cast, 38, 21L, Leaning.DOVISH, emptySet(), rules).cast
        val next = requireNotNull(replaced.science)
        assertNotEquals(science, next)
        assertTrue(replaced.members.none { it.name == next })
        assertTrue(science in replaced.pastNames && cast.ministers.all { it.name in replaced.pastNames })
        assertTrue(replaced.everNamed.containsAll(cast.everNamed), "nobody once on stage drops out of the allowed names")
        assertEquals(cast, CastDynamics.withScience(cast, 21L, emptySet()))
        assertEquals(science, CastDynamics.withScience(cast.copy(science = null), 21L, emptySet()).science)
    }

    @Test
    fun aSavedCastWithoutPoolDataKeepsItsMembersInsteadOfFailing() {
        val cast = draw(11L).let { c -> c.copy(members = c.members.map { if (it.role == CastRole.DEFENSE) it.copy(loyalty = 1.0, loyaltyAnchor = 1.0) else it }) }
        val noPool = LeaderSuccession.RULES.mapValues { (_, rule) -> rule.copy(castNames = emptyList()) }
        var current = cast
        for (turn in 2..200) current = CastDynamics.applyTurn(current, CastTurnInput(turn), 11L, rules, noPool).cast
        assertEquals(cast.member(CastRole.DEFENSE)!!.id, current.member(CastRole.DEFENSE)!!.id, "no successor to draw: the minister stays")
        assertEquals(CastTurnResult(cast, emptyList()), CastDynamics.replaceCabinet(cast, 38, 11L, Leaning.DOVISH, emptySet(), rules, emptyMap()))
        assertEquals(CastTurnResult(cast, emptyList()), CastDynamics.oppositionTookPower(cast, 158, 11L, Leaning.DOVISH, emptySet(), rules, noPool))
    }

    @Test
    fun aMalformedCastFileTurnsTheCastOffWithAFailureInsteadOfThrowing(@TempDir dir: File) {
        File(dir, "cast").mkdirs()
        File(dir, "cast/cast.json").writeText("{ \"roles\": [", Charsets.UTF_8)
        try {
            assertNull(CastRules.load(File(dir, "cast")))
            assertNotNull(CastRules.loadFailure)
            GameData.root = dir
            assertNull(CastRules.CURRENT)
            assertNull(CastRules.CURRENT, "loaded once: later reads stay null without re-reading")
            assertNull(CastDynamics.draw(NationId.KOR, 1L))
        } finally {
            GameData.root = null
        }
        assertNotNull(CastRules.CURRENT)
        assertNull(CastRules.loadFailure)
    }
}
