package com.example.data

enum class VehicleCategory {
    BIKE, CAR
}

enum class VehicleStyle {
    SPORTS_BIKE,
    STREET_BIKE,
    CRUISER_BIKE,
    DIRT_BIKE,
    SCOOTER,
    SUPERBIKE,
    SEDAN_CAR,
    SUV,
    JEEP,
    BUS,
    TRUCK,
    AUTO_RICKSHAW
}

data class VehicleSpec(
    val id: String,
    val name: String,
    val category: VehicleCategory,
    val style: VehicleStyle,
    val subtitle: String,
    val price: Int,
    val unlockedByDefault: Boolean,
    val topSpeedKmh: Float,
    val acceleration: Float,      // m/s^2
    val braking: Float,           // m/s^2
    val handling: Float,          // steering sharpness
    val leanMaxDeg: Float,        // max lean angle for bikes
    val mass: Float,
    val defaultColorHex: Int,
    val accentColorHex: Int,
    val length: Float,
    val width: Float,
    val wheelRadius: Float,
    val seatHeight: Float,
    val engineBasePitch: Float
)

val PaintPalette: List<Pair<String, Int>> = listOf(
    "Racing Red" to 0xE52421,
    "Gold Fury" to 0xF5B700,
    "Sky Pulse" to 0x0E76D8,
    "India Green" to 0x138808,
    "Saffron Flame" to 0xFF7A00,
    "Stealth Black" to 0x1E232A,
    "Pearl White" to 0xEEF3F9,
    "Royal Purple" to 0x7C2AE8
)

