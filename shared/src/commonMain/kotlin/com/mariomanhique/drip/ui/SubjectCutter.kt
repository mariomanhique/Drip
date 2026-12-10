package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf

/** Removes the background on device. Returns a local PNG URI with a transparent background, or null if it can't. */
fun interface SubjectCutter {
    suspend fun cutOut(uri: String): String?
}

val LocalSubjectCutter = compositionLocalOf<SubjectCutter?> { null }
