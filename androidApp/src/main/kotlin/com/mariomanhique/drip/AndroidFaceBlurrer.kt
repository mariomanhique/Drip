package com.mariomanhique.drip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.mariomanhique.drip.ui.BlurResult
import com.mariomanhique.drip.ui.FaceBlurrer
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AndroidFaceBlurrer(private val context: Context) : FaceBlurrer {
    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setMinFaceSize(0.05f)
                .build(),
        )
    }

    override suspend fun blur(uri: String): BlurResult? = withContext(Dispatchers.Default) {
        runCatching {
            val source = loadUpright(Uri.parse(uri)) ?: return@runCatching null
            val faces = detector.process(InputImage.fromBitmap(source, 0)).await()
            if (faces.isEmpty()) return@runCatching BlurResult(uri, 0)
            val out = source.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            faces.forEach { face -> pixelate(source, canvas, face.boundingBox) }
            val file = File(context.filesDir, "outfit_blur_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            BlurResult(Uri.fromFile(file).toString(), faces.size)
        }.getOrNull()
    }

    override suspend fun crop(uri: String, left: Float, top: Float, right: Float, bottom: Float): String? = withContext(Dispatchers.Default) {
        runCatching {
            val src = loadUpright(Uri.parse(uri)) ?: return@runCatching null
            val x = (left * src.width).toInt().coerceIn(0, src.width - 1)
            val y = (top * src.height).toInt().coerceIn(0, src.height - 1)
            val w = ((right - left) * src.width).toInt().coerceIn(1, src.width - x)
            val h = ((bottom - top) * src.height).toInt().coerceIn(1, src.height - y)
            val out = Bitmap.createBitmap(src, x, y, w, h)
            val file = File(context.filesDir, "outfit_crop_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    override suspend fun annotate(uri: String, strokes: List<com.mariomanhique.drip.ui.AnnoStroke>, texts: List<com.mariomanhique.drip.ui.AnnoText>): String? = withContext(Dispatchers.Default) {
        runCatching {
            val src = loadUpright(Uri.parse(uri)) ?: return@runCatching null
            val out = src.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            val w = out.width.toFloat()
            val h = out.height.toFloat()
            strokes.forEach { s ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = s.color; style = android.graphics.Paint.Style.STROKE; strokeWidth = s.width * h
                    strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
                }
                val path = Path()
                s.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.first * w, p.second * h) else path.lineTo(p.first * w, p.second * h) }
                if (s.points.size == 1) path.lineTo(s.points[0].first * w + 0.1f, s.points[0].second * h)
                canvas.drawPath(path, paint)
            }
            texts.forEach { t ->
                val img = t.image
                if (img != null) {
                    val sticker = runCatching {
                        if (img.startsWith("http")) java.net.URL(img).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }
                        else context.contentResolver.openInputStream(Uri.parse(img))?.use { android.graphics.BitmapFactory.decodeStream(it) }
                    }.getOrNull() ?: return@forEach
                    val boxH = t.size * h
                    val k = boxH / max(sticker.width, sticker.height)
                    val sw = sticker.width * k
                    val sh = sticker.height * k
                    canvas.drawBitmap(sticker, null, RectF(t.x * w - sw / 2, t.y * h - sh / 2, t.x * w + sw / 2, t.y * h + sh / 2), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                    return@forEach
                }
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = t.color; textSize = t.size * h; textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setShadowLayer(t.size * h * 0.08f, 0f, 0f, 0xCC000000.toInt())
                }
                val y = t.y * h - (paint.ascent() + paint.descent()) / 2
                canvas.drawText(t.text, t.x * w, y, paint)
            }
            val file = File(context.filesDir, "outfit_edit_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    private fun pixelate(source: Bitmap, canvas: Canvas, box: android.graphics.Rect) {
        val padX = box.width() * 0.25f
        val padY = box.height() * 0.25f
        val area = RectF(box.left - padX, box.top - padY, box.right + padX, box.bottom + padY)
        area.intersect(0f, 0f, source.width.toFloat(), source.height.toFloat())
        val w = area.width().toInt()
        val h = area.height().toInt()
        if (w < 2 || h < 2) return
        val crop = Bitmap.createBitmap(source, area.left.toInt(), area.top.toInt(), w, h)
        val block = max(8, min(w, h) / 10)
        val small = Bitmap.createScaledBitmap(crop, max(1, w / block), max(1, h / block), true)
        val pixelated = Bitmap.createScaledBitmap(small, w, h, false)
        canvas.save()
        canvas.clipPath(Path().apply { addOval(area, Path.Direction.CW) })
        canvas.drawBitmap(pixelated, area.left, area.top, null)
        canvas.restore()
    }

    private fun loadUpright(uri: Uri): Bitmap? {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions(uri)) } ?: return null
        val degrees = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (degrees == 0f) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }

    /** Caps the longest side at about 2048px so large photos don't exhaust memory. */
    private fun decodeOptions(uri: Uri): BitmapFactory.Options {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        return BitmapFactory.Options().apply { inSampleSize = sample }
    }
}
