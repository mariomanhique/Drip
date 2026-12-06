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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val logoutUser: LogoutUser,
    private val signOut: SignOut,
    private val settings: SettingsStore,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    val language = settings.language.stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.SYSTEM)

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun logout() {
        signOut()
        logoutUser()
        navigator.reset()
    }
}
