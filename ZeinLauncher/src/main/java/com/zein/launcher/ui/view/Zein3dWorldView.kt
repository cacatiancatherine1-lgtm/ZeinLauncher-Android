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
    private val pxPaint = Paint().apply { isFilterBitmap = false }
    private var worldBmp: Bitmap? = null
    private var customBg: Bitmap? = null
    private var checkedImg = false
    private var t = 0f
    private val petals = Array(30) { i ->
        floatArrayOf(((i * 41 + 11) % 100) / 100f, ((i * 67 + 5) % 100) / 100f, 3f + (i % 3) * 1.5f)
    }

    private fun texBlock(c1: Int, c2: Int, c3: Int, topEdge: Int = 0): Bitmap {
        val b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        for (y in 0 until 16) for (x in 0 until 16) {
            val h = (x * 73 + y * 37 + x * y) and 7
            val col = when {
                topEdge != 0 && (y < 3 || (y == 3 && h < 4)) -> topEdge
                h < 3 -> c1
                h < 6 -> c2
                else -> c3
            }
            b.setPixel(x, y, col)
        }
        return b
    }

    private fun drawCube(cv: Canvas, top: Bitmap, front: Bitmap, side: Bitmap, x: Float, y: Float, w: Float, h: Float, dx: Float, dy: Float) {
        cv.drawBitmap(front, null, RectF(x, y, x + w, y + h), pxPaint)
        val topPath = Path().apply { moveTo(x, y); lineTo(x + dx, y - dy); lineTo(x + w + dx, y - dy); lineTo(x + w, y); close() }
        cv.save(); cv.clipPath(topPath)
        cv.drawBitmap(top, null, RectF(x, y - dy, x + w + dx, y), pxPaint)
        cv.restore()
        val sidePath = Path().apply { moveTo(x + w, y); lineTo(x + w + dx, y - dy); lineTo(x + w + dx, y + h - dy); lineTo(x + w, y + h); close() }
        cv.save(); cv.clipPath(sidePath)
        cv.drawBitmap(side, null, RectF(x + w, y - dy, x + w + dx, y + h), pxPaint)
        p.color = 0x44000000; cv.drawPath(sidePath, p)
        cv.restore()
    }

    private fun buildWorldBitmap(): Bitmap {
        val w = 960f; val h = 540f
        val bmp = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)

        p.shader = LinearGradient(0f, 0f, 0f, h * 0.7f, intArrayOf(0xFF0A1B33.toInt(), 0xFF28557A.toInt(), 0xFFE6B88A.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p); p.shader = null

        p.shader = RadialGradient(w * 0.34f, h * 0.28f, w * 0.45f, intArrayOf(0xCCFFF4D2.toInt(), 0x44FFD480.toInt(), 0x00FFD480.toInt()), null, Shader.TileMode.CLAMP)
        cv.drawCircle(w * 0.34f, h * 0.28f, w * 0.45f, p); p.shader = null

        val stone = texBlock(0xFF525E6B.toInt(), 0xFF647280.toInt(), 0xFF47525E.toInt())
        val snow = texBlock(0xFFEAF2FA.toInt(), 0xFFD8E6F3.toInt(), 0xFFFFFFFF.toInt())
        val grassT = texBlock(0xFF4D8F3B.toInt(), 0xFF5DA347.toInt(), 0xFF417B31.toInt())
        val dirtS = texBlock(0xFF6E4B32.toInt(), 0xFF7D563A.toInt(), 0xFF5C3E29.toInt(), 0xFF5DA347.toInt())
        val water = texBlock(0xFF1E6FA8.toInt(), 0xFF2782BD.toInt(), 0xFF3A98D1.toInt())
        val log = texBlock(0xFF543927.toInt(), 0xFF442D1E.toInt(), 0xFF63442F.toInt())
        val oak = texBlock(0xFF2D5E29.toInt(), 0xFF387333.toInt(), 0xFF234D20.toInt())
        val cherry = texBlock(0xFFE89EB8.toInt(), 0xFFF4B6CC.toInt(), 0xFFD47E9E.toInt())

        // Distant Snow-Capped Voxel Mountains
        val peaks = listOf(180f to 160f, 340f to 220f, 700f to 140f, 840f to 200f)
        for ((px, topY) in peaks) {
            var y = 360f
            var span = 180f
            while (y >= topY) {
                val isSnow = y < topY + 46f
                drawCube(cv, if (isSnow) snow else stone, if (isSnow) snow else stone, stone, px - span / 2f, y, span, 28f, 16f, 10f)
                y -= 24f; span = (span - 24f).coerceAtLeast(36f)
            }
        }

        // Waterfall & River Valley
        for (wy in 220..390 step 22) drawCube(cv, water, water, water, 310f, wy.toFloat(), 36f, 24f, 10f, 6f)
        for (rx in 260..560 step 42) drawCube(cv, water, water, water, rx.toFloat(), 380f + (rx % 3) * 14f, 52f, 32f, 18f, 10f)

        // Foreground Voxel Terrain
        for (gx in -20..940 step 56) {
            val baseH = if (gx in 260..540) 430f else if (gx > 640) 355f else 375f
            var ty = 500f
            while (ty >= baseH) {
                drawCube(cv, grassT, dirtS, dirtS, gx.toFloat(), ty, 58f, 44f, 18f, 11f)
                ty -= 38f
            }
        }

        // Cherry Blossom & Oak Voxel Trees
        fun drawTree(tx: Float, ty: Float, leaf: Bitmap, sc: Float) {
            val u = 22f * sc
            drawCube(cv, log, log, log, tx, ty - u * 2.5f, u, u * 2.8f, u * 0.4f, u * 0.3f)
            drawCube(cv, leaf, leaf, leaf, tx - u * 1.4f, ty - u * 3.8f, u * 3.8f, u * 1.5f, u * 0.6f, u * 0.4f)
            drawCube(cv, leaf, leaf, leaf, tx - u * 0.8f, ty - u * 4.8f, u * 2.6f, u * 1.2f, u * 0.5f, u * 0.35f)
        }
        drawTree(170f, 375f, cherry, 1.15f)
        drawTree(80f, 375f, oak, 1.0f)
        drawTree(610f, 375f, cherry, 0.9f)
        drawTree(855f, 355f, cherry, 1.1f)
        drawTree(740f, 355f, oak, 0.95f)

        // 3D Clouds
        drawCube(cv, snow, snow, snow, 160f, 68f, 96f, 18f, 18f, 9f)
        drawCube(cv, snow, snow, snow, 620f, 52f, 120f, 20f, 20f, 10f)

        // Warm Sunlight Fog
        p.shader = LinearGradient(0f, h * 0.55f, 0f, h, 0x00050A14.toInt(), 0x99040811.toInt(), Shader.TileMode.CLAMP)
        cv.drawRect(0f, h * 0.55f, w, h, p); p.shader = null
        return bmp
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.012f

        if (!checkedImg) {
            checkedImg = true
            val id = resources.getIdentifier("zein_bg_world", "drawable", context.packageName)
            if (id != 0) customBg = BitmapFactory.decodeResource(resources, id)
            if (customBg == null) worldBmp = buildWorldBitmap()
        }

        val img = customBg ?: worldBmp
        if (img != null) {
            val scale = maxOf(w * 1.04f / img.width, h * 1.04f / img.height)
            val dw = img.width * scale; val dh = img.height * scale
            val dx = (w - dw) / 2f + sin(t * 0.5f) * (dw - w) * 0.35f
            val dy = (h - dh) / 2f
            cv.drawBitmap(img, null, RectF(dx, dy, dx + dw, dy + dh), p)
        }

        petals.forEachIndexed { idx, pt ->
            val px = ((pt[0] + t * 0.025f * (if (idx % 2 == 0) 1f else -0.5f)) % 1f + 1f) % 1f * w
            val py = ((pt[1] + t * 0.03f) % 1f + 1f) % 1f * h
            p.color = if (idx % 3 == 0) 0x8822D3EE.toInt() else 0xAAFFB7D5.toInt()
            cv.drawCircle(px, py, pt[2], p)
        }
        postInvalidateDelayed(33L)
    }
}
