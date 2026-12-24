package com.mariomanhique.drip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions
import com.mariomanhique.drip.domain.AvatarScan
import com.mariomanhique.drip.domain.AvatarSignals
import com.mariomanhique.drip.domain.HeadBox
import com.mariomanhique.drip.domain.evaluateAvatar
import com.mariomanhique.drip.ui.AvatarChecker
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** On-device checks for try-on avatar photos: ML Kit face detection (count, yaw) and pose (feet in frame, size). */
class AndroidAvatarChecker(private val context: Context) : AvatarChecker {
    private val faces by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setMinFaceSize(0.02f)
                .build(),
        )
    }
    private val pose by lazy {
        PoseDetection.getClient(
            AccuratePoseDetectorOptions.Builder().setDetectorMode(AccuratePoseDetectorOptions.SINGLE_IMAGE_MODE).build(),
        )
    }

    override suspend fun check(uri: String): AvatarScan? = withContext(Dispatchers.Default) {
        runCatching {
            val bmp = loadUpright(Uri.parse(uri)) ?: return@runCatching null
            val w = bmp.width.toFloat()
            val h = bmp.height.toFloat()
            val image = InputImage.fromBitmap(bmp, 0)

            val all = faces.process(image).await()
            val main = all.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            // Ignore tiny faces far in the background (posters, people far away).
            val people = all.count { main != null && it.boundingBox.width() >= main.boundingBox.width() * 0.35f }
            val box = main?.boundingBox?.let { HeadBox(it.left / w, it.top / h, it.right / w, it.bottom / h) }

            val p = pose.process(image).await()
            val confident = p.allPoseLandmarks.count { it.inFrameLikelihood > 0.5f }
            val ankles = listOf(PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE)
                .mapNotNull { p.getPoseLandmark(it) }
                .filter { it.inFrameLikelihood > 0.6f && it.position.y in 0f..h }
            val nose = p.getPoseLandmark(PoseLandmark.NOSE)?.takeIf { it.inFrameLikelihood > 0.5f }
            val span = if (ankles.isNotEmpty() && nose != null) (ankles.maxOf { it.position.y } - nose.position.y) / h else null

            evaluateAvatar(
                AvatarSignals(
                    faceCount = people,
                    face = box,
                    faceYaw = main?.headEulerAngleY,
                    bodyCount = if (confident >= 8) 1 else 0,
                    feetVisible = ankles.isNotEmpty(),
                    bodySpan = span,
                    luma = luma(bmp),
                ),
            )
        }.getOrNull()
    }

    /** Average brightness 0..1 from a 32x32 thumbnail. */
    private fun luma(bmp: Bitmap): Float {
        val small = Bitmap.createScaledBitmap(bmp, 32, 32, true)
        var sum = 0f
        for (y in 0 until 32) for (x in 0 until 32) {
            val c = small.getPixel(x, y)
            sum += (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
        }
        return sum / (32 * 32)
    }

    private fun loadUpright(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts = BitmapFactory.Options().apply { inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / 1280) }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val rotation = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        return if (rotation == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
    }
}

