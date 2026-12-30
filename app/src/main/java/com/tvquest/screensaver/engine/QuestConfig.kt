package com.tvquest.screensaver.engine

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class OverrideMode {
    NONE,
    UNLOCK_TODAY,
    LOCK_TODAY,
    FORCE_CHALLENGE
}

data class ScreensaverOverride(
    val mode: OverrideMode = OverrideMode.NONE,
    val date: LocalDate? = null,
    val forceType: ChallengeType? = null,
    val forceQuestionId: String = "",
    val updatedAt: String = ""
)

data class QuestConfig(
    val riddleEnabled: Boolean = true,
    val triviaEnabled: Boolean = true,
    val simonEnabled: Boolean = true,
    val matchEnabled: Boolean = true,
    val huntEnabled: Boolean = true,
    val gonzoBattleEnabled: Boolean = true,
    val gonzoImpostorEnabled: Boolean = true,
    val gonzoLineupEnabled: Boolean = true,
    val gonzoFlashEnabled: Boolean = true,
    val gonzoScrambleEnabled: Boolean = true,
    val gonzoZoomEnabled: Boolean = true,
    val gonzoBopEnabled: Boolean = true,
    val gonzoShuffleEnabled: Boolean = true,
    val gonzoPuzzleEnabled: Boolean = true,
    val gonzoMazeEnabled: Boolean = true,
    val gonzoCatchEnabled: Boolean = false,
    val gonzoTwinEnabled: Boolean = false,
    val gonzoCodeEnabled: Boolean = false,
    val gonzoTrailEnabled: Boolean = false,
    val gonzoSpinEnabled: Boolean = false,
    val matchPairs: Int = MemoryMatchEngine.DEFAULT_PAIRS,
    val simonRoundLengths: List<Int> = DailyChallengeSelector.SIMON_ROUND_LENGTHS,
    val questionsPerSession: Int = 5,
    val requiredCorrect: Int = 4,
    val soundEnabled: Boolean = true,
    val disabledQuestionIds: Set<String> = emptySet(),
    val customQuestions: List<MultipleChoiceQuestion> = emptyList(),
    val override: ScreensaverOverride = ScreensaverOverride(),
    val updatedAt: String = ""
) {
    fun enabledChallengeTypes(): List<ChallengeType> {
        val list = mutableListOf<ChallengeType>()
        if (riddleEnabled) list.add(ChallengeType.RIDDLE)
        if (triviaEnabled) list.add(ChallengeType.TRIVIA)
        if (simonEnabled) list.add(ChallengeType.SIMON_SAYS)
        if (matchEnabled) list.add(ChallengeType.MEMORY_MATCH)
        if (huntEnabled) list.add(ChallengeType.GONZO_HUNT)
        if (gonzoBattleEnabled) list.add(ChallengeType.GONZO_BATTLE)
        if (gonzoImpostorEnabled) list.add(ChallengeType.GONZO_IMPOSTOR)
        if (gonzoLineupEnabled) list.add(ChallengeType.GONZO_LINEUP)
        if (gonzoFlashEnabled) list.add(ChallengeType.GONZO_FLASH)
        if (gonzoScrambleEnabled) list.add(ChallengeType.GONZO_SCRAMBLE)
        if (gonzoZoomEnabled) list.add(ChallengeType.GONZO_ZOOM)
        if (gonzoBopEnabled) list.add(ChallengeType.GONZO_BOP)
        if (gonzoShuffleEnabled) list.add(ChallengeType.GONZO_SHUFFLE)
        if (gonzoPuzzleEnabled) list.add(ChallengeType.GONZO_PUZZLE)
        if (gonzoMazeEnabled) list.add(ChallengeType.GONZO_MAZE)
        if (gonzoCatchEnabled) list.add(ChallengeType.GONZO_CATCH)
        if (gonzoTwinEnabled) list.add(ChallengeType.GONZO_TWIN)
        if (gonzoCodeEnabled) list.add(ChallengeType.GONZO_CODE)
        if (gonzoTrailEnabled) list.add(ChallengeType.GONZO_TRAIL)
        if (gonzoSpinEnabled) list.add(ChallengeType.GONZO_SPIN)
        return if (list.isEmpty()) listOf(ChallengeType.RIDDLE) else list
    }

    /** Gonzo mini-games turned on by the parent (first 12 default ON; Catch/Twin/Code/Trail/Spin default OFF). */
    fun enabledGonzoMiniGames(): List<ChallengeType> {
        val list = mutableListOf<ChallengeType>()
        if (matchEnabled) list.add(ChallengeType.MEMORY_MATCH)
        if (huntEnabled) list.add(ChallengeType.GONZO_HUNT)
        if (gonzoBattleEnabled) list.add(ChallengeType.GONZO_BATTLE)
        if (gonzoImpostorEnabled) list.add(ChallengeType.GONZO_IMPOSTOR)
        if (gonzoLineupEnabled) list.add(ChallengeType.GONZO_LINEUP)
        if (gonzoFlashEnabled) list.add(ChallengeType.GONZO_FLASH)
        if (gonzoScrambleEnabled) list.add(ChallengeType.GONZO_SCRAMBLE)
        if (gonzoZoomEnabled) list.add(ChallengeType.GONZO_ZOOM)
        if (gonzoBopEnabled) list.add(ChallengeType.GONZO_BOP)
        if (gonzoShuffleEnabled) list.add(ChallengeType.GONZO_SHUFFLE)
        if (gonzoPuzzleEnabled) list.add(ChallengeType.GONZO_PUZZLE)
        if (gonzoMazeEnabled) list.add(ChallengeType.GONZO_MAZE)
        if (gonzoCatchEnabled) list.add(ChallengeType.GONZO_CATCH)
        if (gonzoTwinEnabled) list.add(ChallengeType.GONZO_TWIN)
        if (gonzoCodeEnabled) list.add(ChallengeType.GONZO_CODE)
        if (gonzoTrailEnabled) list.add(ChallengeType.GONZO_TRAIL)
        if (gonzoSpinEnabled) list.add(ChallengeType.GONZO_SPIN)
        return list
    }

    fun activeOverrideFor(today: LocalDate): ScreensaverOverride? {
        if (override.mode == OverrideMode.NONE) return null
        return if (override.date == today) override else null
    }

    companion object {
        val DEFAULT = QuestConfig()

        fun fromJson(raw: String): QuestConfig {
            return try {
                val root = JSONObject(raw)
                val et = root.optJSONObject("enabledTypes")
                var riddle = et?.optBoolean("riddle", true) ?: true
                val trivia = et?.optBoolean("trivia", true) ?: true
                val simon = et?.optBoolean("simonSays", true) ?: true
                val match = et?.optBoolean("memoryMatch", true) ?: true
                val hunt = et?.optBoolean("gonzoHunt", true) ?: true
                val gonzoBattle = et?.optBoolean("gonzoBattle", true) ?: true
                val gonzoImpostor = et?.optBoolean("gonzoImpostor", true) ?: true
                val gonzoLineup = et?.optBoolean("gonzoLineup", true) ?: true
                val gonzoFlash = et?.optBoolean("gonzoFlash", true) ?: true
                val gonzoScramble = et?.optBoolean("gonzoScramble", true) ?: true
                val gonzoZoom = et?.optBoolean("gonzoZoom", true) ?: true
                val gonzoBop = et?.optBoolean("gonzoBop", true) ?: true
                val gonzoShuffle = et?.optBoolean("gonzoShuffle", true) ?: true
                val gonzoPuzzle = et?.optBoolean("gonzoPuzzle", true) ?: true
                val gonzoMaze = et?.optBoolean("gonzoMaze", true) ?: true
                val gonzoCatch = et?.optBoolean("gonzoCatch", false) ?: false
                val gonzoTwin = et?.optBoolean("gonzoTwin", false) ?: false
                val gonzoCode = et?.optBoolean("gonzoCode", false) ?: false
                val gonzoTrail = et?.optBoolean("gonzoTrail", false) ?: false
                val gonzoSpin = et?.optBoolean("gonzoSpin", false) ?: false
                if (!riddle && !trivia && !simon && !match && !hunt &&
                    !gonzoBattle && !gonzoImpostor && !gonzoLineup && !gonzoFlash && !gonzoScramble &&
                    !gonzoZoom && !gonzoBop && !gonzoShuffle && !gonzoPuzzle && !gonzoMaze &&
                    !gonzoCatch && !gonzoTwin && !gonzoCode && !gonzoTrail && !gonzoSpin
                ) {
                    riddle = true
                }

                val simonLengths = parseSimonLengths(root.optJSONArray("simonRoundLengths"))
                val questionsPerSession = root.optInt("questionsPerSession", 5).coerceIn(1, 10)
                val requiredCorrect = root.optInt("requiredCorrect", 4).coerceIn(1, questionsPerSession)
                val soundEnabled = root.optBoolean("soundEnabled", true)

                val disabledIds = mutableSetOf<String>()
                val disabledArr = root.optJSONArray("disabledQuestionIds")
                if (disabledArr != null) {
                    for (i in 0 until disabledArr.length()) {
                        val id = disabledArr.optString(i, "").trim()
                        if (id.isNotEmpty()) disabledIds.add(id)
                    }
                }

                val customList = parseCustomQuestions(root.optJSONArray("customQuestions"))
                val overrideObj = parseOverride(root.optJSONObject("override"))

                QuestConfig(
                    riddleEnabled = riddle,
                    triviaEnabled = trivia,
                    simonEnabled = simon,
                    matchEnabled = match,
                    huntEnabled = hunt,
                    gonzoBattleEnabled = gonzoBattle,
                    gonzoImpostorEnabled = gonzoImpostor,
                    gonzoLineupEnabled = gonzoLineup,
                    gonzoFlashEnabled = gonzoFlash,
                    gonzoScrambleEnabled = gonzoScramble,
                    gonzoZoomEnabled = gonzoZoom,
                    gonzoBopEnabled = gonzoBop,
                    gonzoShuffleEnabled = gonzoShuffle,
                    gonzoPuzzleEnabled = gonzoPuzzle,
                    gonzoMazeEnabled = gonzoMaze,
                    gonzoCatchEnabled = gonzoCatch,
                    gonzoTwinEnabled = gonzoTwin,
                    gonzoCodeEnabled = gonzoCode,
                    gonzoTrailEnabled = gonzoTrail,
                    gonzoSpinEnabled = gonzoSpin,
                    matchPairs = MemoryMatchEngine.normalizePairs(
                        root.optInt("matchPairs", MemoryMatchEngine.DEFAULT_PAIRS)
                    ),
                    simonRoundLengths = simonLengths,
                    questionsPerSession = questionsPerSession,
                    requiredCorrect = requiredCorrect,
                    soundEnabled = soundEnabled,
                    disabledQuestionIds = disabledIds,
                    customQuestions = customList,
                    override = overrideObj,
                    updatedAt = root.optString("updatedAt", "").trim()
                )
            } catch (_: Exception) {
                DEFAULT
            }
        }

        private fun parseSimonLengths(arr: JSONArray?): List<Int> {
            if (arr == null) return DailyChallengeSelector.SIMON_ROUND_LENGTHS
            return DailyChallengeSelector.normalizeSimonLengths(List(arr.length()) { arr.optInt(it, -1) })
        }

        private fun parseCustomQuestions(arr: JSONArray?): List<MultipleChoiceQuestion> {
            if (arr == null) return emptyList()
            val out = mutableListOf<MultipleChoiceQuestion>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (!o.optBoolean("enabled", true)) continue
                val id = o.optString("id", "").trim()
                val prompt = o.optString("prompt", "").trim()
                val choicesArr = o.optJSONArray("choices") ?: continue
                if (choicesArr.length() != 4) continue
                val choices = List(4) { idx -> choicesArr.optString(idx, "").trim() }
                val correctIndex = o.optInt("correctIndex", -1)
                if (id.isEmpty() || prompt.isEmpty() || choices.any { it.isEmpty() } || correctIndex !in 0..3) {
                    continue
                }
                val type = when (o.optString("type", "RIDDLE").uppercase()) {
                    "TRIVIA" -> ChallengeType.TRIVIA
                    "GONZO" -> ChallengeType.GONZO
                    else -> ChallengeType.RIDDLE
                }
                out.add(
                    MultipleChoiceQuestion(
                        id = id,
                        type = type,
                        category = o.optString("category", "Parent Pick").trim().ifEmpty { "Parent Pick" },
                        prompt = prompt,
                        choices = choices,
                        correctIndex = correctIndex,
                        hint = o.optString("hint", "Think carefully!").trim().ifEmpty { "Think carefully!" },
                        funFact = o.optString("funFact", "Great job solving this custom quest!").trim()
                            .ifEmpty { "Great job solving this custom quest!" },
                        imageKey = o.optString("imageKey", "").trim()
                    )
                )
            }
            return out
        }

        private fun parseOverride(o: JSONObject?): ScreensaverOverride {
            if (o == null) return ScreensaverOverride()
            val mode = when (o.optString("mode", "none").lowercase()) {
                "unlock_today" -> OverrideMode.UNLOCK_TODAY
                "lock_today" -> OverrideMode.LOCK_TODAY
                "force_challenge" -> OverrideMode.FORCE_CHALLENGE
                else -> OverrideMode.NONE
            }
            val dateStr = o.optString("date", "").trim()
            val parsedDate = try {
                if (dateStr.isNotEmpty()) LocalDate.parse(dateStr) else null
            } catch (_: Exception) {
                null
            }
            val forceType = when (o.optString("forceType", "").uppercase()) {
                "RIDDLE" -> ChallengeType.RIDDLE
                "TRIVIA" -> ChallengeType.TRIVIA
                "SIMON_SAYS" -> ChallengeType.SIMON_SAYS
                "MEMORY_MATCH" -> ChallengeType.MEMORY_MATCH
                "GONZO_HUNT" -> ChallengeType.GONZO_HUNT
                "GONZO_BATTLE" -> ChallengeType.GONZO_BATTLE
                "GONZO_IMPOSTOR" -> ChallengeType.GONZO_IMPOSTOR
                "GONZO_LINEUP" -> ChallengeType.GONZO_LINEUP
                "GONZO_FLASH" -> ChallengeType.GONZO_FLASH
                "GONZO_SCRAMBLE" -> ChallengeType.GONZO_SCRAMBLE
                "GONZO_ZOOM" -> ChallengeType.GONZO_ZOOM
                "GONZO_BOP" -> ChallengeType.GONZO_BOP
                "GONZO_SHUFFLE" -> ChallengeType.GONZO_SHUFFLE
                "GONZO_PUZZLE" -> ChallengeType.GONZO_PUZZLE
                "GONZO_MAZE" -> ChallengeType.GONZO_MAZE
                "GONZO_CATCH" -> ChallengeType.GONZO_CATCH
                "GONZO_TWIN" -> ChallengeType.GONZO_TWIN
                "GONZO_CODE" -> ChallengeType.GONZO_CODE
                "GONZO_TRAIL" -> ChallengeType.GONZO_TRAIL
                "GONZO_SPIN" -> ChallengeType.GONZO_SPIN
                "GONZO" -> ChallengeType.GONZO
                else -> null
            }
            return ScreensaverOverride(
                mode = mode,
                date = parsedDate,
                forceType = forceType,
                forceQuestionId = o.optString("forceQuestionId", "").trim(),
                updatedAt = o.optString("updatedAt", "").trim()
            )
        }
    }
}
