/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * Порт логики дорожек из Picmi 25.12.0 (src/logic/streaks.cpp, Jakob Gruber).
 */
package io.github.decodergit.picmidark.core

/** Номер подсказки и признак того, что эта дорожка уже решена. */
data class Streak(val value: Int, val solved: Boolean)

/** Непрерывная группа закрашенных клеток на строке/столбце. */
data class Run(val begin: Int, val end: Int, val value: Int)

/** Подсказки решения без состояния игрока. */
data class ClueSet(
    val rows: List<List<Int>>,
    val cols: List<List<Int>>,
)

/**
 * Подсказки и их «решённость» для конкретного состояния поля.
 *
 * [state] — общий с игрой массив: Streaks читает его при каждом обновлении,
 * поэтому движок после изменения клетки вызывает [update] (или [updateAll]).
 */
class Streaks(
    private val map: BoardMap,
    private val state: Array<CellState>,
) {
    private val mapRowRuns: List<List<Run>>
    private val mapColRuns: List<List<Run>>
    private val rowCache: Array<List<Streak>>
    private val colCache: Array<List<Streak>>

    init {
        require(state.size == map.width * map.height) { "state size mismatch" }
        mapRowRuns = List(map.height) { y ->
            lineToRuns(
                Array(map.width) { x -> map.cellAt(x, y) },
                CellState.Nothing,
            )
        }
        mapColRuns = List(map.width) { x ->
            lineToRuns(
                Array(map.height) { y -> map.cellAt(x, y) },
                CellState.Nothing,
            )
        }
        rowCache = Array(map.height) { emptyList() }
        colCache = Array(map.width) { emptyList() }
        updateAll()
    }

    fun updateAll() {
        for (y in 0 until map.height) {
            rowCache[y] = process(mapRowRuns[y], rowLine(y))
        }
        for (x in 0 until map.width) {
            colCache[x] = process(mapColRuns[x], colLine(x))
        }
    }

    fun update(x: Int, y: Int) {
        require(x in 0 until map.width && y in 0 until map.height)
        rowCache[y] = process(mapRowRuns[y], rowLine(y))
        colCache[x] = process(mapColRuns[x], colLine(x))
    }

    fun row(y: Int): List<Streak> = rowCache[y]
    fun col(x: Int): List<Streak> = colCache[x]

    fun allSolved(): Boolean {
        for (line in rowCache) {
            for (streak in line) if (!streak.solved) return false
        }
        for (line in colCache) {
            for (streak in line) if (!streak.solved) return false
        }
        return true
    }

    fun rows(): List<List<Streak>> = rowCache.toList()
    fun cols(): List<List<Streak>> = colCache.toList()

    private fun rowLine(y: Int) = Array(map.width) { x -> state[y * map.width + x] }
    private fun colLine(x: Int) = Array(map.height) { y -> state[y * map.width + x] }

    private fun process(mapRuns: List<Run>, line: Array<CellState>): List<Streak> {
        // Сначала проверки, как в upstream: лишние или неверно посчитанные
        // дорожки не должны засчитываться.
        val values = mapRuns.map { it.value }
        val regular = lineToRuns(line, CellState.Cross)
        val reversed = lineToRuns(Array(line.size) { i -> line[line.size - 1 - i] }, CellState.Cross)
            .map { r -> Run(line.size - r.end, line.size - r.begin, r.value) }

        if (
            regular.size > mapRuns.size ||
            reversed.size > mapRuns.size ||
            (!line.contains(CellState.Nothing) && regular.size != mapRuns.size)
        ) {
            return values.map { Streak(it, false) }
        }

        val solved = BooleanArray(values.size)
        val associations = arrayOfNulls<Run>(values.size)

        for (i in regular.indices) {
            solved[i] = values[i] == regular[i].value
            associations[i] = regular[i]
        }
        for (i in reversed.indices) {
            val ix = values.size - i - 1
            var matches = values[ix] == reversed[i].value
            val associated = associations[ix]
            if (associated != null) {
                matches = matches &&
                    associated.begin == reversed[i].begin &&
                    associated.end == reversed[i].end
            }
            solved[ix] = matches
        }

        return values.indices.map { Streak(values[it], solved[it]) }
    }

    companion object {
        /**
         * Порт Streaks::lineToStreaks: дорожки до первой клетки, не являющейся
         * пустой/крестиком; именно так upstream считает решённость.
         */
        fun lineToRuns(line: Array<CellState>, filler: CellState): List<Run> {
            var state = FILLER
            var current: Run? = null
            val out = ArrayList<Run>()

            for (i in line.indices) {
                val cell = line[i]
                when (state) {
                    FILLER -> when {
                        cell == CellState.Box -> {
                            current = Run(i, i, 0)
                            state = STREAK
                        }
                        cell == filler -> Unit
                        else -> state = END
                    }
                    STREAK -> when {
                        cell == CellState.Box -> Unit
                        else -> {
                            val run = current!!
                            val done = run.copy(end = i, value = i - run.begin)
                            out.add(done)
                            current = null
                            state = if (cell == filler) FILLER else END
                        }
                    }
                    else -> return out
                }
            }
            if (state == STREAK && current != null) {
                val run = current
                out.add(run.copy(end = line.size, value = line.size - run.begin))
            }
            return out
        }

        /** Подсказки решения (без состояния игрока). */
        fun clueValues(map: BoardMap): ClueSet {
            val rows = List(map.height) { y ->
                lineToRuns(
                    Array(map.width) { x -> map.cellAt(x, y) },
                    CellState.Nothing,
                ).map { it.value }
            }
            val cols = List(map.width) { x ->
                lineToRuns(
                    Array(map.height) { y -> map.cellAt(x, y) },
                    CellState.Nothing,
                ).map { it.value }
            }
            return ClueSet(rows = rows, cols = cols)
        }

        private const val FILLER = 0
        private const val STREAK = 1
        private const val END = 2
    }
}
