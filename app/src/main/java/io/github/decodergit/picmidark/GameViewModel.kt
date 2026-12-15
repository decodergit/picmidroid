/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.decodergit.picmidark.core.BoardMap
import io.github.decodergit.picmidark.core.CellPos
import io.github.decodergit.picmidark.core.CellState
import io.github.decodergit.picmidark.core.GameEngine
import io.github.decodergit.picmidark.core.GameRecord
import io.github.decodergit.picmidark.core.GridSize
import io.github.decodergit.picmidark.core.GridSizing
import io.github.decodergit.picmidark.core.PaintMode
import io.github.decodergit.picmidark.core.RecordsCodec
import io.github.decodergit.picmidark.core.SavedGame
import io.github.decodergit.picmidark.core.SavedGameCodec
import io.github.decodergit.picmidark.core.Streak
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

data class GridSettings(
    val auto: Boolean = true,
    val cols: Int = 10,
    val rows: Int = 10,
)

data class PlayArea(val widthDp: Float, val heightDp: Float)

data class GameUiState(
    val hasGame: Boolean = false,
    val cols: Int = 0,
    val rows: Int = 0,
    val cells: List<CellState> = emptyList(),
    val rowClues: List<List<Streak>> = emptyList(),
    val colClues: List<List<Streak>> = emptyList(),
    val mode: PaintMode = PaintMode.Box,
    val active: CellPos? = null,
    val canUndo: Boolean = false,
    val finished: Boolean = false,
    val won: Boolean = false,
    val winDialogVisible: Boolean = false,
)

