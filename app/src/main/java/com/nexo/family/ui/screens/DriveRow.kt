package com.nexo.family.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.nexo.family.data.DriveBackup
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.launch

/** В диалоге контекст обёрнут, поэтому ищем Activity внутри обёрток. */
private tailrec fun Context.findActivity(): Activity = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> error("Не найден главный экран приложения")
}

/** Данные для регистрации приложения в Google Cloud. */
@Suppress("DEPRECATION")
private fun signingInfo(context: Context): String = runCatching {
    val pm = context.packageManager
    val signature = if (Build.VERSION.SDK_INT >= 28) {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            .signingInfo!!.apkContentsSigners[0]
    } else {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures!![0]
    }
    val sha = MessageDigest.getInstance("SHA-1").digest(signature.toByteArray())
        .joinToString(":") { "%02X".format(it) }
    "Пакет: ${context.packageName}\nSHA-1: $sha"
}.getOrDefault("Не удалось прочитать подпись")

@Composable
fun DriveRow(dir: File, files: List<File>, onRestored: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Google Диск не подключён") }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        runCatching {
            check(result.resultCode == Activity.RESULT_OK) { "Вход отменён или приложение не зарегистрировано" }
            Identity.getAuthorizationClient(context.findActivity())
                .getAuthorizationResultFromIntent(result.data).accessToken!!
        }.onSuccess { token = it; attempt++ }.onFailure { error = it.message }
    }

    fun connect(ask: Boolean) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
            .build()
        Identity.getAuthorizationClient(context.findActivity()).authorize(request)
            .addOnSuccessListener { result ->
                if (!result.hasResolution()) {
                    token = result.accessToken
                    attempt++
                } else if (ask) {
                    consent.launch(IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build())
                }
            }
            .addOnFailureListener { if (ask) error = it.message }
    }

    // Если доступ уже давали (в том числе до переустановки), подключаемся сами
    LaunchedEffect(Unit) { connect(false) }
    LaunchedEffect(token, attempt, files.map { it.name }) {
        val current = token ?: return@LaunchedEffect
        status = "Копирую на Google Диск…"
        runCatching { DriveBackup.sync(context, dir, current) }
            .onSuccess { restored ->
                status = "Копия на Google Диске актуальна"
                if (restored) scope.launch { onRestored() }
            }
            .onFailure {
                status = "Ошибка копии на Google Диск"
                error = it.message
            }
    }

    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Text(status, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { connect(true) }) { Text(if (token == null) "Подключить" else "Обновить") }
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Google Диск") },
            text = { SelectionContainer { Text("$message\n\n${signingInfo(context)}") } },
            confirmButton = { TextButton(onClick = { error = null }) { Text("Закрыть") } }
        )
    }
}
