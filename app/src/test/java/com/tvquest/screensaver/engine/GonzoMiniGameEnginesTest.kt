package com.tvquest.screensaver.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GonzoMiniGameEnginesTest {

    @Test
    fun gonzoBattleComparesDifferentTiersAndWinsOrLoses() {
        val winGame = GonzoBattleEngine.deal(101L)
        assertTrue(winGame.matchups.all { it.left.tierRank != it.right.tierRank })

        for (i in 1..GonzoBattleEngine.TARGET_WINS) {
            val side = winGame.currentMatchup.rarerSide
            val res = winGame.pick(side)
            assertEquals(if (i == GonzoBattleEngine.TARGET_WINS) BattlePickResult.WON else BattlePickResult.CORRECT, res)
            assertEquals(BattlePickResult.IGNORED, winGame.pick(side))
            if (i < GonzoBattleEngine.TARGET_WINS) assertTrue(winGame.advance())
        }
        assertTrue(winGame.isOver)
        assertEquals(0, winGame.misses)

        val loseGame = GonzoBattleEngine.deal(102L)
        for (i in 1..GonzoBattleEngine.MAX_MISSES) {
            val wrongSide = 1 - loseGame.currentMatchup.rarerSide
            val res = loseGame.pick(wrongSide)
            assertEquals(if (i == GonzoBattleEngine.MAX_MISSES) BattlePickResult.LOST else BattlePickResult.MISS, res)
            if (i < GonzoBattleEngine.MAX_MISSES) assertTrue(loseGame.advance())
        }
        assertTrue(loseGame.isOver)
        assertEquals(GonzoBattleEngine.MAX_MISSES, loseGame.misses)
    }

    @Test
    fun gonzoImpostorHasThreeMatchingAndOneImpostor() {
        val game = GonzoImpostorEngine.deal(201L)
        assertEquals(GonzoImpostorEngine.TARGET_WINS, game.rounds.size)
        for (round in game.rounds) {
            val grouped = round.cards.groupBy { it.tierName }
            assertEquals(2, grouped.size)
            assertEquals(3, grouped[round.majorityTierName]?.size)
            assertNotEquals(round.majorityTierName, round.impostor.tierName)
        }

        for (i in 1..GonzoImpostorEngine.TARGET_WINS) {
            val idx = game.currentRound.impostorIndex
            val res = game.pick(idx)
            assertEquals(if (i == GonzoImpostorEngine.TARGET_WINS) ImpostorPickResult.WON else ImpostorPickResult.FOUND, res)
            if (i < GonzoImpostorEngine.TARGET_WINS) assertTrue(game.advance())
        }
        assertTrue(game.isOver)

        val loseGame = GonzoImpostorEngine.deal(202L)
        val wrongIndices = (0..3).filter { it != loseGame.currentRound.impostorIndex }
        assertEquals(ImpostorPickResult.MISS, loseGame.pick(wrongIndices[0]))
        assertEquals(ImpostorPickResult.IGNORED, loseGame.pick(wrongIndices[0]))
        assertEquals(ImpostorPickResult.MISS, loseGame.pick(wrongIndices[1]))
        assertEquals(ImpostorPickResult.LOST, loseGame.pick(wrongIndices[2]))
        assertTrue(loseGame.isOver)
    }

    @Test
    fun gonzoLineupSortsFourDistinctTiersAndAutoPlacesFourth() {
        val game = GonzoLineupEngine.deal(301L)
        assertEquals(GonzoLineupEngine.TARGET_ROUNDS, game.rounds.size)
        for (round in game.rounds) {
            assertEquals(4, round.cards.map { it.tierRank }.toSet().size)
        }

        for (r in 1..GonzoLineupEngine.TARGET_ROUNDS) {
            val order = game.currentRound.sortedIndices
            assertNull(game.placedRankOf(order[0]))
            assertEquals(LineupPickResult.PLACED, game.pick(order[0]))
            assertEquals(1, game.placedRankOf(order[0]))
            assertEquals(LineupPickResult.IGNORED, game.pick(order[0]))
            assertEquals(LineupPickResult.PLACED, game.pick(order[1]))
            assertEquals(2, game.placedRankOf(order[1]))
            val thirdRes = game.pick(order[2])
            assertEquals(if (r == GonzoLineupEngine.TARGET_ROUNDS) LineupPickResult.WON else LineupPickResult.ROUND_CLEARED, thirdRes)
            assertEquals(3, game.placedRankOf(order[2]))
            assertEquals(4, game.placedRankOf(order[3]))
            if (r < GonzoLineupEngine.TARGET_ROUNDS) assertTrue(game.advance())
        }
        assertTrue(game.isOver)

        val loseGame = GonzoLineupEngine.deal(302L)
        val wrong = loseGame.currentRound.sortedIndices[3]
        repeat(GonzoLineupEngine.MAX_MISSES - 1) { assertEquals(LineupPickResult.MISS, loseGame.pick(wrong)) }
        assertEquals(LineupPickResult.LOST, loseGame.pick(wrong))
        assertTrue(loseGame.isOver)
    }

    @Test
    fun gonzoFlashHidesOneFromSquadAndScoresAfterStudyPhase() {
        val game = GonzoFlashEngine.deal(401L)
        assertEquals(GonzoFlashEngine.SQUAD_SIZES.size, game.rounds.size)
        for ((idx, round) in game.rounds.withIndex()) {
            assertEquals(GonzoFlashEngine.SQUAD_SIZES[idx], round.squad.size)
            assertEquals(round.squad.size - 1, round.remaining.size)
            assertFalse(round.vanished in round.remaining)
            assertTrue(round.vanished in round.squad)
            assertEquals(round.vanished, round.choices[round.correctChoiceIndex])
            assertEquals(4, round.choices.toSet().size)
        }

        // Cannot pick while still studying
        assertEquals(FlashPickResult.IGNORED, game.pick(game.currentRound.correctChoiceIndex))

        for (r in 1..game.rounds.size) {
            game.startGuessing()
            val res = game.pick(game.currentRound.correctChoiceIndex)
            assertEquals(if (r == game.rounds.size) FlashPickResult.WON else FlashPickResult.FOUND, res)
            if (r < game.rounds.size) assertTrue(game.advance())
        }
        assertTrue(game.isOver)

        val loseGame = GonzoFlashEngine.deal(402L)
        loseGame.startGuessing()
        val decoys = (0..3).filter { it != loseGame.currentRound.correctChoiceIndex }
        assertEquals(FlashPickResult.MISS, loseGame.pick(decoys[0]))
        assertEquals(FlashPickResult.IGNORED, loseGame.pick(decoys[0]))
        assertEquals(FlashPickResult.MISS, loseGame.pick(decoys[1]))
        assertEquals(FlashPickResult.LOST, loseGame.pick(decoys[2]))
        assertTrue(loseGame.isOver)
    }

    @Test
    fun gonzoScrambleSpellsTargetWordsAndHandlesDuplicateLetters() {
        val game = GonzoScrambleEngine.deal(501L)
        assertEquals(GonzoScrambleEngine.TARGET_WORDS, game.words.size)
        for (sw in game.words) {
            assertTrue(sw.word.length >= 3)
            assertTrue(sw.word.all { it in 'A'..'Z' })
            assertEquals(sw.word.toList().sorted(), sw.tiles.sorted())
        }

        for (w in 1..game.words.size) {
            val sw = game.currentWord
            assertTrue(game.displayTemplate().contains("_"))
            for (pos in sw.word.indices) {
                val needed = game.nextLetter
                assertEquals(sw.word[pos], needed)
                val tileIdx = sw.tiles.indices.first { !game.isTileUsed(it) && sw.tiles[it] == needed }
                val res = game.pickTile(tileIdx)
                val expected = when {
                    pos < sw.word.lastIndex -> ScramblePickResult.CORRECT_LETTER
                    w == game.words.size -> ScramblePickResult.WON
                    else -> ScramblePickResult.WORD_SOLVED
                }
                assertEquals(expected, res)
                assertEquals(ScramblePickResult.IGNORED, game.pickTile(tileIdx))
            }
            assertFalse(game.displayTemplate().contains("_"))
            if (w < game.words.size) assertTrue(game.advance())
        }
        assertTrue(game.isOver)

        val loseGame = GonzoScrambleEngine.deal(502L)
        val wrongIdx = loseGame.currentWord.tiles.indexOfFirst { it != loseGame.nextLetter }
        repeat(GonzoScrambleEngine.MAX_MISSES - 1) { assertEquals(ScramblePickResult.MISS, loseGame.pickTile(wrongIdx)) }
        assertEquals(ScramblePickResult.LOST, loseGame.pickTile(wrongIdx))
        assertTrue(loseGame.isOver)
    }
}
