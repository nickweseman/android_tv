package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyChallengeSelectorTest {

    @Test
    fun selectionIsDeterministicForSameDate() {
        val date = LocalDate.of(2026, 12, 21)
        val first = DailyChallengeSelector.selectForDate(date)
        val second = DailyChallengeSelector.selectForDate(date)
        assertEquals(first, second)
    }

    @Test
    fun cyclesAcrossAllFifteenChallengeTypesInFifteenConsecutiveDays() {
        val start = LocalDate.of(2026, 12, 21)
        val types = (0L..14L).map { offset ->
            DailyChallengeSelector.selectForDate(start.plusDays(offset)).type
        }
        assertEquals(
            setOf(
                ChallengeType.RIDDLE,
                ChallengeType.TRIVIA,
                ChallengeType.SIMON_SAYS,
                ChallengeType.MEMORY_MATCH,
                ChallengeType.GONZO_HUNT,
                ChallengeType.GONZO_BATTLE,
                ChallengeType.GONZO_IMPOSTOR,
                ChallengeType.GONZO_LINEUP,
                ChallengeType.GONZO_FLASH,
                ChallengeType.GONZO_SCRAMBLE,
                ChallengeType.GONZO_ZOOM,
                ChallengeType.GONZO_BOP,
                ChallengeType.GONZO_SHUFFLE,
                ChallengeType.GONZO_PUZZLE,
                ChallengeType.GONZO_MAZE
            ),
            types.toSet()
        )
    }

    @Test
    fun doesNotRepeatRiddlesAcrossFullRiddleBankCycle() {
        val start = LocalDate.of(2026, 1, 1)
        val riddleIds = mutableListOf<String>()
        var day = 0L
        while (riddleIds.size < ContentBank.riddles.size) {
            val challenge = DailyChallengeSelector.selectForDate(start.plusDays(day))
            if (challenge is DailyChallenge.RiddleChallenge) {
                riddleIds.add(challenge.question.id)
            }
            day++
        }
        assertEquals(
            "Expected every riddle to appear once before repeating",
            ContentBank.riddles.size,
            riddleIds.toSet().size
        )
    }

    @Test
    fun doesNotRepeatTriviaAcrossFullTriviaBankCycle() {
        val start = LocalDate.of(2026, 1, 1)
        val triviaIds = mutableListOf<String>()
        var day = 0L
        while (triviaIds.size < ContentBank.trivia.size) {
            val challenge = DailyChallengeSelector.selectForDate(start.plusDays(day))
            if (challenge is DailyChallenge.TriviaChallenge) {
                triviaIds.add(challenge.question.id)
            }
            day++
        }
        assertEquals(
            "Expected every trivia question to appear once before repeating",
            ContentBank.trivia.size,
            triviaIds.toSet().size
        )
    }

    @Test
    fun simonRoundsHaveExpectedLengthsAndNoTripleRepeats() {
        for (seed in 1L..50L) {
            val rounds = DailyChallengeSelector.generateSimonRounds(seed)
            assertEquals(DailyChallengeSelector.SIMON_ROUND_LENGTHS, rounds.map { it.size })
            for (round in rounds) {
                for (i in 2 until round.size) {
                    val tripleRepeat = round[i] == round[i - 1] && round[i] == round[i - 2]
                    assertFalse("Seed $seed produced triple repeat in $round", tripleRepeat)
                }
            }
        }
    }

    @Test
    fun bonusChallengeRespectsPreferredType() {
        val riddle = DailyChallengeSelector.selectBonus(42L, ChallengeType.RIDDLE)
        val trivia = DailyChallengeSelector.selectBonus(42L, ChallengeType.TRIVIA)
        val simon = DailyChallengeSelector.selectBonus(42L, ChallengeType.SIMON_SAYS)

        assertTrue(riddle is DailyChallenge.RiddleChallenge)
        assertTrue(trivia is DailyChallenge.TriviaChallenge)
        assertTrue(simon is DailyChallenge.SimonChallenge)
    }
}
