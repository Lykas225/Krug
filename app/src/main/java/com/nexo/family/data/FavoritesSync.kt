package com.nexo.family.data

import android.content.Context
import android.util.Base64
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Синхронизация «Избранного» с приватным бакетом favorites в Supabase Storage. */
class FavoritesSync(context: Context) {
    private val storage = SessionStorage(context.applicationContext)
    private val http = OkHttpClient.Builder().addInterceptor(AuthInterceptor()).build()
    private val userId = storage.getSession()?.userId.orEmpty()

    val dir = File(context.filesDir, "favorites/$userId").apply {
        mkdirs()
        // переносим записи, сохранённые в прошлой версии
        parentFile?.listFiles()?.filter { it.isFile }?.forEach { it.renameTo(File(this, it.name)) }
    }
    private val synced = File(dir, ".synced")

    fun files(): List<File> = dir.listFiles().orEmpty()
        .filter { !it.name.startsWith(".") }.sortedByDescending { it.name }

    private fun key(name: String) =
        Base64.encodeToString(name.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun request(path: String): Request.Builder {
        val config = storage.getServerConfig()
        val token = storage.getSession()?.accessToken ?: error("Нет входа")
        return Request.Builder().url("${config.url}/storage/v1/object/$path")
            .addHeader("apikey", config.anonKey)
            .addHeader("Authorization", "Bearer $token")
    }

    private fun run(request: Request): String = http.newCall(request).execute().use {
        check(it.isSuccessful) { "HTTP ${it.code}" }
        it.body?.string().orEmpty()
    }

    /** true — всё совпадает с сервером. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val query = JSONObject().put("prefix", userId).put("limit", 1000)
                    .toString().toRequestBody("application/json".toMediaType())
                val array = JSONArray(run(request("list/favorites").post(query).build()))
                val remote = (0 until array.length()).map { array.getJSONObject(it).getString("name") }.toSet()
                val before = if (synced.exists()) synced.readLines().toSet() else emptySet()
                val done = mutableSetOf<String>()
                var ok = true
                val local = files().associateBy { key(it.name) }

                for ((k, file) in local) {
                    if (k in remote) done += k
                    else if (k in before && remote.isNotEmpty()) file.delete() // удалено на другом устройстве
                    else runCatching {
                        val body = file.asRequestBody("application/octet-stream".toMediaType())
                        run(request("favorites/$userId/$k").post(body).build())
                        done += k
                    }.onFailure { ok = false }
                }
                for (k in remote - local.keys) runCatching {
                    val name = File(String(Base64.decode(k, Base64.URL_SAFE))).name
                    val part = File(dir, ".part")
                    http.newCall(request("authenticated/favorites/$userId/$k").build()).execute().use {
                        check(it.isSuccessful)
                        part.outputStream().use { out -> it.body!!.byteStream().copyTo(out) }
                    }
                    check(part.renameTo(File(dir, name)))
                    done += k
                }.onFailure { ok = false }

                synced.writeText(done.joinToString("\n"))
                ok
            }.getOrDefault(false)
        }
    }

    suspend fun delete(file: File): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val k = key(file.name)
            val uploaded = synced.exists() && k in synced.readLines()
            val removed = !uploaded || runCatching { run(request("favorites/$userId/$k").delete().build()) }.isSuccess
            if (removed) file.delete()
            removed
        }
    }

    private companion object { val lock = Mutex() }
}
