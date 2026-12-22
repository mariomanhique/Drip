package com.mariomanhique.drip

import com.mariomanhique.drip.ui.PhotoPicker
import com.mariomanhique.drip.ui.PickedMedia
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVAssetExportPresetHighestQuality
import platform.AVFoundation.AVAssetTrack
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMutableAudioMix
import platform.AVFoundation.AVMutableAudioMixInputParameters
import platform.AVFoundation.audioMix
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMutableVideoComposition
import platform.AVFoundation.AVMutableVideoCompositionInstruction
import platform.AVFoundation.AVMutableVideoCompositionLayerInstruction
import platform.AVFoundation.tracksWithMediaType
import platform.AVFoundation.videoComposition
import platform.AVFoundation.preferredTransform
import platform.AVFoundation.naturalSize
import platform.CoreGraphics.CGAffineTransformConcat
import platform.CoreGraphics.CGAffineTransformMakeTranslation
import platform.CoreGraphics.CGRectApplyAffineTransform
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAssetExportSession
import platform.AVFoundation.AVAssetExportPresetPassthrough
import platform.AVFoundation.AVAssetExportPreset1280x720
import platform.AVFoundation.AVAssetExportSessionStatusCompleted
import platform.AVFoundation.AVFileTypeMPEG4
import platform.AVFoundation.AVFileTypeQuickTimeMovie
import platform.CoreMedia.CMTimeRangeMake
import platform.AVFoundation.setTimeRange
import platform.AVFoundation.timeRange
import platform.AVFoundation.AVAssetImageGenerator
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.Photos.PHPhotoLibrary
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.Foundation.NSTemporaryDirectory
import platform.darwin.dispatch_get_main_queue

private class PickerDelegate(val video: Boolean, val onPicked: (String?) -> Unit, val onMedia: ((PickedMedia?) -> Unit)? = null) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult
        if (result == null) {
            onPicked(null)
            return
        }
        if (result.itemProvider.hasItemConformingToTypeIdentifier("public.movie")) {
            result.itemProvider.loadFileRepresentationForTypeIdentifier("public.movie") { tmp, _ ->
                val media = tmp?.let { copyVideo(it) }
                dispatch_async(dispatch_get_main_queue()) { onMedia?.invoke(media) }
            }
            return
        }
        result.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val path = data?.let { UIImage.imageWithData(it) }?.let { save(it) }
            dispatch_async(dispatch_get_main_queue()) {
                if (onMedia != null) onMedia.invoke(path?.let { PickedMedia(it, false) }) else onPicked(path)
            }
        }
    }

    // The provider's temp file is deleted when this callback returns, so copy it first.
    @OptIn(ExperimentalForeignApi::class)
    private fun copyVideo(src: NSURL): PickedMedia? {
        val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return null
        val ext = src.pathExtension?.lowercase()?.takeIf { it == "mp4" || it == "mov" } ?: "mov"
        val path = "$dir/story_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.$ext"
        val dest = NSURL.fileURLWithPath(path)
        if (!NSFileManager.defaultManager.copyItemAtURL(src, dest, null)) return null
        val seconds = CMTimeGetSeconds(AVURLAsset.URLAssetWithURL(dest, null).duration)
        val size = (NSFileManager.defaultManager.attributesOfItemAtPath(path, null)?.get(NSFileSize) as? Number)?.toLong() ?: 0L
        val gen = AVAssetImageGenerator(AVURLAsset.URLAssetWithURL(dest, null)).apply { appliesPreferredTrackTransform = true }
        val cg = gen.copyCGImageAtTime(CMTimeMake(0, 600), null, null)
        val thumb = cg?.let { save(UIImage.imageWithCGImage(it)) }
        return PickedMedia(dest.absoluteString ?: return null, true, (seconds * 1000).toLong(), size, thumb)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun save(image: UIImage): String? {
        val data = jpegUnderLimit(image) ?: return null
        val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return null
        val path = "$dir/outfit_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.jpg"
        return if (data.writeToFile(path, true)) NSURL.fileURLWithPath(path).absoluteString else null
    }
}

