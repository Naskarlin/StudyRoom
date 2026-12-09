package com.studyroom.app.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * [AuthRepository] backed by Firebase Authentication and Cloud Firestore.
 *
 * Firebase remembers the logged-in user on the phone by itself, so the user
 * stays logged in after the app is closed and opened again.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : AuthRepository {

    override val currentUserId: String?
        get() = auth.currentUser?.uid

    override suspend fun register(name: String, email: String, password: String): Result<Unit> =
        runCatchingFirebase {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: error("Account was created but no user was returned.")
            val profile = mapOf(
                "name" to name,
                "email" to email,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(profile).await()
        }

    override suspend fun login(email: String, password: String): Result<Unit> =
        runCatchingFirebase {
            auth.signInWithEmailAndPassword(email, password).await()
        }

    override fun logout() {
        auth.signOut()
    }

    /** Runs [block] and turns Firebase errors into messages a user can understand. */
    private inline fun runCatchingFirebase(block: () -> Unit): Result<Unit> =
        try {
            block()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(friendlyMessage(e), e))
        }

    private fun friendlyMessage(e: Exception): String = when (e) {
        is FirebaseAuthUserCollisionException -> "An account with this email already exists."
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> "Wrong email or password."
        is FirebaseNetworkException -> "No internet connection. Please try again."
        else -> e.message ?: "Something went wrong. Please try again."
    }
}
