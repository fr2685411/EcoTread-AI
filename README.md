# EcoTread AI

**Non-Exhaust Brake & Tire Micro-Particulate Emission Tracker and Road Surface Inspection HUD** for Android, built for **ENIGMA 2.0 Problem Statement EN2-37** using Jetpack Compose, **OpenStreetMap (`osmdroid`)**, **Firebase AI Logic (Gemini)**, **Firebase Auth**, and **Cloud Firestore**.

---

## Key Features

- **Drive HUD (`DriveHudScreen`):**
  - Captures 3-axis smartphone linear acceleration (`X` lateral cornering, `Y` longitudinal braking/acceleration, `Z` vertical road jolts) and GPS speed/distance telemetry via `LiveTelemetryCollector`.
  - Supports **Live Drive**, **Walk & Stop Test**, and a calibrated **Jaipur Corridor Replay** (`JaipurDemoPreset`).
  - Tracks cumulative brake pad and tire tread wear with safety-first certified service inspection alerts (`>= 70–75%` thresholds).
- **Live OpenStreetMap (`LiveMapScreen` + `osmdroid`):**
  - Renders live **OpenStreetMap (`MAPNIK`)** and **OpenTopoMap (`OpenTopo`)** street/topographic tiles with adaptive dark-mode inversion — **no `MAPS_API_KEY` or Google Cloud billing required**.
  - Displays the active vehicle marker, live recorded route polylines, municipal hazard zones & priority pins (`P1`–`P4`), sharp-turn/hairpin markers, and Overpass + Open-Meteo road surface, traffic flow, and weather-grip overlays (`LiveRoadConditionRepository`).
  - Includes corridor quick-jump presets (Nahargarh Hairpins, Jaipur Tonk/NH-48, Khandala Bor Ghat, Kalhatty 36-Bend, Nandi Hills Loops) and deep-link sharing (`https://` App Links & `ecotread://open`).
- **EN2-37 AI Physics & Safety Engine (`En237AiEngine`):**
  - Filters false-positive stationary/speed-breaker spikes, models kinetic braking energy dissipation ($E = \frac{1}{2} m (v_{\text{start}}^2 - v_{\text{end}}^2)$), and estimates brake/tire $\text{PM}_{2.5}$, $\text{PM}_{10}$, and resuspended road dust in milligrams across ICE, Hybrid, and EV powertrains.
  - Uses Firebase AI Logic with App Check attestation (no client-side Gemini API key required), plus Search-grounded local AQI context and custom vehicle spec lookup.
- **Trip History & Municipal Risk Matrix (`TripHistoryScreen`, `RiskMatrixScreen`):**
  - Stores analyzed trips and geo-tagged municipal defect tickets (`OPEN` → `DISPATCHED` → `RESOLVED` with terminal lock) in Cloud Firestore, with civic jurisdiction routing (`JDA`, `JMC`, `NHAI`).
  - Works seamlessly in **Guest Mode** (local DataStore) and automatically migrates offline guest trips upon sign-in (Google Sign-In via Credential Manager or Mobile OTP).
- **Route Safety Rating, Bumpers/Potholes/Sharp Turns & Traffic Optimization (`RouteSafetyAnalyzer`):**
  - Classifies 3-axis road anomalies into **Potholes**, **Speed Bumpers**, **Sharp Turns**, and **Traffic Optimization Spots** (stop-and-go congestion bottlenecks) and computes a **Route Safety Tier** (`Safe Route`, `Moderate Caution`, `Hazardous Route`, `Dangerous Route`) across Drive HUD, Live Map, Trip Reports, and Municipal Risk Matrix.
- **Accident Crash Guard & Quick Emergency SOS (`CrashGuardDetector`, `CrashSosAlertDialog`):**
  - Monitors high G-force multi-axis impact spikes while driving, opens a 15-second cancelable SOS countdown with live GPS coordinates + Google Maps link, supports saved emergency contacts, and offers 1-tap `112` calling & SMS/share dispatch.
- **3D Forensic Accident Physics & Free Drive Lab (`3D Lab` / `Accident3DForensicScreen`):**
  - Renders a realistic **Three.js WebGL 3D urban test circuit** (4-way signalized intersection, lit city towers, overhead proving-ground gantry, speed breaker, cones & hazard crater) with real web-sourced `.glb` models (**Three.js Ferrari GLB + Quaternius CC0 Smartphone GLB**, Draco WASM, PBR shadows, X-Ray cabin, tire skid trails).
  - Supports **Fullscreen Landscape** cockpit mode with all controls overlaid, an interactive **`FREE DRIVE`** scenario with Steering/Gas/Brake/Reverse/Cruise Speed controls, **Real-Time `LIVE SENSOR`** handheld/vehicle IMU positioning, and 3 pre-built crash reconstructions.
- **Reliable Background Drive Tracking (`DriveTrackingService` + `TelemetryRuntimeHolder`):**
  - App-scoped sensor pipeline with CPU `PARTIAL_WAKE_LOCK`, Android 14+ foreground service types, Pause/Resume/Stop controls in a live persistent notification, and battery optimization exemption shortcut.
