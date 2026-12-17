package com.nexo.family.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexo.family.CallActivity
import com.nexo.family.model.ActiveCallSession
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import org.jitsi.meet.sdk.JitsiMeetActivity
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetUserInfo
import java.net.URL

/**
 * Экран «Вызываем…» / «Соединяем…» в стиле Telegram. Через секунду открывается окно разговора
 * (CallActivity на базе Jitsi). Когда вы кладёте трубку и возвращаетесь в NEXO Family,
 * звонок завершается автоматически. Запасной вариант: кнопка «Браузер».
 */
@Composable
fun CallScreen(
    call: ActiveCallSession,
    displayName: String,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isVideo = call.callType == "video"
    val name = displayName.ifBlank { "Участник" }
    val isCaller = call.starterName == displayName

    var started by remember(call.id) { mutableStateOf(false) }
    var leftApp by remember(call.id) { mutableStateOf(false) }
    var errorText by remember(call.id) { mutableStateOf<String?>(null) }
    var resumeAfterPermission by remember(call.id) { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val requiredGranted = result.values.all { it }
        if (requiredGranted) {
            resumeAfterPermission = true
        } else {
            errorText = "Для звонка необходимо разрешить доступ к микрофону${if (isVideo) " и камере" else ""}."
        }
    }

    val startCall: () -> Unit = {
        val requiredPermissions = if (isVideo) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            permissionLauncher.launch(missingPermissions.toTypedArray())
        } else try {
            // Качество видео из настроек (Профиль → Оформление и чаты → Видеозвонки)
            val targetHeight = when (ChatPrefs.videoQuality) {
                1 -> 1080
                2 -> 360
                else -> 720
            }
            val heightBundle = Bundle().apply {
                putInt("ideal", targetHeight)
            }
            val videoBundle = Bundle().apply { putBundle("height", heightBundle) }
            val constraintsBundle = Bundle().apply { putBundle("video", videoBundle) }
            val userInfo = JitsiMeetUserInfo(Bundle().apply { putString("displayName", name) })
            val useCustomUi = ChatPrefs.customCallUi
            val builder = JitsiMeetConferenceOptions.Builder()
                .setServerURL(URL("https://meet.ffmuc.net"))
                .setRoom(call.roomCode)
                .setUserInfo(userInfo)
                .setAudioMuted(false)
                .setVideoMuted(!isVideo)
                .setAudioOnly(!isVideo)
                .setConfigOverride("resolution", targetHeight)
                .setConfigOverride("constraints", constraintsBundle)
                // Не зеркалим локальное видео: предметы должны отображаться в естественной ориентации.
                // disableLocalVideoFlip скрывает ручное переключение зеркала, doNotFlipLocalVideo отключает само отражение.
                .setConfigOverride("disableLocalVideoFlip", true)
                .setConfigOverride("doNotFlipLocalVideo", true)
                .setFeatureFlag("welcomepage.enabled", false)
                .setFeatureFlag("prejoinpage.enabled", false)
                .setFeatureFlag("pip.enabled", true)
                .setFeatureFlag("invite.enabled", false)
                .setFeatureFlag("add-people.enabled", false)
                .setFeatureFlag("calendar.enabled", false)
                .setFeatureFlag("call-integration.enabled", false)
                .setFeatureFlag("meeting-name.enabled", false)
                .setFeatureFlag("chat.enabled", false)
                .setFeatureFlag("raise-hand.enabled", false)
                .setFeatureFlag("reactions.enabled", false)
                .setFeatureFlag("security-options.enabled", false)
                .setFeatureFlag("recording.enabled", false)
                .setFeatureFlag("live-streaming.enabled", false)
                .setFeatureFlag("kick-out.enabled", false)
                .setFeatureFlag("lobby-mode.enabled", false)
                .setFeatureFlag("video-share.enabled", false)
                .setFeatureFlag("help.enabled", false)
                .setFeatureFlag("settings.enabled", false)
                .setFeatureFlag("speakerstats.enabled", false)
                .setFeatureFlag("notifications.enabled", false)
            if (useCustomUi) {
                // Свой интерфейс звонка рисует CallActivity, поэтому прячем панели Jitsi
                builder
                    .setFeatureFlag("toolbox.enabled", false)
                    .setFeatureFlag("conference-timer.enabled", false)
                    .setFeatureFlag("overflow-menu.enabled", false)
            }
            val options = builder.build()
            errorText = null
            started = true
            if (useCustomUi) {
                val intent = Intent(context, CallActivity::class.java).apply {
                    action = "org.jitsi.meet.CONFERENCE"
                    putExtra("JitsiMeetConferenceOptions", options)
                    putExtra(CallActivity.EXTRA_TITLE, call.chatTitle)
                    putExtra(CallActivity.EXTRA_VIDEO, isVideo)
                    putExtra(CallActivity.EXTRA_CALLER, isCaller)
                }
                // Если окно упадёт при запуске, при следующем старте приложение само перейдёт на стандартный экран Jitsi
                ChatPrefs.markCallLaunching(context)
                context.startActivity(intent)
            } else {
                JitsiMeetActivity.launch(context, options)
            }
        } catch (e: Throwable) {
            started = false
            errorText = "Не удалось открыть окно звонка: ${e.localizedMessage ?: "ошибка"}"
        }
    }

    LaunchedEffect(resumeAfterPermission) {
        if (resumeAfterPermission) {
            resumeAfterPermission = false
            startCall()
        }
    }

    val openInBrowser: () -> Unit = {
        val encodedName = Uri.encode(name)
        val url = "https://meet.ffmuc.net/${call.roomCode}" +
            "#userInfo.displayName=%22$encodedName%22" +
            "&config.prejoinConfig.enabled=false" +
            "&config.startWithVideoMuted=${!isVideo}" +
            "&config.startAudioOnly=${!isVideo}" +
            "&config.disableDeepLinking=true"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    // Даём увидеть анимацию вызова, затем открываем окно разговора
    LaunchedEffect(call.id) {
        delay(1200)
        startCall()
    }

    // Вернулись в приложение из окна звонка (положили трубку) — завершаем звонок
    DisposableEffect(lifecycleOwner, call.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && started) leftApp = true
            if (event == Lifecycle.Event.ON_START && leftApp) {
                leftApp = false
                started = false
                onEndCall()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(callGradient())
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (isVideo) "NEXO Family • видеозвонок" else "NEXO Family • аудиозвонок",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.weight(1f))
            PulsingAvatar(initials = initialsOf(call.chatTitle), size = 128.dp, pulse = true)
            Spacer(Modifier.height(4.dp))
            Text(
                call.chatTitle,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            if (errorText != null) {
                Text(errorText ?: "", color = NexoColors.WarningAmber, fontSize = 14.sp, textAlign = TextAlign.Center)
            } else {
                DotsStatus(if (isCaller) "Вызываем" else "Соединяем")
            }
            Spacer(Modifier.weight(1.3f))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                CallRoundButton(
                    icon = Icons.Rounded.OpenInBrowser,
                    label = "Браузер",
                    onClick = openInBrowser,
                    size = 56.dp
                )
                CallRoundButton(
                    icon = Icons.Rounded.CallEnd,
                    label = "Положить трубку",
                    onClick = onEndCall,
                    container = NexoColors.DangerRed,
                    iconTint = Color.White,
                    size = 72.dp
                )
                CallRoundButton(
                    icon = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    label = "Открыть",
                    onClick = startCall,
                    size = 56.dp
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
