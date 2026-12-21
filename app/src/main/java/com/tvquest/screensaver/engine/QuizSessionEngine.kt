package com.tvquest.screensaver.engine

enum class QuizSessionState {
    IN_PROGRESS,
    PASSED,
    FAILED_RETRY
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

class QuizSessionEngine(
    val questions: List<MultipleChoiceQuestion>,
    val requiredCorrect: Int = 4
) {
    init {
        require(questions.isNotEmpty()) { "QuizSessionEngine requires at least 1 question" }
        require(requiredCorrect in 1..questions.size) {
            "requiredCorrect ($requiredCorrect) must be between 1 and ${questions.size}"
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
        get() = questions.size

    val state: QuizSessionState
        get() = when {
            results.size < questions.size -> QuizSessionState.IN_PROGRESS
            correctCount >= requiredCorrect -> QuizSessionState.PASSED
            else -> QuizSessionState.FAILED_RETRY
        }

    val currentQuestion: MultipleChoiceQuestion
        get() = questions[currentIndex.coerceAtMost(questions.lastIndex)]

    fun submitAnswer(choiceIndex: Int): QuizAnswerOutcome {
        check(state == QuizSessionState.IN_PROGRESS) { "Session already finished ($state)" }
        val q = currentQuestion
        val isCorrect = choiceIndex == q.correctIndex
        if (isCorrect) correctCount++
        results.add(isCorrect)
        val answeredIdx = currentIndex
        if (currentIndex < questions.lastIndex) {
            currentIndex++
        }
        return QuizAnswerOutcome(
            isCorrect = isCorrect,
            correctIndex = q.correctIndex,
            questionIndex = answeredIdx,
            correctCount = correctCount,
            totalQuestions = totalQuestions,
            requiredCorrect = requiredCorrect,
            sessionState = state
        )
    }
}
