package com.tvquest.screensaver.ui

import android.content.Context
import android.graphics.BitmapFactory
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tvquest.screensaver.R
import com.tvquest.screensaver.audio.SoundEffects
import com.tvquest.screensaver.data.RemoteConfigStore
import com.tvquest.screensaver.data.SharedPrefsUnlockStorage
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.engine.DailyChallenge
import com.tvquest.screensaver.engine.DailyChallengeSelector
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.MultipleChoiceQuestion
import com.tvquest.screensaver.engine.QuestConfig
import com.tvquest.screensaver.engine.QuestionHistoryTracker
import com.tvquest.screensaver.engine.QuizAnswerOutcome
import com.tvquest.screensaver.engine.QuizSessionEngine
import com.tvquest.screensaver.engine.QuizSessionState
import com.tvquest.screensaver.engine.SessionItem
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
    private val historyTracker = QuestionHistoryTracker(storage)
    private val remoteStore = RemoteConfigStore(context)
    private val sounds = SoundEffects { storage.isSoundEnabled }
    private val handler = Handler(Looper.getMainLooper())
    private var activeConfig: QuestConfig = remoteStore.loadCached()
    private var activeQuizSession: QuizSessionEngine? = null
    private var activeSessionBaseType: ChallengeType = ChallengeType.RIDDLE
    private var destroyed = false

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
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        sounds.release()
    }

    private fun startInitialScreen() {
        handler.removeCallbacksAndMessages(null)
        starfield.clearConfetti()
        val today = LocalDate.now()
        activeConfig = remoteStore.loadCached()
        remoteStore.applyPendingOverride(activeConfig, today, tracker)

        if (forcedBonusType != null) {
            isBonusMode = true
            val bonus = DailyChallengeSelector.selectBonus(System.nanoTime(), forcedBonusType, activeConfig)
            showChallenge(bonus, today)
            return
        }

        renderDailyState(today)

        // Sync fresh parent config & overrides in background without blocking screensaver startup
        remoteStore.syncAsync(storage) { result ->
            if (destroyed || !result.ok) return@syncAsync
            val latestToday = LocalDate.now()
            val prevChallenge = DailyChallengeSelector.selectForDate(latestToday, activeConfig)
            val newChallenge = DailyChallengeSelector.selectForDate(latestToday, result.config)
            activeConfig = result.config
            val overrideChanged = remoteStore.applyPendingOverride(activeConfig, latestToday, tracker)
            if (overrideChanged || (screenMode != ScreenMode.CELEBRATION && !isBonusMode && prevChallenge != newChallenge)) {
                renderDailyState(latestToday)
            }
        }
    }

    private fun renderDailyState(today: LocalDate) {
        handler.removeCallbacksAndMessages(null)
        starfield.clearConfetti()
        activeQuizSession = null
        if (tracker.isUnlockedOn(today)) {
            isBonusMode = false
            showChillMode(today)
        } else {
            isBonusMode = false
            val daily = DailyChallengeSelector.selectForDate(today, activeConfig)
            showChallenge(daily, today)
        }
    }

    private fun showChallenge(challenge: DailyChallenge, today: LocalDate) {
        when (challenge) {
            is DailyChallenge.RiddleChallenge -> startQuizSession(
                type = ChallengeType.RIDDLE,
                pinnedFirst = if (activeConfig.activeOverrideFor(today)?.forceQuestionId?.isNotEmpty() == true) {
                    challenge.question
                } else {
                    null
                },
                today = today
            )
            is DailyChallenge.TriviaChallenge -> startQuizSession(
                type = ChallengeType.TRIVIA,
                pinnedFirst = if (activeConfig.activeOverrideFor(today)?.forceQuestionId?.isNotEmpty() == true) {
                    challenge.question
                } else {
                    null
                },
                today = today
            )
            is DailyChallenge.SimonChallenge -> showSimonSays(challenge, today)
            is DailyChallenge.GonzoChallenge -> startQuizSession(
                type = ChallengeType.GONZO,
                pinnedFirst = if (activeConfig.activeOverrideFor(today)?.forceQuestionId?.isNotEmpty() == true) {
                    challenge.question
                } else {
                    null
                },
                today = today
            )
        }
    }

    private fun startQuizSession(
        type: ChallengeType,
        pinnedFirst: MultipleChoiceQuestion?,
        today: LocalDate
    ) {
        activeSessionBaseType = type
        val pool = DailyChallengeSelector.activePoolFor(type, activeConfig)
        val count = if (type == ChallengeType.GONZO) {
            minOf(6, pool.size.coerceAtLeast(1))
        } else {
            activeConfig.questionsPerSession.coerceIn(1, pool.size.coerceAtLeast(1))
        }
        val required = if (type == ChallengeType.GONZO) {
            minOf(4, count)
        } else {
            activeConfig.requiredCorrect.coerceIn(1, count)
        }
        val allowSimonMix = (type == ChallengeType.RIDDLE || type == ChallengeType.TRIVIA) &&
            activeConfig.simonEnabled
        val seed = System.nanoTime()
        val items = if (allowSimonMix) {
            QuizSessionEngine.buildMixedSessionItems(
                totalCount = count,
                simonEnabled = true,
                simonRoundLengths = activeConfig.simonRoundLengths,
                seed = seed,
                hasPinnedFirst = pinnedFirst != null
            ) { quizCount ->
                historyTracker.pickUnseenBatch(
                    pool = pool,
                    count = quizCount,
                    seed = seed xor 0x517CC1B727220A95L,
                    pinnedFirst = pinnedFirst
                )
            }
        } else {
            historyTracker.pickUnseenBatch(
                pool = pool,
                count = count,
                seed = seed,
                pinnedFirst = pinnedFirst
            ).map { SessionItem.QuizQuestion(it) }
        }
        val session = QuizSessionEngine.fromItems(items = items, requiredCorrect = required)
        activeQuizSession = session
        showCurrentSessionItem(session, today)
    }

    private fun showCurrentSessionItem(session: QuizSessionEngine, today: LocalDate) {
        when (val item = session.currentItem) {
            is SessionItem.QuizQuestion -> showMultipleChoice(session, item.question, today)
            is SessionItem.SimonRound -> showSimonSaysInternal(
                rounds = listOf(item.sequence),
                today = today,
                session = session
            )
        }
    }

    private fun formatSessionProgressSubtitle(session: QuizSessionEngine): String {
        val progressSymbols = buildString {
            for (i in 0 until session.totalQuestions) {
                if (i > 0) append(" ")
                append(
                    when {
                        i < session.answeredResults.size -> if (session.answeredResults[i]) "✓" else "✗"
                        i == session.currentIndex -> "●"
                        else -> "○"
                    }
                )
            }
        }
        val label = if (session.hasSimonItems) "Challenge" else "Question"
        return "$label ${session.currentIndex + 1} of ${session.totalQuestions}   ·   " +
            "Score: ${session.correctCount}/${session.totalQuestions} (Need ${session.requiredCorrect})   ·   $progressSymbols"
    }

    private fun handleSessionOutcome(
        session: QuizSessionEngine,
        outcome: QuizAnswerOutcome,
        today: LocalDate,
        lastFunFact: String
    ) {
        when (outcome.sessionState) {
            QuizSessionState.IN_PROGRESS -> showCurrentSessionItem(session, today)
            QuizSessionState.PASSED -> {
                activeQuizSession = null
                onChallengeWon(
                    today = today,
                    funFact = "You scored ${outcome.correctCount} out of ${outcome.totalQuestions}! $lastFunFact"
                )
            }
            QuizSessionState.FAILED_RETRY -> {
                activeQuizSession = null
                showQuizRetryScreen(
                    type = activeSessionBaseType,
                    correctCount = outcome.correctCount,
                    totalQuestions = outcome.totalQuestions,
                    requiredCorrect = outcome.requiredCorrect,
                    hadSimon = session.hasSimonItems,
                    today = today
                )
            }
        }
    }

    private fun resolveGonzoDrawable(imageKey: String): Int? = when (imageKey) {
        // Angel Gonzos
        "gonzo_super" -> R.drawable.gonzo_super
        "gonzo_omega" -> R.drawable.gonzo_omega
        // Mythic Gonzos
        "gonzo_crimson" -> R.drawable.gonzo_crimson
        "gonzo_minecraft" -> R.drawable.gonzo_minecraft
        "gonzo_pensal" -> R.drawable.gonzo_pensal
        // Legendary Gonzos
        "gonzo_origami" -> R.drawable.gonzo_origami
        "gonzo_gorilla" -> R.drawable.gonzo_gorilla
        "gonzo_no" -> R.drawable.gonzo_no
        // Epic Gonzos
        "gonzo_gunzo" -> R.drawable.gonzo_gunzo
        "gonzo_balls" -> R.drawable.gonzo_balls
        "gonzo_butt" -> R.drawable.gonzo_butt
        "gonzo_lazy" -> R.drawable.gonzo_lazy
        "gonzo_gaming" -> R.drawable.gonzo_gaming
        "gonzo_mrbeast" -> R.drawable.gonzo_mrbeast
        "gonzo_67" -> R.drawable.gonzo_67
        // Rare Gonzos
        "gonzo_muscular" -> R.drawable.gonzo_muscular
        "gonzo_chef" -> R.drawable.gonzo_chef
        "gonzo_snacking" -> R.drawable.gonzo_snacking
        "gonzo_og" -> R.drawable.gonzo_og
        "gonzo_og_gonzo" -> R.drawable.gonzo_og_gonzo
        // Common Gonzos
        "gonzo_basic" -> R.drawable.gonzo_basic
        "gonzo_baby" -> R.drawable.gonzo_baby
        "gonzo_rocky" -> R.drawable.gonzo_rocky
        "gonzo_evil" -> R.drawable.gonzo_evil
        "gonzo_oznog" -> R.drawable.gonzo_oznog
        // Origonzo Gonzos
        "gonzo_origonzo" -> R.drawable.gonzo_origonzo
        // Fixed Pizza Gonzo (including existing custom KV image key)
        "gonzo_pizza", "gen_mxxvxh2g0a76dc" -> R.drawable.gonzo_pizza
        else -> null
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
    // Riddle Vault & Brainy Trivia (5-Question Session, Need 4/5 to Unlock)
    // -------------------------------------------------------------------------
    private fun showMultipleChoice(
        session: QuizSessionEngine,
        question: MultipleChoiceQuestion,
        today: LocalDate
    ) {
        screenMode = ScreenMode.QUESTION
        contentContainer.removeAllViews()

        val accentColor = when (question.type) {
            ChallengeType.RIDDLE -> Color.parseColor("#38BDF8")
            ChallengeType.TRIVIA -> Color.parseColor("#A78BFA")
            ChallengeType.GONZO -> Color.parseColor("#F472B6")
            ChallengeType.SIMON_SAYS -> Color.parseColor("#34D399")
        }
        val badgeTitle = when (question.type) {
            ChallengeType.RIDDLE -> "RIDDLE VAULT · ${question.category.uppercase(Locale.US)}"
            ChallengeType.TRIVIA -> "BRAINY TRIVIA · ${question.category.uppercase(Locale.US)}"
            ChallengeType.GONZO -> "EPIC GONZO QUEST · ${question.category.uppercase(Locale.US)}"
            ChallengeType.SIMON_SAYS -> "D-PAD SIMON SAYS"
        }

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(48), dp(22), dp(48), dp(18))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        page.addView(buildHeader(badgeTitle, accentColor, today))

        val drawableRes = resolveGonzoDrawable(question.imageKey)
        val cachedBitmap = if (drawableRes == null && question.imageKey.startsWith("gen_")) {
            remoteStore.cachedGonzoImageFile(question.imageKey)?.let { file ->
                try {
                    BitmapFactory.decodeFile(file.absolutePath)
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
        val hasArt = drawableRes != null || cachedBitmap != null

        // Prompt Card (with side-by-side cartoon art when imageKey is present)
        val promptCard = LinearLayout(context).apply {
            orientation = if (hasArt) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(12))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#131D38"),
                strokeColor = if (question.type == ChallengeType.GONZO) Color.parseColor("#F472B6") else Color.parseColor("#2A3E70"),
                strokeWidthDp = 2,
                radiusDp = 20
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val subtitle = TextView(context).apply {
            text = formatSessionProgressSubtitle(session)
            setTextColor(accentColor)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = if (hasArt) Gravity.START else Gravity.CENTER
        }

        val promptText = TextView(context).apply {
            text = question.prompt
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = if (hasArt) 28f else 23f
            setTypeface(null, Typeface.BOLD)
            gravity = if (hasArt) Gravity.START else Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1.04f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }

        if (hasArt) {
            val imgFrame = FrameLayout(context).apply {
                setPadding(dp(3), dp(3), dp(3), dp(3))
                background = UiHelpers.roundedBox(
                    context,
                    fillColor = Color.parseColor("#0B1226"),
                    strokeColor = Color.parseColor("#FBBF24"),
                    strokeWidthDp = 3,
                    radiusDp = 18
                )
                layoutParams = LinearLayout.LayoutParams(dp(156), dp(156)).apply {
                    marginEnd = dp(24)
                }
            }
            val artView = ImageView(context).apply {
                if (drawableRes != null) {
                    setImageResource(drawableRes)
                } else if (cachedBitmap != null) {
                    setImageBitmap(cachedBitmap)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            imgFrame.addView(artView)
            promptCard.addView(imgFrame)

            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(subtitle)
            textCol.addView(promptText)
            promptCard.addView(textCol)
        } else {
            promptCard.addView(subtitle)
            promptCard.addView(promptText)
        }
        page.addView(promptCard)

        // Feedback / Hint Banner (shown briefly after answering)
        val feedbackBanner = TextView(context).apply {
            text = ""
            setTextColor(Color.parseColor("#FEF3C7"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#2D2410"),
                strokeColor = Color.parseColor("#F59E0B"),
                strokeWidthDp = 2,
                radiusDp = 14
            )
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        page.addView(feedbackBanner)

        // 2x2 Grid of Answer Tiles
        val letters = listOf("A", "B", "C", "D")
        val buttons = mutableListOf<Button>()
        val ids = List(4) { View.generateViewId() }
        var answered = false

        val gridContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = dp(12)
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
                    if (rowIdx == 1) topMargin = dp(12)
                }
            }
            for (colIdx in 0..1) {
                val choiceIndex = rowIdx * 2 + colIdx
                val btn = Button(context).apply {
                    id = ids[choiceIndex]
                    text = "${letters[choiceIndex]}.   ${question.choices[choiceIndex]}"
                    isAllCaps = false
                    textSize = 19f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#F8FAFC"))
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    setPadding(dp(22), dp(12), dp(20), dp(12))
                    minHeight = dp(64)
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
                        if (colIdx == 1) marginStart = dp(16)
                    }
                    UiHelpers.attachTvFocusScale(this, 1.03f)
                }

                btn.setOnClickListener {
                    if (answered || !btn.isEnabled) return@setOnClickListener
                    answered = true
                    historyTracker.markSeen(question.id)
                    val outcome = session.submitAnswer(choiceIndex)

                    if (outcome.isCorrect) {
                        btn.background = UiHelpers.roundedBox(
                            context,
                            fillColor = Color.parseColor("#065F46"),
                            strokeColor = Color.parseColor("#34D399"),
                            strokeWidthDp = 4,
                            radiusDp = 18
                        )
                        btn.text = "✓   ${question.choices[choiceIndex]}"
                        feedbackBanner.text = "★ Correct! ${question.funFact}"
                        feedbackBanner.setTextColor(Color.parseColor("#D1FAE5"))
                        feedbackBanner.background = UiHelpers.roundedBox(
                            context,
                            fillColor = Color.parseColor("#0C2A24"),
                            strokeColor = Color.parseColor("#34D399"),
                            strokeWidthDp = 2,
                            radiusDp = 14
                        )
                        feedbackBanner.visibility = View.VISIBLE
                        if (outcome.sessionState == QuizSessionState.PASSED) {
                            sounds.playVictory()
                            starfield.burstConfetti()
                        } else {
                            sounds.playRoundCleared()
                        }
                    } else {
                        sounds.playWrong()
                        UiHelpers.shakeView(btn)
                        btn.background = UiHelpers.roundedBox(
                            context,
                            fillColor = Color.parseColor("#4C0519"),
                            strokeColor = Color.parseColor("#FB7185"),
                            strokeWidthDp = 4,
                            radiusDp = 18
                        )
                        btn.text = "✗   ${question.choices[choiceIndex]}"
                        val rightBtn = buttons[outcome.correctIndex]
                        rightBtn.background = UiHelpers.roundedBox(
                            context,
                            fillColor = Color.parseColor("#065F46"),
                            strokeColor = Color.parseColor("#34D399"),
                            strokeWidthDp = 4,
                            radiusDp = 18
                        )
                        rightBtn.text = "✓   ${question.choices[outcome.correctIndex]}"
                        feedbackBanner.text = "Good try! The answer was: ${question.choices[outcome.correctIndex]}"
                        feedbackBanner.visibility = View.VISIBLE
                    }

                    val delayMs = if (outcome.isCorrect) 1150L else 1700L
                    handler.postDelayed({
                        handleSessionOutcome(
                            session = session,
                            outcome = outcome,
                            today = today,
                            lastFunFact = question.funFact
                        )
                    }, delayMs)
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
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        page.addView(footerHint)

        contentContainer.addView(page)
        buttons[0].post { buttons[0].requestFocus() }
    }

    private fun showQuizRetryScreen(
        type: ChallengeType,
        correctCount: Int,
        totalQuestions: Int,
        requiredCorrect: Int,
        hadSimon: Boolean,
        today: LocalDate
    ) {
        screenMode = ScreenMode.QUESTION
        contentContainer.removeAllViews()
        val unitLabel = if (hadSimon) "challenges" else "questions"
        val unitTitle = if (hadSimon) "Challenges" else "Questions"

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(72), dp(36), dp(72), dp(36))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(44), dp(34), dp(44), dp(34))
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#131D38"),
                strokeColor = Color.parseColor("#F59E0B"),
                strokeWidthDp = 3,
                radiusDp = 24
            )
            layoutParams = LinearLayout.LayoutParams(
                dp(780),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        card.addView(TextView(context).apply {
            text = "SO CLOSE!  YOU GOT $correctCount OF $totalQuestions"
            setTextColor(Color.parseColor("#FBBF24"))
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        })

        card.addView(TextView(context).apply {
            text = "You need at least $requiredCorrect out of $totalQuestions right to unlock TV for today. Ready for $totalQuestions brand-new $unitLabel?"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 20f
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.08f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
            }
        })

        val retryBtn = Button(context).apply {
            text = "▶  Try $totalQuestions Fresh $unitTitle! (OK)"
            isAllCaps = false
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#070B16"))
            setPadding(dp(34), dp(14), dp(34), dp(14))
            isFocusable = true
            isFocusableInTouchMode = false
            background = UiHelpers.focusableButtonBackground(
                context,
                normalFill = Color.parseColor("#38BDF8"),
                focusedFill = Color.parseColor("#7DD3FC"),
                normalStroke = Color.parseColor("#0284C7"),
                focusedStroke = Color.parseColor("#F8FAFC"),
                radiusDp = 16
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(26)
            }
            UiHelpers.attachTvFocusScale(this, 1.05f)
            setOnClickListener {
                startQuizSession(type = type, pinnedFirst = null, today = today)
            }
        }
        card.addView(retryBtn)

        page.addView(card)
        contentContainer.addView(page)
        retryBtn.post { retryBtn.requestFocus() }
    }

    // -------------------------------------------------------------------------
    // D-Pad Simon Says (Standalone 3-round or Mixed 1-round inside Quiz Session)
    // -------------------------------------------------------------------------
    private fun showSimonSays(challenge: DailyChallenge.SimonChallenge, today: LocalDate) {
        activeQuizSession = null
        showSimonSaysInternal(rounds = challenge.rounds, today = today, session = null)
    }

    private fun showSimonSaysInternal(
        rounds: List<List<DpadDirection>>,
        today: LocalDate,
        session: QuizSessionEngine?
    ) {
        screenMode = ScreenMode.SIMON
        contentContainer.removeAllViews()
        val engine = SimonSaysEngine(rounds)
        simonEngine = engine

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(48), dp(22), dp(48), dp(18))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        page.addView(buildHeader("D-PAD SIMON SAYS", Color.parseColor("#34D399"), today))

        if (session != null) {
            val sessionProgress = TextView(context).apply {
                text = formatSessionProgressSubtitle(session)
                setTextColor(Color.parseColor("#34D399"))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(6)
                }
            }
            page.addView(sessionProgress)
        }

        val statusTitle = TextView(context).apply {
            text = if (session != null) {
                "Watch the ${engine.currentSequence.size}-step pattern!"
            } else {
                "Round 1 of ${engine.totalRounds} — Watch the pattern!"
            }
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = if (session != null) dp(4) else dp(10)
            }
        }
        simonSubStatus = statusTitle
        page.addView(statusTitle)

        val dots = TextView(context).apply {
            text = formatProgressDots(0, engine.currentSequence.size)
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 20f
            letterSpacing = 0.25f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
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
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#141E3A"),
                strokeColor = Color.parseColor("#334155"),
                strokeWidthDp = 3,
                radiusDp = 52
            )
            layoutParams = LinearLayout.LayoutParams(dp(100), dp(100)).apply {
                marginStart = dp(20)
                marginEnd = dp(20)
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
                topMargin = dp(12)
                bottomMargin = dp(12)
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
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = UiHelpers.roundedBox(context, dimBg, stroke, strokeWidthDp = 3, radiusDp = 20)
            layoutParams = LinearLayout.LayoutParams(dp(144), dp(84))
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

        val isMixedSession = activeQuizSession != null
        simonSubStatus?.text = if (isMixedSession) {
            "Watch the ${seq.size}-step pattern closely!"
        } else {
            "Round $roundNum of ${engine.totalRounds} — Watch closely!"
        }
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
                simonSubStatus?.text = if (isMixedSession) {
                    "Your turn — repeat the ${seq.size} arrows!"
                } else {
                    "Round $roundNum of ${engine.totalRounds} — Your turn!"
                }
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
                simonDotsText?.text = formatProgressDots(0, engine.currentSequence.size)
                val session = activeQuizSession
                if (session != null) {
                    val outcome = session.submitSimonResult(passed = false)
                    simonSubStatus?.text = if (outcome.sessionState == QuizSessionState.IN_PROGRESS) {
                        "Nice try! Next challenge coming up..."
                    } else {
                        "Nice try! Checking your final score..."
                    }
                    handler.postDelayed({
                        handleSessionOutcome(
                            session = session,
                            outcome = outcome,
                            today = today,
                            lastFunFact = "Great effort on the D-pad Simon Says challenge!"
                        )
                    }, 1350L)
                } else {
                    simonSubStatus?.text = "Almost! Watch Round ${engine.currentRoundIndex + 1} again..."
                    handler.postDelayed({
                        engine.retryCurrentRound()
                        playCurrentSimonSequence(today)
                    }, 1250L)
                }
            }
            is SimonInputResult.GameWon -> {
                flashSimonPad(direction, 260L)
                simonDotsText?.text = formatProgressDots(engine.currentSequence.size, engine.currentSequence.size)
                val session = activeQuizSession
                if (session != null) {
                    val outcome = session.submitSimonResult(passed = true)
                    simonCenterStatus?.text = if (outcome.sessionState == QuizSessionState.PASSED) "WIN! ★" else "NICE! ★"
                    simonCenterStatus?.setTextColor(Color.parseColor("#FBBF24"))
                    simonSubStatus?.text = "Awesome memory! You nailed that Simon Says round!"
                    if (outcome.sessionState == QuizSessionState.PASSED) {
                        sounds.playVictory()
                        starfield.burstConfetti()
                    } else {
                        handler.postDelayed({ sounds.playRoundCleared() }, 180L)
                    }
                    handler.postDelayed({
                        handleSessionOutcome(
                            session = session,
                            outcome = outcome,
                            today = today,
                            lastFunFact = "Awesome memory! You crushed the D-pad Simon Says round!"
                        )
                    }, 1050L)
                } else {
                    simonCenterStatus?.text = "WIN! ★"
                    simonCenterStatus?.setTextColor(Color.parseColor("#FBBF24"))
                    sounds.playVictory()
                    starfield.burstConfetti()
                    handler.postDelayed({
                        onChallengeWon(
                            today = today,
                            funFact = "Awesome memory! You nailed all ${engine.totalRounds} rounds of D-pad Simon Says!"
                        )
                    }, 650L)
                }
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
                    val nextBonus = DailyChallengeSelector.selectBonus(System.nanoTime(), config = activeConfig)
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
                val bonus = DailyChallengeSelector.selectBonus(System.nanoTime(), config = activeConfig)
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
