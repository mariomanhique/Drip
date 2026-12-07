package com.mariomanhique.drip.presentation.navigation

import kotlinx.coroutines.flow.MutableStateFlow

/** Set by the platform when a push notification is tapped; consumed by the app once signed in. */
object DeepLink {
    val chatUserId = MutableStateFlow<String?>(null)
}
