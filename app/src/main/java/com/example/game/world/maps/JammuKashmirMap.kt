package com.example.game.world.maps

import com.example.game.gl.MeshBuilder
import com.example.game.world.*
import kotlin.math.*

/**
 * Jammu & Kashmir-inspired map. Stage 1 preview: region layout, connecting roads and gentle
 * ground so that streaming can be tested. Mountains, rivers and buildings come in later stages.
 */
object JammuKashmirMap : GameMap {
    override val id = "jammu_kashmir"
    override val title = "Jammu & Kashmir"
    override val halfSize = 3000f
    override val chunkSize = 200f
    private const val ROAD = 6.5f
    private const val REGION_RADIUS = 450f

    private class Region(val name: String, val x: Float, val z: Float, val ground: Int, val mapColor: Int)

    private val jammu = Region("Jammu City", 0f, 2400f, 0x8C8A5A, 0xF4A259)
    private val patnitop = Region("Patnitop", 300f, 1500f, 0x3F6B3A, 0x22A83C)
    private val banihal = Region("Banihal - Ramban", -150f, 600f, 0x77705F, 0xB89B72)
    private val srinagar = Region("Srinagar", -300f, -500f, 0x5E9150, 0x35B8FF)
    private val gulmarg = Region("Gulmarg", -1600f, -900f, 0xB9CBBE, 0xDCE3ED)
    private val sonamarg = Region("Sonamarg", 800f, -1600f, 0x9DB59A, 0xB8C7DC)
    private val pahalgam = Region("Pahalgam", 1000f, -100f, 0x4F8C45, 0x4FC3F7)
    private val regions = listOf(jammu, patnitop, banihal, srinagar, gulmarg, sonamarg, pahalgam)

    private fun line(vararg p: Int) = List(p.size / 2) { WorldWaypoint(p[it * 2].toFloat(), p[it * 2 + 1].toFloat()) }

    override val routes: List<List<WorldWaypoint>> = listOf(
        line(0, 2400, 80, 2000, 300, 1500, 120, 1050, -150, 600, -100, 50, -300, -500),
        line(-300, -500, -900, -620, -1600, -900),
        line(-300, -500, 150, -950, 800, -1600),
        line(-300, -500, 350, -300, 1000, -100),
    )

    override val spawnX = 0f
    override val spawnZ = 2400f
    /** Heading along the first road segment (towards Patnitop). */
    override val spawnYawDeg = Math.toDegrees(atan2(80.0, -400.0)).toFloat()

    override val landmarks: List<MapLandmark> = regions.map { r ->
        val p = nearestRoadPoint(r.x, r.z)
        MapLandmark(r.name, p.x, p.z, r.mapColor, p.yawDeg)
    }

    override fun nearestRoadPoint(x: Float, z: Float): RoadRespawnPoint {
        var best = Float.MAX_VALUE
        var out = RoadRespawnPoint(0f, 2400f, 180f)
        for (route in routes) for (i in 0 until route.size - 1) {
            val a = route[i]; val b = route[i + 1]
            val dx = b.x - a.x; val dz = b.z - a.z
            val t = (((x - a.x) * dx + (z - a.z) * dz) / (dx * dx + dz * dz)).coerceIn(0f, 1f)
            val px = a.x + dx * t; val pz = a.z + dz * t
            val d = (x - px) * (x - px) + (z - pz) * (z - pz)
            if (d < best) {
                best = d
                out = RoadRespawnPoint(px, pz, Math.toDegrees(atan2(dx, dz).toDouble()).toFloat())
            }
        }
        return out
    }

    private fun roadDist(x: Float, z: Float): Float {
        val p = nearestRoadPoint(x, z)
        return hypot(x - p.x, z - p.z)
    }

    override fun terrainHeight(x: Float, z: Float): Float {
        val t = ((roadDist(x, z) - 30f) / 150f).coerceIn(0f, 1f)
        if (t == 0f) return 0f
        return (sin(x * 0.006f) * cos(z * 0.005f) + 1f) * 4f * t * t * (3f - 2f * t)
    }

    override fun zoneName(x: Float, z: Float): String =
        regions.firstOrNull { hypot(x - it.x, z - it.z) < REGION_RADIUS }?.name ?: "Mountain Highway"

    private fun MeshBuilder.tri4(
        ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float, dx: Float, dz: Float,
        lift: Float, hex: Int
    ) {
        val r = ((hex shr 16) and 255) / 255f
        val g = ((hex shr 8) and 255) / 255f
        val b = (hex and 255) / 255f
        fun y(x: Float, z: Float) = terrainHeight(x, z) + lift
        addTri(ax, y(ax, az), az, bx, y(bx, bz), bz, cx, y(cx, cz), cz, r, g, b, 0f, 0.05f, 0f)
        addTri(ax, y(ax, az), az, cx, y(cx, cz), cz, dx, y(dx, dz), dz, r, g, b, 0f, 0.05f, 0f)
    }

    override fun buildChunk(cx: Int, cz: Int, res: Int): OuterWorld.Chunk {
        val terrain = MeshBuilder()
        val roads = MeshBuilder()
        val ox = cx * chunkSize; val oz = cz * chunkSize
        val step = chunkSize / res
        for (i in 0 until res) for (k in 0 until res) {
            val x = ox + i * step; val z = oz + k * step
            val mx = x + step / 2; val mz = z + step / 2
            val color = regions.firstOrNull { hypot(mx - it.x, mz - it.z) < REGION_RADIUS }?.ground ?: 0x497A42
            terrain.tri4(x, z, x, z + step, x + step, z + step, x + step, z, 0f, color)
        }
        for (route in routes) for (s in 0 until route.size - 1) {
            val a = route[s]; val b = route[s + 1]
            val len = hypot(b.x - a.x, b.z - a.z)
            val n = ceil(len / 8f).toInt()
            val ux = (b.x - a.x) / len; val uz = (b.z - a.z) / len
            for (i in 0 until n) {
                val s0 = len * i / n; val s1 = len * (i + 1) / n
                val mx = a.x + ux * (s0 + s1) / 2; val mz = a.z + uz * (s0 + s1) / 2
                if (mx < ox || mx >= ox + chunkSize || mz < oz || mz >= oz + chunkSize) continue
                fun ribbon(left: Float, right: Float, lift: Float, hex: Int) {
                    val x0 = a.x + ux * s0; val z0 = a.z + uz * s0
                    val x1 = a.x + ux * s1; val z1 = a.z + uz * s1
                    roads.tri4(
                        x0 - uz * left, z0 + ux * left, x1 - uz * left, z1 + ux * left,
                        x1 - uz * right, z1 + ux * right, x0 - uz * right, z0 + ux * right, lift, hex
                    )
                }
                ribbon(-ROAD, ROAD, 0.09f, 0x353B46)
                if (i % 2 == 0) ribbon(-0.16f, 0.16f, 0.12f, 0xEDF0E6)
                ribbon(-ROAD + 0.25f, -ROAD + 0.45f, 0.12f, 0xE6B325)
                ribbon(ROAD - 0.45f, ROAD - 0.25f, 0.12f, 0xE6B325)
            }
        }
        val empty = MeshBuilder()
        return OuterWorld.Chunk(terrain.buildCpu(), roads.buildCpu(), empty.buildCpu(), empty.buildCpu(), empty.buildCpu())
    }
}
