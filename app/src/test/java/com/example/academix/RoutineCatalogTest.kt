package com.example.academix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [RoutineCatalog] and the [RoutineEntry] data class.
 *
 * Verifies the day-based schedule lookup, the teacher's course/section lists,
 * and the "faculty / room" display text used on routine cards.
 */
class RoutineCatalogTest {

    // ---------- days ----------

    @Test
    fun days_containsSevenDays() {
        assertEquals(7, RoutineCatalog.days.size)
    }

    @Test
    fun days_startsWithSaturday() {
        assertEquals("SAT", RoutineCatalog.days.first())
    }

    // ---------- scheduleFor ----------

    @Test
    fun scheduleFor_teacher_sun_returnsTwoClasses() {
        assertEquals(2, RoutineCatalog.scheduleFor("SUN", "Teacher").size)
    }

    @Test
    fun scheduleFor_student_sun_returnsThreeClasses() {
        assertEquals(3, RoutineCatalog.scheduleFor("SUN", "Student").size)
    }

    @Test
    fun scheduleFor_teacher_saturday_returnsEmpty() {
        assertTrue(RoutineCatalog.scheduleFor("SAT", "Teacher").isEmpty())
    }

    @Test
    fun scheduleFor_student_friday_returnsEmpty() {
        assertTrue(RoutineCatalog.scheduleFor("FRI", "Student").isEmpty())
    }

    @Test
    fun scheduleFor_defaultRole_isStudent() {
        // Default role should behave the same as an explicit "Student"
        assertEquals(
            RoutineCatalog.scheduleFor("MON", "Student"),
            RoutineCatalog.scheduleFor("MON")
        )
    }

    // ---------- teacher helpers ----------

    @Test
    fun teacherCourseCodes_returnsDistinctCodes() {
        assertEquals(listOf("CSE 327", "CSE 328"), RoutineCatalog.teacherCourseCodes())
    }

    @Test
    fun teacherSections_returnsSortedSections() {
        assertEquals(listOf("5", "6"), RoutineCatalog.teacherSections())
    }

    // ---------- today / todayName ----------

    @Test
    fun today_returnsValidDayCode() {
        assertTrue(RoutineCatalog.days.contains(RoutineCatalog.today()))
    }

    @Test
    fun todayName_returnsValidDayName() {
        val validNames = listOf(
            "Saturday", "Sunday", "Monday", "Tuesday",
            "Wednesday", "Thursday", "Friday"
        )
        assertTrue(validNames.contains(RoutineCatalog.todayName()))
    }

    // ---------- RoutineEntry.facultyRoomText ----------

    @Test
    fun routineEntry_facultyRoomText_student_showsFacultyAndRoom() {
        val entry = RoutineEntry("CSE 327", "NAT", "3905", "08:15 AM", "09:45 AM", "MON")
        assertEquals("FC: NAT  ·  R: 3905", entry.facultyRoomText())
    }

    @Test
    fun routineEntry_facultyRoomText_teacher_showsRoomAndSection() {
        val entry = RoutineEntry(
            "CSE 327", "", "R-605 (B-3)", "08:15 AM", "09:45 AM", "SUN", section = "6"
        )
        assertEquals("R-605 (B-3)  ·  Section 6", entry.facultyRoomText())
    }
}
