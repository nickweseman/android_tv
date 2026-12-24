package com.tvquest.screensaver.engine

import kotlin.random.Random

// -----------------------------------------------------------------------------
// 1. Gonzo Battle — Two Gonzos face off; pick which one is RARER.
// -----------------------------------------------------------------------------
enum class BattlePickResult { IGNORED, CORRECT, WON, MISS, LOST }

data class BattleMatchup(val left: RankedGonzo, val right: RankedGonzo) {
    init {
        require(left.tierRank != right.tierRank) { "Battle matchup must compare two different rarity tiers" }
    }

    /** 0 = left is rarer, 1 = right is rarer. */
    val rarerSide: Int get() = if (left.tierRank < right.tierRank) 0 else 1
    val winner: RankedGonzo get() = if (rarerSide == 0) left else right
    val loser: RankedGonzo get() = if (rarerSide == 0) right else left
}

class GonzoBattleEngine(val matchups: List<BattleMatchup>) {
    init {
        require(matchups.size >= TARGET_WINS) { "Need at least $TARGET_WINS matchups" }
    }

    var wins: Int = 0
        private set
    var misses: Int = 0
        private set
    var roundIndex: Int = 0
        private set
    var roundResolved: Boolean = false
        private set

    val isOver: Boolean
        get() = wins >= TARGET_WINS || misses >= MAX_MISSES || (roundResolved && roundIndex >= matchups.lastIndex)

    val currentMatchup: BattleMatchup
        get() = matchups[roundIndex.coerceAtMost(matchups.lastIndex)]

    fun pick(side: Int): BattlePickResult {
        if (side !in 0..1 || isOver || roundResolved) return BattlePickResult.IGNORED
        roundResolved = true
        return if (side == currentMatchup.rarerSide) {
            wins++
            if (wins >= TARGET_WINS) BattlePickResult.WON else BattlePickResult.CORRECT
        } else {
            misses++
            if (misses >= MAX_MISSES) BattlePickResult.LOST else BattlePickResult.MISS
        }
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || roundIndex >= matchups.lastIndex) return false
        roundIndex++
        roundResolved = false
        return true
    }

    companion object {
        const val TARGET_WINS = 8
        const val MAX_MISSES = 3

        fun deal(seed: Long, roster: List<RankedGonzo> = GonzoRoster.officialWithArt): GonzoBattleEngine {
            val rng = Random(seed)
            val byTier = roster.groupBy { it.tierRank }.values.toList()
            require(byTier.size >= 2) { "Need at least 2 rarity tiers" }
            val totalRounds = TARGET_WINS + MAX_MISSES - 1
            val matchups = mutableListOf<BattleMatchup>()
            val seenPairs = mutableSetOf<Set<String>>()
            var attempts = 0
            while (matchups.size < totalRounds && attempts < 200) {
                attempts++
                val pickedTiers = byTier.shuffled(rng).take(2)
                val a = pickedTiers[0][rng.nextInt(pickedTiers[0].size)]
                val b = pickedTiers[1][rng.nextInt(pickedTiers[1].size)]
                val pairKey = setOf(a.gonzo.name, b.gonzo.name)
                if (pairKey in seenPairs) continue
                seenPairs.add(pairKey)
                matchups.add(if (rng.nextBoolean()) BattleMatchup(a, b) else BattleMatchup(b, a))
            }
            return GonzoBattleEngine(matchups)
        }
    }
}

// -----------------------------------------------------------------------------
// 2. Gonzo Impostor — 3 Gonzos share a rarity tier; spot the 1 odd one out.
// -----------------------------------------------------------------------------
enum class ImpostorPickResult { IGNORED, FOUND, WON, MISS, LOST }

data class ImpostorRound(
    val cards: List<RankedGonzo>,
    val impostorIndex: Int,
    val majorityTierName: String
) {
    init {
        require(cards.size == 4 && impostorIndex in 0..3) { "Impostor round requires 4 cards" }
    }

    val impostor: RankedGonzo get() = cards[impostorIndex]
}

class GonzoImpostorEngine(val rounds: List<ImpostorRound>) {
    init {
        require(rounds.isNotEmpty()) { "Need at least 1 round" }
    }

    var wins: Int = 0
        private set
    var misses: Int = 0
        private set
    var roundIndex: Int = 0
        private set
    var roundResolved: Boolean = false
        private set

