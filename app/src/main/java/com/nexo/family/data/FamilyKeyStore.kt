package com.nexo.family.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Случайный ключ семьи для шифрования сообщений.
 *
 * Ключ создаётся на одном из телефонов и хранится на телефонах участников под защитой Android Keystore.
 * На сервере лежит только зашифрованная копия для каждого устройства: её может открыть лишь само устройство.
 */
object FamilyKeyStore {
    private const val RSA_ALIAS = "nexo_device_rsa"
    private const val WRAP_ALIAS = "nexo_fk_wrap"
    private const val OAEP = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"

    private val http = OkHttpClient.Builder().addInterceptor(AuthInterceptor()).build()
    private val json = "application/json".toMediaType()
    private val cache = ConcurrentHashMap<String, ByteArray>()
    private var app: Context? = null

    /** Меняется при получении ключа, чтобы экран обновился. */
    var revision by mutableStateOf(0)
        private set

    fun init(context: Context) {
        app = context.applicationContext
        runCatching {
            val prefs = prefs()
            prefs.all.forEach { (name, value) ->
                if (name.startsWith("fk_") && value is String) decryptLocal(value)?.let { cache[name.removePrefix("fk_")] = it }
            }
            revision++
        }
    }

    fun key(familyId: String?): ByteArray? = familyId?.let { cache[it] }

    private fun prefs() = app!!.getSharedPreferences("nexo_e2ee", Context.MODE_PRIVATE)

    // ---- локальное хранение под защитой Keystore

