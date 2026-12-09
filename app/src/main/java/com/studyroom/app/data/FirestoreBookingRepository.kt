package com.studyroom.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * [BookingRepository] backed by Firestore.
 *
 * The app only writes requests with status "Pending". The Cloud Function `decideBooking`
 * checks conflicts on the server and sets "Confirmed" or "Rejected"; the security rules
 * stop the app from setting those itself.
 */
class FirestoreBookingRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : BookingRepository {

    private val bookings get() = db.collection("bookings")

    /** Listens to the room document, whose `taken` map is kept up to date by the server. */
    override fun observeTakenHours(roomId: String, date: String): Flow<Result<Map<Int, String>>> = callbackFlow {
        val registration = db.collection("rooms").document(roomId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(Result.failure(Exception("Could not load the time slots.", error)))
            } else if (snapshot != null) {
                val room = Room.fromFirestore(snapshot.id, snapshot.data ?: emptyMap())
                trySend(Result.success(room.takenHours(date)))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun requestBooking(
        room: Room,
        date: String,
        startHour: Int,
        endHour: Int,
        purpose: String
    ): Result<Unit> = try {
        val userId = auth.currentUser?.uid ?: error("You are not logged in.")
        bookings.add(
            mapOf(
                "roomId" to room.id,
                "roomName" to room.name,
                "userId" to userId,
                "date" to date,
                "startHour" to startHour,
                "endHour" to endHour,
                "purpose" to purpose,
                "status" to BookingStatus.PENDING.label,
                "requestedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception("Could not send the booking request.", e))
    }

    override suspend fun getBooking(bookingId: String): Result<Booking> = try {
        val doc = bookings.document(bookingId).get().await()
        if (!doc.exists()) error("This booking does not exist any more.")
        Result.success(Booking.fromFirestore(doc.id, doc.data ?: emptyMap()))
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: "Could not load the booking.", e))
    }

    override suspend fun updateBooking(
        bookingId: String,
        date: String,
        startHour: Int,
        endHour: Int,
        purpose: String
    ): Result<Unit> = try {
        bookings.document(bookingId).update(
            mapOf(
                "date" to date,
                "startHour" to startHour,
                "endHour" to endHour,
                "purpose" to purpose,
                // Changed bookings are decided again by the server.
                "status" to BookingStatus.PENDING.label,
                "requestedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception("Could not save the changes.", e))
    }

    /** Equality filter only, so Firestore needs no extra index; sorting happens here. */
    override fun observeMyBookings(): Flow<Result<List<Booking>>> = callbackFlow {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            trySend(Result.failure(Exception("You are not logged in.")))
            close()
            return@callbackFlow
        }
        val registration = bookings.whereEqualTo("userId", userId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(Result.failure(Exception("Could not load your bookings.", error)))
            } else if (snapshot != null) {
                val list = snapshot.documents
                    .map { Booking.fromFirestore(it.id, it.data ?: emptyMap()) }
                    .sortedWith(compareBy({ it.date }, { it.startHour }))
                trySend(Result.success(list))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun cancel(bookingId: String): Result<Unit> = try {
        bookings.document(bookingId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception("Could not cancel the booking.", e))
    }
}
