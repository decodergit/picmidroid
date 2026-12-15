/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

/** Всё, что нужно, чтобы продолжить незаконченную партию после запуска. */
data class SavedGame(
    val width: Int,
    val height: Int,
    val solutionMask: String,
    val cells: List<CellState>,
    val undo: List<CellChange>,
    val mode: PaintMode,
    val active: CellPos?,
    val timerStarted: Boolean,
    val elapsedMs: Long,
    val penaltySeconds: Int,
    val nextPenaltySeconds: Int,
)

/**
 * Текстовый формат сохранения партии. Он же лежит в SharedPreferences,
 * поэтому разбор и проверки держим вне Android и покрываем тестами.
 */
object SavedGameCodec {
    private const val VERSION = "v1"

    fun encode(game: SavedGame): String {
        val undo = if (game.undo.isEmpty()) {
            "-"
        } else {
            game.undo.joinToString(";") { "${it.x},${it.y},${stateCode(it.previous)}" }
        }
        val active = game.active?.let { "${it.x},${it.y}" } ?: "-"
        return listOf(
            VERSION,
            "${game.width},${game.height}",
            game.solutionMask,
            game.cells.joinToString("") { stateCode(it).toString() },
            undo,
            if (game.mode == PaintMode.Box) "B" else "C",
            active,
            if (game.timerStarted) "1" else "0",
            game.elapsedMs.toString(),
            game.penaltySeconds.toString(),
            game.nextPenaltySeconds.toString(),
        ).joinToString("\n")
    }

    fun decode(raw: String?): SavedGame? {
        if (raw.isNullOrBlank()) return null
        val lines = raw.lines().map { it.trim() }.toMutableList()
        while (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.lastIndex)
        if (lines.size != 11 || lines[0] != VERSION) return null

        try {
            val dimensions = lines[1].split(',')
            if (dimensions.size != 2) return null
            val width = dimensions[0].toInt()
            val height = dimensions[1].toInt()
            if (width <= 0 || height <= 0) return null
            val total = width * height

            val solutionMask = lines[2]
            if (solutionMask.length != total || solutionMask.any { it != '0' && it != '1' }) return null

            val cells = parseCells(lines[3], total)
            if (cells == null) return null

            val undo = parseUndo(lines[4], width, height)
            if (undo == null) return null

            val mode = when (lines[5]) {
                "B" -> PaintMode.Box
                "C" -> PaintMode.Cross
                else -> return null
            }

            val active = when (lines[6]) {
                "-" -> null
                else -> {
                    val parts = lines[6].split(',')
                    if (parts.size != 2) return null
                    val x = parts[0].toInt()
                    val y = parts[1].toInt()
                    if (x !in 0 until width || y !in 0 until height) return null
                    CellPos(x, y)
                }
            }

            val timerStarted = when (lines[7]) {
                "0" -> false
                "1" -> true
                else -> return null
            }

            val elapsedMs = lines[8].toLong()
            val penaltySeconds = lines[9].toInt()
            val nextPenaltySeconds = lines[10].toInt()
            if (elapsedMs < 0 || penaltySeconds < 0 || nextPenaltySeconds < 0) return null

            return SavedGame(
                width = width,
                height = height,
                solutionMask = solutionMask,
                cells = cells,
                undo = undo,
                mode = mode,
                active = active,
                timerStarted = timerStarted,
                elapsedMs = elapsedMs,
                penaltySeconds = penaltySeconds,
                nextPenaltySeconds = nextPenaltySeconds,
            )
        } catch (_: NumberFormatException) {
            return null
        }
    }

    private fun parseCells(raw: String, total: Int): List<CellState>? {
        if (raw.length != total) return null
        val out = ArrayList<CellState>(total)
        for (c in raw) {
            val state = decodeState(c)
            if (state == null) return null
            out.add(state)
        }
        return out
    }

    private fun parseUndo(raw: String, width: Int, height: Int): List<CellChange>? {
        if (raw == "-") return emptyList()
        val out = ArrayList<CellChange>()
        for (chunk in raw.split(';')) {
            val parts = chunk.split(',')
            if (parts.size != 3) return null
            val x = parts[0].toInt()
            val y = parts[1].toInt()
            val previous = decodeState(parts[2].singleOrNull() ?: return null)
            if (previous == null) return null
            if (x !in 0 until width || y !in 0 until height) return null
            out.add(CellChange(x, y, previous))
        }
        return out
    }

    private fun stateCode(state: CellState): Char = when (state) {
        CellState.Nothing -> 'N'
        CellState.Box -> 'B'
        CellState.Cross -> 'X'
    }

    private fun decodeState(code: Char): CellState? = when (code) {
        'N' -> CellState.Nothing
        'B' -> CellState.Box
        'X' -> CellState.Cross
        else -> null
    }
}
