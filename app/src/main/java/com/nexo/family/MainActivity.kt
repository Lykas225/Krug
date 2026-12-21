package com.nexo.family

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexo.family.model.AppGate
import com.nexo.family.model.NexoTab
import com.nexo.family.ui.components.NexoBottomBar
import com.nexo.family.ui.components.NexoTopBar
import com.nexo.family.ui.screens.*
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.ui.theme.NexoTheme
import com.nexo.family.viewmodel.NexoViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    var recoveryUri by androidx.compose.runtime.mutableStateOf<Uri?>(null)
        private set
    override fun onStart() {
        super.onStart()
        com.nexo.family.data.NotificationHelper.appInForeground = true
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.nexo.family.data.DeviceRegistry.register(applicationContext)
        }
    }

    override fun onResume() {
        super.onResume()
        // Jitsi may leave its window/system-bar styling active when the call screen closes.
        // Reapply the saved chat palette and the main app's transparent edge-to-edge bars.
        com.nexo.family.ui.theme.ThemeManager.init(applicationContext)
        window.setBackgroundDrawable(ColorDrawable(NexoColors.DeepNavy.toArgb()))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = NexoColors.IsLight
            isAppearanceLightNavigationBars = NexoColors.IsLight
        }
    }

    override fun onStop() {
        com.nexo.family.data.NotificationHelper.appInForeground = false
        hideOverLockscreen()
        super.onStop()
    }

    private fun handleCallIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(com.nexo.family.data.NotificationHelper.EXTRA_INCOMING_CALL, false) == true) {
            if (intent.getBooleanExtra(com.nexo.family.data.NotificationHelper.EXTRA_ACCEPT_CALL, false)) {
                com.nexo.family.data.NotificationHelper.autoAcceptCall = true
            }
            // Показать экран входящего звонка поверх экрана блокировки и включить экран
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }
    }

    private fun hideOverLockscreen() {
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        } else {
            @Suppress("DEPRECATION")
            window.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recoveryUri = intent.data
        handleCallIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleCallIntent(intent)
        recoveryUri = intent.data
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NexoTheme {
                com.nexo.family.ui.screens.SimpleModeProvider {
                    NexoFamilyApp(activity = this)
                }
            }
        }
    }

    fun showBiometricPrompt(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            onError("Биометрия недоступна на этом устройстве")
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Вход в Круг")
            .setSubtitle("Подтвердите личность для доступа к семейным чатам")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }
}

