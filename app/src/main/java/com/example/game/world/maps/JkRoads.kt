package com.example.game.world.maps

import com.example.game.world.WorldWaypoint
import kotlin.math.*

/** The J&K road network: smooth 3D splines cut into short segments that may be ground, bridge or tunnel. */
internal object JkRoads {
    enum class Kind { GROUND, BRIDGE, TUNNEL }

    class Road(val name: String, val half: Float, vararg xyz: Int) {
        val control = List(xyz.size / 3) { floatArrayOf(xyz[it * 3].toFloat(), xyz[it * 3 + 1].toFloat(), xyz[it * 3 + 2].toFloat()) }
        val segments = ArrayList<Seg>()
    }

    class Seg(val road: Road, val a: FloatArray, val b: FloatArray) {
        var kind = Kind.GROUND
        val half get() = road.half
        val len = hypot(b[0] - a[0], b[2] - a[2])
        val ux = (b[0] - a[0]) / len
        val uz = (b[2] - a[2]) / len
        val mx = (a[0] + b[0]) / 2
        val mz = (a[2] + b[2]) / 2
        /** Guard rail on the side where the ground falls away: -1, 0 or +1. Set lazily. */
        val rail: Int by lazy {
            var side = 0
            if (kind == Kind.GROUND) for (s in intArrayOf(-1, 1)) {
                val w = s * (half + 34f)
                if (JkTerrain.height(mx - uz * w, mz + ux * w) < (a[1] + b[1]) / 2 - 2.5f) side = s
            }
            side
        }
    }

    /** [blendY] averages the nearby segments, so that the ground inside tight bends has no steps. */
    class Hit(val seg: Seg, val dist: Float, val lateral: Float, val y: Float, val blendY: Float)

    // Points are x, altitude, z
    val roads = listOf(
        Road("Jammu - Srinagar Highway", 7f,
            0, 0, 2400, 40, 4, 2200, 80, 16, 2000, 90, 30, 1900, 270, 44, 1850, 340, 52, 1780, 290, 60, 1730,
            120, 70, 1715, 55, 80, 1655, 100, 89, 1600, 250, 100, 1560, 300, 106, 1500, 220, 96, 1280,
            120, 76, 1050, 0, 60, 850, -150, 46, 600, -130, 42, 420, -115, 40, 240, -100, 38, 50, -180, 34, -230,
            -300, 30, -500),
        Road("Gulmarg Road", 5.5f,
            -300, 30, -500, -600, 32, -560, -900, 36, -620, -1150, 48, -620, -1240, 55, -700, -1140, 64, -770,
            -1060, 72, -840, -1180, 80, -900, -1400, 86, -900, -1600, 90, -900),
        Road("Sonamarg Road", 5.5f,
            -300, 30, -500, -80, 34, -720, 150, 42, -950, 420, 56, -1180, 620, 68, -1390, 800, 80, -1600),
        Road("Pahalgam Road", 5.5f, -300, 30, -500, 0, 30, -400, 350, 32, -300, 700, 40, -192, 1000, 46, -100),
        Road("Dal Lake Village Road", 3.5f, -300, 30, -500, -230, 30, -640, -180, 32, -800, -80, 34, -720),
        Road("Pahalgam Village Road", 3.5f, 700, 40, -192, 790, 43, -110, 880, 45, -60, 1000, 46, -100),
        Road("Patnitop Viewpoint Road", 3.5f, 300, 106, 1500, 420, 112, 1470, 470, 117, 1390, 400, 120, 1330),
        Road("Jammu Village Road", 3.5f, 0, 0, 2400, -180, 1, 2460, -320, 2, 2380),
    )

    /** Tunnel centres (x, z) and lengths. */
    private val tunnels = listOf(floatArrayOf(-122f, 330f, 170f), floatArrayOf(520f, -1285f, 150f))

    val segments: List<Seg>
    private const val CELL = 64f
    private val buckets = HashMap<Long, ArrayList<Seg>>()
    private fun key(i: Int, k: Int) = (i.toLong() shl 32) or (k.toLong() and 0xffffffffL)

