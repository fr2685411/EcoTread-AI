# EcoTread AI — Relay Context & Handoff

> **Relay Workflow Rules**
> 1. Always `git pull origin main` before your first prompt in either Google AI Studio or Antigravity.
> 2. Update this `CONTEXT.md` right before committing and pushing so the next tool has full context.
> 3. Work on `main` (Local mode in Antigravity — avoid worktrees unless merging back into `main` first).
> 4. Always commit and push to `origin/main` after a successful build/run verification.
> 5. Whenever an APK build & verification succeeds, bump `versionCode` and `versionName` in `app/build.gradle.kts` to a distinct version, commit & push to `main`, and publish a GitHub Release (`v<versionName>`) with `EcoTread-AI-v<versionName>-debug.apk` attached.
> 6. **Pre-release secret hygiene check:** Before every `git push` or `gh release create`, verify `git status` and scan staged/tracked files (`git grep`) to ensure no `.env`, `google-services.json`, `debug.keystore`, `*.jks`, `local.properties`, signing passwords, or raw API keys (`AIza...`, `ghp_`, `sk-`, private keys) are tracked. Remember that building a public release APK while `app/google-services.json` is present compiles Firebase client identifiers (`google_api_key`, `google_app_id`, `default_web_client_id`) into `values.xml` inside the APK — ensure Google Cloud API key restrictions (Android app package + SHA-1), Firebase App Check, and `firestore.rules` are enforced, or build without `app/google-services.json` for a keyless Guest-Mode public APK.

---

## 1. What Was Just Completed
**This session (Antigravity):**
- Replaced Google Maps SDK for Android (`play-services-maps`, `maps-compose`, `secrets-gradle-plugin`, and `MAPS_API_KEY` manifest/build placeholders) with **osmdroid (`org.osmdroid:osmdroid-android:6.1.20`)** so the Live Map tab renders live OpenStreetMap street/topographic tiles, vehicle markers, route polylines, hazard circles/pins, and sharp-turn markers with zero `MAPS_API_KEY` or Google Cloud billing required:
  - Added [OsmMapHelper.kt](app/src/main/java/com/example/navigation/OsmMapHelper.kt) (`OsmMapStyle`: `ADAPTIVE`, `STREET`, `TOPO`, `NIGHT`; internal `cacheDir` osmdroid config; pin drawables) and removed obsolete `MapsSetupHelper.kt`.
  - Updated [LiveMapScreen.kt](app/src/main/java/com/example/ui/screens/LiveMapScreen.kt) to host `org.osmdroid.views.MapView` inside Compose `AndroidView` with lifecycle handling (`onResume`/`onPause`/`onDetach`), `MapEventsOverlay` tap selection, active vehicle marker, live route polyline, Overpass road surface & traffic polylines, sharp-turn markers, municipal hazard circles/markers, Jaipur demo overlay, and deep-link pin support.
  - Updated [MapLayersSheet.kt](app/src/main/java/com/example/ui/components/MapLayersSheet.kt) and [MapSupportSheets.kt](app/src/main/java/com/example/ui/components/MapSupportSheets.kt) for OpenStreetMap tile styles (`MAPNIK`, `OpenTopo`, `TilesOverlay.INVERT_COLORS`) and removed `MapsSetupSheet` / `DARK_MAP_STYLE_JSON`.
  - Updated [gradle/libs.versions.toml](gradle/libs.versions.toml), [build.gradle.kts](build.gradle.kts), [app/build.gradle.kts](app/build.gradle.kts), [AndroidManifest.xml](app/src/main/AndroidManifest.xml) (added `ACCESS_NETWORK_STATE`, removed `com.google.android.geo.API_KEY`), [.env.example](.env.example), and [En237ModelTest.kt](app/src/test/java/com/example/En237ModelTest.kt).
