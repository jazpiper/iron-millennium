package com.ironmillennium.core.ai.testing

import com.ironmillennium.core.ai.engine.TokenCounter

/**
 * Stand-in for a real BPE tokenizer (the pre-K4 estimate): CJK chars 1 each, other text ceil(len/4)
 * per whitespace-separated word. The production HEURISTIC is deliberately more conservative.
 */
val WordLevelTokenCounter = TokenCounter { text ->
    text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.sumOf { word ->
        val cjk = word.count { it.code in 0x4E00..0x9FFF || it.code in 0xAC00..0xD7AF || it.code in 0x3040..0x30FF }
        val other = word.length - cjk
        cjk + if (other > 0) maxOf(1, (other + 3) / 4) else 0
    }
}
