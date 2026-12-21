package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentBankTest {

    @Test
    fun hasAtLeastSixtyCuratedQuestions() {
        assertTrue("Expected at least 30 riddles", ContentBank.riddles.size >= 30)
        assertTrue("Expected at least 30 trivia questions", ContentBank.trivia.size >= 30)
        assertTrue("Expected at least 60 total questions", ContentBank.allQuestions.size >= 60)
    }

    @Test
    fun allIdsAndPromptsAreUnique() {
        val ids = ContentBank.allQuestions.map { it.id }
        assertEquals("Duplicate question IDs found", ids.size, ids.toSet().size)

        val prompts = ContentBank.allQuestions.map { it.prompt.trim().lowercase() }
        assertEquals("Duplicate question prompts found", prompts.size, prompts.toSet().size)
    }

    @Test
    fun everyQuestionHasValidChoicesAnswerHintAndFunFact() {
        for (q in ContentBank.allQuestions) {
            assertEquals("Question ${q.id} must have 4 choices", 4, q.choices.size)
            assertTrue("Question ${q.id} has blank prompt", q.prompt.isNotBlank())
            assertTrue("Question ${q.id} has blank category", q.category.isNotBlank())
            assertTrue("Question ${q.id} has blank hint", q.hint.isNotBlank())
            assertTrue("Question ${q.id} has blank funFact", q.funFact.isNotBlank())
            assertTrue(
                "Question ${q.id} correctIndex ${q.correctIndex} out of bounds",
                q.correctIndex in 0..3
            )
            assertTrue(
                "Question ${q.id} has blank choice",
                q.choices.all { it.isNotBlank() }
            )
            assertEquals(
                "Question ${q.id} has duplicate choices",
                4,
                q.choices.map { it.trim().lowercase() }.toSet().size
            )
        }
    }

    @Test
    fun riddlesAndTriviaCarryMatchingChallengeTypes() {
        assertTrue(ContentBank.riddles.all { it.type == ChallengeType.RIDDLE })
        assertTrue(ContentBank.trivia.all { it.type == ChallengeType.TRIVIA })
    }
}
