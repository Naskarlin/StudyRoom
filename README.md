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
| `firebase.json`, `.firebaserc` | Emulator configuration (Auth 9099, Firestore 8080, Functions 5001, Emulator UI 4000), project `demo-studyroom` |
| `functions/` | Cloud Function `decideBooking`: the server decides Confirmed / Rejected |
| `firestore.rules`, `firestore.indexes.json` | Security rules and indexes (also deployed to the real project) |
| `backend/seed-data.json` | Seed data: 5 rooms and 2 test users |
| `backend/seed.mjs` | Writes the seed data into the emulators (refuses to run against anything else) |
| `app/.../data/FirebaseSetup.kt` | Debug → emulators, release → cloud |

**Run it** (needs Node.js 22 and Java 21+):
```bash
npm ci --prefix functions   # first time only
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

## Deploying to the real Firebase project (release builds)

Release builds use the cloud project, so the rules and the Cloud Function must be deployed there:
```bash
npm install -g firebase-tools@15.37.0
firebase login
firebase use --add            # pick your StudyRoom project, alias "prod"
firebase deploy --only firestore:rules,firestore:indexes --project prod
firebase deploy --only functions --project prod
```
**Note:** deploying Cloud Functions requires the Firebase **Blaze (pay-as-you-go)** plan. For a project this small the usage stays within the free quota, but a billing account is needed. Without it, everything still works in the emulators (debug builds).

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

### Bookings: create, read, update, delete (Lab 2)
| Operation | Where | What happens |
|---|---|---|
| **Create** | Rooms → room → form → **Request booking** | New booking with status Pending |
| **Read** | **My bookings** | Live list: room, date, time, purpose, status (and the reason when rejected) |
| **Update** | My bookings → **Edit** → the *same* form, prefilled → **Save changes** | Date, time and purpose change; the booking goes back to Pending for a new server decision |
| **Delete** | My bookings → **Delete** → dialog *"Delete your booking of Room A101 on 2026-12-16, 10:00–12:00 ("Exam prep")? This cannot be undone."* → **Delete** | The document is deleted; the server frees its hours |

**One form for create and edit:** `ui/rooms/RoomDetailScreen.kt` + `RoomDetailViewModel.kt`. Route `room_detail/{roomId}` creates; `room_detail/{roomId}?bookingId={id}` edits (this keeps the app at 5 screens).

**Validation** (`ui/rooms/BookingFormValidator.kt`, errors shown under each field):
1. Purpose: required, 3–100 characters
2. Date: today up to 13 days ahead
3. Start time: chosen, 08:00–19:00, not already started today
4. **Cross-field:** end time after start time
5. **Cross-field:** at most 3 hours
6. **Cross-field:** none of the chosen hours is already confirmed for someone else (your own booking's hours do not count when editing)

**Invalid input never reaches the backend:** `save()` validates first and returns without any Firestore call while a rule fails (tested by counting repository writes). The security rules and the Cloud Function check rules 1 and 3–5 again on the server.

### My bookings: Lab 2 extensions
- **E1 – Search.** The field at the top of *My bookings* filters the list by **room name, purpose or date** (e.g. `library`, `exam`, `12-17`). Upper/lower case and spaces around the text do not matter. The **✕** button clears the search. The logic is plain Kotlin in `ui/mybookings/BookingSearch.kt` (tested in `BookingSearchTest`); the screen only shows `uiState.visibleBookings`.
- **E3 – Empty and no-results states.** With no bookings, the list says *"You have no bookings yet"* and explains how to book a room. When a search hides every booking it says *"No bookings match "chemistry""*, gives search tips and offers **Show all bookings**. Which one is shown is decided by the pure function `bookingListContent()` in `ui/mybookings/BookingListContent.kt` (tested in `BookingListContentTest`).
- **E7 – Statistics header.** Four cards at the top of *My bookings*: **Upcoming** (today or later, Pending or Confirmed), **Pending** (waiting for the server), **Rejected**, and **Hours ahead** (total hours of the upcoming bookings). They are calculated by the pure function `BookingStats.calculate(bookings, today)` in `ui/mybookings/BookingStats.kt` from the signed-in user's live booking list, so they change as soon as a booking is added, decided, edited or cancelled. Cancelling deletes a booking, so it is no longer counted; the search does not change the numbers.

### Booking (decided on the server)
1. The app sends a **request**: a new `bookings` document with `status: "Pending"` (Room Detail → **Book**).
2. The Cloud Function **`decideBooking`** (`functions/src/index.js`) runs on the server for every created, changed or deleted booking. For a Pending request it runs **one Firestore transaction** that reads the room document and all Pending requests of that room and date, decides them, and writes back:
   - **Confirmed** if all its hours are free, and the hours are added to the room's `taken` map;
   - **Rejected** with a `decisionReason` (e.g. "The room is already booked at 11:00–12:00.") if not;
   - `decidedAt` = server time, and a structured log entry `booking decision` (booking, room, date, hours, user, status, reason).
3. The app shows the status live (My Bookings: *Pending – waiting for the server* → *Confirmed* / *Rejected: reason*), and Room Detail greys out taken hours live from the room's `taken` map (which shows *that* an hour is taken, not *who* took it).

**Simultaneous requests are decided deterministically:** the transaction locks the room document, so only one decision per room runs at a time; inside it, requests are decided in a fixed order — **earliest `requestedAt` (server time) first, then the smaller document id**. So exactly one of several overlapping requests is confirmed, always the earliest, whatever order the function runs in.

**The app cannot decide:** the security rules only accept `status: "Pending"` from the app and never `decisionReason`, `decidedAt` or `rooms/*/taken`. Editing a booking (Lab 2) sends it back to Pending for a new decision; cancelling (delete) frees its hours.

The pure decision logic is in `functions/src/decision.js` (no Firebase), so it is unit tested directly.

| App part | File |
|---|---|
| Model | `data/Booking.kt` (`BookingStatus`: Pending, Confirmed, Rejected) |
| Repository | `data/BookingRepository.kt`, `data/FirestoreBookingRepository.kt` (live listeners) |
| Room Detail | `ui/rooms/RoomDetailViewModel.kt`, `ui/rooms/RoomDetailScreen.kt` |
| My Bookings | `ui/mybookings/MyBookingsViewModel.kt`, `ui/mybookings/MyBookingsScreen.kt` |

The My Bookings query uses a single equality filter and sorts in the app, so **no composite Firestore index is needed**.

### Firestore data
| Collection | Document ID | Fields | Who writes it |
|---|---|---|---|
| `users` | the user's Auth uid | `name` (string), `email` (string), `createdAt` (timestamp) | the app, at registration |
| `rooms` | short room id, e.g. `a101` | `name` (string), `building` (string), `capacity` (number), `equipment` (array of strings); `taken` (map date → hour → bookingId) | owner in the console / seed script; **`taken` only by the Cloud Function** |
| `bookings` | automatic id | app: `roomId`, `roomName`, `userId`, `date` (`yyyy-MM-dd`), `startHour`, `endHour` (8–20, 1–3 hours), `purpose`, `status` (`Pending`), `requestedAt`, `createdAt`; server: `status` (`Confirmed`/`Rejected`), `decisionReason`, `decidedAt`. No name or email. | the app (request, edit, delete) and the Cloud Function (decision) |

### Security rules (`firestore.rules`)
Every rule needs a signed-in user; anything not listed is denied.
- `users/{uid}`: read, create and update only your own document (createdAt cannot change); no deletes.
- `rooms`: read-only (including `taken`).
- `bookings`: **read** only your own (single reads and queries); **create** only for yourself, with exactly the app's fields, `status == "Pending"`, valid hours (8–20, end after start, at most 3 hours), purpose 3–100 characters, server times, and an existing room; **update** only your own, only date/time/purpose, back to `Pending` with a new `requestedAt` (room, owner, createdAt and the decision fields cannot be touched); **delete** only your own.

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

## Project documents
| Document | Content |
|---|---|
| [`docs/requirements-traceability.md`](docs/requirements-traceability.md) | Every lab requirement: status, where, evidence |
| [`docs/security-scenarios.md`](docs/security-scenarios.md) | The 11 access-control scenarios and their tests |
| [`docs/templates/`](docs/templates/) | Templates: sprint planning, retrospective, usability test, submission checklist |
| [`docs/labs/`](docs/labs/) | The official lab instructions |

## Building and testing from the command line

The project needs **JDK 25** (set in `gradle/gradle-daemon-jvm.properties`) and the Android SDK (platform 37).

```bash
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs the unit tests in app/src/test
```

## Testing the security rules

| Tests | What they check | Command |
|---|---|---|
| `functions/test/decision.test.js` | 17 unit tests of the decision logic (conflicts, back-to-back, tie-break, order independence, edits, invalid input) | `npm test --prefix functions` |
| `backend/tests/rules.test.js` | Every security rule, including the 3 Lab 3 scenarios S9–S11 (app cannot set Confirmed/Rejected or decision fields) | `cd backend && npm run test:rules` |
| `backend/tests/seed.test.js` | Seed data is created the same way every time; both test users can log in | (part of `test:rules`) |
| `backend/tests/functions.test.js` | The real `decideBooking` function in the Functions emulator: confirm, reject, **6 and 8 simultaneous requests → exactly one Confirmed, the earliest**, edit, cancel, invalid input | `cd backend && npm run test:functions` |

All emulator tests run locally (no real project, no login). Needs Node.js 22 and Java 21+; `cd backend && npm test` runs both emulator suites.

## Continuous integration

GitHub Actions (`.github/workflows/android-ci.yml`) runs two jobs on every pull request and on every push to `main`:
- **build**: `./gradlew assembleDebug testDebugUnitTest`, after copying the placeholder `google-services.json`
- **backend**: the security rules and seed tests above, in the emulators

The result appears as a check on the pull request. If tests fail, the test report can be downloaded from the workflow run under **Artifacts**.
