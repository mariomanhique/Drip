package com.mariomanhique.drip.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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

data class LockerUsage(val day: String = "", val usedMs: Long = 0, val extensions: Int = 0)

const val LOCKER_EXTENSION_MIN = 10
const val LOCKER_MAX_EXTENSIONS = 3

class SettingsStore(private val store: DataStore<Preferences>) {
    private val languageKey = stringPreferencesKey("language")

    val language: Flow<AppLanguage> = store.data.map { AppLanguage.fromTag(it[languageKey]) }

    /** Index into the chat wallpaper presets; 0 means none. */
    fun wallpaper(chatId: String): Flow<Int> = store.data.map { it[intPreferencesKey("wallpaper_$chatId")] ?: 0 }

    suspend fun setWallpaper(chatId: String, index: Int) {
        store.edit { it[intPreferencesKey("wallpaper_$chatId")] = index }
    }

    /** Index into the chat bubble color presets; 0 means the app default. */
    fun bubbleColor(chatId: String): Flow<Int> = store.data.map { it[intPreferencesKey("bubble_color_$chatId")] ?: 0 }

    suspend fun setBubbleColor(chatId: String, index: Int) {
        store.edit { it[intPreferencesKey("bubble_color_$chatId")] = index }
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

    val pinnedChats: Flow<List<String>> = store.data.map { it[stringPreferencesKey("pinned_chats")]?.split(',')?.filter { s -> s.isNotBlank() }.orEmpty() }

    suspend fun togglePinnedChat(id: String, max: Int = 10) {
        store.edit { prefs ->
            val cur = prefs[stringPreferencesKey("pinned_chats")]?.split(',')?.filter { it.isNotBlank() }.orEmpty()
            prefs[stringPreferencesKey("pinned_chats")] = (if (id in cur) cur - id else (cur + id).takeLast(max)).joinToString(",")
        }
    }

    suspend fun toggleFavoriteChat(id: String) {
        store.edit { prefs ->
            val cur = prefs[stringPreferencesKey("favorite_chats")]?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
            prefs[stringPreferencesKey("favorite_chats")] = (if (id in cur) cur - id else cur + id).joinToString(",")
        }
    }

    /** When false the Stories row is hidden, so nobody's stories are shown. */
    val storiesEnabled: Flow<Boolean> = store.data.map { it[booleanPreferencesKey("stories_enabled")] ?: true }

    suspend fun setStoriesEnabled(enabled: Boolean) {
        store.edit { it[booleanPreferencesKey("stories_enabled")] = enabled }
    }

    /** Daily screen-time limit in minutes; 0 means the locker is off. */
    val lockerLimitMin: Flow<Int> = store.data.map { it[intPreferencesKey("locker_limit_min")] ?: 0 }

    suspend fun setLockerLimit(minutes: Int) {
        store.edit { it[intPreferencesKey("locker_limit_min")] = minutes }
    }

    suspend fun resetLocker() {
        store.edit {
            it.remove(intPreferencesKey("locker_limit_min"))
            it.remove(stringPreferencesKey("locker_day"))
            it.remove(longPreferencesKey("locker_used_ms"))
            it.remove(intPreferencesKey("locker_extensions"))
        }
    }

    val lockerUsage: Flow<LockerUsage> = store.data.map {
        LockerUsage(
            day = it[stringPreferencesKey("locker_day")].orEmpty(),
            usedMs = it[longPreferencesKey("locker_used_ms")] ?: 0L,
            extensions = it[intPreferencesKey("locker_extensions")] ?: 0,
        )
    }

    /** Adds foreground time to [day]; a new day starts from zero with no extensions. */
    suspend fun addLockerUsage(day: String, deltaMs: Long) {
        store.edit { prefs ->
            if (prefs[stringPreferencesKey("locker_day")] != day) {
                prefs[stringPreferencesKey("locker_day")] = day
                prefs[longPreferencesKey("locker_used_ms")] = 0L
                prefs[intPreferencesKey("locker_extensions")] = 0
            }
            prefs[longPreferencesKey("locker_used_ms")] = (prefs[longPreferencesKey("locker_used_ms")] ?: 0L) + deltaMs
        }
    }

    suspend fun addLockerExtension(day: String) {
        store.edit { prefs ->
            if (prefs[stringPreferencesKey("locker_day")] != day) {
                prefs[stringPreferencesKey("locker_day")] = day
                prefs[longPreferencesKey("locker_used_ms")] = 0L
                prefs[intPreferencesKey("locker_extensions")] = 0
            }
            prefs[intPreferencesKey("locker_extensions")] = (prefs[intPreferencesKey("locker_extensions")] ?: 0) + 1
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { prefs -> language.tag?.let { prefs[languageKey] = it } ?: prefs.remove(languageKey) }
    }
}

fun buildSettingsStore(path: String) =
    SettingsStore(PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() }))

fun Scope.settingsStore() = buildSettingsStore(platformSettingsPath(this))
