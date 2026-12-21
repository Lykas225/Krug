package com.nexo.family.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors

private val keyBase = Color(0xFF5B6475)
private val keyGreen = Color(0xFF2FB36A)
private val keyYellow = Color(0xFFE0A800)
private val keyGray = Color(0xFF353B48)
private val accentPink = Color(0xFFFF5C7A)
private val accentBlue = Color(0xFF2F9BFF)

@Composable
private fun PartyHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary) }
        Text(title, color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun RuKeyboard(
    colors: Map<Char, Color>,
    onKey: (Char) -> Unit,
    onDelete: (() -> Unit)? = null,
    onEnter: (() -> Unit)? = null
) {
    val rows = listOf("ЙЦУКЕНГШЩЗХЪ", "ФЫВАПРОЛДЖЭ", "ЯЧСМИТЬБЮ")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (index == 2 && onEnter != null) KeyBox("OK", Modifier.weight(1.5f), accentBlue) { onEnter() }
                row.forEach { ch -> KeyBox(ch.toString(), Modifier.weight(1f), colors[ch] ?: keyBase) { onKey(ch) } }
                if (index == 2 && onDelete != null) KeyBox("⌫", Modifier.weight(1.5f), keyBase) { onDelete() }
            }
        }
    }
}

@Composable
private fun KeyBox(label: String, modifier: Modifier, color: Color, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(8.dp)).background(color).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

// ---------------------------------------------------------------- Угадай слово

private val wordPool = listOf("КНИГА", "ПОЧТА", "ЛОЖКА", "ШКОЛА", "ВЕТЕР", "ЗЕМЛЯ", "СТЕНА", "КРЫША", "ДВЕРЬ", "ЛАМПА", "КОШКА", "ГОРОД", "РЕЧКА", "ЦВЕТЫ", "ГРУША", "СЛИВА", "ЛИМОН", "САХАР", "ОГОНЬ", "ДОЖДЬ", "ВЕСНА", "ОСЕНЬ", "ТАНЕЦ", "ПЕСНЯ", "ПАРУС", "БЕРЕГ", "ВОЛНА", "РЫБАК", "ГРИБЫ", "ТРОПА", "КОВЕР", "ДИВАН", "ТАПКИ", "ШАПКА")

/** 0 — нет в слове, 1 — есть, но не на месте, 2 — на месте. */
private fun markGuess(guess: String, target: String): IntArray {
    val result = IntArray(5)
    val left = target.toMutableList()
    for (i in 0 until 5) if (guess[i] == target[i]) { result[i] = 2; left[i] = '_' }
    for (i in 0 until 5) if (result[i] == 0 && left.contains(guess[i])) { result[i] = 1; left[left.indexOf(guess[i])] = '_' }
    return result
}