    private val eliminated = mutableSetOf<Int>()

    val isOver: Boolean
        get() = wins >= rounds.size || misses >= MAX_MISSES

    val currentRound: ImpostorRound
        get() = rounds[roundIndex.coerceAtMost(rounds.lastIndex)]

    fun isEliminated(index: Int): Boolean = index in eliminated

    fun pick(index: Int): ImpostorPickResult {
        if (index !in 0..3 || isOver || roundResolved || index in eliminated) return ImpostorPickResult.IGNORED
        return if (index == currentRound.impostorIndex) {
            wins++
            roundResolved = true
            if (isOver) ImpostorPickResult.WON else ImpostorPickResult.FOUND
        } else {
            eliminated.add(index)
            misses++
            if (isOver) {
                roundResolved = true
                ImpostorPickResult.LOST
            } else {
                ImpostorPickResult.MISS
            }
        }
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || roundIndex >= rounds.lastIndex) return false
        roundIndex++
        roundResolved = false
        eliminated.clear()
        return true
    }

    companion object {
        const val TARGET_WINS = 6
        const val MAX_MISSES = 3

        fun deal(seed: Long, roster: List<RankedGonzo> = GonzoRoster.officialWithArt): GonzoImpostorEngine {
            val rng = Random(seed)
            val byTier = roster.groupBy { it.tierRank }
            val majorityTiers = byTier.filterValues { it.size >= 3 }.keys.toList()
            require(majorityTiers.isNotEmpty() && byTier.size >= 2) { "Not enough tiers for Gonzo Impostor" }

            val rounds = mutableListOf<ImpostorRound>()
            var lastMajorityRank: Int? = null
            repeat(TARGET_WINS) {
                val choices = majorityTiers.filter { it != lastMajorityRank }.ifEmpty { majorityTiers }
                val majRank = choices[rng.nextInt(choices.size)]
                lastMajorityRank = majRank
                val majGroup = byTier.getValue(majRank).shuffled(rng).take(3)
                val otherPool = roster.filter { it.tierRank != majRank }
                val impostor = otherPool[rng.nextInt(otherPool.size)]
                val cards = (majGroup + impostor).shuffled(rng)
                rounds.add(
                    ImpostorRound(
                        cards = cards,
                        impostorIndex = cards.indexOf(impostor),
                        majorityTierName = majGroup.first().tierName
                    )
                )
            }
            return GonzoImpostorEngine(rounds)
        }
    }
}

// -----------------------------------------------------------------------------
// 3. Gonzo Lineup — Pick 4 Gonzos in order from RAREST to MOST COMMON.
// -----------------------------------------------------------------------------
enum class LineupPickResult { IGNORED, PLACED, ROUND_CLEARED, WON, MISS, LOST }

data class LineupRound(val cards: List<RankedGonzo>) {
    init {
        require(cards.size == 4 && cards.map { it.tierRank }.toSet().size == 4) {
            "Lineup round requires 4 Gonzos from 4 distinct rarity tiers"
        }
    }

    /** Card indices ordered from rarest (lowest tierRank) to most common. */
    val sortedIndices: List<Int> = cards.indices.sortedBy { cards[it].tierRank }
}

class GonzoLineupEngine(val rounds: List<LineupRound>) {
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

    private val placed = mutableListOf<Int>()

    val isOver: Boolean
        get() = roundsCleared >= rounds.size || misses >= MAX_MISSES

    val currentRound: LineupRound
        get() = rounds[roundIndex.coerceAtMost(rounds.lastIndex)]

    val placedCount: Int get() = placed.size

    /** 1-based rank (1 = rarest .. 4 = most common) if already placed, else null. */
    fun placedRankOf(index: Int): Int? {
        val pos = placed.indexOf(index)
        return if (pos >= 0) pos + 1 else null
    }

