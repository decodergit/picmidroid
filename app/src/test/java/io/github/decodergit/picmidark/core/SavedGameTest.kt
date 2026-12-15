/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SavedGameTest {

    @Test fun savedGameRoundTrip() {
        val game = SavedGame(
            width = 3,
            height = 2,
            solutionMask = "101001",
            cells = listOf(
                CellState.Box, CellState.Cross, CellState.Nothing,
                CellState.Cross, CellState.Nothing, CellState.Box,
            ),
            undo = listOf(
                CellChange(0, 0, CellState.Nothing),
                CellChange(2, 0, CellState.Nothing),
                CellChange(1, 1, CellState.Nothing),
            ),
            mode = PaintMode.Cross,
            active = CellPos(2, 1),
            timerStarted = true,
            elapsedMs = 123_456L,
            penaltySeconds = 30,
            nextPenaltySeconds = 40,
        )
        val raw = SavedGameCodec.encode(game)
        assertEquals(game, SavedGameCodec.decode(raw))
        assertNotNull(SavedGameCodec.decode(raw))
    }

    @Test fun invalidSavedDataIsRejected() {
        assertNull(SavedGameCodec.decode(null))
        assertNull(SavedGameCodec.decode("v1\n3,2\n1010\nNBNBNB\n-\nB\n-\n0\n0\n0\n10"))
        assertNull(SavedGameCodec.decode("v1\n3,2\n101001\nNBNBNB\n-\nZ\n-\n0\n0\n0\n10"))
        assertNull(SavedGameCodec.decode("v2\n3,2\n101001\nNBNBNB\n-\nB\n-\n0\n0\n0\n10"))
        assertNull(SavedGameCodec.decode("v1\n3,2\n101001\nNBNBN?\n-\nB\n-\n0\n0\n0\n10"))
    }

    @Test fun boardMaskAndEngineRestore() {
        val map = BoardMap.fromRows(listOf("#.#", ".#.", "###"))
        assertEquals("101010111", map.toMask())
        assertEquals(map, BoardMap.fromMask(3, 3, map.toMask()))

        val game = GameEngine(map)
        game.applyMode(0, 0, PaintMode.Box)
        game.applyMode(1, 0, PaintMode.Cross)
        game.applyMode(2, 2, PaintMode.Box)

        val cells = game.exportCells()
        val undo = game.exportUndo()
        assertEquals(3, undo.size)

        val restored = GameEngine(map)
        restored.restoreSnapshot(cells, undo)
        assertEquals(cells, restored.exportCells())
        assertEquals(undo, restored.exportUndo())
        assertEquals(CellState.Box, restored.stateAt(2, 2))
        assertEquals(CellState.Cross, restored.stateAt(1, 0))
        assertEquals(true, restored.canUndo)

        assertEquals(CellPos(2, 2), restored.undo())
        assertEquals(CellState.Nothing, restored.stateAt(2, 2))
    }

    @Test fun restoreDoesNotInventAWin() {
        val map = BoardMap.fromRows(listOf("#", "."))
        val game = GameEngine(map)
        game.applyMode(0, 0, PaintMode.Box)
        game.applyMode(1, 0, PaintMode.Cross)

        val restored = GameEngine(map)
        restored.restoreSnapshot(game.exportCells(), game.exportUndo())
        // Сохранённая партия может уже удовлетворять условиям победы, но
        // восстановление не должно переводить её в finished: победный диалог
        // показывался в прошлой сессии.
        org.junit.Assert.assertFalse(restored.finished)
    }
}
