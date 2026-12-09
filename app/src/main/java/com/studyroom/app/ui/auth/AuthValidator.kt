package com.studyroom.app.ui.auth

/**
 * Checks what the user typed before anything is sent to Firebase.
 * Each function returns an error message, or null when the input is valid.
 */
object AuthValidator {

    /** Firebase Authentication refuses passwords shorter than this. */
    const val MIN_PASSWORD_LENGTH = 6

    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun validateLogin(email: String, password: String): String? = when {
        email.isBlank() -> "Please enter your email."
        !EMAIL_REGEX.matches(email.trim()) -> "Please enter a valid email address."
        password.isEmpty() -> "Please enter your password."
        else -> null
    }

    fun validateRegister(
        name: String,
        email: String,
        password: String,
        confirmPassword: String
    ): String? = when {
        name.isBlank() -> "Please enter your name."
        email.isBlank() -> "Please enter your email."
        !EMAIL_REGEX.matches(email.trim()) -> "Please enter a valid email address."
        password.length < MIN_PASSWORD_LENGTH ->
            "Password must be at least $MIN_PASSWORD_LENGTH characters."
        password != confirmPassword -> "Passwords do not match."
        else -> null
    }
}
