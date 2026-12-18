package com.mariomanhique.drip.ui

actual fun closeApp() {
    android.os.Process.killProcess(android.os.Process.myPid())
}
