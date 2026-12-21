package com.tvquest.screensaver.engine

import kotlin.random.Random

enum class QuizSessionState {
    IN_PROGRESS,
    PASSED,
    FAILED_RETRY
}

sealed class SessionItem {
    data class QuizQuestion(val question: MultipleChoiceQuestion) : SessionItem()
    data class SimonRound(
        val sequence: List<DpadDirection>,
        val roundNumber: Int = 1
    ) : SessionItem()
}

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

    private val results = mutableListOf<Boolean>()

    val answeredResults: List<Boolean>
        get() = results.toList()

    val totalQuestions: Int
        get() = items.size

    val hasSimonItems: Boolean
        get() = items.any { it is SessionItem.SimonRound }

    val state: QuizSessionState
        get() = when {
            results.size < items.size -> QuizSessionState.IN_PROGRESS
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
        return recordOutcome(isCorrect = isCorrect, correctIndex = q.correctIndex)
    }

    fun submitSimonResult(passed: Boolean): QuizAnswerOutcome {
        check(state == QuizSessionState.IN_PROGRESS) { "Session already finished ($state)" }
        check(currentItem is SessionItem.SimonRound) {
            "Current session item at index $currentIndex is not a SimonRound"
        }
        return recordOutcome(isCorrect = passed, correctIndex = -1)
    }

    private fun recordOutcome(isCorrect: Boolean, correctIndex: Int): QuizAnswerOutcome {
        if (isCorrect) correctCount++
        results.add(isCorrect)
        val answeredIdx = currentIndex
        if (currentIndex < items.lastIndex) {
            currentIndex++
        }
        return QuizAnswerOutcome(
            isCorrect = isCorrect,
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

        /**
         * Determines how many Simon Says rounds to mix into a riddle/trivia session.
         * For sessions of 3+ items (including the default 5-question session), randomly picks
         * 1 or 2 Simon Says rounds when Simon Says is enabled.
         */
        fun mixedSimonCount(
            totalCount: Int,
            simonEnabled: Boolean,
            rng: Random
        ): Int {
            if (!simonEnabled || totalCount <= 1) return 0
            if (totalCount == 2) return 1
            return rng.nextInt(1, 3) // 1 or 2
        }

        /**
         * Builds a mixed session of [totalCount] items by interleaving 1–2 [SessionItem.SimonRound]
         * items at random positions among the selected riddle/trivia questions.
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
            val rng = Random(seed)
            val simonCount = mixedSimonCount(totalCount, simonEnabled, rng)
            val quizCount = (totalCount - simonCount).coerceAtLeast(1)
            val quizQuestions = pickQuizQuestions(quizCount)
            if (simonCount == 0) {
                return quizQuestions.map { SessionItem.QuizQuestion(it) }
            }

            val finalSize = quizQuestions.size + simonCount
            val startSlot = if (hasPinnedFirst && finalSize > 1) 1 else 0
            val candidateSlots = (startSlot until finalSize).toMutableList()
            candidateSlots.shuffle(rng)
            val simonSlots = candidateSlots.take(simonCount).sorted().toSet()

            val lengths = if (simonRoundLengths.isEmpty()) {
                DailyChallengeSelector.SIMON_ROUND_LENGTHS
            } else {
                simonRoundLengths
            }

            val result = mutableListOf<SessionItem>()
            var quizIdx = 0
            var simonIdx = 0
            for (slot in 0 until finalSize) {
                if (slot in simonSlots) {
                    val stepLen = lengths[simonIdx % lengths.size]
                    val simonSeed = seed xor ((simonIdx + 1).toLong() * 0x9E3779B97F4A7C15UL.toLong())
                    val sequence = DailyChallengeSelector.generateSimonRounds(
                        seed = simonSeed,
                        roundLengths = listOf(stepLen)
                    ).first()
                    result.add(SessionItem.SimonRound(sequence = sequence, roundNumber = simonIdx + 1))
                    simonIdx++
                } else {
                    result.add(SessionItem.QuizQuestion(quizQuestions[quizIdx]))
                    quizIdx++
                }
            }
            return result
        }
    }
}