@Composable
fun NexoFamilyApp(activity: MainActivity, vm: NexoViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    LaunchedEffect(activity.recoveryUri) { val fragment = activity.recoveryUri?.fragment.orEmpty(); val token = fragment.split('&').firstOrNull { it.startsWith("access_token=") }?.substringAfter('='); val type = fragment.split('&').firstOrNull { it.startsWith("type=") }?.substringAfter('='); if (!token.isNullOrBlank() && type == "recovery") vm.setPasswordRecoveryToken(Uri.decode(token)) }
    val context = LocalContext.current
    var otaUpdate by remember { mutableStateOf<OtaUpdateInfo?>(null) }
    var otaBusy by remember { mutableStateOf(false) }
    var otaError by remember { mutableStateOf<String?>(null) }
    val otaScope = rememberCoroutineScope()
    var pendingGame by remember { mutableStateOf<String?>(null) }
    var pendingGameSessionId by remember { mutableStateOf<String?>(null) }
    var showFriendsHub by remember { mutableStateOf(false) }

    LaunchedEffect(state.currentTab) {
        if (state.currentTab != NexoTab.FAMILY) showFriendsHub = false
    }

    LaunchedEffect(Unit) {
        otaUpdate = OtaUpdater.check(context)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(state.gate) {
        if (state.gate == AppGate.MAIN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoColors.DeepNavy)
    ) {
        if (otaUpdate != null) {
            AlertDialog(
                onDismissRequest = { if (!otaBusy) otaUpdate = null },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = { Text("Доступно обновление Круга ${otaUpdate!!.tag}", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(otaUpdate!!.notes.take(1200), color = NexoColors.TextSecondary)
                        if (otaBusy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NexoColors.Turquoise)
                            Text("Загрузка обновления…", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        }
                        otaError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !otaBusy,
                        onClick = {
                            otaScope.launch {
                                otaBusy = true
                                otaError = null
                                val apk = OtaUpdater.download(context, otaUpdate!!)
                                otaBusy = false
                                if (apk == null) {
                                    otaError = "Не удалось скачать APK. Проверьте интернет и повторите попытку."
                                } else {
                                    try {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
                                            otaError = "Разрешите установку неизвестных приложений для Круга, затем нажмите «Установить» ещё раз."
                                            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
                                        } else {
                                            OtaUpdater.install(activity, apk)
                                        }
                                    } catch (_: Exception) {
                                        otaError = "Не удалось открыть установщик Android. Попробуйте установить APK вручную."
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
                    ) { Text(if (otaBusy) "Загрузка…" else "Скачать и установить", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { otaUpdate = null }, enabled = !otaBusy) {
                        Text("Позже", color = NexoColors.TextSecondary)
                    }
                }
            )
        }
        if (state.isAppLocked && (state.pinEnabled || state.biometricEnabled)) {
            LockScreen(
                pinEnabled = state.pinEnabled,
                biometricEnabled = state.biometricEnabled,
                onVerifyPin = { vm.verifyPin(it) },
                onUnlockSuccess = { vm.unlockApp() },
                onTriggerBiometric = {
                    activity.showBiometricPrompt(
                        onSuccess = { vm.unlockApp() },
                        onError = { }
                    )
                }
            )
            return@Box
        }

        if (state.activeCall != null) {
            CallScreen(
                call = state.activeCall!!,
                displayName = state.currentUserDisplayName,
                onEndCall = { vm.endActiveCall() }
            )
            return@Box
        }

        when (state.gate) {
            AppGate.CHECKING_SESSION -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = NexoColors.Turquoise)
                    Spacer(Modifier.height(14.dp))
                    Text("Проверка сессии Круга…", color = NexoColors.TextSecondary, fontSize = 14.sp)
                }
            }

            AppGate.SERVER_ERROR -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Не удалось подключиться к семейным данным",
                        color = NexoColors.TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        state.authError ?: "Проверьте интернет-соединение и повторите попытку.",
                        color = NexoColors.TextSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { vm.refreshFamilyFromServer() },
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoColors.Turquoise,
                            contentColor = NexoColors.OnAccent
                        )
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NexoColors.OnAccent
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isLoading) "Повторное подключение…" else "Повторить")
                    }
                    TextButton(onClick = { vm.signOut() }, enabled = !state.isLoading) {
                        Text("Выйти из аккаунта", color = NexoColors.TextSecondary)
                    }
                }
            }

            AppGate.AUTH -> {
                AuthScreen(
                    supabaseUrl = state.supabaseUrl,
                    supabaseAnonKey = state.supabaseAnonKey,
                    isServerConfigured = state.isServerConfigured,
                    isLoading = state.isLoading,
                    errorMessage = state.authError,
                    noticeMessage = state.authNotice,
                    onSaveServerConfig = { url, key -> vm.saveServerConfig(url, key) },
                    onSignIn = { email, pass -> vm.signIn(email, pass) },
                    onSignUp = { email, pass -> vm.signUp(email, pass) },
                    onRequestPasswordReset = { email -> vm.requestPasswordReset(email) },
                    recoveryToken = state.passwordRecoveryToken,
                    onCompletePasswordRecovery = { pass -> vm.completePasswordRecovery(pass) }
                )
            }

            AppGate.CREATE_FAMILY -> {
                CreateFamilyScreen(
                    userEmail = state.currentUserEmail,
                    isLoading = state.isLoading,
                    errorMessage = state.authError,
                    onCreateFamily = { displayName, familyName -> vm.createFamily(displayName, familyName) },
                    onRedeemInvite = { code, name -> vm.redeemInvite(code, name) },
                    onRefreshCheck = { vm.refreshFamilyFromServer() },
                    onSignOut = { vm.signOut() }
                )
            }

            AppGate.MAIN -> {
                // Системная кнопка «Назад»: чат → список, профиль и вкладки → «Чаты»
                androidx.activity.compose.BackHandler(enabled = state.selectedChatId != null) { vm.closeChat() }
                androidx.activity.compose.BackHandler(enabled = state.selectedChatId == null && state.showProfile) { vm.closeProfile() }
                androidx.activity.compose.BackHandler(
                    enabled = state.selectedChatId == null && !state.showProfile && state.currentTab != NexoTab.CHATS
                ) { vm.selectTab(NexoTab.CHATS) }
                val activeChat = state.selectedChatId?.let { id ->
                    state.chats.firstOrNull { it.id == id }
                }

                when {
                    activeChat != null -> {
androidx.compose.runtime.CompositionLocalProvider(
 com.nexo.family.ui.screens.LocalMediaLoader provides { path -> vm.ensureMediaLoaded(path) }
) {
com.nexo.family.ui.screens.MediaEditHost(onSave = { uri, photo -> vm.sendMediaFromUri(activeChat.id, uri, isPhoto = photo) }) {
com.nexo.family.ui.screens.ChatTextProvider {
                        ChatDetailScreen(
                            chat = activeChat,
                            messages = state.messagesByChat[activeChat.id].orEmpty(),
                            mediaCache = state.mediaCache,
                            playingVoiceId = state.playingVoiceId,
                            voicePlaybackSpeed = state.voicePlaybackSpeed,
                            isUploadingMedia = state.isUploadingMedia,
                            voiceHelper = vm.voiceHelper,
                            onBack = { vm.closeChat() },
                            onSendMessage = { text, reply -> vm.sendMessage(activeChat.id, text, reply) },
                            onSendPhoto = { uri -> vm.sendMediaFromUri(activeChat.id, uri, isPhoto = true) },
                            onSendFile = { uri -> vm.sendMediaFromUri(activeChat.id, uri, isPhoto = false) },
                            onSendGif = { bytes -> vm.sendGifBytes(activeChat.id, bytes) },
                            onSendVoice = { bytes, dur -> vm.sendVoiceBytes(activeChat.id, bytes, dur) },
                            onSendCircle = { uri -> vm.sendMediaFromUri(activeChat.id, uri, isPhoto = false) },
                            onToggleVoicePlay = { msg -> vm.toggleVoicePlayback(msg) },
                            onCycleVoiceSpeed = { vm.cycleVoiceSpeed() },
                            onOpenFile = { msg -> vm.openFileAttachment(msg) },
                            onEditMessage = { id, newTxt -> vm.editMessage(activeChat.id, id, newTxt) },
                            onDeleteMessage = { id -> vm.deleteMessage(activeChat.id, id) },
                            onRetryMessage = { id -> vm.retryMessage(activeChat.id, id) },
                            hasOlderMessages = state.hasOlderMessagesByChat[activeChat.id] == true,
                            isLoadingOlderMessages = activeChat.id in state.loadingOlderChatIds,
                            onLoadOlderMessages = { vm.loadOlderMessages(activeChat.id) },
                            onCallClick = { vm.startCall(activeChat.id, activeChat.title, isVideo = false) },
                            onVideoCallClick = { vm.startCall(activeChat.id, activeChat.title, isVideo = true) },
                            chats = state.chats,
                            members = state.members,
                            onForward = { targetId, list -> vm.forwardMessages(targetId, list) },
                            onToggleReaction = { id, emoji -> vm.toggleReaction(activeChat.id, id, emoji) },
                            onTogglePin = { id -> vm.togglePin(activeChat.id, id) },
                            onRenameChat = { chatId, title -> vm.renameFamilyChat(chatId, title) },
                            onSetChatAvatar = { chatId, uri -> vm.setFamilyChatAvatar(chatId, uri) },
                            onSaveChatBubbleColor = { chatId, color -> vm.saveChatBubbleColor(chatId, color) },
                            onOpenGame = { title ->
                                pendingGame = title
                                pendingGameSessionId = null
                                vm.selectTab(NexoTab.GAMES)
                            },
                            onOpenOnlineGame = { title, sessionId ->
                                pendingGame = title
                                pendingGameSessionId = sessionId
                                vm.selectTab(NexoTab.GAMES)
                            },
                            onCreateGameInvite = { gameType ->
                                vm.createOnlineGameInvite(activeChat.id, gameType)
                            },
                            onlineGameError = state.onlineGameError
                        )
}
}
}
                    }

                    state.showProfile -> {
                        ProfileScreen(
                            displayName = state.currentUserDisplayName,
                            email = state.currentUserEmail,
                            role = state.currentUserRole,
                            biometricEnabled = state.biometricEnabled,
                            pinEnabled = state.pinEnabled,
                            onBack = { vm.closeProfile() },
                            onToggleBiometric = { vm.toggleBiometric(it) },
                            onTogglePin = { vm.togglePin(it) },
                            onRefreshServer = { vm.refreshFamilyFromServer() },
                            onSignOut = { vm.signOut() },
                            onCheckUpdate = { vm.checkReleaseUpdateOnce(manual = true) },
                            onOpenNotificationSettings = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                )
                            },
                            onActionInfo = { title, body -> vm.showInfoDialog(title, body) }
                        )
                    }

                    else -> {
                        Scaffold(
                            containerColor = NexoColors.DeepNavy,
                            topBar = {
                                NexoTopBar(
                                    familyName = state.familyName,
                                    userDisplayName = state.currentUserDisplayName,
                                    onlineCount = state.onlineCount,
                                    unreadNotifications = state.unreadNotificationsCount,
                                    onNotificationsClick = {
                                        vm.showInfoDialog(
                                            "Уведомления Круга",
                                            "Системные уведомления о новых сообщениях активны. Разрешите уведомления в настройках Android, если не видите их в шторке."
                                        )
                                    },
                                    onProfileClick = { vm.openProfile() },
                                    onNewChat = { vm.selectTab(NexoTab.FAMILY) }
                                )
                            },
                            bottomBar = {
                                NexoBottomBar(
                                    currentTab = state.currentTab,
                                    onTabSelected = { vm.selectTab(it) }
                                )
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                AnimatedContent(
                                    targetState = state.currentTab,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(160))
                                    },
                                    label = "NexoTabTransition"
                                ) { tab ->
                                    when (tab) {
                                        NexoTab.CHATS -> ChatsScreen(
                                            chats = state.chats,
                                            searchQuery = state.searchQuery,
                                            onSearchChange = { vm.updateSearchQuery(it) },
                                            onChatClick = { vm.openChat(it) },
                                            onRefresh = { vm.refreshChats() },
                                            onOpenFavorites = { vm.selectTab(NexoTab.FAVORITES) },
                                            onNewChat = { vm.selectTab(NexoTab.FAMILY) }
                                        )

                                        NexoTab.FAVORITES -> FavoritesHubScreen()

                                        NexoTab.GAMES -> GamesScreen(
                                            initialGame = pendingGame,
                                            initialGameSessionId = pendingGameSessionId,
                                            onlineGameSession = state.onlineGameSession,
                                            onlineBattleshipFleet = state.onlineBattleshipFleet,
                                            isOnlineGameLoading = state.isOnlineGameLoading,
                                            onlineGameError = state.onlineGameError,
                                            recentOnlineGames = state.recentOnlineGames,
                                            isRecentOnlineGamesLoading = state.isRecentOnlineGamesLoading,
                                            recentOnlineGamesError = state.recentOnlineGamesError,
                                            currentUserId = state.currentUserId,
                                            onLoadRecentGames = { vm.loadRecentOnlineGames() },
                                            onInitialGameConsumed = { pendingGame = null },
                                            onInitialGameSessionConsumed = { pendingGameSessionId = null },
                                            onOpenOnlineSession = { vm.openOnlineGameSession(it) },
                                            onSubmitOnlineMove = { id, move, newState, nextTurn, winner, draw ->
                                                vm.submitOnlineGameMove(id, move, newState, nextTurn, winner, draw)
                                            },
                                            onCloseOnlineGame = { vm.closeOnlineGameSession() },
                                            onCancelOnlineInvite = { vm.cancelOnlineGameInvite(it) },
                                            onSubmitBattleshipShot = { id, cell -> vm.submitOnlineBattleshipShot(id, cell) },
                                            onRematch = { chatId, gameType -> vm.createOnlineGameInvite(chatId, gameType) },
                                            familyId = state.familyId,
                                            familyMembers = state.members,
                                            familyWordGameRooms = state.familyWordGameRooms,
                                            activeFamilyWordGameRoom = state.activeFamilyWordGameRoom,
                                            isFamilyWordGamesLoading = state.isFamilyWordGamesLoading,
                                            familyWordGamesError = state.familyWordGamesError,
                                            onLoadFamilyWordGames = { vm.loadFamilyWordGames(force = true) },
                                            onCreateFamilyWordGame = { vm.createFamilyWordGame(it) },
                                            onOpenFamilyWordGameRoom = { vm.openFamilyWordGameRoom(it) },
                                            onJoinFamilyWordGame = { vm.joinFamilyWordGame(it) },
                                            onRefreshFamilyWordGameRoom = { vm.refreshFamilyWordGameRoom(it) },
                                            onSubmitFamilyWordGameAnswer = { id, entry, answer -> vm.submitFamilyWordGameAnswer(id, entry, answer) },
                                            onSubmitFamilyWordChainWord = { id, word -> vm.submitFamilyWordChainWord(id, word) },
                                            onCloseFamilyWordGameRoom = { vm.closeFamilyWordGameRoom() }
                                        )

                                        NexoTab.SETTINGS -> ProfileScreen(
                                            displayName = state.currentUserDisplayName,
                                            email = state.currentUserEmail,
                                            role = state.currentUserRole,
                                            biometricEnabled = state.biometricEnabled,
                                            pinEnabled = state.pinEnabled,
                                            onBack = { vm.selectTab(NexoTab.CHATS) },
                                            onToggleBiometric = { vm.toggleBiometric(it) },
                                            onTogglePin = { vm.togglePin(it) },
                                            onRefreshServer = { vm.refreshFamilyFromServer() },
                                            onSignOut = { vm.signOut() },
                                            onCheckUpdate = { vm.checkReleaseUpdateOnce(manual = true) },
                                            onOpenNotificationSettings = {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                )
                                            },
                                            onActionInfo = { title, body -> vm.showInfoDialog(title, body) }
                                        )

                                        NexoTab.MEDIA -> GalleryScreen(
                                            photos = state.galleryPhotos,
                                            galleryCache = state.galleryCache,
                                            isUploading = state.isUploadingGallery,
                                            onUploadPhoto = { uri, album -> vm.uploadGalleryPhoto(uri, album) },
                                            onLoadVideo = { path -> vm.ensureGalleryPhotoLoaded(path) },
                                            onDelete = { item -> vm.changeGalleryItem(item, null) },
                                            onMove = { item, album -> vm.changeGalleryItem(item, album) },
                                            onRefresh = { vm.refreshFamilyHubData() },
                                            friends = state.friends,
                                            sharesByPhotoId = state.galleryPhotoSharesById,
                                            onLoadPhotoShares = { vm.loadGalleryPhotoShares(it) },
                                            onShareWithFriend = { photoId, friendId -> vm.shareGalleryPhotoWithFriend(photoId, friendId) },
                                            onRevokePhotoShare = { photoId, friendId -> vm.revokeGalleryPhotoShare(photoId, friendId) }
                                        )

                                        NexoTab.FAMILY -> if (showFriendsHub) {
                                            FriendsScreen(
                                                friends = state.friends,
                                                requests = state.friendRequests,
                                                isLoading = state.isLoading,
                                                infoMessage = state.friendRequestInfo,
                                                onBack = { showFriendsHub = false },
                                                onSendRequest = { vm.requestFriendByEmail(it) },
                                                onRespond = { id, accept -> vm.respondToFriendRequest(id, accept) },
                                                onRemoveFriend = { vm.removeFriend(it) },
                                                onStartChat = { id, name ->
                                                    showFriendsHub = false
                                                    vm.startDirectChat(id, name)
                                                },
                                                onRefresh = { vm.refreshFriends() }
                                            )
                                        } else FamilyScreen(
                                            familyName = state.familyName,
                                            currentUserRole = state.currentUserRole,
                                            members = state.members,
                                            invites = state.invites,
                                            memberLimit = state.memberLimit,
                                            freeSlots = state.freeSlots,
                                            canManageInvites = state.canManageInvites,
                                            showInviteDialog = state.showInviteDialog,
                                            lastGeneratedInviteCode = state.lastGeneratedInviteCode,
                                            isLoading = state.isLoading,
                                            onOpenInviteDialog = { vm.openInviteDialog() },
                                            onCloseInviteDialog = { vm.closeInviteDialog() },
                                            onGenerateInvite = { vm.generateOneTimeInvite(24) },
                                            onRevokeInvite = { vm.revokeInvite(it) },
                                            onToggleAdminRole = { vm.toggleMemberAdminRole(it) },
                                            onRemoveMember = { vm.removeFamilyMember(it) },
                                            onStartDirectChat = { vm.startDirectChat(it) },
                                            onRefresh = { vm.refreshFamilyFromServer() },
                                            onOpenEvents = { vm.selectTab(NexoTab.EVENTS) },
                                            onOpenFriends = {
                                                showFriendsHub = true
                                                vm.refreshFriends()
                                            }
                                        )

                                        NexoTab.EVENTS -> EventsScreen(
                                            events = state.events,
                                            shoppingList = state.shoppingList,
                                            tasks = state.tasks,
                                            locationSharingEnabled = state.locationSharingEnabled,
                                            onAddEvent = { t, d, tm, loc -> vm.addEvent(t, d, tm, loc) },
                                            onToggleEventConfirm = { vm.toggleEventConfirmation(it) },
                                            onToggleShopping = { vm.toggleShoppingItem(it) },
                                            onAddShopping = { vm.addShoppingItem(it) },
                                            onDeleteShopping = { vm.deleteShoppingItem(it) },
                                            onAddTask = { t, a, dl -> vm.addTask(t, a, dl) },
                                            onToggleTask = { vm.toggleTask(it) },
                                            onDeleteTask = { vm.deleteTask(it) },
                                            onToggleLocationSharing = { vm.toggleLocationSharing(it) },
                                            onRefresh = { vm.refreshFamilyHubData() }
                                        )

                                        NexoTab.GALLERY -> GalleryScreen(
                                            photos = state.galleryPhotos,
                                            galleryCache = state.galleryCache,
                                            isUploading = state.isUploadingGallery,
                                            onUploadPhoto = { uri, album -> vm.uploadGalleryPhoto(uri, album) },
                                            onLoadVideo = { path -> vm.ensureGalleryPhotoLoaded(path) },
                                            onDelete = { item -> vm.changeGalleryItem(item, null) },
                                            onMove = { item, album -> vm.changeGalleryItem(item, album) },
                                            onRefresh = { vm.refreshFamilyHubData() },
                                            friends = state.friends,
                                            sharesByPhotoId = state.galleryPhotoSharesById,
                                            onLoadPhotoShares = { vm.loadGalleryPhotoShares(it) },
                                            onShareWithFriend = { photoId, friendId -> vm.shareGalleryPhotoWithFriend(photoId, friendId) },
                                            onRevokePhotoShare = { photoId, friendId -> vm.revokeGalleryPhotoShare(photoId, friendId) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val crashContext = androidx.compose.ui.platform.LocalContext.current
        var crashText by remember { mutableStateOf(com.nexo.family.data.CrashReporter.popLast(crashContext)) }
        if (crashText != null) {
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            AlertDialog(
                onDismissRequest = { crashText = null },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = { Text("Приложение закрылось с ошибкой", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
                text = {
                    Column {
                        Text(
                            "Нажмите «Скопировать» и пришлите этот текст разработчику, так ошибку удастся быстро найти.",
                            color = NexoColors.TextSecondary, fontSize = 12.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            crashText ?: "",
                            color = NexoColors.TextPrimary,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            modifier = Modifier
                                .heightIn(max = 260.dp)
                                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(crashText ?: ""))
                        crashText = null
                    }) { Text("Скопировать", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { crashText = null }) { Text("Закрыть", color = NexoColors.TextSecondary) }
                }
            )
        }

        if (state.incomingCall != null && state.activeCall == null) {
            val inc = state.incomingCall!!
            IncomingCallScreen(
                call = inc,
                onAccept = { vm.joinIncomingCall() },
                onDecline = { vm.dismissIncomingCall() }
            )
        }

        if (state.showSetPinDialog) {
            var pinInput by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { vm.dismissSetPinDialog() },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = {
                    Text("Установить PIN-код", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Введите 4 цифры для защиты входа в Круг:", color = NexoColors.TextSecondary, fontSize = 13.sp)
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all { ch -> ch.isDigit() }) pinInput = it },
                            singleLine = true,
                            label = { Text("4-значный PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { vm.saveNewPin(pinInput) },
                        enabled = pinInput.length == 4,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoColors.Turquoise,
                            contentColor = NexoColors.OnAccent
                        )
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { vm.dismissSetPinDialog() }) {
                        Text("Отмена", color = NexoColors.TextSecondary)
                    }
                }
            )
        }

        if (state.updateNoticeTag != null && state.updateNoticeUrl != null) {
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            AlertDialog(
                onDismissRequest = { vm.dismissUpdateNotice() },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = { Text("Доступна новая версия ${state.updateNoticeTag}", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = { Text("Вышла новая версия Круга. Открыть страницу загрузки на GitHub?", color = NexoColors.TextSecondary, fontSize = 14.sp) },
                confirmButton = {
                    Button(
                        onClick = {
                            val u = state.updateNoticeUrl!!
                            vm.dismissUpdateNotice()
                            uriHandler.openUri(u)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoColors.Turquoise,
                            contentColor = NexoColors.OnAccent
                        )
                    ) {
                        Text("Открыть", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { vm.dismissUpdateNotice() }) {
                        Text("Позже", color = NexoColors.TextSecondary)
                    }
                }
            )
        }

        if (state.infoDialogTitle != null && state.infoDialogBody != null) {
            AlertDialog(
                onDismissRequest = { vm.dismissInfoDialog() },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = {
                    Text(
                        text = state.infoDialogTitle!!,
                        color = NexoColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                text = {
                    Text(
                        text = state.infoDialogBody!!,
                        color = NexoColors.TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = { vm.dismissInfoDialog() }) {
                        Text("Понятно", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}