object VehicleCatalog {
    val ALL: List<VehicleSpec> = listOf(
        // === 6 MOTORCYCLES ===
        VehicleSpec(
            id = "bike_street",
            name = "Metro 150 Street",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.STREET_BIKE,
            subtitle = "Agile Indian commuter streetfighter",
            price = 0,
            unlockedByDefault = true,
            topSpeedKmh = 135f,
            acceleration = 14f,
            braking = 22f,
            handling = 2.65f,
            leanMaxDeg = 32f,
            mass = 150f,
            defaultColorHex = 0x0E76D8,
            accentColorHex = 0x1E293B,
            length = 2.05f,
            width = 0.78f,
            wheelRadius = 0.34f,
            seatHeight = 0.80f,
            engineBasePitch = 92f
        ),
        VehicleSpec(
            id = "bike_sports",
            name = "Apex R1000 Sports",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.SPORTS_BIKE,
            subtitle = "Signature red full-fairing beast",
            price = 0,
            unlockedByDefault = true,
            topSpeedKmh = 215f,
            acceleration = 22f,
            braking = 28f,
            handling = 2.85f,
            leanMaxDeg = 38f,
            mass = 195f,
            defaultColorHex = 0xE52421,
            accentColorHex = 0xF5B700,
            length = 2.15f,
            width = 0.82f,
            wheelRadius = 0.35f,
            seatHeight = 0.82f,
            engineBasePitch = 138f
        ),
        VehicleSpec(
            id = "bike_scooter",
            name = "Zippy 125 Scooter",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.SCOOTER,
            subtitle = "Easy city rider with tight turning",
            price = 800,
            unlockedByDefault = false,
            topSpeedKmh = 98f,
            acceleration = 11f,
            braking = 19f,
            handling = 3.1f,
            leanMaxDeg = 26f,
            mass = 110f,
            defaultColorHex = 0x19A8A8,
            accentColorHex = 0xFFF3D4,
            length = 1.85f,
            width = 0.74f,
            wheelRadius = 0.25f,
            seatHeight = 0.76f,
            engineBasePitch = 78f
        ),
        VehicleSpec(
            id = "bike_cruiser",
            name = "Thunder 350 Cruiser",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.CRUISER_BIKE,
            subtitle = "Deep thump highway legend",
            price = 2000,
            unlockedByDefault = false,
            topSpeedKmh = 152f,
            acceleration = 15.5f,
            braking = 23f,
            handling = 2.25f,
            leanMaxDeg = 25f,
            mass = 225f,
            defaultColorHex = 0x22262C,
            accentColorHex = 0xD7DEE8,
            length = 2.30f,
            width = 0.88f,
            wheelRadius = 0.35f,
            seatHeight = 0.73f,
            engineBasePitch = 56f
        ),
        VehicleSpec(
            id = "bike_dirt",
            name = "TrailX 250 Dirt",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.DIRT_BIKE,
            subtitle = "Jungle & mountain off-road specialist",
            price = 3200,
            unlockedByDefault = false,
            topSpeedKmh = 165f,
            acceleration = 19f,
            braking = 25f,
            handling = 3.05f,
            leanMaxDeg = 35f,
            mass = 135f,
            defaultColorHex = 0xFF7A00,
            accentColorHex = 0x181D24,
            length = 2.15f,
            width = 0.84f,
            wheelRadius = 0.39f,
            seatHeight = 0.92f,
            engineBasePitch = 108f
        ),
        VehicleSpec(
            id = "bike_super",
            name = "Vajra H2 Superbike",
            category = VehicleCategory.BIKE,
            style = VehicleStyle.SUPERBIKE,
            subtitle = "Hyper-tuned rocket for highway runs",
            price = 6500,
            unlockedByDefault = false,
            topSpeedKmh = 285f,
            acceleration = 29f,
            braking = 33f,
            handling = 2.95f,
            leanMaxDeg = 42f,
            mass = 210f,
            defaultColorHex = 0x181B22,
            accentColorHex = 0xE52421,
            length = 2.22f,
            width = 0.86f,
            wheelRadius = 0.36f,
            seatHeight = 0.83f,
            engineBasePitch = 165f
        ),

        // === 6 OTHER DRIVABLE VEHICLES ===
        VehicleSpec(
            id = "car_auto",
            name = "Desi Auto Rickshaw",
            category = VehicleCategory.CAR,
            style = VehicleStyle.AUTO_RICKSHAW,
            subtitle = "Iconic Indian three-wheeler city king",
            price = 0,
            unlockedByDefault = true,
            topSpeedKmh = 78f,
            acceleration = 10.5f,
            braking = 17f,
            handling = 2.85f,
            leanMaxDeg = 0f,
            mass = 420f,
            defaultColorHex = 0x138808,
            accentColorHex = 0xF5C400,
            length = 2.65f,
            width = 1.38f,
            wheelRadius = 0.24f,
            seatHeight = 0.72f,
            engineBasePitch = 74f
        ),
        VehicleSpec(
            id = "car_sedan",
            name = "Verna City Sedan",
            category = VehicleCategory.CAR,
            style = VehicleStyle.SEDAN_CAR,
            subtitle = "Smooth city cruiser with handbrake drift",
            price = 0,
            unlockedByDefault = true,
            topSpeedKmh = 165f,
            acceleration = 13.5f,
            braking = 22f,
            handling = 2.1f,
            leanMaxDeg = 0f,
            mass = 1350f,
            defaultColorHex = 0xDCE3ED,
            accentColorHex = 0x283447,
            length = 4.35f,
            width = 1.82f,
            wheelRadius = 0.36f,
            seatHeight = 0.85f,
            engineBasePitch = 64f
        ),
        VehicleSpec(
            id = "car_suv",
            name = "Bharat Storm SUV",
            category = VehicleCategory.CAR,
            style = VehicleStyle.SUV,
            subtitle = "High-ground-clearance white highway SUV",
            price = 3800,
            unlockedByDefault = false,
            topSpeedKmh = 158f,
            acceleration = 12.8f,
            braking = 21f,
            handling = 1.85f,
            leanMaxDeg = 0f,
            mass = 1950f,
            defaultColorHex = 0xF2F5FA,
            accentColorHex = 0x1E2530,
            length = 4.7f,
            width = 1.98f,
            wheelRadius = 0.44f,
            seatHeight = 1.05f,
            engineBasePitch = 52f
        ),
        VehicleSpec(
            id = "car_jeep",
            name = "Ghat 4x4 Jeep",
            category = VehicleCategory.CAR,
            style = VehicleStyle.JEEP,
            subtitle = "Open-top hill climber for jungle trails",
            price = 2800,
            unlockedByDefault = false,
            topSpeedKmh = 138f,
            acceleration = 13.2f,
            braking = 20f,
            handling = 2.05f,
            leanMaxDeg = 0f,
            mass = 1600f,
            defaultColorHex = 0xE8ECEF,
            accentColorHex = 0x2E353E,
            length = 3.9f,
            width = 1.86f,
            wheelRadius = 0.43f,
            seatHeight = 1.02f,
            engineBasePitch = 58f
        ),
        VehicleSpec(
            id = "car_bus",
            name = "INDIA Express Bus",
            category = VehicleCategory.CAR,
            style = VehicleStyle.BUS,
            subtitle = "Heavy highway coach with commanding view",
            price = 5000,
            unlockedByDefault = false,
            topSpeedKmh = 112f,
            acceleration = 7.5f,
            braking = 15f,
            handling = 1.35f,
            leanMaxDeg = 0f,
            mass = 9500f,
            defaultColorHex = 0xEEF2F6,
            accentColorHex = 0x0E76D8,
            length = 8.4f,
            width = 2.45f,
            wheelRadius = 0.52f,
            seatHeight = 1.45f,
            engineBasePitch = 40f
        ),
        VehicleSpec(
            id = "car_truck",
            name = "Desi Cargo Truck",
            category = VehicleCategory.CAR,
            style = VehicleStyle.TRUCK,
            subtitle = "Vibrant painted Indian haulage truck",
            price = 5500,
            unlockedByDefault = false,
            topSpeedKmh = 104f,
            acceleration = 6.8f,
            braking = 14f,
            handling = 1.25f,
            leanMaxDeg = 0f,
            mass = 11000f,
            defaultColorHex = 0xFF7A00,
            accentColorHex = 0x138808,
            length = 7.6f,
            width = 2.42f,
            wheelRadius = 0.54f,
            seatHeight = 1.45f,
            engineBasePitch = 36f
        ),
    )

