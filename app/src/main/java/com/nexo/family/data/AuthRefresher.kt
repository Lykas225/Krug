package com.nexo.family.data

import android.content.Context
import android.util.Base64
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Автоматическое обновление токена входа (JWT живёт ~1 час).
 * Раньше токен обновлялся только при запуске приложения, и после часа работы
 * отправка сообщений падала с ошибкой "JWT expired".
 */
object AuthRefresher {
    @Volatile
    private var storage: SessionStorage? = null
    private val lock = Any()
    private val plainHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun init(context: Context) {
        storage = SessionStorage(context.applicationContext)
    }

    fun isExpired(jwt: String, skewSeconds: Long = 30): Boolean {
        return try {
            val parts = jwt.split(".")
            if (parts.size < 2) return false
            val json = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
            val exp = JSONObject(json).optLong("exp", 0L)
            exp > 0 && exp <= System.currentTimeMillis() / 1000 + skewSeconds
        } catch (_: Exception) {
            false
        }
    }

    /** Возвращает действующий access-токен (при необходимости обновляет его). null — не удалось. */
    fun freshToken(staleToken: String): String? {
        val st = storage ?: return null
        return synchronized(lock) {
            val s = st.getSession() ?: return@synchronized null
            // Токен уже обновил другой запрос
            if (s.accessToken != staleToken && !isExpired(s.accessToken)) {
                return@synchronized s.accessToken
            }
            val config = st.getServerConfig()
            if (!config.isConfigured) return@synchronized null
            try {
                val payload = JSONObject().put("refresh_token", s.refreshToken)
                val req = Request.Builder()
                    .url("${config.url}/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                plainHttp.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) return@use null
                    val obj = JSONObject(raw)
                    val access = obj.optString("access_token", "")
                    val refresh = obj.optString("refresh_token", "")
                    val userId = obj.optJSONObject("user")?.optString("id", "").orEmpty().ifEmpty { s.userId }
                    if (access.isEmpty() || refresh.isEmpty()) return@use null
                    st.saveSession(StoredSession(access, refresh, userId, s.email))
                    access
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}

class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        val auth = request.header("Authorization")
        if (request.url.encodedPath.startsWith("/auth/v1/") || auth == null || !auth.startsWith("Bearer ")) {
            return chain.proceed(request)
        }
        var token = auth.removePrefix("Bearer ").trim()

        // Токен уже просрочен — обновляем до отправки запроса
        if (AuthRefresher.isExpired(token)) {
            AuthRefresher.freshToken(token)?.let { fresh ->
                token = fresh
                request = request.newBuilder().header("Authorization", "Bearer $fresh").build()
            }
        }

        val response = chain.proceed(request)
        if (response.code != 401 && response.code != 400) return response

        val body = try {
            response.peekBody(4096).string()
        } catch (_: Exception) {
            ""
        }
        val expired = body.contains("JWT expired", ignoreCase = true) ||
            body.contains("InvalidJWT", ignoreCase = true) ||
            body.contains("\"exp\" claim", ignoreCase = true)
        if (!expired) return response

        val fresh = AuthRefresher.freshToken(token) ?: return response
        response.close()
        return chain.proceed(request.newBuilder().header("Authorization", "Bearer $fresh").build())
    }
}
