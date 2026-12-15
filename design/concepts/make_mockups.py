#!/usr/bin/env python3
"""Рисует три концепта портретного интерфейса Picmi Dark для Android.

Скрипт самодостаточный: доска «Чашка» 10×10, подсказки и отметки решённых
дорожек вычисляются по тем же правилам, что в src/logic/streaks.cpp
(KDE Picmi 25.12.0). Палитра взята из themes/picmi.svg форка picmi-dark.

Запуск:  python3 make_mockups.py
Результат: overview.png, concept-a.png, concept-b.png, concept-c.png и .svg
"""

from pathlib import Path
from xml.sax.saxutils import escape

OUT = Path(__file__).resolve().parent

# ── палитра picmi-dark ───────────────────────────────────────────────────────
BG = "#171a21"
SURFACE = "#1f232d"
SURFACE_HI = "#262c39"
GRID = "#2c3341"
TEXT = "#dfe6f5"
MUTED = "#98a3ba"
FILL1 = "#7b93dd"
FILL2 = "#5a6fbe"
CROSS = "#79839a"
GREEN = "#7fd1a0"
DIVIDER = "#dfe6f5"
HILITE = "#8fb0ff"
SHEET_BG = "#0e1117"
FONT = "DejaVu Sans, sans-serif"

# ── доска «Чашка» из levels/default.xml ──────────────────────────────────────
CUP = [
    ".########.",
    "#.######.#",
    "#.##..##.#",
    "#.##..##.#",
    ".########.",
    "..######..",
    "...####...",
    "....##....",
    "...####...",
    "..######..",
]

NOTHING, BOX, CROSS_STATE = 0, 1, 2


# ── порт логики подсказок (streaks.cpp) ─────────────────────────────────────
def line_to_streaks(line, filler):
    """Порт Streaks::lineToStreaks. Возвращает [{'begin','end','value'}]."""
    s_filler, s_streak, s_end = 0, 1, 2
    state = s_filler
    out = []
    cur = None
    for i, t in enumerate(line):
        if state == s_filler:
            if t == BOX:
                cur = {"begin": i, "end": None, "value": 0}
                state = s_streak
            elif t == filler:
                pass
            else:
                state = s_end
        elif state == s_streak:
            if t == BOX:
                pass
            else:
                cur["end"] = i
                cur["value"] = cur["end"] - cur["begin"]
                out.append(cur)
                state = s_filler if t == filler else s_end
        else:
            return out
    if state == s_streak:
        cur["end"] = len(line)
        cur["value"] = cur["end"] - cur["begin"]
        out.append(cur)
    return out


def process_streak(map_streaks, line):
    """Порт Streaks::processStreak: какие номера подсказок уже решены."""
    result = [{"value": s["value"], "solved": False} for s in map_streaks]
    assocs = [None] * len(result)

    regular = line_to_streaks(line, CROSS_STATE)
    rev = line_to_streaks(list(reversed(line)), CROSS_STATE)
    for s in rev:  # пересчёт координат обратно в исходную строку
        b, e = s["begin"], s["end"]
        s["begin"], s["end"] = len(line) - e, len(line) - b

    if (
        len(regular) > len(map_streaks)
        or len(rev) > len(map_streaks)
        or (NOTHING not in line and len(regular) != len(map_streaks))
    ):
        return result

    for i, s in enumerate(regular):
        result[i]["solved"] = result[i]["value"] == s["value"]
        assocs[i] = s

    for i, s in enumerate(rev):
        ix = len(map_streaks) - i - 1
        solved = result[ix]["value"] == s["value"]
        if assocs[ix] is not None:
            solved = solved and (
                assocs[ix]["begin"] == s["begin"] and assocs[ix]["end"] == s["end"]
            )
        result[ix]["solved"] = solved

    return result


def cup_state():
    """Частично решённая доска: строки 0–3 решены, строка 4 начата."""
    state = []
    for r in range(4):
        state.append([BOX if ch == "#" else CROSS_STATE for ch in CUP[r]])
    state.append([CROSS_STATE, NOTHING, NOTHING, BOX, BOX, BOX, BOX, NOTHING, NOTHING, CROSS_STATE])
    for _ in range(5, 10):
        state.append([NOTHING] * 10)
    return state


