package com.studyroom.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** [RoomRepository] that reads the Firestore collection `rooms`. */
class FirestoreRoomRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : RoomRepository {

    override suspend fun getRooms(): Result<List<Room>> = runCatching {
        db.collection("rooms").get().await()
            .documents
            .map { Room.fromFirestore(it.id, it.data ?: emptyMap()) }
            .sortedBy { it.name }
    }.toFriendlyResult()

    override suspend fun getRoom(roomId: String): Result<Room> = runCatching {
        val doc = db.collection("rooms").document(roomId).get().await()
        if (!doc.exists()) error("This room does not exist.")
        Room.fromFirestore(doc.id, doc.data ?: emptyMap())
    }.toFriendlyResult()

    private fun <T> Result<T>.toFriendlyResult(): Result<T> = recoverCatching { e ->
        throw Exception(e.message ?: "Could not load rooms. Please try again.", e)
    }
}
