package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.zein.launcher.feature.accounts.AccountsManager
import com.zein.launcher.utils.path.PathManager
import java.io.File
import kotlin.math.*

class ZeinHomeSkinView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null
) : View(c, a) {

    private val polyMatrix = Matrix()
    private val bmpPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private var name = "Player"
    private var skinBmp: Bitmap? = null
    private var loadedUuid: String? = null
    private var yaw = -0.34f
    private var downX = 0f
    private var moved = false
    private var t = 0f

    private data class Face(
        val pts: FloatArray,
        val z: Float,
        val bmp: Bitmap,
        val src: Rect,
        val shadeAlpha: Int
    )

    fun setPlayer(n: String?, bmp: Bitmap?) {
        if (!n.isNullOrBlank()) name = n
        loadedUuid = null
        loadFullSkin()
        invalidate()
    }

    private fun loadFullSkin() {
        val acc = AccountsManager.currentAccount
        val uuid = acc?.uniqueUUID ?: "default"
        if (skinBmp != null && loadedUuid == uuid) return
        loadedUuid = uuid
        runCatching {
            val active = File(PathManager.DIR_GAME_HOME, "zein_active_skin.png")
            val user = File(PathManager.DIR_USER_SKIN, "$uuid.png")
            val raw = when {
                user.exists() -> BitmapFactory.decodeFile(user.absolutePath)
                active.exists() -> BitmapFactory.decodeFile(active.absolutePath)
                else -> context.assets.open("steve.png").use { BitmapFactory.decodeStream(it) }
            }
            skinBmp = normalizeSkin(raw)
        }
    }

    private fun normalizeSkin(src: Bitmap?): Bitmap? {
        src ?: return null
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val sc = (out.width / 64f).coerceAtLeast(1f)
        val tx = (20 * sc).toInt().coerceIn(0, out.width - 1)
        val ty = (20 * sc).toInt().coerceIn(0, out.height - 1)
        val p = out.getPixel(tx, ty)
        val blankBody = Color.alpha(p) == 0 || (Color.red(p) > 240 && Color.green(p) > 240 && Color.blue(p) > 240)
        if (blankBody) {
            val c = Canvas(out)
            val pt = Paint()
            pt.color = 0xFF0E7490.toInt()
            c.drawRect(16 * sc, 20 * sc, 40 * sc, 32 * sc, pt)
            c.drawRect(20 * sc, 16 * sc, 36 * sc, 20 * sc, pt)
            c.drawRect(40 * sc, 20 * sc, 56 * sc, 32 * sc, pt)
            c.drawRect(32 * sc, 52 * sc, 48 * sc, 64 * sc, pt)
            pt.color = 0xFF22D3EE.toInt()
            c.drawRect(21 * sc, 22 * sc, 27 * sc, 29 * sc, pt)
            pt.color = 0xFF1E293B.toInt()
            c.drawRect(0 * sc, 20 * sc, 16 * sc, 32 * sc, pt)
            c.drawRect(16 * sc, 52 * sc, 32 * sc, 64 * sc, pt)
        }
        return out
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; moved = false
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                if (abs(dx) > 6f) {
                    moved = true
                    yaw += dx * 0.012f
                    downX = event.x
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!moved) performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    private fun addBox(
        faces: MutableList<Face>,
        bmp: Bitmap,
        bx: Float, by: Float, bz: Float,
        bw: Float, bh: Float, bd: Float,
        uvFront: Rect, uvBack: Rect, uvLeft: Rect, uvRight: Rect, uvTop: Rect, uvBottom: Rect,
        scale: Float, ox: Float, oy: Float,
        zBias: Float = 0f
    ) {
        val hw = bw / 2f; val hh = bh / 2f; val hd = bd / 2f
        val corners = arrayOf(
            floatArrayOf(bx - hw, by - hh, bz + hd),
            floatArrayOf(bx + hw, by - hh, bz + hd),
            floatArrayOf(bx + hw, by + hh, bz + hd),
            floatArrayOf(bx - hw, by + hh, bz + hd),
            floatArrayOf(bx - hw, by - hh, bz - hd),
            floatArrayOf(bx + hw, by - hh, bz - hd),
            floatArrayOf(bx + hw, by + hh, bz - hd),
            floatArrayOf(bx - hw, by + hh, bz - hd)
        )
        val cyaw = cos(yaw); val syaw = sin(yaw)
        val pitch = 0.08f
        val cp = cos(pitch); val sp = sin(pitch)
        val px = FloatArray(8); val py = FloatArray(8); val pz = FloatArray(8)
        for (i in 0..7) {
            val x1 = corners[i][0] * cyaw - corners[i][2] * syaw
            val z1 = corners[i][0] * syaw + corners[i][2] * cyaw
            val y2 = corners[i][1] * cp - z1 * sp
            val z2 = corners[i][1] * sp + z1 * cp
            val persp = 440f / (440f + z2 * scale)
            px[i] = ox + x1 * scale * persp
            py[i] = oy + y2 * scale * persp
            pz[i] = z2
        }

        fun quad(i0: Int, i1: Int, i2: Int, i3: Int, uv: Rect, shade: Int) {
            val cross = (px[i1] - px[i0]) * (py[i2] - py[i0]) - (py[i1] - py[i0]) * (px[i2] - px[i0])
            if (cross <= 0f) return
            val avgZ = (pz[i0] + pz[i1] + pz[i2] + pz[i3]) / 4f + zBias
            faces.add(Face(floatArrayOf(px[i0], py[i0], px[i1], py[i1], px[i2], py[i2], px[i3], py[i3]), avgZ, bmp, uv, shade))
        }
        quad(0, 1, 2, 3, uvFront, 0)
        quad(5, 4, 7, 6, uvBack, 45)
        quad(4, 0, 3, 7, uvLeft, 55)
        quad(1, 5, 6, 2, uvRight, 55)
        quad(4, 5, 1, 0, uvTop, 0)
        quad(3, 2, 6, 7, uvBottom, 80)
    }

    private fun uv(skin: Bitmap, x: Int, y: Int, w: Int, h: Int): Rect {
        val sc = (skin.width / 64f).coerceAtLeast(1f)
        return Rect((x * sc).toInt(), (y * sc).toInt(), ((x + w) * sc).toInt(), ((y + h) * sc).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (skinBmp == null) loadFullSkin()
        val s = skinBmp ?: return

        t += 0.03f
        val bob = sin(t) * (h * 0.006f)
        val unit = (h * 0.0245f).coerceAtMost(w * 0.068f)
        val ox = w * 0.5f
        val oy = h * 0.62f + bob

        // Soft ground shadow sa ilalim ng paa (mukhang nakatayo sa damuhan)
        val shadowY = oy + 11.4f * unit - bob * 0.4f
        shadePaint.color = 0x66000000
        cv.drawOval(ox - 7.5f * unit, shadowY - 2.2f * unit, ox + 7.5f * unit, shadowY + 2.2f * unit, shadePaint)

        // Nametag pill
        textPaint.textSize = (h * 0.068f).coerceIn(18f, 28f)
        val tw = textPaint.measureText(name) + 24f
        val ny = (oy - 21.5f * unit - 32f).coerceAtLeast(4f)
        shadePaint.color = 0xAA060D1A.toInt()
        cv.drawRoundRect(ox - tw / 2f, ny, ox + tw / 2f, ny + 26f, 8f, 8f, shadePaint)
        cv.drawText(name, ox, ny + 18f, textPaint)

        val faces = ArrayList<Face>(96)
        val is64 = s.height >= s.width

        // Right Leg + Outer Pants
        addBox(faces, s, -2f, 5f, 0f, 4f, 12f, 4f,
            uv(s, 4, 20, 4, 12), uv(s, 12, 20, 4, 12), uv(s, 0, 20, 4, 12), uv(s, 8, 20, 4, 12), uv(s, 4, 16, 4, 4), uv(s, 8, 16, 4, 4), unit, ox, oy)
        if (is64) {
            addBox(faces, s, -2f, 5f, 0f, 4.45f, 12.45f, 4.45f,
                uv(s, 4, 36, 4, 12), uv(s, 12, 36, 4, 12), uv(s, 0, 36, 4, 12), uv(s, 8, 36, 4, 12), uv(s, 4, 32, 4, 4), uv(s, 8, 32, 4, 4), unit, ox, oy, -0.05f)
        }

        // Left Leg + Outer Pants
        addBox(faces, s, 2f, 5f, 0f, 4f, 12f, 4f,
            if (is64) uv(s, 20, 52, 4, 12) else uv(s, 4, 20, 4, 12),
            if (is64) uv(s, 28, 52, 4, 12) else uv(s, 12, 20, 4, 12),
            if (is64) uv(s, 16, 52, 4, 12) else uv(s, 0, 20, 4, 12),
            if (is64) uv(s, 24, 52, 4, 12) else uv(s, 8, 20, 4, 12),
            if (is64) uv(s, 20, 48, 4, 4) else uv(s, 4, 16, 4, 4),
            if (is64) uv(s, 24, 48, 4, 4) else uv(s, 8, 16, 4, 4), unit, ox, oy)
        if (is64) {
            addBox(faces, s, 2f, 5f, 0f, 4.45f, 12.45f, 4.45f,
                uv(s, 4, 52, 4, 12), uv(s, 12, 52, 4, 12), uv(s, 0, 52, 4, 12), uv(s, 8, 52, 4, 12), uv(s, 4, 48, 4, 4), uv(s, 8, 48, 4, 4), unit, ox, oy, -0.05f)
        }

        // Torso + Jacket
        addBox(faces, s, 0f, -7f, 0f, 8f, 12f, 4f,
            uv(s, 20, 20, 8, 12), uv(s, 32, 20, 8, 12), uv(s, 16, 20, 4, 12), uv(s, 28, 20, 4, 12), uv(s, 20, 16, 8, 4), uv(s, 28, 16, 8, 4), unit, ox, oy)
        if (is64) {
            addBox(faces, s, 0f, -7f, 0f, 8.55f, 12.55f, 4.55f,
                uv(s, 20, 36, 8, 12), uv(s, 32, 36, 8, 12), uv(s, 16, 36, 4, 12), uv(s, 28, 36, 4, 12), uv(s, 20, 32, 8, 4), uv(s, 28, 32, 8, 4), unit, ox, oy, -0.05f)
        }

        // Right Arm + Sleeve
        addBox(faces, s, -6f, -7f, 0f, 4f, 12f, 4f,
            uv(s, 44, 20, 4, 12), uv(s, 52, 20, 4, 12), uv(s, 40, 20, 4, 12), uv(s, 48, 20, 4, 12), uv(s, 44, 16, 4, 4), uv(s, 48, 16, 4, 4), unit, ox, oy)
        if (is64) {
            addBox(faces, s, -6f, -7f, 0f, 4.45f, 12.45f, 4.45f,
                uv(s, 44, 36, 4, 12), uv(s, 52, 36, 4, 12), uv(s, 40, 36, 4, 12), uv(s, 48, 36, 4, 12), uv(s, 44, 32, 4, 4), uv(s, 48, 32, 4, 4), unit, ox, oy, -0.05f)
        }

        // Left Arm + Sleeve
        addBox(faces, s, 6f, -7f, 0f, 4f, 12f, 4f,
            if (is64) uv(s, 36, 52, 4, 12) else uv(s, 44, 20, 4, 12),
            if (is64) uv(s, 44, 52, 4, 12) else uv(s, 52, 20, 4, 12),
            if (is64) uv(s, 32, 52, 4, 12) else uv(s, 40, 20, 4, 12),
            if (is64) uv(s, 40, 52, 4, 12) else uv(s, 48, 20, 4, 12),
            if (is64) uv(s, 36, 48, 4, 4) else uv(s, 44, 16, 4, 4),
            if (is64) uv(s, 40, 48, 4, 4) else uv(s, 48, 16, 4, 4), unit, ox, oy)
        if (is64) {
            addBox(faces, s, 6f, -7f, 0f, 4.45f, 12.45f, 4.45f,
                uv(s, 52, 52, 4, 12), uv(s, 60, 52, 4, 12), uv(s, 48, 52, 4, 12), uv(s, 56, 52, 4, 12), uv(s, 52, 48, 4, 4), uv(s, 56, 48, 4, 4), unit, ox, oy, -0.05f)
        }

        // Head + Hat/Hair Outer Layer
        addBox(faces, s, 0f, -17f, 0f, 8f, 8f, 8f,
            uv(s, 8, 8, 8, 8), uv(s, 24, 8, 8, 8), uv(s, 0, 8, 8, 8), uv(s, 16, 8, 8, 8), uv(s, 8, 0, 8, 8), uv(s, 16, 0, 8, 8), unit, ox, oy)
        addBox(faces, s, 0f, -17f, 0f, 8.75f, 8.75f, 8.75f,
            uv(s, 40, 8, 8, 8), uv(s, 56, 8, 8, 8), uv(s, 32, 8, 8, 8), uv(s, 48, 8, 8, 8), uv(s, 40, 0, 8, 8), uv(s, 48, 0, 8, 8), unit, ox, oy, -0.05f)

        faces.sortByDescending { it.z }
        val srcPts = FloatArray(8)
        for (f in faces) {
            srcPts[0] = f.src.left.toFloat(); srcPts[1] = f.src.top.toFloat()
            srcPts[2] = f.src.right.toFloat(); srcPts[3] = f.src.top.toFloat()
            srcPts[4] = f.src.right.toFloat(); srcPts[5] = f.src.bottom.toFloat()
            srcPts[6] = f.src.left.toFloat(); srcPts[7] = f.src.bottom.toFloat()
            polyMatrix.setPolyToPoly(srcPts, 0, f.pts, 0, 4)
            cv.save()
            cv.concat(polyMatrix)
            bmpPaint.colorFilter = if (f.shadeAlpha > 0) {
                val c = 255 - f.shadeAlpha
                LightingColorFilter(Color.rgb(c, c, c), 0)
            } else null
            cv.drawBitmap(f.bmp, f.src, RectF(f.src), bmpPaint)
            cv.restore()
        }
        bmpPaint.colorFilter = null
        postInvalidateDelayed(33L)
    }
}
