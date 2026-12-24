package com.tvquest.screensaver.engine

import kotlin.random.Random

sealed class MatchFlipResult {
    object Ignored : MatchFlipResult()
    object FirstCard : MatchFlipResult()
    data class Pair(val first: Int, val second: Int, val won: Boolean) : MatchFlipResult()
    data class Miss(val first: Int, val second: Int, val lost: Boolean) : MatchFlipResult()
}

/**
 * Memory Match: flip two cards at a time to find every picture pair before running out of misses.
 * After a [MatchFlipResult.Miss] both cards stay up until [hideMiss], so the UI can show them.
 */
class MemoryMatchEngine(val cards: List<String>) {

    init {
        require(cards.isNotEmpty() && cards.groupBy { it }.values.all { it.size == 2 }) {
            "Memory Match needs exactly two of every card"
        }
    }

    val totalPairs: Int = cards.size / 2
    val maxMisses: Int = totalPairs * 2

    var pairsFound: Int = 0
        private set
    var misses: Int = 0
        private set

    private val matched = mutableSetOf<Int>()
    private var firstCard: Int? = null
    private var shownMiss: kotlin.Pair<Int, Int>? = null

    val isOver: Boolean
        get() = pairsFound == totalPairs || misses >= maxMisses

    fun isFaceUp(index: Int): Boolean =
        index in matched || index == firstCard || shownMiss?.let { index == it.first || index == it.second } == true

    fun flip(index: Int): MatchFlipResult {
        if (index !in cards.indices || isOver || shownMiss != null || isFaceUp(index)) return MatchFlipResult.Ignored
        val first = firstCard
        if (first == null) {
            firstCard = index
            return MatchFlipResult.FirstCard
        }
        firstCard = null
        return if (cards[first] == cards[index]) {
            matched.add(first)
            matched.add(index)
            pairsFound++
            MatchFlipResult.Pair(first, index, won = isOver)
        } else {
            misses++
            shownMiss = first to index
            MatchFlipResult.Miss(first, index, lost = isOver)
        }
    }

    fun hideMiss() {
        shownMiss = null
    }

    companion object {
        /** Board sizes offered in Parent Admin: 4x2, 4x3, 6x3 and 8x3 cards. */
        val PAIR_OPTIONS: List<Int> = listOf(4, 6, 9, 12)
        const val DEFAULT_PAIRS = 6

        fun normalizePairs(pairs: Int): Int = if (pairs in PAIR_OPTIONS) pairs else DEFAULT_PAIRS

        fun columnsFor(pairs: Int): Int = if (pairs == 4) 4 else pairs * 2 / 3

        fun dealCards(seed: Long, pairs: Int, pool: List<String> = GonzoBank.IMAGE_KEYS): List<String> {
            val rng = Random(seed)
            val picked = pool.shuffled(rng).take(normalizePairs(pairs))
            return (picked + picked).shuffled(rng)
        }
    }
}
