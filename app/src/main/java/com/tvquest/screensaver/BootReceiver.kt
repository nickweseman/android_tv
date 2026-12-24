package com.tvquest.screensaver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts [WakeQuestService] after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> WakeQuestService.start(context, justBooted = true)
            Intent.ACTION_MY_PACKAGE_REPLACED -> WakeQuestService.start(context)
        }
    }
}
