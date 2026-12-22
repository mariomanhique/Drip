package com.mariomanhique.drip.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mariomanhique.drip.domain.usecase.GetCurrentAuthUser
import com.mariomanhique.drip.domain.usecase.CompleteProfile
import com.mariomanhique.drip.domain.usecase.LinkAccount
import com.mariomanhique.drip.domain.usecase.LogoutUser
import com.mariomanhique.drip.domain.usecase.ObserveDripState
import com.mariomanhique.drip.domain.usecase.ObserveMessages
import com.mariomanhique.drip.domain.usecase.SignOut
import com.mariomanhique.drip.presentation.navigation.Navigator
import com.mariomanhique.drip.presentation.navigation.Tab
import kotlinx.coroutines.launch

/** App-level session: shared state, navigation and snackbar plumbing for the root composable. */
class AppViewModel(
    observeState: ObserveDripState,
    observeMessages: ObserveMessages,
    getCurrentAuthUser: GetCurrentAuthUser,
    linkAccount: LinkAccount,
    private val completeProfile: CompleteProfile,
    private val logoutUser: LogoutUser,
    private val signOut: SignOut,
    private val navigator: Navigator,
    private val messenger: Messenger,
) : ViewModel() {
    val state = observeState()
    val tab get() = navigator.tab
    val stack get() = navigator.stack
    var instantNav: Boolean
        get() = navigator.instantNav
        set(v) { navigator.instantNav = v }
    val message get() = messenger.message

    init {
        getCurrentAuthUser()?.let { linkAccount(it.uid, it.email, it.displayName) }
        viewModelScope.launch { observeMessages().collect { messenger.show(it) } }
    }

    fun selectTab(tab: Tab) = navigator.selectTab(tab)
    fun back() = navigator.goBack()
    fun consumeMessage() = messenger.consume()

    fun finishProfile(name: String, handle: String, email: String, password: String, onDone: (String?) -> Unit) =
        completeProfile(name, handle, email, password, onDone)

    fun logout() {
        signOut()
        logoutUser()
        navigator.reset()
    }
}
