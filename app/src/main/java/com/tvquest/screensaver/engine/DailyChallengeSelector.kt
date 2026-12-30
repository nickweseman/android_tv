package com.tvquest.screensaver.engine

import java.time.LocalDate
import kotlin.random.Random

object DailyChallengeSelector {

    val SIMON_ROUND_LENGTHS: List<Int> = listOf(3, 4, 5)
    const val SIMON_ROUNDS_PER_GAME = 3
    val SIMON_STEP_RANGE: IntRange = 2..12

    /** Every Simon Says game is exactly 3 rounds, whatever length list the parent config holds. */
    fun normalizeSimonLengths(lengths: List<Int>): List<Int> {
        val out = lengths.filter { it in SIMON_STEP_RANGE }.take(SIMON_ROUNDS_PER_GAME).toMutableList()
        if (out.isEmpty()) return SIMON_ROUND_LENGTHS
        while (out.size < SIMON_ROUNDS_PER_GAME) {
            out.add((out.last() + 1).coerceAtMost(SIMON_STEP_RANGE.last))
        }
        return out
    }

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
                return buildChallengeForType(forcedType, epochDay, riddles, trivia, gonzos, config)
            }
        }

        val enabledTypes = config.enabledChallengeTypes()
        val slot = Math.floorMod(epochDay, enabledTypes.size.toLong()).toInt()
        val cycle = Math.floorDiv(epochDay, enabledTypes.size.toLong())
        val chosenType = enabledTypes[slot]

        return buildChallengeForType(chosenType, cycle, riddles, trivia, gonzos, config, epochDay)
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
            ChallengeType.MEMORY_MATCH -> DailyChallenge.MatchChallenge(seed = seed, pairs = config.matchPairs)
            ChallengeType.GONZO_HUNT -> DailyChallenge.HuntChallenge(seed = seed)
            ChallengeType.GONZO_BATTLE -> DailyChallenge.BattleChallenge(seed = seed)
            ChallengeType.GONZO_IMPOSTOR -> DailyChallenge.ImpostorChallenge(seed = seed)
            ChallengeType.GONZO_LINEUP -> DailyChallenge.LineupChallenge(seed = seed)
            ChallengeType.GONZO_FLASH -> DailyChallenge.FlashChallenge(seed = seed)
            ChallengeType.GONZO_SCRAMBLE -> DailyChallenge.ScrambleChallenge(seed = seed)
            ChallengeType.GONZO_ZOOM -> DailyChallenge.ZoomChallenge(seed = seed)
            ChallengeType.GONZO_BOP -> DailyChallenge.BopChallenge(seed = seed)
            ChallengeType.GONZO_SHUFFLE -> DailyChallenge.ShuffleChallenge(seed = seed)
            ChallengeType.GONZO_PUZZLE -> DailyChallenge.PuzzleChallenge(seed = seed)
            ChallengeType.GONZO_MAZE -> DailyChallenge.MazeChallenge(seed = seed)
            ChallengeType.GONZO_CATCH -> DailyChallenge.CatchChallenge(seed = seed)
            ChallengeType.GONZO_TWIN -> DailyChallenge.TwinChallenge(seed = seed)
            ChallengeType.GONZO_CODE -> DailyChallenge.CodeChallenge(seed = seed)
            ChallengeType.GONZO_TRAIL -> DailyChallenge.TrailChallenge(seed = seed)
            ChallengeType.GONZO_SPIN -> DailyChallenge.SpinChallenge(seed = seed)
        }
    }

    fun generateSimonRounds(
        seed: Long,
        roundLengths: List<Int> = SIMON_ROUND_LENGTHS
    ): List<List<DpadDirection>> {
        val rng = Random(seed)
        val directions = DpadDirection.entries
        val lengths = normalizeSimonLengths(roundLengths)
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
            ChallengeType.GONZO_MAZE,
            ChallengeType.GONZO_CATCH,
            ChallengeType.GONZO_TWIN,
            ChallengeType.GONZO_CODE,
            ChallengeType.GONZO_TRAIL,
            ChallengeType.GONZO_SPIN -> emptyList()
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
        config: QuestConfig,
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
                    rounds = generateSimonRounds(seed, config.simonRoundLengths)
                )
            }
            ChallengeType.MEMORY_MATCH -> DailyChallenge.MatchChallenge(
                seed = epochDayForSeed * 31_337L + 104_729L,
                pairs = config.matchPairs
            )
            ChallengeType.GONZO_HUNT -> DailyChallenge.HuntChallenge(seed = epochDayForSeed * 31_337L + 15_485_863L)
            ChallengeType.GONZO_BATTLE -> DailyChallenge.BattleChallenge(seed = epochDayForSeed * 31_337L + 2_750_159L)
            ChallengeType.GONZO_IMPOSTOR -> DailyChallenge.ImpostorChallenge(seed = epochDayForSeed * 31_337L + 4_256_233L)
            ChallengeType.GONZO_LINEUP -> DailyChallenge.LineupChallenge(seed = epochDayForSeed * 31_337L + 6_119_53L)
            ChallengeType.GONZO_FLASH -> DailyChallenge.FlashChallenge(seed = epochDayForSeed * 31_337L + 8_998_093L)
            ChallengeType.GONZO_SCRAMBLE -> DailyChallenge.ScrambleChallenge(seed = epochDayForSeed * 31_337L + 11_118_111L)
            ChallengeType.GONZO_ZOOM -> DailyChallenge.ZoomChallenge(seed = epochDayForSeed * 31_337L + 13_466_917L)
            ChallengeType.GONZO_BOP -> DailyChallenge.BopChallenge(seed = epochDayForSeed * 31_337L + 20_996_011L)
            ChallengeType.GONZO_SHUFFLE -> DailyChallenge.ShuffleChallenge(seed = epochDayForSeed * 31_337L + 24_036_583L)
            ChallengeType.GONZO_PUZZLE -> DailyChallenge.PuzzleChallenge(seed = epochDayForSeed * 31_337L + 25_964_951L)
            ChallengeType.GONZO_MAZE -> DailyChallenge.MazeChallenge(seed = epochDayForSeed * 31_337L + 30_402_457L)
            ChallengeType.GONZO_CATCH -> DailyChallenge.CatchChallenge(seed = epochDayForSeed * 31_337L + 32_582_657L)
            ChallengeType.GONZO_TWIN -> DailyChallenge.TwinChallenge(seed = epochDayForSeed * 31_337L + 37_156_667L)
            ChallengeType.GONZO_CODE -> DailyChallenge.CodeChallenge(seed = epochDayForSeed * 31_337L + 42_643_801L)
            ChallengeType.GONZO_TRAIL -> DailyChallenge.TrailChallenge(seed = epochDayForSeed * 31_337L + 43_112_609L)
            ChallengeType.GONZO_SPIN -> DailyChallenge.SpinChallenge(seed = epochDayForSeed * 31_337L + 57_885_161L)
        }
    }
}
