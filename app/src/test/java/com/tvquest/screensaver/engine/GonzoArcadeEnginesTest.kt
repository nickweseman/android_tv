package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GonzoArcadeEnginesTest {

    private val seeds = 1L..50L

    @Test
    fun zoomClearsRoundsAndWrongPicksZoomOut() {
        for (seed in seeds) {
            val game = GonzoZoomEngine.deal(seed)
            val wrong = (game.currentRound.correctIndex + 1) % 4
            assertEquals(3.6f, game.zoom)
            assertEquals(RoundPickResult.MISS, game.pick(wrong))
            assertEquals(RoundPickResult.IGNORED, game.pick(wrong))
            assertEquals(2.4f, game.zoom)
            assertTrue(game.zoomOut())
            assertFalse("Fully zoomed out", game.zoomOut())
            assertEquals("Zooming out is free", 1, game.misses)
            for (round in 1..GonzoZoomEngine.TARGET_ROUNDS) {
                val last = round == GonzoZoomEngine.TARGET_ROUNDS
                assertEquals(4, game.currentRound.choices.toSet().size)
                assertEquals(if (last) RoundPickResult.WON else RoundPickResult.FOUND, game.pick(game.currentRound.correctIndex))
                assertEquals(1f, game.zoom)
                assertEquals(!last, game.advance())
            }
        }
    }

    @Test
    fun zoomLosesAfterMaxMisses() {
        val game = GonzoZoomEngine.deal(7L)
        val results = mutableListOf<RoundPickResult>()
        while (!game.isOver) {
            val correct = game.currentRound.correctIndex
            results.add(game.pick((correct + 1) % 4))
            if (!game.isOver) {
                game.pick(correct)
                game.advance()
            }
        }
        assertEquals(List(3) { RoundPickResult.MISS } + RoundPickResult.LOST, results)
    }

    @Test
    fun bopRewardsTheRightArrowAndLeavingEvilGonzoAlone() {
        for (seed in seeds) {
            val game = GonzoBopEngine(seed)
            assertEquals("Nobody is up yet", BopResult.IGNORED, game.press(DpadDirection.UP))
            var previous: BopPop? = null
            while (!game.isOver) {
                val pop = game.nextPop()!!
                assertNotEquals(previous?.direction, pop.direction)
                assertEquals(pop.isTrap, pop.gonzo.imageKey == GonzoBopEngine.TRAP_KEY)
                previous = pop
                if (pop.isTrap) assertEquals(BopResult.DODGED, game.duck()) else game.press(pop.direction)
            }
            assertEquals(GonzoBopEngine.TARGET_BOPS, game.bops)
            assertEquals(0, game.misses)
            assertEquals(1200L, game.popMs)
        }
    }

    @Test
    fun bopCountsEveryKindOfMiss() {
        val seen = mutableSetOf<BopResult>()
        for (seed in seeds) {
            val game = GonzoBopEngine(seed)
            var turn = 0
            while (!game.isOver) {
                val pop = game.nextPop()!!
                val wrongWay = DpadDirection.entries.first { it != pop.direction }
                seen.add(if (pop.isTrap) game.press(pop.direction) else if (turn++ % 2 == 0) game.press(wrongWay) else game.duck())
            }
            assertEquals(GonzoBopEngine.MAX_MISSES, game.misses)
        }
        assertEquals(setOf(BopResult.WRONG_WAY, BopResult.TRAPPED, BopResult.ESCAPED, BopResult.LOST), seen)
    }

    @Test
    fun shuffleTracksTheHiddenGonzoThroughEverySwap() {
        for (seed in seeds) {
            val game = GonzoShuffleEngine.deal(seed)
            assertEquals("Still watching", RoundPickResult.IGNORED, game.pick(game.currentRound.end))
            for (level in GonzoShuffleEngine.LEVELS.indices) {
                val round = game.currentRound
                val hasGonzo = MutableList(round.boxes) { it == round.start }
                for ((a, b) in round.swaps) {
                    assertTrue(a < b)
                    hasGonzo[a] = hasGonzo[b].also { hasGonzo[b] = hasGonzo[a] }
                }
                assertEquals(round.end, hasGonzo.indexOf(true))
                assertEquals(GonzoShuffleEngine.LEVELS[level].second, round.swaps.size)
                game.startGuessing()
                val last = level == GonzoShuffleEngine.LEVELS.lastIndex
                assertEquals(if (last) RoundPickResult.WON else RoundPickResult.FOUND, game.pick(round.end))
                assertEquals(!last, game.advance())
            }
        }
    }

    @Test
    fun puzzleStartsFullyMixedAndLocksPiecesInPlace() {
        for (seed in seeds) {
            val game = GonzoPuzzleEngine(seed)
            for (puzzle in 1..GonzoPuzzleEngine.PUZZLES) {
                assertTrue(game.pieces.indices.none { game.isLocked(it) })
                assertEquals(PuzzlePickResult.SELECTED, game.pick(0))
                assertEquals(PuzzlePickResult.UNSELECTED, game.pick(0))
                var result = PuzzlePickResult.IGNORED
                while (!game.isSolved) {
                    val spot = game.pieces.indices.first { !game.isLocked(it) }
                    val home = game.pieces[spot]
                    assertEquals(PuzzlePickResult.SELECTED, game.pick(spot))
                    result = game.pick(home)
                    assertTrue(game.isLocked(home))
                }
                val last = puzzle == GonzoPuzzleEngine.PUZZLES
                assertEquals(if (last) PuzzlePickResult.WON else PuzzlePickResult.SOLVED, result)
                assertEquals(PuzzlePickResult.IGNORED, game.pick(0))
                assertEquals(!last, game.advance())
            }
        }
    }

    @Test
    fun mazesAreFullyJoinedAndHintsLeadToThePizza() {
        for (seed in seeds) {
            val game = GonzoMazeEngine(seed)
            for (index in game.mazes.indices) {
                val maze = game.current
                assertNotEquals(GonzoMazeEngine.GOAL_KEY, maze.hero.imageKey)
                assertEquals("Every cell joined, no loops", 2 * (maze.cols * maze.rows - 1), maze.open.sumOf { it.size })
                assertEquals(MazeMoveResult.WALL, game.move(DpadDirection.UP))
                var result = MazeMoveResult.IGNORED
                while (!game.isSolved) {
                    val next = game.hint().first()
                    result = game.move(DpadDirection.entries.first { maze.neighbor(game.position, it) == next })
                }
                val last = index == game.mazes.lastIndex
                assertEquals(if (last) MazeMoveResult.WON else MazeMoveResult.SOLVED, result)
                assertEquals(!last, game.advance())
            }
        }
    }
}
