/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    private fun engine(vararg rows: String): GameEngine =
        GameEngine(BoardMap.fromRows(rows.toList()), Random(1))

    @Test fun boxModeTogglesOnlyBoxCells() {
        val game = engine("#....", ".....", ".....", ".....", ".....")

        assertTrue(game.applyMode(1, 0, PaintMode.Box))
        assertEquals(CellState.Box, game.stateAt(1, 0))
        assertTrue(game.applyMode(1, 0, PaintMode.Box))
        assertEquals(CellState.Nothing, game.stateAt(1, 0))

        assertTrue(game.applyMode(1, 0, PaintMode.Cross))
        assertEquals(CellState.Cross, game.stateAt(1, 0))
        // Квадратик не перезаписывает крестик.
        assertFalse(game.applyMode(1, 0, PaintMode.Box))
        assertEquals(CellState.Cross, game.stateAt(1, 0))
        // Крестик снимается повторным нажатием.
        assertTrue(game.applyMode(1, 0, PaintMode.Cross))
        assertEquals(CellState.Nothing, game.stateAt(1, 0))
    }

    @Test fun undoRestoresPreviousCells() {
        val game = engine("#.#", "...", "#.#")
        game.applyMode(0, 0, PaintMode.Box)
        game.applyMode(1, 1, PaintMode.Cross)

        assertEquals(CellPos(1, 1), game.undo())
        assertEquals(CellState.Nothing, game.stateAt(1, 1))
        assertEquals(CellPos(0, 0), game.undo())
        assertEquals(CellState.Nothing, game.stateAt(0, 0))
        assertNull(game.undo())
        assertFalse(game.canUndo)
    }

    @Test fun winWhenBoxesMatchAndAllCluesSolved() {
        val game = engine("#..", "...", "..#")

        assertTrue(game.applyMode(0, 0, PaintMode.Box))
        assertFalse(game.finished)
        assertTrue(game.applyMode(2, 2, PaintMode.Box))
        assertTrue(game.finished)
        assertTrue(game.won)

        // Как в upstream, оставшиеся пустые клетки после победы — крестики.
        for (y in 0 until 3) {
            for (x in 0 until 3) {
                val expected = if (x == y && x != 1) CellState.Box else CellState.Cross
                assertEquals("cell $x,$y", expected, game.stateAt(x, y))
            }
        }
        assertNull(game.hint())
        assertFalse(game.applyMode(1, 1, PaintMode.Cross))
    }

    @Test fun wrongBoxPreventsWin() {
        val game = engine("#..", "...", "..#")
        game.applyMode(1, 0, PaintMode.Box)
        game.applyMode(0, 0, PaintMode.Box)
        game.applyMode(2, 2, PaintMode.Box)
        assertFalse(game.finished)
        assertFalse(game.won)
    }

    @Test fun hintRevealsACorrectCell() {
        val game = engine("#..#", ".#..", "....", "...#", "....")
        for (i in 0 until 20) {
            if (game.finished) break
            val result = game.hint()
            assertNotNull(result)
            val cell = result!!.cell
            assertEquals(
                if (game.solutionAt(cell.x, cell.y) == CellState.Box) CellState.Box else CellState.Cross,
                game.stateAt(cell.x, cell.y),
            )
        }
    }

    @Test fun hintIsUndoable() {
        val game = engine("#....", ".....", ".....", ".....", ".....")
        val result = game.hint()!!
        assertTrue(game.canUndo)
        game.undo()
        assertEquals(CellState.Nothing, game.stateAt(result.cell.x, result.cell.y))
    }

    @Test fun randomBoardHasExpectedDensity() {
        val random = Random(1234)
        val board = BoardMap.random(20, 30, BoardMap.DEFAULT_DENSITY, random)
        assertEquals(20, board.width)
        assertEquals(30, board.height)
        assertEquals((20 * 30 * BoardMap.DEFAULT_DENSITY).toInt(), board.boxCount)
    }

    @Test fun snapshotCarriesCluesAndState() {
        val game = engine("#...#", ".....", ".....", ".....", "#...#")
        game.applyMode(0, 0, PaintMode.Box)
        val snapshot = game.snapshot()
        assertEquals(25, snapshot.cells.size)
        assertEquals(listOf(1, 1), snapshot.rowClues[0].map { it.value })
        assertTrue(snapshot.canUndo)
        assertFalse(snapshot.finished)
    }
}
