package com.nexo.family.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors

@Composable
fun LockScreen(
    pinEnabled: Boolean,
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlockSuccess: () -> Unit,
    onTriggerBiometric: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) onTriggerBiometric()
    }

    fun enterDigit(digit: String) {
        if (enteredPin.length >= 4) return
        errorText = null
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 4) {
            if (onVerifyPin(next)) {
                onUnlockSuccess()
            } else {
                errorText = "Неверный PIN-код"
                enteredPin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        NexoColors.DeepNavy,
                        NexoColors.SurfaceBar,
                        NexoColors.DeepNavy
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(NexoColors.Turquoise, NexoColors.Purple)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Защищённое приложение",
                    tint = NexoColors.OnAccent,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "С возвращением",
                color = NexoColors.TextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "КРУГ  ·  ЛИЧНОЕ ПРОСТРАНСТВО",
                color = NexoColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = NexoColors.GraphiteCard.copy(alpha = 0.94f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    NexoColors.CardBorder.copy(alpha = 0.8f)
                ),
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (pinEnabled) "Введите PIN-код" else "Подтвердите личность",
                        color = NexoColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = if (pinEnabled) "Используйте 4 цифры для разблокировки" else "Воспользуйтесь биометрией устройства",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )

                    if (pinEnabled) {
                        Spacer(Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.semantics {
                                contentDescription = "Введено ${enteredPin.length} из 4 цифр PIN-кода"
                            },
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(4) { index ->
                                val filled = index < enteredPin.length
                                val dotColor by animateColorAsState(
                                    targetValue = if (filled) NexoColors.Turquoise else NexoColors.GraphiteElevated,
                                    label = "pin-indicator"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(if (filled) 15.dp else 13.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }

                        if (errorText != null) {
                            Spacer(Modifier.height(13.dp))
                            Text(
                                text = errorText.orEmpty(),
                                color = NexoColors.DangerRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                }
                            )
                        }

                        Spacer(Modifier.height(24.dp))
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9")
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    row.forEach { digit ->
                                        PinKeyButton(label = digit) { enterDigit(digit) }
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (biometricEnabled) {
                                    BiometricKeyButton(onClick = onTriggerBiometric)
                                } else {
                                    Spacer(Modifier.size(68.dp))
                                }
                                PinKeyButton(label = "0") { enterDigit("0") }
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(NexoColors.GraphiteElevated)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "Удалить последнюю цифру"
                                        ) {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                                errorText = null
                                            }
                                        }
                                        .semantics {
                                            contentDescription = "Удалить последнюю цифру PIN-кода"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backspace,
                                        contentDescription = null,
                                        tint = NexoColors.TextPrimary
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onTriggerBiometric,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(17.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoColors.Turquoise,
                                contentColor = NexoColors.OnAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Разблокировать",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Ваши семейные чаты и данные под защитой",
                color = NexoColors.TextSecondary.copy(alpha = 0.8f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PinKeyButton(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Цифра $label"
            ) { onClick() }
            .semantics { contentDescription = "Цифра $label" },
        shape = CircleShape,
        color = NexoColors.GraphiteElevated,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            NexoColors.CardBorder.copy(alpha = 0.65f)
        ),
        tonalElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = NexoColors.TextPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BiometricKeyButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(NexoColors.PurpleDim)
            .clickable(
                role = Role.Button,
                onClickLabel = "Разблокировать с помощью биометрии",
                onClick = onClick
            )
            .semantics { contentDescription = "Разблокировать с помощью биометрии" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Fingerprint,
            contentDescription = null,
            tint = NexoColors.Purple,
            modifier = Modifier.size(30.dp)
        )
    }
}
