package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.testing.runThreads
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class LruMemoryCacheTest {

    @Test
    @DisplayName("LruMemoryCache correctly evicts eldest entry beyond capacity and preserves LRU order")
    fun testLruMemoryCacheEviction() {
        val cache = LruMemoryCache<String, String>(capacity = 3)
        cache.put("k1", "v1")
        cache.put("k2", "v2")
        cache.put("k3", "v3")
        assertEquals(3, cache.size())
        assertEquals("v1", cache.get("k1")) // k1 is accessed, so k2 becomes eldest
        cache.put("k4", "v4") // should evict k2
        assertEquals(3, cache.size())
        assertNull(cache.get("k2"), "k2 should have been evicted")
        assertEquals("v1", cache.get("k1"))
        assertEquals("v3", cache.get("k3"))
        assertEquals("v4", cache.get("k4"))
        cache.remove("k3")
        assertEquals(2, cache.size())
        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    @DisplayName("LruMemoryCache: High-concurrency multi-threaded thrashing under small capacity")
    fun testLruMemoryCacheMultiThreadedThrashing() {
        val capacity = 8
        val cache = LruMemoryCache<String, String>(capacity = capacity)
        val errors = runThreads(32) { t ->
            for (i in 0 until 2000) {
                val key = "key_${(t * 17 + i) % 100}"
                cache.put(key, "val_$i")
                cache.get(key)?.let { check(it.startsWith("val_")) }
                if (i % 20 == 0) check(cache.snapshot().size <= capacity) { "snapshot exceeded capacity" }
                if (i % 50 == 0) cache.remove("key_${(t * 31 + i) % 100}")
                check(cache.size() <= capacity) { "size exceeded capacity" }
            }
        }
        assertTrue(errors.isEmpty(), "Concurrent thrashing produced errors: ${errors.map { it.message }}")
        assertTrue(cache.size() <= capacity)
    }
}
