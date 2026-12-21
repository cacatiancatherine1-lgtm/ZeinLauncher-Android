package com.zein.launcher.utils

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import androidx.core.content.ContextCompat
import com.getkeepsafe.taptargetview.TapTarget
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import com.zein.launcher.R
import com.zein.launcher.feature.log.Logging.e
import com.zein.launcher.utils.path.PathManager
import net.kdt.pojavlaunch.Tools
import java.io.FileWriter

class NewbieGuideUtils {
    @SuppressLint("NonConstantResourceId")
    companion object {
        private const val TEXT_COLOR = R.color.black_or_white
        private const val TARGET_CIRCLE_COLOR = R.color.background_menu_element
        private val NEWBIE_TAGS: MutableList<String> = ArrayList()

        init {
            PathManager.FILE_NEWBIE_GUIDE.apply {
                runCatching {
                    if (!exists()) {
                        parentFile?.mkdirs()
                        createNewFile()
                        writeText("[]")
                    }
                    val read = Tools.read(this)
                    if (!read.isNullOrBlank()) {
                        val parsed = JsonParser.parseString(read)
                        if (parsed.isJsonArray) {
                            for (jsonElement in parsed.asJsonArray) {
                                NEWBIE_TAGS.add(jsonElement.asString)
                            }
                        }
                    }
                }.getOrElse { ex ->
                    e("Newbie Guide Utils", Tools.printToString(ex))
                }
            }
        }

        @JvmStatic
        fun showOnlyOne(tag: String): Boolean {
            if (!NEWBIE_TAGS.contains(tag)) {
                NEWBIE_TAGS.add(tag)
                saveTags()
                return false
            }
            return true
        }

        private fun saveTags() {
            val jsonArray = JsonArray()
            for (tag in NEWBIE_TAGS) jsonArray.add(tag)
            runCatching {
                FileWriter(PathManager.FILE_NEWBIE_GUIDE).use { Gson().toJson(jsonArray, it) }
            }.getOrElse { ex -> e("Write Newbie Guide Tags", Tools.printToString(ex)) }
        }

        @JvmStatic
        fun getSimpleTarget(context: Context, view: View?, title: String, desc: String): TapTarget {
            return TapTarget.forView(view, title, desc)
                .titleTextColor(TEXT_COLOR)
                .descriptionTextColor(TEXT_COLOR)
                .targetCircleColorInt(ContextCompat.getColor(context, TARGET_CIRCLE_COLOR))
        }

        @JvmStatic
        fun getSimpleTarget(context: Context, view: View?, title: String): TapTarget {
            return TapTarget.forView(view, title)
                .titleTextColor(TEXT_COLOR)
                .targetCircleColorInt(ContextCompat.getColor(context, TARGET_CIRCLE_COLOR))
        }
    }
}
