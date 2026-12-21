package com.tvquest.screensaver.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class StarfieldConfettiView(context: Context) : View(context) {

    private data class Star(
        var xFrac: Float,
        var yFrac: Float,
        val radius: Float,
        val phase: Float,
        val speed: Float,
        val color: Int
    )

    private data class Confetti(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val size: Float,
        val color: Int,
        var rotation: Float,
        val rotationSpeed: Float,
        var alpha: Int
    )

    private val bgPaint = Paint()
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val confettiPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val stars: List<Star>
    private val confetti = mutableListOf<Confetti>()
    private var running = false
    private var timeSec = 0f

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            timeSec += 0.033f
            updateConfetti()
            invalidate()
            postDelayed(this, 33L)
        }
    }

    init {
        val rng = Random(2026)
        val starColors = listOf(
            Color.parseColor("#E2E8F0"),
            Color.parseColor("#BAE6FD"),
            Color.parseColor("#FDE68A"),
            Color.parseColor("#DDD6FE")
        )
        stars = List(65) {
            Star(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radius = 1.6f + rng.nextFloat() * 3.0f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                speed = 0.6f + rng.nextFloat() * 1.4f,
                color = starColors[rng.nextInt(starColors.size)]
            )
        }
    }

    fun burstConfetti() {
        val w = width.coerceAtLeast(1280).toFloat()
        val h = height.coerceAtLeast(720).toFloat()
        val rng = Random(System.nanoTime())
        val colors = listOf(
            Color.parseColor("#38BDF8"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#34D399"),
            Color.parseColor("#FB7185"),
            Color.parseColor("#A78BFA"),
            Color.parseColor("#F8FAFC")
        )
        confetti.clear()
        repeat(120) {
            val angle = rng.nextDouble(0.0, 2.0 * PI)
            val speed = 6f + rng.nextFloat() * 18f
            confetti.add(
                Confetti(
                    x = w * (0.25f + rng.nextFloat() * 0.5f),
                    y = h * (0.22f + rng.nextFloat() * 0.25f),
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed - 8f).toFloat(),
                    size = 8f + rng.nextFloat() * 12f,
                    color = colors[rng.nextInt(colors.size)],
                    rotation = rng.nextFloat() * 360f,
                    rotationSpeed = -12f + rng.nextFloat() * 24f,
                    alpha = 255
                )
            )
        }
    }

    fun clearConfetti() {
        confetti.clear()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#070B16"),
                Color.parseColor("#0E1730"),
                Color.parseColor("#080D1B")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        removeCallbacks(frameRunnable)
        post(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    private fun updateConfetti() {
        val iter = confetti.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.x += c.vx
            c.y += c.vy
            c.vy += 0.42f // gravity
            c.vx *= 0.99f
            c.rotation += c.rotationSpeed
            c.alpha = (c.alpha - 2).coerceAtLeast(0)
            if (c.alpha <= 0 || c.y > height + 80f) {
                iter.remove()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val w = width.toFloat()
        val h = height.toFloat()
        for (s in stars) {
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(timeSec * s.speed + s.phase))
            starPaint.color = s.color
            starPaint.alpha = (twinkle * 180).toInt().coerceIn(30, 210)
            canvas.drawCircle(s.xFrac * w, s.yFrac * h, s.radius, starPaint)
        }

        for (c in confetti) {
            confettiPaint.color = c.color
            confettiPaint.alpha = c.alpha
            canvas.save()
            canvas.translate(c.x, c.y)
            canvas.rotate(c.rotation)
            canvas.drawRect(-c.size / 2f, -c.size / 3f, c.size / 2f, c.size / 3f, confettiPaint)
            canvas.restore()
        }
    }
}
