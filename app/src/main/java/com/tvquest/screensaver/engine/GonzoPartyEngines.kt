package com.tvquest.screensaver.engine

import kotlin.random.Random

// Rules for Gonzo Catch, Twin, Code, Trail and Spin. Mirrored in play/public/engine.js.

// -----------------------------------------------------------------------------
// 11. Gonzo Catch — Slide across 5 lanes to catch friendly Gonzos, dodge Evil Gonzo.
// -----------------------------------------------------------------------------
enum class CatchEventKind { CAUGHT, WON, DROPPED, TRAPPED, DODGED, LOST }

data class FallingGonzo(
    val id: Int,
    val lane: Int,
    val row: Int,
    val gonzo: GonzoCharacter,
    val isTrap: Boolean
)

data class CatchEvent(val item: FallingGonzo, val kind: CatchEventKind)

data class CatchTick(val events: List<CatchEvent>, val spawned: FallingGonzo?)

class GonzoCatchEngine(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt) {
    private val rng = Random(seed)
    private val trap = roster.firstOrNull { it.imageKey == TRAP_KEY }
    private val friends = roster.filter { it != trap }

    private var nextId = 1
    private var tickCount = 0
    private var lastSpawnLane = -1
    private var lastWasTrap = false

    var catcherLane: Int = LANES / 2
        private set
    var catches: Int = 0
        private set
    var misses: Int = 0
        private set

    private val activeItems = mutableListOf<FallingGonzo>()
    val items: List<FallingGonzo> get() = activeItems.toList()

    val isOver: Boolean get() = catches >= TARGET_CATCHES || misses >= MAX_MISSES

    /** Milliseconds per drop step; speeds up gently as catches climb. */
    val tickMs: Long get() = (640L - catches * 16L).coerceAtLeast(440L)

    fun move(direction: DpadDirection): Boolean {
        if (isOver) return false
        val target = when (direction) {
            DpadDirection.LEFT -> (catcherLane - 1).coerceAtLeast(0)
            DpadDirection.RIGHT -> (catcherLane + 1).coerceAtMost(LANES - 1)
            else -> return false
        }
        if (target == catcherLane) return false
        catcherLane = target
        return true
    }

    fun moveToLane(lane: Int): Boolean {
        if (isOver || lane !in 0 until LANES || lane == catcherLane) return false
        catcherLane = lane
        return true
    }

    fun step(): CatchTick {
        if (isOver) return CatchTick(emptyList(), null)
        val events = mutableListOf<CatchEvent>()
        val remaining = mutableListOf<FallingGonzo>()

        for (item in activeItems) {
            val nextRow = item.row + 1
            if (nextRow >= CATCH_ROW) {
                val landed = item.copy(row = CATCH_ROW)
                val hitCatcher = landed.lane == catcherLane
                val kind = when {
                    hitCatcher && landed.isTrap -> {
                        misses++
                        if (isOver) CatchEventKind.LOST else CatchEventKind.TRAPPED
                    }
                    hitCatcher -> {
                        catches++
                        if (isOver) CatchEventKind.WON else CatchEventKind.CAUGHT
                    }
                    landed.isTrap -> CatchEventKind.DODGED
                    else -> {
                        misses++
                        if (isOver) CatchEventKind.LOST else CatchEventKind.DROPPED
                    }
                }
                events.add(CatchEvent(landed, kind))
            } else {
                remaining.add(item.copy(row = nextRow))
            }
        }

        activeItems.clear()
        if (isOver) return CatchTick(events, null)
        activeItems.addAll(remaining)

        var spawned: FallingGonzo? = null
        if (tickCount % SPAWN_EVERY == 0 && activeItems.size < MAX_ACTIVE) {
            val laneChoices = (0 until LANES).filter { it != lastSpawnLane }
            val lane = laneChoices.random(rng)
            val isTrap = trap != null && tickCount > 0 && !lastWasTrap && rng.nextFloat() < 0.25f
            val gonzo = if (isTrap) trap!! else friends.random(rng)
            spawned = FallingGonzo(nextId++, lane, 0, gonzo, isTrap)
            activeItems.add(spawned)
            lastSpawnLane = lane
            lastWasTrap = isTrap
        }
        tickCount++
        return CatchTick(events, spawned)
    }

    companion object {
        const val LANES = 5
        const val CATCH_ROW = 4 // Falling rows are 0..3; row 4 is the catcher tray
        const val TARGET_CATCHES = 12
        const val MAX_MISSES = 5
        const val SPAWN_EVERY = 2
        const val MAX_ACTIVE = 3
        const val TRAP_KEY = "gonzo_evil"
    }
}

