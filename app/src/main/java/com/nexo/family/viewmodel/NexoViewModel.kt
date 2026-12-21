package com.nexo.family.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexo.family.data.*
import com.nexo.family.model.*
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.ui.theme.ChatPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NexoViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = SessionStorage(application)
    private val client = SupabaseClient()
    val voiceHelper = VoiceMediaHelper(application)
    private val notificationHelper = NotificationHelper(application)
    private val lastSeenChatTimes = mutableMapOf<String, String>()
    private val notifiedCallIds = mutableSetOf<String>()
    private val handledCallIds = mutableSetOf<String>()
    private val loadingMediaPaths = ConcurrentHashMap.newKeySet<String>()
    private val initialMessageLoadErrorsNotified = mutableSetOf<String>()
    private val loadingGalleryPaths = ConcurrentHashMap.newKeySet<String>()
    private var chatMediaLoadErrorShown = false
    private var galleryPhotoLoadErrorShown = false

    private companion object {
        const val CHAT_MEDIA_CACHE_LIMIT_BYTES = 24L * 1024L * 1024L
        const val GALLERY_CACHE_LIMIT_BYTES = 64L * 1024L * 1024L
    }

    /**
     * Keeps the most recently inserted media within a fixed byte budget.
     * LinkedHashMap preserves insertion order, so the oldest cached entries
     * are discarded first. Oversized individual files are returned to the
     * caller but are not retained in memory.
     */
    private fun boundedByteCache(
        current: Map<String, ByteArray>,
        additions: Map<String, ByteArray>,
        maxBytes: Long
    ): Map<String, ByteArray> {
        val result = LinkedHashMap(current)
        additions.forEach { (key, bytes) ->
            result.remove(key)
            if (bytes.size.toLong() <= maxBytes) result[key] = bytes
        }

        var totalBytes = result.values.sumOf { it.size.toLong() }
        val iterator = result.entries.iterator()
        while (totalBytes > maxBytes && iterator.hasNext()) {
            val entry = iterator.next()
            totalBytes -= entry.value.size.toLong()
            iterator.remove()
        }
        return result
    }
    private var checkedReleaseOnce = false
    private var chatPollingJob: Job? = null
    private var gameSessionLoadJob: Job? = null
    private var gamePollingJob: Job? = null
    private var recentGamesLoadJob: Job? = null
    private var familyWordGamesLoadJob: Job? = null
    private val refreshingFamilyWordGameRooms = ConcurrentHashMap.newKeySet<String>()
    private var recentGamesRequestId: Long = 0L
    private val submittingOnlineGameSessions = ConcurrentHashMap.newKeySet<String>()
    private val creatingOnlineGameInvites = ConcurrentHashMap.newKeySet<String>()
    private val onlineGameInviteJobs = ConcurrentHashMap.newKeySet<Job>()
    private var activeOnlineGameSessionId: String? = null
    private var listPollingJob: Job? = null

    private val _uiState = MutableStateFlow(createBaseState())
    val uiState: StateFlow<NexoUiState> = _uiState.asStateFlow()

    init {
        registerNetworkRetry()
        // Ключ шифрования семьи: получаем, создаём и передаём новым устройствам
        viewModelScope.launch {
            while (true) {
                val family = _uiState.value.familyId
                if (!family.isNullOrBlank() && storage.getSession() != null) com.nexo.family.data.FamilyKeyStore.sync(family)
                delay(if (family != null && com.nexo.family.data.FamilyKeyStore.key(family) != null) 60_000L else 8_000L)
            }
        }
        restoreSessionOnStart()
    }

    override fun onCleared() {
        activeOnlineGameSessionId = null
        chatPollingJob?.cancel()
        listPollingJob?.cancel()
        gameSessionLoadJob?.cancel()
        gamePollingJob?.cancel()
        recentGamesLoadJob?.cancel()
        recentGamesRequestId++
        onlineGameInviteJobs.toList().forEach { it.cancel() }
        onlineGameInviteJobs.clear()
        submittingOnlineGameSessions.clear()
        creatingOnlineGameInvites.clear()
        voiceHelper.releaseAll()
        super.onCleared()
    }

    private fun restoreSessionOnStart() {
        val config = storage.getServerConfig()
        val bioOn = storage.isBiometricEnabled()
        val pinOn = storage.isPinEnabled()
        val hasSavedSession = storage.getSession() != null
        _uiState.update {
            it.copy(
                supabaseUrl = config.url,
                supabaseAnonKey = config.anonKey,
                isServerConfigured = config.isConfigured,
                biometricEnabled = bioOn,
                pinEnabled = pinOn,
                isAppLocked = hasSavedSession && (bioOn || pinOn)
            )
        }

        val saved = storage.getSession()
        if (!config.isConfigured || saved == null) {
            _uiState.update { it.copy(gate = AppGate.AUTH) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(gate = AppGate.CHECKING_SESSION, isLoading = true) }
            when (val refreshed = client.refreshSession(config, saved.refreshToken)) {
                is ApiResult.Success -> {
                    storage.saveSession(refreshed.data)
                    loadFamilyAndRoute(config, refreshed.data)
                }
                is ApiResult.Error -> {
                    storage.clearSession()
                    _uiState.update {
                        it.copy(
                            gate = AppGate.AUTH,
                            isLoading = false,
                            authNotice = "Сессия завершена. Войдите снова."
                        )
                    }
                }
            }
        }
    }

    fun saveServerConfig(url: String, anonKey: String) {
        storage.saveServerConfig(url, anonKey)
        val updated = storage.getServerConfig()
        _uiState.update {
            it.copy(
                supabaseUrl = updated.url,
                supabaseAnonKey = updated.anonKey,
                isServerConfigured = updated.isConfigured,
                authError = if (updated.isConfigured) null else "Проверьте формат URL (https://...) и публичный ключ.",
                authNotice = if (updated.isConfigured) "Параметры сервера сохранены." else null
            )
        }
    }

    fun requestPasswordReset(email: String) {
        val config = storage.getServerConfig()
        if (!config.isConfigured) { _uiState.update { it.copy(authError = "Сначала настройте подключение к серверу.") }; return }
        if (email.isBlank()) { _uiState.update { it.copy(authError = "Введите email аккаунта.") }; return }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null, authNotice = null) }
            when (val result = client.requestPasswordReset(config, email)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, authNotice = "Письмо отправлено. Проверьте входящие и папку «Спам».") }
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, authError = result.message) }
            }
        }
    }

    fun setPasswordRecoveryToken(token: String?) { _uiState.update { it.copy(passwordRecoveryToken = token, authError = null, authNotice = null) } }

    fun completePasswordRecovery(newPassword: String) {
        val config = storage.getServerConfig()
        val token = _uiState.value.passwordRecoveryToken
        if (!config.isConfigured || token.isNullOrBlank()) { _uiState.update { it.copy(authError = "Ссылка восстановления недействительна. Запросите письмо ещё раз.") }; return }
        if (newPassword.length < 6) { _uiState.update { it.copy(authError = "Пароль должен содержать не менее 6 символов.") }; return }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null, authNotice = null) }
            when (val result = client.updatePassword(config, token, newPassword)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, passwordRecoveryToken = null, authNotice = "Пароль изменён. Войдите со старой почтой и новым паролем.") }
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, authError = result.message) }
            }
        }
    }
    fun signIn(email: String, password: String) {
        val config = storage.getServerConfig()
        if (!config.isConfigured) {
            _uiState.update { it.copy(authError = "Сначала укажите Project URL и Anon Key в настройках Supabase.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null, authNotice = null) }
            when (val res = client.signIn(config, email, password)) {
                is ApiResult.Success -> {
                    storage.saveSession(res.data)
                    loadFamilyAndRoute(config, res.data)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, authError = res.message) }
                }
            }
        }
    }

    fun signUp(email: String, password: String) {
        val config = storage.getServerConfig()
        if (!config.isConfigured) {
            _uiState.update { it.copy(authError = "Сначала укажите Project URL и Anon Key в настройках Supabase.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null, authNotice = null) }
            when (val res = client.signUp(config, email, password)) {
                is ApiResult.Success -> {
                    val outcome = res.data
                    if (outcome.session != null) {
                        storage.saveSession(outcome.session)
                        loadFamilyAndRoute(config, outcome.session)
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authNotice = "Аккаунт создан! Подтвердите email по ссылке из письма и нажмите «Войти»."
                            )
                        }
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, authError = res.message) }
                }
            }
        }
    }

    fun createFamily(displayName: String, familyName: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null) {
            _uiState.update { it.copy(gate = AppGate.AUTH, authError = "Требуется вход в аккаунт.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            when (val res = client.createFamily(config, session.accessToken, displayName, familyName)) {
                is ApiResult.Success -> loadFamilyAndRoute(config, session)
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, authError = res.message) }
            }
        }
    }

    fun redeemInvite(code: String, displayName: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null) {
            _uiState.update { it.copy(gate = AppGate.AUTH, authError = "Требуется вход в аккаунт.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            when (val res = client.redeemInvite(config, session.accessToken, code, displayName)) {
                is ApiResult.Success -> loadFamilyAndRoute(config, session)
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, authError = res.message) }
            }
        }
    }

    fun openInviteDialog() {
        _uiState.update { it.copy(showInviteDialog = true) }
        loadInvitesFromServer()
    }

    fun closeInviteDialog() {
        _uiState.update { it.copy(showInviteDialog = false, lastGeneratedInviteCode = null) }
    }

    fun generateOneTimeInvite(expiresHours: Int = 24) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = client.createInvite(config, session.accessToken, expiresHours)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            lastGeneratedInviteCode = res.data.code
                        )
                    }
                    loadInvitesFromServer()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoDialogTitle = "Не удалось создать приглашение",
                            infoDialogBody = res.message
                        )
                    }
                }
            }
        }
    }

    fun revokeInvite(inviteId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.revokeInvite(config, session.accessToken, inviteId)) {
                is ApiResult.Success -> loadInvitesFromServer()
                is ApiResult.Error -> showInfoDialog("Ошибка", res.message)
            }
        }
    }

    fun toggleMemberAdminRole(member: FamilyMember) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val targetRole = if (member.role == MemberRole.ADMIN) "member" else "admin"
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = client.updateMemberRole(config, session.accessToken, member.id, targetRole)) {
                is ApiResult.Success -> loadFamilyAndRoute(config, session)
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    showInfoDialog("Изменение роли", res.message)
                }
            }
        }
    }

    fun removeFamilyMember(member: FamilyMember) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = client.removeMember(config, session.accessToken, member.id)) {
                is ApiResult.Success -> loadFamilyAndRoute(config, session)
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    showInfoDialog("Удаление участника", res.message)
                }
            }
        }
    }

    private fun loadInvitesFromServer() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.listInvites(config, session.accessToken)) {
                is ApiResult.Success -> {
                    val mapped = res.data.map {
                        FamilyInvite(
                            id = it.id,
                            expiresAt = it.expiresAt,
                            uses = it.uses,
                            maxUses = it.maxUses,
                            revokedAt = it.revokedAt,
                            createdAt = it.createdAt
                        )
                    }
                    _uiState.update { it.copy(invites = mapped) }
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun refreshFamilyFromServer() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            loadFamilyAndRoute(config, session)
        }
    }

    private fun registerPushToken() {
        val app = getApplication<Application>()
        PushHelper.fetchToken(app) { token ->
            val config = storage.getServerConfig()
            val session = storage.getSession() ?: return@fetchToken
            viewModelScope.launch { client.registerDeviceToken(config, session.accessToken, token) }
        }
    }

    fun signOut(everywhere: Boolean = false) {
        chatPollingJob?.cancel()
        listPollingJob?.cancel()
        // Stop game/history requests before clearing the authenticated session.
        activeOnlineGameSessionId = null
        gameSessionLoadJob?.cancel()
        gameSessionLoadJob = null
        gamePollingJob?.cancel()
        gamePollingJob = null
        recentGamesLoadJob?.cancel()
        recentGamesLoadJob = null
        recentGamesRequestId++
        onlineGameInviteJobs.toList().forEach { it.cancel() }
        onlineGameInviteJobs.clear()
        // Keep invite keys until cancelled jobs run their finally blocks; this
        // prevents an old job from unlocking a newly started invite.
        val config = storage.getServerConfig()
        val session = storage.getSession()
        viewModelScope.launch {
            if (config.isConfigured && session != null) {
                PushHelper.savedToken(getApplication<Application>())?.let { client.unregisterDeviceToken(config, session.accessToken, it) }
                client.signOut(config, session.accessToken, everywhere)
            }
            storage.clearSession()
            _uiState.update {
                createBaseState().copy(
                    gate = AppGate.AUTH,
                    supabaseUrl = config.url,
                    supabaseAnonKey = config.anonKey,
                    isServerConfigured = config.isConfigured,
                    authNotice = "Вы вышли из аккаунта."
                )
            }
        }
    }

    private suspend fun loadFamilyAndRoute(config: ServerConfig, session: StoredSession) {
        val previousGate = _uiState.value.gate
        when (val bundleRes = client.fetchMyFamilyBundle(config, session)) {
            is ApiResult.Success -> {
                val bundle = bundleRes.data
                if (bundle == null) {
                    _uiState.update {
                        it.copy(
                            gate = AppGate.CREATE_FAMILY,
                            isLoading = false,
                            currentUserId = session.userId,
                            currentUserEmail = session.email,
                            authError = null
                        )
                    }
                } else {
                    val palette = listOf(
                        NexoColors.Turquoise,
                        NexoColors.Purple,
                        Color(0xFF38BDF8),
                        Color(0xFFA78BFA),
                        Color(0xFF34D399)
                    )
                    val uiMembers = bundle.members.mapIndexed { idx, m ->
                        val role = when (m.role) {
                            "owner" -> MemberRole.OWNER
                            "admin" -> MemberRole.ADMIN
                            else -> MemberRole.MEMBER
                        }
                        val isMe = m.userId == session.userId
                        FamilyMember(
                            id = m.userId,
                            name = if (isMe) "${m.displayName} (Вы)" else m.displayName,
                            role = role,
                            isOnline = isMe,
                            status = if (isMe) "В сети" else "Участник семьи",
                            joinedDate = m.joinedAt.ifEmpty { "Сегодня" },
                            initials = m.displayName.trim().take(2).uppercase().ifEmpty { "Н" },
                            avatarColor = palette[idx % palette.size],
                            isCurrentUser = isMe
                        )
                    }
                    val previewChats = when (val pRes = client.listMyChatsWithPreview(config, session.accessToken)) {
                        is ApiResult.Success -> pRes.data
                        is ApiResult.Error -> bundle.chats
                    }
                    val uiChats = mapRemoteChats(previewChats, palette, familyId = bundle.familyId)
                    val myRoleEnum = when (bundle.myRole) {
                        "owner" -> MemberRole.OWNER
                        "admin" -> MemberRole.ADMIN
                        else -> MemberRole.MEMBER
                    }
                    _uiState.update {
                        it.copy(
                            gate = AppGate.MAIN,
                            isLoading = false,
                            authError = null,
                            currentUserId = session.userId,
                            currentUserEmail = session.email,
                            currentUserDisplayName = bundle.myDisplayName,
                            currentUserRole = myRoleEnum,
                            familyId = bundle.familyId,
                            familyName = bundle.familyName,
                            memberLimit = bundle.memberLimit,
                            members = uiMembers,
                            chats = uiChats
                        )
                    }
                    if (myRoleEnum == MemberRole.OWNER || myRoleEnum == MemberRole.ADMIN) {
                        loadInvitesFromServer()
                    }
                    refreshFriends()
                    refreshChatAvatars(config, session)
                    syncChatBubbleColors(config, session)
                    startChatListPolling()
                    refreshFamilyHubData()
                    registerPushToken()
                }
            }
            is ApiResult.Error -> {
                if (previousGate == AppGate.MAIN) {
                    _uiState.update { it.copy(isLoading = false) }
                    showInfoDialog("Не удалось обновить семейные данные", bundleRes.message)
                } else {
                    _uiState.update {
                        it.copy(
                            gate = AppGate.SERVER_ERROR,
                            isLoading = false,
                            currentUserId = session.userId,
                            currentUserEmail = session.email,
                            authError = bundleRes.message
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: NexoTab) {
        _uiState.update { it.copy(currentTab = tab, showProfile = false, selectedChatId = null) }
        if (tab == NexoTab.EVENTS || tab == NexoTab.GALLERY) refreshFamilyHubData()
        if (tab == NexoTab.FAMILY) refreshFriends()
    }

    fun openProfile() {
        _uiState.update { it.copy(showProfile = true, selectedChatId = null) }
    }

    fun closeProfile() {
        _uiState.update { it.copy(showProfile = false) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openChat(chatId: String) {
        _uiState.update { state ->
            val updatedChats = state.chats.map { chat ->
                if (chat.id == chatId) chat.copy(unreadCount = 0, hasMissedCall = false) else chat
            }
            state.copy(selectedChatId = chatId, chats = updatedChats)
        }
        startChatPolling(chatId)
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (session != null) viewModelScope.launch { client.markChatRead(config, session.accessToken, chatId) }
    }

    fun closeChat() {
        chatPollingJob?.cancel()
        _uiState.update { it.copy(selectedChatId = null) }
        refreshChatsOnly()
    }

    fun refreshFriends() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            val friendsResult = client.listMyFriends(config, session.accessToken)
            val requestsResult = client.listMyFriendRequests(config, session.accessToken)
            _uiState.update { state ->
                state.copy(
                    friends = (friendsResult as? ApiResult.Success)?.data?.map {
                        FriendContact(it.userId, it.displayName)
                    } ?: state.friends,
                    friendRequests = (requestsResult as? ApiResult.Success)?.data?.map {
                        FriendRequest(it.id, it.peerUserId, it.peerName, it.direction, it.createdAt)
                    } ?: state.friendRequests
                )
            }
        }
    }

    fun requestFriendByEmail(email: String) {
        val clean = email.trim()
        if (clean.isBlank()) {
            _uiState.update { it.copy(friendRequestInfo = "Введите email друга") }
            return
        }
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.requestFriendByEmail(config, session.accessToken, clean)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(friendRequestInfo = "Если аккаунт с таким email существует, запрос отправлен.") }
                    refreshFriends()
                }
                is ApiResult.Error -> _uiState.update { it.copy(friendRequestInfo = result.message) }
            }
        }
    }

    fun respondToFriendRequest(requestId: String, accept: Boolean) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.respondFriendRequest(config, session.accessToken, requestId, accept)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(friendRequestInfo = if (accept) "Запрос принят" else "Запрос отклонён") }
                    refreshFriends()
                    refreshChats()
                }
                is ApiResult.Error -> _uiState.update { it.copy(friendRequestInfo = result.message) }
            }
        }
    }

    fun removeFriend(friendUserId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.removeFriend(config, session.accessToken, friendUserId)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(friendRequestInfo = "Друг удалён из списка") }
                    refreshFriends()
                    refreshChats()
                    refreshFamilyHubData()
                }
                is ApiResult.Error -> _uiState.update { it.copy(friendRequestInfo = result.message) }
            }
        }
    }

    fun startDirectChat(member: FamilyMember) = startDirectChat(member.id, member.name)

    fun startDirectChat(friendUserId: String, friendName: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = client.getOrCreateDirectChat(config, session.accessToken, friendUserId)) {
                is ApiResult.Success -> {
                    val chatId = res.data
                    refreshChatsOnlySuspend(config, session)
                    _uiState.update { it.copy(isLoading = false, currentTab = NexoTab.CHATS) }
                    openChat(chatId)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    showInfoDialog("Личный чат с $friendName", res.message)
                }
            }
        }
    }

    private fun encryptionKeyForChat(chatId: String): String? =
        _uiState.value.chats.firstOrNull { it.id == chatId }?.encryptionKeyId
            ?: _uiState.value.familyId

    private fun isOnlineGameSnapshotAtLeastAsRecent(
        incoming: OnlineGameSession,
        current: OnlineGameSession?
    ): Boolean = isOnlineGameSnapshotAtLeastAsRecent(incoming.updatedAt, current?.updatedAt)


    private fun updateFamilyWordGameRoom(room: FamilyWordGameRoom, activate: Boolean = false) {
        _uiState.update { state ->
            val rooms = (listOf(room) + state.familyWordGameRooms.filterNot { it.id == room.id }).take(20)
            val active = state.activeFamilyWordGameRoom
            state.copy(
                familyWordGameRooms = rooms,
                activeFamilyWordGameRoom = if (activate || active?.id == room.id) room else active,
                isFamilyWordGamesLoading = false,
                familyWordGamesError = null
            )
        }
    }

    fun loadFamilyWordGames(force: Boolean = false) {
        val familyId = _uiState.value.familyId
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (familyId.isNullOrBlank() || !config.isConfigured || session == null) return
        if (_uiState.value.isFamilyWordGamesLoading && !force) return
        familyWordGamesLoadJob?.cancel()
        familyWordGamesLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isFamilyWordGamesLoading = true, familyWordGamesError = null) }
            when (val result = client.fetchFamilyWordGameRooms(config, session.accessToken, familyId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(familyWordGameRooms = result.data, isFamilyWordGamesLoading = false, familyWordGamesError = null)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isFamilyWordGamesLoading = false, familyWordGamesError = result.message)
                }
            }
        }
    }

    fun createFamilyWordGame(puzzleId: String) {
        val familyId = _uiState.value.familyId
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (familyId.isNullOrBlank() || !config.isConfigured || session == null) {
            _uiState.update { it.copy(familyWordGamesError = "Войдите в семейный аккаунт, чтобы создать игру.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isFamilyWordGamesLoading = true, familyWordGamesError = null) }
            when (val result = client.createFamilyWordGame(config, session.accessToken, familyId, puzzleId)) {
                is ApiResult.Success -> {
                    val title = when {
                        puzzleId.startsWith("family_crossword") -> "кроссворд"
                        puzzleId.startsWith("family_scanword") -> "сканворд"
                        else -> "игру «Слова»"
                    }
                    _uiState.value.chats.firstOrNull { it.isFamilyChat }?.let { familyChat ->
                        sendMessage(familyChat.id, "🎮 Создана семейная игра: $title. Откройте раздел «Игры всей семьи» и присоединяйтесь.")
                    }
                    openFamilyWordGameRoom(result.data)
                    loadFamilyWordGames(force = true)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isFamilyWordGamesLoading = false, familyWordGamesError = result.message)
                }
            }
        }
    }

    fun openFamilyWordGameRoom(roomId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null || roomId.isBlank()) return
        _uiState.update { it.copy(activeFamilyWordGameRoom = null, isFamilyWordGamesLoading = true, familyWordGamesError = null) }
        viewModelScope.launch {
            when (val result = client.fetchFamilyWordGameRoom(config, session.accessToken, roomId)) {
                is ApiResult.Success -> updateFamilyWordGameRoom(result.data, activate = true)
                is ApiResult.Error -> _uiState.update {
                    it.copy(isFamilyWordGamesLoading = false, familyWordGamesError = result.message)
                }
            }
        }
    }

    fun joinFamilyWordGame(roomId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null || roomId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFamilyWordGamesLoading = true, familyWordGamesError = null) }
            when (val result = client.joinFamilyWordGame(config, session.accessToken, roomId)) {
                is ApiResult.Success -> {
                    updateFamilyWordGameRoom(result.data, activate = true)
                    loadFamilyWordGames(force = true)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isFamilyWordGamesLoading = false, familyWordGamesError = result.message)
                }
            }
        }
    }

    fun refreshFamilyWordGameRoom(roomId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null || roomId.isBlank() || !refreshingFamilyWordGameRooms.add(roomId)) return
        viewModelScope.launch {
            try {
                when (val result = client.fetchFamilyWordGameRoom(config, session.accessToken, roomId)) {
                    is ApiResult.Success -> updateFamilyWordGameRoom(result.data)
                    is ApiResult.Error -> _uiState.update {
                        if (it.activeFamilyWordGameRoom?.id == roomId) it.copy(familyWordGamesError = result.message) else it
                    }
                }
            } finally {
                refreshingFamilyWordGameRooms.remove(roomId)
            }
        }
    }

    fun submitFamilyWordGameAnswer(roomId: String, entryId: String, answer: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null || roomId.isBlank() || entryId.isBlank() || answer.isBlank()) return
        viewModelScope.launch {
            when (val result = client.submitFamilyWordGameAnswer(config, session.accessToken, roomId, entryId, answer)) {
                is ApiResult.Success -> updateFamilyWordGameRoom(result.data)
                is ApiResult.Error -> _uiState.update { it.copy(familyWordGamesError = result.message) }
            }
        }
    }

    fun submitFamilyWordChainWord(roomId: String, word: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null || roomId.isBlank() || word.isBlank()) return
        viewModelScope.launch {
            when (val result = client.submitFamilyWordChainWord(config, session.accessToken, roomId, word)) {
                is ApiResult.Success -> updateFamilyWordGameRoom(result.data)
                is ApiResult.Error -> _uiState.update { it.copy(familyWordGamesError = result.message) }
            }
        }
    }

    fun closeFamilyWordGameRoom() {
        _uiState.update { it.copy(activeFamilyWordGameRoom = null, familyWordGamesError = null) }
        loadFamilyWordGames(force = true)
    }

    fun createOnlineGameInvite(chatId: String, gameType: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (!config.isConfigured || session == null) {
            _uiState.update { it.copy(onlineGameError = "Войдите в аккаунт, чтобы пригласить в игру.") }
            return
        }
        if (gameType !in setOf("tic_tac_toe", "chess", "checkers", "battleship")) {
            _uiState.update { it.copy(onlineGameError = "Эта игра пока недоступна онлайн.") }
            return
        }
        if (_uiState.value.chats.none { it.id == chatId && !it.isFamilyChat }) {
            _uiState.update { it.copy(onlineGameError = "Онлайн-игра доступна в личной переписке.") }
            return
        }
        val inviteKey = "$chatId:$gameType"
        if (!creatingOnlineGameInvites.add(inviteKey)) return
        lateinit var inviteJob: Job
        inviteJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val initialState = if (gameType == "tic_tac_toe") {
                JSONObject()
                    .put("board", JSONArray().apply { repeat(9) { put("") } })
                    .put("turn", "X")
            } else if (gameType == "chess") {
                val back = listOf("bR", "bN", "bB", "bQ", "bK", "bB", "bN", "bR")
                val board = JSONArray()
                repeat(64) { index ->
                    val row = index / 8
                    val col = index % 8
                    val piece = when (row) {
                        0 -> back[col]
                        1 -> "bP"
                        6 -> "wP"
                        7 -> back[col].replaceFirst("b", "w")
                        else -> null
                    }
                    board.put(piece ?: JSONObject.NULL)
                }
                JSONObject().put("board", board).put("turn", "white")
            } else if (gameType == "checkers") {
                val board = JSONArray()
                repeat(64) { index ->
                    val row = index / 8
                    val col = index % 8
                    val piece = when {
                        row in 0..2 && (row + col) % 2 == 1 -> "b"
                        row in 5..7 && (row + col) % 2 == 1 -> "r"
                        else -> null
                    }
                    board.put(piece ?: JSONObject.NULL)
                }
                JSONObject().put("board", board).put("turn", "r").put("chain_from", JSONObject.NULL)
            } else {
                JSONObject().put("shots", JSONArray())
            }
                when (val result = client.createGameSession(config, session.accessToken, chatId, gameType, initialState)) {
                    is ApiResult.Success -> {
                        _uiState.update { it.copy(onlineGameError = null) }
                        sendMessage(chatId, "krug://game-invite/$gameType/" + result.data)
                        loadRecentOnlineGames(force = true)
                    }
                    is ApiResult.Error -> _uiState.update { it.copy(onlineGameError = result.message) }
                }
            } finally {
                creatingOnlineGameInvites.remove(inviteKey)
                onlineGameInviteJobs.remove(inviteJob)
            }
        }
        onlineGameInviteJobs.add(inviteJob)
        inviteJob.start()
    }

    fun loadRecentOnlineGames(force: Boolean = false) {
        val config = storage.getServerConfig()
        val authSession = storage.getSession() ?: return
        if (!config.isConfigured || (_uiState.value.isRecentOnlineGamesLoading && !force)) return

        // Keep only the newest request. A slower response must never replace a
        // newer history snapshot after invite creation, a finished game or refresh.
        recentGamesLoadJob?.cancel()
        val requestId = ++recentGamesRequestId
        recentGamesLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isRecentOnlineGamesLoading = true, recentOnlineGamesError = null) }
            try {
                when (val result = client.fetchRecentGameSessions(config, authSession.accessToken)) {
                    is ApiResult.Success -> {
                        if (requestId == recentGamesRequestId) {
                            _uiState.update {
                                it.copy(
                                    recentOnlineGames = result.data,
                                    isRecentOnlineGamesLoading = false,
                                    recentOnlineGamesError = null
                                )
                            }
                        }
                    }
                    is ApiResult.Error -> {
                        if (requestId == recentGamesRequestId) {
                            _uiState.update {
                                it.copy(isRecentOnlineGamesLoading = false, recentOnlineGamesError = result.message)
                            }
                        }
                    }
                }
            } finally {
                if (requestId == recentGamesRequestId) {
                    _uiState.update { it.copy(isRecentOnlineGamesLoading = false) }
                }
            }
        }
    }

    fun openOnlineGameSession(sessionId: String) {
        val config = storage.getServerConfig()
        val authSession = storage.getSession()
        if (!config.isConfigured || authSession == null || sessionId.isBlank()) return

        activeOnlineGameSessionId = sessionId
        gameSessionLoadJob?.cancel()
        gamePollingJob?.cancel()
        gameSessionLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    onlineGameSession = null,
                    onlineBattleshipFleet = emptyList(),
                    isOnlineGameLoading = true,
                    onlineGameError = null
                )
            }
            var shouldPoll = false
            when (val fetched = client.fetchGameSession(config, authSession.accessToken, sessionId)) {
                is ApiResult.Success -> {
                    if (activeOnlineGameSessionId != sessionId) return@launch
                    var loadedSession = fetched.data
                    var loadError: String? = null
                    if (loadedSession.status == "waiting" && loadedSession.opponentId == authSession.userId) {
                        when (val accepted = client.acceptGameSession(config, authSession.accessToken, sessionId)) {
                            is ApiResult.Success -> loadedSession = accepted.data
                            is ApiResult.Error -> loadError = accepted.message
                        }
                    }
                    if (activeOnlineGameSessionId != sessionId) return@launch
                    var ownFleet = emptyList<Int>()
                    if (loadedSession.gameType == "battleship") {
                        when (val fleet = client.fetchMyBattleshipFleet(config, authSession.accessToken, sessionId)) {
                            is ApiResult.Success -> ownFleet = fleet.data
                            is ApiResult.Error -> loadError = fleet.message
                        }
                    }
                    if (activeOnlineGameSessionId != sessionId) return@launch
                    shouldPoll = loadedSession.status in setOf("waiting", "active")
                    _uiState.update { state ->
                        if (state.onlineGameSession?.id == null || state.onlineGameSession?.id == sessionId) {
                            state.copy(
                                onlineGameSession = loadedSession,
                                onlineBattleshipFleet = ownFleet,
                                isOnlineGameLoading = false,
                                onlineGameError = loadError
                            )
                        } else state.copy(isOnlineGameLoading = false)
                    }
                }
                is ApiResult.Error -> {
                    if (activeOnlineGameSessionId != sessionId) return@launch
                    _uiState.update { it.copy(isOnlineGameLoading = false, onlineGameError = fetched.message) }
                }
            }
            if (activeOnlineGameSessionId != sessionId) return@launch
            if (shouldPoll && isActive) {
                gamePollingJob = viewModelScope.launch {
                    var pollingDelayMs = 1200L
                    while (isActive && activeOnlineGameSessionId == sessionId) {
                        delay(pollingDelayMs)
                        when (val refreshed = client.fetchGameSession(config, authSession.accessToken, sessionId)) {
                            is ApiResult.Success -> {
                                if (activeOnlineGameSessionId != sessionId) break
                                pollingDelayMs = 1200L
                                _uiState.update { state ->
                                    val current = state.onlineGameSession?.takeIf { it.id == sessionId }
                                    if (current != null && isOnlineGameSnapshotAtLeastAsRecent(refreshed.data, current)) {
                                        state.copy(onlineGameSession = refreshed.data, onlineGameError = null)
                                    } else state
                                }
                                if (refreshed.data.gameType == "battleship" &&
                                    _uiState.value.onlineGameSession?.id == sessionId &&
                                    _uiState.value.onlineBattleshipFleet.isEmpty()
                                ) {
                                    when (val fleet = client.fetchMyBattleshipFleet(config, authSession.accessToken, sessionId)) {
                                        is ApiResult.Success -> _uiState.update { state ->
                                            if (state.onlineGameSession?.id == sessionId) {
                                                state.copy(onlineBattleshipFleet = fleet.data, onlineGameError = null)
                                            } else state
                                        }
                                        is ApiResult.Error -> _uiState.update { state ->
                                            if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = fleet.message)
                                            else state
                                        }
                                    }
                                }
                                val latestSession = _uiState.value.onlineGameSession?.takeIf { it.id == sessionId }
                                if (latestSession?.status !in setOf("waiting", "active")) {
                                    loadRecentOnlineGames(force = true)
                                    break
                                }
                            }
                            is ApiResult.Error -> {
                                _uiState.update { state ->
                                    if (activeOnlineGameSessionId == sessionId && state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = refreshed.message)
                                    else state
                                }
                                pollingDelayMs = (pollingDelayMs * 2).coerceAtMost(8_000L)
                            }
                        }
                    }
                }
            }
        }
    }

    fun submitOnlineGameMove(
        sessionId: String,
        moveJson: String,
        newStateJson: String,
        nextTurnUserId: String?,
        winnerId: String?,
        isDraw: Boolean
    ) {
        val config = storage.getServerConfig()
        val authSession = storage.getSession()
        if (!config.isConfigured || authSession == null ||
            activeOnlineGameSessionId != sessionId ||
            _uiState.value.onlineGameSession?.id != sessionId
        ) return
        val gameType = _uiState.value.onlineGameSession?.takeIf { it.id == sessionId }?.gameType ?: return
        if (!submittingOnlineGameSessions.add(sessionId)) return
        _uiState.update { state ->
            if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = null) else state
        }
        viewModelScope.launch {
            try {
                if (activeOnlineGameSessionId != sessionId) return@launch
                when (val result = client.submitGameMove(
                    config, authSession.accessToken, sessionId,
                    JSONObject(moveJson), JSONObject(newStateJson),
                    nextTurnUserId, winnerId, isDraw, gameType
                )) {
                    is ApiResult.Success -> {
                        _uiState.update { state ->
                            val current = state.onlineGameSession?.takeIf { it.id == sessionId }
                            if (current != null && isOnlineGameSnapshotAtLeastAsRecent(result.data, current)) {
                                state.copy(onlineGameSession = result.data, onlineGameError = null)
                            } else state
                        }
                        if (result.data.status == "finished") loadRecentOnlineGames(force = true)
                    }
                    is ApiResult.Error -> _uiState.update { state ->
                        if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = result.message) else state
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = "Не удалось подготовить ход.") else state
                }
            } finally {
                submittingOnlineGameSessions.remove(sessionId)
            }
        }
    }

    fun submitOnlineBattleshipShot(sessionId: String, cell: Int) {
        val config = storage.getServerConfig()
        val authSession = storage.getSession()
        if (!config.isConfigured || authSession == null || activeOnlineGameSessionId != sessionId || cell !in 0..99) return
        if (_uiState.value.onlineGameSession?.let { it.id == sessionId && it.gameType == "battleship" } != true) return
        if (!submittingOnlineGameSessions.add(sessionId)) return
        _uiState.update { state ->
            if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = null) else state
        }
        viewModelScope.launch {
            try {
                if (activeOnlineGameSessionId != sessionId) return@launch
                when (val result = client.submitBattleshipShot(config, authSession.accessToken, sessionId, cell)) {
                    is ApiResult.Success -> {
                        _uiState.update { state ->
                            val current = state.onlineGameSession?.takeIf { it.id == sessionId }
                            if (current != null && isOnlineGameSnapshotAtLeastAsRecent(result.data, current)) {
                                state.copy(onlineGameSession = result.data, onlineGameError = null)
                            } else state
                        }
                        if (result.data.status == "finished") loadRecentOnlineGames(force = true)
                    }
                    is ApiResult.Error -> _uiState.update { state ->
                        if (state.onlineGameSession?.id == sessionId) state.copy(onlineGameError = result.message)
                        else state
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.onlineGameSession?.id == sessionId) {
                        state.copy(onlineGameError = "Не удалось отправить выстрел. Проверьте подключение и повторите попытку.")
                    } else state
                }
            } finally {
                submittingOnlineGameSessions.remove(sessionId)
            }
        }
    }

    fun cancelOnlineGameInvite(sessionId: String) {
        val config = storage.getServerConfig()
        val authSession = storage.getSession()
        if (!config.isConfigured || authSession == null || activeOnlineGameSessionId != sessionId || sessionId.isBlank()) return
        viewModelScope.launch {
            if (activeOnlineGameSessionId != sessionId) return@launch
            when (val cancelled = client.cancelGameSession(config, authSession.accessToken, sessionId)) {
                is ApiResult.Success -> {
                    when (val refreshed = client.fetchGameSession(config, authSession.accessToken, sessionId)) {
                        is ApiResult.Success -> {
                            if (activeOnlineGameSessionId == sessionId) {
                                _uiState.update { state ->
                                    val current = state.onlineGameSession?.takeIf { it.id == sessionId }
                                    if (current != null && isOnlineGameSnapshotAtLeastAsRecent(refreshed.data, current)) {
                                        state.copy(onlineGameSession = refreshed.data, onlineGameError = null)
                                    } else state
                                }
                            }
                            loadRecentOnlineGames(force = true)
                        }
                        is ApiResult.Error -> _uiState.update { state ->
                            if (activeOnlineGameSessionId == sessionId && state.onlineGameSession?.id == sessionId) {
                                state.copy(onlineGameError = refreshed.message)
                            } else state
                        }
                    }
                }
                is ApiResult.Error -> _uiState.update { state ->
                    if (activeOnlineGameSessionId == sessionId && state.onlineGameSession?.id == sessionId) {
                        state.copy(onlineGameError = cancelled.message)
                    } else state
                }
            }
        }
    }

    fun closeOnlineGameSession() {
        activeOnlineGameSessionId = null
        gameSessionLoadJob?.cancel()
        gameSessionLoadJob = null
        gamePollingJob?.cancel()
        gamePollingJob = null
        _uiState.update {
            it.copy(
                onlineGameSession = null,
                onlineBattleshipFleet = emptyList(),
                isOnlineGameLoading = false,
                onlineGameError = null
            )
        }
        // The user may have accepted or completed a game while away from the list.
        loadRecentOnlineGames(force = true)
    }

    fun sendMessage(chatId: String, rawText: String, reply: com.nexo.family.data.MessagePayload.Reply? = null) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return

        // Optimistic UI append. Failed messages remain in the conversation and can be retried.
        val tempId = "temp_" + System.nanoTime()
        _uiState.update { state ->
            val currentList = state.messagesByChat[chatId].orEmpty()
            val optimistic = ChatMessage(
                id = tempId,
                chatId = chatId,
                senderName = state.currentUserDisplayName,
                text = text,
                time = "Отправка…",
                isMine = true,
                isRead = false,
                dateLabel = "Сегодня",
                replyToId = reply?.id,
                replyName = reply?.name,
                replyText = reply?.text,
                deliveryStatus = com.nexo.family.model.MessageDeliveryStatus.SENDING
            )
            val updatedMap = state.messagesByChat.toMutableMap().apply { put(chatId, currentList + optimistic) }
            val updatedChats = state.chats.map { chat -> if (chat.id == chatId) chat.copy(lastMessage = text, time = "Сейчас") else chat }
            state.copy(messagesByChat = updatedMap, chats = updatedChats)
        }
        viewModelScope.launch {
            val encryptedText = CryptoHelper.encryptText(encryptionKeyForChat(chatId), com.nexo.family.data.MessagePayload.wrap(text, reply))
            when (val res = client.sendChatMessage(config, session.accessToken, chatId, session.userId, encryptedText)) {
                is ApiResult.Success -> {
                    loadMessagesOnce(config, session, chatId)
                    removeOptimisticMessage(chatId, tempId)
                    refreshChatsOnlySuspend(config, session)
                }
                is ApiResult.Error -> updateMessage(chatId, tempId) {
                    it.copy(deliveryStatus = com.nexo.family.model.MessageDeliveryStatus.FAILED, deliveryError = res.message)
                }
            }
        }
    }

    private fun removeOptimisticMessage(chatId: String, messageId: String) {
        _uiState.update { state ->
            val updated = state.messagesByChat[chatId].orEmpty().filterNot { it.id == messageId }
            state.copy(messagesByChat = state.messagesByChat.toMutableMap().apply { put(chatId, updated) })
        }
    }

    fun retryMessage(chatId: String, messageId: String) {
        val message = _uiState.value.messagesByChat[chatId]?.firstOrNull { it.id == messageId } ?: return
        if (!message.id.startsWith("temp_") || message.deliveryStatus != com.nexo.family.model.MessageDeliveryStatus.FAILED) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        updateMessage(chatId, messageId) { it.copy(deliveryStatus = com.nexo.family.model.MessageDeliveryStatus.SENDING, deliveryError = null) }
        viewModelScope.launch {
            val reply = message.replyToId?.let { com.nexo.family.data.MessagePayload.Reply(it, message.replyName.orEmpty(), message.replyText.orEmpty()) }
            val encryptedText = CryptoHelper.encryptText(encryptionKeyForChat(chatId), com.nexo.family.data.MessagePayload.wrap(message.text, reply))
            when (val result = client.sendChatMessage(config, session.accessToken, chatId, session.userId, encryptedText)) {
                is ApiResult.Success -> {
                    loadMessagesOnce(config, session, chatId)
                    removeOptimisticMessage(chatId, messageId)
                    refreshChatsOnlySuspend(config, session)
                }
                is ApiResult.Error -> updateMessage(chatId, messageId) {
                    it.copy(deliveryStatus = com.nexo.family.model.MessageDeliveryStatus.FAILED, deliveryError = result.message)
                }
            }
        }
    }
    private fun startChatPolling(chatId: String) {
        chatPollingJob?.cancel()
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        chatPollingJob = viewModelScope.launch {
            // Новые сообщения приходят по Realtime, а опрос остаётся запасным вариантом
            val nudge = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            val realtime = com.nexo.family.data.ChatRealtime(config, chatId, { storage.getSession()?.accessToken }) { nudge.trySend(Unit) }
            val socketJob = launch { realtime.run() }
            try {
                while (isActive) {
                    val foreground = com.nexo.family.data.NotificationHelper.appInForeground
                    // Чат считается прочитанным, только пока приложение открыто
                    if (foreground) client.markChatRead(config, session.accessToken, chatId)
                    loadMessagesOnce(config, session, chatId)
                    var waited = 0
                    while (isActive) {
                        val limit = when {
                            !com.nexo.family.data.NotificationHelper.appInForeground -> 15000
                            realtime.connected -> 6000
                            else -> 3000
                        }
                        if (waited >= limit) break
                        delay(500)
                        waited += 500
                        if (nudge.tryReceive().isSuccess) break
                    }
                }
            } finally {
                socketJob.cancel()
            }
        }
    }

    /** Автоматически повторяет неотправленные сообщения, когда появляется сеть. */
    private fun registerNetworkRetry() {
        runCatching {
            val manager = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            manager.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    viewModelScope.launch { retryAllFailed() }
                }
            })
        }
    }

    private fun retryAllFailed() {
        _uiState.value.messagesByChat.forEach { (chatId, list) ->
            list.filter { it.id.startsWith("temp_") && it.deliveryStatus == com.nexo.family.model.MessageDeliveryStatus.FAILED }
                .forEach { retryMessage(chatId, it.id) }
        }
    }

    private fun startChatListPolling() {
        listPollingJob?.cancel()
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        listPollingJob = viewModelScope.launch {
            while (isActive) {
                delay(8000)
                if (_uiState.value.gate == AppGate.MAIN) {
                    if (_uiState.value.selectedChatId == null) {
                        refreshChatsOnlySuspend(config, session, notify = true)
                    }
                    checkActiveCallsSuspend(config, session)
                }
            }
        }
    }

    private suspend fun loadMessagesOnce(config: ServerConfig, session: StoredSession, chatId: String, before: ChatMessage? = null) {
        when (val res = client.listChatMessages(config, session.accessToken, chatId, before?.createdAtIso, before?.id)) {
            is ApiResult.Success -> {
                initialMessageLoadErrorsNotified.remove(chatId)
                val uiMsgs = res.data.map { m ->
                    val kind = when (m.messageType) {
                        "photo" -> MessageKind.PHOTO
                        "voice" -> MessageKind.VOICE
                        "file" -> MessageKind.FILE
                        else -> MessageKind.TEXT
                    }
                    val decryptedPayload = CryptoHelper.decryptText(encryptionKeyForChat(chatId), m.ciphertext)
                    var displayText = decryptedPayload
                    var mediaPath: String? = null
                    var mediaName: String? = null
                    var mediaMime: String? = null
                    var voiceDuration: String? = null
                    var replyRef: com.nexo.family.data.MessagePayload.Reply? = null

                    if (kind == MessageKind.TEXT) {
                        val parsed = com.nexo.family.data.MessagePayload.parse(decryptedPayload)
                        displayText = parsed.text
                        replyRef = parsed.reply
                    }

                    if (kind != MessageKind.TEXT) {
                        try {
                            val json = JSONObject(decryptedPayload)
                            mediaPath = json.optString("path", "").ifEmpty { null }
                            mediaName = json.optString("name", "").ifEmpty { null }
                            mediaMime = json.optString("mime", "").ifEmpty { null }
                            voiceDuration = json.optString("duration", "").ifEmpty { null }
                            displayText = mediaName ?: when (kind) {
                                MessageKind.PHOTO -> "Фото"
                                MessageKind.VOICE -> "Голосовое сообщение"
                                MessageKind.FILE -> "Файл"
                                else -> ""
                            }
                        } catch (_: Exception) {
                        }
                    }

                    ChatMessage(
                        id = m.id,
                        chatId = m.chatId,
                        senderName = m.senderName,
                        text = displayText,
                        time = formatShortTime(m.createdAt),
                        isMine = m.senderId == session.userId,
                        isRead = true,
                        kind = kind,
                        voiceDuration = voiceDuration,
                        mediaPath = mediaPath,
                        mediaName = mediaName,
                        mediaMime = mediaMime,
                        isEdited = !m.editedAt.isNullOrBlank(),
                        dateLabel = com.nexo.family.data.TimeFormat.dateLabel(m.createdAt),
                        createdAtIso = m.createdAt,
                        replyToId = replyRef?.id?.ifEmpty { null },
                        replyName = replyRef?.name,
                        replyText = replyRef?.text
                    )
                }
                val (readStatusResult, reactionResult, pinsResult) = kotlinx.coroutines.coroutineScope {
                    val read = async { client.fetchMyMessageReadStatus(config, session.accessToken, chatId) }
                    val reactions = async { client.fetchReactions(config, session.accessToken, chatId) }
                    val pins = async { client.fetchPins(config, session.accessToken, chatId) }
                    Triple(read.await(), reactions.await(), pins.await())
                }
                val readStatuses = (readStatusResult as? ApiResult.Success)?.data.orEmpty().associateBy { it.messageId }
                val reactionList = (reactionResult as? ApiResult.Success)?.data.orEmpty()
                val pinnedIds = (pinsResult as? ApiResult.Success)?.data.orEmpty().map { it.messageId }.toSet()
                val reactionsByMessage = reactionList.groupBy { it.messageId }
                val previousById = _uiState.value.messagesByChat[chatId].orEmpty().associateBy { it.id }
                val mergedMsgs = uiMsgs.map { msg ->
                    val previous = previousById[msg.id]
                    val groups = if (reactionResult is ApiResult.Success) {
                        reactionsByMessage[msg.id]
                            ?.groupBy { it.emoji }
                            ?.map { (emoji, list) ->
                                ReactionGroup(emoji, list.size, list.any { it.userId == session.userId })
                            }
                            ?.sortedByDescending { it.count }
                            .orEmpty()
                    } else {
                        previous?.reactions.orEmpty()
                    }
                    val receipt = readStatuses[msg.id]
                    msg.copy(
                        reactions = groups,
                        isPinned = if (pinsResult is ApiResult.Success) msg.id in pinnedIds else previous?.isPinned ?: false,
                        isRead = if (readStatusResult is ApiResult.Success) receipt?.allRead == true else previous?.isRead ?: false,
                        readByCount = if (readStatusResult is ApiResult.Success) receipt?.readCount ?: 0 else previous?.readByCount ?: 0,
                        readRecipientCount = if (readStatusResult is ApiResult.Success) receipt?.recipientCount ?: 0 else previous?.readRecipientCount ?: 0
                    )
                }
                _uiState.update { state ->
                    val updatedMap = state.messagesByChat.toMutableMap()
                    val existing = state.messagesByChat[chatId].orEmpty()
                    val hasMoreOlder = res.data.size == 100
                    val mergedWindow = com.nexo.family.data.mergeChatMessageWindow(
                        loadedPage = mergedMsgs,
                        existing = existing,
                        isOlderPage = before != null,
                        hasMoreOlder = hasMoreOlder
                    )
                    updatedMap[chatId] = com.nexo.family.data.refreshChatMessageMetadata(
                        messages = mergedWindow,
                        readStatuses = readStatuses,
                        reactions = reactionList,
                        pinnedMessageIds = pinnedIds,
                        currentUserId = session.userId,
                        updateReadStatuses = readStatusResult is ApiResult.Success,
                        updateReactions = reactionResult is ApiResult.Success,
                        updatePins = pinsResult is ApiResult.Success
                    )
                    state.copy(
                        messagesByChat = updatedMap,
                        hasOlderMessagesByChat = state.hasOlderMessagesByChat.toMutableMap().apply { put(chatId, hasMoreOlder) },
                        loadingOlderChatIds = state.loadingOlderChatIds - chatId
                    )
                }
                // Pre-download photos that aren't cached yet
                if (com.nexo.family.data.MediaPrefs.shouldAutoload()) uiMsgs.filter { (it.kind == MessageKind.PHOTO || it.mediaName?.startsWith("circle_") == true) && !it.mediaPath.isNullOrBlank() }.forEach { msg ->
                    ensureMediaLoaded(msg.mediaPath!!)
                }
            }
            is ApiResult.Error -> {
                if (before != null) {
                    _uiState.update { it.copy(loadingOlderChatIds = it.loadingOlderChatIds - chatId) }
                    showInfoDialog("История сообщений", res.message)
                } else if (_uiState.value.messagesByChat[chatId].isNullOrEmpty() &&
                    initialMessageLoadErrorsNotified.add(chatId)) {
                    showInfoDialog("Не удалось загрузить сообщения", res.message)
                }
            }
        }
    }

    fun loadOlderMessages(chatId: String) {
        val state = _uiState.value
        if (chatId in state.loadingOlderChatIds || state.hasOlderMessagesByChat[chatId] == false) return
        val oldest = state.messagesByChat[chatId].orEmpty().firstOrNull { !it.id.startsWith("temp_") } ?: return
        if (oldest.createdAtIso.isNullOrBlank()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        _uiState.update { it.copy(loadingOlderChatIds = it.loadingOlderChatIds + chatId) }
        viewModelScope.launch { loadMessagesOnce(config, session, chatId, oldest) }
    }

    fun ensureMediaLoaded(path: String) {
        if (_uiState.value.mediaCache.containsKey(path)) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        if (!loadingMediaPaths.add(path)) return
        viewModelScope.launch {
            try {
                when (val res = client.downloadChatMedia(config, session.accessToken, path)) {
                    is ApiResult.Success -> {
                        chatMediaLoadErrorShown = false
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.mediaCache, mapOf(path to res.data), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                            st.copy(mediaCache = newCache)
                        }
                    }
                    is ApiResult.Error -> {
                        if (!chatMediaLoadErrorShown) {
                            chatMediaLoadErrorShown = true
                            showInfoDialog("Не удалось загрузить вложение", res.message)
                        }
                    }
                }
            } finally {
                loadingMediaPaths.remove(path)
            }
        }
    }

    fun sendMediaFromUri(chatId: String, uri: Uri, isPhoto: Boolean) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true) }
            try {
                val resolver = app.contentResolver
                val mime = resolver.getType(uri) ?: if (isPhoto) "image/jpeg" else "application/octet-stream"
                var fileName = if (isPhoto) "photo.jpg" else "document.bin"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        val queried = cursor.getString(nameIdx)
                        if (!queried.isNullOrBlank()) fileName = queried
                    }
                }
                var type = mime
                if (uri.scheme == "file") {
                    fileName = uri.lastPathSegment ?: fileName
                    type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast('.')) ?: mime
                }
                uri.lastPathSegment?.takeIf { uri.scheme == "file" && it.startsWith("circle_") }?.let {
                    fileName = it
                    type = "video/mp4"
                }
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (rawBytes == null || rawBytes.isEmpty()) {
                    _uiState.update { it.copy(isUploadingMedia = false) }
                    showInfoDialog("Ошибка файла", "Не удалось прочитать выбранный файл.")
                    return@launch
                }
                val shrunk = if (isPhoto) com.nexo.family.data.ImageCompressor.shrink(rawBytes, type) else null
                val bytes = shrunk ?: rawBytes
                if (shrunk != null && type != "image/jpeg") {
                    type = "image/jpeg"
                    fileName = fileName.substringBeforeLast('.') + ".jpg"
                }
                if (bytes.size > 25 * 1024 * 1024) {
                    _uiState.update { it.copy(isUploadingMedia = false) }
                    showInfoDialog("Файл слишком большой", "Максимальный размер вложения — 25 МБ.")
                    return@launch
                }
                when (val up = client.uploadChatMedia(config, session.accessToken, chatId, fileName, type, bytes)) {
                    is ApiResult.Success -> {
                        val objectPath = up.data
                        val meta = JSONObject()
                            .put("path", objectPath)
                            .put("name", fileName)
                            .put("mime", type)
                            .toString()
                        val msgType = if (isPhoto) "photo" else "file"
                        if (isPhoto) {
                            _uiState.update { st ->
                                val newCache = boundedByteCache(st.mediaCache, mapOf(objectPath to bytes), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                                st.copy(mediaCache = newCache)
                            }
                        }
                        val encMeta = CryptoHelper.encryptText(encryptionKeyForChat(chatId), meta)
                        when (val sendRes = client.sendChatMessage(config, session.accessToken, chatId, session.userId, encMeta, msgType)) {
                            is ApiResult.Success -> {
                                loadMessagesOnce(config, session, chatId)
                                refreshChatsOnlySuspend(config, session)
                            }
                            is ApiResult.Error -> showInfoDialog("Ошибка отправки", sendRes.message)
                        }
                    }
                    is ApiResult.Error -> showInfoDialog("Ошибка загрузки", up.message)
                }
            } catch (e: Exception) {
                showInfoDialog("Ошибка", e.localizedMessage ?: "Не удалось отправить файл")
            } finally {
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    private fun updateMessage(chatId: String, messageId: String, change: (ChatMessage) -> ChatMessage) {
        _uiState.update { st ->
            val list = st.messagesByChat[chatId].orEmpty().map { if (it.id == messageId) change(it) else it }
            st.copy(messagesByChat = st.messagesByChat.toMutableMap().apply { put(chatId, list) })
        }
    }

    private fun applyReaction(list: List<ReactionGroup>, emoji: String, add: Boolean): List<ReactionGroup> {
        val current = list.firstOrNull { it.emoji == emoji }
        return if (add) {
            if (current == null) list + ReactionGroup(emoji, 1, true)
            else list.map { if (it.emoji == emoji) it.copy(count = it.count + 1, mine = true) else it }
        } else {
            list.mapNotNull {
                if (it.emoji == emoji) {
                    val c = it.count - 1
                    if (c <= 0) null else it.copy(count = c, mine = false)
                } else it
            }
        }
    }

    /** Поставить или снять реакцию. */
    fun toggleReaction(chatId: String, messageId: String, emoji: String) {
        if (messageId.startsWith("temp_")) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val msg = _uiState.value.messagesByChat[chatId]?.firstOrNull { it.id == messageId } ?: return
        val had = msg.reactions.firstOrNull { it.emoji == emoji }?.mine == true
        updateMessage(chatId, messageId) { it.copy(reactions = applyReaction(it.reactions, emoji, !had)) }
        viewModelScope.launch {
            val res = if (had) {
                client.removeReaction(config, session.accessToken, messageId, session.userId, emoji)
            } else {
                client.addReaction(config, session.accessToken, chatId, messageId, emoji)
            }
            if (res is ApiResult.Error) {
                updateMessage(chatId, messageId) { it.copy(reactions = applyReaction(it.reactions, emoji, had)) }
                showInfoDialog(
                    "Реакции недоступны",
                    "Не удалось сохранить реакцию. Если вы только что обновили приложение, выполните SQL-файл 202611230009_reactions_and_pins.sql в Supabase."
                )
            }
        }
    }

    /** Синхронизация личных цветов: серверные значения применяются, старые локальные переносятся в облако. */
    private fun syncChatBubbleColors(config: ServerConfig, session: StoredSession) {
        viewModelScope.launch {
            when (val result = client.listMyChatBubbleColors(config, session.accessToken, session.userId)) {
                is ApiResult.Success -> {
                    val remote = result.data.associate { it.chatId to it.colorHex }
                    remote.forEach { (chatId, color) ->
                        ChatPrefs.updateChatBubbleColor(chatId, color)
                    }
                    ChatPrefs.bubbleColors.toMap().forEach { (chatId, color) ->
                        if (chatId !in remote) {
                            client.saveMyChatBubbleColor(config, session.accessToken, session.userId, chatId, color)
                        }
                    }
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    /** Сохраняет выбор локально сразу и отправляет его в личное облачное хранилище аккаунта. */
    fun saveChatBubbleColor(chatId: String, colorHex: String?) {
        ChatPrefs.updateChatBubbleColor(chatId, colorHex)
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.saveMyChatBubbleColor(
                config, session.accessToken, session.userId, chatId, colorHex
            )) {
                is ApiResult.Success -> Unit
                is ApiResult.Error -> showInfoDialog(
                    "Цвет сообщения сохранён на устройстве",
                    "Не удалось синхронизировать цвет с сервером. Проверьте подключение и выполните SQL-файл 202612140004_personal_chat_preferences.sql в Supabase."
                )
            }
        }
    }

    /** Загрузить аватар общего чата. Право изменения подтверждается серверной RPC-функцией. */
    fun setFamilyChatAvatar(chatId: String, uri: Uri) {
        if (_uiState.value.chats.none { it.id == chatId && it.isFamilyChat }) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true) }
            try {
                val bytes = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                }
                if (bytes == null || bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) {
                    showInfoDialog("Аватар чата", "Не удалось прочитать изображение или файл превышает 5 МБ.")
                    return@launch
                }
                val mime = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
                val extension = when (mime.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/gif" -> "gif"
                    else -> "jpg"
                }
                when (val uploaded = client.uploadChatMedia(
                    config, session.accessToken, chatId,
                    "chat_avatar.$extension", mime, bytes
                )) {
                    is ApiResult.Success -> {
                        val path = uploaded.data
                        when (val saved = client.setFamilyChatAvatar(config, session.accessToken, chatId, path)) {
                            is ApiResult.Success -> {
                                if (saved.data) {
                                    _uiState.update { state ->
                                        val cache = boundedByteCache(state.mediaCache, mapOf(path to bytes), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                                        state.copy(
                                            mediaCache = cache,
                                            chats = state.chats.map {
                                                if (it.id == chatId) it.copy(avatarPath = path, avatarBytes = bytes) else it
                                            }
                                        )
                                    }
                                    showInfoDialog("Аватар обновлён", "Изображение семейного чата сохранено.")
                                } else {
                                    showInfoDialog("Аватар чата", "Сервер не подтвердил сохранение изображения.")
                                }
                            }
                            is ApiResult.Error -> showInfoDialog("Не удалось сохранить аватар", saved.message)
                        }
                    }
                    is ApiResult.Error -> showInfoDialog("Не удалось загрузить аватар", uploaded.message)
                }
            } catch (e: Exception) {
                showInfoDialog("Аватар чата", "Ошибка чтения изображения: ${e.localizedMessage ?: "неизвестная ошибка"}")
            } finally {
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    private suspend fun refreshChatAvatars(config: ServerConfig, session: StoredSession) {
        val result = client.listMyChatAvatars(config, session.accessToken)
        if (result !is ApiResult.Success) return
        val downloaded = mutableMapOf<String, Pair<String, ByteArray>>()
        for (avatar in result.data) {
            val cached = _uiState.value.mediaCache[avatar.storagePath]
            val bytes = cached ?: when (val file = client.downloadChatMedia(config, session.accessToken, avatar.storagePath)) {
                is ApiResult.Success -> file.data
                is ApiResult.Error -> null
            }
            if (bytes != null) downloaded[avatar.chatId] = avatar.storagePath to bytes
        }
        _uiState.update { state ->
            val cache = boundedByteCache(
                state.mediaCache,
                downloaded.values.associate { (path, bytes) -> path to bytes },
                CHAT_MEDIA_CACHE_LIMIT_BYTES
            )
            state.copy(
                mediaCache = cache,
                chats = state.chats.map { chat ->
                    val avatar = downloaded[chat.id]
                    if (avatar != null) chat.copy(avatarPath = avatar.first, avatarBytes = avatar.second)
                    else if (chat.isFamilyChat && chat.avatarPath != null &&
                        result.data.none { it.chatId == chat.id }) chat.copy(avatarPath = null, avatarBytes = null)
                    else chat
                }
            )
        }
    }

    /** Изменить название общего семейного чата. Права повторно проверяются на сервере. */
    fun renameFamilyChat(chatId: String, rawTitle: String) {
        val title = rawTitle.trim()
        if (title.isEmpty() || title.length > 60) {
            showInfoDialog("Название чата", "Введите название длиной от 1 до 60 символов.")
            return
        }
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        if (_uiState.value.chats.none { it.id == chatId && it.isFamilyChat }) return
        viewModelScope.launch {
            when (val result = client.renameFamilyChat(config, session.accessToken, chatId, title)) {
                is ApiResult.Success -> {
                    if (!result.data) {
                        showInfoDialog("Название чата", "Сервер не подтвердил изменение названия.")
                        return@launch
                    }
                    _uiState.update { state ->
                        state.copy(chats = state.chats.map { if (it.id == chatId) it.copy(title = title, initials = title.take(2).uppercase()) else it })
                    }
                    refreshChatsOnlySuspend(config, session)
                    showInfoDialog("Название изменено", "Новое название: $title")
                }
                is ApiResult.Error -> showInfoDialog("Не удалось изменить название", result.message)
            }
        }
    }

    /** Закрепить или открепить сообщение. */
    fun togglePin(chatId: String, messageId: String) {
        if (messageId.startsWith("temp_")) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val msg = _uiState.value.messagesByChat[chatId]?.firstOrNull { it.id == messageId } ?: return
        val wasPinned = msg.isPinned
        updateMessage(chatId, messageId) { it.copy(isPinned = !wasPinned) }
        viewModelScope.launch {
            val res = if (wasPinned) {
                client.unpinMessage(config, session.accessToken, chatId, messageId)
            } else {
                client.pinMessage(config, session.accessToken, chatId, messageId)
            }
            if (res is ApiResult.Error) {
                updateMessage(chatId, messageId) { it.copy(isPinned = wasPinned) }
                showInfoDialog(
                    "Закрепление недоступно",
                    "Не удалось изменить закреп. Если вы только что обновили приложение, выполните SQL-файл 202611230009_reactions_and_pins.sql в Supabase."
                )
            }
        }
    }

    /** Переслать сообщения в другой чат. */
    fun forwardMessages(targetChatId: String, messages: List<ChatMessage>) {
        if (messages.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            var forwarded = 0
            var failed = 0
            for (m in messages) {
                val sent = when (m.kind) {
                    MessageKind.TEXT -> {
                        val text = "↪ ${m.senderName}:\n${m.text}"
                        val payload = com.nexo.family.data.MessagePayload.wrap(text, null)
                        val encrypted = CryptoHelper.encryptText(encryptionKeyForChat(targetChatId), payload)
                        client.sendChatMessage(config, session.accessToken, targetChatId, session.userId, encrypted)
                            .let { it is ApiResult.Success }
                    }
                    else -> {
                        val path = m.mediaPath
                        if (path == null) {
                            false
                        } else {
                            var bytes = _uiState.value.mediaCache[path]
                            if (bytes == null) {
                                bytes = (client.downloadChatMedia(config, session.accessToken, path) as? ApiResult.Success)?.data
                            }
                            if (bytes == null) {
                                false
                            } else {
                                forwardMediaBytes(
                                    chatId = targetChatId,
                                    bytes = bytes,
                                    fileName = m.mediaName ?: "file",
                                    mime = m.mediaMime ?: "application/octet-stream",
                                    messageType = when (m.kind) {
                                        MessageKind.PHOTO -> "photo"
                                        MessageKind.VOICE -> "voice"
                                        else -> "file"
                                    },
                                    duration = m.voiceDuration
                                )
                            }
                        }
                    }
                }
                if (sent) forwarded++ else failed++
            }
            if (forwarded > 0) {
                loadMessagesOnce(config, session, targetChatId)
                refreshChatsOnlySuspend(config, session)
            }
            val title = _uiState.value.chats.firstOrNull { it.id == targetChatId }?.title ?: "чат"
            val details = buildString {
                append("Успешно: $forwarded из ${messages.size}.")
                if (failed > 0) append("\nНе удалось переслать: $failed.")
                append("\nЧат: $title")
            }
            showInfoDialog(if (failed == 0) "Пересылка завершена" else "Переслано не всё", details)
        }
    }

    private suspend fun forwardMediaBytes(
        chatId: String,
        bytes: ByteArray,
        fileName: String,
        mime: String,
        messageType: String,
        duration: String?
    ): Boolean {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return false
        return try {
            when (val up = client.uploadChatMedia(config, session.accessToken, chatId, fileName, mime, bytes)) {
                is ApiResult.Success -> {
                    val objectPath = up.data
                    val meta = JSONObject()
                        .put("path", objectPath)
                        .put("name", fileName)
                        .put("mime", mime)
                    if (!duration.isNullOrBlank()) meta.put("duration", duration)
                    _uiState.update { st ->
                        st.copy(mediaCache = boundedByteCache(st.mediaCache, mapOf(objectPath to bytes), CHAT_MEDIA_CACHE_LIMIT_BYTES))
                    }
                    val encMeta = CryptoHelper.encryptText(encryptionKeyForChat(chatId), meta.toString())
                    client.sendChatMessage(config, session.accessToken, chatId, session.userId, encMeta, messageType) is ApiResult.Success
                }
                is ApiResult.Error -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun sendGifBytes(chatId: String, bytes: ByteArray) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true) }
            try {
                val fileName = "gif_${System.currentTimeMillis()}.gif"
                val mime = "image/gif"
                when (val up = client.uploadChatMedia(config, session.accessToken, chatId, fileName, mime, bytes)) {
                    is ApiResult.Success -> {
                        val objectPath = up.data
                        val meta = JSONObject()
                            .put("path", objectPath)
                            .put("name", fileName)
                            .put("mime", mime)
                            .toString()
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.mediaCache, mapOf(objectPath to bytes), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                            st.copy(mediaCache = newCache)
                        }
                        val encMeta = CryptoHelper.encryptText(encryptionKeyForChat(chatId), meta)
                        when (val sendRes = client.sendChatMessage(config, session.accessToken, chatId, session.userId, encMeta, "photo")) {
                            is ApiResult.Success -> {
                                loadMessagesOnce(config, session, chatId)
                                refreshChatsOnlySuspend(config, session)
                            }
                            is ApiResult.Error -> showInfoDialog("Ошибка отправки", sendRes.message)
                        }
                    }
                    is ApiResult.Error -> showInfoDialog("Ошибка загрузки", up.message)
                }
            } catch (e: Exception) {
                showInfoDialog("Ошибка", e.localizedMessage ?: "Не удалось отправить GIF")
            } finally {
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    fun sendVoiceBytes(chatId: String, bytes: ByteArray, durationStr: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true) }
            try {
                when (val up = client.uploadChatMedia(config, session.accessToken, chatId, "voice.m4a", "audio/mp4", bytes)) {
                    is ApiResult.Success -> {
                        val objectPath = up.data
                        val meta = JSONObject()
                            .put("path", objectPath)
                            .put("name", "voice.m4a")
                            .put("mime", "audio/mp4")
                            .put("duration", durationStr)
                            .toString()
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.mediaCache, mapOf(objectPath to bytes), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                            st.copy(mediaCache = newCache)
                        }
                        val encMeta = CryptoHelper.encryptText(encryptionKeyForChat(chatId), meta)
                        when (val sendRes = client.sendChatMessage(config, session.accessToken, chatId, session.userId, encMeta, "voice")) {
                            is ApiResult.Success -> {
                                loadMessagesOnce(config, session, chatId)
                                refreshChatsOnlySuspend(config, session)
                            }
                            is ApiResult.Error -> showInfoDialog("Ошибка отправки", sendRes.message)
                        }
                    }
                    is ApiResult.Error -> showInfoDialog("Ошибка загрузки голосового", up.message)
                }
            } finally {
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    fun toggleVoicePlayback(msg: ChatMessage) {
        val path = msg.mediaPath ?: return
        if (_uiState.value.playingVoiceId == msg.id) {
            voiceHelper.stopPlayback()
            _uiState.update { it.copy(playingVoiceId = null) }
            return
        }
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            val cached = _uiState.value.mediaCache[path]
            val bytes = cached ?: when (val res = client.downloadChatMedia(config, session.accessToken, path)) {
                is ApiResult.Success -> {
                    _uiState.update { st ->
                        val newCache = boundedByteCache(st.mediaCache, mapOf(path to res.data), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                        st.copy(mediaCache = newCache)
                    }
                    res.data
                }
                is ApiResult.Error -> {
                    showInfoDialog("Голосовое сообщение", res.message)
                    return@launch
                }
            }
            _uiState.update { it.copy(playingVoiceId = msg.id) }
            voiceHelper.playAudio(bytes, _uiState.value.voicePlaybackSpeed) {
                _uiState.update { it.copy(playingVoiceId = null) }
            }
        }
    }

    fun cycleVoiceSpeed() {
        val next = when (_uiState.value.voicePlaybackSpeed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _uiState.update { it.copy(voicePlaybackSpeed = next) }
        voiceHelper.setPlaybackSpeed(next)
    }

    fun openFileAttachment(msg: ChatMessage) {
        val path = msg.mediaPath ?: return
        val fileName = msg.mediaName ?: "file.bin"
        val mime = msg.mediaMime ?: "application/octet-stream"
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val app = getApplication<Application>()

        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true) }
            try {
                val cached = _uiState.value.mediaCache[path]
                val bytes = cached ?: when (val res = client.downloadChatMedia(config, session.accessToken, path)) {
                    is ApiResult.Success -> {
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.mediaCache, mapOf(path to res.data), CHAT_MEDIA_CACHE_LIMIT_BYTES)
                            st.copy(mediaCache = newCache)
                        }
                        res.data
                    }
                    is ApiResult.Error -> {
                        showInfoDialog("Ошибка скачивания", res.message)
                        return@launch
                    }
                }
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifEmpty { "attachment.bin" }
                val outFile = File(app.cacheDir, safeName)
                outFile.writeBytes(bytes)
                val contentUri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", outFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    app.startActivity(intent)
                } catch (_: Exception) {
                    showInfoDialog("Файл загружен", "Файл «$fileName» сохранён в кэш, но на телефоне нет приложения для его открытия.")
                }
            } finally {
                _uiState.update { it.copy(isUploadingMedia = false) }
            }
        }
    }

    private fun refreshChatsOnly() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            refreshChatsOnlySuspend(config, session)
        }
    }

    /** Публичное обновление списка чатов (pull-to-refresh). */
    fun refreshChats() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            refreshChatsOnlySuspend(config, session)
        }
    }

    private suspend fun refreshChatsOnlySuspend(
        config: ServerConfig,
        session: StoredSession,
        notify: Boolean = false
    ) {
        when (val res = client.listMyChatsWithPreview(config, session.accessToken)) {
            is ApiResult.Success -> {
                val palette = listOf(
                    NexoColors.Turquoise,
                    NexoColors.Purple,
                    Color(0xFF38BDF8),
                    Color(0xFFA78BFA),
                    Color(0xFF34D399)
                )
                val unreadResult = client.fetchMyChatUnreadCounts(config, session.accessToken)
                val unreadCounts = when (unreadResult) {
                    is ApiResult.Success -> unreadResult.data.associate { it.chatId to it.unreadCount }
                    is ApiResult.Error -> _uiState.value.chats.associate { it.id to it.unreadCount }
                }
                val uiChats = mapRemoteChats(res.data, palette, unreadCounts)
                res.data.forEachIndexed { idx, remoteChat ->
                    val prevTime = lastSeenChatTimes[remoteChat.id]
                    // Уведомляем ТОЛЬКО при фоновом опросе (чужие сообщения) и если этот чат сейчас не открыт.
                    // Обновления после собственной отправки / закрытия чата уведомлений не создают.
                    if (notify && _uiState.value.selectedChatId != remoteChat.id &&
                        !com.nexo.family.ui.theme.ChatPrefs.isChatMuted(remoteChat.id) &&
                        prevTime != null && remoteChat.lastMessageAt.isNotEmpty() && remoteChat.lastMessageAt != prevTime &&
                        remoteChat.lastSenderId != session.userId) {
                        val previewText = uiChats.getOrNull(idx)?.lastMessage ?: "Новое сообщение"
                        notificationHelper.showMessageNotification(
                            chatTitle = remoteChat.title,
                            messagePreview = previewText,
                            notificationId = remoteChat.id.hashCode()
                        )
                    }
                    if (remoteChat.lastMessageAt.isNotEmpty()) {
                        lastSeenChatTimes[remoteChat.id] = remoteChat.lastMessageAt
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        chats = uiChats,
                        selectedChatId = state.selectedChatId?.takeIf { selected ->
                            uiChats.any { it.id == selected }
                        }
                    )
                }
                refreshChatAvatars(config, session)
            }
            is ApiResult.Error -> Unit
        }
    }

    private fun mapRemoteChats(
        chats: List<RemoteChat>,
        palette: List<Color>,
        unreadCounts: Map<String, Int> = emptyMap(),
        familyId: String? = _uiState.value.familyId
    ): List<ChatPreview> {
        val famId = familyId
        return chats.mapIndexed { idx, c ->
            val isFam = c.kind == "family"
            val encryptionKey = resolveChatEncryptionKey(c.encryptionScope, c.id, famId)
            val decryptedPreview = com.nexo.family.data.MessagePayload.parse(
                CryptoHelper.decryptText(encryptionKey, c.lastMessage)
            ).text
            val preview = decryptedPreview.ifBlank {
                if (isFam) "Общий чат вашей семьи" else "Начните личную переписку"
            }
            ChatPreview(
                id = c.id,
                title = c.title,
                lastMessage = preview,
                time = com.nexo.family.data.TimeFormat.listTime(c.lastMessageAt).ifEmpty { "Сейчас" },
                unreadCount = unreadCounts[c.id] ?: 0,
                initials = if (isFam) "КР" else c.title.trim().take(2).uppercase().ifEmpty { "Ч" },
                accentColor = if (isFam) NexoColors.Turquoise else palette[(idx + 1) % palette.size],
                isFamilyChat = isFam,
                isPinned = isFam,
                isOnline = true,
                encryptionKeyId = encryptionKey
            )
        }
    }

    private fun formatShortTime(iso: String): String = com.nexo.family.data.TimeFormat.time(iso)

    fun refreshFamilyHubData() {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        viewModelScope.launch {
            when (val evRes = client.fetchFamilyEvents(config, session.accessToken, famId, session.userId)) {
                is ApiResult.Success -> {
                    val mapped = evRes.data.map {
                        FamilyEvent(it.id, it.title, it.dateLabel, it.timeLabel, it.location, it.organizerName, it.confirmedCount, it.isConfirmedByMe)
                    }
                    _uiState.update { it.copy(events = mapped) }
                }
                is ApiResult.Error -> Unit
            }
            when (val shRes = client.fetchShoppingItems(config, session.accessToken, famId)) {
                is ApiResult.Success -> {
                    val mapped = shRes.data.map { ShoppingItem(it.id, it.title, it.category, it.isBought) }
                    _uiState.update { it.copy(shoppingList = mapped) }
                }
                is ApiResult.Error -> Unit
            }
            when (val tRes = client.fetchFamilyTasks(config, session.accessToken, famId)) {
                is ApiResult.Success -> {
                    val mapped = tRes.data.map { FamilyTask(it.id, it.title, it.assignee, it.deadline, it.isDone) }
                    _uiState.update { it.copy(tasks = mapped) }
                }
                is ApiResult.Error -> Unit
            }
            when (val gRes = client.fetchGalleryPhotos(config, session.accessToken, famId)) {
                is ApiResult.Success -> {
                    val mapped = gRes.data.map {
                        GalleryPhoto(
                            id = it.id,
                            albumName = if (it.familyId == famId) it.albumName else "Поделились со мной",
                            storagePath = it.storagePath,
                            caption = it.caption,
                            createdAt = it.createdAt,
                            familyId = it.familyId,
                            isSharedWithMe = it.familyId != famId
                        )
                    }
                    val accessiblePaths = mapped.mapTo(mutableSetOf()) { it.storagePath }
                    _uiState.update { state ->
                        state.copy(
                            galleryPhotos = mapped,
                            galleryCache = state.galleryCache.filterKeys { it in accessiblePaths }
                        )
                    }
                    mapped.filterNot { com.nexo.family.ui.screens.isGalleryVideo(it.storagePath) }
                        .forEach { photo -> ensureGalleryPhotoLoaded(photo.storagePath) }
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun addEvent(title: String, dateLabel: String, timeLabel: String, location: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        val org = _uiState.value.currentUserDisplayName
        viewModelScope.launch {
            when (val res = client.createFamilyEvent(config, session.accessToken, famId, session.userId, org, clean, dateLabel, timeLabel, location)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Событие", res.message)
            }
        }
    }

    fun toggleEventConfirmation(eventId: String) {
        val current = _uiState.value.events.firstOrNull { it.id == eventId } ?: return
        val nextConfirm = !current.isConfirmedByMe
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.setEventRsvp(config, session.accessToken, eventId, session.userId, nextConfirm)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Участие", res.message)
            }
        }
    }

    fun toggleShoppingItem(itemId: String) {
        val current = _uiState.value.shoppingList.firstOrNull { it.id == itemId } ?: return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.updateShoppingItemRemote(config, session.accessToken, itemId, !current.isBought)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Покупки", res.message)
            }
        }
    }

    fun addShoppingItem(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        viewModelScope.launch {
            when (val res = client.addShoppingItemRemote(config, session.accessToken, famId, session.userId, clean)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Покупки", res.message)
            }
        }
    }

    fun deleteShoppingItem(itemId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.deleteShoppingItemRemote(config, session.accessToken, itemId)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Удаление покупки", result.message)
            }
        }
    }

    fun addTask(title: String, assignee: String, deadline: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        viewModelScope.launch {
            when (val res = client.addFamilyTaskRemote(config, session.accessToken, famId, session.userId, clean, assignee, deadline)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Задачи", res.message)
            }
        }
    }

    /** Собирает архив переписки: по одному текстовому файлу на каждый месяц. */
    fun exportChatArchive(chatId: String, onDone: (ByteArray?) -> Unit) {
        val config = storage.getServerConfig()
        val session = storage.getSession()
        if (session == null) { onDone(null); return }
        viewModelScope.launch {
            val archive = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val all = LinkedHashMap<String, RemoteMessage>()
                    var beforeAt: String? = null
                    var beforeId: String? = null
                    var pages = 0
                    while (pages < 200) {
                        pages++
                        val page = (client.listChatMessages(config, session.accessToken, chatId, beforeAt, beforeId) as? ApiResult.Success)?.data ?: break
                        val fresh = page.filter { it.id !in all }
                        if (fresh.isEmpty()) break
                        fresh.forEach { all[it.id] = it }
                        val oldest = page.minByOrNull { it.createdAt } ?: break
                        beforeAt = oldest.createdAt
                        beforeId = oldest.id
                    }
                    val key = encryptionKeyForChat(chatId)
                    val zone = java.time.ZoneId.systemDefault()
                    val byMonth = java.util.TreeMap<String, StringBuilder>()
                    all.values.sortedBy { it.createdAt }.forEach { m ->
                        val time = runCatching { java.time.OffsetDateTime.parse(m.createdAt).atZoneSameInstant(zone) }.getOrNull()
                        val month = time?.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")) ?: m.createdAt.take(7)
                        val stamp = time?.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) ?: m.createdAt
                        val raw = CryptoHelper.decryptText(key, m.ciphertext)
                        val text = if (m.messageType == "text") com.nexo.family.data.MessagePayload.parse(raw).text else {
                            val name = runCatching { JSONObject(raw).optString("name") }.getOrDefault("")
                            when (m.messageType) { "photo" -> "[Фото] $name"; "voice" -> "[Голосовое сообщение]"; else -> "[Файл] $name" }
                        }
                        byMonth.getOrPut(month) { StringBuilder() }.append("[$stamp] ${m.senderName}: $text\n")
                    }
                    val buffer = java.io.ByteArrayOutputStream()
                    java.util.zip.ZipOutputStream(buffer).use { zip ->
                        byMonth.forEach { (month, text) ->
                            zip.putNextEntry(java.util.zip.ZipEntry("$month.txt"))
                            zip.write(text.toString().toByteArray())
                            zip.closeEntry()
                        }
                    }
                    buffer.toByteArray()
                }.getOrNull()
            }
            onDone(archive)
        }
    }

    /** Планирует отправку сообщения на заданное время (отправит сервер). */
    fun scheduleMessage(chatId: String, rawText: String, reply: com.nexo.family.data.MessagePayload.Reply?, sendAt: java.time.Instant) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            val encrypted = CryptoHelper.encryptText(encryptionKeyForChat(chatId), com.nexo.family.data.MessagePayload.wrap(text, reply))
            when (val res = client.scheduleChatMessage(config, session.accessToken, chatId, encrypted, sendAt.toString())) {
                is ApiResult.Success -> showInfoDialog("Сообщение запланировано", "Оно отправится само, даже если приложение будет закрыто.")
                is ApiResult.Error -> showInfoDialog("Не удалось запланировать", res.message)
            }
        }
    }

    /** Отправляет в семейный чат сигнал SOS. */
    fun sendSos(text: String) {
        val chat = _uiState.value.chats.firstOrNull { it.isFamilyChat } ?: return
        sendMessage(chat.id, text)
    }

    fun toggleTask(taskId: String) {
        val current = _uiState.value.tasks.firstOrNull { it.id == taskId } ?: return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.updateFamilyTaskRemote(config, session.accessToken, taskId, !current.isDone)) {
                is ApiResult.Success -> {
                    // Повторяющаяся задача после выполнения появляется снова
                    if (!current.isDone && current.deadline.startsWith("Кажд")) addTask(current.title, current.assignee, current.deadline)
                    else refreshFamilyHubData()
                }
                is ApiResult.Error -> showInfoDialog("Задачи", res.message)
            }
        }
    }

    fun deleteTask(taskId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.deleteFamilyTaskRemote(config, session.accessToken, taskId)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Удаление задачи", result.message)
            }
        }
    }

    fun loadGalleryPhotoShares(photoId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.listGalleryPhotoShares(config, session.accessToken, photoId)) {
                is ApiResult.Success -> {
                    val shares = result.data.map {
                        GalleryPhotoShare(it.friendUserId, it.displayName, it.revokedAt)
                    }
                    _uiState.update {
                        it.copy(galleryPhotoSharesById = it.galleryPhotoSharesById + (photoId to shares))
                    }
                }
                is ApiResult.Error -> showInfoDialog("Доступ к фотографии", result.message)
            }
        }
    }

    fun shareGalleryPhotoWithFriend(photoId: String, friendUserId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.shareGalleryPhotoWithFriend(config, session.accessToken, photoId, friendUserId)) {
                is ApiResult.Success -> loadGalleryPhotoShares(photoId)
                is ApiResult.Error -> showInfoDialog("Не удалось открыть доступ", result.message)
            }
        }
    }

    fun revokeGalleryPhotoShare(photoId: String, friendUserId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val result = client.revokeGalleryPhotoShare(config, session.accessToken, photoId, friendUserId)) {
                is ApiResult.Success -> loadGalleryPhotoShares(photoId)
                is ApiResult.Error -> showInfoDialog("Не удалось отозвать доступ", result.message)
            }
        }
    }

    /** album == null — удалить, иначе перенести в альбом. */
    fun changeGalleryItem(item: com.nexo.family.model.GalleryPhoto, album: String?) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.changeGalleryRecord(config, session.accessToken, item.id, item.storagePath, album)) {
                is ApiResult.Success -> refreshFamilyHubData()
                is ApiResult.Error -> showInfoDialog("Галерея", res.message)
            }
        }
    }

    fun uploadGalleryPhoto(uri: Uri, albumName: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingGallery = true) }
            try {
                val resolver = app.contentResolver
                val mime = resolver.getType(uri)
                    ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(uri.toString().substringAfterLast('.'))
                    ?: "image/jpeg"
                var fileName = "family_photo.jpg"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        val queried = cursor.getString(nameIdx)
                        if (!queried.isNullOrBlank()) fileName = queried
                    }
                }
                if (mime.startsWith("video/")) {
                    val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "mp4"
                    fileName = "video.$ext"
                    val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                    if (size > 50L * 1024 * 1024) {
                        showInfoDialog("Галерея", "Видео больше 50 МБ. Выберите ролик покороче.")
                        return@launch
                    }
                }
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (rawBytes == null || rawBytes.isEmpty()) {
                    showInfoDialog("Галерея", "Не удалось прочитать выбранный файл.")
                    return@launch
                }
                val shrunk = if (mime.startsWith("image/")) com.nexo.family.data.ImageCompressor.shrink(rawBytes, mime) else null
                val bytes = shrunk ?: rawBytes
                val uploadMime = if (shrunk != null) "image/jpeg" else mime
                if (shrunk != null && !fileName.endsWith(".jpg", true) && !fileName.endsWith(".jpeg", true)) {
                    fileName = fileName.substringBeforeLast('.') + ".jpg"
                }
                when (val up = client.uploadGalleryPhotoBytes(config, session.accessToken, famId, fileName, uploadMime, bytes)) {
                    is ApiResult.Success -> {
                        val path = up.data
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.galleryCache, mapOf(path to bytes), GALLERY_CACHE_LIMIT_BYTES)
                            st.copy(galleryCache = newCache)
                        }
                        when (val rec = client.insertGalleryPhotoRecord(config, session.accessToken, famId, session.userId, albumName, path, _uiState.value.currentUserDisplayName)) {
                            is ApiResult.Success -> refreshFamilyHubData()
                            is ApiResult.Error -> showInfoDialog("Галерея", rec.message)
                        }
                    }
                    is ApiResult.Error -> showInfoDialog("Ошибка загрузки фото", up.message)
                }
            } finally {
                _uiState.update { it.copy(isUploadingGallery = false) }
            }
        }
    }

    fun ensureGalleryPhotoLoaded(path: String) {
        if (_uiState.value.galleryCache.containsKey(path)) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        if (!loadingGalleryPaths.add(path)) return
        viewModelScope.launch {
            try {
                when (val res = client.downloadGalleryPhotoBytes(config, session.accessToken, path)) {
                    is ApiResult.Success -> {
                        galleryPhotoLoadErrorShown = false
                        _uiState.update { st ->
                            val newCache = boundedByteCache(st.galleryCache, mapOf(path to res.data), GALLERY_CACHE_LIMIT_BYTES)
                            st.copy(galleryCache = newCache)
                        }
                    }
                    is ApiResult.Error -> {
                        if (!galleryPhotoLoadErrorShown) {
                            galleryPhotoLoadErrorShown = true
                            showInfoDialog("Не удалось загрузить фото галереи", res.message)
                        }
                    }
                }
            } finally {
                loadingGalleryPaths.remove(path)
            }
        }
    }

    fun sendAiPreviewPrompt(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val stateSnapshot = _uiState.value
        val userMsg = AiChatItem("u_${System.currentTimeMillis()}", text, true, "Сейчас")
        _uiState.update { it.copy(aiMessages = (it.aiMessages + userMsg).takeLast(100), isAiThinking = true) }

        val config = storage.getServerConfig()
        val session = storage.getSession()

        val ctxJson = JSONObject().apply {
            val evArr = JSONArray()
            stateSnapshot.events.take(5).forEach { e ->
                evArr.put(JSONObject().put("title", e.title).put("dateLabel", e.dateLabel).put("timeLabel", e.timeLabel))
            }
            put("events", evArr)

            val shArr = JSONArray()
            stateSnapshot.shoppingList.take(15).forEach { s ->
                shArr.put(JSONObject().put("title", s.title).put("isBought", s.isBought))
            }
            put("shopping", shArr)

            val tkArr = JSONArray()
            stateSnapshot.tasks.take(10).forEach { t ->
                tkArr.put(JSONObject().put("title", t.title).put("assignee", t.assignee).put("isDone", t.isDone))
            }
            put("tasks", tkArr)
        }

        viewModelScope.launch {
            val replyText = if (config.isConfigured && session != null) {
                when (val res = client.askNexoAi(config, session.accessToken, text, ctxJson)) {
                    is ApiResult.Success -> res.data
                    is ApiResult.Error -> buildLocalAiFallback(text, stateSnapshot)
                }
            } else {
                buildLocalAiFallback(text, stateSnapshot)
            }

            val botMsg = AiChatItem(
                "a_${System.currentTimeMillis() + 1}",
                replyText,
                false,
                "Сейчас"
            )
            _uiState.update { it.copy(aiMessages = (it.aiMessages + botMsg).takeLast(100), isAiThinking = false) }
        }
    }

    private fun buildLocalAiFallback(prompt: String, state: NexoUiState): String {
        val q = prompt.lowercase()
        return when {
            q.contains("покуп") || q.contains("продукт") || q.contains("ужин") -> {
                val openShop = state.shoppingList.filter { !it.isBought }.map { it.title }
                if (openShop.isNotEmpty()) {
                    "Сейчас в вашем списке покупок: ${openShop.joinToString(", ")}. Для ужина могу предложить добавить хлеб, овощи, напитки и десерт."
                } else {
                    "Список покупок сейчас пуст. Для семейного ужина отлично подойдут: мясо или рыба, свежие овощи, гарнир, хлеб и фрукты."
                }
            }
            q.contains("задач") || q.contains("план") || q.contains("поездк") -> {
                val openTasks = state.tasks.filter { !it.isDone }.map { it.title }
                val evs = state.events.take(3).map { "${it.title} (${it.dateLabel}, ${it.timeLabel})" }
                buildString {
                    if (evs.isNotEmpty()) append("Ближайшие события: ${evs.joinToString("; ")}. ")
                    if (openTasks.isNotEmpty()) append("Открытые задачи: ${openTasks.joinToString("; ")}.")
                    if (isEmpty()) append("Напишите, какое событие или поездку планируем — разберём по шагам.")
                }
            }
            else -> "Я готов помочь с семейными списками покупок, задачами и планированием встреч. Задайте вопрос или выберите быстрый сценарий выше."
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        storage.setBiometricEnabled(enabled)
        _uiState.update { it.copy(biometricEnabled = enabled) }
    }

    fun togglePin(enabled: Boolean) {
        if (enabled) {
            _uiState.update { it.copy(showSetPinDialog = true) }
        } else {
            storage.clearPin()
            _uiState.update { it.copy(pinEnabled = false) }
        }
    }

    fun saveNewPin(pin: String) {
        if (pin.length == 4 && pin.all { it.isDigit() }) {
            storage.savePin(pin)
            _uiState.update { it.copy(pinEnabled = true, showSetPinDialog = false) }
        }
    }

    fun dismissSetPinDialog() {
        _uiState.update { it.copy(showSetPinDialog = false) }
    }

    fun verifyPin(pin: String): Boolean = storage.verifyPin(pin)

    fun unlockApp() {
        _uiState.update { it.copy(isAppLocked = false) }
    }


    fun startCall(chatId: String, chatTitle: String, isVideo: Boolean) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val famId = _uiState.value.familyId ?: return
        val callType = if (isVideo) "video" else "audio"
        val starter = _uiState.value.currentUserDisplayName
        val roomHash = CryptoHelper.sha256Hex(chatId).take(14)
        val roomCode = "nexo-family-$roomHash"

        viewModelScope.launch {
            // Check if there's already an active call in this chat
            val existing = when (val res = client.fetchActiveCalls(config, session.accessToken, famId)) {
                is ApiResult.Success -> res.data.firstOrNull { it.chatId == chatId && callAgeSeconds(it.createdAt) < 4 * 3600 }
                is ApiResult.Error -> null
            }
            // Зависшую старую сессию (приложение было закрыто во время звонка) закрываем, чтобы не звонить «призраком»
            if (existing == null) {
                (client.fetchActiveCalls(config, session.accessToken, famId) as? ApiResult.Success)?.data
                    ?.filter { it.chatId == chatId }
                    ?.forEach { client.endCallSession(config, session.accessToken, it.id) }
            }
            if (existing != null && existing.callType == callType) {
                _uiState.update {
                    it.copy(
                        activeCall = ActiveCallSession(
                            id = existing.id,
                            chatId = existing.chatId,
                            chatTitle = chatTitle,
                            starterName = existing.starterName,
                            callType = existing.callType,
                            roomCode = existing.roomCode
                        ),
                        incomingCall = null
                    )
                }
                return@launch
            }
            // Не переиспользуем оставшуюся активной сессию другого типа (например,
            // старый аудиозвонок при нажатии кнопки видеозвонка).
            if (existing != null && existing.callType != callType) {
                client.endCallSession(config, session.accessToken, existing.id)
            }

            when (val res = client.startCallSession(config, session.accessToken, chatId, famId, session.userId, starter, callType, roomCode)) {
                is ApiResult.Success -> {
                    val created = res.data
                    notifiedCallIds.add(created.id)
                    _uiState.update {
                        it.copy(
                            activeCall = ActiveCallSession(
                                id = created.id,
                                chatId = chatId,
                                chatTitle = chatTitle,
                                starterName = starter,
                                callType = callType,
                                roomCode = created.roomCode
                            ),
                            incomingCall = null
                        )
                    }
                    val callNote = if (isVideo) "📹 Начат видеозвонок" else "📞 Начат аудиозвонок"
                    val encNote = CryptoHelper.encryptText(encryptionKeyForChat(chatId), callNote)
                    client.sendChatMessage(config, session.accessToken, chatId, session.userId, encNote, "text")
                }
                is ApiResult.Error -> showInfoDialog("Звонок", res.message)
            }
        }
    }

    fun joinIncomingCall() {
        val incoming = _uiState.value.incomingCall ?: return
        notificationHelper.cancelCallNotification()
        handledCallIds.add(incoming.id)
        _uiState.update { it.copy(activeCall = incoming, incomingCall = null) }
    }

    fun dismissIncomingCall() {
        notificationHelper.cancelCallNotification()
        _uiState.value.incomingCall?.let { handledCallIds.add(it.id) }
        _uiState.update { it.copy(incomingCall = null) }
    }

    fun endActiveCall() {
        val current = _uiState.value.activeCall ?: return
        handledCallIds.add(current.id)
        _uiState.update { it.copy(activeCall = null) }
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            // Любой участник может завершить общую сессию. Иначе после выхода
            // принимающего звонок на сервере оставалась активная «призрачная» сессия.
            client.endCallSession(config, session.accessToken, current.id)
        }
    }

    private fun callAgeSeconds(createdAt: String): Long {
        if (createdAt.isBlank()) return 0L
        return try {
            val t = java.time.OffsetDateTime.parse(createdAt).toInstant()
            java.time.Duration.between(t, java.time.Instant.now()).seconds
        } catch (_: Exception) {
            0L
        }
    }

    private suspend fun checkActiveCallsSuspend(config: ServerConfig, session: StoredSession) {
        val famId = _uiState.value.familyId ?: return
        if (_uiState.value.activeCall != null) return
        when (val res = client.fetchActiveCalls(config, session.accessToken, famId)) {
            is ApiResult.Success -> {
                val incomingRemote = res.data.firstOrNull {
                    it.startedBy != session.userId &&
                        it.id !in handledCallIds &&
                        callAgeSeconds(it.createdAt) < 120
                }
                if (incomingRemote != null) {
                    val chatTitle = _uiState.value.chats.firstOrNull { it.id == incomingRemote.chatId }?.title ?: "Семейный чат"
                    val sessionModel = ActiveCallSession(
                        id = incomingRemote.id,
                        chatId = incomingRemote.chatId,
                        chatTitle = chatTitle,
                        starterName = incomingRemote.starterName,
                        callType = incomingRemote.callType,
                        roomCode = incomingRemote.roomCode
                    )
                    _uiState.update { it.copy(incomingCall = sessionModel) }
                    if (com.nexo.family.data.NotificationHelper.autoAcceptCall) {
                        // Нажали «Принять» в уведомлении
                        com.nexo.family.data.NotificationHelper.autoAcceptCall = false
                        notifiedCallIds.add(incomingRemote.id)
                        joinIncomingCall()
                    } else if (!com.nexo.family.data.NotificationHelper.appInForeground && notifiedCallIds.add(incomingRemote.id)) {
                        val label = if (incomingRemote.callType == "video") "Входящий видеозвонок" else "Входящий аудиозвонок"
                        notificationHelper.showIncomingCallNotification(
                            title = "$label • $chatTitle",
                            body = "${incomingRemote.starterName} зовёт вас в звонок"
                        )
                    }
                } else {
                    _uiState.update { it.copy(incomingCall = null) }
                }
            }
            is ApiResult.Error -> Unit
        }
    }


    fun editMessage(chatId: String, messageId: String, newPlainText: String) {
        val clean = newPlainText.trim()
        if (clean.isEmpty()) return
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        val old = _uiState.value.messagesByChat[chatId]?.firstOrNull { it.id == messageId }
        val keepReply = old?.replyToId?.let {
            com.nexo.family.data.MessagePayload.Reply(it, old.replyName.orEmpty(), old.replyText.orEmpty())
        }
        val enc = CryptoHelper.encryptText(
            encryptionKeyForChat(chatId),
            com.nexo.family.data.MessagePayload.wrap(clean, keepReply)
        )
        viewModelScope.launch {
            when (val res = client.editChatMessage(config, session.accessToken, messageId, enc)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val updated = state.messagesByChat[chatId].orEmpty().map { message ->
                            if (message.id == messageId) message.copy(text = clean, isEdited = true) else message
                        }
                        state.copy(messagesByChat = state.messagesByChat.toMutableMap().apply {
                            put(chatId, updated)
                        })
                    }
                    loadMessagesOnce(config, session, chatId)
                    refreshChatsOnlySuspend(config, session)
                }
                is ApiResult.Error -> showInfoDialog("Редактирование", res.message)
            }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        val config = storage.getServerConfig()
        val session = storage.getSession() ?: return
        viewModelScope.launch {
            when (val res = client.deleteChatMessage(config, session.accessToken, messageId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        val remaining = state.messagesByChat[chatId].orEmpty().filterNot { it.id == messageId }
                        state.copy(messagesByChat = state.messagesByChat.toMutableMap().apply {
                            put(chatId, remaining)
                        })
                    }
                    loadMessagesOnce(config, session, chatId)
                    refreshChatsOnlySuspend(config, session)
                }
                is ApiResult.Error -> showInfoDialog("Удаление", res.message)
            }
        }
    }

    fun checkReleaseUpdateOnce(manual: Boolean = false) {
        if (!manual && checkedReleaseOnce) return
        checkedReleaseOnce = true
        val repoSlug = com.nexo.family.BuildConfig.GITHUB_REPO
        viewModelScope.launch {
            val latest = client.checkLatestGitHubRelease(repoSlug)
            if (latest != null) {
                val (tag, url) = latest
                val normalizedTag = tag.removePrefix("v")
                if (normalizedTag != "1.0.0" && tag.isNotBlank()) {
                    _uiState.update { it.copy(updateNoticeTag = tag, updateNoticeUrl = url) }
                    return@launch
                }
            }
            if (manual) {
                showInfoDialog("Обновления Круга", "Установлена актуальная релизная версия v1.0.0.")
            }
        }
    }

    fun dismissUpdateNotice() {
        _uiState.update { it.copy(updateNoticeTag = null, updateNoticeUrl = null) }
    }

    fun toggleLocationSharing(enabled: Boolean) {
        _uiState.update { it.copy(locationSharingEnabled = enabled) }
    }

    fun showInfoDialog(title: String, body: String) {
        _uiState.update { it.copy(infoDialogTitle = title, infoDialogBody = body) }
    }

    fun dismissInfoDialog() {
        _uiState.update { it.copy(infoDialogTitle = null, infoDialogBody = null) }
    }

    private fun createBaseState(): NexoUiState {
        return NexoUiState(
            events = listOf(
                FamilyEvent("e1", "Семейный ужин", "Воскресенье, 29 ноя", "15:00", "Дом родителей", "Семья", 1, true)
            ),
            shoppingList = listOf(
                ShoppingItem("s1", "Молоко и творог", "Молочное", false),
                ShoppingItem("s2", "Фрукты к ужину", "Фрукты", false)
            ),
            tasks = listOf(
                FamilyTask("t1", "Пригласить участников семьи", "Владелец", "Сегодня", false)
            ),
            albums = listOf(
                GalleryAlbum("g1", "Семейные встречи", 0, "2026", "Вся семья", true, false)
            ),
            aiTools = listOf(
                AiTool("ai1", "Сводка переписки", "Кратко о главном за день", "Сделай краткую сводку обсуждения"),
                AiTool("ai2", "Список покупок", "Собрать и сгруппировать", "Составь список продуктов для семейного ужина"),
                AiTool("ai3", "Планировщик", "Поездки и праздники", "Помоги спланировать семейную поездку")
            ),
            aiMessages = listOf(
                AiChatItem(
                    "ai_welcome",
                    "Привет! Я помощник Круга — помогу вашей семье. Помогу собрать список покупок, сверить задачи и спланировать встречу.",
                    false,
                    "Сегодня"
                )
            )
        )
    }
}
