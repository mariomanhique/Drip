package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Looping-free, fill-fit video surface. [playing] pauses and resumes playback. */
@Composable
expect fun VideoPlayer(url: String, playing: Boolean, onReady: (durationMs: Long) -> Unit, modifier: Modifier = Modifier, seekMs: Long = -1L, onProgress: (Long) -> Unit = {})
