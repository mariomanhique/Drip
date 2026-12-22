package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Muted-free preview of [startMs, endMs): seeks to start on change and loops inside the range while [playing]. */
@Composable
expect fun TrimPlayer(url: String, startMs: Long, endMs: Long, playing: Boolean, modifier: Modifier = Modifier, muted: Boolean = false, seekToMs: Long = 0L, seekNonce: Int = 0, onTap: (() -> Unit)? = null, onPosition: (Long) -> Unit = {})
