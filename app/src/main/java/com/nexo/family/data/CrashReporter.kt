package com.nexo.family.data

import android.content.Context
import java.io.PrintWriter
import java.io.StringWriter

/** Сохраняет текст последней ошибки, чтобы показать его после перезапуска приложения. */
object CrashReporter {
    private const val PREFS = "nexo_crash"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val text = "Поток: ${thread.name}\n" + sw.toString().take(6000)
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString("last", text)
                    .commit()
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Возвращает и стирает текст последней ошибки. */
    fun popLast(context: Context): String? {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val text = p.getString("last", null)
        if (text != null) p.edit().remove("last").apply()
        return text
    }
}
