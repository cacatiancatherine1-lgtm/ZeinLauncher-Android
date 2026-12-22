package com.zein.launcher.ui.fragment

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.movtery.anim.AnimPlayer
import com.movtery.anim.animations.Animations
import com.zein.launcher.R
import com.zein.launcher.databinding.FragmentZeinSkinsBinding
import com.zein.launcher.event.single.AccountUpdateEvent
import com.zein.launcher.feature.accounts.AccountsManager
import com.zein.launcher.task.Task
import com.zein.launcher.task.TaskExecutors
import com.zein.launcher.utils.ZHTools
import com.zein.launcher.utils.path.PathManager
import com.zein.launcher.utils.path.UrlManager
import okhttp3.Request
import org.greenrobot.eventbus.EventBus
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class ZeinSkinsFragment : FragmentWithAnim(R.layout.fragment_zein_skins) {
    companion object {
        const val TAG = "ZeinSkinsFragment"
        private val skinCache = ConcurrentHashMap<String, ByteArray>()
    }

    private data class SkinEntry(
        val title: String,
        val isOfflinePreset: Boolean = false,
        val bodyColor: Int = 0,
        val accentColor: Int = 0
    )

    private lateinit var binding: FragmentZeinSkinsBinding
    private var activeSkinBytes: ByteArray? = null
    private var activeSkinName: String = "Active Skin"
    private var currentTab = 0 // 0=Trending, 1=Latest, 2=Presets
    private val items = mutableListOf<SkinEntry>()
    private lateinit var adapter: SkinAdapter

    private val pickPngLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            val bytes = requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    applyAndPreview("Custom PNG", bytes, bmp, showToast = true)
                } else {
                    Toast.makeText(requireContext(), "Invalid PNG image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentZeinSkinsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.skinPreview3d.showNameTag = false
        binding.skinPreview3d.showGroundShadow = false

        binding.skinBackButton.setOnClickListener { ZHTools.onBackPressed(requireActivity()) }
        binding.skinUploadButton.setOnClickListener { pickPngLauncher.launch("image/png") }
        binding.skinEquipButton.setOnClickListener { equipCurrentSkin(showToast = true) }

        binding.skinSearchButton.setOnClickListener { triggerSearch() }
        binding.skinSearchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch(); true
            } else false
        }

        binding.tabTrending.setOnClickListener { selectTab(0) }
        binding.tabLatest.setOnClickListener { selectTab(1) }
        binding.tabPresets.setOnClickListener { selectTab(2) }

        adapter = SkinAdapter()
        binding.skinRecycler.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.skinRecycler.adapter = adapter

        loadCurrentActivePreview()
        selectTab(0)
    }

    private fun triggerSearch() {
        val name = binding.skinSearchInput.text.toString().trim()
        if (name.isNotEmpty()) loadOnlineSkin(name)
    }

    private fun loadCurrentActivePreview() {
        val activeFile = File(PathManager.DIR_GAME_HOME, "zein_active_skin.png")
        val rawBytes = when {
            activeFile.exists() -> runCatching { activeFile.readBytes() }.getOrNull()
            else -> runCatching { requireContext().assets.open("steve.png").use { it.readBytes() } }.getOrNull()
        }
        if (rawBytes != null) {
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            if (bmp != null) {
                activeSkinBytes = rawBytes
                activeSkinName = "Active Skin"
                binding.skinSelectedName.text = activeSkinName
                binding.skinPreview3d.setPreviewSkin(activeSkinName, bmp)
                return
            }
        }
        val def = makePresetSkin(0xFF0A1628.toInt(), 0xFF22D3EE.toInt(), 0xFFFFD6B8.toInt())
        applyAndPreview("Zein Cyan", bitmapToPng(def), def, showToast = false)
    }

    private fun selectTab(tab: Int) {
        currentTab = tab
        binding.tabTrending.setBackgroundResource(if (tab == 0) R.drawable.zein_pill_cyan else 0)
        binding.tabLatest.setBackgroundResource(if (tab == 1) R.drawable.zein_pill_cyan else 0)
        binding.tabPresets.setBackgroundResource(if (tab == 2) R.drawable.zein_pill_cyan else 0)
        binding.tabTrending.setTextColor(if (tab == 0) Color.WHITE else 0xFFCBD5E1.toInt())
        binding.tabLatest.setTextColor(if (tab == 1) Color.WHITE else 0xFFCBD5E1.toInt())
        binding.tabPresets.setTextColor(if (tab == 2) Color.WHITE else 0xFFCBD5E1.toInt())

        items.clear()
        when (tab) {
            0 -> listOf(
                "Dream", "Technoblade", "Notch", "Sapnap", "GeorgeNotFound", "Herobrine",
                "Grian", "Mumbo", "TommyInnit", "Philza", "TapL", "ClownPierce",
                "PrestonPlayz", "DanTDM", "CaptainSparklez", "Stampylonghead", "ldshadowlady", "Smallishbeans"
            ).forEach { items.add(SkinEntry(it)) }

            1 -> listOf(
                "Wemmbu", "Purpled", "Wallibear", "Hannahxxrose", "Ranboo", "Tubbo",
                "WilburSoot", "BadBoyHalo", "Skeppy", "Antfrost", "Punz", "Foolish",
                "Bitzel", "Fruitberries", "Illumina1337", "Feinberg", "Couriway", "hannah"
            ).forEach { items.add(SkinEntry(it)) }

            else -> {
                items.add(SkinEntry("Zein Cyan", true, 0xFF0A1628.toInt(), 0xFF22D3EE.toInt()))
                items.add(SkinEntry("Shadow Ninja", true, 0xFF111827.toInt(), 0xFF06B6D4.toInt()))
                items.add(SkinEntry("Frost Knight", true, 0xFFE2E8F0.toInt(), 0xFF38BDF8.toInt()))
                items.add(SkinEntry("Crimson Gold", true, 0xFF7F1D1D.toInt(), 0xFFFACC15.toInt()))
                items.add(SkinEntry("Emerald Mage", true, 0xFF064E3B.toInt(), 0xFF34D399.toInt()))
                items.add(SkinEntry("Void Phantom", true, 0xFF1E1B4B.toInt(), 0xFFA855F7.toInt()))
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun applyAndPreview(name: String, bytes: ByteArray, bmp: Bitmap, showToast: Boolean) {
        activeSkinName = name
        activeSkinBytes = bytes
        binding.skinSelectedName.text = name
        binding.skinPreview3d.setPreviewSkin(name, bmp)
        equipCurrentSkin(showToast)
    }

    private fun equipCurrentSkin(showToast: Boolean) {
        val bytes = activeSkinBytes ?: return
        val account = AccountsManager.currentAccount
        if (account != null) {
            val userSkin = File(PathManager.DIR_USER_SKIN, account.uniqueUUID + ".png")
            userSkin.parentFile?.mkdirs()
            userSkin.writeBytes(bytes)
        }
        val activeFile = File(PathManager.DIR_GAME_HOME, "zein_active_skin.png")
        activeFile.parentFile?.mkdirs()
        activeFile.writeBytes(bytes)
        EventBus.getDefault().post(AccountUpdateEvent())
        if (showToast && isAdded) {
            Toast.makeText(requireContext(), "Skin applied: $activeSkinName", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadOnlineSkin(username: String) {
        Toast.makeText(requireContext(), "Applying $username...", Toast.LENGTH_SHORT).show()
        Task.runTask {
            downloadSkinBytes(username)
        }.ended(TaskExecutors.getAndroidUI()) { bytes ->
            if (!isAdded) return@ended
            if (bytes != null) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    applyAndPreview(username, bytes, bmp, showToast = true)
                    return@ended
                }
            }
            Toast.makeText(requireContext(), "Skin not found for $username", Toast.LENGTH_SHORT).show()
        }.execute()
    }

    private fun downloadSkinBytes(username: String): ByteArray? {
        skinCache[username]?.let { return it }
        val client = UrlManager.createOkHttpClient()
        val urls = listOf(
            "https://minotar.net/skin/$username",
            "https://mc-heads.net/skin/$username"
        )
        for (url in urls) {
            runCatching {
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val b = res.body?.bytes()
                        if (b != null && b.isNotEmpty() && BitmapFactory.decodeByteArray(b, 0, b.size) != null) {
                            skinCache[username] = b
                            return b
                        }
                    }
                }
            }
        }
        return null
    }

    private fun renderBodyThumbnail(skin: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val p = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
        val sc = (skin.width / 64f).coerceAtLeast(1f)
        val is64 = skin.height >= skin.width

        fun r(x: Int, y: Int, w: Int, h: Int) = Rect((x * sc).toInt(), (y * sc).toInt(), ((x + w) * sc).toInt(), ((y + h) * sc).toInt())
        fun drawPart(src: Rect, dx: Float, dy: Float, dw: Float, dh: Float) {
            cv.drawBitmap(skin, src, android.graphics.RectF(dx, dy, dx + dw, dy + dh), p)
        }

        val u = 4.5f
        val cx = 60f
        // Head + Hat
        drawPart(r(8, 8, 8, 8), cx - 4 * u, 8f, 8 * u, 8 * u)
        drawPart(r(40, 8, 8, 8), cx - 4.3f * u, 8f - 0.3f * u, 8.6f * u, 8.6f * u)
        // Torso + Jacket
        drawPart(r(20, 20, 8, 12), cx - 4 * u, 8f + 8 * u, 8 * u, 12 * u)
        if (is64) drawPart(r(20, 36, 8, 12), cx - 4.2f * u, 8f + 7.8f * u, 8.4f * u, 12.4f * u)
        // Right & Left Arms
        drawPart(r(44, 20, 4, 12), cx - 8 * u, 8f + 8 * u, 4 * u, 12 * u)
        if (is64) drawPart(r(44, 36, 4, 12), cx - 8.2f * u, 8f + 7.8f * u, 4.4f * u, 12.4f * u)
        drawPart(if (is64) r(36, 52, 4, 12) else r(44, 20, 4, 12), cx + 4 * u, 8f + 8 * u, 4 * u, 12 * u)
        if (is64) drawPart(r(52, 52, 4, 12), cx + 3.8f * u, 8f + 7.8f * u, 4.4f * u, 12.4f * u)
        // Right & Left Legs
        drawPart(r(4, 20, 4, 12), cx - 4 * u, 8f + 20 * u, 4 * u, 12 * u)
        if (is64) drawPart(r(4, 36, 4, 12), cx - 4.2f * u, 8f + 19.8f * u, 4.4f * u, 12.4f * u)
        drawPart(if (is64) r(20, 52, 4, 12) else r(4, 20, 4, 12), cx, 8f + 20 * u, 4 * u, 12 * u)
        if (is64) drawPart(r(4, 52, 4, 12), cx - 0.2f * u, 8f + 19.8f * u, 4.4f * u, 12.4f * u)

        return out
    }

    private fun makePresetSkin(bodyColor: Int, accentColor: Int, skinTone: Int): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.TRANSPARENT)
        p.color = skinTone
        c.drawRect(8f, 8f, 16f, 16f, p)
        c.drawRect(0f, 8f, 8f, 16f, p)
        c.drawRect(16f, 8f, 32f, 16f, p)
        c.drawRect(8f, 0f, 24f, 8f, p)
        p.color = bodyColor
        c.drawRect(8f, 0f, 24f, 10f, p)
        c.drawRect(16f, 20f, 40f, 32f, p)
        c.drawRect(20f, 16f, 36f, 20f, p)
        c.drawRect(0f, 20f, 16f, 32f, p)
        c.drawRect(40f, 20f, 56f, 32f, p)
        c.drawRect(32f, 52f, 48f, 64f, p)
        c.drawRect(16f, 52f, 32f, 64f, p)
        p.color = accentColor
        c.drawRect(9f, 11f, 11f, 12f, p)
        c.drawRect(13f, 11f, 15f, 12f, p)
        c.drawRect(22f, 22f, 26f, 28f, p)
        c.drawRect(4f, 25f, 8f, 27f, p)
        c.drawRect(44f, 25f, 48f, 27f, p)
        return bmp
    }

    private fun bitmapToPng(bmp: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private inner class SkinAdapter : RecyclerView.Adapter<SkinAdapter.VH>() {
        inner class VH(val root: LinearLayout, val img: ImageView, val label: TextView) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.zein_card_bg)
                setPadding(10, 12, 10, 12)
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(6, 6, 6, 6) }
            }
            val label = TextView(ctx).apply {
                setTextColor(Color.WHITE)
                textSize = 11f
                setTypeface(null, android.graphics.Typeface.BOLD)
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 6)
            }
            val img = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(120, 155)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            card.addView(label)
            card.addView(img)
            return VH(card, img, label)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.label.text = item.title
            holder.img.tag = item.title

            if (item.isOfflinePreset) {
                val bmp = makePresetSkin(item.bodyColor, item.accentColor, 0xFFFFD6B8.toInt())
                holder.img.setImageBitmap(renderBodyThumbnail(bmp))
                holder.root.setOnClickListener {
                    applyAndPreview(item.title, bitmapToPng(bmp), bmp, showToast = true)
                }
            } else {
                val cached = skinCache[item.title]
                if (cached != null) {
                    val bmp = BitmapFactory.decodeByteArray(cached, 0, cached.size)
                    if (bmp != null) holder.img.setImageBitmap(renderBodyThumbnail(bmp))
                } else {
                    holder.img.setImageResource(R.drawable.ic_minecraft)
                    Task.runTask { downloadSkinBytes(item.title) }.ended(TaskExecutors.getAndroidUI()) { bytes ->
                        if (bytes != null && isAdded && holder.img.tag == item.title) {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) holder.img.setImageBitmap(renderBodyThumbnail(bmp))
                        }
                    }.execute()
                }
                holder.root.setOnClickListener { loadOnlineSkin(item.title) }
            }
        }
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, Animations.BounceInDown))
    }

    override fun slideOut(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, Animations.FadeOutRight))
    }
}
