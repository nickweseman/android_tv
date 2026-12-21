package com.tvquest.screensaver.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.tvquest.screensaver.BuildConfig
import com.tvquest.screensaver.engine.OverrideMode
import com.tvquest.screensaver.engine.QuestConfig
import com.tvquest.screensaver.engine.UnlockStreakTracker
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.Executors

data class RemoteSyncResult(
    val ok: Boolean,
    val config: QuestConfig,
    val message: String
)

class RemoteConfigStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isConfigured(): Boolean {
        return BuildConfig.REMOTE_CONFIG_URL.isNotBlank() && BuildConfig.REMOTE_CONFIG_TOKEN.isNotBlank()
    }

    fun loadCached(): QuestConfig {
        val raw = prefs.getString(KEY_CACHED_JSON, null) ?: return QuestConfig.DEFAULT
        return QuestConfig.fromJson(raw)
    }

    fun lastSyncOk(): Boolean = prefs.getBoolean(KEY_LAST_SYNC_OK, false)

    fun lastSyncEpochMs(): Long = prefs.getLong(KEY_LAST_SYNC_MS, 0L)

    fun applyPendingOverride(
        config: QuestConfig,
        today: LocalDate,
        tracker: UnlockStreakTracker
    ): Boolean {
        val active = config.activeOverrideFor(today) ?: return false
        val stamp = "${active.mode.name}|${active.date}|${active.forceType}|${active.forceQuestionId}|${active.updatedAt}"
        val lastApplied = prefs.getString(KEY_LAST_OVERRIDE_STAMP, "") ?: ""
        if (stamp == lastApplied) {
            return false
        }

        prefs.edit().putString(KEY_LAST_OVERRIDE_STAMP, stamp).apply()
        return when (active.mode) {
            OverrideMode.UNLOCK_TODAY -> {
                tracker.recordUnlock(today)
                true
            }
            OverrideMode.LOCK_TODAY, OverrideMode.FORCE_CHALLENGE -> {
                tracker.relockToday(today)
                true
            }
            OverrideMode.NONE -> false
        }
    }

    fun syncAsync(
        unlockStorage: SharedPrefsUnlockStorage,
        onComplete: (RemoteSyncResult) -> Unit
    ) {
        if (!isConfigured()) {
            mainHandler.post {
                onComplete(RemoteSyncResult(false, loadCached(), "Offline mode (no remote URL configured)"))
            }
            return
        }

        executor.execute {
            val result = fetchBlocking(unlockStorage)
            mainHandler.post { onComplete(result) }
        }
    }

    private fun fetchBlocking(unlockStorage: SharedPrefsUnlockStorage): RemoteSyncResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(BuildConfig.REMOTE_CONFIG_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                useCaches = false
                setRequestProperty("Authorization", "Bearer ${BuildConfig.REMOTE_CONFIG_TOKEN}")
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                prefs.edit().putBoolean(KEY_LAST_SYNC_OK, false).apply()
                return RemoteSyncResult(false, loadCached(), "Offline — HTTP $code (using cached settings)")
            }

            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val parsed = QuestConfig.fromJson(body)

            val prevUpdatedAt = prefs.getString(KEY_LAST_CONFIG_UPDATED_AT, "") ?: ""
            if (parsed.updatedAt.isNotEmpty() && parsed.updatedAt != prevUpdatedAt) {
                unlockStorage.isSoundEnabled = parsed.soundEnabled
            }

            prefs.edit()
                .putString(KEY_CACHED_JSON, body)
                .putString(KEY_LAST_CONFIG_UPDATED_AT, parsed.updatedAt)
                .putBoolean(KEY_LAST_SYNC_OK, true)
                .putLong(KEY_LAST_SYNC_MS, System.currentTimeMillis())
                .apply()

            RemoteSyncResult(true, parsed, "Synced with Parent Admin")
        } catch (e: Exception) {
            prefs.edit().putBoolean(KEY_LAST_SYNC_OK, false).apply()
            RemoteSyncResult(false, loadCached(), "Offline — using cached settings")
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "tv_quest_remote_config"
        private const val KEY_CACHED_JSON = "cached_json"
        private const val KEY_LAST_SYNC_OK = "last_sync_ok"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_OVERRIDE_STAMP = "last_override_stamp"
        private const val KEY_LAST_CONFIG_UPDATED_AT = "last_config_updated_at"

        private val executor = Executors.newSingleThreadExecutor()
    }
}