    private fun keystore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun localWrapKey(): SecretKey {
        val ks = keystore()
        (ks.getKey(WRAP_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(WRAP_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun store(familyId: String, fk: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, localWrapKey())
        val packed = cipher.iv + cipher.doFinal(fk)
        prefs().edit().putString("fk_$familyId", Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        cache[familyId] = fk
        revision++
    }

    private fun decryptLocal(value: String): ByteArray? = runCatching {
        val raw = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, localWrapKey(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        cipher.doFinal(raw.copyOfRange(12, raw.size))
    }.getOrNull()

    // ---- ключи устройства

    private fun devicePublicKey(): PublicKey {
        val ks = keystore()
        if (!ks.containsAlias(RSA_ALIAS)) {
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
            generator.initialize(
                KeyGenParameterSpec.Builder(RSA_ALIAS, KeyProperties.PURPOSE_DECRYPT or KeyProperties.PURPOSE_ENCRYPT)
                    .setKeySize(2048)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
                    .build()
            )
            generator.generateKeyPair()
        }
        return ks.getCertificate(RSA_ALIAS).publicKey
    }

    private val oaep get() = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT)

    private fun unwrap(wrapped: String): ByteArray {
        val cipher = Cipher.getInstance(OAEP)
        cipher.init(Cipher.DECRYPT_MODE, keystore().getKey(RSA_ALIAS, null) as PrivateKey, oaep)
        return cipher.doFinal(Base64.decode(wrapped, Base64.NO_WRAP))
    }

    private fun wrapFor(publicKeyBase64: String, fk: ByteArray): String {
        val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(publicKeyBase64, Base64.NO_WRAP)))
        val cipher = Cipher.getInstance(OAEP)
        cipher.init(Cipher.ENCRYPT_MODE, publicKey, oaep)
        return Base64.encodeToString(cipher.doFinal(fk), Base64.NO_WRAP)
    }

    private fun keyCheck(fk: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(("krug-key-check:" + Base64.encodeToString(fk, Base64.NO_WRAP)).toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)

    // ---- обмен с сервером

    private fun request(path: String): Request.Builder? {
        val context = app ?: return null
        val storage = SessionStorage(context)
        val config = storage.getServerConfig()
        val token = storage.getSession()?.accessToken ?: return null
        return Request.Builder().url("${config.url}/rest/v1/$path")
            .addHeader("apikey", config.anonKey)
            .addHeader("Authorization", "Bearer $token")
    }

    private fun getArray(path: String): JSONArray? {
        val req = request(path)?.build() ?: return null
        return http.newCall(req).execute().use { if (it.isSuccessful) JSONArray(it.body?.string().orEmpty()) else null }
    }

    private fun post(path: String, body: Any, prefer: String = "return=minimal"): Int {
        val req = request(path)?.addHeader("Prefer", prefer)?.post(body.toString().toRequestBody(json))?.build() ?: return -1
        return http.newCall(req).execute().use { it.code }
    }

    /** Получает ключ семьи, при необходимости создаёт его и передаёт новым устройствам. */
    suspend fun sync(familyId: String) = withContext(Dispatchers.IO) {
        runCatching {
            val context = app ?: return@runCatching
            val me = SessionStorage(context).getSession()?.userId ?: return@runCatching
            val device = DeviceRegistry.deviceId(context)
            val publicKey = Base64.encodeToString(devicePublicKey().encoded, Base64.NO_WRAP)
            post(
                "device_keys?on_conflict=user_id,device_id",
                JSONObject().put("device_id", device).put("public_key", publicKey),
                "resolution=merge-duplicates,return=minimal"
            )
            var fk = cache[familyId]
            if (fk == null) {
                val mine = getArray("family_key_shares?family_id=eq.$familyId&user_id=eq.$me&device_id=eq.$device&select=wrapped_key&order=version.desc&limit=1")
                if (mine != null && mine.length() > 0) {
                    fk = unwrap(mine.getJSONObject(0).getString("wrapped_key"))
                    store(familyId, fk)
                }
            }
            if (fk == null) {
                val existing = getArray("family_keys?family_id=eq.$familyId&select=version&limit=1")
                if (existing != null && existing.length() == 0) {
                    val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    val code = post("family_keys", JSONObject().put("family_id", familyId).put("version", 1).put("key_check", keyCheck(fresh)))
                    if (code in 200..299) { store(familyId, fresh); fk = fresh }
                }
            }
            if (fk != null) shareWithNewDevices(familyId, fk)
        }
    }

    private fun shareWithNewDevices(familyId: String, fk: ByteArray) {
        val members = getArray("family_members?family_id=eq.$familyId&select=user_id") ?: return
        val memberIds = (0 until members.length()).map { members.getJSONObject(it).getString("user_id") }.toSet()
        val devices = getArray("device_keys?select=user_id,device_id,public_key") ?: return
        val shares = getArray("family_key_shares?family_id=eq.$familyId&version=eq.1&select=user_id,device_id") ?: return
        val done = (0 until shares.length()).map { shares.getJSONObject(it).let { s -> s.getString("user_id") + "/" + s.getString("device_id") } }.toSet()
        val batch = JSONArray()
        for (i in 0 until devices.length()) {
            val d = devices.getJSONObject(i)
            val user = d.getString("user_id")
            val id = d.getString("device_id")
            if (user !in memberIds || "$user/$id" in done) continue
            runCatching {
                batch.put(
                    JSONObject().put("family_id", familyId).put("version", 1).put("user_id", user)
                        .put("device_id", id).put("wrapped_key", wrapFor(d.getString("public_key"), fk))
                )
            }
        }
        if (batch.length() > 0) {
            post("family_key_shares?on_conflict=family_id,version,user_id,device_id", batch, "resolution=ignore-duplicates,return=minimal")
        }
    }

    // ---- код восстановления

    /** Код для ручного восстановления ключа на новом телефоне. Хранить в надёжном месте. */
    fun recoveryCode(familyId: String?): String? {
        val fk = key(familyId) ?: return null
        val body = Base64.encodeToString(fk, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return (body + keyCheck(fk).take(4)).chunked(8).joinToString(" ")
    }

    suspend fun importRecovery(familyId: String, code: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val clean = code.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            if (clean.length < 8) return@runCatching false
            val fk = Base64.decode(clean.dropLast(4), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            if (fk.size != 32 || keyCheck(fk).take(4) != clean.takeLast(4)) return@runCatching false
            val server = getArray("family_keys?family_id=eq.$familyId&select=key_check&limit=1")
            if (server != null && server.length() > 0 && server.getJSONObject(0).getString("key_check") != keyCheck(fk)) return@runCatching false
            store(familyId, fk)
            true
        }.getOrDefault(false)
    }
}
