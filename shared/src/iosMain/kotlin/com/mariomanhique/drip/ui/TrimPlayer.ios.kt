package com.mariomanhique.drip.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.muted
import platform.AVFoundation.setMuted
import platform.AVFoundation.play
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL
import platform.UIKit.UIColor

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun TrimPlayer(url: String, startMs: Long, endMs: Long, playing: Boolean, modifier: Modifier, muted: Boolean, seekToMs: Long, seekNonce: Int, onTap: (() -> Unit)?, onPosition: (Long) -> Unit) {
    val player = remember(url) { AVPlayer(uRL = NSURL.URLWithString(url)!!) }
    LaunchedEffect(muted) { player.muted = muted }
    DisposableEffect(player) { onDispose { player.pause() } }
    val tapState = androidx.compose.runtime.rememberUpdatedState(onTap)
    val layer = remember(player) { AVPlayerLayer.playerLayerWithPlayer(player).also { it.videoGravity = AVLayerVideoGravityResizeAspectFill } }
    fun seek(ms: Long) = player.seekToTime(CMTimeMake(ms, 1000))
    fun position(): Long = (CMTimeGetSeconds(player.currentTime()) * 1000).toLong()
    LaunchedEffect(seekNonce) { if (seekNonce > 0) seek(seekToMs.coerceIn(startMs, endMs)) }
    LaunchedEffect(player) { while (true) { onPosition(position()); delay(50) } }
    LaunchedEffect(startMs) { seek(startMs) }
    val firstEnd = remember(player) { booleanArrayOf(true) }
    LaunchedEffect(endMs) { if (firstEnd[0]) firstEnd[0] = false else seek((endMs - 400).coerceAtLeast(startMs)) }
    LaunchedEffect(playing, startMs, endMs) {
        if (playing) {
            if (position() !in startMs until (endMs - 500).coerceAtLeast(startMs + 1)) seek(startMs)
            player.play()
            while (true) {
                val p = position()
                if (p >= endMs || p < startMs - 200) seek(startMs)
                delay(50)
            }
        } else player.pause()
    }
    UIKitView(
        factory = {
            PlayerHost().apply {
                backgroundColor = UIColor.clearColor
                this.layer.addSublayer(layer)
                if (onTap != null) {
                    val target = TapTarget { tapState.value?.invoke() }
                    tapTarget = target
                    userInteractionEnabled = true
                    addGestureRecognizer(platform.UIKit.UITapGestureRecognizer(target = target, action = platform.Foundation.NSSelectorFromString("tapped")))
                }
                layerRef = layer
            }
        },
        modifier = modifier,
    )
}

internal class TapTarget(private val f: () -> Unit) : platform.darwin.NSObject() {
    @kotlinx.cinterop.ObjCAction
    fun tapped() = f()
}
