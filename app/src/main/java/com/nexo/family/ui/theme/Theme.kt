package com.nexo.family.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Цвета приложения. Значения хранятся в состоянии Compose, поэтому при смене темы
 * (Профиль → Оформление) весь интерфейс перекрашивается сразу. Исходная гамма NEXO — по умолчанию.
 */
object NexoColors {
    var DeepNavy by mutableStateOf(Color(0xFF080F1E))        // фон
    var SurfaceBar by mutableStateOf(Color(0xFF0E192D))
    var GraphiteCard by mutableStateOf(Color(0xFF14233C))    // карточки
    var GraphiteElevated by mutableStateOf(Color(0xFF1D3152))
    var CardBorder by mutableStateOf(Color(0xFF2A4168))

    var Turquoise by mutableStateOf(Color(0xFF4F8CFF))       // основной акцент
    var TurquoiseDim by mutableStateOf(Color(0xFF1C3F78))
    var Purple by mutableStateOf(Color(0xFF9B7BFF))          // второй акцент
    var PurpleDim by mutableStateOf(Color(0xFF382A70))

    var TextPrimary by mutableStateOf(Color(0xFFF8FAFC))
    var TextSecondary by mutableStateOf(Color(0xFF94A3B8))

    var OnAccent by mutableStateOf(Color(0xFF080F1E))        // текст/иконки поверх акцента
    var BubbleMine by mutableStateOf(Color(0xFF1C3F78))      // мои сообщения
    var BubbleOther by mutableStateOf(Color(0xFF14233C))     // чужие сообщения
    var IsLight by mutableStateOf(false)

    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFF87171)
}

private fun nexoTypography(): Typography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = NexoColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = NexoColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = NexoColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = NexoColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = NexoColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = NexoColors.TextSecondary
    )
)

@Composable
fun NexoTheme(content: @Composable () -> Unit) {
    val isLight = NexoColors.IsLight
    val scheme = if (isLight) {
        lightColorScheme(
            primary = NexoColors.Turquoise,
            onPrimary = NexoColors.OnAccent,
            primaryContainer = NexoColors.TurquoiseDim,
            onPrimaryContainer = NexoColors.TextPrimary,
            secondary = NexoColors.Purple,
            onSecondary = Color.White,
            secondaryContainer = NexoColors.PurpleDim,
            onSecondaryContainer = NexoColors.TextPrimary,
            background = NexoColors.DeepNavy,
            onBackground = NexoColors.TextPrimary,
            surface = NexoColors.GraphiteCard,
            onSurface = NexoColors.TextPrimary,
            surfaceVariant = NexoColors.GraphiteElevated,
            onSurfaceVariant = NexoColors.TextSecondary,
            outline = NexoColors.CardBorder,
            error = NexoColors.DangerRed
        )
    } else {
        darkColorScheme(
            primary = NexoColors.Turquoise,
            onPrimary = NexoColors.OnAccent,
            primaryContainer = NexoColors.TurquoiseDim,
            onPrimaryContainer = NexoColors.Turquoise,
            secondary = NexoColors.Purple,
            onSecondary = Color.White,
            secondaryContainer = NexoColors.PurpleDim,
            onSecondaryContainer = Color(0xFFDDD6FE),
            background = NexoColors.DeepNavy,
            onBackground = NexoColors.TextPrimary,
            surface = NexoColors.GraphiteCard,
            onSurface = NexoColors.TextPrimary,
            surfaceVariant = NexoColors.GraphiteElevated,
            onSurfaceVariant = NexoColors.TextSecondary,
            outline = NexoColors.CardBorder,
            error = NexoColors.DangerRed
        )
    }

    // Значки строки состояния и навигации: тёмные на светлой теме, светлые на тёмной
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = nexoTypography(),
        content = content
    )
}
