package com.mariomanhique.drip.presentation.profile

import com.mariomanhique.drip.domain.usecase.LogoutUser
import com.mariomanhique.drip.domain.usecase.SignOut
import com.mariomanhique.drip.presentation.Messenger
import com.mariomanhique.drip.presentation.ScreenViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator

class SettingsViewModel(
    private val logoutUser: LogoutUser,
    private val signOut: SignOut,
    navigator: Navigator,
    messenger: Messenger,
) : ScreenViewModel(navigator, messenger) {
    fun logout() {
        signOut()
        logoutUser()
        navigator.reset()
    }
}
