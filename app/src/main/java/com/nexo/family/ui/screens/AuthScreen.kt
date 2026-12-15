package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors

@Composable
fun AuthScreen(
    supabaseUrl: String,
    supabaseAnonKey: String,
    isServerConfigured: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    noticeMessage: String?,
    onSaveServerConfig: (String, String) -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onRequestPasswordReset: (String) -> Unit,
    recoveryToken: String?,
    onCompletePasswordRecovery: (String) -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var isResetMode by remember { mutableStateOf(false) }
    LaunchedEffect(recoveryToken) { if (!recoveryToken.isNullOrBlank()) isResetMode = true }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoColors.DeepNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Brand Header
        NexoCard(borderColor = NexoColors.Turquoise.copy(alpha = 0.28f)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                NexoColors.Turquoise.copy(alpha = 0.10f),
                                NexoColors.Purple.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(NexoColors.Turquoise, NexoColors.Purple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = "Круг", tint = NexoColors.OnAccent, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("КРУГ", color = NexoColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("Ваша семья ближе", color = NexoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "Общайтесь, делитесь моментами и планируйте вместе — в одном защищённом пространстве.",
                    color = NexoColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        if (!isServerConfigured) {
            NexoCard {
                Text(
                    "Сервер не настроен в этой сборке. Установите официальную сборку приложения или проверьте настройки публикации.",
                    color = NexoColors.WarningAmber,
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp
                )
            }
        } else {
            NexoCard(borderColor = NexoColors.SuccessGreen.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = NexoColors.SuccessGreen)
                    Spacer(Modifier.width(10.dp))
                    Text("Защищённое подключение активно", color = NexoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Auth Card
        NexoCard {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isResetMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isRegisterMode,
                            onClick = { isRegisterMode = false },
                            label = { Text("Вход") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoColors.TurquoiseDim,
                                selectedLabelColor = NexoColors.Turquoise
                            )
                        )
                        FilterChip(
                            selected = isRegisterMode,
                            onClick = { isRegisterMode = true },
                            label = { Text("Регистрация") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoColors.PurpleDim,
                                selectedLabelColor = NexoColors.Purple
                            )
                        )
                    }
                } else if (recoveryToken.isNullOrBlank()) {
                    TextButton(
                        onClick = { isResetMode = false; password = "" },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Вернуться ко входу", color = NexoColors.Turquoise)
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = NexoColors.TextSecondary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None, autoCorrect = false),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (isResetMode) "Новый пароль (от 6 символов)" else "Пароль (от 6 символов)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = NexoColors.TextSecondary) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Скрыть пароль" else "Показать пароль",
                                tint = NexoColors.TextSecondary
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = NexoColors.DangerRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            color = NexoColors.DangerRed,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!noticeMessage.isNullOrBlank()) {
                    Surface(
                        color = NexoColors.SuccessGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = noticeMessage,
                            color = NexoColors.SuccessGreen,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!isResetMode && !isRegisterMode) TextButton(onClick = { isResetMode = true; password = "" }, enabled = !isLoading && isServerConfigured && email.isNotBlank(), modifier = Modifier.align(Alignment.End)) { Text("Забыли пароль?", color = NexoColors.Turquoise) }

                Button(
                    onClick = {
                        when { isResetMode && !recoveryToken.isNullOrBlank() -> onCompletePasswordRecovery(password); isResetMode -> onRequestPasswordReset(email); isRegisterMode -> onSignUp(email, password); else -> onSignIn(email, password) }
                    },
                    enabled = !isLoading && isServerConfigured && if (isResetMode) { if (recoveryToken.isNullOrBlank()) email.isNotBlank() else password.length >= 6 } else { email.isNotBlank() && password.length >= 6 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRegisterMode) NexoColors.Purple else NexoColors.Turquoise,
                        contentColor = if (isRegisterMode) NexoColors.TextPrimary else NexoColors.OnAccent
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = NexoColors.OnAccent
                        )
                    } else {
                        Text(
                            text = when { isResetMode && recoveryToken.isNullOrBlank() -> "Отправить письмо"; isResetMode -> "Сохранить новый пароль"; isRegisterMode -> "Создать аккаунт"; else -> "Войти в Круг" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