    fun pick(index: Int): LineupPickResult {
        if (index !in 0..3 || isOver || roundResolved || index in placed) return LineupPickResult.IGNORED
        val expected = currentRound.sortedIndices[placed.size]
        if (index == expected) {
            placed.add(index)
            // Once #1, #2, #3 are locked in, #4 is automatic
            if (placed.size == 3) {
                placed.add(currentRound.sortedIndices[3])
            }
            if (placed.size == 4) {
                roundsCleared++
                roundResolved = true
                return if (isOver) LineupPickResult.WON else LineupPickResult.ROUND_CLEARED
            }
            return LineupPickResult.PLACED
        }
        misses++
        if (isOver) {
            roundResolved = true
            return LineupPickResult.LOST
        }
        return LineupPickResult.MISS
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || roundIndex >= rounds.lastIndex) return false
        roundIndex++
        roundResolved = false
        placed.clear()
        return true
    }

    companion object {
        const val TARGET_ROUNDS = 4
        const val MAX_MISSES = 4

        fun deal(seed: Long, roster: List<RankedGonzo> = GonzoRoster.officialWithArt): GonzoLineupEngine {
            val rng = Random(seed)
            val byTier = roster.groupBy { it.tierRank }.values.toList()
            require(byTier.size >= 4) { "Need at least 4 rarity tiers for Gonzo Lineup" }
            val rounds = List(TARGET_ROUNDS) {
                val chosen = byTier.shuffled(rng).take(4).map { group -> group[rng.nextInt(group.size)] }
                LineupRound(chosen.shuffled(rng))
            }
            return GonzoLineupEngine(rounds)
        }
    }
}

// -----------------------------------------------------------------------------
// 4. Gonzo Flash — Study the squad, then spot which Gonzo vanished!
// -----------------------------------------------------------------------------
enum class FlashPickResult { IGNORED, FOUND, WON, MISS, LOST }

data class FlashRound(
    val squad: List<GonzoCharacter>,
    val vanished: GonzoCharacter,
    val remaining: List<GonzoCharacter>,
    val choices: List<GonzoCharacter>,
    val correctChoiceIndex: Int
)

class GonzoFlashEngine(val rounds: List<FlashRound>) {
    init {
        require(rounds.isNotEmpty()) { "Need at least 1 round" }
    }

    var roundsCleared: Int = 0
        private set
    var misses: Int = 0
        private set
    var roundIndex: Int = 0
        private set
    var studying: Boolean = true
        private set
    var roundResolved: Boolean = false
        private set

    private val eliminated = mutableSetOf<Int>()

    val isOver: Boolean
        get() = roundsCleared >= rounds.size || misses >= MAX_MISSES

    val currentRound: FlashRound
        get() = rounds[roundIndex.coerceAtMost(rounds.lastIndex)]

    fun isEliminated(choiceIndex: Int): Boolean = choiceIndex in eliminated

    fun startGuessing() {
        if (!isOver) studying = false
    }

    fun pick(choiceIndex: Int): FlashPickResult {
        if (studying || isOver || roundResolved || choiceIndex !in 0..3 || choiceIndex in eliminated) {
            return FlashPickResult.IGNORED
        }
        return if (choiceIndex == currentRound.correctChoiceIndex) {
            roundsCleared++
            roundResolved = true
            if (isOver) FlashPickResult.WON else FlashPickResult.FOUND
        } else {
            eliminated.add(choiceIndex)
            misses++
            if (isOver) {
                roundResolved = true
                FlashPickResult.LOST
            } else {
                FlashPickResult.MISS
            }
        }
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || roundIndex >= rounds.lastIndex) return false
        roundIndex++
        roundResolved = false
        studying = true
        eliminated.clear()
        return true
    }

    companion object {
        val SQUAD_SIZES: List<Int> = listOf(4, 5, 5, 6, 6)
        const val MAX_MISSES = 3

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoFlashEngine {
            require(roster.size >= 9) { "Need at least 9 Gonzos with art" }
            val rng = Random(seed)
            val usedVanished = mutableSetOf<String>()
            val rounds = SQUAD_SIZES.map { size ->
                val squad = roster.shuffled(rng).take(size)
                val vanished = squad.firstOrNull { it.name !in usedVanished } ?: squad.first()
                usedVanished.add(vanished.name)
                val remaining = squad.filter { it != vanished }.shuffled(rng)
                val decoys = roster.filter { it !in squad }.shuffled(rng).take(3)
                val choices = (listOf(vanished) + decoys).shuffled(rng)
                FlashRound(
                    squad = squad,
                    vanished = vanished,
                    remaining = remaining,
                    choices = choices,
                    correctChoiceIndex = choices.indexOf(vanished)
                )
            }
            return GonzoFlashEngine(rounds)
        }
    }
}

