package com.tvquest.screensaver.engine

enum class ChallengeType {
    RIDDLE,
    TRIVIA,
    SIMON_SAYS,
    MEMORY_MATCH,
    GONZO_HUNT,
    GONZO_BATTLE,
    GONZO_IMPOSTOR,
    GONZO_LINEUP,
    GONZO_FLASH,
    GONZO_SCRAMBLE,
    GONZO
}

enum class DpadDirection(val label: String) {
    UP("UP"),
    RIGHT("RIGHT"),
    DOWN("DOWN"),
    LEFT("LEFT")
}

data class MultipleChoiceQuestion(
    val id: String,
    val type: ChallengeType,
    val category: String,
    val prompt: String,
    val choices: List<String>,
    val correctIndex: Int,
    val hint: String,
    val funFact: String,
    val imageKey: String = ""
)

sealed class DailyChallenge {
    abstract val type: ChallengeType

    data class RiddleChallenge(val question: MultipleChoiceQuestion) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.RIDDLE
    }

    data class TriviaChallenge(val question: MultipleChoiceQuestion) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.TRIVIA
    }

    data class SimonChallenge(
        val seed: Long,
        val rounds: List<List<DpadDirection>>
    ) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.SIMON_SAYS
    }

    data class MatchChallenge(val seed: Long, val pairs: Int) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.MEMORY_MATCH
    }

    data class HuntChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_HUNT
    }

    data class BattleChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_BATTLE
    }

    data class ImpostorChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_IMPOSTOR
    }

    data class LineupChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_LINEUP
    }

    data class FlashChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_FLASH
    }

    data class ScrambleChallenge(val seed: Long) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO_SCRAMBLE
    }

    data class GonzoChallenge(val question: MultipleChoiceQuestion) : DailyChallenge() {
        override val type: ChallengeType = ChallengeType.GONZO
    }
}
