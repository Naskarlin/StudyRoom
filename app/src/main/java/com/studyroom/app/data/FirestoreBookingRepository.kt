package com.studyroom.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/** [BookingRepository] backed by the Firestore collection `bookings`. */
class FirestoreBookingRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : BookingRepository {

    private val bookings get() = db.collection("bookings")

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: error("You are not logged in.")

    /**
     * Reads the 12 possible slot documents of that day by their id.
     * The app never lists other users' bookings; the security rules forbid it.
     */
    override suspend fun getTakenSlots(roomId: String, date: String): Result<Set<Int>> =
        runCatchingWithMessage("Could not load the time slots.") {
            coroutineScope {
                Booking.ALL_SLOTS.map { slot ->
                    async {
                        val doc = bookings.document(Booking.bookingId(roomId, date, slot)).get().await()
                        if (doc.exists()) slot else null
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        }

    /**
     * A transaction reads the slot document and only creates it if it does not exist yet.
     * If two people press Book at the same moment, only one succeeds.
     */
    override suspend fun book(room: Room, date: String, slot: Int): Result<Unit> =
        runCatchingWithMessage("Could not book this slot.") {
            val userId = requireUserId()
            val ref = bookings.document(Booking.bookingId(room.id, date, slot))
            db.runTransaction { transaction ->
                if (transaction.get(ref).exists()) {
                    throw SlotTakenException()
                }
                transaction.set(
                    ref,
                    mapOf(
                        "roomId" to room.id,
                        "roomName" to room.name,
                        "userId" to userId,
                        "date" to date,
                        "slot" to slot,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
        }

    /** Equality filter only, so Firestore needs no extra index; sorting happens here. */
    override suspend fun getMyBookings(): Result<List<Booking>> =
        runCatchingWithMessage("Could not load your bookings.") {
            bookings.whereEqualTo("userId", requireUserId()).get().await()
                .documents
                .map { Booking.fromFirestore(it.id, it.data ?: emptyMap()) }
                .sortedWith(compareBy({ it.date }, { it.slot }))
        }

    override suspend fun cancel(bookingId: String): Result<Unit> =
        runCatchingWithMessage("Could not cancel the booking.") {
            bookings.document(bookingId).delete().await()
            Unit
        }

    private inline fun <T> runCatchingWithMessage(fallback: String, block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: Exception) {
            val slotTaken = e is SlotTakenException || e.cause is SlotTakenException
            val message = if (slotTaken) SlotTakenException.MESSAGE else fallback
            Result.failure(Exception(message, e))
        }

    private class SlotTakenException : Exception(MESSAGE) {
        companion object {
            const val MESSAGE = "Sorry, this slot was just booked by someone else."
        }
    }
}
