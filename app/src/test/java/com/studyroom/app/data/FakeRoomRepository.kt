package com.studyroom.app.data

/** In-memory [RoomRepository] for tests. */
class FakeRoomRepository(
    var rooms: List<Room> = SAMPLE_ROOMS,
    var failWith: String? = null
) : RoomRepository {

    var getRoomsCalls = 0

    override suspend fun getRooms(): Result<List<Room>> {
        getRoomsCalls++
        failWith?.let { return Result.failure(Exception(it)) }
        return Result.success(rooms)
    }

    override suspend fun getRoom(roomId: String): Result<Room> {
        failWith?.let { return Result.failure(Exception(it)) }
        return rooms.firstOrNull { it.id == roomId }?.let { Result.success(it) }
            ?: Result.failure(Exception("This room does not exist."))
    }

    companion object {
        val SAMPLE_ROOMS = listOf(
            Room("a101", "Room A101", "Main Building", 4, listOf("Whiteboard")),
            Room("lib1", "Library Room 1", "Library", 8, listOf("Projector", "Whiteboard"))
        )
    }
}
