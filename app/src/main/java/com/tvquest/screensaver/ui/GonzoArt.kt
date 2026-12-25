package com.tvquest.screensaver.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tvquest.screensaver.R

/** Maps a Gonzo image key to its bundled cartoon. */
object GonzoArt {

    /** The source art is about 1024px, so shrink it for small tiles. Call off the main thread. */
    fun decodeTile(resources: Resources, imageKey: String, sampleSize: Int = 4): Bitmap? {
        val drawable = drawableFor(imageKey) ?: return null
        return BitmapFactory.decodeResource(
            resources, drawable, BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    }

    fun drawableFor(imageKey: String): Int? = when (imageKey) {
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
        "gonzo_prismarine" -> R.drawable.gonzo_prismarine
        // Rare Gonzos
        "gonzo_muscular" -> R.drawable.gonzo_muscular
        "gonzo_chef" -> R.drawable.gonzo_chef
        "gonzo_snacking" -> R.drawable.gonzo_snacking
        "gonzo_og" -> R.drawable.gonzo_og
        "gonzo_og_gonzo" -> R.drawable.gonzo_og_gonzo
        "gonzo_fake" -> R.drawable.gonzo_fake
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
}
