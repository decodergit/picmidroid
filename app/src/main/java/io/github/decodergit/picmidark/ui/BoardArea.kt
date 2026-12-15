/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.decodergit.picmidark.GameUiState
import io.github.decodergit.picmidark.GameViewModel
import io.github.decodergit.picmidark.core.CellPos
import io.github.decodergit.picmidark.core.CellState
import io.github.decodergit.picmidark.core.GridSizing
import io.github.decodergit.picmidark.core.Streak
import kotlin.math.floor

/** Геометрия поля в пикселях. Координаты — относительно левого верхнего угла
 *  прямоугольника «подсказки + доска», который центрируется в игровой области. */
private data class BoardGeometry(
    val cellPx: Float,
    val rowClueUnits: Float,
    val topClueUnits: Float,
    val cols: Int,
    val rows: Int,
) {
    val boardLeftPx: Float get() = rowClueUnits * cellPx
    val boardTopPx: Float get() = topClueUnits * cellPx
    val boardWidthPx: Float get() = cols * cellPx
    val boardHeightPx: Float get() = rows * cellPx
    val groupWidthPx: Float get() = (cols + rowClueUnits) * cellPx
    val groupHeightPx: Float get() = (rows + topClueUnits) * cellPx

    fun cellAt(offset: Offset): CellPos? {
        val x = offset.x - boardLeftPx
        val y = offset.y - boardTopPx
        if (x < 0f || y < 0f || x >= boardWidthPx || y >= boardHeightPx) return null
        val col = floor(x / cellPx).toInt()
        val row = floor(y / cellPx).toInt()
        if (col !in 0 until cols || row !in 0 until rows) return null
        return CellPos(col, row)
    }
}

private fun clueValues(clues: List<List<Streak>>): List<List<Int>> =
    clues.map { line -> line.map { it.value } }

@Composable
private fun rememberBoardGeometry(
    state: GameUiState,
    availableWidthDp: Float,
    availableHeightDp: Float,
): BoardGeometry {
    val density = LocalDensity.current.density
    return remember(
        state.cols,
        state.rows,
        state.rowClues,
        state.colClues,
        availableWidthDp,
        availableHeightDp,
        density,
    ) {
        val units = GridSizing.clueUnits(
            clueValues(state.rowClues),
            clueValues(state.colClues),
        )
        val cellDp = GridSizing.cellSizeDp(
            availableWidthDp = availableWidthDp,
            availableHeightDp = availableHeightDp,
            cols = state.cols,
            rows = state.rows,
            units = units,
        )
        val cellPx = floor(cellDp * density).coerceAtLeast(1f)
        BoardGeometry(
            cellPx = cellPx,
            rowClueUnits = units.rowClueUnits,
            topClueUnits = units.topClueUnits,
            cols = state.cols,
            rows = state.rows,
        )
    }
}

@Composable
fun BoardArea(
    state: GameUiState,
    viewModel: GameViewModel,
    availableWidthDp: Float,
    availableHeightDp: Float,
    modifier: Modifier = Modifier,
) {
    val geometry = rememberBoardGeometry(state, availableWidthDp, availableHeightDp)
    val density = LocalDensity.current
    val groupWidth = with(density) { geometry.groupWidthPx.toDp() }
    val groupHeight = with(density) { geometry.groupHeightPx.toDp() }

    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(groupWidth, groupHeight)
                .then(
                    if (!state.finished) {
                        Modifier.pointerInput(geometry) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val start = geometry.cellAt(down.position)
                                if (start == null) {
                                    down.consume()
                                    waitForUpOrCancellation()?.consume()
                                    return@awaitEachGesture
                                }
                                viewModel.onBoardTouchStart(start.x, start.y)
                                down.consume()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.id != down.id && it.pressed }) {
                                        viewModel.onBoardTouchEnd()
                                        event.changes.forEach { it.consume() }
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        viewModel.onBoardTouchEnd()
                                        change.consume()
                                        break
                                    }
                                    val cell = geometry.cellAt(change.position)
                                    if (cell != null) {
                                        viewModel.onBoardTouchMove(cell.x, cell.y)
                                    }
                                    change.consume()
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawBoard(state, geometry)
            }
        }
    }
}

