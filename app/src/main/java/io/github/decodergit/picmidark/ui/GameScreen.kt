/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.decodergit.picmidark.BuildConfig
import io.github.decodergit.picmidark.GameUiState
import io.github.decodergit.picmidark.GameViewModel
import io.github.decodergit.picmidark.R
import io.github.decodergit.picmidark.core.PaintMode
import java.util.Locale

internal fun formatElapsed(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, secs)
    }
}

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onOpenRecords: () -> Unit,
    onOpenSettings: () -> Unit,
    onShowAbout: () -> Unit,
) {
    val state = viewModel.uiState

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PicmiBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        GameHeader(
            state = state,
            viewModel = viewModel,
            onOpenRecords = onOpenRecords,
            onOpenSettings = onOpenSettings,
            onShowAbout = onShowAbout,
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            val availableWidthDp = maxWidth.value
            val availableHeightDp = maxHeight.value

            androidx.compose.runtime.LaunchedEffect(availableWidthDp, availableHeightDp) {
                viewModel.setPlayArea(availableWidthDp, availableHeightDp)
            }

            if (state.hasGame) {
                Box(Modifier.fillMaxSize()) {
                    BoardArea(
                        state = state,
                        viewModel = viewModel,
                        availableWidthDp = availableWidthDp,
                        availableHeightDp = availableHeightDp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    OverviewThumbnail(
                        state = state,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            }
        }

        BottomBar(
            state = state,
            onUndo = viewModel::undo,
            onMode = viewModel::selectMode,
        )
    }

    if (state.winDialogVisible) {
        WinDialog(
            state = state,
            time = formatElapsed(viewModel.elapsedSeconds),
            onNewGame = viewModel::newGame,
            onDismiss = viewModel::dismissWinDialog,
        )
    }
}

@Composable
private fun GameHeader(
    state: GameUiState,
    viewModel: GameViewModel,
    onOpenRecords: () -> Unit,
    onOpenSettings: () -> Unit,
    onShowAbout: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timer = formatElapsed(viewModel.elapsedSeconds)
    val iconColor = PicmiText.copy(alpha = 0.9f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Picmi Dark",
            style = TextStyle(
                color = PicmiText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (state.hasGame) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${state.cols} × ${state.rows}",
                style = TextStyle(
                    color = PicmiMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = timer,
            modifier = Modifier.width(52.dp),
            textAlign = TextAlign.End,
            style = TextStyle(
                color = PicmiText.copy(alpha = 0.82f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )
        HeaderIconButton(
            icon = painterResource(R.drawable.ic_hint),
            description = "Подсказка",
            enabled = state.hasGame && !state.finished,
            onClick = viewModel::hint,
        )
        Box {
            HeaderIconButton(
                icon = painterResource(R.drawable.ic_more_vert),
                description = "Меню",
                enabled = true,
                onClick = { menuExpanded = true },
            )
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = PicmiSurfaceHi,
            ) {
                DropdownMenuItem(
                    text = { Text("Новая игра", color = PicmiText) },
                    onClick = {
                        menuExpanded = false
                        viewModel.newGame()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Рекорды", color = PicmiText) },
                    onClick = {
                        menuExpanded = false
                        onOpenRecords()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Настройки", color = PicmiText) },
                    onClick = {
                        menuExpanded = false
                        onOpenSettings()
                    },
                )
                DropdownMenuItem(
                    text = { Text("О программе", color = PicmiText) },
                    onClick = {
                        menuExpanded = false
                        onShowAbout()
                    },
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: Painter,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            painter = icon,
            contentDescription = description,
            tint = if (enabled) PicmiText.copy(alpha = 0.88f) else PicmiText.copy(alpha = 0.3f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun BottomBar(
    state: GameUiState,
    onUndo: () -> Unit,
    onMode: (PaintMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        CircleIconButton(
            icon = painterResource(R.drawable.ic_undo),
            description = "Отменить",
            enabled = state.canUndo && !state.finished,
            onClick = onUndo,
        )
        ModeButton(
            mode = PaintMode.Box,
            selected = state.mode == PaintMode.Box,
            onClick = { onMode(PaintMode.Box) },
        )
        ModeButton(
            mode = PaintMode.Cross,
            selected = state.mode == PaintMode.Cross,
            onClick = { onMode(PaintMode.Cross) },
        )
    }
}

@Composable
private fun CircleIconButton(
    icon: Painter,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(PicmiSurface)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)), CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = description,
            tint = if (enabled) PicmiText.copy(alpha = 0.9f) else PicmiText.copy(alpha = 0.3f),
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun ModeButton(
    mode: PaintMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val glyphColor = if (selected) Color.White else PicmiText.copy(alpha = 0.78f)
    val description = when (mode) {
        PaintMode.Box -> "Режим: квадратик"
        PaintMode.Cross -> "Режим: крестик"
    }
    val background = if (selected) {
        Brush.linearGradient(listOf(PicmiAccent, PicmiAccentDark))
    } else {
        Brush.linearGradient(listOf(PicmiSurface, PicmiSurface))
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(background)
            .then(
                if (selected) {
                    Modifier.border(2.dp, PicmiAccent.copy(alpha = 0.35f), CircleShape)
                } else {
                    Modifier.border(BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)), CircleShape)
                }
            )
            .clickable(
                role = Role.Button,
                onClick = {
                    if (!selected) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
            )
            .semantics {
                contentDescription = description
                stateDescription = if (selected) "Выбрано" else "Не выбрано"
            },
        contentAlignment = Alignment.Center,
    ) {
        when (mode) {
            PaintMode.Box -> SquareGlyph(color = glyphColor, size = 30.dp)
            PaintMode.Cross -> CrossGlyph(color = glyphColor, size = 30.dp)
        }
    }
}

@Composable
private fun SquareGlyph(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val side = this.size.minDimension * 0.84f
        val left = (this.size.width - side) / 2f
        val top = (this.size.height - side) / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.24f, side * 0.24f),
        )
    }
}

@Composable
private fun CrossGlyph(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val half = this.size.minDimension * 0.40f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val stroke = this.size.minDimension * 0.115f
        drawLine(
            color = color,
            start = Offset(cx - half, cy - half),
            end = Offset(cx + half, cy + half),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx + half, cy - half),
            end = Offset(cx - half, cy + half),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun WinDialog(
    state: GameUiState,
    time: String,
    onNewGame: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PicmiSurfaceHi,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Решено!",
                color = PicmiText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text(
                    text = "Сетка ${state.cols} × ${state.rows}",
                    color = PicmiMuted,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Время: $time",
                    color = PicmiGreen,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onNewGame) {
                Text("Новая игра", color = PicmiAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = PicmiMuted)
            }
        },
    )
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PicmiSurfaceHi,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "О программе",
                color = PicmiText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text(
                    text = "Picmi Dark для Android · ${BuildConfig.VERSION_NAME}",
                    color = PicmiText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "GitHub: github.com/decodergit",
                    color = PicmiAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(role = Role.Button) {
                        uriHandler.openUri("https://github.com/decodergit")
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Случайные нонограммы. Логика, уровни и тёмная палитра — из форка picmi-dark, основанного на KDE Picmi 25.12.0.\n\nАвторы upstream: Jakob Gruber и участники KDE. Лицензия GPL-2.0-or-later.",
                    color = PicmiMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = PicmiAccent, fontWeight = FontWeight.Bold)
            }
        },
    )
}
