package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf

/** [uri] is a local file URI of the image with every detected face blurred; [faces] is how many were found. */
class BlurResult(val uri: String, val faces: Int)

/** Blurs faces on device so the original photo never has to be uploaded. Returns null if the image can't be processed. */
fun interface FaceBlurrer {
    suspend fun blur(uri: String): BlurResult?
}

/** Null on platforms without an implementation, which hides the "Hide my face" option. */
val LocalFaceBlurrer = compositionLocalOf<FaceBlurrer?> { null }
