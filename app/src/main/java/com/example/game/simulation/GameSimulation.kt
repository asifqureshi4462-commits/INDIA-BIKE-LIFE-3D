package com.example.game.simulation

import com.example.data.CameraMode
import com.example.data.DayNightMode
import com.example.data.GameSettings
import com.example.data.MissionDef
import com.example.data.VehicleCatalog
import com.example.data.VehicleCategory
import com.example.data.VehicleSpec
import com.example.data.VehicleStyle
import com.example.game.world.maps.GameMap
import com.example.game.world.maps.Maps
import com.example.game.world.Town
import com.example.game.world.WorldData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

enum class SimMode {
    MENU_ORBIT,
    GARAGE_SHOWCASE,
    PLAYING,
    PAUSED
}

data class VehicleEntity(
    val id: String,
    val spec: VehicleSpec,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float = 0f,
    var vy: Float = 0f,
    var pitch: Float = 0f,
    var roll: Float = 0f,
    var steerAngle: Float = 0f,
    var wheelSpin: Float = 0f,
    var colorHex: Int = spec.defaultColorHex,
    var fuel: Float = 100f,
    var health: Float = 100f,
    var braking: Boolean = false
)

const val CITY_POOL = 24

data class TrafficEntity(
    val style: VehicleStyle,
    val loopIndex: Int,
    var wpIndex: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float,
    val cruiseSpeed: Float,
    var wheelSpin: Float = 0f,
    val colorHex: Int,
    val length: Float,
    val width: Float
)

data class PedestrianEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    val minCoord: Float,
    val maxCoord: Float,
    val walkAlongZ: Boolean,
    var dir: Float,
    val speed: Float,
    var walkCycle: Float,
    val shirtColorHex: Int
)

data class HudSnapshot(
    val inVehicle: Boolean = true,
    val vehicleName: String = "Apex R1000 Sports",
    val vehicleStyle: VehicleStyle = VehicleStyle.SPORTS_BIKE,
    val speedKmh: Int = 0,
    val gear: Int = 1,
    val rpmRatio: Float = 0f,
    val fuel: Float = 100f,
    val health: Float = 100f,
    val nitro: Float = 100f,
    val zoneName: String = "Modern City",
    val nearbyVehicleName: String? = null,
    val playerX: Float = 0f,
    val playerZ: Float = 14f,
    val playerYaw: Float = PI.toFloat(),
    val activeMissionTitle: String? = null,
    val activeMissionType: String? = null,
    val checkpointIndex: Int = 0,
    val checkpointTotal: Int = 0,
    val checkpointX: Float = 0f,
    val checkpointZ: Float = 0f,
    val distanceToTargetM: Int = 0,
    val missionTimeLeftSec: Float = 0f,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val dayProgress: Float = 0.28f, // 0=midnight, 0.5=noon
    val isNight: Boolean = false,
    val activeTrafficCount: Int = 0,
    val trafficPoints: List<Pair<Float, Float>> = emptyList(),
    val vehiclePoints: List<Triple<Float, Float, String>> = emptyList(),
    val headlightOn: Boolean = false,
    val speedRatio: Float = 0f,
    val activeTopSpeedKmh: Float = 215f,
    val activeEnginePitch: Float = 138f
)

data class InputState(
    var throttle: Boolean = false,
    var brake: Boolean = false,
    var steerLeft: Boolean = false,
    var steerRight: Boolean = false,
    var handbrake: Boolean = false,
    var nitro: Boolean = false,
    var tiltSteer: Float = 0f, // -1 (left) .. +1 (right)
    var analogSteer: Float = 0f, // wheel / joystick, -1 .. +1
    var joyX: Float = 0f,      // -1 .. +1
    var joyY: Float = 0f,      // -1 (down) .. +1 (up)
    var sprint: Boolean = false,
    var jumpQueued: Boolean = false,
    var horn: Boolean = false
)

interface SimEventListener {
    fun onToast(msg: String)
    fun onCoinCollected(amount: Int)
    fun onCrash(intensity: Float)
    fun onJump()
    fun onMissionComplete(mission: MissionDef, reward: Int)
    fun onMissionFailed(mission: MissionDef)
    fun onCheckpoint(index: Int, total: Int)
    fun onDistanceDriven(deltaKm: Float)
}

class GameSimulation(var listener: SimEventListener? = null) {
    @Volatile var mode: SimMode = SimMode.MENU_ORBIT
    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var cameraMode: CameraMode = CameraMode.CHASE
    @Volatile var headlightsToggle: Boolean = false

    val input = InputState()

    /** Active world. Change it with [loadMap]; while the renderer runs, do so through [post]. */
    @Volatile var map: GameMap = Maps.ALL.first()
        private set
    private val commands = java.util.concurrent.ConcurrentLinkedQueue<() -> Unit>()

    /** Run an action on the simulation (GL) thread at the start of the next frame. */
    fun post(action: () -> Unit) { commands.add(action) }

    fun loadMap(id: String) {
        val next = Maps.byId(id)
        if (next === map) return
        val main = worldVehicles.first()
        map = next
        resetWorld(main.spec, main.colorHex)
    }

    // Player on-foot state
    var playerX = 0f
    var playerY = 0f
    var playerZ = 18f
    var playerVy = 0f
    var playerYaw = PI.toFloat() // Facing India Gate (-Z)
    var playerOnGround = true
    var playerWalkCycle = 0f
    var playerMoveSpeed = 0f
    var inVehicle = true
    var activeVehicleIndex = 0 // index in worldVehicles

    // World drivable vehicles (index 0 is always the player's equipped main vehicle)
    val worldVehicles = mutableListOf<VehicleEntity>()
    val traffic = mutableListOf<TrafficEntity>()
    val pedestrians = mutableListOf<PedestrianEntity>()
    val collectedCoins = mutableSetOf<Int>()

    // Garage showcase preview vehicle
    var showcaseSpec: VehicleSpec = VehicleCatalog.byId("bike_sports")
    var showcaseColorHex: Int = showcaseSpec.defaultColorHex
    var showcaseYaw = 0.65f
    var garageDragVel = 0f

    // Day/night clock (0.0=midnight, 0.25=sunrise, 0.50=noon, 0.75=sunset)
    var dayProgress = 0.42f
    var elapsedTime = 0f
    var trafficSignalPhase = 0f

    // Active mission
    var activeMission: MissionDef? = null
    var checkpointIdx = 0
    var missionTimeLeft = 0f
    var nitroFuel = 100f

