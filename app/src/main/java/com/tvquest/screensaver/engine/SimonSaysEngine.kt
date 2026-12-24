package com.tvquest.screensaver.engine

enum class SimonState {
    SHOWING_SEQUENCE,
    AWAITING_INPUT,
    ROUND_CLEARED,
    MISTAKE_RETRY,
    WON
}

sealed class SimonInputResult {
    object Ignored : SimonInputResult()
    data class CorrectStep(val stepIndex: Int, val remainingSteps: Int) : SimonInputResult()
    data class RoundCleared(val completedRound: Int, val totalRounds: Int) : SimonInputResult()
    data class Mistake(val expected: DpadDirection, val actual: DpadDirection) : SimonInputResult()
    object GameWon : SimonInputResult()
}

class SimonSaysEngine(
    private val rounds: List<List<DpadDirection>>
) {
    init {
        require(rounds.isNotEmpty()) { "SimonSaysEngine requires at least one round" }
        require(rounds.all { it.isNotEmpty() }) { "Every Simon Says round must have at least one step" }
    }

    var state: SimonState = SimonState.SHOWING_SEQUENCE
        private set

    var currentRoundIndex: Int = 0
        private set

    var inputProgress: Int = 0
        private set

    var roundsCleared: Int = 0
        private set

    val totalRounds: Int
        get() = rounds.size

    val currentSequence: List<DpadDirection>
        get() = rounds[currentRoundIndex]

    fun onSequenceShown() {
        if (state == SimonState.SHOWING_SEQUENCE) {
            inputProgress = 0
            state = SimonState.AWAITING_INPUT
        }
    }

    fun submitInput(direction: DpadDirection): SimonInputResult {
        if (state != SimonState.AWAITING_INPUT) {
            return SimonInputResult.Ignored
        }

        val expected = currentSequence[inputProgress]
        if (direction != expected) {
            inputProgress = 0
            state = SimonState.MISTAKE_RETRY
            return SimonInputResult.Mistake(expected = expected, actual = direction)
        }

        val completedStep = inputProgress
        inputProgress++

        return if (inputProgress == currentSequence.size) {
            roundsCleared++
            if (currentRoundIndex == rounds.lastIndex) {
                state = SimonState.WON
                SimonInputResult.GameWon
            } else {
                state = SimonState.ROUND_CLEARED
                SimonInputResult.RoundCleared(
                    completedRound = currentRoundIndex + 1,
                    totalRounds = totalRounds
                )
            }
        } else {
            SimonInputResult.CorrectStep(
                stepIndex = completedStep,
                remainingSteps = currentSequence.size - inputProgress
            )
        }
    }

    fun retryCurrentRound() {
        if (state == SimonState.MISTAKE_RETRY) {
            inputProgress = 0
            state = SimonState.SHOWING_SEQUENCE
        }
    }

    /**
     * Leaves a missed round behind instead of replaying it.
     * Returns false when the missed round was the last one, so the game is over.
     */
    fun skipMissedRound(): Boolean {
        if (state != SimonState.MISTAKE_RETRY || currentRoundIndex == rounds.lastIndex) return false
        currentRoundIndex++
        inputProgress = 0
        state = SimonState.SHOWING_SEQUENCE
        return true
    }

    fun advanceToNextRound() {
        if (state == SimonState.ROUND_CLEARED && currentRoundIndex < rounds.lastIndex) {
            currentRoundIndex++
            inputProgress = 0
            state = SimonState.SHOWING_SEQUENCE
        }
    }
}
