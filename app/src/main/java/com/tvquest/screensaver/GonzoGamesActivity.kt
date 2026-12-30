package com.tvquest.screensaver

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.tvquest.screensaver.data.RemoteConfigStore
import com.tvquest.screensaver.engine.ChallengeType
import com.tvquest.screensaver.ui.StarfieldConfettiView
import com.tvquest.screensaver.ui.UiHelpers

/**
 * TV picker showing ONLY the Gonzo mini-games enabled by the parent in Parent Admin.
 * Disabled games stay completely hidden so parents can unlock them one at a time.
 */
class GonzoGamesActivity : AppCompatActivity() {

    private data class GameCard(val type: ChallengeType, val icon: String, val title: String, val tagline: String, val colorHex: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = RemoteConfigStore(this).loadCached()
        val enabled = cfg.enabledGonzoMiniGames()
        if (enabled.isEmpty()) {
            finish()
            return
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#070B16")) }
        root.addView(
            StarfieldConfettiView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(56), dp(28), dp(56), dp(24))
            clipChildren = false
            clipToPadding = false
        }

        page.addView(TextView(this).apply {
            text = "🕹  GONZO GAMES"
            textSize = 34f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F472B6"))
        })
        page.addView(TextView(this).apply {
            text = "Pick a Gonzo game to play! Press Back to return."
            textSize = 16f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4), 0, dp(18))
        })

        val meta = mapOf(
            ChallengeType.MEMORY_MATCH to GameCard(ChallengeType.MEMORY_MATCH, "🃏", "Gonzo Match", "Flip cards to find matching Gonzo pairs", "#F472B6"),
            ChallengeType.GONZO_HUNT to GameCard(ChallengeType.GONZO_HUNT, "🔍", "Gonzo Hunt", "Spot 10 named Gonzos on the board", "#F472B6"),
            ChallengeType.GONZO_BATTLE to GameCard(ChallengeType.GONZO_BATTLE, "⚔️", "Gonzo Battle", "2 Gonzos face off — pick who is rarer", "#FBBF24"),
            ChallengeType.GONZO_IMPOSTOR to GameCard(ChallengeType.GONZO_IMPOSTOR, "🕵️", "Gonzo Impostor", "3 share a tier — find the 1 odd one out", "#F472B6"),
            ChallengeType.GONZO_LINEUP to GameCard(ChallengeType.GONZO_LINEUP, "📶", "Gonzo Lineup", "Sort 4 Gonzos from rarest to common", "#38BDF8"),
            ChallengeType.GONZO_FLASH to GameCard(ChallengeType.GONZO_FLASH, "⚡", "Gonzo Flash", "Memorize the squad, catch who vanished", "#FBBF24"),
            ChallengeType.GONZO_SCRAMBLE to GameCard(ChallengeType.GONZO_SCRAMBLE, "🔤", "Gonzo Scramble", "Pick scrambled letters to spell the Gonzo", "#A78BFA"),
            ChallengeType.GONZO_ZOOM to GameCard(ChallengeType.GONZO_ZOOM, "🔬", "Gonzo Zoom", "Name the Gonzo from a close-up", "#38BDF8"),
            ChallengeType.GONZO_BOP to GameCard(ChallengeType.GONZO_BOP, "🔨", "Gonzo Bop", "Bop Gonzos fast, but not Evil Gonzo", "#34D399"),
            ChallengeType.GONZO_SHUFFLE to GameCard(ChallengeType.GONZO_SHUFFLE, "🎁", "Gonzo Shuffle", "Follow the box where Gonzo hides", "#FBBF24"),
            ChallengeType.GONZO_PUZZLE to GameCard(ChallengeType.GONZO_PUZZLE, "🧱", "Gonzo Puzzle", "Swap the pieces to fix the picture", "#A78BFA"),
            ChallengeType.GONZO_MAZE to GameCard(ChallengeType.GONZO_MAZE, "🍕", "Gonzo Maze", "Steer a hungry Gonzo to the pizza", "#F472B6"),
            ChallengeType.GONZO_CATCH to GameCard(ChallengeType.GONZO_CATCH, "🧺", "Gonzo Catch", "Catch falling Gonzos, dodge Evil Gonzo", "#34D399"),
            ChallengeType.GONZO_TWIN to GameCard(ChallengeType.GONZO_TWIN, "👯", "Gonzo Twin", "Spot the 1 Gonzo on both boards", "#38BDF8"),
            ChallengeType.GONZO_CODE to GameCard(ChallengeType.GONZO_CODE, "🔐", "Gonzo Code", "Crack the secret 3-Gonzo lineup", "#A78BFA"),
            ChallengeType.GONZO_TRAIL to GameCard(ChallengeType.GONZO_TRAIL, "🌉", "Gonzo Trail", "Remember the glowing path to the pizza", "#FBBF24"),
            ChallengeType.GONZO_SPIN to GameCard(ChallengeType.GONZO_SPIN, "🎯", "Gonzo Spin", "Stop the light on the target Gonzo", "#F472B6")
        )

        val cards = enabled.mapNotNull { meta[it] }
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (cards.size > 12) Gravity.TOP else Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }

        val cols = if (cards.size <= 4) 2 else if (cards.size <= 6) 3 else 4
        val small = cols == 4 // 4 columns with ScrollView support so 13-17+ games never clip on 540dp screens
        var firstCard: View? = null
        for (rowItems in cards.chunked(cols)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
            }
            rowItems.forEachIndexed { idx, item ->
                val accent = Color.parseColor(item.colorHex)
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(if (small) 10 else 20), dp(10), dp(if (small) 10 else 20), dp(10))
                    isFocusable = true
                    isClickable = true
                    background = UiHelpers.focusableButtonBackground(
                        this@GonzoGamesActivity,
                        focusedStroke = accent,
                        radiusDp = 20
                    )
                    UiHelpers.attachTvFocusScale(this, 1.05f)
                    addView(TextView(this@GonzoGamesActivity).apply {
                        text = "${item.icon}  ${item.title}"
                        textSize = if (small) 17f else 21f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#F8FAFC"))
                        gravity = Gravity.CENTER
                    })
                    addView(TextView(this@GonzoGamesActivity).apply {
                        text = item.tagline
                        textSize = if (small) 13f else 14f
                        setTextColor(Color.parseColor("#CBD5E1"))
                        gravity = Gravity.CENTER
                        setPadding(0, dp(6), 0, 0)
                    })
                    setOnClickListener {
                        startActivity(
                            Intent(this@GonzoGamesActivity, QuestPreviewActivity::class.java)
                                .putExtra(QuestPreviewActivity.EXTRA_BONUS_TYPE, item.type.name)
                        )
                    }
                }
                if (firstCard == null) firstCard = tile
                row.addView(tile, LinearLayout.LayoutParams(0, dp(if (small) 108 else 126), 1f).apply {
                    if (idx > 0) marginStart = dp(14)
                })
            }
            grid.addView(row)
        }

        if (cards.size > 12) {
            val scroller = ScrollView(this).apply {
                isFillViewport = true
                clipChildren = false
                clipToPadding = false
                isVerticalScrollBarEnabled = true
                addView(grid, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            page.addView(scroller, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            page.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        root.addView(
            page,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(root)
        firstCard?.let { it.post { it.requestFocus() } }
    }

    private fun dp(value: Int): Int = UiHelpers.dp(this, value)
}
