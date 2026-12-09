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
  collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp,
  setDoc, updateDoc, where, Timestamp,
} from 'firebase/firestore';

let testEnv;

const ANNA = 'anna-uid';
const BEN = 'ben-uid';

const annaDb = () => testEnv.authenticatedContext(ANNA).firestore();
const benDb = () => testEnv.authenticatedContext(BEN).firestore();
const guestDb = () => testEnv.unauthenticatedContext().firestore();

/** A booking exactly like the app writes it. */
function booking(userId, { roomId = 'a101', date = '2026-12-16', slot = 10 } = {}) {
  return { roomId, roomName: 'Room A101', userId, date, slot, createdAt: serverTimestamp() };
}
const bookingId = ({ roomId = 'a101', date = '2026-12-16', slot = 10 } = {}) => `${roomId}_${date}_${slot}`;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'demo-studyroom',
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

// Fresh data before every test: one room, Anna's profile, and one booking by Ben.
beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'rooms/a101'), { name: 'Room A101', building: 'Main', capacity: 4, equipment: [] });
    await setDoc(doc(db, `users/${ANNA}`), { name: 'Anna', email: 'anna@uni.edu', createdAt: Timestamp.now() });
    await setDoc(doc(db, `bookings/${bookingId({ slot: 14 })}`), {
      roomId: 'a101', roomName: 'Room A101', userId: BEN, date: '2026-12-16', slot: 14, createdAt: Timestamp.now(),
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
  test("anyone signed in can get one booking by id (to see that the slot is taken)", async () => {
    await assertSucceeds(getDoc(doc(annaDb(), `bookings/${bookingId({ slot: 14 })}`)));
  });

  test('getting a free slot id also works (the document just does not exist)', async () => {
    await assertSucceeds(getDoc(doc(annaDb(), `bookings/${bookingId({ slot: 9 })}`)));
  });

  test('signed-out visitors cannot read bookings', async () => {
    await assertFails(getDoc(doc(guestDb(), `bookings/${bookingId({ slot: 14 })}`)));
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

describe('bookings: creating', () => {
  test('a valid booking like the app writes it is allowed', async () => {
    await assertSucceeds(setDoc(doc(annaDb(), `bookings/${bookingId()}`), booking(ANNA)));
  });

  test('cannot book in the name of another user', async () => {
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId()}`), booking(BEN)));
  });

  test('cannot book an already-taken slot (double booking)', async () => {
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId({ slot: 14 })}`), booking(ANNA, { slot: 14 })));
  });

  test('the document id must be {roomId}_{date}_{slot}', async () => {
    await assertFails(setDoc(doc(annaDb(), 'bookings/my-own-id'), booking(ANNA)));
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId({ slot: 11 })}`), booking(ANNA, { slot: 10 })));
  });

  test('slot must be a whole number from 8 to 19', async () => {
    for (const slot of [7, 20]) {
      await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId({ slot })}`), booking(ANNA, { slot })));
    }
    await assertFails(setDoc(doc(annaDb(), 'bookings/a101_2026-12-16_10.5'), booking(ANNA, { slot: 10.5 })));
    await assertSucceeds(setDoc(doc(annaDb(), `bookings/${bookingId({ slot: 8 })}`), booking(ANNA, { slot: 8 })));
    await assertSucceeds(setDoc(doc(annaDb(), `bookings/${bookingId({ slot: 19 })}`), booking(ANNA, { slot: 19 })));
  });

  test('the room must exist', async () => {
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId({ roomId: 'nope' })}`), booking(ANNA, { roomId: 'nope' })));
  });

  test('extra fields (for example the user name or email) are denied', async () => {
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId()}`), { ...booking(ANNA), userEmail: 'anna@uni.edu' }));
  });

  test('missing fields are denied', async () => {
    const { roomName, ...withoutRoomName } = booking(ANNA);
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId()}`), withoutRoomName));
  });

  test('createdAt must be the server time', async () => {
    await assertFails(setDoc(doc(annaDb(), `bookings/${bookingId()}`), { ...booking(ANNA), createdAt: Timestamp.fromMillis(0) }));
  });

  test('signed-out visitors cannot book', async () => {
    await assertFails(setDoc(doc(guestDb(), `bookings/${bookingId()}`), booking(ANNA)));
  });
});

describe('bookings: changing and cancelling', () => {
  test('nobody can update a booking, not even the owner', async () => {
    await assertFails(updateDoc(doc(benDb(), `bookings/${bookingId({ slot: 14 })}`), { slot: 15 }));
    await assertFails(updateDoc(doc(annaDb(), `bookings/${bookingId({ slot: 14 })}`), { userId: ANNA }));
  });

  test('the owner can cancel (delete) their booking', async () => {
    await assertSucceeds(deleteDoc(doc(benDb(), `bookings/${bookingId({ slot: 14 })}`)));
  });

  test("a user cannot cancel another user's booking", async () => {
    await assertFails(deleteDoc(doc(annaDb(), `bookings/${bookingId({ slot: 14 })}`)));
  });
});
