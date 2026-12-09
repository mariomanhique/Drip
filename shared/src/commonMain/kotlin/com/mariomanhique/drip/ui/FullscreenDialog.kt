package com.mariomanhique.drip.ui

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier

private class OverlayEntry(val content: @Composable () -> Unit)

private val overlays = mutableStateListOf<OverlayEntry>()

/** Registers [content] to be drawn over the whole app by [FullscreenOverlayHost]; a Dialog cannot cover the iOS safe area. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun FullscreenOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val latest = rememberUpdatedState(content)
    val latestDismiss = rememberUpdatedState(onDismiss)
    DisposableEffect(Unit) {
        val entry = OverlayEntry {
            BackHandler { latestDismiss.value() }
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) { latest.value() }
        }
        overlays.add(entry)
        onDispose { overlays.remove(entry) }
    }
}

@Composable
fun FullscreenOverlayHost() {
    overlays.toList().forEach { it.content() }
}
