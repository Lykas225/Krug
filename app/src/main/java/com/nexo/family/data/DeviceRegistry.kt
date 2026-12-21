package com.nexo.family.data

import android.content.Context
import android.os.Build
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class DeviceInfo(val id: String, val name: String, val appVersion: String, val lastSeen: String, val isThis: Boolean)

/** Список устройств, на которых выполнен вход в аккаунт. */
object DeviceRegistry {
    private val http = OkHttpClient.Builder().addInterceptor(AuthInterceptor()).build()

    internal fun deviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences("nexo_device", Context.MODE_PRIVATE)
        return prefs.getString("id", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("id", it).apply() }
    }

    private fun request(context: Context, path: String): Request.Builder? {
        val storage = SessionStorage(context.applicationContext)
        val config = storage.getServerConfig()
        val token = storage.getSession()?.accessToken ?: return null
        return Request.Builder().url("${config.url}/rest/v1/$path")
            .addHeader("apikey", config.anonKey)
            .addHeader("Authorization", "Bearer $token")
    }

    /** Записывает или обновляет это устройство. Вызывается при запуске приложения. */
    suspend fun register(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            val body = JSONObject()
                .put("device_id", deviceId(context))
                .put("device_name", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
                .put("app_version", version)
                .put("last_seen", java.time.Instant.now().toString())
            val req = request(context, "user_devices?on_conflict=user_id,device_id")
                ?.addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                ?.post(body.toString().toRequestBody("application/json".toMediaType()))?.build() ?: return@runCatching
            http.newCall(req).execute().close()
        }
    }

    suspend fun load(context: Context): List<DeviceInfo>? = withContext(Dispatchers.IO) {
        runCatching {
            val me = deviceId(context)
            val req = request(context, "user_devices?select=device_id,device_name,app_version,last_seen&order=last_seen.desc")?.build()
                ?: return@runCatching null
            http.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val array = JSONArray(response.body?.string().orEmpty())
                (0 until array.length()).map {
                    val row = array.getJSONObject(it)
                    DeviceInfo(
                        id = row.optString("device_id"),
                        name = row.optString("device_name"),
                        appVersion = row.optString("app_version"),
                        lastSeen = row.optString("last_seen"),
                        isThis = row.optString("device_id") == me
                    )
                }
            }
        }.getOrNull()
    }
}
