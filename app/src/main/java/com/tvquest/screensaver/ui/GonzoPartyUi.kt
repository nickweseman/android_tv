package com.tvquest.screensaver.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tvquest.screensaver.engine.CatchEventKind
import com.tvquest.screensaver.engine.CodeSubmitResult
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.FallingGonzo
import com.tvquest.screensaver.engine.GonzoCatchEngine
import com.tvquest.screensaver.engine.GonzoCodeEngine
import com.tvquest.screensaver.engine.GonzoRoster
import com.tvquest.screensaver.engine.GonzoSpinEngine
import com.tvquest.screensaver.engine.GonzoTrailEngine
import com.tvquest.screensaver.engine.GonzoTwinEngine
import com.tvquest.screensaver.engine.RoundPickResult
import com.tvquest.screensaver.engine.SpinStopResult
import com.tvquest.screensaver.engine.TrailBridge
import com.tvquest.screensaver.engine.TrailMoveResult
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.banner
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.pluralMiss
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.setBanner
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.text
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlin.math.min

/** TV-first (960x540dp, D-pad + OK) UIs for Gonzo Catch, Twin, Code, Trail and Spin. */
object GonzoPartyUi {

    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private val GREEN = Color.parseColor("#34D399")
    private val CYAN = Color.parseColor("#38BDF8")
    private val PURPLE = Color.parseColor("#A78BFA")
    private val GOLD = Color.parseColor("#FBBF24")
    private val PINK = Color.parseColor("#F472B6")
    private val RED = Color.parseColor("#FB7185")
    private val PANEL = Color.parseColor("#121B35")
    private val PANEL_LINE = Color.parseColor("#2A3E70")
    private val RIGHT_FILL = Color.parseColor("#065F46")
    private val WRONG_FILL = Color.parseColor("#4C0519")

