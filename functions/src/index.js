// Cloud Functions for StudyRoom.
//
// decideBooking runs on the server every time a booking document is created,
// changed or deleted. The app can only write bookings with status "Pending"
// (see firestore.rules); this function is the only place that sets
// "Confirmed" or "Rejected".
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import { logger } from 'firebase-functions';
import { onDocumentWritten } from 'firebase-functions/v2/firestore';
import { decideRequests, releaseBookings, STATUS } from './decision.js';

initializeApp();
const db = getFirestore();

export const decideBooking = onDocumentWritten('bookings/{bookingId}', async (event) => {
  const bookingId = event.params.bookingId;
  const before = event.data?.before?.exists ? event.data.before.data() : null;
  const after = event.data?.after?.exists ? event.data.after.data() : null;

  if (!after) {
    // Deleted (cancelled): free its hours if it was confirmed.
    if (before?.status === STATUS.CONFIRMED) await releaseRoomHours(before.roomId, bookingId);
    logger.info('booking cancelled', { bookingId, roomId: before?.roomId, previousStatus: before?.status });
    return;
  }

  // Our own Confirmed/Rejected writes also trigger this function: nothing to do then.
  if (after.status !== STATUS.PENDING) return;

  await decidePendingRequests(after.roomId, after.date);
});

/**
 * Decides every pending request of one room and date in ONE transaction.
 *
 * The transaction reads the room document and writes it back. Firestore lets only
 * one such transaction per room succeed at a time and retries the others, so
 * simultaneous requests are decided one after another, in the fixed order of
 * decideRequests(): earliest requestedAt first, then smallest id.
 */
export async function decidePendingRequests(roomId, date) {
  const roomRef = db.doc(`rooms/${roomId}`);
  const pendingQuery = db.collection('bookings')
    .where('roomId', '==', roomId)
    .where('date', '==', date)
    .where('status', '==', STATUS.PENDING);

  const result = await db.runTransaction(async (tx) => {
    const roomSnap = await tx.get(roomRef);
    const pendingSnap = await tx.get(pendingQuery);
    if (pendingSnap.empty) return null; // another run already decided them

    const requests = pendingSnap.docs.map((doc) => ({
      id: doc.id,
      userId: doc.get('userId'),
      startHour: doc.get('startHour'),
      endHour: doc.get('endHour'),
      requestedAtMillis: doc.get('requestedAt')?.toMillis() ?? 0,
    }));
    const { decisions, taken } = decideRequests({
      date,
      requests,
      taken: roomSnap.exists ? roomSnap.get('taken') : {},
      roomExists: roomSnap.exists,
    });

    for (const d of decisions) {
      tx.update(db.doc(`bookings/${d.id}`), {
        status: d.status,
        decisionReason: d.reason,
        decidedAt: FieldValue.serverTimestamp(),
      });
    }
    if (roomSnap.exists) tx.update(roomRef, { taken });
    return { decisions, requests };
  });

  // Log after the transaction succeeded, so a retried attempt is not logged twice.
  for (const d of result?.decisions ?? []) {
    const r = result.requests.find((x) => x.id === d.id);
    logger.info('booking decision', {
      bookingId: d.id,
      roomId,
      date,
      startHour: r.startHour,
      endHour: r.endHour,
      userId: r.userId,
      status: d.status,
      reason: d.reason,
    });
  }
  return result?.decisions ?? [];
}

async function releaseRoomHours(roomId, bookingId) {
  const roomRef = db.doc(`rooms/${roomId}`);
  await db.runTransaction(async (tx) => {
    const roomSnap = await tx.get(roomRef);
    if (!roomSnap.exists) return;
    tx.update(roomRef, { taken: releaseBookings(roomSnap.get('taken'), [bookingId]) });
  });
}
