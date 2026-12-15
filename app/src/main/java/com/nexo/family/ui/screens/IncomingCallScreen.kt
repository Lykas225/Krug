package com.nexo.family.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.ActiveCallSession
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors

/** Полноэкранный входящий звонок в стиле Telegram и цветах NEXO. */
@Composable
fun IncomingCallScreen(
    call: ActiveCallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = call.callType == "video"

    // Мелодия и вибрация, пока открыт экран
    DisposableEffect(call.id) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        var player: MediaPlayer? = null
        var ringtone: Ringtone? = null
        try {
            if (ChatPrefs.ringtoneAlways) {
                // Через громкость мультимедиа: слышно даже в беззвучном режиме
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(context, uri)
                    isLooping = true
                    prepare()
                    start()
                }
            } else {
                ringtone = RingtoneManager.getRingtone(context, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.isLooping = true
                ringtone?.play()
            }
        } catch (_: Exception) {
            try {
                ringtone = RingtoneManager.getRingtone(context, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.isLooping = true
                ringtone?.play()
            } catch (_: Exception) {
            }
        }
        val vibrator = try {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } catch (_: Exception) {
            null
        }
        try {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 900), 0))
        } catch (_: Exception) {
        }
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (_: Exception) {
            }
            try {
                ringtone?.stop()
            } catch (_: Exception) {
            }
            try {
                vibrator?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    // Кнопка «Принять» слегка пульсирует
    val transition = rememberInfiniteTransition(label = "accept")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "acceptScale"
    )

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
            PulsingAvatar(initials = initialsOf(call.starterName), size = 128.dp, pulse = true)
            Spacer(Modifier.height(4.dp))
            Text(
                call.starterName,
                modifier = Modifier.semantics { heading() },
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            DotsStatus(if (isVideo) "Входящий видеозвонок" else "Входящий звонок")
            Spacer(Modifier.height(6.dp))
            Text(
                "Чат: ${call.chatTitle}",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1.3f))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallRoundButton(
                    icon = Icons.Rounded.CallEnd,
                    label = "Отклонить",
                    onClick = onDecline,
                    container = NexoColors.DangerRed,
                    iconTint = Color.White,
                    size = 72.dp
                )
                CallRoundButton(
                    icon = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    label = "Принять",
                    onClick = onAccept,
                    container = NexoColors.SuccessGreen,
                    iconTint = Color(0xFF06281D),
                    size = 72.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
