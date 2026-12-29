package com.example.game.world.maps

import com.example.game.gl.MeshBuilder
import java.io.DataInputStream
import kotlin.math.*

/** Apartment blocks from the owner's "Residential Buildings Set", placed beside city roads. */
internal object JkBuildings {
    private const val HALF_DEPTH = 6.3f
    private const val HALF_FRONT = 11.55f

    class Place(val x: Float, val z: Float, val y: Float, val ux: Float, val uz: Float, val model: Int, val tint: Int)

    /** Ten floats per vertex: position, normal, colour, shine. */
    private val models: List<FloatArray> by lazy {
        (1..3).map { n ->
            val bytes = JkBuildings::class.java.getResourceAsStream("/jk/res$n.bin")!!.use { it.readBytes() }
            val input = DataInputStream(bytes.inputStream())
            FloatArray(bytes.size / 4) { input.readFloat() }
        }
    }

    val places: List<Place> by lazy {
        val out = ArrayList<Place>()
        val tints = intArrayOf(0xF2E2C4, 0xD9A27E, 0xE9EDF0, 0xC9B79C)
        for ((cx, cz, count) in listOf(Triple(0f, 2400f, 6), Triple(-300f, -500f, 8))) {
            var placed = 0
            val near = JkRoads.segments.filter { it.kind == JkRoads.Kind.GROUND && it.half >= 5f }
                .sortedBy { hypot(it.mx - cx, it.mz - cz) }
            search@ for (s in near) for (side in intArrayOf(1, -1)) {
                if (placed == count) break@search
                val w = side * (s.half + 6f + HALF_DEPTH)
                val x = s.mx - s.uz * w; val z = s.mz + s.ux * w
                if (hypot(x - cx, z - cz) < 30f || out.any { hypot(it.x - x, it.z - z) < 30f }) continue
                // Every part of the footprint must be dry, level and clear of all roads
                var low = Float.MAX_VALUE; var high = -Float.MAX_VALUE; var clear = true
                for (a in -2..2) for (b in -1..1) {
                    val px = x + s.ux * HALF_FRONT * a / 2 - s.uz * HALF_DEPTH * b
                    val pz = z + s.uz * HALF_FRONT * a / 2 + s.ux * HALF_DEPTH * b
                    val road = JkRoads.near(px, pz)
                    if (road != null && road.dist < road.seg.half + 4f) clear = false
                    if (JkTerrain.waterLevel(px, pz, 8f) != null) clear = false
                    val h = JkTerrain.height(px, pz); low = min(low, h); high = max(high, h)
                }
                if (!clear || high - low > 2.5f) continue
                out.add(Place(x, z, high - 0.1f, s.ux, s.uz, placed % 3, tints[placed % 4]))
                placed++
            }
        }
        out
    }

    fun hits(x: Float, z: Float, r: Float): Boolean = places.any {
        val dx = x - it.x; val dz = z - it.z
        abs(dx * it.ux + dz * it.uz) < HALF_FRONT + r && abs(-dx * it.uz + dz * it.ux) < HALF_DEPTH + r
    }

    fun mesh(m: MeshBuilder, p: Place) {
        val d = models[p.model]
        val tr = ((p.tint shr 16) and 255) / 255f; val tg = ((p.tint shr 8) and 255) / 255f; val tb = (p.tint and 255) / 255f
        for (i in d.indices step 10) {
            // The model's long side (z) runs along the road
            val x = d[i]; val z = d[i + 2]; val nx = d[i + 3]; val nz = d[i + 5]
            val glass = d[i + 9] > 0.5f
            m.addVertex(
                p.x + p.ux * z - p.uz * x, p.y + d[i + 1], p.z + p.uz * z + p.ux * x,
                p.ux * nz - p.uz * nx, d[i + 4], p.uz * nz + p.ux * nx,
                d[i + 6] * if (glass) 1f else tr, d[i + 7] * if (glass) 1f else tg, d[i + 8] * if (glass) 1f else tb,
                0f, d[i + 9], 0f
            )
        }
        // Plinth down to the lowest ground under the walls
        fun c(a: Float, b: Float, y: Float) = floatArrayOf(p.x + p.ux * a - p.uz * b, y, p.z + p.uz * a + p.ux * b)
        val ring = listOf(-HALF_FRONT to -HALF_DEPTH, HALF_FRONT to -HALF_DEPTH, HALF_FRONT to HALF_DEPTH, -HALF_FRONT to HALF_DEPTH)
        for (i in 0 until 4) {
            val (a0, b0) = ring[i]; val (a1, b1) = ring[(i + 1) % 4]
            val q = c(a0, b0, p.y - 3f); val r = c(a1, b1, p.y - 3f); val s = c(a1, b1, p.y + 0.1f); val t = c(a0, b0, p.y + 0.1f)
            m.addTri(q[0], q[1], q[2], r[0], r[1], r[2], s[0], s[1], s[2], 0.45f, 0.43f, 0.4f)
            m.addTri(q[0], q[1], q[2], s[0], s[1], s[2], t[0], t[1], t[2], 0.45f, 0.43f, 0.4f)
        }
    }
}
