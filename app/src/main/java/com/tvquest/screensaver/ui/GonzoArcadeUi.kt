package com.tvquest.screensaver.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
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
import com.tvquest.screensaver.engine.BopResult
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.GonzoBopEngine
import com.tvquest.screensaver.engine.GonzoMazeEngine
import com.tvquest.screensaver.engine.GonzoPuzzleEngine
import com.tvquest.screensaver.engine.GonzoRoster
import com.tvquest.screensaver.engine.GonzoShuffleEngine
import com.tvquest.screensaver.engine.GonzoZoomEngine
import com.tvquest.screensaver.engine.Maze
import com.tvquest.screensaver.engine.MazeMoveResult
import com.tvquest.screensaver.engine.PuzzlePickResult
import com.tvquest.screensaver.engine.RoundPickResult
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.banner
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.pluralMiss
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.setBanner
import com.tvquest.screensaver.ui.GonzoMiniGamesUi.text
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** TV-first (960x540dp, D-pad + OK) UIs for Gonzo Zoom, Bop, Shuffle, Puzzle and Maze. */
object GonzoArcadeUi {

    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    private val CYAN = Color.parseColor("#38BDF8")
    private val GREEN = Color.parseColor("#34D399")
    private val GOLD = Color.parseColor("#FBBF24")
    private val PURPLE = Color.parseColor("#A78BFA")
    private val PINK = Color.parseColor("#F472B6")
    private val RED = Color.parseColor("#FB7185")
    private val PANEL = Color.parseColor("#121B35")
    private val PANEL_LINE = Color.parseColor("#2A3E70")
    private val RIGHT_FILL = Color.parseColor("#065F46")
    private val WRONG_FILL = Color.parseColor("#4C0519")