- Hardened [TripRepository.kt](app/src/main/java/com/example/data/firebase/TripRepository.kt) by extracting `normalizeRiskPriority(...)` and applying it in both `saveAnalyzedTrip` and `migrateGuestTrip` to guarantee `firestore.rules` `isValidPriority` compliance.
- Added GitHub [README.md](README.md) documenting EcoTread AI features, OpenStreetMap (`osmdroid`) live map, Firestore schema, and build/test setup.
- Fixed `Cumulative Pad & Tire Health` header and `CumulativeWearRow` text wrapping/spacing in [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt), added `onNewIntent` App Check debug token handling in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt), and added `getDebugAppCheckSecret(...)` + in-app App Check diagnostics/`Copy App Check Debug Token` action in [AppCheckConfig.kt](app/src/main/java/com/example/security/AppCheckConfig.kt) and [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt).
- Hardened Firebase startup in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt), [GoogleAuthHelper.kt](app/src/main/java/com/example/ui/auth/GoogleAuthHelper.kt), [TripRepository.kt](app/src/main/java/com/example/data/firebase/TripRepository.kt), and [FirestoreErrorHandler.kt](app/src/main/java/com/example/data/firebase/FirestoreErrorHandler.kt) so the app compiles and launches cleanly into Guest Mode + Live OpenStreetMap even when gitignored `app/google-services.json` is absent locally.
- Fixed narrow-screen text overflow and made layouts responsive using `FlowRow` and `BoxWithConstraints` across [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt), [LiveMapScreen.kt](app/src/main/java/com/example/ui/screens/LiveMapScreen.kt), [TripHistoryScreen.kt](app/src/main/java/com/example/ui/screens/TripHistoryScreen.kt), [RiskMatrixScreen.kt](app/src/main/java/com/example/ui/screens/RiskMatrixScreen.kt), and [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt).
- Added animated cold-start opening splash ([AppSplashOverlay.kt](app/src/main/java/com/example/ui/components/AppSplashOverlay.kt) with radar pulse rings, spring logo, subsystem chips, and sweep progress), smooth `NavHost` tab transitions + live recording indicator dot in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt), and restructured [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt) with a compact cloud sync pill, primary Hero Cockpit above the fold (`Live Drive` / `Jaipur Demo` switcher, collapsible 3-axis oscilloscope drawer), full-width Vehicle Garage card, animated wear bars, and a 3-step quick guide.
- Added context-aware in-app AI Assistant ([AssistantModels.kt](app/src/main/java/com/example/data/model/AssistantModels.kt), [EcoTreadAssistantSheet.kt](app/src/main/java/com/example/ui/components/EcoTreadAssistantSheet.kt), `En237AiEngine.askAppAssistant`, `EcoTreadViewModel.sendAssistantQuery`, and TopAppBar AI Guide button in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt)) with live vehicle/wear/trip/hazard/map context, clickable in-app navigation actions, and on-device fallback guidance, plus unit tests in [En237ModelTest.kt](app/src/test/java/com/example/En237ModelTest.kt).
- Bumped app version to `versionCode = 2`, `versionName = "1.1.0"` in [app/build.gradle.kts](app/build.gradle.kts) for distinct GitHub Release APK publishing (`v1.1.0`).
- Verified `testDebugUnitTest` (17/17 tests passing) and `assembleDebug` locally, and verified live `osmdroid` OpenStreetMap tiles, active vehicle marker, and Drive HUD layout on physical device `RMX5250IN` (`R8W4BA9XORSK9H9X`).
- Audited Git working tree, commit history, `app/build.gradle.kts`, and release APK resources for secret leaks; confirmed `.env`, `app/google-services.json`, `debug.keystore`, and `local.properties` are gitignored and absent from git history, and added Rule 6 (pre-release secret hygiene check) to `CONTEXT.md`.
- Implemented and verified Play Store-grade upgrades 1–6 (bumped to `versionCode = 3`, `versionName = "1.2.0"`):
  1. **Foreground Drive Service & Live Notification** (`DriveTrackingService.kt`, `DriveServiceBridge`, Pause/Resume/Stop controls in `LiveTelemetryCollector.kt` and `DriveHudScreen.kt`, `POST_NOTIFICATIONS` & Android 14+ foreground service types).
  2. **Eco-Tread Score, Smooth Streaks, Badges & Savings** (`EcoScoreModels.kt`, interactive score/savings/badges card on `DriveHudScreen.kt`, streak & tier badges on `TripHistoryScreen.kt`).
  3. **Voice-First AI Coach & Contextual Chips** (`VoiceCoachManager.kt` TTS cues + speech-input mic in `EcoTreadAssistantSheet.kt`, spoken alert toggle, 1-tap *"Ask AI"* chips in `TripReportModalSheet` & `RiskMatrixScreen.kt`).
  4. **Live Map Quick Hazard Reporting, Course-Up & Offline Cache** (`QuickHazardPreset` + `TripRepository.saveQuickHazardReport` + `AppPreferencesStore.saveGuestHazard`, bearing-aligned Course-Up rotation, 1-tap Waze-style quick hazard bar, and `OsmMapHelper.cacheCorridorTiles`).
  5. **Speed-Braking Sparkline, Shareable Eco-Impact Card & Home Widget** (`TripSparklineChart` in `TelemetryCharts.kt`, `EcoShareCardRenderer.kt` + `FileProvider` PNG card share, and `EcoTreadWidgetProvider` glanceable Home Screen widget).
  6. **Persistent Offline Sync Queue & Release Hardening** (`EcoTreadViewModel` persists failed cloud uploads into DataStore offline queue + `ConnectivityManager.NetworkCallback` auto-sync, R8/Proguard rules in `app/proguard-rules.pro` with `isMinifyEnabled = true` / `isShrinkResources = true`).
