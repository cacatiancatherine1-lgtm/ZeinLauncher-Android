package com.zein.launcher.ui.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix as GLMatrix
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.zein.launcher.feature.accounts.AccountsManager
import com.zein.launcher.utils.path.PathManager
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import kotlin.math.abs
import kotlin.math.sin

class ZeinHomeSkinView @JvmOverloads constructor(
    c: Context, a: AttributeSet? = null
) : FrameLayout(c, a), TextureView.SurfaceTextureListener {

    private val textureView = TextureView(c).apply { isOpaque = false }
    private val nameView = TextView(c).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(18, 5, 18, 5)
        background = GradientDrawable().apply {
            setColor(0xAA060D1A.toInt())
            cornerRadius = 16f
        }
    }
    private val shadowView = View(c).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x66000000, 0x00000000)
        ).apply { shape = GradientDrawable.OVAL }
    }

    var showNameTag: Boolean = true
        set(value) { field = value; nameView.visibility = if (value) View.VISIBLE else View.GONE }

    var showGroundShadow: Boolean = true
        set(value) { field = value; shadowView.visibility = if (value) View.VISIBLE else View.GONE }

    @Volatile private var yawDeg = -22f
    @Volatile private var pitchDeg = 6f
    @Volatile private var pendingSkinBmp: Bitmap? = null
    @Volatile private var textureDirty = false
    @Volatile private var viewW = 1
    @Volatile private var viewH = 1
    @Volatile private var running = false

    private var glThread: Thread? = null
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var name = "Player"

    init {
        val d = resources.displayMetrics.density
        addView(shadowView, LayoutParams((72 * d).toInt(), (18 * d).toInt(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = (4 * d).toInt()
        })
        addView(textureView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(nameView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = (2 * d).toInt()
        })
        nameView.text = name
        textureView.surfaceTextureListener = this
    }

    fun setPlayer(n: String?, bmp: Bitmap?) {
        if (!n.isNullOrBlank()) { name = n; nameView.text = n }
        loadFullSkin()
    }

    fun setPreviewSkin(n: String?, bmp: Bitmap?) {
        if (!n.isNullOrBlank()) { name = n; nameView.text = n }
        if (bmp != null) { pendingSkinBmp = ensureArgb8888(bmp); textureDirty = true }
    }

    private fun loadFullSkin() {
        val uuid = AccountsManager.currentAccount?.uniqueUUID ?: "default"
        runCatching {
            val active = File(PathManager.DIR_GAME_HOME, "zein_active_skin.png")
            val user = File(PathManager.DIR_USER_SKIN, "$uuid.png")
            val raw = when {
                active.exists() -> BitmapFactory.decodeFile(active.absolutePath)
                user.exists() -> BitmapFactory.decodeFile(user.absolutePath)
                else -> context.assets.open("steve.png").use { BitmapFactory.decodeStream(it) }
            }
            if (raw != null) { pendingSkinBmp = ensureArgb8888(raw); textureDirty = true }
        }
    }

    private fun ensureArgb8888(src: Bitmap) =
        if (src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, false)

    private fun isSlimSkin(bmp: Bitmap): Boolean {
        if (bmp.height < bmp.width) return false
        val sc = (bmp.width / 64f).coerceAtLeast(1f)
        return Color.alpha(bmp.getPixel((55 * sc).toInt().coerceIn(0, bmp.width - 1), (24 * sc).toInt().coerceIn(0, bmp.height - 1))) == 0
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; moved = false; parent?.requestDisallowInterceptTouchEvent(true); return true }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX; val dy = event.y - downY
                if (abs(dx) > 5f || abs(dy) > 5f) {
                    moved = true; yawDeg += dx * 0.45f; pitchDeg = (pitchDeg + dy * 0.32f).coerceIn(-35f, 35f)
                    downX = event.x; downY = event.y
                }
                return true
            }
            MotionEvent.ACTION_UP -> { parent?.requestDisallowInterceptTouchEvent(false); if (!moved) performClick(); return true }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1); viewH = height.coerceAtLeast(1)
        if (pendingSkinBmp == null) loadFullSkin()
        running = true; glThread = Thread({ renderLoop(surface) }, "ZeinSkinGL").apply { start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1); viewH = height.coerceAtLeast(1)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        running = false; glThread?.join(350); glThread = null; return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}

    private class PartMesh(val buffer: FloatBuffer, val vertexCount: Int)

    private fun buildBox(
        tw: Float, th: Float, cx: Float, cy: Float, cz: Float, bw: Float, bh: Float, bd: Float,
        uF: IntArray, uB: IntArray, uL: IntArray, uR: IntArray, uT: IntArray, uBot: IntArray
    ): PartMesh {
        val hx = bw / 2f; val hy = bh / 2f; val hz = bd / 2f
        val x0 = cx - hx; val x1 = cx + hx; val y0 = cy - hy; val y1 = cy + hy; val z0 = cz - hz; val z1 = cz + hz
        val list = FloatArray(6 * 6 * 6); var idx = 0
        fun putQuad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, ccx: Float, ccy: Float, ccz: Float, dx: Float, dy: Float, dz: Float, uv: IntArray, shade: Float) {
            val u0 = uv[0] / tw; val v0 = uv[1] / th; val u1 = (uv[0] + uv[2]) / tw; val v1 = (uv[1] + uv[3]) / th
            fun v(px: Float, py: Float, pz: Float, u: Float, vv: Float) {
                list[idx++] = px; list[idx++] = py; list[idx++] = pz; list[idx++] = u; list[idx++] = vv; list[idx++] = shade
            }
            v(ax, ay, az, u0, v1); v(bx, by, bz, u1, v1); v(ccx, ccy, ccz, u1, v0)
            v(ax, ay, az, u0, v1); v(ccx, ccy, ccz, u1, v0); v(dx, dy, dz, u0, v0)
        }
        putQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, uF, 1.00f)
        putQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, uB, 0.80f)
        putQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, uR, 0.88f)
        putQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uL, 0.88f)
        putQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, uT, 0.96f)
        putQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, uBot, 0.70f)
        val fb = ByteBuffer.allocateDirect(list.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(list).position(0); return PartMesh(fb, 36)
    }

    private fun buildRig(bmp: Bitmap): Map<String, List<PartMesh>> {
        val tw = 64f; val is64 = bmp.height >= bmp.width; val th = if (is64) 64f else 32f
        val slim = isSlimSkin(bmp); val aw = if (slim) 3f else 4f; val uaw = if (slim) 3 else 4
        val head = mutableListOf(
            buildBox(tw, th, 0f, 4f, 0f, 8f, 8f, 8f, intArrayOf(8, 8, 8, 8), intArrayOf(24, 8, 8, 8), intArrayOf(0, 8, 8, 8), intArrayOf(16, 8, 8, 8), intArrayOf(8, 0, 8, 8), intArrayOf(16, 0, 8, 8)),
            buildBox(tw, th, 0f, 4f, 0f, 8.7f, 8.7f, 8.7f, intArrayOf(40, 8, 8, 8), intArrayOf(56, 8, 8, 8), intArrayOf(32, 8, 8, 8), intArrayOf(48, 8, 8, 8), intArrayOf(40, 0, 8, 8), intArrayOf(48, 0, 8, 8))
        )
        val torso = mutableListOf(buildBox(tw, th, 0f, 0f, 0f, 8f, 12f, 4f, intArrayOf(20, 20, 8, 12), intArrayOf(32, 20, 8, 12), intArrayOf(16, 20, 4, 12), intArrayOf(28, 20, 4, 12), intArrayOf(20, 16, 8, 4), intArrayOf(28, 16, 8, 4)))
        if (is64) torso.add(buildBox(tw, th, 0f, 0f, 0f, 8.5f, 12.5f, 4.5f, intArrayOf(20, 36, 8, 12), intArrayOf(32, 36, 8, 12), intArrayOf(16, 36, 4, 12), intArrayOf(28, 36, 4, 12), intArrayOf(20, 32, 8, 4), intArrayOf(28, 32, 8, 4)))
        val rArm = mutableListOf(buildBox(tw, th, 0f, -4f, 0f, aw, 12f, 4f, intArrayOf(44, 20, uaw, 12), intArrayOf(48 + uaw, 20, uaw, 12), intArrayOf(40, 20, 4, 12), intArrayOf(44 + uaw, 20, 4, 12), intArrayOf(44, 16, uaw, 4), intArrayOf(44 + uaw, 16, uaw, 4)))
        if (is64) rArm.add(buildBox(tw, th, 0f, -4f, 0f, aw + 0.45f, 12.45f, 4.45f, intArrayOf(44, 36, uaw, 12), intArrayOf(48 + uaw, 36, uaw, 12), intArrayOf(40, 36, 4, 12), intArrayOf(44 + uaw, 36, 4, 12), intArrayOf(44, 32, uaw, 4), intArrayOf(44 + uaw, 32, uaw, 4)))
        val lArm = mutableListOf(
            if (is64) buildBox(tw, th, 0f, -4f, 0f, aw, 12f, 4f, intArrayOf(36, 52, uaw, 12), intArrayOf(40 + uaw, 52, uaw, 12), intArrayOf(32, 52, 4, 12), intArrayOf(36 + uaw, 52, 4, 12), intArrayOf(36, 48, uaw, 4), intArrayOf(36 + uaw, 48, uaw, 4))
            else buildBox(tw, th, 0f, -4f, 0f, aw, 12f, 4f, intArrayOf(44, 20, uaw, 12), intArrayOf(52, 20, uaw, 12), intArrayOf(40, 20, 4, 12), intArrayOf(48, 20, 4, 12), intArrayOf(44, 16, uaw, 4), intArrayOf(48, 16, uaw, 4))
        )
        if (is64) lArm.add(buildBox(tw, th, 0f, -4f, 0f, aw + 0.45f, 12.45f, 4.45f, intArrayOf(52, 52, uaw, 12), intArrayOf(56 + uaw, 52, uaw, 12), intArrayOf(48, 52, 4, 12), intArrayOf(52 + uaw, 52, 4, 12), intArrayOf(52, 48, uaw, 4), intArrayOf(52 + uaw, 48, uaw, 4)))
        val rLeg = mutableListOf(buildBox(tw, th, 0f, -6f, 0f, 4f, 12f, 4f, intArrayOf(4, 20, 4, 12), intArrayOf(12, 20, 4, 12), intArrayOf(0, 20, 4, 12), intArrayOf(8, 20, 4, 12), intArrayOf(4, 16, 4, 4), intArrayOf(8, 16, 4, 4)))
        if (is64) rLeg.add(buildBox(tw, th, 0f, -6f, 0f, 4.45f, 12.45f, 4.45f, intArrayOf(4, 36, 4, 12), intArrayOf(12, 36, 4, 12), intArrayOf(0, 36, 4, 12), intArrayOf(8, 36, 4, 12), intArrayOf(4, 32, 4, 4), intArrayOf(8, 32, 4, 4)))
        val lLeg = mutableListOf(
            if (is64) buildBox(tw, th, 0f, -6f, 0f, 4f, 12f, 4f, intArrayOf(20, 52, 4, 12), intArrayOf(28, 52, 4, 12), intArrayOf(16, 52, 4, 12), intArrayOf(24, 52, 4, 12), intArrayOf(20, 48, 4, 4), intArrayOf(24, 48, 4, 4))
            else buildBox(tw, th, 0f, -6f, 0f, 4f, 12f, 4f, intArrayOf(4, 20, 4, 12), intArrayOf(12, 20, 4, 12), intArrayOf(0, 20, 4, 12), intArrayOf(8, 20, 4, 12), intArrayOf(4, 16, 4, 4), intArrayOf(8, 16, 4, 4))
        )
        if (is64) lLeg.add(buildBox(tw, th, 0f, -6f, 0f, 4.45f, 12.45f, 4.45f, intArrayOf(4, 52, 4, 12), intArrayOf(12, 52, 4, 12), intArrayOf(0, 52, 4, 12), intArrayOf(8, 52, 4, 12), intArrayOf(4, 48, 4, 4), intArrayOf(8, 48, 4, 4)))
        return mapOf("head" to head, "torso" to torso, "rightArm" to rArm, "leftArm" to lArm, "rightLeg" to rLeg, "leftLeg" to lLeg, "slim" to if (slim) listOf(head.first()) else emptyList())
    }

    private fun renderLoop(surface: SurfaceTexture) {
        val egl = EGLContext.getEGL() as EGL10
        val display: EGLDisplay = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        egl.eglInitialize(display, IntArray(2))
        val attribs = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
        val configs = arrayOfNulls<EGLConfig>(1); egl.eglChooseConfig(display, attribs, configs, 1, IntArray(1))
        val cfg = configs[0] ?: return
        val ctx: EGLContext = egl.eglCreateContext(display, cfg, EGL10.EGL_NO_CONTEXT, intArrayOf(0x3098, 2, EGL10.EGL_NONE))
        val eglSurf: EGLSurface = egl.eglCreateWindowSurface(display, cfg, surface, null)
        egl.eglMakeCurrent(display, eglSurf, eglSurf, ctx)

        val vsCode = "uniform mat4 uMVP; attribute vec3 aPos; attribute vec2 aTex; attribute float aShade; varying vec2 vTex; varying float vShade; void main(){ gl_Position=uMVP*vec4(aPos,1.0); vTex=aTex; vShade=aShade; }"
        val fsCode = "precision mediump float; uniform sampler2D uTex; varying vec2 vTex; varying float vShade; void main(){ vec4 c=texture2D(uTex,vTex); if(c.a<0.1) discard; gl_FragColor=vec4(c.rgb*vShade,c.a); }"
        fun compile(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, compile(GLES20.GL_VERTEX_SHADER, vsCode))
        GLES20.glAttachShader(prog, compile(GLES20.GL_FRAGMENT_SHADER, fsCode))
        GLES20.glLinkProgram(prog)

        val texIds = IntArray(1); GLES20.glGenTextures(1, texIds, 0); val texId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val uMVP = GLES20.glGetUniformLocation(prog, "uMVP"); val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aTex = GLES20.glGetAttribLocation(prog, "aTex"); val aShade = GLES20.glGetAttribLocation(prog, "aShade")
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_CULL_FACE); GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val proj = FloatArray(16); val view = FloatArray(16); val vp = FloatArray(16); val model = FloatArray(16); val mvp = FloatArray(16)
        var rig: Map<String, List<PartMesh>> = emptyMap(); var anim = 0f

        while (running) {
            val w = viewW; val h = viewH
            GLES20.glViewport(0, 0, w, h); GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (textureDirty) {
                textureDirty = false
                pendingSkinBmp?.let { bmp -> GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0); rig = buildRig(bmp) }
            }
            if (rig.isNotEmpty()) {
                anim += 0.04f
                GLMatrix.perspectiveM(proj, 0, 32f, w.toFloat() / h.coerceAtLeast(1), 1f, 200f)
                GLMatrix.setLookAtM(view, 0, 0f, 2.5f, 68f, 0f, 1.0f, 0f, 0f, 1f, 0f)
                GLMatrix.multiplyMM(vp, 0, proj, 0, view, 0)
                GLES20.glUseProgram(prog); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                val armOff = if (rig["slim"]?.isNotEmpty() == true) 5.5f else 6f
                val sway = sin(anim) * 3.5f; val breathY = sin(anim * 1.4f) * 0.25f

                fun drawPart(meshes: List<PartMesh>?, tx: Float, ty: Float, rx: Float, ry: Float, rz: Float) {
                    meshes ?: return
                    GLMatrix.setIdentityM(model, 0)
                    GLMatrix.rotateM(model, 0, pitchDeg, 1f, 0f, 0f); GLMatrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
                    GLMatrix.translateM(model, 0, tx, ty + breathY, 0f)
                    if (rx != 0f) GLMatrix.rotateM(model, 0, rx, 1f, 0f, 0f)
                    if (ry != 0f) GLMatrix.rotateM(model, 0, ry, 0f, 1f, 0f)
                    if (rz != 0f) GLMatrix.rotateM(model, 0, rz, 0f, 0f, 1f)
                    GLMatrix.multiplyMM(mvp, 0, vp, 0, model, 0); GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0)
                    for (m in meshes) {
                        val b = m.buffer
                        b.position(0); GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, b)
                        b.position(3); GLES20.glEnableVertexAttribArray(aTex); GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 24, b)
                        b.position(5); GLES20.glEnableVertexAttribArray(aShade); GLES20.glVertexAttribPointer(aShade, 1, GLES20.GL_FLOAT, false, 24, b)
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, m.vertexCount)
                    }
                }
                drawPart(rig["torso"], 0f, 0f, 0f, 0f, 0f)
                drawPart(rig["head"], 0f, 6f, sin(anim * 0.6f) * 2.5f, sin(anim * 0.45f) * 5f, 0f)
                drawPart(rig["rightArm"], -armOff, 4f, sway, 0f, -1.5f)
                drawPart(rig["leftArm"], armOff, 4f, -sway, 0f, 1.5f)
                drawPart(rig["rightLeg"], -2f, -6f, -sway * 0.35f, 0f, 0f)
                drawPart(rig["leftLeg"], 2f, -6f, sway * 0.35f, 0f, 0f)
            }
            egl.eglSwapBuffers(display, eglSurf)
            Thread.sleep(24)
        }
        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, eglSurf); egl.eglDestroyContext(display, ctx); egl.eglTerminate(display)
    }
}
