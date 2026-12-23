package com.zein.launcher.renderer

import android.content.Context
import com.zein.launcher.feature.log.Logging
import com.zein.launcher.renderer.renderers.FreedrenoRenderer
import com.zein.launcher.renderer.renderers.GL4ESRenderer
import com.zein.launcher.renderer.renderers.PanfrostRenderer
import com.zein.launcher.renderer.renderers.VirGLRenderer
import com.zein.launcher.renderer.renderers.VulkanZinkRenderer
import com.zein.launcher.utils.ZHTools
import net.kdt.pojavlaunch.Architecture
import net.kdt.pojavlaunch.Tools

object Renderers {
    private val renderers: MutableList<RendererInterface> = mutableListOf()
    private var compatibleRenderers: Pair<RenderersList, MutableList<RendererInterface>>? = null
    private var currentRenderer: RendererInterface? = null
    private var isInitialized: Boolean = false

    fun init(reset: Boolean = false) {
        if (isInitialized && !reset) return
        isInitialized = true
        if (reset) {
            renderers.clear()
            compatibleRenderers = null
            currentRenderer = null
        }
        addRenderers(
            GL4ESRenderer(),
            VulkanZinkRenderer(),
            VirGLRenderer(),
            FreedrenoRenderer(),
            PanfrostRenderer()
        )
    }

    fun getCompatibleRenderers(context: Context): Pair<RenderersList, List<RendererInterface>> = compatibleRenderers ?: run {
        val deviceHasVulkan = Tools.checkVulkanSupport(context.packageManager)
        val deviceHasZinkBinary = !(Architecture.is32BitsDevice() && Architecture.isx86Device())
        val isAdreno = ZHTools.isAdrenoGPU()

        val compatibleRenderers1: MutableList<RendererInterface> = mutableListOf()
        renderers.forEach { renderer ->
            val rid = renderer.getRendererId()
            if (rid.contains("vulkan") && !deviceHasVulkan) return@forEach
            if (rid.contains("zink") && !deviceHasZinkBinary) return@forEach
            if (rid.contains("virgl")) return@forEach
            if (rid.contains("panfrost") && isAdreno) return@forEach
            if (rid.contains("freedreno") && !isAdreno) return@forEach
            compatibleRenderers1.add(renderer)
        }
        if (compatibleRenderers1.isEmpty()) compatibleRenderers1.addAll(renderers)

        val rendererIdentifiers: MutableList<String> = mutableListOf()
        val rendererNames: MutableList<String> = mutableListOf()
        compatibleRenderers1.forEach { renderer ->
            rendererIdentifiers.add(renderer.getUniqueIdentifier())
            rendererNames.add(renderer.getRendererName())
        }

        val rendererPair = Pair(RenderersList(rendererIdentifiers, rendererNames), compatibleRenderers1)
        compatibleRenderers = rendererPair
        rendererPair
    }

    @JvmStatic
    fun addRenderers(vararg renderers: RendererInterface) {
        renderers.forEach { addRenderer(it) }
    }

    @JvmStatic
    fun addRenderer(renderer: RendererInterface): Boolean {
        return if (this.renderers.any { it.getUniqueIdentifier() == renderer.getUniqueIdentifier() }) {
            Logging.w("Renderers", "Duplicate renderer: ${renderer.getRendererName()}")
            false
        } else {
            this.renderers.add(renderer)
            Logging.i("Renderers", "Renderer loaded: ${renderer.getRendererName()} (${renderer.getRendererId()} - ${renderer.getUniqueIdentifier()})")
            true
        }
    }

    fun setCurrentRenderer(context: Context, uniqueIdentifier: String, retryToFirstOnFailure: Boolean = true) {
        if (!isInitialized) throw IllegalStateException("Uninitialized renderer!")
        val list = getCompatibleRenderers(context).second
        currentRenderer = list.find { it.getUniqueIdentifier() == uniqueIdentifier } ?: run {
            if (retryToFirstOnFailure) list[0] else null
        }
    }

    fun selectSafeRendererForVersion(context: Context, mcVersion: String?, preferredId: String) {
        if (!isInitialized) throw IllegalStateException("Uninitialized renderer!")
        val list = getCompatibleRenderers(context).second
        var target = list.find { it.getUniqueIdentifier() == preferredId }
        val isLegacyGl4es = target == null ||
            target.getUniqueIdentifier() == "8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7" ||
            target.getRendererId().contains("opengles2") ||
            target.getRendererId().contains("virgl")

        if (isModernGlVersion(mcVersion ?: "") && isLegacyGl4es) {
            target = list.find { it.getUniqueIdentifier() == "com.fcl.plugin.mobileglues" }
                ?: list.find { it.getUniqueIdentifier() == "0fa435e2-46df-45c9-906c-b29606aaef00" }
                ?: list.find { it.getRendererId().contains("freedreno") || it.getRendererId().contains("panfrost") }
                ?: list.firstOrNull()
        }
        currentRenderer = target ?: list.firstOrNull()
    }

    private fun isModernGlVersion(ver: String): Boolean {
        return Regex("(\\d+)\\.(\\d+)(?:\\.(\\d+))?").findAll(ver).any { m ->
            val major = m.groupValues[1].toIntOrNull() ?: return@any false
            val minor = m.groupValues[2].toIntOrNull() ?: return@any false
            val patch = m.groupValues[3].toIntOrNull() ?: 0
            major >= 26 || major > 1 || minor > 21 || (minor == 21 && patch >= 5)
        }
    }

    fun getCurrentRenderer(): RendererInterface {
        if (!isInitialized) throw IllegalStateException("Uninitialized renderer!")
        return currentRenderer ?: throw IllegalStateException("Current renderer not set")
    }

    fun isCurrentRendererValid(): Boolean = isInitialized && this.currentRenderer != null
}
