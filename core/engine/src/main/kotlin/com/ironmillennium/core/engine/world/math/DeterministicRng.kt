package com.ironmillennium.core.engine.world.math

/**
 * High-performance deterministic pseudo-random number generator based on SplitMix64.
 * Guarantees 100% reproducible byte-for-byte stream results across runs.
 */
class DeterministicRng(seed: Long) {
    private var state: Long = if (seed == 0L) -7046029254386353131L else seed

    fun nextLong(): Long {
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -77235922931176056L
        return z xor (z ushr 31)
    }

    fun nextDouble(): Double {
        return (nextLong() ushr 11) * 1.1102230246251565e-16
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextDouble() * bound).toInt()
        return r.coerceIn(0, bound - 1)
    }

    /**
     * Derives an independent, deterministic pseudo-random stream by mixing current seed with key inputs.
     */
    fun fork(vararg keys: Long): DeterministicRng {
        var h = state
        for (k in keys) {
            h = (h xor k) * 6364136223846793005L + 1442695040888963407L
        }
        return DeterministicRng(h)
    }

    companion object {
        fun fromSeed(seed: Long, vararg keys: Long): DeterministicRng {
            return DeterministicRng(seed).fork(*keys)
        }
    }
}
