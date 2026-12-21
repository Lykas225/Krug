package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import org.json.JSONObject

private val solvedGreen = Color(0xFF2FB36A)

private fun cellsOf(clue: FamilyClue): List<Pair<Int, Int>> =
    (0 until clue.length).map { if (clue.direction == "down") (clue.row + it) to clue.col else clue.row to (clue.col + it) }

/**
 * Игровое поле кроссворда и сканворда: нажимайте клетку, печатайте буквы на встроенной клавиатуре.
 * Когда слово набрано целиком, оно отправляется на проверку автоматически.
 */
@Composable
internal fun CrosswordBoard(
    roomId: String,
    rows: Int,
    cols: Int,
    clues: List<FamilyClue>,
    answers: JSONObject,
    active: Boolean,
    error: String?,
    onSubmit: (String, String) -> Unit
) {
    var selectedId by remember(roomId) { mutableStateOf(clues.firstOrNull { !answers.has(it.id) }?.id ?: clues.firstOrNull()?.id.orEmpty()) }
    val selected = clues.firstOrNull { it.id == selectedId }

    // буквы уже решённых слов по клеткам
    val solved = remember(answers.toString(), clues) {
        val map = HashMap<Pair<Int, Int>, Char>()
        clues.forEach { clue ->
            val word = answers.optString(clue.id, "")
            if (word.isNotBlank()) cellsOf(clue).forEachIndexed { i, cell -> word.getOrNull(i)?.let { map[cell] = it.uppercaseChar() } }
        }
        map
    }
    val starts = remember(clues) {
        val map = HashMap<Pair<Int, Int>, MutableList<Int>>()
        clues.forEach { map.getOrPut(it.row to it.col) { mutableListOf() }.add(it.number) }
        map
    }

    var typed by remember(roomId, selectedId) { mutableStateOf("") }
    val selectedCells = selected?.let { cellsOf(it) }.orEmpty()
    val blanks = selectedCells.count { it !in solved }
    val isSelectedSolved = selected != null && answers.has(selected.id)
    val allDone = clues.isNotEmpty() && clues.all { answers.has(it.id) }

    // слово набрано целиком: отправляем и сбрасываем набор, если оно не принято
    LaunchedEffect(typed, selectedId) {
        val clue = selected ?: return@LaunchedEffect
        if (!active || isSelectedSolved || blanks == 0 || typed.length != blanks) return@LaunchedEffect
        var index = 0
        val full = buildString { selectedCells.forEach { cell -> append(solved[cell] ?: typed[index++]) } }
        onSubmit(clue.id, full)
        delay(1600)
        typed = ""
    }

    fun select(row: Int, col: Int) {
        val covering = clues.filter { (row to col) in cellsOf(it) }
        if (covering.isEmpty()) return
        val current = covering.firstOrNull { it.id == selectedId }
        selectedId = if (current != null && covering.size > 1) covering.first { it.id != selectedId }.id
        else (covering.firstOrNull { !answers.has(it.id) } ?: covering.first()).id
    }

    fun step(delta: Int) {
        val open = clues.filter { !answers.has(it.id) }
        if (open.isEmpty()) return
        val now = open.indexOfFirst { it.id == selectedId }
        selectedId = open[(if (now < 0) 0 else (now + delta + open.size) % open.size)].id
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val gap = 2.dp
            val size = minOf(40.dp, (maxWidth - gap * (cols - 1)) / cols)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                repeat(rows) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(cols) { col ->
                            val cell = row to col
                            val used = clues.any { cell in cellsOf(it) }
                            val inSelected = cell in selectedCells
                            val position = selectedCells.indexOf(cell)
                            val typedLetter = if (inSelected && cell !in solved) {
                                val order = selectedCells.take(position).count { it !in solved }
                                typed.getOrNull(order)
                            } else null
                            val letter = solved[cell] ?: typedLetter
                            val isCursor = inSelected && cell !in solved && selectedCells.take(position).count { it !in solved } == typed.length
                            Box(
                                Modifier.size(size).clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            !used -> Color.Transparent
                                            isCursor -> NexoColors.Turquoise.copy(alpha = 0.55f)
                                            inSelected -> NexoColors.Turquoise.copy(alpha = 0.28f)
                                            cell in solved -> solvedGreen.copy(alpha = 0.22f)
                                            else -> NexoColors.GraphiteCard
                                        }
                                    )
                                    .then(if (used) Modifier.border(1.dp, NexoColors.CardBorder, RoundedCornerShape(4.dp)).clickable { select(row, col) } else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                if (used) {
                                    starts[cell]?.let { numbers ->
                                        Text(
                                            numbers.joinToString("/"),
                                            Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 1.dp),
                                            fontSize = 8.sp, color = NexoColors.TextSecondary
                                        )
                                    }
                                    Text(
                                        letter?.toString() ?: "",
                                        color = if (cell in solved) solvedGreen else NexoColors.TextPrimary,
                                        fontWeight = FontWeight.Bold, fontSize = (size.value * 0.5f).sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Решено ${clues.count { answers.has(it.id) }} из ${clues.size} слов",
            color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 13.sp
        )
        if (allDone) {
            Text("🎉 Кроссворд решён! Отличная работа!", color = solvedGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        } else if (selected != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NexoColors.GraphiteElevated).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { step(-1) }) { Text("◀") }
                Column(Modifier.weight(1f)) {
                    Text(
                        "${selected.number} ${if (selected.direction == "down") "↓ по вертикали" else "→ по горизонтали"} · ${selected.length} букв",
                        color = NexoColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                    Text(selected.text, color = NexoColors.TextPrimary, fontSize = 15.sp)
                }
                TextButton(onClick = { step(1) }) { Text("▶") }
            }
            if (active && !isSelectedSolved) {
                RuKeyboard(
                    colors = emptyMap(),
                    onKey = { ch -> if (typed.length < blanks) typed += ch },
                    onDelete = { typed = typed.dropLast(1) }
                )
            }
        }
        if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)

        listOf("По горизонтали" to "across", "По вертикали" to "down").forEach { (title, direction) ->
            val list = clues.filter { (it.direction == "down") == (direction == "down") }
            if (list.isNotEmpty()) {
                Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                list.forEach { clue ->
                    val done = answers.has(clue.id)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (clue.id == selectedId) NexoColors.Turquoise.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable(enabled = active) { selectedId = clue.id }.padding(vertical = 6.dp, horizontal = 6.dp)
                    ) {
                        Text("${clue.number}.", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(28.dp))
                        Text(
                            clue.text + if (done) " — " + answers.optString(clue.id) else " (${clue.length})",
                            color = if (done) solvedGreen else NexoColors.TextPrimary, fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
