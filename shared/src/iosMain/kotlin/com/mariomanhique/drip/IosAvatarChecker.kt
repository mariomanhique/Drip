package com.mariomanhique.drip

import com.mariomanhique.drip.domain.AvatarScan
import com.mariomanhique.drip.domain.AvatarSignals
import com.mariomanhique.drip.domain.HeadBox
import com.mariomanhique.drip.domain.evaluateAvatar
import com.mariomanhique.drip.ui.AvatarChecker
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSURL
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.Vision.VNDetectFaceRectanglesRequest
import platform.Vision.VNDetectHumanBodyPoseRequest
import platform.Vision.VNFaceObservation
import platform.Vision.VNHumanBodyPoseObservation
import platform.Vision.VNHumanBodyPoseObservationJointNameLeftAnkle
import platform.Vision.VNHumanBodyPoseObservationJointNameNose
import platform.Vision.VNHumanBodyPoseObservationJointNameRightAnkle
import platform.Vision.VNImageRequestHandler
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** On-device checks for try-on avatar photos with Apple Vision: face count and yaw, body pose (feet in frame, size). */
@OptIn(ExperimentalForeignApi::class)
object IosAvatarChecker : AvatarChecker {
    override suspend fun check(uri: String): AvatarScan? = withContext(Dispatchers.Default) {
        runCatching { analyse(uri) }.getOrNull()
    }

    private fun analyse(uri: String): AvatarScan? {
        val path = NSURL.URLWithString(uri)?.path ?: return null
        val source = UIImage.imageWithContentsOfFile(path) ?: return null
        val (sw, sh) = source.size.useContents { width to height }
        val k = min(1.0, 1280.0 / max(sw, sh))
        val w = sw * k
        val h = sh * k
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0 }
        // Redraw upright so Vision coordinates match what the user sees.
        val upright = UIGraphicsImageRenderer(CGSizeMake(w, h), format).imageWithActions { source.drawInRect(CGRectMake(0.0, 0.0, w, h)) }
        val cg = upright.CGImage ?: return null

        val faceReq = VNDetectFaceRectanglesRequest()
        val bodyReq = VNDetectHumanBodyPoseRequest()
        if (!VNImageRequestHandler(cg, mapOf<Any?, Any?>()).performRequests(listOf(faceReq, bodyReq), null)) return null

        // Vision boxes are normalised with a bottom-left origin; flip to top-left.
        val faces = faceReq.results?.filterIsInstance<VNFaceObservation>().orEmpty().map { f ->
            val box = f.boundingBox.useContents { HeadBox(origin.x.toFloat(), (1 - origin.y - size.height).toFloat(), (origin.x + size.width).toFloat(), (1 - origin.y).toFloat()) }
            box to f.yaw?.doubleValue
        }
        val main = faces.maxByOrNull { (b, _) -> (b.right - b.left) * (b.bottom - b.top) }
        val mainW = main?.let { it.first.right - it.first.left } ?: 0f
        val people = faces.count { (b, _) -> (b.right - b.left) >= mainW * 0.35f }

        val bodies = bodyReq.results?.filterIsInstance<VNHumanBodyPoseObservation>().orEmpty()
        val body = bodies.firstOrNull()
        val ankles = listOf(VNHumanBodyPoseObservationJointNameLeftAnkle, VNHumanBodyPoseObservationJointNameRightAnkle)
            .mapNotNull { name -> body?.recognizedPointForJointName(name, null) }
            .filter { it.confidence > 0.3f }
            .map { p -> 1.0 - p.location.useContents { y } }
        val nose = body?.recognizedPointForJointName(VNHumanBodyPoseObservationJointNameNose!!, null)
            ?.takeIf { it.confidence > 0.3f }?.let { 1.0 - it.location.useContents { y } }
        val span = if (ankles.isNotEmpty() && nose != null) (ankles.max() - nose).toFloat() else null

        return evaluateAvatar(
            AvatarSignals(
                faceCount = people,
                face = main?.first,
                faceYaw = main?.second?.let { (it * 180 / PI).toFloat() }?.let { if (abs(it) < 0.01f) 0f else it },
                bodyCount = bodies.size,
                feetVisible = ankles.isNotEmpty(),
                bodySpan = span,
                luma = null,
            ),
        )
    }
}

