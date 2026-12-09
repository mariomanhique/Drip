package com.mariomanhique.drip

import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.SystemClock
import com.mariomanhique.drip.ui.VoiceTools
import java.io.File

class AndroidVoiceTools(
    private val context: Context,
    private val requestMic: ((Boolean) -> Unit) -> Unit,
) : VoiceTools {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var player: MediaPlayer? = null
    private var playEnded: (() -> Unit)? = null

    override fun startRecording(onStarted: (Boolean) -> Unit) {
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            onStarted(begin())
        } else {
            requestMic { granted -> onStarted(granted && begin()) }
        }
    }

    private fun begin(): Boolean {
        stopPlayback()
        val f = File(context.filesDir, "voice_${System.currentTimeMillis()}.m4a")
        return runCatching {
            @Suppress("DEPRECATION")
            val r = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = f
            startedAt = SystemClock.elapsedRealtime()
            true
        }.getOrElse { recorder?.release(); recorder = null; false }
    }

    override fun stopRecording(keep: Boolean, onDone: (String?, Long) -> Unit) {
        val r = recorder ?: return onDone(null, 0)
        val f = file
        val ms = SystemClock.elapsedRealtime() - startedAt
        recorder = null
        file = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        if (!keep || !ok || f == null || ms < 600) { f?.delete(); onDone(null, 0); return }
        onDone(Uri.fromFile(f).toString(), ms)
    }

    override fun play(url: String, onEnded: () -> Unit) {
        stopPlayback()
        playEnded = onEnded
        val p = MediaPlayer()
        player = p
        runCatching {
            p.setDataSource(url)
            p.setOnPreparedListener { it.start() }
            p.setOnCompletionListener { stopPlayback() }
            p.setOnErrorListener { _, _, _ -> stopPlayback(); true }
            p.prepareAsync()
        }.onFailure { stopPlayback() }
    }

    override fun stopPlayback() {
        val p = player
        val cb = playEnded
        player = null
        playEnded = null
        p?.runCatching { release() }
        cb?.invoke()
    }
}
