package com.mariomanhique.drip

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import com.mariomanhique.drip.ui.PickedMedia
import java.io.File
import java.nio.ByteBuffer

/** Lossless clip of [startMs, endMs) by remuxing; the cut snaps to the preceding keyframe. */
object VideoTrimmer {
    /** Trim + re-encode to 720p H.264 for clips too big to upload as-is. Must be called on the main thread. */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun transcode(context: android.content.Context, dir: File, source: String, startMs: Long, endMs: Long, crop: com.mariomanhique.drip.ui.VideoCrop?, mute: Boolean, onDone: (PickedMedia?) -> Unit) {
        val out = File(dir, "story_${System.currentTimeMillis()}.mp4")
        val item = androidx.media3.common.MediaItem.Builder()
            .setUri(source)
            .setClippingConfiguration(
                androidx.media3.common.MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs).setEndPositionMs(endMs).build(),
            ).build()
        val videoEffects = buildList<androidx.media3.common.Effect> {
            if (crop != null) add(androidx.media3.effect.Crop(crop.l * 2 - 1, crop.r * 2 - 1, 1 - crop.b * 2, 1 - crop.t * 2))
            add(androidx.media3.effect.Presentation.createForHeight(720))
        }
        val edited = androidx.media3.transformer.EditedMediaItem.Builder(item)
            .setRemoveAudio(mute)
            .setEffects(androidx.media3.transformer.Effects(emptyList(), videoEffects))
            .build()
        val transformer = androidx.media3.transformer.Transformer.Builder(context)
            .setVideoMimeType(androidx.media3.common.MimeTypes.VIDEO_H264)
            .addListener(object : androidx.media3.transformer.Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, result: androidx.media3.transformer.ExportResult) {
                    Thread { val m = describe(dir, out); android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(m) } }.start()
                }
                override fun onError(composition: androidx.media3.transformer.Composition, result: androidx.media3.transformer.ExportResult, exception: androidx.media3.transformer.ExportException) = onDone(null)
            }).build()
        transformer.start(edited, out.absolutePath)
    }

    private fun describe(dir: File, out: File): PickedMedia? = runCatching {
        var thumb: String? = null
        var duration = 0L
        MediaMetadataRetriever().use { r ->
            r.setDataSource(out.absolutePath)
            duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            r.getFrameAtTime(0)?.let { bmp ->
                val tf = File(dir, "story_${System.currentTimeMillis()}_t.jpg")
                tf.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                thumb = Uri.fromFile(tf).toString()
            }
        }
        PickedMedia(Uri.fromFile(out).toString(), true, duration, out.length(), thumb)
    }.getOrNull()

    fun frames(dir: File, source: String, durationMs: Long, count: Int): List<String> = runCatching {
        val stamp = System.currentTimeMillis()
        MediaMetadataRetriever().use { r ->
            r.setDataSource(File(Uri.parse(source).path!!).absolutePath)
            (0 until count).mapNotNull { i ->
                val us = durationMs * 1000 * i / count
                r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { bmp ->
                    val small = Bitmap.createScaledBitmap(bmp, 90, (90f * bmp.height / bmp.width).toInt().coerceAtLeast(1), true)
                    val f = File(dir, "trim_${stamp}_$i.jpg")
                    f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 70, it) }
                    Uri.fromFile(f).toString()
                }
            }
        }
    }.getOrDefault(emptyList())

    fun trim(dir: File, source: String, startMs: Long, endMs: Long, mute: Boolean = false): PickedMedia? = runCatching {
        val src = File(Uri.parse(source).path!!)
        val out = File(dir, "story_${System.currentTimeMillis()}.mp4")
        val extractor = MediaExtractor().apply { setDataSource(src.absolutePath) }
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val map = HashMap<Int, Int>()
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || (!mute && mime.startsWith("audio/"))) {
                    map[i] = muxer.addTrack(format)
                    extractor.selectTrack(i)
                }
            }
            MediaMetadataRetriever().use { r ->
                r.setDataSource(src.absolutePath)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()?.let { muxer.setOrientationHint(it) }
            }
            muxer.start()
            extractor.seekTo(startMs * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var base = -1L
            while (true) {
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                val t = extractor.sampleTime
                if (t > endMs * 1000) break
                if (base < 0) base = t
                info.offset = 0
                info.presentationTimeUs = t - base
                info.flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                map[extractor.sampleTrackIndex]?.let { muxer.writeSampleData(it, buffer, info) }
                extractor.advance()
            }
            muxer.stop()
        } finally {
            runCatching { muxer.release() }
            extractor.release()
        }
        var thumb: String? = null
        var duration = 0L
        MediaMetadataRetriever().use { r ->
            r.setDataSource(out.absolutePath)
            duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            r.getFrameAtTime(0)?.let { bmp ->
                val tf = File(dir, "story_${System.currentTimeMillis()}_t.jpg")
                tf.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                thumb = Uri.fromFile(tf).toString()
            }
        }
        PickedMedia(Uri.fromFile(out).toString(), true, duration, out.length(), thumb)
    }.getOrNull()
}

private inline fun <T> MediaMetadataRetriever.use(block: (MediaMetadataRetriever) -> T): T =
    try { block(this) } finally { release() }
