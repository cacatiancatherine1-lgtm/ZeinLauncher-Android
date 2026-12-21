package com.zein.launcher.ui.fragment

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
import com.zein.launcher.utils.skin.SkinLoader
import okhttp3.Request
import org.greenrobot.eventbus.EventBus
import java.io.ByteArrayOutputStream
import java.io.File

class ZeinSkinsFragment : FragmentWithAnim(R.layout.fragment_zein_skins) {
    companion object {
        const val TAG = "ZeinSkinsFragment"
    }

    private lateinit var binding: FragmentZeinSkinsBinding
    private var activeSkinBytes: ByteArray? = null
    private var activeSkinName: String = "Zein Cyan"

    private val pickPngLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            val bytes = requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    setPreview("Custom PNG", bytes, bmp)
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
        binding.skinBackButton.setOnClickListener { ZHTools.onBackPressed(requireActivity()) }
        binding.skinUploadButton.setOnClickListener { pickPngLauncher.launch("image/png") }
        binding.skinSearchButton.setOnClickListener {
            val name = binding.skinSearchInput.text.toString().trim()
            if (name.isNotEmpty()) loadOnlineSkin(name)
        }
        binding.skinEquipButton.setOnClickListener { equipCurrentSkin() }

        val defaultBmp = makePresetSkin(0xFF0A1628.toInt(), 0xFF22D3EE.toInt(), 0xFFFFD6B8.toInt())
        setPreview("Zein Cyan", bitmapToPng(defaultBmp), defaultBmp)

        buildPresetGrid()
    }

    private fun setPreview(name: String, bytes: ByteArray, bmp: Bitmap) {
        activeSkinName = name
        activeSkinBytes = bytes
        binding.skinSelectedName.text = name
        binding.skinPreviewAvatar.setImageBitmap(SkinLoader.getAvatar(bmp, 160))
        binding.skinPreviewFull.setImageBitmap(Bitmap.createScaledBitmap(bmp, 160, 160, false))
    }

    private fun equipCurrentSkin() {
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
        Toast.makeText(requireContext(), "Equipped skin: $activeSkinName! Ready to Launch.", Toast.LENGTH_SHORT).show()
    }

    private fun buildPresetGrid() {
        val offlinePresets = listOf(
            Triple("Zein Cyan", 0xFF0A1628.toInt(), 0xFF22D3EE.toInt()),
            Triple("Shadow Ninja", 0xFF111827.toInt(), 0xFF06B6D4.toInt()),
            Triple("Frost Knight", 0xFFE2E8F0.toInt(), 0xFF38BDF8.toInt()),
            Triple("Crimson Gold", 0xFF7F1D1D.toInt(), 0xFFFACC15.toInt())
        )
        val onlineNames = listOf(
            "Notch", "Technoblade", "Dream", "Sapnap",
            "GeorgeNotFound", "Herobrine", "Grian", "Mumbo",
            "TommyInnit", "Philza", "TapL", "ClownPierce"
        )

        val items = mutableListOf<Pair<String, () -> Unit>>()
        offlinePresets.forEach { (label, body, accent) ->
            items.add(label to {
                val bmp = makePresetSkin(body, accent, 0xFFFFD6B8.toInt())
                setPreview(label, bitmapToPng(bmp), bmp)
            })
        }
        onlineNames.forEach { name ->
            items.add(name to { loadOnlineSkin(name) })
        }

        val ctx = requireContext()
        var row: LinearLayout? = null
        items.forEachIndexed { idx, (title, action) ->
            if (idx % 4 == 0) {
                row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 14 }
                }
                binding.skinGridContainer.addView(row)
            }

            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.zein_card_bg)
                setPadding(12, 16, 12, 16)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (idx % 4 == 3) 0 else 12
                }
                setOnClickListener { action() }
            }

            val icon = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(96, 96)
                val offlineIdx = offlinePresets.indexOfFirst { it.first == title }
                if (offlineIdx >= 0) {
                    val p = offlinePresets[offlineIdx]
                    setImageBitmap(SkinLoader.getAvatar(makePresetSkin(p.second, p.third, 0xFFFFD6B8.toInt()), 96))
                } else {
                    setImageResource(R.drawable.ic_minecraft)
                    fetchAvatarInto(title, this)
                }
            }

            val tv = TextView(ctx).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 11f
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            }

            card.addView(icon)
            card.addView(tv)
            row?.addView(card)
        }
    }

    private fun fetchAvatarInto(username: String, target: ImageView) {
        Task.runTask {
            downloadSkinBytes(username)
        }.ended(TaskExecutors.getAndroidUI()) { bytes ->
            if (bytes != null && isAdded) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) target.setImageBitmap(SkinLoader.getAvatar(bmp, 96))
            }
        }.execute()
    }

    private fun loadOnlineSkin(username: String) {
        Toast.makeText(requireContext(), "Loading $username...", Toast.LENGTH_SHORT).show()
        Task.runTask {
            downloadSkinBytes(username)
        }.ended(TaskExecutors.getAndroidUI()) { bytes ->
            if (!isAdded) return@ended
            if (bytes != null) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    setPreview(username, bytes, bmp)
                    return@ended
                }
            }
            Toast.makeText(requireContext(), "Skin not found for $username", Toast.LENGTH_SHORT).show()
        }.execute()
    }

    private fun downloadSkinBytes(username: String): ByteArray? {
        val client = UrlManager.createOkHttpClient()
        val urls = listOf(
            "https://minotar.net/skin/$username",
            "https://mc-heads.net/skin/$username"
        )
        for (url in urls) {
            runCatching {
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) return res.body?.bytes()
                }
            }
        }
        return null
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

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, Animations.BounceInDown))
    }

    override fun slideOut(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, Animations.FadeOutRight))
    }
}
