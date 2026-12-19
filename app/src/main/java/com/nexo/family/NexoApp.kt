package com.nexo.family

import android.app.Application
import com.nexo.family.data.AuthRefresher
import com.nexo.family.data.CrashReporter
import com.nexo.family.data.PushHelper
import com.nexo.family.ui.theme.ThemeManager

class NexoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        AuthRefresher.init(this)
        ThemeManager.init(this)
        com.nexo.family.data.MediaPrefs.init(this)
        com.nexo.family.data.ChatPrefs.init(this)
        PushHelper.initFirebase(this)
    }
}
