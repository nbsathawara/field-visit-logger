# Field Visits - Offline-First Android App

An offline-first Android application designed for field agents visiting small shops throughout the day. Built with **Kotlin, Jetpack Compose, Material 3, and Room Database**, this app guarantees **zero data loss** when logging visits in areas with poor, lost, or intermittent network coverage.

---

## 📱 How to Run

### Command Line
Build the debug APK:
```bash
./gradlew assembleDebug
```

Run unit tests:
```bash
./gradlew test
```

### Android Studio
1. Open the project folder in **Android Studio**.
2. Select an emulator or connected Android device (Android 7.0+ / API 24+).
3. If upgrading/testing after major changes, uninstall any existing build from the device to clear cached DEX splits.
4. Press **Run** (`Shift + F10`) or click the green Play button.

---

## 🚀 Key Features

### 1. Animated Splash Screen & App Branding
- **Custom Launcher Icon**: Adaptive vector icon featuring a Storefront and a Verified Checkmark Location Badge.
- **Animated Splash Screen**: Full-screen gradient splash (`SplashScreen.kt`) with brand logo scaling animation before smoothly navigating to Today's Visits.

### 2. Today's Visits Screen
- **Visits Overview & Summary**: Displays all visits logged today with shop name, outcome badge, timestamp, multi-line notes, shop photo thumbnail, and real-time sync status.
- **Sync Status Badges**:
  - `Synced` (Green checkmark icon)
  - `Pending Sync` (Orange hourglass icon)
  - `Syncing...` (Animated progress indicator)
  - `Sync Failed` (Red warning icon + **Retry** button)
- **Live Network Signal Simulator**: Embedded signal toggle bar (`Online`, `Offline`, `Intermittent`, `Server Error`) to test offline visit logging, failed sync states, and manual/auto retries without altering system network settings.

### 3. Log Visit Form & Persistent Shop Front Photos
- Form with validation for **Shop Name**, **Visit Outcome** ("Sale Made", "Follow-up Required", "Closed / Unavailable", "No Interest"), and **Notes**.
- **Permanent Image Storage (`ImageStorageHelper`)**: Picked shop front photos are automatically copied into the app's internal storage (`filesDir/visit_photos/photo_<UUID>.jpg`). Photos remain 100% accessible offline across app restarts.

### 4. Offline Persistence & Sync Engine
- **Room Database (`FieldVisitsDatabase`)**: Visits are saved locally to SQLite disk before any network request is attempted.
- **`VisitRepository` & `FakeSyncApi`**: Manages state transitions (`PENDING` ➔ `SYNCING` ➔ `SYNCED` / `FAILED`), automatic retry on network recovery, and manual batch sync execution.

---

## 🧪 Unit Tests

Unit test suite in `VisitSyncTest.kt` verifies core repository and sync engine logic:
- **Online Sync**: Logging a visit while online saves locally and updates status to `SYNCED`.
- **Offline Resilience**: Logging a visit while offline saves locally and marks status as `FAILED` without data loss.
- **Network Recovery & Retry**: Retrying sync after network recovers transitions pending/failed visits to `SYNCED`.

Run unit tests with:
```bash
./gradlew testDebugUnitTest
```

---

## 🛠️ Tech Stack & Architecture
- **Language**: Kotlin 2.2
- **Build System**: Android Gradle Plugin 9.5 & KSP (Kotlin Symbol Processing)
- **UI Toolkit**: Jetpack Compose with Material 3 & Edge-to-Edge support
- **Local Persistence**: Room Database 2.8.5 (`VisitDao`, `VisitEntity`)
- **Image Loading**: Coil (`coil-compose`)
- **Concurrency**: Kotlin Coroutines & StateFlow
- **Navigation**: Jetpack Navigation Compose

---

## Demo
[Watch the screen recording](https://github.com/nbsathawara/field-visit-logger/blob/main/docs/field-visit-logger-demo.mp4)

---

## 🔮 What I Would Do Next
1. **WorkManager Integration**: Implement WorkManager background workers with `NetworkType.CONNECTED` constraint to automatically retry pending syncs when the app is closed or after a device reboot.
2. **Real REST API Client**: Replace `FakeSyncApi` with a Retrofit or Ktor HTTP client targeting a production REST API.
3. **Photo Compression & Cloud Storage**: Compress shop front photos prior to upload to Cloud Storage (e.g. AWS S3 / Firebase Storage) and save CDN URLs in the backend record.
4. **Offline Conflict Resolution**: Implement vector clocks / server timestamps for multi-device sync conflict resolution.
