package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf

/** [uri] is a local file URI of the image with every detected face blurred; [faces] is how many were found. */
class BlurResult(val uri: String, val faces: Int)

/** Blurs faces on device so the original photo never has to be uploaded. Returns null if the image can't be processed. */
fun interface FaceBlurrer {
    suspend fun blur(uri: String): BlurResult?

    /** Crops to the given fractions (0..1) of the upright image and returns the new local file URI. */
    suspend fun crop(uri: String, left: Float, top: Float, right: Float, bottom: Float): String? = null

    /** Bakes drawings and text into the upright image and returns the new local file URI. */
    suspend fun annotate(uri: String, strokes: List<AnnoStroke>, texts: List<AnnoText>): String? = null
}

/** A freehand stroke; points are 0..1 fractions of the image and [width] is a fraction of the image height. */
class AnnoStroke(val color: Int, val width: Float, val points: List<Pair<Float, Float>>)

/** Centered text, or a sticker picture when [image] is set (then [size] is its height); [x]/[y] are 0..1 fractions of the image and [size] is a fraction of the image height. */
data class AnnoText(val id: Long, val text: String, val color: Int, val size: Float, val x: Float, val y: Float, val image: String? = null)

/** Null on platforms without an implementation, which hides the "Hide my face" option. */
val LocalFaceBlurrer = compositionLocalOf<FaceBlurrer?> { null }