/**
 * Состояние экрана и партии. Логика самой игры — в core.GameEngine,
 * здесь только таймер, жесты, настройки размера и хранение между запусками.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var uiState by mutableStateOf(GameUiState())
        private set

    var elapsedSeconds by mutableIntStateOf(0)
        private set

    var settings by mutableStateOf(loadSettings())
        private set

    var records by mutableStateOf(loadRecords())
        private set

    var playArea by mutableStateOf<PlayArea?>(null)
        private set

    private var engine: GameEngine? = null
    private var activeCell: CellPos? = null
    private var paintMode = PaintMode.Box
    private var drag: DragState? = null
    private var autoDims: GridSize? = null
    private var winDialogVisible = false

    private var timerStarted = false
    private var timerRunning = false
    private var timerAccumulatedMs = 0L
    private var timerStartedAtMs = 0L
    private var tickerJob: Job? = null
    private var penaltySeconds = 0
    private var nextPenaltySeconds = 10

    private var hostActive = true
    private var overlayVisible = false

    private enum class DragDirection { Horizontal, Vertical }

    private data class DragState(
        val startX: Int,
        val startY: Int,
        val before: CellState,
        val after: CellState,
        val mode: PaintMode,
        var lastX: Int,
        var lastY: Int,
        var direction: DragDirection? = null,
    )

    init {
        // Записать даже дефолтные настройки: они всегда должны быть на диске.
        saveSettings()
        restoreSavedGame()
    }

    // ── размер площадки и запуск партии ─────────────────────────────────────

    /** Вызвать, когда Compose узнал размер игровой области (в dp). */
    fun setPlayArea(widthDp: Float, heightDp: Float) {
        if (widthDp <= 0f || heightDp <= 0f) return
        val old = playArea
        if (old != null && abs(old.widthDp - widthDp) < 0.5f && abs(old.heightDp - heightDp) < 0.5f) {
            return
        }
        playArea = PlayArea(widthDp, heightDp)
        if (engine == null) {
            startGameFromSettings()
        }
    }

    private fun startGameFromSettings() {
        val area = playArea ?: return
        if (settings.auto) {
            val dims = autoDims ?: GridSizing.pickAutoDimensions(area.widthDp, area.heightDp)
                .also { autoDims = it }
            startGame(dims.cols, dims.rows, area, GridSizing.AUTO_CELL_DP)
        } else {
            val maxCols = GridSizing.maxFittingColumns(area.widthDp)
            val maxRows = GridSizing.maxFittingRows(area.heightDp)
            val cols = settings.cols.coerceIn(GridSizing.MIN_SIZE, maxCols)
            val rows = settings.rows.coerceIn(GridSizing.MIN_SIZE, maxRows)
            if (cols != settings.cols || rows != settings.rows) {
                settings = settings.copy(cols = cols, rows = rows)
                saveSettings()
            }
            startGame(cols, rows, area, GridSizing.MIN_CELL_DP)
        }
    }

    private fun startGame(cols: Int, rows: Int, area: PlayArea, minCellDp: Float) {
        engine = GridSizing.generateGame(
            cols = cols,
            rows = rows,
            availableWidthDp = area.widthDp,
            availableHeightDp = area.heightDp,
            minCellDp = minCellDp,
            random = Random.Default,
        )
        activeCell = null
        drag = null
        paintMode = PaintMode.Box
        winDialogVisible = false
        resetTimer()
        refreshUi()
    }

    /** Новая случайная партия с актуальными настройками размера. */
    fun newGame() {
        if (playArea == null) return
        startGameFromSettings()
    }

    // ── настройки размера ────────────────────────────────────────────────────

    /**
     * Сохраняет настройку сразу и не трогает текущую партию. Новый размер
     * применится к следующей новой игре; незаконченная игра продолжится.
     */
    fun updateSettings(
        auto: Boolean,
        cols: Int,
        rows: Int,
    ) {
        val area = playArea
        val maxCols = area?.let { GridSizing.maxFittingColumns(it.widthDp) }
            ?: GridSizing.MAX_SIZE
        val maxRows = area?.let { GridSizing.maxFittingRows(it.heightDp) }
            ?: GridSizing.MAX_SIZE
        val normalized = if (auto) {
            // Ручные значения сохраняем на случай выключения авторежима.
            GridSettings(auto = true, cols = settings.cols, rows = settings.rows)
        } else {
            GridSettings(
                auto = false,
                cols = cols.coerceIn(GridSizing.MIN_SIZE, maxCols),
                rows = rows.coerceIn(GridSizing.MIN_SIZE, maxRows),
            )
        }
        if (normalized == settings) return
        settings = normalized
        saveSettings()
        if (auto) autoDims = null
    }

    private fun loadSettings(): GridSettings {
        return GridSettings(
            auto = prefs.getBoolean(KEY_AUTO, true),
            cols = prefs.getInt(KEY_COLS, 10).coerceIn(GridSizing.MIN_SIZE, GridSizing.MAX_SIZE),
            rows = prefs.getInt(KEY_ROWS, 10).coerceIn(GridSizing.MIN_SIZE, GridSizing.MAX_SIZE),
        )
    }

    private fun saveSettings() {
        prefs.edit()
            .putBoolean(KEY_AUTO, settings.auto)
            .putInt(KEY_COLS, settings.cols)
            .putInt(KEY_ROWS, settings.rows)
            .commit()
    }

    private fun loadRecords(): List<GameRecord> =
        RecordsCodec.decode(prefs.getString(KEY_RECORDS, null))

    private fun recordWin(cols: Int, rows: Int, seconds: Int) {
        val updated = RecordsCodec.withCompletion(records, cols, rows, seconds)
        records = updated
        prefs.edit()
            .putString(KEY_RECORDS, RecordsCodec.encode(updated))
            .apply()
    }

    private fun saveCurrentGame() {
        val game = engine
        if (game == null || game.finished) {
            clearSavedGame()
            return
        }
        val saved = SavedGame(
            width = game.width,
            height = game.height,
            solutionMask = game.solution.toMask(),
            cells = game.exportCells(),
            undo = game.exportUndo(),
            mode = paintMode,
            active = activeCell,
            timerStarted = timerStarted,
            elapsedMs = elapsedMsNow(),
            penaltySeconds = penaltySeconds,
            nextPenaltySeconds = nextPenaltySeconds,
        )
        prefs.edit()
            .putString(KEY_SAVED_GAME, SavedGameCodec.encode(saved))
            .apply()
    }

    private fun clearSavedGame() {
        prefs.edit().remove(KEY_SAVED_GAME).apply()
    }

    private fun restoreSavedGame() {
        val raw = prefs.getString(KEY_SAVED_GAME, null)
        if (raw == null) return
        val saved = SavedGameCodec.decode(raw)
        if (saved == null) {
            clearSavedGame()
            return
        }
        try {
            val solution = BoardMap.fromMask(saved.width, saved.height, saved.solutionMask)
            val restored = GameEngine(solution)
            restored.restoreSnapshot(saved.cells, saved.undo)

            engine = restored
            paintMode = saved.mode
            activeCell = saved.active?.takeIf { restored.inBounds(it.x, it.y) }
            timerStarted = saved.timerStarted
            timerAccumulatedMs = saved.elapsedMs
            timerStartedAtMs = 0L
            timerRunning = false
            penaltySeconds = saved.penaltySeconds
            nextPenaltySeconds = saved.nextPenaltySeconds.coerceIn(10, PENALTY_CAP_SECONDS)
            elapsedSeconds = if (timerStarted) displayedSeconds() else 0
            refreshUi()
            if (timerStarted) updateTimerRunning()
        } catch (_: Exception) {
            // Несовместимое/испорченное сохранение просто забываем.
            clearSavedGame()
        }
    }

    fun maxManualCols(): Int =
        playArea?.let { GridSizing.maxFittingColumns(it.widthDp) } ?: GridSizing.MIN_SIZE

    fun maxManualRows(): Int =
        playArea?.let { GridSizing.maxFittingRows(it.heightDp) } ?: GridSizing.MIN_SIZE

    /** Подобранный автоматически размер, если сейчас включён авторежим. */
    fun currentAutoDims(): GridSize? = autoDims

    fun selectMode(mode: PaintMode) {
        if (paintMode == mode) return
        paintMode = mode
        refreshUi()
    }

    // ── касания по доске ─────────────────────────────────────────────────────

    fun onBoardTouchStart(x: Int, y: Int) {
        val game = engine ?: return
        if (game.finished || !game.inBounds(x, y)) return

        startTimerIfNeeded()
        activeCell = CellPos(x, y)

        val before = game.stateAt(x, y)
        val wasFinished = game.finished
        game.applyMode(x, y, paintMode)
        val after = game.stateAt(x, y)
        drag = if (!game.finished) {
            DragState(
                startX = x,
                startY = y,
                before = before,
                after = after,
                mode = paintMode,
                lastX = x,
                lastY = y,
            )
        } else {
            null
        }
        syncAfterBoardChange(wasFinished)
    }

    fun onBoardTouchMove(x: Int, y: Int) {
        val game = engine ?: return
        val state = drag ?: return
        if (game.finished || !game.inBounds(x, y)) return

        val direction = state.direction ?: run {
            val dx = x - state.startX
            val dy = y - state.startY
            if (dx == 0 && dy == 0) return
            val chosen = if (abs(dx) > abs(dy)) DragDirection.Horizontal else DragDirection.Vertical
            state.direction = chosen
            chosen
        }

        val nx = if (direction == DragDirection.Horizontal) x else state.startX
        val ny = if (direction == DragDirection.Vertical) y else state.startY
        if (nx == state.lastX && ny == state.lastY) return

        val stepX = nx.compareTo(state.lastX)
        val stepY = ny.compareTo(state.lastY)
        var cx = state.lastX
        var cy = state.lastY
        val wasFinished = game.finished

        while (cx != nx || cy != ny) {
            cx += stepX
            cy += stepY
            activeCell = CellPos(cx, cy)
            if (state.before != state.after && game.stateAt(cx, cy) == state.before) {
                game.applyMode(cx, cy, state.mode)
                if (game.finished) break
            }
        }
        state.lastX = nx
        state.lastY = ny
        if (game.finished) drag = null
        syncAfterBoardChange(wasFinished)
    }

    fun onBoardTouchEnd() {
        drag = null
    }

    fun undo() {
        val game = engine ?: return
        if (game.finished) return
        val cell = game.undo() ?: return
        activeCell = cell
        refreshUi()
    }

    fun hint() {
        val game = engine ?: return
        if (game.finished) return

        startTimerIfNeeded()
        val wasFinished = game.finished
        val result = game.hint() ?: return
        activeCell = result.cell

        // Как в Picmi: каждая следующая подсказка штрафует сильнее.
        penaltySeconds += nextPenaltySeconds
        nextPenaltySeconds = min(nextPenaltySeconds * 2, PENALTY_CAP_SECONDS)
        elapsedSeconds = displayedSeconds()

        syncAfterBoardChange(wasFinished)
    }

    fun dismissWinDialog() {
        winDialogVisible = false
        refreshUi()
    }

    // ── обновление состояния UI ──────────────────────────────────────────────

    private fun syncAfterBoardChange(wasFinished: Boolean) {
        val game = engine ?: return
        if (game.finished && !wasFinished) {
            onGameFinished()
            winDialogVisible = true
        }
        refreshUi()
    }

    private fun refreshUi() {
        val game = engine
        if (game == null) {
            uiState = GameUiState()
            return
        }
        val snapshot = game.snapshot()
        uiState = GameUiState(
            hasGame = true,
            cols = snapshot.width,
            rows = snapshot.height,
            cells = snapshot.cells,
            rowClues = snapshot.rowClues,
            colClues = snapshot.colClues,
            mode = paintMode,
            active = activeCell,
            canUndo = snapshot.canUndo,
            finished = snapshot.finished,
            won = snapshot.won,
            winDialogVisible = winDialogVisible,
        )
        saveCurrentGame()
    }

    // ── таймер ───────────────────────────────────────────────────────────────

    private fun startTimerIfNeeded() {
        val game = engine ?: return
        if (timerStarted || game.finished) return
        timerStarted = true
        timerAccumulatedMs = 0L
        penaltySeconds = 0
        nextPenaltySeconds = 10
        elapsedSeconds = 0
        updateTimerRunning()
    }

    private fun updateTimerRunning() {
        val game = engine
        val shouldRun = timerStarted &&
            game != null &&
            !game.finished &&
            hostActive &&
            !overlayVisible

        if (shouldRun && !timerRunning) {
            timerRunning = true
            timerStartedAtMs = SystemClock.elapsedRealtime()
            launchTicker()
        } else if (!shouldRun && timerRunning) {
            timerAccumulatedMs += SystemClock.elapsedRealtime() - timerStartedAtMs
            timerRunning = false
            tickerJob?.cancel()
            tickerJob = null
            elapsedSeconds = displayedSeconds()
        }
    }

    private fun launchTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            var lastSavedAt = SystemClock.elapsedRealtime()
            while (isActive) {
                elapsedSeconds = displayedSeconds()
                val now = SystemClock.elapsedRealtime()
                if (now - lastSavedAt >= 5_000L) {
                    saveCurrentGame()
                    lastSavedAt = now
                }
                delay(200)
            }
        }
    }

    private fun elapsedMsNow(): Long {
        var ms = timerAccumulatedMs
        if (timerRunning) ms += SystemClock.elapsedRealtime() - timerStartedAtMs
        return ms
    }

    private fun displayedSeconds(): Int {
        if (!timerStarted) return 0
        return (elapsedMsNow() / 1000L + penaltySeconds).toInt()
    }

    private fun onGameFinished() {
        if (timerRunning) {
            timerAccumulatedMs += SystemClock.elapsedRealtime() - timerStartedAtMs
            timerRunning = false
        }
        tickerJob?.cancel()
        tickerJob = null
        if (timerStarted) elapsedSeconds = displayedSeconds()

        val game = engine
        if (game != null && game.won) {
            recordWin(game.width, game.height, elapsedSeconds)
        }
        clearSavedGame()
    }

    private fun resetTimer() {
        tickerJob?.cancel()
        tickerJob = null
        timerStarted = false
        timerRunning = false
        timerAccumulatedMs = 0L
        timerStartedAtMs = 0L
        penaltySeconds = 0
        nextPenaltySeconds = 10
        elapsedSeconds = 0
    }

    /** Приложение ушло в фон / вернулось. */
    fun setHostActive(active: Boolean) {
        if (hostActive == active) return
        hostActive = active
        updateTimerRunning()
        saveCurrentGame()
    }

    /** Открыты настройки или окно «О программе» — время не должно бежать. */
    fun setOverlayVisible(visible: Boolean) {
        if (overlayVisible == visible) return
        overlayVisible = visible
        updateTimerRunning()
        saveCurrentGame()
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val PREFS = "picmi_dark"
        private const val KEY_AUTO = "auto_size"
        private const val KEY_COLS = "cols"
        private const val KEY_ROWS = "rows"
        private const val KEY_RECORDS = "records_v1"
        private const val KEY_SAVED_GAME = "saved_game_v1"
        private const val PENALTY_CAP_SECONDS = 60 * 60
    }
}
