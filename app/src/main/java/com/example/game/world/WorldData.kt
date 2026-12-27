package com.example.game.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class AabbCollider(
    val minX: Float, val maxX: Float,
    val minZ: Float, val maxZ: Float,
    val height: Float = 8f,
    val label: String = ""
)

data class ServiceZone(val x: Float, val z: Float, val radius: Float, val name: String, val isFuel: Boolean)
data class TrafficSignal(val x: Float, val z: Float, val axisX: Boolean) // axisX true blocks X movement on red
data class WorldWaypoint(val x: Float, val z: Float)
data class MapLandmark(val name: String, val x: Float, val z: Float, val colorHex: Int, val tpYawDeg: Float = 0f)
data class CoinSpot(val x: Float, val z: Float)
data class ParkedVehicleSpot(val vehicleId: String, val x: Float, val z: Float, val yawDeg: Float)
data class RampDef(val x: Float, val z: Float, val halfW: Float, val length: Float, val height: Float, val yawRad: Float)
data class RoadRespawnPoint(val x: Float, val z: Float, val yawDeg: Float)

object WorldData {
    const val WORLD_HALF = 215f
    const val RIVER_CENTER_X = -46f
    const val RIVER_HALF_W = 13f
    const val WATER_LEVEL = -1.6f

    // Fast-travel & map landmark icons (Core + Highway Town + Outer Highways)
    val LANDMARKS = listOf(
        MapLandmark("India Gate", 0f, -20f, 0xF5B700, 180f),
        MapLandmark("Modern City", 58f, 18f, 0x35B8FF, -90f),
        MapLandmark("City Garage", 38f, 48f, 0x2CC94B, 180f),
        MapLandmark("Fuel Station", 48f, -15f, 0xFF7A00, 0f),
        MapLandmark("River Bridge", -46f, 0f, 0xDCE3ED, 90f),
        MapLandmark("Indian Village", -125f, 10f, 0xFF9F1C, 90f),
        MapLandmark("Jungle Trail", -118f, 122f, 0x22A83C, 0f),
        MapLandmark("Waterfall Hills", 95f, -148f, 0x4FC3F7, -140f),
        MapLandmark("Highway Town", 560f, 0f, 0xF4A259, 90f),
        MapLandmark("Town Bus Stand", 650f, 45f, 0x1D7874, 0f),
        MapLandmark("Town Hospital", 520f, -12f, 0xE52421, 90f),
        MapLandmark("Town Garage", 760f, 14f, 0x2CC94B, 180f),
        MapLandmark("North Mountains", 0f, -950f, 0xB8C7DC, 180f)
    )

    val SERVICE_ZONES = listOf(
        ServiceZone(48f, -15f, 9f, "City Fuel Station", isFuel = true),
        ServiceZone(-102f, -12f, 8.5f, "Village Fuel Pump", isFuel = true),
        ServiceZone(38f, 48f, 10f, "City Garage", isFuel = false),
        ServiceZone(-128f, 34f, 9f, "Village Workshop", isFuel = false),
        ServiceZone(520f, 30f, 12f, "Town Fuel Pump", isFuel = true),
        ServiceZone(760f, 16f, 11f, "Town Garage", isFuel = false)
    )

    val PARKED_VEHICLES = listOf(
        ParkedVehicleSpot("bike_street", 10f, 14f, 20f),
        ParkedVehicleSpot("car_auto", -14f, 12f, 25f),
        ParkedVehicleSpot("car_sedan", 28f, 48f, 90f),
        ParkedVehicleSpot("car_suv", -14f, -14f, -45f),
        ParkedVehicleSpot("car_jeep", -118f, 102f, 15f),
        ParkedVehicleSpot("car_bus", 62f, 52f, 0f),
        ParkedVehicleSpot("car_truck", -116f, -18f, 90f),
        ParkedVehicleSpot("bike_dirt", -112f, 118f, -30f),
        ParkedVehicleSpot("bike_cruiser", 46f, -24f, 180f),
        ParkedVehicleSpot("bike_scooter", -124f, 14f, 110f),
    )

    val RAMPS = listOf(
        RampDef(0f, 56f, 2.8f, 9f, 2.1f, 0f),
        RampDef(75f, 34f, 2.8f, 9f, 2.2f, 0f),
        RampDef(-112f, 62f, 2.6f, 8.5f, 1.8f, 1.57f),
    )

