package com.nexo.family.data

import android.content.Context
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Резервная копия «Избранного» в скрытой папке приложения на Google Диске. */
object DriveBackup {
    private val http = OkHttpClient()
    private val lock = Mutex()
    private val json = "application/json".toMediaType()
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"

    private fun content(dir: File) = dir.listFiles().orEmpty()
        .filter { !it.name.startsWith(".") }.sortedBy { it.name }

    /** Возвращает true, если файлы были восстановлены с Диска. */
    suspend fun sync(context: Context, dir: File, token: String): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            fun request(url: String) = Request.Builder().url(url).addHeader("Authorization", "Bearer $token")
            val name = "favorites_${dir.name}.zip"
            val listUrl = API.toHttpUrl().newBuilder()
                .addQueryParameter("spaces", "appDataFolder")
                .addQueryParameter("q", "name='$name'")
                .addQueryParameter("fields", "files(id)").build().toString()
            val found = http.newCall(request(listUrl).build()).execute().use {
                check(it.isSuccessful) { "Диск: HTTP ${it.code}" }
                JSONObject(it.body!!.string()).getJSONArray("files")
            }
            val id = if (found.length() > 0) found.getJSONObject(0).getString("id") else null
            val marker = File(dir, ".drive")
            var restored = false

            // Первый запуск после установки: сначала забираем копию
            if (!marker.exists() && id != null) {
                http.newCall(request("$API/$id?alt=media").build()).execute().use { response ->
                    check(response.isSuccessful) { "Диск: HTTP ${response.code}" }
                    ZipInputStream(response.body!!.byteStream()).use { zip ->
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            val target = File(dir, File(entry.name).name)
                            if (entry.isDirectory || target.exists()) continue
                            val part = File(dir, ".part-drive")
                            part.outputStream().use { zip.copyTo(it) }
                            check(part.renameTo(target))
                            restored = true
                        }
                    }
                }
            }

            val files = content(dir)
            val signature = files.joinToString("\n") { "${it.name}:${it.length()}" }
            // Пустым списком копию не затираем
            if (files.isEmpty() || (marker.exists() && marker.readText() == signature && id != null)) return@withLock restored

            val archive = File(context.cacheDir, "drive-favorites.zip")
            ZipOutputStream(archive.outputStream()).use { zip ->
                files.forEach { file ->
                    zip.putNextEntry(ZipEntry(file.name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            val meta = JSONObject()
            if (id == null) meta.put("name", name).put("parents", JSONArray().put("appDataFolder"))
            val body = meta.toString().toRequestBody(json)
            val start = if (id == null) request("$UPLOAD?uploadType=resumable").post(body)
            else request("$UPLOAD/$id?uploadType=resumable").patch(body)
            val session = http.newCall(start.build()).execute().use {
                check(it.isSuccessful) { "Диск: HTTP ${it.code}" }
                it.header("Location")!!
            }
            val data = archive.asRequestBody("application/zip".toMediaType())
            http.newCall(request(session).put(data).build()).execute().use {
                check(it.isSuccessful) { "Диск: HTTP ${it.code}" }
            }
            archive.delete()
            marker.writeText(signature)
            restored
        }
    }
}
