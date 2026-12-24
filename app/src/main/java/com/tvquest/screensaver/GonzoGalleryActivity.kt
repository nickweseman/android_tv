package com.tvquest.screensaver

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.tvquest.screensaver.engine.GonzoCharacter
import com.tvquest.screensaver.engine.GonzoRoster
import com.tvquest.screensaver.engine.GonzoTier
import com.tvquest.screensaver.ui.GonzoArt
import com.tvquest.screensaver.ui.StarfieldConfettiView
import com.tvquest.screensaver.ui.UiHelpers
import kotlin.concurrent.thread

/** Every Gonzo on one screen, grouped by rarity. D-pad moves between tiles, Back closes. */
class GonzoGalleryActivity : AppCompatActivity() {

    private val pendingArt = mutableListOf<Pair<ImageView, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#070B16")) }
        root.addView(StarfieldConfettiView(this), matchParent())

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(16), dp(28), dp(14))
            clipChildren = false
            clipToPadding = false
        }
        val total = GonzoRoster.officialTiers.sumOf { it.gonzos.size }
        page.addView(label("🌟  ALL THE GONZOS  ·  $total Gonzos, ${GonzoRoster.officialTiers.size} tiers", 22f, "#F472B6"))

        var firstTile: View? = null
        for (rowTiers in GonzoRoster.galleryRows) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
            }
            rowTiers.forEachIndexed { index, tier ->
                val group = buildTier(tier) { if (firstTile == null) firstTile = it }
                row.addView(group, LinearLayout.LayoutParams(wrap, wrap).apply {
                    if (index > 0) marginStart = dp(10)
                })
            }
            page.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }

        root.addView(page, matchParent())
        setContentView(root)
        firstTile?.let { tile -> tile.post { tile.requestFocus() } }
        loadArt()
    }

    private fun buildTier(tier: GonzoTier, onTile: (View) -> Unit): LinearLayout {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            clipChildren = false
            clipToPadding = false
            background = UiHelpers.roundedBox(
                this@GonzoGalleryActivity,
                fillColor = Color.parseColor("#121B35"),
                strokeColor = Color.parseColor(tier.colorHex),
                strokeWidthDp = 2,
                radiusDp = 12
            )
        }
        group.addView(label(tier.name.uppercase(), 13f, tier.colorHex).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(4))
        })
        val tiles = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        for (gonzo in tier.gonzos) {
            val tile = buildTile(gonzo, tier.colorHex)
            onTile(tile)
            tiles.addView(tile, LinearLayout.LayoutParams(dp(TILE_WIDTH), wrap))
        }
        group.addView(tiles)
        return group
    }

    private fun buildTile(gonzo: GonzoCharacter, colorHex: String): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            isFocusable = true
            contentDescription = gonzo.name
            background = UiHelpers.focusableButtonBackground(
                this@GonzoGalleryActivity,
                normalFill = Color.TRANSPARENT,
                normalStroke = Color.TRANSPARENT,
                focusedStroke = Color.parseColor(colorHex),
                radiusDp = 10
            )
            UiHelpers.attachTvFocusScale(this, 1.3f)
        }
        val artSize = LinearLayout.LayoutParams(dp(ART_SIZE), dp(ART_SIZE))
        if (gonzo.imageKey.isNotEmpty()) {
            val art = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            pendingArt.add(art to gonzo.imageKey)
            tile.addView(art, artSize)
        } else {
            tile.addView(label("?\nComing soon", 11f, colorHex).apply {
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#0B1226"))
            }, artSize)
        }
        tile.addView(label(gonzo.name, 10f, "#F8FAFC").apply {
            gravity = Gravity.CENTER
            setLines(2)
            ellipsize = TextUtils.TruncateAt.END
        })
        return tile
    }

    private fun loadArt() {
        val work = pendingArt.toList()
        thread(name = "gonzo-gallery-art") {
            for ((view, imageKey) in work) {
                if (isDestroyed) return@thread
                val bitmap = GonzoArt.decodeTile(resources, imageKey)
                runOnUiThread { view.setImageBitmap(bitmap) }
            }
        }
    }

    private fun label(value: String, sizeSp: Float, colorHex: String) = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(Color.parseColor(colorHex))
        setTypeface(null, Typeface.BOLD)
        includeFontPadding = false
    }

    private fun matchParent() = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT
    )

    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(value: Int): Int = UiHelpers.dp(this, value)

    private companion object {
        const val TILE_WIDTH = 71
        const val ART_SIZE = 65
    }
}
