package com.nexo.family.ui.screens

import kotlinx.coroutines.launch
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexo.family.data.CallHistory
import com.nexo.family.data.CallRecord
import com.nexo.family.data.SessionStorage
import com.nexo.family.data.SimplePrefs
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.viewmodel.NexoViewModel
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@SuppressLint("MissingPermission")
private fun findLocation(context: Context, done: (Double?, Double?) -> Unit) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
    if (provider == null) { done(null, null); return }
    runCatching {
        val last = manager.getLastKnownLocation(provider)
        if (last != null && System.currentTimeMillis() - last.time < 300_000) done(last.latitude, last.longitude)
        else {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, LocationListener { done(it.latitude, it.longitude) }, Looper.getMainLooper())
        }
    }.onFailure { done(null, null) }
}

/** Кнопка SOS: одно подтверждение, и семья получает сообщение с вашим местоположением. */
@Composable
fun SosCard(compact: Boolean = false) {
    val context = LocalContext.current
    val vm: NexoViewModel = viewModel()
    var confirm by remember { mutableStateOf(false) }

    fun send(lat: Double?, lon: Double?) {
        val place = if (lat != null && lon != null) "\n📍 https://maps.google.com/?q=$lat,$lon" else "\n(местоположение определить не удалось)"
        vm.sendSos("🆘 SOS! Мне нужна помощь.$place")
        Toast.makeText(context, "Сигнал отправлен семье", Toast.LENGTH_LONG).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        findLocation(context) { lat, lon -> send(lat, lon) }
    }

    val button: @Composable () -> Unit = {
        Button(
            onClick = { confirm = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
        ) { Text("🆘 SOS — позвать на помощь", color = Color.White) }
    }
    if (compact) {
        Box(Modifier.padding(vertical = 4.dp)) { button() }
    } else NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Экстренный сигнал", color = NexoColors.TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text("Одним нажатием отправит в семейный чат «SOS» и ваше местоположение.", color = NexoColors.TextSecondary, fontSize = 12.sp)
            button()
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Отправить сигнал SOS?") },
            text = { Text("Все участники семьи получат сообщение с просьбой о помощи и вашим местоположением.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Text("Отправить", color = Color(0xFFE53935)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } }
        )
    }
}

private fun formatCallTime(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))
}.getOrDefault(iso.take(16).replace('T', ' '))

/** История звонков семьи. */
@Composable
fun CallHistoryCard() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf<List<CallRecord>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val myId = remember { SessionStorage(context.applicationContext).getSession()?.userId.orEmpty() }

    LaunchedEffect(open) {
        if (open) {
            failed = false
            records = CallHistory.load(context)
            if (records == null) failed = true
        }
    }

    NexoCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("История звонков", Modifier.weight(1f), color = NexoColors.TextPrimary)
            TextButton(onClick = { open = true }) { Text("Открыть") }
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("История звонков") },
            text = {
                val list = records
                when {
                    failed -> Text("Не удалось загрузить историю. Проверьте интернет.")
                    list == null -> CircularProgressIndicator()
                    list.isEmpty() -> Text("Звонков пока не было.")
                    else -> LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(list) { call ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (call.starterId == myId) Icons.Rounded.CallMade else Icons.Rounded.CallReceived,
                                    null, tint = NexoColors.Turquoise
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (call.starterId == myId) "Вы позвонили" else call.starterName, fontSize = 15.sp)
                                    Text(
                                        (if (call.isVideo) "Видеозвонок" else "Аудиозвонок") + " · " + formatCallTime(call.createdAt),
                                        fontSize = 12.sp, color = NexoColors.TextSecondary
                                    )
                                }
                                if (call.isVideo) Icon(Icons.Rounded.Videocam, null, tint = NexoColors.TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Закрыть") } }
        )
    }
}

/** Переключатель простого режима. */
@Composable
fun SimpleModeCard() {
    NexoCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Простой режим", color = NexoColors.TextPrimary)
                Text("Крупный текст и только Чаты, Семья и Профиль. Удобно детям и бабушкам.", color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
            Switch(checked = SimplePrefs.enabled, onCheckedChange = { SimplePrefs.update(it) })
        }
    }
}

