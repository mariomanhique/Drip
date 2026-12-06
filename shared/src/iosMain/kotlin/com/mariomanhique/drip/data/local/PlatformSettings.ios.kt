package com.mariomanhique.drip.data.local

import org.koin.core.scope.Scope
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDefaults

actual fun platformSettingsPath(scope: Scope): String = NSHomeDirectory() + "/Documents/settings.preferences_pb"

actual fun applyPlatformLanguage(tag: String?) {
    val defaults = NSUserDefaults.standardUserDefaults
    if (tag == null) defaults.removeObjectForKey("AppleLanguages") else defaults.setObject(listOf(tag), forKey = "AppleLanguages")
}