    val BIKES: List<VehicleSpec> get() = ALL.filter { it.category == VehicleCategory.BIKE }
    val CARS: List<VehicleSpec> get() = ALL.filter { it.category == VehicleCategory.CAR }
    fun byId(id: String): VehicleSpec =
        ALL.find { it.id == id } ?: ALL.find { it.id == "bike_sports" } ?: ALL.first()
}

enum class MissionType {
    BIKE_CHECKPOINTS,
    DELIVERY,
    RACE
}

data class MissionPoint(val x: Float, val z: Float, val label: String)

data class MissionDef(
    val id: String,
    val title: String,
    val type: MissionType,
    val description: String,
    val zoneLabel: String,
    val timeLimitSec: Float,
    val rewardCoins: Int,
    val recommendedVehicleId: String,
    val checkpoints: List<MissionPoint>
)

object MissionCatalog {
    val ALL: List<MissionDef> = listOf(
        MissionDef(
            id = "m_city_sprint",
            title = "India Gate Sprint",
            type = MissionType.BIKE_CHECKPOINTS,
            description = "Blast around the central highway ring and monument plaza through 5 checkpoints.",
            zoneLabel = "City",
            timeLimitSec = 65f,
            rewardCoins = 900,
            recommendedVehicleId = "bike_sports",
            checkpoints = listOf(
                MissionPoint(0f, 32f, "Plaza Start"),
                MissionPoint(0f, 75f, "Boulevard"),
                MissionPoint(75f, 75f, "East Tower"),
                MissionPoint(75f, -75f, "North Corner"),
                MissionPoint(0f, -20f, "India Gate")
            )
        ),
        MissionDef(
            id = "m_village_chai",
            title = "Village Express Delivery",
            type = MissionType.DELIVERY,
            description = "Deliver fresh market parcels from the City Fuel Station across the River Bridge into the Village.",
            zoneLabel = "Village",
            timeLimitSec = 70f,
            rewardCoins = 1200,
            recommendedVehicleId = "bike_street",
            checkpoints = listOf(
                MissionPoint(48f, -15f, "Fuel Pickup"),
                MissionPoint(0f, 0f, "Main Crossing"),
                MissionPoint(-46f, 0f, "River Bridge"),
                MissionPoint(-105f, 10f, "Village Market"),
                MissionPoint(-140f, -35f, "Village Temple")
            )
        ),
        MissionDef(
            id = "m_jungle_trail",
            title = "Jungle Dirt Run",
            type = MissionType.BIKE_CHECKPOINTS,
            description = "Weave along the shaded jungle loop past the forest shrine and riverside turn.",
            zoneLabel = "Jungle",
            timeLimitSec = 75f,
            rewardCoins = 1400,
            recommendedVehicleId = "bike_dirt",
            checkpoints = listOf(
                MissionPoint(-75f, 75f, "Jungle Entry"),
                MissionPoint(-130f, 95f, "Banyan Bend"),
                MissionPoint(-145f, 145f, "Deep Trail"),
                MissionPoint(-85f, 148f, "Forest Shrine"),
                MissionPoint(-50f, 82f, "Bridge Approach")
            )
        ),
        MissionDef(
            id = "m_mountain_climb",
            title = "Waterfall Hill Climb",
            type = MissionType.RACE,
            description = "Race up the mountain switchback road to reach the scenic waterfall overlook before time runs out.",
            zoneLabel = "Mountains",
            timeLimitSec = 80f,
            rewardCoins = 1800,
            recommendedVehicleId = "bike_super",
            checkpoints = listOf(
                MissionPoint(75f, -75f, "Base Gate"),
                MissionPoint(96f, -96f, "Lower Switchback"),
                MissionPoint(118f, -118f, "Mid Ridge"),
                MissionPoint(132f, -138f, "Cliff Bend"),
                MissionPoint(105f, -158f, "Upper Pass"),
                MissionPoint(62f, -165f, "Waterfall View")
            )
        ),
        MissionDef(
            id = "m_town_express",
            title = "Highway Town Run",
            type = MissionType.DELIVERY,
            description = "Cruise east along the open highway all the way to the Highway Town Bus Stand.",
            zoneLabel = "Highway Town",
            timeLimitSec = 75f,
            rewardCoins = 1750,
            recommendedVehicleId = "bike_cruiser",
            checkpoints = listOf(
                MissionPoint(110f, 0f, "City Exit"),
                MissionPoint(260f, 0f, "Open Highway"),
                MissionPoint(435f, 0f, "Town Entry"),
                MissionPoint(560f, 0f, "Town Crossing"),
                MissionPoint(675f, 24f, "Bus Stand Lane"),
                MissionPoint(650f, 45f, "Town Bus Stand")
            )
        ),
        MissionDef(
            id = "m_grand_tour",
            title = "Grand India Tour",
            type = MissionType.RACE,
            description = "The ultimate highway challenge linking City, Bridge, Village, Jungle, and Mountains.",
            zoneLabel = "All Zones",
            timeLimitSec = 140f,
            rewardCoins = 3200,
            recommendedVehicleId = "bike_super",
            checkpoints = listOf(
                MissionPoint(75f, 0f, "City East"),
                MissionPoint(0f, 75f, "South Ring"),
                MissionPoint(-105f, 75f, "Jungle Edge"),
                MissionPoint(-120f, -10f, "Village Hub"),
                MissionPoint(-46f, 0f, "River Bridge"),
                MissionPoint(75f, -110f, "Hill Road"),
                MissionPoint(0f, 0f, "Monument Finish")
            )
        ),
        MissionDef(
            id = "m_cargo_drop",
            title = "Market Supply Drop",
            type = MissionType.DELIVERY,
            description = "Haul urgent supplies from the City Garage straight to the Village Bazaar and back.",
            zoneLabel = "City → Village",
            timeLimitSec = 95f,
            rewardCoins = 1600,
            recommendedVehicleId = "car_suv",
            checkpoints = listOf(
                MissionPoint(38f, 48f, "City Garage"),
                MissionPoint(-46f, 0f, "Bridge West"),
                MissionPoint(-125f, 18f, "Village Bazaar"),
                MissionPoint(-46f, 0f, "Bridge East"),
                MissionPoint(48f, -15f, "Fuel Drop")
            )
        )
    )
}

