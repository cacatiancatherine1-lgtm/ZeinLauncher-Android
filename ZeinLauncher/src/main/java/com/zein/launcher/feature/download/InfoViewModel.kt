package com.zein.launcher.feature.download

import androidx.lifecycle.ViewModel
import com.zein.launcher.feature.download.item.InfoItem
import com.zein.launcher.feature.download.platform.AbstractPlatformHelper

class InfoViewModel : ViewModel() {
    var platformHelper: AbstractPlatformHelper? = null
    var infoItem: InfoItem? = null
}