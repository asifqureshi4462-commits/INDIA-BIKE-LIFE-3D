package com.example.game.world

import com.example.game.gl.CpuMeshData
import com.example.game.gl.MeshBuilder
import kotlin.math.*

/** Streamed world around the hand-built core (core = |x|,|z| <= WorldData.WORLD_HALF). */
object OuterWorld {
    const val CHUNK = 215f          // core is exactly 2 x 2 chunks
    const val CHUNKS_PER_SIDE = 19  // per half-axis: 19 -> about 8.2 km. Change to resize.
    const val HALF = CHUNK * CHUNKS_PER_SIDE
    private const val ROAD = 6.5f
    private const val TREE_CELL = 24f
    private const val CORE = WorldData.WORLD_HALF

    fun isCore(x: Float, z: Float) = abs(x) <= CORE && abs(z) <= CORE
    fun isHighway(x: Float, z: Float) = abs(x) < ROAD || abs(z) < ROAD
    private fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    private fun riverDist(x: Float, z: Float) =
        abs(x - (WorldData.RIVER_CENTER_X + sin(z * 0.018f) * 3.5f))

    /** Height outside the core. Meets the core edge exactly, keeps highways flat. */
    fun height(x: Float, z: Float): Float {
        // North (negative z) rises into mountains; elsewhere gentle rolling land.
        val north = smooth((-z - 600f) / 1400f)
        val ridge = abs(sin(x * 0.0041f) * cos(z * 0.0033f)) + 0.35f * abs(sin((x + z) * 0.011f))
        var h = north * ridge * 110f + (sin(x * 0.009f) * cos(z * 0.012f) + 1f) * 2.5f
        h *= smooth((min(abs(x), abs(z)) - ROAD) / 90f)
        val r = riverDist(x, z)
        if (r < WorldData.RIVER_HALF_W + 4f && abs(z) >= 8.5f) {
            h = -3.2f * ((WorldData.RIVER_HALF_W + 4f - r) / 10f).coerceIn(0f, 1f)
        }
        val cx = x.coerceIn(-CORE, CORE)
        val cz = z.coerceIn(-CORE, CORE)
        val t = smooth(max(abs(x - cx), abs(z - cz)) / 200f)
        val y = if (t >= 1f) h else WorldData.getTerrainHeight(cx, cz) * (1f - t) + h * t
        return y * Town.flatten(x, z)
    }

    private fun hash(a: Int, b: Int, s: Int): Float {
        var n = a * 374761393 + b * 668265263 + s * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
    }

    /** Deterministic tree in grid cell (i, k), or null. Returns x, z, height. */
    fun treeAt(i: Int, k: Int): FloatArray? {
        if (hash(i, k, 1) > 0.45f) return null
        val x = (i + 0.15f + 0.7f * hash(i, k, 2)) * TREE_CELL
        val z = (k + 0.15f + 0.7f * hash(i, k, 3)) * TREE_CELL
        if (isCore(x, z) || Town.contains(x, z) || abs(x) < ROAD + 5f || abs(z) < ROAD + 5f) return null
        if (riverDist(x, z) < WorldData.RIVER_HALF_W + 6f || height(x, z) > 65f) return null
        return floatArrayOf(x, z, 4f + 4f * hash(i, k, 4))
    }

    fun hitsTree(x: Float, z: Float, r: Float): Boolean {
        val i = floor(x / TREE_CELL).toInt()
        val k = floor(z / TREE_CELL).toInt()
        for (a in i - 1..i + 1) for (b in k - 1..k + 1) {
            val t = treeAt(a, b) ?: continue
            val dx = x - t[0]; val dz = z - t[1]; val d = r + 0.45f
            if (dx * dx + dz * dz < d * d) return true
        }
        return false
    }

    class Chunk(val terrain: CpuMeshData, val roads: CpuMeshData, val trees: CpuMeshData, val water: CpuMeshData)

