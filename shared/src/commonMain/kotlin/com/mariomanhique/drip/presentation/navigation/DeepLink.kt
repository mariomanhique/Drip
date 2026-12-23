package com.mariomanhique.drip.presentation.navigation

import kotlinx.coroutines.flow.MutableStateFlow

/** Set by the platform when a push notification is tapped; consumed by the app once signed in. */
object DeepLink {
    val chatUserId = MutableStateFlow<String?>(null)
    val battleId = MutableStateFlow<String?>(null)

    /** Handles drippin://battle/<id> and https://<host>/b/<id> invite links. Returns true when recognised. */
    fun handleUrl(url: String): Boolean {
        val id = Regex("""^(?:drippin://battle/|https?://[^/]+/b/)([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1) ?: return false
        battleId.value = id
        return true
    }
}
