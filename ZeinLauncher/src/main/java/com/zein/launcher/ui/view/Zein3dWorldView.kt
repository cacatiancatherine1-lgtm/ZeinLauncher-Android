package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class Zein3dWorldView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null
) : View(c, a) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val petals = Array(28) { i ->
        floatArrayOf((i * 37 % 100) / 100f, (i * 53 % 100) / 100f, 0.3f + (i % 5) * 0.14f)
    }

    private fun block(cv: Canvas, x: Float, y: Float, w: Float, h: Float, top: Int, side: Int) {
        p.color = side; cv.drawRect(x, y, x + w, y + h, p)
        p.color = top; cv.drawRect(x, y, x + w, y + h * 0.28f, p)
    }

    private fun tree(cv: Canvas, cx: Float, by: Float, s: Float, pink: Boolean) {
        p.color = 0xFF4A3728.toInt()
        cv.drawRect(cx - s * 0.14f, by - s * 0.9f, cx + s * 0.14f, by, p)
        val c1 = if (pink) 0xFFF9A8D4.toInt() else 0xFF2D5A27.toInt()
        val c2 = if (pink) 0xFFF472B6.toInt() else 0xFF1F451C.toInt()
        block(cv, cx - s * 0.65f, by - s * 1.45f, s * 1.3f, s * 0.55f, c1, c2)
        block(cv, cx - s * 0.42f, by - s * 1.85f, s * 0.84f, s * 0.45f, c1, c2)
    }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.012f
        val cam = sin(t * 0.4f) * 0.045f

        p.shader = LinearGradient(0f, 0f, 0f, h * 0.72f,
            intArrayOf(0xFF4B6B88.toInt(), 0xFFB8C7C4.toInt(), 0xFFF6D69E.toInt()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p); p.shader = null

        val sx = w * (0.34f - cam * 0.6f); val sy = h * 0.34f
        p.shader = RadialGradient(sx, sy, w * 0.32f,
            intArrayOf(0xFFFFFBE6.toInt(), 0x99FFE0A3.toInt(), 0x00FFE0A3.toInt()),
            null, Shader.TileMode.CLAMP)
        cv.drawCircle(sx, sy, w * 0.32f, p); p.shader = null

        for (i in 0..4) {
            val cx = ((i * 0.24f + t * 0.008f - cam * 0.4f) % 1.25f - 0.12f) * w
            val cy = h * (0.08f + (i % 3) * 0.055f)
            block(cv, cx, cy, w * 0.13f, h * 0.036f, 0xE6FFFFFF.toInt(), 0xB8CBD5E1.toInt())
        }

        for (i in 0..16) {
            val bx = (i / 16f) * w + cam * w * 0.22f - w * 0.05f
            val peak = 0.22f + 0.18f * sin(i * 0.9f + 1.1f) + 0.09f * cos(i * 1.7f)
            val bh = h * peak; val by = h * 0.72f - bh
            block(cv, bx, by, w / 12f, bh + h * 0.3f,
                if (peak > 0.34f) 0xFFE2E8F0.toInt() else 0xFF64748B.toInt(), 0xFF6C7A89.toInt())
        }

        val rw = w * 0.18f; val rx = w * (0.43f - cam * 0.55f)
        p.shader = LinearGradient(0f, h * 0.42f, 0f, h,
            0xFF3B82F6.toInt(), 0xFF1E3A5F.toInt(), Shader.TileMode.CLAMP)
        cv.drawRect(rx, h * 0.44f, rx + rw, h, p); p.shader = null

        for (i in 0..14) {
            val gx = (i / 14f) * w - cam * w * 0.75f - w * 0.05f
            val edge = if (i in 5..8) 0.78f else 0.56f + 0.08f * sin(i * 1.3f)
            block(cv, gx, h * edge, w / 10f, h * (1f - edge) + 8f,
                0xFF5F9A38.toInt(), 0xFF6B4F35.toInt())
        }

        tree(cv, w * (0.24f - cam * 0.8f), h * 0.71f, h * 0.13f, true)
        tree(cv, w * (0.55f - cam * 0.8f), h * 0.82f, h * 0.11f, true)
        tree(cv, w * (0.84f - cam * 0.8f), h * 0.73f, h * 0.12f, true)
        tree(cv, w * (0.14f - cam * 0.65f), h * 0.62f, h * 0.12f, false)
        tree(cv, w * (0.72f - cam * 0.65f), h * 0.64f, h * 0.11f, false)

        p.color = 0xCCFBCFE8.toInt()
        for (pt in petals) {
            pt[0] = (pt[0] + 0.0014f * pt[2]) % 1f
            pt[1] = (pt[1] + 0.0018f * pt[2]) % 1f
            cv.drawRect(pt[0] * w, pt[1] * h, pt[0] * w + 7f, pt[1] * h + 5f, p)
        }
        postInvalidateOnAnimation()
    }
}
