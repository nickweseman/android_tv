package com.tvquest.screensaver

import android.os.Bundle
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.ui.QuestController

class QuestPreviewActivity : AppCompatActivity() {

    private var controller: QuestController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val forcedType = intent.getStringExtra(EXTRA_BONUS_TYPE)?.let {
            try {
                ChallengeType.valueOf(it)
            } catch (_: Exception) {
                null
            }
        }

        val questController = QuestController(
            context = this,
            onDismiss = { finish() },
            forcedBonusType = forcedType
        )
        controller = questController
        setContentView(questController.createView())
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (controller?.handleKeyEvent(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        isInForeground = true
    }

    override fun onPause() {
        isInForeground = false
        super.onPause()
    }

    override fun onDestroy() {
        controller?.destroy()
        controller = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_BONUS_TYPE = "extra_bonus_type"

        /** Read by [WakeQuestService] so it doesn't restart a quest that is already showing. */
        var isInForeground = false
            private set
    }
}
