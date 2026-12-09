// Tests for ../firestore.rules (Issue #16), run against the local Firestore emulator.
// Run:  npm test   (see README → "Testing the security rules")
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, test } from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  addDoc, collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp,
  setDoc, updateDoc, where, Timestamp,
} from 'firebase/firestore';

let testEnv;

const ANNA = 'anna-uid';
const BEN = 'ben-uid';

const annaDb = () => testEnv.authenticatedContext(ANNA).firestore();
const benDb = () => testEnv.authenticatedContext(BEN).firestore();
const guestDb = () => testEnv.unauthenticatedContext().firestore();

/** A booking request exactly like the app writes it. */
function booking(userId, overrides = {}) {
  return {
    roomId: 'a101', roomName: 'Room A101', userId, date: '2026-12-16',
    startHour: 10, endHour: 12, purpose: 'Group study',
    status: 'Pending', requestedAt: serverTimestamp(), createdAt: serverTimestamp(),
    ...overrides,
  };
}
const BEN_BOOKING = 'bookings/ben-booking';

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'demo-studyroom',
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

// Fresh data before every test: one room, Anna's profile, and one confirmed booking by Ben.
beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'rooms/a101'), { name: 'Room A101', building: 'Main', capacity: 4, equipment: [] });
    await setDoc(doc(db, `users/${ANNA}`), { name: 'Anna', email: 'anna@uni.edu', createdAt: Timestamp.now() });
    await setDoc(doc(db, BEN_BOOKING), {
      roomId: 'a101', roomName: 'Room A101', userId: BEN, date: '2026-12-16', startHour: 14, endHour: 15,
      purpose: 'Exam prep', status: 'Confirmed', decisionReason: 'Confirmed: 14:00–15:00 was free.',
      requestedAt: Timestamp.now(), createdAt: Timestamp.now(), decidedAt: Timestamp.now(),
    });
  });
});

describe('users', () => {
  test('a user can read their own profile', async () => {
    await assertSucceeds(getDoc(doc(annaDb(), `users/${ANNA}`)));
  });

  test("a user cannot read another user's profile", async () => {
    await assertFails(getDoc(doc(benDb(), `users/${ANNA}`)));
  });

  test('signed-out visitors cannot read profiles', async () => {
    await assertFails(getDoc(doc(guestDb(), `users/${ANNA}`)));
  });

  test('registration can create the own profile with name, email, createdAt', async () => {
    await assertSucceeds(setDoc(doc(benDb(), `users/${BEN}`),
      { name: 'Ben', email: 'ben@uni.edu', createdAt: serverTimestamp() }));
  });

  test('cannot create a profile for another uid', async () => {
    await assertFails(setDoc(doc(benDb(), 'users/someone-else'),
      { name: 'Ben', email: 'ben@uni.edu', createdAt: serverTimestamp() }));
  });

  test('cannot create a profile with extra fields', async () => {
    await assertFails(setDoc(doc(benDb(), `users/${BEN}`),
      { name: 'Ben', email: 'ben@uni.edu', createdAt: serverTimestamp(), isAdmin: true }));
  });

  test('cannot create a profile with an empty name', async () => {
    await assertFails(setDoc(doc(benDb(), `users/${BEN}`),
      { name: '', email: 'ben@uni.edu', createdAt: serverTimestamp() }));
  });

  test('a user can update their own name', async () => {
    await assertSucceeds(updateDoc(doc(annaDb(), `users/${ANNA}`), { name: 'Anna K.' }));
  });

  test('a user cannot change createdAt', async () => {
    await assertFails(updateDoc(doc(annaDb(), `users/${ANNA}`), { createdAt: Timestamp.now() }));
  });

  test("a user cannot update another user's profile", async () => {
    await assertFails(updateDoc(doc(benDb(), `users/${ANNA}`), { name: 'Hacked' }));
  });

  test('profiles cannot be deleted', async () => {
    await assertFails(deleteDoc(doc(annaDb(), `users/${ANNA}`)));
  });
});

describe('rooms', () => {
  test('signed-in users can read rooms', async () => {
    await assertSucceeds(getDocs(collection(annaDb(), 'rooms')));
  });

  test('signed-out visitors cannot read rooms', async () => {
    await assertFails(getDoc(doc(guestDb(), 'rooms/a101')));
  });

  test('the app cannot create, change or delete rooms', async () => {
    await assertFails(setDoc(doc(annaDb(), 'rooms/new'), { name: 'X', building: 'Y', capacity: 1, equipment: [] }));
    await assertFails(updateDoc(doc(annaDb(), 'rooms/a101'), { capacity: 99 }));
    await assertFails(deleteDoc(doc(annaDb(), 'rooms/a101')));
  });
});

describe('bookings: reading', () => {
  test('the owner can read their booking', async () => {
    await assertSucceeds(getDoc(doc(benDb(), BEN_BOOKING)));
  });

  test("a user cannot read another user's booking", async () => {
    await assertFails(getDoc(doc(annaDb(), BEN_BOOKING)));
  });

  test('signed-out visitors cannot read bookings', async () => {
    await assertFails(getDoc(doc(guestDb(), BEN_BOOKING)));
  });

  test('a user can list their own bookings (where userId == own uid)', async () => {
    await assertSucceeds(getDocs(query(collection(benDb(), 'bookings'), where('userId', '==', BEN))));
  });

  test('listing all bookings is denied', async () => {
    await assertFails(getDocs(collection(annaDb(), 'bookings')));
  });

  test("listing another user's bookings is denied", async () => {
    await assertFails(getDocs(query(collection(annaDb(), 'bookings'), where('userId', '==', BEN))));
  });
});

