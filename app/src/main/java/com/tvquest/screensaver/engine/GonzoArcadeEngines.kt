package com.tvquest.screensaver.engine

import kotlin.random.Random

// Rules for Gonzo Zoom, Bop, Shuffle, Puzzle and Maze. Mirrored in play/public/engine.js.

enum class RoundPickResult { IGNORED, FOUND, WON, MISS, LOST }

/** Shared round flow for Zoom and Shuffle: right answers clear a round, wrong ones cross a choice out. */
abstract class RoundGame<R>(val rounds: List<R>, val maxMisses: Int) {
    init {
        require(rounds.isNotEmpty()) { "Need at least 1 round" }
    }

    var roundsCleared: Int = 0
        private set
    var misses: Int = 0
        private set
    var roundIndex: Int = 0
        private set
    var roundResolved: Boolean = false
        private set

    private val eliminated = mutableSetOf<Int>()

    val isOver: Boolean get() = roundsCleared >= rounds.size || misses >= maxMisses
    val currentRound: R get() = rounds[roundIndex]

    fun isEliminated(index: Int): Boolean = index in eliminated

    protected fun answer(index: Int, correct: Int, count: Int): RoundPickResult {
        if (isOver || roundResolved || index !in 0 until count || index in eliminated) return RoundPickResult.IGNORED
        if (index == correct) {
            roundsCleared++
            roundResolved = true
            return if (isOver) RoundPickResult.WON else RoundPickResult.FOUND
        }
        eliminated.add(index)
        misses++
        roundResolved = isOver
        return if (isOver) RoundPickResult.LOST else RoundPickResult.MISS
    }

    open fun advance(): Boolean {
        if (isOver || !roundResolved) return false
        roundIndex++
        roundResolved = false
        eliminated.clear()
        return true
    }
}

// -----------------------------------------------------------------------------
// 6. Gonzo Zoom — Name the Gonzo from a super close-up.
// -----------------------------------------------------------------------------
data class ZoomRound(
    val gonzo: GonzoCharacter,
    val choices: List<GonzoCharacter>,
    val correctIndex: Int,
    val focusX: Float,
    val focusY: Float
)

class GonzoZoomEngine(rounds: List<ZoomRound>) : RoundGame<ZoomRound>(rounds, MAX_MISSES) {
    var zoomLevel: Int = 0
        private set

    val zoom: Float get() = if (roundResolved) 1f else ZOOMS[zoomLevel]
    val canZoomOut: Boolean get() = !roundResolved && zoomLevel < ZOOMS.lastIndex

    /** Free: never costs a miss. */
    fun zoomOut(): Boolean {
        if (!canZoomOut) return false
        zoomLevel++
        return true
    }

    fun pick(index: Int): RoundPickResult {
        val result = answer(index, currentRound.correctIndex, currentRound.choices.size)
        if (result == RoundPickResult.MISS) zoomOut()
        return result
    }

    override fun advance(): Boolean {
        if (!super.advance()) return false
        zoomLevel = 0
        return true
    }