enum class GraphicsQuality(val label: String, val drawDistance: Float, val fogDensity: Float) {
    LOW("Low", 160f, 0.0085f),
    MEDIUM("Medium", 250f, 0.0056f),
    HIGH("High", 340f, 0.0040f)
}

enum class DayNightMode(val label: String) {
    AUTO("Auto Cycle"),
    DAY("Sunny Day"),
    SUNSET("Golden Sunset"),
    NIGHT("City Night")
}

enum class SteeringMode(val label: String) {
    BUTTONS("Buttons"),
    WHEEL("Wheel"),
    JOYSTICK("Joystick"),
    TILT("Tilt Phone")
}

enum class CameraMode(val label: String) {
    CHASE("Chase"),
    CLOSE("Close"),
    FAR("Scenic"),
    COCKPIT("Driver"),
    FRONT("Front"),
    SIDE("Side")
}

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val dayNightMode: DayNightMode = DayNightMode.DAY,
    val trafficDensity: Int = 14, // 0..24
    val masterVolume: Float = 0.85f,
    val engineVolume: Float = 0.70f,
    val sfxVolume: Float = 0.85f,
    val soundEnabled: Boolean = true,
    val steeringMode: SteeringMode = SteeringMode.BUTTONS,
    val steeringSensitivity: Float = 1.0f,
    val controlOpacity: Float = 0.88f,
    val vibrationEnabled: Boolean = true,
    val controlScale: Float = 1.0f
)

data class SaveData(
    val coins: Int = 2500,
    val unlockedVehicleIds: Set<String> = VehicleCatalog.ALL.filter { it.unlockedByDefault }.map { it.id }.toSet(),
    val selectedVehicleId: String = "bike_sports",
    val vehicleColors: Map<String, Int> = emptyMap(),
    val completedMissionIds: Set<String> = emptySet(),
    val totalDistanceKm: Float = 0f,
    val settings: GameSettings = GameSettings(),
    val selectedMapId: String = "india_classic"
)

enum class AppScreen {
    SPLASH,
    LOADING,
    MAIN_MENU,
    PLAYING,
    GARAGE,
    MISSIONS,
    SETTINGS
}
