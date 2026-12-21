package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizSessionAndHistoryTest {

    @Test
    fun contentBankHasAtLeast180CuratedQuestions() {
        assertTrue("Expected at least 90 riddles", ContentBank.riddles.size >= 90)
        assertTrue("Expected at least 90 trivia questions", ContentBank.trivia.size >= 90)
        assertTrue("Expected at least 180 total questions", ContentBank.allQuestions.size >= 180)
    }

    @Test
    fun quizSessionPassesWithFourOfFiveAndFailsWithThreeOfFive() {
        val five = ContentBank.riddles.take(5)
        val passSession = QuizSessionEngine(five, requiredCorrect = 4)

        // Miss #1, get #2..#5 right -> 4/5 PASS
        val o1 = passSession.submitAnswer((five[0].correctIndex + 1) % 4)
        assertEquals(QuizSessionState.IN_PROGRESS, o1.sessionState)
        for (i in 1..3) {
            val o = passSession.submitAnswer(five[i].correctIndex)
            assertEquals(QuizSessionState.IN_PROGRESS, o.sessionState)
        }
        val o5 = passSession.submitAnswer(five[4].correctIndex)
        assertEquals(4, o5.correctCount)
        assertEquals(QuizSessionState.PASSED, o5.sessionState)

        // Miss #1 and #2, get #3..#5 right -> 3/5 FAILED_RETRY
        val failSession = QuizSessionEngine(five, requiredCorrect = 4)
        failSession.submitAnswer((five[0].correctIndex + 1) % 4)
        failSession.submitAnswer((five[1].correctIndex + 1) % 4)
        failSession.submitAnswer(five[2].correctIndex)
        failSession.submitAnswer(five[3].correctIndex)
        val f5 = failSession.submitAnswer(five[4].correctIndex)
        assertEquals(3, f5.correctCount)
        assertEquals(QuizSessionState.FAILED_RETRY, f5.sessionState)
    }

    @Test
    fun questionHistoryNeverRepeatsUntilEntirePoolExhausted() {
        val pool = ContentBank.riddles.take(15)
        val tracker = QuestionHistoryTracker(InMemoryQuestionHistoryStorage())
        val seenAcrossSessions = mutableListOf<String>()

        // 3 sessions of 5 questions = all 15 unique questions with zero repeats
        for (sessionNum in 1..3) {
            val batch = tracker.pickUnseenBatch(pool, count = 5, seed = sessionNum.toLong())
            assertEquals(5, batch.size)
            batch.forEach { q ->
                seenAcrossSessions.add(q.id)
                tracker.markSeen(q.id)
            }
        }
        assertEquals(15, seenAcrossSessions.toSet().size)

        // 4th session cleanly recycles after all 15 were exhausted
        val recycled = tracker.pickUnseenBatch(pool, count = 5, seed = 99L)
        assertEquals(5, recycled.size)
        assertEquals(5, recycled.map { it.id }.toSet().size)
    }
}
