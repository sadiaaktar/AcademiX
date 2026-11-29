package com.example.academix

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [EmailValidator] — the central email validation logic.
 *
 * This is the most security-critical class in the app: it decides whether an
 * email is a valid Student/TA or Teacher address before an account is created.
 */
class EmailValidatorTest {

    // ---------- Student / TA email ----------

    @Test
    fun isStudentOrTA_validStudentEmail_returnsTrue() {
        assertTrue(EmailValidator.isStudentOrTA("20245103181@cse.bubt.edu.bd"))
    }

    @Test
    fun isStudentOrTA_elevenDigits_returnsTrue() {
        assertTrue(EmailValidator.isStudentOrTA("20245103179@cse.bubt.edu.bd"))
    }

    @Test
    fun isStudentOrTA_lessThanElevenDigits_returnsFalse() {
        assertFalse(EmailValidator.isStudentOrTA("12345@cse.bubt.edu.bd"))
    }

    @Test
    fun isStudentOrTA_moreThanElevenDigits_returnsFalse() {
        assertFalse(EmailValidator.isStudentOrTA("123456789012@cse.bubt.edu.bd"))
    }

    @Test
    fun isStudentOrTA_lettersInsteadOfDigits_returnsFalse() {
        assertFalse(EmailValidator.isStudentOrTA("abcdefghijk@cse.bubt.edu.bd"))
    }

    @Test
    fun isStudentOrTA_wrongDomain_returnsFalse() {
        assertFalse(EmailValidator.isStudentOrTA("20245103181@gmail.com"))
    }

    @Test
    fun isStudentOrTA_blank_returnsFalse() {
        assertFalse(EmailValidator.isStudentOrTA(""))
    }

    // ---------- Teacher email ----------

    @Test
    fun isTeacher_validFacultyEmail_returnsTrue() {
        assertTrue(EmailValidator.isTeacher("asifur@bubt.edu.bd"))
    }

    @Test
    fun isTeacher_nameWithDot_returnsTrue() {
        assertTrue(EmailValidator.isTeacher("asifur.rahman@bubt.edu.bd"))
    }

    @Test
    fun isTeacher_testEmail_returnsTrue() {
        assertTrue(EmailValidator.isTeacher(EmailValidator.TEST_TEACHER_EMAIL))
    }

    @Test
    fun isTeacher_testEmail_isCaseInsensitive() {
        assertTrue(EmailValidator.isTeacher("Sadia77Aktar@Gmail.com"))
    }

    @Test
    fun isTeacher_studentEmail_returnsFalse() {
        assertFalse(EmailValidator.isTeacher("20245103181@cse.bubt.edu.bd"))
    }

    @Test
    fun isTeacher_wrongDomain_returnsFalse() {
        assertFalse(EmailValidator.isTeacher("asifur@gmail.com"))
    }

    @Test
    fun isTeacher_startsWithDigit_returnsFalse() {
        assertFalse(EmailValidator.isTeacher("1asifur@bubt.edu.bd"))
    }

    // ---------- General university email ----------

    @Test
    fun isValidUniversityEmail_studentEmail_returnsTrue() {
        assertTrue(EmailValidator.isValidUniversityEmail("20245103181@cse.bubt.edu.bd"))
    }

    @Test
    fun isValidUniversityEmail_teacherEmail_returnsTrue() {
        assertTrue(EmailValidator.isValidUniversityEmail("asifur@bubt.edu.bd"))
    }

    @Test
    fun isValidUniversityEmail_testTeacherEmail_returnsTrue() {
        assertTrue(EmailValidator.isValidUniversityEmail("sadia77aktar@gmail.com"))
    }

    @Test
    fun isValidUniversityEmail_randomEmail_returnsFalse() {
        assertFalse(EmailValidator.isValidUniversityEmail("random@gmail.com"))
    }

    @Test
    fun isValidUniversityEmail_blank_returnsFalse() {
        assertFalse(EmailValidator.isValidUniversityEmail(""))
    }
}