    val SIGNALS = listOf(
        TrafficSignal(0f, 0f, axisX = true),
        TrafficSignal(75f, 0f, axisX = false),
        TrafficSignal(0f, 75f, axisX = true),
        TrafficSignal(0f, -75f, axisX = false),
    )

    // Left-side Indian driving loop waypoints!
    val TRAFFIC_LOOPS: List<List<WorldWaypoint>> = listOf(
        // Inner city highway ring (clockwise -> left lane sits on outer side)
        listOf(
            WorldWaypoint(78f, -72f),
            WorldWaypoint(78f, 78f),
            WorldWaypoint(-3f, 78f),
            WorldWaypoint(-3f, -72f)
        ),
        // Opposite direction inner ring (inner left lane)
        listOf(
            WorldWaypoint(3f, -78f),
            WorldWaypoint(3f, 72f),
            WorldWaypoint(72f, 72f),
            WorldWaypoint(72f, -78f)
        ),
        // Cross-bridge highway East <-> Village West
        listOf(
            WorldWaypoint(110f, 3f),
            WorldWaypoint(-135f, 3f),
            WorldWaypoint(-135f, -3f),
            WorldWaypoint(110f, -3f)
        ),
        // Outer scenic loop (City -> Jungle -> Village -> Bridge)
        listOf(
            WorldWaypoint(0f, 78f),
            WorldWaypoint(-138f, 78f),
            WorldWaypoint(-138f, 138f),
            WorldWaypoint(-78f, 138f),
            WorldWaypoint(-78f, 72f),
            WorldWaypoint(0f, 72f)
        ),
        // Town Bus route: highway -> bus stand -> highway
        path(675, 3, 675, 45, 625, 45, 625, 3, 480, 3, 480, -3, 800, -3, 800, 3),
        // Town North block circuit
        path(483, -3, 717, -3, 717, -67, 483, -67)
    )

    // Town loops (left-hand traffic). Keep these after the city loops.
    const val CITY_LOOPS = 4
    private fun path(vararg p: Int) = List(p.size / 2) { WorldWaypoint(p[it * 2].toFloat(), p[it * 2 + 1].toFloat()) }

    val COINS = listOf(
        // Core City & Ring
        CoinSpot(0f, 26f), CoinSpot(0f, 44f), CoinSpot(0f, 64f),
        CoinSpot(28f, 75f), CoinSpot(54f, 75f), CoinSpot(75f, 48f),
        CoinSpot(75f, 18f), CoinSpot(75f, -32f), CoinSpot(75f, -62f),
        CoinSpot(42f, -75f), CoinSpot(16f, -75f),
        // Bridge & Village
        CoinSpot(-28f, 0f), CoinSpot(-46f, 0f), CoinSpot(-64f, 0f),
        CoinSpot(-96f, 0f), CoinSpot(-124f, 16f), CoinSpot(-138f, -24f),
        // Jungle
        CoinSpot(-95f, 75f), CoinSpot(-132f, 98f), CoinSpot(-144f, 132f),
        CoinSpot(-105f, 145f), CoinSpot(-82f, 122f),
        // Mountains
        CoinSpot(96f, -96f), CoinSpot(118f, -118f), CoinSpot(132f, -138f),
        CoinSpot(105f, -158f), CoinSpot(62f, -165f),
        // East Highway & Highway Town
        CoinSpot(180f, 0f), CoinSpot(280f, 0f), CoinSpot(380f, 0f),
        CoinSpot(480f, 0f), CoinSpot(560f, 0f), CoinSpot(650f, 45f),
        CoinSpot(720f, 0f), CoinSpot(640f, -70f), CoinSpot(640f, 70f)
    )

