package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GonzoHuntEngineTest {

    @Test
    fun boardShowsEveryGonzoWithArtOnce() {
        val game = GonzoHuntEngine.deal(3L)
        assertEquals(GonzoBank.IMAGE_KEYS.toSet() + "gonzo_pizza", game.board.map { it.imageKey }.toSet())
        assertEquals(game.board.size, game.board.map { it.name }.toSet().size)
        assertEquals(GonzoHuntEngine.TARGETS, game.targets.toSet().size)
    }

    @Test
    fun findingEveryTargetWinsAndFoundOnesAreIgnored() {
        val game = GonzoHuntEngine.deal(4L)
        for (n in 1..game.targets.size) {
            val index = game.board.indexOf(game.target)
            assertEquals(if (n == game.targets.size) HuntResult.WON else HuntResult.FOUND, game.pick(index))
            assertTrue(game.isFound(index))
            assertEquals(HuntResult.IGNORED, game.pick(index))
        }
        assertEquals(0, game.misses)
    }

    @Test
    fun tooManyWrongPicksLose() {
        val game = GonzoHuntEngine.deal(5L)
        val wrong = game.board.indexOf(game.targets[1])
        repeat(GonzoHuntEngine.MAX_MISSES - 1) { assertEquals(HuntResult.MISS, game.pick(wrong)) }
        assertFalse(game.isFound(wrong))
        assertEquals(HuntResult.LOST, game.pick(wrong))
        assertEquals(HuntResult.IGNORED, game.pick(game.board.indexOf(game.target)))
    }
}
