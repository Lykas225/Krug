package com.nexo.family.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Простой режим: крупный текст и только самые нужные вкладки. */
object SimplePrefs {
    private var app: Context? = null
    var enabled by mutableStateOf(false)
        private set

    fun init(context: Context) {
        app = context.applicationContext
        enabled = app?.getSharedPreferences("nexo_simple", Context.MODE_PRIVATE)?.getBoolean("enabled", false) ?: false
    }

    fun update(value: Boolean) {
        enabled = value
        app?.getSharedPreferences("nexo_simple", Context.MODE_PRIVATE)?.edit()?.putBoolean("enabled", value)?.apply()
    }
}
