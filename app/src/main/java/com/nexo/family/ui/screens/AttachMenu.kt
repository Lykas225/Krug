package com.nexo.family.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors

@SuppressLint("MissingPermission")
private fun sendLocation(context: Context, onText: (String) -> Unit) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    fun send(lat: Double, lon: Double) = onText("📍 Моё местоположение\nhttps://maps.google.com/?q=$lat,$lon")
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (provider == null) {
        Toast.makeText(context, "Включите геолокацию", Toast.LENGTH_LONG).show()
        return
    }
    runCatching {
        val last = lm.getLastKnownLocation(provider)
        if (last != null && System.currentTimeMillis() - last.time < 120_000) send(last.latitude, last.longitude)
        else {
            Toast.makeText(context, "Определяю место…", Toast.LENGTH_SHORT).show()
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, LocationListener { send(it.latitude, it.longitude) }, Looper.getMainLooper())
        }
    }.onFailure { Toast.makeText(context, "Нет доступа к геолокации", Toast.LENGTH_LONG).show() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
    onGif: () -> Unit,
    onAudio: (Uri) -> Unit,
    onText: (String) -> Unit
) {
    val context = LocalContext.current
    var form by remember { mutableStateOf<String?>(null) }
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) onAudio(it) }
    val contact = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode == Activity.RESULT_OK && uri != null) {
            context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
                if (it.moveToFirst()) onText("👤 ${it.getString(0)}\n${it.getString(1)}")
            }
        }
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) sendLocation(context, onText)
    }

    if (visible) {
        val items = listOf(
            Triple("Галерея", Icons.Rounded.Image, onPhoto),
            Triple("Файл", Icons.Rounded.Description, onFile),
            Triple("Геопозиция", Icons.Rounded.LocationOn, {
                location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }),
            Triple("Опрос", Icons.Rounded.BarChart, { form = "Опрос" }),
            Triple("Контакт", Icons.Rounded.Person, { contact.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }),
            Triple("Музыка", Icons.Rounded.PlayCircle, { audio.launch("audio/*") }),
            Triple("Список", Icons.Rounded.CheckBox, { form = "Список" }),
            Triple("GIF", Icons.Rounded.Gif, onGif)
        )
        ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NexoColors.GraphiteCard) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 16.dp)) {
                items.forEach { (label, icon, action) ->
                    Column(
                        Modifier.width(84.dp).clickable { onDismiss(); action() }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(NexoColors.Turquoise), Alignment.Center) {
                            Icon(icon, null, tint = Color.White)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(label, color = NexoColors.TextPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    form?.let { kind ->
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        val lines = body.lines().filter { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { form = null },
            title = { Text(kind) },
            text = {
                Column {
                    OutlinedTextField(title, { title = it }, label = { Text(if (kind == "Опрос") "Вопрос" else "Название") })
                    OutlinedTextField(body, { body = it }, label = { Text("Пункты, каждый с новой строки") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && lines.size >= (if (kind == "Опрос") 2 else 1), onClick = {
                    onText(
                        if (kind == "Опрос") "📊 $title\n" + lines.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n") + "\nОтветьте номером варианта"
                        else "📝 $title\n" + lines.joinToString("\n") { "☐ $it" }
                    )
                    form = null
                }) { Text("Отправить") }
            },
            dismissButton = { TextButton(onClick = { form = null }) { Text("Отмена") } }
        )
    }
}
