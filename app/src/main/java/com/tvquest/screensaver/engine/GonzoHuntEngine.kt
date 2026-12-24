package com.tvquest.screensaver.engine

import kotlin.random.Random

enum class HuntResult { IGNORED, FOUND, WON, MISS, LOST }

/** Gonzo Hunt: every Gonzo picture is on the board. Find the named ones before running out of misses. */
class GonzoHuntEngine(val board: List<GonzoCharacter>, val targets: List<GonzoCharacter>) {

    init {
        require(targets.isNotEmpty() && board.containsAll(targets)) { "Every target must be on the board" }
    }

    var found: Int = 0
        private set
    var misses: Int = 0
        private set

    val isOver: Boolean
        get() = found == targets.size || misses >= MAX_MISSES

    /** The Gonzo to look for now (the last one once the game is over). */
    val target: GonzoCharacter
        get() = targets[found.coerceAtMost(targets.lastIndex)]

    fun isFound(index: Int): Boolean = targets.indexOf(board[index]) in 0 until found

    fun pick(index: Int): HuntResult {
        if (index !in board.indices || isOver || isFound(index)) return HuntResult.IGNORED
        if (board[index] == target) {
            found++
            return if (isOver) HuntResult.WON else HuntResult.FOUND
        }
        misses++
        return if (isOver) HuntResult.LOST else HuntResult.MISS
    }

    companion object {
        const val TARGETS = 10
        const val MAX_MISSES = 5

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoHuntEngine {
            val rng = Random(seed)
            return GonzoHuntEngine(roster.shuffled(rng), roster.shuffled(rng).take(TARGETS))
        }
    }
}
