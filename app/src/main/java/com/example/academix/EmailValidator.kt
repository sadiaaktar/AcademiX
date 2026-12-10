package com.example.academix

import android.util.Patterns

/**
 * Central email validation for AcademiX roles.
 *
 * - Student / TA : 11-digit student id @cse.bubt.edu.bd
 * - Teacher      : faculty email @bubt.edu.bd (strictly enforced)
 */
object EmailValidator {

    fun isValidEmailAddress(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email).matches()

    fun isStudentOrTA(email: String): Boolean =
        Regex("^[0-9]{11}@cse\\.bubt\\.edu\\.bd$").matches(email)

    fun isTeacher(email: String): Boolean =
        Regex("^[a-zA-Z][a-zA-Z0-9._-]*@bubt\\.edu\\.bd$").matches(email)

    fun isValidUniversityEmail(email: String): Boolean =
        isStudentOrTA(email) || isTeacher(email)
}