    init {
        for (road in roads) {
            val c = road.control
            val points = ArrayList<FloatArray>()
            for (i in 0 until c.size - 1) {
                val p0 = c[max(i - 1, 0)]; val p1 = c[i]; val p2 = c[i + 1]; val p3 = c[min(i + 2, c.size - 1)]
                val steps = ceil(hypot(p2[0] - p1[0], p2[2] - p1[2]) / 4f).toInt()
                val first = points.size
                for (s in 0 until steps) {
                    val t = s.toFloat() / steps
                    fun spline(n: Int) = 0.5f * (2 * p1[n] + (p2[n] - p0[n]) * t +
                        (2 * p0[n] - 5 * p1[n] + 4 * p2[n] - p3[n]) * t * t + (3 * p1[n] - p0[n] - 3 * p2[n] + p3[n]) * t * t * t)
                    points.add(floatArrayOf(spline(0), 0f, spline(2)))
                }
                // Altitude rises evenly with distance travelled, so that no part is steeper than the average
                val path = points.subList(first, points.size) + listOf(floatArrayOf(p2[0], 0f, p2[2]))
                val run = path.zipWithNext { a, b -> hypot(b[0] - a[0], b[2] - a[2]) }
                var gone = 0f
                for (n in run.indices) {
                    points[first + n][1] = p1[1] + (p2[1] - p1[1]) * gone / run.sum()
                    gone += run[n]
                }
            }
            points.add(c.last())
            // Smooth the changes of gradient; the ends stay put so that junctions match
            repeat(12) {
                val y = FloatArray(points.size) { points[it][1] }
                for (i in 1 until points.size - 1) points[i] = floatArrayOf(points[i][0], (y[i - 1] + y[i] * 2 + y[i + 1]) / 4, points[i][2])
            }
            for (i in 0 until points.size - 1) road.segments.add(Seg(road, points[i], points[i + 1]))
        }
        segments = roads.flatMap { it.segments }
        for (s in segments) {
            val overWater = JkTerrain.riverList.any { it.dist(s.mx, s.mz) < JkTerrain.RIVER_HALF_W + 5f + it.bank * 0.85f }
            if (overWater) s.kind = Kind.BRIDGE
        }
        for (t in tunnels) {
            val road = roads.minByOrNull { r -> r.segments.minOf { hypot(it.mx - t[0], it.mz - t[1]) } }!!
            val mid = road.segments.indices.minByOrNull { hypot(road.segments[it].mx - t[0], road.segments[it].mz - t[1]) }!!
            var length = 0f; var i = mid
            while (i >= 0 && length < t[2] / 2) { road.segments[i].kind = Kind.TUNNEL; length += road.segments[i].len; i-- }
            length = 0f; i = mid + 1
            while (i < road.segments.size && length < t[2] / 2) { road.segments[i].kind = Kind.TUNNEL; length += road.segments[i].len; i++ }
        }
        for (s in segments) {
            val pad = 64f
            for (i in floor((min(s.a[0], s.b[0]) - pad) / CELL).toInt()..floor((max(s.a[0], s.b[0]) + pad) / CELL).toInt())
                for (k in floor((min(s.a[2], s.b[2]) - pad) / CELL).toInt()..floor((max(s.a[2], s.b[2]) + pad) / CELL).toInt())
                    buckets.getOrPut(key(i, k)) { ArrayList() }.add(s)
        }
    }

    /** Nearest road segment within about 64 m, or null. With [ground], bridges are ignored. */
    fun near(x: Float, z: Float, ground: Boolean = false, only: Kind? = null): Hit? {
        val list = buckets[key(floor(x / CELL).toInt(), floor(z / CELL).toInt())] ?: return null
        var best = Float.MAX_VALUE
        var found: Seg? = null
        var at = 0f
        var sum = 0f
        var weight = 0f
        for (s in list) {
            if (ground && s.kind == Kind.BRIDGE) continue
            if (only != null && s.kind != only) continue
            val t = (((x - s.a[0]) * s.ux + (z - s.a[2]) * s.uz) / s.len).coerceIn(0f, 1f)
            val ex = x - s.a[0] - (s.b[0] - s.a[0]) * t
            val ez = z - s.a[2] - (s.b[2] - s.a[2]) * t
            val d = ex * ex + ez * ez
            val w = 1f / ((d + 9f) * (d + 9f) * (d + 9f))
            sum += (s.a[1] + (s.b[1] - s.a[1]) * t) * w
            weight += w
            if (d < best) { best = d; found = s; at = t }
        }
        val s = found ?: return null
        val lateral = -(x - s.a[0]) * s.uz + (z - s.a[2]) * s.ux
        return Hit(s, sqrt(best), lateral, s.a[1] + (s.b[1] - s.a[1]) * at, sum / weight)
    }

    // Coarse whole-map grid of [distance to road, valley floor altitude], built on first use
    private const val GRID = 20f
    private const val EDGE = 3200f
    private const val N = 321
    private val coarse: Array<FloatArray> by lazy {
        val lines = ArrayList<Pair<FloatArray, FloatArray>>()
        for (road in roads) {
            val p = road.segments.map { it.a } + road.segments.last().b
            var i = 0
            while (i < p.size - 1) { val j = min(i + 10, p.size - 1); lines.add(p[i] to p[j]); i = j }
        }
        val dist = FloatArray(N * N)
        val alt = FloatArray(N * N)
        for (i in 0 until N) for (k in 0 until N) {
            val x = i * GRID - EDGE; val z = k * GRID - EDGE
            var best = Float.MAX_VALUE; var sum = 0.0; var weight = 0.0
            for ((a, b) in lines) {
                val dx = b[0] - a[0]; val dz = b[2] - a[2]
                val t = (((x - a[0]) * dx + (z - a[2]) * dz) / (dx * dx + dz * dz)).coerceIn(0f, 1f)
                val ex = x - a[0] - dx * t; val ez = z - a[2] - dz * t
                val d2 = ex * ex + ez * ez
                val q = d2 + 400.0; val w = 1.0 / (q * q)
                sum += (a[1] + (b[1] - a[1]) * t) * w; weight += w
                best = min(best, d2)
            }
            dist[i * N + k] = sqrt(best); alt[i * N + k] = (sum / weight).toFloat()
        }
        arrayOf(dist, alt)
    }

    fun field(x: Float, z: Float): FloatArray {
        val (dist, alt) = coarse
        val gx = ((x + EDGE) / GRID).coerceIn(0f, N - 1.001f); val gz = ((z + EDGE) / GRID).coerceIn(0f, N - 1.001f)
        val i = gx.toInt(); val k = gz.toInt(); val u = gx - i; val v = gz - k
        fun at(g: FloatArray) = (g[i * N + k] * (1 - u) + g[(i + 1) * N + k] * u) * (1 - v) +
            (g[i * N + k + 1] * (1 - u) + g[(i + 1) * N + k + 1] * u) * v
        return floatArrayOf(at(dist), at(alt))
    }

    val polylines: List<List<WorldWaypoint>> by lazy {
        roads.map { r -> (r.segments.indices step 4).map { WorldWaypoint(r.segments[it].a[0], r.segments[it].a[2]) } +
            WorldWaypoint(r.segments.last().b[0], r.segments.last().b[2]) }
    }
}