    // =========================================================================
    // 11. Gonzo Catch — Slide across 5 lanes to catch Gonzos, dodge Evil Gonzo
    // =========================================================================
    fun showGonzoCatch(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoCatchEngine(seed)
        host.contentContainer.removeAllViews()
        val page = host.newPage()
        page.addView(host.buildHeader("GONZO CATCH", GREEN, today))
        val status = text(host, "", 15f, "#34D399")
        page.addView(status)

        val board = CatchBoardView(host.context)
        page.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = host.dp(6) })
        val feedback = banner(host, "Use ◀ and ▶ to catch friendly Gonzos! Dodge Evil Gonzo!")
        page.addView(feedback)

        fun refresh() {
            board.catcherLane = game.catcherLane
            board.items = game.items
            board.invalidate()
            status.text = "Caught ${game.catches}/${GonzoCatchEngine.TARGET_CATCHES}   ·   Misses left: ${GonzoCatchEngine.MAX_MISSES - game.misses}"
        }

        // Preload all Gonzo bitmaps on a background thread so nothing drops blank
        thread(name = "gonzo-catch-art") {
            val loaded = mutableMapOf<String, Bitmap>()
            for (g in GonzoRoster.withArt) {
                if (host.isDestroyed()) return@thread
                val bmp = GonzoArt.decodeTile(host.context.resources, g.imageKey, 4) ?: continue
                loaded[g.imageKey] = bmp
            }
            host.handler.post {
                if (!host.isDestroyed()) {
                    board.artMap = loaded
                    board.invalidate()
                }
            }
        }

        host.onDirection = { dir, _ ->
            if (game.move(dir)) {
                board.catcherLane = game.catcherLane
                board.invalidate()
            }
        }

        fun scheduleTick() {
            host.handler.postDelayed({
                if (host.isDestroyed() || game.isOver) return@postDelayed
                val tick = game.step()
                refresh()
                for (ev in tick.events) {
                    when (ev.kind) {
                        CatchEventKind.CAUGHT -> {
                            host.sounds.playDirectionTone(DpadDirection.UP)
                            setBanner(host, feedback, "★ Caught ${ev.item.gonzo.name}!", good = true)
                        }
                        CatchEventKind.DODGED -> {
                            host.sounds.playDirectionTone(DpadDirection.RIGHT)
                            setBanner(host, feedback, "★ Nice dodge! Evil Gonzo missed you.", good = true)
                        }
                        CatchEventKind.DROPPED -> {
                            host.sounds.playWrong()
                            UiHelpers.shakeView(board)
                            setBanner(host, feedback, "Missed ${ev.item.gonzo.name}! Slide over fast!", good = false)
                        }
                        CatchEventKind.TRAPPED -> {
                            host.sounds.playWrong()
                            UiHelpers.shakeView(board)
                            setBanner(host, feedback, "Uh-oh! You caught Evil Gonzo! Dodge him!", good = false)
                        }
                        CatchEventKind.WON -> {
                            setBanner(host, feedback, "★ Awesome catch!", good = true)
                            win(host, today, "Quick hands! You caught ${game.catches} Gonzos with ${game.misses} ${pluralMiss(game.misses)}!")
                            return@postDelayed
                        }
                        CatchEventKind.LOST -> {
                            host.sounds.playWrong()
                            host.onDirection = null
                            setBanner(host, feedback, "Out of misses! Here comes a fresh drop...", good = false)
                            host.handler.postDelayed({ showGonzoCatch(host, System.nanoTime(), today) }, 2200L)
                            return@postDelayed
                        }
                    }
                }
                if (!game.isOver) scheduleTick()
            }, game.tickMs)
        }

        host.contentContainer.addView(page)
        refresh()
        host.handler.postDelayed({ if (!host.isDestroyed()) scheduleTick() }, 1000L)
    }

    private class CatchBoardView(context: Context) : View(context) {
        var catcherLane = GonzoCatchEngine.LANES / 2
        var items: List<FallingGonzo> = emptyList()
        var artMap: Map<String, Bitmap> = emptyMap()

        private val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18254A")
            style = Paint.Style.STROKE
            strokeWidth = UiHelpers.dp(context, 2).toFloat()
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val trapStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED
            style = Paint.Style.STROKE
            strokeWidth = UiHelpers.dp(context, 4).toFloat()
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#061224")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val lanes = GonzoCatchEngine.LANES
            val rows = GonzoCatchEngine.CATCH_ROW + 1
            val cellW = min((width - 24f) / lanes, ((height - 16f) / rows) * 1.3f)
            val cellH = (height - 16f) / rows
            val totalW = cellW * lanes
            val startX = (width - totalW) / 2f
            val startY = 8f

            fillPaint.color = Color.parseColor("#0B1226")
            box.set(startX, startY, startX + totalW, startY + cellH * rows)
            canvas.drawRoundRect(box, 20f, 20f, fillPaint)

            // Lane dividers
            for (l in 1 until lanes) {
                val lx = startX + l * cellW
                canvas.drawLine(lx, startY + 8f, lx, startY + cellH * rows - 8f, lanePaint)
            }

            // Falling Gonzos
            val picSize = min(cellW, cellH) * 0.80f
            for (item in items) {
                val cx = startX + (item.lane + 0.5f) * cellW
                val cy = startY + (item.row + 0.5f) * cellH
                box.set(cx - picSize / 2f, cy - picSize / 2f, cx + picSize / 2f, cy + picSize / 2f)
                fillPaint.color = if (item.isTrap) WRONG_FILL else PANEL
                canvas.drawRoundRect(box, 14f, 14f, fillPaint)
                val bmp = artMap[item.gonzo.imageKey]
                if (bmp != null) canvas.drawBitmap(bmp, null, box, fillPaint)
                if (item.isTrap) canvas.drawRoundRect(box, 14f, 14f, trapStroke)
            }

            // Catcher basket in bottom row
            val trayY = startY + GonzoCatchEngine.CATCH_ROW * cellH
            val trayPad = cellW * 0.08f
            box.set(
                startX + catcherLane * cellW + trayPad,
                trayY + cellH * 0.14f,
                startX + (catcherLane + 1) * cellW - trayPad,
                trayY + cellH * 0.88f
            )
            fillPaint.color = GREEN
            canvas.drawRoundRect(box, 16f, 16f, fillPaint)
            textPaint.textSize = cellH * 0.36f
            canvas.drawText("🧺 CATCH", box.centerX(), box.centerY() + textPaint.textSize * 0.35f, textPaint)
        }
    }

    // =========================================================================
    // 12. Gonzo Twin — Spot the 1 Gonzo that appears on BOTH boards
    // =========================================================================
    fun showGonzoTwin(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoTwinEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO TWIN", CYAN, today))
            val status = text(
                host,
                "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${game.maxMisses - game.misses}",
                15f,
                "#38BDF8"
            )
            page.addView(status)
            val feedback = banner(host, "Find the 1 Gonzo that appears on BOTH boards! Pick on the right board.")

            val row = fillRow(host)
            val artQueue = mutableListOf<Pair<ImageView, String>>()
            val tileSize = if (round.left.size <= 6) host.dp(86) else host.dp(74)
            val cols = 3

            val leftTiles = mutableListOf<FrameLayout>()
            val leftCard = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
                background = UiHelpers.roundedBox(host.context, PANEL, PANEL_LINE, 2, 20)
                addView(text(host, "BOARD A", 13f, "#94A3B8"))
            }
            for (chunk in round.left.chunked(cols)) {
                val r = LinearLayout(host.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                for (g in chunk) {
                    val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                    artQueue.add(img to g.imageKey)
                    val cell = FrameLayout(host.context).apply {
                        setPadding(host.dp(3), host.dp(3), host.dp(3), host.dp(3))
                        background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), PANEL_LINE, 2, 12)
                        addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
                    }
                    leftTiles.add(cell)
                    r.addView(cell, LinearLayout.LayoutParams(tileSize, tileSize).apply {
                        setMargins(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                    })
                }
                leftCard.addView(r)
            }

            val rightTiles = mutableListOf<FrameLayout>()
            val rightCard = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                clipChildren = false
                setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
                background = UiHelpers.roundedBox(host.context, PANEL, CYAN, 3, 20)
                addView(text(host, "BOARD B — PICK THE TWIN ▶", 13f, "#38BDF8"))
            }
            var firstTile: View? = null
            round.right.chunked(cols).forEachIndexed { rowIdx, chunk ->
                val r = LinearLayout(host.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    clipChildren = false
                }
                chunk.forEachIndexed { colIdx, g ->
                    val idx = rowIdx * cols + colIdx
                    val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                    artQueue.add(img to g.imageKey)
                    val cell = FrameLayout(host.context).apply {
                        setPadding(host.dp(3), host.dp(3), host.dp(3), host.dp(3))
                        isFocusable = true
                        isClickable = true
                        background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = CYAN, radiusDp = 12)
                        UiHelpers.attachTvFocusScale(this, 1.08f)
                        addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
                        setOnClickListener {
                            val res = game.pickRight(idx)
                            if (res == RoundPickResult.IGNORED) return@setOnClickListener
                            status.text = "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${game.maxMisses - game.misses}"
                            val right = res == RoundPickResult.FOUND || res == RoundPickResult.WON
                            background = resultBox(host, right, 12)
                            when (res) {
                                RoundPickResult.FOUND -> {
                                    leftTiles[round.leftTwinIndex].background = resultBox(host, true, 12)
                                    host.sounds.playRoundCleared()
                                    setBanner(host, feedback, "★ Twin spotted: ${round.twin.name}!", good = true)
                                    host.handler.postDelayed({ if (game.advance()) renderRound() }, 1500L)
                                }
                                RoundPickResult.WON -> {
                                    leftTiles[round.leftTwinIndex].background = resultBox(host, true, 12)
                                    setBanner(host, feedback, "★ Twin spotted: ${round.twin.name}!", good = true)
                                    win(host, today, "Eagle eyes! You spotted all ${game.roundsCleared} Gonzo twins with ${game.misses} ${pluralMiss(game.misses)}!")
                                }
                                RoundPickResult.LOST -> {
                                    leftTiles[round.leftTwinIndex].background = resultBox(host, true, 12)
                                    rightTiles[round.rightTwinIndex].background = resultBox(host, true, 12)
                                    host.sounds.playWrong()
                                    setBanner(host, feedback, "Out of misses! The twin was ${round.twin.name}. Fresh boards coming...", good = false)
                                    host.handler.postDelayed({ showGonzoTwin(host, System.nanoTime(), today) }, 2200L)
                                }
                                else -> {
                                    host.sounds.playWrong()
                                    UiHelpers.shakeView(this)
                                    alpha = 0.35f
                                    setBanner(host, feedback, "Not ${g.name} — look closely at Board A!", good = false)
                                }
                            }
                        }
                    }
                    if (firstTile == null) firstTile = cell
                    rightTiles.add(cell)
                    r.addView(cell, LinearLayout.LayoutParams(tileSize, tileSize).apply {
                        setMargins(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                    })
                }
                rightCard.addView(r)
            }

            row.addView(leftCard, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = host.dp(24) })
            row.addView(rightCard, LinearLayout.LayoutParams(WRAP, WRAP))
            page.addView(row)
            page.addView(feedback)

            host.contentContainer.addView(page)
            host.loadTiles(artQueue, "gonzo-twin-art")
            firstTile?.post { firstTile?.requestFocus() }
        }

        renderRound()
    }

    // =========================================================================
    // 13. Gonzo Code — Mastermind deduction with 3-Gonzo secret lineup
    // =========================================================================
    fun showGonzoCode(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoCodeEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO CODE", PURPLE, today))
            val status = text(host, "", 15f, "#A78BFA")
            page.addView(status)
            val feedback = banner(host, "Pick 3 Gonzos for your guess, then press Check Code! 🟢 right spot · 🟡 wrong spot")

            val artCache = mutableMapOf<String, Bitmap>()
            val mainRow = fillRow(host)

            // Left pane: current guess slots + suspect picker + action buttons
            val leftCol = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                clipChildren = false
            }

            val draftSlotViews = mutableListOf<ImageView>()
            val draftSlotFrames = mutableListOf<FrameLayout>()
            val draftRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (slot in 0 until GonzoCodeEngine.CODE_LENGTH) {
                val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                val label = TextView(host.context).apply {
                    text = "#${slot + 1}"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#64748B"))
                    gravity = Gravity.CENTER
                }
                val frame = FrameLayout(host.context).apply {
                    setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), PURPLE, 3, 14)
                    addView(label, FrameLayout.LayoutParams(MATCH, MATCH))
                    addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
                }
                draftSlotViews.add(img)
                draftSlotFrames.add(frame)
                draftRow.addView(frame, LinearLayout.LayoutParams(host.dp(74), host.dp(74)).apply {
                    setMargins(host.dp(6), 0, host.dp(6), 0)
                })
            }
            leftCol.addView(text(host, "YOUR GUESS", 13f, "#94A3B8"))
            leftCol.addView(draftRow, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = host.dp(4) })

            val suspectRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
            }
            val suspectButtons = mutableListOf<FrameLayout>()
            val suspectImgs = mutableListOf<Pair<ImageView, String>>()

            val checkBtn = Button(host.context).apply {
                text = "✓ Check Code"
                isAllCaps = false
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#F8FAFC"))
                setPadding(host.dp(16), host.dp(6), host.dp(16), host.dp(6))
                minHeight = 0
                minimumHeight = 0
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GREEN, radiusDp = 12)
            }
            val undoBtn = Button(host.context).apply {
                text = "⌫ Undo"
                isAllCaps = false
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(6))
                minHeight = 0
                minimumHeight = 0
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = CYAN, radiusDp = 12)
            }
            val peekBtn = hintButton(host, "💡 Peek Spot #1 (free)")

            // Right pane: guess history
            val historyBox = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10))
                background = UiHelpers.roundedBox(host.context, PANEL, PANEL_LINE, 2, 18)
            }

            fun refresh() {
                status.text = "Code ${game.roundIndex + 1}/${game.rounds.size}   ·   Guesses left: ${game.guessesLeft}/${GonzoCodeEngine.MAX_GUESSES}"
                val draft = game.draft
                for (slot in 0 until GonzoCodeEngine.CODE_LENGTH) {
                    val poolIdx = draft.getOrNull(slot)
                    val iv = draftSlotViews[slot]
                    if (poolIdx != null) {
                        iv.setImageBitmap(artCache[round.pool[poolIdx].imageKey])
                        iv.visibility = View.VISIBLE
                    } else {
                        iv.setImageBitmap(null)
                        iv.visibility = View.INVISIBLE
                    }
                    val revealed = game.revealedPoolIndex(slot)
                    draftSlotFrames[slot].background = UiHelpers.roundedBox(
                        host.context,
                        Color.parseColor("#0B1226"),
                        if (revealed != null) GOLD else if (poolIdx != null) GREEN else PURPLE,
                        3,
                        14
                    )
                }
                suspectButtons.forEachIndexed { idx, btn ->
                    val chosen = idx in draft
                    btn.alpha = if (chosen) 0.35f else 1f
                }
                checkBtn.alpha = if (game.canSubmit) 1f else 0.45f
                undoBtn.alpha = if (draft.isNotEmpty() && !game.roundResolved) 1f else 0.45f
                peekBtn.alpha = if (game.canPeek()) 1f else 0.35f

                // Rebuild history list
                historyBox.removeAllViews()
                historyBox.addView(text(host, "CLUES (${game.history.size}/${GonzoCodeEngine.MAX_GUESSES})", 13f, "#94A3B8"))
                if (game.history.isEmpty()) {
                    historyBox.addView(TextView(host.context).apply {
                        text = "Your guesses and clues appear here."
                        textSize = 13f
                        setTextColor(Color.parseColor("#64748B"))
                        setPadding(0, host.dp(12), 0, 0)
                    })
                } else {
                    for (g in game.history) {
                        val r = LinearLayout(host.context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(0, host.dp(4), 0, host.dp(4))
                        }
                        for (pIdx in g.picks) {
                            val mini = ImageView(host.context).apply {
                                scaleType = ImageView.ScaleType.CENTER_CROP
                                setImageBitmap(artCache[round.pool[pIdx].imageKey])
                            }
                            r.addView(mini, LinearLayout.LayoutParams(host.dp(36), host.dp(36)).apply { marginEnd = host.dp(5) })
                        }
                        val pegs = buildString {
                            repeat(g.exact) { append("🟢") }
                            repeat(g.misplaced) { append("🟡") }
                            repeat(g.misses) { append("⚫") }
                        }
                        r.addView(TextView(host.context).apply {
                            text = "  $pegs"
                            textSize = 16f
                            setTextColor(Color.parseColor("#F8FAFC"))
                        })
                        historyBox.addView(r)
                    }
                }
            }

            round.pool.forEachIndexed { idx, g ->
                val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                suspectImgs.add(img to g.imageKey)
                val tile = FrameLayout(host.context).apply {
                    setPadding(host.dp(3), host.dp(3), host.dp(3), host.dp(3))
                    isFocusable = true
                    isClickable = true
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = PURPLE, radiusDp = 12)
                    UiHelpers.attachTvFocusScale(this, 1.08f)
                    addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
                    setOnClickListener {
                        if (game.pickSuspect(idx)) {
                            host.sounds.playDirectionTone(DpadDirection.UP)
                            refresh()
                            if (game.canSubmit) checkBtn.requestFocus()
                        }
                    }
                }
                suspectButtons.add(tile)
                val s = if (round.pool.size <= 5) host.dp(72) else host.dp(64)
                suspectRow.addView(tile, LinearLayout.LayoutParams(s, s).apply {
                    setMargins(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                })
            }

            undoBtn.setOnClickListener {
                if (game.undo()) {
                    host.sounds.playDirectionTone(DpadDirection.LEFT)
                    refresh()
                }
            }
            peekBtn.setOnClickListener {
                val hint = game.peekHint()
                if (hint != null) {
                    host.sounds.playDirectionTone(DpadDirection.RIGHT)
                    val (slot, poolIdx) = hint
                    setBanner(host, feedback, "💡 Secret Spot #${slot + 1} is ${round.pool[poolIdx].name}!", good = true)
                    refresh()
                }
            }
            checkBtn.setOnClickListener {
                val res = game.submit()
                if (res == CodeSubmitResult.IGNORED) return@setOnClickListener
                refresh()
                when (res) {
                    CodeSubmitResult.CLUE -> {
                        val last = game.history.last()
                        host.sounds.playDirectionTone(DpadDirection.DOWN)
                        setBanner(host, feedback, "Clue: ${last.exact} exact 🟢 · ${last.misplaced} right Gonzo, wrong spot 🟡", good = false)
                        suspectButtons.firstOrNull()?.requestFocus()
                    }
                    CodeSubmitResult.CRACKED -> {
                        host.sounds.playRoundCleared()
                        setBanner(host, feedback, "★ Code cracked! Ready for a harder code...", good = true)
                        host.handler.postDelayed({ if (game.advance()) renderRound() }, 1600L)
                    }
                    CodeSubmitResult.WON -> {
                        setBanner(host, feedback, "★ Code cracked!", good = true)
                        win(host, today, "Master detective! You cracked all ${game.rounds.size} secret Gonzo codes!")
                    }
                    CodeSubmitResult.LOST -> {
                        host.sounds.playWrong()
                        val ans = round.secret.joinToString(" · ") { round.pool[it].name }
                        setBanner(host, feedback, "Out of guesses! Secret was: $ans. Fresh code coming...", good = false)
                        host.handler.postDelayed({ showGonzoCode(host, System.nanoTime(), today) }, 2600L)
                    }
                    CodeSubmitResult.IGNORED -> Unit
                }
            }

            leftCol.addView(text(host, "PICK 3 SUSPECTS", 13f, "#94A3B8").apply { setPadding(0, host.dp(12), 0, host.dp(2)) })
            leftCol.addView(suspectRow)
            val actionRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                addView(checkBtn, LinearLayout.LayoutParams(WRAP, host.dp(38)).apply { marginEnd = host.dp(8) })
                addView(undoBtn, LinearLayout.LayoutParams(WRAP, host.dp(38)).apply { marginEnd = host.dp(8) })
                addView(peekBtn, LinearLayout.LayoutParams(WRAP, host.dp(38)))
            }
            leftCol.addView(actionRow, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = host.dp(12) })

            mainRow.addView(leftCol, LinearLayout.LayoutParams(0, WRAP, 1.35f).apply { marginEnd = host.dp(18) })
            mainRow.addView(historyBox, LinearLayout.LayoutParams(0, MATCH, 0.9f))
            page.addView(mainRow)
            page.addView(feedback)

            host.contentContainer.addView(page)
            thread(name = "gonzo-code-art") {
                for ((iv, key) in suspectImgs) {
                    if (host.isDestroyed()) return@thread
                    val bmp = GonzoArt.decodeTile(host.context.resources, key, 4) ?: continue
                    artCache[key] = bmp
                    host.handler.post {
                        if (!host.isDestroyed()) {
                            iv.setImageBitmap(bmp)
                            refresh()
                        }
                    }
                }
            }
            refresh()
            suspectButtons.firstOrNull()?.post { suspectButtons.firstOrNull()?.requestFocus() }
        }

        renderRound()
    }

    // =========================================================================
    // 14. Gonzo Trail — Remember the glowing path and walk to the pizza
    // =========================================================================
    fun showGonzoTrail(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoTrailEngine.deal(seed)

        fun renderBridge() {
            host.contentContainer.removeAllViews()
            host.onDirection = null
            val bridge = game.current
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO TRAIL", GOLD, today))
            val status = text(host, "", 15f, "#FBBF24")
            page.addView(status)

            val board = TrailBoardView(host.context, bridge)
            page.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = host.dp(6) })
            val feedback = banner(host, "Watch the glowing safe path to the pizza!")
            page.addView(feedback)

            val actionBtn = hintButton(host, "⚡  I'm Ready!")
            page.addView(actionBtn, LinearLayout.LayoutParams(WRAP, host.dp(38)).apply { topMargin = host.dp(8) })

            fun refresh() {
                board.position = game.position
                board.visited = game.visited
                board.invalidate()
                status.text = "Bridge ${game.bridgeIndex + 1}/${game.bridges.size}   ·   Misses left: ${GonzoTrailEngine.MAX_MISSES - game.misses}"
            }

            fun beginWalking() {
                if (!game.watching) return
                game.startWalking()
                board.showPath = false
                board.invalidate()
                actionBtn.text = "💡  Press OK to Peek Path (free)"
                setBanner(host, feedback, "Walk ${bridge.hero.name} along the safe path with the arrows!", good = false)
                host.onDirection = { dir, held ->
                    if (!held) {
                        when (game.move(dir)) {
                            TrailMoveResult.IGNORED -> Unit
                            TrailMoveResult.SAFE -> {
                                host.sounds.playDirectionTone(dir)
                                refresh()
                            }
                            TrailMoveResult.WRONG -> {
                                host.sounds.playWrong()
                                UiHelpers.shakeView(board)
                                refresh()
                                board.showPath = true
                                board.invalidate()
                                setBanner(host, feedback, "Oops! Off the trail — look closely!", good = false)
                                host.handler.postDelayed({
                                    if (!host.isDestroyed() && !game.watching) {
                                        board.showPath = false
                                        board.invalidate()
                                    }
                                }, 1100L)
                            }
                            TrailMoveResult.CLEARED -> {
                                host.onDirection = null
                                board.showPath = true
                                refresh()
                                host.sounds.playRoundCleared()
                                setBanner(host, feedback, "★ Safe crossing! Next bridge coming...", good = true)
                                host.handler.postDelayed({ if (game.advance()) renderBridge() }, 1500L)
                            }
                            TrailMoveResult.WON -> {
                                host.onDirection = null
                                board.showPath = true
                                refresh()
                                setBanner(host, feedback, "★ You crossed every bridge to the pizza!", good = true)
                                win(host, today, "Great memory! You crossed all ${game.bridges.size} Gonzo trails with ${game.misses} ${pluralMiss(game.misses)}!")
                            }
                            TrailMoveResult.LOST -> {
                                host.onDirection = null
                                board.showPath = true
                                refresh()
                                host.sounds.playWrong()
                                setBanner(host, feedback, "Out of misses! Fresh trail coming...", good = false)
                                host.handler.postDelayed({ showGonzoTrail(host, System.nanoTime(), today) }, 2200L)
                            }
                        }
                    }
                }
            }

            actionBtn.setOnClickListener {
                if (game.watching) {
                    beginWalking()
                } else if (!game.isOver && !game.isBridgeCleared) {
                    board.showPath = true
                    board.invalidate()
                    host.handler.postDelayed({
                        if (!host.isDestroyed() && !game.isBridgeCleared) {
                            board.showPath = false
                            board.invalidate()
                        }
                    }, 1200L)
                }
            }

            host.contentContainer.addView(page)
            board.showPath = true
            refresh()
            actionBtn.post { actionBtn.requestFocus() }
            loadArt(host, bridge.hero.imageKey, 4) { board.heroArt = it; board.invalidate() }
            loadArt(host, GonzoTrailEngine.GOAL_KEY, 4) { board.goalArt = it; board.invalidate() }
            host.handler.postDelayed({ if (!host.isDestroyed() && game.watching) beginWalking() }, bridge.previewMs)
        }

        renderBridge()
    }

    private class TrailBoardView(context: Context, private val bridge: TrailBridge) : View(context) {
        var position = bridge.start
        var visited: Set<Int> = setOf(bridge.start)
        var showPath = true
        var heroArt: Bitmap? = null
        var goalArt: Bitmap? = null

        private val pathSet = bridge.path.toSet()
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = UiHelpers.dp(context, 3).toFloat()
        }
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val gap = UiHelpers.dp(context, 8).toFloat()
            val cell = min(
                (width - gap * (bridge.cols + 1)) / bridge.cols,
                (height - gap * (bridge.rows + 1)) / bridge.rows
            )
            val totalW = cell * bridge.cols + gap * (bridge.cols - 1)
            val totalH = cell * bridge.rows + gap * (bridge.rows - 1)
            val startX = (width - totalW) / 2f
            val startY = (height - totalH) / 2f

            for (i in 0 until bridge.cols * bridge.rows) {
                val x = startX + (i % bridge.cols) * (cell + gap)
                val y = startY + (i / bridge.cols) * (cell + gap)
                box.set(x, y, x + cell, y + cell)
                val isVisited = i in visited
                val isSafeVisible = showPath && i in pathSet
                fill.color = when {
                    isVisited -> RIGHT_FILL
                    isSafeVisible -> Color.parseColor("#78350F")
                    else -> PANEL
                }
                stroke.color = when {
                    i == position -> GOLD
                    isVisited -> GREEN
                    isSafeVisible -> GOLD
                    else -> PANEL_LINE
                }
                canvas.drawRoundRect(box, 14f, 14f, fill)
                canvas.drawRoundRect(box, 14f, 14f, stroke)

                val inset = cell * 0.12f
                box.set(x + inset, y + inset, x + cell - inset, y + cell - inset)
                if (i == bridge.goal && goalArt != null) {
                    canvas.drawBitmap(goalArt!!, null, box, fill)
                }
                if (i == position && heroArt != null) {
                    canvas.drawBitmap(heroArt!!, null, box, fill)
                }
            }
        }
    }

    // =========================================================================
    // 15. Gonzo Spin — Stop the spotlight ring right on the target Gonzo
    // =========================================================================
    fun showGonzoSpin(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoSpinEngine(seed)

        // Clockwise ring positions around a 3x3 grid (center [1,1] is the Target)
        val ringCoords = listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2, 1 to 2, 0 to 2, 0 to 1)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO SPIN", PINK, today))
            val status = text(host, "", 15f, "#F472B6")
            page.addView(status)
            val feedback = banner(host, "Press OK right when the gold light lands on ${game.target.name}!")

            val tileFrames = arrayOfNulls<FrameLayout>(GonzoSpinEngine.RING_SIZE)
            val artQueue = mutableListOf<Pair<ImageView, String>>()
            val tileSize = host.dp(92)

            val grid = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            for (r in 0..2) {
                val row = LinearLayout(host.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                for (c in 0..2) {
                    if (r == 1 && c == 1) {
                        val targetImg = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                        artQueue.add(targetImg to game.target.imageKey)
                        val center = LinearLayout(host.context).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                            background = UiHelpers.roundedBox(host.context, Color.parseColor("#2A1238"), PINK, 3, 14)
                            addView(TextView(host.context).apply {
                                text = "🎯 TARGET"
                                textSize = 11f
                                setTypeface(null, Typeface.BOLD)
                                setTextColor(PINK)
                                gravity = Gravity.CENTER
                            })
                            addView(targetImg, LinearLayout.LayoutParams(host.dp(62), host.dp(62)))
                        }
                        row.addView(center, LinearLayout.LayoutParams(tileSize, tileSize).apply {
                            setMargins(host.dp(6), host.dp(5), host.dp(6), host.dp(5))
                        })
                    } else {
                        val ringIdx = ringCoords.indexOf(c to r)
                        val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                        artQueue.add(img to game.ring[ringIdx].imageKey)
                        val frame = FrameLayout(host.context).apply {
                            setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4))
                            addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
                        }
                        tileFrames[ringIdx] = frame
                        row.addView(frame, LinearLayout.LayoutParams(tileSize, tileSize).apply {
                            setMargins(host.dp(6), host.dp(5), host.dp(6), host.dp(5))
                        })
                    }
                }
                grid.addView(row)
            }

            fun refreshRing(resultHighlight: Boolean? = null) {
                status.text = "Hits ${game.hits}/${GonzoSpinEngine.TARGET_HITS}   ·   Misses left: ${GonzoSpinEngine.MAX_MISSES - game.misses}"
                for (i in 0 until GonzoSpinEngine.RING_SIZE) {
                    val frame = tileFrames[i] ?: continue
                    val active = i == game.cursor
                    frame.background = when {
                        active && resultHighlight == true -> resultBox(host, true, 14)
                        active && resultHighlight == false -> resultBox(host, false, 14)
                        active -> UiHelpers.roundedBox(host.context, Color.parseColor("#422006"), GOLD, 5, 14)
                        else -> UiHelpers.roundedBox(host.context, PANEL, PANEL_LINE, 2, 14)
                    }
                    frame.scaleX = if (active) 1.09f else 1f
                    frame.scaleY = if (active) 1.09f else 1f
                }
            }

            fun tickLoop() {
                host.handler.postDelayed({
                    if (host.isDestroyed() || game.isOver || game.paused) return@postDelayed
                    game.tick()
                    refreshRing()
                    tickLoop()
                }, game.stepMs)
            }

            val stopBtn = Button(host.context).apply {
                text = "🎯  STOP!"
                isAllCaps = false
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#F8FAFC"))
                setPadding(host.dp(34), host.dp(6), host.dp(34), host.dp(6))
                minHeight = 0
                minimumHeight = 0
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 16)
                setOnClickListener {
                    val res = game.stop()
                    if (res == SpinStopResult.IGNORED) return@setOnClickListener
                    val good = res == SpinStopResult.HIT || res == SpinStopResult.WON
                    refreshRing(good)
                    when (res) {
                        SpinStopResult.HIT -> {
                            host.sounds.playRoundCleared()
                            setBanner(host, feedback, "★ Bullseye! Caught ${game.target.name}!", good = true)
                            host.handler.postDelayed({ if (game.nextRound()) renderRound() }, 1000L)
                        }
                        SpinStopResult.WON -> {
                            setBanner(host, feedback, "★ Bullseye! Caught ${game.target.name}!", good = true)
                            win(host, today, "Perfect timing! You hit ${game.hits} Gonzo targets with ${game.misses} ${pluralMiss(game.misses)}!")
                        }
                        SpinStopResult.MISS -> {
                            host.sounds.playWrong()
                            val hitName = game.ring[game.cursor].name
                            setBanner(host, feedback, "Stopped on $hitName! Wait for ${game.target.name}...", good = false)
                            host.handler.postDelayed({
                                if (!host.isDestroyed() && game.resume()) {
                                    refreshRing()
                                    tickLoop()
                                }
                            }, 950L)
                        }
                        SpinStopResult.LOST -> {
                            host.sounds.playWrong()
                            setBanner(host, feedback, "Out of misses! Fresh spin coming...", good = false)
                            host.handler.postDelayed({ showGonzoSpin(host, System.nanoTime(), today) }, 2200L)
                        }
                        SpinStopResult.IGNORED -> Unit
                    }
                }
            }

            page.addView(grid, LinearLayout.LayoutParams(MATCH, 0, 1f))
            page.addView(stopBtn, LinearLayout.LayoutParams(WRAP, host.dp(42)).apply { topMargin = host.dp(4) })
            page.addView(feedback)

            host.contentContainer.addView(page)
            host.loadTiles(artQueue, "gonzo-spin-art")
            refreshRing()
            stopBtn.post { stopBtn.requestFocus() }
            tickLoop()
        }

        renderRound()
    }

    // -------------------------------------------------------------------------
    // Shared helpers
    // -------------------------------------------------------------------------
    private fun win(host: GonzoMiniGameHost, today: LocalDate, message: String) {
        host.onDirection = null
        host.sounds.playVictory()
        host.starfield.burstConfetti()
        host.handler.postDelayed({ host.onWin(today, message) }, 1300L)
    }

    private fun loadArt(host: GonzoMiniGameHost, key: String, sampleSize: Int, onReady: (Bitmap) -> Unit) {
        thread(name = "gonzo-party-art") {
            val bitmap = GonzoArt.decodeTile(host.context.resources, key, sampleSize) ?: return@thread
            host.handler.post { if (!host.isDestroyed()) onReady(bitmap) }
        }
    }

    private fun fillRow(host: GonzoMiniGameHost) = LinearLayout(host.context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        clipChildren = false
        layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
    }

    private fun resultBox(host: GonzoMiniGameHost, right: Boolean, radiusDp: Int) = UiHelpers.roundedBox(
        host.context, if (right) RIGHT_FILL else WRONG_FILL, if (right) GREEN else RED, 4, radiusDp
    )

    private fun hintButton(host: GonzoMiniGameHost, label: String) = Button(host.context).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.parseColor("#FDE68A"))
        setPadding(host.dp(18), host.dp(4), host.dp(18), host.dp(4))
        minHeight = 0
        minimumHeight = 0
        isFocusable = true
        isFocusableInTouchMode = false
        background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 12)
    }
}
