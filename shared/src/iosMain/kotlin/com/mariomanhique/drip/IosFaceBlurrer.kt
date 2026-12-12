package com.mariomanhique.drip

import com.mariomanhique.drip.ui.BlurResult
import com.mariomanhique.drip.ui.FaceBlurrer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGContextClip
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGContextAddEllipseInRect
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.kCGInterpolationNone
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIGraphicsGetCurrentContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.Vision.VNDetectFaceRectanglesRequest
import platform.Vision.VNFaceObservation
import platform.Vision.VNImageRequestHandler
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalForeignApi::class)
object IosFaceBlurrer : FaceBlurrer {
    override suspend fun crop(uri: String, left: Float, top: Float, right: Float, bottom: Float): String? = withContext(Dispatchers.Default) {
        val path = NSURL.URLWithString(uri)?.path ?: return@withContext null
        val source = UIImage.imageWithContentsOfFile(path) ?: return@withContext null
        val (sw, sh) = source.size.useContents { width to height }
        val k = min(1.0, 3000.0 / max(sw, sh))
        val w = sw * k
        val h = sh * k
        val cw = (right - left) * w
        val ch = (bottom - top) * h
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0 }
        // Drawing offset by the crop origin also bakes in the EXIF orientation.
        val out = UIGraphicsImageRenderer(CGSizeMake(cw, ch), format).imageWithActions {
            source.drawInRect(CGRectMake(-left * w, -top * h, w, h))
        }
        val data = UIImageJPEGRepresentation(out, 0.92) ?: return@withContext null
        val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return@withContext null
        val file = "$dir/outfit_crop_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.jpg"
        if (data.writeToFile(file, true)) NSURL.fileURLWithPath(file).absoluteString else null
    }

    override suspend fun blur(uri: String): BlurResult? = withContext(Dispatchers.Default) {
        val path = NSURL.URLWithString(uri)?.path ?: return@withContext null
        val source = UIImage.imageWithContentsOfFile(path) ?: return@withContext null
        val (sw, sh) = source.size.useContents { width to height }
        // Scale 1 and a 2048px cap keep the bitmaps small; the default 3x scale exhausts memory on full-size photos.
        val k = min(1.0, 2048.0 / max(sw, sh))
        val w = sw * k
        val h = sh * k
        val size = CGSizeMake(w, h)
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0 }

        // Redraw so the pixels are upright, which is what Vision and the overlay below both assume.
        val upright = UIGraphicsImageRenderer(size, format).imageWithActions { source.drawInRect(CGRectMake(0.0, 0.0, w, h)) }
        val cg = upright.CGImage ?: return@withContext null
        val request = VNDetectFaceRectanglesRequest()
        if (!VNImageRequestHandler(cg, mapOf<Any?, Any?>()).performRequests(listOf(request), null)) return@withContext null
        val faces = request.results?.filterIsInstance<VNFaceObservation>().orEmpty()
        if (faces.isEmpty()) return@withContext BlurResult(uri, 0)

        val block = max(8.0, min(w, h) / 40.0)
        val out = UIGraphicsImageRenderer(size, format).imageWithActions { _ ->
            upright.drawInRect(CGRectMake(0.0, 0.0, w, h))
            val ctx = UIGraphicsGetCurrentContext() ?: return@imageWithActions
            faces.forEach { f ->
                val r = f.boundingBox.useContents { listOf(origin.x, origin.y, this.size.width, this.size.height) }
                val (bx, by, bw, bh) = r
                val fw = bw * w
                val fh = bh * h
                val x = max(0.0, bx * w - fw * 0.25)
                val y = max(0.0, (1 - by - bh) * h - fh * 0.25)
                val rw = min(w - x, fw * 1.5)
                val rh = min(h - y, fh * 1.5)
                if (rw < 2 || rh < 2) return@forEach
                val smallSize = CGSizeMake(max(1.0, rw / block), max(1.0, rh / block))
                val small = UIGraphicsImageRenderer(smallSize, format).imageWithActions {
                    upright.drawInRect(CGRectMake(-x / block, -y / block, w / block, h / block))
                }
                platform.CoreGraphics.CGContextSaveGState(ctx)
                CGContextAddEllipseInRect(ctx, CGRectMake(x, y, rw, rh))
                CGContextClip(ctx)
                CGContextSetInterpolationQuality(ctx, kCGInterpolationNone)
                small.drawInRect(CGRectMake(x, y, rw, rh))
                platform.CoreGraphics.CGContextRestoreGState(ctx)
            }
        }
        val data = UIImageJPEGRepresentation(out, 0.9) ?: return@withContext null
        val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return@withContext null
        val file = "$dir/outfit_blur_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.jpg"
        if (data.writeToFile(file, true)) BlurResult(NSURL.fileURLWithPath(file).absoluteString!!, faces.size) else null
    }
}
