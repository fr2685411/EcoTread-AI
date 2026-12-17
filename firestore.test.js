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

function validTripPayload(uid, created) {
  return {
    userId: uid,
    city: "Jaipur, Rajasthan",
    corridor: "Tonk Road to JLN Marg via Malviya Nagar",
    distanceKm: 8.4,
    vehicleClass: "Mid-Size SUV",
    powertrain: "ICE_PETROL",
    estimatedMassKg: 1620,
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
  };
}

function validHazardPayload(uid, tripId, created) {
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
    status: "OPEN",
    createdAt: created,
    updatedAt: created,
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

test("Owner can atomically create TripRecord and linked MunicipalHazardRecord in batch", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  const batch = aliceDb.batch();
  const tripRef = aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1");
  const hazardRef = aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1");
  batch.set(tripRef, validTripPayload(ALICE_UID, ts));
  batch.set(hazardRef, validHazardPayload(ALICE_UID, "trip_1", ts));
  await assertSucceeds(batch.commit());

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trips").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").get());
});

test("Owner can update hazard status until RESOLVED, then terminal lock blocks further updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1"), validTripPayload(ALICE_UID, created));
  batch.set(aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1"), validHazardPayload(ALICE_UID, "trip_1", created));
  await assertSucceeds(batch.commit());

  const hazRef = aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_1");
  await assertSucceeds(hazRef.update({ status: "DISPATCHED", updatedAt: new Date(Date.now() - 2000) }));
  await assertSucceeds(hazRef.update({ status: "RESOLVED", updatedAt: new Date(Date.now() - 1000) }));

  // Terminal state lock: once RESOLVED, cannot revert or modify
  await assertFails(hazRef.update({ status: "OPEN", updatedAt: new Date(Date.now() - 500) }));
});

test("Rejects orphan hazard without parent trip, ghost fields, or @DocumentId id injection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  // Orphan hazard fails existsAfter check
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("hazards").doc("orphan_1").set(validHazardPayload(ALICE_UID, "missing_trip", ts))
  );

  // Shadow/ghost field 'id' rejected
  const badTrip = validTripPayload(ALICE_UID, ts);
  badTrip.id = "trip_bad";
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_bad").set(badTrip)
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_future").set(validTripPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );
});

test("Cross-user isolation: Bob cannot read, write, or update Alice's trips or hazards", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("trips").doc("trip_a").set(validTripPayload(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").set(validHazardPayload(ALICE_UID, "trip_a", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trips").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("hazards").doc("haz_a").update({
      status: "DISPATCHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