def cup_clues():
    """Подсказки строк/столбцов и флаги решённости для cup_state()."""
    n = len(CUP)
    m = len(CUP[0])
    state = cup_state()
    map_grid = [[BOX if ch == "#" else NOTHING for ch in row] for row in CUP]

    row_rows, col_rows = [], []
    row_solved, col_solved = [], []
    for r in range(n):
        map_line = map_grid[r]
        row_rows.append(line_to_streaks(map_line, NOTHING))
        row_solved.append(process_streak(row_rows[-1], state[r]))
    for c in range(m):
        map_line = [map_grid[r][c] for r in range(n)]
        col_rows.append(line_to_streaks(map_line, NOTHING))
        col_solved.append(process_streak(col_rows[-1], [state[r][c] for r in range(n)]))

    return (
        state,
        [[s["value"] for s in x] for x in row_rows],
        [[s["value"] for s in x] for x in col_rows],
        [[s["solved"] for s in x] for x in row_solved],
        [[s["solved"] for s in x] for x in col_solved],
    )


# ── SVG-хелперы ──────────────────────────────────────────────────────────────
def esc(value):
    return escape(str(value))


def T(x, y, s, size=12, fill=TEXT, weight=400, anchor="start", opacity=1.0, ls=0):
    return (
        f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" '
        f'font-weight="{weight}" fill="{fill}" text-anchor="{anchor}" '
        f'opacity="{opacity}" letter-spacing="{ls}">{esc(s)}</text>'
    )


def clue_text(x, y, values, solved, size, weight=500, anchor="middle"):
    """Строка подсказки: решённые номера зелёные, остальные светлые."""
    spans = "".join(
        f'<tspan fill="{GREEN if solved[i] else TEXT}">'
        + ("" if i == 0 else "&#160;")
        + escape(str(values[i]))
        + "</tspan>"
        for i in range(len(values))
    )
    return (
        f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" '
        f'font-weight="{weight}" text-anchor="{anchor}" xml:space="preserve">{spans}</text>'
    )


def square_icon(cx, cy, size, active, opacity=1.0):
    half = size / 2
    rx = size * 0.24
    if active:
        return (
            f'<rect x="{cx - half}" y="{cy - half}" width="{size}" height="{size}" '
            f'rx="{rx}" fill="#ffffff" opacity="{opacity}"/>'
        )
    return (
        f'<rect x="{cx - half + 1.2}" y="{cy - half + 1.2}" width="{size - 2.4}" '
        f'height="{size - 2.4}" rx="{rx - 1}" fill="none" stroke="{MUTED}" '
        f'stroke-width="2.2" opacity="{opacity}"/>'
    )


def cross_icon(cx, cy, half, color, width, opacity=1.0):
    return (
        f'<path d="M {cx - half} {cy - half} L {cx + half} {cy + half} '
        f'M {cx + half} {cy - half} L {cx - half} {cy + half}" fill="none" '
        f'stroke="{color}" stroke-width="{width}" stroke-linecap="round" '
        f'opacity="{opacity}"/>'
    )


def undo_icon(cx, cy, size, color=TEXT, opacity=1.0):
    s = size / 24.0
    d = (
        "M12.5 8c-2.65 0-5.05.99-6.9 2.6L2 7v9h9l-3.62-3.62"
        "c1.39-1.16 3.16-1.88 5.12-1.88 3.54 0 6.55 2.31 7.6 5.5"
        "l2.37-.78C21.08 11.03 17.15 8 12.5 8z"
    )
    return (
        f'<g transform="translate({cx - 12 * s:.2f},{cy - 13.5 * s:.2f}) scale({s:.3f})">'
        f'<path d="{d}" fill="{color}" opacity="{opacity}"/></g>'
    )


