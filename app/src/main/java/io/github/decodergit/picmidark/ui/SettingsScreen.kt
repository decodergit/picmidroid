/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.decodergit.picmidark.GameViewModel
import io.github.decodergit.picmidark.R
import io.github.decodergit.picmidark.core.GridSizing

@Composable
fun SettingsScreen(
    viewModel: GameViewModel,
    onClose: () -> Unit,
) {
    val settings = viewModel.settings
    val state = viewModel.uiState
    val maxCols = viewModel.maxManualCols()
    val maxRows = viewModel.maxManualRows()

    val initialCols = (if (settings.auto) state.cols else settings.cols)
        .coerceIn(GridSizing.MIN_SIZE, maxCols)
    val initialRows = (if (settings.auto) state.rows else settings.rows)
        .coerceIn(GridSizing.MIN_SIZE, maxRows)

    var auto by rememberSaveable { mutableStateOf(settings.auto) }
    var cols by rememberSaveable { mutableIntStateOf(initialCols) }
    var rows by rememberSaveable { mutableIntStateOf(initialRows) }

    val safeCols = cols.coerceIn(GridSizing.MIN_SIZE, maxCols)
    val safeRows = rows.coerceIn(GridSizing.MIN_SIZE, maxRows)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PicmiBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 4.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "Назад",
                    tint = PicmiText.copy(alpha = 0.9f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "Настройки",
                color = PicmiText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "РАЗМЕР СЕТКИ",
                color = PicmiAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Игра каждый раз создаёт новую случайную нонограмму. По умолчанию число столбцов и строк подбирается так, чтобы сетка занимала максимум экрана.",
                color = PicmiMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(PicmiSurface)
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Подбирать под экран",
                            color = PicmiText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Клетки остаются крупными",
                            color = PicmiMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Switch(
                        checked = auto,
                        onCheckedChange = {
                            auto = it
                            viewModel.updateSettings(it, safeCols, safeRows)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PicmiAccentDark,
                            checkedBorderColor = PicmiAccent,
                            uncheckedThumbColor = PicmiMuted,
                            uncheckedTrackColor = PicmiSurfaceHi,
                            uncheckedBorderColor = PicmiGrid,
                        ),
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (auto) {
                    Text(
                        text = if (settings.auto) {
                            "Следующая игра подберёт сетку под экран автоматически. Текущая партия: ${state.cols} × ${state.rows}."
                        } else {
                            "Авторазмер сохранён и применится к следующей игре."
                        },
                        color = PicmiMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                    SizeStepper(
                        label = "Столбцы",
                        value = safeCols,
                        min = GridSizing.MIN_SIZE,
                        max = maxCols,
                        onChange = {
                            cols = it
                            viewModel.updateSettings(auto, it, safeRows)
                        },
                    )
                    SizeStepper(
                        label = "Строки",
                        value = safeRows,
                        min = GridSizing.MIN_SIZE,
                        max = maxRows,
                        onChange = {
                            rows = it
                            viewModel.updateSettings(auto, safeCols, it)
                        },
                    )
                    Text(
                        text = "Для этого экрана помещается до $maxCols столбцов и до $maxRows строк: клетка останется не меньше ${GridSizing.MIN_CELL_DP.toInt()} dp. Размер больше поставить нельзя.",
                        color = PicmiMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Настройки сохраняются сразу. Новый размер применится к следующей новой игре, текущая партия продолжится.",
                color = PicmiMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(24.dp))
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PicmiAccentDark,
                contentColor = Color.White,
            ),
        ) {
            Text(
                text = "Готово",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SizeStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = PicmiText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton(
                symbol = "−",
                description = "Уменьшить: $label",
                enabled = value > min,
                onClick = { onChange((value - 1).coerceAtLeast(min)) },
            )
            Text(
                text = value.toString(),
                modifier = Modifier.width(40.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = PicmiText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            StepperButton(
                symbol = "+",
                description = "Увеличить: $label",
                enabled = value < max,
                onClick = { onChange((value + 1).coerceAtMost(max)) },
            )
        }
    }
}

@Composable
private fun StepperButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) PicmiSurfaceHi else PicmiSurface)
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.07f else 0.03f)),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = if (enabled) PicmiText else PicmiText.copy(alpha = 0.28f),
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
