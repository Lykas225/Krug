package com.nexo.family.ui.screens

import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors
import kotlin.random.Random
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import com.nexo.family.model.OnlineGameSession
import com.nexo.family.model.FamilyMember
import com.nexo.family.model.FamilyWordGameRoom

/** Яркая палитра игр. */
private object GameColors {
    val x = Color(0xFFFF5C7A)
    val o = Color(0xFF2F9BFF)
    val chessLight = Color(0xFFFFF0CC)
    val chessDark = Color(0xFF2FA39A)
    val select = Color(0xFFFFC83D)
    val hint = Color(0xFF7CF29B)
    val hintDot = Color(0xFF12B85A)
    val draughtsLight = Color(0xFFFFEBC8)
    val draughtsDark = Color(0xFF8A5CF5)
    val red = Color(0xFFFF4D67)
    val blue = Color(0xFF2F9BFF)
    val water = Color(0xFF1E88E5)
    val ship = Color(0xFF2EC4B6)
    val hit = Color(0xFFFF3D3D)
    val miss = Color(0xFFBFE3FF)
    val button = Color(0xFF7C5CFF)
}

private val chessShadow = TextStyle(shadow = Shadow(Color(0xFF1B1B3A), Offset(0f, 2f), 6f))

private fun tttCellColor(mark: String?): Color = when (mark) {
    "X" -> GameColors.x.copy(alpha = 0.22f)
    "O" -> GameColors.o.copy(alpha = 0.22f)
    else -> Color(0xFF7C5CFF).copy(alpha = 0.16f)
}

private fun tttMarkColor(mark: String?): Color = if (mark == "X") GameColors.x else GameColors.o

private fun gameColor(title: String): Color = when (title) {
    "Крестики-нолики" -> GameColors.x
    "Шахматы" -> GameColors.chessDark
    "Шашки" -> GameColors.draughtsDark
    "Морской бой" -> GameColors.water
    "Память" -> Color(0xFF26C6DA)
    "2048" -> Color(0xFFFFB300)
    "Сапёр" -> Color(0xFFEF5350)
    "Виселица" -> Color(0xFFFF7043)
    "Угадай слово" -> Color(0xFF2FB36A)
    "Викторина" -> Color(0xFFAB47BC)
    else -> Color(0xFFFFA726)
}

private enum class GamesAudience { SOLO, MULTIPLAYER }