- Implemented Route Safety Assessment, Road Condition & Traffic Optimization Classification, and Accident Crash Guard SOS (`versionCode = 4`, `versionName = "1.3.0"`):
  - Added [RoadSafetyModels.kt](app/src/main/java/com/example/data/model/RoadSafetyModels.kt) (`RoadSafetyAnalyzer`, `RouteSafetyTier`, `RoadAnomalyType`: Potholes, Speed Bumpers, Sharp Turns, Traffic Optimization Spots) surfaced on [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt), [LiveMapScreen.kt](app/src/main/java/com/example/ui/screens/LiveMapScreen.kt), `TripReportModalSheet` in [ReportAndConfigSheets.kt](app/src/main/java/com/example/ui/components/ReportAndConfigSheets.kt), and [RiskMatrixScreen.kt](app/src/main/java/com/example/ui/screens/RiskMatrixScreen.kt).
  - Added [CrashGuardModels.kt](app/src/main/java/com/example/data/model/CrashGuardModels.kt), [SosEmergencyDispatcher.kt](app/src/main/java/com/example/ui/safety/SosEmergencyDispatcher.kt), [CrashSosDialog.kt](app/src/main/java/com/example/ui/safety/CrashSosDialog.kt), impact detection hooks in [LiveTelemetryCollector.kt](app/src/main/java/com/example/data/sensor/LiveTelemetryCollector.kt), and persisted emergency contact + Crash Guard preferences in [AppPreferencesStore.kt](app/src/main/java/com/example/data/prefs/AppPreferencesStore.kt).
- Added **3D Forensic Accident Physics Lab (`3D Lab` tab)** (`versionCode = 5`, `versionName = "1.4.0"`):
  - Added 80-sample pre-impact black-box sensor buffer (`blackBoxHistory` + `speedKmh`) in [LiveTelemetryCollector.kt](app/src/main/java/com/example/data/sensor/LiveTelemetryCollector.kt) and [AccidentForensicsModels.kt](app/src/main/java/com/example/data/model/AccidentForensicsModels.kt) (`AccidentPhysicsReconstructor`, `ForensicCauseReport`, 4 forensic crash presets including `LIVE_BLACK_BOX`).
  - Added interactive 360°-orbitable GTA-style 3D perspective Canvas simulator in [Accident3DForensicScreen.kt](app/src/main/java/com/example/ui/screens/Accident3DForensicScreen.kt) rendering shaded 3D car body, X-Ray glass cabin, dashboard smartphone mount breakaway projectile trajectory, tire skid trails, 3D force vector arrow, slow-mo timeline scrubber, and forensic brief export, wired into the 5th navigation tab (`ROUTE_FORENSICS`) in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt).
