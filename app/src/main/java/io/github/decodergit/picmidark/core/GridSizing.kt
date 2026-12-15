/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * Расчёт размеров случайной сетки под экран. Размеры здесь — в dp.
 */
package io.github.decodergit.picmidark.core

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class GridSize(val cols: Int, val rows: Int)

data class ClueUnits(
    /** Ширина поля подсказок строк + зазор до доски, в клетках. */
    val rowClueUnits: Float,
    /** Высота поля подсказок столбцов + зазор до доски, в клетках. */
    val topClueUnits: Float,
)

object GridSizing {
    const val MIN_SIZE = 5
    const val MAX_SIZE = 50

    /** Минимальный размер клетки для ручного размера. */
    const val MIN_CELL_DP = 20f

    /** Желаемый размер клетки при автоматическом подборе. */
    const val AUTO_CELL_DP = 24f

    /** Верхний предел клетки в авторежиме: не даём сетке стать слишком редкой. */
    const val MAX_AUTO_CELL_DP = 32f

    // Пропорции, общие для подбора и отрисовки. Чуть консервативнее
    // реальных метрик Roboto, чтобы текст гарантированно помещался.
    const val CLUE_FONT_RATIO = 0.48f
    const val LINE_HEIGHT_RATIO = 1.22f
    const val DIGIT_WIDTH_EM = 0.60f
    const val SPACE_WIDTH_EM = 0.35f
    const val ROW_CLUE_GAP = 0.35f
    const val TOP_CLUE_GAP = 0.35f

    // Запас, по которому считается максимальный ручной размер. Он должен
    // покрывать типичные случайные подсказки; после генерации всё равно
    // делается проверка и, при необходимости, перегенерация.
    const val ROW_CLUE_RESERVE_UNITS = 5.0f
    const val TOP_CLUE_RESERVE_UNITS = 6.5f

    private const val AUTO_SEED = 0x5EED

    fun clueUnits(rowClues: List<List<Int>>, colClues: List<List<Int>>): ClueUnits {
        val font = CLUE_FONT_RATIO
        val digit = font * DIGIT_WIDTH_EM
        val space = font * SPACE_WIDTH_EM

        var maxRowWidth = 0f
        for (clue in rowClues) {
            var width = 0f
            for (i in clue.indices) {
                if (i > 0) width += space
                width += clue[i].toString().length * digit
            }
            maxRowWidth = max(maxRowWidth, width)
        }

        val maxColLines = colClues.maxOfOrNull { it.size } ?: 0
        val lineHeight = font * LINE_HEIGHT_RATIO

        return ClueUnits(
            rowClueUnits = maxRowWidth + ROW_CLUE_GAP,
            topClueUnits = maxColLines * lineHeight + TOP_CLUE_GAP,
        )
    }

    fun cellSizeDp(
        availableWidthDp: Float,
        availableHeightDp: Float,
        cols: Int,
        rows: Int,
        units: ClueUnits,
    ): Float {
        if (availableWidthDp <= 0f || availableHeightDp <= 0f) return 0f
        val byWidth = availableWidthDp / (cols + units.rowClueUnits)
        val byHeight = availableHeightDp / (rows + units.topClueUnits)
        return min(byWidth, byHeight)
    }

    /** Максимум столбцов, при котором сетка с запасом под подсказки
     *  помещается на экран при клетке не меньше [minCellDp]. */
    fun maxFittingColumns(availableWidthDp: Float, minCellDp: Float = MIN_CELL_DP): Int {
        if (availableWidthDp <= 0f) return MIN_SIZE
        val value = floor(availableWidthDp / minCellDp - ROW_CLUE_RESERVE_UNITS).toInt()
        return value.coerceIn(MIN_SIZE, MAX_SIZE)
    }