    // Precomputed static building & landmark colliders (matched to WorldMeshes exact positions)
    val COLLIDERS: List<AabbCollider> = buildList {
        // India Gate monument pillars (you can RIDE right through the central arch!)
        add(AabbCollider(-8.6f, -3.9f, -23.0f, -17.0f, 22f, "India Gate West Pillar"))
        add(AabbCollider(3.9f, 8.6f, -23.0f, -17.0f, 22f, "India Gate East Pillar"))

        // Modern City skyscrapers (East blocks)
        add(AabbCollider(22f, 36f, -60f, -44f, 38f, "Tower A"))
        add(AabbCollider(42f, 60f, -58f, -42f, 46f, "Tower B"))
        add(AabbCollider(22f, 35f, -38f, -24f, 26f, "Plaza Mall"))
        add(AabbCollider(48f, 62f, 24f, 40f, 34f, "Tech Tower"))
        add(AabbCollider(20f, 34f, 22f, 34f, 22f, "City Block"))

        // Observation spire tower (East-Central)
        add(AabbCollider(94f, 102f, -10f, -2f, 52f, "Sky Spire"))

        // Far East City buildings
        add(AabbCollider(92f, 108f, 26f, 44f, 28f, "East Residency"))
        add(AabbCollider(92f, 108f, 52f, 68f, 20f, "Market Complex"))
        add(AabbCollider(92f, 110f, -54f, -36f, 32f, "Metro Heights"))

        // Elevated Highway Flyover cylindrical concrete piers (x=38, z=-28,-12,12,28)
        for (pz in listOf(-28f, -12f, 12f, 28f)) {
            add(AabbCollider(36.65f, 39.35f, pz - 1.35f, pz + 1.35f, 8.2f, "Flyover Pier"))
        }

        // City Fuel station canopy pillars
        add(AabbCollider(43f, 45f, -19f, -17f, 6f, "City Fuel Pillar W"))
        add(AabbCollider(51f, 53f, -19f, -17f, 6f, "City Fuel Pillar E"))

        // Village Fuel station canopy pillars (center -102, -12)
        add(AabbCollider(-107.0f, -106.0f, -15.5f, -14.5f, 6f, "Village Fuel Pillar W"))
        add(AabbCollider(-98.0f, -97.0f, -15.5f, -14.5f, 6f, "Village Fuel Pillar E"))

        // City Garage back wall & front side pillars
        add(AabbCollider(30f, 46f, 56f, 60f, 9f, "Garage Wall"))
        add(AabbCollider(29.9f, 30.9f, 48.3f, 49.3f, 8f, "Garage Pillar W"))
        add(AabbCollider(45.1f, 46.1f, 48.3f, 49.3f, 8f, "Garage Pillar E"))

        // Village Workshop building (-128, 38, size 11x6)
        add(AabbCollider(-133.5f, -122.5f, 35.0f, 41.0f, 7f, "Village Workshop"))

        // Traffic signal poles
        for (sig in SIGNALS) {
            val px = sig.x + 7.2f
            val pz = sig.z + 7.2f
            add(AabbCollider(px - 0.35f, px + 0.35f, pz - 0.35f, pz + 0.35f, 7f, "Signal Pole"))
        }

        // Village houses (West of river)
        add(AabbCollider(-106f, -94f, 22f, 34f, 7f, "Village House 1"))
        add(AabbCollider(-136f, -122f, -32f, -20f, 8f, "Village House 2"))
        add(AabbCollider(-154f, -142f, 12f, 26f, 7f, "Village House 3"))
        add(AabbCollider(-148f, -134f, -54f, -40f, 14f, "Village Temple"))
        add(AabbCollider(-108f, -94f, -42f, -30f, 7f, "Village House 4"))
        add(AabbCollider(-162f, -150f, -14f, -2f, 7f, "Village House 5"))

        // Market stalls
        add(AabbCollider(-119.9f, -116.1f, 13.0f, 15.0f, 3.6f, "Village Stall 1"))
        add(AabbCollider(-113.9f, -110.1f, 13.0f, 15.0f, 3.6f, "Village Stall 2"))
        add(AabbCollider(14.1f, 17.9f, 11.0f, 13.0f, 3.6f, "City Stall 1"))
        add(AabbCollider(19.1f, 22.9f, 11.0f, 13.0f, 3.6f, "City Stall 2"))

        // Jungle shrine
        add(AabbCollider(-115f, -106f, 112f, 121f, 9f, "Jungle Shrine"))
    }

    fun isOnBridge(x: Float, z: Float): Boolean {
        return abs(x - RIVER_CENTER_X) < 16f && (abs(z) < 7.5f || abs(z - 75f) < 7.5f)
    }