    // =========================================================================
    // 6. Gonzo Zoom — Name the Gonzo from a super close-up
    // =========================================================================
    fun showGonzoZoom(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoZoomEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO ZOOM", CYAN, today))
            val status = text(host, "", 15f, "#38BDF8")
            page.addView(status)
            val feedback = banner(host, "Who is hiding in this close-up?")

            val frameSize = host.dp(320)
            val inset = host.dp(4)
            val picture = ImageView(host.context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                pivotX = (frameSize - 2 * inset) * round.focusX
                pivotY = (frameSize - 2 * inset) * round.focusY
                scaleX = game.zoom
                scaleY = game.zoom
            }
            val frame = FrameLayout(host.context).apply {
                setPadding(inset, inset, inset, inset)
                background = UiHelpers.roundedBox(host.context, PANEL, CYAN, 4, 20)
                clipToOutline = true // Keeps the enlarged picture inside the frame
                addView(picture, FrameLayout.LayoutParams(MATCH, MATCH))
            }

            val buttons = mutableListOf<Button>()
            val zoomOut = hintButton(host, "🔭  Zoom Out (free)")
            fun refresh() {
                status.text = "Picture ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${game.maxMisses - game.misses}"
                picture.animate().scaleX(game.zoom).scaleY(game.zoom).setDuration(450L).start()
                if (!game.canZoomOut) {
                    // Move focus first so it never lands nowhere
                    if (zoomOut.isFocused) buttons.firstOrNull { !game.isEliminated(buttons.indexOf(it)) }?.requestFocus()
                    zoomOut.isFocusable = false
                    zoomOut.alpha = 0.3f
                }
            }
            zoomOut.setOnClickListener {
                if (game.zoomOut()) {
                    host.sounds.playDirectionTone(DpadDirection.UP)
                    refresh()
                }
            }

            val column = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                clipChildren = false
            }
            round.choices.forEachIndexed { idx, gonzo ->
                val button = Button(host.context).apply {
                    text = gonzo.name
                    isAllCaps = false
                    textSize = 19f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#F8FAFC"))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    isFocusable = true
                    isFocusableInTouchMode = false
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = CYAN, radiusDp = 16)
                    UiHelpers.attachTvFocusScale(this, 1.04f)
                    setOnClickListener {
                        val result = game.pick(idx)
                        if (result == RoundPickResult.IGNORED) return@setOnClickListener
                        val right = result == RoundPickResult.FOUND || result == RoundPickResult.WON
                        background = resultBox(host, right, 16)
                        refresh()
                        when (result) {
                            RoundPickResult.FOUND -> {
                                host.sounds.playRoundCleared()
                                setBanner(host, feedback, "★ Yes, that's ${round.gonzo.name}!", good = true)
                                host.handler.postDelayed({ if (game.advance()) renderRound() }, 1500L)
                            }
                            RoundPickResult.WON -> {
                                setBanner(host, feedback, "★ Yes, that's ${round.gonzo.name}!", good = true)
                                win(host, today, "Sharp eyes! You named ${game.roundsCleared} zoomed-in Gonzos with ${game.misses} ${pluralMiss(game.misses)}!")
                            }
                            RoundPickResult.LOST -> {
                                host.sounds.playWrong()
                                setBanner(host, feedback, "Out of misses! That was ${round.gonzo.name}. Fresh pictures coming...", good = false)
                                host.handler.postDelayed({ showGonzoZoom(host, System.nanoTime(), today) }, 2200L)
                            }
                            else -> {
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                setBanner(host, feedback, "Not ${gonzo.name}! Try again.", good = false)
                            }
                        }
                    }
                }
                buttons.add(button)
                column.addView(button, LinearLayout.LayoutParams(MATCH, host.dp(54)).apply { bottomMargin = host.dp(10) })
            }
            column.addView(zoomOut, LinearLayout.LayoutParams(WRAP, host.dp(40)).apply { topMargin = host.dp(4) })

            page.addView(fillRow(host).apply {
                addView(frame, LinearLayout.LayoutParams(frameSize, frameSize))
                addView(column, LinearLayout.LayoutParams(host.dp(360), WRAP).apply { marginStart = host.dp(36) })
            })
            page.addView(feedback)
            host.contentContainer.addView(page)
            refresh()
            buttons[0].post { buttons[0].requestFocus() }
            loadArt(host, round.gonzo.imageKey, 1) { picture.setImageBitmap(it) }
        }

        renderRound()
    }

    // =========================================================================
    // 7. Gonzo Bop — Press the arrow where a Gonzo pops up, but never Evil Gonzo
    // =========================================================================
    fun showGonzoBop(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        host.contentContainer.removeAllViews()
        val game = GonzoBopEngine(seed)
        val art = mutableMapOf<String, Bitmap>()

        val page = host.newPage()
        page.addView(host.buildHeader("GONZO BOP", GREEN, today))
        page.addView(text(host, "Press the arrow where a Gonzo pops up. Don't bop Evil Gonzo!", 20f, "#F8FAFC"))
        val status = text(host, "", 15f, "#34D399")
        page.addView(status)
        val feedback = banner(host, "Get ready...")

        class Hole(val frame: FrameLayout, val picture: ImageView)

        val arrows = mapOf(DpadDirection.UP to "▲", DpadDirection.RIGHT to "▶", DpadDirection.DOWN to "▼", DpadDirection.LEFT to "◀")
        val holeSize = host.dp(104)
        fun idleBox() = UiHelpers.roundedBox(host.context, PANEL, PANEL_LINE, 3, 20)
        val holes = arrows.mapValues { (_, arrow) ->
            val picture = ImageView(host.context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                visibility = View.INVISIBLE
            }
            val frame = FrameLayout(host.context).apply {
                setPadding(host.dp(5), host.dp(5), host.dp(5), host.dp(5))
                background = idleBox()
                clipToOutline = true
                addView(text(host, arrow, 30f, "#94A3B8"), FrameLayout.LayoutParams(MATCH, MATCH))
                addView(picture, FrameLayout.LayoutParams(MATCH, MATCH))
            }
            Hole(frame, picture)
        }
        val center = text(host, "READY", 20f, "#FDE68A")

        val field = FrameLayout(host.context)
        val gap = host.dp(112)
        fun place(view: View, col: Int, row: Int) {
            field.addView(view, FrameLayout.LayoutParams(holeSize, holeSize).apply {
                leftMargin = col * gap
                topMargin = row * gap
            })
        }
        place(holes.getValue(DpadDirection.UP).frame, 1, 0)
        place(holes.getValue(DpadDirection.LEFT).frame, 0, 1)
        place(center, 1, 1)
        place(holes.getValue(DpadDirection.RIGHT).frame, 2, 1)
        place(holes.getValue(DpadDirection.DOWN).frame, 1, 2)
        page.addView(fillRow(host).apply {
            addView(field, LinearLayout.LayoutParams(gap * 2 + holeSize, gap * 2 + holeSize))
        })
        page.addView(feedback)
        host.contentContainer.addView(page)

        fun refresh() {
            status.text = "Bops ${game.bops}/${GonzoBopEngine.TARGET_BOPS}   ·   Misses left: ${GonzoBopEngine.MAX_MISSES - game.misses}"
        }
        refresh()

        var popUp: () -> Unit = {}

        fun settle(direction: DpadDirection, name: String, result: BopResult) {
            val hole = holes.getValue(direction)
            val good = result == BopResult.BOPPED || result == BopResult.WON || result == BopResult.DODGED
            hole.frame.background = resultBox(host, good, 20)
            center.text = if (good) "★" else "OOPS!"
            if (good) host.sounds.playDirectionTone(direction) else host.sounds.playWrong()
            refresh()
            val message = when (result) {
                BopResult.BOPPED -> "★ Bopped $name!"
                BopResult.WON -> "★ That's all of them!"
                BopResult.DODGED -> "★ Smart! You left Evil Gonzo alone."
                BopResult.WRONG_WAY -> "Wrong way! $name was at ${direction.label}."
                BopResult.TRAPPED -> "Uh-oh, that was Evil Gonzo! Don't bop him."
                BopResult.ESCAPED -> "Too slow! $name got away."
                else -> "Out of misses! Here comes a fresh game..."
            }
            setBanner(host, feedback, message, good)
            when (result) {
                BopResult.WON -> win(host, today, "Super fast! You bopped ${game.bops} Gonzos with ${game.misses} ${pluralMiss(game.misses)}!")
                BopResult.LOST -> host.handler.postDelayed({ showGonzoBop(host, System.nanoTime(), today) }, 2200L)
                else -> host.handler.postDelayed({
                    hole.frame.background = idleBox()
                    hole.picture.visibility = View.INVISIBLE
                    host.handler.postDelayed({ popUp() }, 300L)
                }, if (good) 550L else 1100L)
            }
        }

        popUp = {
            val pop = game.nextPop()
            if (pop != null) {
                val hole = holes.getValue(pop.direction)
                hole.picture.setImageBitmap(art[pop.gonzo.imageKey])
                hole.picture.visibility = View.VISIBLE
                hole.picture.translationY = holeSize * 0.8f
                hole.picture.animate().translationY(0f).setDuration(150L).start()
                hole.frame.background = UiHelpers.roundedBox(host.context, PANEL, if (pop.isTrap) RED else GOLD, 4, 20)
                center.text = "BOP!"
                host.handler.postDelayed({
                    if (game.pop === pop) settle(pop.direction, pop.gonzo.name, game.duck())
                }, game.popMs)
            }
        }

        host.onDirection = { direction, held ->
            val pop = game.pop
            if (!held && pop != null) settle(pop.direction, pop.gonzo.name, game.press(direction))
        }

        // Load every picture first so nobody pops up blank
        thread(name = "gonzo-bop-art") {
            val loaded = GonzoRoster.withArt.mapNotNull { gonzo ->
                if (host.isDestroyed()) return@thread
                GonzoArt.decodeTile(host.context.resources, gonzo.imageKey)?.let { gonzo.imageKey to it }
            }
            host.handler.post {
                if (!host.isDestroyed()) {
                    art.putAll(loaded)
                    host.handler.postDelayed({ popUp() }, 1500L)
                }
            }
        }
    }

    // =========================================================================
    // 8. Gonzo Shuffle — Follow the box where a Gonzo hides
    // =========================================================================
    fun showGonzoShuffle(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoShuffleEngine.deal(seed)

        class Box(val frame: FrameLayout, val label: TextView, val picture: ImageView)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO SHUFFLE", GOLD, today))
            page.addView(text(host, "Follow the box where Gonzo hides!", 24f, "#F8FAFC"))
            val status = text(host, "", 15f, "#FBBF24")
            page.addView(status)
            fun refresh() {
                status.text = "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${game.maxMisses - game.misses}"
            }
            refresh()
            val feedback = banner(host, "Watch ${round.gonzo.name} closely!")
            val row = fillRow(host)
            val boxes = mutableListOf<Box>()

            fun pick(slot: Int) {
                val result = game.pick(slot)
                if (result == RoundPickResult.IGNORED) return
                val right = result == RoundPickResult.FOUND || result == RoundPickResult.WON
                boxes[slot].frame.background = resultBox(host, right, 22)
                refresh()
                if (right || result == RoundPickResult.LOST) {
                    boxes[round.end].picture.visibility = View.VISIBLE
                } else {
                    boxes[slot].label.text = "💨"
                }
                when (result) {
                    RoundPickResult.FOUND -> {
                        host.sounds.playRoundCleared()
                        setBanner(host, feedback, "★ You found ${round.gonzo.name}!", good = true)
                        host.handler.postDelayed({ if (game.advance()) renderRound() }, 1500L)
                    }
                    RoundPickResult.WON -> {
                        setBanner(host, feedback, "★ You found ${round.gonzo.name}!", good = true)
                        win(host, today, "Nothing gets past you! You followed ${game.roundsCleared} sneaky Gonzos with ${game.misses} ${pluralMiss(game.misses)}!")
                    }
                    RoundPickResult.LOST -> {
                        host.sounds.playWrong()
                        setBanner(host, feedback, "Out of misses! Here comes a fresh shuffle...", good = false)
                        host.handler.postDelayed({ showGonzoShuffle(host, System.nanoTime(), today) }, 2200L)
                    }
                    else -> {
                        host.sounds.playWrong()
                        UiHelpers.shakeView(boxes[slot].frame)
                        setBanner(host, feedback, "Empty! Try another box.", good = false)
                    }
                }
            }

            repeat(round.boxes) { slot ->
                val label = text(host, "🎁", 62f, "#F8FAFC")
                val picture = ImageView(host.context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    visibility = if (slot == round.start) View.VISIBLE else View.INVISIBLE
                }
                val frame = FrameLayout(host.context).apply {
                    setPadding(host.dp(6), host.dp(6), host.dp(6), host.dp(6))
                    isClickable = true
                    isFocusable = false // Until the boxes stop moving
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 22)
                    UiHelpers.attachTvFocusScale(this, 1.06f)
                    addView(label, FrameLayout.LayoutParams(MATCH, MATCH))
                    addView(picture, FrameLayout.LayoutParams(MATCH, MATCH))
                    setOnClickListener { pick(slot) }
                }
                boxes.add(Box(frame, label, picture))
                row.addView(frame, LinearLayout.LayoutParams(host.dp(136), host.dp(136)).apply {
                    setMargins(host.dp(12), 0, host.dp(12), 0)
                })
            }

            // The boxes look the same, so after each swap they can snap back to their own slots unseen
            fun swap(index: Int) {
                if (host.isDestroyed()) return
                if (index == round.swaps.size) {
                    game.startGuessing()
                    boxes.forEach { it.frame.isFocusable = true }
                    setBanner(host, feedback, "Which box is ${round.gonzo.name} in?", good = false)
                    boxes[0].frame.requestFocus()
                    return
                }
                val left = boxes[round.swaps[index].first].frame
                val right = boxes[round.swaps[index].second].frame
                val distance = (right.left - left.left).toFloat()
                val lift = host.dp(44)
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = round.swapMs
                    addUpdateListener {
                        val t = it.animatedValue as Float
                        val arc = (sin(t * PI) * lift).toFloat()
                        left.translationX = distance * t
                        left.translationY = -arc
                        right.translationX = -distance * t
                        right.translationY = arc
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            for (box in listOf(left, right)) {
                                box.translationX = 0f
                                box.translationY = 0f
                            }
                            host.handler.postDelayed({ swap(index + 1) }, 90L)
                        }
                    })
                    start()
                }
            }

            page.addView(row)
            page.addView(feedback)
            host.contentContainer.addView(page)
            loadArt(host, round.gonzo.imageKey, 2) { bitmap ->
                boxes.forEach { it.picture.setImageBitmap(bitmap) }
                host.handler.postDelayed({
                    boxes[round.start].picture.visibility = View.INVISIBLE
                    host.handler.postDelayed({ swap(0) }, 600L)
                }, 1900L)
            }
        }

        renderRound()
    }

    // =========================================================================
    // 9. Gonzo Puzzle — Swap the picture pieces until the Gonzo is whole
    // =========================================================================
    fun showGonzoPuzzle(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoPuzzleEngine(seed)
        val size = GonzoPuzzleEngine.SIZE
        var showNumbers = false

        class Tile(val frame: FrameLayout, val picture: ImageView, val number: TextView)

        fun renderPuzzle() {
            host.contentContainer.removeAllViews()
            val gonzo = game.gonzo
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO PUZZLE", PURPLE, today))
            val status = text(host, "", 15f, "#A78BFA")
            page.addView(status)
            val feedback = banner(host, "Pick two pieces to swap them. Green pieces are in the right place!")
            var cuts: List<Bitmap> = emptyList()
            val tiles = mutableListOf<Tile>()

            fun refresh() {
                val placed = game.pieces.indices.count { game.isLocked(it) }
                status.text = "Puzzle ${game.puzzleIndex + 1}/${game.gonzos.size}   ·   Pieces in place: $placed/${game.pieces.size}   ·   Swaps: ${game.swaps}"
                tiles.forEachIndexed { spot, tile ->
                    val piece = game.pieces[spot]
                    tile.picture.setImageBitmap(cuts.getOrNull(piece))
                    tile.picture.alpha = if (game.selected == spot) 0.45f else 1f
                    tile.number.text = "${piece + 1}"
                    tile.number.visibility = if (showNumbers && !game.isSolved) View.VISIBLE else View.GONE
                    tile.frame.background = UiHelpers.focusableButtonBackground(
                        host.context,
                        normalStroke = if (game.selected == spot) GOLD else if (game.isLocked(spot)) GREEN else PANEL_LINE,
                        focusedFill = if (game.selected == spot) GOLD else if (game.isLocked(spot)) GREEN else PURPLE,
                        focusedStroke = Color.WHITE,
                        radiusDp = 8
                    )
                }
            }

            fun pick(spot: Int) {
                val result = game.pick(spot)
                refresh()
                when (result) {
                    PuzzlePickResult.IGNORED ->
                        if (!game.isSolved) setBanner(host, feedback, "That piece is already in the right place!", good = true)
                    PuzzlePickResult.SELECTED -> {
                        host.sounds.playDirectionTone(DpadDirection.UP)
                        setBanner(host, feedback, "Now pick the piece to swap it with.", good = false)
                    }
                    PuzzlePickResult.UNSELECTED -> setBanner(host, feedback, "Pick two pieces to swap them.", good = false)
                    PuzzlePickResult.SWAPPED -> {
                        host.sounds.playDirectionTone(DpadDirection.LEFT)
                        setBanner(host, feedback, "Swapped! Keep going.", good = false)
                    }
                    PuzzlePickResult.LOCKED -> {
                        host.sounds.playRoundCleared()
                        setBanner(host, feedback, "★ That one fits!", good = true)
                    }
                    PuzzlePickResult.SOLVED -> {
                        host.sounds.playRoundCleared()
                        setBanner(host, feedback, "★ You fixed ${gonzo.name}!", good = true)
                        host.handler.postDelayed({ if (game.advance()) renderPuzzle() }, 1700L)
                    }
                    PuzzlePickResult.WON -> {
                        setBanner(host, feedback, "★ You fixed ${gonzo.name}!", good = true)
                        win(host, today, "Puzzle master! You fixed ${game.gonzos.size} Gonzo pictures in ${game.swaps} swaps!")
                    }
                }
            }

            val board = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
            }
            for (r in 0 until size) {
                val tileRow = LinearLayout(host.context).apply { clipChildren = false }
                for (c in 0 until size) {
                    val spot = r * size + c
                    val picture = ImageView(host.context).apply { scaleType = ImageView.ScaleType.FIT_XY }
                    val number = text(host, "", 20f, "#F8FAFC").apply {
                        setPadding(host.dp(10), 0, host.dp(10), 0)
                        background = UiHelpers.roundedBox(host.context, Color.parseColor("#D9070B16"), radiusDp = 999)
                    }
                    val frame = FrameLayout(host.context).apply {
                        setPadding(host.dp(5), host.dp(5), host.dp(5), host.dp(5))
                        isFocusable = true
                        isClickable = true
                        UiHelpers.attachTvFocusScale(this, 1.06f)
                        addView(picture, FrameLayout.LayoutParams(MATCH, MATCH))
                        addView(number, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
                        setOnClickListener { pick(spot) }
                    }
                    tiles.add(Tile(frame, picture, number))
                    tileRow.addView(frame, LinearLayout.LayoutParams(host.dp(108), host.dp(108)).apply {
                        setMargins(host.dp(2), host.dp(2), host.dp(2), host.dp(2))
                    })
                }
                board.addView(tileRow)
            }

            val goal = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val numbers = hintButton(host, "")
            fun labelNumbers() {
                numbers.text = if (showNumbers) "💡  Hide Numbers" else "💡  Show Numbers (free)"
            }
            labelNumbers()
            numbers.setOnClickListener {
                showNumbers = !showNumbers
                labelNumbers()
                refresh()
            }
            val side = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(text(host, "Make ${gonzo.name}!", 20f, "#F8FAFC"))
                addView(goal, LinearLayout.LayoutParams(host.dp(170), host.dp(170)).apply {
                    topMargin = host.dp(8)
                    bottomMargin = host.dp(16)
                })
                addView(numbers, LinearLayout.LayoutParams(WRAP, host.dp(40)))
            }

            page.addView(fillRow(host).apply {
                addView(board, LinearLayout.LayoutParams(WRAP, WRAP))
                addView(side, LinearLayout.LayoutParams(host.dp(300), WRAP).apply { marginStart = host.dp(28) })
            })
            page.addView(feedback)
            host.contentContainer.addView(page)
            refresh()
            tiles[0].frame.post { tiles[0].frame.requestFocus() }
            loadArt(host, gonzo.imageKey, 1) { bitmap ->
                goal.setImageBitmap(bitmap)
                val cut = min(bitmap.width, bitmap.height) / size
                cuts = List(size * size) { Bitmap.createBitmap(bitmap, (it % size) * cut, (it / size) * cut, cut, cut) }
                refresh()
            }
        }

        renderPuzzle()
    }

    // =========================================================================
    // 10. Gonzo Maze — Steer a hungry Gonzo to the pizza
    // =========================================================================
    fun showGonzoMaze(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoMazeEngine(seed)

        fun renderMaze() {
            host.contentContainer.removeAllViews()
            val maze = game.current
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO MAZE", PINK, today))
            val status = text(host, "", 15f, "#F472B6")
            page.addView(status)
            val board = MazeView(host.context, maze)
            page.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = host.dp(4) })
            val feedback = banner(host, "${maze.hero.name} is hungry! Use the arrows to reach the pizza.")
            page.addView(feedback)

            fun refresh() {
                board.position = game.position
                board.invalidate()
                status.text = "Maze ${game.mazeIndex + 1}/${game.mazes.size}   ·   Steps: ${game.steps}"
            }

            // The arrows steer, so this stays focused and OK always gives a hint
            val hint = hintButton(host, "💡  Press OK to Show the Way (free)")
            hint.setOnClickListener {
                board.trail = game.hint()
                board.invalidate()
            }
            page.addView(hint, LinearLayout.LayoutParams(WRAP, host.dp(38)).apply { topMargin = host.dp(8) })

            host.onDirection = { direction, held ->
                when (game.move(direction)) {
                    MazeMoveResult.IGNORED -> Unit
                    MazeMoveResult.WALL -> if (!held) UiHelpers.shakeView(board)
                    MazeMoveResult.MOVED -> {
                        board.trail = board.trail - game.position
                        refresh()
                    }
                    MazeMoveResult.SOLVED -> {
                        board.trail = emptyList()
                        refresh()
                        host.sounds.playRoundCleared()
                        setBanner(host, feedback, "★ Yum! ${maze.hero.name} got the pizza!", good = true)
                        host.handler.postDelayed({ if (game.advance()) renderMaze() }, 1500L)
                    }
                    MazeMoveResult.WON -> {
                        board.trail = emptyList()
                        refresh()
                        setBanner(host, feedback, "★ Yum! ${maze.hero.name} got the pizza!", good = true)
                        win(host, today, "Pizza delivered! You solved ${game.mazes.size} mazes in ${game.steps} steps!")
                    }
                }
            }

            host.contentContainer.addView(page)
            refresh()
            hint.post { hint.requestFocus() }
            loadArt(host, maze.hero.imageKey, 4) { board.heroArt = it; board.invalidate() }
            loadArt(host, GonzoMazeEngine.GOAL_KEY, 4) { board.goalArt = it; board.invalidate() }
        }

        renderMaze()
    }

    private class MazeView(context: Context, private val maze: Maze) : View(context) {
        var position = 0
        var trail: List<Int> = emptyList()
        var heroArt: Bitmap? = null
        var goalArt: Bitmap? = null

        private val wall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PINK
            strokeWidth = UiHelpers.dp(context, 3).toFloat()
            strokeCap = Paint.Cap.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val edge = wall.strokeWidth
            val cell = min((width - 2 * edge) / maze.cols, (height - 2 * edge) / maze.rows)
            val startX = (width - cell * maze.cols) / 2
            val startY = (height - cell * maze.rows) / 2
            fun left(i: Int) = startX + (i % maze.cols) * cell
            fun top(i: Int) = startY + (i / maze.cols) * cell

            fill.color = Color.parseColor("#0B1226")
            canvas.drawRect(startX, startY, startX + cell * maze.cols, startY + cell * maze.rows, fill)
            fill.color = GOLD
            for (i in trail) canvas.drawCircle(left(i) + cell / 2, top(i) + cell / 2, cell * 0.13f, fill)

            maze.open.forEachIndexed { i, open ->
                val x = left(i)
                val y = top(i)
                if (DpadDirection.UP !in open) canvas.drawLine(x, y, x + cell, y, wall)
                if (DpadDirection.DOWN !in open) canvas.drawLine(x, y + cell, x + cell, y + cell, wall)
                if (DpadDirection.LEFT !in open) canvas.drawLine(x, y, x, y + cell, wall)
                if (DpadDirection.RIGHT !in open) canvas.drawLine(x + cell, y, x + cell, y + cell, wall)
            }

            fun picture(i: Int, art: Bitmap?, inset: Float) {
                box.set(left(i) + cell * inset, top(i) + cell * inset, left(i) + cell * (1 - inset), top(i) + cell * (1 - inset))
                if (art != null) canvas.drawBitmap(art, null, box, fill)
            }
            picture(maze.goal, goalArt, 0.1f)
            box.set(left(position) + cell * 0.07f, top(position) + cell * 0.07f, left(position) + cell * 0.93f, top(position) + cell * 0.93f)
            canvas.drawRoundRect(box, cell * 0.12f, cell * 0.12f, fill) // Gold frame so the player stands out
            picture(position, heroArt, 0.12f)
        }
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
        thread(name = "gonzo-arcade-art") {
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