    // Smooth camera state
    var camX = 0f; var camY = 5f; var camZ = 30f
    var lookX = 0f; var lookY = 1.6f; var lookZ = 12f
    private var crashCooldown = 0f
    private var serviceToastCooldown = 0f
    private var outOfFuelCooldown = 0f
    private var coinCooldown = 0f
    private var distAccumulatorM = 0f
    private var reverseHoldTimer = 0f
    private var snapshotTimer = 0f
    private var cachedTrafficPts: List<Pair<Float, Float>> = emptyList()
    private var cachedVehiclePts: List<Triple<Float, Float, String>> = emptyList()

    // Thread-safe snapshot
    @Volatile var snapshot: HudSnapshot = HudSnapshot()
        private set

    init {
        resetWorld(VehicleCatalog.byId("bike_sports"), VehicleCatalog.byId("bike_sports").defaultColorHex)
    }

    fun resetWorld(playerSpec: VehicleSpec, colorHex: Int) {
        worldVehicles.clear()
        worldVehicles.add(
            VehicleEntity(
                id = "player_main",
                spec = playerSpec,
                x = map.spawnX,
                y = map.driveHeight(map.spawnX, map.spawnZ),
                z = map.spawnZ,
                yaw = Math.toRadians(map.spawnYawDeg.toDouble()).toFloat(),
                colorHex = colorHex
            )
        )
        for ((idx, spot) in map.parkedVehicles.withIndex()) {
            val spec = VehicleCatalog.byId(spot.vehicleId)
            val y = map.driveHeight(spot.x, spot.z)
            worldVehicles.add(
                VehicleEntity(
                    id = "parked_$idx",
                    spec = spec,
                    x = spot.x, y = y, z = spot.z,
                    yaw = Math.toRadians(spot.yawDeg.toDouble()).toFloat(),
                    colorHex = spec.defaultColorHex
                )
            )
        }

        activeVehicleIndex = 0
        inVehicle = true
        playerX = map.spawnX; playerY = worldVehicles[0].y; playerZ = map.spawnZ; playerYaw = worldVehicles[0].yaw
        nitroFuel = 100f
        reverseHoldTimer = 0f
        collectedCoins.clear()
        activeMission = null
        checkpointIdx = 0
        missionTimeLeft = 0f
        traffic.clear()
        pedestrians.clear()
        if (map.isClassic) {
            spawnTrafficPool()
            spawnTownTraffic()
            spawnPedestrians()
        }
        snapCameraBehindActive()
        snapshotTimer = 1f
        updateSnapshot(forcePoints = true)
    }

    fun setEquippedVehicle(spec: VehicleSpec, colorHex: Int) {
        val main = worldVehicles.firstOrNull()
        if (main != null) {
            val x = main.x; val z = main.z; val yaw = main.yaw
            worldVehicles[0] = VehicleEntity(
                id = "player_main",
                spec = spec,
                x = x, y = map.driveHeight(x, z), z = z, yaw = yaw,
                colorHex = colorHex
            )
        }
        showcaseSpec = spec
        showcaseColorHex = colorHex
        updateSnapshot(forcePoints = true)
    }

    fun startMission(mission: MissionDef) {
        activeMission = mission
        checkpointIdx = 0
        missionTimeLeft = mission.timeLimitSec
        val start = mission.checkpoints.first()
        val next = mission.checkpoints.getOrNull(1) ?: start
        val yaw = atan2(next.x - start.x, next.z - start.z)
        teleportTo(start.x, start.z, Math.toDegrees(yaw.toDouble()).toFloat())
        if (!inVehicle) {
            activeVehicleIndex = 0
            inVehicle = true
            val v = worldVehicles[0]
            v.x = start.x; v.z = start.z; v.y = map.driveHeight(start.x, start.z); v.yaw = yaw
            v.speed = 0f; v.fuel = 100f; v.health = 100f
        }
        mode = SimMode.PLAYING
        listener?.onToast("Mission: ${mission.title}!")
    }

    fun cancelMission() {
        activeMission = null
        checkpointIdx = 0
        missionTimeLeft = 0f
    }

    fun teleportTo(x: Float, z: Float, yawDeg: Float) {
        val y = map.driveHeight(x, z)
        val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
        if (inVehicle && activeVehicleIndex in worldVehicles.indices) {
            val v = worldVehicles[activeVehicleIndex]
            v.x = x; v.y = y; v.z = z; v.yaw = yaw; v.speed = 0f; v.vy = 0f
        }
        playerX = x; playerY = y; playerZ = z; playerYaw = yaw; playerVy = 0f
        snapCameraBehindActive()
    }

    fun respawnOnNearestRoad() {
        val cur = worldVehicles.getOrNull(activeVehicleIndex)
        val px = if (inVehicle && cur != null) cur.x else playerX
        val pz = if (inVehicle && cur != null) cur.z else playerZ
        val pt = map.nearestRoadPoint(px, pz)
        teleportTo(pt.x, pt.z, pt.yawDeg)
        if (inVehicle && cur != null) {
            cur.health = cur.health.coerceAtLeast(60f)
            cur.fuel = cur.fuel.coerceAtLeast(40f)
        }
        listener?.onToast("Respawned on nearest road")
    }

    fun cycleCamera() {
        val modes = CameraMode.entries
        cameraMode = modes[(cameraMode.ordinal + 1) % modes.size]
        listener?.onToast("Camera: ${cameraMode.label}")
    }

    fun toggleHeadlights() {
        headlightsToggle = !headlightsToggle
    }

    fun toggleMountVehicle() {
        if (inVehicle) {
            val v = worldVehicles[activeVehicleIndex]
            val rx = -cos(v.yaw)
            val rz = sin(v.yaw)
            playerX = v.x - rx * (v.spec.width * 0.8f + 1.0f)
            playerZ = v.z - rz * (v.spec.width * 0.8f + 1.0f)
            playerY = map.driveHeight(playerX, playerZ, playerY)
            playerYaw = v.yaw
            playerVy = 0f
            v.speed *= 0.35f
            inVehicle = false
            listener?.onToast("On Foot — Tap Mount near any vehicle")
        } else {
            val idx = findNearestVehicleIndex(5.2f)
            if (idx >= 0) {
                activeVehicleIndex = idx
                inVehicle = true
                listener?.onToast("Driving ${worldVehicles[idx].spec.name}")
            } else {
                listener?.onToast("Walk closer to a bike or car")
            }
        }
    }