    private fun MeshBuilder.quad(x0: Float, z0: Float, x1: Float, z1: Float,
                                 y: (Float, Float) -> Float, hex: Int) {
        val r = ((hex shr 16) and 255) / 255f
        val g = ((hex shr 8) and 255) / 255f
        val b = (hex and 255) / 255f
        addTri(x0, y(x0, z0), z0, x0, y(x0, z1), z1, x1, y(x1, z1), z1, r, g, b, 0f, 0.05f, 0f)
        addTri(x0, y(x0, z0), z0, x1, y(x1, z1), z1, x1, y(x1, z0), z0, r, g, b, 0f, 0.05f, 0f)
    }

    fun buildChunk(cx: Int, cz: Int, res: Int): Chunk {
        val terrain = MeshBuilder(); val roads = MeshBuilder()
        val trees = MeshBuilder(); val water = MeshBuilder()
        val ox = cx * CHUNK; val oz = cz * CHUNK
        val core = cx in -1..0 && cz in -1..0
        val step = CHUNK / res
        if (!core) for (i in 0 until res) for (k in 0 until res) {
            val x = ox + i * step; val z = oz + k * step
            val h = height(x + step / 2, z + step / 2)
            val col = when {
                h > 70f -> 0xECEFF4
                h > 35f -> 0x7A7E82
                h < -1.5f -> 0x516B66
                (floor(x / 140f).toInt() + floor(z / 140f).toInt()) % 3 == 0 -> 0x8E9C50
                else -> 0x467F3F
            }
            terrain.quad(x, z, x + step, z + step, ::height, col)
        }

        // Highways. Inside the core only the stretches past the old road ends.
        fun strip(alongX: Boolean) {
            var a = if (alongX) ox else oz
            val end = a + CHUNK
            while (a < end) {
                val b = min(a + 5f, end)
                val wanted = !core || (if (alongX) a >= 118f || b <= -148f else a >= 84f || b <= -84f)
                if (wanted) {
                    val lift = { x: Float, z: Float -> WorldData.getTerrainHeight(x, z) + 0.07f }
                    val line = { x: Float, z: Float -> WorldData.getTerrainHeight(x, z) + 0.09f }
                    val dash = floor(a / 5f).toInt() % 2 == 0
                    if (alongX) {
                        roads.quad(a, -ROAD, b, ROAD, lift, 0x3A3D42)
                        if (dash) roads.quad(a, -0.15f, b, 0.15f, line, 0xF2F2E8)
                    } else {
                        roads.quad(-ROAD, a, ROAD, b, lift, 0x3A3D42)
                        if (dash) roads.quad(-0.15f, a, 0.15f, b, line, 0xF2F2E8)
                    }
                }
                a = b
            }
        }
        if (cz == 0) strip(true)
        if (cx == 0) strip(false)

        if (!core) {
            for (i in floor(ox / TREE_CELL).toInt()..floor((ox + CHUNK) / TREE_CELL).toInt())
                for (k in floor(oz / TREE_CELL).toInt()..floor((oz + CHUNK) / TREE_CELL).toInt()) {
                    val t = treeAt(i, k) ?: continue
                    if (t[0] < ox || t[0] >= ox + CHUNK || t[1] < oz || t[1] >= oz + CHUNK) continue
                    val crown = if (hash(i, k, 5) > 0.5f) 0x2F6B2C else 0x4A8A35
                    trees.addTree(t[0], height(t[0], t[1]), t[1], t[2], crown)
                }
            // River water
            if (ox <= WorldData.RIVER_CENTER_X && ox + CHUNK > WorldData.RIVER_CENTER_X) {
                var z = oz
                while (z < oz + CHUNK) {
                    val m = WorldData.RIVER_CENTER_X + sin(z * 0.018f) * 3.5f
                    water.quad(m - 14f, z, m + 14f, z + step, { _, _ -> WorldData.WATER_LEVEL }, 0x2E9BB5)
                    z += step
                }
            }
        }
        if (!core) Town.addTo(roads, trees, ox, oz, ox + CHUNK, oz + CHUNK)
        return Chunk(terrain.buildCpu(), roads.buildCpu(), trees.buildCpu(), water.buildCpu())
    }
}