// -----------------------------------------------------------------------------
// 12. Gonzo Twin — Spot the 1 Gonzo that appears on BOTH boards (Spot-It style).
// -----------------------------------------------------------------------------
data class TwinRound(
    val twin: GonzoCharacter,
    val left: List<GonzoCharacter>,
    val right: List<GonzoCharacter>,
    val leftTwinIndex: Int,
    val rightTwinIndex: Int
)

class GonzoTwinEngine(val rounds: List<TwinRound>) {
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

    private val eliminatedKeys = mutableSetOf<String>()

    val maxMisses: Int get() = MAX_MISSES
    val isOver: Boolean get() = roundsCleared >= rounds.size || misses >= MAX_MISSES
    val currentRound: TwinRound get() = rounds[roundIndex]

    fun isEliminated(imageKey: String): Boolean = imageKey in eliminatedKeys

    fun pickByKey(imageKey: String): RoundPickResult {
        if (isOver || roundResolved || imageKey in eliminatedKeys) return RoundPickResult.IGNORED
        val onBoard = currentRound.left.any { it.imageKey == imageKey } || currentRound.right.any { it.imageKey == imageKey }
        if (!onBoard) return RoundPickResult.IGNORED
        if (imageKey == currentRound.twin.imageKey) {
            roundsCleared++
            roundResolved = true
            return if (isOver) RoundPickResult.WON else RoundPickResult.FOUND
        }
        eliminatedKeys.add(imageKey)
        misses++
        roundResolved = isOver
        return if (isOver) RoundPickResult.LOST else RoundPickResult.MISS
    }

    fun pickRight(index: Int): RoundPickResult {
        val g = currentRound.right.getOrNull(index) ?: return RoundPickResult.IGNORED
        return pickByKey(g.imageKey)
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved) return false
        roundIndex++
        roundResolved = false
        eliminatedKeys.clear()
        return true
    }

    companion object {
        const val MAX_MISSES = 3
        val CARD_SIZES: List<Int> = listOf(6, 6, 8, 8, 9, 9)

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoTwinEngine {
            require(roster.size >= 17) { "Need at least 17 Gonzos with art for Gonzo Twin" }
            val rng = Random(seed)
            val rounds = CARD_SIZES.map { size ->
                val bag = roster.shuffled(rng)
                val twin = bag[0]
                val left = (bag.subList(1, size) + twin).shuffled(rng)
                val right = (bag.subList(size, 2 * size - 1) + twin).shuffled(rng)
                TwinRound(
                    twin = twin,
                    left = left,
                    right = right,
                    leftTwinIndex = left.indexOf(twin),
                    rightTwinIndex = right.indexOf(twin)
                )
            }
            return GonzoTwinEngine(rounds)
        }
    }
}

// -----------------------------------------------------------------------------
// 13. Gonzo Code — Mastermind deduction: crack a secret 3-Gonzo lineup.
// -----------------------------------------------------------------------------
enum class CodeSubmitResult { IGNORED, CLUE, CRACKED, WON, LOST }

data class CodeGuess(
    val picks: List<Int>,
    val exact: Int,
    val misplaced: Int
) {
    val misses: Int get() = picks.size - exact - misplaced
}

data class CodeRound(
    val pool: List<GonzoCharacter>,
    val secret: List<Int> // Distinct indices into [pool]
)

class GonzoCodeEngine(val rounds: List<CodeRound>) {
    init {
        require(rounds.isNotEmpty()) { "Need at least 1 round" }
    }

    var roundIndex: Int = 0
        private set
    var roundsCracked: Int = 0
        private set
    var roundResolved: Boolean = false
        private set

    private val currentDraft = mutableListOf<Int>()
    private val guessHistory = mutableListOf<CodeGuess>()
    private val revealedSlots = mutableMapOf<Int, Int>() // slot -> poolIndex

    val currentRound: CodeRound get() = rounds[roundIndex]
    val draft: List<Int> get() = currentDraft.toList()
    val history: List<CodeGuess> get() = guessHistory.toList()
    val guessesLeft: Int get() = (MAX_GUESSES - guessHistory.size).coerceAtLeast(0)
    val canSubmit: Boolean get() = !isOver && !roundResolved && currentDraft.size == CODE_LENGTH
    val isLost: Boolean get() = roundResolved && !wasLastRoundCracked()
    val isOver: Boolean get() = roundsCracked >= rounds.size || isLost

    private fun wasLastRoundCracked(): Boolean =
        guessHistory.lastOrNull()?.exact == CODE_LENGTH

    fun revealedPoolIndex(slot: Int): Int? = revealedSlots[slot]
    fun canPeek(): Boolean = !isOver && !roundResolved && revealedSlots.size < 1

