package com.nexo.family.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors
import kotlin.math.abs
import kotlinx.coroutines.delay

private val buttonPurple = Color(0xFF7C5CFF)

@Composable
private fun MoreHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary) }
        Text(title, color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------- Память

private val memorySymbols = listOf("🐶", "🐱", "🦊", "🐼", "🐸", "🦁", "🐧", "🐙")

@Composable
fun MemoryGame(onBack: () -> Unit, twoPlayers: Boolean) {
    var restart by remember { mutableStateOf(0) }
    val cards = remember(restart) { (memorySymbols + memorySymbols).shuffled() }
    var flipped by remember(restart) { mutableStateOf(listOf<Int>()) }
    var matched by remember(restart) { mutableStateOf(setOf<Int>()) }
    var moves by remember(restart) { mutableStateOf(0) }
    var player by remember(restart) { mutableStateOf(0) }
    val scores = remember(restart) { mutableStateListOf(0, 0) }
    val finished = matched.size == cards.size

    LaunchedEffect(flipped) {
        if (flipped.size == 2) {
            delay(800)
            val (a, b) = flipped
            if (cards[a] == cards[b]) {
                matched = matched + a + b
                scores[player] = scores[player] + 1
            } else if (twoPlayers) {
                player = 1 - player
            }
            flipped = emptyList()
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MoreHeader("Память", onBack)
        Text(
            when {
                finished && twoPlayers -> when {
                    scores[0] > scores[1] -> "Победил игрок 1: ${scores[0]} : ${scores[1]}"
                    scores[1] > scores[0] -> "Победил игрок 2: ${scores[1]} : ${scores[0]}"
                    else -> "Ничья: ${scores[0]} : ${scores[1]}"
                }
                finished -> "Все пары найдены за $moves ходов!"
                twoPlayers -> "Ход игрока ${player + 1} · счёт ${scores[0]} : ${scores[1]}"
                else -> "Найдено пар: ${scores[0]} из ${cards.size / 2} · ходов: $moves"
            },
            color = NexoColors.TextPrimary, fontSize = 16.sp
        )
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 4) {
                    val index = row * 4 + col
                    val open = index in flipped || index in matched
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (index in matched) Color(0xFF2FB36A).copy(alpha = 0.35f) else if (open) NexoColors.GraphiteElevated else buttonPurple)
                            .clickable(enabled = !open && flipped.size < 2) {
                                flipped = flipped + index
                                if (flipped.size == 2) moves++
                            },
                        contentAlignment = Alignment.Center
                    ) { Text(if (open) cards[index] else "?", fontSize = 30.sp, color = Color.White) }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = { restart++ }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = buttonPurple)) {
            Text("Новая игра", color = Color.White)
        }
    }
}

// ---------------------------------------------------------------- 2048

private fun slideLine(line: List<Int>): Pair<List<Int>, Int> {
    val nums = line.filter { it != 0 }
    val out = mutableListOf<Int>()
    var gained = 0
    var i = 0
    while (i < nums.size) {
        if (i + 1 < nums.size && nums[i] == nums[i + 1]) {
            out.add(nums[i] * 2); gained += nums[i] * 2; i += 2
        } else { out.add(nums[i]); i++ }
    }
    while (out.size < 4) out.add(0)
    return out to gained
}

/** dir: 0 — влево, 1 — вправо, 2 — вверх, 3 — вниз. */
private fun moveBoard(board: List<Int>, dir: Int): Pair<List<Int>, Int> {
    val result = board.toMutableList()
    var gained = 0
    for (k in 0 until 4) {
        val cells = (0 until 4).map {
            when (dir) { 0 -> k * 4 + it; 1 -> k * 4 + (3 - it); 2 -> it * 4 + k; else -> (3 - it) * 4 + k }
        }
        val (line, g) = slideLine(cells.map { board[it] })
        gained += g
        cells.forEachIndexed { j, pos -> result[pos] = line[j] }
    }
    return result to gained
}

private fun spawn(board: List<Int>): List<Int> {
    val empty = board.indices.filter { board[it] == 0 }
    if (empty.isEmpty()) return board
    val copy = board.toMutableList()
    copy[empty.random()] = if (kotlin.random.Random.nextInt(10) == 0) 4 else 2
    return copy
}

private fun tileColor(value: Int): Color = when (value) {
    0 -> Color(0xFF3A4152)
    2 -> Color(0xFF4DA3FF)
    4 -> Color(0xFF2F9BFF)
    8 -> Color(0xFF2FB36A)
    16 -> Color(0xFF8BC34A)
    32 -> Color(0xFFFFC83D)
    64 -> Color(0xFFFF9800)
    128 -> Color(0xFFFF5C7A)
    256 -> Color(0xFFE040FB)
    512 -> Color(0xFF7C5CFF)
    else -> Color(0xFFFF3D3D)
}

