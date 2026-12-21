package com.nexo.family.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.FamilyEvent
import com.nexo.family.model.FamilyTask
import com.nexo.family.model.ShoppingItem
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.NexoEmptyState
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class EventsSubTab(val label: String) {
    CALENDAR("Календарь"),
    SHOPPING("Покупки"),
    TASKS("Задачи"),
    TOOLS("Инструменты")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    events: List<FamilyEvent>,
    shoppingList: List<ShoppingItem>,
    tasks: List<FamilyTask>,
    locationSharingEnabled: Boolean,
    onAddEvent: (title: String, date: String, time: String, location: String) -> Unit,
    onToggleEventConfirm: (String) -> Unit,
    onToggleShopping: (String) -> Unit,
    onAddShopping: (String) -> Unit,
    onDeleteShopping: (String) -> Unit,
    onAddTask: (title: String, assignee: String, deadline: String) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleLocationSharing: (Boolean) -> Unit,
    onRefresh: () -> Unit
) {
    var activeSubTab by remember { mutableStateOf(EventsSubTab.CALENDAR) }
    var newProductText by remember { mutableStateOf("") }
    var newTaskText by remember { mutableStateOf("") }
    var newTaskRepeat by remember { mutableStateOf("На этой неделе") }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var shoppingFilter by remember { mutableStateOf("Все") }
    var taskFilter by remember { mutableStateOf("Все") }
    var eventSearch by remember { mutableStateOf("") }
    var shoppingSearch by remember { mutableStateOf("") }
    var taskSearch by remember { mutableStateOf("") }
    val visibleEvents = events.filter { event ->
        val query = eventSearch.trim()
        query.isEmpty() || listOf(event.title, event.dateLabel, event.timeLabel, event.location, event.organizer)
            .any { it.contains(query, ignoreCase = true) }
    }
    val visibleShoppingList = shoppingList.filter { item ->
        val matchesFilter = when (shoppingFilter) {
            "К покупке" -> !item.isBought
            "Куплено" -> item.isBought
            else -> true
        }
        matchesFilter && (shoppingSearch.isBlank() || item.title.contains(shoppingSearch.trim(), ignoreCase = true) || item.category.contains(shoppingSearch.trim(), ignoreCase = true))
    }
    val visibleTasks = tasks.filter { task ->
        val matchesFilter = when (taskFilter) {
            "В работе" -> !task.isDone
            "Выполнено" -> task.isDone
            else -> true
        }
        matchesFilter && (taskSearch.isBlank() || task.title.contains(taskSearch.trim(), ignoreCase = true) || task.assignee.contains(taskSearch.trim(), ignoreCase = true) || task.deadline.contains(taskSearch.trim(), ignoreCase = true))
    }
    val scope = rememberCoroutineScope()
    val refreshEvents = {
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
        onRefresh = refreshEvents,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Семейные события",
                    color = NexoColors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Общие планы, покупки и задачи семьи",
                    color = NexoColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EventsStatCard(
                    value = events.size.toString(),
                    label = "События",
                    modifier = Modifier.weight(1f)
                )
                EventsStatCard(
                    value = shoppingList.count { !it.isBought }.toString(),
                    label = "Купить",
                    modifier = Modifier.weight(1f)
                )
                EventsStatCard(
                    value = tasks.count { !it.isDone }.toString(),
                    label = "Задачи",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EventsSubTab.entries) { subTab ->
                        val selected = activeSubTab == subTab
                        FilterChip(
                            selected = selected,
                            onClick = { activeSubTab = subTab },
                            label = {
                                Text(
                                    text = subTab.label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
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
                IconButton(
                    onClick = refreshEvents,
                    enabled = !isRefreshing
                ) {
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
            }
        }

        when (activeSubTab) {
            EventsSubTab.CALENDAR -> {
                item {
                    Button(
                        onClick = { showAddEventDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoColors.Turquoise,
                            contentColor = NexoColors.OnAccent
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Добавить семейное событие", fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    OutlinedTextField(
                        value = eventSearch,
                        onValueChange = { eventSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Поиск по событиям, месту и организатору…", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (eventSearch.isNotEmpty()) IconButton(onClick = { eventSearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
                item { SectionLabel("Ближайшие события", "${visibleEvents.size} из ${events.size}") }
                if (events.isEmpty()) {
                    item {
                        Text("Событий пока нет. Создайте первое!", color = NexoColors.TextSecondary, fontSize = 13.sp)
                    }
                }
                if (events.isNotEmpty() && visibleEvents.isEmpty()) {
                    item {
                        Column {
                            Text("По вашему запросу ничего не найдено", color = NexoColors.TextSecondary, fontSize = 13.sp)
                            TextButton(onClick = { eventSearch = "" }) {
                                Text("Сбросить поиск", color = NexoColors.Turquoise)
                            }
                        }
                    }
                }
                items(visibleEvents, key = { it.id }) { event ->
                    NexoCard {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = NexoColors.Turquoise)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(event.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("${event.dateLabel} • ${event.timeLabel}", color = NexoColors.Turquoise, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Место: ${event.location}", color = NexoColors.TextSecondary, fontSize = 13.sp)
                            Text("Организатор: ${event.organizer} • Идут: ${event.confirmedCount}", color = NexoColors.TextSecondary, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { onToggleEventConfirm(event.id) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (event.isConfirmedByMe) NexoColors.SuccessGreen.copy(alpha = 0.2f) else NexoColors.GraphiteElevated,
                                    contentColor = if (event.isConfirmedByMe) NexoColors.SuccessGreen else NexoColors.TextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (event.isConfirmedByMe) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (event.isConfirmedByMe) "Участие подтверждено" else "Подтвердить участие", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            EventsSubTab.SHOPPING -> {
                item {
                    OutlinedTextField(
                        value = shoppingSearch,
                        onValueChange = { shoppingSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Поиск в списке покупок…", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (shoppingSearch.isNotEmpty()) IconButton(onClick = { shoppingSearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newProductText,
                            onValueChange = { newProductText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Добавить в список покупок…", color = NexoColors.TextSecondary, fontSize = 14.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NexoColors.GraphiteCard,
                                unfocusedContainerColor = NexoColors.GraphiteCard,
                                focusedBorderColor = NexoColors.Turquoise,
                                unfocusedBorderColor = NexoColors.CardBorder,
                                focusedTextColor = NexoColors.TextPrimary,
                                unfocusedTextColor = NexoColors.TextPrimary
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                onAddShopping(newProductText.trim())
                                newProductText = ""
                            },
                            enabled = newProductText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = NexoColors.Turquoise,
                                contentColor = NexoColors.OnAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Добавить")
                        }
                    }
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Разово" to "На этой неделе", "Каждый день" to "Каждый день", "Каждую неделю" to "Каждую неделю", "Каждый месяц" to "Каждый месяц").forEach { (label, value) ->
                            FilterChip(selected = newTaskRepeat == value, onClick = { newTaskRepeat = value }, label = { Text(label) })
                        }
                    }
                }
                item { SectionLabel("Общий список покупок", "${shoppingList.count { !it.isBought }} осталось") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Все", "К покупке", "Куплено")) { filter ->
                            FilterChip(
                                selected = shoppingFilter == filter,
                                onClick = { shoppingFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                }
                if (shoppingList.isEmpty()) {
                    item {
                        NexoEmptyState(
                            icon = Icons.Rounded.ShoppingCart,
                            title = "Список покупок пуст",
                            subtitle = "Добавьте продукты или вещи, которые нужно купить"
                        )
                    }
                }
                if (shoppingList.isNotEmpty() && visibleShoppingList.isEmpty()) {
                    item {
                        Column {
                            Text("В этой категории пока нет покупок", color = NexoColors.TextSecondary, fontSize = 13.sp)
                            TextButton(onClick = {
                                shoppingSearch = ""
                                shoppingFilter = "Все"
                            }) {
                                Text("Сбросить поиск и фильтр", color = NexoColors.Turquoise)
                            }
                        }
                    }
                }
                items(visibleShoppingList, key = { it.id }) { item ->
                    NexoCard(onClick = { onToggleShopping(item.id) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isBought,
                                onCheckedChange = { onToggleShopping(item.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = NexoColors.SuccessGreen,
                                    checkmarkColor = NexoColors.OnAccent
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = if (item.isBought) NexoColors.TextSecondary else NexoColors.TextPrimary,
                                    textDecoration = if (item.isBought) TextDecoration.LineThrough else TextDecoration.None,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(item.category, color = NexoColors.TextSecondary, fontSize = 11.sp)
                            }
                            IconButton(onClick = { onDeleteShopping(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = NexoColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            EventsSubTab.TASKS -> {
                item {
                    OutlinedTextField(
                        value = taskSearch,
                        onValueChange = { taskSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Поиск по задачам и ответственным…", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (taskSearch.isNotEmpty()) IconButton(onClick = { taskSearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Новая семейная задача…", color = NexoColors.TextSecondary, fontSize = 14.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NexoColors.GraphiteCard,
                                unfocusedContainerColor = NexoColors.GraphiteCard,
                                focusedBorderColor = NexoColors.Turquoise,
                                unfocusedBorderColor = NexoColors.CardBorder,
                                focusedTextColor = NexoColors.TextPrimary,
                                unfocusedTextColor = NexoColors.TextPrimary
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                onAddTask(newTaskText.trim(), "Семья", newTaskRepeat)
                                newTaskText = ""
                            },
                            enabled = newTaskText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = NexoColors.Turquoise,
                                contentColor = NexoColors.OnAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Добавить")
                        }
                    }
                }
                item { SectionLabel("Семейные задачи", "${tasks.count { !it.isDone }} в работе") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Все", "В работе", "Выполнено")) { filter ->
                            FilterChip(
                                selected = taskFilter == filter,
                                onClick = { taskFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                }
                if (tasks.isEmpty()) {
                    item {
                        NexoEmptyState(
                            icon = Icons.Rounded.TaskAlt,
                            title = "Задач пока нет",
                            subtitle = "Добавьте семейное дело, чтобы распределить планы"
                        )
                    }
                }
                if (tasks.isNotEmpty() && visibleTasks.isEmpty()) {
                    item {
                        Column {
                            Text("В этой категории пока нет задач", color = NexoColors.TextSecondary, fontSize = 13.sp)
                            TextButton(onClick = {
                                taskSearch = ""
                                taskFilter = "Все"
                            }) {
                                Text("Сбросить поиск и фильтр", color = NexoColors.Turquoise)
                            }
                        }
                    }
                }
                items(visibleTasks, key = { it.id }) { task ->
                    NexoCard(onClick = { onToggleTask(task.id) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (task.isDone) Icons.Rounded.TaskAlt else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (task.isDone) NexoColors.SuccessGreen else NexoColors.TextSecondary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    color = if (task.isDone) NexoColors.TextSecondary else NexoColors.TextPrimary,
                                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text("Ответственный: ${task.assignee} • ${task.deadline}", color = NexoColors.TextSecondary, fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = NexoColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            EventsSubTab.TOOLS -> {
                item { SectionLabel("Семейные объявления") }
                item {
                    NexoCard(borderColor = NexoColors.Purple.copy(alpha = 0.45f)) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = NexoColors.Purple, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Синхронизация активна", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(Modifier.height(4.dp))
                                Text("Календарь, список покупок и задачи синхронизируются между всеми участниками семьи через Supabase.", color = NexoColors.TextSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                }
                item { SectionLabel("Добровольная геолокация") }
                item {
                    NexoCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Делиться местоположением", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("Только по вашему желанию, можно отключить в любой момент", color = NexoColors.TextSecondary, fontSize = 12.sp)
                            }
                            Switch(
                                checked = locationSharingEnabled,
                                onCheckedChange = onToggleLocationSharing,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NexoColors.OnAccent,
                                    checkedTrackColor = NexoColors.Turquoise
                                )
                            )
                        }
                    }
                }
            }
        }

    }
    }

    if (showAddEventDialog) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("Воскресенье") }
        var time by remember { mutableStateOf("18:00") }
        var location by remember { mutableStateOf("Дом") }

        AlertDialog(
            onDismissRequest = { showAddEventDialog = false },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Новое событие", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название") },
                        placeholder = { Text("Например: Семейный ужин") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Дата") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("Время") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Место") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddEvent(title.trim(), date.trim(), time.trim(), location.trim())
                        showAddEventDialog = false
                    },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoColors.Turquoise,
                        contentColor = NexoColors.OnAccent
                    )
                ) {
                    Text("Создать", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddEventDialog = false }) {
                    Text("Отмена", color = NexoColors.TextSecondary)
                }
            }
        )
    }
}


@Composable
private fun EventsStatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = NexoColors.GraphiteElevated,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            NexoColors.CardBorder.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = NexoColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = NexoColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