def hint_icon(cx, cy, size, color=TEXT, opacity=1.0):
    s = size / 24.0
    d = (
        "M9 21c0 .55.45 1 1 1h4c.55 0 1-.45 1-1v-1H9v1zm3-19"
        "C8.14 2 5 5.14 5 9c0 2.38 1.19 4.47 3 5.74V17"
        "c0 .55.45 1 1 1h6c.55 0 1-.45 1-1v-2.26"
        "c1.81-1.27 3-3.36 3-5.74 0-3.86-3.14-7-7-7z"
        "m2.85 11.1l-.85.6V16h-4v-2.3l-.85-.6"
        "A4.997 4.997 0 0 1 7 9c0-2.76 2.24-5 5-5s5 2.24 5 5"
        "c0 1.63-.8 3.16-2.15 4.1z"
    )
    return (
        f'<g transform="translate({cx - 12 * s:.2f},{cy - 12 * s:.2f}) scale({s:.3f})">'
        f'<path d="{d}" fill="{color}" opacity="{opacity}"/></g>'
    )


def eraser_icon(cx, cy, size, color=MUTED):
    s = size / 24.0
    return (
        f'<g transform="translate({cx},{cy}) rotate(-38) scale({s:.3f})">'
        f'<rect x="-10" y="-5.6" width="20" height="11.2" rx="2.6" fill="{color}"/>'
        f'<rect x="0.8" y="-5.6" width="9.2" height="11.2" rx="2.6" '
        f'fill="#c8d0df" opacity="0.55"/>'
        f'<line x1="0.8" y1="-5.2" x2="0.8" y2="5.2" stroke="{SURFACE}" stroke-width="1.4"/>'
        f"</g>"
    )


def back_icon(cx, cy, size=18, color=TEXT, opacity=1.0):
    s = size / 18.0
    return (
        f'<path d="M {cx + 3.5 * s:.2f} {cy - 6 * s:.2f} L {cx - 3 * s:.2f} {cy:.2f} '
        f'L {cx + 3.5 * s:.2f} {cy + 6 * s:.2f}" fill="none" stroke="{color}" '
        f'stroke-width="{2.1 * s:.2f}" stroke-linecap="round" stroke-linejoin="round" '
        f'opacity="{opacity}"/>'
    )


def dots_icon(cx, cy, color=TEXT, opacity=1.0):
    return "".join(
        f'<circle cx="{cx}" cy="{cy + dy}" r="1.55" fill="{color}" opacity="{opacity}"/>'
        for dy in (-6, 0, 6)
    )


def status_bar():
    parts = [T(22, 16.5, "9:41", size=11.5, weight=700)]
    for i, h in enumerate((4, 6, 8, 10)):
        parts.append(
            f'<rect x="{298 + i * 4.2}" y="{18 - h}" width="2.8" height="{h}" '
            f'rx="1" fill="{TEXT}" opacity="0.92"/>'
        )
    parts.append(
        f'<circle cx="321" cy="17.6" r="1.25" fill="{TEXT}" opacity="0.9"/>'
        f'<path d="M 316.2 13.6 Q 321 9.2 325.8 13.6" fill="none" stroke="{TEXT}" '
        f'stroke-width="1.5" stroke-linecap="round" opacity="0.9"/>'
        f'<path d="M 318.2 15.6 Q 321 12.8 323.8 15.6" fill="none" stroke="{TEXT}" '
        f'stroke-width="1.5" stroke-linecap="round" opacity="0.9"/>'
    )
    parts.append(
        f'<rect x="329" y="9" width="19" height="9.5" rx="2.7" fill="none" '
        f'stroke="{TEXT}" stroke-width="1" opacity="0.55"/>'
        f'<rect x="331" y="11" width="13.5" height="5.5" rx="1.4" fill="{TEXT}" opacity="0.9"/>'
        f'<rect x="349" y="12" width="2" height="3.5" rx="1" fill="{TEXT}" opacity="0.55"/>'
    )
    return "".join(parts)


def gesture_bar():
    return (
        f'<rect x="124" y="787" width="112" height="4.5" rx="2.25" '
        f'fill="{TEXT}" opacity="0.32"/>'
    )


def defs(prefix):
    return (
        f'<linearGradient id="{prefix}-grad" x1="0" y1="0" x2="1" y2="1">'
        f'<stop offset="0" stop-color="{FILL1}"/>'
        f'<stop offset="1" stop-color="{FILL2}"/></linearGradient>'
        f'<linearGradient id="{prefix}-grad2" x1="0" y1="0" x2="0" y2="1">'
        f'<stop offset="0" stop-color="#8399e1"/>'
        f'<stop offset="1" stop-color="{FILL2}"/></linearGradient>'
    )


