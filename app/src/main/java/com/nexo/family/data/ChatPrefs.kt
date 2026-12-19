package com.nexo.family.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily

/** Размер и шрифт текста в чатах. */
object ChatPrefs {
    private var app: Context? = null
    private val prefs get() = app?.getSharedPreferences("nexo_chat", Context.MODE_PRIVATE)

    /** Масштаб текста: 0.85, 1.0, 1.15 или 1.3. */
    var scale by mutableStateOf(1f)
        private set

    /** Название шрифта: system, sans, serif, mono, cursive. */
    var fontName by mutableStateOf("system")
        private set

    fun init(context: Context) {
        app = context.applicationContext
        scale = prefs?.getFloat("scale", 1f) ?: 1f
        fontName = prefs?.getString("font", "system") ?: "system"
    }

    fun updateScale(value: Float) {
        scale = value
        prefs?.edit()?.putFloat("scale", value)?.apply()
    }

    fun updateFont(name: String) {
        fontName = name
        prefs?.edit()?.putString("font", name)?.apply()
    }

    val family: FontFamily
        get() = when (fontName) {
            "sans" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "cursive" -> FontFamily.Cursive
            else -> FontFamily.Default
        }
}
