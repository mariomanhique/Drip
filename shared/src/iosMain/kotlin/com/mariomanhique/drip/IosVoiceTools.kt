package com.mariomanhique.drip

import com.mariomanhique.drip.ui.VoiceTools
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionRecordPermissionDenied
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFAudio.AVAudioSessionRecordPermissionUndetermined
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@OptIn(ExperimentalForeignApi::class)
class IosVoiceTools : VoiceTools {
    private var recorder: AVAudioRecorder? = null
    private var recordingUrl: NSURL? = null
    private var startedAt = 0.0
    private var player: AVPlayer? = null
    private var playEnded: (() -> Unit)? = null
    private var observer: NSObjectProtocol? = null

    override fun startRecording(onStarted: (Boolean) -> Unit) {
        val session = AVAudioSession.sharedInstance()
        when (session.recordPermission) {
            AVAudioSessionRecordPermissionGranted -> onStarted(begin())
            AVAudioSessionRecordPermissionDenied -> onStarted(false)
            AVAudioSessionRecordPermissionUndetermined -> session.requestRecordPermission { granted ->
                dispatch_async(dispatch_get_main_queue()) { onStarted(granted && begin()) }
            }
            else -> onStarted(false)
        }
    }

    private fun begin(): Boolean {
        stopPlayback()
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayAndRecord, error = null)
        session.setActive(true, error = null)
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + "voice_${NSDate().timeIntervalSince1970.toLong()}.m4a")
        val settings: Map<Any?, *> = mapOf(
            "AVFormatIDKey" to NSNumber(unsignedInt = kAudioFormatMPEG4AAC),
            "AVSampleRateKey" to NSNumber(double = 44100.0),
            "AVNumberOfChannelsKey" to NSNumber(int = 1),
            "AVEncoderBitRateKey" to NSNumber(int = 64000),
        )
        val r = AVAudioRecorder(uRL = url, settings = settings, error = null)
        if (!r.prepareToRecord() || !r.record()) return false
        recorder = r
        recordingUrl = url
        startedAt = NSDate().timeIntervalSince1970
        return true
    }

    override fun stopRecording(keep: Boolean, onDone: (String?, Long) -> Unit) {
        val r = recorder ?: return onDone(null, 0)
        val url = recordingUrl
        val ms = ((NSDate().timeIntervalSince1970 - startedAt) * 1000).toLong()
        r.stop()
        recorder = null
        recordingUrl = null
        AVAudioSession.sharedInstance().setActive(false, error = null)
        if (!keep || url == null || ms < 600) { onDone(null, 0); return }
        onDone(url.absoluteString, ms)
    }

    override fun play(url: String, onEnded: () -> Unit) {
        stopPlayback()
        val nsUrl = NSURL.URLWithString(url) ?: return onEnded()
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, error = null)
        session.setActive(true, error = null)
        val p = AVPlayer(uRL = nsUrl)
        player = p
        playEnded = onEnded
        observer = NSNotificationCenter.defaultCenter.addObserverForName(
            AVPlayerItemDidPlayToEndTimeNotification, p.currentItem, null,
        ) { _ -> stopPlayback() }
        p.play()
    }

    override fun stopPlayback() {
        val cb = playEnded
        player?.pause()
        player = null
        playEnded = null
        observer?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observer = null
        cb?.invoke()
    }
}