def header_full(title, subtitle, timer, right_tools="menu", show_timer=True):
    parts = [
        back_icon(25, 52),
        T(46, 48.5, title, size=17.5, weight=700),
        T(46, 65.5, subtitle, size=11, fill=MUTED),
        f'<line x1="0" y1="80" x2="360" y2="80" stroke="#ffffff" opacity="0.045"/>',
    ]
    if right_tools == "menu":
        if show_timer:
            parts.append(T(322, 52.5, timer, size=12.5, weight=500, anchor="end", opacity=0.82))
        parts.append(dots_icon(339, 52))
    else:  # меню + отмена + таймер (концепт B)
        parts.append(T(287, 52.5, timer, size=12.5, weight=500, anchor="end", opacity=0.82))
        parts.append(undo_icon(306, 52, 21, opacity=0.92))
        parts.append(dots_icon(338, 52))
    return "".join(parts)


def board_group(
    board_x,
    board_y,
    cell,
    state,
    row_clues,
    col_clues,
    row_solved,
    col_solved,
    active,
    row_clue_left,
    prefix,
    max_col_lines=2,
):
    """Доска + подсказки. active = (col, row) последней тронутой клетки."""
    n = len(state)
    m = len(state[0])
    ac, ar = active
    size = len(row_clues)
    bw, bh = cell * m, cell * n
    clue_font = cell * 0.48
    line_h = clue_font * 1.22
    clue_area_h = 8 + max_col_lines * line_h
    box_inset = cell * 0.055
    box_radius = cell * 0.135
    cross_half = cell * 0.225
    cross_w = max(2.0, cell * 0.095)

    parts = []
    # фон поля с сеткой
    parts.append(
        f'<rect x="{board_x}" y="{board_y}" width="{bw}" height="{bh}" rx="4" fill="{SURFACE}"/>'
    )
    for i in range(1, m):
        x = board_x + i * cell
        parts.append(
            f'<line x1="{x}" y1="{board_y}" x2="{x}" y2="{board_y + bh}" '
            f'stroke="{GRID}" stroke-width="0.9"/>'
        )
    for i in range(1, n):
        y = board_y + i * cell
        parts.append(
            f'<line x1="{board_x}" y1="{y}" x2="{board_x + bw}" y2="{y}" '
            f'stroke="{GRID}" stroke-width="0.9"/>'
        )

    # клип по скруглённому полю
    parts.append(
        f'<clipPath id="{prefix}-boardclip">'
        f'<rect x="{board_x}" y="{board_y}" width="{bw}" height="{bh}" rx="4"/></clipPath>'
    )
    inner = []
    # подсветка строки и столбца (как в оригинале — под марками)
    inner.append(
        f'<rect x="{board_x}" y="{board_y + ar * cell}" width="{bw}" height="{cell}" '
        f'fill="{HILITE}" opacity="0.13"/>'
    )
    inner.append(
        f'<rect x="{board_x + ac * cell}" y="{board_y}" width="{cell}" height="{bh}" '
        f'fill="{HILITE}" opacity="0.13"/>'
    )
    # марки
    for r in range(n):
        for c in range(m):
            v = state[r][c]
            cx = board_x + c * cell + cell / 2
            cy = board_y + r * cell + cell / 2
            if v == BOX:
                inner.append(
                    f'<rect x="{board_x + c * cell + box_inset:.2f}" '
                    f'y="{board_y + r * cell + box_inset:.2f}" '
                    f'width="{cell - 2 * box_inset:.2f}" height="{cell - 2 * box_inset:.2f}" '
                    f'rx="{box_radius:.2f}" fill="url(#{prefix}-grad2)"/>'
                )
            elif v == CROSS_STATE:
                inner.append(cross_icon(cx, cy, cross_half, CROSS, cross_w, 0.95))
    parts.append(f'<g clip-path="url(#{prefix}-boardclip)">{"".join(inner)}</g>')

    # разделители 5×5 и рамка
    for c in range(5, m, 5):
        x = board_x + c * cell
        parts.append(
            f'<line x1="{x}" y1="{board_y}" x2="{x}" y2="{board_y + bh}" '
            f'stroke="{DIVIDER}" stroke-width="2" opacity="0.88"/>'
        )
    for r in range(5, n, 5):
        y = board_y + r * cell
        parts.append(
            f'<line x1="{board_x}" y1="{y}" x2="{board_x + bw}" y2="{y}" '
            f'stroke="{DIVIDER}" stroke-width="2" opacity="0.88"/>'
        )
    parts.append(
        f'<rect x="{board_x}" y="{board_y}" width="{bw}" height="{bh}" rx="4" '
        f'fill="none" stroke="#424b5f" stroke-width="1"/>'
    )

    # активная клетка
    parts.append(
        f'<rect x="{board_x + ac * cell + 1.5}" y="{board_y + ar * cell + 1.5}" '
        f'width="{cell - 3}" height="{cell - 3}" rx="4" fill="none" '
        f'stroke="{HILITE}" stroke-width="1.6" opacity="0.95"/>'
    )

    # подсветка активной строки и столбца в полях подсказок
    parts.append(
        f'<rect x="{row_clue_left}" y="{board_y + ar * cell + 2}" '
        f'width="{board_x - 8 - row_clue_left}" height="{cell - 4}" rx="7" '
        f'fill="{HILITE}" opacity="0.12"/>'
    )
    parts.append(
        f'<rect x="{board_x + ac * cell + 2}" y="{board_y - clue_area_h + 2}" '
        f'width="{cell - 4}" height="{clue_area_h - 6}" rx="6" '
        f'fill="{HILITE}" opacity="0.12"/>'
    )

    # подсказки строк
    for r in range(n):
        values = row_clues[r]
        solved = row_solved[r]
        y = board_y + r * cell + cell / 2 + clue_font * 0.34
        parts.append(
            clue_text(
                board_x - 8, y, values, solved, clue_font, weight=500, anchor="end"
            )
        )
    # подсказки столбцов (снизу вверх, как в оригинале)
    for c in range(m):
        values = col_clues[c]
        solved = col_solved[c]
        cx = board_x + c * cell + cell / 2
        for j, value in enumerate(values):
            baseline = board_y - 8 - (len(values) - 1 - j) * line_h
            parts.append(
                T(
                    cx,
                    baseline,
                    str(value),
                    size=clue_font,
                    fill=GREEN if solved[j] else TEXT,
                    weight=500,
                    anchor="middle",
                )
            )

    return "".join(parts), clue_area_h


