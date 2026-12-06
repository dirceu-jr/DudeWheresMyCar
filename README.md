# Dude, Where's My Car?

An Android app built with Kotlin and Jetpack Compose to save your parking spot, locate your vehicle on an OpenStreetMap view, and guide you back with live distance, walking time estimates, and a sensor-driven compass radar.

## Features

- **One-Tap Parking Save**: Captures your current GPS coordinates (latitude, longitude, and altitude when available), timestamp, reverse-geocoded street address, and an optional custom note (e.g., floor or spot number).
- **Interactive Map (`osmdroid`)**: Full-screen OpenStreetMap (`MAPNIK`) view showing your live location, your parked car marker, and a connecting route line. Automatically frames both markers when parked and provides quick-focus buttons to center on yourself or your car.
- **Live Compass Radar & Guidance**:
  - Real-time Haversine distance readout (`m` / `km`).
  - Walking time estimate (calculated at ~75 m/min).
  - Animated directional needle using the device's rotation vector sensor (`Sensor.TYPE_ROTATION_VECTOR`) to point toward your car relative to your current heading.
  - Displays elapsed parking duration, saved address, and parking note.
- **External Turn-by-Turn Navigation**: Launches walking navigation via `google.navigation:q=lat,lng&mode=w`, falling back to a standard `geo:` URI for any installed map application.
- **Persistent Parking State**: Saves parking data locally in `SharedPreferences` so it survives app restarts, with a confirmation dialog before clearing (`Found Car`).
- **Material 3 & Edge-to-Edge UI**: Supports light/dark themes and Material You dynamic color on Android 12+.
- **Localized**: Includes string resources for English, Spanish (`es`), French (`fr`), and Portuguese (`pt`).

## Tech Stack

- **Language**: Kotlin (`2.4.20`)
- **UI**: Jetpack Compose & Material 3 (Compose BOM `2026.09.00`)
- **Location & Sensors**: Google Play Services Location (`FusedLocationProviderClient` `21.4.0`), Android `SensorManager` (`TYPE_ROTATION_VECTOR`), and `Geocoder`
- **Maps**: [osmdroid](https://github.com/osmdroid/osmdroid) (`6.1.20`)
- **Build System**: Gradle with Kotlin DSL & Version Catalog (`gradle/libs.versions.toml`), Android Gradle Plugin `9.4.1`

## Requirements

- **Minimum SDK**: Android 7.0 (API 24)
- **Target / Compile SDK**: API 37
- **Java**: JDK 11+
- **Android Studio** or **Gradle CLI** (`./gradlew`)

## Permissions

Declared in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

- `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION`: Required for live GPS tracking, parking coordinate capture, and distance/bearing guidance.
- `INTERNET` & `ACCESS_NETWORK_STATE`: Required by `osmdroid` to fetch OpenStreetMap map tiles and by `Geocoder` to resolve street addresses.

## Project Structure

```text
app/src/main/java/tech/igapo/dudewheresmycar/
├── MainActivity.kt                  # Edge-to-edge UI host, permission launcher, and bottom sheet states
├── data/
│   ├── ParkingRepository.kt         # SharedPreferences persistence backed by StateFlow
│   └── model/
│       └── ParkedLocation.kt        # Parking spot data class
├── location/
│   └── LocationHelper.kt            # Fused location updates, compass azimuth, Geocoder, and math helpers
└── ui/
    ├── MainViewModel.kt             # StateFlows, guidance combiner, formatting, and navigation intents
    ├── components/
    │   └── ParkingDashboard.kt      # TopOverlayBar, UnparkedPromptCard, ParkedGuidanceCard, PermissionCard
    ├── map/
    │   └── MapViewContainer.kt      # Compose AndroidView wrapper for osmdroid MapView & overlays
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

## Getting Started

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd DudeWheresMyCar
   ```

2. Build a debug APK:
   ```bash
   ./gradlew assembleDebug
   ```

3. Install onto a connected device or emulator:
   ```bash
   ./gradlew installDebug
   ```

## Testing

Run local unit tests (including distance, bearing, relative heading, and formatting checks in `LocationMathUnitTest`):

```bash
./gradlew test
```

Run instrumented tests on a connected device or emulator:

```bash
./gradlew connectedAndroidTest
```
