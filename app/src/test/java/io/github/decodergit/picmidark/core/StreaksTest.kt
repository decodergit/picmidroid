/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 *
 * Тесты портированы из test/logic/streaks_test.cpp Picmi 25.12.0
 * (Jakob Gruber).
 */
package io.github.decodergit.picmidark.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StreaksTest {

    private fun streaks(map: String, state: String): Streaks {
        require(map.length == state.length)
        val board = BoardMap.fromRows(
            listOf(map.map { if (it == 'b') '#' else '.' }.joinToString("")),
        )
        val array = Array(state.length) { i ->
            when (state[i]) {
                'b' -> CellState.Box
                'x' -> CellState.Cross
                else -> CellState.Nothing
            }
        }
        return Streaks(board, array)
    }

    private fun assertSolved(map: String, state: String, expected: String) {
        val actual = streaks(map, state).row(0)
        val result = actual.joinToString("") { if (it.solved) "x" else "." }
        assertEquals(expected, result)
    }

    @Test fun test00() = assertSolved("bb.b.bbbb.bbb.b", "bbxbxbb.bxbbbxb", "xx.xx")

    @Test fun test01() = assertSolved("bb.b.bbbb.bbb.b", "bbxbxbb.bxb.bxb", "xx..x")

    @Test fun test02() = assertSolved("bb.b.bbbb.bbb.b", "bbxbxbbbbxbbbxb", "xxxxx")

    @Test fun test03() = assertSolved("bb.b.bbbb.bbb.b", "bbxbxbbbbxbb...", "xxx..")

    @Test fun test04() = assertSolved("bb.b.bbbb.bbb.b", "bbxbxbbbbxbbb..", "xxxx.")

    @Test fun test05() = assertSolved("b.b.......", "bxb....bxb", "..")

    @Test fun test06() = assertSolved("b.b.......", "b........b", "xx")

    @Test fun test07() = assertSolved("b.b.......", "bxb....bxb", "..")

    @Test fun test08() = assertSolved("b.b.......", "bxb.......", "xx")

    @Test fun test09() = assertSolved("b.bb.bbb.", "bxbb..bbb", "xxx")

    @Test fun test10() = assertSolved("b.bb.bbb.", "bxb...bbb", "x.x")

    @Test fun test11() = assertSolved("b.bb.bbb.", "bxbbxxbbb", "xxx")

    @Test fun test12() = assertSolved("bb.b.....", "bb...xbxb", ".x")

    @Test fun test13() = assertSolved("b.b.b.b.bb", "bbbxbxb...", ".xx..")

    @Test fun emptyLineHasNoClues() {
        val map = BoardMap.fromRows(listOf("....."))
        val state = Array(5) { CellState.Nothing }
        val s = Streaks(map, state)
        assertEquals(emptyList<Streak>(), s.row(0))
        assertEquals(emptyList<Streak>(), s.col(1))
    }

    @Test fun cluesReflectSolution() {
        val map = BoardMap.fromRows(listOf("#.#", ".#."))
        val clues = Streaks.clueValues(map)
        assertEquals(listOf(listOf(1, 1), listOf(1)), clues.rows)
        assertEquals(listOf(listOf(1), listOf(1), listOf(1)), clues.cols)
    }
}
