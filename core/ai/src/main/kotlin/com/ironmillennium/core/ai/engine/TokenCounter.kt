package com.ironmillennium.core.ai.engine

fun interface TokenCounter {
    fun count(text: String): Int

    companion object {
        /**
         * Conservative tokenizer-free estimate: each digit = 1, each ASCII punctuation = 1,
         * each Latin word = ceil(len / 4), each Hangul syllable (and any other non-space char) = 1.
         */
        val HEURISTIC: TokenCounter = TokenCounter { text -> heuristicCount(text) }

        private fun heuristicCount(text: String): Int {
            var tokens = 0
            var latinRun = 0
            for (ch in text) {
                if (ch in 'a'..'z' || ch in 'A'..'Z') {
                    latinRun++
                    continue
                }
                tokens += (latinRun + 3) / 4
                latinRun = 0
                if (!ch.isWhitespace()) tokens++
            }
            return tokens + (latinRun + 3) / 4
        }
    }
}
