package com.nexo.family.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay

/** Фон экранов звонка: всегда тёмный, с оттенками акцентов выбранной темы (как у звонков Telegram). */
fun callGradient(): Brush {
    val base = Color(0xFF0A101F)
    return Brush.verticalGradient(
        listOf(
            lerp(base, NexoColors.Turquoise, 0.24f),
            lerp(base, NexoColors.Purple, 0.16f),
            base
        )
    )
}

fun initialsOf(title: String): String {
    val parts = title.trim().split(" ").filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "N"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

/** Аватар с расходящимися кольцами. */
@Composable
fun PulsingAvatar(initials: String, size: Dp, pulse: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "avatarPulse")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )
    Box(modifier.size(size * 2f), contentAlignment = Alignment.Center) {
        if (pulse) {
            for (i in 0..2) {
                val p = (t + i / 3f) % 1f
                Box(
                    Modifier
                        .size(size * (1f + 0.85f * p))
                        .clip(CircleShape)
                        .background(NexoColors.Turquoise.copy(alpha = 0.30f * (1f - p)))
                )
            }
        }
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(NexoColors.Turquoise, NexoColors.Purple))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Текст с бегущими точками: «Вызываем…» */
@Composable
fun DotsStatus(base: String, color: Color = Color.White.copy(alpha = 0.8f), fontSize: Int = 16) {
    var dots by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(450)
            dots = (dots + 1) % 4
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(base, color = color, fontSize = fontSize.sp)
        Box(Modifier.width((fontSize * 1.2f).dp)) {
            Text(".".repeat(dots), color = color, fontSize = fontSize.sp)
        }
    }
}

/** Круглая кнопка звонка с подписью. active = белая заливка (включено), иначе полупрозрачная. */
@Composable
fun CallRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    container: Color? = null,
    iconTint: Color? = null,
    size: Dp = 64.dp
) {
    val target = container ?: if (active) Color.White else Color.White.copy(alpha = 0.18f)
    val bg by animateColorAsState(target, tween(180), label = "btnBg")
    val tint = iconTint ?: if (active) Color(0xFF0A101F) else Color.White
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg)
                .clickable(onClick = onClick)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.44f))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            modifier = Modifier.widthIn(min = 64.dp, max = 92.dp),
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

fun formatElapsed(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