- **Theme Studio & Vehicle Garage:**
  - Supports `DARK`, `AMOLED`, `LIGHT`, and `SYSTEM` display modes plus 7 HUD accent palettes (`EMERALD_HUD`, `CYAN_PULSE`, `AMBER_SPORT`, `COBALT_EV`, `VIOLET_TURBO`, `CRIMSON_GT`, `MATERIAL_YOU`) synced across devices.
  - Includes an Indian Vehicle Catalog (`IndianVehicleCatalog`) covering 2-wheelers, e-rickshaws, hatchbacks, sedans, SUVs, and EVs.

---

## Tech Stack

- **UI & Architecture:** Kotlin, Jetpack Compose, Material 3, Navigation Compose, Lifecycle ViewModel + StateFlow, DataStore Preferences
- **Mapping & Road Intelligence:** `org.osmdroid:osmdroid-android:6.1.20` (OpenStreetMap), Fused Location Provider (`play-services-location`), Overpass API, Open-Meteo API
- **Backend & AI:** Firebase BOM `35.1.0` (`firebase-ai`, `firebase-auth`, `firebase-firestore`, `firebase-appcheck`), AndroidX Credential Manager + Google ID
- **Build & Tooling:** Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`, `minSdk 24`, `targetSdk 36`, `compileSdk 36.1`

---

## Project Structure

```text
EcoTread-AI/
├── app/src/main/java/com/example/
│   ├── MainActivity.kt                  # App shell, Auth gate, Navigation & Deep Links
│   ├── data/
│   │   ├── ai/En237AiEngine.kt          # Gemini EN2-37 physics, AQI & vehicle grounding
│   │   ├── firebase/TripRepository.kt   # Firestore CRUD, batch writes & guest migration
│   │   ├── model/                       # Telemetry, RoadCondition & IndianVehicle models
│   │   ├── network/LiveRoadConditionRepository.kt # Overpass + Open-Meteo overlays
│   │   ├── prefs/AppPreferencesStore.kt # Local DataStore prefs & offline guest cache
│   │   └── sensor/LiveTelemetryCollector.kt # Accelerometer + GPS telemetry recorder
│   ├── navigation/
│   │   ├── AppLinks.kt                  # HTTPS App Links & ecotread:// URI parser/builder
│   │   └── OsmMapHelper.kt              # osmdroid cache setup, tile styles & markers
│   ├── security/AppCheckConfig.kt       # Firebase App Check (Debug / reCAPTCHA)
│   └── ui/
│       ├── EcoTreadViewModel.kt         # State management & cloud sync coordinator
│       ├── auth/                        # AuthScreen & Google/OTP Credential helper
│       ├── components/                  # MapLayersSheet, MapSupportSheets, Garage, Charts
│       ├── screens/                     # DriveHud, LiveMap, TripHistory, RiskMatrix
│       └── theme/                       # Color, Type & AMOLED/Material You Theme
├── app/src/test/java/com/example/       # JVM & Robolectric unit tests
├── firebase-blueprint.json              # Firestore entity & collection schema
├── firestore.rules                      # Owner-scoped strict Firestore security rules
├── firestore.test.js                    # Firestore emulator rules test suite
└── CONTEXT.md                           # AI Studio ↔ Antigravity relay handoff context
```

---

## Firestore Data Model

Defined in [`firebase-blueprint.json`](firebase-blueprint.json) and enforced by [`firestore.rules`](firestore.rules):

- `/users/{userId}` — `UserProfileRecord` (driver profile, active vehicle, wear baseline, custom vehicle JSON, synced theme/accent preferences)
- `/users/{userId}/trips/{tripId}` — `TripRecord` (EN2-37 emissions breakdown, wear deltas, eco/road scores, coaching tips, optional AQI context)
- `/users/{userId}/hazards/{hazardId}` — `MunicipalHazardRecord` (geo-tagged defect tickets linked to `tripId`, priority `P1`–`P4`, civic agency, `OPEN`/`DISPATCHED`/`RESOLVED` workflow)

---

## Setup & Running

### 1. Google AI Studio Build Mode (Recommended)
Google AI Studio provisions the Android SDK and injects `google-services.json` automatically. Pull `main`, build, and run directly — no `MAPS_API_KEY` or client-side Gemini API key is needed.

### 2. Local Android Studio / Gradle Setup
1. Install **Android SDK** (`compileSdk 36`, `targetSdk 36`, `minSdk 24`) and **JDK 21**.
2. Place your Firebase `google-services.json` inside `app/` (excluded from Git via `.gitignore`).
3. Build and run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```
   *(On Windows without a generated `gradlew.bat`, open the project in Android Studio or run with Gradle 9.3.1+.)*

### 3. Firestore Rules Emulator Tests
Configure the Firestore emulator (`127.0.0.1:8085` in [`firebase.json`](firebase.json)) and run [`firestore.test.js`](firestore.test.js) with `@firebase/rules-unit-testing`:
```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## AI Studio ↔ Antigravity Relay

This repository uses [`CONTEXT.md`](CONTEXT.md) to hand off architecture state, recent changes, and next tasks between Google AI Studio Build mode and Google Antigravity on the `main` branch.
