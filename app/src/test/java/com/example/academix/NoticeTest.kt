package com.example.academix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the [Notice] data class, [NoticeCategories], and the
 * top-level helpers [sectionLabel] and [formatTimestamp].
 */
class NoticeTest {

    // ---------- NoticeCategories ----------

    @Test
    fun categories_all_containsFourCategories() {
        assertEquals(4, NoticeCategories.all.size)
    }

    @Test
    fun categories_all_hasExpectedOrder() {
        assertEquals(
            listOf("General", "Class Reschedule", "CT Date", "CT Marks"),
            NoticeCategories.all
        )
    }

    // ---------- sectionLabel ----------

    @Test
    fun sectionLabel_all_returnsAllSections() {
        assertEquals("All sections", sectionLabel("All"))
    }

    @Test
    fun sectionLabel_blank_returnsAllSections() {
        assertEquals("All sections", sectionLabel(""))
    }

    @Test
    fun sectionLabel_specificSection_returnsSection() {
        assertEquals("Section 5", sectionLabel("5"))
    }

    // ---------- formatTimestamp ----------

    @Test
    fun formatTimestamp_zero_returnsEmpty() {
        assertEquals("", formatTimestamp(0L))
    }

    @Test
    fun formatTimestamp_negative_returnsEmpty() {
        assertEquals("", formatTimestamp(-100L))
    }

    @Test
    fun formatTimestamp_positive_returnsNonEmpty() {
        assertTrue(formatTimestamp(1_700_000_000_000L).isNotEmpty())
    }

    // ---------- Notice.fromDocument ----------

    @Test
    fun notice_fromDocument_parsesAllFields() {
        val data = mapOf<String, Any?>(
            "title" to "CT 1",
            "content" to "Bring your id card",
            "category" to "CT Date",
            "postedByUid" to "uid1",
            "postedByName" to "NAT",
            "section" to "5",
            "attachmentData" to "base64data",
            "attachmentName" to "marks.pdf",
            "attachmentType" to "file"
        )

        val notice = Notice.fromDocument("doc1", data, 1_234_567_890L)

        assertEquals("doc1", notice.id)
        assertEquals("CT 1", notice.title)
        assertEquals("Bring your id card", notice.content)
        assertEquals("CT Date", notice.category)
        assertEquals("uid1", notice.postedByUid)
        assertEquals("NAT", notice.postedByName)
        assertEquals("5", notice.section)
        assertEquals("base64data", notice.attachmentData)
        assertEquals("marks.pdf", notice.attachmentName)
        assertEquals("file", notice.attachmentType)
        assertEquals(1_234_567_890L, notice.timestampMillis)
    }

    @Test
    fun notice_fromDocument_missingFields_usesDefaults() {
        val notice = Notice.fromDocument("doc1", emptyMap(), 0L)

        assertEquals("", notice.title)
        assertEquals("General", notice.category)
        assertEquals("All", notice.section)
        assertEquals("", notice.attachmentData)
        assertEquals(0L, notice.timestampMillis)
    }

    // ---------- Notice.hasAttachment ----------

    @Test
    fun notice_hasAttachment_withData_returnsTrue() {
        assertTrue(Notice(attachmentData = "abc").hasAttachment())
    }

    @Test
    fun notice_hasAttachment_withoutData_returnsFalse() {
        assertFalse(Notice(attachmentData = "").hasAttachment())
    }
}
