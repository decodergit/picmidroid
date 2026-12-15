/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * Порт игровой логики Picmi 25.12.0 (src/logic/picmi.cpp, boardstate.cpp).
 */
package io.github.decodergit.picmidark.core

import kotlin.random.Random

data class BoardSnapshot(
    val width: Int,
    val height: Int,
    val cells: List<CellState>,
    val rowClues: List<List<Streak>>,
    val colClues: List<List<Streak>>,
    val canUndo: Boolean,
    val finished: Boolean,
    val won: Boolean,
)

data class HintResult(val cell: CellPos, val target: CellState)

/** Один шаг отмены: координата и состояние, которое там было. */
data class CellChange(val x: Int, val y: Int, val previous: CellState)

/**
 * Одна партия: решение, состояние игрока, отмена и подсказки.
 *
 * Семантика нажатий взята у IOHandler из Picmi: инструмент «квадратик»
 * ставит/снимает квадратик (крестик не трогает), «крестик» — наоборот.
 * Победа — как в upstream: закрашенных клеток столько же, сколько в решении,
 * и все дорожки подсказок решены.
 */
class GameEngine(
    val solution: BoardMap,
    private val random: Random = Random.Default,
) {
    val width: Int = solution.width
    val height: Int = solution.height

    private val state = Array(width * height) { CellState.Nothing }
    private val streaks = Streaks(solution, state)
    private val undoStack = ArrayDeque<CellChange>()
    private var boxCount = 0

    var finished: Boolean = false
        private set
    var won: Boolean = false
        private set

    val canUndo: Boolean get() = !finished && undoStack.isNotEmpty()

    /** Текущее поле и историю отмены — для сохранения партии. */
    fun exportCells(): List<CellState> = state.toList()

    fun exportUndo(): List<CellChange> = undoStack.toList()

    /** Восстановить сохранённую незаконченную партию. */
    fun restoreSnapshot(cells: List<CellState>, undo: List<CellChange>) {
        require(!finished) { "cannot restore into a finished game" }
        require(cells.size == width * height) { "cells size mismatch" }
        require(undo.all { inBounds(it.x, it.y) }) { "undo cell out of bounds" }

        undoStack.clear()
        undoStack.addAll(undo)
        for (y in 0 until height) {
            for (x in 0 until width) {
                state[y * width + x] = cells[y * width + x]
            }
        }
        boxCount = state.count { it == CellState.Box }
        streaks.updateAll()
        won = false
        finished = false
    }

    fun stateAt(x: Int, y: Int): CellState = state[y * width + x]

    fun solutionAt(x: Int, y: Int): CellState = solution.cellAt(x, y)

    fun inBounds(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height

    /** Применить режим к клетке: поставить марку или снять такую же. */
    fun applyMode(x: Int, y: Int, mode: PaintMode): Boolean {
        if (finished || !inBounds(x, y)) return false

        val current = stateAt(x, y)
        val next = when (mode) {
            PaintMode.Box -> when (current) {
                CellState.Nothing -> CellState.Box
                CellState.Box -> CellState.Nothing
                CellState.Cross -> return false
            }
            PaintMode.Cross -> when (current) {
                CellState.Nothing -> CellState.Cross
                CellState.Cross -> CellState.Nothing
                CellState.Box -> return false
            }
        }
        return setInternal(x, y, next)
    }

    /** Отменить последнее изменение. Возвращает изменённую клетку. */
    fun undo(): CellPos? {
        if (finished || undoStack.isEmpty()) return null
        val action = undoStack.removeLast()
        val index = action.y * width + action.x
        val current = state[index]
        if (current == CellState.Box) boxCount--
        if (action.previous == CellState.Box) boxCount++
        state[index] = action.previous
        streaks.update(action.x, action.y)
        return CellPos(action.x, action.y)
    }

    /** Открыть одну случайную неправильную клетку. */
    fun hint(): HintResult? {
        if (finished) return null

        val wrong = ArrayList<CellPos>()
        for (y in 0 until height) {
            for (x in 0 until width) {
                val target = if (solution.isBox(x, y)) CellState.Box else CellState.Cross
                if (stateAt(x, y) != target) wrong.add(CellPos(x, y))
            }
        }
        if (wrong.isEmpty()) return null

        val cell = wrong[random.nextInt(wrong.size)]
        val target = if (solution.isBox(cell.x, cell.y)) CellState.Box else CellState.Cross
        setInternal(cell.x, cell.y, target)
        return HintResult(cell, target)
    }

    fun snapshot(): BoardSnapshot = BoardSnapshot(
        width = width,
        height = height,
        cells = state.toList(),
        rowClues = streaks.rows(),
        colClues = streaks.cols(),
        canUndo = canUndo,
        finished = finished,
        won = won,
    )

    /** Подсказки решения — для расчёта размеров до и после начала партии. */
    fun solutionClues(): ClueSet = Streaks.clueValues(solution)

    private fun setInternal(x: Int, y: Int, next: CellState): Boolean {
        val index = y * width + x
        val current = state[index]
        if (current == next) return false

        undoStack.addLast(CellChange(x, y, current))
        if (current == CellState.Box) boxCount--
        if (next == CellState.Box) boxCount++
        state[index] = next
        streaks.update(x, y)

        if (boxCount == solution.boxCount && streaks.allSolved()) {
            // Как в upstream: после победы оставшиеся пустые клетки становятся
            // крестиками, чтобы поле выглядело завершённым.
            for (i in state.indices) {
                if (state[i] == CellState.Nothing) state[i] = CellState.Cross
            }
            won = true
            finished = true
        }
        return true
    }
}