    fun getBridgeDeckHeight(x: Float): Float {
        val t = (abs(x - RIVER_CENTER_X) / 16f).coerceIn(0f, 1f)
        return cos(t * Math.PI.toFloat() * 0.5f) * 2.2f
    }

    fun getTerrainHeight(x: Float, z: Float): Float {
        if (!OuterWorld.isCore(x, z)) return OuterWorld.height(x, z)
        // River channel runs North-South along x = -46
        val rDist = abs(x - (RIVER_CENTER_X + sin(z * 0.018f) * 3.5f))
        if (rDist < RIVER_HALF_W + 4f) {
            val factor = ((RIVER_HALF_W + 4f - rDist) / 10f).coerceIn(0f, 1f)
            // Only cut down away from the bridges
            val bridgeFactor = if (abs(z) < 8.5f || abs(z - 75f) < 8.5f) 0f else 1f
            if (bridgeFactor > 0f) {
                return -3.2f * factor
            }
        }

        // Keep city flat & smooth for clean driving
        var h = 0f
        if (x > -24f && x < 118f && z > -86f && z < 86f) {
            h = 0f
        }

        // Rising dramatic Mountains in North-East quadrant (x > 25, z < -85)
        if (z < -78f && x > 10f) {
            val dPeak1 = hypot2(x - 108f, z - (-165f))
            val dPeak2 = hypot2(x - 165f, z - (-125f))
            val dPeak3 = hypot2(x - 52f, z - (-178f))
            val m1 = 38f * exp(-(dPeak1 * dPeak1) / 3600f)
            val m2 = 34f * exp(-(dPeak2 * dPeak2) / 3200f)
            val m3 = 28f * exp(-(dPeak3 * dPeak3) / 2600f)
            h = max(h, m1 + m2 * 0.7f + m3 * 0.6f)
        }

        // Gentle scenic hill ridge in outer North-West & far border walls
        val dEdge = max(abs(x), abs(z))
        if (dEdge > 175f && !OuterWorld.isHighway(x, z)) {
            val rim = ((dEdge - 175f) / 40f).coerceIn(0f, 1.4f)
            h += rim * rim * 14f * (0.75f + 0.25f * sin(x * 0.08f) * cos(z * 0.08f))
        }

        // Subtle rolling jungle hills in South-West (keep trail road low)
        if (x < -72f && z > 84f) {
            val roll = (sin(x * 0.05f) * cos(z * 0.05f) * 1.4f + 0.8f)
            val onTrail = (abs(z - 138f) < 10f || abs(x - (-138f)) < 10f || abs(x - (-78f)) < 10f)
            if (!onTrail) h += roll * 0.75f
        }

        // Flatten mountain road terrace smoothly so bike can climb the waterfall viewpoint
        val hillDist = hypot2(x - 100f, z - (-136f))
        if (hillDist < 42f && z < -82f && x > 40f) {
            val t = ((-82f - z) / 86f).coerceIn(0f, 1f)
            val roadH = t * 9.5f
            val blend = (1f - hillDist / 42f)
            h = h * (1f - blend * 0.78f) + roadH * (blend * 0.78f)
        }

        return h
    }

    /** Returns ground height including arched bridge decks and stunt ramps */
    fun getDriveHeight(x: Float, z: Float): Float {
        var h = getTerrainHeight(x, z)
        if (isOnBridge(x, z)) {
            h = max(h, getBridgeDeckHeight(x))
        }
        // Stunt ramps
        for (ramp in RAMPS) {
            val dx = x - ramp.x
            val dz = z - ramp.z
            val c = cos(-ramp.yawRad); val s = sin(-ramp.yawRad)
            val lx = dx * c + dz * s
            val lz = -dx * s + dz * c
            if (abs(lx) <= ramp.halfW && abs(lz) <= ramp.length * 0.5f) {
                val t = ((lz + ramp.length * 0.5f) / ramp.length).coerceIn(0f, 1f)
                h = max(h, t * ramp.height)
            }
        }
        return h
    }

    fun isInDeepWater(x: Float, z: Float): Boolean {
        if (isOnBridge(x, z)) return false
        return getTerrainHeight(x, z) < WATER_LEVEL + 0.35f
    }

