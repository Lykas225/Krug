package com.nexo.family.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.GalleryPhoto
import com.nexo.family.ui.components.rememberDecodedImage
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    photos: List<GalleryPhoto>,
    galleryCache: Map<String, ByteArray>,
    isUploading: Boolean,
    onUploadPhoto: (Uri, String) -> Unit,
    onRefresh: () -> Unit
) {
    val albums = remember(photos) {
        listOf("Все фото") + photos.map { it.albumName.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    var selectedAlbum by remember { mutableStateOf("Все фото") }
    var searchQuery by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var selectedPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    LaunchedEffect(albums) {
        if (selectedAlbum !in albums) selectedAlbum = "Все фото"
    }

    val targetAlbumForUpload = if (selectedAlbum == "Все фото") "Семейные встречи" else selectedAlbum
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadPhoto(uri, targetAlbumForUpload)
    }

    val displayed = remember(photos, selectedAlbum, searchQuery, newestFirst) {
        val filtered = photos.filter { photo ->
            (selectedAlbum == "Все фото" || photo.albumName == selectedAlbum) &&
                (searchQuery.isBlank() ||
                    photo.albumName.contains(searchQuery.trim(), ignoreCase = true) ||
                    photo.caption.contains(searchQuery.trim(), ignoreCase = true) ||
                    photo.createdAt.contains(searchQuery.trim(), ignoreCase = true))
        }
        if (newestFirst) filtered.sortedByDescending { it.createdAt } else filtered.sortedBy { it.createdAt }
    }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val refreshGallery = {
        if (!isRefreshing) {
            scope.launch {
                isRefreshing = true
                try {
                    onRefresh()
                    delay(600)
                } finally {
                    isRefreshing = false
                }
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = refreshGallery,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Семейная галерея", color = NexoColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Общие фотоальбомы и семейные воспоминания", color = NexoColors.TextSecondary, fontSize = 13.sp)
                }
                IconButton(onClick = refreshGallery, enabled = !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = NexoColors.Turquoise,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = NexoColors.Turquoise)
                    }
                }
                Button(
                    onClick = { photoPicker.launch("image/*") },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoColors.Turquoise,
                        contentColor = NexoColors.OnAccent
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Фото", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        item {
            NexoCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(NexoColors.TurquoiseDim, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = NexoColors.Turquoise,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Общие воспоминания",
                            color = NexoColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Фотографии и альбомы вашей семьи",
                            color = NexoColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            photos.size.toString(),
                            color = NexoColors.Turquoise,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "фото · ${albums.size - 1} альб.",
                            color = NexoColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        if (isUploading) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Загружаем фотографию…", color = NexoColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = NexoColors.Turquoise,
                    trackColor = NexoColors.GraphiteCard
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Поиск по альбомам и подписям", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = NexoColors.TextPrimary,
                    unfocusedTextColor = NexoColors.TextPrimary,
                    focusedBorderColor = NexoColors.Turquoise,
                    unfocusedBorderColor = NexoColors.CardBorder,
                    focusedLeadingIconColor = NexoColors.Turquoise,
                    unfocusedLeadingIconColor = NexoColors.TextSecondary,
                    focusedPlaceholderColor = NexoColors.TextSecondary,
                    unfocusedPlaceholderColor = NexoColors.TextSecondary
                )
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(albums) { album ->
                    val selected = album == selectedAlbum
                    FilterChip(
                        selected = selected,
                        onClick = { selectedAlbum = album },
                        label = { Text(album) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NexoColors.TurquoiseDim,
                            selectedLabelColor = NexoColors.Turquoise,
                            containerColor = NexoColors.GraphiteCard,
                            labelColor = NexoColors.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NexoColors.CardBorder,
                            selectedBorderColor = NexoColors.Turquoise
                        )
                    )
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Фотографии семьи", "${displayed.size}")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { newestFirst = !newestFirst }) {
                    Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(17.dp), tint = NexoColors.Turquoise)
                    Spacer(Modifier.width(4.dp))
                    Text(if (newestFirst) "Сначала новые" else "Сначала старые", color = NexoColors.Turquoise, fontSize = 11.sp)
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                NexoCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(if (searchQuery.isBlank()) "В этом альбоме пока нет фото" else "Ничего не найдено", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(if (searchQuery.isBlank()) "Нажмите «+ Фото», чтобы загрузить первое воспоминание" else "Измените запрос или выберите другой альбом", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        if (photos.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedAlbum = "Все фото"
                            }) {
                                Text("Сбросить поиск и альбом", color = NexoColors.Turquoise)
                            }
                        }
                    }
                }
            }
        } else {
            val rows = displayed.chunked(3)
            items(rows) { rowPhotos ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowPhotos.forEach { photo ->
                        val bytes = galleryCache[photo.storagePath]
                        val bitmap = rememberDecodedImage(bytes)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexoColors.GraphiteCard)
                                .clickable(onClickLabel = "Открыть фото") { selectedPhoto = photo }
                                .semantics {
                                    role = Role.Button
                                    contentDescription = photo.caption.ifBlank { photo.albumName.ifBlank { "Фотография" } }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(NexoColors.GraphiteElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = photo.caption.ifBlank { photo.albumName },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = NexoColors.Turquoise,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            Text(
                                photo.albumName,
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                            )
                        }
                    }
                    repeat(3 - rowPhotos.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

        }
    }

    }

    selectedPhoto?.let { photo ->
        val bytes = galleryCache[photo.storagePath]
        val bitmap = rememberDecodedImage(bytes)
        Dialog(
            onDismissRequest = { selectedPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(color = NexoColors.DeepNavy, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(photo.albumName, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(photo.createdAt, color = NexoColors.TextSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = { selectedPhoto = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть фото", tint = NexoColors.TextPrimary)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = photo.caption.ifBlank { photo.albumName },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(color = NexoColors.Turquoise)
                        }
                    }
                    if (photo.caption.isNotBlank()) {
                        Text(photo.caption, color = NexoColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                }
            }
        }
    }
}
