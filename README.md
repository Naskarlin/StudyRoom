# StudyRoom
Android app for university students to find and book study rooms

## Project setup

| Setting | Value |
|---|---|
| Package name / application ID | `com.studyroom.app` |
| Language | Kotlin |
| UI | Jetpack Compose |
| Build scripts | Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`) |
| Minimum SDK | API 26 (Android 8.0) |

To open the project: clone this repository, then in Android Studio choose **File → Open** and select the project folder.

## Local backend (Firebase Emulator Suite) — used by debug builds

The whole backend runs on your computer, with the same data every time. **Debug builds connect to it automatically; release builds use the real Firebase project.**

| File | What it is |
|---|---|
| `firebase.json`, `.firebaserc` | Emulator configuration (Auth 9099, Firestore 8080, Emulator UI 4000), project `demo-studyroom` |
| `firestore.rules`, `firestore.indexes.json` | Security rules and indexes (also deployed to the real project) |
| `backend/seed-data.json` | Seed data: 5 rooms and 2 test users |
| `backend/seed.mjs` | Writes the seed data into the emulators (refuses to run against anything else) |
| `app/.../data/FirebaseSetup.kt` | Debug → emulators, release → cloud |

**Run it** (needs Node.js 22 and Java 21+):
```bash
cd backend
npm ci              # first time only
npm run emulators   # starts the emulators and loads the seed data; Ctrl+C stops (data is not kept)
```
Then run the app (debug) from Android Studio on the **Android emulator**. Emulator UI: <http://localhost:4000>.

**Test users (emulator only, not real accounts):**
| Email | Password |
|---|---|
| `anna@studyroom.test` | `test1234` |
| `ben@studyroom.test` | `test1234` |

**Physical phone instead of the Android emulator:** connect it with USB, run `adb reverse tcp:8080 tcp:8080` and `adb reverse tcp:9099 tcp:9099`, and build with `-Pstudyroom.emulatorHost=127.0.0.1` (or put `studyroom.emulatorHost=127.0.0.1` in `~/.gradle/gradle.properties`). To make a debug build use the cloud project instead, set `studyroom.useEmulator=false`.

## Firebase setup (each developer, once)

The app uses **Firebase Authentication** (email/password) and **Cloud Firestore**. The connection file `app/google-services.json` is **not in Git** (it is listed in `.gitignore`), so every developer downloads their own copy.

**Project owner (once):**
1. Open <https://console.firebase.google.com> → **Add project** → name it `StudyRoom` (Google Analytics is not needed).
2. **Add app → Android**. Package name: `com.studyroom.app`. Nickname: `StudyRoom`. SHA-1 is not needed for email/password login.
3. **Build → Authentication → Get started → Sign-in method → Email/Password → Enable**.
4. **Build → Firestore Database → Create database** → choose a location near you → **Start in production mode**.
5. **Firestore Database → Rules**: replace everything with the contents of [`firestore.rules`](firestore.rules) and click **Publish**. Without this step the app cannot read or write anything, because production mode denies everything. Repeat this whenever `firestore.rules` changes.
6. **Project settings → Users and permissions**: add each teammate so they can download the file too.

**Every developer:**
1. **Project settings → Your apps → StudyRoom (Android) → Download `google-services.json`**.
2. Put it in the `app/` folder: `StudyRoom/app/google-services.json`.
3. In Android Studio: **File → Sync Project with Gradle Files**, then Run.
4. Never commit this file. `git status` must not list it.

Without the file the build fails with *"File google-services.json is missing"*. CI uses a placeholder (`ci/placeholder-google-services.json`) that only lets the code compile; it connects to no project.

## How the app works

### Accounts (Firebase Authentication)
| Part | File | What it does |
|---|---|---|
| Repository | `data/AuthRepository.kt`, `data/FirebaseAuthRepository.kt` | Register (creates the Auth account and `users/{uid}`), log in, log out, current user. Turns Firebase errors into readable messages. |
| Validation | `ui/auth/AuthValidator.kt` | Checks the input before calling Firebase: name not empty, valid email, password at least 6 characters, passwords match. |
| ViewModel | `ui/auth/AuthViewModel.kt` | Runs validation, calls the repository, holds `isLoading` / `errorMessage` / `isSuccess`. |
| Screens | `ui/auth/LoginScreen.kt`, `ui/auth/RegisterScreen.kt` | Forms with a loading spinner and error text. |
| Navigation | `navigation/AppNavGraph.kt` | Starts on **Rooms** if Firebase still has a logged-in user, otherwise on **Login**. After login/register/logout the previous screens are removed from the back stack. |

Firebase keeps the logged-in user on the device, so the user stays logged in after the app is closed.

### Rooms
`data/RoomRepository.kt` / `data/FirestoreRoomRepository.kt` read the `rooms` collection. `ui/rooms/RoomsViewModel.kt` exposes one of four states (Loading, Empty, Error with **Try again**, Success), and `ui/rooms/RoomsScreen.kt` shows each room's name, building and capacity. Tapping a room opens Room Detail with its id (`room_detail/{roomId}`).

### Booking
| Part | File | What it does |
|---|---|---|
| Model | `data/Booking.kt` | Booking id `{roomId}_{date}_{slot}` (e.g. `a101_2026-12-16_10`), slots 8–19 (08:00–20:00) |
| Repository | `data/BookingRepository.kt`, `data/FirestoreBookingRepository.kt` | **Availability**: reads the 12 slot documents of the day by id (never lists other users' bookings). **Book**: a Firestore *transaction* creates the document only if it does not exist yet, so two users cannot book the same slot. **My bookings**: `where("userId", "==", me)`, sorted in the app. **Cancel**: deletes the document. |
| Room Detail | `ui/rooms/RoomDetailViewModel.kt`, `ui/rooms/RoomDetailScreen.kt` | Room info and equipment, date chips (today + 13 days), 12 slots: Free / Booked (greyed out, no name shown) / Past (today's started hours). Select a free slot → **Book**. Success or error message, then the slots refresh. |
| My Bookings | `ui/mybookings/MyBookingsViewModel.kt`, `ui/mybookings/MyBookingsScreen.kt` | The user's bookings sorted by date and time, "You have no bookings" when empty, **Cancel** with a confirmation dialog. |

The My Bookings query uses a single equality filter and sorts in the app, so **no composite Firestore index is needed**.

### Firestore data
| Collection | Document ID | Fields | Who writes it |
|---|---|---|---|
| `users` | the user's Auth uid | `name` (string), `email` (string), `createdAt` (timestamp) | the app, at registration |
| `rooms` | short room id, e.g. `a101` | `name` (string), `building` (string), `capacity` (number), `equipment` (array of strings) | the project owner, in the Firebase console |
| `bookings` | `{roomId}_{date}_{slot}` | `roomId`, `roomName`, `userId`, `date` (`yyyy-MM-dd`), `slot` (number 8–19), `createdAt` (timestamp). No name or email. | the app, when booking; deleted when cancelled |

### Security rules (`firestore.rules`)
Every rule needs a signed-in user; anything not listed is denied.
- `users/{uid}`: read, create and update only your own document (createdAt cannot change); no deletes.
- `rooms`: read-only.
- `bookings`: **get** one booking by id is allowed (to see whether a slot is taken); **list** only your own (`userId == your uid`); **create** only for yourself, with exactly the 6 fields, id `{roomId}_{date}_{slot}`, slot 8–19, server time, and an existing room; **update** never (this also blocks double-booking: writing to an existing id is an update); **delete** only your own.

Firestore rules cannot hide single fields, so bookings never contain names or emails.

### Adding the sample rooms (project owner, once)
The app cannot write rooms (the security rules make them read-only), so add them in the console:
**Firestore Database → Data → Start collection** → Collection ID `rooms`, then for each row below **Add document** with that **Document ID** and these fields (type `string` unless noted; `capacity` is type `number`; `equipment` is type `array` with one `string` per item).

| Document ID | name | building | capacity | equipment |
|---|---|---|---|---|
| `a101` | Room A101 | Main Building | 4 | Whiteboard |
| `a102` | Room A102 | Main Building | 6 | Whiteboard, TV screen |
| `b201` | Room B201 | Science Building | 8 | Projector, Whiteboard |
| `b202` | Room B202 | Science Building | 2 | Desk lamp |
| `lib1` | Library Room 1 | Library | 10 | Projector, Whiteboard, Video conferencing |

## Building and testing from the command line

The project needs **JDK 25** (set in `gradle/gradle-daemon-jvm.properties`) and the Android SDK (platform 37).

```bash
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs the unit tests in app/src/test
```

## Testing the security rules

`backend/tests/rules.test.js` checks every rule above, and `backend/tests/seed.test.js` checks that the seed data is created the same way every time and that both test users can log in. Both run against the **local emulators** (no real project, no internet login). Needs Node.js 22 and Java 21+.

```bash
cd backend
npm ci      # first time only
npm test
```

## Continuous integration

GitHub Actions (`.github/workflows/android-ci.yml`) runs two jobs on every pull request and on every push to `main`:
- **build**: `./gradlew assembleDebug testDebugUnitTest`, after copying the placeholder `google-services.json`
- **backend**: the security rules and seed tests above, in the emulators

The result appears as a check on the pull request. If tests fail, the test report can be downloaded from the workflow run under **Artifacts**.
