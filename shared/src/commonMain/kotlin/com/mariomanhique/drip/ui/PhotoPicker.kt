package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf

/** Opens the system gallery. [onPicked] gets a local file URI of the stored copy, or null if cancelled. */
interface PhotoPicker {
    fun pick(onPicked: (String?) -> Unit)

    /** Opens the camera and returns a local file URI of the photo taken, or null if cancelled or unavailable. */
    fun capture(onPicked: (String?) -> Unit) = onPicked(null)

    /** Like [pick] but also offers videos. Defaults to photos only. */
    fun pickMedia(onPicked: (PickedMedia?) -> Unit) = pick { onPicked(it?.let { uri -> PickedMedia(uri, false) }) }

    /** Cuts [startMs, endMs) out of a picked video into a new file; null when unsupported or failed. */
    fun trimVideo(media: PickedMedia, startMs: Long, endMs: Long, crop: VideoCrop? = null, mute: Boolean = false, onDone: (PickedMedia?) -> Unit) = onDone(null)

    /** [count] evenly spaced thumbnails across the video, for the trim timeline. */
    fun videoFrames(media: PickedMedia, count: Int, onDone: (List<String>) -> Unit) = onDone(emptyList())
}

data class PickedMedia(val uri: String, val isVideo: Boolean, val durationMs: Long = 0, val sizeBytes: Long = 0, val thumbUri: String? = null)

/** Frame crop as fractions (0..1) of the displayed video. */
data class VideoCrop(val l: Float, val t: Float, val r: Float, val b: Float)

const val MAX_VIDEO_MS = 30_000L
const val MAX_VIDEO_BYTES = 50L * 1024 * 1024

fun PhotoPicker(block: (onPicked: (String?) -> Unit) -> Unit): PhotoPicker = object : PhotoPicker {
    override fun pick(onPicked: (String?) -> Unit) = block(onPicked)
}

val LocalPhotoPicker = compositionLocalOf { PhotoPicker { it(null) } }
