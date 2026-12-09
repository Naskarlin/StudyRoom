package com.studyroom.app.ui.auth

import com.studyroom.app.data.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val repository = FakeAuthRepository()
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        // viewModelScope runs on Dispatchers.Main, which does not exist in plain JVM tests.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = AuthViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun login_withValidInput_succeeds() {
        viewModel.login("anna@uni.edu", "secret")
        assertTrue(viewModel.uiState.isSuccess)
        assertNull(viewModel.uiState.errorMessage)
        assertEquals("uid-anna@uni.edu", repository.currentUserId)
    }

    @Test
    fun login_withInvalidEmail_showsErrorAndDoesNotCallFirebase() {
        viewModel.login("not-an-email", "secret")
        assertEquals("Please enter a valid email address.", viewModel.uiState.errorMessage)
        assertFalse(viewModel.uiState.isSuccess)
        assertNull(repository.currentUserId)
    }

    @Test
    fun login_whenFirebaseFails_showsItsMessage() {
        repository.failWith = "Wrong email or password."
        viewModel.login("anna@uni.edu", "wrong1")
        assertEquals("Wrong email or password.", viewModel.uiState.errorMessage)
        assertFalse(viewModel.uiState.isSuccess)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun register_withValidInput_trimsNameAndEmail() {
        viewModel.register(" Anna ", " anna@uni.edu ", "secret", "secret")
        assertTrue(viewModel.uiState.isSuccess)
        assertEquals(Triple("Anna", "anna@uni.edu", "secret"), repository.registeredUsers.single())
    }

    @Test
    fun register_withMismatchedPasswords_showsError() {
        viewModel.register("Anna", "anna@uni.edu", "secret", "other1")
        assertEquals("Passwords do not match.", viewModel.uiState.errorMessage)
        assertTrue(repository.registeredUsers.isEmpty())
    }

    @Test
    fun register_whenEmailAlreadyUsed_showsError() {
        repository.failWith = "An account with this email already exists."
        viewModel.register("Anna", "anna@uni.edu", "secret", "secret")
        assertEquals("An account with this email already exists.", viewModel.uiState.errorMessage)
    }
}
