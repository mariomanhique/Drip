package com.mariomanhique.drip.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.mariomanhique.drip.presentation.navigation.Navigator
import com.mariomanhique.drip.presentation.navigation.Screen

/** One-shot user messages (snackbar) shared by every screen. */
class Messenger {
    var message by mutableStateOf<String?>(null)
        private set

    fun show(text: String?) { message = text }
    fun consume() { message = null }
}

/** Base for per-screen ViewModels: navigation and messaging helpers. */
abstract class ScreenViewModel(
    protected val navigator: Navigator,
    private val messenger: Messenger,
) : ViewModel() {
    fun open(screen: Screen) = navigator.navigate(screen)
    fun openProfile(userId: String) = navigator.openProfile(userId)
    fun back() = navigator.goBack()
    fun openTab(tab: com.mariomanhique.drip.presentation.navigation.Tab) = navigator.selectTab(tab)
    fun toast(text: String) = messenger.show(text)

    /** Shows [error] or [success]; returns true when there was no error. */
    protected fun notify(error: String?, success: String? = null): Boolean {
        messenger.show(error ?: success)
        return error == null
    }
}
