package com.mariomanhique.drip.ui

actual fun closeApp() {
    platform.posix.exit(0)
}
