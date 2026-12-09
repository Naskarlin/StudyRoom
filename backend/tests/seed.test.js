// Checks that `node seed.mjs` creates the same data every time (reproducible backend).
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { before, test } from 'node:test';
import assert from 'node:assert/strict';
import { initializeApp, deleteApp } from 'firebase/app';
import { connectAuthEmulator, getAuth, signInWithEmailAndPassword } from 'firebase/auth';
import { initializeApp as initAdmin } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';

const seedData = JSON.parse(readFileSync(new URL('../seed-data.json', import.meta.url), 'utf8'));
const seedScript = new URL('../seed.mjs', import.meta.url).pathname;
const runSeed = () => execFileSync('node', [seedScript], { env: process.env, stdio: 'pipe' });

let db;
before(async () => {
  // Start from an empty database, as on a fresh machine.
  await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/demo-studyroom/databases/(default)/documents`, { method: 'DELETE' });
  db = getFirestore(initAdmin({ projectId: 'demo-studyroom' }, 'seed-test'));
  runSeed();
  runSeed(); // running it twice must not fail or duplicate anything
});

test('seed creates every room from seed-data.json', async () => {
  const rooms = await db.collection('rooms').get();
  assert.deepEqual(rooms.docs.map((d) => d.id).sort(), Object.keys(seedData.rooms).sort());
  const a101 = (await db.doc('rooms/a101').get()).data();
  assert.equal(a101.capacity, 4);
  assert.deepEqual(a101.equipment, ['Whiteboard']);
});

test('seed creates exactly 2 test users with profiles', async () => {
  assert.equal(seedData.users.length, 2);
  for (const u of seedData.users) {
    const profile = (await db.doc(`users/${u.uid}`).get()).data();
    assert.equal(profile.email, u.email);
    assert.equal(profile.name, u.name);
  }
});

test('both test users can log in to the Auth emulator', async () => {
  const app = initializeApp({ apiKey: 'demo-key', projectId: 'demo-studyroom' }, 'seed-login');
  const auth = getAuth(app);
  connectAuthEmulator(auth, `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}`, { disableWarnings: true });
  for (const u of seedData.users) {
    const cred = await signInWithEmailAndPassword(auth, u.email, u.password);
    assert.equal(cred.user.uid, u.uid);
  }
  await deleteApp(app);
});

test('seed refuses to run without emulator environment variables', () => {
  const env = { ...process.env };
  delete env.FIRESTORE_EMULATOR_HOST;
  delete env.FIREBASE_AUTH_EMULATOR_HOST;
  assert.throws(() => execFileSync('node', [seedScript], { env, stdio: 'pipe' }));
});
