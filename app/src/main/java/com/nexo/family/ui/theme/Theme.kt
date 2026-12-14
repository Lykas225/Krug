package com.nexo.family.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Фирменная синяя палитра NEXO Family. */
object NexoColors {
    var DeepNavy = Color(0xFF071426)
    var SurfaceBar = Color(0xFF0B1B30)
    var GraphiteCard = Color(0xFF10233D)
    var GraphiteElevated = Color(0xFF193454)
    var CardBorder = Color(0xFF29496D)
    var Turquoise = Color(0xFF3985FF)
    var TurquoiseDim = Color(0xFF1B477E)
    var Purple = Color(0xFF67B7FF)
    var PurpleDim = Color(0xFF204D76)
    var TextPrimary = Color(0xFFF4F8FF)
    var TextSecondary = Color(0xFFA8BED8)
    var OnAccent = Color(0xFF071426)
    var BubbleMine = Color(0xFF1B477E)
    var BubbleOther = Color(0xFF10233D)
    var IsLight = false
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFF87171)
}

private fun nexoTypography(): Typography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = NexoColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = NexoColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = NexoColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = NexoColors.TextPrimary),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = NexoColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, color = NexoColors.TextSecondary)
)

@Composable
fun NexoTheme(content: @Composable () -> Unit) {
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
    MaterialTheme(colorScheme = scheme, typography = nexoTypography(), content = content)
}
