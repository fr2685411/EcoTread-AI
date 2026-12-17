package com.example.data.model

enum class VehicleSegment(val label: String) {
    ALL("All"),
    HATCHBACK("Hatchback"),
    SEDAN("Sedan"),
    SUV("SUV"),
    MPV("MPV"),
    EV("Electric"),
    TWO_WHEELER("2-Wheeler"),
    E_RICKSHAW("E-Rickshaw")
}

data class IndianVehicleSpec(
    val id: String,
    val brand: String,
    val model: String,
    val variant: String,
    val segment: VehicleSegment,
    val powertrain: PowertrainType,
    val kerbWeightKg: Int,
    val engineOrBatterySpec: String,
    val powerOutput: String,
    val torqueNm: Int,
    val tireSpec: String,
    val regenNote: String,
    val regenEfficiencyFactor: Double = when (powertrain) {
        PowertrainType.EV -> 0.72
        PowertrainType.HYBRID -> 0.65
        else -> 0.0
    },
    val tireWearMultiplier: Double = when {
        segment == VehicleSegment.TWO_WHEELER -> 0.78
        segment == VehicleSegment.E_RICKSHAW -> 0.92
        powertrain == PowertrainType.EV -> 1.20
        kerbWeightKg >= 1750 -> 1.15
        else -> 1.0
    },
    val isCustomGrounded: Boolean = false
) {
    val fullName: String
        get() = "$brand $model"

    val displayClassLabel: String
        get() = "$brand $model $variant"

    fun toVehicleProfile(
        passengerCargoKg: Int = 120,
        city: String = "Jaipur, Rajasthan",
        corridor: String = "Live Urban Corridor",
        priorBrakeWearPercent: Double = 42.0,
        priorTireWearPercent: Double = 36.0
    ): VehicleProfile {
        val loadKg = when (segment) {
            VehicleSegment.TWO_WHEELER -> passengerCargoKg.coerceIn(45, 160)
            VehicleSegment.E_RICKSHAW -> passengerCargoKg.coerceIn(60, 400)
            else -> passengerCargoKg.coerceIn(0, 600)
        }
        return VehicleProfile(
            vehicleId = id,
            city = city,
            corridor = corridor,
            vehicleClass = displayClassLabel.take(60),
            powertrain = powertrain,
            kerbWeightKg = kerbWeightKg,
            passengerCargoKg = loadKg,
            estimatedMassKg = kerbWeightKg + loadKg,
            engineSpec = engineOrBatterySpec,
            powerLabel = powerOutput,
            torqueNm = torqueNm,
            regenBrakingFactor = regenEfficiencyFactor,
            tireWearMultiplier = tireWearMultiplier,
            previousCumulativeBrakeWearPercent = priorBrakeWearPercent,
            previousCumulativeTireWearPercent = priorTireWearPercent
        )
    }
}

object IndianVehicleCatalog {

