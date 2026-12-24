package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GonzoBankTest {

    @Test
    fun builtInGonzoQuestionsAreValidAndCoverAllOfficialImages() {
        val questions = GonzoBank.questions
        assertEquals(47, questions.size)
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
        assertEquals(28, GonzoBank.IMAGE_KEYS.size)
        assertEquals(GonzoBank.IMAGE_KEYS.toSet(), usedKeys)

        val totalQ = questions.first { it.id == "g28" }
        assertEquals("29", totalQ.choices[totalQ.correctIndex])

        val crimsonTypeQ = questions.first { it.id == "g29" }
        assertEquals("Mythic", crimsonTypeQ.choices[crimsonTypeQ.correctIndex])

        val origonzoTierQ = questions.first { it.id == "g42" }
        assertEquals("Origonzo Gonzos", origonzoTierQ.choices[origonzoTierQ.correctIndex])

        val origonzoCharQ = questions.first { it.id == "g43" }
        assertEquals("Original Gonzo (OG)", origonzoCharQ.choices[origonzoCharQ.correctIndex])
    }

    @Test
    fun rosterHasEveryOfficialGonzoAndGalleryShowsThemAll() {
        val official = GonzoRoster.officialTiers.flatMap { it.gonzos }
        assertEquals(8, GonzoRoster.officialTiers.size)
        assertEquals(29, official.size)
        assertEquals(GonzoBank.IMAGE_KEYS, official.map { it.imageKey }.filter { it.isNotEmpty() })
        assertEquals(listOf("God Gonzo"), official.filter { it.imageKey.isEmpty() }.map { it.name })
        assertEquals(
            (GonzoRoster.officialTiers + GonzoRoster.bonusTier).toSet(),
            GonzoRoster.galleryRows.flatten().toSet()
        )
        // More than 12 tiles in a row runs off the TV screen
        assertTrue(GonzoRoster.galleryRows.all { row -> row.sumOf { it.gonzos.size } <= 12 })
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
        assertEquals(48, pool.size)
        assertTrue(pool.any { it.id == "cg1" })

        val forced = DailyChallengeSelector.selectForDate(LocalDate.of(2026, 12, 21), cfg)
        assertTrue(forced is DailyChallenge.GonzoChallenge)
        assertEquals("cg1", (forced as DailyChallenge.GonzoChallenge).question.id)
    }
}
