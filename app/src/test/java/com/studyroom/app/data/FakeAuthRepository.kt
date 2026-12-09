package com.studyroom.app.data

/** In-memory [AuthRepository] for tests. No Firebase, no internet. */
class FakeAuthRepository(
    override var currentUserId: String? = null,
    /** When set, every login/register call fails with this message. */
    var failWith: String? = null
) : AuthRepository {

    val registeredUsers = mutableListOf<Triple<String, String, String>>()
    var logoutCalls = 0

    override suspend fun register(name: String, email: String, password: String): Result<Unit> {
        failWith?.let { return Result.failure(Exception(it)) }
        registeredUsers += Triple(name, email, password)
        currentUserId = "uid-$email"
        return Result.success(Unit)
    }

    override suspend fun login(email: String, password: String): Result<Unit> {
        failWith?.let { return Result.failure(Exception(it)) }
        currentUserId = "uid-$email"
        return Result.success(Unit)
    }

    override fun logout() {
        logoutCalls++
        currentUserId = null
    }
}
