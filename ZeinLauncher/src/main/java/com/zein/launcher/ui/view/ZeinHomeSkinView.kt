package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

class ZeinHomeSkinView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null
) : View(c, a) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val bp = Paint().apply { isFilterBitmap = false }
    private var name = "Player"
    private var head: Bitmap? = null
    private var t = 0f

    fun setPlayer(n: String?, bmp: Bitmap?) {
        if (!n.isNullOrBlank()) name = n
        if (bmp != null) head = bmp
        invalidate()
    }
    private fun box(cv: Canvas, x: Float, y: Float, w: Float, h: Float, f: Int, s: Int) {
        p.color = f; cv.drawRect(x, y, x + w, y + h, p)
        p.color = s; cv.drawRect(x + w, y - w * 0.12f, x + w * 1.18f, y + h - w * 0.12f, p)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.04f
        val bob = sin(t) * (h * 0.008f)
        val cx = w * 0.47f
        val u = (h * 0.16f).coerceAtMost(w * 0.34f)
        tp.textSize = (h * 0.07f).coerceIn(20f, 32f)
        val tw = tp.measureText(name) + 28f
        val ny = 8f + bob
        p.color = 0x88000000.toInt()
        cv.drawRoundRect(cx - tw / 2f, ny, cx + tw / 2f, ny + 38f, 10f, 10f, p)
        cv.drawText(name, cx, ny + 28f, tp)
        val hy = ny + 48f
        val bmp = head
        if (bmp != null) {
            cv.drawBitmap(bmp, null, RectF(cx - u / 2f, hy, cx + u / 2f, hy + u), bp)
            p.color = 0x33000000
            cv.drawRect(cx + u / 2f, hy - u * 0.1f, cx + u * 0.68f, hy + u * 0.9f, p)
        } else {
            box(cv, cx - u / 2f, hy, u, u, 0xFF93C5FD.toInt(), 0xFF60A5FA.toInt())
        }
        val by = hy + u
        box(cv, cx - u * 0.5f, by, u, u * 1.45f, 0xFFF8FAFC.toInt(), 0xFFCBD5E1.toInt())
        box(cv, cx - u * 0.98f, by, u * 0.46f, u * 1.4f, 0xFFF1F5F9.toInt(), 0xFFCBD5E1.toInt())
        box(cv, cx + u * 0.52f, by, u * 0.46f, u * 1.4f, 0xFFE2E8F0.toInt(), 0xFF94A3B8.toInt())
        val ly = by + u * 1.46f
        box(cv, cx - u * 0.48f, ly, u * 0.46f, u * 1.35f, 0xFFF1F5F9.toInt(), 0xFFCBD5E1.toInt())
        box(cv, cx + u * 0.02f, ly, u * 0.46f, u * 1.35f, 0xFFE2E8F0.toInt(), 0xFF94A3B8.toInt())
        postInvalidateOnAnimation()
    }
}