private class CameraDelegate(val onDone: (String?) -> Unit) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        picker.dismissViewControllerAnimated(true, null)
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        val path = image?.let { img ->
            val data = jpegUnderLimit(img) ?: return@let null
            val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return@let null
            val p = "$dir/outfit_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.jpg"
            if (data.writeToFile(p, true)) NSURL.fileURLWithPath(p).absoluteString else null
        }
        activeCamera = null
        onDone(path)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, null)
        activeCamera = null
        onDone(null)
    }
}

private var activeCamera: CameraDelegate? = null

// The delegate is only weakly held by the picker, so keep a reference alive.
private var activeDelegate: PickerDelegate? = null

object IosPhotoPicker : PhotoPicker {
    override fun pick(onPicked: (String?) -> Unit) = present(false, { onPicked(it) }, null)

    override fun pickMedia(onPicked: (PickedMedia?) -> Unit) = present(true, {}, onPicked)

    override fun capture(onPicked: (String?) -> Unit) {
        if (!UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)) return onPicked(null)
        val picker = UIImagePickerController().apply { sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera }
        val delegate = CameraDelegate(onPicked)
        activeCamera = delegate
        picker.delegate = delegate
        var vc: UIViewController? = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (vc?.presentedViewController != null) vc = vc.presentedViewController
        vc?.presentViewController(picker, true, null)
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun videoFrames(media: PickedMedia, count: Int, onDone: (List<String>) -> Unit) {
        val src = NSURL.URLWithString(media.uri) ?: return onDone(emptyList())
        val dir = NSTemporaryDirectory()
        val stamp = (NSDate().timeIntervalSince1970 * 1000).toLong()
        dispatch_async(dispatch_get_global_queue(0, 0u)) {
            val gen = AVAssetImageGenerator(AVURLAsset.URLAssetWithURL(src, null)).apply {
                appliesPreferredTrackTransform = true
                maximumSize = platform.CoreGraphics.CGSizeMake(180.0, 180.0)
            }
            val out = (0 until count).mapNotNull { i ->
                gen.copyCGImageAtTime(CMTimeMake(media.durationMs * i / count, 1000), null, null)?.let { cg ->
                    val data = UIImageJPEGRepresentation(UIImage.imageWithCGImage(cg), 0.7)
                    val p = "$dir/trim_${stamp}_$i.jpg"
                    if (data?.writeToFile(p, true) == true) NSURL.fileURLWithPath(p).absoluteString else null
                }
            }
            dispatch_async(dispatch_get_main_queue()) { onDone(out) }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun trimVideo(media: PickedMedia, startMs: Long, endMs: Long, crop: com.mariomanhique.drip.ui.VideoCrop?, mute: Boolean, onDone: (PickedMedia?) -> Unit) {
        val src = NSURL.URLWithString(media.uri)
        val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String)
        if (src == null || dir == null) return onDone(null)
        val mov = src.pathExtension?.lowercase() != "mp4"
        val path = "$dir/story_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.${if (mov) "mov" else "mp4"}"
        val dest = NSURL.fileURLWithPath(path)
        val estimated = media.sizeBytes * (endMs - startMs) / media.durationMs.coerceAtLeast(1L)
        val preset = when {
            estimated > 35L * 1024 * 1024 -> AVAssetExportPreset1280x720
            crop != null || mute -> AVAssetExportPresetHighestQuality
            else -> AVAssetExportPresetPassthrough
        }
        val srcAsset = AVURLAsset.URLAssetWithURL(src, null)
        val session = AVAssetExportSession.exportSessionWithAsset(srcAsset, preset)
        if (session == null) return onDone(null)
        if (crop != null) cropComposition(srcAsset, crop)?.let { session.videoComposition = it }
        if (mute) {
            val params = srcAsset.tracksWithMediaType(AVMediaTypeAudio).mapNotNull { it as? AVAssetTrack }.map {
                AVMutableAudioMixInputParameters.audioMixInputParametersWithTrack(it).apply { setVolume(0f, atTime = CMTimeMake(0, 600)) }
            }
            session.audioMix = AVMutableAudioMix().apply { setInputParameters(params) }
        }
        session.outputURL = dest
        session.outputFileType = if (mov) AVFileTypeQuickTimeMovie else AVFileTypeMPEG4
        session.timeRange = CMTimeRangeMake(CMTimeMake(startMs, 1000), CMTimeMake(endMs - startMs, 1000))
        session.exportAsynchronouslyWithCompletionHandler {
            val result = if (session.status == AVAssetExportSessionStatusCompleted) {
                val asset = AVURLAsset.URLAssetWithURL(dest, null)
                val seconds = CMTimeGetSeconds(asset.duration)
                val size = (NSFileManager.defaultManager.attributesOfItemAtPath(path, null)?.get(NSFileSize) as? Number)?.toLong() ?: 0L
                val gen = AVAssetImageGenerator(asset).apply { appliesPreferredTrackTransform = true }
                val thumb = gen.copyCGImageAtTime(CMTimeMake(0, 600), null, null)?.let { cg ->
                    val data = UIImageJPEGRepresentation(UIImage.imageWithCGImage(cg), 0.85)
                    val tp = "$dir/story_${(NSDate().timeIntervalSince1970 * 1000).toLong()}_t.jpg"
                    if (data?.writeToFile(tp, true) == true) NSURL.fileURLWithPath(tp).absoluteString else null
                }
                PickedMedia(dest.absoluteString ?: path, true, (seconds * 1000).toLong(), size, thumb)
            } else null
            dispatch_async(dispatch_get_main_queue()) { onDone(result) }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun cropComposition(asset: AVURLAsset, crop: com.mariomanhique.drip.ui.VideoCrop): AVMutableVideoComposition? {
        val track = asset.tracksWithMediaType(AVMediaTypeVideo).firstOrNull() as? AVAssetTrack ?: return null
        val pt = track.preferredTransform
        val shown = CGRectApplyAffineTransform(CGRectMake(0.0, 0.0, track.naturalSize.useContents { width }, track.naturalSize.useContents { height }), pt)
        val w = shown.useContents { kotlin.math.abs(size.width) }
        val h = shown.useContents { kotlin.math.abs(size.height) }
        val cw = (((crop.r - crop.l) * w).toInt() / 2 * 2).coerceAtLeast(2).toDouble()
        val ch = (((crop.b - crop.t) * h).toInt() / 2 * 2).coerceAtLeast(2).toDouble()
        val layer = AVMutableVideoCompositionLayerInstruction.videoCompositionLayerInstructionWithAssetTrack(track)
        layer.setTransform(CGAffineTransformConcat(pt, CGAffineTransformMakeTranslation((-crop.l * w), (-crop.t * h))), atTime = CMTimeMake(0, 600))
        val instruction = AVMutableVideoCompositionInstruction().apply {
            setTimeRange(CMTimeRangeMake(CMTimeMake(0, 600), asset.duration))
            setLayerInstructions(listOf(layer))
        }
        return AVMutableVideoComposition().apply {
            setRenderSize(CGSizeMake(cw, ch))
            setFrameDuration(CMTimeMake(1, 30))
            setInstructions(listOf(instruction))
        }
    }

    private fun present(video: Boolean, onPicked: (String?) -> Unit, onMedia: ((PickedMedia?) -> Unit)?) {
        val config = PHPickerConfiguration(PHPhotoLibrary.sharedPhotoLibrary()).apply {
            filter = if (video) PHPickerFilter.anyFilterMatchingSubfilters(listOf(PHPickerFilter.imagesFilter, PHPickerFilter.videosFilter)) else PHPickerFilter.imagesFilter
            selectionLimit = 1
        }
        val picker = PHPickerViewController(config)
        val delegate = PickerDelegate(video, { activeDelegate = null; onPicked(it) }, onMedia?.let { cb -> { m: PickedMedia? -> activeDelegate = null; cb(m) } })
        activeDelegate = delegate
        picker.delegate = delegate
        var vc: UIViewController? = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (vc?.presentedViewController != null) vc = vc.presentedViewController
        vc?.presentViewController(picker, true, null)
    }
}

/** JPEG at 0.85, re-encoded at lower quality while larger than 5 MB. */
private fun jpegUnderLimit(image: UIImage): platform.Foundation.NSData? {
    var data = UIImageJPEGRepresentation(image, 0.85) ?: return null
    for (q in listOf(0.6, 0.4, 0.25)) {
        if (data.length.toLong() <= 5L * 1024 * 1024) break
        data = UIImageJPEGRepresentation(image, q) ?: break
    }
    return data
}