    /** Free 1-spot peek per round so younger players never get stuck. */
    fun peekHint(): Pair<Int, Int>? {
        if (!canPeek()) return null
        val slot = (0 until CODE_LENGTH).firstOrNull { it !in revealedSlots } ?: return null
        val poolIdx = currentRound.secret[slot]
        revealedSlots[slot] = poolIdx
        return slot to poolIdx
    }

    fun pickSuspect(poolIndex: Int): Boolean {
        if (isOver || roundResolved) return false
        if (poolIndex !in currentRound.pool.indices) return false
        if (currentDraft.size >= CODE_LENGTH || poolIndex in currentDraft) return false
        currentDraft.add(poolIndex)
        return true
    }

    fun undo(): Boolean {
        if (isOver || roundResolved || currentDraft.isEmpty()) return false
        currentDraft.removeAt(currentDraft.lastIndex)
        return true
    }

    fun clearDraft() {
        if (!isOver && !roundResolved) currentDraft.clear()
    }

    fun submit(): CodeSubmitResult {
        if (!canSubmit) return CodeSubmitResult.IGNORED
        val picks = currentDraft.toList()
        currentDraft.clear()
        val secret = currentRound.secret
        var exact = 0
        var misplaced = 0
        for (i in picks.indices) {
            if (picks[i] == secret[i]) exact++
            else if (picks[i] in secret) misplaced++
        }
        guessHistory.add(CodeGuess(picks, exact, misplaced))
        if (exact == CODE_LENGTH) {
            roundsCracked++
            roundResolved = true
            return if (roundsCracked >= rounds.size) CodeSubmitResult.WON else CodeSubmitResult.CRACKED
        }
        if (guessHistory.size >= MAX_GUESSES) {
            roundResolved = true
            return CodeSubmitResult.LOST
        }
        return CodeSubmitResult.CLUE
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || !wasLastRoundCracked()) return false
        roundIndex++
        roundResolved = false
        currentDraft.clear()
        guessHistory.clear()
        revealedSlots.clear()
        return true
    }

    companion object {
        const val CODE_LENGTH = 3
        const val MAX_GUESSES = 6
        val POOL_SIZES: List<Int> = listOf(5, 6)

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoCodeEngine {
            require(roster.size >= 6) { "Need at least 6 Gonzos with art for Gonzo Code" }
            val rng = Random(seed)
            val rounds = POOL_SIZES.map { poolSize ->
                val pool = roster.shuffled(rng).take(poolSize)
                val secret = (0 until poolSize).shuffled(rng).take(CODE_LENGTH)
                CodeRound(pool, secret)
            }
            return GonzoCodeEngine(rounds)
        }
    }
}

// -----------------------------------------------------------------------------
// 14. Gonzo Trail — Remember the glowing stepping-stone path and walk to the pizza.
// -----------------------------------------------------------------------------
enum class TrailMoveResult { IGNORED, SAFE, WRONG, CLEARED, WON, LOST }

data class TrailBridge(
    val hero: GonzoCharacter,
    val cols: Int,
    val rows: Int,
    val path: List<Int>,
    val previewMs: Long
) {
    val start: Int get() = path.first()
    val goal: Int get() = path.last()
}

class GonzoTrailEngine(val bridges: List<TrailBridge>) {
    init {
        require(bridges.isNotEmpty()) { "Need at least 1 bridge" }
    }

    var bridgeIndex: Int = 0
        private set
    var stepIndex: Int = 0
        private set
    var misses: Int = 0
        private set
    var watching: Boolean = true
        private set

    val current: TrailBridge get() = bridges[bridgeIndex]
    val position: Int get() = current.path[stepIndex]
    val visited: Set<Int> get() = current.path.subList(0, stepIndex + 1).toSet()
    val isBridgeCleared: Boolean get() = stepIndex == current.path.lastIndex
    val isOver: Boolean get() = (isBridgeCleared && bridgeIndex == bridges.lastIndex) || misses >= MAX_MISSES

    fun startWalking() {
        watching = false
    }

    fun move(direction: DpadDirection): TrailMoveResult {
        if (watching || isOver || isBridgeCleared) return TrailMoveResult.IGNORED
        val next = Maze.neighborOf(position, direction, current.cols, current.rows)
            ?: return TrailMoveResult.IGNORED
        return stepTo(next)
    }