// -----------------------------------------------------------------------------
// 5. Gonzo Scramble — Pick the scrambled letters in order to spell the Gonzo!
// -----------------------------------------------------------------------------
enum class ScramblePickResult { IGNORED, CORRECT_LETTER, WORD_SOLVED, WON, MISS, LOST }

data class ScrambleWord(
    val gonzo: GonzoCharacter,
    val word: String,
    val suffix: String,
    val tiles: List<Char>
)

class GonzoScrambleEngine(val words: List<ScrambleWord>) {
    init {
        require(words.isNotEmpty()) { "Need at least 1 word" }
    }

    var wordsSolved: Int = 0
        private set
    var misses: Int = 0
        private set
    var roundIndex: Int = 0
        private set
    var progress: Int = 0
        private set
    var roundResolved: Boolean = false
        private set

    private val usedTiles = mutableSetOf<Int>()

    val isOver: Boolean
        get() = wordsSolved >= words.size || misses >= MAX_MISSES

    val currentWord: ScrambleWord
        get() = words[roundIndex.coerceAtMost(words.lastIndex)]

    val nextLetter: Char
        get() = currentWord.word[progress.coerceAtMost(currentWord.word.lastIndex)]

    fun isTileUsed(tileIndex: Int): Boolean = tileIndex in usedTiles

    fun displayTemplate(): String {
        val w = currentWord.word
        val spelled = w.indices.joinToString(" ") { idx -> if (idx < progress) w[idx].toString() else "_" }
        return spelled + currentWord.suffix
    }

    fun pickTile(tileIndex: Int): ScramblePickResult {
        if (isOver || roundResolved || tileIndex !in currentWord.tiles.indices || tileIndex in usedTiles) {
            return ScramblePickResult.IGNORED
        }
        if (currentWord.tiles[tileIndex] == currentWord.word[progress]) {
            usedTiles.add(tileIndex)
            progress++
            if (progress == currentWord.word.length) {
                wordsSolved++
                roundResolved = true
                return if (isOver) ScramblePickResult.WON else ScramblePickResult.WORD_SOLVED
            }
            return ScramblePickResult.CORRECT_LETTER
        }
        misses++
        if (isOver) {
            roundResolved = true
            return ScramblePickResult.LOST
        }
        return ScramblePickResult.MISS
    }

    fun advance(): Boolean {
        if (isOver || !roundResolved || roundIndex >= words.lastIndex) return false
        roundIndex++
        roundResolved = false
        progress = 0
        usedTiles.clear()
        return true
    }

    companion object {
        const val TARGET_WORDS = 5
        const val MAX_MISSES = 6

        /** Extracts a clean alphabetic word to spell from a Gonzo's name, or null if not suitable (e.g. "67", "N.O."). */
        fun extractTarget(gonzo: GonzoCharacter): Pair<String, String>? {
            val suffix = if (gonzo.name.endsWith(" Gonzo")) " GONZO" else ""
            val raw = (if (suffix.isNotEmpty()) gonzo.name.removeSuffix(" Gonzo") else gonzo.name).uppercase()
            if (raw.length < 3 || raw.any { it !in 'A'..'Z' }) return null
            return raw to suffix
        }

        fun scrambleLetters(word: String, rng: Random): List<Char> {
            val letters = word.toList()
            if (letters.toSet().size <= 1) return letters
            var shuffled = letters.shuffled(rng)
            var tries = 0
            while (shuffled.joinToString("") == word && tries < 20) {
                shuffled = letters.shuffled(rng)
                tries++
            }
            return shuffled
        }

        fun deal(seed: Long, roster: List<GonzoCharacter> = GonzoRoster.withArt): GonzoScrambleEngine {
            val rng = Random(seed)
            val eligible = roster.mapNotNull { g ->
                extractTarget(g)?.let { (word, suffix) -> Triple(g, word, suffix) }
            }
            require(eligible.size >= TARGET_WORDS) { "Not enough Gonzos for Gonzo Scramble" }
            val picked = eligible.shuffled(rng).take(TARGET_WORDS).map { (g, word, suffix) ->
                ScrambleWord(g, word, suffix, scrambleLetters(word, rng))
            }
            return GonzoScrambleEngine(picked)
        }
    }
}
