package com.mariomanhique.drip.ui

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

actual fun rebaseLocalUri(uri: String): String {
    if (!uri.startsWith("file:")) return uri
    val dir = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String) ?: return uri
    val name = uri.substringAfterLast('/')
    return NSURL.fileURLWithPath("$dir/$name").absoluteString ?: uri
}
