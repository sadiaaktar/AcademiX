package com.example.academix

object SectionChatIds {
    fun fromProfile(department: String, intake: String, section: String): String? {
        val values = listOf(department, intake, section)
        if (values.any { it.isBlank() }) return null

        val normalized = values.map { value ->
            value.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
        }
        if (normalized.any { it.isBlank() }) return null
        return normalized.joinToString("-")
    }

    fun directConversationId(firstUid: String, secondUid: String): String =
        listOf(firstUid, secondUid).sorted().joinToString("_")
}
