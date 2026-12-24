package com.tvquest.screensaver

import android.service.dreams.DreamService
import android.view.KeyEvent
import com.tvquest.screensaver.ui.QuestController

class TvQuestDreamService : DreamService() {

    private var controller: QuestController? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        WakeQuestService.start(this)
        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        val questController = QuestController(
            context = this,
            onDismiss = { finish() }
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

    override fun onDetachedFromWindow() {
        controller?.destroy()
        controller = null
        super.onDetachedFromWindow()
    }
}
