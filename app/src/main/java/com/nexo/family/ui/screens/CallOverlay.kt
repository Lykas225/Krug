package com.nexo.family.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay

/**
 * Интерфейс разговора поверх Jitsi.
 * Аудиозвонок: весь экран наш (градиент, аватар, таймер, кнопки).
 * Видеозвонок: видео Jitsi видно насквозь, сверху имя и таймер, снизу панель кнопок.
 */
@Composable
fun CallOverlay(
    title: String,
    isVideo: Boolean,
    joined: Boolean,
    participants: Int,
    connectedAt: Long,
    startedAt: Long,
    micMuted: Boolean,
    videoOff: Boolean,
    speakerOn: Boolean,
    onMic: () -> Unit,
    onVideo: () -> Unit,
    onFlip: () -> Unit,
    onSpeaker: () -> Unit,
    onEnd: () -> Unit,
    onShown: () -> Unit = {},
    inPip: Boolean = false,
    onMinimize: () -> Unit = {}
) {
    LaunchedEffect(Unit) { onShown() }
    // Время разговора. Если события от Jitsi не пришли, через 8 секунд считаем от открытия окна.
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    val noEvents = !joined && participants == 0 && now - startedAt > 8_000
    val statusText: String = when {
        connectedAt > 0L -> formatElapsed(((now - connectedAt) / 1000).coerceAtLeast(0))
        noEvents -> formatElapsed(((now - startedAt) / 1000).coerceAtLeast(0))
        joined -> "Ждём собеседника…"
        else -> "Соединение…"
    }
    val connected = connectedAt > 0L || noEvents

    // Мини-окно поверх других приложений: видео видно насквозь, у аудиозвонка рисуем аватар и таймер
    if (inPip) {
        if (!isVideo) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(callGradient()),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PulsingAvatar(initials = initialsOf(title), size = 36.dp, pulse = false)
                    Text(statusText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(if (isVideo) Modifier else Modifier.background(callGradient()))
    ) {
        if (isVideo) {
            // Верхняя плашка
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(statusText, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "NEXO Family • аудиозвонок",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    letterSpacing = 0.6.sp
                )
                Spacer(Modifier.weight(1f))
                PulsingAvatar(initials = initialsOf(title), size = 128.dp, pulse = !connected)
                Spacer(Modifier.height(4.dp))
                Text(
                    title,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    statusText,
                    color = if (connected) NexoColors.SuccessGreen else Color.White.copy(alpha = 0.8f),
                    fontSize = 17.sp
                )
                Spacer(Modifier.weight(1.6f))
            }
        }

        // Свернуть в мини-окно
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onMinimize),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Свернуть", tint = Color.White, modifier = Modifier.size(22.dp))
        }

        // Панель кнопок
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(Color.Black.copy(alpha = if (isVideo) 0.4f else 0.28f))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (isVideo) {
                CallRoundButton(Icons.Rounded.Cameraswitch, "Камера", onFlip, size = 56.dp)
                CallRoundButton(
                    if (videoOff) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                    if (videoOff) "Включить" else "Видео",
                    onVideo, active = videoOff, size = 56.dp
                )
            } else {
                CallRoundButton(Icons.Rounded.VolumeUp, "Динамик", onSpeaker, active = speakerOn, size = 56.dp)
            }
            CallRoundButton(
                if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                if (micMuted) "Включить" else "Микрофон",
                onMic, active = micMuted, size = 56.dp
            )
            CallRoundButton(
                Icons.Rounded.CallEnd, "Положить трубку", onEnd,
                container = NexoColors.DangerRed, iconTint = Color.White, size = 56.dp
            )
        }
    }
}
