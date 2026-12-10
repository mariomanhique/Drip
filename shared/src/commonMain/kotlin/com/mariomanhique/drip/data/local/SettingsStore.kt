package com.mariomanhique.drip.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath
import org.koin.core.scope.Scope

enum class AppLanguage(val tag: String?) {
    SYSTEM(null), ENGLISH("en"), PORTUGUESE("pt");

    companion object {
        fun fromTag(tag: String?) = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

expect fun platformSettingsPath(scope: Scope): String

/** Applies the language to the platform locale so resources resolve in it. */
expect fun applyPlatformLanguage(tag: String?)

class SettingsStore(private val store: DataStore<Preferences>) {
    private val languageKey = stringPreferencesKey("language")

    val language: Flow<AppLanguage> = store.data.map { AppLanguage.fromTag(it[languageKey]) }

    /** Index into the chat wallpaper presets; 0 means none. */
    fun wallpaper(chatId: String): Flow<Int> = store.data.map { it[intPreferencesKey("wallpaper_$chatId")] ?: 0 }

    suspend fun setWallpaper(chatId: String, index: Int) {
        store.edit { it[intPreferencesKey("wallpaper_$chatId")] = index }
    }

    fun wallpaperPhoto(chatId: String): Flow<String?> = store.data.map { it[stringPreferencesKey("wallpaper_photo_$chatId")] }

    suspend fun setWallpaperPhoto(chatId: String, uri: String?) {
        store.edit { prefs -> uri?.let { prefs[stringPreferencesKey("wallpaper_photo_$chatId")] = it } ?: prefs.remove(stringPreferencesKey("wallpaper_photo_$chatId")) }
    }

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { prefs -> language.tag?.let { prefs[languageKey] = it } ?: prefs.remove(languageKey) }
    }
}

fun buildSettingsStore(path: String) =
    SettingsStore(PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() }))

fun Scope.settingsStore() = buildSettingsStore(platformSettingsPath(this))
