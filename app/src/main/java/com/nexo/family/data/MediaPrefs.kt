package com.nexo.family.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Автозагрузка фото в чатах: 0 — всегда, 1 — только по Wi‑Fi, 2 — никогда. */
object MediaPrefs {
    private var app: Context? = null
    fun init(context: Context) { app = context.applicationContext }

    private val prefs get() = app?.getSharedPreferences("nexo_media", Context.MODE_PRIVATE)

    var autoload: Int
        get() = prefs?.getInt("autoload", 0) ?: 0
        set(value) { prefs?.edit()?.putInt("autoload", value)?.apply() }

    fun shouldAutoload(): Boolean {
        val context = app ?: return true
        return when (autoload) {
            2 -> false
            1 -> runCatching {
                val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = manager.getNetworkCapabilities(manager.activeNetwork)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            }.getOrDefault(true)
            else -> true
        }
    }

    /** Размер временных файлов (кэш редакторов, плееров, копий). */
    fun cacheSize(): Long = app?.cacheDir?.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }

    fun clearCache(): Int {
        var count = 0
        app?.cacheDir?.listFiles().orEmpty().filter { it.isFile }.forEach { if (it.delete()) count++ }
        return count
    }
}
