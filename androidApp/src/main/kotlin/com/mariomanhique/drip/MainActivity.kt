package com.mariomanhique.drip

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.mariomanhique.drip.di.appModules
import org.koin.android.ext.android.get
import org.koin.core.KoinApplication
import org.koin.dsl.koinConfiguration

class MainActivity : ComponentActivity() {
    private var onPicked: ((String?) -> Unit)? = null

    private var onMedia: ((com.mariomanhique.drip.ui.PickedMedia?) -> Unit)? = null

    private val gallery = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val callback = onPicked
        onPicked = null
        callback?.invoke(uri?.let { copyToAppStorage(it) })
    }

    private val mediaGallery = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val callback = onMedia
        onMedia = null
        callback?.invoke(uri?.let { copyMedia(it) })
    }

    private var onCapture: ((String?) -> Unit)? = null
    private var captureFile: java.io.File? = null

    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val callback = onCapture
        val file = captureFile
        onCapture = null
        captureFile = null
        callback?.invoke(if (ok && file != null) copyToAppStorage(android.net.Uri.fromFile(file)).also { file.delete() } else null)
    }

    private var onMic: ((Boolean) -> Unit)? = null

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val callback = onMic
        onMic = null
        callback?.invoke(granted)
    }

    private fun copyToAppStorage(uri: android.net.Uri): String? = runCatching {
        val file = java.io.File(filesDir, "outfit_${System.currentTimeMillis()}.jpg")
        contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
        if (file.length() > 5L * 1024 * 1024) shrinkImage(file)
        android.net.Uri.fromFile(file).toString()
    }.getOrNull()

    private fun shrinkImage(file: java.io.File) {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2560) sample *= 2
        val bmp = android.graphics.BitmapFactory.decodeFile(
            file.absolutePath,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return
        file.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it) }
        bmp.recycle()
    }

    private fun copyMedia(uri: android.net.Uri): com.mariomanhique.drip.ui.PickedMedia? {
        val isVideo = contentResolver.getType(uri)?.startsWith("video/") == true
        if (!isVideo) return copyToAppStorage(uri)?.let { com.mariomanhique.drip.ui.PickedMedia(it, false) }
        return runCatching {
            val file = java.io.File(filesDir, "story_${System.currentTimeMillis()}.mp4")
            contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            val retriever = android.media.MediaMetadataRetriever()
            var thumb: String? = null
            val duration = try {
                retriever.setDataSource(file.absolutePath)
                retriever.getFrameAtTime(0)?.let { bmp ->
                    val tf = java.io.File(filesDir, "story_${System.currentTimeMillis()}_t.jpg")
                    tf.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }
                    thumb = android.net.Uri.fromFile(tf).toString()
                }
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally { retriever.release() }
            com.mariomanhique.drip.ui.PickedMedia(android.net.Uri.fromFile(file).toString(), true, duration, file.length(), thumb)
        }.getOrNull()
    }

    private fun handlePushIntent(intent: android.content.Intent?) {
        intent?.dataString?.let { com.mariomanhique.drip.presentation.navigation.DeepLink.handleUrl(it) }
        if (intent?.getStringExtra("type") == "MESSAGE") {
            intent.getStringExtra("userId")?.let { get<com.mariomanhique.drip.presentation.navigation.Navigator>().openChatFromPush(it) }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handlePushIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handlePushIntent(intent)
        get<AndroidAuthService>().attach(this)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        setContent {
            App(
                subjectCutter = remember { AndroidSubjectCutter(applicationContext) },
                avatarChecker = remember { AndroidAvatarChecker(applicationContext) },
                faceBlurrer = remember { AndroidFaceBlurrer(applicationContext) },
                sharer = remember { AndroidSharer(applicationContext) },
                voiceTools = remember { AndroidVoiceTools(this@MainActivity) { cb -> onMic = cb; micPermission.launch(android.Manifest.permission.RECORD_AUDIO) } },
                photoPicker = remember {
                    object : com.mariomanhique.drip.ui.PhotoPicker {
                        override fun pick(onPicked: (String?) -> Unit) {
                            this@MainActivity.onPicked = onPicked
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }

                        override fun capture(onPicked: (String?) -> Unit) {
                            val dir = java.io.File(cacheDir, "share").apply { mkdirs() }
                            val file = java.io.File(dir, "capture_${System.currentTimeMillis()}.jpg")
                            val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.share", file)
                            captureFile = file
                            onCapture = onPicked
                            camera.launch(uri)
                        }

                        override fun pickMedia(onPicked: (com.mariomanhique.drip.ui.PickedMedia?) -> Unit) {
                            onMedia = onPicked
                            mediaGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }

                        override fun videoFrames(media: com.mariomanhique.drip.ui.PickedMedia, count: Int, onDone: (List<String>) -> Unit) {
                            Thread {
                                val frames = VideoTrimmer.frames(cacheDir, media.uri, media.durationMs, count)
                                runOnUiThread { onDone(frames) }
                            }.start()
                        }

                        override fun trimVideo(media: com.mariomanhique.drip.ui.PickedMedia, startMs: Long, endMs: Long, crop: com.mariomanhique.drip.ui.VideoCrop?, mute: Boolean, onDone: (com.mariomanhique.drip.ui.PickedMedia?) -> Unit) {
                            val estimated = media.sizeBytes * (endMs - startMs) / media.durationMs.coerceAtLeast(1L)
                            if (crop != null || estimated > 35L * 1024 * 1024) {
                                VideoTrimmer.transcode(this@MainActivity, filesDir, media.uri, startMs, endMs, crop, mute, onDone)
                                return
                            }
                            Thread {
                                val result = VideoTrimmer.trim(filesDir, media.uri, startMs, endMs, mute)
                                runOnUiThread { onDone(result) }
                            }.start()
                        }
                    }
                },
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    org.koin.compose.KoinApplication(configuration = koinConfiguration(declaration = {
        modules(
            org.koin.dsl.module { single<com.mariomanhique.drip.auth.AuthService> { com.mariomanhique.drip.auth.NoAuthService } },
            *appModules.toTypedArray(),
        )
    }), content = { App() })
}