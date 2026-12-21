package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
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
}
