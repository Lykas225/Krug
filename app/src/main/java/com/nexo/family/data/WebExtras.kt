package com.nexo.family.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val webHttp = OkHttpClient.Builder()
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .followRedirects(true)
    .build()

private const val BROWSER_UA =
    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

private fun readLimited(body: ResponseBody, limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    body.byteStream().use { input ->
        while (out.size() < limit) {
            val n = input.read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n <= 0) break
            out.write(buf, 0, n)
        }
    }
    return out.toByteArray()
}

private fun decodeSampled(bytes: ByteArray, targetWidth: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

/** Предпросмотр ссылки (название, описание, картинка) — загружается на устройстве. */
object LinkPreviewLoader {
    data class Preview(
        val site: String,
        val title: String?,
        val description: String?,
        val image: Bitmap?
    )

    private val cache = object : LinkedHashMap<String, Preview>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Preview>?): Boolean = size > 60
    }
    private val failed = HashSet<String>()
    // Multiple visible cards may request the same URL at the same time.
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Preview?>>()

    suspend fun load(url: String): Preview? = withContext(Dispatchers.IO) {
        synchronized(cache) { cache[url] }?.let { return@withContext it }
        if (synchronized(failed) { url in failed }) return@withContext null

        val pending = CompletableDeferred<Preview?>()
        val existing = inFlight.putIfAbsent(url, pending)
        if (existing != null) return@withContext existing.await()

        try {
            val result = try {
                fetch(url)
            } catch (_: Exception) {
                null
            }
            if (result != null) {
                synchronized(cache) { cache[url] = result }
            } else {
                synchronized(failed) { failed.add(url) }
            }
            pending.complete(result)
            result
        } catch (error: Throwable) {
            pending.completeExceptionally(error)
            throw error
        } finally {
            inFlight.remove(url, pending)
        }
    }

    private fun isPrivateHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "localhost" || h.startsWith("127.") || h.startsWith("10.") ||
            h.startsWith("192.168.") || h.startsWith("169.254.") || h.endsWith(".local") ||
            Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(h)
    }

    private fun fetch(url: String): Preview? {
        val uri = Uri.parse(url)
        val host = uri.host ?: return null
        if (uri.scheme != "http" && uri.scheme != "https") return null
        if (isPrivateHost(host)) return null
        val site = host.removePrefix("www.")
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,image/*;q=0.8")
            .build()
        webHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val type = resp.header("Content-Type").orEmpty().lowercase()
            val body = resp.body ?: return null
            if (type.startsWith("image/")) {
                val bytes = readLimited(body, 2_000_000)
                val bmp = decodeSampled(bytes, 640) ?: return null
                return Preview(site, null, null, bmp)
            }
            if (!type.contains("html")) return null
            val html = String(readLimited(body, 300_000), Charsets.UTF_8)
            val title = meta(html, "og:title") ?: meta(html, "twitter:title") ?: titleTag(html)
            val desc = meta(html, "og:description") ?: meta(html, "twitter:description") ?: meta(html, "description")
            val imageUrl = meta(html, "og:image") ?: meta(html, "twitter:image")
            var image: Bitmap? = null
            if (!imageUrl.isNullOrBlank()) {
                image = try {
                    val abs = URL(URL(url), imageUrl).toString()
                    val imgReq = Request.Builder().url(abs).header("User-Agent", BROWSER_UA).build()
                    webHttp.newCall(imgReq).execute().use { r ->
                        val b = r.body
                        if (r.isSuccessful && b != null) decodeSampled(readLimited(b, 1_500_000), 640) else null
                    }
                } catch (_: Throwable) {
                    null
                }
            }
            if (title == null && image == null) return null
            return Preview(site, title, desc, image)
        }
    }

    private fun meta(html: String, prop: String): String? {
        val p = Regex.escape(prop)
        val r1 = Regex("<meta[^>]+(?:property|name)\\s*=\\s*\"$p\"[^>]*content\\s*=\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE)
        val r2 = Regex("<meta[^>]+content\\s*=\\s*\"([^\"]*)\"[^>]*(?:property|name)\\s*=\\s*\"$p\"", RegexOption.IGNORE_CASE)
        val raw = (r1.find(html) ?: r2.find(html))?.groupValues?.get(1) ?: return null
        return decodeEntities(raw).trim().takeIf { it.isNotEmpty() && !it.contains('\uFFFD') }
    }

    private fun titleTag(html: String): String? {
        val m = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
        return m?.groupValues?.get(1)?.let { decodeEntities(it).trim() }?.takeIf { it.isNotEmpty() && !it.contains('\uFFFD') }
    }

    private fun decodeEntities(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
}

/** Поиск GIF через GIPHY. API key is supplied by the release build configuration. */
object GiphyClient {
    data class Gif(val id: String, val previewUrl: String, val sendUrl: String)

    private val bytesCache = object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 40
    }

    suspend fun search(apiKey: String, query: String): Result<List<Gif>> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Поиск GIF временно недоступен" }
            val key = Uri.encode(apiKey)
            val url = if (query.isBlank()) {
                "https://api.giphy.com/v1/gifs/trending?api_key=$key&limit=30&rating=g"
            } else {
                "https://api.giphy.com/v1/gifs/search?api_key=$key&q=${Uri.encode(query)}&limit=30&rating=g&lang=ru"
            }
            val req = Request.Builder().url(url).build()
            webHttp.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Поиск GIF временно недоступен (ошибка ${resp.code})")
                }
                val arr = JSONObject(raw).optJSONArray("data") ?: return@use emptyList<Gif>()
                val list = mutableListOf<Gif>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val images = o.optJSONObject("images") ?: continue
                    val small = images.optJSONObject("fixed_height_small")?.optString("url").orEmpty()
                    val fixed = images.optJSONObject("fixed_height")?.optString("url").orEmpty()
                    val preview = small.ifEmpty { fixed }
                    val send = fixed.ifEmpty { small }
                    if (preview.isNotEmpty() && send.isNotEmpty()) list.add(Gif(o.optString("id"), preview, send))
                }
                list
            }
        }
    }

    suspend fun download(url: String, maxBytes: Int = 6_000_000): ByteArray? = withContext(Dispatchers.IO) {
        synchronized(bytesCache) { bytesCache[url] }?.let { return@withContext it }
        try {
            val req = Request.Builder().url(url).build()
            webHttp.newCall(req).execute().use { resp ->
                val body = resp.body
                if (!resp.isSuccessful || body == null) return@use null
                val bytes = readLimited(body, maxBytes)
                if (bytes.isNotEmpty()) synchronized(bytesCache) { bytesCache[url] = bytes }
                bytes.takeIf { it.isNotEmpty() }
            }
        } catch (_: Throwable) {
            null
        }
    }
}
