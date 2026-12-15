/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.decodergit.picmidark.core.CellPos
import io.github.decodergit.picmidark.core.PaintMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersistenceTest {

    @Test fun settingsAndUnfinishedGameSurviveNewViewModel() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val prefs = application.getSharedPreferences("picmi_dark", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val first = GameViewModel(application)
        first.setPlayArea(328f, 476f)
        assertTrue(first.uiState.hasGame)
        first.selectMode(PaintMode.Cross)
        first.onBoardTouchStart(0, 0)
        val savedCells = first.uiState.cells
        val savedMode = first.uiState.mode
        assertTrue(first.uiState.canUndo)
        assertNotNull(prefs.getString("saved_game_v1", null))

        val resumed = GameViewModel(application)
        assertTrue(resumed.uiState.hasGame)
        assertEquals(first.uiState.cols, resumed.uiState.cols)
        assertEquals(first.uiState.rows, resumed.uiState.rows)
        assertEquals(savedCells, resumed.uiState.cells)
        assertEquals(savedMode, resumed.uiState.mode)
        assertEquals(CellPos(0, 0), resumed.uiState.active)
        assertTrue(resumed.uiState.canUndo)
        assertTrue(resumed.elapsedSeconds >= 0)

        // Настройки пишутся сразу и перечитываются новым ViewModel.
        first.updateSettings(auto = false, cols = 8, rows = 10)
        assertFalse(first.settings.auto)
        assertEquals(8, first.settings.cols)
        assertEquals(10, first.settings.rows)

        val withSettings = GameViewModel(application)
        assertFalse(withSettings.settings.auto)
        assertEquals(8, withSettings.settings.cols)
        assertEquals(10, withSettings.settings.rows)
        assertTrue(withSettings.uiState.hasGame)
        // Смена настроек не выбросила текущую партию.
        assertEquals(first.uiState.cols, withSettings.uiState.cols)
        assertEquals(first.uiState.rows, withSettings.uiState.rows)

        // Следующая новая игра уже использует сохранённый размер.
        withSettings.setPlayArea(328f, 476f)
        withSettings.newGame()
        assertEquals(8, withSettings.uiState.cols)
        assertEquals(10, withSettings.uiState.rows)
    }
}
