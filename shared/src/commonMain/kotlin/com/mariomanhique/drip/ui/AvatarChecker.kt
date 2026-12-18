package com.mariomanhique.drip.ui

import androidx.compose.runtime.compositionLocalOf
import com.mariomanhique.drip.domain.AvatarScan

/** Checks a try-on avatar photo on device (people, pose, framing, light). Returns null if the image can't be analysed. */
fun interface AvatarChecker {
    suspend fun check(uri: String): AvatarScan?
}

/** Null on platforms without an implementation; photos are then accepted without checks. */
val LocalAvatarChecker = compositionLocalOf<AvatarChecker?> { null }

