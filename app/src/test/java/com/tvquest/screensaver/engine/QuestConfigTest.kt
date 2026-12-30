package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuestConfigTest {

    @Test
    fun parsesFullRemoteConfigJson() {
        val json = """
            {
              "version": 1,
              "enabledTypes": {
                "riddle": true, "trivia": false, "simonSays": true, "memoryMatch": false, "gonzoHunt": false,
                "gonzoBattle": false, "gonzoImpostor": false, "gonzoLineup": false, "gonzoFlash": false, "gonzoScramble": false,
                "gonzoZoom": false, "gonzoBop": false, "gonzoShuffle": false, "gonzoPuzzle": false, "gonzoMaze": false
              },
              "matchPairs": 9,
              "simonRoundLengths": [2, 3, 4],
              "soundEnabled": false,
              "disabledQuestionIds": ["r01", "r02"],
              "customQuestions": [
                {
                  "id": "c1",
                  "type": "RIDDLE",
                  "category": "Parent Pick",
                  "prompt": "What has 4 wheels and carries groceries?",
                  "choices": ["A cart", "A boat", "A plane", "A hat"],
                  "correctIndex": 0,
                  "hint": "Push it down the aisle!",
                  "funFact": "Shopping carts were invented in 1937.",
                  "enabled": true
                },
                {
                  "id": "c2",
                  "type": "TRIVIA",
                  "category": "Disabled",
                  "prompt": "Should be ignored when disabled",
                  "choices": ["A", "B", "C", "D"],
                  "correctIndex": 0,
                  "enabled": false
                }
              ],
              "override": {
                "mode": "force_challenge",
                "date": "2026-12-21",
                "forceType": "RIDDLE",
                "forceQuestionId": "c1",
                "updatedAt": "2026-12-21T20:00:00Z"
              },
              "updatedAt": "2026-12-21T20:00:00Z"
            }
        """.trimIndent()

        val cfg = QuestConfig.fromJson(json)
        assertEquals(listOf(ChallengeType.RIDDLE, ChallengeType.SIMON_SAYS), cfg.enabledChallengeTypes())
        assertEquals(listOf(2, 3, 4), cfg.simonRoundLengths)
        assertEquals(9, cfg.matchPairs)
        assertFalse(cfg.soundEnabled)
        assertEquals(setOf("r01", "r02"), cfg.disabledQuestionIds)
        assertEquals(1, cfg.customQuestions.size)
        assertEquals("c1", cfg.customQuestions[0].id)

        val today = LocalDate.of(2026, 12, 21)
        val active = cfg.activeOverrideFor(today)
        assertNotNull(active)
        assertEquals(OverrideMode.FORCE_CHALLENGE, active!!.mode)
        assertNull(cfg.activeOverrideFor(today.plusDays(1)))
    }

    @Test
    fun malformedJsonAndAllDisabledFallbackSafely() {
        assertEquals(QuestConfig.DEFAULT, QuestConfig.fromJson("{not valid json"))

        val allOff = QuestConfig.fromJson(
            """{"enabledTypes":{"riddle":false,"trivia":false,"simonSays":false,"memoryMatch":false,"gonzoHunt":false,"gonzoBattle":false,"gonzoImpostor":false,"gonzoLineup":false,"gonzoFlash":false,"gonzoScramble":false,"gonzoZoom":false,"gonzoBop":false,"gonzoShuffle":false,"gonzoPuzzle":false,"gonzoMaze":false}}"""
        )
        assertEquals(listOf(ChallengeType.RIDDLE), allOff.enabledChallengeTypes())
    }

    @Test
    fun selectorRespectsForceQuestionOverrideAndSimonDifficulty() {
        val today = LocalDate.of(2026, 12, 21)
        val customQ = MultipleChoiceQuestion(
            id = "c99",
            type = ChallengeType.TRIVIA,
            category = "Parent Pick",
            prompt = "Which planet is closest to the Sun?",
            choices = listOf("Mercury", "Venus", "Earth", "Mars"),
            correctIndex = 0,
            hint = "It starts with M!",
            funFact = "Mercury zooms around the Sun in just 88 Earth days."
        )

        val forcedQuestionCfg = QuestConfig(
            customQuestions = listOf(customQ),
            override = ScreensaverOverride(
                mode = OverrideMode.FORCE_CHALLENGE,
                date = today,
                forceType = ChallengeType.TRIVIA,
                forceQuestionId = "c99"
            )
        )
        val selected = DailyChallengeSelector.selectForDate(today, forcedQuestionCfg)
        assertTrue(selected is DailyChallenge.TriviaChallenge)
        assertEquals("c99", (selected as DailyChallenge.TriviaChallenge).question.id)

        val simonEasyCfg = QuestConfig(
            riddleEnabled = false,
            triviaEnabled = false,
            simonEnabled = true,
            matchEnabled = false,
            huntEnabled = false,
            gonzoBattleEnabled = false,
            gonzoImpostorEnabled = false,
            gonzoLineupEnabled = false,
            gonzoFlashEnabled = false,
            gonzoScrambleEnabled = false,
            gonzoZoomEnabled = false,
            gonzoBopEnabled = false,
            gonzoShuffleEnabled = false,
            gonzoPuzzleEnabled = false,
            gonzoMazeEnabled = false,
            simonRoundLengths = listOf(2, 3, 4)
        )
        val simon = DailyChallengeSelector.selectForDate(today, simonEasyCfg)
        assertTrue(simon is DailyChallenge.SimonChallenge)
        assertEquals(listOf(2, 3, 4), (simon as DailyChallenge.SimonChallenge).rounds.map { it.size })
    }

    @Test
    fun selectorSkipsDisabledBuiltInQuestions() {
        val cfg = QuestConfig(
            riddleEnabled = true,
            triviaEnabled = false,
            simonEnabled = false,
            matchEnabled = false,
            huntEnabled = false,
            gonzoBattleEnabled = false,
            gonzoImpostorEnabled = false,
            gonzoLineupEnabled = false,
            gonzoFlashEnabled = false,
            gonzoScrambleEnabled = false,
            gonzoZoomEnabled = false,
            gonzoBopEnabled = false,
            gonzoShuffleEnabled = false,
            gonzoPuzzleEnabled = false,
            gonzoMazeEnabled = false,
            disabledQuestionIds = setOf("r01", "r02", "r03")
        )
        val start = LocalDate.of(2026, 1, 1)
        for (offset in 0L..40L) {
            val ch = DailyChallengeSelector.selectForDate(start.plusDays(offset), cfg)
            assertTrue(ch is DailyChallenge.RiddleChallenge)
            val id = (ch as DailyChallenge.RiddleChallenge).question.id
            assertFalse("Disabled riddle $id should not be selected", id in cfg.disabledQuestionIds)
        }
    }

    @Test
    fun allGonzoGamesDefaultOnAndDisableIndividually() {
        val defaults = QuestConfig.fromJson("{}")
        assertTrue(defaults.gonzoBattleEnabled)
        assertTrue(defaults.gonzoImpostorEnabled)
        assertTrue(defaults.gonzoLineupEnabled)
        assertTrue(defaults.gonzoFlashEnabled)
        assertTrue(defaults.gonzoScrambleEnabled)
        assertEquals(12, defaults.enabledGonzoMiniGames().size)
        assertEquals(15, defaults.enabledChallengeTypes().size)

        val twoOff = QuestConfig.fromJson(
            """{"enabledTypes":{"gonzoBattle":false,"gonzoFlash":false,"gonzoBop":false},"override":{"mode":"force_challenge","date":"2026-12-24","forceType":"GONZO_SCRAMBLE"}}"""
        )
        assertFalse(twoOff.gonzoBattleEnabled)
        assertTrue(twoOff.gonzoImpostorEnabled)
        assertTrue(twoOff.gonzoLineupEnabled)
        assertFalse(twoOff.gonzoFlashEnabled)
        assertTrue(twoOff.gonzoScrambleEnabled)
        assertEquals(
            listOf(
                ChallengeType.MEMORY_MATCH,
                ChallengeType.GONZO_HUNT,
                ChallengeType.GONZO_IMPOSTOR,
                ChallengeType.GONZO_LINEUP,
                ChallengeType.GONZO_SCRAMBLE,
                ChallengeType.GONZO_ZOOM,
                ChallengeType.GONZO_SHUFFLE,
                ChallengeType.GONZO_PUZZLE,
                ChallengeType.GONZO_MAZE
            ),
            twoOff.enabledGonzoMiniGames()
        )
        val forced = DailyChallengeSelector.selectForDate(LocalDate.of(2026, 12, 24), twoOff)
        assertTrue(forced is DailyChallenge.ScrambleChallenge)

        val forcedMaze = QuestConfig.fromJson("""{"override":{"mode":"force_challenge","date":"2026-12-24","forceType":"GONZO_MAZE"}}""")
        assertTrue(DailyChallengeSelector.selectForDate(LocalDate.of(2026, 12, 24), forcedMaze) is DailyChallenge.MazeChallenge)
    }

    @Test
    fun newPartyGonzoGamesDefaultOffAndEnableIndividually() {
        val defaults = QuestConfig.fromJson("{}")
        assertFalse(defaults.gonzoCatchEnabled)
        assertFalse(defaults.gonzoTwinEnabled)
        assertFalse(defaults.gonzoCodeEnabled)
        assertFalse(defaults.gonzoTrailEnabled)
        assertFalse(defaults.gonzoSpinEnabled)
        assertEquals(12, defaults.enabledGonzoMiniGames().size)
        assertEquals(15, defaults.enabledChallengeTypes().size)

        val enabledTwo = QuestConfig.fromJson(
            """{"enabledTypes":{"gonzoCatch":true,"gonzoSpin":true},"override":{"mode":"force_challenge","date":"2026-12-30","forceType":"GONZO_CODE"}}"""
        )
        assertTrue(enabledTwo.gonzoCatchEnabled)
        assertFalse(enabledTwo.gonzoTwinEnabled)
        assertFalse(enabledTwo.gonzoCodeEnabled)
        assertFalse(enabledTwo.gonzoTrailEnabled)
        assertTrue(enabledTwo.gonzoSpinEnabled)
        assertEquals(14, enabledTwo.enabledGonzoMiniGames().size)
        assertEquals(17, enabledTwo.enabledChallengeTypes().size)
        assertTrue(DailyChallengeSelector.selectForDate(LocalDate.of(2026, 12, 30), enabledTwo) is DailyChallenge.CodeChallenge)
    }
}
