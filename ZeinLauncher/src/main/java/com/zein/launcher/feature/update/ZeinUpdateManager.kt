package com.zein.launcher.feature.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import com.zein.launcher.BuildConfig
import net.kdt.pojavlaunch.Architecture
import net.kdt.pojavlaunch.Tools
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

object ZeinUpdateManager {
    private const val UPDATE_JSON_URL = "https://github.com/cacatiancatherine1-lgtm/ZeinLauncher-Android/releases/download/latest/zein-update.json"
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).followRedirects(true).build()
    private var dismissedForSession = false
    private var isDownloading = false
    private var readyApkFile: File? = null

    data class UpdateInfo(val buildNumber: Int, val versionName: String, val changelog: String, val downloadUrl: String, val fileSize: Long)

    @JvmStatic
    fun attach(fragment: Fragment, card: View, titleView: TextView, subtitleView: TextView, progressBar: ProgressBar, laterBtn: View, changelogBtn: View, updateBtn: TextView, manualCheckBtn: View?) {
        manualCheckBtn?.setOnClickListener {
            dismissedForSession = false
            Toast.makeText(fragment.requireContext(), "Checking for updates...", Toast.LENGTH_SHORT).show()
            checkUpdate(fragment, true, card, titleView, subtitleView, progressBar, laterBtn, changelogBtn, updateBtn)
        }
        if (!dismissedForSession) {
            checkUpdate(fragment, false, card, titleView, subtitleView, progressBar, laterBtn, changelogBtn, updateBtn)
        }
    }

    private fun checkUpdate(fragment: Fragment, manual: Boolean, card: View, titleView: TextView, subtitleView: TextView, progressBar: ProgressBar, laterBtn: View, changelogBtn: View, updateBtn: TextView) {
        Thread {
            try {
                val req = Request.Builder().url("$UPDATE_JSON_URL?t=${System.currentTimeMillis()}").build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) { if (manual) postToast(fragment, "No update info yet."); return@Thread }
                    val json = JSONObject(res.body?.string() ?: return@Thread)
                    val remoteBuild = json.optInt("buildNumber", 0)
                    val currentBuild = BuildConfig.ZEIN_BUILD_NUMBER
                    if (remoteBuild <= 0 || (currentBuild > 0 && remoteBuild <= currentBuild)) {
                        if (manual) postToast(fragment, "ZeinLauncher is up to date")
                        return@Thread
                    }
                    var (url, size) = when (Tools.DEVICE_ARCHITECTURE) {
                        Architecture.ARCH_ARM64 -> json.optString("arm64Url") to json.optLong("arm64Size", 0L)
                        Architecture.ARCH_ARM -> json.optString("armUrl") to json.optLong("armSize", 0L)
                        else -> json.optString("allUrl") to json.optLong("allSize", 0L)
                    }
                    if (url.isBlank()) {
                        url = json.optString("allUrl")
                        size = json.optLong("allSize", 0L)
                    }
                    if (url.isBlank()) return@Thread
                    val info = UpdateInfo(remoteBuild, json.optString("versionName", "Build #$remoteBuild"), json.optString("changelog", "New ZeinLauncher update available."), url, size)
                    fragment.activity?.runOnUiThread {
                        if (fragment.isAdded) showCard(fragment, info, card, titleView, subtitleView, progressBar, laterBtn, changelogBtn, updateBtn)
                    }
                }
            } catch (_: Exception) { if (manual) postToast(fragment, "Update check failed") }
        }.start()
    }

    private fun showCard(fragment: Fragment, info: UpdateInfo, card: View, titleView: TextView, subtitleView: TextView, progressBar: ProgressBar, laterBtn: View, changelogBtn: View, updateBtn: TextView) {
        val sizeMb = if (info.fileSize > 0L) String.format(Locale.US, " • %.1f MB", info.fileSize / 1048576.0) else ""
        titleView.text = "Update Ready • ${info.versionName}$sizeMb"
        subtitleView.text = info.changelog
        progressBar.visibility = View.GONE
        updateBtn.text = if (readyApkFile?.exists() == true) "Install Now" else "Update Now"
        card.visibility = View.VISIBLE
        laterBtn.setOnClickListener { dismissedForSession = true; card.visibility = View.GONE }
        changelogBtn.setOnClickListener {
            val ctx = fragment.context ?: return@setOnClickListener
            AlertDialog.Builder(ctx).setTitle("Changelog • ${info.versionName}").setMessage(info.changelog).setPositiveButton("OK", null).show()
        }
        updateBtn.setOnClickListener {
            if (isDownloading) return@setOnClickListener
            val existing = readyApkFile
            if (existing != null && existing.exists()) { fragment.context?.let { installApk(it, existing) }; return@setOnClickListener }
            startDownload(fragment, info, subtitleView, progressBar, updateBtn)
        }
    }

    private fun startDownload(fragment: Fragment, info: UpdateInfo, subtitleView: TextView, progressBar: ProgressBar, updateBtn: TextView) {
        val appCtx = fragment.context?.applicationContext ?: return
        isDownloading = true
        updateBtn.text = "Downloading..."
        progressBar.visibility = View.VISIBLE
        progressBar.isIndeterminate = false
        progressBar.max = 100
        progressBar.progress = 0
        subtitleView.text = "Connecting to GitHub Releases..."
        Thread {
            try {
                client.newCall(Request.Builder().url(info.downloadUrl).build()).execute().use { res ->
                    if (!res.isSuccessful || res.body == null) throw IllegalStateException("HTTP ${res.code}")
                    val body = res.body!!
                    val total = if (body.contentLength() > 0) body.contentLength() else info.fileSize
                    val outFile = File(appCtx.cacheDir, "zein_update.apk")
                    if (outFile.exists()) outFile.delete()
                    var downloaded = 0L
                    var lastUi = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16384)
                            while (true) {
                                val read = input.read(buf); if (read == -1) break
                                output.write(buf, 0, read); downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastUi > 150) {
                                    lastUi = now
                                    val pct = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
                                    val dlMb = downloaded / 1048576.0; val totMb = if (total > 0) total / 1048576.0 else 0.0
                                    fragment.activity?.runOnUiThread {
                                        if (fragment.isAdded) {
                                            progressBar.progress = pct
                                            subtitleView.text = if (totMb > 0) String.format(Locale.US, "Downloading %s (%.1f / %.1f MB)...", info.versionName, dlMb, totMb) else String.format(Locale.US, "Downloading %.1f MB...", dlMb)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    readyApkFile = outFile; isDownloading = false
                    fragment.activity?.runOnUiThread {
                        if (fragment.isAdded) {
                            progressBar.progress = 100
                            subtitleView.text = "Ready to install ${info.versionName}"
                            updateBtn.text = "Install Now"
                            fragment.context?.let { installApk(it, outFile) }
                        }
                    }
                }
            } catch (e: Exception) {
                isDownloading = false
                fragment.activity?.runOnUiThread {
                    if (fragment.isAdded) {
                        progressBar.visibility = View.GONE
                        updateBtn.text = "Update Now"
                        subtitleView.text = "Download failed: ${e.message}"
                    }
                }
            }
        }.start()
    }

    private fun installApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(context, "Allow 'Install unknown apps' for ZeinLauncher, then tap Install Now.", Toast.LENGTH_LONG).show()
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apkFile)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    private fun postToast(fragment: Fragment, msg: String) {
        fragment.activity?.runOnUiThread {
            if (fragment.isAdded) Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_SHORT).show()
        }
    }
}
