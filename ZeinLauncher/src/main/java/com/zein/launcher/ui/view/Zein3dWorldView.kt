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
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private var customBg: Bitmap? = null
    private var checkedImg = false
    private var t = 0f
    private val petals = Array(26) { i ->
        floatArrayOf(((i * 41 + 11) % 100) / 100f, ((i * 67 + 5) % 100) / 100f, 2.5f + (i % 3) * 1.3f)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.01f

        if (!checkedImg) {
            checkedImg = true
            val id = resources.getIdentifier("zein_bg_world", "drawable", context.packageName)
            if (id != 0) {
                val opts = BitmapFactory.Options().apply { inScaled = false }
                customBg = BitmapFactory.decodeResource(resources, id, opts)
            }
        }

        val img = customBg
        if (img != null) {
            val scale = maxOf(w * 1.06f / img.width, h * 1.06f / img.height)
            val dw = img.width * scale
            val dh = img.height * scale
            val dx = (w - dw) / 2f + sin(t * 0.45f) * (dw - w) * 0.35f
            val dy = (h - dh) / 2f + cos(t * 0.30f) * (dh - h) * 0.25f
            cv.drawBitmap(img, null, RectF(dx, dy, dx + dw, dy + dh), bgPaint)

            // Subtle bottom gradient para laging malinaw ang ACTIVE INSTANCE text
            p.shader = LinearGradient(
                0f, h * 0.62f, 0f, h,
                0x00040811, 0x88040811.toInt(),
                Shader.TileMode.CLAMP
            )
            cv.drawRect(0f, h * 0.62f, w, h, p)
            p.shader = null
        } else {
            cv.drawColor(0xFF0A1424.toInt())
        }

        // Gentle falling cherry blossom petals
        petals.forEachIndexed { idx, pt ->
            val px = ((pt[0] + t * 0.022f * (if (idx % 2 == 0) 1f else -0.45f)) % 1f + 1f) % 1f * w
            val py = ((pt[1] + t * 0.026f) % 1f + 1f) % 1f * h
            p.color = if (idx % 4 == 0) 0x66FFFFFF else 0x99FFB7D5.toInt()
            cv.drawCircle(px, py, pt[2], p)
        }

        postInvalidateDelayed(33L)
    }
}
