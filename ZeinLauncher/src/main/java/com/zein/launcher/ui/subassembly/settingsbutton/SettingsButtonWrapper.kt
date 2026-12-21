package com.zein.launcher.ui.subassembly.settingsbutton

import android.view.View
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import com.zein.launcher.R

class SettingsButtonWrapper(val button: ImageButton) {
    private var onTypeChangeListener: OnTypeChangeListener? = null
    private var buttonType: ButtonType? = ButtonType.SETTINGS

    init {
        button.visibility = View.GONE
    }

    fun setButtonType(type: ButtonType) {
        if (buttonType != type) {
            buttonType = type
            if (type == ButtonType.SETTINGS) {
                button.visibility = View.GONE
            } else {
                button.visibility = View.VISIBLE
                button.setImageDrawable(ContextCompat.getDrawable(button.context, R.drawable.ic_menu_home))
            }
            onTypeChangeListener?.onChange(type)
        }
    }

    fun setOnTypeChangeListener(listener: OnTypeChangeListener) { onTypeChangeListener = listener }
}

enum class ButtonType {
    SETTINGS, HOME
}