    fun findNearestVehicleIndex(maxDist: Float): Int {
        var bestIdx = -1
        var bestD = maxDist * maxDist
        for (i in worldVehicles.indices) {
            val v = worldVehicles[i]
            val dx = v.x - playerX
            val dz = v.z - playerZ
            val d2 = dx * dx + dz * dz
            if (d2 < bestD) {
                bestD = d2
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun spawnTrafficPool() {
        traffic.clear()
        val styles = listOf(
            Pair(VehicleStyle.AUTO_RICKSHAW, 0xF5C400),
            Pair(VehicleStyle.SEDAN_CAR, 0xDCE3ED),
            Pair(VehicleStyle.STREET_BIKE, 0x0E76D8),
            Pair(VehicleStyle.SCOOTER, 0x19A8A8),
            Pair(VehicleStyle.SUV, 0xF2F5FA),
            Pair(VehicleStyle.BUS, 0x0E76D8),
            Pair(VehicleStyle.TRUCK, 0xFF7A00),
            Pair(VehicleStyle.SEDAN_CAR, 0xD92B28),
        )
        for (i in 0 until CITY_POOL) {
            val loopIdx = i % WorldData.CITY_LOOPS
            val loop = WorldData.TRAFFIC_LOOPS[loopIdx]
            val wpIdx = i % loop.size
            val nextIdx = (wpIdx + 1) % loop.size
            val a = loop[wpIdx]; val b = loop[nextIdx]
            val frac = ((i * 0.37f) % 0.9f)
            val x = a.x + (b.x - a.x) * frac
            val z = a.z + (b.z - a.z) * frac
            val yaw = atan2(b.x - a.x, b.z - a.z)
            val (style, col) = styles[i % styles.size]
            val (len, wid, spd) = when (style) {
                VehicleStyle.BUS -> Triple(8.2f, 2.4f, 8.8f)
                VehicleStyle.TRUCK -> Triple(7.5f, 2.4f, 7.8f)
                VehicleStyle.AUTO_RICKSHAW -> Triple(2.6f, 1.4f, 8.2f)
                VehicleStyle.STREET_BIKE, VehicleStyle.SCOOTER -> Triple(2.0f, 0.8f, 11.5f)
                else -> Triple(4.3f, 1.8f, 10.6f)
            }
            traffic.add(
                TrafficEntity(
                    style = style, loopIndex = loopIdx, wpIndex = nextIdx,
                    x = x, y = map.driveHeight(x, z), z = z,
                    yaw = yaw, speed = spd, cruiseSpeed = spd,
                    colorHex = col, length = len, width = wid
                )
            )
        }
    }

    /** City pool follows the density setting; town vehicles are always on. */
    fun trafficActive(i: Int) = i < settings.trafficDensity || i >= CITY_POOL

    private fun spawnTownTraffic() {
        val styles = listOf(
            VehicleStyle.BUS, VehicleStyle.AUTO_RICKSHAW, VehicleStyle.STREET_BIKE, VehicleStyle.SCOOTER,
            VehicleStyle.SEDAN_CAR, VehicleStyle.TRUCK, VehicleStyle.BUS, VehicleStyle.SUV
        )
        val colors = intArrayOf(0xD62828, 0xF5C400, 0x0E76D8, 0x19A8A8, 0xDCE3ED, 0xFF7A00, 0x1D6FB8, 0xF2F5FA)
        for ((i, style) in styles.withIndex()) {
            val loopIdx = WorldData.CITY_LOOPS + i % 2
            val loop = WorldData.TRAFFIC_LOOPS[loopIdx]
            val wp = (i / 2 * 2) % loop.size
            val a = loop[wp]; val b = loop[(wp + 1) % loop.size]
            val x = (a.x + b.x) / 2; val z = (a.z + b.z) / 2
            val (len, wid) = when (style) {
                VehicleStyle.BUS -> 8.2f to 2.4f
                VehicleStyle.TRUCK -> 7.5f to 2.4f
                VehicleStyle.AUTO_RICKSHAW -> 2.6f to 1.4f
                VehicleStyle.STREET_BIKE, VehicleStyle.SCOOTER -> 2.0f to 0.8f
                else -> 4.3f to 1.8f
            }
            traffic.add(
                TrafficEntity(
                    style = style, loopIndex = loopIdx, wpIndex = (wp + 1) % loop.size,
                    x = x, y = 0f, z = z, yaw = atan2(b.x - a.x, b.z - a.z),
                    speed = 0f, cruiseSpeed = 7.2f,
                    colorHex = colors[i], length = len, width = wid
                )
            )
        }
    }

    fun step(rawDt: Float) {
        while (true) (commands.poll() ?: break).invoke()
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        map.updateActors(dt, playerX, playerZ)
        elapsedTime += dt
        trafficSignalPhase = (trafficSignalPhase + dt) % 18f
        if (crashCooldown > 0f) crashCooldown -= dt
        if (serviceToastCooldown > 0f) serviceToastCooldown -= dt
        if (outOfFuelCooldown > 0f) outOfFuelCooldown -= dt
        if (coinCooldown > 0f) coinCooldown -= dt

        dayProgress = when (settings.dayNightMode) {
            DayNightMode.DAY -> 0.44f
            DayNightMode.SUNSET -> 0.74f
            DayNightMode.NIGHT -> 0.02f
            DayNightMode.AUTO -> (dayProgress + dt * 0.0055f) % 1f
        }

        snapshotTimer += dt
        val shouldRefreshPoints = snapshotTimer >= 0.05f
        if (shouldRefreshPoints) snapshotTimer = 0f

        if (mode == SimMode.PAUSED) {
            updateSnapshot(forcePoints = shouldRefreshPoints)
            return
        }

        updateTraffic(dt)
        updatePedestrians(dt)

        if (mode == SimMode.GARAGE_SHOWCASE) {
            showcaseYaw += dt * 0.55f + garageDragVel * dt
            garageDragVel *= 0.90f
            updateSnapshot(forcePoints = shouldRefreshPoints)
            return
        }

        if (mode == SimMode.MENU_ORBIT) {
            val v = worldVehicles.firstOrNull()
            if (v != null) {
                val r = 7.4f
                val a = elapsedTime * 0.36f
                camX = v.x + sin(a) * r
                camZ = v.z + cos(a) * r
                camY = v.y + 2.5f + sin(a * 0.7f) * 0.45f
                lookX = v.x
                lookY = v.y + 1.15f
                lookZ = v.z - 1.2f
            }
            updateSnapshot(forcePoints = shouldRefreshPoints)
            return
        }

        if (inVehicle && activeVehicleIndex in worldVehicles.indices) {
            updateActiveVehicle(worldVehicles[activeVehicleIndex], dt)
        } else {
            updatePlayerOnFoot(dt)
        }

        updateMissionsAndCoins(dt)
        updateServiceZones(dt)
        updateCamera(dt)
        updateSnapshot(forcePoints = shouldRefreshPoints)
    }

    private fun updateActiveVehicle(v: VehicleEntity, dt: Float) {
        val spec = v.spec
        val isBike = spec.category == VehicleCategory.BIKE

        val btnSteer = (if (input.steerRight) 1f else 0f) - (if (input.steerLeft) 1f else 0f)
        val steerInput = (btnSteer + (input.tiltSteer + input.analogSteer) * settings.steeringSensitivity).coerceIn(-1f, 1f)

        val maxSpeedMs = (spec.topSpeedKmh / 3.6f) * if (input.nitro && nitroFuel > 2f) 1.28f else 1.0f
        if (input.nitro && input.throttle && nitroFuel > 0f && v.fuel > 0f) {
            nitroFuel = (nitroFuel - dt * 26f).coerceAtLeast(0f)
        } else {
            nitroFuel = (nitroFuel + dt * 9f).coerceAtMost(100f)
        }

        v.braking = input.brake || input.handbrake

        if (input.throttle) {
            reverseHoldTimer = 0f
            if (v.fuel > 0.1f) {
                val boost = if (input.nitro && nitroFuel > 2f) 1.55f else 1.0f
                val speedFactor = (1f - (v.speed / maxSpeedMs).coerceIn(0f, 0.92f) * 0.45f)
                v.speed += spec.acceleration * boost * speedFactor * dt
                v.fuel = (v.fuel - dt * 0.35f).coerceAtLeast(0f)
            } else {
                if (v.speed > 0f) v.speed = (v.speed - 5.2f * dt).coerceAtLeast(0f)
                if (outOfFuelCooldown <= 0f) {
                    listener?.onToast("Out of fuel! Stop at a Fuel Station or Respawn")
                    outOfFuelCooldown = 4.0f
                }
            }
        } else if (input.brake) {
            if (v.speed > 0.6f) {
                reverseHoldTimer = 0f
                v.speed = (v.speed - spec.braking * dt).coerceAtLeast(0f)
            } else if (v.fuel > 0.1f) {
                reverseHoldTimer += dt
                if (reverseHoldTimer >= 0.28f) {
                    v.speed -= spec.acceleration * 0.50f * dt
                } else {
                    v.speed = 0f
                }
            }
        } else {
            reverseHoldTimer = 0f
            val drag = if (input.handbrake) 16f else 0.7f + 0.0016f * v.speed * v.speed
            if (v.speed > 0f) v.speed = (v.speed - drag * dt).coerceAtLeast(0f)
            else v.speed = (v.speed + drag * dt).coerceAtMost(0f)
        }

        if (input.handbrake && abs(v.speed) > 0.3f) {
            v.speed *= (1f - dt * 2.4f).coerceAtLeast(0.5f)
        }

        v.speed = v.speed.coerceIn(-maxSpeedMs * 0.28f, maxSpeedMs)

        val speedAbs = abs(v.speed)
        val turnAuthority = (speedAbs / 5f).coerceIn(0f, 1f) * (1f - (speedAbs / 80f).coerceIn(0f, 0.38f))
        val reverseFlip = if (v.speed < -0.2f) -1f else 1f
        val driftBoost = if (input.handbrake && !isBike && speedAbs > 6f) 1.45f else 1.0f
        // Handlebar takes a moment to move; tyre grip limits how sharply we turn at speed
        v.steerAngle += (steerInput * 28f - v.steerAngle) * (dt * 9f).coerceAtMost(1f)
        val grip = if (input.handbrake) 16f else 11f
        val yawLimit = grip / speedAbs.coerceAtLeast(1f)
        val yawRate = (-(v.steerAngle / 28f) * spec.handling * turnAuthority * driftBoost)
            .coerceIn(-yawLimit, yawLimit) * reverseFlip
        v.yaw += yawRate * dt

        val fx = sin(v.yaw)
        val fz = cos(v.yaw)
        val nextX = (v.x + fx * v.speed * dt).coerceIn(-map.halfSize + 8f, map.halfSize - 8f)
        val nextZ = (v.z + fz * v.speed * dt).coerceIn(-map.halfSize + 8f, map.halfSize - 8f)

        val radius = spec.width * 0.55f + 0.35f
        if (checkStaticCollision(nextX, nextZ, radius, v.y)) {
            if (speedAbs > 4f && crashCooldown <= 0f) {
                v.health = (v.health - speedAbs * 0.45f).coerceAtLeast(10f)
                listener?.onCrash((speedAbs / 28f).coerceIn(0.3f, 1f))
                crashCooldown = 0.45f
            }
            // Glancing hit: slide along the wall. Head-on hit: small bounce back
            val slideX = !checkStaticCollision(nextX, v.z, radius, v.y) && abs(fx) > 0.35f
            val slideZ = !checkStaticCollision(v.x, nextZ, radius, v.y) && abs(fz) > 0.35f
            if (slideX) { v.x = nextX; v.speed *= (1f - dt * 2.5f) }
            else if (slideZ) { v.z = nextZ; v.speed *= (1f - dt * 2.5f) }
            else v.speed = -v.speed * 0.2f
        } else {
            v.x = nextX
            v.z = nextZ
        }

        if (map.isInDeepWater(v.x, v.z)) {
            v.speed *= 0.65f
            val pushDir = map.waterPushDir(v.x)
            v.x += pushDir * 1.4f
        }

        val groundH = map.driveHeight(v.x, v.z, v.y)
        // Away from the original map there are no jump ramps, so tyres hold gentle descents
        if (!map.isClassic && v.vy <= 0.2f && v.y - groundH in 0f..0.45f) v.y = groundH
        if (v.y > groundH + 0.12f || v.vy > 0.2f) {
            v.vy -= 19.5f * dt
            v.y += v.vy * dt
            if (v.y <= groundH) {
                v.y = groundH
                if (v.vy < -6f && crashCooldown <= 0f) {
                    listener?.onCrash(0.45f)
                    crashCooldown = 0.4f
                }
                v.vy = 0f
            }
        } else {
            val prevH = v.y
            v.y = groundH
            val climbRate = (groundH - prevH) / dt
            if (climbRate > 3.2f && speedAbs > 10f && map.isClassic) {
                v.vy = climbRate.coerceAtMost(9.5f)
            } else if (climbRate > 0f && !map.isClassic) {
                // Climbing costs speed and descending adds it
                v.speed -= (climbRate / speedAbs.coerceAtLeast(1f)).coerceAtMost(0.2f) * 6f * dt * sign(v.speed)
            } else if (climbRate < 0f && !map.isClassic && speedAbs > 1f) {
                v.speed += (-climbRate / speedAbs).coerceAtMost(0.2f) * 4f * dt * sign(v.speed)
            }
        }

        val targetRoll = if (isBike) {
            Math.toDegrees(atan2((-yawRate * v.speed).toDouble(), 9.8)).toFloat()
                .coerceIn(-spec.leanMaxDeg, spec.leanMaxDeg)
        } else {
            -steerInput * 4.5f * (speedAbs / 20f).coerceIn(0f, 1f)
        }
        v.roll += (targetRoll - v.roll) * (dt * 9f).coerceAtMost(1f)

        val aheadH = map.driveHeight(v.x + fx * 1.6f, v.z + fz * 1.6f, v.y)
        val behindH = map.driveHeight(v.x - fx * 1.6f, v.z - fz * 1.6f, v.y)
        val slopePitch = -Math.toDegrees(atan2((aheadH - behindH).toDouble(), 3.2)).toFloat().coerceIn(-25f, 25f)
        val accelPitch = if (input.throttle && v.fuel > 0.1f) {
            if (isBike && input.nitro && speedAbs > 8f) -7.5f else -3.0f
        } else if (v.braking && v.speed > 2f) 3.8f else 0f
        v.pitch += (slopePitch + accelPitch - v.pitch) * (dt * 10f).coerceAtMost(1f)

        v.wheelSpin += (v.speed / spec.wheelRadius.coerceAtLeast(0.2f)) * dt

        playerX = v.x; playerY = v.y; playerZ = v.z; playerYaw = v.yaw

        distAccumulatorM += speedAbs * dt
        if (distAccumulatorM >= 50f) {
            listener?.onDistanceDriven(distAccumulatorM / 1000f)
            distAccumulatorM = 0f
        }

        for (i in worldVehicles.indices) {
            if (i == activeVehicleIndex) continue
            val other = worldVehicles[i]
            val dxO = v.x - other.x
            val dzO = v.z - other.z
            val minDist = (spec.width + other.spec.width) * 0.52f + 0.65f
            val d2 = dxO * dxO + dzO * dzO
            if (d2 < minDist * minDist && d2 > 0.001f) {
                val d = sqrt(d2)
                val nx = dxO / d; val nz = dzO / d
                val overlap = minDist - d
                v.x += nx * overlap * 0.85f
                v.z += nz * overlap * 0.85f
                if (speedAbs > 3.5f && crashCooldown <= 0f) {
                    v.speed *= 0.45f
                    v.health = (v.health - 4f).coerceAtLeast(10f)
                    listener?.onCrash((speedAbs / 26f).coerceIn(0.3f, 0.9f))
                    crashCooldown = 0.45f
                }
            }
        }

        for (i in traffic.indices) {
            if (!trafficActive(i)) continue
            val t = traffic[i]
            val dxT = v.x - t.x
            val dzT = v.z - t.z
            val minDist = (spec.width + t.width) * 0.52f + 0.55f
            val d2 = dxT * dxT + dzT * dzT
            if (d2 < minDist * minDist && d2 > 0.001f) {
                val d = sqrt(d2)
                val nx = dxT / d; val nz = dzT / d
                val overlap = minDist - d
                v.x += nx * overlap * 0.7f
                v.z += nz * overlap * 0.7f
                if (speedAbs > 3.5f && crashCooldown <= 0f) {
                    v.speed *= 0.45f
                    v.health = (v.health - 5f).coerceAtLeast(10f)
                    listener?.onCrash((speedAbs / 24f).coerceIn(0.35f, 1f))
                    crashCooldown = 0.5f
                }
            }
        }
    }

    private fun updatePlayerOnFoot(dt: Float) {
        val joyMag = sqrt(input.joyX * input.joyX + input.joyY * input.joyY).coerceAtMost(1f)
        val moveSpeed = if (input.sprint) 9.8f else 5.8f

        if (joyMag > 0.1f) {
            val camFx = lookX - camX
            val camFz = lookZ - camZ
            val camLen = sqrt(camFx * camFx + camFz * camFz).coerceAtLeast(0.01f)
            val fx = camFx / camLen
            val fz = camFz / camLen
            val rx = -fz
            val rz = fx

            val mx = fx * input.joyY + rx * input.joyX
            val mz = fz * input.joyY + rz * input.joyX
            val targetYaw = atan2(mx, mz)
            playerYaw = lerpAngle(playerYaw, targetYaw, (dt * 10f).coerceAtMost(1f))

            val nx = (playerX + mx * moveSpeed * dt).coerceIn(-map.halfSize + 8f, map.halfSize - 8f)
            val nz = (playerZ + mz * moveSpeed * dt).coerceIn(-map.halfSize + 8f, map.halfSize - 8f)
            if (!checkStaticCollision(nx, nz, 0.55f, playerY) && !map.isInDeepWater(nx, nz)) {
                playerX = nx; playerZ = nz
            }
            playerMoveSpeed = joyMag * moveSpeed
            playerWalkCycle += dt * (if (input.sprint) 13f else 8.5f) * joyMag
        } else {
            playerMoveSpeed = 0f
        }

        if (input.jumpQueued && playerOnGround) {
            playerVy = 8.0f
            playerOnGround = false
            listener?.onJump()
        }
        input.jumpQueued = false

        val groundH = map.driveHeight(playerX, playerZ, playerY)
        playerVy -= 20f * dt
        playerY += playerVy * dt
        if (playerY <= groundH) {
            playerY = groundH
            playerVy = 0f
            playerOnGround = true
        }
    }

    private fun updateTraffic(dt: Float) {
        val xSignalRed = trafficSignalPhase in 7f..10f || trafficSignalPhase in 15f..18f
        val zSignalRed = !xSignalRed

        for (i in traffic.indices) {
            if (!trafficActive(i)) continue
            val t = traffic[i]
            val loop = WorldData.TRAFFIC_LOOPS[t.loopIndex]
            val target = loop[t.wpIndex]
            val dx = target.x - t.x
            val dz = target.z - t.z
            val dist = sqrt(dx * dx + dz * dz)

            if (dist < 2.2f) {
                t.wpIndex = (t.wpIndex + 1) % loop.size
                continue
            }

            val desiredYaw = atan2(dx, dz)
            t.yaw = lerpAngle(t.yaw, desiredYaw, (dt * 6f).coerceAtMost(1f))
            val fx = sin(t.yaw); val fz = cos(t.yaw)

            var shouldSlow = false
            for (sig in map.signals) {
                val sx = sig.x - t.x; val sz = sig.z - t.z
                val sd = sqrt(sx * sx + sz * sz)
                if (sd in 4.5f..12.5f) {
                    val dot = (sx * fx + sz * fz) / sd
                    if (dot > 0.85f) {
                        val movingAlongX = abs(fx) > abs(fz)
                        if ((movingAlongX && xSignalRed) || (!movingAlongX && zSignalRed)) {
                            shouldSlow = true
                            break
                        }
                    }
                }
            }

            if (!shouldSlow) {
                val px = playerX - t.x; val pz = playerZ - t.z
                val pd = sqrt(px * px + pz * pz)
                if (pd < 11f && pd > 0.5f && (px * fx + pz * fz) / pd > 0.82f) {
                    shouldSlow = true
                }
            }

            if (!shouldSlow) {
                for (j in traffic.indices) {
                    if (i == j || !trafficActive(j)) continue
                    val o = traffic[j]
                    if (cos(o.yaw - t.yaw) < -0.5f) continue
                    val ox = o.x - t.x; val oz = o.z - t.z
                    val od = sqrt(ox * ox + oz * oz)
                    if (od < (t.length + o.length) * 0.5f + 5.5f && od > 0.5f) {
                        if ((ox * fx + oz * fz) / od > 0.84f) {
                            shouldSlow = true
                            break
                        }
                    }
                }
            }

            val targetSpd = if (shouldSlow) 0f else if (dist < 10f) minOf(t.cruiseSpeed, 4.5f) else t.cruiseSpeed
            t.speed += (targetSpd - t.speed) * (dt * 3.8f).coerceAtMost(1f)
            t.x += fx * t.speed * dt
            t.z += fz * t.speed * dt
            t.y = map.driveHeight(t.x, t.z)
            t.wheelSpin += t.speed * 2.5f * dt
        }
    }

    private fun spawnPedestrians() {
        pedestrians.clear()
        val colors = listOf(
            0xD87628, 0x1E9A9A, 0xCC3532, 0xE5AD12,
            0x1E6BB2, 0x227D28, 0xE4E8EE, 0x8E4EC6
        )
        data class PedSpec(val fixed: Float, val minC: Float, val maxC: Float, val startC: Float, val alongZ: Boolean, val dir: Float, val speed: Float)
        val specs = listOf(
            PedSpec(-7.8f, 14f, 62f, 22f, true, 1f, 1.55f),
            PedSpec(-7.8f, 14f, 62f, 48f, true, -1f, 1.35f),
            PedSpec(-7.8f, -62f, -30f, -44f, true, 1f, 1.45f),
            PedSpec(7.8f, 18f, 62f, 30f, true, 1f, 1.50f),
            PedSpec(7.8f, 18f, 62f, 54f, true, -1f, 1.40f),
            PedSpec(7.8f, -62f, -30f, -38f, true, -1f, 1.60f),
            PedSpec(67.2f, -62f, -12f, -40f, true, 1f, 1.55f),
            PedSpec(67.2f, 12f, 62f, 24f, true, 1f, 1.45f),
            PedSpec(67.2f, 12f, 62f, 52f, true, -1f, 1.35f),
            PedSpec(82.8f, -62f, -10f, -28f, true, -1f, 1.50f),
            PedSpec(82.8f, 12f, 62f, 36f, true, 1f, 1.42f),
            PedSpec(7.8f, 14f, 60f, 26f, false, 1f, 1.48f),
            PedSpec(7.8f, 14f, 60f, 50f, false, -1f, 1.38f),
            PedSpec(-7.8f, 14f, 60f, 34f, false, -1f, 1.52f),
            PedSpec(-114f, 12f, 58f, 24f, true, 1f, 1.25f),
            PedSpec(-9.2f, -138f, -92f, -118f, false, 1f, 1.30f)
        ) + List(20) { i ->
            when {
                i < 6 -> PedSpec(if (i % 2 == 0) 27f else 33f, 634f, 666f, 636f + i * 5f, false, if (i % 3 == 0) 1f else -1f, 1.1f)
                i < 14 -> PedSpec(if (i % 2 == 0) -8.6f else 8.6f, 490f, 550f, 492f + (i - 6) * 7f, false, 1f, 1.4f)
                else -> PedSpec(if (i % 2 == 0) -63.8f else -76.2f, 570f, 710f, 580f + (i - 14) * 22f, false, -1f, 1.3f)
            }
        }
        for ((idx, s) in specs.withIndex()) {
            val x = if (s.alongZ) s.fixed else s.startC
            val z = if (s.alongZ) s.startC else s.fixed
            val yaw = if (s.alongZ) {
                if (s.dir > 0f) 0f else PI.toFloat()
            } else {
                if (s.dir > 0f) (PI * 0.5).toFloat() else (-PI * 0.5).toFloat()
            }
            pedestrians.add(
                PedestrianEntity(
                    x = x,
                    y = map.terrainHeight(x, z) + 0.14f,
                    z = z,
                    yaw = yaw,
                    minCoord = s.minC,
                    maxCoord = s.maxC,
                    walkAlongZ = s.alongZ,
                    dir = s.dir,
                    speed = s.speed,
                    walkCycle = idx * 0.9f,
                    shirtColorHex = colors[idx % colors.size]
                )
            )
        }
    }

    private fun updatePedestrians(dt: Float) {
        for (p in pedestrians) {
            if (Town.contains(p.x, p.z)) {
                var blocked = false
                for (i in traffic.indices) {
                    if (!trafficActive(i)) continue
                    val t = traffic[i]
                    val dx = t.x - p.x; val dz = t.z - p.z
                    if (dx * dx + dz * dz < 12.25f) {
                        blocked = true
                        break
                    }
                }
                if (blocked) continue
            }

            if (p.walkAlongZ) {
                p.z += p.dir * p.speed * dt
                if (p.z >= p.maxCoord) { p.z = p.maxCoord; p.dir = -1f }
                else if (p.z <= p.minCoord) { p.z = p.minCoord; p.dir = 1f }
                p.yaw = if (p.dir > 0f) 0f else PI.toFloat()
            } else {
                p.x += p.dir * p.speed * dt
                if (p.x >= p.maxCoord) { p.x = p.maxCoord; p.dir = -1f }
                else if (p.x <= p.minCoord) { p.x = p.minCoord; p.dir = 1f }
                p.yaw = if (p.dir > 0f) (PI * 0.5).toFloat() else (-PI * 0.5).toFloat()
            }
            p.y = map.terrainHeight(p.x, p.z) + 0.14f
            p.walkCycle += dt * p.speed * 4.5f
        }
    }

    private fun updateMissionsAndCoins(dt: Float) {
        val cur = worldVehicles.getOrNull(activeVehicleIndex)
        val px = if (inVehicle && cur != null) cur.x else playerX
        val pz = if (inVehicle && cur != null) cur.z else playerZ

        if (coinCooldown <= 0f) {
            for (i in map.coins.indices) {
                if (i in collectedCoins) continue
                val c = map.coins[i]
                val dx = px - c.x; val dz = pz - c.z
                if (dx * dx + dz * dz < 12f) {
                    collectedCoins.add(i)
                    coinCooldown = 0.2f
                    listener?.onCoinCollected(100)
                    break
                }
            }
        }

        val m = activeMission ?: return
        missionTimeLeft -= dt
        if (missionTimeLeft <= 0f) {
            activeMission = null
            listener?.onMissionFailed(m)
            return
        }

        val cp = m.checkpoints[checkpointIdx]
        val dx = px - cp.x; val dz = pz - cp.z
        if (dx * dx + dz * dz < 36f) {
            checkpointIdx++
            if (checkpointIdx >= m.checkpoints.size) {
                activeMission = null
                listener?.onMissionComplete(m, m.rewardCoins)
            } else {
                listener?.onCheckpoint(checkpointIdx, m.checkpoints.size)
            }
        }
    }

    private fun updateServiceZones(dt: Float) {
        if (!inVehicle) return
        val v = worldVehicles.getOrNull(activeVehicleIndex) ?: return
        if (abs(v.speed) > 4.5f) return

        for (zone in map.serviceZones) {
            val dx = v.x - zone.x; val dz = v.z - zone.z
            if (dx * dx + dz * dz <= zone.radius * zone.radius) {
                if (zone.isFuel && v.fuel < 99.5f) {
                    v.fuel = (v.fuel + dt * 38f).coerceAtMost(100f)
                    if (serviceToastCooldown <= 0f) {
                        listener?.onToast("Refueling at ${zone.name}...")
                        serviceToastCooldown = 3.2f
                    }
                } else if (!zone.isFuel && v.health < 99.5f) {
                    v.health = (v.health + dt * 42f).coerceAtMost(100f)
                    if (serviceToastCooldown <= 0f) {
                        listener?.onToast("Repairing at ${zone.name}...")
                        serviceToastCooldown = 3.2f
                    }
                }
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val v = worldVehicles.getOrNull(activeVehicleIndex)
        val (targetX, targetY, targetZ, lx, ly, lz) = if (inVehicle && v != null) {
            val fx = sin(v.yaw); val fz = cos(v.yaw)
            val rx = -fz; val rz = fx
            val isLarge = v.spec.style == VehicleStyle.BUS || v.spec.style == VehicleStyle.TRUCK
            val isBike = v.spec.category == VehicleCategory.BIKE
            val speedPull = (abs(v.speed) / 55f).coerceIn(0f, 1.8f)

            when (cameraMode) {
                CameraMode.CHASE -> {
                    val dist = (if (isLarge) 12.8f else if (isBike) 6.6f else 8.4f) + speedPull
                    val height = if (isLarge) 5.2f else 2.85f
                    floatArrayOf(v.x - fx * dist, v.y + height, v.z - fz * dist, v.x + fx * 4.5f, v.y + if (isLarge) 2.2f else 1.35f, v.z + fz * 4.5f)
                }
                CameraMode.CLOSE -> {
                    val dist = (if (isLarge) 9.4f else 4.4f) + speedPull * 0.5f
                    val height = if (isLarge) 3.9f else 1.85f
                    floatArrayOf(v.x - fx * dist, v.y + height, v.z - fz * dist, v.x + fx * 5.0f, v.y + if (isLarge) 2.0f else 1.25f, v.z + fz * 5.0f)
                }
                CameraMode.FAR -> {
                    val dist = (if (isLarge) 17.5f else 11.4f) + speedPull
                    val height = if (isLarge) 7.4f else 4.8f
                    floatArrayOf(v.x - fx * dist, v.y + height, v.z - fz * dist, v.x + fx * 4.5f, v.y + 1.5f, v.z + fz * 4.5f)
                }
                CameraMode.COCKPIT -> {
                    // Driver POV: bike handlebar eye level, or hood/windshield driver view for cars/bus/truck
                    val eyeY = if (isBike) v.y + v.spec.seatHeight + 0.62f else v.y + v.spec.seatHeight + 0.72f
                    val eyeFwd = if (isBike) 0.14f else v.spec.length * 0.24f
                    val lookAhead = 15f
                    val lookDrop = if (isBike) 0.30f else 0.20f
                    floatArrayOf(
                        v.x + fx * eyeFwd, eyeY, v.z + fz * eyeFwd,
                        v.x + fx * lookAhead, eyeY - lookDrop, v.z + fz * lookAhead
                    )
                }
                CameraMode.FRONT -> {
                    // Aage se peeche view — watch the bike/rider/car charging forward!
                    val dist = if (isLarge) 11.5f else if (isBike) 5.2f else 6.8f
                    val height = if (isLarge) 3.2f else 1.75f
                    floatArrayOf(
                        v.x + fx * dist, v.y + height, v.z + fz * dist,
                        v.x, v.y + if (isLarge) 1.7f else 1.15f, v.z
                    )
                }
                CameraMode.SIDE -> {
                    // Side cinematic view showing wheels, body & rider profile!
                    val sideDist = if (isLarge) 9.8f else if (isBike) 4.8f else 6.2f
                    val height = if (isLarge) 2.8f else 1.65f
                    floatArrayOf(
                        v.x + rx * sideDist - fx * 0.8f, v.y + height, v.z + rz * sideDist - fz * 0.8f,
                        v.x + fx * 0.6f, v.y + if (isLarge) 1.6f else 1.0f, v.z + fz * 0.6f
                    )
                }
            }
        } else {
            val fx = sin(playerYaw); val fz = cos(playerYaw)
            val rx = -fz; val rz = fx
            when (cameraMode) {
                CameraMode.COCKPIT -> floatArrayOf(
                    playerX + fx * 0.22f, playerY + 1.64f, playerZ + fz * 0.22f,
                    playerX + fx * 10f, playerY + 1.48f, playerZ + fz * 10f
                )
                CameraMode.FRONT -> floatArrayOf(
                    playerX + fx * 4.4f, playerY + 1.75f, playerZ + fz * 4.4f,
                    playerX, playerY + 1.15f, playerZ
                )
                CameraMode.SIDE -> floatArrayOf(
                    playerX + rx * 4.4f, playerY + 1.75f, playerZ + rz * 4.4f,
                    playerX, playerY + 1.10f, playerZ
                )
                CameraMode.CLOSE -> floatArrayOf(
                    playerX - fx * 4.0f, playerY + 2.2f, playerZ - fz * 4.0f,
                    playerX + fx * 1.4f, playerY + 1.3f, playerZ + fz * 1.4f
                )
                CameraMode.FAR -> floatArrayOf(
                    playerX - fx * 9.5f, playerY + 4.4f, playerZ - fz * 9.5f,
                    playerX + fx * 1.2f, playerY + 1.4f, playerZ + fz * 1.2f
                )
                CameraMode.CHASE -> floatArrayOf(
                    playerX - fx * 6.2f, playerY + 3.0f, playerZ - fz * 6.2f,
                    playerX + fx * 1.2f, playerY + 1.4f, playerZ + fz * 1.2f
                )
            }
        }

        val smooth = if (cameraMode == CameraMode.COCKPIT) (dt * 26f).coerceAtMost(1f) else (dt * 8.0f).coerceAtMost(1f)
        camX += (targetX - camX) * smooth
        camY += (targetY - camY) * smooth
        camZ += (targetZ - camZ) * smooth
        map.constrainCamera(camX, camY, camZ)?.let { camX = it[0]; camY = it[1]; camZ = it[2] }
        val minCamY = map.terrainHeight(camX, camZ) + if (cameraMode == CameraMode.COCKPIT) 0.9f else 1.4f
        if (camY < minCamY) camY = minCamY
        lookX += (lx - lookX) * smooth
        lookY += (ly - lookY) * smooth
        lookZ += (lz - lookZ) * smooth
    }

    private fun snapCameraBehindActive() {
        val v = worldVehicles.getOrNull(activeVehicleIndex) ?: return
        val fx = sin(v.yaw); val fz = cos(v.yaw)
        camX = v.x - fx * 7.2f
        camY = v.y + 3.0f
        camZ = v.z - fz * 7.2f
        lookX = v.x + fx * 4f
        lookY = v.y + 1.4f
        lookZ = v.z + fz * 4f
    }

    private fun checkStaticCollision(x: Float, z: Float, r: Float, y: Float): Boolean = map.hitsStatic(x, z, r, y)

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }

    fun isNightTime(): Boolean = dayProgress < 0.22f || dayProgress > 0.78f

    private fun updateSnapshot(forcePoints: Boolean = false) {
        val v = worldVehicles.getOrNull(activeVehicleIndex)
        val px = if (inVehicle && v != null) v.x else playerX
        val pz = if (inVehicle && v != null) v.z else playerZ
        val pyaw = if (inVehicle && v != null) v.yaw else playerYaw
        val speedKmh = if (inVehicle && v != null) (abs(v.speed) * 3.6f).toInt() else 0
        val topKmh = v?.spec?.topSpeedKmh ?: 120f

        val (gear, rpmRatio) = when {
            speedKmh < 2 -> 1 to 0.16f
            speedKmh < 32 -> 1 to (0.28f + (speedKmh / 32f) * 0.72f)
            speedKmh < 68 -> 2 to (0.35f + ((speedKmh - 32f) / 36f) * 0.65f)
            speedKmh < 105 -> 3 to (0.38f + ((speedKmh - 68f) / 37f) * 0.62f)
            speedKmh < 150 -> 4 to (0.42f + ((speedKmh - 105f) / 45f) * 0.58f)
            speedKmh < 200 -> 5 to (0.45f + ((speedKmh - 150f) / 50f) * 0.55f)
            else -> 6 to (0.52f + ((speedKmh - 200f) / (topKmh - 200f).coerceAtLeast(25f)) * 0.48f)
        }

        val m = activeMission
        val cp = if (m != null && checkpointIdx < m.checkpoints.size) m.checkpoints[checkpointIdx] else null
        val distTarget = if (cp != null) {
            val dx = cp.x - px; val dz = cp.z - pz
            sqrt(dx * dx + dz * dz).toInt()
        } else 0
        val nearby = if (!inVehicle) {
            val idx = findNearestVehicleIndex(5.2f)
            if (idx >= 0) worldVehicles[idx].spec.name else null
        } else null

        if (forcePoints) {
            val tPts = ArrayList<Pair<Float, Float>>(traffic.size)
            for (i in traffic.indices) {
                if (trafficActive(i)) {
                    tPts.add(traffic[i].x to traffic[i].z)
                }
            }
            cachedTrafficPts = tPts
            cachedVehiclePts = worldVehicles.map { Triple(it.x, it.z, it.spec.name) }
        }

        snapshot = HudSnapshot(
            inVehicle = inVehicle,
            vehicleName = v?.spec?.name ?: "",
            vehicleStyle = v?.spec?.style ?: VehicleStyle.SPORTS_BIKE,
            speedKmh = speedKmh,
            gear = gear,
            rpmRatio = rpmRatio.coerceIn(0.15f, 1f),
            fuel = v?.fuel ?: 100f,
            health = v?.health ?: 100f,
            nitro = nitroFuel,
            zoneName = map.zoneName(px, pz),
            nearbyVehicleName = nearby,
            playerX = px,
            playerZ = pz,
            playerYaw = pyaw,
            activeMissionTitle = m?.title,
            activeMissionType = m?.type?.name,
            checkpointIndex = checkpointIdx,
            checkpointTotal = m?.checkpoints?.size ?: 0,
            checkpointX = cp?.x ?: 0f,
            checkpointZ = cp?.z ?: 0f,
            distanceToTargetM = distTarget,
            missionTimeLeftSec = missionTimeLeft,
            cameraMode = cameraMode,
            dayProgress = dayProgress,
            isNight = isNightTime(),
            activeTrafficCount = cachedTrafficPts.size,
            trafficPoints = cachedTrafficPts,
            vehiclePoints = cachedVehiclePts,
            headlightOn = headlightsToggle || isNightTime(),
            speedRatio = (speedKmh / topKmh).coerceIn(0f, 1f),
            activeTopSpeedKmh = topKmh,
            activeEnginePitch = v?.spec?.engineBasePitch ?: 110f
        )
    }

    private operator fun FloatArray.component6(): Float = this[5]
}
