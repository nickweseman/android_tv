package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GonzoPartyEnginesTest {

    @Test
    fun gonzoCatchCatchesFriendsDodgesEvilAndLosesOnFiveMisses() {
        for (seed in 1L..30L) {
            val game = GonzoCatchEngine(seed)
            var guard = 0
            while (!game.isOver && guard < 250) {
                guard++
                val nextLanding = game.items.firstOrNull { it.row == GonzoCatchEngine.CATCH_ROW - 1 }
                if (nextLanding != null) {
                    if (nextLanding.isTrap) {
                        val safeLane = (0 until GonzoCatchEngine.LANES).first { it != nextLanding.lane }
                        game.moveToLane(safeLane)
                    } else {
                        game.moveToLane(nextLanding.lane)
                    }
                }
                val tick = game.step()
                for (ev in tick.events) {
                    if (ev.item.isTrap) {
                        assertEquals(CatchEventKind.DODGED, ev.kind)
                    } else {
                        assertTrue(ev.kind == CatchEventKind.CAUGHT || ev.kind == CatchEventKind.WON)
                    }
                }
            }
            assertTrue("Seed $seed should finish", game.isOver)
            assertEquals(GonzoCatchEngine.TARGET_CATCHES, game.catches)
            assertEquals(0, game.misses)
        }

        // Losing by dropping 5 friends (no traps in roster)
        val noTrapRoster = GonzoRoster.withArt.filter { it.imageKey != GonzoCatchEngine.TRAP_KEY }
        val lose = GonzoCatchEngine(7L, noTrapRoster)
        var ticks = 0
        var sawLost = false
        while (!lose.isOver && ticks < 200) {
            ticks++
            val landing = lose.items.firstOrNull { it.row == GonzoCatchEngine.CATCH_ROW - 1 }
            if (landing != null) {
                lose.moveToLane((landing.lane + 1) % GonzoCatchEngine.LANES)
            }
            val tick = lose.step()
            if (tick.events.any { it.kind == CatchEventKind.LOST }) sawLost = true
        }
        assertTrue(lose.isOver && sawLost)
        assertEquals(GonzoCatchEngine.MAX_MISSES, lose.misses)
    }

    @Test
    fun gonzoTwinHasExactlyOneSharedGonzoPerRoundAndWins() {
        for (seed in 1L..30L) {
            val game = GonzoTwinEngine.deal(seed)
            assertEquals(GonzoTwinEngine.CARD_SIZES.size, game.rounds.size)
            for (i in 1..game.rounds.size) {
                val r = game.currentRound
                val overlap = r.left.map { it.imageKey }.toSet().intersect(r.right.map { it.imageKey }.toSet())
                assertEquals(setOf(r.twin.imageKey), overlap)
                assertEquals(r.twin, r.left[r.leftTwinIndex])
                assertEquals(r.twin, r.right[r.rightTwinIndex])
                val res = game.pickRight(r.rightTwinIndex)
                assertEquals(if (i == game.rounds.size) RoundPickResult.WON else RoundPickResult.FOUND, res)
                assertEquals(i < game.rounds.size, game.advance())
            }
            assertTrue(game.isOver)
            assertEquals(0, game.misses)
        }

        // Losing on 3 wrong picks
        val lose = GonzoTwinEngine.deal(99L)
        val wrongIndices = lose.currentRound.right.indices.filter { it != lose.currentRound.rightTwinIndex }
        assertEquals(RoundPickResult.MISS, lose.pickRight(wrongIndices[0]))
        assertEquals(RoundPickResult.IGNORED, lose.pickRight(wrongIndices[0])) // already eliminated
        assertEquals(RoundPickResult.MISS, lose.pickRight(wrongIndices[1]))
        assertEquals(RoundPickResult.LOST, lose.pickRight(wrongIndices[2]))
        assertTrue(lose.isOver)
    }

    @Test
    fun gonzoCodeScoresCluesAllowsOnePeekAndWins() {
        for (seed in 1L..30L) {
            val game = GonzoCodeEngine.deal(seed)
            assertEquals(2, game.rounds.size)
            for (r in 1..game.rounds.size) {
                val round = game.currentRound
                assertEquals(GonzoCodeEngine.CODE_LENGTH, round.secret.toSet().size)
                assertTrue(game.canPeek())
                val peek = game.peekHint()
                assertNotNull(peek)
                assertEquals(0 to round.secret[0], peek)
                assertFalse(game.canPeek())
                assertNull(game.peekHint())

                // Make a rotated guess first (0 exact, 3 misplaced)
                val rotated = listOf(round.secret[1], round.secret[2], round.secret[0])
                assertEquals(CodeSubmitResult.IGNORED, game.submit())
                rotated.forEach { assertTrue(game.pickSuspect(it)) }
                assertFalse(game.pickSuspect(rotated[0])) // no duplicates
                assertEquals(CodeSubmitResult.CLUE, game.submit())
                assertEquals(0, game.history.last().exact)
                assertEquals(3, game.history.last().misplaced)

                // Now submit exact secret
                round.secret.forEach { assertTrue(game.pickSuspect(it)) }
                val res = game.submit()
                assertEquals(if (r == game.rounds.size) CodeSubmitResult.WON else CodeSubmitResult.CRACKED, res)
                assertEquals(r < game.rounds.size, game.advance())
            }
            assertTrue(game.isOver)
            assertFalse(game.isLost)
        }

        // Losing after 6 wrong guesses
        val lose = GonzoCodeEngine.deal(12L)
        val wrongOrder = listOf(lose.currentRound.secret[1], lose.currentRound.secret[2], lose.currentRound.secret[0])
        for (g in 1..GonzoCodeEngine.MAX_GUESSES) {
            wrongOrder.forEach { lose.pickSuspect(it) }
            val expected = if (g == GonzoCodeEngine.MAX_GUESSES) CodeSubmitResult.LOST else CodeSubmitResult.CLUE
            assertEquals(expected, lose.submit())
        }
        assertTrue(lose.isLost && lose.isOver)
    }

    @Test
    fun gonzoTrailGeneratesValidConnectedPathAndWins() {
        for (seed in 1L..30L) {
            val game = GonzoTrailEngine.deal(seed)
            assertEquals(3, game.bridges.size)
            assertEquals(TrailMoveResult.IGNORED, game.move(DpadDirection.RIGHT)) // still watching
            for (b in 1..game.bridges.size) {
                val bridge = game.current
                assertEquals(0, bridge.start % bridge.cols)
                assertEquals(bridge.cols - 1, bridge.goal % bridge.cols)
                assertEquals(bridge.path.size, bridge.path.toSet().size)
                for (k in 0 until bridge.path.lastIndex) {
                    val a = bridge.path[k]
                    val next = bridge.path[k + 1]
                    val dist = abs(a % bridge.cols - next % bridge.cols) + abs(a / bridge.cols - next / bridge.cols)
                    assertEquals("Consecutive trail cells must be adjacent", 1, dist)
                }
                game.startWalking()
                var lastRes: TrailMoveResult? = null
                for (k in 1 until bridge.path.size) {
                    lastRes = game.stepTo(bridge.path[k])
                }
                assertEquals(if (b == game.bridges.size) TrailMoveResult.WON else TrailMoveResult.CLEARED, lastRes)
                assertEquals(b < game.bridges.size, game.advance())
            }
            assertTrue(game.isOver)
            assertEquals(0, game.misses)
        }
    }

    @Test
    fun gonzoSpinTicksAroundRingHitsTargetsAndLosesOnFourMisses() {
        for (seed in 1L..30L) {
            val game = GonzoSpinEngine(seed)
            assertEquals(GonzoSpinEngine.RING_SIZE, game.ring.size)
            for (h in 1..GonzoSpinEngine.TARGET_HITS) {
                while (game.cursor != game.targetIndex) game.tick()
                val res = game.stop()
                assertEquals(if (h == GonzoSpinEngine.TARGET_HITS) SpinStopResult.WON else SpinStopResult.HIT, res)
                assertEquals(SpinStopResult.IGNORED, game.stop()) // paused
                assertEquals(h < GonzoSpinEngine.TARGET_HITS, game.nextRound())
            }
            assertTrue(game.isOver)
            assertEquals(GonzoSpinEngine.TARGET_HITS, game.hits)
            assertEquals(0, game.misses)
        }

        // Losing on 4 misses
        val lose = GonzoSpinEngine(55L)
        for (m in 1..GonzoSpinEngine.MAX_MISSES) {
            if (lose.cursor == lose.targetIndex) lose.tick()
            val expected = if (m == GonzoSpinEngine.MAX_MISSES) SpinStopResult.LOST else SpinStopResult.MISS
            assertEquals(expected, lose.stop())
            if (m < GonzoSpinEngine.MAX_MISSES) assertTrue(lose.resume())
        }
        assertTrue(lose.isOver)
        assertEquals(GonzoSpinEngine.MAX_MISSES, lose.misses)
    }
}
