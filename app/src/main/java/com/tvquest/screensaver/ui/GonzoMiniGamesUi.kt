package com.tvquest.screensaver.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tvquest.screensaver.audio.SoundEffects
import com.tvquest.screensaver.engine.BattlePickResult
import com.tvquest.screensaver.engine.DpadDirection
import com.tvquest.screensaver.engine.FlashPickResult
import com.tvquest.screensaver.engine.GonzoBattleEngine
import com.tvquest.screensaver.engine.GonzoFlashEngine
import com.tvquest.screensaver.engine.GonzoImpostorEngine
import com.tvquest.screensaver.engine.GonzoLineupEngine
import com.tvquest.screensaver.engine.GonzoScrambleEngine
import com.tvquest.screensaver.engine.ImpostorPickResult
import com.tvquest.screensaver.engine.LineupPickResult
import com.tvquest.screensaver.engine.RankedGonzo
import com.tvquest.screensaver.engine.ScramblePickResult
import java.time.LocalDate
import kotlin.concurrent.thread

/** Host hooks passed by [QuestController] so each Gonzo mini-game shares header, audio, and win/loss flow. */
class GonzoMiniGameHost(
    val context: Context,
    val contentContainer: FrameLayout,
    val starfield: StarfieldConfettiView,
    val sounds: SoundEffects,
    val handler: Handler,
    val isDestroyed: () -> Boolean,
    val buildHeader: (badgeText: String, badgeColor: Int, today: LocalDate) -> LinearLayout,
    val onWin: (today: LocalDate, funFact: String) -> Unit
) {
    /** Set while a game owns the arrow keys (Bop, Maze). The flag is true when the key is being held down. */
    var onDirection: ((dir: DpadDirection, held: Boolean) -> Unit)? = null

    fun dp(value: Int): Int = UiHelpers.dp(context, value)

    fun newPage(): LinearLayout = LinearLayout(context).apply {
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

    fun loadTiles(items: List<Pair<ImageView, String>>, threadName: String) {
        thread(name = threadName) {
            for ((view, key) in items) {
                if (isDestroyed()) return@thread
                val bmp = GonzoArt.decodeTile(context.resources, key)
                handler.post {
                    if (!isDestroyed()) view.setImageBitmap(bmp)
                }
            }
        }
    }
}

/** TV-first (960x540dp, D-pad + OK) UIs for the 5 queueable Gonzo mini-games. */
object GonzoMiniGamesUi {

    private val PINK = Color.parseColor("#F472B6")
    private val GOLD = Color.parseColor("#FBBF24")
    private val GREEN = Color.parseColor("#34D399")
    private val CYAN = Color.parseColor("#38BDF8")
    private val RED = Color.parseColor("#FB7185")

    // =========================================================================
    // 1. Gonzo Battle — Pick which of 2 Gonzos is RARER
    // =========================================================================
    fun showGonzoBattle(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoBattleEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val matchup = game.currentMatchup
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO BATTLE", GOLD, today))

            val title = text(host, "Which Gonzo is RARER?", 26f, "#F8FAFC")
            val status = text(
                host,
                "Wins ${game.wins}/${GonzoBattleEngine.TARGET_WINS}   ·   Misses left: ${GonzoBattleEngine.MAX_MISSES - game.misses}",
                15f,
                "#FBBF24"
            )
            page.addView(title)
            page.addView(status)

            val feedback = banner(host, "Pick Left or Right with the arrows and press OK!")
            val row = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }

            val sides = listOf(matchup.left, matchup.right)
            val cards = mutableListOf<LinearLayout>()
            val tierBadges = mutableListOf<TextView>()
            val artQueue = mutableListOf<Pair<ImageView, String>>()

            fun revealTiers(pickedSide: Int) {
                sides.forEachIndexed { idx, rg ->
                    tierBadges[idx].text = rg.tierName.uppercase()
                    tierBadges[idx].setTextColor(Color.parseColor("#070B16"))
                    tierBadges[idx].background = UiHelpers.roundedBox(
                        host.context,
                        fillColor = Color.parseColor(rg.tierColorHex),
                        radiusDp = 999
                    )
                    val isWinner = idx == matchup.rarerSide
                    val fill = when {
                        isWinner -> "#065F46"
                        idx == pickedSide -> "#4C0519"
                        else -> "#121B35"
                    }
                    val stroke = when {
                        isWinner -> "#34D399"
                        idx == pickedSide -> "#FB7185"
                        else -> "#273A69"
                    }
                    cards[idx].background = UiHelpers.roundedBox(
                        host.context,
                        fillColor = Color.parseColor(fill),
                        strokeColor = Color.parseColor(stroke),
                        strokeWidthDp = 4,
                        radiusDp = 22
                    )
                }
            }

            sides.forEachIndexed { sideIndex, rg ->
                val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                artQueue.add(img to rg.gonzo.imageKey)

                val badge = TextView(host.context).apply {
                    text = "??? TIER"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#94A3B8"))
                    gravity = Gravity.CENTER
                    setPadding(host.dp(14), host.dp(4), host.dp(14), host.dp(4))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), Color.parseColor("#334155"), 2, 999)
                }
                tierBadges.add(badge)

                val card = LinearLayout(host.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(host.dp(18), host.dp(14), host.dp(18), host.dp(14))
                    isFocusable = true
                    isClickable = true
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 22)
                    UiHelpers.attachTvFocusScale(this, 1.05f)
                    addView(img, LinearLayout.LayoutParams(host.dp(168), host.dp(168)))
                    addView(text(host, rg.gonzo.name, 20f, "#F8FAFC").apply {
                        setPadding(0, host.dp(8), 0, host.dp(6))
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    addView(badge)
                    setOnClickListener {
                        when (game.pick(sideIndex)) {
                            BattlePickResult.IGNORED -> Unit
                            BattlePickResult.CORRECT -> {
                                revealTiers(sideIndex)
                                host.sounds.playRoundCleared()
                                status.text = "Wins ${game.wins}/${GonzoBattleEngine.TARGET_WINS}   ·   Misses left: ${GonzoBattleEngine.MAX_MISSES - game.misses}"
                                setBanner(host, feedback, "★ Right! ${matchup.winner.gonzo.name} (${matchup.winner.tierName}) beats ${matchup.loser.gonzo.name} (${matchup.loser.tierName})!", good = true)
                                host.handler.postDelayed({ if (game.advance()) renderRound() }, 1600L)
                            }
                            BattlePickResult.WON -> {
                                revealTiers(sideIndex)
                                host.sounds.playVictory()
                                host.starfield.burstConfetti()
                                setBanner(host, feedback, "★ You won the Gonzo Battle!", good = true)
                                host.handler.postDelayed({
                                    host.onWin(today, "You won ${game.wins} Gonzo rarity battles with ${game.misses} ${pluralMiss(game.misses)}!")
                                }, 1200L)
                            }
                            BattlePickResult.MISS -> {
                                revealTiers(sideIndex)
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                status.text = "Wins ${game.wins}/${GonzoBattleEngine.TARGET_WINS}   ·   Misses left: ${GonzoBattleEngine.MAX_MISSES - game.misses}"
                                setBanner(host, feedback, "Oops! ${matchup.winner.gonzo.name} (${matchup.winner.tierName}) is rarer than ${matchup.loser.gonzo.name} (${matchup.loser.tierName}).", good = false)
                                host.handler.postDelayed({ if (game.advance()) renderRound() }, 1900L)
                            }
                            BattlePickResult.LOST -> {
                                revealTiers(sideIndex)
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                setBanner(host, feedback, "Out of misses! Here comes a fresh Gonzo Battle...", good = false)
                                host.handler.postDelayed({ showGonzoBattle(host, System.nanoTime(), today) }, 2100L)
                            }
                        }
                    }
                }
                cards.add(card)
                row.addView(card, LinearLayout.LayoutParams(host.dp(290), LinearLayout.LayoutParams.WRAP_CONTENT))
                if (sideIndex == 0) {
                    row.addView(text(host, "VS", 34f, "#FBBF24").apply {
                        setPadding(host.dp(28), 0, host.dp(28), 0)
                    })
                }
            }

            page.addView(row)
            page.addView(feedback)
            host.contentContainer.addView(page)
            cards[0].post { cards[0].requestFocus() }
            host.loadTiles(artQueue, "gonzo-battle-art")
        }

        renderRound()
    }

    // =========================================================================
    // 2. Gonzo Impostor — 3 share a rarity tier; spot the 1 odd one out
    // =========================================================================
    fun showGonzoImpostor(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoImpostorEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO IMPOSTOR", PINK, today))

            page.addView(text(host, "3 share a rarity tier — spot the 1 IMPOSTOR!", 24f, "#F8FAFC"))
            val status = text(
                host,
                "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${GonzoImpostorEngine.MAX_MISSES - game.misses}",
                15f,
                "#F472B6"
            )
            page.addView(status)

            val feedback = banner(host, "Pick the Gonzo whose rarity tier doesn't match the other 3!")
            val grid = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }

            val cardViews = mutableListOf<LinearLayout>()
            val tierLabels = mutableListOf<TextView>()
            val artQueue = mutableListOf<Pair<ImageView, String>>()

            fun showTier(idx: Int, rg: RankedGonzo) {
                tierLabels[idx].text = rg.tierName.uppercase()
                tierLabels[idx].setTextColor(Color.parseColor("#070B16"))
                tierLabels[idx].background = UiHelpers.roundedBox(host.context, Color.parseColor(rg.tierColorHex), radiusDp = 999)
            }

            for (r in 0..1) {
                val row = LinearLayout(host.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    clipChildren = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { if (r == 1) topMargin = host.dp(14) }
                }
                for (c in 0..1) {
                    val idx = r * 2 + c
                    val rg = round.cards[idx]
                    val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                    artQueue.add(img to rg.gonzo.imageKey)

                    val tierPill = TextView(host.context).apply {
                        text = "??? TIER"
                        textSize = 13f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#94A3B8"))
                        setPadding(host.dp(12), host.dp(4), host.dp(12), host.dp(4))
                        background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), Color.parseColor("#334155"), 2, 999)
                    }
                    tierLabels.add(tierPill)

                    val textCol = LinearLayout(host.context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(host.dp(16), 0, 0, 0)
                        addView(text(host, rg.gonzo.name, 20f, "#F8FAFC", Gravity.START).apply {
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        addView(tierPill, LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = host.dp(8) })
                    }

                    val card = LinearLayout(host.context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(host.dp(14), host.dp(12), host.dp(16), host.dp(12))
                        isFocusable = true
                        isClickable = true
                        background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = PINK, radiusDp = 18)
                        UiHelpers.attachTvFocusScale(this, 1.04f)
                        addView(img, LinearLayout.LayoutParams(host.dp(100), host.dp(100)))
                        addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        setOnClickListener {
                            when (game.pick(idx)) {
                                ImpostorPickResult.IGNORED -> Unit
                                ImpostorPickResult.FOUND, ImpostorPickResult.WON -> {
                                    round.cards.forEachIndexed { i, item -> showTier(i, item) }
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#065F46"), GREEN, 4, 18)
                                    val imp = round.impostor
                                    setBanner(host, feedback, "★ Caught! ${imp.gonzo.name} is ${imp.tierName} — the other 3 are ${round.majorityTierName}!", good = true)
                                    if (game.isOver) {
                                        host.sounds.playVictory()
                                        host.starfield.burstConfetti()
                                        host.handler.postDelayed({
                                            host.onWin(today, "You caught all ${game.wins} Gonzo impostors with ${game.misses} ${pluralMiss(game.misses)}!")
                                        }, 1300L)
                                    } else {
                                        host.sounds.playRoundCleared()
                                        host.handler.postDelayed({ if (game.advance()) renderRound() }, 1800L)
                                    }
                                }
                                ImpostorPickResult.MISS -> {
                                    showTier(idx, rg)
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#4C0519"), RED, 3, 18)
                                    host.sounds.playWrong()
                                    UiHelpers.shakeView(this)
                                    status.text = "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${GonzoImpostorEngine.MAX_MISSES - game.misses}"
                                    setBanner(host, feedback, "Nope! ${rg.gonzo.name} is ${rg.tierName} — keep looking for the impostor!", good = false)
                                }
                                ImpostorPickResult.LOST -> {
                                    round.cards.forEachIndexed { i, item -> showTier(i, item) }
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#4C0519"), RED, 3, 18)
                                    host.sounds.playWrong()
                                    setBanner(host, feedback, "Out of misses! ${round.impostor.gonzo.name} (${round.impostor.tierName}) was the impostor. Fresh game coming...", good = false)
                                    host.handler.postDelayed({ showGonzoImpostor(host, System.nanoTime(), today) }, 2200L)
                                }
                            }
                        }
                    }
                    cardViews.add(card)
                    row.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (c == 1) marginStart = host.dp(16)
                    })
                }
                grid.addView(row)
            }

            page.addView(grid)
            page.addView(feedback)
            host.contentContainer.addView(page)
            cardViews[0].post { cardViews[0].requestFocus() }
            host.loadTiles(artQueue, "gonzo-impostor-art")
        }

        renderRound()
    }

    // =========================================================================
    // 3. Gonzo Lineup — Sort 4 Gonzos from RAREST (#1) to MOST COMMON (#4)
    // =========================================================================
    fun showGonzoLineup(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoLineupEngine.deal(seed)

        fun renderRound() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO LINEUP", CYAN, today))

            page.addView(text(host, "Pick them from RAREST (#1) to MOST COMMON (#4)!", 24f, "#F8FAFC"))
            val status = text(host, "", 15f, "#38BDF8")
            fun refreshStatus() {
                val nextNum = (game.placedCount + 1).coerceAtMost(4)
                val stepHint = when (nextNum) {
                    1 -> "Pick #1 Rarest"
                    2 -> "Pick #2 Next Rarest"
                    3 -> "Pick #3 Next Rarest"
                    else -> "Lineup complete!"
                }
                status.text = "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   $stepHint   ·   Misses left: ${GonzoLineupEngine.MAX_MISSES - game.misses}"
            }
            refreshStatus()
            page.addView(status)

            val feedback = banner(host, "Angel → Mythic → Legendary → Epic → Rare → Common → Origonzo")
            val row = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }

            val cards = mutableListOf<LinearLayout>()
            val rankBadges = mutableListOf<TextView>()
            val tierBadges = mutableListOf<TextView>()
            val artQueue = mutableListOf<Pair<ImageView, String>>()

            fun syncPlacedCards() {
                round.cards.forEachIndexed { idx, rg ->
                    val rank = game.placedRankOf(idx)
                    if (rank != null) {
                        rankBadges[idx].text = "#$rank"
                        rankBadges[idx].setTextColor(Color.parseColor("#070B16"))
                        rankBadges[idx].background = UiHelpers.roundedBox(host.context, GOLD, radiusDp = 999)
                        tierBadges[idx].text = rg.tierName.uppercase()
                        tierBadges[idx].setTextColor(Color.parseColor("#070B16"))
                        tierBadges[idx].background = UiHelpers.roundedBox(host.context, Color.parseColor(rg.tierColorHex), radiusDp = 999)
                        cards[idx].background = UiHelpers.roundedBox(host.context, Color.parseColor("#0C2A24"), GREEN, 3, 18)
                    }
                }
            }

            round.cards.forEachIndexed { idx, rg ->
                val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                artQueue.add(img to rg.gonzo.imageKey)

                val rankBadge = TextView(host.context).apply {
                    text = "?"
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#94A3B8"))
                    gravity = Gravity.CENTER
                    setPadding(host.dp(14), host.dp(3), host.dp(14), host.dp(3))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), Color.parseColor("#334155"), 2, 999)
                }
                rankBadges.add(rankBadge)

                val tierBadge = TextView(host.context).apply {
                    text = "???"
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#94A3B8"))
                    gravity = Gravity.CENTER
                    setPadding(host.dp(10), host.dp(3), host.dp(10), host.dp(3))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#0B1226"), Color.parseColor("#334155"), 2, 999)
                }
                tierBadges.add(tierBadge)

                val card = LinearLayout(host.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(host.dp(10), host.dp(10), host.dp(10), host.dp(10))
                    isFocusable = true
                    isClickable = true
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = CYAN, radiusDp = 18)
                    UiHelpers.attachTvFocusScale(this, 1.05f)
                    addView(rankBadge)
                    addView(img, LinearLayout.LayoutParams(host.dp(128), host.dp(128)).apply { topMargin = host.dp(8) })
                    addView(text(host, rg.gonzo.name, 16f, "#F8FAFC").apply {
                        setPadding(0, host.dp(6), 0, host.dp(6))
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    addView(tierBadge)
                    setOnClickListener {
                        when (game.pick(idx)) {
                            LineupPickResult.IGNORED -> Unit
                            LineupPickResult.PLACED -> {
                                syncPlacedCards()
                                refreshStatus()
                                host.sounds.playDirectionTone(DpadDirection.UP)
                                setBanner(host, feedback, "Nice! ${rg.gonzo.name} is ${rg.tierName} (#${game.placedRankOf(idx)})!", good = true)
                                val nextOpen = cards.indices.firstOrNull { game.placedRankOf(it) == null }
                                if (nextOpen != null) cards[nextOpen].requestFocus()
                            }
                            LineupPickResult.ROUND_CLEARED -> {
                                syncPlacedCards()
                                refreshStatus()
                                host.sounds.playRoundCleared()
                                setBanner(host, feedback, "★ Perfect lineup! Next squad coming up...", good = true)
                                host.handler.postDelayed({ if (game.advance()) renderRound() }, 1700L)
                            }
                            LineupPickResult.WON -> {
                                syncPlacedCards()
                                host.sounds.playVictory()
                                host.starfield.burstConfetti()
                                setBanner(host, feedback, "★ You sorted every Gonzo lineup!", good = true)
                                host.handler.postDelayed({
                                    host.onWin(today, "You sorted all ${game.roundsCleared} Gonzo lineups with ${game.misses} ${pluralMiss(game.misses)}!")
                                }, 1200L)
                            }
                            LineupPickResult.MISS -> {
                                refreshStatus()
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                setBanner(host, feedback, "Not yet! There is a rarer Gonzo still left to pick first.", good = false)
                            }
                            LineupPickResult.LOST -> {
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                setBanner(host, feedback, "Out of misses! Here comes a fresh Gonzo Lineup...", good = false)
                                host.handler.postDelayed({ showGonzoLineup(host, System.nanoTime(), today) }, 2000L)
                            }
                        }
                    }
                }
                cards.add(card)
                row.addView(card, LinearLayout.LayoutParams(host.dp(194), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (idx > 0) marginStart = host.dp(14)
                })
            }

            page.addView(row)
            page.addView(feedback)
            host.contentContainer.addView(page)
            cards[0].post { cards[0].requestFocus() }
            host.loadTiles(artQueue, "gonzo-lineup-art")
        }

        renderRound()
    }

    // =========================================================================
    // 4. Gonzo Flash — Study the squad, then catch who vanished!
    // =========================================================================
    fun showGonzoFlash(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoFlashEngine.deal(seed)
        var roundToken = 0
        lateinit var renderStudyPhase: () -> Unit

        fun renderGuessPhase() {
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO FLASH", GOLD, today))

            page.addView(text(host, "FLASH! Which Gonzo VANISHED?", 24f, "#F8FAFC"))
            val status = text(
                host,
                "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${GonzoFlashEngine.MAX_MISSES - game.misses}",
                14f,
                "#FBBF24"
            )
            page.addView(status)

            val artQueue = mutableListOf<Pair<ImageView, String>>()

            // Strip showing remaining squad + glowing '?'
            val remainRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = host.dp(8); bottomMargin = host.dp(8) }
            }
            for (g in round.remaining) {
                val thumb = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                artQueue.add(thumb to g.imageKey)
                val frame = FrameLayout(host.context).apply {
                    setPadding(host.dp(3), host.dp(3), host.dp(3), host.dp(3))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#121B35"), Color.parseColor("#2A3E70"), 2, 12)
                    addView(thumb)
                }
                remainRow.addView(frame, LinearLayout.LayoutParams(host.dp(74), host.dp(74)).apply {
                    setMargins(host.dp(5), 0, host.dp(5), 0)
                })
            }
            val mysteryTile = TextView(host.context).apply {
                text = "?"
                textSize = 34f
                setTypeface(null, Typeface.BOLD)
                setTextColor(GOLD)
                gravity = Gravity.CENTER
                background = UiHelpers.roundedBox(host.context, Color.parseColor("#2D2410"), GOLD, 3, 12)
            }
            remainRow.addView(mysteryTile, LinearLayout.LayoutParams(host.dp(74), host.dp(74)).apply {
                setMargins(host.dp(5), 0, host.dp(5), 0)
            })
            page.addView(remainRow)

            val feedback = banner(host, "Pick the missing Gonzo!")

            // 2x2 choices
            val grid = LinearLayout(host.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val choiceViews = mutableListOf<LinearLayout>()
            for (r in 0..1) {
                val row = LinearLayout(host.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    clipChildren = false
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { if (r == 1) topMargin = host.dp(10) }
                }
                for (c in 0..1) {
                    val idx = r * 2 + c
                    val g = round.choices[idx]
                    val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                    artQueue.add(img to g.imageKey)

                    val card = LinearLayout(host.context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(host.dp(14), host.dp(8), host.dp(16), host.dp(8))
                        isFocusable = true
                        isClickable = true
                        background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 16)
                        UiHelpers.attachTvFocusScale(this, 1.04f)
                        addView(img, LinearLayout.LayoutParams(host.dp(74), host.dp(74)))
                        addView(text(host, g.name, 20f, "#F8FAFC", Gravity.START).apply {
                            setPadding(host.dp(16), 0, 0, 0)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        setOnClickListener {
                            when (game.pick(idx)) {
                                FlashPickResult.IGNORED -> Unit
                                FlashPickResult.FOUND -> {
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#065F46"), GREEN, 4, 16)
                                    host.sounds.playRoundCleared()
                                    setBanner(host, feedback, "★ Eagle eyes! ${round.vanished.name} vanished!", good = true)
                                    host.handler.postDelayed({
                                        if (game.advance()) renderStudyPhase()
                                    }, 1400L)
                                }
                                FlashPickResult.WON -> {
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#065F46"), GREEN, 4, 16)
                                    host.sounds.playVictory()
                                    host.starfield.burstConfetti()
                                    setBanner(host, feedback, "★ You caught every vanished Gonzo!", good = true)
                                    host.handler.postDelayed({
                                        host.onWin(today, "Super memory! You caught all ${game.roundsCleared} vanished Gonzos with ${game.misses} ${pluralMiss(game.misses)}!")
                                    }, 1200L)
                                }
                                FlashPickResult.MISS -> {
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#4C0519"), RED, 3, 16)
                                    host.sounds.playWrong()
                                    UiHelpers.shakeView(this)
                                    status.text = "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   Misses left: ${GonzoFlashEngine.MAX_MISSES - game.misses}"
                                    setBanner(host, feedback, "Nope! ${g.name} wasn't in the squad. Try again!", good = false)
                                }
                                FlashPickResult.LOST -> {
                                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#4C0519"), RED, 3, 16)
                                    host.sounds.playWrong()
                                    setBanner(host, feedback, "Out of misses! It was ${round.vanished.name}. Fresh squad coming...", good = false)
                                    host.handler.postDelayed({ showGonzoFlash(host, System.nanoTime(), today) }, 2100L)
                                }
                            }
                        }
                    }
                    choiceViews.add(card)
                    row.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (c == 1) marginStart = host.dp(14)
                    })
                }
                grid.addView(row)
            }

            page.addView(grid)
            page.addView(feedback)
            host.contentContainer.addView(page)
            choiceViews[0].post { choiceViews[0].requestFocus() }
            host.loadTiles(artQueue, "gonzo-flash-guess")
        }

        renderStudyPhase = {
            roundToken++
            val myToken = roundToken
            host.contentContainer.removeAllViews()
            val round = game.currentRound
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO FLASH", GOLD, today))

            val title = text(host, "Memorize all ${round.squad.size} Gonzos!  (6s)", 26f, "#F8FAFC")
            val status = text(
                host,
                "Round ${game.roundIndex + 1}/${game.rounds.size}   ·   One is about to vanish!   ·   Misses left: ${GonzoFlashEngine.MAX_MISSES - game.misses}",
                15f,
                "#FBBF24"
            )
            page.addView(title)
            page.addView(status)

            val squadRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val artQueue = mutableListOf<Pair<ImageView, String>>()
            val tileW = if (round.squad.size >= 6) 128 else 144
            val imgSize = if (round.squad.size >= 6) 110 else 124
            for (g in round.squad) {
                val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                artQueue.add(img to g.imageKey)
                val card = LinearLayout(host.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(host.dp(8), host.dp(8), host.dp(8), host.dp(8))
                    background = UiHelpers.roundedBox(host.context, Color.parseColor("#131D38"), Color.parseColor("#2A3E70"), 2, 16)
                    addView(img, LinearLayout.LayoutParams(host.dp(imgSize), host.dp(imgSize)))
                    addView(text(host, g.name, 14f, "#F8FAFC").apply {
                        setPadding(0, host.dp(6), 0, 0)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    })
                }
                squadRow.addView(card, LinearLayout.LayoutParams(host.dp(tileW), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(host.dp(6), 0, host.dp(6), 0)
                })
            }
            page.addView(squadRow)

            fun goGuess() {
                if (myToken != roundToken || !game.studying) return
                game.startGuessing()
                host.sounds.playDirectionTone(DpadDirection.RIGHT)
                renderGuessPhase()
            }

            val readyBtn = Button(host.context).apply {
                text = "⚡  I'm Ready! (OK)"
                isAllCaps = false
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#070B16"))
                setPadding(host.dp(28), host.dp(10), host.dp(28), host.dp(10))
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(
                    host.context,
                    normalFill = GOLD,
                    focusedFill = Color.parseColor("#FDE68A"),
                    normalStroke = Color.parseColor("#D97706"),
                    focusedStroke = Color.WHITE,
                    radiusDp = 16
                )
                UiHelpers.attachTvFocusScale(this, 1.05f)
                setOnClickListener { goGuess() }
            }
            page.addView(readyBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = host.dp(6) })

            host.contentContainer.addView(page)
            readyBtn.post { readyBtn.requestFocus() }
            host.loadTiles(artQueue, "gonzo-flash-study")

            var secsLeft = 6
            val tick = object : Runnable {
                override fun run() {
                    if (myToken != roundToken || !game.studying || host.isDestroyed()) return
                    secsLeft--
                    if (secsLeft <= 0) {
                        goGuess()
                    } else {
                        title.text = "Memorize all ${round.squad.size} Gonzos!  (${secsLeft}s)"
                        host.handler.postDelayed(this, 1000L)
                    }
                }
            }
            host.handler.postDelayed(tick, 1000L)
        }

        renderStudyPhase()
    }

    // =========================================================================
    // 5. Gonzo Scramble — Pick the scrambled letters to spell the Gonzo!
    // =========================================================================
    fun showGonzoScramble(host: GonzoMiniGameHost, seed: Long, today: LocalDate) {
        host.handler.removeCallbacksAndMessages(null)
        val game = GonzoScrambleEngine.deal(seed)

        fun renderWord() {
            host.contentContainer.removeAllViews()
            val sw = game.currentWord
            val page = host.newPage()
            page.addView(host.buildHeader("GONZO SCRAMBLE", Color.parseColor("#A78BFA"), today))

            val status = text(
                host,
                "Word ${game.roundIndex + 1}/${game.words.size}   ·   Spell this Gonzo's name!   ·   Misses left: ${GonzoScrambleEngine.MAX_MISSES - game.misses}",
                15f,
                "#A78BFA"
            )
            page.addView(status)

            // Hero card: Portrait + Blanks
            val img = ImageView(host.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val templateText = text(host, game.displayTemplate(), 34f, "#FDE68A", Gravity.START).apply {
                letterSpacing = 0.08f
            }
            val heroCard = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(host.dp(24), host.dp(14), host.dp(24), host.dp(14))
                background = UiHelpers.roundedBox(host.context, Color.parseColor("#131D38"), Color.parseColor("#A78BFA"), 2, 20)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = host.dp(10) }
                addView(img, LinearLayout.LayoutParams(host.dp(132), host.dp(132)).apply { marginEnd = host.dp(26) })
                addView(templateText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            page.addView(heroCard)

            val feedback = banner(host, "Pick the letters in order with the arrows and press OK!")
            page.addView(feedback)

            // Scrambled letter tiles
            val tilesRow = LinearLayout(host.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val tileSize = if (sw.tiles.size >= 9) host.dp(64) else host.dp(74)
            val tileButtons = mutableListOf<Button>()

            sw.tiles.forEachIndexed { tileIdx, ch ->
                val btn = Button(host.context).apply {
                    text = ch.toString()
                    isAllCaps = false
                    textSize = if (sw.tiles.size >= 9) 24f else 28f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#F8FAFC"))
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, 0)
                    isFocusable = true
                    isFocusableInTouchMode = false
                    background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = Color.parseColor("#A78BFA"), radiusDp = 16)
                    UiHelpers.attachTvFocusScale(this, 1.08f)
                    setOnClickListener {
                        when (game.pickTile(tileIdx)) {
                            ScramblePickResult.IGNORED -> Unit
                            ScramblePickResult.CORRECT_LETTER -> {
                                alpha = 0.25f
                                isFocusable = false
                                templateText.text = game.displayTemplate()
                                host.sounds.playDirectionTone(DpadDirection.UP)
                                setBanner(host, feedback, "Nice! Keep spelling...", good = true)
                                val nextOpen = tileButtons.indices.firstOrNull { !game.isTileUsed(it) }
                                if (nextOpen != null) tileButtons[nextOpen].requestFocus()
                            }
                            ScramblePickResult.WORD_SOLVED -> {
                                alpha = 0.25f
                                isFocusable = false
                                templateText.text = game.displayTemplate()
                                host.sounds.playRoundCleared()
                                setBanner(host, feedback, "★ Awesome! That's ${sw.gonzo.name}!", good = true)
                                host.handler.postDelayed({ if (game.advance()) renderWord() }, 1400L)
                            }
                            ScramblePickResult.WON -> {
                                alpha = 0.25f
                                isFocusable = false
                                templateText.text = game.displayTemplate()
                                host.sounds.playVictory()
                                host.starfield.burstConfetti()
                                setBanner(host, feedback, "★ You spelled every Gonzo!", good = true)
                                host.handler.postDelayed({
                                    host.onWin(today, "Spelling champ! You unscrambled all ${game.wordsSolved} Gonzo names with ${game.misses} ${pluralMiss(game.misses)}!")
                                }, 1200L)
                            }
                            ScramblePickResult.MISS -> {
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                status.text = "Word ${game.roundIndex + 1}/${game.words.size}   ·   Spell this Gonzo's name!   ·   Misses left: ${GonzoScrambleEngine.MAX_MISSES - game.misses}"
                                setBanner(host, feedback, "Not '$ch' next! Try another letter or press down for a free hint.", good = false)
                            }
                            ScramblePickResult.LOST -> {
                                host.sounds.playWrong()
                                UiHelpers.shakeView(this)
                                setBanner(host, feedback, "Out of misses! That was ${sw.gonzo.name}. Fresh scramble coming...", good = false)
                                host.handler.postDelayed({ showGonzoScramble(host, System.nanoTime(), today) }, 2100L)
                            }
                        }
                    }
                }
                tileButtons.add(btn)
                tilesRow.addView(btn, LinearLayout.LayoutParams(tileSize, tileSize).apply {
                    setMargins(host.dp(5), 0, host.dp(5), 0)
                })
            }
            page.addView(tilesRow)

            // Free next-letter hint button
            val hintBtn = Button(host.context).apply {
                text = "💡  Next Letter Hint (free)"
                isAllCaps = false
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#FDE68A"))
                setPadding(host.dp(18), host.dp(4), host.dp(18), host.dp(4))
                minHeight = host.dp(34)
                minimumHeight = host.dp(34)
                isFocusable = true
                isFocusableInTouchMode = false
                background = UiHelpers.focusableButtonBackground(host.context, focusedStroke = GOLD, radiusDp = 12)
                setOnClickListener {
                    if (!game.isOver && !game.roundResolved) {
                        setBanner(host, feedback, "💡 The next letter is '${game.nextLetter}'!", good = false)
                        val matchIdx = sw.tiles.indices.firstOrNull { !game.isTileUsed(it) && sw.tiles[it] == game.nextLetter }
                        if (matchIdx != null) tileButtons[matchIdx].requestFocus()
                    }
                }
            }
            page.addView(hintBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                host.dp(36)
            ))

            host.contentContainer.addView(page)
            tileButtons.firstOrNull()?.post { tileButtons.first().requestFocus() }
            host.loadTiles(listOf(img to sw.gonzo.imageKey), "gonzo-scramble-art")
        }

        renderWord()
    }

    // -------------------------------------------------------------------------
    // Shared visual helpers
    // -------------------------------------------------------------------------
    internal fun text(
        host: GonzoMiniGameHost,
        value: String,
        sizeSp: Float,
        colorHex: String,
        gravity: Int = Gravity.CENTER
    ) = TextView(host.context).apply {
        text = value
        textSize = sizeSp
        setTextColor(Color.parseColor(colorHex))
        setTypeface(null, Typeface.BOLD)
        this.gravity = gravity
        setPadding(0, host.dp(3), 0, host.dp(3))
    }

    internal fun banner(host: GonzoMiniGameHost, initial: String) = TextView(host.context).apply {
        text = initial
        textSize = 15f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.parseColor("#E2E8F0"))
        gravity = Gravity.CENTER
        setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(8))
        background = UiHelpers.roundedBox(host.context, Color.parseColor("#131D38"), Color.parseColor("#2A3E70"), 2, 14)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = host.dp(8) }
    }

    internal fun setBanner(host: GonzoMiniGameHost, view: TextView, msg: String, good: Boolean) {
        view.text = msg
        if (good) {
            view.setTextColor(Color.parseColor("#D1FAE5"))
            view.background = UiHelpers.roundedBox(host.context, Color.parseColor("#0C2A24"), GREEN, 2, 14)
        } else {
            view.setTextColor(Color.parseColor("#FEF3C7"))
            view.background = UiHelpers.roundedBox(host.context, Color.parseColor("#2D2410"), Color.parseColor("#F59E0B"), 2, 14)
        }
    }

    internal fun pluralMiss(misses: Int) = if (misses == 1) "miss" else "misses"
}