def playfield(
    state,
    row_clues,
    col_clues,
    row_solved,
    col_solved,
    available_top,
    available_bottom,
    active=(3, 4),
    cell=24,
    board_left=96,
    row_clue_left=16,
    prefix="a",
):
    n = len(state)
    max_lines = max(len(v) for v in col_clues)
    clue_font = cell * 0.48
    line_h = clue_font * 1.22
    clue_area_h = 8 + max_lines * line_h
    board_h = cell * n
    group_h = clue_area_h + board_h
    group_top = available_top + (available_bottom - available_top - group_h) / 2
    board_y = group_top + clue_area_h
    svg, _ = board_group(
        board_left,
        board_y,
        cell,
        state,
        row_clues,
        col_clues,
        row_solved,
        col_solved,
        active,
        row_clue_left,
        prefix,
        max_col_lines=max_lines,
    )
    return svg


def dock_a(prefix):
    parts = [
        f'<rect x="16" y="676" width="328" height="76" rx="24" fill="{SURFACE}" '
        f'stroke="#ffffff" stroke-opacity="0.055" stroke-width="1"/>',
        # отмена и подсказка
        f'<circle cx="52" cy="714" r="24" fill="{SURFACE_HI}"/>',
        undo_icon(52, 714, 21, opacity=0.92),
        f'<circle cx="308" cy="714" r="24" fill="{SURFACE_HI}"/>',
        hint_icon(308, 714, 21, opacity=0.88),
        # сегмент режимов
        f'<rect x="88" y="686" width="184" height="56" rx="18" fill="#151922" '
        f'stroke="#ffffff" stroke-opacity="0.045" stroke-width="1"/>',
        f'<rect x="92" y="690" width="84" height="48" rx="14" fill="url(#{prefix}-grad)"/>',
        square_icon(134, 714, 20, active=True),
        cross_icon(226, 714, 9.4, "#aab4c8", 3.0),
    ]
    return "".join(parts)


