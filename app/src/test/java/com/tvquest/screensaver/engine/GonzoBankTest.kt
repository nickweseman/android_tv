package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GonzoBankTest {

    @Test
    fun builtInGonzoQuestionsAreValidAndCoverAllEightImages() {
        val questions = GonzoBank.questions
        assertEquals(10, questions.size)
        assertEquals(questions.size, questions.map { it.id }.toSet().size)

        for (q in questions) {
            assertEquals(ChallengeType.GONZO, q.type)
            assertEquals(4, q.choices.size)
            assertTrue(q.correctIndex in 0..3)
            assertTrue(q.prompt.isNotBlank())
            assertTrue(q.hint.isNotBlank())
            assertTrue(q.funFact.isNotBlank())
        }

        val usedKeys = questions.map { it.imageKey }.filter { it.isNotEmpty() }.toSet()
        assertEquals(GonzoBank.IMAGE_KEYS.toSet(), usedKeys)
    }

    @Test
    fun questConfigParsesCustomGonzoQuestionWithImageKeyAndOverride() {
        val json = """
            {
              "customQuestions": [
                {
                  "id": "cg1",
                  "type": "GONZO",
                  "category": "Epic Gonzos",
                  "prompt": "Which Gonzo has the giant prize box?",
                  "choices": ["MrBeast Gonzo", "Gunzo", "Lazy Gonzo", "67 Gonzo"],
                  "correctIndex": 0,
                  "hint": "Look for the cash!",
                  "funFact": "Giveaway time!",
                  "imageKey": "gonzo_mrbeast",
                  "enabled": true
                }
              ],
              "override": {
                "mode": "force_challenge",
                "date": "2026-12-21",
                "forceType": "GONZO",
                "forceQuestionId": "cg1"
              }
            }
        """.trimIndent()

        val cfg = QuestConfig.fromJson(json)
        assertEquals(1, cfg.customQuestions.size)
        val custom = cfg.customQuestions.first()
        assertEquals(ChallengeType.GONZO, custom.type)
        assertEquals("gonzo_mrbeast", custom.imageKey)

        val pool = DailyChallengeSelector.activePoolFor(ChallengeType.GONZO, cfg)
        assertEquals(11, pool.size)
        assertTrue(pool.any { it.id == "cg1" })

        val forced = DailyChallengeSelector.selectForDate(LocalDate.of(2026, 12, 21), cfg)
        assertTrue(forced is DailyChallenge.GonzoChallenge)
        assertEquals("cg1", (forced as DailyChallenge.GonzoChallenge).question.id)
    }
}
