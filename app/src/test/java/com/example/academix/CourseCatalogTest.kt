package com.example.academix

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for the [Course] data class and the [CourseCatalog] helper.
 *
 * Covers course-code → title/short-title mapping and the map-based
 * (de)serialization used when saving/reading courses to/from Firestore.
 */
class CourseCatalogTest {

    // ---------- CourseCatalog courses list ----------

    @Test
    fun courses_containsSixCourses() {
        assertEquals(6, CourseCatalog.courses.size)
    }

    // ---------- titleOf ----------

    @Test
    fun titleOf_knownCode_returnsFullTitle() {
        assertEquals("Software Engineering", CourseCatalog.titleOf("CSE 327"))
    }

    @Test
    fun titleOf_labCode_returnsFullTitle() {
        assertEquals("Software Engineering Lab", CourseCatalog.titleOf("CSE 328"))
    }

    @Test
    fun titleOf_unknownCode_returnsCodeItself() {
        assertEquals("XYZ 999", CourseCatalog.titleOf("XYZ 999"))
    }

    // ---------- shortTitleOf ----------

    @Test
    fun shortTitleOf_se_returnsSE() {
        assertEquals("SE", CourseCatalog.shortTitleOf("CSE 327"))
    }

    @Test
    fun shortTitleOf_seLab_returnsSELab() {
        assertEquals("SE Lab", CourseCatalog.shortTitleOf("CSE 328"))
    }

    @Test
    fun shortTitleOf_otherCode_fallsBackToFullTitle() {
        assertEquals("Machine Learning", CourseCatalog.shortTitleOf("CSE 403"))
    }

    // ---------- Course data class ----------

    @Test
    fun course_toMap_containsAllFields() {
        val course = Course(courseCode = "CSE 327", title = "Software Engineering")
        val map = course.toMap()

        assertEquals("CSE 327", map["courseCode"])
        assertEquals("Software Engineering", map["title"])
        assertEquals("CSE", map["department"])
    }

    @Test
    fun course_fromMap_parsesAllFields() {
        val map = mapOf<String, Any?>(
            "courseCode" to "CSE 327",
            "title" to "Software Engineering",
            "department" to "CSE",
            "shift" to "Day",
            "intake" to "53",
            "section" to "5",
            "teacherId" to "t1",
            "taId" to "ta1"
        )

        val course = Course.fromMap(map)

        assertEquals("CSE 327", course.courseCode)
        assertEquals("Software Engineering", course.title)
        assertEquals("CSE", course.department)
        assertEquals("Day", course.shift)
        assertEquals("53", course.intake)
        assertEquals("5", course.section)
        assertEquals("t1", course.teacherId)
        assertEquals("ta1", course.taId)
    }

    @Test
    fun course_fromMap_missingDepartment_defaultsToCSE() {
        val course = Course.fromMap(emptyMap())
        assertEquals("CSE", course.department)
    }

    @Test
    fun course_fromMap_missingFields_defaultsToEmpty() {
        val course = Course.fromMap(emptyMap())
        assertEquals("", course.courseCode)
        assertEquals("", course.title)
    }
}
