package com.mariomanhique.drip.presentation.feed

import androidx.lifecycle.viewModelScope
import com.mariomanhique.drip.data.local.RecentSearches
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.time.Clock

class SearchViewModel(
    private val recents: RecentSearches,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun recentIds(uid: String): Flow<List<String>> = recents.observe(uid)

    fun select(uid: String, userId: String) {
        viewModelScope.launch { recents.add(uid, userId, Clock.System.now().toEpochMilliseconds()) }
        openProfile(userId)
    }

    fun remove(uid: String, userId: String) { viewModelScope.launch { recents.remove(uid, userId) } }
    fun clear(uid: String) { viewModelScope.launch { recents.clear(uid) } }
}
