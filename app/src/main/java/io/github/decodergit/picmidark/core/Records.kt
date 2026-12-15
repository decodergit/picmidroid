/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import kotlin.math.min

/** Личный результат для конкретного размера случайной сетки. */
data class GameRecord(
    val cols: Int,
    val rows: Int,
    val bestSeconds: Int,
    val wins: Int,
)

/**
 * Рекорды хранятся в SharedPreferences как простая строка без JSON:
 * "9,11,163,2;8,8,95,1". Формат разбирается и проверяется здесь, поэтому
 * его можно тестировать на JVM.
 */
object RecordsCodec {
    private const val PAIR_SEPARATOR = ';'
    private const val FIELD_SEPARATOR = ','

    fun decode(raw: String?): List<GameRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<GameRecord>()
        for (chunk in raw.split(PAIR_SEPARATOR)) {
            if (chunk.isBlank()) continue
            val fields = chunk.split(FIELD_SEPARATOR)
            if (fields.size != 4) continue
            val cols = fields[0].toIntOrNull()
            val rows = fields[1].toIntOrNull()
            val best = fields[2].toIntOrNull()
            val wins = fields[3].toIntOrNull()
            if (cols == null || rows == null || best == null || wins == null) continue
            if (cols <= 0 || rows <= 0 || best < 0 || wins <= 0) continue
            out.add(GameRecord(cols, rows, best, wins))
        }
        return sorted(out)
    }

    fun encode(records: List<GameRecord>): String =
        sorted(records).joinToString(PAIR_SEPARATOR.toString()) {
            "${it.cols},${it.rows},${it.bestSeconds},${it.wins}"
        }

    /** Добавить победу: увеличить число побед и обновить лучшее время. */
    fun withCompletion(
        records: List<GameRecord>,
        cols: Int,
        rows: Int,
        seconds: Int,
    ): List<GameRecord> {
        val safeSeconds = seconds.coerceAtLeast(0)
        val existing = records.firstOrNull { it.cols == cols && it.rows == rows }
        val updated = GameRecord(
            cols = cols,
            rows = rows,
            bestSeconds = min(existing?.bestSeconds ?: Int.MAX_VALUE, safeSeconds),
            wins = (existing?.wins ?: 0) + 1,
        )
        return sorted(
            records.filterNot { it.cols == cols && it.rows == rows } + updated,
        )
    }

    fun sorted(records: List<GameRecord>): List<GameRecord> =
        records.sortedWith(
            compareBy<GameRecord>({ it.cols * it.rows }, { it.cols }, { it.rows }),
        )
}
