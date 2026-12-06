package com.mariomanhique.drip

import com.google.firebase.messaging.FirebaseMessagingService

class DripMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = PushTokens.register(token)
}
