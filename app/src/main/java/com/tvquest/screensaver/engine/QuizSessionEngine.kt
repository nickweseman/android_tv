package com.tvquest.screensaver.engine

import kotlin.random.Random

enum class QuizSessionState {
    IN_PROGRESS,
    PASSED,
    FAILED_RETRY
}

sealed class SessionItem {
    data class QuizQuestion(val question: MultipleChoiceQuestion) : SessionItem()

    /** One session challenge: a full 3-round Simon Says game worth a single point. */
    data class SimonGame(val rounds: List<List<DpadDirection>>) : SessionItem()
}

/** A finished challenge, kept so the player can look back at it. */
data class AnsweredItem(
    val item: SessionItem,
    val isCorrect: Boolean,
    /** The choice the player picked, or -1 for a Simon Says game. */
    val pickedIndex: Int = -1,
    /** Simon Says rounds cleared, or 0 for a question. */
    val roundsCleared: Int = 0
)

data class QuizAnswerOutcome(
    val isCorrect: Boolean,
    val correctIndex: Int,
    val questionIndex: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val requiredCorrect: Int,
    val sessionState: QuizSessionState
)

class QuizSessionEngine private constructor(
    val items: List<SessionItem>,
    val requiredCorrect: Int,
    @Suppress("UNUSED_PARAMETER") marker: Unit
) {
    constructor(
        questions: List<MultipleChoiceQuestion>,
        requiredCorrect: Int = 4
    ) : this(questions.map { SessionItem.QuizQuestion(it) }, requiredCorrect, Unit)

    init {
        require(items.isNotEmpty()) { "QuizSessionEngine requires at least 1 item" }
        require(requiredCorrect in 1..items.size) {
            "requiredCorrect ($requiredCorrect) must be between 1 and ${items.size}"
        }
    }

    var currentIndex: Int = 0
        private set

    var correctCount: Int = 0
        private set

    private val answered = mutableListOf<AnsweredItem>()

    /** Every finished challenge so far, oldest first. */
    val answeredItems: List<AnsweredItem>
        get() = answered.toList()

    val answeredResults: List<Boolean>
        get() = answered.map { it.isCorrect }

    val totalQuestions: Int
        get() = items.size

    val hasSimonItems: Boolean
        get() = items.any { it is SessionItem.SimonGame }

    val state: QuizSessionState
        get() = when {
            answered.size < items.size -> QuizSessionState.IN_PROGRESS
            correctCount >= requiredCorrect -> QuizSessionState.PASSED
            else -> QuizSessionState.FAILED_RETRY
        }

    val currentItem: SessionItem
        get() = items[currentIndex.coerceAtMost(items.lastIndex)]

    val currentQuestion: MultipleChoiceQuestion
        get() = (currentItem as? SessionItem.QuizQuestion)?.question
            ?: error("Current session item at index $currentIndex is not a QuizQuestion")

    fun submitAnswer(choiceIndex: Int): QuizAnswerOutcome {
        check(state == QuizSessionState.IN_PROGRESS) { "Session already finished ($state)" }
        val q = currentQuestion
        val isCorrect = choiceIndex == q.correctIndex
        return recordOutcome(AnsweredItem(currentItem, isCorrect, pickedIndex = choiceIndex), q.correctIndex)
    }

    fun submitSimonResult(roundsCleared: Int): QuizAnswerOutcome {
        check(state == QuizSessionState.IN_PROGRESS) { "Session already finished ($state)" }
        check(currentItem is SessionItem.SimonGame) {
            "Current session item at index $currentIndex is not a SimonGame"
        }
        val passed = roundsCleared >= SIMON_ROUNDS_TO_PASS
        return recordOutcome(AnsweredItem(currentItem, passed, roundsCleared = roundsCleared), correctIndex = -1)
    }

    private fun recordOutcome(entry: AnsweredItem, correctIndex: Int): QuizAnswerOutcome {
        if (entry.isCorrect) correctCount++
        answered.add(entry)
        val answeredIdx = currentIndex
        if (currentIndex < items.lastIndex) {
            currentIndex++
        }
        return QuizAnswerOutcome(
            isCorrect = entry.isCorrect,
            correctIndex = correctIndex,
            questionIndex = answeredIdx,
            correctCount = correctCount,
            totalQuestions = totalQuestions,
            requiredCorrect = requiredCorrect,
            sessionState = state
        )
    }

    companion object {
        fun fromItems(
            items: List<SessionItem>,
            requiredCorrect: Int = 4
        ): QuizSessionEngine = QuizSessionEngine(items, requiredCorrect, Unit)

        /** Rounds (out of 3) a kid must clear for a mixed-in Simon Says game to score its point. */
        const val SIMON_ROUNDS_TO_PASS = 2

        /**
         * Builds a mixed session of [totalCount] items: exactly one 3-round [SessionItem.SimonGame] at a
         * random position, the rest riddle/trivia questions. One-item sessions stay a plain question.
         * When [hasPinnedFirst] is true, index 0 is always preserved for the pinned first question.
         */
        fun buildMixedSessionItems(
            totalCount: Int,
            simonEnabled: Boolean,
            simonRoundLengths: List<Int> = DailyChallengeSelector.SIMON_ROUND_LENGTHS,
            seed: Long,
            hasPinnedFirst: Boolean = false,
            pickQuizQuestions: (Int) -> List<MultipleChoiceQuestion>
        ): List<SessionItem> {
            val includeSimon = simonEnabled && totalCount > 1
            val quizCount = if (includeSimon) totalCount - 1 else totalCount.coerceAtLeast(1)
            val items: MutableList<SessionItem> = pickQuizQuestions(quizCount)
                .map { SessionItem.QuizQuestion(it) }
                .toMutableList()
            if (includeSimon) {
                val firstSlot = if (hasPinnedFirst && items.isNotEmpty()) 1 else 0
                val slot = Random(seed).nextInt(firstSlot, items.size + 1)
                items.add(
                    slot,
                    SessionItem.SimonGame(DailyChallengeSelector.generateSimonRounds(seed, simonRoundLengths))
                )
            }
            return items
        }
    }
}
