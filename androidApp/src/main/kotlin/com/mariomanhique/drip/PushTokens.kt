package com.mariomanhique.drip

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

object PushTokens {
    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("drip_default", "Notifications", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun register(token: String? = null) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (token != null) save(uid, token)
        else FirebaseMessaging.getInstance().token.addOnSuccessListener { save(uid, it) }
    }

    private fun save(uid: String, token: String) {
        FirebaseFirestore.getInstance().document("users/$uid/devices/$token")
            .set(mapOf("platform" to "android", "at" to System.currentTimeMillis()))
    }
}
