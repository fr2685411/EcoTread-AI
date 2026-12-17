package com.example

import com.example.data.model.HazardStatus
import com.example.data.model.IndianVehicleCatalog
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.PowertrainType
import com.example.data.model.TripRecord
import com.example.data.model.VehicleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class En237ModelTest {

    @Test
    fun `jaipur demo preset contains expected four corridor events`() {
        val payload = JaipurDemoPreset.create(
            VehicleProfile(powertrain = PowertrainType.ICE_PETROL, estimatedMassKg = 1620)
        )

        assertEquals("Jaipur, Rajasthan", payload.city)
        assertEquals(8.4, payload.distanceKm, 0.001)
        assertTrue(payload.demoMode)
        assertEquals(4, payload.telemetryEvents.size)
        assertEquals("EVT-01", payload.telemetryEvents[0].eventId)
        assertEquals(-4.8, payload.telemetryEvents[0].longitudinalYMs2, 0.001)
        assertEquals(6.7, payload.telemetryEvents[0].verticalZMs2, 0.001)
        assertEquals(0.0, payload.telemetryEvents[2].speedBeforeKmh, 0.001)
    }

    @Test
    fun `indian vehicle catalog has broad authentic coverage and valid mass math`() {
        val catalog = IndianVehicleCatalog.vehicles
        assertTrue("Expected at least 40 Indian vehicles", catalog.size >= 40)
        assertEquals(catalog.size, catalog.map { it.id }.distinct().size)

        catalog.forEach { spec ->
            assertTrue("${spec.id} weight must be positive", spec.kerbWeightKg > 80)
            assertTrue("${spec.id} torque must be positive", spec.torqueNm > 10)
            assertTrue("${spec.id} engine spec blank", spec.engineOrBatterySpec.isNotBlank())
        }

        val nexonEv = IndianVehicleCatalog.findById("tata_nexon_ev")
        val profile = nexonEv.toVehicleProfile(passengerCargoKg = 150)
        assertEquals(PowertrainType.EV, profile.powertrain)
        assertEquals(nexonEv.kerbWeightKg + 150, profile.estimatedMassKg)
        assertEquals(nexonEv.engineOrBatterySpec, profile.engineSpec)
    }

    @Test
    fun `enum parsing falls back safely on unknown cloud values`() {
        assertEquals(PowertrainType.EV, PowertrainType.fromRaw("EV"))
        assertEquals(PowertrainType.ICE_PETROL, PowertrainType.fromRaw("UNKNOWN_TYPE"))
        assertEquals(HazardStatus.DISPATCHED, HazardStatus.fromRaw("DISPATCHED"))
        assertEquals(HazardStatus.OPEN, HazardStatus.fromRaw("LEGACY_STATUS"))
    }

    @Test
    fun `trip record maps cleanly to structured analysis report`() {
        val record = TripRecord(
            id = "trip_1",
            ecoDrivingScore = 74L,
            roadQualityIndex = 58L,
            filteredFalsePositivesCount = 1L,
            brakePm25Mg = 10.5,
            totalPmMg = 72.3,
            inspectionRequired = true
        )
        val report = record.toAnalysisReport()
        assertEquals(74, report.tripSummary.ecoDrivingScore)
        assertEquals(58, report.tripSummary.roadQualityIndex)
        assertEquals(1, report.tripSummary.filteredFalsePositivesCount)
        assertEquals(72.3, report.nonExhaustEmissionsMg.totalPmMg, 0.001)
        assertTrue(report.vehicleWearAndMaintenance.inspectionRequired)
    }

    @Test
    fun `verified https app links parse both dev and pre domains cleanly`() {
        val preUrl = "https://${com.example.navigation.AppLinkConstants.SHARED_HOST}/map" +
            "?lat=26.89210&lng=75.80650&label=JLN+Marg+Junction&hotspotId=HS-01&priority=P1"
        val parsedPre = com.example.navigation.AppLinks.parseUrlString(preUrl)
        assertEquals(com.example.navigation.AppLinkConstants.ROUTE_LIVE_MAP, parsedPre?.route)
        assertEquals(26.8921, parsedPre?.lat ?: 0.0, 0.0001)
        assertEquals(75.8065, parsedPre?.lng ?: 0.0, 0.0001)
        assertEquals("JLN Marg Junction", parsedPre?.label)
        assertEquals("HS-01", parsedPre?.hotspotId)
        assertEquals("P1", parsedPre?.priorityFilter)

        val devMatrixUrl = "https://${com.example.navigation.AppLinkConstants.DEV_HOST}/matrix?priority=P2"
        val parsedDev = com.example.navigation.AppLinks.parseUrlString(devMatrixUrl)
        assertEquals(com.example.navigation.AppLinkConstants.ROUTE_MATRIX, parsedDev?.route)
        assertEquals("P2", parsedDev?.priorityFilter)
    }

    @Test
    fun `custom ecotread scheme and builder roundtrip preserve target coordinates`() {
        val builtCustom = com.example.navigation.AppLinks.buildCustomDeepLinkUrl(
            pathSegment = "map",
            lat = 26.8543,
            lng = 75.8031,
            label = "Tonk Road Cut",
            hotspotId = "HS-02"
        )
        val parsed = com.example.navigation.AppLinks.parseUrlString(builtCustom)
        assertEquals(com.example.navigation.AppLinkConstants.ROUTE_LIVE_MAP, parsed?.route)
        assertEquals(26.8543, parsed?.lat ?: 0.0, 0.0001)
        assertEquals(75.8031, parsed?.lng ?: 0.0, 0.0001)
        assertEquals("Tonk Road Cut", parsed?.label)
        assertEquals("HS-02", parsed?.hotspotId)
    }

    @Test
    fun `app link parser rejects untrusted hosts insecure http and invalid bounds`() {
        assertEquals(
            null,
            com.example.navigation.AppLinks.parseUrlString("http://${com.example.navigation.AppLinkConstants.SHARED_HOST}/map")
        )
        assertEquals(
            null,
            com.example.navigation.AppLinks.parseUrlString("https://evil.example.com/map?lat=26.9&lng=75.8")
        )

        val outOfBounds = com.example.navigation.AppLinks.parseUrlString(
            "https://${com.example.navigation.AppLinkConstants.SHARED_HOST}/hazard?lat=199.0&lng=75.8&priority=DROP_TABLE"
        )
        // Untrusted coordinate/filter fields must be sanitized out; hazard without valid lat/lng routes to matrix
        assertEquals(com.example.navigation.AppLinkConstants.ROUTE_MATRIX, outOfBounds?.route)
        assertEquals(null, outOfBounds?.lat)
        assertEquals(null, outOfBounds?.lng)
        assertEquals(null, outOfBounds?.priorityFilter)
    }
}
