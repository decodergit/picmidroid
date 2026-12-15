/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GridSizingTest {

    @Test fun manualBoundsUseReserves() {
        assertEquals(11, GridSizing.maxFittingColumns(328f))
        assertEquals(22, GridSizing.maxFittingRows(584f))
    }

    @Test fun clueUnitsGrowWithDigitsAndLines() {
        val small = GridSizing.clueUnits(listOf(listOf(1)), listOf(listOf(1)))
        val big = GridSizing.clueUnits(
            listOf(listOf(10, 10)),
            listOf(listOf(1, 2, 3)),
        )
        assertTrue(big.rowClueUnits > small.rowClueUnits)
        assertTrue(big.topClueUnits > small.topClueUnits)
    }

    @Test fun autoDimensionsFitAndFillMostOfTheScreen() {
        val width = 328f
        val height = 584f
        val dims = GridSizing.pickAutoDimensions(width, height)
        assertTrue(dims.cols in GridSizing.MIN_SIZE..GridSizing.MAX_SIZE)
        assertTrue(dims.rows in GridSizing.MIN_SIZE..GridSizing.MAX_SIZE)
        assertTrue(dims.cols <= (width / GridSizing.AUTO_CELL_DP).toInt())
        assertTrue(dims.rows <= (height / GridSizing.AUTO_CELL_DP).toInt())

        val game = GridSizing.generateGame(
            cols = dims.cols,
            rows = dims.rows,
            availableWidthDp = width,
            availableHeightDp = height,
            minCellDp = GridSizing.AUTO_CELL_DP,
            random = Random(42),
        )
        val clues = game.solutionClues()
        val units = GridSizing.clueUnits(clues.rows, clues.cols)
        val cell = GridSizing.cellSizeDp(width, height, dims.cols, dims.rows, units)
        assertTrue("cell=$cell", cell >= GridSizing.AUTO_CELL_DP - 0.01f)

        val coverage = (dims.cols + units.rowClueUnits) * cell *
            (dims.rows + units.topClueUnits) * cell / (width * height)
        assertTrue("coverage=$coverage", coverage > 0.8f)
    }

    @Test fun autoDimensionsAvoidOverlyRareGrid() {
        val width = 328f
        val height = 476f
        val dims = GridSizing.pickAutoDimensions(width, height)
        val game = GridSizing.generateGame(
            cols = dims.cols,
            rows = dims.rows,
            availableWidthDp = width,
            availableHeightDp = height,
            minCellDp = GridSizing.AUTO_CELL_DP,
            random = Random(7),
        )
        val clues = game.solutionClues()
        val units = GridSizing.clueUnits(clues.rows, clues.cols)
        val cell = GridSizing.cellSizeDp(width, height, dims.cols, dims.rows, units)
        assertTrue("cell=$cell dims=${dims.cols}x${dims.rows}", cell <= GridSizing.MAX_AUTO_CELL_DP + 0.01f)
        assertTrue("dims=${dims.cols}x${dims.rows}", dims.cols >= 8)
        assertTrue("dims=${dims.cols}x${dims.rows}", dims.rows >= 11)
    }

    @Test fun generatedManualGridRespectsMinCell() {
        val game = GridSizing.generateGame(
            cols = 10,
            rows = 10,
            availableWidthDp = 328f,
            availableHeightDp = 584f,
            minCellDp = GridSizing.MIN_CELL_DP,
            random = Random(9),
        )
        val clues = game.solutionClues()
        val units = GridSizing.clueUnits(clues.rows, clues.cols)
        val cell = GridSizing.cellSizeDp(328f, 584f, 10, 10, units)
        assertTrue(cell >= GridSizing.MIN_CELL_DP - 0.01f)
    }
}
