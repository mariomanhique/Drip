package com.mariomanhique.drip

import com.mariomanhique.drip.ui.SubjectCutter
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Implemented in Swift (Vision foreground-instance mask, iOS 17+). Calls [done] with a PNG file URL or null. */
interface SwiftSubjectCutter {
    fun cut(uri: String, done: (String?) -> Unit)
}

class IosSubjectCutter(private val swift: SwiftSubjectCutter) : SubjectCutter {
    override suspend fun cutOut(uri: String): String? = suspendCancellableCoroutine { cont ->
        swift.cut(uri) { if (cont.isActive) cont.resume(it) }
    }
}