    fun isOnRoad(x: Float, z: Float): Boolean {
        if (!OuterWorld.isCore(x, z)) return OuterWorld.isHighway(x, z) || Town.isStreet(x, z)
        // City cross & highway ring
        if (abs(z) < 6.5f && x > -150f && x < 120f) return true
        if (abs(z - 75f) < 6.5f && x > -148f && x < 90f) return true
        if (abs(z + 75f) < 6.5f && x > -10f && x < 90f) return true
        if (abs(x) < 6.5f && z > -86f && z < 86f) return true
        if (abs(x - 75f) < 6.5f && z > -86f && z < 86f) return true
        // Jungle loop
        if (abs(z - 138f) < 5.5f && x > -145f && x < -70f) return true
        if (abs(x + 138f) < 5.5f && z > 72f && z < 145f) return true
        if (abs(x + 78f) < 5.5f && z > 72f && z < 145f) return true
        // Mountain switchback
        if (x > 46f && x < 152f && z < -78f && z > -172f) {
            val d = abs((x - 100f) * 0.7f + (z + 128f))
            if (d < 14f) return true
        }
        return false
    }

    /** Finds nearest drivable road point across Core, Highway Town, and Outer Cross-Highways */
    fun findNearestRoadPoint(x: Float, z: Float): RoadRespawnPoint {
        // Inside Highway Town
        if (Town.contains(x, z)) {
            val nearestZ = listOf(0f, -70f, 70f).minByOrNull { abs(it - z) } ?: 0f
            val nearestX = Town.CROSS_X.minByOrNull { abs(it - x) } ?: 560f
            return if (abs(z - nearestZ) <= abs(x - nearestX)) {
                RoadRespawnPoint(x.coerceIn(Town.MIN_X + 10f, Town.MAX_X - 10f), nearestZ, 90f)
            } else {
                RoadRespawnPoint(nearestX, z.coerceIn(-130f, 130f), 180f)
            }
        }

        // Outside the hand-built Core: snap to nearest infinite cross-highway (x=0 or z=0)
        if (!OuterWorld.isCore(x, z)) {
            return if (abs(x) <= abs(z)) {
                RoadRespawnPoint(0f, z, if (z < 0f) 0f else 180f)
            } else {
                RoadRespawnPoint(x, 0f, if (x < 0f) 90f else -90f)
            }
        }

        // Inside Core
        val rx = when {
            x < -60f -> -120f
            abs(x - 75f) < abs(x) -> 75f
            else -> 0f
        }
        val rz = when {
            z > 100f -> 138f
            z > 38f -> 75f
            z < -38f -> -75f
            else -> 0f
        }
        return RoadRespawnPoint(rx, rz, 180f)
    }

    fun getZoneName(x: Float, z: Float): String = when {
        Town.contains(x, z) -> when {
            x in 590f..700f && z in 6f..64f -> "Town Bus Stand"
            abs(x - 520f) < 22f && abs(z + 30f) < 20f -> "Town Hospital"
            abs(x - 520f) < 18f && abs(z - 30f) < 16f -> "Town Fuel Pump"
            abs(x - 760f) < 18f && abs(z - 28f) < 16f -> "Town Garage"
            abs(x - 640f) < 26f && abs(z + 100f) < 18f -> "Town School"
            else -> "Highway Town"
        }
        !OuterWorld.isCore(x, z) && z < -600f -> "Northern Mountains"
        !OuterWorld.isCore(x, z) && x > WORLD_HALF -> "East Highway"
        !OuterWorld.isCore(x, z) && x < -WORLD_HALF -> "West Highway"
        !OuterWorld.isCore(x, z) && z > WORLD_HALF -> "South Plains"
        !OuterWorld.isCore(x, z) -> "Countryside Highway"
        abs(x - 0f) < 18f && abs(z + 20f) < 18f -> "India Gate"
        abs(x - 48f) < 12f && abs(z + 15f) < 12f -> "Fuel Station"
        abs(x - 38f) < 12f && abs(z - 48f) < 12f -> "City Garage"
        isOnBridge(x, z) -> "River Bridge"
        x > 30f && z < -82f -> "Waterfall Hills"
        x < -66f && z > 76f -> "Jungle Trail"
        x < -62f -> "Indian Village"
        else -> "Modern City"
    }

    private fun hypot2(x: Float, z: Float): Float = sqrt(x * x + z * z)
}
