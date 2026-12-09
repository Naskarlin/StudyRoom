// Integration tests: the real Cloud Function `decideBooking` running in the Functions emulator.
// Each test writes booking requests and waits for the server's decision.
import { after, before, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore';

let db;
const DATE = '2026-12-16';

before(() => {
  db = getFirestore(initializeApp({ projectId: 'demo-studyroom' }, 'functions-test'));
});

after(async () => {
  await db.terminate();
});

beforeEach(async () => {
  await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/demo-studyroom/databases/(default)/documents`, { method: 'DELETE' });
  await db.doc('rooms/a101').set({ name: 'Room A101', building: 'Main', capacity: 4, equipment: [] });
});

function request(userId, startHour, endHour, extra = {}) {
  return {
    roomId: 'a101', roomName: 'Room A101', userId, date: DATE, startHour, endHour, purpose: 'Study',
    status: 'Pending', requestedAt: FieldValue.serverTimestamp(), createdAt: FieldValue.serverTimestamp(), ...extra,
  };
}

/** Waits until every booking has left "Pending" and returns their data by id. */
async function waitForDecisions(ids, timeoutMs = 30000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    const snaps = await Promise.all(ids.map((id) => db.doc(`bookings/${id}`).get()));
    if (snaps.every((s) => s.exists && s.get('status') !== 'Pending')) {
      return Object.fromEntries(snaps.map((s) => [s.id, s.data()]));
    }
    await new Promise((r) => setTimeout(r, 250));
  }
  throw new Error(`Timed out waiting for the server to decide ${ids.join(', ')}`);
}

async function waitFor(check, timeoutMs = 30000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (await check()) return;
    await new Promise((r) => setTimeout(r, 250));
  }
  throw new Error('Timed out');
}

const takenOf = async () => (await db.doc('rooms/a101').get()).get('taken') ?? {};

test('a free request is Confirmed by the server, with reason, time and room availability', async () => {
  await db.doc('bookings/b1').set(request('anna', 10, 12));
  const { b1 } = await waitForDecisions(['b1']);
  assert.equal(b1.status, 'Confirmed');
  assert.equal(b1.decisionReason, 'Confirmed: 10:00–12:00 was free.');
  assert.ok(b1.decidedAt instanceof Timestamp);
  assert.deepEqual(await takenOf(), { [DATE]: { 10: 'b1', 11: 'b1' } });
});

test('a request overlapping a confirmed booking is Rejected with a reason', async () => {
  await db.doc('bookings/first').set(request('anna', 10, 12));
  await waitForDecisions(['first']);
  await db.doc('bookings/second').set(request('ben', 11, 13));
  const { second } = await waitForDecisions(['second']);
  assert.equal(second.status, 'Rejected');
  assert.equal(second.decisionReason, 'The room is already booked at 11:00–12:00.');
});

test('simultaneous requests (one batch): exactly one Confirmed, the earliest request', async () => {
  // Written in one atomic batch, so all 6 exist before any decision. Request times are
  // deliberately in a different order than the ids and the writing order.
  const ids = ['r1', 'r2', 'r3', 'r4', 'r5', 'r6'];
  const times = [6000, 2000, 5000, 1000, 4000, 3000]; // r4 is the earliest
  const batch = db.batch();
  ids.forEach((id, i) => batch.set(db.doc(`bookings/${id}`),
    request(`user-${id}`, 10, 11, { requestedAt: Timestamp.fromMillis(1_800_000_000_000 + times[i]) })));
  await batch.commit();

  const decided = await waitForDecisions(ids);
  const confirmed = ids.filter((id) => decided[id].status === 'Confirmed');
  assert.deepEqual(confirmed, ['r4']);
  assert.equal(ids.filter((id) => decided[id].status === 'Rejected').length, 5);
  assert.deepEqual(await takenOf(), { [DATE]: { 10: 'r4' } });
});

test('simultaneous requests (separate writes, server time): never more than one Confirmed', async () => {
  const ids = Array.from({ length: 8 }, (_, i) => `p${i}`);
  await Promise.all(ids.map((id) => db.doc(`bookings/${id}`).set(request(`user-${id}`, 14, 16))));
  const decided = await waitForDecisions(ids);
  const confirmed = ids.filter((id) => decided[id].status === 'Confirmed');
  assert.equal(confirmed.length, 1);
  // The winner is the request with the earliest server time (then smallest id).
  const order = [...ids].sort((a, b) =>
    decided[a].requestedAt.toMillis() - decided[b].requestedAt.toMillis() || (a < b ? -1 : 1));
  assert.equal(confirmed[0], order[0]);
});

test('editing a confirmed booking sends it back to Pending and the server decides again', async () => {
  await db.doc('bookings/e1').set(request('anna', 10, 11));
  await waitForDecisions(['e1']);
  await db.doc('bookings/e1').update({ startHour: 15, endHour: 17, status: 'Pending', requestedAt: FieldValue.serverTimestamp() });
  await waitFor(async () => (await db.doc('bookings/e1').get()).get('status') !== 'Pending');
  const e1 = (await db.doc('bookings/e1').get()).data();
  assert.equal(e1.status, 'Confirmed');
  assert.deepEqual(await takenOf(), { [DATE]: { 15: 'e1', 16: 'e1' } }); // 10:00 was given up
});

test('cancelling a confirmed booking frees its hours for the next request', async () => {
  await db.doc('bookings/c1').set(request('anna', 9, 10));
  await waitForDecisions(['c1']);
  await db.doc('bookings/c1').delete();
  await waitFor(async () => Object.keys(await takenOf()).length === 0);
  await db.doc('bookings/c2').set(request('ben', 9, 10));
  const { c2 } = await waitForDecisions(['c2']);
  assert.equal(c2.status, 'Confirmed');
});

test('a request with an invalid time range that bypasses the app is Rejected by the server', async () => {
  // Admin SDK skips the security rules, like a broken or malicious client would try to.
  await db.doc('bookings/bad').set(request('anna', 12, 10));
  const { bad } = await waitForDecisions(['bad']);
  assert.equal(bad.status, 'Rejected');
  assert.equal(bad.decisionReason, 'End time must be after start time.');
});
