package com.mariomanhique.drip.ui

import platform.UIKit.UIApplication

actual fun setAppBadge(count: Int) {
    UIApplication.sharedApplication.applicationIconBadgeNumber = count.toLong()
}
