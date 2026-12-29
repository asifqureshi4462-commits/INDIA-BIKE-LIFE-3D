package com.example.game.world.maps

import com.example.game.gl.CpuMeshData
import com.example.game.gl.MeshBuilder
import com.example.game.world.*
import kotlin.math.*

/**
 * Jammu & Kashmir-inspired map. Stage 2A: mountains, valleys, rivers, lakes, a waterfall and rocks.
 * Road design (2B), vegetation and buildings (2C) and traffic (2D) come later.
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

    override val routes: List<List<WorldWaypoint>> = JkTerrain.routes
    override val waterways: List<List<WorldWaypoint>> = JkTerrain.rivers + JkTerrain.lakes.map { l ->
        List(13) { val t = it * 2 * PI.toFloat() / 12; WorldWaypoint(l.x + cos(t) * l.rx, l.z + sin(t) * l.rz) }
    }
    override val lodChunks = true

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

    override fun terrainHeight(x: Float, z: Float) = JkTerrain.height(x, z)
    override fun hitsStatic(x: Float, z: Float, r: Float) = JkTerrain.blocks(x, z, r)

    override fun zoneName(x: Float, z: Float): String =
        regions.firstOrNull { hypot(x - it.x, z - it.z) < REGION_RADIUS }?.name ?: "Mountain Highway"

    private fun MeshBuilder.tri(a: FloatArray, b: FloatArray, c: FloatArray, hex: Int, shade: Float = 1f, spec: Float = 0.05f) {
        addTri(
            a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2],
            ((hex shr 16) and 255) / 255f * shade, ((hex shr 8) and 255) / 255f * shade, (hex and 255) / 255f * shade,
            0f, spec, 0f
        )
    }

    private fun MeshBuilder.quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, hex: Int) {
        tri(a, b, c, hex); tri(a, c, d, hex)
    }

    /** Ground colour from altitude, steepness and surroundings. */
    private fun MeshBuilder.ground(a: FloatArray, b: FloatArray, c: FloatArray) {
        val x = (a[0] + b[0] + c[0]) / 3f; val y = (a[1] + b[1] + c[1]) / 3f; val z = (a[2] + b[2] + c[2]) / 3f
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        val ny = uz * vx - ux * vz
        val nx = uy * vz - uz * vy; val nz = ux * vy - uy * vx
        val up = abs(ny) / sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        val n = JkTerrain.noise(x / 46f, z / 46f)
        val level = JkTerrain.waterLevel(x, z, 9f)
        val color = when {
            level != null && y < level + 1.4f -> 0x8A8373
            y > 168f + 40f * n && up > 0.5f -> 0xEEF2F6
            up < 0.62f -> 0x6E6A66
            up < 0.76f -> 0x7D7466
            y > 135f + 30f * n -> 0x8C8A6A
            y > 95f -> 0x4F6B3C
            else -> regions.firstOrNull { hypot(x - it.x, z - it.z) < REGION_RADIUS * (0.7f + 0.6f * n) }?.ground ?: 0x4C7A3E
        }
        tri(a, b, c, color, 0.9f + 0.2f * JkTerrain.noise(x / 13f, z / 13f))
    }

    private fun grid(ox: Float, oz: Float, size: Float, res: Int, sink: Float = 0f): Array<FloatArray> {
        val step = size / res
        return Array((res + 1) * (res + 1)) {
            val x = ox + (it / (res + 1)) * step; val z = oz + (it % (res + 1)) * step
            // The mesh sits slightly low beside roads so that it can never show through the asphalt
            val bed = if (JkTerrain.road(x, z)[0] < JkTerrain.FLAT_RADIUS) 0.16f else 0f
            floatArrayOf(x, terrainHeight(x, z) - bed - sink, z)
        }
    }

    private fun MeshBuilder.surface(g: Array<FloatArray>, res: Int) {
        for (i in 0 until res) for (k in 0 until res) {
            val p = i * (res + 1) + k; val q = p + res + 1
            ground(g[p], g[p + 1], g[q + 1])
            ground(g[p], g[q + 1], g[q])
        }
    }

    private fun MeshBuilder.rock(x: Float, z: Float, r: Float, seed: Int) {
        val y = terrainHeight(x, z) - r * 0.25f
        fun p(dx: Float, dy: Float, dz: Float, n: Int): FloatArray {
            val j = r * (0.7f + 0.6f * JkTerrain.hash(seed, n, 31))
            return floatArrayOf(x + dx * j, y + dy * j, z + dz * j)
        }
        val top = p(0f, 1.1f, 0f, 0)
        val ring = Array(6) { val t = it * PI.toFloat() / 3; p(cos(t), 0.45f, sin(t), it + 1) }
        val foot = Array(6) { val t = it * PI.toFloat() / 3; p(cos(t) * 0.8f, -0.2f, sin(t) * 0.8f, it + 7) }
        for (i in 0 until 6) {
            val j = (i + 1) % 6
            tri(top, ring[j], ring[i], 0x8B867E)
            quad(ring[i], ring[j], foot[j], foot[i], if (i % 2 == 0) 0x77726B else 0x6A655F)
        }
    }

    override fun buildChunk(cx: Int, cz: Int, res: Int): OuterWorld.Chunk {
        val terrain = MeshBuilder()
        val roads = MeshBuilder()
        val rocks = MeshBuilder()
        val water = MeshBuilder()
        val ox = cx * chunkSize; val oz = cz * chunkSize
        val g = grid(ox, oz, chunkSize, res)
        terrain.surface(g, res)
        // Skirts hide the seams between neighbouring chunks of different detail
        for (i in 0 until res) {
            val edges = listOf(
                i to i + 1,
                res * (res + 1) + i to res * (res + 1) + i + 1,
                i * (res + 1) to (i + 1) * (res + 1),
                i * (res + 1) + res to (i + 1) * (res + 1) + res
            )
            for ((a, b) in edges) {
                fun low(v: FloatArray) = floatArrayOf(v[0], v[1] - 14f, v[2])
                terrain.quad(g[a], g[b], low(g[b]), low(g[a]), 0x5F5A50)
            }
        }
        // Water surface: every cell that touches a river or lake; higher ground hides the rest
        val step = chunkSize / res
        for (i in 0 until res) for (k in 0 until res) {
            val x = ox + i * step; val z = oz + k * step
            JkTerrain.waterLevel(x + step / 2, z + step / 2, step * 0.75f) ?: continue
            fun at(px: Float, pz: Float) = floatArrayOf(px, JkTerrain.waterLevel(px, pz, step * 2f)!!, pz)
            water.quad(at(x, z), at(x, z + step), at(x + step, z + step), at(x + step, z), 0x2492B8)
        }
        val fall = JkTerrain.waterfall()
        for (i in 0 until fall.size - 1) {
            val a = fall[i]; val b = fall[i + 1]
            if (a[0] < ox || a[0] >= ox + chunkSize || a[2] < oz || a[2] >= oz + chunkSize) continue
            fun side(v: FloatArray, dx: Float) = floatArrayOf(v[0] + dx, v[1], v[2])
            water.quad(side(a, -6f), side(b, -6f), side(b, 6f), side(a, 6f), 0xD8F1FA)
        }
        val cell = JkTerrain.ROCK_CELL
        for (i in floor(ox / cell).toInt()..floor((ox + chunkSize) / cell).toInt())
            for (k in floor(oz / cell).toInt()..floor((oz + chunkSize) / cell).toInt()) {
                val r = JkTerrain.rockAt(i, k) ?: continue
                if (r[0] < ox || r[0] >= ox + chunkSize || r[1] < oz || r[1] >= oz + chunkSize) continue
                rocks.rock(r[0], r[1], r[2], i * 1000 + k)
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
                    fun at(d: Float, w: Float): FloatArray {
                        val x = a.x + ux * d - uz * w; val z = a.z + uz * d + ux * w
                        return floatArrayOf(x, terrainHeight(x, z) + lift, z)
                    }
                    roads.quad(at(s0, left), at(s1, left), at(s1, right), at(s0, right), hex)
                }
                ribbon(-ROAD, ROAD, 0.16f, 0x353B46)
                if (i % 2 == 0) ribbon(-0.16f, 0.16f, 0.2f, 0xEDF0E6)
                ribbon(-ROAD + 0.25f, -ROAD + 0.45f, 0.2f, 0xE6B325)
                ribbon(ROAD - 0.45f, ROAD - 0.25f, 0.2f, 0xE6B325)
            }
        }
        val empty = MeshBuilder()
        return OuterWorld.Chunk(terrain.buildCpu(), roads.buildCpu(), rocks.buildCpu(), empty.buildCpu(), water.buildCpu())
    }

    /** Whole-map low-detail mountains, drawn behind the streamed chunks. Built once. */
    override fun buildFarTerrain(): CpuMeshData {
        val res = 96
        val mesh = MeshBuilder()
        mesh.surface(grid(-halfSize, -halfSize, halfSize * 2, res, sink = 7f), res)
        return mesh.buildCpu()
    }
}
