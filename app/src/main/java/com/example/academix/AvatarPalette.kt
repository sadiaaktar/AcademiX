package com.example.academix

import android.content.Context
import androidx.core.content.ContextCompat

/**
 * Deterministic avatar colors and initials so every member always
 * gets the same look across the messages list and the chat.
 */
object AvatarPalette {

    private val colorRes = intArrayOf(
        R.color.brand_purple,
        R.color.accent_assignment,
        R.color.accent_routine,
        R.color.accent_courses,
        R.color.accent_messages,
        R.color.accent_help
    )

    fun colorFor(context: Context, key: String): Int {
        val index = if (key.isBlank()) 0 else (key.hashCode() and Int.MAX_VALUE) % colorRes.size
        return ContextCompat.getColor(context, colorRes[index])
    }

    fun softColorFor(context: Context, key: String): Int {
        val soft = intArrayOf(
            R.color.accent_notice_soft,
            R.color.accent_assignment_soft,
            R.color.accent_routine_soft,
            R.color.accent_courses_soft,
            R.color.accent_messages_soft,
            R.color.accent_help_soft
        )
        val index = if (key.isBlank()) 0 else (key.hashCode() and Int.MAX_VALUE) % soft.size
        return ContextCompat.getColor(context, soft[index])
    }

    fun initial(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "?"
        return trimmed.first().uppercase()
    }
}