    val vehicles: List<IndianVehicleSpec> = listOf(
        // Maruti Suzuki
        IndianVehicleSpec(
            id = "ms_alto_k10",
            brand = "Maruti Suzuki",
            model = "Alto K10",
            variant = "VXi+ 1.0L",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 815,
            engineOrBatterySpec = "998 cc K10C DualJet Petrol",
            powerOutput = "66 bhp @ 5500 rpm",
            torqueNm = 89,
            tireSpec = "145/80 R13",
            regenNote = "Lightweight chassis minimizes braking kinetic dissipation & tire PM."
        ),
        IndianVehicleSpec(
            id = "ms_wagonr_12",
            brand = "Maruti Suzuki",
            model = "WagonR",
            variant = "ZXi+ 1.2L",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 840,
            engineOrBatterySpec = "1197 cc K12N DualJet Petrol",
            powerOutput = "89 bhp @ 6000 rpm",
            torqueNm = 113,
            tireSpec = "165/70 R14",
            regenNote = "Tall-boy hatchback with low kerb mass for city stop-and-go."
        ),
        IndianVehicleSpec(
            id = "ms_swift_z12e",
            brand = "Maruti Suzuki",
            model = "Swift",
            variant = "ZXi+ Z12E",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 925,
            engineOrBatterySpec = "1197 cc Z12E 3-Cyl Petrol",
            powerOutput = "81 bhp @ 5700 rpm",
            torqueNm = 112,
            tireSpec = "185/65 R15",
            regenNote = "Balanced front-axle weight distribution reduces nose-dive brake wear."
        ),
        IndianVehicleSpec(
            id = "ms_baleno",
            brand = "Maruti Suzuki",
            model = "Baleno",
            variant = "Alpha 1.2L",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 940,
            engineOrBatterySpec = "1197 cc K12N DualJet Petrol",
            powerOutput = "82 bhp @ 6000 rpm",
            torqueNm = 113,
            tireSpec = "195/55 R16",
            regenNote = "Idle start-stop & low rolling-resistance tires help curb city PM10."
        ),
        IndianVehicleSpec(
            id = "ms_dzire_z12e",
            brand = "Maruti Suzuki",
            model = "Dzire",
            variant = "ZXi+ Sedan",
            segment = VehicleSegment.SEDAN,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 945,
            engineOrBatterySpec = "1197 cc Z12E Petrol",
            powerOutput = "82 bhp @ 5700 rpm",
            torqueNm = 112,
            tireSpec = "185/65 R15",
            regenNote = "Compact sedan aerodynamics lower highway drag and dust resuspension."
        ),
        IndianVehicleSpec(
            id = "ms_fronx_turbo",
            brand = "Maruti Suzuki",
            model = "Fronx",
            variant = "1.0L Boosterjet",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1035,
            engineOrBatterySpec = "998 cc Turbo Boosterjet",
            powerOutput = "99 bhp @ 5500 rpm",
            torqueNm = 148,
            tireSpec = "195/60 R16",
            regenNote = "Mild-hybrid ISG assists light deceleration before friction pads engage."
        ),
        IndianVehicleSpec(
            id = "ms_brezza_sh",
            brand = "Maruti Suzuki",
            model = "Brezza",
            variant = "ZXi+ Smart Hybrid",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1160,
            engineOrBatterySpec = "1462 cc K15C Smart Hybrid",
            powerOutput = "102 bhp @ 6000 rpm",
            torqueNm = 137,
            tireSpec = "215/60 R16",
            regenNote = "48V/12V smart hybrid ISG recovers light coasting energy."
        ),
        IndianVehicleSpec(
            id = "ms_grand_vitara_hybrid",
            brand = "Maruti Suzuki",
            model = "Grand Vitara",
            variant = "Alpha+ Strong Hybrid",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1285,
            engineOrBatterySpec = "1490 cc e-CVT + 0.76 kWh Li-ion",
            powerOutput = "114 bhp combined",
            torqueNm = 141,
            tireSpec = "215/60 R17",
            regenNote = "Strong e-CVT regen reduces urban friction brake PM by up to 68%."
        ),
        IndianVehicleSpec(
            id = "ms_ertiga",
            brand = "Maruti Suzuki",
            model = "Ertiga",
            variant = "ZXi+ Smart Hybrid",
            segment = VehicleSegment.MPV,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1190,
            engineOrBatterySpec = "1462 cc K15C Smart Hybrid",
            powerOutput = "102 bhp @ 6000 rpm",
            torqueNm = 137,
            tireSpec = "185/65 R15",
            regenNote = "MPV load sensitivity: rear tire scrub increases when fully loaded."
        ),

        // Tata Motors
        IndianVehicleSpec(
            id = "tata_tiago",
            brand = "Tata",
            model = "Tiago",
            variant = "XZ+ 1.2L",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 975,
            engineOrBatterySpec = "1199 cc Revotron Petrol",
            powerOutput = "85 bhp @ 6000 rpm",
            torqueNm = 113,
            tireSpec = "175/60 R15",
            regenNote = "Compact footprint with mechanical front disc / rear drum braking."
        ),
        IndianVehicleSpec(
            id = "tata_tiago_ev",
            brand = "Tata",
            model = "Tiago.ev",
            variant = "LR 24 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1235,
            engineOrBatterySpec = "24 kWh LFP Battery + PMSM",
            powerOutput = "74 bhp electric",
            torqueNm = 114,
            tireSpec = "175/65 R14",
            regenNote = "Multi-level regen cuts brake wear ~70%, though LFP battery adds +260 kg mass."
        ),
        IndianVehicleSpec(
            id = "tata_altroz_diesel",
            brand = "Tata",
            model = "Altroz",
            variant = "XZ+ 1.5L Diesel",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 1120,
            engineOrBatterySpec = "1497 cc Revotorq Turbo Diesel",
            powerOutput = "90 bhp @ 4000 rpm",
            torqueNm = 200,
            tireSpec = "195/55 R16",
            regenNote = "High diesel engine braking aids deceleration on gradual declines."
        ),
        IndianVehicleSpec(
            id = "tata_punch",
            brand = "Tata",
            model = "Punch",
            variant = "Creative 1.2L",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1085,
            engineOrBatterySpec = "1199 cc Revotron Petrol",
            powerOutput = "87 bhp @ 6000 rpm",
            torqueNm = 115,
            tireSpec = "195/60 R16",
            regenNote = "High ground clearance micro-SUV suited for uneven urban craters."
        ),
        IndianVehicleSpec(
            id = "tata_punch_ev",
            brand = "Tata",
            model = "Punch.ev",
            variant = "Empowered+ LR 35 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1290,
            engineOrBatterySpec = "35 kWh Acti.ev LFP + PMSM",
            powerOutput = "120 bhp electric",
            torqueNm = 190,
            tireSpec = "195/60 R16",
            regenNote = "Paddle-controlled 3-level regen significantly lowers brake pad particulates."
        ),
        IndianVehicleSpec(
            id = "tata_nexon_petrol",
            brand = "Tata",
            model = "Nexon",
            variant = "Fearless 1.2L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1285,
            engineOrBatterySpec = "1199 cc Turbocharged Revotron",
            powerOutput = "118 bhp @ 5500 rpm",
            torqueNm = 170,
            tireSpec = "215/60 R16",
            regenNote = "Heavy-duty compact SUV chassis; smooth braking lowers pad PM2.5."
        ),
        IndianVehicleSpec(
            id = "tata_nexon_ev",
            brand = "Tata",
            model = "Nexon.ev",
            variant = "45 kWh Empowered+",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1510,
            engineOrBatterySpec = "45 kWh LFP Battery + Gen-2 Motor",
            powerOutput = "143 bhp electric",
            torqueNm = 215,
            tireSpec = "215/60 R16",
            regenNote = "Strong regen cuts brake dust ~72%; +225 kg battery increases tire PM load."
        ),
        IndianVehicleSpec(
            id = "tata_curvv_ev",
            brand = "Tata",
            model = "Curvv.ev",
            variant = "55 kWh Accomplished+",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1580,
            engineOrBatterySpec = "55 kWh LFP Battery + PMSM",
            powerOutput = "165 bhp electric",
            torqueNm = 215,
            tireSpec = "215/55 R18",
            regenNote = "Coupe EV with R18 low-aspect tires; smooth cornering preserves tread."
        ),
        IndianVehicleSpec(
            id = "tata_harrier",
            brand = "Tata",
            model = "Harrier",
            variant = "Fearless+ 2.0L Kryotec",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 1715,
            engineOrBatterySpec = "1956 cc Kryotec Turbo Diesel",
            powerOutput = "168 bhp @ 3750 rpm",
            torqueNm = 350,
            tireSpec = "235/55 R18",
            regenNote = "1.7-tonne SUV requires early coasting above 60 km/h to limit brake fade."
        ),
        IndianVehicleSpec(
            id = "tata_safari",
            brand = "Tata",
            model = "Safari",
            variant = "Accomplished+ 7-Seater",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 1825,
            engineOrBatterySpec = "1956 cc Kryotec Turbo Diesel",
            powerOutput = "168 bhp @ 3750 rpm",
            torqueNm = 350,
            tireSpec = "245/55 R19",
            regenNote = "High curb mass amplifies both kinetic brake dissipation and tire abrasion."
        ),

        // Mahindra
        IndianVehicleSpec(
            id = "mahindra_xuv3xo",
            brand = "Mahindra",
            model = "XUV 3XO",
            variant = "AX7L 1.2L TGDi",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1410,
            engineOrBatterySpec = "1197 cc mStallion TGDi",
            powerOutput = "129 bhp @ 5000 rpm",
            torqueNm = 230,
            tireSpec = "215/55 R17",
            regenNote = "All-wheel disc brakes handle brisk torque; avoid late intersection stops."
        ),
        IndianVehicleSpec(
            id = "mahindra_thar_roxx",
            brand = "Mahindra",
            model = "Thar Roxx",
            variant = "AX7L 2.2L 4WD",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 1950,
            engineOrBatterySpec = "2184 cc mHawk Diesel",
            powerOutput = "172 bhp @ 3500 rpm",
            torqueNm = 400,
            tireSpec = "255/60 R19",
            regenNote = "Wide all-terrain tires & 1.95t ladder chassis create elevated road dust."
        ),
        IndianVehicleSpec(
            id = "mahindra_scorpion",
            brand = "Mahindra",
            model = "Scorpio-N",
            variant = "Z8L 2.2L Diesel",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 1960,
            engineOrBatterySpec = "2184 cc mHawk Diesel",
            powerOutput = "172 bhp @ 3500 rpm",
            torqueNm = 400,
            tireSpec = "255/60 R18",
            regenNote = "Heavy body-on-frame SUV; anticipative braking saves pad wear."
        ),
        IndianVehicleSpec(
            id = "mahindra_xuv700",
            brand = "Mahindra",
            model = "XUV700",
            variant = "AX7L 2.2L Diesel",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 2010,
            engineOrBatterySpec = "2198 cc mHawk CRDe",
            powerOutput = "182 bhp @ 3500 rpm",
            torqueNm = 450,
            tireSpec = "235/60 R18",
            regenNote = "High-torque 2-tonne highway cruiser; watch lateral cornering PM spikes."
        ),
        IndianVehicleSpec(
            id = "mahindra_be6",
            brand = "Mahindra",
            model = "BE 6",
            variant = "Pack Three 79 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1880,
            engineOrBatterySpec = "79 kWh Blade LFP + RWD",
            powerOutput = "282 bhp electric",
            torqueNm = 380,
            tireSpec = "245/55 R19",
            regenNote = "One-pedal EV regen trims brake PM ~75%; 380 Nm RWD torque stresses rear tread."
        ),
        IndianVehicleSpec(
            id = "mahindra_xev9e",
            brand = "Mahindra",
            model = "XEV 9e",
            variant = "Pack Three 79 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 2140,
            engineOrBatterySpec = "79 kWh Blade LFP + INGLO",
            powerOutput = "282 bhp electric",
            torqueNm = 380,
            tireSpec = "245/55 R19",
            regenNote = "2.14t EV SUV benefits hugely from Level-3 regen while demanding tire rotation."
        ),

        // Hyundai
        IndianVehicleSpec(
            id = "hyundai_exter",
            brand = "Hyundai",
            model = "Exter",
            variant = "SX(O) 1.2L Kappa",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1025,
            engineOrBatterySpec = "1197 cc Kappa Petrol",
            powerOutput = "82 bhp @ 6000 rpm",
            torqueNm = 114,
            tireSpec = "175/65 R15",
            regenNote = "Light urban crossover with gentle brake thermal buildup."
        ),
        IndianVehicleSpec(
            id = "hyundai_i20",
            brand = "Hyundai",
            model = "i20",
            variant = "Asta(O) 1.2L",
            segment = VehicleSegment.HATCHBACK,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1110,
            engineOrBatterySpec = "1197 cc Kappa Petrol",
            powerOutput = "87 bhp @ 6000 rpm",
            torqueNm = 115,
            tireSpec = "195/55 R16",
            regenNote = "Planted hatchback suspension limits vertical bounce dust on patched asphalt."
        ),
        IndianVehicleSpec(
            id = "hyundai_venue_turbo",
            brand = "Hyundai",
            model = "Venue",
            variant = "SX(O) 1.0L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1210,
            engineOrBatterySpec = "998 cc Kappa Turbo GDi",
            powerOutput = "118 bhp @ 6000 rpm",
            torqueNm = 172,
            tireSpec = "215/60 R16",
            regenNote = "7-speed DCT holds gears cleanly; avoid hard stops from turbo boost."
        ),
        IndianVehicleSpec(
            id = "hyundai_verna_turbo",
            brand = "Hyundai",
            model = "Verna",
            variant = "SX(O) 1.5L Turbo",
            segment = VehicleSegment.SEDAN,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1270,
            engineOrBatterySpec = "1482 cc Turbo GDi Petrol",
            powerOutput = "158 bhp @ 5500 rpm",
            torqueNm = 253,
            tireSpec = "205/55 R16",
            regenNote = "High-output mid-size sedan; smooth highway modulation keeps pad PM low."
        ),
        IndianVehicleSpec(
            id = "hyundai_creta_turbo",
            brand = "Hyundai",
            model = "Creta",
            variant = "SX(O) 1.5L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1285,
            engineOrBatterySpec = "1482 cc Turbo GDi Petrol",
            powerOutput = "158 bhp @ 5500 rpm",
            torqueNm = 253,
            tireSpec = "215/60 R17",
            regenNote = "India's benchmark C-SUV; all-4 disc pads shed extra PM under sudden stops."
        ),
        IndianVehicleSpec(
            id = "hyundai_alcazar",
            brand = "Hyundai",
            model = "Alcazar",
            variant = "Signature 1.5L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1560,
            engineOrBatterySpec = "1482 cc Turbo GDi Petrol",
            powerOutput = "158 bhp @ 5500 rpm",
            torqueNm = 253,
            tireSpec = "215/55 R18",
            regenNote = "3-row stretched wheelbase; monitor rear tire wear on coarse surfaces."
        ),
        IndianVehicleSpec(
            id = "hyundai_ioniq5",
            brand = "Hyundai",
            model = "Ioniq 5",
            variant = "RWD 72.6/84 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1830,
            engineOrBatterySpec = "72.6 kWh 800V E-GMP EV",
            powerOutput = "215 bhp electric",
            torqueNm = 350,
            tireSpec = "255/45 R20",
            regenNote = "i-Pedal 800V regen achieves near-zero brake wear in steady urban flow."
        ),

        // Kia
        IndianVehicleSpec(
            id = "kia_sonet",
            brand = "Kia",
            model = "Sonet",
            variant = "GTX+ 1.0L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1230,
            engineOrBatterySpec = "998 cc Smartstream T-GDi",
            powerOutput = "118 bhp @ 6000 rpm",
            torqueNm = 172,
            tireSpec = "215/60 R16",
            regenNote = "Stiffer suspension transmits sharp pothole Z-impacts directly to telemetry."
        ),
        IndianVehicleSpec(
            id = "kia_seltos",
            brand = "Kia",
            model = "Seltos",
            variant = "GTX+ 1.5L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1310,
            engineOrBatterySpec = "1482 cc Smartstream T-GDi",
            powerOutput = "158 bhp @ 5500 rpm",
            torqueNm = 253,
            tireSpec = "215/55 R18",
            regenNote = "18-inch wheels demand careful speed over concrete expansion joints."
        ),
        IndianVehicleSpec(
            id = "kia_carens",
            brand = "Kia",
            model = "Carens",
            variant = "Luxury+ 1.5L Turbo",
            segment = VehicleSegment.MPV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1480,
            engineOrBatterySpec = "1482 cc Smartstream T-GDi",
            powerOutput = "158 bhp @ 5500 rpm",
            torqueNm = 253,
            tireSpec = "205/65 R16",
            regenNote = "7-seat MPV mass spikes braking energy steeply above 55 km/h."
        ),

        // Toyota
        IndianVehicleSpec(
            id = "toyota_hyryder_hybrid",
            brand = "Toyota",
            model = "Urban Cruiser Hyryder",
            variant = "V Strong Hybrid",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1285,
            engineOrBatterySpec = "1490 cc TNGA Strong Hybrid",
            powerOutput = "114 bhp combined",
            torqueNm = 141,
            tireSpec = "215/60 R17",
            regenNote = "Series-parallel Toyota hybrid regen offsets ~68% of friction brake PM."
        ),
        IndianVehicleSpec(
            id = "toyota_innova_hycross",
            brand = "Toyota",
            model = "Innova Hycross",
            variant = "ZX(O) Strong Hybrid",
            segment = VehicleSegment.MPV,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1695,
            engineOrBatterySpec = "1987 cc 5th-Gen Hybrid e-Drive",
            powerOutput = "184 bhp combined",
            torqueNm = 206,
            tireSpec = "225/50 R18",
            regenNote = "Strong hybrid MPV keeps pad wear low despite 1.7t family weight."
        ),
        IndianVehicleSpec(
            id = "toyota_fortuner",
            brand = "Toyota",
            model = "Fortuner",
            variant = "4x4 AT 2.8L Diesel",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_DIESEL,
            kerbWeightKg = 2080,
            engineOrBatterySpec = "2755 cc 1GD-FTV Turbo Diesel",
            powerOutput = "201 bhp @ 3000 rpm",
            torqueNm = 500,
            tireSpec = "265/60 R18",
            regenNote = "Heavy 2.08t 4x4 SUV: high kinetic energy & wide tires elevate dust PM10."
        ),

        // Honda
        IndianVehicleSpec(
            id = "honda_city_ehev",
            brand = "Honda",
            model = "City e:HEV",
            variant = "ZX Strong Hybrid",
            segment = VehicleSegment.SEDAN,
            powertrain = PowertrainType.HYBRID,
            kerbWeightKg = 1393,
            engineOrBatterySpec = "1498 cc i-MMD Dual-Motor Hybrid",
            powerOutput = "124 bhp electric drive",
            torqueNm = 253,
            tireSpec = "185/55 R16",
            regenNote = "B-mode deceleration paddles capture urban kinetic energy smoothly."
        ),
        IndianVehicleSpec(
            id = "honda_elevate",
            brand = "Honda",
            model = "Elevate",
            variant = "ZX 1.5L i-VTEC",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1235,
            engineOrBatterySpec = "1498 cc DOHC i-VTEC",
            powerOutput = "119 bhp @ 6600 rpm",
            torqueNm = 145,
            tireSpec = "215/55 R17",
            regenNote = "Linear NA engine delivery encourages smooth throttle & minimal hard braking."
        ),

        // MG & BYD
        IndianVehicleSpec(
            id = "mg_hector",
            brand = "MG",
            model = "Hector",
            variant = "Savvy Pro 1.5L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1610,
            engineOrBatterySpec = "1451 cc Turbo Intercooled",
            powerOutput = "141 bhp @ 5000 rpm",
            torqueNm = 250,
            tireSpec = "215/55 R18",
            regenNote = "Plush suspension absorbs minor road roughness while 1.6t mass taxes pads."
        ),
        IndianVehicleSpec(
            id = "mg_windsor_ev",
            brand = "MG",
            model = "Windsor EV",
            variant = "Pro 52.9 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1680,
            engineOrBatterySpec = "52.9 kWh Prismatic LFP EV",
            powerOutput = "134 bhp electric",
            torqueNm = 200,
            tireSpec = "215/55 R18",
            regenNote = "Heavy-regen mode keeps urban friction brake PM2.5 near minimum."
        ),
        IndianVehicleSpec(
            id = "mg_zs_ev",
            brand = "MG",
            model = "ZS EV",
            variant = "Essence 50.3 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1547,
            engineOrBatterySpec = "50.3 kWh NMC Battery + PMSM",
            powerOutput = "174 bhp electric",
            torqueNm = 280,
            tireSpec = "215/55 R17",
            regenNote = "KERS 3-stage regen minimizes caliper heat on congested arterial roads."
        ),
        IndianVehicleSpec(
            id = "byd_atto3",
            brand = "BYD",
            model = "Atto 3",
            variant = "Superior 60.48 kWh",
            segment = VehicleSegment.EV,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 1750,
            engineOrBatterySpec = "60.48 kWh Blade LFP e-Platform",
            powerOutput = "201 bhp electric",
            torqueNm = 310,
            tireSpec = "235/50 R18",
            regenNote = "High-efficiency Blade EV; 310 Nm instant torque needs gentle starts."
        ),

        // Skoda, VW, Renault, Nissan
        IndianVehicleSpec(
            id = "skoda_kushaq",
            brand = "Skoda",
            model = "Kushaq",
            variant = "Monte Carlo 1.5 TSI",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1295,
            engineOrBatterySpec = "1498 cc 1.5L TSI EVO ACT",
            powerOutput = "148 bhp @ 5000 rpm",
            torqueNm = 250,
            tireSpec = "205/55 R17",
            regenNote = "Active cylinder tech & tight European chassis control lateral scrub."
        ),
        IndianVehicleSpec(
            id = "vw_virtus_gt",
            brand = "Volkswagen",
            model = "Virtus",
            variant = "GT Plus 1.5L TSI",
            segment = VehicleSegment.SEDAN,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1280,
            engineOrBatterySpec = "1498 cc 1.5L TSI EVO DSG",
            powerOutput = "148 bhp @ 5000 rpm",
            torqueNm = 250,
            tireSpec = "205/55 R16",
            regenNote = "High-speed sedan; DSG downshifts help modulate deceleration smoothly."
        ),
        IndianVehicleSpec(
            id = "renault_kiger",
            brand = "Renault",
            model = "Kiger",
            variant = "RXZ 1.0L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1025,
            engineOrBatterySpec = "999 cc HRA0 Turbo Petrol",
            powerOutput = "99 bhp @ 5000 rpm",
            torqueNm = 160,
            tireSpec = "195/60 R16",
            regenNote = "One of India's lightest compact SUVs (~1025 kg), curbing non-exhaust PM."
        ),
        IndianVehicleSpec(
            id = "nissan_magnite",
            brand = "Nissan",
            model = "Magnite",
            variant = "Tekna+ 1.0L Turbo",
            segment = VehicleSegment.SUV,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 1035,
            engineOrBatterySpec = "999 cc HRA0 Turbo Petrol",
            powerOutput = "99 bhp @ 5000 rpm",
            torqueNm = 160,
            tireSpec = "195/60 R16",
            regenNote = "Lightweight CMF-A+ platform keeps braking energy modest."
        ),

        // 2-Wheeler EVs
        IndianVehicleSpec(
            id = "ola_s1_pro",
            brand = "Ola Electric",
            model = "S1 Pro",
            variant = "Gen 2 (4 kWh)",
            segment = VehicleSegment.TWO_WHEELER,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 115,
            engineOrBatterySpec = "4.0 kWh Li-ion + Mid-Drive",
            powerOutput = "11 kW peak motor",
            torqueNm = 58,
            tireSpec = "110/70-12",
            regenNote = "Ultra-light 2W EV; throttle-twist regen handles most urban slowdowns."
        ),
        IndianVehicleSpec(
            id = "ather_450x",
            brand = "Ather Energy",
            model = "450X",
            variant = "3.7 kWh Pro",
            segment = VehicleSegment.TWO_WHEELER,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 111,
            engineOrBatterySpec = "3.7 kWh IP67 Pack + PMSM",
            powerOutput = "6.4 kW peak motor",
            torqueNm = 26,
            tireSpec = "90/90-12 / 100/80-12",
            regenNote = "Magic Twist coasting regen cuts 2W brake dust while aluminum frame resists jolt."
        ),
        IndianVehicleSpec(
            id = "honda_activa_6g",
            brand = "Honda",
            model = "Activa 6G",
            variant = "Deluxe 110cc",
            segment = VehicleSegment.TWO_WHEELER,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 106,
            engineOrBatterySpec = "109.51 cc eSP HET Petrol",
            powerOutput = "7.7 bhp @ 8000 rpm",
            torqueNm = 8,
            tireSpec = "90/90-12 / 90/100-10",
            regenNote = "India's highest-density urban scooter; CBS drum brakes shed fine dust at frequent signals."
        ),
        IndianVehicleSpec(
            id = "hero_splendor_plus",
            brand = "Hero",
            model = "Splendor+",
            variant = "XTEC 100cc",
            segment = VehicleSegment.TWO_WHEELER,
            powertrain = PowertrainType.ICE_PETROL,
            kerbWeightKg = 112,
            engineOrBatterySpec = "97.2 cc Air-Cooled i3S",
            powerOutput = "7.9 bhp @ 8000 rpm",
            torqueNm = 8,
            tireSpec = "80/100-18",
            regenNote = "Narrow 18-inch commuter tires produce ultra-low road dust resuspension."
        ),

        // E-Rickshaws (Last-Mile Urban Transit)
        IndianVehicleSpec(
            id = "mahindra_treo_yaari",
            brand = "Mahindra",
            model = "Treo Yaari",
            variant = "L3 E-Rickshaw (3.69 kWh)",
            segment = VehicleSegment.E_RICKSHAW,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 365,
            engineOrBatterySpec = "3.69 kWh 48V Li-ion + BLDC",
            powerOutput = "2.0 kW electric",
            torqueNm = 22,
            tireSpec = "3.75-12",
            regenNote = "Low-speed 25 km/h last-mile E-Rickshaw; frequent short stops cause moderate drum wear.",
            regenEfficiencyFactor = 0.55,
            tireWearMultiplier = 0.92
        ),
        IndianVehicleSpec(
            id = "piaggio_ape_ecity",
            brand = "Piaggio",
            model = "Ape E-City",
            variant = "FX Max L5M EV",
            segment = VehicleSegment.E_RICKSHAW,
            powertrain = PowertrainType.EV,
            kerbWeightKg = 415,
            engineOrBatterySpec = "8.0 kWh Fixed Li-ion + 5.4 kW",
            powerOutput = "5.4 kW electric",
            torqueNm = 29,
            tireSpec = "4.00-8",
            regenNote = "Regenerative slowdowns cut urban junction brake PM across full passenger payloads.",
            regenEfficiencyFactor = 0.62,
            tireWearMultiplier = 0.95
        )
    )

    val brands: List<String> = listOf("All") + vehicles.map { it.brand }.distinct()

    fun findById(id: String?): IndianVehicleSpec =
        vehicles.firstOrNull { it.id == id } ?: vehicles.first { it.id == "tata_nexon_petrol" }
}
