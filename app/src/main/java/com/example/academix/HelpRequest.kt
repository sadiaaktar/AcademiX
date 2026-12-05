package com.example.academix

data class HelpRequest(
    val id: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val topic: String = "",
    val description: String = "",
    val status: String = HelpStatus.PENDING,
    val createdAtMillis: Long = 0L
) {
    companion object {
        fun fromDocument(id: String, data: Map<String, Any?>): HelpRequest =
            HelpRequest(
                id = id,
                studentUid = data["studentUid"] as? String ?: "",
                studentName = data["studentName"] as? String ?: "",
                teacherUid = data["teacherUid"] as? String ?: "",
                teacherName = data["teacherName"] as? String ?: "",
                topic = data["topic"] as? String ?: "",
                description = data["description"] as? String ?: "",
                status = data["status"] as? String ?: HelpStatus.PENDING,
                createdAtMillis = data["createdAtMillis"] as? Long ?: 0L
            )
    }
}

object HelpStatus {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val REJECTED = "REJECTED"
    const val RESOLVED = "RESOLVED"

    fun label(status: String): String = when (status) {
        ACCEPTED -> "Accepted"
        REJECTED -> "Rejected"
        RESOLVED -> "Resolved"
        else -> "Pending"
    }

    fun colorOf(status: String): Int = when (status) {
        ACCEPTED -> R.color.accent_routine
        REJECTED -> R.color.accent_help
        RESOLVED -> R.color.text_secondary
        else -> R.color.accent_courses
    }

    fun softColorOf(status: String): Int = when (status) {
        ACCEPTED -> R.color.accent_routine_soft
        REJECTED -> R.color.accent_help_soft
        RESOLVED -> R.color.badge_neutral_bg
        else -> R.color.accent_courses_soft
    }
}

data class HelpMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val sentAtMillis: Long = 0L
) {
    companion object {
        fun fromDocument(id: String, data: Map<String, Any?>): HelpMessage =
            HelpMessage(
                id = id,
                senderUid = data["senderUid"] as? String ?: "",
                senderName = data["senderName"] as? String ?: "",
                text = data["text"] as? String ?: "",
                sentAtMillis = data["sentAtMillis"] as? Long ?: 0L
            )
    }
}
