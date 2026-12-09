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

## Building and testing from the command line

The project needs **JDK 25** (set in `gradle/gradle-daemon-jvm.properties`) and the Android SDK (platform 37).

```bash
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs the unit tests in app/src/test
```

## Continuous integration

GitHub Actions (`.github/workflows/android-ci.yml`) runs `./gradlew assembleDebug testDebugUnitTest` on every pull request and on every push to `main`. The result appears as a check on the pull request. If tests fail, the test report can be downloaded from the workflow run under **Artifacts**.
