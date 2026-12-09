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

## Firebase setup (each developer, once)

The app uses **Firebase Authentication** (email/password) and **Cloud Firestore**. The connection file `app/google-services.json` is **not in Git** (it is listed in `.gitignore`), so every developer downloads their own copy.

**Project owner (once):**
1. Open <https://console.firebase.google.com> → **Add project** → name it `StudyRoom` (Google Analytics is not needed).
2. **Add app → Android**. Package name: `com.studyroom.app`. Nickname: `StudyRoom`. SHA-1 is not needed for email/password login.
3. **Build → Authentication → Get started → Sign-in method → Email/Password → Enable**.
4. **Build → Firestore Database → Create database** → choose a location near you → **Start in production mode**.
5. **Firestore Database → Rules**: replace everything with the contents of [`firestore.rules`](firestore.rules) and click **Publish**. Without this step registration fails, because production mode denies every write.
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

### Firestore data
| Collection | Document ID | Fields | Who writes it |
|---|---|---|---|
| `users` | the user's Auth uid | `name` (string), `email` (string), `createdAt` (timestamp) | the app, at registration |
| `rooms` | short room id, e.g. `a101` | `name` (string), `building` (string), `capacity` (number), `equipment` (array of strings) | the project owner, in the Firebase console |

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

## Continuous integration

GitHub Actions (`.github/workflows/android-ci.yml`) runs `./gradlew assembleDebug testDebugUnitTest` on every pull request and on every push to `main`, after copying the placeholder `google-services.json`. The result appears as a check on the pull request. If tests fail, the test report can be downloaded from the workflow run under **Artifacts**.
