const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_101";
const BOB_UID = "bob_driver_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTripPayload(uid, created, overrides = {}) {
  return {
    userId: uid,
    city: "Jaipur, Rajasthan",
    corridor: "Tonk Road to JLN Marg via Malviya Nagar",
    distanceKm: 8.4,
    vehicleClass: "Tata Nexon Fearless 1.2L Turbo",
    powertrain: "ICE_PETROL",
    estimatedMassKg: 1405,
    demoMode: true,
    ecoDrivingScore: 68,
    roadQualityIndex: 52,
    filteredFalsePositivesCount: 1,
    brakePm25Mg: 14.2,
    brakePm10Mg: 28.5,
    tirePm25Mg: 9.8,
    tirePm10Mg: 22.1,
    resuspendedDustPm10Mg: 34.0,
    totalPmMg: 108.6,
    evVsIceComparisonNote: "An EV could reduce friction brake PM by 65-75% via regen.",
    tripBrakeWearPercent: 0.042,
    tripTireWearPercent: 0.018,
    inspectionRequired: true,
    safeMaintenanceAdvisory: "Cumulative brake wear exceeds 68%. Schedule certified service center inspection.",
    ecoSpeedRecommendations: [
      "Coast earlier approaching Durgapura Flyover.",
      "Maintain steady 40-45 km/h on JLN Marg.",
      "Avoid late braking at Gandhi Nagar Mod."
    ],
    upcomingRoadHazardWarnings: [
      "Severe pothole cluster near Durgapura Flyover Approach."
    ],
    hotspotCount: 2,
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

function validFullTurn11TripPayload(uid, created) {
  return validTripPayload(uid, created, {
    vehicleClass: "Royal Enfield Classic 350",
    powertrain: "ICE_PETROL",
    estimatedMassKg: 170,
    dissipatedKineticEnergyKj: 192.5,
    aqiValue: 164,
    aqiCategory: "Moderate",
    ambientPm25UgM3: 68.4,
    aqiWeatherSummary: "29C, NW breeze 9 km/h, 42% humidity",
    aqiHealthImpactNote: "Elevated ambient PM2.5 in Jaipur makes brake/tire dust reduction impactful.",
    aqiSourceAttribution: "aqicn.org · weather.com",
  });
}

function validHazardPayload(uid, tripId, created, overrides = {}) {
  return {
    userId: uid,
    tripId: tripId,
    corridor: "Tonk Road to JLN Marg via Malviya Nagar",
    hotspotId: "HS-01",
    lat: 26.8549,
    lng: 75.7945,
    locationLabel: "Durgapura Flyover Approach, Tonk Road",
    riskPriority: "CRITICAL (P1)",
    detectedDefectType: "Severe Pothole + Emergency Braking",
    estimatedPm10SpikeMg: 18.4,
    recommendedAuthorityAction: "Immediate 48-hour patch repair and warning signage.",
    jurisdictionAgency: "JDA",
    status: "OPEN",
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write trips or hazards", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trips").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("hazards").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1").set(validTripPayload(ALICE_UID, ts))
  );
});

test("Owner can atomically create legacy and full EN2-37 TripRecord + MunicipalHazardRecord in batch and query sorted feeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts1 = new Date(Date.now() - 5000);
  const ts2 = new Date(Date.now() - 2000);

  const batch1 = aliceDb.batch();
  batch1.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1"), validTripPayload(ALICE_UID, ts1));
  batch1.set(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1"), validHazardPayload(ALICE_UID, "trip_1", ts1));
  await assertSucceeds(batch1.commit());

  const batch2 = aliceDb.batch();
  batch2.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_2"), validFullTurn11TripPayload(ALICE_UID, ts2));
  batch2.set(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_2"), validHazardPayload(ALICE_UID, "trip_2", ts2, { jurisdictionAgency: "NHAI" }));
  await assertSucceeds(batch2.commit());

  // Mirror TripRepository queries: orderBy("createdAt", DESCENDING) & where("tripId", "==", ...)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("hazards").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("hazards").where("tripId", "==", "trip_1").get()
  );
});

