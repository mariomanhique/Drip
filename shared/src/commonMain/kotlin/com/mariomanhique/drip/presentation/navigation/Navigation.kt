package com.mariomanhique.drip.presentation.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mariomanhique.drip.domain.usecase.ObserveDripState
import com.mariomanhique.drip.domain.usecase.RefreshClock

enum class Tab(val label: String, val icon: String) {
    FEED("Feed", "🏠"),
    BATTLES("Vote", "⚔️"),
    CHALLENGES("Challenges", "🏆"),
    RANKS("Ranks", "👑"),
    PROFILE("Me", "👤"),
}

/** Typed destinations pushed on top of the selected [Tab]. */
sealed interface Screen {
    data class OutfitDetail(val outfitId: String) : Screen
    data class BattleDetail(val battleId: String) : Screen
    data class ChallengeDetail(val challengeId: String) : Screen
    data class UserProfile(val userId: String) : Screen
    data class Create(val challengeId: String? = null, val duelTargetId: String? = null, val photoUri: String? = null) : Screen
    data object EditProfile : Screen
    data class EditPost(val outfitId: String) : Screen
    data object Settings : Screen
    data object Notifications : Screen
    data object Inbox : Screen
    data class Chat(val userId: String) : Screen
    data object NewGroup : Screen
    data class GroupInfo(val gid: String) : Screen
    data object Search : Screen
    data object Saved : Screen
    data object Closet : Screen
    data object Avatars : Screen
    data object Rules : Screen
    data object Paywall : Screen
    data object CustomerCenter : Screen
}

/**
 * Single owner of navigation state, injected into ViewModels so they can navigate without
 * knowing about the UI (same idea as Now in Android's Navigator).
 */
class Navigator(
    private val observeState: ObserveDripState,
    private val refreshClock: RefreshClock,
) {
    var tab by mutableStateOf(Tab.FEED)
        private set
    val stack = mutableStateListOf<Screen>()

    fun selectTab(tab: Tab) {
        refreshClock()
        this.tab = tab
        stack.clear()
    }

    var instantNav = false

    fun openChatFromPush(chatId: String) {
        instantNav = true
        stack.clear()
        stack.add(Screen.Inbox)
        stack.add(Screen.Chat(chatId))
    }

    fun navigate(screen: Screen) {
        if (stack.lastOrNull() != screen) stack.add(screen)
    }

    fun goBack(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun closePaywall() {
        if (stack.lastOrNull() == Screen.Paywall) stack.removeAt(stack.lastIndex)
    }

    fun openProfile(userId: String) {
        if (userId == observeState().value.currentUserId) selectTab(Tab.PROFILE)
        else navigate(Screen.UserProfile(userId))
    }

    fun reset() {
        stack.clear()
        tab = Tab.FEED
    }
}
