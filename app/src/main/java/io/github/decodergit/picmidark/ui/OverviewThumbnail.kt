/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * Аналог overview-миникарты из Picmi: маленькое отражение текущего поля
 * в верхнем левом углу. Пустые клетки еле заметны, квадратики — акцентом,
 * крестики — серым.
 */
package io.github.decodergit.picmidark.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.decodergit.picmidark.GameUiState
import io.github.decodergit.picmidark.core.CellState
import kotlin.math.min

@Composable
fun OverviewThumbnail(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(PicmiSurface)
            .border(
                BorderStroke(1.dp, PicmiAccent.copy(alpha = 0.28f)),
                RoundedCornerShape(16.dp),
            )
            .semantics { contentDescription = "Миниатюра поля" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            val cols = state.cols
            val rows = state.rows
            if (cols > 0 && rows > 0) {
                val cell = min(size.width / cols, size.height / rows).coerceAtLeast(1f)
                val left = (size.width - cell * cols) / 2f
                val top = (size.height - cell * rows) / 2f
                val inset = cell * 0.12f
                val radius = CornerRadius(cell * 0.20f, cell * 0.20f)
                val crossStroke = (cell * 0.13f).coerceAtLeast(0.6f)

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val value = state.cells.getOrNull(r * cols + c) ?: CellState.Nothing
                        val x = left + c * cell
                        val y = top + r * cell
                        when (value) {
                            CellState.Box -> drawRoundRect(
                                color = PicmiAccent,
                                topLeft = Offset(x + inset, y + inset),
                                size = Size(cell - 2 * inset, cell - 2 * inset),
                                cornerRadius = radius,
                            )
                            CellState.Cross -> {
                                val cx = x + cell / 2f
                                val cy = y + cell / 2f
                                val half = cell * 0.30f
                                drawLine(
                                    color = PicmiCross.copy(alpha = 0.85f),
                                    start = Offset(cx - half, cy - half),
                                    end = Offset(cx + half, cy + half),
                                    strokeWidth = crossStroke,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    color = PicmiCross.copy(alpha = 0.85f),
                                    start = Offset(cx + half, cy - half),
                                    end = Offset(cx - half, cy + half),
                                    strokeWidth = crossStroke,
                                    cap = StrokeCap.Round,
                                )
                            }
                            CellState.Nothing -> drawRoundRect(
                                color = PicmiGrid.copy(alpha = 0.9f),
                                topLeft = Offset(x + inset, y + inset),
                                size = Size(cell - 2 * inset, cell - 2 * inset),
                                cornerRadius = radius,
                            )
                        }
                    }
                }
            }
        }
    }
}
