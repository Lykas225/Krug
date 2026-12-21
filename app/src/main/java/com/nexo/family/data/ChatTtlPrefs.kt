package com.nexo.family.data

import android.content.Context

/** Таймер исчезающих сообщений для каждого чата: сколько секунд живёт отправленное вами сообщение. */
object ChatTtlPrefs {
    private var app: Context? = null
    private val prefs get() = app?.getSharedPreferences("nexo_chat_ttl", Context.MODE_PRIVATE)

    fun init(context: Context) { app = context.applicationContext }

    fun seconds(chatId: String): Int = prefs?.getInt(chatId, 0) ?: 0

    fun set(chatId: String, seconds: Int) {
        prefs?.edit()?.putInt(chatId, seconds)?.apply()
    }
}
