package com.tvquest.screensaver.data

import android.content.Context
import com.tvquest.screensaver.engine.QuestionHistoryStorage
import com.tvquest.screensaver.engine.UnlockState
import com.tvquest.screensaver.engine.UnlockStorage
import java.time.LocalDate

class SharedPrefsUnlockStorage(context: Context) : UnlockStorage, QuestionHistoryStorage {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): UnlockState {
        return UnlockState(
            lastUnlockedDate = prefs.getString(KEY_LAST_UNLOCKED, null)?.let { parseDateOrNull(it) },
            streakDays = prefs.getInt(KEY_STREAK_DAYS, 0),
            totalSolved = prefs.getInt(KEY_TOTAL_SOLVED, 0),
            previousUnlockedDate = prefs.getString(KEY_PREV_UNLOCKED, null)?.let { parseDateOrNull(it) },
            previousStreakDays = prefs.getInt(KEY_PREV_STREAK_DAYS, 0)
        )
    }

    override fun save(state: UnlockState) {
        prefs.edit()
            .putString(KEY_LAST_UNLOCKED, state.lastUnlockedDate?.toString())
            .putInt(KEY_STREAK_DAYS, state.streakDays)
            .putInt(KEY_TOTAL_SOLVED, state.totalSolved)
            .putString(KEY_PREV_UNLOCKED, state.previousUnlockedDate?.toString())
            .putInt(KEY_PREV_STREAK_DAYS, state.previousStreakDays)
            .apply()
    }

    override fun loadSeenIds(): Set<String> {
        return prefs.getStringSet(KEY_SEEN_QUESTION_IDS, emptySet())?.toSet() ?: emptySet()
    }

    override fun saveSeenIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_SEEN_QUESTION_IDS, HashSet(ids)).apply()
    }

    var isSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        }

    private fun parseDateOrNull(raw: String): LocalDate? {
        return try {
            LocalDate.parse(raw)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "tv_quest_prefs"
        private const val KEY_LAST_UNLOCKED = "last_unlocked_date"
        private const val KEY_STREAK_DAYS = "streak_days"
        private const val KEY_TOTAL_SOLVED = "total_solved"
        private const val KEY_PREV_UNLOCKED = "prev_unlocked_date"
        private const val KEY_PREV_STREAK_DAYS = "prev_streak_days"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_SEEN_QUESTION_IDS = "seen_question_ids"
    }
}