private val clueTypeface: Typeface by lazy {
    Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

private fun DrawScope.drawBoard(state: GameUiState, geometry: BoardGeometry) {
    val cell = geometry.cellPx
    val boardLeft = geometry.boardLeftPx
    val boardTop = geometry.boardTopPx
    val boardWidth = geometry.boardWidthPx
    val boardHeight = geometry.boardHeightPx
    val corner = cell * 0.16f
    val boardRect = Rect(boardLeft, boardTop, boardLeft + boardWidth, boardTop + boardHeight)
    val boardRoundRect = RoundRect(
        left = boardRect.left,
        top = boardRect.top,
        right = boardRect.right,
        bottom = boardRect.bottom,
        cornerRadius = CornerRadius(corner, corner),
    )
    val boardClip = Path().apply { addRoundRect(boardRoundRect) }

    // Фон доски
    drawRoundRect(
        color = PicmiSurface,
        topLeft = Offset(boardLeft, boardTop),
        size = Size(boardWidth, boardHeight),
        cornerRadius = CornerRadius(corner, corner),
    )

    // Сетка (тонкие линии)
    val gridStroke = 0.9.dp.toPx().coerceAtMost(cell * 0.12f)
    for (c in 1 until state.cols) {
        val x = boardLeft + c * cell
        drawLine(
            color = PicmiGrid,
            start = Offset(x, boardTop),
            end = Offset(x, boardTop + boardHeight),
            strokeWidth = gridStroke,
        )
    }
    for (r in 1 until state.rows) {
        val y = boardTop + r * cell
        drawLine(
            color = PicmiGrid,
            start = Offset(boardLeft, y),
            end = Offset(boardLeft + boardWidth, y),
            strokeWidth = gridStroke,
        )
    }

    val highlight = state.active
    if (highlight != null) {
        clipPath(boardClip) {
            // Подсветка строки и столбца — под марками, как в форке.
            drawRect(
                color = PicmiHighlight.copy(alpha = 0.13f),
                topLeft = Offset(boardLeft, boardTop + highlight.y * cell),
                size = Size(boardWidth, cell),
            )
            drawRect(
                color = PicmiHighlight.copy(alpha = 0.13f),
                topLeft = Offset(boardLeft + highlight.x * cell, boardTop),
                size = Size(cell, boardHeight),
            )
        }
    }

    clipPath(boardClip) {
        val boxInset = cell * 0.055f
        val boxCorner = cell * 0.135f
        val crossHalf = cell * 0.225f
        val crossStroke = (cell * 0.095f).coerceAtLeast(2.dp.toPx())

        for (r in 0 until state.rows) {
            for (c in 0 until state.cols) {
                val value = state.cells.getOrNull(r * state.cols + c) ?: continue
                val left = boardLeft + c * cell
                val top = boardTop + r * cell
                val cx = left + cell / 2f
                val cy = top + cell / 2f
                when (value) {
                    CellState.Box -> {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(PicmiAccent, PicmiAccentDark),
                                start = Offset(left, top),
                                end = Offset(left + cell, top + cell),
                            ),
                            topLeft = Offset(left + boxInset, top + boxInset),
                            size = Size(cell - 2 * boxInset, cell - 2 * boxInset),
                            cornerRadius = CornerRadius(boxCorner, boxCorner),
                        )
                    }
                    CellState.Cross -> {
                        drawLine(
                            color = PicmiCross.copy(alpha = 0.95f),
                            start = Offset(cx - crossHalf, cy - crossHalf),
                            end = Offset(cx + crossHalf, cy + crossHalf),
                            strokeWidth = crossStroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = PicmiCross.copy(alpha = 0.95f),
                            start = Offset(cx + crossHalf, cy - crossHalf),
                            end = Offset(cx - crossHalf, cy + crossHalf),
                            strokeWidth = crossStroke,
                            cap = StrokeCap.Round,
                        )
                    }
                    CellState.Nothing -> Unit
                }
            }
        }
    }

    // Разделители блоков 5×5
    val dividerStroke = 2.dp.toPx().coerceAtMost(cell * 0.12f)
    for (c in 5 until state.cols step 5) {
        val x = boardLeft + c * cell
        drawLine(
            color = PicmiDivider.copy(alpha = 0.88f),
            start = Offset(x, boardTop),
            end = Offset(x, boardTop + boardHeight),
            strokeWidth = dividerStroke,
        )
    }
    for (r in 5 until state.rows step 5) {
        val y = boardTop + r * cell
        drawLine(
            color = PicmiDivider.copy(alpha = 0.88f),
            start = Offset(boardLeft, y),
            end = Offset(boardLeft + boardWidth, y),
            strokeWidth = dividerStroke,
        )
    }

    // Рамка доски
    drawRoundRect(
        color = Color(0xFF424B5F),
        topLeft = Offset(boardLeft, boardTop),
        size = Size(boardWidth, boardHeight),
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 1.dp.toPx()),
    )

    // Активная клетка
    if (highlight != null) {
        val inset = cell * 0.06f
        drawRoundRect(
            color = PicmiHighlight.copy(alpha = 0.95f),
            topLeft = Offset(boardLeft + highlight.x * cell + inset, boardTop + highlight.y * cell + inset),
            size = Size(cell - 2 * inset, cell - 2 * inset),
            cornerRadius = CornerRadius(cell * 0.17f, cell * 0.17f),
            style = Stroke(width = 1.6.dp.toPx()),
        )
    }

    // Фон полей подсказок у активной строки/столбца
    if (highlight != null) {
        val rowGap = cell * GridSizing.ROW_CLUE_GAP
        drawRoundRect(
            color = PicmiHighlight.copy(alpha = 0.12f),
            topLeft = Offset(0f, boardTop + highlight.y * cell + 2.dp.toPx()),
            size = Size(boardLeft - rowGap, cell - 4.dp.toPx()),
            cornerRadius = CornerRadius(cell * 0.28f, cell * 0.28f),
        )
        drawRoundRect(
            color = PicmiHighlight.copy(alpha = 0.12f),
            topLeft = Offset(boardLeft + highlight.x * cell + 2.dp.toPx(), 2.dp.toPx()),
            size = Size(cell - 4.dp.toPx(), boardTop - 4.dp.toPx()),
            cornerRadius = CornerRadius(cell * 0.25f, cell * 0.25f),
        )
    }

    drawClues(state, geometry)
}

