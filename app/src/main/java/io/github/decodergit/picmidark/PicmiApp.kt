/*
 * Picmi Dark for Android
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package io.github.decodergit.picmidark

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.decodergit.picmidark.ui.AboutDialog
import io.github.decodergit.picmidark.ui.GameScreen
import io.github.decodergit.picmidark.ui.PicmiBackground
import io.github.decodergit.picmidark.ui.RecordsScreen
import io.github.decodergit.picmidark.ui.SettingsScreen

@Composable
fun PicmiApp(viewModel: GameViewModel = viewModel()) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showRecords by rememberSaveable { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setHostActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.setHostActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(showSettings, showRecords, showAbout) {
        viewModel.setOverlayVisible(showSettings || showRecords || showAbout)
        onDispose {
            viewModel.setOverlayVisible(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PicmiBackground),
    ) {
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(
                viewModel = viewModel,
                onClose = { showSettings = false },
            )
        } else if (showRecords) {
            BackHandler { showRecords = false }
            RecordsScreen(
                viewModel = viewModel,
                onClose = { showRecords = false },
            )
        } else {
            GameScreen(
                viewModel = viewModel,
                onOpenRecords = { showRecords = true },
                onOpenSettings = { showSettings = true },
                onShowAbout = { showAbout = true },
            )
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}
