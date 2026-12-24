package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

class Zein3dWorldView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null
) : View(c, a) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1806B6D4")
        strokeWidth = 1.5f
    }
    private var bgBmp: Bitmap? = null
    private var checkedImg = false
    private var t = 0f
    private val ridge = Path()
    private val stars = Array(28) { i ->
        floatArrayOf(((i * 37 + 13) % 100) / 100f, ((i * 53 + 7) % 100) / 100f, 1.5f + (i % 3) * 1.1f)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.01f

        if (!checkedImg) {
            checkedImg = true
            val id = resources.getIdentifier("zein_bg_world", "drawable", context.packageName)
            if (id != 0) bgBmp = BitmapFactory.decodeResource(resources, id)
        }

        val img = bgBmp
        if (img != null) {
            val scale = maxOf(w * 1.04f / img.width, h * 1.04f / img.height)
            val dw = img.width * scale; val dh = img.height * scale
            val dx = (w - dw) / 2f + sin(t * 0.6f) * (dw - w) * 0.3f
            val dy = (h - dh) / 2f
            cv.drawBitmap(img, null, RectF(dx, dy, dx + dw, dy + dh), p)
        } else {
            p.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.parseColor("#040811"), Color.parseColor("#09192C"), Color.parseColor("#082230"), Color.parseColor("#050B14")),
                floatArrayOf(0f, 0.45f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
            cv.drawRect(0f, 0f, w, h, p); p.shader = null

            p.shader = RadialGradient(
                w * (0.5f + 0.04f * sin(t)), h * 0.42f, w * 0.48f,
                intArrayOf(Color.parseColor("#2A06B6D4"), Color.parseColor("#0006B6D4")),
                null, Shader.TileMode.CLAMP
            )
            cv.drawCircle(w * 0.5f, h * 0.42f, w * 0.48f, p); p.shader = null

            p.color = Color.parseColor("#071320")
            ridge.reset()
            ridge.moveTo(0f, h * 0.68f)
            ridge.lineTo(w * 0.16f, h * 0.55f); ridge.lineTo(w * 0.32f, h * 0.63f)
            ridge.lineTo(w * 0.50f, h * 0.51f); ridge.lineTo(w * 0.68f, h * 0.62f)
            ridge.lineTo(w * 0.85f, h * 0.53f); ridge.lineTo(w, h * 0.64f)
            ridge.lineTo(w, h); ridge.lineTo(0f, h); ridge.close()
            cv.drawPath(ridge, p)

            val hy = h * 0.68f
            for (i in -6..6) {
                cv.drawLine(w * 0.5f + i * (w * 0.045f), hy, w * 0.5f + i * (w * 0.14f), h, gridPaint)
            }
            for (r in 1..4) {
                val ry = hy + (h - hy) * (r * r / 16f)
                cv.drawLine(0f, ry, w, ry, gridPaint)
            }
        }

        stars.forEachIndexed { idx, s ->
            val sx = ((s[0] + t * 0.02f * (if (idx % 2 == 0) 1f else -0.6f)) % 1f + 1f) % 1f * w
            val sy = ((s[1] - t * 0.03f) % 1f + 1f) % 1f * h
            p.color = if (idx % 3 == 0) Color.parseColor("#6610B981") else Color.parseColor("#6622D3EE")
            cv.drawCircle(sx, sy, s[2], p)
        }

        p.shader = LinearGradient(0f, h * 0.55f, 0f, h, Color.parseColor("#00040811"), Color.parseColor("#CC040811"), Shader.TileMode.CLAMP)
        cv.drawRect(0f, h * 0.55f, w, h, p); p.shader = null
        postInvalidateDelayed(33L)
    }
}
