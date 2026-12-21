package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class ZeinParticleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var radius: Float,
        var alpha: Int,
        var isWhite: Boolean,
        var phase: Float
    )

    private val particles = ArrayList<Particle>(58)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.4f
    }

    private var lastFrameNanos = 0L
    private var animTime = 0f
    private var isAnimating = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        bgPaint.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(
                Color.parseColor("#030D17"),
                Color.parseColor("#062038"),
                Color.parseColor("#0A3352")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        orbPaint.shader = RadialGradient(
            w * 0.72f, h * 0.35f, maxOf(w, h) * 0.55f,
            intArrayOf(
                Color.parseColor("#3300E5FF"),
                Color.parseColor("#1222D3EE"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        if (particles.isEmpty()) {
            val rnd = Random(System.currentTimeMillis())
            repeat(58) { i ->
                particles.add(
                    Particle(
                        x = rnd.nextFloat() * w,
                        y = rnd.nextFloat() * h,
                        vx = (rnd.nextFloat() - 0.5f) * 28f,
                        vy = -(14f + rnd.nextFloat() * 34f),
                        radius = 2.2f + rnd.nextFloat() * 4.5f,
                        alpha = 110 + rnd.nextInt(140),
                        isWhite = i % 3 == 0,
                        phase = rnd.nextFloat() * 6.28f
                    )
                )
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnim()
    }

    override fun onDetachedFromWindow() {
        stopAnim()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isAttachedToWindow) startAnim() else stopAnim()
    }

    private fun startAnim() {
        if (!isAnimating) {
            isAnimating = true
            lastFrameNanos = System.nanoTime()
            postInvalidateOnAnimation()
        }
    }

    private fun stopAnim() {
        isAnimating = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        animTime += dt

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        canvas.drawRect(0f, 0f, w, h, orbPaint)

        val maxLinkDist = minOf(w, h) * 0.24f
        val count = particles.size

        for (i in 0 until count) {
            val p = particles[i]
            p.x += (p.vx + sin(animTime * 1.3f + p.phase) * 10f) * dt
            p.y += p.vy * dt

            if (p.y < -24f) {
                p.y = h + 24f
                p.x = (p.x + w * 0.37f) % w
            }
            if (p.x < -24f) p.x = w + 24f
            if (p.x > w + 24f) p.x = -24f
        }

        for (i in 0 until count) {
            val a = particles[i]
            for (j in i + 1 until count) {
                val b = particles[j]
                val dist = hypot(a.x - b.x, a.y - b.y)
                if (dist < maxLinkDist) {
                    val lineAlpha = ((1f - dist / maxLinkDist) * 48f).toInt()
                    linePaint.color = if (a.isWhite && b.isWhite) {
                        Color.argb(lineAlpha, 255, 255, 255)
                    } else {
                        Color.argb(lineAlpha, 34, 211, 238)
                    }
                    canvas.drawLine(a.x, a.y, b.x, b.y, linePaint)
                }
            }
        }

        for (i in 0 until count) {
            val p = particles[i]
            val pulse = (0.78f + 0.22f * sin(animTime * 2.2f + p.phase))
            val curAlpha = (p.alpha * pulse).toInt().coerceIn(30, 255)

            if (p.isWhite) {
                glowPaint.color = Color.argb((curAlpha * 0.28f).toInt(), 224, 247, 250)
                corePaint.color = Color.argb(curAlpha, 255, 255, 255)
            } else {
                glowPaint.color = Color.argb((curAlpha * 0.32f).toInt(), 0, 229, 255)
                corePaint.color = Color.argb(curAlpha, 103, 232, 249)
            }

            canvas.drawCircle(p.x, p.y, p.radius * 2.7f, glowPaint)
            canvas.drawCircle(p.x, p.y, p.radius, corePaint)
        }

        if (isAnimating && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }
}
