package com.nexo.family.ui.screens

import com.nexo.family.data.TimeFormat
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
import com.nexo.family.model.FriendContact
import com.nexo.family.model.GalleryPhotoShare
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
    onLoadVideo: (String) -> Unit,
    onDelete: (GalleryPhoto) -> Unit,
    onMove: (GalleryPhoto, String) -> Unit,
    onRefresh: () -> Unit,
    friends: List<FriendContact> = emptyList(),
    sharesByPhotoId: Map<String, List<GalleryPhotoShare>> = emptyMap(),
    onLoadPhotoShares: (String) -> Unit = {},
    onShareWithFriend: (String, String) -> Unit = { _, _ -> },
    onRevokePhotoShare: (String, String) -> Unit = { _, _ -> }
) {
    val albumStore = androidx.compose.ui.platform.LocalContext.current
        .getSharedPreferences("gallery_albums", android.content.Context.MODE_PRIVATE)
    var ownAlbums by remember { mutableStateOf(albumStore.getStringSet("names", emptySet()).orEmpty().toSet()) }
    var newAlbum by remember { mutableStateOf<String?>(null) }
    val albums = remember(photos, ownAlbums) {
        listOf("Все фото") + (photos.map { it.albumName.trim() } + ownAlbums).filter { it.isNotBlank() }.distinct().sorted()
    }
    var selectedAlbum by remember { mutableStateOf("Все фото") }
    var searchQuery by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var selectedPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    var shareTargetPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    LaunchedEffect(albums) {
        if (selectedAlbum !in albums) selectedAlbum = "Все фото"
    }

    val targetAlbumForUpload = if (selectedAlbum == "Все фото") "Семейные встречи" else selectedAlbum
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadPhoto(uri, targetAlbumForUpload)
    }

    LaunchedEffect(photos) {
        selectedPhoto?.let { opened ->
            if (photos.none { it.id == opened.id }) selectedPhoto = null
        }
        shareTargetPhoto?.let { sharing ->
            if (photos.none { it.id == sharing.id }) shareTargetPhoto = null
        }
    }

    val displayed = remember(photos, selectedAlbum, searchQuery, newestFirst) {
        val filtered = photos.filter { photo ->
            (selectedAlbum == "Все фото" || photo.albumName == selectedAlbum) &&
                (searchQuery.isBlank() ||
                    photo.albumName.contains(searchQuery.trim(), ignoreCase = true) ||
                    photo.caption.contains(searchQuery.trim(), ignoreCase = true) ||
                    TimeFormat.dateLabel(photo.createdAt).contains(searchQuery.trim(), ignoreCase = true))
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Семейная галерея", color = NexoColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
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
                    onClick = { photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoColors.Turquoise,
                        contentColor = NexoColors.OnAccent
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Добавить", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                            "фото и видео · ${albums.size - 1} альб.",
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
                    Text("Загружаем файл…", color = NexoColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                shape = RoundedCornerShape(16.dp),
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
                item { AssistChip(onClick = { newAlbum = "" }, label = { Text("+ Альбом", color = NexoColors.Turquoise) }) }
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
                Box(Modifier.weight(1f)) { SectionLabel("Фото и видео семьи", "${displayed.size}") }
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
                        Text(if (searchQuery.isBlank()) "Нажмите «Добавить», чтобы загрузить фото или видео" else "Измените запрос или выберите другой альбом", color = NexoColors.TextSecondary, fontSize = 12.sp)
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
            displayed.groupBy { TimeFormat.dateLabel(it.createdAt) }.forEach { (day, dayPhotos) ->
            item { Text(day, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            items(dayPhotos.chunked(3)) { rowPhotos ->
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
                                .clip(RoundedCornerShape(14.dp))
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
                                if (isGalleryVideo(photo.storagePath)) {
                                    Icon(Icons.Rounded.PlayCircle, "Видео", tint = NexoColors.Turquoise, modifier = Modifier.size(40.dp))
                                } else if (bitmap != null) {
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
                                "${TimeFormat.time(photo.createdAt)} · ${photo.albumName}",
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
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

    }

    newAlbum?.let { name ->
        AlertDialog(
            onDismissRequest = { newAlbum = null },
            title = { Text("Новый альбом") },
            text = { OutlinedTextField(name, { newAlbum = it.take(40) }, singleLine = true, label = { Text("Название") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && name.trim() != "Все фото", onClick = {
                    ownAlbums = ownAlbums + name.trim()
                    albumStore.edit().putStringSet("names", ownAlbums).apply()
                    selectedAlbum = name.trim()
                    newAlbum = null
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { newAlbum = null }) { Text("Отмена") } }
        )
    }

    var editing by remember { mutableStateOf<GalleryPhoto?>(null) }
    var confirmDelete by remember { mutableStateOf<GalleryPhoto?>(null) }
    editing?.let { item ->
        val data = galleryCache[item.storagePath]
        if (data != null) MediaEditor(
            item.storagePath.substringAfterLast('/'), data,
            onSave = { uri, _ -> onUploadPhoto(uri, item.albumName) },
            onDismiss = { editing = null }
        )
    }
    confirmDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Удалить для всей семьи?") },
            confirmButton = { TextButton(onClick = { onDelete(item); confirmDelete = null; selectedPhoto = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Отмена") } }
        )
    }

    shareTargetPhoto?.let { photo ->
        val shares = sharesByPhotoId[photo.id].orEmpty()
        AlertDialog(
            onDismissRequest = { shareTargetPhoto = null },
            containerColor = NexoColors.GraphiteCard,
            title = { Text("Доступ к одной фотографии", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Выберите друга. Будет доступно только это фото или видео, не альбом.",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    if (friends.isEmpty()) {
                        Text("Сначала добавьте друга в разделе «Семья → Друзья».", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    } else {
                        friends.forEach { friend ->
                            val active = shares.firstOrNull { it.friendUserId == friend.id }?.isActive == true
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(friend.name, color = NexoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (active) "Фото доступно" else "Доступ закрыт", color = NexoColors.TextSecondary, fontSize = 10.sp)
                                }
                                TextButton(
                                    onClick = {
                                        if (active) onRevokePhotoShare(photo.id, friend.id)
                                        else onShareWithFriend(photo.id, friend.id)
                                    }
                                ) {
                                    Text(if (active) "Отозвать" else "Показать", color = if (active) NexoColors.DangerRed else NexoColors.Turquoise)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { shareTargetPhoto = null }) {
                    Text("Готово", color = NexoColors.Turquoise)
                }
            }
        )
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
                            Text("${TimeFormat.dateLabel(photo.createdAt)}, ${TimeFormat.time(photo.createdAt)}", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        }
                        IconButton(onClick = { selectedPhoto = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть фото", tint = NexoColors.TextPrimary)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (isGalleryVideo(photo.storagePath)) {
                            CompositionLocalProvider(LocalMediaLoader provides onLoadVideo) {
                                MediaAttachment(photo.id, photo.storagePath, photo.storagePath.substringAfterLast('/'), bytes, {})
                            }
                        } else if (bitmap != null) {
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
                    var albumMenu by remember { mutableStateOf(false) }
                    if (photo.isSharedWithMe) {
                        Text(
                            "Вам открыли доступ только к этому файлу. Остальная семейная галерея закрыта.",
                            color = NexoColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        )
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TextButton(onClick = {
                                shareTargetPhoto = photo
                                onLoadPhotoShares(photo.id)
                            }) { Text("Показать другу", color = NexoColors.Turquoise) }
                            TextButton(enabled = bytes != null, onClick = { editing = photo; selectedPhoto = null }) { Text("Изменить") }
                            Box {
                                TextButton(onClick = { albumMenu = true }) { Text("В альбом") }
                                DropdownMenu(expanded = albumMenu, onDismissRequest = { albumMenu = false }) {
                                    albums.drop(1).filter { it != photo.albumName }.forEach { album ->
                                        DropdownMenuItem(text = { Text(album) }, onClick = { onMove(photo, album); albumMenu = false; selectedPhoto = null })
                                    }
                                }
                            }
                            TextButton(onClick = { confirmDelete = photo }) { Text("Удалить") }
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

fun isGalleryVideo(path: String) =
    path.substringAfterLast('.').lowercase() in setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v")
