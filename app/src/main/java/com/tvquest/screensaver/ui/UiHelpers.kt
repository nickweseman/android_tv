package com.tvquest.screensaver.ui

import android.animation.ObjectAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.View

object UiHelpers {

    fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    fun roundedBox(
        context: Context,
        fillColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidthDp: Int = 0,
        radiusDp: Int = 18
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(fillColor)
            if (strokeWidthDp > 0) {
                setStroke(dp(context, strokeWidthDp), strokeColor)
            }
        }
    }

    fun focusableButtonBackground(
        context: Context,
        normalFill: Int = Color.parseColor("#182442"),
        focusedFill: Int = Color.parseColor("#243A6B"),
        normalStroke: Int = Color.parseColor("#2D4273"),
        focusedStroke: Int = Color.parseColor("#38BDF8"),
        disabledFill: Int = Color.parseColor("#111728"),
        radiusDp: Int = 18
    ): StateListDrawable {
        val focused = roundedBox(context, focusedFill, focusedStroke, strokeWidthDp = 4, radiusDp = radiusDp)
        val disabled = roundedBox(context, disabledFill, Color.parseColor("#232C44"), strokeWidthDp = 2, radiusDp = radiusDp)
        val normal = roundedBox(context, normalFill, normalStroke, strokeWidthDp = 2, radiusDp = radiusDp)

        return StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), disabled)
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), normal)
        }
    }

    fun attachTvFocusScale(view: View, scaleFocused: Float = 1.04f) {
        view.setOnFocusChangeListener { v, hasFocus ->
            val target = if (hasFocus) scaleFocused else 1.0f
            v.animate()
                .scaleX(target)
                .scaleY(target)
                .setDuration(130L)
                .start()
            v.elevation = if (hasFocus) 14f else 2f
        }
    }

    fun shakeView(view: View) {
        ObjectAnimator.ofFloat(view, "translationX", 0f, -18f, 18f, -14f, 14f, -8f, 8f, 0f).apply {
            duration = 380L
            start()
        }
    }

    fun pillColorStateList(normalColor: Int, focusedColor: Int): ColorStateList {
        return ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_focused),
                intArrayOf()
            ),
            intArrayOf(focusedColor, normalColor)
        )
    }
}