def dock_b(prefix):
    parts = [
        f'<rect x="16" y="676" width="328" height="76" rx="24" fill="{SURFACE}" '
        f'stroke="#ffffff" stroke-opacity="0.055" stroke-width="1"/>'
    ]
    x0 = 28
    # активная кнопка «Квадрат»
    parts.append(
        f'<rect x="{x0}" y="690" width="96" height="48" rx="14" fill="url(#{prefix}-grad)"/>'
    )
    parts.append(square_icon(x0 + 48, 705, 15, active=True))
    parts.append(T(x0 + 48, 728, "Квадрат", size=9.3, weight=600, fill="#ffffff", anchor="middle"))
    # «Крестик»
    x1 = x0 + 104
    parts.append(f'<rect x="{x1}" y="690" width="96" height="48" rx="14" fill="{SURFACE_HI}"/>')
    parts.append(cross_icon(x1 + 48, 705, 6.8, CROSS, 2.4, 0.95))
    parts.append(T(x1 + 48, 728, "Крестик", size=9.3, weight=500, fill=MUTED, anchor="middle"))
    # «Стереть»
    x2 = x0 + 208
    parts.append(f'<rect x="{x2}" y="690" width="96" height="48" rx="14" fill="{SURFACE_HI}"/>')
    parts.append(eraser_icon(x2 + 48, 704.5, 17))
    parts.append(T(x2 + 48, 728, "Стереть", size=9.3, weight=500, fill=MUTED, anchor="middle"))
    return "".join(parts)


def header_c(timer):
    return "".join(
        [
            back_icon(24, 48, 16.5),
            T(42, 44.5, "Чашка", size=15.5, weight=700),
            T(110, 45, "10 × 10", size=10.6, fill=MUTED),
            T(284, 49, timer, size=12.5, weight=500, anchor="end", opacity=0.8),
            hint_icon(307, 48, 18, opacity=0.85),
            dots_icon(338, 48),
        ]
    )


def dock_c(prefix):
    """Финальный вариант: отмена слева, квадратик по центру, крестик справа."""
    parts = [
        # отмена слева
        f'<circle cx="60" cy="716" r="36" fill="{SURFACE}" '
        f'stroke="#ffffff" stroke-opacity="0.08" stroke-width="1"/>',
        undo_icon(60, 716, 22, opacity=0.9),
        # квадратик по центру, активный
        f'<circle cx="180" cy="716" r="41" fill="none" stroke="{FILL1}" '
        f'stroke-width="1.4" opacity="0.38"/>',
        f'<circle cx="180" cy="716" r="36" fill="url(#{prefix}-grad)"/>',
        square_icon(180, 716, 26, active=True),
        # крестик справа
        f'<circle cx="300" cy="716" r="36" fill="{SURFACE}" '
        f'stroke="#ffffff" stroke-opacity="0.08" stroke-width="1"/>',
        cross_icon(300, 716, 12.4, "#b3bdd0", 3.4),
    ]
    return "".join(parts)


def screen(concept):
    """Содержимое экрана 360×800 для концепта a / b / c."""
    state, row_clues, col_clues, row_solved, col_solved = cup_clues()
    timer = "01:24"
    if concept == "a":
        body = (
            status_bar()
            + header_full("Чашка", "10 × 10", timer)
            + playfield(
                state, row_clues, col_clues, row_solved, col_solved,
                available_top=80, available_bottom=660, active=(3, 4),
                cell=24, board_left=96, row_clue_left=16, prefix="a",
            )
            + dock_a("a")
        )
    elif concept == "b":
        body = (
            status_bar()
            + header_full("Чашка", "10 × 10", timer, right_tools="menu+undo")
            + playfield(
                state, row_clues, col_clues, row_solved, col_solved,
                available_top=80, available_bottom=660, active=(3, 4),
                cell=24, board_left=96, row_clue_left=16, prefix="b",
            )
            + dock_b("b")
        )
    else:
        body = (
            status_bar()
            + header_c(timer)
            + playfield(
                state, row_clues, col_clues, row_solved, col_solved,
                available_top=60, available_bottom=660, active=(3, 4),
                cell=27, board_left=74, row_clue_left=16, prefix="c",
            )
            + dock_c("c")
        )
    return body + gesture_bar()


