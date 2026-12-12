package com.example.academix

/**
 * Direct (student-to-student) and section-group messaging models.
 */
data class Conversation(
    val id: String = "",
    val type: String = TYPE_DIRECT,
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val sectionId: String = "",
    val sectionTitle: String = "",
    val lastMessage: String = "",
    val lastMessageAt: Long = 0L,
    val lastSenderId: String = ""
) {
    companion object {
        const val TYPE_DIRECT = "direct"
        const val TYPE_SECTION = "section"

        fun directId(uid1: String, uid2: String): String =
            listOf(uid1, uid2).sorted().joinToString("_")

        fun sectionId(intake: String, section: String): String =
            "section_${intake.trim()}_${section.trim()}"

        fun fromDocument(id: String, data: Map<String, Any?>): Conversation {
            val ids = (data["participantIds"] as? List<*>)
                ?.mapNotNull { it as? String } ?: emptyList()
            val names = (data["participantNames"] as? Map<*, *>)
                ?.mapNotNull { entry ->
                    val key = entry.key as? String ?: return@mapNotNull null
                    key to (entry.value as? String ?: "")
                }
                ?.toMap() ?: emptyMap()
            return Conversation(
                id = id,
                type = data["type"] as? String ?: TYPE_DIRECT,
                participantIds = ids,
                participantNames = names,
                sectionId = data["sectionId"] as? String ?: "",
                sectionTitle = data["sectionTitle"] as? String ?: "",
                lastMessage = data["lastMessage"] as? String ?: "",
                lastMessageAt = data["lastMessageAt"] as? Long ?: 0L,
                lastSenderId = data["lastSenderId"] as? String ?: ""
            )
        }
    }
}

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val imageBase64: String = "",
    val sentAtMillis: Long = 0L,
    val status: String = STATUS_SENT
) {
    companion object {
        const val STATUS_SENT = "sent"
        const val STATUS_DELIVERED = "delivered"
        const val STATUS_READ = "read"

        fun fromDocument(id: String, data: Map<String, Any?>): ChatMessage =
            ChatMessage(
                id = id,
                senderUid = data["senderUid"] as? String ?: "",
                senderName = data["senderName"] as? String ?: "",
                text = data["text"] as? String ?: "",
                imageBase64 = data["imageBase64"] as? String ?: "",
                sentAtMillis = data["sentAtMillis"] as? Long ?: 0L,
                status = data["status"] as? String ?: STATUS_SENT
            )
    }
}
