package com.nexo.family.ui.components

import android.app.Activity
import android.content.ContextWrapper
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nexo.family.ui.theme.NexoColors

/** Окно на весь экран: не залезает под кнопки телефона и не увеличивает шрифт. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val hostView = LocalView.current
    val bars = WindowInsets.systemBars.asPaddingValues()
    val density = LocalDensity.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            val activity = generateSequence(hostView.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().firstOrNull() ?: return@SideEffect
            val attributes = WindowManager.LayoutParams()
            attributes.copyFrom(activity.window.attributes)
            attributes.type = window.attributes.type
            window.attributes = attributes
            (view.parent as View).layoutParams =
                FrameLayout.LayoutParams(activity.window.decorView.width, activity.window.decorView.height)
        }
        CompositionLocalProvider(LocalDensity provides density) {
            Box(Modifier.fillMaxSize().background(NexoColors.DeepNavy).padding(bars).consumeWindowInsets(bars).imePadding()) {
                content()
            }
        }
    }
}
