package com.nexo.family.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoHelper {
    private const val PREFIX = "ENC1:"
    private const val SALT = "nexo-family-e2ee-v1-salt"
    private val secureRandom = SecureRandom()

    private fun deriveFamilyKey(familyId: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest("$familyId:$SALT".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private const val PREFIX2 = "ENC2:"

    /** Новое шифрование: случайный ключ семьи, которого нет на сервере. */
    private fun encryptWithFamilyKey(keyBytes: ByteArray, plaintext: String): String? = try {
        val iv = ByteArray(12)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        PREFIX2 + Base64.encodeToString(iv + cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }

    private fun decryptWithFamilyKey(keyBytes: ByteArray, payload: String): String? = try {
        val raw = Base64.decode(payload.removePrefix(PREFIX2), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    fun encryptText(familyId: String?, plaintext: String): String {
        if (familyId.isNullOrBlank() || plaintext.isEmpty()) return plaintext
        FamilyKeyStore.key(familyId)?.let { fk -> encryptWithFamilyKey(fk, plaintext)?.let { return it } }
        return try {
            val key = deriveFamilyKey(familyId)
            val iv = ByteArray(12)
            secureRandom.nextBytes(iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            plaintext
        }
    }

    fun decryptText(familyId: String?, payload: String): String {
        if (payload.startsWith(PREFIX2)) {
            val fk = FamilyKeyStore.key(familyId) ?: return "🔒 Сообщение защищено. Ждём ключ с другого устройства."
            return decryptWithFamilyKey(fk, payload) ?: "🔒 Не удалось расшифровать сообщение."
        }
        if (familyId.isNullOrBlank() || !payload.startsWith(PREFIX)) return payload
        return try {
            val raw = Base64.decode(payload.removePrefix(PREFIX), Base64.NO_WRAP)
            if (raw.size <= 12) return payload
            val iv = raw.copyOfRange(0, 12)
            val ciphertext = raw.copyOfRange(12, raw.size)
            val key = deriveFamilyKey(familyId)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            payload
        }
    }
}
