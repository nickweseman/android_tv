package com.tvquest.screensaver.engine

import java.time.LocalDate
import kotlin.random.Random

object DailyChallengeSelector {

    val SIMON_ROUND_LENGTHS: List<Int> = listOf(3, 4, 5)

    fun selectForDate(date: LocalDate): DailyChallenge {
        val epochDay = date.toEpochDay()
        val slot = Math.floorMod(epochDay, 3L).toInt()
        val cycle = Math.floorDiv(epochDay, 3L)

        return when (slot) {
            0 -> {
                val index = Math.floorMod(cycle, ContentBank.riddles.size.toLong()).toInt()
                DailyChallenge.RiddleChallenge(ContentBank.riddles[index])
            }
            1 -> {
                val index = Math.floorMod(cycle, ContentBank.trivia.size.toLong()).toInt()
                DailyChallenge.TriviaChallenge(ContentBank.trivia[index])
            }
            else -> {
                val seed = epochDay * 31_337L + 7_919L
                DailyChallenge.SimonChallenge(
                    seed = seed,
                    rounds = generateSimonRounds(seed)
                )
            }
        }
    }

    fun selectBonus(seed: Long, preferredType: ChallengeType? = null): DailyChallenge {
        val rng = Random(seed)
        val type = preferredType ?: ChallengeType.entries[rng.nextInt(ChallengeType.entries.size)]
        return when (type) {
            ChallengeType.RIDDLE -> {
                DailyChallenge.RiddleChallenge(ContentBank.riddles[rng.nextInt(ContentBank.riddles.size)])
            }
            ChallengeType.TRIVIA -> {
                DailyChallenge.TriviaChallenge(ContentBank.trivia[rng.nextInt(ContentBank.trivia.size)])
            }
            ChallengeType.SIMON_SAYS -> {
                DailyChallenge.SimonChallenge(
                    seed = seed,
                    rounds = generateSimonRounds(seed)
                )
            }
        }
    }

    fun generateSimonRounds(seed: Long): List<List<DpadDirection>> {
        val rng = Random(seed)
        val directions = DpadDirection.entries
        return SIMON_ROUND_LENGTHS.map { length ->
            val steps = mutableListOf<DpadDirection>()
            repeat(length) {
                var candidate = directions[rng.nextInt(directions.size)]
                // Avoid 3 identical directions in a row so every sequence feels fun and fair
                while (steps.size >= 2 &&
                    steps[steps.size - 1] == candidate &&
                    steps[steps.size - 2] == candidate
                ) {
                    candidate = directions[rng.nextInt(directions.size)]
                }
                steps.add(candidate)
            }
            steps.toList()
        }
    }
}
