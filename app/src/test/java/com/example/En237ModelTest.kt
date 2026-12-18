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
            assertTrue("${spec.id} torque must be positive", spec.torqueNm > 5)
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

    @Test
    fun `osm map helper resolves tile sources and dark mode inversion cleanly`() {
        assertEquals(
            org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK,
            com.example.navigation.OsmMapHelper.tileSourceFor(com.example.navigation.OsmMapStyle.ADAPTIVE)
        )
        assertEquals(
            org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK,
            com.example.navigation.OsmMapHelper.tileSourceFor(com.example.navigation.OsmMapStyle.STREET)
        )
        assertEquals(
            org.osmdroid.tileprovider.tilesource.TileSourceFactory.OpenTopo,
            com.example.navigation.OsmMapHelper.tileSourceFor(com.example.navigation.OsmMapStyle.TOPO)
        )
        assertTrue(
            com.example.navigation.OsmMapHelper.shouldInvertTiles(
                com.example.navigation.OsmMapStyle.ADAPTIVE,
                isDarkTheme = true
            )
        )
        assertEquals(
            false,
            com.example.navigation.OsmMapHelper.shouldInvertTiles(
                com.example.navigation.OsmMapStyle.ADAPTIVE,
                isDarkTheme = false
            )
        )
        assertTrue(
            com.example.navigation.OsmMapHelper.shouldInvertTiles(
                com.example.navigation.OsmMapStyle.NIGHT,
                isDarkTheme = false
            )
        )
        assertEquals(
            false,
            com.example.navigation.OsmMapHelper.shouldInvertTiles(
                com.example.navigation.OsmMapStyle.STREET,
                isDarkTheme = true
            )
        )
    }

    @Test
    fun `indian road conditions catalog covers ghats, sharp turns, and traffic corridors`() {
        val segments = com.example.data.model.IndianRoadConditionsCatalog.segments
        val turns = com.example.data.model.IndianRoadConditionsCatalog.sharpTurns
        assertTrue(segments.size >= 6)
        assertTrue(turns.size >= 6)
        assertTrue(turns.any { it.turnType == com.example.data.model.SharpTurnType.HAIRPIN_BEND })
        assertTrue(segments.any { it.roadName.contains("Nahargarh") })
        assertTrue(segments.any { it.roadName.contains("Tonk Road") })
    }

    @Test
    fun `road condition analyzer classifies surface defects, traffic congestion, and geometric sharp turns`() {
        val repo = com.example.data.network.LiveRoadConditionRepository()
        val dryWeather = com.example.data.model.RoadWeatherGripSummary()
        val rainyWeather = com.example.data.model.RoadWeatherGripSummary(precipitationMm = 4.2)

        val tags = mapOf(
            "highway" to "primary",
            "surface" to "asphalt",
            "smoothness" to "bad",
            "lanes" to "2",
            "maxspeed" to "40"
        )
        val surface = repo.classifySurfaceCondition(tags, dryWeather)
        val traffic = repo.estimateTrafficLevel("primary", tags, dryWeather)
        val wetSurface = repo.classifySurfaceCondition(tags, rainyWeather)

        assertEquals(com.example.data.model.RoadSurfaceCondition.ROUGH_POTHOLED, surface)
        assertEquals(com.example.data.model.RoadSurfaceCondition.WATERLOGGED_SLICK, wetSurface)
        assertEquals(com.example.data.model.TrafficLevel.HEAVY_CONGESTION, traffic)

        val sharpTurnPoints = listOf(
            com.example.data.sensor.GeoPoint(26.9400, 75.8200),
            com.example.data.sensor.GeoPoint(26.9400, 75.8220),
            com.example.data.sensor.GeoPoint(26.9380, 75.8220),
            com.example.data.sensor.GeoPoint(26.9380, 75.8200)
        )
        val turns = repo.detectGeometricSharpTurns(
            wayId = 9001L,
            roadName = "Ghat Approach Test Rd",
            points = sharpTurnPoints,
            surfaceCondition = surface,
            trafficLevel = traffic
        )
        assertTrue("Expected sharp geometric turn to be detected", turns.isNotEmpty())
        assertTrue(turns[0].angleDegrees >= 85)
    }

    @Test
    fun `kinetic energy math computes exact braking dissipation in kJ`() {
        val kj = com.example.data.model.PhysicsEmissionMath.computeBrakingEnergyDropKj(
            massKg = 1000,
            speedBeforeKmh = 72.0, // 20 m/s
            speedAfterKmh = 36.0   // 10 m/s
        )
        // 0.5 * 1000 * (20^2 - 10^2) / 1000 = 150.0 kJ
        assertEquals(150.0, kj, 0.001)

        val zeroAccel = com.example.data.model.PhysicsEmissionMath.computeBrakingEnergyDropKj(
            massKg = 1000,
            speedBeforeKmh = 30.0,
            speedAfterKmh = 45.0
        )
        assertEquals(0.0, zeroAccel, 0.001)
    }

    @Test
    fun `cumulative wear summary triggers inspection alert at thresholds`() {
        val okSummary = com.example.data.model.CumulativeWearSummary(
            baselineBrakeWearPercent = 42.0,
            baselineTireWearPercent = 36.0,
            loggedTripsCount = 3,
            addedBrakeWearPercent = 8.0,
            addedTireWearPercent = 6.0,
            totalDissipatedEnergyKj = 520.0
        )
        assertEquals(50.0, okSummary.currentBrakeWearPercent, 0.001)
        assertEquals(false, okSummary.inspectionAlertActive)

        val alertSummary = okSummary.copy(addedBrakeWearPercent = 34.0)
        assertEquals(76.0, alertSummary.currentBrakeWearPercent, 0.001)
        assertTrue(alertSummary.inspectionAlertActive)
    }

    @Test
    fun `civic jurisdiction router assigns JDA JMC and NHAI accurately`() {
        assertEquals("JDA", com.example.data.model.inferCivicJurisdictionAgency("Durgapura Flyover Approach, Tonk Road"))
        assertEquals("JMC", com.example.data.model.inferCivicJurisdictionAgency("Malviya Nagar Sector 4 Junction"))
        assertEquals("NHAI", com.example.data.model.inferCivicJurisdictionAgency("NH-48 Bhankrota Bypass Interface"))
    }

    @Test
    fun `catalog includes e-rickshaws and two-wheelers with accurate ev regen factors`() {
        val catalog = IndianVehicleCatalog.vehicles
        assertTrue(catalog.any { it.segment == com.example.data.model.VehicleSegment.E_RICKSHAW })
        assertTrue(catalog.any { it.segment == com.example.data.model.VehicleSegment.TWO_WHEELER })

        val activa = IndianVehicleCatalog.findById("honda_activa_6g")
        assertEquals(0.0, activa.regenEfficiencyFactor, 0.001)
        assertTrue(activa.tireWearMultiplier < 1.0)

        val nexonEv = IndianVehicleCatalog.findById("tata_nexon_ev")
        assertTrue(nexonEv.regenEfficiencyFactor >= 0.65)
        assertTrue(nexonEv.tireWearMultiplier >= 1.15)
    }

    @Test
    fun `hazard proximity helper finds closest approaching open hazard or sharp bend`() {
        val hazards = listOf(
            com.example.data.model.MunicipalHazardRecord(
                id = "h1",
                lat = 26.8550,
                lng = 75.7950,
                locationLabel = "Durgapura Flyover",
                riskPriority = "CRITICAL (P1)",
                detectedDefectType = "Deep Pothole",
                jurisdictionAgency = "JDA",
                status = HazardStatus.OPEN.name
            ),
            com.example.data.model.MunicipalHazardRecord(
                id = "h2",
                lat = 26.8549,
                lng = 75.7945,
                locationLabel = "Repaired Patch",
                riskPriority = "CRITICAL (P1)",
                detectedDefectType = "Old Defect",
                status = HazardStatus.RESOLVED.name
            )
        )
        val advisory = com.example.data.model.HazardProximityHelper.findClosestAdvisory(
            currentLat = 26.8540,
            currentLng = 75.7945,
            hazards = hazards,
            sharpTurns = emptyList(),
            maxRangeKm = 5.0
        )
        assertTrue(advisory != null)
        assertTrue(advisory!!.title.contains("Deep Pothole"))
        assertTrue(advisory.isCritical)
        assertTrue(advisory.subtitle.contains("JDA"))
    }

    @Test
    fun `assistant context serializes live metrics and local guide suggests relevant actions`() {
        val ctx = com.example.data.model.AppAssistantContext(
            currentRoute = "drive_hud",
            isGuestMode = false,
            vehicleClass = "Tata Nexon Fearless",
            powertrainLabel = "ICE Petrol",
            estimatedMassKg = 1405,
            brakeWearPercent = 76.2,
            tireWearPercent = 41.0,
            inspectionAlertActive = true,
            loggedTripsCount = 3,
            totalDissipatedEnergyKj = 420.0,
            isRecording = false,
            speedKmh = 0.0,
            capturedEventsCount = 0,
            hasGpsFix = true,
            openHazardsCount = 2,
            criticalP1Count = 1,
            topHazardLabel = "Durgapura Flyover",
            latestTripSummary = "Tonk Rd (Eco 72/100)",
            weatherGripSummary = "Dry High-Grip Asphalt",
            sharpTurnsCount = 7
        )
        val json = ctx.toContextJson()
        assertTrue(json.contains("Tata Nexon Fearless"))
        assertTrue(json.contains("76.2"))

        val wearReply = com.example.data.model.buildLocalAssistantGuidance("How is my brake wear?", ctx)
        assertTrue(wearReply.text.contains("76.2%"))
        assertTrue(wearReply.text.contains("certified service center"))
        assertTrue(wearReply.actions.contains(com.example.data.model.AssistantActionId.OPEN_GARAGE))

        val mapReply = com.example.data.model.buildLocalAssistantGuidance("Show OpenStreetMap features", ctx)
        assertTrue(mapReply.text.contains("OpenStreetMap"))
        assertTrue(mapReply.actions.contains(com.example.data.model.AssistantActionId.OPEN_LIVE_MAP))
    }

    @Test
    fun `drive notification formatter formats live paused and walk states cleanly`() {
        val live = com.example.data.sensor.DriveNotificationState(
            isActive = true,
            isPaused = false,
            isWalkAndStopMode = false,
            vehicleLabel = "Tata Nexon EV",
            speedKmh = 48.0,
            distanceKm = 3.25,
            elapsedSeconds = 125L,
            capturedEventsCount = 4,
            estimatedBrakeWearPercent = 28.4
        )
        assertEquals("EcoTread Live · Tata Nexon EV", com.example.data.sensor.DriveNotificationFormatter.formatTitle(live))
        assertEquals(
            "48 km/h · 3.25 km · 02:05 · 4 evt · Pad 28.4%",
            com.example.data.sensor.DriveNotificationFormatter.formatBody(live)
        )

        val paused = live.copy(isPaused = true)
        assertEquals("EcoTread Paused · Tata Nexon EV", com.example.data.sensor.DriveNotificationFormatter.formatTitle(paused))

        val walk = live.copy(isWalkAndStopMode = true)
        assertEquals("Walk & Stop Test · Tata Nexon EV", com.example.data.sensor.DriveNotificationFormatter.formatTitle(walk))

        com.example.data.sensor.NoOpDriveServiceController.syncState(live)
        assertTrue(com.example.data.sensor.DriveServiceBridge.statusFlow.value.isActive)
        com.example.data.sensor.NoOpDriveServiceController.stop()
        assertTrue(!com.example.data.sensor.DriveServiceBridge.statusFlow.value.isActive)
    }

    @Test
    fun `eco score calculator computes streaks savings and badges accurately`() {
        val emptyWear = com.example.data.model.CumulativeWearSummary(baselineBrakeWearPercent = 40.0)
        val emptySummary = com.example.data.model.EcoScoreCalculator.computeSummary(emptyList(), emptyWear)
        assertEquals(75, emptySummary.currentEcoScore)
        assertEquals(0, emptySummary.smoothStreakCount)
        assertEquals(0, emptySummary.estimatedSavingsInr)
        assertEquals(25200, emptySummary.estimatedPadLifeRemainingKm)

        val trips = listOf(
            TripRecord(id = "t1", ecoDrivingScore = 90L, distanceKm = 10.0, totalPmMg = 38.0),
            TripRecord(id = "t2", ecoDrivingScore = 82L, distanceKm = 10.0, totalPmMg = 52.0),
            TripRecord(id = "t3", ecoDrivingScore = 76L, distanceKm = 10.0, totalPmMg = 60.0),
            TripRecord(id = "t4", ecoDrivingScore = 62L, distanceKm = 5.0, totalPmMg = 88.0)
        )
        val summary = com.example.data.model.EcoScoreCalculator.computeSummary(trips, emptyWear)
        assertEquals(90, summary.currentEcoScore)
        assertEquals("Eco Master", summary.ecoTierLabel)
        assertEquals(3, summary.smoothStreakCount)
        assertEquals(3, summary.bestStreakCount)
        assertTrue(summary.estimatedSavingsInr > 0)
        assertTrue(summary.unlockedBadges.contains(com.example.data.model.EcoBadge.FIRST_DRIVE))
        assertTrue(summary.unlockedBadges.contains(com.example.data.model.EcoBadge.SMOOTH_STREAK_3))
        assertTrue(summary.unlockedBadges.contains(com.example.data.model.EcoBadge.FEATHERFOOT_PRO))
        assertTrue(summary.unlockedBadges.contains(com.example.data.model.EcoBadge.CORRIDOR_GUARDIAN))
    }

    @Test
    fun `voice coach cue formatter produces cues only for severe spikes and formats advisories`() {
        assertEquals(null, com.example.ui.voice.VoiceCoachCueFormatter.formatLiveSpikeSpeech(-1.8, 1.5))
        val brakeCue = com.example.ui.voice.VoiceCoachCueFormatter.formatLiveSpikeSpeech(-5.0, 1.0)
        assertTrue(brakeCue != null && brakeCue.contains("Hard braking", ignoreCase = true))
        val joltCue = com.example.ui.voice.VoiceCoachCueFormatter.formatLiveSpikeSpeech(-1.0, 6.1)
        assertTrue(joltCue != null && joltCue.contains("pothole", ignoreCase = true))

        val critical = com.example.data.model.DriverHazardAdvisory(
            title = "Deep Pothole · 350m ahead",
            subtitle = "Tonk Road · P1",
            distanceKm = 0.35,
            severityBadge = "CRITICAL (P1)",
            isCritical = true
        )
        val spoken = com.example.ui.voice.VoiceCoachCueFormatter.formatAdvisorySpeech(critical)
        assertTrue(spoken.contains("Critical road alert ahead"))
        assertTrue(spoken.contains("Deep Pothole"))
    }

    @Test
    fun `quick hazard preset and offline tile bounds clamp coordinates cleanly`() {
        val rec = com.example.data.model.QuickHazardPreset.POTHOLE.toHazardRecord(
            userId = "user_1",
            lat = 26.9124,
            lng = 75.7873,
            corridor = "Tonk Road Jaipur"
        )
        assertEquals("CRITICAL (P1)", rec.riskPriority)
        assertEquals(HazardStatus.OPEN.name, rec.status)
        assertTrue(rec.locationLabel.contains("26.9124"))
        assertEquals("JDA", rec.jurisdictionAgency)

        val bounds = com.example.navigation.OsmMapHelper.buildOfflineBounds(26.9124, 75.7873, 0.025)
        assertEquals(26.9374, bounds.north, 0.0001)
        assertEquals(26.8874, bounds.south, 0.0001)
        assertEquals(75.8123, bounds.east, 0.0001)
        assertEquals(75.7623, bounds.west, 0.0001)
    }

    @Test
    fun `share card summary and widget formatters produce readable telemetry strings`() {
        val sampleReport = TripRecord(
            id = "sample_share",
            ecoDrivingScore = 88L,
            roadQualityIndex = 79L,
            totalPmMg = 41.2
        ).toAnalysisReport()
        val modalData = com.example.ui.ReportModalData(
            title = "Tonk Road Jaipur",
            subtitle = "Jaipur, Rajasthan",
            vehicleLabel = "Tata Nexon EV • Electric (EV) (1520 kg)",
            distanceKm = 8.4,
            demoMode = true,
            report = sampleReport
        )
        val shareText = com.example.ui.share.EcoShareCardRenderer.buildShareSummaryText(modalData)
        assertTrue(shareText.contains("Tonk Road Jaipur"))
        assertTrue(shareText.contains("Eco 88/100"))
        assertTrue(shareText.contains("41.2 mg"))

        val widgetSnap = com.example.widget.EcoWidgetSnapshot(
            vehicleLabel = "Tata Nexon EV",
            ecoScore = 88,
            smoothStreak = 4,
            brakeWearPercent = 43.2,
            tireWearPercent = 37.5,
            savingsInr = 65
        )
        assertEquals("Pad 43.2% · Tire 37.5% · 4-streak", com.example.widget.EcoTreadWidgetProvider.formatWearLine(widgetSnap))
        assertTrue(com.example.widget.EcoTreadWidgetProvider.formatSavingsLine(widgetSnap).contains("Rs 65"))
    }

    @Test
    fun `route safety analyzer classifies bumpers potholes sharp turns and traffic bottlenecks`() {
        val samplePayload = JaipurDemoPreset.create()
        val tickets = listOf(
            com.example.data.model.MunicipalRiskTicket(
                hotspotId = "HS-1",
                lat = 26.8549,
                lng = 75.7945,
                locationLabel = "Durgapura Flyover, Tonk Road",
                riskPriority = "CRITICAL (P1)",
                detectedDefectType = "Deep Pothole Crater",
                estimatedPm10SpikeMg = 16.5,
                recommendedAuthorityAction = "Immediate patching"
            ),
            com.example.data.model.MunicipalRiskTicket(
                hotspotId = "HS-2",
                lat = 26.8821,
                lng = 75.8140,
                locationLabel = "Gandhi Nagar Mod Signal",
                riskPriority = "HIGH (P2)",
                detectedDefectType = "Severe Stop-Start Traffic Braking Zone",
                estimatedPm10SpikeMg = 11.2,
                recommendedAuthorityAction = "Optimize signal phase green wave"
            )
        )
        val assessment = com.example.data.model.RouteSafetyAnalyzer.assessRoute(
            events = samplePayload.telemetryEvents,
            hazards = tickets,
            roadQualityIndex = 58
        )
        assertTrue(assessment.safetyScore < 50)
        assertTrue(
            assessment.tier == com.example.data.model.RouteSafetyTier.HAZARDOUS ||
                assessment.tier == com.example.data.model.RouteSafetyTier.DANGEROUS
        )
        assertTrue(assessment.potholeCount >= 1)
        assertTrue(assessment.sharpTurnCount >= 1)
        assertTrue(assessment.trafficOptimizationCount >= 1)
        assertTrue(assessment.optimizationSpots.isNotEmpty())
        assertTrue(assessment.repairSummaryForAuthorities.contains("optimization", ignoreCase = true))
    }

    @Test
    fun `crash guard detector filters minor jolts and formats sos location message on severe impact`() {
        val minorPothole = com.example.data.model.CrashGuardDetector.evaluateImpact(
            isArmed = true,
            xMs2 = 1.2,
            yMs2 = -3.8,
            zMs2 = 6.2,
            speedKmh = 42.0,
            hasGpsFix = true
        )
        assertEquals(null, minorPothole)

        val severeCrash = com.example.data.model.CrashGuardDetector.evaluateImpact(
            isArmed = true,
            xMs2 = 8.0,
            yMs2 = -15.5,
            zMs2 = 12.8,
            speedKmh = 54.0,
            hasGpsFix = true
        )
        assertTrue(severeCrash != null && severeCrash >= 19.5)

        val alert = com.example.data.model.AccidentImpactAlert(
            alertId = "sos_test",
            impactMagnitudeMs2 = severeCrash!!,
            impactGForce = severeCrash / 9.81,
            lat = 26.91240,
            lng = 75.78730,
            speedKmh = 54.0,
            vehicleLabel = "Tata Nexon EV",
            timestampMs = 123456L,
            isSimulatedTest = false
        )
        val sosText = com.example.ui.safety.SosEmergencyDispatcher.buildSosMessage(alert, "Altaf")
        assertTrue(sosText.contains("maps.google.com/?q=26.91240,75.78730"))
        assertTrue(sosText.contains("Tata Nexon EV"))
        assertTrue(sosText.contains("Altaf"))
    }

    @Test
    fun `accident physics reconstructor detects pre-braking frontal breakaway pothole spin and broadside causes`() {
        val frontal = com.example.data.model.AccidentPhysicsReconstructor.buildSimulation(
            preset = com.example.data.model.AccidentScenarioPreset.FRONTAL_PANIC_BRAKE,
            liveBlackBox = emptyList(),
            vehicleMassKg = 1405
        )
        assertEquals(60, frontal.frames.size)
        assertTrue(frontal.causeReport.brakingAttemptedBeforeImpact)
        assertTrue(frontal.causeReport.phoneBreakawayDetected)
        assertTrue(frontal.causeReport.primaryCause.contains("Frontal", ignoreCase = true))
        assertTrue(frontal.causeReport.impactDirection.contains("12 O'Clock"))
        assertTrue(frontal.frames.any { it.phoneDetached })

        val craterSpin = com.example.data.model.AccidentPhysicsReconstructor.buildSimulation(
            preset = com.example.data.model.AccidentScenarioPreset.POTHOLE_BLOWOUT_SPIN,
            liveBlackBox = emptyList(),
            vehicleMassKg = 1405
        )
        assertTrue(craterSpin.causeReport.primaryCause.contains("Pothole", ignoreCase = true))
        assertTrue(craterSpin.causeReport.impactDirection.contains("+Z"))

        val broadside = com.example.data.model.AccidentPhysicsReconstructor.buildSimulation(
            preset = com.example.data.model.AccidentScenarioPreset.SIDE_TBONE_INTERSECTION,
            liveBlackBox = emptyList(),
            vehicleMassKg = 1405
        )
        assertTrue(broadside.causeReport.impactDirection.contains("Broadside", ignoreCase = true))
        assertTrue(broadside.causeReport.phoneBreakawayDetected)

        val liveSamples = List(12) { idx ->
            com.example.data.sensor.TelemetrySamplePoint(
                xMs2 = if (idx == 8) 14.2f else 0.3f,
                yMs2 = if (idx in 5..7) -3.4f else -0.2f,
                zMs2 = if (idx == 8) 9.8f else 0.4f,
                timestampMs = 1000L + idx * 100L,
                speedKmh = if (idx < 8) 52f else 10f
            )
        }
        val liveReconstructed = com.example.data.model.AccidentPhysicsReconstructor.buildSimulation(
            preset = com.example.data.model.AccidentScenarioPreset.LIVE_BLACK_BOX,
            liveBlackBox = liveSamples,
            vehicleMassKg = 1520
        )
        assertEquals(60, liveReconstructed.frames.size)
        assertTrue(liveReconstructed.causeReport.brakingAttemptedBeforeImpact)
        assertTrue(liveReconstructed.causeReport.peakMagnitudeMs2 >= 15.0)
    }

    @Test
    fun `imu physics math computes world alignment barometric slope and downhill potential energy`() {
        val identityRot = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        val (wx, wy, wz) = com.example.data.sensor.ImuPhysicsMath.rotatePhoneToWorldAccel(identityRot, 1.2, -3.4, 5.6)
        assertEquals(1.2, wx, 0.001)
        assertEquals(-3.4, wy, 0.001)
        assertEquals(5.6, wz, 0.001)

        val altSea = com.example.data.sensor.ImuPhysicsMath.computeAltitudeMetersFromHpa(1013.25f)
        val altHill = com.example.data.sensor.ImuPhysicsMath.computeAltitudeMetersFromHpa(950.0f)
        assertEquals(0.0, altSea, 0.1)
        assertTrue(altHill > 500.0)

        val grade = com.example.data.sensor.ImuPhysicsMath.computeSlopeGradePercent(deltaElevationM = -50.0, distanceKm = 1.0)
        assertEquals(-5.0, grade, 0.01)

        val flatKj = com.example.data.model.PhysicsEmissionMath.computeBrakingEnergyDropKj(
            massKg = 1500,
            speedBeforeKmh = 54.0,
            speedAfterKmh = 18.0,
            elevationDeltaM = 0.0
        )
        val downhillKj = com.example.data.model.PhysicsEmissionMath.computeBrakingEnergyDropKj(
            massKg = 1500,
            speedBeforeKmh = 54.0,
            speedAfterKmh = 18.0,
            elevationDeltaM = -40.0
        )
        assertTrue(downhillKj > flatKj)
    }

    @Test
    fun `live device pose tracker drives 3d car from real orientation and hand motion without 68 kmh fallback`() {
        val standbyBundle = com.example.data.model.AccidentPhysicsReconstructor.buildSimulation(
            preset = com.example.data.model.AccidentScenarioPreset.LIVE_BLACK_BOX,
            liveBlackBox = emptyList(),
            vehicleMassKg = 1405
        )
        assertTrue(standbyBundle.frames.all { it.speedKmh == 0f })

        val baseLive = com.example.data.sensor.LiveTelemetryState(
            isPreviewStreaming = true,
            imuYawDeg = 40.0,
            imuPitchDeg = 5.0,
            imuRollDeg = -2.0,
            speedKmh = 0.0
        )
        val (s1, f1) = com.example.data.model.AccidentPhysicsReconstructor.stepLiveDevicePose(
            prev = com.example.data.model.LiveDevicePoseState(),
            live = baseLive,
            dtSeconds = 0.033f
        )
        assertEquals(0f, f1.speedKmh, 0.01f)
        assertEquals(0f, f1.vehicleYawDeg, 0.01f)

        val movedLive = baseLive.copy(
            imuYawDeg = 75.0,
            imuPitchDeg = 17.0,
            imuRollDeg = 8.0,
            longitudinalYMs2 = 4.2,
            lateralXMs2 = 1.5
        )
        val (s2, f2) = com.example.data.model.AccidentPhysicsReconstructor.stepLiveDevicePose(
            prev = s1,
            live = movedLive,
            dtSeconds = 0.033f
        )
        assertEquals(-35f, f2.vehicleYawDeg, 0.1f)
        assertEquals(12f, f2.vehiclePitchDeg, 0.1f)
        assertEquals(10f, f2.vehicleRollDeg, 0.1f)
        assertTrue(f2.speedKmh > 0f)
        assertTrue(s2.handPosZ != 0f || s2.handPosX != 0f)
    }

    @Test
    fun `free drive physics accelerates steers brakes and triggers circuit hazard shock`() {
        var st = com.example.data.model.FreeDriveState()
        var frame = com.example.data.model.AccidentPhysicsReconstructor.stepFreeDrive(
            st,
            com.example.data.model.FreeDriveControlInput(),
            0.033f
        ).second
        assertEquals(0f, frame.speedKmh, 0.01f)

        // Accelerate and steer left
        repeat(20) {
            val step = com.example.data.model.AccidentPhysicsReconstructor.stepFreeDrive(
                st,
                com.example.data.model.FreeDriveControlInput(throttle = 1f, steerInput = -1f),
                0.05f
            )
            st = step.first
            frame = step.second
        }
        assertTrue(frame.speedKmh > 15f)
        assertTrue(frame.vehicleYawDeg > 5f)
        assertTrue(frame.vehiclePosZ > -18f)

        // Drive directly over crater at (-0.9, 25.4) at high speed -> Z upthrust + phone breakaway
        val highSpeedAtCrater = com.example.data.model.FreeDriveState(
            posX = -0.9f,
            posZ = 24.5f,
            yawDeg = 0f,
            speedMs = 15f
        )
        val (craterState, craterFrame) = com.example.data.model.AccidentPhysicsReconstructor.stepFreeDrive(
            highSpeedAtCrater,
            com.example.data.model.FreeDriveControlInput(throttle = 1f),
            0.05f
        )
        assertTrue(craterFrame.zMs2 >= 12f)
        assertTrue(craterFrame.isImpactFrame)
        assertTrue(craterState.phoneDetached)
    }
}