private data class GameInfo(
    val title: String,
    val subtitle: String,
    val players: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun GamesScreen(
    initialGame: String? = null,
    onInitialGameConsumed: () -> Unit = {},
    initialGameSessionId: String? = null,
    onlineGameSession: OnlineGameSession? = null,
    onlineBattleshipFleet: List<Int> = emptyList(),
    isOnlineGameLoading: Boolean = false,
    onlineGameError: String? = null,
    recentOnlineGames: List<OnlineGameSession> = emptyList(),
    isRecentOnlineGamesLoading: Boolean = false,
    recentOnlineGamesError: String? = null,
    currentUserId: String = "",
    onLoadRecentGames: () -> Unit = {},
    onInitialGameSessionConsumed: () -> Unit = {},
    onOpenOnlineSession: (String) -> Unit = {},
    onSubmitOnlineMove: (String, String, String, String?, String?, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onCloseOnlineGame: () -> Unit = {},
    onCancelOnlineInvite: (String) -> Unit = {},
    onSubmitBattleshipShot: (String, Int) -> Unit = { _, _ -> },
    onRematch: (String, String) -> Unit = { _, _ -> },
    familyId: String? = null,
    familyMembers: List<FamilyMember> = emptyList(),
    familyWordGameRooms: List<FamilyWordGameRoom> = emptyList(),
    activeFamilyWordGameRoom: FamilyWordGameRoom? = null,
    isFamilyWordGamesLoading: Boolean = false,
    familyWordGamesError: String? = null,
    onLoadFamilyWordGames: () -> Unit = {},
    onCreateFamilyWordGame: (String) -> Unit = {},
    onOpenFamilyWordGameRoom: (String) -> Unit = {},
    onJoinFamilyWordGame: (String) -> Unit = {},
    onRefreshFamilyWordGameRoom: (String) -> Unit = {},
    onSubmitFamilyWordGameAnswer: (String, String, String) -> Unit = { _, _, _ -> },
    onSubmitFamilyWordChainWord: (String, String) -> Unit = { _, _ -> },
    onCloseFamilyWordGameRoom: () -> Unit = {}
) {
    val games = listOf(
        GameInfo("Крестики-нолики", "Быстрая партия на двоих", "2 игрока · онлайн и локально", Icons.Rounded.Grid3x3),
        GameInfo("Шахматы", "Классическая стратегия", "2 игрока · онлайн и локально", Icons.Rounded.Extension),
        GameInfo("Шашки", "Тактика и цепочки взятий", "2 игрока · онлайн и локально", Icons.Rounded.Dashboard),
        GameInfo("Морской бой", "Потопи флот соперника", "2 игрока · онлайн; против ИИ локально", Icons.Rounded.Sailing),
        GameInfo("Виселица", "Угадайте слово по буквам", "1 игрок или двое по очереди", Icons.Rounded.TextFields),
        GameInfo("Угадай слово", "Слово из 5 букв за 6 попыток", "1 игрок или двое по очереди", Icons.Rounded.Spellcheck),
        GameInfo("Викторина", "10 вопросов на общие знания", "1 игрок или двое по очереди", Icons.Rounded.Quiz),
        GameInfo("Память", "Найдите все пары карточек", "1 игрок или двое по очереди", Icons.Rounded.Psychology),
        GameInfo("2048", "Сдвигайте и складывайте плитки", "1 игрок", Icons.Rounded.Apps),
        GameInfo("Сапёр", "Найдите все мины на поле", "1 игрок", Icons.Rounded.Flag),
        GameInfo("Семейные игры", "Кроссворды, сканворды и слова", "2–20 участников · общая онлайн-комната", Icons.Rounded.Groups)
    )
    var selectedGame by remember { mutableStateOf<String?>(null) }
    var selectedGameWasSolo by remember { mutableStateOf(true) }
    var gameAudience by remember { mutableStateOf(GamesAudience.SOLO) }
    var activeOnlineSessionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { onLoadRecentGames() }

    LaunchedEffect(initialGame) {
        if (initialGame != null && games.any { it.title == initialGame }) {
            selectedGame = initialGame
            selectedGameWasSolo = false
            gameAudience = if (initialGame == "Семейные игры") GamesAudience.MULTIPLAYER else GamesAudience.SOLO
            onInitialGameConsumed()
        }
    }
    LaunchedEffect(initialGameSessionId) {
        if (!initialGameSessionId.isNullOrBlank()) {
            activeOnlineSessionId = initialGameSessionId
            selectedGame = "Крестики-нолики"
            selectedGameWasSolo = false
            gameAudience = GamesAudience.MULTIPLAYER
            onOpenOnlineSession(initialGameSessionId)
            onInitialGameSessionConsumed()
        }
    }

    if (activeOnlineSessionId != null) {
        val session = onlineGameSession?.takeIf { it.id == activeOnlineSessionId }
        if (session != null) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                if (session.gameType == "chess") {
                    OnlineChessGame(
                        session = session,
                        currentUserId = currentUserId,
                        error = onlineGameError,
                        onMove = onSubmitOnlineMove,
                        onCancelInvite = onCancelOnlineInvite,
                        onBack = {
                            activeOnlineSessionId = null
                            selectedGame = null
                            onCloseOnlineGame()
                        }
                    )
                } else if (session.gameType == "checkers") {
                    OnlineCheckersGame(
                        session = session,
                        currentUserId = currentUserId,
                        error = onlineGameError,
                        onMove = onSubmitOnlineMove,
                        onCancelInvite = onCancelOnlineInvite,
                        onBack = {
                            activeOnlineSessionId = null
                            selectedGame = null
                            onCloseOnlineGame()
                        }
                    )
                } else if (session.gameType == "battleship") {
                    OnlineBattleshipGame(
                        session = session,
                        currentUserId = currentUserId,
                        ownFleet = onlineBattleshipFleet,
                        error = onlineGameError,
                        onShot = onSubmitBattleshipShot,
                        onCancelInvite = onCancelOnlineInvite,
                        onBack = {
                            activeOnlineSessionId = null
                            selectedGame = null
                            onCloseOnlineGame()
                        }
                    )
                } else {
                    OnlineTicTacToeGame(
                        session = session,
                        currentUserId = currentUserId,
                        error = onlineGameError,
                        onMove = onSubmitOnlineMove,
                        onCancelInvite = onCancelOnlineInvite,
                        onBack = {
                            activeOnlineSessionId = null
                            selectedGame = null
                            onCloseOnlineGame()
                        }
                    )
                }
                }
                if (session.status == "finished") {
                    Button(
                        onClick = {
                            activeOnlineSessionId = null
                            selectedGame = null
                            onCloseOnlineGame()
                            onRematch(session.chatId, session.gameType)
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GameColors.button)
                    ) {
                        Text("Предложить реванш в чате", color = Color.White)
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (isOnlineGameLoading) CircularProgressIndicator(color = NexoColors.Turquoise)
                Text(
                    onlineGameError ?: "Подключаем игровую партию…",
                    color = if (onlineGameError != null) MaterialTheme.colorScheme.error else NexoColors.TextSecondary,
                    modifier = Modifier.padding(top = 12.dp)
                )
                if (!isOnlineGameLoading && !onlineGameError.isNullOrBlank()) {
                    TextButton(onClick = {
                        activeOnlineSessionId?.let(onOpenOnlineSession)
                    }) { Text("Повторить подключение", color = NexoColors.Turquoise) }
                }
                TextButton(onClick = {
                    activeOnlineSessionId = null
                    selectedGame = null
                    onCloseOnlineGame()
                }) { Text("Назад", color = NexoColors.Turquoise) }
            }
        }
        return
    }

    when (selectedGame) {
        "Крестики-нолики" -> {
            TicTacToeGame(onBack = { selectedGame = null }, againstComputer = selectedGameWasSolo)
            return
        }
        "Шахматы" -> {
            LocalChessGame(onBack = { selectedGame = null }, againstComputer = selectedGameWasSolo)
            return
        }
        "Шашки" -> {
            LocalCheckersGame(onBack = { selectedGame = null }, againstComputer = selectedGameWasSolo)
            return
        }
        "Морской бой" -> {
            LocalBattleshipGame(onBack = { selectedGame = null })
            return
        }
        "Память" -> {
            MemoryGame(onBack = { selectedGame = null }, twoPlayers = !selectedGameWasSolo)
            return
        }
        "2048" -> {
            Game2048(onBack = { selectedGame = null })
            return
        }
        "Сапёр" -> {
            MinesweeperGame(onBack = { selectedGame = null })
            return
        }
        "Виселица" -> {
            HangmanGame(onBack = { selectedGame = null }, twoPlayers = !selectedGameWasSolo)
            return
        }
        "Угадай слово" -> {
            WordGuessGame(onBack = { selectedGame = null }, twoPlayers = !selectedGameWasSolo)
            return
        }
        "Викторина" -> {
            QuizGame(onBack = { selectedGame = null }, twoPlayers = !selectedGameWasSolo)
            return
        }
        "Семейные игры" -> {
            FamilyWordGamesScreen(
                familyId = familyId,
                currentUserId = currentUserId,
                familyMembers = familyMembers,
                rooms = familyWordGameRooms,
                activeRoom = activeFamilyWordGameRoom,
                isLoading = isFamilyWordGamesLoading,
                error = familyWordGamesError,
                onLoadRooms = onLoadFamilyWordGames,
                onCreateRoom = onCreateFamilyWordGame,
                onOpenRoom = onOpenFamilyWordGameRoom,
                onJoinRoom = onJoinFamilyWordGame,
                onRefreshRoom = onRefreshFamilyWordGameRoom,
                onSubmitAnswer = onSubmitFamilyWordGameAnswer,
                onSubmitWord = onSubmitFamilyWordChainWord,
                onCloseRoom = onCloseFamilyWordGameRoom,
                onBackToGames = { selectedGame = null }
            )
            return
        }
    }

    LazyGamesList(
        games = games,
        audience = gameAudience,
        onAudienceChange = { gameAudience = it },
        recentGames = recentOnlineGames,
        isRecentGamesLoading = isRecentOnlineGamesLoading,
        recentGamesError = recentOnlineGamesError,
        currentUserId = currentUserId,
        onSelect = {
            selectedGame = it
            selectedGameWasSolo = gameAudience == GamesAudience.SOLO
        },
        onOpenOnlineSession = { sessionId ->
            activeOnlineSessionId = sessionId
            onOpenOnlineSession(sessionId)
        },
        onRefreshRecentGames = onLoadRecentGames
    )
}

@Composable
private fun OnlineTicTacToeGame(
    session: OnlineGameSession,
    currentUserId: String,
    error: String?,
    onMove: (String, String, String, String?, String?, Boolean) -> Unit,
    onCancelInvite: (String) -> Unit,
    onBack: () -> Unit
) {
    var isSubmittingMove by remember(session.id) { mutableStateOf(false) }
    var submittedFromState by remember(session.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(session.stateJson, error) {
        if (error != null || (submittedFromState != null && session.stateJson != submittedFromState)) {
            isSubmittingMove = false
            submittedFromState = null
        }
    }
    val board = remember(session.stateJson) {
        runCatching {
            val state = JSONObject(session.stateJson)
            val array = state.optJSONArray("board") ?: JSONArray()
            List(9) { index -> array.optString(index, "") }
        }.getOrDefault(List(9) { "" })
    }
    val lines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
    )
    val localWinner = lines.firstNotNullOfOrNull { line ->
        val mark = board[line[0]]
        if (mark.isNotEmpty() && line.all { board[it] == mark }) mark else null
    }
    val myMark = if (currentUserId == session.createdBy) "X" else "O"
    val canMove = !isSubmittingMove && session.status == "active" &&
        session.currentTurnUserId == currentUserId &&
        session.winnerId == null && !session.isDraw && localWinner == null
    val statusText = when {
        session.status == "waiting" -> "Приглашение отправлено. Ожидаем соперника."
        session.status == "cancelled" -> "Партия отменена"
        session.status == "finished" && session.isDraw -> "Ничья"
        session.status == "finished" && session.winnerId == currentUserId -> "Вы победили"
        session.status == "finished" -> "Победил соперник"
        isSubmittingMove -> "Отправляем ход…"
        canMove -> "Ваш ход ($myMark)"
        else -> "Ход соперника"
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHeader("Крестики-нолики · онлайн", onBack)
        Spacer(Modifier.height(18.dp))
        Text(statusText, color = NexoColors.Turquoise, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            if (myMark == "X") "Вы — X · соперник — O" else "Вы — O · соперник — X",
            color = NexoColors.TextSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (row in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        Box(
                            Modifier.size(92.dp).clip(RoundedCornerShape(16.dp))
                                .background(tttCellColor(board[index]))
                                .clickable(enabled = canMove && board[index].isEmpty()) {
                                    isSubmittingMove = true
                                    submittedFromState = session.stateJson
                                    val nextBoard = board.toMutableList().also { it[index] = myMark }
                                    val winner = lines.any { line -> line.all { nextBoard[it] == myMark } }
                                    val draw = !winner && nextBoard.all { it.isNotEmpty() }
                                    val nextUser = if (currentUserId == session.createdBy) session.opponentId else session.createdBy
                                    val newState = JSONObject()
                                        .put("board", JSONArray().apply { nextBoard.forEach { put(it) } })
                                        .put("turn", if (myMark == "X") "O" else "X")
                                    val move = JSONObject().put("cell", index).put("mark", myMark)
                                    onMove(
                                        session.id,
                                        move.toString(),
                                        newState.toString(),
                                        if (winner || draw) null else nextUser,
                                        if (winner) currentUserId else null,
                                        draw
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                board[index],
                                color = tttMarkColor(board[index]),
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        if (!error.isNullOrBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
        }
        Spacer(Modifier.height(18.dp))
        if (session.status == "waiting" && session.createdBy == currentUserId) {
            TextButton(onClick = { onCancelInvite(session.id) }) {
                Text("Отменить приглашение", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onBack) { Text("Выйти из партии", color = NexoColors.Turquoise) }
    }
}

@Composable
private fun OnlineChessGame(
    session: OnlineGameSession,
    currentUserId: String,
    error: String?,
    onMove: (String, String, String, String?, String?, Boolean) -> Unit,
    onCancelInvite: (String) -> Unit,
    onBack: () -> Unit
) {
    var isSubmittingMove by remember(session.id) { mutableStateOf(false) }
    var submittedFromState by remember(session.id) { mutableStateOf<String?>(null) }
    var selected by remember(session.id) { mutableIntStateOf(-1) }
    var pendingPromotionTo by remember(session.id) { mutableIntStateOf(-1) }
    LaunchedEffect(session.stateJson, error) {
        selected = -1
        pendingPromotionTo = -1
        if (error != null || (submittedFromState != null && session.stateJson != submittedFromState)) {
            isSubmittingMove = false
            submittedFromState = null
        }
    }
    val chessState = remember(session.stateJson) { runCatching { JSONObject(session.stateJson) }.getOrDefault(JSONObject()) }
    val board = remember(session.stateJson) {
        runCatching {
            val array = chessState.optJSONArray("board") ?: JSONArray()
            List(64) { index -> if (array.isNull(index)) null else array.optString(index) }
        }.getOrDefault(initialChessBoard())
    }
    val castlingRights = chessState.optString("castling", "")
    val enPassantTarget = if (chessState.isNull("enPassantTarget")) null else chessState.optInt("enPassantTarget").takeIf { it in 0..63 }
    val halfmoveClock = chessState.optInt("halfmoveClock", 0)
    val positionHistory = remember(session.stateJson) {
        val history = chessState.optJSONArray("positionHistory") ?: JSONArray()
        List(history.length()) { index -> history.optString(index) }
    }
    val side = if (currentUserId == session.createdBy) "w" else "b"
    val turnName = chessState.optString("turn", "white")
    val moves = if (selected >= 0) chessMoves(board, selected, castlingRights, enPassantTarget) else emptyList()
    val canMove = !isSubmittingMove && session.status == "active" &&
        session.currentTurnUserId == currentUserId && session.winnerId == null
    val sideToMove = if (turnName == "white") "w" else "b"
    val kingInCheck = chessIsInCheck(board, sideToMove)
    val checkedKingSquare = if (kingInCheck) board.indexOf(sideToMove + "K") else -1
    fun submitChessMove(to: Int, promotion: String = "Q") {
        val from = selected
        val moving = board.getOrNull(from) ?: return
        val isPromotion = moving[1] == 'P' && (to / 8 == 0 || to / 8 == 7)
        val updated = applyChessBoardMove(board, from, to, if (isPromotion) promotion else null, enPassantTarget)
        val nextSide = if (side == "w") "b" else "w"
        val nextCastlingRights = chessNextCastlingRights(castlingRights, moving, from, to, board[to])
        val nextEnPassantTarget = if (moving[1] == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else null
        val isEnPassant = moving[1] == 'P' && to == enPassantTarget && board[to] == null && from % 8 != to % 8
        val nextHalfmoveClock = if (moving[1] == 'P' || board[to] != null || isEnPassant) 0 else halfmoveClock + 1
        val nextTurn = if (side == "w") "black" else "white"
        val nextPositionKey = chessPositionKey(updated, nextTurn, nextCastlingRights, nextEnPassantTarget)
        val newState = JSONObject()
            .put("board", JSONArray().apply { updated.forEach { put(it ?: JSONObject.NULL) } })
            .put("turn", nextTurn)
            .put("castling", nextCastlingRights)
            .put("enPassantTarget", nextEnPassantTarget ?: JSONObject.NULL)
            .put("halfmoveClock", nextHalfmoveClock)
            .put("positionHistory", JSONArray().apply {
                positionHistory.forEach { put(it) }
                put(nextPositionKey)
            })
        val move = JSONObject().put("from", from).put("to", to).put("piece", moving)
        if (isPromotion) move.put("promotion", promotion)
        isSubmittingMove = true
        submittedFromState = session.stateJson
        selected = -1
        pendingPromotionTo = -1
        onMove(
            session.id, move.toString(), newState.toString(),
            if (nextSide == "w") session.createdBy else session.opponentId,
            null, false
        )
    }
    val statusText = when {
        session.status == "waiting" -> "Приглашение отправлено. Ожидаем соперника."
        session.status == "cancelled" -> "Партия отменена"
        session.status == "finished" && session.isDraw -> "Ничья"
        session.status == "finished" && session.winnerId == currentUserId -> "Вы победили · мат"
        session.status == "finished" -> "Победил соперник · мат"
        isSubmittingMove -> "Отправляем ход…"
        kingInCheck && canMove -> "Шах! Ваш ход · " + if (side == "w") "белые" else "чёрные"
        kingInCheck -> "Шах сопернику · ожидаем ход"
        canMove -> "Ваш ход · " + if (side == "w") "белые" else "чёрные"
        else -> "Ход соперника · " + if (turnName == "white") "белые" else "чёрные"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHeader("Шахматы · онлайн", onBack)
        Text(statusText, color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (displayRow in 0..7) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (displayCol in 0..7) {
                        val index = if (side == "b") (7 - displayRow) * 8 + (7 - displayCol)
                            else displayRow * 8 + displayCol
                        val piece = board[index]
                        val light = ((index / 8) + (index % 8)) % 2 == 0
                        val square = when {
                            index == selected -> GameColors.select.copy(alpha = 0.9f)
                            index == checkedKingSquare -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            index in moves -> GameColors.hint.copy(alpha = 0.7f)
                            light -> GameColors.chessLight
                            else -> GameColors.chessDark
                        }
                        Box(
                            Modifier.size(39.dp).clip(RoundedCornerShape(3.dp)).background(square)
                                .clickable(enabled = canMove) {
                                    if (selected >= 0 && index in moves) {
                                        val moving = board[selected] ?: return@clickable
                                        if (moving[1] == 'P' && (index / 8 == 0 || index / 8 == 7)) {
                                            pendingPromotionTo = index
                                        } else {
                                            submitChessMove(index)
                                        }
                                    } else if (piece != null && piece.startsWith(side)) {
                                        selected = index
                                    } else {
                                        selected = -1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) {
                                Text(
                                    chessSymbol(piece),
                                    color = if (piece[0] == 'w') Color.White else Color(0xFF2B1055),
                                    fontSize = 30.sp,
                                    style = chessShadow
                                )
                            }
                            if (index in moves && piece == null) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(GameColors.hintDot))
                            }
                        }
                    }
                }
            }
        }
        if (pendingPromotionTo >= 0) {
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Выберите фигуру") },
                text = { Text("Во что превратить пешку?") },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Q" to "Ферзь", "R" to "Ладья", "B" to "Слон", "N" to "Конь").forEach { (code, label) ->
                            TextButton(onClick = { submitChessMove(pendingPromotionTo, code) }) { Text(label) }
                        }
                    }
                }
            )
        }
        Text(
            "Рокировка, взятие на проходе, выбор превращения, шах, мат, пат и автоматические условия ничьей. Сервер проверяет каждый ход.",
            color = NexoColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (!error.isNullOrBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (session.status == "waiting" && session.createdBy == currentUserId) {
            TextButton(onClick = { onCancelInvite(session.id) }) {
                Text("Отменить приглашение", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onBack) { Text("Выйти из партии", color = NexoColors.Turquoise) }
    }
}

@Composable
private fun LazyGamesList(
    games: List<GameInfo>,
    audience: GamesAudience,
    onAudienceChange: (GamesAudience) -> Unit,
    recentGames: List<OnlineGameSession>,
    isRecentGamesLoading: Boolean,
    recentGamesError: String?,
    currentUserId: String,
    onSelect: (String) -> Unit,
    onOpenOnlineSession: (String) -> Unit,
    onRefreshRecentGames: () -> Unit
) {
    val solo = audience == GamesAudience.SOLO
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Игры", color = NexoColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Выберите, с кем играть", color = NexoColors.TextSecondary, fontSize = 13.sp)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onAudienceChange(GamesAudience.SOLO) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (solo) NexoColors.Turquoise else NexoColors.GraphiteCard,
                    contentColor = if (solo) NexoColors.OnAccent else NexoColors.TextPrimary
                )
            ) {
                Icon(Icons.Rounded.Person, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Один игрок")
            }
            Button(
                onClick = { onAudienceChange(GamesAudience.MULTIPLAYER) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!solo) NexoColors.Turquoise else NexoColors.GraphiteCard,
                    contentColor = if (!solo) NexoColors.OnAccent else NexoColors.TextPrimary
                )
            ) {
                Icon(Icons.Rounded.Groups, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Вместе")
            }
        }

        NexoCard(
            containerColor = NexoColors.GraphiteCard,
            borderColor = NexoColors.CardBorder
        ) {
            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (solo) Icons.Rounded.SmartToy else Icons.Rounded.Groups,
                    null,
                    tint = NexoColors.Turquoise,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (solo) "Играйте самостоятельно" else "Приглашайте семью и друзей",
                        color = NexoColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        if (solo) "Компьютер будет вашим соперником. Можно начать партию без ожидания других игроков."
                        else "Классические игры доступны вдвоём на одном устройстве и онлайн из личных чатов. Семейные словесные игры — в общей комнате для 2–20 участников.",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        NexoCard(
            onClick = { onSelect("Семейные игры") },
            containerColor = NexoColors.GraphiteCard,
            borderColor = NexoColors.CardBorder
        ) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
                        .background(NexoColors.TurquoiseDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Groups, null, tint = NexoColors.Turquoise, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (solo) "МОЖНО НАЧАТЬ ОДНОМУ" else "1–20 ИГРОКОВ · ОНЛАЙН",
                        color = NexoColors.Turquoise,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Семейные игры", color = NexoColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (solo) "Начните кроссворд, сканворд или «Слова» сами. Родные смогут присоединиться позже."
                        else "Одна общая комната для 1–20 участников. Можно подключиться после начала.",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = NexoColors.Turquoise)
            }
        }

        if (!solo) {
            NexoCard {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Онлайн-партия с другого телефона", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("Откройте личный чат с участником семьи или другом и отправьте игровое приглашение. Активные и завершённые сетевые партии появятся ниже.", color = NexoColors.TextSecondary, fontSize = 12.sp)
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Последние сетевые партии", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefreshRecentGames, enabled = !isRecentGamesLoading) {
                    Text(if (isRecentGamesLoading) "Загрузка…" else "Обновить", color = NexoColors.Turquoise)
                }
            }
            if (!recentGamesError.isNullOrBlank()) {
                Text(recentGamesError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            recentGames.forEach { session ->
                val gameTitle = when (session.gameType) {
                    "chess" -> "Шахматы"
                    "checkers" -> "Шашки"
                    "battleship" -> "Морской бой"
                    else -> "Крестики-нолики"
                }
                val statusLabel = when (session.status) {
                    "waiting" -> "Ожидает соперника"
                    "active" -> if (session.currentTurnUserId == currentUserId) "Ваш ход" else "Ход соперника"
                    "finished" -> when {
                        session.isDraw -> "Ничья"
                        session.winnerId == currentUserId -> "Вы победили"
                        else -> "Победил соперник"
                    }
                    "cancelled" -> "Отменена"
                    else -> "Партия"
                }
                NexoCard(onClick = { onOpenOnlineSession(session.id) }) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, null, tint = NexoColors.Turquoise, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(gameTitle, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(statusLabel, color = NexoColors.TextSecondary, fontSize = 12.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = NexoColors.TextSecondary)
                    }
                }
            }
        }

        Text(
            if (solo) "Против компьютера" else "Классические игры · два игрока",
            color = NexoColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        games.filter { it.title != "Семейные игры" && (solo || it.title != "Морской бой") }.forEach { game ->
            NexoCard(onClick = { onSelect(game.title) }) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                            .background(NexoColors.TurquoiseDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(game.icon, null, tint = gameColor(game.title), modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(game.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(game.subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Text(
                            if (solo) "1 игрок · соперник — компьютер"
                            else "2 игрока · одно устройство или онлайн в чате",
                            color = NexoColors.Turquoise,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = NexoColors.TextSecondary)
                }
            }
        }
        if (!solo) {
            Text("Морской бой также доступен в сетевой партии из личного чата.", color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun GameHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary)
        }
        Text(title, color = NexoColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TicTacToeGame(onBack: () -> Unit, againstComputer: Boolean = false) {
    var cells by remember { mutableStateOf(List(9) { "" }) }
    var xTurn by remember { mutableStateOf(true) }
    val lines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
    )
    val winner = lines.firstNotNullOfOrNull { line ->
        val mark = cells[line[0]]
        if (mark.isNotEmpty() && line.all { cells[it] == mark }) mark else null
    }
    val draw = winner == null && cells.all { it.isNotEmpty() }
    val status = when {
        winner != null && againstComputer -> if (winner == "X") "Вы победили" else "Компьютер победил"
        winner != null -> "Победили: $winner"
        draw -> "Ничья"
        againstComputer -> "Ваш ход · X"
        else -> "Ход: ${if (xTurn) "X" else "O"}"
    }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GameHeader(if (againstComputer) "Крестики-нолики · против ИИ" else "Крестики-нолики", onBack)
        Spacer(Modifier.height(26.dp))
        Text(status, color = NexoColors.Turquoise, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (row in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        Box(
                            Modifier.size(92.dp).clip(RoundedCornerShape(16.dp)).background(tttCellColor(cells[index]))
                                .clickable(enabled = winner == null && !draw && cells[index].isEmpty() && (!againstComputer || xTurn)) {
                                    val next = cells.toMutableList()
                                    next[index] = if (againstComputer || xTurn) "X" else "O"
                                    if (againstComputer) {
                                        val humanWon = lines.any { line -> line.all { next[it] == "X" } }
                                        if (!humanWon && next.any { it.isEmpty() }) {
                                            bestTicTacToeMove(next)?.let { next[it] = "O" }
                                        }
                                    } else {
                                        xTurn = !xTurn
                                    }
                                    cells = next
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                cells[index],
                                color = tttMarkColor(cells[index]),
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { cells = List(9) { "" }; xTurn = true },
            colors = ButtonDefaults.buttonColors(containerColor = GameColors.button)
        ) {
            Text("Новая партия", color = Color.White)
        }
        Text(
            if (againstComputer) "Вы играете за X. Компьютер играет за O."
            else "Локальная партия на одном устройстве — два игрока.",
            color = NexoColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

private fun initialChessBoard(): List<String?> {
    val back = listOf("R", "N", "B", "Q", "K", "B", "N", "R")
    return List(64) { index ->
        val row = index / 8
        val col = index % 8
        when (row) {
            0 -> "b${back[col]}"
            1 -> "bP"
            6 -> "wP"
            7 -> "w${back[col]}"
            else -> null
        }
    }
}

private fun chessMoves(
    board: List<String?>,
    from: Int,
    castlingRights: String = "",
    enPassantTarget: Int? = null
): List<Int> {
    val piece = board.getOrNull(from) ?: return emptyList()
    val side = piece[0]
    return chessPseudoMoves(board, from, castlingRights, enPassantTarget).filter { to ->
        val target = board[to]
        if (target == (if (side == 'w') "bK" else "wK")) return@filter false
        val updated = applyChessBoardMove(
            board, from, to,
            if (piece[1] == 'P' && (to / 8 == 0 || to / 8 == 7)) "Q" else null,
            enPassantTarget
        )
        !chessIsInCheck(updated, if (side == 'w') "w" else "b")
    }
}

private fun chessPseudoMoves(
    board: List<String?>,
    from: Int,
    castlingRights: String = "",
    enPassantTarget: Int? = null
): List<Int> {
    val piece = board.getOrNull(from) ?: return emptyList()
    val side = piece[0]
    val kind = piece[1]
    val row = from / 8
    val col = from % 8
    val moves = mutableListOf<Int>()
    fun add(r: Int, c: Int): Boolean {
        if (r !in 0..7 || c !in 0..7) return false
        val target = r * 8 + c
        val occupant = board[target]
        if (occupant == null) {
            moves += target
            return true
        }
        if (occupant[0] != side && occupant != (if (side == 'w') "bK" else "wK")) moves += target
        return false
    }
    when (kind) {
        'P' -> {
            val direction = if (side == 'w') -1 else 1
            val startRow = if (side == 'w') 6 else 1
            val one = row + direction
            if (one in 0..7 && board[one * 8 + col] == null) {
                moves += one * 8 + col
                val two = row + direction * 2
                if (row == startRow && board[two * 8 + col] == null) moves += two * 8 + col
            }
            for (dc in listOf(-1, 1)) {
                val r = row + direction
                val c = col + dc
                if (r in 0..7 && c in 0..7) {
                    val target = board[r * 8 + c]
                    if (target != null && target[0] != side && target != (if (side == 'w') "bK" else "wK")) {
                        moves += r * 8 + c
                    } else if (target == null && r * 8 + c == enPassantTarget) {
                        val capturedSquare = r * 8 + c + if (side == 'w') 8 else -8
                        if (board.getOrNull(capturedSquare) == (if (side == 'w') "bP" else "wP")) {
                            moves += r * 8 + c
                        }
                    }
                }
            }
        }
        'N' -> listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
            .forEach { (dr, dc) -> add(row + dr, col + dc) }
        'K' -> {
            for (dr in -1..1) for (dc in -1..1) if (dr != 0 || dc != 0) add(row + dr, col + dc)
            val home = if (side == 'w') 60 else 4
            if (from == home && !chessIsInCheck(board, side.toString())) {
                val kingRight = if (side == 'w') 'K' else 'k'
                val queenRight = if (side == 'w') 'Q' else 'q'
                val rookKing = if (side == 'w') 63 else 7
                val rookQueen = if (side == 'w') 56 else 0
                val enemy = if (side == 'w') "b" else "w"
                if (kingRight in castlingRights && board[rookKing] == side + "R" &&
                    board[home + 1] == null && board[home + 2] == null &&
                    !chessIsSquareAttacked(board, home + 1, enemy) &&
                    !chessIsSquareAttacked(board, home + 2, enemy)) {
                    moves += home + 2
                }
                if (queenRight in castlingRights && board[rookQueen] == side + "R" &&
                    board[home - 1] == null && board[home - 2] == null && board[home - 3] == null &&
                    !chessIsSquareAttacked(board, home - 1, enemy) &&
                    !chessIsSquareAttacked(board, home - 2, enemy)) {
                    moves += home - 2
                }
            }
        }
        else -> {
            val directions = when (kind) {
                'R' -> listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
                'B' -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
                else -> listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
            }
            directions.forEach { (dr, dc) ->
                var r = row + dr
                var c = col + dc
                while (add(r, c)) { r += dr; c += dc }
            }
        }
    }
    return moves
}

internal fun chessEffectiveEnPassantTarget(
    board: List<String?>,
    turn: String,
    castlingRights: String,
    enPassantTarget: Int?
): Int? {
    val target = enPassantTarget ?: return null
    if (target !in board.indices || board[target] != null) return null
    val side = when (turn) {
        "white" -> "w"
        "black" -> "b"
        else -> return null
    }
    val enemyPawn = if (side == "w") "bP" else "wP"
    val captureSquare = target + if (side == "w") 8 else -8
    if (captureSquare !in board.indices || board[captureSquare] != enemyPawn) return null
    val sourceRow = target / 8 + if (side == "w") 1 else -1
    val hasLegalEnPassant = board.indices.any { from ->
        board[from] == side + "P" &&
            from / 8 == sourceRow &&
            kotlin.math.abs(from % 8 - target % 8) == 1 &&
            target in chessMoves(board, from, castlingRights, target)
    }
    return target.takeIf { hasLegalEnPassant }
}

internal fun chessPositionKey(
    board: List<String?>,
    turn: String,
    castlingRights: String,
    enPassantTarget: Int?
): String {
    val effectiveEnPassantTarget = chessEffectiveEnPassantTarget(
        board, turn, castlingRights, enPassantTarget
    )
    val canonical = board.joinToString(",") { it ?: "-" } +
        "|" + turn + "|" + castlingRights + "|" + (effectiveEnPassantTarget?.toString() ?: "-")
    val digest = java.security.MessageDigest.getInstance("MD5")
        .digest(canonical.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}

private fun chessInsufficientMaterial(board: List<String?>): Boolean {
    val material = board.mapIndexedNotNull { index, piece ->
        piece?.takeIf { it[1] != 'K' }?.let { index to it }
    }
    if (material.isEmpty()) return true
    if (material.size == 1) return material[0].second[1] == 'B' || material[0].second[1] == 'N'
    if (material.any { it.second[1] != 'B' }) return false
    return material.map { (index, _) -> (index / 8 + index % 8) % 2 }.distinct().size == 1
}

private fun applyChessBoardMove(
    board: List<String?>,
    from: Int,
    to: Int,
    promotion: String?,
    enPassantTarget: Int?
): List<String?> {
    val moving = board.getOrNull(from) ?: return board
    val updated = board.toMutableList()
    val isEnPassant = moving[1] == 'P' && to == enPassantTarget && board[to] == null && from % 8 != to % 8
    if (isEnPassant) updated[to + if (moving[0] == 'w') 8 else -8] = null
    updated[to] = if (promotion != null) moving[0] + promotion else moving
    updated[from] = null
    if (moving[1] == 'K' && kotlin.math.abs(to - from) == 2) {
        val rookFrom = if (to > from) from + 3 else from - 4
        val rookTo = if (to > from) from + 1 else from - 1
        updated[rookTo] = updated[rookFrom]
        updated[rookFrom] = null
    }
    return updated
}

private fun chessNextCastlingRights(
    rights: String,
    moving: String,
    from: Int,
    to: Int,
    captured: String?
): String {
    var next = rights
    if (moving == "wK") next = next.filterNot { it == 'K' || it == 'Q' }
    if (moving == "bK") next = next.filterNot { it == 'k' || it == 'q' }
    if (from == 63 || (to == 63 && captured == "wR")) next = next.filterNot { it == 'K' }
    if (from == 56 || (to == 56 && captured == "wR")) next = next.filterNot { it == 'Q' }
    if (from == 7 || (to == 7 && captured == "bR")) next = next.filterNot { it == 'k' }
    if (from == 0 || (to == 0 && captured == "bR")) next = next.filterNot { it == 'q' }
    return next
}

private fun chooseChessComputerMove(
    board: List<String?>,
    castlingRights: String,
    enPassantTarget: Int?
): Pair<Int, Int>? {
    fun materialScore(position: List<String?>): Int = position.fold(0) { total, piece ->
        total + when (piece) {
            "bP" -> 100
            "bN", "bB" -> 320
            "bR" -> 500
            "bQ" -> 900
            "wP" -> -100
            "wN", "wB" -> -320
            "wR" -> -500
            "wQ" -> -900
            else -> 0
        }
    }

    data class Candidate(val from: Int, val to: Int, val score: Int)
    val candidates = board.indices
        .filter { board[it]?.startsWith("b") == true }
        .flatMap { from ->
            chessMoves(board, from, castlingRights, enPassantTarget).map { to ->
                val moving = board[from] ?: return@map null
                val captured = board[to]
                val promotion = if (moving == "bP" && to / 8 == 7) "Q" else null
                val nextBoard = applyChessBoardMove(board, from, to, promotion, enPassantTarget)
                val nextRights = chessNextCastlingRights(castlingRights, moving, from, to, captured)
                val nextEnPassant = if (moving == "bP" && kotlin.math.abs(to - from) == 16) (from + to) / 2 else null
                val checkBonus = if (chessIsInCheck(nextBoard, "w")) 35 else 0
                val mateBonus = if (
                    chessIsInCheck(nextBoard, "w") &&
                    !chessHasLegalMove(nextBoard, "w", nextRights, nextEnPassant)
                ) 10_000 else 0
                val promotionBonus = if (promotion != null) 700 else 0
                val centerBonus = 7 - (kotlin.math.abs(3 - to / 8) + kotlin.math.abs(3 - to % 8))
                Candidate(from, to, materialScore(nextBoard) + checkBonus + mateBonus + promotionBonus + centerBonus)
            }.filterNotNull()
        }

    return candidates.maxByOrNull { it.score }?.let { it.from to it.to }
}

private fun chessIsSquareAttacked(board: List<String?>, square: Int, bySide: String): Boolean {
    val targetRow = square / 8
    val targetCol = square % 8
    for (from in board.indices) {
        val piece = board[from] ?: continue
        if (piece[0].toString() != bySide) continue
        val row = from / 8
        val col = from % 8
        val dr = targetRow - row
        val dc = targetCol - col
        when (piece[1]) {
            'P' -> {
                val direction = if (bySide == "w") -1 else 1
                if (dr == direction && kotlin.math.abs(dc) == 1) return true
            }
            'N' -> if ((kotlin.math.abs(dr) == 2 && kotlin.math.abs(dc) == 1) ||
                (kotlin.math.abs(dr) == 1 && kotlin.math.abs(dc) == 2)) return true
            'K' -> if (kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) == 1) return true
            'R', 'B', 'Q' -> {
                val straight = (dr == 0 && dc != 0) || (dc == 0 && dr != 0)
                val diagonal = kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0
                val geometry = when (piece[1]) {
                    'R' -> straight
                    'B' -> diagonal
                    else -> straight || diagonal
                }
                if (!geometry) continue
                val stepRow = dr.compareTo(0)
                val stepCol = dc.compareTo(0)
                var r = row + stepRow
                var c = col + stepCol
                var clear = true
                while (r != targetRow || c != targetCol) {
                    if (board[r * 8 + c] != null) {
                        clear = false
                        break
                    }
                    r += stepRow
                    c += stepCol
                }
                if (clear) return true
            }
        }
    }
    return false
}

private fun chessIsInCheck(board: List<String?>, side: String): Boolean {
    val king = board.indexOf(side + "K")
    if (king < 0) return true
    val enemy = if (side == "w") "b" else "w"
    return chessIsSquareAttacked(board, king, enemy)
}

private fun chessHasLegalMove(
    board: List<String?>,
    side: String,
    castlingRights: String = "",
    enPassantTarget: Int? = null
): Boolean =
    board.indices.any { index ->
        board[index]?.startsWith(side) == true &&
            chessMoves(board, index, castlingRights, enPassantTarget).isNotEmpty()
    }

private fun chessSymbol(piece: String): String = when (piece) {
    "wK" -> "♔"; "wQ" -> "♕"; "wR" -> "♖"; "wB" -> "♗"; "wN" -> "♘"; "wP" -> "♙"
    "bK" -> "♚"; "bQ" -> "♛"; "bR" -> "♜"; "bB" -> "♝"; "bN" -> "♞"; "bP" -> "♟"
    else -> ""
}

@Composable
private fun LocalChessGame(onBack: () -> Unit, againstComputer: Boolean = false) {
    var board by remember { mutableStateOf(initialChessBoard()) }
    var whiteTurn by remember { mutableStateOf(true) }
    var castlingRights by remember { mutableStateOf("KQkq") }
    var enPassantTarget by remember { mutableStateOf<Int?>(null) }
    var halfmoveClock by remember { mutableIntStateOf(0) }
    var positionHistory by remember {
        mutableStateOf(listOf(chessPositionKey(initialChessBoard(), "white", "KQkq", null)))
    }
    var selected by remember { mutableIntStateOf(-1) }
    var winner by remember { mutableStateOf<String?>(null) }
    var pendingPromotionTo by remember { mutableIntStateOf(-1) }
    val moves = if (selected >= 0) chessMoves(board, selected, castlingRights, enPassantTarget) else emptyList()
    val currentSide = if (whiteTurn) "w" else "b"
    val checkedKingSquare = if (winner == null && chessIsInCheck(board, currentSide)) board.indexOf(currentSide + "K") else -1
    fun applyLocalChessMove(to: Int, promotion: String = "Q") {
        val from = selected
        val moving = board.getOrNull(from) ?: return
        val isPromotion = moving[1] == 'P' && (to / 8 == 0 || to / 8 == 7)
        val captured = board[to]
        val isEnPassant = moving[1] == 'P' && to == enPassantTarget && captured == null && from % 8 != to % 8
        val updated = applyChessBoardMove(board, from, to, if (isPromotion) promotion else null, enPassantTarget)
        val nextRights = chessNextCastlingRights(castlingRights, moving, from, to, captured)
        val nextEp = if (moving[1] == 'P' && kotlin.math.abs(to - from) == 16) (from + to) / 2 else null
        val nextHalfmove = if (moving[1] == 'P' || captured != null || isEnPassant) 0 else halfmoveClock + 1
        val nextTurnName = if (whiteTurn) "black" else "white"
        val nextHistory = positionHistory + chessPositionKey(updated, nextTurnName, nextRights, nextEp)
        castlingRights = nextRights
        enPassantTarget = nextEp
        halfmoveClock = nextHalfmove
        positionHistory = nextHistory
        board = updated
        selected = -1
        pendingPromotionTo = -1
        val nextSide = if (whiteTurn) "b" else "w"
        val hasLegalMove = chessHasLegalMove(updated, nextSide, castlingRights, enPassantTarget)
        if (!hasLegalMove) {
            winner = if (chessIsInCheck(updated, nextSide)) {
                if (nextSide == "w") "Победили чёрные · мат" else "Победили белые · мат"
            } else {
                "Ничья · пат"
            }
        } else if (nextHalfmove >= 100 || nextHistory.count { it == nextHistory.last() } >= 3 ||
            chessInsufficientMaterial(updated)) {
            winner = "Ничья · правило 50 ходов / повторение / недостаточно материала"
        }
        whiteTurn = !whiteTurn
    }
    LaunchedEffect(board, whiteTurn, winner) {
        if (againstComputer && !whiteTurn && winner == null) {
            delay(350)
            val move = chooseChessComputerMove(board, castlingRights, enPassantTarget)
            if (move != null && !whiteTurn && winner == null) {
                selected = move.first
                applyLocalChessMove(move.second)
            }
        }
    }
    val localStatus = winner ?: when {
        againstComputer && !whiteTurn -> "Компьютер думает…"
        checkedKingSquare >= 0 && whiteTurn -> "Шах белым · ваш ход"
        checkedKingSquare >= 0 -> "Шах чёрным · ход компьютера"
        againstComputer -> "Ваш ход · белые"
        whiteTurn -> "Ход белых"
        else -> "Ход чёрных"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GameHeader(if (againstComputer) "Шахматы · против ИИ" else "Шахматы", onBack)
        Text(localStatus, color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (row in 0..7) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (col in 0..7) {
                        val index = row * 8 + col
                        val piece = board[index]
                        val light = (row + col) % 2 == 0
                        val square = when {
                            index == selected -> GameColors.select.copy(alpha = 0.9f)
                            index == checkedKingSquare -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            index in moves -> GameColors.hint.copy(alpha = 0.7f)
                            light -> GameColors.chessLight
                            else -> GameColors.chessDark
                        }
                        Box(
                            Modifier.size(39.dp).clip(RoundedCornerShape(3.dp)).background(square)
                                .clickable(enabled = winner == null && (!againstComputer || whiteTurn)) {
                                    if (selected >= 0 && index in moves) {
                                        val moving = board[selected]!!
                                        if (moving[1] == 'P' && (index / 8 == 0 || index / 8 == 7)) {
                                            pendingPromotionTo = index
                                        } else {
                                            applyLocalChessMove(index)
                                        }
                                    } else if (piece != null && piece[0] == if (whiteTurn) 'w' else 'b') {
                                        selected = index
                                    } else {
                                        selected = -1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) Text(chessSymbol(piece), color = if (piece[0] == 'w') Color.White else Color(0xFF2B1055), fontSize = 30.sp, style = chessShadow)
                            if (index in moves && piece == null) Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(GameColors.hintDot))
                        }
                    }
                }
            }
        }
        if (pendingPromotionTo >= 0) {
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Выберите фигуру") },
                text = { Text("Во что превратить пешку?") },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Q" to "Ферзь", "R" to "Ладья", "B" to "Слон", "N" to "Конь").forEach { (code, label) ->
                            TextButton(onClick = { applyLocalChessMove(pendingPromotionTo, code) }) { Text(label) }
                        }
                    }
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(if (againstComputer) "Вы играете белыми. Компьютер отвечает чёрными; используется базовая оценка материала и безопасные ходы." else "Локальная партия на одном устройстве: два игрока, специальные ходы, шах, мат и правила ничьей.", color = NexoColors.TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { board = initialChessBoard(); whiteTurn = true; castlingRights = "KQkq"; enPassantTarget = null; halfmoveClock = 0; positionHistory = listOf(chessPositionKey(initialChessBoard(), "white", "KQkq", null)); selected = -1; pendingPromotionTo = -1; winner = null }, colors = ButtonDefaults.buttonColors(containerColor = GameColors.button)) {
            Text("Новая партия", color = Color.White)
        }
    }
}

@Composable
private fun OnlineCheckersGame(
    session: OnlineGameSession,
    currentUserId: String,
    error: String?,
    onMove: (String, String, String, String?, String?, Boolean) -> Unit,
    onCancelInvite: (String) -> Unit,
    onBack: () -> Unit
) {
    var isSubmittingMove by remember(session.id) { mutableStateOf(false) }
    var submittedFromState by remember(session.id) { mutableStateOf<String?>(null) }
    var selected by remember(session.id) { mutableIntStateOf(-1) }
    val state = remember(session.stateJson) { runCatching { JSONObject(session.stateJson) }.getOrDefault(JSONObject()) }
    val chainFrom = if (state.isNull("chain_from")) -1 else state.optInt("chain_from", -1)
    val board = remember(session.stateJson) {
        runCatching {
            val array = JSONObject(session.stateJson).optJSONArray("board") ?: JSONArray()
            List(64) { index -> if (array.isNull(index)) null else array.optString(index) }
        }.getOrDefault(initialCheckersBoard())
    }
    LaunchedEffect(session.stateJson, error) {
        if (error != null || (submittedFromState != null && session.stateJson != submittedFromState)) {
            isSubmittingMove = false
            submittedFromState = null
        }
    }
    LaunchedEffect(chainFrom) {
        selected = chainFrom
    }
    val side = if (currentUserId == session.createdBy) "r" else "b"
    val moves = if (selected >= 0) checkerMoves(board, selected) else emptyList()
    val canMove = !isSubmittingMove && session.status == "active" &&
        session.currentTurnUserId == currentUserId
    val statusText = when {
        session.status == "waiting" -> "Приглашение отправлено. Ожидаем соперника."
        session.status == "cancelled" -> "Партия отменена"
        session.status == "finished" && session.winnerId == currentUserId -> "Вы победили"
        session.status == "finished" -> "Победил соперник"
        isSubmittingMove -> "Отправляем ход…"
        canMove && chainFrom >= 0 -> "Продолжите взятие этой шашкой"
        canMove -> if (side == "r") "Ваш ход · красные" else "Ваш ход · синие"
        else -> "Ход соперника"
    }
    val opponentId = if (currentUserId == session.createdBy) session.opponentId else session.createdBy

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHeader("Шашки · онлайн", onBack)
        Text(statusText, color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (displayRow in 0..7) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (displayCol in 0..7) {
                        val index = if (side == "b") (7 - displayRow) * 8 + (7 - displayCol)
                            else displayRow * 8 + displayCol
                        val piece = board[index]
                        val playable = (index / 8 + index % 8) % 2 == 1
                        val square = when {
                            index == selected -> GameColors.select.copy(alpha = 0.9f)
                            index in moves -> GameColors.hint.copy(alpha = 0.7f)
                            playable -> GameColors.draughtsDark
                            else -> GameColors.draughtsLight
                        }
                        Box(
                            Modifier.size(39.dp).clip(RoundedCornerShape(3.dp)).background(square)
                                .clickable(
                                    enabled = canMove && playable &&
                                        (chainFrom < 0 || index == chainFrom || index in moves)
                                ) {
                                    if (selected >= 0 && index in moves) {
                                        val moving = board[selected] ?: return@clickable
                                        val capturedIndex = if (kotlin.math.abs(index / 8 - selected / 8) == 2) {
                                            (((selected / 8 + index / 8) / 2) * 8) +
                                                ((selected % 8 + index % 8) / 2)
                                        } else -1
                                        val updated = board.toMutableList()
                                        updated[index] = when {
                                            moving == "r" && index / 8 == 0 -> "R"
                                            moving == "b" && index / 8 == 7 -> "B"
                                            else -> moving
                                        }
                                        updated[selected] = null
                                        if (capturedIndex >= 0) updated[capturedIndex] = null

                                        val continues = capturedIndex >= 0 &&
                                            checkerCaptureMoves(updated, index).isNotEmpty()
                                        val nextSide = if (continues) side else if (side == "r") "b" else "r"
                                        val opponentHasPieces = updated.any { it?.lowercase() == nextSide }
                                        val opponentCanMove = opponentHasPieces && hasCheckerMove(updated, nextSide)
                                        val winner = !continues && !opponentCanMove
                                        val newState = JSONObject()
                                            .put("board", JSONArray().apply { updated.forEach { put(it ?: JSONObject.NULL) } })
                                            .put("turn", nextSide)
                                            .put("chain_from", if (continues) index else JSONObject.NULL)
                                        val move = JSONObject()
                                            .put("from", selected)
                                            .put("to", index)
                                            .put("piece", moving)
                                        isSubmittingMove = true
                                        submittedFromState = session.stateJson
                                        selected = if (continues) index else -1
                                        onMove(
                                            session.id,
                                            move.toString(),
                                            newState.toString(),
                                            if (winner) null else if (continues) currentUserId else opponentId,
                                            if (winner) currentUserId else null,
                                            false
                                        )
                                    } else if (piece != null && piece.lowercase() == side &&
                                        (chainFrom < 0 || index == chainFrom)) {
                                        selected = index
                                    } else {
                                        selected = if (chainFrom >= 0) chainFrom else -1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) {
                                Box(
                                    Modifier.size(26.dp).clip(RoundedCornerShape(50))
                                        .background(if (piece.lowercase() == "r") GameColors.red else GameColors.blue).border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (piece != piece.lowercase()) {
                                        Text("★", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (index in moves && piece == null) {
                                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(GameColors.hintDot))
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Обязательное взятие, цепные ходы одной шашкой и превращение в дамку. Дамка ходит на одну клетку по диагонали.",
            color = NexoColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (!error.isNullOrBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (session.status == "waiting" && session.createdBy == currentUserId) {
            TextButton(onClick = { onCancelInvite(session.id) }) {
                Text("Отменить приглашение", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onBack) { Text("Выйти из партии", color = NexoColors.Turquoise) }
    }
}

@Composable
private fun LocalCheckersGame(onBack: () -> Unit, againstComputer: Boolean = false) {
    var board by remember { mutableStateOf(initialCheckersBoard()) }
    var redTurn by remember { mutableStateOf(true) }
    var selected by remember { mutableIntStateOf(-1) }
    var winner by remember { mutableStateOf<String?>(null) }
    var mustContinueCapture by remember { mutableStateOf(false) }
    val moves = if (selected >= 0) checkerMoves(board, selected) else emptyList()
    LaunchedEffect(board, redTurn, winner) {
        if (againstComputer && !redTurn && winner == null) {
            delay(350)
            val nextBoard = chooseCheckersComputerTurn(board)
            board = nextBoard
            redTurn = true
            selected = -1
            mustContinueCapture = false
            if (nextBoard.none { it?.lowercase() == "r" } || !hasCheckerMove(nextBoard, "r")) {
                winner = "Победили синие · компьютер"
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GameHeader(if (againstComputer) "Шашки · против ИИ" else "Шашки", onBack)
        Text(
            winner ?: when {
                againstComputer && !redTurn -> "Компьютер думает…"
                mustContinueCapture -> "Продолжите взятие этой шашкой"
                againstComputer -> "Ваш ход · красные"
                redTurn -> "Ход красных"
                else -> "Ход синих"
            },
            color = NexoColors.Turquoise,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (row in 0..7) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (col in 0..7) {
                        val index = row * 8 + col
                        val piece = board[index]
                        val playable = (row + col) % 2 == 1
                        val square = when {
                            index == selected -> GameColors.select.copy(alpha = 0.9f)
                            index in moves -> GameColors.hint.copy(alpha = 0.7f)
                            playable -> GameColors.draughtsDark
                            else -> GameColors.draughtsLight
                        }
                        Box(
                            Modifier.size(39.dp).clip(RoundedCornerShape(3.dp)).background(square)
                                .clickable(enabled = winner == null && playable && (!mustContinueCapture || index in moves) && (!againstComputer || redTurn)) {
                                    if (selected >= 0 && index in moves) {
                                        val moving = board[selected]!!
                                        val updated = board.toMutableList()
                                        val capturedIndex = if (kotlin.math.abs(index / 8 - selected / 8) == 2) (((selected / 8 + index / 8) / 2) * 8) + ((selected % 8 + index % 8) / 2) else -1
                                        updated[index] = when {
                                            moving == "r" && index / 8 == 0 -> "R"
                                            moving == "b" && index / 8 == 7 -> "B"
                                            else -> moving
                                        }
                                        updated[selected] = null
                                        if (capturedIndex >= 0 && kotlin.math.abs(index / 8 - selected / 8) == 2) updated[capturedIndex] = null
                                        board = updated
                                        val movingSide = moving.lowercase()
                                        val captured = capturedIndex >= 0 && kotlin.math.abs(index / 8 - selected / 8) == 2
                                        val canContinueWithPiece = captured && checkerCaptureMoves(board, index).isNotEmpty()
                                        if (canContinueWithPiece) {
                                            selected = index
                                            mustContinueCapture = true
                                        } else {
                                            selected = -1
                                            mustContinueCapture = false
                                            redTurn = !redTurn
                                            val nextSide = if (redTurn) "r" else "b"
                                            if (board.none { it?.lowercase() == nextSide } || !hasCheckerMove(board, nextSide)) {
                                                winner = if (movingSide == "r") "Победили красные" else "Победили синие"
                                            }
                                        }
                                    } else if (piece != null && piece.lowercase() == if (redTurn) "r" else "b") {
                                        selected = index
                                    } else {
                                        selected = -1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) {
                                Box(Modifier.size(26.dp).clip(RoundedCornerShape(50)).background(if (piece.lowercase() == "r") GameColors.red else GameColors.blue).border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                    if (piece != piece.lowercase()) Text("★", color = Color.White, fontSize = 11.sp)
                                }
                            }
                            if (index in moves && piece == null) Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(GameColors.hintDot))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(if (againstComputer) "Вы играете красными. Компьютер играет синими и выполняет обязательные взятия." else "Обязательное взятие, цепные ходы и превращение в дамку. Два игрока за одним устройством.", color = NexoColors.TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            board = initialCheckersBoard()
            redTurn = true
            selected = -1
            winner = null
            mustContinueCapture = false
        }, colors = ButtonDefaults.buttonColors(containerColor = GameColors.button)) {
            Text("Новая партия", color = Color.White)
        }
    }
}

private fun createFleet(): Set<Int> {
    val sizes = listOf(4, 3, 3, 2, 2, 2, 1, 1, 1, 1)
    repeat(20) {
        val ships = mutableSetOf<Int>()
        var complete = true
        for (size in sizes) {
            var placed = false
            var attempts = 0
            while (!placed && attempts < 1000) {
                attempts++
                val horizontal = Random.nextBoolean()
                val row = Random.nextInt(10)
                val col = Random.nextInt(10)
                val cells = (0 until size).map { offset ->
                    if (horizontal) row * 10 + col + offset else (row + offset) * 10 + col
                }
                val inBounds = if (horizontal) col + size <= 10 else row + size <= 10
                if (!inBounds) continue
                val neighbors = cells.flatMap { cell ->
                    val r = cell / 10
                    val c = cell % 10
                    (-1..1).flatMap { dr -> (-1..1).mapNotNull { dc ->
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0..9 && nc in 0..9) nr * 10 + nc else null
                    } }
                }
                if (neighbors.none { it in ships }) {
                    ships.addAll(cells)
                    placed = true
                }
            }
            if (!placed) {
                complete = false
                break
            }
        }
        if (complete) return ships
    }

    // Guaranteed valid fallback: all ships are separated horizontally and vertically.
    return buildSet {
        addAll((0..3).map { it })
        addAll((0..2).map { 20 + it })
        addAll((0..2).map { 26 + it })
        addAll((0..1).map { 40 + it })
        addAll((0..1).map { 44 + it })
        addAll((0..1).map { 48 + it })
        addAll(listOf(60, 62, 64, 66))
    }
}

@Composable
private fun FleetBoard(
    title: String,
    ships: Set<Int>,
    shots: Set<Int>,
    showShips: Boolean,
    onShot: ((Int) -> Unit)? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(5.dp))
        for (row in 0..9) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (col in 0..9) {
                    val index = row * 10 + col
                    val hit = index in shots && index in ships
                    val miss = index in shots && index !in ships
                    val background = when {
                        hit -> GameColors.hit
                        miss -> GameColors.miss
                        showShips && index in ships -> GameColors.ship
                        else -> GameColors.water
                    }
                    Box(
                        Modifier.size(27.dp).clip(RoundedCornerShape(3.dp)).background(background)
                            .clickable(enabled = onShot != null && index !in shots) { onShot?.invoke(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (hit) Text("×", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        else if (miss) Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(Color.White))
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineBattleshipGame(
    session: OnlineGameSession,
    currentUserId: String,
    ownFleet: List<Int>,
    error: String?,
    onShot: (String, Int) -> Unit,
    onCancelInvite: (String) -> Unit,
    onBack: () -> Unit
) {
    var isSubmittingShot by remember(session.id) { mutableStateOf(false) }
    var submittedFromState by remember(session.id) { mutableStateOf<String?>(null) }
    val shots = remember(session.stateJson) {
        runCatching {
            val array = JSONObject(session.stateJson).optJSONArray("shots") ?: JSONArray()
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                Triple(item.optString("by"), item.optInt("cell", -1), item.optBoolean("hit"))
            }.filter { it.first.isNotBlank() && it.second in 0..99 }
        }.getOrDefault(emptyList())
    }
    LaunchedEffect(session.stateJson, error) {
        if (error != null || (submittedFromState != null && session.stateJson != submittedFromState)) {
            isSubmittingShot = false
            submittedFromState = null
        }
    }
    val myShots = shots.filter { it.first == currentUserId }
    val incomingShots = shots.filter { it.first != currentUserId }
    val targetCells = myShots.map { it.second }.toSet()
    val targetHits = myShots.filter { it.third }.map { it.second }.toSet()
    val ownShotCells = incomingShots.map { it.second }.toSet()
    val canShoot = ownFleet.size == 20 && !isSubmittingShot && session.status == "active" &&
        session.currentTurnUserId == currentUserId
    val statusText = when {
        session.status == "waiting" -> "Приглашение отправлено. Ожидаем соперника."
        session.status == "cancelled" -> "Партия отменена"
        session.status == "finished" && session.winnerId == currentUserId -> "Вы победили!"
        session.status == "finished" -> "Победил соперник"
        ownFleet.size != 20 -> "Загружаем ваш флот…"
        isSubmittingShot -> "Отправляем выстрел…"
        canShoot -> "Ваш ход · выберите клетку"
        else -> "Ход соперника"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GameHeader("Морской бой · онлайн", onBack)
        Text(statusText, color = NexoColors.Turquoise, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        FleetBoard(
            title = "Поле соперника · выстрелы",
            ships = targetHits,
            shots = targetCells,
            showShips = false,
            onShot = if (canShoot) { cell ->
                if (cell !in targetCells) {
                    isSubmittingShot = true
                    submittedFromState = session.stateJson
                    onShot(session.id, cell)
                }
            } else null
        )
        Spacer(Modifier.height(12.dp))
        FleetBoard(
            title = "Ваш флот · выстрелы соперника",
            ships = ownFleet.toSet(),
            shots = ownShotCells,
            showShips = true
        )
        if (ownFleet.size != 20) {
            Text(
                error ?: "Загружаем ваш флот…",
                color = if (error.isNullOrBlank()) NexoColors.TextSecondary else MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Text(
            "Попадание сохраняет ход. После промаха ход переходит сопернику.",
            color = NexoColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (!error.isNullOrBlank() && ownFleet.size == 20) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (session.status == "waiting" && session.createdBy == currentUserId) {
            TextButton(onClick = { onCancelInvite(session.id) }) {
                Text("Отменить приглашение", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onBack) { Text("Выйти из партии", color = NexoColors.Turquoise) }
    }
}

@Composable
private fun LocalBattleshipGame(onBack: () -> Unit) {
    var playerShips by remember { mutableStateOf(createFleet()) }
    var computerShips by remember { mutableStateOf(createFleet()) }
    var playerShots by remember { mutableStateOf(emptySet<Int>()) }
    var computerShots by remember { mutableStateOf(emptySet<Int>()) }
    var result by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("Ваш ход: выберите клетку на поле соперника") }
    fun reset() {
        playerShips = createFleet()
        computerShips = createFleet()
        playerShots = emptySet()
        computerShots = emptySet()
        result = null
        message = "Ваш ход: выберите клетку на поле соперника"
    }
    fun fire(index: Int) {
        if (result != null || index in playerShots) return

        playerShots = playerShots + index
        if (computerShips.all { it in playerShots }) {
            result = "Вы победили!"
            message = "Все корабли противника потоплены"
            return
        }

        if (index in computerShips) {
            message = "Попадание! Ваш ход продолжается"
            return
        }

        var updatedComputerShots = computerShots
        var computerHit = false
        do {
            val candidates = (0..99).filter { it !in updatedComputerShots }
            if (candidates.isEmpty()) break
            val cpuShot = candidates.random()
            updatedComputerShots = updatedComputerShots + cpuShot
            computerHit = cpuShot in playerShips
        } while (computerHit && !playerShips.all { it in updatedComputerShots })

        computerShots = updatedComputerShots
        if (playerShips.all { it in computerShots }) {
            result = "Компьютер победил"
            message = "Все ваши корабли потоплены"
            return
        }
        message = if (computerHit) {
            "Компьютер попал. Его ход продолжается"
        } else {
            "Компьютер промахнулся. Ваш ход"
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GameHeader("Морской бой", onBack)
        Text(result ?: message, color = if (result != null) NexoColors.Turquoise else NexoColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(9.dp))
        FleetBoard(
            title = "Поле противника · нажмите для выстрела",
            ships = computerShips,
            shots = playerShots,
            showShips = false,
            onShot = { fire(it) }
        )
        Spacer(Modifier.height(12.dp))
        FleetBoard(
            title = "Ваш флот",
            ships = playerShips,
            shots = computerShots,
            showShips = true
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(GameColors.ship))
                Spacer(Modifier.width(4.dp)); Text("Корабль", color = NexoColors.TextSecondary, fontSize = 10.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(GameColors.hit))
                Spacer(Modifier.width(4.dp)); Text("Попадание", color = NexoColors.TextSecondary, fontSize = 10.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(GameColors.miss))
                Spacer(Modifier.width(4.dp)); Text("Мимо", color = NexoColors.TextSecondary, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = { reset() }, colors = ButtonDefaults.buttonColors(containerColor = GameColors.button)) {
            Text("Новая партия", color = Color.White)
        }
        Text("Флот расставляется автоматически. Игра идёт против компьютера на одном устройстве.", color = NexoColors.TextSecondary, fontSize = 11.sp)
    }
}
