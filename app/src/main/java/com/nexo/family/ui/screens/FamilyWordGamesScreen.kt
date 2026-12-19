package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.data.FamilyWordGameRules
import com.nexo.family.model.FamilyMember
import com.nexo.family.model.FamilyWordGameRoom
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun FamilyWordGamesScreen(
    familyId: String?,
    currentUserId: String,
    familyMembers: List<FamilyMember>,
    rooms: List<FamilyWordGameRoom>,
    activeRoom: FamilyWordGameRoom?,
    isLoading: Boolean,
    error: String?,
    onLoadRooms: () -> Unit,
    onCreateRoom: (String) -> Unit,
    onOpenRoom: (String) -> Unit,
    onJoinRoom: (String) -> Unit,
    onRefreshRoom: (String) -> Unit,
    onSubmitAnswer: (String, String, String) -> Unit,
    onSubmitWord: (String, String) -> Unit,
    onCloseRoom: () -> Unit,
    onBackToGames: () -> Unit
) {
    LaunchedEffect(familyId) { if (!familyId.isNullOrBlank()) onLoadRooms() }
    LaunchedEffect(activeRoom?.id, activeRoom?.status) {
        val id = activeRoom?.id ?: return@LaunchedEffect
        if (activeRoom?.status == "finished" || activeRoom?.status == "cancelled") return@LaunchedEffect
        while (true) { delay(1800); onRefreshRoom(id) }
    }
    if (activeRoom != null) {
        FamilyWordRoomScreen(activeRoom, currentUserId, familyMembers, error, onCloseRoom, onJoinRoom, onSubmitAnswer, onSubmitWord)
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackToGames) { Icon(Icons.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary) }
            Column(Modifier.weight(1f)) {
                Text("Игры всей семьи", color = NexoColors.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Общие партии для родных и близких", color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
        }
        if (familyId.isNullOrBlank()) {
            NexoCard { Text("Сначала создайте семью или присоединитесь к ней.", color = NexoColors.TextSecondary) }
        } else {
            NexoCard(containerColor = NexoColors.Turquoise.copy(alpha = 0.10f), borderColor = NexoColors.Turquoise.copy(alpha = 0.35f)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, null, tint = NexoColors.Turquoise, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Одна комната — вся семья", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text("От 1 до 20 участников. Начните партию сами, а родные смогут присоединиться позже. В «Словах» игроки ходят по очереди.", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
            Text("Новая игра", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            FamilyWordLaunchCard("Кроссворд · Наш дом", "Большая сетка 11×11, 13 слов про дом и быт. Решайте всей семьёй.", "Начать игру", { onCreateRoom("family_crossword_03") })
            FamilyWordLaunchCard("Кроссворд · Природа", "15 слов: леса, реки, небо и погода. Подсказки открывают всем сразу.", "Начать игру", { onCreateRoom("family_crossword_04") })
            FamilyWordLaunchCard("Кроссворд · Вкусное", "13 слов о еде и кухне — от борща до пельменей.", "Начать игру", { onCreateRoom("family_crossword_05") })
            FamilyWordLaunchCard("Сканворд · Животные", "12 слов про зверей и птиц. Одному или вместе.", "Начать игру", { onCreateRoom("family_scanword_03") })
            FamilyWordLaunchCard("Мини-кроссворд · выпуск 1", "Начните решать сами — семья сможет подключиться к вашей сетке позже.", "Начать игру", { onCreateRoom("family_crossword_01") })
            FamilyWordLaunchCard("Мини-кроссворд · выпуск 2", "Ещё одна сетка. Можно играть одному или вместе.", "Начать игру", { onCreateRoom("family_crossword_02") })
            FamilyWordLaunchCard("Мини-сканворд · выпуск 1", "Разгадывайте самостоятельно и приглашайте близких.", "Начать игру", { onCreateRoom("family_scanword_01") })
            FamilyWordLaunchCard("Мини-сканворд · выпуск 2", "Можно продолжить одному или подключить семью.", "Начать игру", { onCreateRoom("family_scanword_02") })
            FamilyWordLaunchCard("Слова", "Начните цепочку сами. Когда подключатся близкие, ход будет переходить по очереди.", "Начать игру", { onCreateRoom("family_words_chain_01") })

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Семейные комнаты", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onLoadRooms, enabled = !isLoading) { Icon(Icons.Rounded.Refresh, "Обновить", tint = NexoColors.Turquoise) }
            }
            if (isLoading) CircularProgressIndicator(color = NexoColors.Turquoise, modifier = Modifier.size(26.dp))
            if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            if (rooms.isEmpty() && !isLoading) Text("Открытых партий пока нет.", color = NexoColors.TextSecondary, fontSize = 13.sp)
            rooms.forEach { room ->
                val state = remember(room.stateJson) { JSONObject(room.stateJson) }
                val array = state.optJSONArray("members") ?: JSONArray()
                val memberIds = List(array.length()) { array.optString(it) }
                val mine = currentUserId in memberIds
                val title = JSONObject(room.puzzleJson).optString("title", "Семейная игра")
                val label = when (room.gameType) { "crossword" -> "Кроссворд"; "scanword" -> "Сканворд"; else -> "Слова" }
                NexoCard {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(label + " · " + title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(memberIds.size.toString() + " участн. · " + if (room.status == "waiting") "ожидает старта" else if (room.status == "finished") "завершена" else if (memberIds.size == 1) "идёт один · можно присоединиться" else "идёт игра", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Button(onClick = { if (mine) onOpenRoom(room.id) else onJoinRoom(room.id) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise)) {
                            Text(if (mine) "Открыть" else "Присоединиться")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyWordLaunchCard(title: String, description: String, button: String, onClick: () -> Unit) {
    NexoCard {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = NexoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(description, color = NexoColors.TextSecondary, fontSize = 12.sp)
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise)) { Text(button) }
        }
    }
}

private data class FamilyClue(val id: String, val number: Int, val direction: String, val row: Int, val col: Int, val length: Int, val text: String)

@Composable
private fun FamilyWordRoomScreen(
    room: FamilyWordGameRoom,
    currentUserId: String,
    familyMembers: List<FamilyMember>,
    error: String?,
    onBack: () -> Unit,
    onJoin: (String) -> Unit,
    onSubmitAnswer: (String, String, String) -> Unit,
    onSubmitWord: (String, String) -> Unit
) {
    val puzzle = remember(room.puzzleJson) { JSONObject(room.puzzleJson) }
    val state = remember(room.stateJson) { JSONObject(room.stateJson) }
    val clues = remember(room.puzzleJson) {
        val a = puzzle.optJSONArray("entries") ?: JSONArray()
        List(a.length()) { i ->
            val x = a.getJSONObject(i)
            FamilyClue(x.optString("id"), x.optInt("number"), x.optString("direction"), x.optInt("row"), x.optInt("col"), x.optInt("length"), x.optString("clue"))
        }
    }
    val answers = remember(room.stateJson) { state.optJSONObject("answers") ?: JSONObject() }
    val memberArray = remember(room.stateJson) { state.optJSONArray("members") ?: JSONArray() }
    val memberIds = remember(room.stateJson) { List(memberArray.length()) { memberArray.optString(it) } }
    val scores = remember(room.stateJson) { state.optJSONObject("scores") ?: JSONObject() }
    val names = remember(familyMembers) { familyMembers.associate { it.id to it.name } }
    val mine = currentUserId in memberIds
    val isWords = room.gameType == "words"
    val lastLetter = state.optString("last_letter", "К").firstOrNull() ?: 'К'
    val words = remember(room.stateJson) {
        val a = state.optJSONArray("words") ?: JSONArray()
        List(a.length()) { i ->
            val x = a.optJSONObject(i) ?: JSONObject()
            x.optString("word") to x.optString("user_id")
        }
    }
    var selectedId by remember(room.id) { mutableStateOf(clues.firstOrNull()?.id.orEmpty()) }
    var answer by remember(room.id, selectedId) { mutableStateOf("") }
    var word by remember(room.id) { mutableStateOf("") }
    val usedWords = words.map { it.first }.toSet()
    val myTurn = room.currentTurnUserId == currentUserId
    val selected = clues.firstOrNull { it.id == selectedId && !answers.has(it.id) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary) }
            Column(Modifier.weight(1f)) {
                Text(puzzle.optString("title", "Семейная игра"), color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(memberIds.size.toString() + " участников", color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
        }
        NexoCard {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(when (room.status) {
                    "waiting" -> "Можно начать после подключения участника"
                    "active" -> when {
                        isWords -> "Ход: " + (room.currentTurnUserId?.let { names[it] } ?: "участник")
                        memberIds.size == 1 -> "Вы играете один · семья может присоединиться позже"
                        else -> "Общая игра семьи"
                    }
                    "finished" -> "Игра завершена"
                    else -> if (isWords) "Ход: " + (room.currentTurnUserId?.let { names[it] } ?: "участник") else "Общая головоломка команды"
                }, color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
                Text("Участники: " + memberIds.mapIndexed { i, id -> names[id] ?: "Участник " + (i + 1) }.joinToString(", "), color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
        }
        if (!mine) {
            Button(onClick = { onJoin(room.id) }, modifier = Modifier.fillMaxWidth()) { Text("Присоединиться") }
        } else if (isWords) {
            Text("Следующее слово на букву «" + lastLetter + "»", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
            words.forEachIndexed { i, pair ->
                NexoCard {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text((i + 1).toString() + ".", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(pair.first, color = NexoColors.TextPrimary, modifier = Modifier.weight(1f))
                        Text(names[pair.second] ?: "Участник", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            if (room.status == "active") {
                OutlinedTextField(word, { word = it }, label = { Text("Ваше слово") }, singleLine = true, enabled = myTurn, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onSubmitWord(room.id, word); word = "" }, enabled = myTurn && FamilyWordGameRules.isValidChainMove(word, lastLetter, usedWords), modifier = Modifier.fillMaxWidth()) {
                    Text(if (myTurn) "Отправить слово" else "Ожидайте своего хода")
                }
            }
        } else {
            FamilyWordGrid(puzzle, clues, answers)
            Text("Открыто " + clues.count { answers.has(it.id) } + " из " + clues.size + " слов", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
            clues.forEach { clue ->
                val solved = answers.has(clue.id)
                NexoCard(onClick = { if (!solved && room.status == "active") { selectedId = clue.id; answer = "" } }) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(clue.number.toString() + ". " + if (clue.direction == "down") "По вертикали" else "По горизонтали", color = NexoColors.Turquoise, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(clue.text, color = NexoColors.TextPrimary, fontSize = 13.sp)
                        if (solved) Text("Ответ: " + answers.optString(clue.id), color = NexoColors.TextSecondary, fontSize = 12.sp)
                        else if (selectedId == clue.id) Text("Выбрана подсказка", color = NexoColors.Turquoise, fontSize = 11.sp)
                    }
                }
            }
            if (room.status == "active" && selected != null) {
                OutlinedTextField(answer, { answer = it }, label = { Text("Ответ №" + selected.number) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onSubmitAnswer(room.id, selected.id, answer); answer = "" }, enabled = answer.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Проверить ответ") }
            }
        }
        Text("Очки участников", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
        memberIds.forEachIndexed { i, id ->
            Text((names[id] ?: "Участник " + (i + 1)) + " — " + scores.optInt(id, 0), color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
        if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    }
}

@Composable
private fun FamilyWordGrid(puzzle: JSONObject, clues: List<FamilyClue>, answers: JSONObject) {
    val rows = puzzle.optInt("rows", 5).coerceIn(1, 9)
    val cols = puzzle.optInt("cols", 5).coerceIn(1, 9)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        repeat(rows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(cols) { col ->
                    val owner = clues.firstOrNull { c ->
                        if (c.direction == "down") col == c.col && row in c.row until c.row + c.length
                        else row == c.row && col in c.col until c.col + c.length
                    }
                    val letter = clues.firstNotNullOfOrNull { c ->
                        val value = answers.optString(c.id, "")
                        if (value.isBlank()) null else {
                            val offset = if (c.direction == "down" && col == c.col && row in c.row until c.row + c.length) row - c.row
                            else if (c.direction != "down" && row == c.row && col in c.col until c.col + c.length) col - c.col
                            else -1
                            value.getOrNull(offset)?.toString()
                        }
                    }.orEmpty()
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(4.dp)).background(if (owner == null) Color.Transparent else NexoColors.GraphiteCard), contentAlignment = Alignment.Center) {
                        if (owner != null) Text(letter, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
