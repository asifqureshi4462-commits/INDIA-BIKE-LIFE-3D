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
        return floatArrayOf(x, z, 5f + 4.5f * hash(i, k, 4))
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

    class Chunk(
        val terrain: CpuMeshData,
        val roads: CpuMeshData,
        val trees: CpuMeshData,
        val buildings: CpuMeshData,
        val water: CpuMeshData
    )

    private fun MeshBuilder.quad(
        x0: Float, z0: Float, x1: Float, z1: Float,
        y: (Float, Float) -> Float, hex: Int
    ) {
        val r = ((hex shr 16) and 255) / 255f
        val g = ((hex shr 8) and 255) / 255f
        val b = (hex and 255) / 255f
        addTri(x0, y(x0, z0), z0, x0, y(x0, z1), z1, x1, y(x1, z1), z1, r, g, b, 0f, 0.05f, 0f)
        addTri(x0, y(x0, z0), z0, x1, y(x1, z1), z1, x1, y(x1, z0), z0, r, g, b, 0f, 0.05f, 0f)
    }

    fun buildChunk(cx: Int, cz: Int, res: Int): Chunk {
        val terrain = MeshBuilder()
        val roads = MeshBuilder()
        val trees = MeshBuilder()
        val buildings = MeshBuilder()
        val water = MeshBuilder()
        val ox = cx * CHUNK; val oz = cz * CHUNK
        val core = cx in -1..0 && cz in -1..0
        val step = CHUNK / res

        if (!core) for (i in 0 until res) for (k in 0 until res) {
            val x = ox + i * step; val z = oz + k * step
            val h = height(x + step / 2, z + step / 2)
            val col = when {
                h > 70f -> 0xE6EAF0
                h > 35f -> 0x767B80
                h < -1.5f -> 0x4F6863
                (floor(x / 140f).toInt() + floor(z / 140f).toInt()) % 3 == 0 -> 0x7E8F4E
                else -> 0x497A42
            }
            terrain.quad(x, z, x + step, z + step, ::height, col)
        }

        // Cross-highways — exact flush seam with Core roads (no overlapping z-fighting!)
        fun stripSegment(s0: Float, s1: Float, alongX: Boolean) {
            if (s1 <= s0) return
            val lift = { x: Float, z: Float -> WorldData.getTerrainHeight(x, z) + 0.09f }
            val line = { x: Float, z: Float -> WorldData.getTerrainHeight(x, z) + 0.12f }
            val dash = floor(s0 / 6f).toInt() % 2 == 0
            if (alongX) {
                roads.quad(s0, -ROAD, s1, ROAD, lift, 0x353B46)
                if (dash) roads.quad(s0, -0.16f, s1, 0.16f, line, 0xEDF0E6)
                // Edge shoulder lines
                roads.quad(s0, -ROAD + 0.25f, s1, -ROAD + 0.45f, line, 0xE6B325)
                roads.quad(s0, ROAD - 0.45f, s1, ROAD - 0.25f, line, 0xE6B325)
            } else {
                roads.quad(-ROAD, s0, ROAD, s1, lift, 0x353B46)
                if (dash) roads.quad(-0.16f, s0, 0.16f, s1, line, 0xEDF0E6)
                roads.quad(-ROAD + 0.25f, s0, -ROAD + 0.45f, s1, line, 0xE6B325)
                roads.quad(ROAD - 0.45f, s0, ROAD - 0.25f, s1, line, 0xE6B325)
            }
        }

        fun strip(alongX: Boolean) {
            var a = if (alongX) ox else oz
            val end = a + CHUNK
            while (a < end) {
                val b = min(a + 6f, end)
                if (!core) {
                    stripSegment(a, b, alongX)
                    // Highway kilometer milestone marker every ~180m
                    val idx = floor(a / 180f).toInt()
                    if (abs(a - idx * 180f) < 6f && (if (alongX) !Town.contains(a, 0f) else true)) {
                        if (alongX) {
                            val my = WorldData.getTerrainHeight(a, ROAD + 2.2f)
                            buildings.addBox(a, my + 0.45f, ROAD + 2.2f, 0.7f, 0.9f, 0.35f, 0xF0F2F5, 0f, 0.15f, 0f)
                            buildings.addBox(a, my + 0.95f, ROAD + 2.2f, 0.7f, 0.38f, 0.35f, 0xF5B700, 0f, 0.2f, 0.05f)
                        } else {
                            val my = WorldData.getTerrainHeight(ROAD + 2.2f, a)
                            buildings.addBox(ROAD + 2.2f, my + 0.45f, a, 0.35f, 0.9f, 0.7f, 0xF0F2F5, 0f, 0.15f, 0f)
                            buildings.addBox(ROAD + 2.2f, my + 0.95f, a, 0.35f, 0.38f, 0.7f, 0xF5B700, 0f, 0.2f, 0.05f)
                        }
                    }
                } else {
                    if (alongX) {
                        if (b > 124f) stripSegment(max(a, 124f), b, true)
                        if (a < -152f) stripSegment(a, min(b, -152f), true)
                    } else {
                        if (b > 84f) stripSegment(max(a, 84f), b, false)
                        if (a < -84f) stripSegment(a, min(b, -84f), false)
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
                    water.quad(m - 14f, z, m + 14f, z + step, { _, _ -> WorldData.WATER_LEVEL }, 0x2492B8)
                    z += step
                }
            }
            Town.addTo(roads, trees, buildings, ox, oz, ox + CHUNK, oz + CHUNK)
        }
        return Chunk(terrain.buildCpu(), roads.buildCpu(), trees.buildCpu(), buildings.buildCpu(), water.buildCpu())
    }
}
