package com.studyroom.app.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun validLogin_hasNoError() {
        assertNull(AuthValidator.validateLogin("anna@uni.edu", "secret"))
    }

    @Test
    fun login_emptyEmail() {
        assertEquals("Please enter your email.", AuthValidator.validateLogin("  ", "secret"))
    }

    @Test
    fun login_badEmailFormat() {
        assertEquals(
            "Please enter a valid email address.",
            AuthValidator.validateLogin("anna.uni.edu", "secret")
        )
    }

    @Test
    fun login_emptyPassword() {
        assertEquals("Please enter your password.", AuthValidator.validateLogin("anna@uni.edu", ""))
    }

    @Test
    fun validRegistration_hasNoError() {
        assertNull(AuthValidator.validateRegister("Anna", "anna@uni.edu", "secret", "secret"))
    }

    @Test
    fun register_emptyName() {
        assertEquals(
            "Please enter your name.",
            AuthValidator.validateRegister(" ", "anna@uni.edu", "secret", "secret")
        )
    }

    @Test
    fun register_badEmailFormat() {
        assertEquals(
            "Please enter a valid email address.",
            AuthValidator.validateRegister("Anna", "anna@uni", "secret", "secret")
        )
    }

    @Test
    fun register_passwordTooShort() {
        assertEquals(
            "Password must be at least 6 characters.",
            AuthValidator.validateRegister("Anna", "anna@uni.edu", "12345", "12345")
        )
    }

    @Test
    fun register_passwordExactlySixCharacters_isAccepted() {
        assertNull(AuthValidator.validateRegister("Anna", "anna@uni.edu", "123456", "123456"))
    }

    @Test
    fun register_passwordsDoNotMatch() {
        assertEquals(
            "Passwords do not match.",
            AuthValidator.validateRegister("Anna", "anna@uni.edu", "secret", "secreT")
        )
    }
}