/** В простом режиме увеличивает текст во всём приложении. */
@Composable
fun SimpleModeProvider(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scale = if (SimplePrefs.enabled) (density.fontScale * 1.3f).coerceAtMost(1.5f) else density.fontScale
    CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { content() }
}

private fun formatSeen(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}.getOrDefault(iso.take(16).replace('T', ' '))

/** Устройства, на которых выполнен вход, и выход на всех устройствах сразу. */
@Composable
fun DevicesCard() {
    val vm: NexoViewModel = viewModel()
    var open by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<com.nexo.family.data.DeviceInfo>?>(null) }
    val context = LocalContext.current

    LaunchedEffect(open) { if (open) devices = com.nexo.family.data.DeviceRegistry.load(context) }

    NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Мои устройства", Modifier.weight(1f), color = NexoColors.TextPrimary)
                TextButton(onClick = { open = true }) { Text("Открыть") }
            }
            Text("Потеряли телефон? Завершите вход на всех устройствах, потом войдите снова на нужном.", color = NexoColors.TextSecondary, fontSize = 12.sp)
            OutlinedButton(onClick = { confirmAll = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Выйти на всех устройствах", color = NexoColors.DangerRed)
            }
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Мои устройства") },
            text = {
                val list = devices
                when {
                    list == null -> CircularProgressIndicator()
                    list.isEmpty() -> Text("Пока нет данных.")
                    else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(list) { device ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(device.name + if (device.isThis) " · это устройство" else "", fontSize = 15.sp)
                                Text("Последний вход: ${formatSeen(device.lastSeen)} · версия ${device.appVersion}", fontSize = 12.sp, color = NexoColors.TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Закрыть") } }
        )
    }
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Выйти на всех устройствах?") },
            text = { Text("Вход будет завершён на всех ваших устройствах, включая этот телефон. Потребуется войти заново.") },
            confirmButton = { TextButton(onClick = { confirmAll = false; vm.signOut(everywhere = true) }) { Text("Выйти везде", color = NexoColors.DangerRed) } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Отмена") } }
        )
    }
}

/** Ключ шифрования семьи: состояние, код восстановления и ввод кода на новом телефоне. */
@Composable
fun EncryptionCard() {
    val vm: NexoViewModel = viewModel()
    val familyId = vm.uiState.collectAsState().value.familyId
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val refresh = com.nexo.family.data.FamilyKeyStore.revision
    val hasKey = com.nexo.family.data.FamilyKeyStore.key(familyId) != null
    var showCode by remember { mutableStateOf(false) }
    var enter by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }

    NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Шифрование сообщений", color = NexoColors.TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text(
                if (hasKey) "🔒 Новые сообщения защищены ключом, которого нет на сервере. Старые сообщения остаются со старой защитой."
                else "Ключ пока не получен. Откройте «Круг» на другом вашем устройстве или введите код восстановления.",
                color = NexoColors.TextSecondary, fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showCode = true }, enabled = hasKey) { Text("Код восстановления") }
                OutlinedButton(onClick = { enter = true }) { Text("Ввести код") }
            }
        }
    }
    if (showCode) {
        AlertDialog(
            onDismissRequest = { showCode = false },
            title = { Text("Код восстановления") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Сохраните его в надёжном месте. Если потеряете все устройства, без этого кода новые сообщения прочитать будет нельзя. Никому его не показывайте.", fontSize = 13.sp)
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(com.nexo.family.data.FamilyKeyStore.recoveryCode(familyId).orEmpty(), fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCode = false }) { Text("Закрыть") } }
        )
    }
    if (enter) {
        AlertDialog(
            onDismissRequest = { enter = false },
            title = { Text("Ввести код восстановления") },
            text = { OutlinedTextField(typed, { typed = it }, label = { Text("Код") }, minLines = 2) },
            confirmButton = {
                TextButton(enabled = typed.isNotBlank() && familyId != null, onClick = {
                    scope.launch {
                        val ok = com.nexo.family.data.FamilyKeyStore.importRecovery(familyId.orEmpty(), typed)
                        Toast.makeText(context, if (ok) "Ключ восстановлен" else "Код не подошёл", Toast.LENGTH_LONG).show()
                        if (ok) { typed = ""; enter = false }
                    }
                }) { Text("Применить") }
            },
            dismissButton = { TextButton(onClick = { enter = false }) { Text("Отмена") } }
        )
    }
}
