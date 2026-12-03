# Journet

Journet is an Android social-community app prototype built with Kotlin and Jetpack Compose, with selected feature logic implemented in Python and embedded through Chaquopy. The app brings posts, conversations, groups, search, and profile features together in one mobile experience.

> **Project status:** prototype. Most content and interactions currently use sample data stored in memory or locally on the device; a production server and persistent shared database are not configured.

## Features

- Home feed with post interactions and a post composer
- Communities, groups, group posts, and comments
- Chat inbox with unread indicators, search, pin, mute, and delete actions
- Profiles and profile editing
- Search across sample accounts, groups, and chats
- Notifications, app menu, and light/dark theme support
- Python feature modules for selected app logic, integrated with Kotlin through Chaquopy

## Tech stack

- **Android:** Kotlin, Android SDK, Jetpack Compose, Material 3, Navigation Compose
- **Python:** Python 3.11, embedded in the Android app with Chaquopy
- **Build:** Gradle Kotlin DSL and Gradle version catalog

## Getting started

### Requirements

- Android Studio with Android SDK support
- A compatible JDK for the Gradle wrapper
- Android SDK Platform 37 (as configured in the project)
- An emulator or Android device running Android 7.0 (API 24) or newer

### Open and run

1. Clone this repository and open its root directory in Android Studio.
2. Allow Gradle to sync and install any requested Android SDK components.
3. Select an emulator or connected device and run the `app` configuration.

Alternatively, from the repository root, try:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is normally written under `build/outputs/apk/debug/`.

## Repository layout

```text
.
├── main/
│   ├── AndroidManifest.xml
│   ├── java/com/journet/app/   # Kotlin UI, navigation, and app logic
│   ├── python/                 # Chaquopy Python feature modules
│   ├── res/                    # Android resources and launcher assets
│   └── keepRules/              # Shrinker keep rules
├── test/                       # Local JVM tests
├── androidTest/                # Instrumented Android tests
├── gradle/                     # Wrapper and dependency version catalog
├── build.gradle.kts
└── settings.gradle.kts
```

Generated build products, local SDK configuration, and generated Chaquopy output should not be committed. The root `.gitignore` excludes these going forward.

## Notes

- Sample content and user identities are for development/demo purposes only.
- Some Python modules explicitly use in-memory data and reset when the app process restarts; not all features are connected to a real backend.
- `local.properties` is machine-specific. Android Studio creates it locally; do not commit it.
- Network access is declared in the Android manifest. Configure a real backend and review transport-security settings before production use.

## Contributing

Keep changes focused, avoid committing generated files or machine-specific configuration, and run the relevant Gradle build/tests before opening a pull request.

## License

No license is currently specified. Contact the repository owner before redistributing or reusing this project.