describe('bookings: creating a request', () => {
  test('a valid Pending request like the app writes it is allowed', async () => {
    await assertSucceeds(addDoc(collection(annaDb(), 'bookings'), booking(ANNA)));
  });

  test('cannot create a request in the name of another user', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(BEN)));
  });

  test('end time must be after start time (cross-field)', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 12, endHour: 12 })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 12, endHour: 10 })));
  });

  test('times must be whole hours between 08:00 and 20:00, at most 3 hours', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 7, endHour: 9 })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 19, endHour: 21 })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 9, endHour: 13 })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 10.5, endHour: 12 })));
    await assertSucceeds(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 8, endHour: 9 })));
    await assertSucceeds(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { startHour: 17, endHour: 20 })));
  });

  test('purpose must be 3 to 100 characters (same rule as the app form)', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { purpose: 'x'.repeat(101) })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { purpose: 'ab' })));
    await assertSucceeds(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { purpose: 'abc' })));
  });

  test('the room must exist', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { roomId: 'nope' })));
  });

  test('extra fields (for example the user email) are denied', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), { ...booking(ANNA), userEmail: 'anna@uni.edu' }));
  });

  test('missing fields are denied', async () => {
    const { purpose, ...withoutPurpose } = booking(ANNA);
    await assertFails(addDoc(collection(annaDb(), 'bookings'), withoutPurpose));
  });

  test('requestedAt and createdAt must be the server time', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { requestedAt: Timestamp.fromMillis(0) })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { createdAt: Timestamp.fromMillis(0) })));
  });

  test('signed-out visitors cannot create requests', async () => {
    await assertFails(addDoc(collection(guestDb(), 'bookings'), booking(ANNA)));
  });
});

describe('Lab 3 scenarios: only the server decides', () => {
  test('S9: the app cannot create a booking that is already Confirmed or Rejected', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { status: 'Confirmed' })));
    await assertFails(addDoc(collection(annaDb(), 'bookings'), booking(ANNA, { status: 'Rejected' })));
  });

  test('S10: the owner cannot change their own booking to Confirmed or Rejected', async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'bookings/anna-pending'), { ...booking(ANNA), requestedAt: Timestamp.now(), createdAt: Timestamp.now() });
    });
    // Otherwise valid updates (new requestedAt), so only the status check can deny them.
    await assertFails(updateDoc(doc(annaDb(), 'bookings/anna-pending'), { status: 'Confirmed', requestedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(annaDb(), 'bookings/anna-pending'), { status: 'Rejected', requestedAt: serverTimestamp() }));
    // The same update with status Pending is allowed, which proves the status is what is checked.
    await assertSucceeds(updateDoc(doc(annaDb(), 'bookings/anna-pending'), { status: 'Pending', requestedAt: serverTimestamp() }));
  });

  test('S11: the app cannot write decision fields or the room availability map', async () => {
    await assertFails(addDoc(collection(annaDb(), 'bookings'), { ...booking(ANNA), decisionReason: 'ok', decidedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { decisionReason: 'changed' }));
    await assertFails(updateDoc(doc(annaDb(), 'rooms/a101'), { taken: { '2026-12-16': { 10: 'x' } } }));
  });
});

describe('bookings: editing and cancelling', () => {
  test('the owner can edit date, time and purpose; the booking goes back to Pending', async () => {
    await assertSucceeds(updateDoc(doc(benDb(), BEN_BOOKING), {
      date: '2026-12-17', startHour: 9, endHour: 11, purpose: 'Moved', status: 'Pending', requestedAt: serverTimestamp(),
    }));
  });

  test('an edit that keeps status Confirmed is denied (it must be decided again)', async () => {
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { startHour: 9, endHour: 11, requestedAt: serverTimestamp() }));
  });

  test('an edit with end before start is denied', async () => {
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { startHour: 12, endHour: 11, status: 'Pending', requestedAt: serverTimestamp() }));
  });

  test('room, owner and createdAt cannot be changed', async () => {
    const pending = { status: 'Pending', requestedAt: serverTimestamp() };
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { ...pending, roomId: 'b201' }));
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { ...pending, userId: ANNA }));
    await assertFails(updateDoc(doc(benDb(), BEN_BOOKING), { ...pending, createdAt: serverTimestamp() }));
  });

  test("a user cannot edit another user's booking", async () => {
    await assertFails(updateDoc(doc(annaDb(), BEN_BOOKING), { purpose: 'Mine now', status: 'Pending', requestedAt: serverTimestamp() }));
  });

  test('the owner can cancel (delete) their booking', async () => {
    await assertSucceeds(deleteDoc(doc(benDb(), BEN_BOOKING)));
  });

  test("a user cannot cancel another user's booking", async () => {
    await assertFails(deleteDoc(doc(annaDb(), BEN_BOOKING)));
  });
});
