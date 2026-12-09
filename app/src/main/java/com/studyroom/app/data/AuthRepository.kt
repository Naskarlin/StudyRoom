package com.studyroom.app.data

/**
 * Everything the app needs from user accounts.
 *
 * The screens only talk to this interface. The real version uses Firebase
 * ([FirebaseAuthRepository]); tests use a fake, so they need no internet.
 */
interface AuthRepository {

    /** The logged-in user's id, or null when nobody is logged in. */
    val currentUserId: String?

    /** Creates the account and the users/{uid} document. */
    suspend fun register(name: String, email: String, password: String): Result<Unit>

    suspend fun login(email: String, password: String): Result<Unit>

    fun logout()
}
