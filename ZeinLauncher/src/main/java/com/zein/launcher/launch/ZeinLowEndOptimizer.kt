package com.zein.launcher.launch

import android.app.ActivityManager
import android.content.Context
import com.zein.launcher.context.ContextExecutor
import java.io.File

object ZeinLowEndOptimizer {
    private fun memInfo(): Pair<Long, Long> {
        return runCatching {
            val app = ContextExecutor.getApplication()
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            (mi.totalMem / 1048576L) to (mi.availMem / 1048576L)
        }.getOrDefault(0L to 0L)
    }

    @JvmStatic
    fun isLowEndDevice(): Boolean {
        val (totalMb, availMb) = memInfo()
        return (totalMb in 1L..4608L) || (availMb in 1L..1600L)
    }

    @JvmStatic
    fun effectiveResolution(configuredRatio: Int): Int {
        return if (isLowEndDevice()) configuredRatio.coerceAtMost(60) else configuredRatio
    }
    @JvmStatic
    fun applyJvmArgs(userArgs: MutableList<String>, requestedMaxRam: Int) {
        val (totalMb, _) = memInfo()
        val low = isLowEndDevice()
        val maxRam = if (low && totalMb > 0L) {
            requestedMaxRam.coerceAtMost(((totalMb * 0.48).toInt()).coerceIn(768, 2048))
        } else requestedMaxRam
        val minRam = (maxRam / 2).coerceIn(256, 512)
        userArgs.add("-Xms${minRam}M")
        userArgs.add("-Xmx${maxRam}M")
        userArgs.add("-XX:+UseG1GC")
        userArgs.add("-Djava.net.preferIPv4Stack=true")
        if (!low) {
            userArgs.add("-XX:MaxGCPauseMillis=35")
            return
        }
        userArgs.addAll(listOf(
            "-XX:MaxGCPauseMillis=18", "-XX:+ParallelRefProcEnabled",
            "-XX:+UnlockExperimentalVMOptions", "-XX:+DisableExplicitGC",
            "-XX:G1NewSizePercent=25", "-XX:G1MaxNewSizePercent=40",
            "-XX:G1HeapRegionSize=4M", "-XX:G1ReservePercent=15",
            "-XX:InitiatingHeapOccupancyPercent=20", "-XX:G1MixedGCCountTarget=4",
            "-XX:SurvivorRatio=32", "-XX:+UseStringDeduplication",
            "-XX:+PerfDisableSharedMem", "-Djdk.nio.maxCachedBufferSize=262144"
        ))
    }
    @JvmStatic
    fun optimizeGameDir(gameDir: File) {
        if (!isLowEndDevice()) return
        runCatching {
            if (!gameDir.exists()) gameDir.mkdirs()
            val opt = File(gameDir, "options.txt")
            val ov = linkedMapOf(
                "renderDistance" to "4", "simulationDistance" to "4",
                "graphicsMode" to "0", "ao" to "false",
                "renderClouds" to "\"false\"", "particles" to "2",
                "entityShadows" to "false", "mipmapLevels" to "0",
                "enableVsync" to "false", "maxFps" to "120",
                "biomeBlendRadius" to "0", "entityDistanceScaling" to "0.5",
                "skipMultiplayerWarning" to "true"
            )
            val lines = if (opt.exists()) opt.readLines().toMutableList() else mutableListOf()
            val seen = HashSet<String>()
            for (i in lines.indices) {
                val idx = lines[i].indexOf(':')
                if (idx > 0) ov[lines[i].substring(0, idx)]?.let {
                    lines[i] = "${lines[i].substring(0, idx)}:$it"; seen.add(lines[i].substring(0, idx))
                }
            }
            for ((k, v) in ov) if (!seen.contains(k)) lines.add("$k:$v")
            opt.writeText(lines.joinToString("\n") + "\n")
        }
    }
}
