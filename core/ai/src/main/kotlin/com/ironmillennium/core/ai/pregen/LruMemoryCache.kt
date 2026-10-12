package com.ironmillennium.core.ai.pregen

import java.util.LinkedHashMap

/**
 * Thread-safe, JVM-compatible LRU memory cache for speculative AI narrative briefings.
 * Pure Kotlin/JVM implementation using LinkedHashMap (access-order); zero Android SDK dependencies.
 */
class LruMemoryCache<K, V>(val capacity: Int = 8) {
    init {
        require(capacity > 0) { "Capacity must be greater than 0, got $capacity" }
    }

    private val lock = Any()
    private val map = object : LinkedHashMap<K, V>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
            return size > capacity
        }
    }

    fun get(key: K): V? = synchronized(lock) {
        map[key]
    }

    fun put(key: K, value: V): V? = synchronized(lock) {
        map.put(key, value)
    }

    fun remove(key: K): V? = synchronized(lock) {
        map.remove(key)
    }

    fun clear() = synchronized(lock) {
        map.clear()
    }

    fun size(): Int = synchronized(lock) {
        map.size
    }

    fun containsKey(key: K): Boolean = synchronized(lock) {
        map.containsKey(key)
    }

    fun snapshot(): Map<K, V> = synchronized(lock) {
        LinkedHashMap(map)
    }
}