    fun stepTo(cell: Int): TrailMoveResult {
        if (watching || isOver || isBridgeCleared) return TrailMoveResult.IGNORED
        if (cell !in 0 until current.cols * current.rows) return TrailMoveResult.IGNORED
        // Must be orthogonally adjacent to current position
        val cx = position % current.cols
        val cy = position / current.cols
        val nx = cell % current.cols
        val ny = cell / current.cols
        if (kotlin.math.abs(cx - nx) + kotlin.math.abs(cy - ny) != 1) return TrailMoveResult.IGNORED
        // Stepping back onto an already-cleared stone is safely ignored
        if (cell in visited) return TrailMoveResult.IGNORED

        if (cell == current.path[stepIndex + 1]) {
            stepIndex++
            if (isBridgeCleared) {
                return if (bridgeIndex == bridges.lastIndex) TrailMoveResult.WON else TrailMoveResult.CLEARED
            }
            return TrailMoveResult.SAFE
        }

        misses++
        return if (misses >= MAX_MISSES) TrailMoveResult.LOST else TrailMoveResult.WRONG
    }

    fun advance(): Boolean {
        if (!isBridgeCleared || isOver) return false
        bridgeIndex++
        stepIndex = 0
        watching = true
        return true
    }

    companion object {
        const val MAX_MISSES = 4
        const val GOAL_KEY = "gonzo_pizza"
        val LEVELS: List<Triple<Int, Int, Long>> = listOf(
            Triple(4, 3, 3200L),
            Triple(5, 4, 3800L),
            Triple(5, 5, 4400L)
        )

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoTrailEngine {
            val rng = Random(seed)
            val heroes = roster.filter { it.imageKey != GOAL_KEY }.shuffled(rng)
            val bridges = LEVELS.mapIndexed { idx, (cols, rows, previewMs) ->
                val path = generatePath(cols, rows, rng)
                TrailBridge(heroes[idx], cols, rows, path, previewMs)
            }
            return GonzoTrailEngine(bridges)
        }

        /** Builds a winding left-to-right path that never loops or touches itself sideways. */
        fun generatePath(cols: Int, rows: Int, rng: Random): List<Int> {
            val path = mutableListOf<Int>()
            var y = rng.nextInt(rows)
            path.add(y * cols)
            for (x in 0 until cols - 1) {
                // Step right into column x + 1
                val nx = x + 1
                path.add(y * cols + nx)
                // Optionally wiggle up or down inside the new column (not in the last column only if we want variety)
                val maxWiggle = if (nx == cols - 1) 1 else 2
                val targetY = rng.nextInt(rows)
                val delta = (targetY - y).coerceIn(-maxWiggle, maxWiggle)
                val dir = if (delta >= 0) 1 else -1
                repeat(kotlin.math.abs(delta)) {
                    y += dir
                    path.add(y * cols + nx)
                }
            }
            return path
        }
    }
}

// -----------------------------------------------------------------------------
// 15. Gonzo Spin — Stop the spotlight ring right on the target Gonzo.
// -----------------------------------------------------------------------------
enum class SpinStopResult { IGNORED, HIT, WON, MISS, LOST }

class GonzoSpinEngine(seed: Long, private val roster: List<GonzoCharacter> = GonzoRoster.withArt) {
    private val rng = Random(seed)

    var hits: Int = 0
        private set
    var misses: Int = 0
        private set
    var paused: Boolean = false
        private set

    var ring: List<GonzoCharacter> = emptyList()
        private set
    var targetIndex: Int = 0
        private set
    var cursor: Int = 0
        private set

    init {
        require(roster.size >= RING_SIZE) { "Need at least $RING_SIZE Gonzos with art for Gonzo Spin" }
        dealRing()
    }

    val target: GonzoCharacter get() = ring[targetIndex]
    val isOver: Boolean get() = hits >= TARGET_HITS || misses >= MAX_MISSES

    /** Milliseconds per spotlight hop; speeds up gently as hits increase. */
    val stepMs: Long get() = (460L - hits * 28L).coerceAtLeast(250L)

    fun tick(): Int {
        if (isOver || paused) return cursor
        cursor = (cursor + 1) % RING_SIZE
        return cursor
    }

    fun stop(): SpinStopResult {
        if (isOver || paused) return SpinStopResult.IGNORED
        paused = true
        if (cursor == targetIndex) {
            hits++
            return if (hits >= TARGET_HITS) SpinStopResult.WON else SpinStopResult.HIT
        }
        misses++
        return if (misses >= MAX_MISSES) SpinStopResult.LOST else SpinStopResult.MISS
    }

    fun nextRound(): Boolean {
        if (isOver) return false
        dealRing()
        paused = false
        return true
    }

    fun resume(): Boolean {
        if (isOver) return false
        paused = false
        return true
    }

    private fun dealRing() {
        ring = roster.shuffled(rng).take(RING_SIZE)
        targetIndex = rng.nextInt(RING_SIZE)
        // Start opposite the target so the player always has a fair approach
        cursor = (targetIndex + RING_SIZE / 2) % RING_SIZE
    }

    companion object {
        const val RING_SIZE = 8
        const val TARGET_HITS = 8
        const val MAX_MISSES = 4
    }
}
