package com.studyroom.app.data

/** Reads study rooms. The app never writes rooms (they are read-only in the rules). */
interface RoomRepository {
    suspend fun getRooms(): Result<List<Room>>
    suspend fun getRoom(roomId: String): Result<Room>
}
