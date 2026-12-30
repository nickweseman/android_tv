package com.tvquest.screensaver

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tvquest.screensaver.data.RemoteConfigStore
import com.tvquest.screensaver.data.SharedPrefsUnlockStorage
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.engine.ContentBank
import com.tvquest.screensaver.engine.DailyChallengeSelector
import com.tvquest.screensaver.engine.GonzoBank
import com.tvquest.screensaver.engine.UnlockStreakTracker
import com.tvquest.screensaver.ui.StarfieldConfettiView
import com.tvquest.screensaver.ui.UiHelpers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var storage: SharedPrefsUnlockStorage
    private lateinit var tracker: UnlockStreakTracker
    private lateinit var remoteStore: RemoteConfigStore

    private lateinit var statusBadge: TextView
    private lateinit var streakSummary: TextView
    private lateinit var progressSummary: TextView
    private lateinit var todayQuestLine: TextView
    private lateinit var syncStatusLine: TextView
    private lateinit var soundButton: Button
    private lateinit var playTodayButton: Button
    private lateinit var gonzoMiniButton: Button
    private lateinit var wakeButton: Button

    private var nextBonusIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = SharedPrefsUnlockStorage(this)
        tracker = UnlockStreakTracker(storage)
        remoteStore = RemoteConfigStore(this)
        WakeQuestService.start(this)

        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#070B16"))
        }

        root.addView(
            StarfieldConfettiView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
        )

        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(56), dp(24), dp(56), dp(18))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Title Row
        val title = TextView(this).apply {
            text = "★  TV QUEST"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 36f
            setTypeface(null, Typeface.BOLD)
        }
        mainLayout.addView(title)

        val tagline = TextView(this).apply {
            text = "Daily Classic Quests (Riddles, Trivia, Simon Says) & Gonzo World"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
        mainLayout.addView(tagline)

        // Two-column body: Left = Status Card, Right = Action Buttons
        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = dp(18)
            }
        }

        // Left column: Status card
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(28), dp(32), dp(28))
            background = UiHelpers.roundedBox(
                this@MainActivity,
                fillColor = Color.parseColor("#121B35"),
                strokeColor = Color.parseColor("#273A69"),
                strokeWidthDp = 2,
                radiusDp = 24
            )
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(32)
            }
        }

        val statusHeading = TextView(this).apply {
            text = "TODAY'S STATUS"
            setTextColor(Color.parseColor("#7C8DB0"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        statusCard.addView(statusHeading)

        statusBadge = TextView(this).apply {
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        statusCard.addView(statusBadge)

        todayQuestLine = TextView(this).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        statusCard.addView(todayQuestLine)

        streakSummary = TextView(this).apply {
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            }
        }
        statusCard.addView(streakSummary)

        progressSummary = TextView(this).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        statusCard.addView(progressSummary)

        syncStatusLine = TextView(this).apply {
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        }
        statusCard.addView(syncStatusLine)

        val setupNote = TextView(this).apply {
            text = "Tip: Select 'TV Quest Screensaver' in Shield Screensaver Settings so it launches automatically when the TV goes idle."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 15f
            setLineSpacing(dp(3).toFloat(), 1.05f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        }
        statusCard.addView(setupNote)

        columns.addView(statusCard)

        // Right column: Action Buttons
        val actionsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f)
        }

        playTodayButton = createMenuButton("▶  Play Today's Quest", accentStroke = Color.parseColor("#34D399")) {
            startActivity(Intent(this, QuestPreviewActivity::class.java))
        }
        actionsCol.addView(playTodayButton)

        // Dedicated Gonzo World section so all Gonzo games & gallery are clearly grouped
        val gonzoAccent = Color.parseColor("#F472B6")
        val gonzoSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(10))
            background = UiHelpers.roundedBox(
                this@MainActivity,
                fillColor = Color.parseColor("#1A1330"),
                strokeColor = gonzoAccent,
                strokeWidthDp = 2,
                radiusDp = 18
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        gonzoSection.addView(TextView(this).apply {
            text = "🌟  GONZO WORLD"
            setTextColor(gonzoAccent)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.10f
            setPadding(dp(4), 0, 0, dp(2))
        })

        gonzoMiniButton = createMenuButton("🕹  Gonzo Games", accentStroke = gonzoAccent) {
            val enabledMini = remoteStore.loadCached().enabledGonzoMiniGames()
            when {
                enabledMini.size == 1 -> startActivity(
                    Intent(this, QuestPreviewActivity::class.java)
                        .putExtra(QuestPreviewActivity.EXTRA_BONUS_TYPE, enabledMini[0].name)
                )
                enabledMini.size > 1 -> startActivity(Intent(this, GonzoGamesActivity::class.java))
            }
        }
        gonzoSection.addView(
            buttonRow(
                gonzoMiniButton,
                createMenuButton("🌟  Gonzo Quest", accentStroke = gonzoAccent) {
                    startActivity(
                        Intent(this, QuestPreviewActivity::class.java)
                            .putExtra(QuestPreviewActivity.EXTRA_BONUS_TYPE, ChallengeType.GONZO.name)
                    )
                },
                topMarginDp = 6
            )
        )
        gonzoSection.addView(
            createMenuButton("🖼  All the Gonzos Gallery", topMarginDp = 6, accentStroke = gonzoAccent) {
                startActivity(Intent(this, GonzoGalleryActivity::class.java))
            }
        )
        actionsCol.addView(gonzoSection)

        actionsCol.addView(
            buttonRow(
                createMenuButton("★  Bonus Game") {
                    val enabled = remoteStore.loadCached().enabledChallengeTypes()
                    val type = enabled[nextBonusIndex % enabled.size]
                    nextBonusIndex++
                    startActivity(
                        Intent(this, QuestPreviewActivity::class.java)
                            .putExtra(QuestPreviewActivity.EXTRA_BONUS_TYPE, type.name)
                    )
                },
                createMenuButton("🔒  Re-lock Today") {
                    val today = LocalDate.now()
                    tracker.relockToday(today)
                    refreshStatus()
                    Toast.makeText(this, "Re-locked for today (prior streak kept!)", Toast.LENGTH_SHORT).show()
                }
            )
        )

        soundButton = createMenuButton("🔊  Sound: ON") {
            storage.isSoundEnabled = !storage.isSoundEnabled
            refreshStatus()
        }
        val syncButton = createMenuButton("☁  Sync Now") {
            syncStatusLine.text = "☁  Syncing with Parent Admin..."
            remoteStore.syncAsync(storage) { result ->
                val today = LocalDate.now()
                remoteStore.applyPendingOverride(result.config, today, tracker)
                refreshStatus()
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
            }
        }
        actionsCol.addView(buttonRow(soundButton, syncButton))

        wakeButton = createMenuButton("") { openOverlaySettings() }
        actionsCol.addView(
            buttonRow(
                createMenuButton("⚙  Screensaver") { openDreamSettings() },
                wakeButton
            )
        )

        columns.addView(actionsCol)
        mainLayout.addView(columns)

        // Build SHA footer
        val footer = TextView(this).apply {
            text = "Build ${BuildConfig.BUILD_SHA}"
            setTextColor(Color.parseColor("#475569"))
            textSize = 13f
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        mainLayout.addView(footer)

        root.addView(mainLayout)
        setContentView(root)

        refreshStatus()
        playTodayButton.post { playTodayButton.requestFocus() }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        remoteStore.syncAsync(storage) { result ->
            if (!isFinishing) {
                remoteStore.applyPendingOverride(result.config, LocalDate.now(), tracker)
                refreshStatus()
            }
        }
    }

    private fun refreshStatus() {
        val today = LocalDate.now()
        val cfg = remoteStore.loadCached()
        remoteStore.applyPendingOverride(cfg, today, tracker)
        val unlocked = tracker.isUnlockedOn(today)
        val state = tracker.currentState()
        val effectiveStreak = tracker.effectiveStreakOn(today)
        val todayChallenge = DailyChallengeSelector.selectForDate(today, cfg)

        if (unlocked) {
            statusBadge.text = "✓  Unlocked for Today"
            statusBadge.setTextColor(Color.parseColor("#34D399"))
        } else {
            statusBadge.text = "🔒  Waiting for Today's Quest"
            statusBadge.setTextColor(Color.parseColor("#FBBF24"))
        }

        val modeLabel = when (todayChallenge.type) {
            ChallengeType.RIDDLE -> "Riddle Vault"
            ChallengeType.TRIVIA -> "Brainy Trivia"
            ChallengeType.SIMON_SAYS -> "D-Pad Simon Says"
            ChallengeType.MEMORY_MATCH -> "Gonzo Match"
            ChallengeType.GONZO_HUNT -> "Gonzo Hunt"
            ChallengeType.GONZO_BATTLE -> "Gonzo Battle"
            ChallengeType.GONZO_IMPOSTOR -> "Gonzo Impostor"
            ChallengeType.GONZO_LINEUP -> "Gonzo Lineup"
            ChallengeType.GONZO_FLASH -> "Gonzo Flash"
            ChallengeType.GONZO_SCRAMBLE -> "Gonzo Scramble"
            ChallengeType.GONZO_ZOOM -> "Gonzo Zoom"
            ChallengeType.GONZO_BOP -> "Gonzo Bop"
            ChallengeType.GONZO_SHUFFLE -> "Gonzo Shuffle"
            ChallengeType.GONZO_PUZZLE -> "Gonzo Puzzle"
            ChallengeType.GONZO_MAZE -> "Gonzo Maze"
            ChallengeType.GONZO_CATCH -> "Gonzo Catch"
            ChallengeType.GONZO_TWIN -> "Gonzo Twin"
            ChallengeType.GONZO_CODE -> "Gonzo Code"
            ChallengeType.GONZO_TRAIL -> "Gonzo Trail"
            ChallengeType.GONZO_SPIN -> "Gonzo Spin"
            ChallengeType.GONZO -> "Gonzo TV Quest (Special)"
        }
        val enabledMini = cfg.enabledGonzoMiniGames()
        if (enabledMini.isEmpty()) {
            gonzoMiniButton.visibility = android.view.View.GONE
        } else {
            gonzoMiniButton.visibility = android.view.View.VISIBLE
            gonzoMiniButton.text = if (enabledMini.size == 1) {
                when (enabledMini[0]) {
                    ChallengeType.MEMORY_MATCH -> "🃏  Gonzo Match"
                    ChallengeType.GONZO_HUNT -> "🔍  Gonzo Hunt"
                    ChallengeType.GONZO_BATTLE -> "⚔️  Gonzo Battle"
                    ChallengeType.GONZO_IMPOSTOR -> "🕵️  Gonzo Impostor"
                    ChallengeType.GONZO_LINEUP -> "📶  Gonzo Lineup"
                    ChallengeType.GONZO_FLASH -> "⚡  Gonzo Flash"
                    ChallengeType.GONZO_SCRAMBLE -> "🔤  Gonzo Scramble"
                    ChallengeType.GONZO_ZOOM -> "🔬  Gonzo Zoom"
                    ChallengeType.GONZO_BOP -> "🔨  Gonzo Bop"
                    ChallengeType.GONZO_SHUFFLE -> "🎁  Gonzo Shuffle"
                    ChallengeType.GONZO_PUZZLE -> "🧱  Gonzo Puzzle"
                    ChallengeType.GONZO_MAZE -> "🍕  Gonzo Maze"
                    ChallengeType.GONZO_CATCH -> "🧺  Gonzo Catch"
                    ChallengeType.GONZO_TWIN -> "👯  Gonzo Twin"
                    ChallengeType.GONZO_CODE -> "🔐  Gonzo Code"
                    ChallengeType.GONZO_TRAIL -> "🌉  Gonzo Trail"
                    ChallengeType.GONZO_SPIN -> "🎯  Gonzo Spin"
                    else -> "🕹  Gonzo Games"
                }
            } else {
                "🕹  Gonzo Games (${enabledMini.size})"
            }
        }
        val seenIds = storage.loadSeenIds()
        val standardIds = (
            ContentBank.allQuestions +
                cfg.customQuestions.filter { it.type != ChallengeType.GONZO }
            ).map { it.id }.toSet()
        val gonzoIds = (
            GonzoBank.questions +
                cfg.customQuestions.filter { it.type == ChallengeType.GONZO }
            ).map { it.id }.toSet()
        val standardSeen = seenIds.count { it in standardIds }
        val gonzoSeen = seenIds.count { it in gonzoIds }

        todayQuestLine.text = "Today's Challenge: $modeLabel" + when (todayChallenge.type) {
            ChallengeType.RIDDLE, ChallengeType.TRIVIA ->
                " (${cfg.requiredCorrect}/${cfg.questionsPerSession} to unlock)"
            else -> ""
        }
        streakSummary.text = "🔥 $effectiveStreak-Day Streak  ·  ${state.totalSolved} Unlocked"
        progressSummary.text = "📚 $standardSeen/${standardIds.size} Questions Seen  ·  🌟 $gonzoSeen/${gonzoIds.size} Gonzo Seen"

        val syncMs = remoteStore.lastSyncEpochMs()
        syncStatusLine.text = when {
            !remoteStore.isConfigured() -> "☁  Parent Sync: Local offline mode"
            remoteStore.lastSyncOk() && syncMs > 0L -> {
                val timeStr = Instant.ofEpochMilli(syncMs)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                "☁  Parent Admin Synced ($timeStr)"
            }
            syncMs > 0L -> "☁  Offline — using cached Parent settings"
            else -> "☁  Waiting to sync with Parent Admin"
        }

        wakeButton.text = if (Settings.canDrawOverlays(this)) {
            "⏰  Wake-up: ON"
        } else {
            "⏰  Wake-up: OFF"
        }

        soundButton.text = if (storage.isSoundEnabled) {
            "🔊  Sound: ON"
        } else {
            "🔇  Sound: OFF"
        }
    }

    /** Some TV builds have no such screen; the toast gives the manual path. */
    private fun openOverlaySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "Open Settings → Apps → Special app access → Display over other apps → TV Quest",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun buttonRow(left: Button, right: Button, topMarginDp: Int = 8): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(topMarginDp) }
            addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(right, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(8)
            })
        }
    }

    private fun openDreamSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_DREAM_SETTINGS),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
                // Try next fallback
            }
        }
        Toast.makeText(this, "Open Settings → Device Preferences → Screen saver", Toast.LENGTH_LONG).show()
    }

    private fun createMenuButton(
        label: String,
        topMarginDp: Int = 0,
        accentStroke: Int = Color.parseColor("#38BDF8"),
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(20), dp(8), dp(20), dp(8))
            minHeight = dp(42)
            isFocusable = true
            isFocusableInTouchMode = false
            background = UiHelpers.focusableButtonBackground(
                this@MainActivity,
                focusedStroke = accentStroke,
                radiusDp = 16
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (topMarginDp > 0) topMargin = dp(topMarginDp)
            }
            UiHelpers.attachTvFocusScale(this, 1.03f)
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int = UiHelpers.dp(this, value)
}
