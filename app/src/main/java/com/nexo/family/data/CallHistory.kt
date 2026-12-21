package com.nexo.family.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

data class CallRecord(
    val starterId: String,
    val starterName: String,
    val isVideo: Boolean,
    val status: String,
    val createdAt: String
)

/** История звонков семьи из таблицы call_sessions. */
object CallHistory {
    private val http = OkHttpClient.Builder().addInterceptor(AuthInterceptor()).build()

    suspend fun load(context: Context): List<CallRecord>? = withContext(Dispatchers.IO) {
        runCatching {
            val storage = SessionStorage(context.applicationContext)
            val config = storage.getServerConfig()
            val token = storage.getSession()?.accessToken ?: return@runCatching null
            val url = "${config.url}/rest/v1/call_sessions" +
                "?select=started_by,starter_name,call_type,status,created_at&order=created_at.desc&limit=60"
            val request = Request.Builder().url(url)
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $token")
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val array = JSONArray(response.body?.string().orEmpty())
                (0 until array.length()).map {
                    val row = array.getJSONObject(it)
                    CallRecord(
                        starterId = row.optString("started_by"),
                        starterName = row.optString("starter_name").ifBlank { "Участник" },
                        isVideo = row.optString("call_type") == "video",
                        status = row.optString("status"),
                        createdAt = row.optString("created_at")
                    )
                }
            }
        }.getOrNull()
    }
}
