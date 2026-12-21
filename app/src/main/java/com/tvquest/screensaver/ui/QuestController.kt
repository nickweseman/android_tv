package com.tvquest.screensaver.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.tvquest.screensaver.audio.SoundEffects
import com.tvquest.screensaver.data.SharedPrefsUnlockStorage
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.engine.DailyChallenge
import com.tvquest.screensaver.engine.DailyChallengeSelector
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.MultipleChoiceQuestion
import com.tvquest.screensaver.engine.SimonInputResult
import com.tvquest.screensaver.engine.SimonSaysEngine
import com.tvquest.screensaver.engine.SimonState
import com.tvquest.screensaver.engine.UnlockStreakTracker
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class QuestController(
    private val context: Context,
    private val onDismiss: () -> Unit,
    private val forcedBonusType: ChallengeType? = null
) {

    private enum class ScreenMode {
        QUESTION,
        SIMON,
        CELEBRATION,
        CHILL
    }

    private val storage = SharedPrefsUnlockStorage(context)
    private val tracker = UnlockStreakTracker(storage)
    private val sounds = SoundEffects { storage.isSoundEnabled }
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var rootFrame: FrameLayout
    private lateinit var starfield: StarfieldConfettiView
    private lateinit var contentContainer: FrameLayout

    private var screenMode: ScreenMode = ScreenMode.QUESTION
    private var isBonusMode: Boolean = forcedBonusType != null
    private var simonEngine: SimonSaysEngine? = null
    private var simonPads: Map<DpadDirection, TextView> = emptyMap()
    private var simonCenterStatus: TextView? = null
    private var simonSubStatus: TextView? = null
    private var simonDotsText: TextView? = null

    private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun createView(): View {
        rootFrame = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#070B16"))
        }

        starfield = StarfieldConfettiView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(starfield)

        contentContainer = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(contentContainer)

        startInitialScreen()
        return rootFrame
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false

        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            return when (screenMode) {
                ScreenMode.CHILL, ScreenMode.CELEBRATION -> {
                    onDismiss()
                    true
                }
                else -> {
                    if (isBonusMode) {
                        onDismiss()
                        true
                    } else {
                        // In locked daily mode, Back stays on the quest (Home is OS escape hatch)
                        true
                    }
                }
            }
        }

        if (screenMode == ScreenMode.SIMON) {
            val dir = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> DpadDirection.UP
                KeyEvent.KEYCODE_DPAD_RIGHT -> DpadDirection.RIGHT
                KeyEvent.KEYCODE_DPAD_DOWN -> DpadDirection.DOWN
                KeyEvent.KEYCODE_DPAD_LEFT -> DpadDirection.LEFT
                else -> null
            }
            if (dir != null) {
                onSimonDirectionPressed(dir)
                return true
            }
        }

        return false
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        sounds.release()
    }

    private fun startInitialScreen() {
        handler.removeCallbacksAndMessages(null)
        starfield.clearConfetti()
        val today = LocalDate.now()

        if (forcedBonusType != null) {
            isBonusMode = true
            val bonus = DailyChallengeSelector.selectBonus(System.nanoTime(), forcedBonusType)
            showChallenge(bonus, today)
            return
        }

        if (tracker.isUnlockedOn(today)) {
            isBonusMode = false
            showChillMode(today)
        } else {
            isBonusMode = false
            val daily = DailyChallengeSelector.selectForDate(today)
            showChallenge(daily, today)
        }
    }

    private fun showChallenge(challenge: DailyChallenge, today: LocalDate) {
        when (challenge) {
            is DailyChallenge.RiddleChallenge -> showMultipleChoice(challenge.question, today)
            is DailyChallenge.TriviaChallenge -> showMultipleChoice(challenge.question, today)
            is DailyChallenge.SimonChallenge -> showSimonSays(challenge, today)
        }
    }

    // -------------------------------------------------------------------------
    // Header Bar (shared across Riddle, Trivia, Simon Says)
    // -------------------------------------------------------------------------
    private fun buildHeader(badgeText: String, badgeColor: Int, today: LocalDate): LinearLayout {
        val streak = tracker.effectiveStreakOn(today)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val modePill = TextView(context).apply {
            text = if (isBonusMode) "★ BONUS · $badgeText" else badgeText
            setTextColor(Color.parseColor("#070B16"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = UiHelpers.roundedBox(context, badgeColor, radiusDp = 999)
        }
        header.addView(modePill)

        val dateLabel = TextView(context).apply {
            text = today.format(dateFormatter).uppercase(Locale.US)
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(18), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(dateLabel)

        val streakPill = TextView(context).apply {
            text = if (streak > 0) "🔥 $streak-DAY STREAK" else "✨ START YOUR STREAK"
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#2A2212"),
                strokeColor = Color.parseColor("#F59E0B"),
                strokeWidthDp = 2,
                radiusDp = 999
            )
        }
        header.addView(streakPill)

        return header
    }

    // -------------------------------------------------------------------------
    // Riddle Vault & Brainy Trivia (2x2 D-pad Grid)
    // -------------------------------------------------------------------------
    private fun showMultipleChoice(question: MultipleChoiceQuestion, today: LocalDate) {
        screenMode = ScreenMode.QUESTION
        contentContainer.removeAllViews()

        val isRiddle = question.type == ChallengeType.RIDDLE
        val accentColor = if (isRiddle) Color.parseColor("#38BDF8") else Color.parseColor("#A78BFA")
        val badgeTitle = if (isRiddle) {
            "RIDDLE VAULT · ${question.category.uppercase(Locale.US)}"
        } else {
            "BRAINY TRIVIA · ${question.category.uppercase(Locale.US)}"
        }

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(56), dp(36), dp(56), dp(36))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        page.addView(buildHeader(badgeTitle, accentColor, today))

        // Prompt Card
        val promptCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(36), dp(28), dp(36), dp(28))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#131D38"),
                strokeColor = Color.parseColor("#2A3E70"),
                strokeWidthDp = 2,
                radiusDp = 24
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        }

        val subtitle = TextView(context).apply {
            text = if (isBonusMode) {
                "Solve this bonus quest!"
            } else {
                "Solve today's quest to unlock TV!"
            }
            setTextColor(accentColor)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        promptCard.addView(subtitle)

        val promptText = TextView(context).apply {
            text = question.prompt
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.05f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        promptCard.addView(promptText)
        page.addView(promptCard)

        // Hint Banner (revealed after a wrong guess)
        val hintBanner = TextView(context).apply {
            text = "💡 Hint: ${question.hint}"
            setTextColor(Color.parseColor("#FEF3C7"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(12), dp(22), dp(12))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#2D2410"),
                strokeColor = Color.parseColor("#F59E0B"),
                strokeWidthDp = 2,
                radiusDp = 16
            )
            visibility = View.INVISIBLE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
            }
        }
        page.addView(hintBanner)

        // 2x2 Grid of Answer Tiles
        val letters = listOf("A", "B", "C", "D")
        val buttons = mutableListOf<Button>()
        val ids = List(4) { View.generateViewId() }
        var solved = false

        val gridContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = dp(16)
            }
            gravity = Gravity.CENTER
        }

        for (rowIdx in 0..1) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx == 1) topMargin = dp(16)
                }
            }
            for (colIdx in 0..1) {
                val choiceIndex = rowIdx * 2 + colIdx
                val btn = Button(context).apply {
                    id = ids[choiceIndex]
                    text = "${letters[choiceIndex]}.   ${question.choices[choiceIndex]}"
                    isAllCaps = false
                    textSize = 21f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#F8FAFC"))
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    setPadding(dp(28), dp(20), dp(24), dp(20))
                    minHeight = dp(84)
                    isFocusable = true
                    isFocusableInTouchMode = false
                    background = UiHelpers.focusableButtonBackground(
                        context,
                        focusedStroke = accentColor
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply {
                        if (colIdx == 1) marginStart = dp(18)
                    }
                    UiHelpers.attachTvFocusScale(this, 1.03f)
                }

                btn.setOnClickListener {
                    if (solved || !btn.isEnabled) return@setOnClickListener
                    if (choiceIndex == question.correctIndex) {
                        solved = true
                        btn.background = UiHelpers.roundedBox(
                            context,
                            fillColor = Color.parseColor("#065F46"),
                            strokeColor = Color.parseColor("#34D399"),
                            strokeWidthDp = 4,
                            radiusDp = 18
                        )
                        btn.text = "✓   ${question.choices[choiceIndex]}"
                        sounds.playVictory()
                        starfield.burstConfetti()
                        handler.postDelayed({
                            onChallengeWon(
                                today = today,
                                funFact = question.funFact
                            )
                        }, 550L)
                    } else {
                        sounds.playWrong()
                        UiHelpers.shakeView(btn)
                        btn.isEnabled = false
                        btn.isFocusable = false
                        btn.setTextColor(Color.parseColor("#64748B"))
                        btn.text = "✗   ${question.choices[choiceIndex]}"
                        if (hintBanner.visibility != View.VISIBLE) {
                            hintBanner.alpha = 0f
                            hintBanner.visibility = View.VISIBLE
                            hintBanner.animate().alpha(1f).setDuration(260L).start()
                        }
                        buttons.firstOrNull { it.isEnabled }?.requestFocus()
                    }
                }

                buttons.add(btn)
                row.addView(btn)
            }
            gridContainer.addView(row)
        }

        // Explicit 2x2 focus wiring
        buttons[0].nextFocusRightId = ids[1]
        buttons[0].nextFocusDownId = ids[2]
        buttons[1].nextFocusLeftId = ids[0]
        buttons[1].nextFocusDownId = ids[3]
        buttons[2].nextFocusRightId = ids[3]
        buttons[2].nextFocusUpId = ids[0]
        buttons[3].nextFocusLeftId = ids[2]
        buttons[3].nextFocusUpId = ids[1]

        page.addView(gridContainer)

        val footerHint = TextView(context).apply {
            text = "Use the D-pad arrows to pick an answer, then press OK"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 15f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        page.addView(footerHint)

        contentContainer.addView(page)
        buttons[0].post { buttons[0].requestFocus() }
    }

    // -------------------------------------------------------------------------
    // D-Pad Simon Says (3 Escalating Rounds: 3, 4, 5 steps)
    // -------------------------------------------------------------------------
    private fun showSimonSays(challenge: DailyChallenge.SimonChallenge, today: LocalDate) {
        screenMode = ScreenMode.SIMON
        contentContainer.removeAllViews()
        val engine = SimonSaysEngine(challenge.rounds)
        simonEngine = engine

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(56), dp(34), dp(56), dp(34))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        page.addView(buildHeader("D-PAD SIMON SAYS", Color.parseColor("#34D399"), today))

        val statusTitle = TextView(context).apply {
            text = "Round 1 of ${engine.totalRounds} — Watch the pattern!"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            }
        }
        simonSubStatus = statusTitle
        page.addView(statusTitle)

        val dots = TextView(context).apply {
            text = formatProgressDots(0, engine.currentSequence.size)
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 22f
            letterSpacing = 0.25f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        simonDotsText = dots
        page.addView(dots)

        // Cross / Diamond Layout of 4 Directional Pads
        val padWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val upPad = createSimonPad(DpadDirection.UP, "▲\nUP")
        val leftPad = createSimonPad(DpadDirection.LEFT, "◀\nLEFT")
        val rightPad = createSimonPad(DpadDirection.RIGHT, "▶\nRIGHT")
        val downPad = createSimonPad(DpadDirection.DOWN, "▼\nDOWN")

        val centerOrb = TextView(context).apply {
            text = "WATCH"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#141E3A"),
                strokeColor = Color.parseColor("#334155"),
                strokeWidthDp = 3,
                radiusDp = 64
            )
            layoutParams = LinearLayout.LayoutParams(dp(120), dp(120)).apply {
                marginStart = dp(24)
                marginEnd = dp(24)
            }
        }
        simonCenterStatus = centerOrb

        padWrapper.addView(upPad)

        val midRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
                bottomMargin = dp(18)
            }
        }
        midRow.addView(leftPad)
        midRow.addView(centerOrb)
        midRow.addView(rightPad)
        padWrapper.addView(midRow)

        padWrapper.addView(downPad)
        page.addView(padWrapper)

        val footerHint = TextView(context).apply {
            text = "Press UP, RIGHT, DOWN, or LEFT on your Shield remote when it says GO!"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 16f
            gravity = Gravity.CENTER
        }
        page.addView(footerHint)

        simonPads = mapOf(
            DpadDirection.UP to upPad,
            DpadDirection.RIGHT to rightPad,
            DpadDirection.DOWN to downPad,
            DpadDirection.LEFT to leftPad
        )

        contentContainer.addView(page)
        handler.postDelayed({ playCurrentSimonSequence(today) }, 750L)
    }

    private fun createSimonPad(direction: DpadDirection, label: String): TextView {
        val (dimBg, stroke) = simonColors(direction, lit = false)
        return TextView(context).apply {
            text = label
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = UiHelpers.roundedBox(context, dimBg, stroke, strokeWidthDp = 3, radiusDp = 24)
            layoutParams = LinearLayout.LayoutParams(dp(160), dp(104))
        }
    }

    private fun simonColors(direction: DpadDirection, lit: Boolean): Pair<Int, Int> {
        return when (direction) {
            DpadDirection.UP -> if (lit) {
                Color.parseColor("#0284C7") to Color.parseColor("#7DD3FC")
            } else {
                Color.parseColor("#112642") to Color.parseColor("#38BDF8")
            }
            DpadDirection.RIGHT -> if (lit) {
                Color.parseColor("#059669") to Color.parseColor("#6EE7B7")
            } else {
                Color.parseColor("#103028") to Color.parseColor("#34D399")
            }
            DpadDirection.DOWN -> if (lit) {
                Color.parseColor("#D97706") to Color.parseColor("#FDE68A")
            } else {
                Color.parseColor("#362811") to Color.parseColor("#FBBF24")
            }
            DpadDirection.LEFT -> if (lit) {
                Color.parseColor("#E11D48") to Color.parseColor("#FDA4AF")
            } else {
                Color.parseColor("#3B1422") to Color.parseColor("#FB7185")
            }
        }
    }

    private fun flashSimonPad(direction: DpadDirection, durationMs: Long = 380L) {
        val pad = simonPads[direction] ?: return
        val (litBg, litStroke) = simonColors(direction, lit = true)
        val (dimBg, dimStroke) = simonColors(direction, lit = false)

        pad.background = UiHelpers.roundedBox(context, litBg, litStroke, strokeWidthDp = 5, radiusDp = 24)
        pad.animate().scaleX(1.10f).scaleY(1.10f).setDuration(90L).start()
        sounds.playDirectionTone(direction)

        handler.postDelayed({
            pad.background = UiHelpers.roundedBox(context, dimBg, dimStroke, strokeWidthDp = 3, radiusDp = 24)
            pad.animate().scaleX(1.0f).scaleY(1.0f).setDuration(120L).start()
        }, durationMs)
    }

    private fun playCurrentSimonSequence(today: LocalDate) {
        val engine = simonEngine ?: return
        val roundNum = engine.currentRoundIndex + 1
        val seq = engine.currentSequence

        simonSubStatus?.text = "Round $roundNum of ${engine.totalRounds} — Watch closely!"
        simonCenterStatus?.text = "WATCH"
        simonCenterStatus?.setTextColor(Color.parseColor("#FBBF24"))
        simonDotsText?.text = formatProgressDots(0, seq.size)

        val stepIntervalMs = 660L
        seq.forEachIndexed { idx, dir ->
            handler.postDelayed({
                if (screenMode == ScreenMode.SIMON) {
                    flashSimonPad(dir, 400L)
                }
            }, idx * stepIntervalMs)
        }

        handler.postDelayed({
            if (screenMode == ScreenMode.SIMON && engine.state == SimonState.SHOWING_SEQUENCE) {
                engine.onSequenceShown()
                simonSubStatus?.text = "Round $roundNum of ${engine.totalRounds} — Your turn!"
                simonCenterStatus?.text = "GO!"
                simonCenterStatus?.setTextColor(Color.parseColor("#34D399"))
            }
        }, seq.size * stepIntervalMs + 160L)
    }

    private fun onSimonDirectionPressed(direction: DpadDirection) {
        val engine = simonEngine ?: return
        if (engine.state != SimonState.AWAITING_INPUT) return

        val today = LocalDate.now()
        when (val result = engine.submitInput(direction)) {
            is SimonInputResult.Ignored -> Unit
            is SimonInputResult.CorrectStep -> {
                flashSimonPad(direction, 220L)
                simonDotsText?.text = formatProgressDots(engine.inputProgress, engine.currentSequence.size)
            }
            is SimonInputResult.RoundCleared -> {
                flashSimonPad(direction, 260L)
                simonDotsText?.text = formatProgressDots(engine.currentSequence.size, engine.currentSequence.size)
                simonCenterStatus?.text = "NICE!"
                simonCenterStatus?.setTextColor(Color.parseColor("#38BDF8"))
                simonSubStatus?.text = "Round ${result.completedRound} clear! Get ready for Round ${result.completedRound + 1}..."
                handler.postDelayed({ sounds.playRoundCleared() }, 180L)
                handler.postDelayed({
                    engine.advanceToNextRound()
                    playCurrentSimonSequence(today)
                }, 1150L)
            }
            is SimonInputResult.Mistake -> {
                sounds.playWrong()
                simonPads[direction]?.let { UiHelpers.shakeView(it) }
                simonCenterStatus?.text = "OOPS!"
                simonCenterStatus?.setTextColor(Color.parseColor("#FB7185"))
                simonSubStatus?.text = "Almost! Watch Round ${engine.currentRoundIndex + 1} again..."
                simonDotsText?.text = formatProgressDots(0, engine.currentSequence.size)
                handler.postDelayed({
                    engine.retryCurrentRound()
                    playCurrentSimonSequence(today)
                }, 1250L)
            }
            is SimonInputResult.GameWon -> {
                flashSimonPad(direction, 260L)
                simonDotsText?.text = formatProgressDots(engine.currentSequence.size, engine.currentSequence.size)
                simonCenterStatus?.text = "WIN! ★"
                simonCenterStatus?.setTextColor(Color.parseColor("#FBBF24"))
                sounds.playVictory()
                starfield.burstConfetti()
                handler.postDelayed({
                    onChallengeWon(
                        today = today,
                        funFact = "Awesome memory! You nailed all 3 rounds of D-pad Simon Says!"
                    )
                }, 650L)
            }
        }
    }

    private fun formatProgressDots(completed: Int, total: Int): String {
        return buildString {
            for (i in 0 until total) {
                if (i > 0) append(" ")
                append(if (i < completed) "●" else "○")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Celebration Overlay
    // -------------------------------------------------------------------------
    private fun onChallengeWon(today: LocalDate, funFact: String) {
        screenMode = ScreenMode.CELEBRATION
        handler.removeCallbacksAndMessages(null)
        contentContainer.removeAllViews()

        val updatedState = if (!isBonusMode) {
            tracker.recordUnlock(today)
        } else {
            tracker.currentState()
        }

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(72), dp(48), dp(72), dp(48))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(48), dp(40), dp(48), dp(40))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#111D38"),
                strokeColor = Color.parseColor("#34D399"),
                strokeWidthDp = 3,
                radiusDp = 28
            )
            layoutParams = LinearLayout.LayoutParams(
                dp(860),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val trophy = TextView(context).apply {
            text = if (isBonusMode) "★  BONUS QUEST COMPLETE!  ★" else "★  TV UNLOCKED FOR TODAY!  ★"
            setTextColor(Color.parseColor("#34D399"))
            textSize = 32f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        card.addView(trophy)

        val streakLine = TextView(context).apply {
            text = if (updatedState.streakDays > 0) {
                "🔥 ${updatedState.streakDays}-Day Streak  ·  ${updatedState.totalSolved} Quests Solved"
            } else {
                "Great job!"
            }
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        card.addView(streakLine)

        val factBox = TextView(context).apply {
            text = "Did you know? $funFact"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 20f
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.08f)
            setPadding(dp(24), dp(18), dp(24), dp(18))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#1A294E"),
                strokeColor = Color.parseColor("#38BDF8"),
                strokeWidthDp = 2,
                radiusDp = 18
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        }
        card.addView(factBox)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(28)
            }
        }

        val doneBtn = Button(context).apply {
            text = if (isBonusMode) "Done (OK)" else "Watch TV Now! (OK)"
            isAllCaps = false
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#070B16"))
            setPadding(dp(36), dp(16), dp(36), dp(16))
            isFocusable = true
            isFocusableInTouchMode = false
            background = UiHelpers.focusableButtonBackground(
                context,
                normalFill = Color.parseColor("#34D399"),
                focusedFill = Color.parseColor("#6EE7B7"),
                normalStroke = Color.parseColor("#10B981"),
                focusedStroke = Color.parseColor("#F8FAFC"),
                radiusDp = 16
            )
            UiHelpers.attachTvFocusScale(this, 1.05f)
            setOnClickListener { onDismiss() }
        }
        btnRow.addView(doneBtn)

        if (isBonusMode) {
            val anotherBtn = Button(context).apply {
                text = "Play Another Bonus"
                isAllCaps = false
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#F8FAFC"))
                setPadding(dp(32), dp(16), dp(32), dp(16))
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(context, radiusDp = 16)
                UiHelpers.attachTvFocusScale(this, 1.05f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(18)
                }
                setOnClickListener {
                    val nextBonus = DailyChallengeSelector.selectBonus(System.nanoTime())
                    starfield.clearConfetti()
                    showChallenge(nextBonus, LocalDate.now())
                }
            }
            btnRow.addView(anotherBtn)
        }

        card.addView(btnRow)
        page.addView(card)
        contentContainer.addView(page)
        doneBtn.post { doneBtn.requestFocus() }

        // In daily unlock mode, auto-dismiss after 7 seconds so kids can watch TV effortlessly
        if (!isBonusMode) {
            handler.postDelayed({
                if (screenMode == ScreenMode.CELEBRATION) {
                    onDismiss()
                }
            }, 7000L)
        }
    }

    // -------------------------------------------------------------------------
    // Chill Mode (Already Unlocked Today — Burn-in Safe Drifting Clock)
    // -------------------------------------------------------------------------
    private fun showChillMode(today: LocalDate) {
        screenMode = ScreenMode.CHILL
        handler.removeCallbacksAndMessages(null)
        contentContainer.removeAllViews()

        val streak = tracker.effectiveStreakOn(today)

        val wrapper = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val driftingGroup = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val clockText = TextView(context).apply {
            text = LocalTime.now().format(timeFormatter)
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 84f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        driftingGroup.addView(clockText)

        val dateText = TextView(context).apply {
            text = today.format(dateFormatter)
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 24f
            gravity = Gravity.CENTER
        }
        driftingGroup.addView(dateText)

        val unlockedPill = TextView(context).apply {
            text = "✓  TV UNLOCKED TODAY   ·   🔥 $streak-DAY STREAK"
            setTextColor(Color.parseColor("#6EE7B7"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(26), dp(12), dp(26), dp(12))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#0C2A24"),
                strokeColor = Color.parseColor("#10B981"),
                strokeWidthDp = 2,
                radiusDp = 999
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        }
        driftingGroup.addView(unlockedPill)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(34)
            }
        }

        val backToTvBtn = Button(context).apply {
            text = "Back to TV"
            isAllCaps = false
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding(dp(30), dp(14), dp(30), dp(14))
            isFocusable = true
            isFocusableInTouchMode = false
            background = UiHelpers.focusableButtonBackground(context, radiusDp = 16)
            UiHelpers.attachTvFocusScale(this, 1.05f)
            setOnClickListener { onDismiss() }
        }
        btnRow.addView(backToTvBtn)

        val bonusBtn = Button(context).apply {
            text = "★ Play a Bonus Quest"
            isAllCaps = false
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FDE68A"))
            setPadding(dp(30), dp(14), dp(30), dp(14))
            isFocusable = true
            isFocusableInTouchMode = false
            background = UiHelpers.focusableButtonBackground(
                context,
                focusedStroke = Color.parseColor("#FBBF24"),
                radiusDp = 16
            )
            UiHelpers.attachTvFocusScale(this, 1.05f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(20)
            }
            setOnClickListener {
                isBonusMode = true
                val bonus = DailyChallengeSelector.selectBonus(System.nanoTime())
                showChallenge(bonus, LocalDate.now())
            }
        }
        btnRow.addView(bonusBtn)

        driftingGroup.addView(btnRow)
        wrapper.addView(driftingGroup)
        contentContainer.addView(wrapper)

        backToTvBtn.post { backToTvBtn.requestFocus() }

        // Keep clock fresh every 15s and gently drift for burn-in safety
        val driftOffsets = listOf(
            0f to 0f,
            60f to -30f,
            -55f to 25f,
            45f to 35f,
            -60f to -25f
        )
        var driftIdx = 0
        val tickRunnable = object : Runnable {
            override fun run() {
                if (screenMode != ScreenMode.CHILL) return
                clockText.text = LocalTime.now().format(timeFormatter)
                driftIdx = (driftIdx + 1) % driftOffsets.size
                val (dx, dy) = driftOffsets[driftIdx]
                driftingGroup.animate()
                    .translationX(dx)
                    .translationY(dy)
                    .setDuration(1800L)
                    .start()
                handler.postDelayed(this, 15_000L)
            }
        }
        handler.postDelayed(tickRunnable, 15_000L)
    }

    private fun dp(value: Int): Int = UiHelpers.dp(context, value)
}
