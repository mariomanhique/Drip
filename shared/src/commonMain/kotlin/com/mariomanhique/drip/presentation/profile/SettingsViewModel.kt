package com.mariomanhique.drip.presentation.profile

import androidx.lifecycle.viewModelScope
import com.mariomanhique.drip.data.local.AppLanguage
import com.mariomanhique.drip.data.local.SettingsStore
import com.mariomanhique.drip.domain.usecase.LogoutUser
import com.mariomanhique.drip.domain.usecase.SignOut
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val logoutUser: LogoutUser,
    private val signOut: SignOut,
    private val settings: SettingsStore,
    private val repo: com.mariomanhique.drip.domain.repository.DripRepository,
    private val setHidden: com.mariomanhique.drip.domain.usecase.SetActivityHidden,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    val language = settings.language.stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.SYSTEM)

    val activityHidden = repo.state.map { it.activityHidden }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setActivityHidden(hidden: Boolean) = setHidden(hidden)

    val paused = repo.state.map { it.currentUser?.paused == true }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setPaused(paused: Boolean) = repo.setPaused(paused)

    val muteBattleVotes = repo.state.map { it.currentUser?.muteBattleVotes == true }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setMuteBattleVotes(mute: Boolean) = repo.setMuteBattleVotes(mute)

    val storiesEnabled = settings.storiesEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    fun setStoriesEnabled(on: Boolean) { viewModelScope.launch { settings.setStoriesEnabled(on) } }

    val lockerLimit = settings.lockerLimitMin.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    fun setLockerLimit(min: Int) { viewModelScope.launch { settings.setLockerLimit(min) } }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun deleteAccount(onFailed: () -> Unit) {
        repo.deleteAccount { ok ->
            if (ok) logout() else onFailed()
        }
    }

    fun logout() {
        viewModelScope.launch { settings.resetLocker() }
        signOut()
        logoutUser()
        navigator.reset()
    }
}
