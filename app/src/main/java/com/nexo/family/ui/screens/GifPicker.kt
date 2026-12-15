package com.nexo.family.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexo.family.data.GiphyClient
import com.nexo.family.ui.components.AnimatedGifView
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GifPickerDialog(
    apiKey: String,
    onDismiss: () -> Unit,
    onPick: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var gifs by remember { mutableStateOf<List<GiphyClient.Gif>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, retryKey) {
        if (query.isNotBlank()) delay(450)
        loading = true
        error = null
        gifs = emptyList()
        val res = GiphyClient.search(apiKey, query)
        res.onSuccess { gifs = it }
        res.onFailure { error = it.localizedMessage ?: "Не удалось загрузить GIF" }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = NexoColors.DeepNavy, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Поиск GIF…", color = NexoColors.TextSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = NexoColors.TextSecondary) },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = NexoColors.GraphiteCard,
                            unfocusedContainerColor = NexoColors.GraphiteCard,
                            focusedBorderColor = NexoColors.Turquoise,
                            unfocusedBorderColor = NexoColors.CardBorder,
                            focusedTextColor = NexoColors.TextPrimary,
                            unfocusedTextColor = NexoColors.TextPrimary
                        )
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = NexoColors.TextPrimary)
                    }
                }

                if (sending) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = NexoColors.Turquoise,
                        trackColor = NexoColors.GraphiteCard
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading && gifs.isEmpty() -> CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = NexoColors.Turquoise
                        )
                        error != null -> Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                error ?: "Не удалось загрузить GIF",
                                color = NexoColors.DangerRed,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { retryKey++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexoColors.Turquoise,
                                    contentColor = NexoColors.OnAccent
                                )
                            ) {
                                Text("Повторить")
                            }
                        }
                        gifs.isEmpty() -> Text(
                            "Ничего не найдено",
                            color = NexoColors.TextSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(gifs, key = { it.id + it.previewUrl }) { gif ->
                                GifTile(gif) {
                                    if (!sending) {
                                        sending = true
                                        scope.launch {
                                            val bytes = GiphyClient.download(gif.sendUrl)
                                            sending = false
                                            if (bytes != null) {
                                                onPick(bytes)
                                                onDismiss()
                                            } else {
                                                Toast.makeText(context, "Не удалось загрузить GIF", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    "Powered by GIPHY",
                    color = NexoColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun GifTile(gif: GiphyClient.Gif, onClick: () -> Unit) {
    val preview by produceState<Pair<ByteArray?, Boolean>>(
        initialValue = null to false,
        key1 = gif.previewUrl
    ) {
        val downloaded = GiphyClient.download(gif.previewUrl, maxBytes = 2_500_000)
        value = downloaded to (downloaded == null)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NexoColors.GraphiteCard)
            .clickable(onClickLabel = "Отправить GIF", onClick = onClick)
            .semantics {
                contentDescription = "GIF"
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        val (bytes, previewFailed) = preview
        when {
            bytes != null -> AnimatedGifView(bytes = bytes, modifier = Modifier.fillMaxSize())
            previewFailed -> Text(
                "Предпросмотр недоступен",
                color = NexoColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(8.dp)
            )
            else -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = NexoColors.Turquoise,
                strokeWidth = 2.dp
            )
        }
    }
}
