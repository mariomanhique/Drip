package com.mariomanhique.drip.data.local

import android.content.Context
import org.koin.core.scope.Scope
import java.util.Locale

actual fun platformSettingsPath(scope: Scope): String =
    scope.get<Context>().filesDir.resolve("settings.preferences_pb").absolutePath

actual fun applyPlatformLanguage(tag: String?) {
    val system = systemLocale
    Locale.setDefault(tag?.let { Locale.forLanguageTag(it) } ?: system)
}

private val systemLocale: Locale = Locale.getDefault()
