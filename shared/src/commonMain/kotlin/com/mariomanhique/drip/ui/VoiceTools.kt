package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf

const val MAX_VOICE_MS = 120_000L

/** Records and plays short voice notes (AAC in .m4a on both platforms). */
interface VoiceTools {
    /** Asks for the microphone if needed, then starts recording. [onStarted] reports whether it began. */
    fun startRecording(onStarted: (Boolean) -> Unit) = onStarted(false)

    /** Ends the recording; [onDone] gets the local file URI and length, or null when cancelled or too short. */
    fun stopRecording(keep: Boolean, onDone: (uri: String?, durationMs: Long) -> Unit) = onDone(null, 0)

    /** Plays [url]; [onEnded] runs when it finishes, is replaced by another play, or is stopped. */
    fun play(url: String, onEnded: () -> Unit) = onEnded()

    fun stopPlayback() = Unit
}

val LocalVoiceTools = compositionLocalOf<VoiceTools> { object : VoiceTools {} }

fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
