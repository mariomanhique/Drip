package com.mariomanhique.drip.ui

/** Re-anchors a stored app-storage file URI to the current app container (iOS container paths change between installs). */
expect fun rebaseLocalUri(uri: String): String
