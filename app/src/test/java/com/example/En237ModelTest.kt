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
}