@Composable
fun WordGuessGame(onBack: () -> Unit, twoPlayers: Boolean) {
    var target by remember { mutableStateOf(wordPool.random()) }
    val guesses = remember { mutableStateListOf<String>() }
    var current by remember { mutableStateOf("") }
    var winner by remember { mutableStateOf<Int?>(null) }
    val maxTries = if (twoPlayers) 8 else 6
    val finished = winner != null || guesses.size >= maxTries
    val player = guesses.size % 2

    val keyColors = remember(guesses.size) {
        val map = mutableMapOf<Char, Color>()
        guesses.forEach { g ->
            markGuess(g, target).forEachIndexed { i, mark ->
                val color = when (mark) { 2 -> keyGreen; 1 -> keyYellow; else -> keyGray }
                val old = map[g[i]]
                if (old == null || old == keyGray || (old == keyYellow && mark == 2)) map[g[i]] = color
            }
        }
        map.toMap()
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PartyHeader("Угадай слово", onBack)
        Text(
            when {
                winner != null -> if (twoPlayers) "Слово угадал игрок ${winner!! + 1}! Это «$target»." else "Верно! Это «$target»."
                finished -> "Попытки закончились. Загадано слово «$target»."
                twoPlayers -> "Ход игрока ${player + 1}. Угадайте слово из 5 букв."
                else -> "Угадайте слово из 5 букв. Попыток: ${maxTries - guesses.size}."
            },
            color = NexoColors.TextSecondary, fontSize = 14.sp
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            for (row in 0 until maxTries) {
                val text = when { row < guesses.size -> guesses[row]; row == guesses.size && !finished -> current; else -> "" }
                val marks = if (row < guesses.size) markGuess(guesses[row], target) else null
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 0 until 5) {
                        val bg = when (marks?.get(i)) { 2 -> keyGreen; 1 -> keyYellow; 0 -> keyGray; else -> NexoColors.GraphiteCard }
                        Box(Modifier.size(if (twoPlayers) 40.dp else 46.dp).clip(RoundedCornerShape(8.dp)).background(bg), contentAlignment = Alignment.Center) {
                            Text(text.getOrNull(i)?.toString() ?: "", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (finished) {
            Button(
                onClick = { target = wordPool.random(); guesses.clear(); current = ""; winner = null },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C5CFF))
            ) { Text("Новое слово", color = Color.White) }
        } else {
            RuKeyboard(
                colors = keyColors,
                onKey = { if (current.length < 5) current += it },
                onDelete = { current = current.dropLast(1) },
                onEnter = {
                    if (current.length == 5) {
                        val who = guesses.size % 2
                        guesses.add(current)
                        if (current == target) winner = who
                        current = ""
                    }
                }
            )
        }
    }
}

// ---------------------------------------------------------------- Виселица

private val hangmanWords = listOf(
    "Животные" to "ЖИРАФ",
    "Животные" to "ПИНГВИН",
    "Животные" to "КРОКОДИЛ",
    "Животные" to "ЧЕРЕПАХА",
    "Животные" to "ДЕЛЬФИН",
    "Животные" to "ОБЕЗЬЯНА",
    "Еда" to "БУТЕРБРОД",
    "Еда" to "ПЕЛЬМЕНИ",
    "Еда" to "МОРОЖЕНОЕ",
    "Еда" to "ШОКОЛАД",
    "Еда" to "ВАРЕНЬЕ",
    "Еда" to "КАРТОФЕЛЬ",
    "Еда" to "ПЕЧЕНЬЕ",
    "Дом" to "ХОЛОДИЛЬНИК",
    "Дом" to "ТЕЛЕВИЗОР",
    "Дом" to "ПЫЛЕСОС",
    "Дом" to "ЗЕРКАЛО",
    "Дом" to "ТЕЛЕФОН",
    "Дом" to "КАСТРЮЛЯ",
    "Природа" to "ВОДОПАД",
    "Природа" to "РАДУГА",
    "Природа" to "ПОДСОЛНУХ",
    "Природа" to "ОСТРОВ",
    "Природа" to "ВУЛКАН",
    "Природа" to "ПУСТЫНЯ",
    "Транспорт" to "ТРАМВАЙ",
    "Транспорт" to "ВЕЛОСИПЕД",
    "Транспорт" to "АВТОБУС",
    "Транспорт" to "ПАРОХОД",
    "Транспорт" to "МЕТРО",
    "Профессии" to "УЧИТЕЛЬ",
    "Профессии" to "ПОВАР",
    "Профессии" to "ПИЛОТ",
    "Профессии" to "ВРАЧ",
    "Профессии" to "СТРОИТЕЛЬ",
    "Профессии" to "ХУДОЖНИК"
)

@Composable
fun HangmanGame(onBack: () -> Unit, twoPlayers: Boolean) {
    var round by remember { mutableStateOf(0) }
    var word by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf(twoPlayers) }
    var secret by remember { mutableStateOf("") }
    var guessed by remember { mutableStateOf(setOf<Char>()) }
    val scores = remember { mutableStateListOf(0, 0) }
    var scored by remember { mutableStateOf(false) }

    fun startRound() {
        guessed = emptySet(); scored = false
        if (twoPlayers) { setup = true; secret = ""; word = "" }
        else { val pick = hangmanWords.random(); hint = pick.first; word = pick.second }
    }
    LaunchedEffect(Unit) { if (!twoPlayers) startRound() }

    val mistakes = guessed.count { it !in word }
    val won = word.isNotEmpty() && word.all { it in guessed }
    val lost = mistakes >= 6
    val setter = round % 2
    val guesser = 1 - setter

    LaunchedEffect(won, lost) {
        if (twoPlayers && !scored && (won || lost)) {
            scored = true
            if (won) scores[guesser] = scores[guesser] + 1 else scores[setter] = scores[setter] + 1
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PartyHeader("Виселица", onBack)
        if (twoPlayers) Text("Счёт: игрок 1 — ${scores[0]}, игрок 2 — ${scores[1]}", color = NexoColors.TextSecondary, fontSize = 14.sp)
        if (setup) {
            Text("Игрок ${setter + 1}, загадайте слово (без Ё), пока игрок ${guesser + 1} не смотрит.", color = NexoColors.TextPrimary)
            OutlinedTextField(
                value = secret, onValueChange = { secret = it.uppercase().filter { c -> c in 'А'..'Я' }.take(14) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions.Default, singleLine = true,
                label = { Text("Слово") }, modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = secret.length >= 3,
                onClick = { word = secret; hint = "слово от соперника"; setup = false },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C5CFF))
            ) { Text("Спрятать и передать телефон", color = Color.White) }
        } else {
            Text("Подсказка: $hint" + if (twoPlayers) " · отгадывает игрок ${guesser + 1}" else "", color = NexoColors.TextSecondary, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Canvas(Modifier.size(150.dp)) {
                    val w = size.width; val h = size.height
                    val line = Color.White; val body = accentPink
                    drawLine(line, Offset(w * 0.1f, h * 0.95f), Offset(w * 0.6f, h * 0.95f), 6f)
                    drawLine(line, Offset(w * 0.25f, h * 0.95f), Offset(w * 0.25f, h * 0.05f), 6f)
                    drawLine(line, Offset(w * 0.25f, h * 0.05f), Offset(w * 0.65f, h * 0.05f), 6f)
                    drawLine(line, Offset(w * 0.65f, h * 0.05f), Offset(w * 0.65f, h * 0.18f), 6f)
                    if (mistakes >= 1) drawCircle(body, w * 0.09f, Offset(w * 0.65f, h * 0.27f), style = Stroke(5f))
                    if (mistakes >= 2) drawLine(body, Offset(w * 0.65f, h * 0.36f), Offset(w * 0.65f, h * 0.62f), 5f)
                    if (mistakes >= 3) drawLine(body, Offset(w * 0.65f, h * 0.43f), Offset(w * 0.52f, h * 0.55f), 5f)
                    if (mistakes >= 4) drawLine(body, Offset(w * 0.65f, h * 0.43f), Offset(w * 0.78f, h * 0.55f), 5f)
                    if (mistakes >= 5) drawLine(body, Offset(w * 0.65f, h * 0.62f), Offset(w * 0.54f, h * 0.82f), 5f)
                    if (mistakes >= 6) drawLine(body, Offset(w * 0.65f, h * 0.62f), Offset(w * 0.76f, h * 0.82f), 5f)
                }
                Text("Ошибок: $mistakes из 6", color = NexoColors.TextPrimary, fontSize = 16.sp)
            }
            Text(
                word.map { if (it in guessed || lost) it else '_' }.joinToString(" "),
                color = if (lost) accentPink else NexoColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            if (won || lost) {
                Text(if (won) "Победа! Слово угадано." else "Не повезло. Слово было «$word».", color = NexoColors.TextPrimary, fontSize = 16.sp)
                Button(
                    onClick = { round++; startRound() },
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C5CFF))
                ) { Text(if (twoPlayers) "Следующий раунд (роли меняются)" else "Новое слово", color = Color.White) }
            } else {
                Spacer(Modifier.weight(1f))
                RuKeyboard(
                    colors = guessed.associateWith { if (it in word) keyGreen else keyGray },
                    onKey = { guessed = guessed + it }
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Викторина

private class Quest(val text: String, val answer: Int, val options: List<String>)

private val questionBank = listOf(
    Quest("Столица России?", 0, listOf("Москва", "Санкт-Петербург", "Казань", "Новосибирск")),
    Quest("Сколько планет в Солнечной системе?", 1, listOf("7", "8", "9", "10")),
    Quest("Какая планета самая большая?", 2, listOf("Земля", "Сатурн", "Юпитер", "Марс")),
    Quest("Кто автор «Евгения Онегина»?", 0, listOf("Пушкин", "Лермонтов", "Толстой", "Гоголь")),
    Quest("Сколько дней в неделе?", 2, listOf("5", "6", "7", "8")),
    Quest("Каким газом мы дышим, чтобы жить?", 1, listOf("Азотом", "Кислородом", "Гелием", "Водородом")),
    Quest("Какой океан самый большой?", 2, listOf("Атлантический", "Индийский", "Тихий", "Северный Ледовитый")),
    Quest("Сколько сторон у шестиугольника?", 1, listOf("5", "6", "7", "8")),
    Quest("Какая из этих птиц не умеет летать?", 0, listOf("Пингвин", "Воробей", "Ласточка", "Сова")),
    Quest("Столица Франции?", 2, listOf("Берлин", "Мадрид", "Париж", "Рим")),
    Quest("Сколько месяцев в году?", 2, listOf("10", "11", "12", "13")),
    Quest("Какой металл жидкий при комнатной температуре?", 1, listOf("Железо", "Ртуть", "Медь", "Олово")),
    Quest("Кто написал «Золотой ключик, или Приключения Буратино»?", 0, listOf("Алексей Толстой", "Корней Чуковский", "Самуил Маршак", "Александр Пушкин")),
    Quest("Какая страна самая большая по площади?", 2, listOf("Канада", "Китай", "Россия", "США")),
    Quest("Сколько ног у паука?", 1, listOf("6", "8", "10", "12")),
    Quest("Какой цвет получится при смешивании синего и жёлтого?", 0, listOf("Зелёный", "Оранжевый", "Фиолетовый", "Коричневый")),
    Quest("Какое животное — символ Австралии?", 0, listOf("Кенгуру", "Лев", "Слон", "Медведь")),
    Quest("Какая из этих единиц измеряет длину?", 1, listOf("Килограмм", "Метр", "Литр", "Секунда")),
    Quest("Кто написал «Войну и мир»?", 2, listOf("Достоевский", "Чехов", "Толстой", "Тургенев")),
    Quest("Сколько минут в часе?", 1, listOf("30", "60", "90", "100")),
    Quest("Какая планета известна своими кольцами?", 2, listOf("Марс", "Венера", "Сатурн", "Меркурий")),
    Quest("Какой орган качает кровь?", 2, listOf("Печень", "Лёгкие", "Сердце", "Почки")),
    Quest("Столица Италии?", 0, listOf("Рим", "Милан", "Венеция", "Неаполь")),
    Quest("Что делает пчела?", 0, listOf("Мёд", "Молоко", "Шёлк", "Сыр")),
    Quest("Что означает красный сигнал светофора?", 0, listOf("Стоп", "Идите", "Приготовьтесь", "Поворот")),
    Quest("Сколько букв в русском алфавите?", 2, listOf("31", "32", "33", "34")),
    Quest("Какое животное самое высокое?", 1, listOf("Слон", "Жираф", "Верблюд", "Лошадь")),
    Quest("Какая планета ближе всех к Солнцу?", 1, listOf("Венера", "Меркурий", "Земля", "Марс")),
    Quest("Столица Японии?", 0, listOf("Токио", "Киото", "Осака", "Сеул")),
    Quest("На каком инструменте есть чёрные и белые клавиши?", 1, listOf("Скрипка", "Фортепиано", "Флейта", "Барабан")),
    Quest("Сколько градусов в прямом угле?", 1, listOf("45", "90", "180", "360")),
    Quest("Сколько цветов у радуги?", 2, listOf("5", "6", "7", "8")),
    Quest("Какой месяц самый короткий?", 1, listOf("Январь", "Февраль", "Март", "Июнь")),
    Quest("Кто написал рассказ «Муму»?", 0, listOf("Тургенев", "Чехов", "Бунин", "Гоголь")),
    Quest("Что измеряет термометр?", 1, listOf("Время", "Температуру", "Вес", "Скорость"))
)

private class AskedQuestion(val text: String, val options: List<String>, val correct: Int)

private fun buildRound(): List<AskedQuestion> = questionBank.shuffled().take(10).map { q ->
    val right = q.options[q.answer]
    val mixed = q.options.shuffled()
    AskedQuestion(q.text, mixed, mixed.indexOf(right))
}

@Composable
fun QuizGame(onBack: () -> Unit, twoPlayers: Boolean) {
    var restart by remember { mutableStateOf(0) }
    val questions = remember(restart) { buildRound() }
    var index by remember(restart) { mutableStateOf(0) }
    var selected by remember(restart) { mutableStateOf<Int?>(null) }
    val scores = remember(restart) { mutableStateListOf(0, 0) }
    val player = if (twoPlayers) index % 2 else 0

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PartyHeader("Викторина", onBack)
        if (index >= questions.size) {
            Text("Игра окончена", color = NexoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (twoPlayers) {
                Text("Игрок 1: ${scores[0]} · Игрок 2: ${scores[1]}", color = NexoColors.TextPrimary, fontSize = 18.sp)
                Text(
                    when { scores[0] > scores[1] -> "Победил игрок 1!"; scores[1] > scores[0] -> "Победил игрок 2!"; else -> "Ничья!" },
                    color = accentBlue, fontSize = 18.sp
                )
            } else {
                Text("Верных ответов: ${scores[0]} из ${questions.size}", color = NexoColors.TextPrimary, fontSize = 18.sp)
            }
            Button(onClick = { restart++ }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C5CFF))) {
                Text("Сыграть ещё", color = Color.White)
            }
        } else {
            val q = questions[index]
            Text(
                "Вопрос ${index + 1} из ${questions.size}" + if (twoPlayers) " · отвечает игрок ${player + 1}" else "",
                color = NexoColors.TextSecondary, fontSize = 14.sp
            )
            Text(q.text, color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            q.options.forEachIndexed { i, option ->
                val chosen = selected
                val bg = when {
                    chosen == null -> NexoColors.GraphiteCard
                    i == q.correct -> keyGreen
                    i == chosen -> accentPink
                    else -> NexoColors.GraphiteCard
                }
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg)
                        .clickable(enabled = chosen == null) {
                            selected = i
                            if (i == q.correct) scores[player] = scores[player] + 1
                        }.padding(14.dp)
                ) { Text(option, color = if (chosen == null) NexoColors.TextPrimary else Color.White, fontSize = 16.sp) }
            }
            Spacer(Modifier.weight(1f))
            if (selected != null) {
                Button(
                    onClick = { index++; selected = null },
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C5CFF))
                ) { Text(if (index == questions.size - 1) "Результат" else "Дальше", color = Color.White) }
            }
        }
    }
}
