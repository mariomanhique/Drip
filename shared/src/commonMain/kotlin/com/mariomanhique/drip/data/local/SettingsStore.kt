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

    fun wallpaperPhoto(chatId: String): Flow<String?> = store.data.map { prefs -> prefs[stringPreferencesKey("wallpaper_photo_$chatId")]?.let { com.mariomanhique.drip.ui.rebaseLocalUri(it) } }

    suspend fun setWallpaperPhoto(chatId: String, uri: String?) {
        store.edit { prefs -> uri?.let { prefs[stringPreferencesKey("wallpaper_photo_$chatId")] = it } ?: prefs.remove(stringPreferencesKey("wallpaper_photo_$chatId")) }
    }

    /** Most recently sent stickers (emoji: tokens or https urls), newest first. */
    val recentStickers: Flow<List<String>> = store.data.map { it[stringPreferencesKey("recent_stickers")]?.split('\n')?.filter { s -> s.isNotBlank() }.orEmpty() }

    suspend fun pushRecentSticker(sticker: String) {
        store.edit { prefs ->
            val current = prefs[stringPreferencesKey("recent_stickers")]?.split('\n').orEmpty().filter { it.isNotBlank() && it != sticker }
            prefs[stringPreferencesKey("recent_stickers")] = (listOf(sticker) + current).take(24).joinToString("\n")
        }
    }

    val favoriteChats: Flow<Set<String>> = store.data.map { it[stringPreferencesKey("favorite_chats")]?.split(',')?.filter { s -> s.isNotBlank() }?.toSet().orEmpty() }

    suspend fun toggleFavoriteChat(id: String) {
        store.edit { prefs ->
            val cur = prefs[stringPreferencesKey("favorite_chats")]?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
            prefs[stringPreferencesKey("favorite_chats")] = (if (id in cur) cur - id else cur + id).joinToString(",")
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { prefs -> language.tag?.let { prefs[languageKey] = it } ?: prefs.remove(languageKey) }
    }
}

fun buildSettingsStore(path: String) =
    SettingsStore(PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() }))

fun Scope.settingsStore() = buildSettingsStore(platformSettingsPath(this))
