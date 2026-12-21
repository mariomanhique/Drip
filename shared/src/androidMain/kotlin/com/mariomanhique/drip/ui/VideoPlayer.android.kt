package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
actual fun VideoPlayer(url: String, playing: Boolean, onReady: (Long) -> Unit, modifier: Modifier, seekMs: Long, onProgress: (Long) -> Unit) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onRenderedFirstFrame() = onReady(player.duration.coerceAtLeast(0))
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    LaunchedEffect(seekMs) { if (seekMs >= 0) player.seekTo(seekMs) }
    LaunchedEffect(player) { while (true) { onProgress(player.currentPosition); kotlinx.coroutines.delay(200) } }
    AndroidView(
        factory = { PlayerView(it).apply { useController = false; resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM; setShutterBackgroundColor(android.graphics.Color.TRANSPARENT); this.player = player } },
        update = { it.player = player },
        modifier = modifier,
    )
}
