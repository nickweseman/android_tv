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

    @Test
    fun mixedSessionAlwaysHasOneThreeRoundSimonGameAtRandomPositions() {
        val pool = ContentBank.riddles.take(20)
        val simonPositions = mutableSetOf<Int>()

        for (seed in 1L..60L) {
            val items = QuizSessionEngine.buildMixedSessionItems(
                totalCount = 5,
                simonEnabled = true,
                simonRoundLengths = listOf(7, 8, 9),
                seed = seed
            ) { quizCount -> pool.take(quizCount) }

            assertEquals(5, items.size)
            val games = items.filterIsInstance<SessionItem.SimonGame>()
            assertEquals(1, games.size)
            assertEquals(listOf(7, 8, 9), games.single().rounds.map { it.size })
            simonPositions.add(items.indexOf(games.single()))
        }

        assertEquals(setOf(0, 1, 2, 3, 4), simonPositions)
    }

    @Test
    fun mixedSessionRespectsSimonDisabledAndPinnedFirst() {
        val pool = ContentBank.trivia.take(10)

        // When Simon Says is disabled, all 5 items must be quiz questions
        val noSimon = QuizSessionEngine.buildMixedSessionItems(
            totalCount = 5,
            simonEnabled = false,
            seed = 42L
        ) { quizCount -> pool.take(quizCount) }
        assertEquals(5, noSimon.size)
        assertTrue(noSimon.all { it is SessionItem.QuizQuestion })

        // When a first question is pinned, index 0 is never replaced by Simon Says
        val pinned = pool.first()
        for (seed in 1L..30L) {
            val items = QuizSessionEngine.buildMixedSessionItems(
                totalCount = 5,
                simonEnabled = true,
                seed = seed,
                hasPinnedFirst = true
            ) { quizCount -> pool.take(quizCount) }
            assertEquals(5, items.size)
            val first = items[0]
            assertTrue("Index 0 must remain the pinned QuizQuestion", first is SessionItem.QuizQuestion && first.question.id == pinned.id)
        }
    }

    @Test
    fun mixedSessionEngineScoresQuizAndSimonRoundsTogether() {
        val questions = ContentBank.riddles.take(3)
        val items = listOf(
            SessionItem.QuizQuestion(questions[0]),
            SessionItem.SimonGame(listOf(listOf(DpadDirection.UP, DpadDirection.RIGHT, DpadDirection.DOWN))),
            SessionItem.QuizQuestion(questions[1]),
            SessionItem.QuizQuestion(questions[2]),
            SessionItem.SimonGame(listOf(listOf(DpadDirection.LEFT, DpadDirection.UP, DpadDirection.RIGHT, DpadDirection.DOWN)))
        )

        // Pass with 4/5 (miss first Simon game, nail everything else including final Simon game)
        val passEngine = QuizSessionEngine.fromItems(items, requiredCorrect = 4)
        assertTrue(passEngine.hasSimonItems)
        assertEquals(QuizSessionState.IN_PROGRESS, passEngine.submitAnswer(questions[0].correctIndex).sessionState)
        assertEquals(QuizSessionState.IN_PROGRESS, passEngine.submitSimonResult(roundsCleared = 1).sessionState)
        assertEquals(QuizSessionState.IN_PROGRESS, passEngine.submitAnswer(questions[1].correctIndex).sessionState)
        assertEquals(QuizSessionState.IN_PROGRESS, passEngine.submitAnswer(questions[2].correctIndex).sessionState)
        val finalPass = passEngine.submitSimonResult(roundsCleared = 2)
        assertEquals(4, finalPass.correctCount)
        assertEquals(QuizSessionState.PASSED, finalPass.sessionState)

        // Fail with 3/5 (miss one quiz + final Simon game)
        val failEngine = QuizSessionEngine.fromItems(items, requiredCorrect = 4)
        failEngine.submitAnswer((questions[0].correctIndex + 1) % 4)
        failEngine.submitSimonResult(roundsCleared = 2)
        failEngine.submitAnswer(questions[1].correctIndex)
        failEngine.submitAnswer(questions[2].correctIndex)
        val finalFail = failEngine.submitSimonResult(roundsCleared = 1)
        assertEquals(3, finalFail.correctCount)
        assertEquals(QuizSessionState.FAILED_RETRY, finalFail.sessionState)
    }

    @Test
    fun finishedChallengesAreKeptForLookingBack() {
        val question = SessionItem.QuizQuestion(ContentBank.riddles.first())
        val simon = SessionItem.SimonGame(DailyChallengeSelector.generateSimonRounds(1L))
        val session = QuizSessionEngine.fromItems(listOf(question, simon), requiredCorrect = 1)
        assertTrue(session.answeredItems.isEmpty())

        val wrong = (question.question.correctIndex + 1) % 4
        session.submitAnswer(wrong)
        session.submitSimonResult(roundsCleared = 2)

        assertEquals(
            listOf(
                AnsweredItem(question, isCorrect = false, pickedIndex = wrong),
                AnsweredItem(simon, isCorrect = true, roundsCleared = 2)
            ),
            session.answeredItems
        )
    }
}
