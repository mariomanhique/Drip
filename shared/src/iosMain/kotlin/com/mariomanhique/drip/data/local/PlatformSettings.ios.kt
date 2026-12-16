package com.mariomanhique.drip.data.local

import org.koin.core.scope.Scope
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDefaults

actual fun platformSettingsPath(scope: Scope): String = NSHomeDirectory() + "/Documents/settings.preferences_pb"

actual fun applyPlatformLanguage(tag: String?) {
    val defaults = NSUserDefaults.standardUserDefaults
    if (tag == null) { defaults.removeObjectForKey("AppleLanguages"); return }
    // Keep the device's other languages after the chosen one so the keyboard still offers them.
    val device = (defaults.persistentDomainForName("NSGlobalDomain")?.get("AppleLanguages") as? List<*>)
        ?.filterIsInstance<String>().orEmpty()
    defaults.setObject((listOf(tag) + device + listOf("en", "pt")).distinct(), forKey = "AppleLanguages")
}
