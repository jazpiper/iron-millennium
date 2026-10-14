package com.ironmillennium.core.ai.narrative

import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NarrativeStoreCodecTest {

    private fun ai(turn: Int, kind: NarrativeKind, key: String, text: String) = NarrativeEntry(turn, kind, key, text, NarrativeSource.AI)

    private fun roundTrip(store: NarrativeStore): NarrativeStore =
        NarrativeStoreCodec.decode(JSONObject(NarrativeStoreCodec.encode(store).toString()), store.policy)

    @Test
    fun roundTripKeepsKoreanNewlinesQuotesOrderAndMisses() {
        val store = NarrativeStore.EMPTY
            .put(ai(3, NarrativeKind.BRIEFING, "news", "\"평양\" 회담이 열렸다.\n둘째 줄 \\ 역슬래시 </script>"))
            .put(ai(3, NarrativeKind.BRIEFING, "evaluation", "외교적 돌파구"))
            .put(NarrativeEntry(2, NarrativeKind.PRESS, "", "템플릿 사설", NarrativeSource.TEMPLATE))
            .recordMiss(NarrativeKind.PRESS)
            .recordMiss(NarrativeKind.PRESS)

        val back = roundTrip(store)
        assertEquals(store.entries, back.entries)
        assertEquals(listOf("템플릿 사설", "\"평양\" 회담이 열렸다.\n둘째 줄 \\ 역슬래시 </script>", "외교적 돌파구"), back.entries.map { it.text })
        assertEquals(2, back.missCount(NarrativeKind.PRESS))
        assertEquals(0, back.missCount(NarrativeKind.BRIEFING))
        assertEquals(NarrativeStoreCodec.encode(store).toString(), NarrativeStoreCodec.encode(back).toString(), "deterministic encoding")
    }

    @Test
    fun absentMalformedOrNewerJsonDecodesToAnEmptyStoreAndBadEntriesAreSkipped() {
        assertTrue(NarrativeStoreCodec.decode(null).isEmpty)
        assertTrue(NarrativeStoreCodec.decode(JSONObject("{}")).isEmpty)
        assertTrue(NarrativeStoreCodec.decode(JSONObject("""{"v":99,"entries":[]}""")).isEmpty)

        val json = JSONObject(
            """{"v":1,"entries":[
              {"turn":1,"kind":"BRIEFING","key":"news","source":"AI","text":"좋은 항목"},
              {"turn":2,"kind":"OPERA","key":"","source":"AI","text":"알 수 없는 종류"},
              {"turn":3,"kind":"PRESS","key":"","source":"ROBOT","text":"알 수 없는 출처"},
              {"kind":"PRESS","key":"","source":"AI","text":"턴 없음"},
              {"turn":4,"kind":"PRESS","key":"","source":"AI"},
              "not an object"
            ],"misses":{"LETTER":3,"OPERA":2,"PRESS":-1}}"""
        )
        val store = NarrativeStoreCodec.decode(json)
        assertEquals(listOf("좋은 항목"), store.entries.map { it.text })
        assertEquals(mapOf(NarrativeKind.LETTER to 3), store.misses)
    }

    @Test
    fun putReplacesBySlotKeepsTurnKindOrderAndReturnsSameStoreWhenUnchanged() {
        val a = ai(5, NarrativeKind.PRESS, "", "언론")
        val store = NarrativeStore.EMPTY.put(a).put(ai(5, NarrativeKind.BRIEFING, "news", "브리핑")).put(ai(4, NarrativeKind.CHRONICLE, "", "연대기"))
        assertEquals(listOf("연대기", "브리핑", "언론"), store.entries.map { it.text })
        assertSame(store, store.put(a))

        val replaced = store.put(ai(5, NarrativeKind.PRESS, "", "수정된 언론"))
        assertEquals(3, replaced.entries.size)
        assertEquals("수정된 언론", replaced.get(5, NarrativeKind.PRESS, "")?.text)
        assertEquals(listOf("브리핑"), replaced.group(5, NarrativeKind.BRIEFING).map { it.text })
        assertEquals(NarrativeKind.PRESS, replaced.lastAiGroup().single().kind, "the newest (turn, kind) group")
    }

    @Test
    fun keepMonthsMaxEntriesAndTheByteCapEvictOldestFirst() {
        val policy = NarrativePolicy(
            mapOf(
                NarrativeKind.BRIEFING to Retention(keepMonths = 3),
                NarrativeKind.PRESS to Retention(keepMonths = null, maxEntries = 2)
            )
        )
        var store = NarrativeStore.empty(policy)
        for (turn in 1..6) store = store.put(ai(turn, NarrativeKind.BRIEFING, "news", "b$turn"), ai(turn, NarrativeKind.PRESS, "", "p$turn"))
        assertEquals(listOf("b4", "b5", "p5", "b6", "p6"), store.entries.map { it.text })

        val capped = NarrativePolicy(mapOf(NarrativeKind.BRIEFING to Retention(keepMonths = 100)), maxBytes = 3 * (80 + 2 + 2 + 4))
        var small = NarrativeStore.empty(capped)
        for (turn in 1..5) small = small.put(ai(turn, NarrativeKind.BRIEFING, "", "글$turn"))
        assertEquals(listOf("글3", "글4", "글5"), small.entries.map { it.text })
        assertTrue(small.byteSize <= capped.maxBytes)
    }

    @Test
    fun theByteCapTakesASparedKindOnlyAfterEveryOtherEntry() {
        // Widest entry: 80 overhead + quoted "장10" (7 bytes) + quoted "e10" (5 bytes).
        val entryBytes = 80 + 7 + 5
        val policy = NarrativePolicy(
            mapOf(
                NarrativeKind.BRIEFING to Retention(keepMonths = 100),
                NarrativeKind.ERA to Retention(keepMonths = null, maxEntries = 10, spared = true)
            ),
            maxBytes = 4 * entryBytes
        )
        var store = NarrativeStore.empty(policy).put(ai(1, NarrativeKind.ERA, "e1", "장1"), ai(2, NarrativeKind.ERA, "e2", "장2"))
        for (turn in 3..8) store = store.put(ai(turn, NarrativeKind.BRIEFING, "", "글$turn"))
        assertEquals(listOf("장1", "장2", "글7", "글8"), store.entries.map { it.text }, "the oldest briefings go, the old chapters stay")
        for (turn in 9..12) store = store.put(ai(turn, NarrativeKind.ERA, "e$turn", "장$turn"))
        assertEquals(listOf("장9", "장10", "장11", "장12"), store.entries.map { it.text }, "spared entries still respect the cap")
        assertEquals(NarrativeKind.ERA, NarrativeKind.entries.last(), "chapters come last in budget and lane priority")
    }

    @Test
    fun registrationRejectsAnUnboundedKindAndPutRejectsAnUnregisteredOne() {
        assertThrows<IllegalArgumentException> { NarrativePolicy(mapOf(NarrativeKind.PRESS to Retention(keepMonths = null, maxEntries = null))) }
        val briefingOnly = NarrativeStore.empty(NarrativePolicy(mapOf(NarrativeKind.BRIEFING to Retention())))
        assertThrows<IllegalArgumentException> { briefingOnly.put(ai(1, NarrativeKind.PRESS, "", "x")) }
        assertNull(briefingOnly.get(1, NarrativeKind.PRESS, ""))
    }

    @Test
    fun sixHundredTurnsOfMaxLengthTextStayBoundedAndTheCodecSizeMatchesTheEstimate() {
        // 400 output tokens of Korean: ~1,600 chars, the most a turn-report field can carry.
        val longText = "가나다라마바사아자차\"\n".repeat(140)
        var store = NarrativeStore.EMPTY
        var sizeAt120 = 0
        for (turn in 1..600) {
            store = store.put(NarrativeKind.entries.map { kind -> ai(turn, kind, "", "$turn $longText") })
            if (turn == 120) sizeAt120 = NarrativeStoreCodec.encode(store).toString().toByteArray(Charsets.UTF_8).size
        }
        val sizeAt600 = NarrativeStoreCodec.encode(store).toString().toByteArray(Charsets.UTF_8).size
        assertTrue(sizeAt600 - sizeAt120 <= 64, "T120 $sizeAt120 B vs T600 $sizeAt600 B")
        assertTrue(store.byteSize <= NarrativePolicy.MAX_BYTES, "cap holds: ${store.byteSize}")
        assertTrue(sizeAt600 <= store.byteSize + 64, "codec $sizeAt600 B within the estimate ${store.byteSize} B")
        assertEquals(600, store.entries.last().turn)
    }
}
