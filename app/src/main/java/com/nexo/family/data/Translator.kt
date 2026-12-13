package com.nexo.family.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** Перевод текста сообщений (бесплатный публичный сервис Google Translate, ключ не нужен). */
object Translator {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun request(text: String, target: String): Pair<String, String>? {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$target&dt=t&q=" +
            Uri.encode(text.take(1500))
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val root = JSONArray(resp.body?.string().orEmpty())
            val parts = root.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.optJSONArray(i)?.optString(0, "").orEmpty())
            }
            val detected = if (root.length() > 2) root.optString(2, "") else ""
            return sb.toString() to detected
        }
    }

    /** Переводит на русский; если сообщение уже на русском, переводит на английский. */
    suspend fun translate(text: String): String? = withContext(Dispatchers.IO) {
        try {
            val first = request(text, "ru") ?: return@withContext null
            if (first.second == "ru") request(text, "en")?.first else first.first
        } catch (_: Throwable) {
            null
        }
    }
}
