package com.nexo.family.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import com.nexo.family.model.OnlineGameSession
import com.nexo.family.model.FamilyWordGameRoom
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

data class AuthOutcome(
    val session: StoredSession?,
    val requiresEmailConfirmation: Boolean = false
)

data class RemoteFamilyMember(
    val userId: String,
    val displayName: String,
    val role: String,
    val joinedAt: String
)

data class RemoteChat(
    val id: String,
    val title: String,
    val kind: String,
    val lastMessage: String = "",
    val lastMessageAt: String = "",
    val lastSenderId: String = "",
    val encryptionScope: String = "family"
)

data class RemoteChatAvatar(val chatId: String, val storagePath: String)
data class RemoteChatBubbleColor(val chatId: String, val colorHex: String?)

data class RemoteReadStatus(val messageId: String, val readCount: Int, val recipientCount: Int, val allRead: Boolean)
data class RemoteUnreadCount(val chatId: String, val unreadCount: Int)

data class RemoteMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val ciphertext: String,
    val messageType: String,
    val createdAt: String,
    val editedAt: String? = null
)

data class RemoteInvite(
    val id: String,
    val expiresAt: String,
    val maxUses: Int,
    val uses: Int,
    val revokedAt: String?,
    val createdAt: String
)

data class CreatedInviteResult(
    val id: String,
    val code: String,
    val expiresAt: String
)

data class RemoteFamilyBundle(
    val familyId: String,
    val familyName: String,
    val memberLimit: Int,
    val myDisplayName: String,
    val myRole: String,
    val members: List<RemoteFamilyMember>,
    val chats: List<RemoteChat>
)


data class RemoteEvent(
    val id: String,
    val title: String,
    val dateLabel: String,
    val timeLabel: String,
    val location: String,
    val organizerName: String,
    val confirmedCount: Int,
    val isConfirmedByMe: Boolean
)

data class RemoteShoppingItem(
    val id: String,
    val title: String,
    val category: String,
    val isBought: Boolean
)

data class RemoteTask(
    val id: String,
    val title: String,
    val assignee: String,
    val deadline: String,
    val isDone: Boolean
)

data class RemoteGalleryPhoto(
    val id: String,
    val albumName: String,
    val storagePath: String,
    val caption: String,
    val createdAt: String,
    val familyId: String
)

data class RemoteFriend(val userId: String, val displayName: String)

data class RemoteFriendRequest(
    val id: String,
    val peerUserId: String,
    val peerName: String,
    val direction: String,
    val createdAt: String
)

data class RemoteGalleryPhotoShare(
    val friendUserId: String,
    val displayName: String,
    val revokedAt: String?
)


data class RemoteCallSession(
    val id: String,
    val chatId: String,
    val starterName: String,
    val callType: String,
    val roomCode: String,
    val startedBy: String,
    val createdAt: String = ""
)

class SupabaseClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor())
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun signUp(config: ServerConfig, email: String, password: String): ApiResult<AuthOutcome> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                val req = Request.Builder()
                    .url("${config.url}/auth/v1/signup")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(raw, "Ошибка регистрации (${resp.code})"), resp.code)
                    }
                    val obj = JSONObject(raw)
                    val accessToken = obj.optString("access_token", "")
                    val refreshToken = obj.optString("refresh_token", "")
                    val userObj = obj.optJSONObject("user")
                    val userId = userObj?.optString("id", "").orEmpty()
                    val userEmail = userObj?.optString("email", email).orEmpty()

                    if (accessToken.isNotEmpty() && refreshToken.isNotEmpty() && userId.isNotEmpty()) {
                        ApiResult.Success(
                            AuthOutcome(
                                session = StoredSession(accessToken, refreshToken, userId, userEmail),
                                requiresEmailConfirmation = false
                            )
                        )
                    } else {
                        ApiResult.Success(AuthOutcome(session = null, requiresEmailConfirmation = true))
                    }
                }
            } catch (e: Exception) {
                ApiResult.Error("Нет связи с сервером: ${e.localizedMessage ?: "ошибка сети"}")
            }
        }

    suspend fun requestPasswordReset(config: ServerConfig, email: String): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("email", email.trim())
            val req = Request.Builder().url("${config.url}/auth/v1/recover?redirect_to=nexofamily://auth/reset")
                .addHeader("apikey", config.anonKey).addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось отправить письмо (${resp.code})"), resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) { ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}") }
    }

    suspend fun updatePassword(config: ServerConfig, accessToken: String, newPassword: String): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("password", newPassword)
            val req = Request.Builder().url("${config.url}/auth/v1/user")
                .addHeader("apikey", config.anonKey).addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json").put(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось изменить пароль (${resp.code})"), resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) { ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}") }
    }
    suspend fun signIn(config: ServerConfig, email: String, password: String): ApiResult<StoredSession> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                val req = Request.Builder()
                    .url("${config.url}/auth/v1/token?grant_type=password")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(raw, "Неверный email или пароль"), resp.code)
                    }
                    parseSessionResponse(raw, email)
                }
            } catch (e: Exception) {
                ApiResult.Error("Нет связи с сервером: ${e.localizedMessage ?: "ошибка сети"}")
            }
        }

    suspend fun refreshSession(config: ServerConfig, refreshToken: String): ApiResult<StoredSession> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().put("refresh_token", refreshToken)
                val req = Request.Builder()
                    .url("${config.url}/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(raw, "Сессия истекла"), resp.code)
                    }
                    parseSessionResponse(raw, "")
                }
            } catch (e: Exception) {
                ApiResult.Error("Ошибка сети при проверке сессии: ${e.localizedMessage ?: "нет связи"}")
            }
        }

    /** everywhere = true завершает сессии на всех устройствах, иначе только на этом. */
    suspend fun signOut(config: ServerConfig, accessToken: String, everywhere: Boolean = false) = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/auth/v1/logout?scope=" + if (everywhere) "global" else "local")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().close()
        } catch (_: Exception) {
        }
    }

    suspend fun createFamily(
        config: ServerConfig,
        accessToken: String,
        displayName: String,
        familyName: String
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_display_name", displayName.trim())
                .put("p_family_name", familyName.trim())

            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/create_family_for_current_user")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось создать семью (${resp.code})"), resp.code)
                }
                val familyId = raw.trim().trim('"')
                if (familyId.isEmpty()) ApiResult.Error("Сервер не вернул ID семьи") else ApiResult.Success(familyId)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети при создании семьи: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun createInvite(
        config: ServerConfig,
        accessToken: String,
        expiresHours: Int = 24
    ): ApiResult<CreatedInviteResult> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_expires_hours", expiresHours)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/create_family_invite")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось создать приглашение (${resp.code})"), resp.code)
                }
                val obj = JSONObject(raw)
                ApiResult.Success(
                    CreatedInviteResult(
                        id = obj.optString("id", ""),
                        code = obj.optString("code", ""),
                        expiresAt = obj.optString("expires_at", "").take(16).replace("T", " ")
                    )
                )
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun listInvites(
        config: ServerConfig,
        accessToken: String
    ): ApiResult<List<RemoteInvite>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/list_family_invites")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки приглашений"), resp.code)
                }
                val arr = JSONArray(raw)
                val result = mutableListOf<RemoteInvite>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val revoked = if (obj.isNull("revoked_at")) null else obj.optString("revoked_at", "")
                    result.add(
                        RemoteInvite(
                            id = obj.optString("id", ""),
                            expiresAt = obj.optString("expires_at", "").take(16).replace("T", " "),
                            maxUses = obj.optInt("max_uses", 1),
                            uses = obj.optInt("uses", 0),
                            revokedAt = revoked?.ifEmpty { null },
                            createdAt = obj.optString("created_at", "").take(10)
                        )
                    )
                }
                ApiResult.Success(result)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun revokeInvite(
        config: ServerConfig,
        accessToken: String,
        inviteId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_invite_id", inviteId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/revoke_family_invite")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось отозвать приглашение"), resp.code)
                }
                ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun redeemInvite(
        config: ServerConfig,
        accessToken: String,
        code: String,
        displayName: String
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_code", code.trim())
                .put("p_display_name", displayName.trim())
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/redeem_family_invite")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Недействительный или использованный код"), resp.code)
                }
                ApiResult.Success(raw.trim().trim('"'))
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun updateMemberRole(
        config: ServerConfig,
        accessToken: String,
        targetUserId: String,
        newRole: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_target_user_id", targetUserId)
                .put("p_new_role", newRole)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/update_family_member_role")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось изменить роль"), resp.code)
                }
                ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun removeMember(
        config: ServerConfig,
        accessToken: String,
        targetUserId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_target_user_id", targetUserId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/remove_family_member")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось удалить участника"), resp.code)
                }
                ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }


    suspend fun renameFamilyChat(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        newTitle: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_chat_id", chatId)
                .put("p_new_title", newTitle.trim())
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/rename_family_chat")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось изменить название чата"), resp.code)
                else ApiResult.Success(raw.trim().equals("true", ignoreCase = true) || raw.trim() == "1")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun setFamilyChatAvatar(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        avatarPath: String?
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_chat_id", chatId)
                .put("p_avatar_path", avatarPath)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/set_family_chat_avatar")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось сохранить аватар чата"), resp.code)
                else ApiResult.Success(raw.trim().equals("true", ignoreCase = true) || raw.trim() == "1")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun listMyChatAvatars(
        config: ServerConfig,
        accessToken: String
    ): ApiResult<List<RemoteChatAvatar>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/list_my_chat_avatars")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось загрузить аватары чатов"), resp.code)
                }
                val arr = JSONArray(raw)
                val avatars = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val chatId = item.optString("chat_id", "")
                        val path = item.optString("avatar_path", "")
                        if (chatId.isNotBlank() && path.isNotBlank()) add(RemoteChatAvatar(chatId, path))
                    }
                }
                ApiResult.Success(avatars)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    /** Load private per-user bubble colors for all chats on this account. */
    suspend fun listMyChatBubbleColors(
        config: ServerConfig,
        accessToken: String,
        userId: String
    ): ApiResult<List<RemoteChatBubbleColor>> = withContext(Dispatchers.IO) {
        try {
            val url = "${config.url}/rest/v1/user_chat_preferences?select=chat_id,bubble_color_hex&user_id=eq.$userId"
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось загрузить оформление чатов"), resp.code)
                }
                val arr = JSONArray(raw)
                val values = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val chatId = item.optString("chat_id", "")
                        val color = if (item.isNull("bubble_color_hex")) null
                            else item.optString("bubble_color_hex").takeIf { it.isNotBlank() }
                        if (chatId.isNotBlank()) {
                            add(RemoteChatBubbleColor(chatId, color))
                        }
                    }
                }
                ApiResult.Success(values)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    /** Save or reset a private bubble color. RLS restricts rows to their owner. */
    suspend fun saveMyChatBubbleColor(
        config: ServerConfig,
        accessToken: String,
        userId: String,
        chatId: String,
        colorHex: String?
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("chat_id", chatId)
                .put("bubble_color_hex", colorHex ?: JSONObject.NULL)
            val request = Request.Builder()
                .url("${config.url}/rest/v1/user_chat_preferences?on_conflict=user_id,chat_id")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    ApiResult.Error(parseError(raw, "Не удалось сохранить цвет сообщения"), resp.code)
                } else {
                    ApiResult.Success(true)
                }
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun listMyChatsWithPreview(
        config: ServerConfig,
        accessToken: String
    ): ApiResult<List<RemoteChat>> = withContext(Dispatchers.IO) {
        try {
            fun request(functionName: String) = Request.Builder()
                .url("${config.url}/rest/v1/rpc/$functionName")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()

            val v2Response = http.newCall(request("list_my_chats_with_preview_v2")).execute()
            val (raw, hasScope) = if (v2Response.isSuccessful) {
                v2Response.use { it.body?.string().orEmpty() } to true
            } else {
                v2Response.close()
                val legacy = http.newCall(request("list_my_chats_with_preview")).execute()
                legacy.use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(body, "Ошибка загрузки чатов"), response.code)
                    }
                    body to false
                }
            }

            val arr = JSONArray(raw)
            val chats = mutableListOf<RemoteChat>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                chats.add(
                    RemoteChat(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "Чат"),
                        kind = obj.optString("kind", "family"),
                        lastMessage = obj.optString("last_message", ""),
                        lastMessageAt = obj.optString("last_message_at", ""),
                        lastSenderId = obj.optString("last_sender_id", ""),
                        encryptionScope = if (hasScope) obj.optString("encryption_scope", "family") else "family"
                    )
                )
            }
            ApiResult.Success(chats)
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun getOrCreateDirectChat(
        config: ServerConfig,
        accessToken: String,
        otherUserId: String
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_other_user_id", otherUserId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/get_or_create_direct_chat")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось открыть личный чат"), resp.code)
                }
                ApiResult.Success(raw.trim().trim('"'))
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun requestFriendByEmail(
        config: ServerConfig,
        accessToken: String,
        email: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_email", email.trim())
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/request_friend_by_email")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Не удалось отправить запрос"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun listMyFriends(
        config: ServerConfig,
        accessToken: String
    ): ApiResult<List<RemoteFriend>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/list_my_friends")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось загрузить друзей"), resp.code)
                val arr = JSONArray(raw)
                ApiResult.Success((0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteFriend(o.optString("friend_user_id"), o.optString("display_name", "Друг"))
                })
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun listMyFriendRequests(
        config: ServerConfig,
        accessToken: String
    ): ApiResult<List<RemoteFriendRequest>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/list_my_friend_requests")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось загрузить запросы"), resp.code)
                val arr = JSONArray(raw)
                ApiResult.Success((0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteFriendRequest(
                        id = o.optString("id"),
                        peerUserId = o.optString("peer_user_id"),
                        peerName = o.optString("peer_name", "Пользователь"),
                        direction = o.optString("direction", "incoming"),
                        createdAt = o.optString("created_at", "")
                    )
                })
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun respondFriendRequest(
        config: ServerConfig,
        accessToken: String,
        requestId: String,
        accept: Boolean
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_request_id", requestId).put("p_accept", accept)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/respond_friend_request")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось обработать запрос"), resp.code)
                else ApiResult.Success(raw.trim().trim('"') == "true")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun removeFriend(
        config: ServerConfig,
        accessToken: String,
        friendUserId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_friend_user_id", friendUserId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/remove_friend")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось удалить друга"), resp.code)
                else ApiResult.Success(raw.trim().trim('"') == "true")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun listChatMessages(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        beforeCreatedAt: String? = null,
        beforeId: String? = null
    ): ApiResult<List<RemoteMessage>> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_chat_id", chatId)
                .put("p_limit", 100)
                .put("p_before_created_at", beforeCreatedAt)
                .put("p_before_id", beforeId)

            fun request(functionName: String) = Request.Builder()
                .url("${config.url}/rest/v1/rpc/$functionName")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val v2Response = http.newCall(request("list_chat_messages_v2")).execute()
            val raw = if (v2Response.isSuccessful) {
                v2Response.use { it.body?.string().orEmpty() }
            } else {
                v2Response.close()
                val legacy = http.newCall(request("list_chat_messages")).execute()
                legacy.use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(body, "Ошибка загрузки сообщений"), response.code)
                    }
                    body
                }
            }

            val arr = JSONArray(raw)
            val list = mutableListOf<RemoteMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    RemoteMessage(
                        id = obj.optString("id", ""),
                        chatId = obj.optString("chat_id", chatId),
                        senderId = obj.optString("sender_id", ""),
                        senderName = obj.optString("sender_name", "Участник"),
                        ciphertext = obj.optString("ciphertext", ""),
                        messageType = obj.optString("message_type", "text"),
                        createdAt = obj.optString("created_at", ""),
                        editedAt = if (obj.isNull("edited_at")) null else obj.optString("edited_at", "")
                    )
                )
            }
            ApiResult.Success(list)
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun uploadChatMedia(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifEmpty { "file.bin" }
            val objectPath = "$chatId/${System.currentTimeMillis()}_$safeName"
            val mediaType = mimeType.ifBlank { "application/octet-stream" }.toMediaType()
            val req = Request.Builder()
                .url("${config.url}/storage/v1/object/chat-media/$objectPath")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", mimeType.ifBlank { "application/octet-stream" })
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(mediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки файла (${resp.code})"), resp.code)
                }
                ApiResult.Success(objectPath)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети при загрузке: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun downloadChatMedia(
        config: ServerConfig,
        accessToken: String,
        objectPath: String
    ): ApiResult<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/storage/v1/object/authenticated/chat-media/$objectPath")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error("Ошибка скачивания (${resp.code})", resp.code)
                }
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) ApiResult.Error("Пустой файл") else ApiResult.Success(bytes)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun scheduleChatMessage(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        ciphertext: String,
        sendAtIso: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("chat_id", chatId)
                .put("ciphertext", ciphertext)
                .put("message_type", "text")
                .put("send_at", sendAtIso)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/scheduled_messages")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { response ->
                if (response.isSuccessful) ApiResult.Success(true) else ApiResult.Error("Не удалось запланировать сообщение")
            }
        } catch (e: Exception) {
            ApiResult.Error("Нет связи с сервером")
        }
    }

    suspend fun sendChatMessage(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        senderId: String,
        text: String,
        messageType: String = "text"
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("chat_id", chatId)
                .put("sender_id", senderId)
                .put("ciphertext", text.trim())
                .put("message_type", messageType)
            val ttl = ChatTtlPrefs.seconds(chatId)
            if (ttl > 0) payload.put("expires_at", java.time.Instant.now().plusSeconds(ttl.toLong()).toString())
            val req = Request.Builder()
                .url("${config.url}/rest/v1/messages")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Не удалось отправить сообщение (${resp.code})"), resp.code)
                }
                ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchMyFamilyBundle(
        config: ServerConfig,
        session: StoredSession
    ): ApiResult<RemoteFamilyBundle?> = withContext(Dispatchers.IO) {
        try {
            val membershipUrl =
                "${config.url}/rest/v1/family_members?select=family_id,display_name,role,joined_at&user_id=eq.${session.userId}&limit=1"
            val memReq = Request.Builder()
                .url(membershipUrl)
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            val membershipArray = http.newCall(memReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки профиля (${resp.code})"), resp.code)
                }
                JSONArray(raw)
            }

            if (membershipArray.length() == 0) {
                return@withContext ApiResult.Success(null)
            }

            val myRow = membershipArray.getJSONObject(0)
            val familyId = myRow.getString("family_id")
            val myDisplayName = myRow.optString("display_name", "Участник")
            val myRole = myRow.optString("role", "member")

            val familyReq = Request.Builder()
                .url("${config.url}/rest/v1/families?select=id,name,member_limit&id=eq.$familyId&limit=1")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            var familyName = "Круг"
            var memberLimit = 20
            http.newCall(familyReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки семьи (${resp.code})"), resp.code)
                }
                val arr = JSONArray(raw)
                if (arr.length() > 0) {
                    val f = arr.getJSONObject(0)
                    familyName = f.optString("name", "Круг")
                    memberLimit = f.optInt("member_limit", 20)
                }
            }

            val allMembersReq = Request.Builder()
                .url("${config.url}/rest/v1/family_members?select=user_id,display_name,role,joined_at&family_id=eq.$familyId&order=joined_at.asc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            val members = mutableListOf<RemoteFamilyMember>()
            http.newCall(allMembersReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки участников семьи (${resp.code})"), resp.code)
                }
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    members.add(
                        RemoteFamilyMember(
                            userId = obj.optString("user_id", ""),
                            displayName = obj.optString("display_name", "Участник"),
                            role = obj.optString("role", "member"),
                            joinedAt = obj.optString("joined_at", "").take(10)
                        )
                    )
                }
            }

            val chatsReq = Request.Builder()
                .url("${config.url}/rest/v1/chats?select=id,title,kind&family_id=eq.$familyId&order=created_at.asc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            val chats = mutableListOf<RemoteChat>()
            http.newCall(chatsReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки чатов (${resp.code})"), resp.code)
                }
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    chats.add(
                        RemoteChat(
                            id = obj.optString("id", ""),
                            title = obj.optString("title", "Чат"),
                            kind = obj.optString("kind", "family")
                        )
                    )
                }
            }

            ApiResult.Success(
                RemoteFamilyBundle(
                    familyId = familyId,
                    familyName = familyName,
                    memberLimit = memberLimit,
                    myDisplayName = myDisplayName,
                    myRole = myRole,
                    members = members,
                    chats = chats
                )
            )
        } catch (e: Exception) {
            ApiResult.Error("Ошибка загрузки семьи: ${e.localizedMessage ?: "нет связи"}")
        }
    }


    // --- Stage 7: Events, Shopping, Tasks, Gallery ---

    suspend fun fetchFamilyEvents(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        myUserId: String
    ): ApiResult<List<RemoteEvent>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_events?select=id,title,date_label,time_label,location,organizer_name,family_event_rsvps(user_id)&family_id=eq.$familyId&order=created_at.desc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки событий"), resp.code)
                }
                val arr = JSONArray(raw)
                val list = mutableListOf<RemoteEvent>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rsvps = obj.optJSONArray("family_event_rsvps") ?: JSONArray()
                    var mine = false
                    for (j in 0 until rsvps.length()) {
                        if (rsvps.getJSONObject(j).optString("user_id") == myUserId) mine = true
                    }
                    list.add(
                        RemoteEvent(
                            id = obj.optString("id", ""),
                            title = obj.optString("title", "Событие"),
                            dateLabel = obj.optString("date_label", "Скоро"),
                            timeLabel = obj.optString("time_label", "18:00"),
                            location = obj.optString("location", "Дом"),
                            organizerName = obj.optString("organizer_name", "Семья"),
                            confirmedCount = rsvps.length(),
                            isConfirmedByMe = mine
                        )
                    )
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun createFamilyEvent(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        userId: String,
        organizerName: String,
        title: String,
        dateLabel: String,
        timeLabel: String,
        location: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("family_id", familyId)
                .put("created_by", userId)
                .put("organizer_name", organizerName)
                .put("title", title.trim())
                .put("date_label", dateLabel.trim().ifEmpty { "Скоро" })
                .put("time_label", timeLabel.trim().ifEmpty { "18:00" })
                .put("location", location.trim().ifEmpty { "Дом" })
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_events")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка создания события"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun setEventRsvp(
        config: ServerConfig,
        accessToken: String,
        eventId: String,
        userId: String,
        confirm: Boolean
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val req = if (confirm) {
                val payload = JSONObject().put("event_id", eventId).put("user_id", userId)
                Request.Builder()
                    .url("${config.url}/rest/v1/family_event_rsvps")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=minimal")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            } else {
                Request.Builder()
                    .url("${config.url}/rest/v1/family_event_rsvps?event_id=eq.$eventId&user_id=eq.$userId")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .delete()
                    .build()
            }
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка обновления участия"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchShoppingItems(
        config: ServerConfig,
        accessToken: String,
        familyId: String
    ): ApiResult<List<RemoteShoppingItem>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/shopping_items?select=id,title,category,is_bought&family_id=eq.$familyId&order=is_bought.asc,created_at.desc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки покупок"), resp.code)
                val arr = JSONArray(raw)
                val list = mutableListOf<RemoteShoppingItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        RemoteShoppingItem(
                            id = obj.optString("id", ""),
                            title = obj.optString("title", ""),
                            category = obj.optString("category", "Семейное"),
                            isBought = obj.optBoolean("is_bought", false)
                        )
                    )
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun addShoppingItemRemote(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        userId: String,
        title: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("family_id", familyId)
                .put("created_by", userId)
                .put("title", title.trim())
                .put("category", "Семейное")
                .put("is_bought", false)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/shopping_items")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка добавления"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun updateShoppingItemRemote(
        config: ServerConfig,
        accessToken: String,
        itemId: String,
        isBought: Boolean
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("is_bought", isBought)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/shopping_items?id=eq.$itemId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка обновления"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun deleteShoppingItemRemote(
        config: ServerConfig,
        accessToken: String,
        itemId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/shopping_items?id=eq.$itemId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Ошибка удаления", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun fetchFamilyTasks(
        config: ServerConfig,
        accessToken: String,
        familyId: String
    ): ApiResult<List<RemoteTask>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_tasks?select=id,title,assignee,deadline,is_done&family_id=eq.$familyId&order=is_done.asc,created_at.desc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки задач"), resp.code)
                val arr = JSONArray(raw)
                val list = mutableListOf<RemoteTask>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        RemoteTask(
                            id = obj.optString("id", ""),
                            title = obj.optString("title", ""),
                            assignee = obj.optString("assignee", "Семья"),
                            deadline = obj.optString("deadline", "На этой неделе"),
                            isDone = obj.optBoolean("is_done", false)
                        )
                    )
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun addFamilyTaskRemote(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        userId: String,
        title: String,
        assignee: String,
        deadline: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("family_id", familyId)
                .put("created_by", userId)
                .put("title", title.trim())
                .put("assignee", assignee.trim().ifEmpty { "Семья" })
                .put("deadline", deadline.trim().ifEmpty { "На этой неделе" })
                .put("is_done", false)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_tasks")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка создания задачи"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun updateFamilyTaskRemote(
        config: ServerConfig,
        accessToken: String,
        taskId: String,
        isDone: Boolean
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("is_done", isDone)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_tasks?id=eq.$taskId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Ошибка обновления задачи", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun deleteFamilyTaskRemote(
        config: ServerConfig,
        accessToken: String,
        taskId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_tasks?id=eq.$taskId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Ошибка удаления задачи", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun fetchGalleryPhotos(
        config: ServerConfig,
        accessToken: String,
        familyId: String
    ): ApiResult<List<RemoteGalleryPhoto>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/gallery_photos?select=id,family_id,album_name,storage_path,caption,created_at&order=created_at.desc&limit=60")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Ошибка загрузки галереи"), resp.code)
                val arr = JSONArray(raw)
                val list = mutableListOf<RemoteGalleryPhoto>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(
                        RemoteGalleryPhoto(
                            id = obj.optString("id", ""),
                            albumName = obj.optString("album_name", "Семейные встречи"),
                            storagePath = obj.optString("storage_path", ""),
                            caption = obj.optString("caption", ""),
                            createdAt = obj.optString("created_at", ""),
                            familyId = obj.optString("family_id", "")
                        )
                    )
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun listGalleryPhotoShares(
        config: ServerConfig,
        accessToken: String,
        photoId: String
    ): ApiResult<List<RemoteGalleryPhotoShare>> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_photo_id", photoId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/list_gallery_photo_shares")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось получить доступы к фото"), resp.code)
                val arr = JSONArray(raw)
                ApiResult.Success((0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteGalleryPhotoShare(
                        friendUserId = o.optString("shared_with_user_id"),
                        displayName = o.optString("display_name", "Друг"),
                        revokedAt = o.optString("revoked_at").takeIf { it.isNotBlank() && it != "null" }
                    )
                })
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun shareGalleryPhotoWithFriend(
        config: ServerConfig,
        accessToken: String,
        photoId: String,
        friendUserId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_photo_id", photoId).put("p_friend_user_id", friendUserId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/share_gallery_photo_with_friend")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось поделиться фото"), resp.code)
                else ApiResult.Success(raw.trim().trim('"') == "true")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun revokeGalleryPhotoShare(
        config: ServerConfig,
        accessToken: String,
        photoId: String,
        friendUserId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_photo_id", photoId).put("p_friend_user_id", friendUserId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/revoke_gallery_photo_share")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось отозвать доступ"), resp.code)
                else ApiResult.Success(raw.trim().trim('"') == "true")
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun uploadGalleryPhotoBytes(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifEmpty { "photo.jpg" }
            val objectPath = "$familyId/${System.currentTimeMillis()}_$safeName"
            val mediaType = mimeType.ifBlank { "image/jpeg" }.toMediaType()
            val req = Request.Builder()
                .url("${config.url}/storage/v1/object/family-gallery/$objectPath")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", mimeType.ifBlank { "image/jpeg" })
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(mediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Ошибка загрузки фото (${resp.code})"), resp.code)
                else ApiResult.Success(objectPath)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети при загрузке")
        }
    }

    suspend fun downloadGalleryPhotoBytes(
        config: ServerConfig,
        accessToken: String,
        objectPath: String
    ): ApiResult<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/storage/v1/object/authenticated/family-gallery/$objectPath")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext ApiResult.Error("Ошибка скачивания (${resp.code})", resp.code)
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) ApiResult.Error("Пустое фото") else ApiResult.Success(bytes)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun changeGalleryRecord(
        config: ServerConfig,
        accessToken: String,
        id: String,
        storagePath: String,
        album: String?
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            fun request(url: String) = Request.Builder().url(url)
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Prefer", "return=representation")
            val row = request("${config.url}/rest/v1/gallery_photos?id=eq.$id")
            if (album == null) row.delete()
            else row.patch(org.json.JSONObject().put("album_name", album).toString().toRequestBody("application/json".toMediaType()))
            val changed = http.newCall(row.build()).execute().use {
                it.isSuccessful && it.body?.string().orEmpty().length > 2
            }
            if (!changed) return@withContext ApiResult.Error("Сервер не разрешил изменить запись")
            if (album == null) runCatching {
                http.newCall(request("${config.url}/storage/v1/object/family-gallery/$storagePath").delete().build()).execute().close()
            }
            ApiResult.Success(true)
        } catch (e: Exception) {
            ApiResult.Error("Нет связи с сервером")
        }
    }

    suspend fun insertGalleryPhotoRecord(
        config: ServerConfig,
        accessToken: String,
        familyId: String,
        userId: String,
        albumName: String,
        storagePath: String,
        caption: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("family_id", familyId)
                .put("uploaded_by", userId)
                .put("album_name", albumName.ifBlank { "Семейные встречи" })
                .put("storage_path", storagePath)
                .put("caption", caption.trim())
            val req = Request.Builder()
                .url("${config.url}/rest/v1/gallery_photos")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка сохранения фото"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }


    // --- Push (FCM) device tokens ---

    suspend fun registerDeviceToken(
        config: ServerConfig,
        accessToken: String,
        fcmToken: String
    ): ApiResult<Boolean> = rpcDeviceToken("register_device_token", config, accessToken, fcmToken)

    suspend fun unregisterDeviceToken(
        config: ServerConfig,
        accessToken: String,
        fcmToken: String
    ): ApiResult<Boolean> = rpcDeviceToken("unregister_device_token", config, accessToken, fcmToken)

    private suspend fun rpcDeviceToken(
        fn: String,
        config: ServerConfig,
        accessToken: String,
        fcmToken: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_token", fcmToken)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/$fn")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Push (${resp.code})", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }


    // --- Shared family word games ---

    private fun parseFamilyWordGameRoom(obj: JSONObject): FamilyWordGameRoom = FamilyWordGameRoom(
        id = obj.optString("id", ""),
        familyId = obj.optString("family_id", ""),
        createdBy = obj.optString("created_by", ""),
        gameType = obj.optString("game_type", ""),
        puzzleId = obj.optString("puzzle_id", ""),
        puzzleJson = obj.optJSONObject("puzzle")?.toString() ?: "{}",
        stateJson = obj.optJSONObject("state")?.toString() ?: "{}",
        status = obj.optString("status", "waiting"),
        currentTurnUserId = obj.optString("current_turn_user_id").takeIf { it.isNotBlank() && it != "null" },
        createdAt = obj.optString("created_at", ""),
        updatedAt = obj.optString("updated_at", "")
    )

    private fun parseFamilyWordGameRoomResponse(raw: String): JSONObject {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed).optJSONObject(0)
            ?: throw IllegalStateException("Сервер не вернул семейную игру")
        else JSONObject(trimmed)
    }

    suspend fun fetchFamilyWordGameRooms(
        config: ServerConfig, accessToken: String, familyId: String
    ): ApiResult<List<FamilyWordGameRoom>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_word_game_rooms?select=id,family_id,created_by,game_type,puzzle_id,puzzle,state,status,current_turn_user_id,created_at,updated_at&family_id=eq.$familyId&status=in.(waiting,active)&order=updated_at.desc&limit=20")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось загрузить семейные игры"), resp.code)
                else {
                    val array = JSONArray(raw)
                    ApiResult.Success(List(array.length()) { index -> parseFamilyWordGameRoom(array.getJSONObject(index)) })
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchFamilyWordGameRoom(
        config: ServerConfig, accessToken: String, roomId: String
    ): ApiResult<FamilyWordGameRoom> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/family_word_game_rooms?select=id,family_id,created_by,game_type,puzzle_id,puzzle,state,status,current_turn_user_id,created_at,updated_at&id=eq.$roomId&limit=1")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось открыть семейную игру"), resp.code)
                else {
                    val array = JSONArray(raw)
                    if (array.length() == 0) ApiResult.Error("Игра не найдена или нет доступа")
                    else ApiResult.Success(parseFamilyWordGameRoom(array.getJSONObject(0)))
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun createFamilyWordGame(
        config: ServerConfig, accessToken: String, familyId: String, puzzleId: String
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_family_id", familyId).put("p_puzzle_id", puzzleId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/create_family_word_game")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось создать семейную игру"), resp.code)
                else raw.trim().trim('"').takeIf { it.isNotBlank() }?.let { ApiResult.Success(it) }
                    ?: ApiResult.Error("Сервер не вернул ID семейной игры")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    private suspend fun familyWordGameRoomRpc(
        config: ServerConfig, accessToken: String, functionName: String, payload: JSONObject, fallback: String
    ): ApiResult<FamilyWordGameRoom> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/$functionName")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, fallback), resp.code)
                else ApiResult.Success(parseFamilyWordGameRoom(parseFamilyWordGameRoomResponse(raw)))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun joinFamilyWordGame(
        config: ServerConfig, accessToken: String, roomId: String
    ): ApiResult<FamilyWordGameRoom> = familyWordGameRoomRpc(
        config, accessToken, "join_family_word_game",
        JSONObject().put("p_room_id", roomId), "Не удалось присоединиться к семейной игре"
    )

    suspend fun submitFamilyWordGameAnswer(
        config: ServerConfig, accessToken: String, roomId: String, entryId: String, answer: String
    ): ApiResult<FamilyWordGameRoom> = familyWordGameRoomRpc(
        config, accessToken, "submit_family_word_game_answer",
        JSONObject().put("p_room_id", roomId).put("p_entry_id", entryId).put("p_answer", answer),
        "Не удалось отправить ответ"
    )

    suspend fun submitFamilyWordChainWord(
        config: ServerConfig, accessToken: String, roomId: String, word: String
    ): ApiResult<FamilyWordGameRoom> = familyWordGameRoomRpc(
        config, accessToken, "submit_family_word_chain_word",
        JSONObject().put("p_room_id", roomId).put("p_word", word),
        "Не удалось отправить слово"
    )

    // --- Online games ---

    private fun parseGameSessionResponse(raw: String): JSONObject {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed).optJSONObject(0)
            ?: throw IllegalStateException("Сервер не вернул игровую партию")
        else JSONObject(trimmed)
    }

    private fun parseGameSession(obj: JSONObject): OnlineGameSession = OnlineGameSession(
        id = obj.optString("id", ""),
        chatId = obj.optString("chat_id", ""),
        gameType = obj.optString("game_type", "tic_tac_toe"),
        createdBy = obj.optString("created_by", ""),
        opponentId = obj.optString("opponent_id", ""),
        status = obj.optString("status", "waiting"),
        currentTurnUserId = obj.optString("current_turn_user_id").takeIf { it.isNotBlank() && it != "null" },
        stateJson = obj.optJSONObject("state")?.toString() ?: "{}",
        winnerId = obj.optString("winner_id").takeIf { it.isNotBlank() && it != "null" },
        isDraw = obj.optBoolean("is_draw"),
        updatedAt = obj.optString("updated_at", "")
    )

    suspend fun createGameSession(
        config: ServerConfig, accessToken: String, chatId: String,
        gameType: String, initialState: JSONObject
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_chat_id", chatId)
                .put("p_game_type", gameType)
                .put("p_initial_state", initialState)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/create_game_session")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось создать игровое приглашение"), resp.code)
                else raw.trim().trim('"').takeIf { it.isNotBlank() }?.let { ApiResult.Success(it) }
                    ?: ApiResult.Error("Сервер не вернул ID партии")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchGameSession(
        config: ServerConfig, accessToken: String, sessionId: String
    ): ApiResult<OnlineGameSession> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/game_sessions?select=id,chat_id,game_type,created_by,opponent_id,status,current_turn_user_id,state,winner_id,is_draw,updated_at&id=eq.$sessionId&limit=1")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось загрузить партию"), resp.code)
                val arr = JSONArray(raw)
                if (arr.length() == 0) ApiResult.Error("Партия не найдена или у вас нет доступа")
                else ApiResult.Success(parseGameSession(arr.getJSONObject(0)))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchRecentGameSessions(
        config: ServerConfig, accessToken: String
    ): ApiResult<List<OnlineGameSession>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/game_sessions?select=id,chat_id,game_type,created_by,opponent_id,status,current_turn_user_id,state,winner_id,is_draw,updated_at&order=updated_at.desc&limit=12")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    ApiResult.Error(parseError(raw, "Не удалось загрузить историю игр"), resp.code)
                } else {
                    val array = JSONArray(raw)
                    ApiResult.Success(List(array.length()) { index -> parseGameSession(array.getJSONObject(index)) })
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun acceptGameSession(
        config: ServerConfig, accessToken: String, sessionId: String
    ): ApiResult<OnlineGameSession> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_session_id", sessionId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/accept_game_session")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось принять приглашение"), resp.code)
                else ApiResult.Success(parseGameSession(parseGameSessionResponse(raw)))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun submitGameMove(
        config: ServerConfig, accessToken: String, sessionId: String,
        move: JSONObject, newState: JSONObject, nextTurnUserId: String?,
        winnerId: String?, isDraw: Boolean, gameType: String = "tic_tac_toe"
    ): ApiResult<OnlineGameSession> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_session_id", sessionId)
                .put("p_move", move)
                .put("p_new_state", newState)
                .put("p_next_turn_user_id", nextTurnUserId ?: JSONObject.NULL)
                .put("p_winner_id", winnerId ?: JSONObject.NULL)
                .put("p_is_draw", isDraw)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/${if (gameType == "checkers") "submit_checkers_move" else "submit_game_move"}")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось сохранить ход"), resp.code)
                else ApiResult.Success(parseGameSession(parseGameSessionResponse(raw)))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchMyBattleshipFleet(
        config: ServerConfig, accessToken: String, sessionId: String
    ): ApiResult<List<Int>> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_session_id", sessionId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/get_my_battleship_fleet")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось загрузить ваш флот"), resp.code)
                else {
                    val array = JSONArray(raw)
                    ApiResult.Success(List(array.length()) { index -> array.getInt(index) })
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun submitBattleshipShot(
        config: ServerConfig, accessToken: String, sessionId: String, cell: Int
    ): ApiResult<OnlineGameSession> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_session_id", sessionId).put("p_cell", cell)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/submit_battleship_shot")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось отправить выстрел"), resp.code)
                else ApiResult.Success(parseGameSession(parseGameSessionResponse(raw)))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun cancelGameSession(
        config: ServerConfig, accessToken: String, sessionId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_session_id", sessionId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/cancel_game_session")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось отменить партию"), resp.code)
                else ApiResult.Success(raw.trim().equals("true", ignoreCase = true))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    // --- Stage 8: Audio & Video Call Signaling ---

    suspend fun startCallSession(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        familyId: String,
        userId: String,
        starterName: String,
        callType: String,
        roomCode: String
    ): ApiResult<RemoteCallSession> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("chat_id", chatId)
                .put("family_id", familyId)
                .put("started_by", userId)
                .put("starter_name", starterName)
                .put("call_type", callType)
                .put("room_code", roomCode)
                .put("status", "active")
            val req = Request.Builder()
                .url("${config.url}/rest/v1/call_sessions")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка запуска звонка (${resp.code})"), resp.code)
                }
                val arr = JSONArray(raw)
                if (arr.length() == 0) return@withContext ApiResult.Error("Сервер не вернул сессию звонка")
                val obj = arr.getJSONObject(0)
                ApiResult.Success(
                    RemoteCallSession(
                        id = obj.optString("id", ""),
                        chatId = obj.optString("chat_id", chatId),
                        starterName = obj.optString("starter_name", starterName),
                        callType = obj.optString("call_type", callType),
                        roomCode = obj.optString("room_code", roomCode),
                        startedBy = obj.optString("started_by", userId)
                    )
                )
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети: ${e.localizedMessage ?: "нет связи"}")
        }
    }

    suspend fun fetchActiveCalls(
        config: ServerConfig,
        accessToken: String,
        familyId: String
    ): ApiResult<List<RemoteCallSession>> = withContext(Dispatchers.IO) {
        try {
            val headers = Request.Builder()
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")

            val v2Request = headers.url("${config.url}/rest/v1/rpc/list_my_active_calls")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            val v2Response = http.newCall(v2Request).execute()
            val raw = if (v2Response.isSuccessful) {
                v2Response.use { it.body?.string().orEmpty() }
            } else {
                v2Response.close()
                val legacyRequest = Request.Builder()
                    .url("${config.url}/rest/v1/call_sessions?select=id,chat_id,starter_name,call_type,room_code,started_by,created_at&family_id=eq.$familyId&status=eq.active&order=created_at.desc&limit=5")
                    .addHeader("apikey", config.anonKey)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                http.newCall(legacyRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext ApiResult.Error(parseError(body, "Ошибка проверки звонков"), response.code)
                    }
                    body
                }
            }

            val arr = JSONArray(raw)
            val list = mutableListOf<RemoteCallSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    RemoteCallSession(
                        id = obj.optString("id", ""),
                        chatId = obj.optString("chat_id", ""),
                        starterName = obj.optString("starter_name", "Участник"),
                        callType = obj.optString("call_type", "video"),
                        roomCode = obj.optString("room_code", ""),
                        startedBy = obj.optString("started_by", ""),
                        createdAt = obj.optString("created_at", "")
                    )
                )
            }
            ApiResult.Success(list)
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun endCallSession(
        config: ServerConfig,
        accessToken: String,
        callId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("status", "ended")
            val req = Request.Builder()
                .url("${config.url}/rest/v1/call_sessions?id=eq.$callId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Ошибка завершения", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }


    // --- Stage 9: NEXO AI Gateway ---

    suspend fun askNexoAi(
        config: ServerConfig,
        accessToken: String,
        prompt: String,
        contextJson: JSONObject
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("prompt", prompt)
                .put("context", contextJson)
            val req = Request.Builder()
                .url("${config.url}/functions/v1/nexo-ai")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error(parseError(raw, "Ошибка ответа ИИ (${resp.code})"), resp.code)
                }
                val obj = JSONObject(raw)
                val reply = obj.optString("reply", "").trim()
                if (reply.isEmpty()) ApiResult.Error("Пустой ответ от ИИ") else ApiResult.Success(reply)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка связи с ИИ: ${e.localizedMessage ?: "нет связи"}")
        }
    }


    // --- v1.0.0: Edit / Delete Messages & OTA Release Check ---

    suspend fun markChatRead(config: ServerConfig, accessToken: String, chatId: String): ApiResult<Int> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_chat_id", chatId)
            val req = Request.Builder().url("${config.url}/rest/v1/rpc/mark_chat_read")
                .addHeader("apikey", config.anonKey).addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json").post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) ApiResult.Error(parseError(raw, "Не удалось отметить сообщения прочитанными"), resp.code)
                else ApiResult.Success(raw.trim().toIntOrNull() ?: 0)
            }
        } catch (e: Exception) { ApiResult.Error("Ошибка сети") }
    }

    suspend fun fetchMyChatUnreadCounts(config: ServerConfig, accessToken: String): ApiResult<List<RemoteUnreadCount>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("${config.url}/rest/v1/rpc/list_my_chat_unread_counts")
                .addHeader("apikey", config.anonKey).addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json").post(JSONObject().toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось получить счётчики непрочитанных"), resp.code)
                val arr = JSONArray(raw)
                ApiResult.Success((0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteUnreadCount(o.optString("chat_id", ""), o.optInt("unread_count"))
                })
            }
        } catch (e: Exception) { ApiResult.Error("Ошибка сети") }
    }
    suspend fun fetchMyMessageReadStatus(config: ServerConfig, accessToken: String, chatId: String): ApiResult<List<RemoteReadStatus>> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_chat_id", chatId)
            val req = Request.Builder().url("${config.url}/rest/v1/rpc/list_my_message_read_status")
                .addHeader("apikey", config.anonKey).addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json").post(payload.toString().toRequestBody(jsonMediaType)).build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Не удалось получить статусы прочтения"), resp.code)
                val arr = JSONArray(raw)
                ApiResult.Success((0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    RemoteReadStatus(o.optString("message_id", ""), o.optInt("read_count"), o.optInt("recipient_count"), o.optBoolean("all_read"))
                })
            }
        } catch (e: Exception) { ApiResult.Error("Ошибка сети") }
    }
    suspend fun fetchReactions(
        config: ServerConfig,
        accessToken: String,
        chatId: String
    ): ApiResult<List<RemoteReaction>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/message_reactions?select=message_id,user_id,emoji&chat_id=eq.$chatId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Реакции недоступны"), resp.code)
                val arr = JSONArray(raw)
                val list = mutableListOf<RemoteReaction>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(RemoteReaction(o.optString("message_id", ""), o.optString("user_id", ""), o.optString("emoji", "")))
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun addReaction(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        messageId: String,
        emoji: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("message_id", messageId)
                .put("chat_id", chatId)
                .put("emoji", emoji)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/message_reactions")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal,resolution=ignore-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Не удалось поставить реакцию"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun removeReaction(
        config: ServerConfig,
        accessToken: String,
        messageId: String,
        userId: String,
        emoji: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val e = java.net.URLEncoder.encode(emoji, "UTF-8")
            val req = Request.Builder()
                .url("${config.url}/rest/v1/message_reactions?message_id=eq.$messageId&user_id=eq.$userId&emoji=eq.$e")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Не удалось убрать реакцию", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun fetchPins(
        config: ServerConfig,
        accessToken: String,
        chatId: String
    ): ApiResult<List<RemotePin>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/chat_pins?select=message_id,pinned_by&chat_id=eq.$chatId&order=created_at.asc")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext ApiResult.Error(parseError(raw, "Закрепы недоступны"), resp.code)
                val arr = JSONArray(raw)
                val list = mutableListOf<RemotePin>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(RemotePin(o.optString("message_id", ""), o.optString("pinned_by", "")))
                }
                ApiResult.Success(list)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun pinMessage(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        messageId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("chat_id", chatId).put("message_id", messageId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/chat_pins")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal,resolution=ignore-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Не удалось закрепить"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun unpinMessage(
        config: ServerConfig,
        accessToken: String,
        chatId: String,
        messageId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/chat_pins?chat_id=eq.$chatId&message_id=eq.$messageId")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error("Не удалось открепить", resp.code) else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun editChatMessage(
        config: ServerConfig,
        accessToken: String,
        messageId: String,
        newCiphertext: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("p_message_id", messageId)
                .put("p_new_ciphertext", newCiphertext)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/edit_chat_message")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка редактирования"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun deleteChatMessage(
        config: ServerConfig,
        accessToken: String,
        messageId: String
    ): ApiResult<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("p_message_id", messageId)
            val req = Request.Builder()
                .url("${config.url}/rest/v1/rpc/delete_chat_message")
                .addHeader("apikey", config.anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) ApiResult.Error(parseError(resp.body?.string().orEmpty(), "Ошибка удаления"), resp.code)
                else ApiResult.Success(true)
            }
        } catch (e: Exception) {
            ApiResult.Error("Ошибка сети")
        }
    }

    suspend fun checkLatestGitHubRelease(repoSlug: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        if (repoSlug.isBlank() || !repoSlug.contains("/")) return@withContext null
        try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repoSlug/releases/latest")
                .addHeader("Accept", "application/vnd.github+json")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                val obj = JSONObject(raw)
                val tag = obj.optString("tag_name", "").trim()
                val htmlUrl = obj.optString("html_url", "").trim()
                if (tag.isNotEmpty() && htmlUrl.isNotEmpty()) tag to htmlUrl else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSessionResponse(raw: String, fallbackEmail: String): ApiResult<StoredSession> {
        val obj = JSONObject(raw)
        val accessToken = obj.optString("access_token", "")
        val refreshToken = obj.optString("refresh_token", "")
        val userObj = obj.optJSONObject("user")
        val userId = userObj?.optString("id", "").orEmpty()
        val email = userObj?.optString("email", fallbackEmail).orEmpty()
        return if (accessToken.isNotEmpty() && refreshToken.isNotEmpty() && userId.isNotEmpty()) {
            ApiResult.Success(StoredSession(accessToken, refreshToken, userId, email))
        } else {
            ApiResult.Error("Сервер вернул неполную сессию")
        }
    }

    private fun parseError(raw: String, fallback: String): String {
        return try {
            val obj = JSONObject(raw)
            obj.optString("msg")
                .ifEmpty { obj.optString("error_description") }
                .ifEmpty { obj.optString("error") }
                .ifEmpty { obj.optString("message") }
                .ifEmpty { fallback }
        } catch (_: Exception) {
            fallback
        }
    }
}

data class RemoteReaction(val messageId: String, val userId: String, val emoji: String)
data class RemotePin(val messageId: String, val pinnedBy: String)
