package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.currentItem
import platform.AVFoundation.status
import platform.AVFoundation.duration
import platform.CoreMedia.CMTimeGetSeconds
import kotlinx.coroutines.delay
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.pause
import platform.AVFoundation.currentTime
import platform.AVFoundation.seekToTime
import platform.AVFoundation.play
import platform.Foundation.NSURL
import kotlinx.cinterop.readValue
import platform.UIKit.UIColor
import platform.UIKit.UIView

@OptIn(ExperimentalForeignApi::class)
internal class PlayerHost : UIView(frame = platform.CoreGraphics.CGRectZero.readValue()) {
    var layerRef: AVPlayerLayer? = null
    override fun hitTest(point: kotlinx.cinterop.CValue<platform.CoreGraphics.CGPoint>, withEvent: platform.UIKit.UIEvent?): platform.UIKit.UIView? = null
    override fun layoutSubviews() {
        super.layoutSubviews()
        layerRef?.setFrame(bounds)
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun VideoPlayer(url: String, playing: Boolean, onReady: (Long) -> Unit, modifier: Modifier, seekMs: Long, onProgress: (Long) -> Unit) {
    val player = remember(url) { AVPlayer(uRL = NSURL.URLWithString(url)!!) }
    DisposableEffect(player) { onDispose { player.pause() } }
    val playerLayer = remember(player) { AVPlayerLayer.playerLayerWithPlayer(player).also { it.videoGravity = AVLayerVideoGravityResizeAspectFill } }
    var shown by remember(player) { mutableStateOf(false) }
    LaunchedEffect(player) {
        while (player.currentItem?.status != AVPlayerItemStatusReadyToPlay) delay(100)
        player.play()
        while (!playerLayer.readyForDisplay) delay(50)
        shown = true
        val secs = player.currentItem?.duration?.let { CMTimeGetSeconds(it) } ?: 0.0
        onReady(if (secs.isNaN() || secs < 0) 0L else (secs * 1000).toLong())
    }
    LaunchedEffect(seekMs) { if (seekMs >= 0) player.seekToTime(platform.CoreMedia.CMTimeMake(seekMs, 1000)) }
    LaunchedEffect(player) { while (true) { onProgress((CMTimeGetSeconds(player.currentTime()) * 1000).toLong().coerceAtLeast(0)); delay(200) } }
    LaunchedEffect(playing) { if (playing) player.play() else player.pause() }
    UIKitView(
        factory = {
            PlayerHost().apply {
                backgroundColor = UIColor.clearColor
                layer.addSublayer(playerLayer)
                layerRef = playerLayer
            }
        },
        update = { it.alpha = if (shown) 1.0 else 0.0 },
        modifier = modifier,
    )
}
