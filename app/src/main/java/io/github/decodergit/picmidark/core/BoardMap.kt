/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import kotlin.random.Random

/** Состояние клетки — как Board::State в Picmi. */
enum class CellState { Nothing, Box, Cross }

/** Режим рисования. Обе кнопки — переключатели одной и той же клетки. */
enum class PaintMode { Box, Cross }

data class CellPos(val x: Int, val y: Int)

/**
 * Решение случайного уровня: какие клетки должны быть закрашены.
 *
 * Плотность 0.55 и способ выбора клеток повторяют пикмивские случайные
 * уровни (BoardMap). В отличие от C++-версии выборка здесь равномерная:
 * ровно floor(width * height * density) различных клеток.
 */
class BoardMap private constructor(
    private val boxes: BooleanArray,
    val width: Int,
    val height: Int,
) {
    init {
        require(width > 0 && height > 0) { "width and height must be positive" }
        require(boxes.size == width * height) { "boxes size mismatch" }
    }

    val boxCount: Int = boxes.count { it }

    fun isBox(x: Int, y: Int): Boolean = boxes[index(x, y)]

    fun cellAt(x: Int, y: Int): CellState =
        if (isBox(x, y)) CellState.Box else CellState.Nothing

    fun boxCells(): List<CellPos> = buildList {
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (boxes[y * width + x]) add(CellPos(x, y))
            }
        }
    }

    /** Компактное решение для сохранения партии: '1' — квадратик. */
    fun toMask(): String = buildString(boxes.size) {
        for (isBox in boxes) append(if (isBox) '1' else '0')
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BoardMap) return false
        return width == other.width && height == other.height && boxes.contentEquals(other.boxes)
    }

    override fun hashCode(): Int = 31 * (31 * width + height) + boxes.contentHashCode()

    private fun index(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height) {
            throw IndexOutOfBoundsException("Cell ($x, $y) outside $width x $height")
        }
        return y * width + x
    }

    companion object {
        /** Та же плотность, что у случайных уровней Picmi. */
        const val DEFAULT_DENSITY = 0.55

        fun random(
            width: Int,
            height: Int,
            density: Double = DEFAULT_DENSITY,
            random: Random = Random.Default,
        ): BoardMap {
            require(width > 0 && height > 0) { "width and height must be positive" }
            require(density > 0.0 && density < 1.0) { "density must be between 0 and 1" }

            val total = width * height
            val count = (total * density).toInt().coerceIn(0, total)
            val indices = IntArray(total) { it }
            for (i in 0 until count) {
                val j = i + random.nextInt(total - i)
                val tmp = indices[i]
                indices[i] = indices[j]
                indices[j] = tmp
            }
            val boxes = BooleanArray(total)
            for (i in 0 until count) {
                boxes[indices[i]] = true
            }
            return BoardMap(boxes = boxes, width = width, height = height)
        }

        /** Решение из маски '0'/'1', сохранённой вместе с партией. */
        fun fromMask(width: Int, height: Int, mask: String): BoardMap {
            require(width > 0 && height > 0) { "width and height must be positive" }
            require(mask.length == width * height) { "mask size mismatch" }
            val boxes = BooleanArray(mask.length)
            for (i in mask.indices) {
                boxes[i] = when (mask[i]) {
                    '1' -> true
                    '0' -> false
                    else -> throw IllegalArgumentException("mask must contain only 0 and 1")
                }
            }
            return BoardMap(boxes, width, height)
        }

        /** Тестовая/ручная доска: '#' — закрашенная клетка, остальное — пусто. */
        fun fromRows(rows: List<String>): BoardMap {
            require(rows.isNotEmpty()) { "empty rows" }
            val width = rows.first().length
            require(width > 0) { "empty row" }
            require(rows.all { it.length == width }) { "rows must have equal length" }
            val boxes = BooleanArray(width * rows.size)
            for (y in rows.indices) {
                for (x in 0 until width) {
                    boxes[y * width + x] = rows[y][x] == '#'
                }
            }
            return BoardMap(boxes, width, rows.size)
        }
    }
}