- Upgraded Background Reliability, Multi-Sensor Physics Math, and Realistic WebGL 3D GLB Models (`versionCode = 6`, `versionName = "1.5.0"`):
  - **Background Telemetry Persistence:** Moved `LiveTelemetryCollector` into app-scoped `TelemetryRuntimeHolder`, preserved active recording across `EcoTreadViewModel.onCleared()`, added `PARTIAL_WAKE_LOCK` (`WAKE_LOCK`) inside [DriveTrackingService.kt](app/src/main/java/com/example/data/sensor/DriveTrackingService.kt), and added `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` helper button in [DriveHudScreen.kt](app/src/main/java/com/example/ui/screens/DriveHudScreen.kt).
  - **Precision Multi-Sensor Fusion & Slope Physics:** Integrated `TYPE_GYROSCOPE`, `TYPE_ROTATION_VECTOR` (9-axis world-frame leveling via `ImuPhysicsMath.rotatePhoneToWorldAccel`), and `TYPE_PRESSURE` barometer (altitude/slope grade + downhill potential energy $m g \Delta h$ braking math in `PhysicsEmissionMath`) inside [LiveTelemetryCollector.kt](app/src/main/java/com/example/data/sensor/LiveTelemetryCollector.kt), [TelemetryModels.kt](app/src/main/java/com/example/data/model/TelemetryModels.kt), and [AccidentForensicsModels.kt](app/src/main/java/com/example/data/model/AccidentForensicsModels.kt).
  - **Realistic Three.js WebGL 3D GLB Scene:** Bundled offline Three.js r128 + Draco WASM + web-sourced `car.glb` (Three.js Ferrari, MIT) + `phone.glb` (Quaternius Phone, CC0) in `app/src/main/assets/forensics_3d/` with `scene.html`, served cleanly via local origin interception inside [Accident3DForensicScreen.kt](app/src/main/java/com/example/ui/screens/Accident3DForensicScreen.kt).
- Real-Time Handheld & Device-Position `LIVE SENSOR` Mode in `3D Lab` (`versionCode = 7`, `versionName = "1.5.1"`):
  - Removed the 68 km/h synthetic crash fallback from `AccidentScenarioPreset.LIVE_BLACK_BOX` in [AccidentForensicsModels.kt](app/src/main/java/com/example/data/model/AccidentForensicsModels.kt) and added `LiveDevicePoseState` / `stepLiveDevicePose(...)` using real-time 9-axis `imuYawDeg`/`imuPitchDeg`/`imuRollDeg`, damped linear acceleration hand-motion integration, GPS metric offset, and phone mount breakaway.
  - Added lightweight preview streaming (`startPreviewStreaming` / `stopPreviewStreaming`) in [LiveTelemetryCollector.kt](app/src/main/java/com/example/data/sensor/LiveTelemetryCollector.kt) + [EcoTreadViewModel.kt](app/src/main/java/com/example/ui/EcoTreadViewModel.kt) so opening `3D Lab -> LIVE SENSOR` streams live hand/vehicle sensors immediately at ~30fps with a 1-tap `Recenter Pose` calibration button in [Accident3DForensicScreen.kt](app/src/main/java/com/example/ui/screens/Accident3DForensicScreen.kt).
- Added **Fullscreen Landscape Cockpit**, Interactive **`FREE DRIVE` Vehicle Controls**, and **Upgraded 3D City Proving Ground Map** (`versionCode = 8`, `versionName = "1.6.0"`):
  - Added `FREE_DRIVE` scenario, `FreeDriveControlInput`, `FreeDriveState`, and `stepFreeDrive(...)` bicycle/rigid-body physics in [AccidentForensicsModels.kt](app/src/main/java/com/example/data/model/AccidentForensicsModels.kt) with holdable Steering (`◀` / `▶`), `GAS`, `BRAKE`, `REV`, Cruise Speed Slider (`0–110 km/h`), speed-breaker & pothole crater shock triggers.
  - Added true Fullscreen Landscape mode (`android:configChanges` in [AndroidManifest.xml](app/src/main/AndroidManifest.xml), immersive `WindowInsetsControllerCompat` + `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` in [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt), zero-reload `movableContentOf` WebView + floating top/bottom cockpit HUDs with all controls in [Accident3DForensicScreen.kt](app/src/main/java/com/example/ui/screens/Accident3DForensicScreen.kt)).
  - Expanded [scene.html](app/src/main/assets/forensics_3d/scene.html) into a 4-way urban intersection proving ground with lit glass city towers, sidewalks, trees, traffic signals, crosswalks, overhead gantry arch, speed hump, cones, and hazard crater.

