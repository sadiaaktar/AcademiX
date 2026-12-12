package com.example.academix

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

object NotificationTokens {
    private fun tokenId(token: String): String = MessageDigest.getInstance("SHA-256")
        .digest(token.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun registerCurrentDevice() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (FirebaseAuth.getInstance().currentUser?.uid == uid) {
                saveToken(uid, token)
            }
        }
    }

    fun saveRefreshedToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        saveToken(uid, token)
    }

    private fun saveToken(uid: String, token: String) {
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .collection("fcmTokens").document(tokenId(token))
            .set(mapOf("token" to token))
    }

    fun removeCurrentDevice(onFinished: () -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onFinished()
            return
        }
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("fcmTokens").document(tokenId(token)).delete()
                    .addOnCompleteListener { onFinished() }
            }
            .addOnFailureListener { onFinished() }
    }
}
