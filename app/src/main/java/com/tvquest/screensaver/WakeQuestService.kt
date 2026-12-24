package com.tvquest.screensaver

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.tvquest.screensaver.data.SharedPrefsUnlockStorage
import com.tvquest.screensaver.engine.UnlockStreakTracker
import java.time.LocalDate

/**
 * Stays running so it can hear the TV wake up (ACTION_SCREEN_ON only reaches live receivers) and
 * puts today's quest on screen if it isn't solved yet. Needs "Display over other apps" to open a
 * screen from the background. Home still leaves the quest, by design.
 */
class WakeQuestService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            handler.removeCallbacksAndMessages(null)
            if (intent.action == Intent.ACTION_SCREEN_ON) showQuestAfterWake()
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "TV Quest wake-up", NotificationManager.IMPORTANCE_MIN)
        )
        startForeground(
            NOTIFICATION_ID,
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_tv_quest)
                .setContentTitle("TV Quest is ready for the next wake-up")
                .build()
        )
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_JUST_BOOTED, false) == true) showQuestAfterWake()
        return START_STICKY
    }

    /** The home screen can open just after wake and cover the quest, so check again shortly after. */
    private fun showQuestAfterWake() {
        openQuestIfLocked(force = true)
        for (delayMs in RECHECK_DELAYS_MS) {
            handler.postDelayed({ openQuestIfLocked(force = false) }, delayMs)
        }
    }

    private fun openQuestIfLocked(force: Boolean) {
        if (!Settings.canDrawOverlays(this)) return
        if (UnlockStreakTracker(SharedPrefsUnlockStorage(this)).isUnlockedOn(LocalDate.now())) return
        if (!force && QuestPreviewActivity.isInForeground) return
        startActivity(
            Intent(this, QuestPreviewActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "wake_quest"
        private const val NOTIFICATION_ID = 1
        private const val EXTRA_JUST_BOOTED = "just_booted"
        private val RECHECK_DELAYS_MS = listOf(1_500L, 4_000L)

        fun start(context: Context, justBooted: Boolean = false) {
            try {
                context.startForegroundService(
                    Intent(context, WakeQuestService::class.java).putExtra(EXTRA_JUST_BOOTED, justBooted)
                )
            } catch (e: IllegalStateException) {
                Log.w("TvQuest", "Could not start wake-up service", e)
            }
        }
    }
}