**Prior recent commits on `main`:**
- `86ebeb8` — `docs: add CONTEXT.md for AI Studio and Antigravity relay`
- `92c07db` — `feat(ui): add map color legend and support sheets for map UI`
- `a74c234` — `feat(theme): expand theme options with AMOLED and dynamic accent themes`

---

## 2. Current Architecture & Database Schema

### Stack & Build Configuration
- **Platform:** Android (Kotlin + Jetpack Compose + Material 3)
- **Package / Namespace:** `com.example` (`applicationId = "com.aistudio.ecotread.kxmpzq"`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`, Java 11)
- **Maps:** OpenStreetMap via `org.osmdroid:osmdroid-android:6.1.20` (`OsmMapHelper` + `MapView` in `LiveMapScreen.kt`) + Overpass / Open-Meteo road & weather intelligence (`LiveRoadConditionRepository.kt`)
- **Gradle Plugins / Versions (`gradle/libs.versions.toml`):** AGP `9.1.1`, Kotlin `2.4.21`, Compose BOM `2024.09.00`, Firebase BOM `35.1.0`, Google Services `4.5.0`, osmdroid `6.1.20`
- **Secrets (`.env.example`):**
  - Uses **Firebase AI Logic** with **App Check** attestation (no client-side Gemini API key or `MAPS_API_KEY` required).

### Key App Modules (`app/src/main/java/com/example/`)
- **Navigation & Shell (`MainActivity.kt`, `navigation/`):**
  - 4 primary HUD destinations: `DriveHudScreen` (`ROUTE_HUD`), `LiveMapScreen` (`ROUTE_LIVE_MAP`), `TripHistoryScreen` (`ROUTE_TRIPS`), `RiskMatrixScreen` (`ROUTE_MATRIX`), plus `AuthScreen`, `AccountCenterSheet`, `VehicleGarageSheet`, `TripReportModalSheet`, `MapLayersSheet`, and `CorridorPickerSheet`.
- **ViewModel & Telemetry (`ui/EcoTreadViewModel.kt`, `data/sensor/LiveTelemetryCollector.kt`):**
  - Collects 3-axis acceleration + GPS speed/location telemetry, manages guest vs. signed-in cloud sync (`ServerSyncState`), vehicle selection (`IndianVehicleCatalog` + custom Gemini-grounded vehicles), and live road condition overlays (`LiveRoadConditionRepository`).
- **AI Physics & Safety Engine (`data/ai/En237AiEngine.kt`):**
  - Implements ENIGMA 2.0 EN2-37 physics-informed non-exhaust brake/tire PM2.5 & PM10 modeling, cumulative wear estimation, driver hazard advisories, and 4-tier municipal repair priority classification (`CRITICAL (P1)` .. `LOW (P4)`).
- **Persistence & Preferences (`data/firebase/TripRepository.kt`, `data/prefs/AppPreferencesStore.kt`, `security/AppCheckConfig.kt`):**
  - Named Firestore database configured in `firebase.json` (`ai-studio-android-00d30e88-6f5e-42f4-9180-99dddb173f59`) with local emulator on `127.0.0.1:8085`.
  - Security rules in `firestore.rules` with unit tests in `firestore.test.js`.

### Firestore Schema (`firebase-blueprint.json`)
- `/users/{userId}` → `UserProfileRecord`
- `/users/{userId}/trips/{tripId}` → `TripRecord`
- `/users/{userId}/hazards/{hazardId}` → `MunicipalHazardRecord`

---

## 3. Immediate Next Task
- **Local Android build/run prerequisites (if building outside Google AI Studio):**
  - Install Android SDK (`ANDROID_HOME`, `platforms/android-36`, `build-tools`, `platform-tools`/`adb`, emulator/AVD) and place `app/google-services.json` (excluded from git) if testing Firebase auth/Firestore/AI locally.
  - Run `assembleDebug` / `testDebugUnitTest` and verify live OSM tile rendering, vehicle marker, route polylines, and hazard markers on device/emulator (or sync to Google AI Studio Build mode to run there).
