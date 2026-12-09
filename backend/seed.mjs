// Fills the LOCAL emulators with the seed data in seed-data.json:
// the sample rooms and 2 test users (Auth account + users/{uid} profile).
//
// It refuses to run unless the emulator environment variables are set,
// so it can never write to the real Firebase project.
// Usually started by `npm run emulators`; can also be run alone with `npm run seed`
// while the emulators are running.
import { readFileSync } from 'node:fs';
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';

if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
  console.error('Refusing to seed: FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST must point to the local emulators.');
  process.exit(1);
}

const data = JSON.parse(readFileSync(new URL('./seed-data.json', import.meta.url), 'utf8'));
initializeApp({ projectId: process.env.GCLOUD_PROJECT || 'demo-studyroom' });
const auth = getAuth();
const db = getFirestore();

export async function seed() {
  for (const [id, room] of Object.entries(data.rooms)) {
    await db.doc(`rooms/${id}`).set(room);
  }
  for (const user of data.users) {
    try {
      await auth.createUser({ uid: user.uid, email: user.email, password: user.password, displayName: user.name });
    } catch (e) {
      if (e.code !== 'auth/uid-already-exists') throw e; // already seeded: keep going
    }
    await db.doc(`users/${user.uid}`).set({
      name: user.name,
      email: user.email,
      createdAt: FieldValue.serverTimestamp(),
    });
  }
  console.log(`Seeded ${Object.keys(data.rooms).length} rooms and ${data.users.length} test users:`);
  for (const u of data.users) console.log(`  ${u.email} / ${u.password}`);
}

await seed();

if (process.argv.includes('--keep-running')) {
  console.log('\nEmulators are running with seed data.');
  console.log('Emulator UI: http://localhost:4000   Press Ctrl+C to stop.');
  setInterval(() => {}, 1 << 30); // keep `emulators:exec` alive until Ctrl+C
}
