package com.tvquest.screensaver.engine

import java.time.LocalDate
import kotlin.random.Random

object DailyChallengeSelector {

    val SIMON_ROUND_LENGTHS: List<Int> = listOf(3, 4, 5)

    fun selectForDate(date: LocalDate): DailyChallenge = selectForDate(date, QuestConfig.DEFAULT)

    fun selectForDate(date: LocalDate, config: QuestConfig): DailyChallenge {
        val epochDay = date.toEpochDay()
        val riddles = activeRiddles(config)
        val trivia = activeTrivia(config)
        val gonzos = activeGonzos(config)

        // Check if parent forced a specific challenge for today
        val activeOverride = config.activeOverrideFor(date)
        if (activeOverride != null && activeOverride.mode == OverrideMode.FORCE_CHALLENGE) {
            if (activeOverride.forceQuestionId.isNotEmpty()) {
                val allAvailable = (config.customQuestions + ContentBank.allQuestions + GonzoBank.questions)
                val exact = allAvailable.firstOrNull { it.id == activeOverride.forceQuestionId }
                if (exact != null) {
                    return when (exact.type) {
                        ChallengeType.TRIVIA -> DailyChallenge.TriviaChallenge(exact)
                        ChallengeType.GONZO -> DailyChallenge.GonzoChallenge(exact)
                        else -> DailyChallenge.RiddleChallenge(exact)
                    }
                }
            }
            val forcedType = activeOverride.forceType
            if (forcedType != null) {
                return buildChallengeForType(forcedType, epochDay, riddles, trivia, gonzos, config.simonRoundLengths)
            }
        }

        val enabledTypes = config.enabledChallengeTypes()
        val slot = Math.floorMod(epochDay, enabledTypes.size.toLong()).toInt()
        val cycle = Math.floorDiv(epochDay, enabledTypes.size.toLong())
        val chosenType = enabledTypes[slot]

        return buildChallengeForType(chosenType, cycle, riddles, trivia, gonzos, config.simonRoundLengths, epochDay)
    }

    fun selectBonus(
        seed: Long,
        preferredType: ChallengeType? = null,
        config: QuestConfig = QuestConfig.DEFAULT
    ): DailyChallenge {
        val rng = Random(seed)
        val enabledTypes = config.enabledChallengeTypes()
        val type = preferredType ?: enabledTypes[rng.nextInt(enabledTypes.size)]
        val riddles = activeRiddles(config)
        val trivia = activeTrivia(config)
        val gonzos = activeGonzos(config)
        return when (type) {
            ChallengeType.RIDDLE -> DailyChallenge.RiddleChallenge(riddles[rng.nextInt(riddles.size)])
            ChallengeType.TRIVIA -> DailyChallenge.TriviaChallenge(trivia[rng.nextInt(trivia.size)])
            ChallengeType.GONZO -> DailyChallenge.GonzoChallenge(gonzos[rng.nextInt(gonzos.size)])
            ChallengeType.SIMON_SAYS -> DailyChallenge.SimonChallenge(
                seed = seed,
                rounds = generateSimonRounds(seed, config.simonRoundLengths)
            )
        }
    }

    fun generateSimonRounds(
        seed: Long,
        roundLengths: List<Int> = SIMON_ROUND_LENGTHS
    ): List<List<DpadDirection>> {
        val rng = Random(seed)
        val directions = DpadDirection.entries
        val lengths = if (roundLengths.isEmpty()) SIMON_ROUND_LENGTHS else roundLengths
        return lengths.map { length ->
            val steps = mutableListOf<DpadDirection>()
            repeat(length) {
                var candidate = directions[rng.nextInt(directions.size)]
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

    fun activePoolFor(type: ChallengeType, config: QuestConfig = QuestConfig.DEFAULT): List<MultipleChoiceQuestion> {
        return when (type) {
            ChallengeType.RIDDLE -> activeRiddles(config)
            ChallengeType.TRIVIA -> activeTrivia(config)
            ChallengeType.GONZO -> activeGonzos(config)
            ChallengeType.SIMON_SAYS -> emptyList()
        }
    }

    private fun activeRiddles(config: QuestConfig): List<MultipleChoiceQuestion> {
        val filtered = ContentBank.riddles.filter { it.id !in config.disabledQuestionIds } +
            config.customQuestions.filter { it.type == ChallengeType.RIDDLE }
        return filtered.ifEmpty { ContentBank.riddles }
    }

    private fun activeTrivia(config: QuestConfig): List<MultipleChoiceQuestion> {
        val filtered = ContentBank.trivia.filter { it.id !in config.disabledQuestionIds } +
            config.customQuestions.filter { it.type == ChallengeType.TRIVIA }
        return filtered.ifEmpty { ContentBank.trivia }
    }

    private fun activeGonzos(config: QuestConfig): List<MultipleChoiceQuestion> {
        val filtered = GonzoBank.questions.filter { it.id !in config.disabledQuestionIds } +
            config.customQuestions.filter { it.type == ChallengeType.GONZO }
        return filtered.ifEmpty { GonzoBank.questions }
    }

    private fun buildChallengeForType(
        type: ChallengeType,
        cycleIndex: Long,
        riddles: List<MultipleChoiceQuestion>,
        trivia: List<MultipleChoiceQuestion>,
        gonzos: List<MultipleChoiceQuestion>,
        simonLengths: List<Int>,
        epochDayForSeed: Long = cycleIndex
    ): DailyChallenge {
        return when (type) {
            ChallengeType.RIDDLE -> {
                val index = Math.floorMod(cycleIndex, riddles.size.toLong()).toInt()
                DailyChallenge.RiddleChallenge(riddles[index])
            }
            ChallengeType.TRIVIA -> {
                val index = Math.floorMod(cycleIndex, trivia.size.toLong()).toInt()
                DailyChallenge.TriviaChallenge(trivia[index])
            }
            ChallengeType.GONZO -> {
                val index = Math.floorMod(cycleIndex, gonzos.size.toLong()).toInt()
                DailyChallenge.GonzoChallenge(gonzos[index])
            }
            ChallengeType.SIMON_SAYS -> {
                val seed = epochDayForSeed * 31_337L + 7_919L
                DailyChallenge.SimonChallenge(
                    seed = seed,
                    rounds = generateSimonRounds(seed, simonLengths)
                )
            }
        }
    }
}
