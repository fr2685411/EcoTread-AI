# EcoTread AI — Relay Context & Handoff

> **Relay Workflow Rules**
> 1. Always `git pull origin main` before your first prompt in either Google AI Studio or Antigravity.
> 2. Update this `CONTEXT.md` right before committing and pushing so the next tool has full context.
> 3. Work on `main` (Local mode in Antigravity — avoid worktrees unless merging back into `main` first).

---

## 1. What Was Just Completed
Recent commits on `main` (latest HEAD: `92c07db`):
- `92c07db` — `feat(ui): add map color legend and support sheets for map UI`
  - Updated `LiveMapScreen.kt`, `MapLayersSheet.kt`, and added `MapSupportSheets.kt` (`CorridorFocusPreset`, map support/legend sheets).
- `a74c234` — `feat(theme): expand theme options with AMOLED and dynamic accent themes`
  - Added `AMOLED` theme mode and `VIOLET_TURBO`, `CRIMSON_GT`, and `MATERIAL_YOU` HUD accent themes across `Theme.kt`, `Color.kt`, `AppPreferencesStore.kt`, `MainActivity.kt`, `AuthScreen.kt`, `AccountCenterSheet.kt`, `firebase-blueprint.json`, `firestore.rules`, and `firestore.test.js`.
- `a6fee8c` — `feat(navigation): improve maps API key resolution and add map layers sheet`
  - Updated `MapsSetupHelper.kt`, `MapLayersSheet.kt`, and `LiveMapScreen.kt`.
- `1800125` — `feat(map): add safe camera movement helper and maps initialization`
- `4336a3e` — `feat(ai,auth,ui): enhance user profile handling and AI engine error recovery`

**This session:**
- Cloned `https://github.com/fr2685411/EcoTread-AI.git` locally and initialized `CONTEXT.md` from repository inspection. No application source files were modified yet.

---

## 2. Current Architecture & Database Schema

### Stack & Build Configuration
- **Platform:** Android (Kotlin + Jetpack Compose + Material 3)
- **Package / Namespace:** `com.example` (`applicationId = "com.aistudio.ecotread.kxmpzq"`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`, Java 11)
- **Gradle Plugins / Versions (`gradle/libs.versions.toml`):** AGP `9.1.1`, Kotlin `2.4.21`, Compose BOM `2024.09.00`, Firebase BOM `35.1.0`, Google Services `4.5.0`, Secrets Gradle Plugin `2.0.1`, Maps Compose `6.2.1`
- **Secrets (`.env` / `.env.example`):**
  - Uses **Firebase AI Logic** with **App Check** attestation (no client-side Gemini API key required).
  - `MAPS_API_KEY` is read from env or root `.env` (`manifestPlaceholders["MAPS_API_KEY"]`) for Google Maps SDK for Android.

### Key App Modules (`app/src/main/java/com/example/`)
- **Navigation & Shell (`MainActivity.kt`, `navigation/`):**
  - 4 primary HUD destinations: `DriveHudScreen` (`ROUTE_HUD`), `LiveMapScreen` (`ROUTE_LIVE_MAP`), `TripHistoryScreen` (`ROUTE_TRIPS`), `RiskMatrixScreen` (`ROUTE_MATRIX`), plus `AuthScreen`, `AccountCenterSheet`, `VehicleGarageSheet`, `TripReportModalSheet`, `MapLayersSheet`, and `MapSupportSheets`.
- **ViewModel & Telemetry (`ui/EcoTreadViewModel.kt`, `data/sensor/LiveTelemetryCollector.kt`):**
  - Collects 3-axis acceleration + GPS speed/location telemetry, manages guest vs. signed-in cloud sync (`ServerSyncState`), vehicle selection (`IndianVehicleCatalog` + custom Gemini-grounded vehicles), and live road condition overlays (`LiveRoadConditionRepository`).
- **AI Physics & Safety Engine (`data/ai/En237AiEngine.kt`):**
  - Implements ENIGMA 2.0 EN2-37 physics-informed non-exhaust brake/tire PM2.5 & PM10 modeling, cumulative wear estimation, driver hazard advisories, and 4-tier municipal repair priority classification (`CRITICAL (P1)` .. `LOW (P4)`).
- **Persistence & Preferences (`data/firebase/TripRepository.kt`, `data/prefs/AppPreferencesStore.kt`, `security/AppCheckConfig.kt`):**
  - Named Firestore database configured in `firebase.json` (`ai-studio-android-00d30e88-6f5e-42f4-9180-99dddb173f59`) with local emulator on `127.0.0.1:8085`.
  - Security rules in `firestore.rules` with unit tests in `firestore.test.js`.

### Firestore Schema (`firebase-blueprint.json`)
- `/users/{userId}` → `UserProfileRecord`
  - Driver profile (`userId`, `displayName`, optional `email`/`phoneNumber`), active vehicle (`selectedVehicleId`, `vehicleClass`, `powertrain`, `kerbWeightKg`, `passengerCargoKg`), location defaults (`city`, `corridor`), wear baseline (`priorBrakeWearPercent`, `priorTireWearPercent`), `customVehiclesJson`, synced UI preferences (`themeMode`: `DARK | AMOLED | LIGHT | SYSTEM`, `accentTheme`: `EMERALD_HUD | CYAN_PULSE | AMBER_SPORT | COBALT_EV | VIOLET_TURBO | CRIMSON_GT | MATERIAL_YOU`), and server timestamps (`createdAt`, `updatedAt`).
- `/users/{userId}/trips/{tripId}` → `TripRecord`
  - Analyzed EN2-37 trip metrics: route/vehicle metadata, `ecoDrivingScore`, `roadQualityIndex`, `filteredFalsePositivesCount`, brake/tire PM2.5 & PM10 + resuspended dust (`totalPmMg`), incremental wear percentages, `inspectionRequired`, maintenance/eco-speed/hazard advisories, `hotspotCount`, optional `dissipatedKineticEnergyKj` & Search-grounded local AQI fields, and server timestamps.
- `/users/{userId}/hazards/{hazardId}` → `MunicipalHazardRecord`
  - Geo-tagged municipal risk matrix tickets linked to `tripId`: `corridor`, `hotspotId`, `lat`, `lng`, `locationLabel`, `riskPriority` (`CRITICAL (P1)` | `HIGH (P2)` | `MODERATE (P3)` | `LOW (P4)`), `detectedDefectType`, `estimatedPm10SpikeMg`, `recommendedAuthorityAction`, optional `jurisdictionAgency`, `status` (`OPEN` | `DISPATCHED` | `RESOLVED`), and server timestamps.

---

## 3. Immediate Next Task
- **Pending user direction:** Repository is freshly cloned on `main` (`92c07db`) with `CONTEXT.md` added locally (not yet committed/pushed).
- **Before starting new feature work:**
  1. Open `C:\Users\Altaf\.gemini\antigravity\scratch\EcoTread-AI` as the active workspace in Antigravity (Local mode).
  2. Decide the next feature/fix to implement, or commit & push `CONTEXT.md` to `origin/main` first.