    companion object {
        const val TARGET_ROUNDS = 6
        const val MAX_MISSES = 4
        val ZOOMS: List<Float> = listOf(3.6f, 2.4f, 1.6f)

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoZoomEngine {
            val rng = Random(seed)
            return GonzoZoomEngine(
                roster.shuffled(rng).take(TARGET_ROUNDS).map { gonzo ->
                    val choices = (roster.filter { it != gonzo }.shuffled(rng).take(3) + gonzo).shuffled(rng)
                    // Aim near the middle of the picture, where the Gonzo is
                    ZoomRound(
                        gonzo, choices, choices.indexOf(gonzo),
                        focusX = 0.42f + rng.nextFloat() * 0.16f,
                        focusY = 0.42f + rng.nextFloat() * 0.16f
                    )
                }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 7. Gonzo Bop — Press the arrow a Gonzo pops up at. Leave Evil Gonzo alone!
// -----------------------------------------------------------------------------
enum class BopResult { IGNORED, BOPPED, WON, WRONG_WAY, TRAPPED, DODGED, ESCAPED, LOST }

data class BopPop(val direction: DpadDirection, val gonzo: GonzoCharacter, val isTrap: Boolean)

class GonzoBopEngine(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt) {
    private val rng = Random(seed)
    private val trap = roster.firstOrNull { it.imageKey == TRAP_KEY }
    private val friends = roster.filter { it != trap }
    private var last: BopPop? = null

    var bops: Int = 0
        private set
    var misses: Int = 0
        private set

    /** Whoever is up right now, or null between pops. */
    var pop: BopPop? = null
        private set

    val isOver: Boolean get() = bops >= TARGET_BOPS || misses >= MAX_MISSES

    /** How long the next Gonzo stays up. Speeds up with every bop. */
    val popMs: Long get() = (2200L - bops * 75L).coerceAtLeast(1200L)

    fun nextPop(): BopPop? {
        if (isOver || pop != null) return pop
        val previous = last
        val direction = DpadDirection.entries.filter { it != previous?.direction }.random(rng)
        val isTrap = trap != null && previous != null && !previous.isTrap && rng.nextFloat() < 0.25f
        val next = BopPop(direction, if (isTrap) trap!! else friends.random(rng), isTrap)
        last = next
        pop = next
        return next
    }

    fun press(direction: DpadDirection): BopResult {
        val current = pop ?: return BopResult.IGNORED
        pop = null
        if (current.direction != direction) return miss(BopResult.WRONG_WAY)
        if (current.isTrap) return miss(BopResult.TRAPPED)
        bops++
        return if (isOver) BopResult.WON else BopResult.BOPPED
    }

    /** Time ran out. Leaving Evil Gonzo alone is the right move. */
    fun duck(): BopResult {
        val current = pop ?: return BopResult.IGNORED
        pop = null
        return if (current.isTrap) BopResult.DODGED else miss(BopResult.ESCAPED)
    }

    private fun miss(result: BopResult): BopResult {
        misses++
        return if (isOver) BopResult.LOST else result
    }

    companion object {
        const val TARGET_BOPS = 15
        const val MAX_MISSES = 5
        const val TRAP_KEY = "gonzo_evil"
    }
}

// -----------------------------------------------------------------------------
// 8. Gonzo Shuffle — Follow the box where a Gonzo hides.
// -----------------------------------------------------------------------------
data class ShuffleRound(
    val gonzo: GonzoCharacter,
    val boxes: Int,
    val start: Int,
    val swaps: List<Pair<Int, Int>>,
    val swapMs: Long
) {
    /** The box he is in once every swap is done. */
    val end: Int = swaps.fold(start) { at, (a, b) -> if (at == a) b else if (at == b) a else at }
}

class GonzoShuffleEngine(rounds: List<ShuffleRound>) : RoundGame<ShuffleRound>(rounds, MAX_MISSES) {
    var watching: Boolean = true
        private set

    fun startGuessing() {
        watching = false
    }

    fun pick(slot: Int): RoundPickResult =
        if (watching) RoundPickResult.IGNORED else answer(slot, currentRound.end, currentRound.boxes)

    override fun advance(): Boolean {
        if (!super.advance()) return false
        watching = true
        return true
    }

    companion object {
        const val MAX_MISSES = 3

        /** Boxes, swaps and milliseconds per swap in each round. */
        val LEVELS: List<Triple<Int, Int, Long>> = listOf(
            Triple(3, 4, 700L), Triple(3, 5, 600L), Triple(4, 5, 560L), Triple(4, 6, 500L), Triple(5, 7, 460L)
        )

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoShuffleEngine {
            val rng = Random(seed)
            val hiders = roster.shuffled(rng)
            return GonzoShuffleEngine(
                LEVELS.mapIndexed { i, (boxes, swapCount, swapMs) ->
                    val start = rng.nextInt(boxes)
                    val swaps = mutableListOf<Pair<Int, Int>>()
                    var at = start
                    while (swaps.size < swapCount) {
                        // Every other swap moves the hidden Gonzo, so watching always matters
                        val first = if (swaps.size % 2 == 0) at else rng.nextInt(boxes)
                        val second = (0 until boxes).filter { it != first }.random(rng)
                        val swap = minOf(first, second) to maxOf(first, second)
                        if (swap == swaps.lastOrNull()) continue
                        swaps.add(swap)
                        at = if (at == swap.first) swap.second else if (at == swap.second) swap.first else at
                    }
                    ShuffleRound(hiders[i], boxes, start, swaps, swapMs)
                }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 9. Gonzo Puzzle — Swap picture pieces until the Gonzo is whole. No way to lose.
// -----------------------------------------------------------------------------
enum class PuzzlePickResult { IGNORED, SELECTED, UNSELECTED, SWAPPED, LOCKED, SOLVED, WON }

class GonzoPuzzleEngine(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt) {
    private val rng = Random(seed)
    val gonzos: List<GonzoCharacter> = roster.shuffled(rng).take(PUZZLES)

    var puzzleIndex: Int = 0
        private set
    var swaps: Int = 0
        private set
    var selected: Int? = null
        private set

    /** pieces[spot] is the piece shown there; the picture is whole when every piece matches its spot. */
    var pieces: List<Int> = mixedPieces()
        private set

    val gonzo: GonzoCharacter get() = gonzos[puzzleIndex]
    val isSolved: Boolean get() = pieces.indices.all { isLocked(it) }
    val isOver: Boolean get() = isSolved && puzzleIndex == gonzos.lastIndex

    /** Pieces in the right place stay put. */
    fun isLocked(spot: Int): Boolean = pieces[spot] == spot

    fun pick(spot: Int): PuzzlePickResult {
        if (spot !in pieces.indices || isLocked(spot)) return PuzzlePickResult.IGNORED
        val first = selected
        if (first == null) {
            selected = spot
            return PuzzlePickResult.SELECTED
        }
        selected = null
        if (first == spot) return PuzzlePickResult.UNSELECTED
        pieces = pieces.toMutableList().also {
            it[first] = pieces[spot]
            it[spot] = pieces[first]
        }
        swaps++
        return when {
            isOver -> PuzzlePickResult.WON
            isSolved -> PuzzlePickResult.SOLVED
            isLocked(first) || isLocked(spot) -> PuzzlePickResult.LOCKED
            else -> PuzzlePickResult.SWAPPED
        }
    }

    fun advance(): Boolean {
        if (!isSolved || isOver) return false
        puzzleIndex++
        pieces = mixedPieces()
        return true
    }

    /** Starts with every piece out of place. */
    private fun mixedPieces(): List<Int> {
        val solved = (0 until SIZE * SIZE).toList()
        repeat(50) {
            val mixed = solved.shuffled(rng)
            if (mixed.indices.none { mixed[it] == it }) return mixed
        }
        return solved.map { (it + 1) % solved.size }
    }

    companion object {
        const val PUZZLES = 2
        const val SIZE = 3
    }
}

// -----------------------------------------------------------------------------
// 10. Gonzo Maze — Steer a hungry Gonzo to the pizza. No way to lose.
// -----------------------------------------------------------------------------
enum class MazeMoveResult { IGNORED, MOVED, WALL, SOLVED, WON }

/** [open] lists the directions you can walk from each cell. Everyone starts in cell 0, the top left. */
class Maze(val hero: GonzoCharacter, val cols: Int, val rows: Int, val open: List<Set<DpadDirection>>, val goal: Int) {
    fun neighbor(cell: Int, direction: DpadDirection): Int? = neighborOf(cell, direction, cols, rows)

    companion object {
        fun neighborOf(cell: Int, direction: DpadDirection, cols: Int, rows: Int): Int? {
            var x = cell % cols
            var y = cell / cols
            when (direction) {
                DpadDirection.UP -> y--
                DpadDirection.RIGHT -> x++
                DpadDirection.DOWN -> y++
                DpadDirection.LEFT -> x--
            }
            return if (x in 0 until cols && y in 0 until rows) y * cols + x else null
        }

        fun carve(hero: GonzoCharacter, cols: Int, rows: Int, rng: Random): Maze {
            val open = List(cols * rows) { mutableSetOf<DpadDirection>() }
            val depth = mutableMapOf(0 to 0)
            val stack = mutableListOf(0)
            while (stack.isNotEmpty()) {
                val cell = stack.last()
                val step = DpadDirection.entries.shuffled(rng).firstNotNullOfOrNull { dir ->
                    neighborOf(cell, dir, cols, rows)?.takeIf { it !in depth }?.let { dir to it }
                }
                if (step == null) {
                    stack.removeAt(stack.lastIndex)
                    continue
                }
                val (dir, next) = step
                open[cell].add(dir)
                open[next].add(DpadDirection.entries[(dir.ordinal + 2) % 4])
                depth[next] = depth.getValue(cell) + 1
                stack.add(next)
            }
            // The pizza goes in the cell with the longest walk
            return Maze(hero, cols, rows, open, goal = depth.maxByOrNull { it.value }!!.key)
        }
    }
}

class GonzoMazeEngine(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt) {
    val mazes: List<Maze>

    init {
        val rng = Random(seed)
        val heroes = roster.filter { it.imageKey != GOAL_KEY }.shuffled(rng)
        mazes = SIZES.mapIndexed { i, (cols, rows) -> Maze.carve(heroes[i], cols, rows, rng) }
    }

    var mazeIndex: Int = 0
        private set
    var position: Int = 0
        private set
    var steps: Int = 0
        private set

    val current: Maze get() = mazes[mazeIndex]
    val isSolved: Boolean get() = position == current.goal
    val isOver: Boolean get() = isSolved && mazeIndex == mazes.lastIndex

    fun move(direction: DpadDirection): MazeMoveResult {
        if (isSolved) return MazeMoveResult.IGNORED
        if (direction !in current.open[position]) return MazeMoveResult.WALL
        position = current.neighbor(position, direction) ?: return MazeMoveResult.WALL
        steps++
        return if (isOver) MazeMoveResult.WON else if (isSolved) MazeMoveResult.SOLVED else MazeMoveResult.MOVED
    }

    /** The next few cells on the way to the pizza. */
    fun hint(): List<Int> {
        val cameFrom = mutableMapOf(position to position)
        val queue = ArrayDeque(listOf(position))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (dir in current.open[cell]) {
                val next = current.neighbor(cell, dir) ?: continue
                if (next !in cameFrom) {
                    cameFrom[next] = cell
                    queue.addLast(next)
                }
            }
        }
        return generateSequence(current.goal) { cameFrom.getValue(it) }
            .takeWhile { it != position }.toList().reversed().take(HINT_STEPS)
    }

    fun advance(): Boolean {
        if (!isSolved || isOver) return false
        mazeIndex++
        position = 0
        return true
    }

    companion object {
        val SIZES: List<Pair<Int, Int>> = listOf(7 to 4, 9 to 5, 11 to 6)
        const val HINT_STEPS = 5
        const val GOAL_KEY = "gonzo_pizza"
    }
}
