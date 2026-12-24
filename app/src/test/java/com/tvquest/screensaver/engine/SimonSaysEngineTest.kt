package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimonSaysEngineTest {

    private val sampleRounds = listOf(
        listOf(DpadDirection.UP, DpadDirection.RIGHT),
        listOf(DpadDirection.DOWN, DpadDirection.LEFT, DpadDirection.UP),
        listOf(DpadDirection.LEFT, DpadDirection.LEFT, DpadDirection.DOWN, DpadDirection.RIGHT)
    )

    @Test
    fun ignoresInputWhileShowingSequence() {
        val engine = SimonSaysEngine(sampleRounds)
        assertEquals(SimonState.SHOWING_SEQUENCE, engine.state)

        val result = engine.submitInput(DpadDirection.UP)
        assertTrue(result is SimonInputResult.Ignored)
        assertEquals(0, engine.inputProgress)
    }

    @Test
    fun completesAllThreeRoundsAndWins() {
        val engine = SimonSaysEngine(sampleRounds)

        // Round 1
        engine.onSequenceShown()
        assertEquals(SimonState.AWAITING_INPUT, engine.state)
        assertEquals(SimonInputResult.CorrectStep(0, 1), engine.submitInput(DpadDirection.UP))
        assertEquals(SimonInputResult.RoundCleared(1, 3), engine.submitInput(DpadDirection.RIGHT))
        assertEquals(SimonState.ROUND_CLEARED, engine.state)

        // Round 2
        engine.advanceToNextRound()
        assertEquals(1, engine.currentRoundIndex)
        assertEquals(SimonState.SHOWING_SEQUENCE, engine.state)
        engine.onSequenceShown()
        assertEquals(SimonInputResult.CorrectStep(0, 2), engine.submitInput(DpadDirection.DOWN))
        assertEquals(SimonInputResult.CorrectStep(1, 1), engine.submitInput(DpadDirection.LEFT))
        assertEquals(SimonInputResult.RoundCleared(2, 3), engine.submitInput(DpadDirection.UP))

        // Round 3
        engine.advanceToNextRound()
        assertEquals(2, engine.currentRoundIndex)
        engine.onSequenceShown()
        assertEquals(SimonInputResult.CorrectStep(0, 3), engine.submitInput(DpadDirection.LEFT))
        assertEquals(SimonInputResult.CorrectStep(1, 2), engine.submitInput(DpadDirection.LEFT))
        assertEquals(SimonInputResult.CorrectStep(2, 1), engine.submitInput(DpadDirection.DOWN))
        assertEquals(SimonInputResult.GameWon, engine.submitInput(DpadDirection.RIGHT))
        assertEquals(SimonState.WON, engine.state)
    }

    @Test
    fun mistakeRetriesCurrentRoundWithoutLosingPreviousRounds() {
        val engine = SimonSaysEngine(sampleRounds)

        // Clear round 1
        engine.onSequenceShown()
        engine.submitInput(DpadDirection.UP)
        engine.submitInput(DpadDirection.RIGHT)
        engine.advanceToNextRound()

        // Make mistake on round 2 step 2
        engine.onSequenceShown()
        engine.submitInput(DpadDirection.DOWN)
        val mistake = engine.submitInput(DpadDirection.RIGHT)
        assertEquals(
            SimonInputResult.Mistake(expected = DpadDirection.LEFT, actual = DpadDirection.RIGHT),
            mistake
        )
        assertEquals(SimonState.MISTAKE_RETRY, engine.state)
        assertEquals(1, engine.currentRoundIndex)
        assertEquals(0, engine.inputProgress)

        // Retry stays on round 2
        engine.retryCurrentRound()
        assertEquals(SimonState.SHOWING_SEQUENCE, engine.state)
        assertEquals(1, engine.currentRoundIndex)
    }

    @Test
    fun skippingMissedRoundsStillPlaysAllThreeAndCountsClears() {
        val engine = SimonSaysEngine(sampleRounds)
        fun wrong(d: DpadDirection) = DpadDirection.entries.first { it != d }

        engine.onSequenceShown()
        engine.submitInput(wrong(sampleRounds[0][0]))
        assertTrue(engine.skipMissedRound())
        engine.onSequenceShown()
        sampleRounds[1].forEach { engine.submitInput(it) }
        engine.advanceToNextRound()
        engine.onSequenceShown()
        engine.submitInput(wrong(sampleRounds[2][0]))

        assertEquals(2, engine.currentRoundIndex)
        assertFalse(engine.skipMissedRound())
        assertEquals(1, engine.roundsCleared)
    }

    @Test
    fun simonLengthsAlwaysNormalizeToThreeRounds() {
        assertEquals(listOf(8, 10, 12), DailyChallengeSelector.normalizeSimonLengths(listOf(8, 10, 12)))
        assertEquals(listOf(6, 7, 8), DailyChallengeSelector.normalizeSimonLengths(listOf(6)))
        assertEquals(listOf(12, 12, 12), DailyChallengeSelector.normalizeSimonLengths(listOf(12)))
        assertEquals(listOf(2, 3, 4), DailyChallengeSelector.normalizeSimonLengths(listOf(2, 3, 4, 5)))
        assertEquals(listOf(3, 4, 5), DailyChallengeSelector.normalizeSimonLengths(listOf(1, 13)))
    }
}