    fun maxFittingRows(availableHeightDp: Float, minCellDp: Float = MIN_CELL_DP): Int {
        if (availableHeightDp <= 0f) return MIN_SIZE
        val value = floor(availableHeightDp / minCellDp - TOP_CLUE_RESERVE_UNITS).toInt()
        return value.coerceIn(MIN_SIZE, MAX_SIZE)
    }

    /**
     * Подбор числа столбцов/строк, чтобы сетка с подсказками занимала как
     * можно большую часть игровой области, а клетка была не меньше
     * [AUTO_CELL_DP]. Использует детерминированную последовательность
     * случайных карт-образцов, чтобы размер не «прыгал» между запусками.
     */
    fun pickAutoDimensions(
        availableWidthDp: Float,
        availableHeightDp: Float,
        autoCellDp: Float = AUTO_CELL_DP,
    ): GridSize {
        if (availableWidthDp <= 0f || availableHeightDp <= 0f) return GridSize(MIN_SIZE, MIN_SIZE)

        val maxCols = min(MAX_SIZE, floor(availableWidthDp / autoCellDp).toInt())
        val maxRows = min(MAX_SIZE, floor(availableHeightDp / autoCellDp).toInt())
        if (maxCols < MIN_SIZE || maxRows < MIN_SIZE) {
            return GridSize(
                maxFittingColumns(availableWidthDp),
                maxFittingRows(availableHeightDp),
            )
        }

        val random = Random(AUTO_SEED)
        var best: Candidate? = null
        var bestFallback: Candidate? = null

        for (cols in MIN_SIZE..maxCols) {
            for (rows in MIN_SIZE..maxRows) {
                val sample = BoardMap.random(cols, rows, BoardMap.DEFAULT_DENSITY, random)
                val clues = Streaks.clueValues(sample)
                val units = clueUnits(clues.rows, clues.cols)
                val cell = cellSizeDp(availableWidthDp, availableHeightDp, cols, rows, units)
                val coveredArea =
                    (cols + units.rowClueUnits) * cell *
                        (rows + units.topClueUnits) * cell
                val coverage = coveredArea / (availableWidthDp * availableHeightDp)
                val candidate = Candidate(cols, rows, cell, coverage)

                if (cell >= autoCellDp - 0.001f && cell <= MAX_AUTO_CELL_DP + 0.001f) {
                    if (best == null || candidate.coverage > best.coverage + 1e-4f) {
                        best = candidate
                    }
                }
                if (cell >= MIN_CELL_DP - 0.001f && cell <= MAX_AUTO_CELL_DP + 0.001f) {
                    if (bestFallback == null || candidate.coverage > bestFallback.coverage + 1e-4f) {
                        bestFallback = candidate
                    }
                }
            }
        }

        return (best ?: bestFallback)?.let { GridSize(it.cols, it.rows) }
            ?: GridSize(
                maxFittingColumns(availableWidthDp),
                maxFittingRows(availableHeightDp),
            )
    }

    /**
     * Генерация партии с попытками, пока подсказки не влезут в экран при
     * клетке не меньше [minCellDp]. Если после [attempts] попыток не вышло,
     * возвращается последняя — она всё равно будет отмасштабирована под экран.
     */
    fun generateGame(
        cols: Int,
        rows: Int,
        availableWidthDp: Float,
        availableHeightDp: Float,
        minCellDp: Float,
        random: Random = Random.Default,
        attempts: Int = 60,
    ): GameEngine {
        var last: GameEngine? = null
        repeat(max(1, attempts)) {
            val map = BoardMap.random(cols, rows, BoardMap.DEFAULT_DENSITY, random)
            val engine = GameEngine(map, random)
            last = engine
            val clues = engine.solutionClues()
            val units = clueUnits(clues.rows, clues.cols)
            if (cellSizeDp(availableWidthDp, availableHeightDp, cols, rows, units) + 0.01f >= minCellDp) {
                return engine
            }
        }
        return last!!
    }

    private data class Candidate(
        val cols: Int,
        val rows: Int,
        val cell: Float,
        val coverage: Float,
    )
}