def svg_document(w, h, inner, extra_defs=""):
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
        f'viewBox="0 0 {w} {h}">'
        f"<defs>{extra_defs}</defs>"
        f'<rect width="{w}" height="{h}" fill="{SHEET_BG}"/>{inner}</svg>'
    )


def phone(concept, sx, sy):
    clip_id = f"clip-{concept}"
    return (
        f'<defs>{defs(concept)}'
        f'<clipPath id="{clip_id}"><rect x="0" y="0" width="360" height="800" rx="34"/></clipPath>'
        f"</defs>"
        f'<g transform="translate({sx},{sy})">'
        # корпус
        f'<rect x="-10" y="-10" width="380" height="820" rx="44" fill="#080a0e" '
        f'stroke="#2b3241" stroke-width="1.2"/>'
        # боковые кнопки
        f'<rect x="-12.2" y="192" width="2.4" height="46" rx="1.2" fill="#202633"/>'
        f'<rect x="-12.2" y="250" width="2.4" height="68" rx="1.2" fill="#202633"/>'
        f'<rect x="369.8" y="238" width="2.4" height="80" rx="1.2" fill="#202633"/>'
        # экран
        f'<g clip-path="url(#{clip_id})">'
        f'<rect x="0" y="0" width="360" height="800" fill="{BG}"/>'
        f"{screen(concept)}</g>"
        f'<rect x="0" y="0" width="360" height="800" rx="34" fill="none" '
        f'stroke="#ffffff" stroke-opacity="0.045" stroke-width="1"/>'
        f"</g>"
    )


CAPTIONS = {
    "a": (
        "A · «Пульт»",
        [
            "Снизу переключатель «квадратик / крестик», по краям —",
            "«отменить» и «подсказка». Всё частое под большим пальцем.",
        ],
    ),
    "b": (
        "B · «Три кисти»",
        [
            "Квадратик, крестик и явный ластик; «отменить» — вверху.",
            "Новичкам понятнее, но панель теснее; стирание иначе.",
        ],
    ),
    "c": (
        "C · «Погружение»",
        [
            "Три крупные кнопки: отмена слева, квадратик по центру.",
            "Крестик справа, подсказка вверху. Выбранный вариант.",
        ],
    ),
}


def write_individual(concept):
    w, h = 600, 1010
    inner = phone(concept, 120, 48)
    title, lines = CAPTIONS[concept]
    inner += T(120, 916, title, size=20.5, weight=700)
    for i, line in enumerate(lines):
        inner += T(120, 943 + i * 20, line, size=12.8, fill=MUTED)
    doc = svg_document(w, h, inner)
    (OUT / f"concept-{concept}.svg").write_text(doc, encoding="utf-8")


def write_overview():
    w, h = 1500, 1092
    inner = (
        T(66, 42, "PICMI DARK · ANDROID", size=11.5, fill="#8fb0ff", weight=700, ls=1.7)
        + T(66, 80, "Три концепта портретного интерфейса", size=30, weight=700)
        + T(
            66,
            106,
            "Доска «Чашка» 10×10, тёмная палитра форка. Активный режим — квадратик (закрашивание).",
            size=13.4,
            fill=MUTED,
        )
    )
    for concept, sx in (("a", 130), ("b", 570), ("c", 1010)):
        inner += phone(concept, sx, 150)
        title, lines = CAPTIONS[concept]
        inner += T(sx, 1008, title, size=18.5, weight=700)
        for i, line in enumerate(lines):
            inner += T(sx, 1032 + i * 18, line, size=12.2, fill=MUTED)
    doc = svg_document(w, h, inner)
    (OUT / "overview.svg").write_text(doc, encoding="utf-8")


def main():
    state, row_clues, col_clues, row_solved, col_solved = cup_clues()
    print("Подсказки строк:", row_clues)
    print("Решённые номера строк:", row_solved)
    print("Подсказки столбцов:", col_clues)
    print("Решённые номера столбцов:", col_solved)
    for concept in ("a", "b", "c"):
        write_individual(concept)
    write_overview()
    print("SVG записаны в", OUT)


if __name__ == "__main__":
    main()