test("Owner can update hazard status until RESOLVED, then terminal lock blocks further updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1"), validFullTurn11TripPayload(ALICE_UID, created));
  batch.set(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1"), validHazardPayload(ALICE_UID, "trip_1", created));
  await assertSucceeds(batch.commit());

  const hazRef = aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1");
  await assertSucceeds(hazRef.update({ status: "DISPATCHED", updatedAt: new Date(Date.now() - 2000) }));
  await assertSucceeds(hazRef.update({ status: "RESOLVED", updatedAt: new Date(Date.now() - 1000) }));

  // Terminal state lock: once RESOLVED, cannot revert or modify
  await assertFails(hazRef.update({ status: "OPEN", updatedAt: new Date(Date.now() - 500) }));
});

test("Owner can batch-delete trip and linked hazards cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_del"), validFullTurn11TripPayload(ALICE_UID, created));
  createBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_del"), validHazardPayload(ALICE_UID, "trip_del", created));
  await assertSucceeds(createBatch.commit());

  const deleteBatch = aliceDb.batch();
  deleteBatch.delete(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_del"));
  deleteBatch.delete(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_del"));
  await assertSucceeds(deleteBatch.commit());
});

test("Rejects orphan hazard, ghost fields, @DocumentId id injection, out-of-range mass/AQI, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  // Orphan hazard fails existsAfter check
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("orphan_1").set(validHazardPayload(ALICE_UID, "missing_trip", ts))
  );

  // Shadow/ghost field 'id' rejected
  const badTripId = validTripPayload(ALICE_UID, ts, { id: "trip_bad" });
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_bad").set(badTripId)
  );

  // Out-of-bounds mass (< 100 kg) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_mass_low").set(validTripPayload(ALICE_UID, ts, { estimatedMassKg: 40 }))
  );

  // Out-of-bounds AQI (> 2000) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_aqi_high").set(validTripPayload(ALICE_UID, ts, { aqiValue: 9999 }))
  );

  // Oversized jurisdictionAgency (> 32 chars) rejected
  const batchBadAgency = aliceDb.batch();
  batchBadAgency.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_ag"), validTripPayload(ALICE_UID, ts));
  batchBadAgency.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_ag"),
    validHazardPayload(ALICE_UID, "trip_ag", ts, { jurisdictionAgency: "X".repeat(33) })
  );
  await assertFails(batchBadAgency.commit());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_future").set(validTripPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );
});

test("Cross-user isolation: Bob cannot read, write, update, or delete Alice's trips or hazards", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("trips").doc("trip_a").set(validFullTurn11TripPayload(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").set(validHazardPayload(ALICE_UID, "trip_a", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trips").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_a").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").update({
      status: "DISPATCHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

function validUserProfilePayload(uid, created, overrides = {}) {
  return {
    userId: uid,
    displayName: "Alice Driver",
    email: "alice@example.com",
    selectedVehicleId: "tata_nexon_petrol",
    vehicleClass: "Tata Nexon Fearless 1.2L Turbo",
    powertrain: "ICE_PETROL",
    kerbWeightKg: 1285,
    passengerCargoKg: 120,
    city: "Jaipur, Rajasthan",
    corridor: "Tonk Road",
    priorBrakeWearPercent: 42.0,
    priorTireWearPercent: 36.0,
    themeMode: "DARK",
    accentTheme: "EMERALD_HUD",
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

test("Owner can create, read, and partially update /users/{userId} profile while preserving createdAt immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedVehicleId: "tata_nexon_ev",
      vehicleClass: "Tata Nexon.ev 45 kWh Empowered+",
      powertrain: "EV",
      kerbWeightKg: 1510,
      passengerCargoKg: 150,
      themeMode: "AMOLED",
      accentTheme: "VIOLET_TURBO",
      customVehiclesJson: "[{\"id\":\"custom_byd_seal\"}]",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid theme enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accentTheme: "UNKNOWN_THEME",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unauthenticated and cross-user profile access denied
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      city: "Delhi",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").get());
});

