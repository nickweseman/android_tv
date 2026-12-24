package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryMatchEngineTest {

    @Test
    fun dealsEveryBoardSizeAsShuffledPairsThatFillTheGrid() {
        for (pairs in MemoryMatchEngine.PAIR_OPTIONS) {
            val cards = MemoryMatchEngine.dealCards(7L, pairs)
            assertEquals(pairs * 2, cards.size)
            assertTrue(cards.groupBy { it }.values.all { it.size == 2 })
            assertEquals(0, cards.size % MemoryMatchEngine.columnsFor(pairs))
            assertEquals(cards, MemoryMatchEngine.dealCards(7L, pairs))
        }
        assertEquals(MemoryMatchEngine.DEFAULT_PAIRS, MemoryMatchEngine.normalizePairs(5))
    }

    @Test
    fun findingEveryPairWins() {
        val engine = MemoryMatchEngine(listOf("a", "b", "a", "b"))
        assertEquals(MatchFlipResult.FirstCard, engine.flip(0))
        assertEquals(MatchFlipResult.Ignored, engine.flip(0))
        assertEquals(MatchFlipResult.Pair(0, 2, won = false), engine.flip(2))
        assertEquals(MatchFlipResult.Ignored, engine.flip(2))
        engine.flip(1)
        assertEquals(MatchFlipResult.Pair(1, 3, won = true), engine.flip(3))
        assertTrue(engine.isOver)
    }

    @Test
    fun missesStayUpUntilHiddenAndRunningOutLoses() {
        val engine = MemoryMatchEngine(listOf("a", "b", "a", "b"))
        engine.flip(0)
        assertEquals(MatchFlipResult.Miss(0, 1, lost = false), engine.flip(1))
        assertTrue(engine.isFaceUp(0) && engine.isFaceUp(1))
        assertEquals(MatchFlipResult.Ignored, engine.flip(2))
        engine.hideMiss()
        assertFalse(engine.isFaceUp(0) || engine.isFaceUp(1))

        repeat(engine.maxMisses - 2) {
            engine.flip(0)
            engine.flip(1)
            engine.hideMiss()
        }
        engine.flip(0)
        assertEquals(MatchFlipResult.Miss(0, 1, lost = true), engine.flip(1))
        assertTrue(engine.isOver)
    }
}
