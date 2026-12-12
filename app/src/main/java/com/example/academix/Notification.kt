package com.example.academix

import com.google.firebase.firestore.FirebaseFirestore

/**
 * In-app notification model + helper that creates notification documents
 * for recipients whenever a relevant event happens.
 */
data class AppNotification(
    val id: String = "",
    val recipientUid: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val sourceId: String = "",
    val createdAtMillis: Long = 0L,
    val read: Boolean = false
) {
    companion object {
        const val TYPE_NOTICE = "notice"
        const val TYPE_ASSIGNMENT = "assignment"
        const val TYPE_HELP = "help"
        const val TYPE_CHAT = "chat"

        fun fromDocument(id: String, data: Map<String, Any?>): AppNotification =
            AppNotification(
                id = id,
                recipientUid = data["recipientUid"] as? String ?: "",
                type = data["type"] as? String ?: "",
                title = data["title"] as? String ?: "",
                body = data["body"] as? String ?: "",
                sourceId = data["sourceId"] as? String ?: "",
                createdAtMillis = data["createdAtMillis"] as? Long ?: 0L,
                read = data["read"] as? Boolean ?: false
            )
    }
}

object NotificationCenter {
    private const val COLLECTION = "notifications"

    /** Notify one specific user. */
    fun notifyUser(recipientUid: String, type: String, title: String, body: String, sourceId: String) {
        if (recipientUid.isBlank()) return
        create(FirebaseFirestore.getInstance(), recipientUid, type, title, body, sourceId)
    }

    /** Notify all students (of a section, or everyone when section == "All"). */
    fun notifyStudents(section: String, type: String, title: String, body: String, sourceId: String, excludeUid: String = "") {
        val db = FirebaseFirestore.getInstance()
        db.collection("users").whereEqualTo("role", "Student").get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    val s = doc.getString("section") ?: ""
                    if (section != "All" && s != section) continue
                    if (doc.id == excludeUid) continue
                    create(db, doc.id, type, title, body, sourceId)
                }
            }
    }

    /** Notify all students in a section group chat (matched by intake + section). */
    fun notifySectionChat(sectionId: String, title: String, body: String, sourceId: String, excludeUid: String) {
        val db = FirebaseFirestore.getInstance()
        db.collection("users").whereEqualTo("role", "Student").get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    val intake = doc.getString("intake") ?: ""
                    val section = doc.getString("section") ?: ""
                    if ("section_${intake}_${section}" != sectionId) continue
                    if (doc.id == excludeUid) continue
                    create(db, doc.id, AppNotification.TYPE_CHAT, title, body, sourceId)
                }
            }
    }

    private fun create(
        db: FirebaseFirestore,
        recipientUid: String,
        type: String,
        title: String,
        body: String,
        sourceId: String
    ) {
        val data = hashMapOf<String, Any>(
            "recipientUid" to recipientUid,
            "type" to type,
            "title" to title,
            "body" to body,
            "sourceId" to sourceId,
            "createdAtMillis" to System.currentTimeMillis(),
            "read" to false
        )
        db.collection(COLLECTION).add(data)
    }
}