@Composable
fun Game2048(onBack: () -> Unit) {
    var board by remember { mutableStateOf(spawn(spawn(List(16) { 0 }))) }
    var score by remember { mutableStateOf(0) }
    var best by remember { mutableStateOf(0) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    val over = (0..3).all { moveBoard(board, it).first == board }

    fun swipe(dir: Int) {
        val (next, gained) = moveBoard(board, dir)
        if (next != board) {
            board = spawn(next)
            score += gained
            if (score > best) best = score
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MoreHeader("2048", onBack)
        Text("Очки: $score · рекорд: $best", color = NexoColors.TextPrimary, fontSize = 16.sp)
        Text(
            if (over) "Ходов больше нет. Попробуйте ещё раз!" else "Проводите пальцем по полю, чтобы сдвинуть плитки. Одинаковые числа складываются.",
            color = NexoColors.TextSecondary, fontSize = 13.sp
        )
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(NexoColors.GraphiteCard).padding(8.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { drag = Offset.Zero },
                        onDragEnd = {
                            if (abs(drag.x) > 40f || abs(drag.y) > 40f) {
                                if (abs(drag.x) > abs(drag.y)) swipe(if (drag.x > 0) 1 else 0)
                                else swipe(if (drag.y > 0) 3 else 2)
                            }
                        }
                    ) { change, amount -> change.consume(); drag += amount }
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (row in 0 until 4) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 4) {
                        val value = board[row * 4 + col]
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(tileColor(value)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (value != 0) Text(value.toString(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (value < 100) 26.sp else if (value < 1000) 22.sp else 18.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { board = spawn(spawn(List(16) { 0 })); score = 0 },
            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = buttonPurple)
        ) { Text("Новая игра", color = Color.White) }
    }
}

// ---------------------------------------------------------------- Сапёр

private const val MINE_SIZE = 8
private const val MINE_COUNT = 10

private fun neighbours(index: Int): List<Int> {
    val r = index / MINE_SIZE; val c = index % MINE_SIZE
    val list = mutableListOf<Int>()
    for (dr in -1..1) for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val nr = r + dr; val nc = c + dc
        if (nr in 0 until MINE_SIZE && nc in 0 until MINE_SIZE) list.add(nr * MINE_SIZE + nc)
    }
    return list
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinesweeperGame(onBack: () -> Unit) {
    var restart by remember { mutableStateOf(0) }
    var mines by remember(restart) { mutableStateOf(setOf<Int>()) }
    var opened by remember(restart) { mutableStateOf(setOf<Int>()) }
    var flags by remember(restart) { mutableStateOf(setOf<Int>()) }
    var flagMode by remember(restart) { mutableStateOf(false) }
    var lost by remember(restart) { mutableStateOf(false) }
    val won = mines.isNotEmpty() && !lost && opened.size == MINE_SIZE * MINE_SIZE - MINE_COUNT
    val over = lost || won

    fun around(index: Int) = neighbours(index).count { it in mines }

    fun open(start: Int) {
        if (start in opened || start in flags) return
        var currentMines = mines
        if (currentMines.isEmpty()) {
            currentMines = (0 until MINE_SIZE * MINE_SIZE).filter { it != start }.shuffled().take(MINE_COUNT).toSet()
            mines = currentMines
        }
        if (start in currentMines) { lost = true; return }
        val seen = opened.toMutableSet()
        val stack = ArrayDeque<Int>()
        stack.add(start)
        while (stack.isNotEmpty()) {
            val cell = stack.removeLast()
            if (cell in seen || cell in flags) continue
            seen.add(cell)
            if (neighbours(cell).none { it in currentMines }) neighbours(cell).forEach { if (it !in seen) stack.add(it) }
        }
        opened = seen
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MoreHeader("Сапёр", onBack)
        Text(
            when {
                won -> "Победа! Все мины найдены."
                lost -> "Бум! Вы подорвались."
                else -> "Мин осталось: ${MINE_COUNT - flags.size} · нажмите клетку, чтобы открыть"
            },
            color = NexoColors.TextPrimary, fontSize = 16.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !flagMode, onClick = { flagMode = false }, label = { Text("Открыть") })
            FilterChip(selected = flagMode, onClick = { flagMode = true }, label = { Text("🚩 Флажок") })
        }
        for (row in 0 until MINE_SIZE) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (col in 0 until MINE_SIZE) {
                    val index = row * MINE_SIZE + col
                    val isOpen = index in opened
                    val isMine = index in mines
                    val showMine = lost && isMine
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    showMine -> Color(0xFFFF3D3D)
                                    isOpen -> NexoColors.GraphiteElevated
                                    else -> Color(0xFF2F9BFF)
                                }
                            )
                            .combinedClickable(
                                enabled = !over,
                                onClick = {
                                    if (flagMode) { if (!isOpen) flags = if (index in flags) flags - index else flags + index }
                                    else open(index)
                                },
                                onLongClick = { if (!isOpen) flags = if (index in flags) flags - index else flags + index }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val text = when {
                            showMine -> "💣"
                            isOpen -> around(index).let { if (it == 0) "" else it.toString() }
                            index in flags -> "🚩"
                            else -> ""
                        }
                        val color = when (text) {
                            "1" -> Color(0xFF4DA3FF); "2" -> Color(0xFF2FB36A); "3" -> Color(0xFFFF5C7A)
                            "4" -> Color(0xFF7C5CFF); else -> Color(0xFFFFC83D)
                        }
                        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = { restart++ }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = buttonPurple)) {
            Text("Новая игра", color = Color.White)
        }
    }
}
