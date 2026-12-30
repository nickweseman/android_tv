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
import com.tvquest.screensaver.audio.SoundEffects
import com.tvquest.screensaver.data.RemoteConfigStore
import com.tvquest.screensaver.data.SharedPrefsUnlockStorage
import com.tvquest.screensaver.engine.AnsweredItem
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.engine.DailyChallenge
import com.tvquest.screensaver.engine.DailyChallengeSelector
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.GonzoHuntEngine
import com.tvquest.screensaver.engine.HuntResult
import com.tvquest.screensaver.engine.MatchFlipResult
import com.tvquest.screensaver.engine.MemoryMatchEngine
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
import kotlin.concurrent.thread

class QuestController(
    private val context: Context,
    private val onDismiss: () -> Unit,
    private val forcedBonusType: ChallengeType? = null
) {

    private enum class ScreenMode {
        QUESTION,
        LOOK_BACK,
        SIMON,
        MATCH,
        HUNT,
        GONZO_MINI,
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

    /** Set while looking back at finished challenges: returns to the screen the player left. */
    private var leaveLookBack: (() -> Unit)? = null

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
                ScreenMode.LOOK_BACK -> {
                    leaveLookBack?.invoke()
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

        val miniGameArrows = miniGameHost?.onDirection.takeIf { screenMode == ScreenMode.GONZO_MINI }
        if (screenMode == ScreenMode.SIMON || miniGameArrows != null) {
            val dir = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> DpadDirection.UP
                KeyEvent.KEYCODE_DPAD_RIGHT -> DpadDirection.RIGHT
                KeyEvent.KEYCODE_DPAD_DOWN -> DpadDirection.DOWN
                KeyEvent.KEYCODE_DPAD_LEFT -> DpadDirection.LEFT
                else -> null
            }
            if (dir != null) {
                if (miniGameArrows != null) miniGameArrows(dir, event.repeatCount > 0) else onSimonDirectionPressed(dir)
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
            is DailyChallenge.MatchChallenge -> showMemoryMatch(challenge, today)
            is DailyChallenge.HuntChallenge -> showGonzoHunt(challenge.seed, today)
            is DailyChallenge.BattleChallenge -> showGonzoMiniGame { GonzoMiniGamesUi.showGonzoBattle(it, challenge.seed, today) }
            is DailyChallenge.ImpostorChallenge -> showGonzoMiniGame { GonzoMiniGamesUi.showGonzoImpostor(it, challenge.seed, today) }
            is DailyChallenge.LineupChallenge -> showGonzoMiniGame { GonzoMiniGamesUi.showGonzoLineup(it, challenge.seed, today) }
            is DailyChallenge.FlashChallenge -> showGonzoMiniGame { GonzoMiniGamesUi.showGonzoFlash(it, challenge.seed, today) }
            is DailyChallenge.ScrambleChallenge -> showGonzoMiniGame { GonzoMiniGamesUi.showGonzoScramble(it, challenge.seed, today) }
            is DailyChallenge.ZoomChallenge -> showGonzoMiniGame { GonzoArcadeUi.showGonzoZoom(it, challenge.seed, today) }
            is DailyChallenge.BopChallenge -> showGonzoMiniGame { GonzoArcadeUi.showGonzoBop(it, challenge.seed, today) }
            is DailyChallenge.ShuffleChallenge -> showGonzoMiniGame { GonzoArcadeUi.showGonzoShuffle(it, challenge.seed, today) }
            is DailyChallenge.PuzzleChallenge -> showGonzoMiniGame { GonzoArcadeUi.showGonzoPuzzle(it, challenge.seed, today) }
            is DailyChallenge.MazeChallenge -> showGonzoMiniGame { GonzoArcadeUi.showGonzoMaze(it, challenge.seed, today) }
            is DailyChallenge.CatchChallenge -> showGonzoMiniGame { GonzoPartyUi.showGonzoCatch(it, challenge.seed, today) }
            is DailyChallenge.TwinChallenge -> showGonzoMiniGame { GonzoPartyUi.showGonzoTwin(it, challenge.seed, today) }
            is DailyChallenge.CodeChallenge -> showGonzoMiniGame { GonzoPartyUi.showGonzoCode(it, challenge.seed, today) }
            is DailyChallenge.TrailChallenge -> showGonzoMiniGame { GonzoPartyUi.showGonzoTrail(it, challenge.seed, today) }
            is DailyChallenge.SpinChallenge -> showGonzoMiniGame { GonzoPartyUi.showGonzoSpin(it, challenge.seed, today) }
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
            is SessionItem.SimonGame -> showSimonSaysInternal(
                rounds = item.rounds,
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
                    session = session,
                    today = today
                )
            }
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
    // Riddle Vault & Brainy Trivia (5-Question Session, Need 4/5 to Unlock)
    // -------------------------------------------------------------------------
    private fun showMultipleChoice(
        session: QuizSessionEngine,
        question: MultipleChoiceQuestion,
        today: LocalDate,
        lookBack: LookBack? = null
    ) {
        screenMode = if (lookBack == null) ScreenMode.QUESTION else ScreenMode.LOOK_BACK
        contentContainer.removeAllViews()

        val accentColor = when (question.type) {
            ChallengeType.RIDDLE -> Color.parseColor("#38BDF8")
            ChallengeType.TRIVIA -> Color.parseColor("#A78BFA")
            ChallengeType.GONZO -> Color.parseColor("#F472B6")
            else -> Color.parseColor("#34D399")
        }
        val badgeTitle = when (question.type) {
            ChallengeType.RIDDLE -> "RIDDLE VAULT · ${question.category.uppercase(Locale.US)}"
            ChallengeType.TRIVIA -> "BRAINY TRIVIA · ${question.category.uppercase(Locale.US)}"
            ChallengeType.GONZO -> "EPIC GONZO QUEST · ${question.category.uppercase(Locale.US)}"
            ChallengeType.SIMON_SAYS -> "D-PAD SIMON SAYS"
            ChallengeType.MEMORY_MATCH -> "GONZO MATCH"
            ChallengeType.GONZO_HUNT -> "GONZO HUNT"
            ChallengeType.GONZO_BATTLE -> "GONZO BATTLE"
            ChallengeType.GONZO_IMPOSTOR -> "GONZO IMPOSTOR"
            ChallengeType.GONZO_LINEUP -> "GONZO LINEUP"
            ChallengeType.GONZO_FLASH -> "GONZO FLASH"
            ChallengeType.GONZO_SCRAMBLE -> "GONZO SCRAMBLE"
            ChallengeType.GONZO_ZOOM -> "GONZO ZOOM"
            ChallengeType.GONZO_BOP -> "GONZO BOP"
            ChallengeType.GONZO_SHUFFLE -> "GONZO SHUFFLE"
            ChallengeType.GONZO_PUZZLE -> "GONZO PUZZLE"
            ChallengeType.GONZO_MAZE -> "GONZO MAZE"
            ChallengeType.GONZO_CATCH -> "GONZO CATCH"
            ChallengeType.GONZO_TWIN -> "GONZO TWIN"
            ChallengeType.GONZO_CODE -> "GONZO CODE"
            ChallengeType.GONZO_TRAIL -> "GONZO TRAIL"
            ChallengeType.GONZO_SPIN -> "GONZO SPIN"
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

        val drawableRes = GonzoArt.drawableFor(question.imageKey)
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
            text = lookBack?.title(session) ?: formatSessionProgressSubtitle(session)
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

        // Feedback / Hint Banner (stays up until the player presses OK)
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
        // Set once an answer is in: the hint button then becomes the OK button
        var goToNext: (() -> Unit)? = null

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

        // Free hint: asking for it never costs a point
        val hintButton = smallButton("💡  Hint (free)") {
            if (answered) {
                val next = goToNext
                goToNext = null
                next?.invoke()
            } else {
                feedbackBanner.text = "💡 ${question.hint}"
                feedbackBanner.visibility = View.VISIBLE
                buttons[0].requestFocus()
            }
        }

        // Look back at earlier challenges. Nothing can be answered or played again there.
        val itemIndex = session.answeredItems.size
        val backButton = if (lookBack == null && itemIndex > 0) {
            smallButton("◀  Go back") {
                startLookBack(session, itemIndex, today) { if (answered) hintButton else buttons[0] }
            }
        } else {
            null
        }

        val footerHint = TextView(context).apply {
            text = "Pick an answer with the arrows and press OK. Stuck? Go down for a hint."
            setTextColor(Color.parseColor("#64748B"))
            textSize = 14f
            setPadding(dp(18), 0, dp(18), 0)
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
                    hintButton.visibility = View.INVISIBLE
                    backButton?.visibility = View.INVISIBLE
                    historyTracker.markSeen(question.id)
                    val outcome = session.submitAnswer(choiceIndex)

                    markAnswers(buttons, feedbackBanner, question, choiceIndex)
                    if (!outcome.isCorrect) {
                        sounds.playWrong()
                        UiHelpers.shakeView(btn)
                    } else if (outcome.sessionState == QuizSessionState.PASSED) {
                        sounds.playVictory()
                        starfield.burstConfetti()
                    } else {
                        sounds.playRoundCleared()
                    }

                    footerHint.text = "Take your time. Press OK when you're ready."
                    // Short pause so a double press on the answer can't skip the explanation
                    handler.postDelayed({
                        goToNext = {
                            handleSessionOutcome(
                                session = session,
                                outcome = outcome,
                                today = today,
                                lastFunFact = question.funFact
                            )
                        }
                        hintButton.text = if (outcome.sessionState == QuizSessionState.IN_PROGRESS) {
                            "▶  OK, next question"
                        } else {
                            "▶  OK, see how you did"
                        }
                        hintButton.visibility = View.VISIBLE
                        backButton?.visibility = View.VISIBLE
                        hintButton.requestFocus()
                    }, 600L)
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
        buttons[2].nextFocusDownId = hintButton.id
        buttons[3].nextFocusDownId = hintButton.id
        hintButton.nextFocusUpId = ids[2]
        backButton?.let {
            it.nextFocusUpId = ids[2]
            it.nextFocusRightId = hintButton.id
            hintButton.nextFocusLeftId = it.id
        }

        page.addView(gridContainer)

        if (lookBack != null) {
            markAnswers(buttons, feedbackBanner, question, lookBack.entry.pickedIndex)
            buttons.forEach { it.isFocusable = false }
            page.addView(lookBack.buttonRow)
            contentContainer.addView(page)
            lookBack.focusFirst()
            return
        }

        page.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
            backButton?.let {
                addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)))
            }
            addView(footerHint)
            addView(hintButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)))
        })

        contentContainer.addView(page)
        buttons[0].post { buttons[0].requestFocus() }
    }

    /** Colors the right answer green (and a wrong pick red) and shows the explanation. */
    private fun markAnswers(
        buttons: List<Button>,
        banner: TextView,
        question: MultipleChoiceQuestion,
        pickedIndex: Int
    ) {
        fun mark(index: Int, symbol: String, fill: String, stroke: String) {
            buttons[index].background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor(fill),
                strokeColor = Color.parseColor(stroke),
                strokeWidthDp = 4,
                radiusDp = 18
            )
            buttons[index].text = "$symbol   ${question.choices[index]}"
        }
        mark(question.correctIndex, "✓", "#065F46", "#34D399")
        if (pickedIndex == question.correctIndex) {
            banner.text = "★ Correct! ${question.funFact}"
            banner.setTextColor(Color.parseColor("#D1FAE5"))
            banner.background = UiHelpers.roundedBox(
                context,
                fillColor = Color.parseColor("#0C2A24"),
                strokeColor = Color.parseColor("#34D399"),
                strokeWidthDp = 2,
                radiusDp = 14
            )
        } else {
            mark(pickedIndex, "✗", "#4C0519", "#FB7185")
            banner.text = "Good try! The answer was: ${question.choices[question.correctIndex]}"
        }
        banner.visibility = View.VISIBLE
    }

    private fun smallButton(label: String, onClick: () -> Unit): Button = Button(context).apply {
        id = View.generateViewId()
        text = label
        isAllCaps = false
        textSize = 14f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.parseColor("#FDE68A"))
        setPadding(dp(18), dp(4), dp(18), dp(4))
        minHeight = dp(34)
        minimumHeight = dp(34)
        isFocusable = true
        isFocusableInTouchMode = false
        background = UiHelpers.focusableButtonBackground(
            context,
            focusedStroke = Color.parseColor("#FBBF24"),
            radiusDp = 12
        )
        setOnClickListener { onClick() }
    }

    // -------------------------------------------------------------------------
    // Look back at finished challenges (view only: no new answers, no replaying games)
    // -------------------------------------------------------------------------
    private class LookBack(
        val index: Int,
        val entry: AnsweredItem,
        val buttonRow: LinearLayout,
        private val firstFocus: View
    ) {
        fun title(session: QuizSessionEngine) = "Looking back at ${index + 1} of ${session.totalQuestions}"

        fun focusFirst() {
            firstFocus.post { firstFocus.requestFocus() }
        }
    }

    /**
     * Opens the challenge before [endIndex]. The current page is kept as it is and put back when
     * the player returns, so a hint or explanation that was showing is still there.
     */
    private fun startLookBack(
        session: QuizSessionEngine,
        endIndex: Int,
        today: LocalDate,
        focusOnReturn: () -> View
    ) {
        val page = contentContainer.getChildAt(0) ?: return
        leaveLookBack = {
            leaveLookBack = null
            screenMode = ScreenMode.QUESTION
            contentContainer.removeAllViews()
            contentContainer.addView(page)
            focusOnReturn().let { view -> view.post { view.requestFocus() } }
        }
        showLookBack(session, endIndex - 1, endIndex, today, goingBack = true)
    }

    private fun showLookBack(
        session: QuizSessionEngine,
        index: Int,
        endIndex: Int,
        today: LocalDate,
        goingBack: Boolean
    ) {
        val entry = session.answeredItems[index]
        val previous = if (index > 0) {
            smallButton("◀  Go back") { showLookBack(session, index - 1, endIndex, today, goingBack = true) }
        } else {
            null
        }
        val isLast = index + 1 >= endIndex
        val next = smallButton(if (isLast) "▶  Return to where you were" else "▶  Next") {
            if (isLast) {
                leaveLookBack?.invoke()
            } else {
                showLookBack(session, index + 1, endIndex, today, goingBack = false)
            }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
            previous?.let { addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34))) }
            addView(next, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
                marginStart = dp(18)
            })
        }
        val lookBack = LookBack(index, entry, row, firstFocus = if (goingBack && previous != null) previous else next)
        when (val item = entry.item) {
            is SessionItem.QuizQuestion -> showMultipleChoice(session, item.question, today, lookBack)
            is SessionItem.SimonGame -> showSimonLookBack(session, item, today, lookBack)
        }
    }

    private fun showSimonLookBack(
        session: QuizSessionEngine,
        game: SessionItem.SimonGame,
        today: LocalDate,
        lookBack: LookBack
    ) {
        screenMode = ScreenMode.LOOK_BACK
        contentContainer.removeAllViews()
        val accent = Color.parseColor("#34D399")
        fun line(value: String, size: Float, color: Int) = TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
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
        page.addView(buildHeader("D-PAD SIMON SAYS", accent, today))
        page.addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(line(lookBack.title(session), 14f, accent))
            val mark = if (lookBack.entry.isCorrect) "✓" else "✗"
            addView(
                line(
                    "$mark  You cleared ${lookBack.entry.roundsCleared} of ${game.rounds.size} rounds",
                    28f,
                    Color.parseColor("#F8FAFC")
                )
            )
            game.rounds.forEachIndexed { i, round ->
                val arrows = round.joinToString("  ") {
                    when (it) {
                        DpadDirection.UP -> "▲"
                        DpadDirection.RIGHT -> "▶"
                        DpadDirection.DOWN -> "▼"
                        DpadDirection.LEFT -> "◀"
                    }
                }
                addView(line("Round ${i + 1}:   $arrows", 22f, Color.parseColor("#FDE68A")))
            }
        })
        page.addView(lookBack.buttonRow)
        contentContainer.addView(page)
        lookBack.focusFirst()
    }

    private fun showQuizRetryScreen(
        type: ChallengeType,
        correctCount: Int,
        totalQuestions: Int,
        requiredCorrect: Int,
        session: QuizSessionEngine,
        today: LocalDate
    ) {
        screenMode = ScreenMode.QUESTION
        contentContainer.removeAllViews()
        val hadSimon = session.hasSimonItems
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
        card.addView(
            smallButton("◀  Look back at your answers") {
                startLookBack(session, session.totalQuestions, today) { retryBtn }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(38)).apply { topMargin = dp(16) }
        )

        page.addView(card)
        contentContainer.addView(page)
        retryBtn.post { retryBtn.requestFocus() }
    }

    // -------------------------------------------------------------------------
    // D-Pad Simon Says (always 3 rounds, standalone or as one challenge inside a quiz session)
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
            text = "Round 1 of ${engine.totalRounds} — Watch the pattern!"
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

        simonSubStatus?.text = "Round $roundNum of ${engine.totalRounds} — Watch all ${seq.size} steps!"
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
                simonDotsText?.text = formatProgressDots(0, engine.currentSequence.size)
                val session = activeQuizSession
                if (session != null) {
                    val missedRound = engine.currentRoundIndex + 1
                    if (missedRound < engine.totalRounds) {
                        simonSubStatus?.text = "Missed Round $missedRound! Get ready for Round ${missedRound + 1}..."
                        handler.postDelayed({
                            if (engine.skipMissedRound()) playCurrentSimonSequence(today)
                        }, 1350L)
                    } else {
                        finishSessionSimonGame(session, engine, today)
                    }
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
                    finishSessionSimonGame(session, engine, today)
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

    /** Scores a finished 3-round game as one session challenge, then moves the session on. */
    private fun finishSessionSimonGame(session: QuizSessionEngine, engine: SimonSaysEngine, today: LocalDate) {
        val cleared = engine.roundsCleared
        val outcome = session.submitSimonResult(cleared)
        val passed = outcome.isCorrect
        val won = outcome.sessionState == QuizSessionState.PASSED
        val score = "You cleared $cleared of ${engine.totalRounds} rounds"
        simonSubStatus?.text = if (passed) {
            "$score — point earned!"
        } else {
            "$score — you need ${QuizSessionEngine.SIMON_ROUNDS_TO_PASS} for the point."
        }
        if (passed) {
            simonCenterStatus?.text = if (won) "WIN! ★" else "NICE! ★"
            simonCenterStatus?.setTextColor(Color.parseColor("#FBBF24"))
        }
        if (won) {
            sounds.playVictory()
            starfield.burstConfetti()
        } else if (passed) {
            handler.postDelayed({ sounds.playRoundCleared() }, 180L)
        }
        handler.postDelayed({
            handleSessionOutcome(
                session = session,
                outcome = outcome,
                today = today,
                lastFunFact = "$score of D-pad Simon Says!"
            )
        }, 1700L)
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
    // Gonzo Match (find every Gonzo pair before running out of misses)
    // -------------------------------------------------------------------------
    private fun showMemoryMatch(challenge: DailyChallenge.MatchChallenge, today: LocalDate) {
        screenMode = ScreenMode.MATCH
        activeQuizSession = null
        contentContainer.removeAllViews()
        val engine = MemoryMatchEngine(MemoryMatchEngine.dealCards(challenge.seed, challenge.pairs))
        val columns = MemoryMatchEngine.columnsFor(engine.totalPairs)
        val accent = Color.parseColor("#F472B6")

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(48), dp(22), dp(48), dp(18))
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        page.addView(buildHeader("GONZO MATCH", accent, today))

        val status = TextView(context).apply {
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }
        page.addView(status)
        fun showScore(prefix: String) {
            status.text = "$prefix   ·   Pairs ${engine.pairsFound}/${engine.totalPairs}" +
                "   ·   Misses left: ${engine.maxMisses - engine.misses}"
        }
        showScore("Find all the matching Gonzos!")

        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val cardSize = dp(if (engine.totalPairs == 4) 150 else if (columns > 7) 96 else 112)
        val faces = mutableListOf<ImageView>()
        val backs = mutableListOf<TextView>()
        fun refreshCards() {
            for (i in engine.cards.indices) {
                val up = engine.isFaceUp(i)
                faces[i].visibility = if (up) View.VISIBLE else View.INVISIBLE
                backs[i].visibility = if (up) View.INVISIBLE else View.VISIBLE
            }
        }

        var firstCardView: View? = null
        for (rowCards in engine.cards.indices.chunked(columns)) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
            }
            for (index in rowCards) {
                val face = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    visibility = View.INVISIBLE
                }
                val back = TextView(context).apply {
                    text = "★"
                    textSize = 34f
                    setTextColor(Color.parseColor("#F472B6"))
                    gravity = Gravity.CENTER
                }
                faces.add(face)
                backs.add(back)
                val card = FrameLayout(context).apply {
                    setPadding(dp(5), dp(5), dp(5), dp(5))
                    isFocusable = true
                    isClickable = true
                    background = UiHelpers.focusableButtonBackground(context, focusedStroke = Color.WHITE, radiusDp = 14)
                    UiHelpers.attachTvFocusScale(this, 1.06f)
                    addView(back)
                    addView(face)
                    setOnClickListener {
                        val result = engine.flip(index)
                        if (result is MatchFlipResult.Ignored) return@setOnClickListener
                        refreshCards()
                        when (result) {
                            is MatchFlipResult.Pair -> {
                                if (result.won) {
                                    showScore("You found them all!")
                                    sounds.playVictory()
                                    starfield.burstConfetti()
                                    handler.postDelayed({
                                        onChallengeWon(
                                            today = today,
                                            funFact = "You matched all ${engine.totalPairs} pairs with ${engine.misses} ${if (engine.misses == 1) "miss" else "misses"}!"
                                        )
                                    }, 1100L)
                                } else {
                                    showScore("It's a match!")
                                    sounds.playRoundCleared()
                                }
                            }
                            is MatchFlipResult.Miss -> {
                                showScore(if (result.lost) "Out of misses! Here comes a fresh board..." else "Not a match!")
                                sounds.playWrong()
                                handler.postDelayed({
                                    if (result.lost) {
                                        showMemoryMatch(challenge.copy(seed = System.nanoTime()), today)
                                    } else {
                                        engine.hideMiss()
                                        refreshCards()
                                    }
                                }, if (result.lost) 2000L else 1000L)
                            }
                            else -> sounds.playDirectionTone(DpadDirection.UP)
                        }
                    }
                }
                if (firstCardView == null) firstCardView = card
                row.addView(card, LinearLayout.LayoutParams(cardSize, cardSize).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            grid.addView(row)
        }
        page.addView(grid)
        page.addView(TextView(context).apply {
            text = "Move with the arrows and press OK to flip a card"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            gravity = Gravity.CENTER
        })

        contentContainer.addView(page)
        firstCardView?.let { view -> view.post { view.requestFocus() } }

        thread(name = "memory-match-art") {
            for ((key, indices) in engine.cards.indices.groupBy { engine.cards[it] }) {
                val bitmap = GonzoArt.decodeTile(context.resources, key)
                handler.post { indices.forEach { faces[it].setImageBitmap(bitmap) } }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Gonzo Hunt (every Gonzo is on screen: find the named ones)
    // -------------------------------------------------------------------------
    private fun showGonzoHunt(seed: Long, today: LocalDate) {
        screenMode = ScreenMode.HUNT
        activeQuizSession = null
        contentContainer.removeAllViews()
        val game = GonzoHuntEngine.deal(seed)

        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(48), dp(22), dp(48), dp(18))
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        page.addView(buildHeader("GONZO HUNT", Color.parseColor("#F472B6"), today))

        val title = TextView(context).apply {
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val status = TextView(context).apply {
            setTextColor(Color.parseColor("#F472B6"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        page.addView(title)
        page.addView(status)
        fun say(message: String) {
            title.text = if (game.isOver) message else "Find ${game.target.name}!"
            status.text = (if (game.isOver) "" else "$message   ·   ") +
                "Found ${game.found}/${game.targets.size}   ·   " +
                "Misses left: ${GonzoHuntEngine.MAX_MISSES - game.misses}"
        }
        say("Move with the arrows and press OK on the right picture")

        // 8 x 4 tiles of 90dp fit under the header on a 960x540dp screen
        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val faces = game.board.map { ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }
        val tiles = faces.mapIndexed { index, face ->
            FrameLayout(context).apply {
                setPadding(dp(4), dp(4), dp(4), dp(4))
                isFocusable = true
                isClickable = true
                background = UiHelpers.focusableButtonBackground(context, focusedStroke = Color.WHITE, radiusDp = 14)
                UiHelpers.attachTvFocusScale(this, 1.08f)
                addView(face)
                setOnClickListener {
                    val name = game.board[index].name
                    when (game.pick(index)) {
                        HuntResult.IGNORED -> Unit
                        HuntResult.FOUND, HuntResult.WON -> {
                            face.alpha = 0.35f
                            background = UiHelpers.focusableButtonBackground(
                                context,
                                normalFill = Color.parseColor("#065F46"),
                                normalStroke = Color.parseColor("#34D399"),
                                focusedFill = Color.parseColor("#065F46"),
                                focusedStroke = Color.WHITE,
                                radiusDp = 14
                            )
                            if (game.isOver) {
                                say("You found them all!")
                                sounds.playVictory()
                                starfield.burstConfetti()
                                handler.postDelayed({
                                    onChallengeWon(
                                        today = today,
                                        funFact = "You found ${game.found} Gonzos with ${game.misses} ${if (game.misses == 1) "miss" else "misses"}!"
                                    )
                                }, 1100L)
                            } else {
                                say("Yes, that's $name!")
                                sounds.playRoundCleared()
                            }
                        }
                        HuntResult.MISS -> {
                            say("Oops, that's $name.")
                            sounds.playWrong()
                            UiHelpers.shakeView(this)
                        }
                        HuntResult.LOST -> {
                            say("Out of misses! Here comes a fresh hunt...")
                            sounds.playWrong()
                            handler.postDelayed({ showGonzoHunt(System.nanoTime(), today) }, 2000L)
                        }
                    }
                }
            }
        }
        for (rowTiles in tiles.chunked(8)) {
            grid.addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                rowTiles.forEach { tile ->
                    addView(tile, LinearLayout.LayoutParams(dp(84), dp(84)).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
                }
            })
        }
        page.addView(grid)
        contentContainer.addView(page)
        tiles.first().let { it.post { it.requestFocus() } }

        thread(name = "gonzo-hunt-art") {
            game.board.forEachIndexed { index, gonzo ->
                val bitmap = GonzoArt.decodeTile(context.resources, gonzo.imageKey)
                handler.post { faces[index].setImageBitmap(bitmap) }
            }
        }
    }

    private var miniGameHost: GonzoMiniGameHost? = null

    private fun showGonzoMiniGame(render: (GonzoMiniGameHost) -> Unit) {
        screenMode = ScreenMode.GONZO_MINI
        activeQuizSession = null
        val host = GonzoMiniGameHost(
            context = context,
            contentContainer = contentContainer,
            starfield = starfield,
            sounds = sounds,
            handler = handler,
            isDestroyed = { destroyed },
            buildHeader = { badge, color, d -> buildHeader(badge, color, d) },
            onWin = { d, fact -> onChallengeWon(d, fact) }
        )
        miniGameHost = host
        render(host)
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
