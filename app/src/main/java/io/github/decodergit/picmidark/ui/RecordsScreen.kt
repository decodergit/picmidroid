/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.decodergit.picmidark.GameViewModel
import io.github.decodergit.picmidark.core.GameRecord
import io.github.decodergit.picmidark.R

@Composable
fun RecordsScreen(
    viewModel: GameViewModel,
    onClose: () -> Unit,
) {
    val records = viewModel.records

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
                text = "Рекорды",
                color = PicmiText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        if (records.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Пока пусто",
                        color = PicmiText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Решите первую случайную головоломку — здесь появится лучшее время для каждого размера сетки.",
                        color = PicmiMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "ТАБЛИЦА РЕКОРДОВ",
                    color = PicmiAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PicmiSurface)
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)),
                            RoundedCornerShape(20.dp),
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    TableRow(
                        grid = "СЕТКА",
                        time = "ЛУЧШЕЕ ВРЕМЯ",
                        wins = "ПОБЕД",
                        header = true,
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
                    records.forEachIndexed { index, record ->
                        if (index > 0) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.045f), thickness = 1.dp)
                        }
                        TableRow(
                            grid = "${record.cols} × ${record.rows}",
                            time = formatElapsed(record.bestSeconds),
                            wins = record.wins.toString(),
                            header = false,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Время включает штрафы за подсказки. Для каждого размера хранится лучшее время и число побед.",
                    color = PicmiMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TableRow(
    grid: String,
    time: String,
    wins: String,
    header: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = if (header) 2.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = grid,
            modifier = Modifier.weight(1f),
            color = if (header) PicmiMuted else PicmiText,
            fontSize = if (header) 10.sp else 15.sp,
            fontWeight = if (header) FontWeight.Medium else FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(
            text = time,
            modifier = Modifier.width(112.dp),
            textAlign = TextAlign.End,
            color = if (header) PicmiMuted else PicmiGreen,
            fontSize = if (header) 10.sp else 16.sp,
            fontWeight = if (header) FontWeight.Medium else FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(
            text = wins,
            modifier = Modifier.width(58.dp),
            textAlign = TextAlign.End,
            color = if (header) PicmiMuted else PicmiMuted,
            fontSize = if (header) 10.sp else 14.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