private fun DrawScope.drawClues(state: GameUiState, geometry: BoardGeometry) {
    val cell = geometry.cellPx
    val boardLeft = geometry.boardLeftPx
    val boardTop = geometry.boardTopPx
    val clueFont = cell * GridSizing.CLUE_FONT_RATIO
    val lineHeight = clueFont * GridSizing.LINE_HEIGHT_RATIO
    val rowGap = cell * GridSizing.ROW_CLUE_GAP
    val topGap = cell * GridSizing.TOP_CLUE_GAP

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = clueTypeface
        textSize = clueFont
    }

    // Подсказки строк: выравнивание по правому краю перед доской.
    for (r in 0 until state.rows) {
        val clues = state.rowClues.getOrNull(r) ?: continue
        if (clues.isEmpty()) continue
        val right = boardLeft - rowGap
        val numberGap = paint.measureText(" ") + clueFont * 0.10f
        var totalWidth = 0f
        for (i in clues.indices) {
            totalWidth += paint.measureText(clues[i].value.toString())
            if (i < clues.size - 1) totalWidth += numberGap
        }
        var x = right - totalWidth
        val baseline = boardTop + r * cell + cell / 2f + clueFont * 0.34f
        for (i in clues.indices) {
            val clue = clues[i]
            paint.color = (if (clue.solved) PicmiGreen else PicmiText).toArgb()
            val value = clue.value.toString()
            drawContext.canvas.nativeCanvas.drawText(value, x, baseline, paint)
            x += paint.measureText(value)
            if (i < clues.size - 1) x += numberGap
        }
    }

    // Подсказки столбцов: по центру столбца, последняя строка — над доской.
    paint.textAlign = Paint.Align.CENTER
    for (c in 0 until state.cols) {
        val clues = state.colClues.getOrNull(c) ?: continue
        if (clues.isEmpty()) continue
        val centerX = boardLeft + c * cell + cell / 2f
        for (j in clues.indices) {
            val clue = clues[j]
            val baseline = boardTop - topGap - (clues.size - 1 - j) * lineHeight
            paint.color = (if (clue.solved) PicmiGreen else PicmiText).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                clue.value.toString(),
                centerX,
                baseline,
                paint,
            )
        }
    }
}
