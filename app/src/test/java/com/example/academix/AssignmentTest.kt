package com.example.academix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the [Assignment] and [Submission] data classes and the
 * [formatDueDate] helper.
 */
class AssignmentTest {

    // ---------- Assignment.fromDocument ----------

    @Test
    fun assignment_fromDocument_parsesAllFields() {
        val data = mapOf<String, Any?>(
            "title" to "Assignment 1",
            "description" to "Solve all questions",
            "dueDateMillis" to 1_700_000_000_000L,
            "section" to "5",
            "courseCode" to "CSE 327",
            "postedByUid" to "uid1",
            "postedByName" to "NAT",
            "attachmentData" to "base64data",
            "attachmentName" to "questions.pdf",
            "createdAtMillis" to 1_600_000_000_000L
        )

        val assignment = Assignment.fromDocument("doc1", data)

        assertEquals("doc1", assignment.id)
        assertEquals("Assignment 1", assignment.title)
        assertEquals("Solve all questions", assignment.description)
        assertEquals(1_700_000_000_000L, assignment.dueDateMillis)
        assertEquals("5", assignment.section)
        assertEquals("CSE 327", assignment.courseCode)
        assertEquals("uid1", assignment.postedByUid)
        assertEquals("NAT", assignment.postedByName)
        assertEquals("base64data", assignment.attachmentData)
        assertEquals("questions.pdf", assignment.attachmentName)
        assertEquals(1_600_000_000_000L, assignment.createdAtMillis)
    }

    @Test
    fun assignment_fromDocument_missingFields_usesDefaults() {
        val assignment = Assignment.fromDocument("doc1", emptyMap())

        assertEquals("", assignment.title)
        assertEquals("All", assignment.section)
        assertEquals("", assignment.courseCode)
        assertEquals(0L, assignment.dueDateMillis)
    }

    // ---------- Assignment.hasAttachment ----------

    @Test
    fun assignment_hasAttachment_withData_returnsTrue() {
        assertTrue(Assignment(attachmentData = "abc").hasAttachment())
    }

    @Test
    fun assignment_hasAttachment_withoutData_returnsFalse() {
        assertFalse(Assignment(attachmentData = "").hasAttachment())
    }

    // ---------- Submission.fromDocument ----------

    @Test
    fun submission_fromDocument_parsesAllFields() {
        val data = mapOf<String, Any?>(
            "studentUid" to "uid1",
            "studentName" to "Sadia Aktar",
            "pdfData" to "base64pdf",
            "fileName" to "submission.pdf",
            "submittedAtMillis" to 1_700_000_000_000L
        )

        val submission = Submission.fromDocument(data)

        assertEquals("uid1", submission.studentUid)
        assertEquals("Sadia Aktar", submission.studentName)
        assertEquals("base64pdf", submission.pdfData)
        assertEquals("submission.pdf", submission.fileName)
        assertEquals(1_700_000_000_000L, submission.submittedAtMillis)
    }

    @Test
    fun submission_fromDocument_missingFields_usesDefaults() {
        val submission = Submission.fromDocument(emptyMap())

        assertEquals("", submission.studentUid)
        assertEquals("", submission.studentName)
        assertEquals("", submission.pdfData)
        assertEquals("", submission.fileName)
    }

    // ---------- formatDueDate ----------

    @Test
    fun formatDueDate_zero_returnsEmpty() {
        assertEquals("", formatDueDate(0L))
    }

    @Test
    fun formatDueDate_negative_returnsEmpty() {
        assertEquals("", formatDueDate(-1L))
    }

    @Test
    fun formatDueDate_positive_returnsNonEmpty() {
        assertTrue(formatDueDate(1_700_000_000_000L).isNotEmpty())
    }
}
