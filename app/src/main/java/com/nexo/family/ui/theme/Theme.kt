package com.nexo.family.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Фирменная синяя палитра NEXO Family. */
object NexoColors {
    var DeepNavy = Color(0xFF070B16)
    var SurfaceBar = Color(0xFF0A0F1D)
    var GraphiteCard = Color(0xFF121A2B)
    var GraphiteElevated = Color(0xFF1A2438)
    var CardBorder = Color(0xFF222E47)
    var Turquoise = Color(0xFF0A6CFF)
    var TurquoiseDim = Color(0xFF0E2A5E)
    var Purple = Color(0xFF4DB5FF)
    var PurpleDim = Color(0xFF163A63)
    var TextPrimary = Color(0xFFF4F7FF)
    var TextSecondary = Color(0xFFA3B0C8)
    var OnAccent = Color(0xFFFFFFFF)
    var BubbleMine = Color(0xFF0E4AB8)
    var BubbleOther = Color(0xFF161F31)
    var IsLight = false
    var GlassMode = true
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFF87171)
}

/**
 * Единая шкала текста для всех экранов.
 * Сохраняет фирменные цвета и задаёт предсказуемую иерархию Material 3.
 */
private fun nexoTypography(): Typography {
    val base = Typography(
    displayLarge = TextStyle(
        fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-1.0).sp, color = NexoColors.TextPrimary
    ),
    displayMedium = TextStyle(
        fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp, color = NexoColors.TextPrimary
    ),
    displaySmall = TextStyle(
        fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp, color = NexoColors.TextPrimary
    ),
    headlineLarge = TextStyle(
        fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp, color = NexoColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp, color = NexoColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold,
        color = NexoColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
        color = NexoColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
        color = NexoColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
        color = NexoColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp, fontWeight = FontWeight.Normal,
        color = NexoColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal,
        color = NexoColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal,
        color = NexoColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp, color = NexoColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp, color = NexoColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp, color = NexoColors.TextSecondary
    )
    )
    val family = when (ThemeManager.fontFamilyId) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "rounded" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
    fun tune(style: TextStyle) = style.copy(
        fontFamily = family,
        fontSize = style.fontSize * ThemeManager.fontSizeScale,
        lineHeight = style.lineHeight * ThemeManager.lineHeightScale,
        fontWeight = FontWeight(ThemeManager.fontWeightValue)
    )
    return base.copy(
        displayLarge = tune(base.displayLarge),
        displayMedium = tune(base.displayMedium),
        displaySmall = tune(base.displaySmall),
        headlineLarge = tune(base.headlineLarge),
        headlineMedium = tune(base.headlineMedium),
        headlineSmall = tune(base.headlineSmall),
        titleLarge = tune(base.titleLarge),
        titleMedium = tune(base.titleMedium),
        titleSmall = tune(base.titleSmall),
        bodyLarge = tune(base.bodyLarge),
        bodyMedium = tune(base.bodyMedium),
        bodySmall = tune(base.bodySmall),
        labelLarge = tune(base.labelLarge),
        labelMedium = tune(base.labelMedium),
        labelSmall = tune(base.labelSmall)
    )
}

@Composable
fun NexoTheme(content: @Composable () -> Unit) {
    ThemeManager.config // перерисовать при смене активной палитры
    val mode = ThemeManager.mode
    val style = ThemeManager.style
    val glassTransparency = ThemeManager.glassTransparency
    val dayStart = ThemeManager.dayStartMinute
    val nightStart = ThemeManager.nightStartMinute
    val cornerRadius = ThemeManager.cardCornerRadius.dp
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(cornerRadius * 0.3f),
        small = RoundedCornerShape(cornerRadius * 0.5f),
        medium = RoundedCornerShape(cornerRadius * 0.75f),
        large = RoundedCornerShape(cornerRadius),
        extraLarge = RoundedCornerShape(cornerRadius * 1.25f)
    )
    LaunchedEffect(mode, style, glassTransparency, dayStart, nightStart) {
        while (true) {
            ThemeManager.refreshByTime()
            delay(30_000L)
        }
    }
    val isLight = NexoColors.IsLight
    val scheme = if (isLight) {
        lightColorScheme(
            primary = NexoColors.Turquoise, onPrimary = NexoColors.OnAccent,
            primaryContainer = NexoColors.TurquoiseDim, onPrimaryContainer = NexoColors.TextPrimary,
            secondary = NexoColors.Purple, onSecondary = Color.White,
            secondaryContainer = NexoColors.PurpleDim, onSecondaryContainer = NexoColors.TextPrimary,
            background = NexoColors.DeepNavy, onBackground = NexoColors.TextPrimary,
            surface = NexoColors.GraphiteCard, onSurface = NexoColors.TextPrimary,
            surfaceVariant = NexoColors.GraphiteElevated, onSurfaceVariant = NexoColors.TextSecondary,
            outline = NexoColors.CardBorder, error = NexoColors.DangerRed
        )
    } else {
        darkColorScheme(
            primary = NexoColors.Turquoise, onPrimary = NexoColors.OnAccent,
            primaryContainer = NexoColors.TurquoiseDim, onPrimaryContainer = NexoColors.Turquoise,
            secondary = NexoColors.Purple, onSecondary = Color.White,
            secondaryContainer = NexoColors.PurpleDim, onSecondaryContainer = Color(0xFFDCEBFF),
            background = NexoColors.DeepNavy, onBackground = NexoColors.TextPrimary,
            surface = NexoColors.GraphiteCard, onSurface = NexoColors.TextPrimary,
            surfaceVariant = NexoColors.GraphiteElevated, onSurfaceVariant = NexoColors.TextSecondary,
            outline = NexoColors.CardBorder, error = NexoColors.DangerRed
        )
    }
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
        shapes = shapes,
        content = {
            // Ограничиваем системное увеличение шрифта, чтобы интерфейс не разъезжался
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.1f)),
                content = content
            )
        }
    )
}
