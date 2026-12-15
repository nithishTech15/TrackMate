# TrackMate

**TrackMate** is a native Android location-tracking and route-playback application written in **Kotlin** using **Realm Kotlin** for local persistence, **WorkManager** for 15-minute background location capture, **RecyclerView** for location history, and the **Google Maps Android SDK** for custom info windows and animated route playback.

---

## Features

1. **Multi-Account Authentication & Gmail-Style User Switcher**
   - **Sign Up & Log In**: Register new accounts with full name, email, and salted SHA-256 hashed passwords stored locally in Realm (`UserEntity`), or log into existing accounts.
   - **Gmail-Style Account Switcher**: Tap the circular initials avatar in the top-right header to open the account switcher bottom sheet, switch immediately between signed-in accounts on the device, add another account, or sign out of an individual account.
   - **Per-User Isolation**: Location history (`LocationRecordEntity`) is queried and displayed strictly for the currently active user.

2. **15-Minute Background Location Tracking & RecyclerView History**
   - **Periodic Background Capture**: Uses `WorkManager` (`PeriodicWorkRequest` on a 15-minute interval) with `FusedLocationProviderClient` and `Geocoder` reverse geocoding to record coordinates, accuracy, address, timestamp, and capture source into Realm.
   - **Manual Check-In**: Includes a **Record Now** floating action button on the History tab to immediately save a location point without waiting 15 minutes.
   - **Live History List**: `RecyclerView` (`ListAdapter` + `DiffUtil`) reacts automatically to Realm updates and lets users delete individual points or tap any stop to inspect it on the map.

3. **Google Maps View & Custom Info Window**
   - **Tap-to-Focus**: Clicking any item in the History `RecyclerView` switches to the **Map** tab, animates the camera to that stop, and opens a custom-designed info window (`CustomLocationInfoWindowAdapter`).
   - **Custom Info Window**: Displays stop number, source badge (`Background (15m)` or `Manual Check-in`), reverse-geocoded address, formatted timestamp, latitude/longitude, accuracy, and active user name.
   - **Fit Route**: Top summary bar displays saved stop count and includes a **Fit Route** button to frame all markers in view.

4. **Animated Location History Playback**
   - **Playback Controls**: Tap the **Playback** button on the Google Map to animate a directional arrow marker chronologically from the logged-in user's oldest saved location to the newest, drawing a live progress polyline along the path.
   - **Interactive Playback HUD**: Includes progress indicator, **Pause / Resume**, **Stop / Done**, and playback speed cycling (`1x`, `2x`, `4x`).

---

## Tech Stack & Dependencies

- **Language**: Kotlin (`2.0.21`)
- **Build System**: Android Gradle Plugin (`8.8.0`), Gradle (`9.6.0`), `compileSdk = 35`, `minSdk = 24`, `targetSdk = 35`, ViewBinding + MultiDex
- **Database**: Realm Kotlin (`io.realm.kotlin:library-base:3.0.0`)
- **Background Work**: AndroidX WorkManager (`androidx.work:work-runtime-ktx:2.10.0`)
- **Maps & Location**:
  - `com.google.android.gms:play-services-maps:19.0.0`
  - `com.google.android.gms:play-services-location:21.3.0`
- **UI & Architecture**: AppCompat (`1.7.0`), Material Components (`1.12.0`), ConstraintLayout (`2.2.0`), RecyclerView (`1.3.2`), Lifecycle Runtime & ViewModel KTX (`2.8.7`), Fragment KTX (`1.8.5`), Activity KTX (`1.9.3`), Coroutines Android (`1.9.0`)

---

## Project Structure

