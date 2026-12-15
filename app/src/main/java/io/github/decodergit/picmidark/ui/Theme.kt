/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Палитра из themes/picmi.svg форка picmi-dark.
val PicmiBackground = Color(0xFF171A21)
val PicmiSurface = Color(0xFF1F232D)
val PicmiSurfaceHi = Color(0xFF262C39)
val PicmiGrid = Color(0xFF2C3341)
val PicmiText = Color(0xFFDFE6F5)
val PicmiMuted = Color(0xFF98A3BA)
val PicmiAccent = Color(0xFF7B93DD)
val PicmiAccentDark = Color(0xFF5A6FBE)
val PicmiCross = Color(0xFF79839A)
val PicmiGreen = Color(0xFF7FD1A0)
val PicmiDivider = Color(0xFFDFE6F5)
val PicmiHighlight = Color(0xFF8FB0FF)

private val PicmiColors = darkColorScheme(
    primary = PicmiAccent,
    onPrimary = Color.White,
    primaryContainer = PicmiAccentDark,
    onPrimaryContainer = Color.White,
    secondary = PicmiGreen,
    onSecondary = Color(0xFF0B2417),
    background = PicmiBackground,
    onBackground = PicmiText,
    surface = PicmiSurface,
    onSurface = PicmiText,
    surfaceVariant = PicmiSurfaceHi,
    onSurfaceVariant = PicmiMuted,
    outline = PicmiGrid,
    outlineVariant = PicmiGrid,
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A0907),
    scrim = Color.Black,
)

@Composable
fun PicmiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PicmiColors,
        typography = Typography(),
        content = content,
    )
}