```text
TrackMate/
├── build.gradle.kts                                      # Root Gradle & plugin classpath config
├── settings.gradle.kts                                   # Repositories & module setup
├── gradle/libs.versions.toml                             # Version catalog
└── app/
    ├── build.gradle.kts                                  # App config, ViewBinding, MAPS_API_KEY placeholder
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml                       # Permissions, Maps API key meta-data, activities
        │   ├── java/com/example/trackmate/
        │   │   ├── TrackMateApp.kt                       # Application class; schedules periodic tracking on launch
        │   │   ├── MainActivity.kt                       # Host activity, top bar avatar, bottom nav tab switching
        │   │   ├── data/
        │   │   │   ├── local/
        │   │   │   │   ├── RealmDatabase.kt              # Singleton Realm instance & schema configuration
        │   │   │   │   └── SessionManager.kt             # Active user ID & background tracking toggle prefs
        │   │   │   ├── model/
        │   │   │   │   ├── UserEntity.kt                 # RealmObject for user accounts
        │   │   │   │   ├── LocationRecordEntity.kt       # RealmObject for saved GPS records
        │   │   │   │   └── DomainModels.kt               # Immutable UserAccount & LocationPoint mappers
        │   │   │   └── repository/
        │   │   │       ├── AuthRepository.kt             # Signup, login, switch user, sign-out, account flow
        │   │   │       └── LocationRepository.kt         # Save, observe (DESC), chronological query (ASC), delete
        │   │   ├── location/
        │   │   │   ├── LocationCaptureHelper.kt          # FusedLocationProvider + Geocoder + Realm save helper
        │   │   │   ├── LocationTrackingWorker.kt         # CoroutineWorker executed every 15 minutes
        │   │   │   └── LocationTrackingScheduler.kt      # Enqueues/cancels unique 15m PeriodicWorkRequest
        │   │   ├── ui/
        │   │   │   ├── auth/
        │   │   │   │   └── AuthActivity.kt               # Login, Signup, Add Account & quick-switch UI
        │   │   │   ├── switcher/
        │   │   │   │   ├── AccountSwitcherBottomSheet.kt # Gmail-style account switcher modal
        │   │   │   │   └── AccountSwitcherAdapter.kt     # Adapter for device accounts
        │   │   │   ├── main/
        │   │   │   │   └── MainViewModel.kt              # Shared UI state, Realm flows, capture & navigation events
        │   │   │   ├── history/
        │   │   │   │   ├── LocationHistoryFragment.kt    # Tracking status card, permission flow, RecyclerView
        │   │   │   │   └── LocationHistoryAdapter.kt     # DiffUtil RecyclerView adapter for location stops
        │   │   │   └── map/
        │   │   │       ├── LocationMapFragment.kt        # Google Map markers, route polyline, animated playback
        │   │   │       └── CustomLocationInfoWindowAdapter.kt # Custom Google Map InfoWindowAdapter
        │   │   └── util/
        │   │       ├── AvatarViewHelper.kt               # Circular initials avatar coloring
        │   │       ├── DateTimeUtils.kt                  # Timestamp & coordinate formatters
        │   │       └── SecurityUtils.kt                  # Salted SHA-256 hashing & avatar palette selection
        │   └── res/
        │       ├── drawable/                             # Custom gradients, pills, avatar ring, info window & icons
        │       ├── layout/                               # Activity, fragment, item, bottom sheet & info window XMLs
        │       ├── menu/bottom_nav_menu.xml              # History & Map tabs
        │       └── values/                               # colors.xml, strings.xml, themes.xml
        └── test/java/com/example/trackmate/
            └── SecurityAndFormattingTest.kt              # JVM unit tests for hashing, initials, and formatting
```

---

## Realm Database Schema

Configured in `RealmDatabase.kt` (`trackmate.realm`, schema version `1`):

- **`UserEntity`**
  - `id: String` (`@PrimaryKey`)
  - `fullName: String`
  - `email: String` (`@Index`)
  - `passwordHash: String`
  - `passwordSalt: String`
  - `avatarColorHex: String`
  - `isSignedInOnDevice: Boolean`
  - `createdAt: Long`
  - `lastActiveAt: Long`

- **`LocationRecordEntity`**
  - `id: String` (`@PrimaryKey`)
  - `userId: String` (`@Index`)
  - `latitude: Double`
  - `longitude: Double`
  - `accuracy: Float`
  - `address: String`
  - `source: String` (`"Background (15m)"` or `"Manual Check-in"`)
  - `timestamp: Long` (`@Index`)

---

## Setup & Running

1. **Add Google Maps API Key**
   Open `local.properties` in the project root and add your Google Maps SDK for Android API key:
   ```properties
   MAPS_API_KEY=your_actual_google_maps_api_key
   ```
   `app/build.gradle.kts` injects this value into `AndroidManifest.xml` via `manifestPlaceholders["MAPS_API_KEY"]`.

2. **Sync & Build in Android Studio**
   - Open the project in Android Studio.
   - Click **Sync Project with Gradle Files**.
   - Run the `app` configuration on a physical device or emulator with Google Play services.

3. **Permissions & Testing**
   - Sign up for an account (or create two accounts to test the Gmail-style switcher).
   - Grant foreground location permission (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`), then allow background location (**Allow all the time**) so `LocationTrackingWorker` can record points every 15 minutes.
   - Use **Record Now** on the History tab to save multiple points immediately, tap any `RecyclerView` row to open its custom info window on the Map tab, and tap **Playback** on the map to animate the route.

---

## Unit Tests

JVM unit tests are located at `app/src/test/java/com/example/trackmate/SecurityAndFormattingTest.kt` and cover:
- Salted SHA-256 password hashing and verification
- Initials extraction for multi-word names, single names, and emails
- 5-decimal coordinate formatting

Run via Android Studio or `./gradlew testDebugUnitTest`.

