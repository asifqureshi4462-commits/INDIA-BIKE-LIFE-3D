package com.example.game.world.maps

import com.example.game.world.WorldWaypoint
import kotlin.math.*

/** Pure height, water and rock functions for the J&K map. Safe to call from any thread. */
internal object JkTerrain {
    const val RIVER_HALF_W = 14f
    const val FLAT_RADIUS = 32f

    private fun line(vararg p: Int) = List(p.size / 2) { WorldWaypoint(p[it * 2].toFloat(), p[it * 2 + 1].toFloat()) }

    /** [drop] is how far the water lies below the valley floor; [bank] is the width of each side slope. */
    class River(val points: List<WorldWaypoint>, val drop: Float, val bank: Float) {
        fun dist(x: Float, z: Float): Float {
            var best = Float.MAX_VALUE
            for (i in 0 until points.size - 1) best = min(best, segDist(x, z, points[i], points[i + 1])[0])
            return best
        }
    }

    val riverList = listOf(
        River(line(-420, 1150, -330, 850, -330, 600, -260, 300, -240, 50, -420, -300, -650, -420, -1000, -500, -1500, -650, -2100, -750), 2.5f, 56f),
        River(line(200, -800, 500, -1100, 950, -1500, 1100, -1900), 2.5f, 56f),
        River(line(480, -480, 560, -300, 590, -200, 680, -40, 820, 50, 1000, 95, 1350, 150), 4f, 20f),
        River(line(-700, 2230, -200, 2195, 60, 2200, 400, 2175, 800, 2250), 8f, 20f),
        River(line(450, 700, 180, 810, 20, 850, -150, 880, -230, 870), 24f, 26f),
    )
    val rivers = riverList.map { it.points }

    class Lake(val x: Float, val z: Float, val rx: Float, val rz: Float) {
        val level by lazy { JkRoads.field(x, z)[1] - 2.5f }
        /** Below 1 inside the shore. */
        fun radial(px: Float, pz: Float) = hypot((px - x) / rx, (pz - z) / rz)
    }
    private const val FALL_X = 900f
    private const val FALL_Z = -330f
    val pool = Lake(FALL_X, FALL_Z + 30f, 38f, 34f)
    val lakes = listOf(Lake(-420f, -850f, 170f, 120f), Lake(500f, -1750f, 100f, 80f), Lake(-1650f, -1150f, 80f, 65f), pool)

    fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    fun segDist(x: Float, z: Float, a: WorldWaypoint, b: WorldWaypoint): FloatArray {
        val dx = b.x - a.x; val dz = b.z - a.z
        val t = (((x - a.x) * dx + (z - a.z) * dz) / (dx * dx + dz * dz)).coerceIn(0f, 1f)
        val ex = x - a.x - dx * t; val ez = z - a.z - dz * t
        return floatArrayOf(sqrt(ex * ex + ez * ez), t)
    }

    fun riverDist(x: Float, z: Float) = riverList.minOf { it.dist(x, z) }

    fun hash(a: Int, b: Int, s: Int): Float {
        var n = a * 374761393 + b * 668265263 + s * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
    }

    fun noise(x: Float, z: Float): Float {
        val i = floor(x).toInt(); val k = floor(z).toInt()
        val u = smooth(x - i); val v = smooth(z - k)
        val a = hash(i, k, 11); val b = hash(i + 1, k, 11); val c = hash(i, k + 1, 11); val d = hash(i + 1, k + 1, 11)
        return (a + (b - a) * u) * (1f - v) + (c + (d - c) * u) * v
    }

    /** Sharp-crested ridges, 0..1. */
    private fun ridged(x: Float, z: Float): Float {
        var sum = 0f; var amp = 0.55f; var f = 1f / 520f
        repeat(4) {
            val n = 1f - abs(noise(x * f, z * f) * 2f - 1f)
            sum += n * n * amp
            amp *= 0.48f; f *= 2.17f
        }
        return sum.coerceIn(0f, 1f)
    }

    fun height(x: Float, z: Float): Float {
        val field = JkRoads.field(x, z)
        val d = field[0]; val base = field[1]
        var h = base
        if (d > FLAT_RADIUS) {
            val valley = (1f - 0.85f * smooth((750f - hypot(x + 300f, z + 500f)) / 400f)) *
                (1f - 0.65f * smooth((800f - hypot(x, z - 2400f)) / 500f))
            val mountain = smooth((d - FLAT_RADIUS) / 380f) * valley
            h += smooth((d - FLAT_RADIUS) / 130f) * noise(x / 75f, z / 75f) * 9f
            if (mountain > 0f) {
                var rise = mountain * (25f + 250f * ridged(x, z))
                if (rise > 45f) {   // rock terraces that read as cliffs
                    val s = rise / 34f
                    val step = (floor(s) + smooth((s - floor(s) - 0.35f) / 0.3f)) * 34f
                    rise += (step - rise) * 0.55f
                }
                h += rise
            }
        }
        var wet = false
        for (river in riverList) {
            val rd = river.dist(x, z)
            val edge = RIVER_HALF_W + 4f
            if (rd >= edge + river.bank) continue
            val bed = base - river.drop - 2.1f
            h = bed + (h - bed) * smooth((rd - edge) / river.bank)
            if (rd < edge + 1f) wet = true
        }
        for (lake in lakes) {
            val q = lake.radial(x, z)
            if (q < 1.6f) {
                h = if (q <= 1f) lake.level + 0.8f - 5f * smooth((1f - q) / 0.3f)
                else lake.level + 0.8f + (h - lake.level - 0.8f) * smooth((q - 1f) / 0.6f)
            }
        }
        // Waterfall cliff behind the plunge pool
        val u = FALL_Z - z
        if (u > 0f && u < 260f && abs(x - FALL_X) < 130f) {
            val fade = smooth((130f - abs(x - FALL_X)) / 70f) * smooth((260f - u) / 110f)
            h = max(h, h + (pool.level + 58f - h) * smooth(u / 26f) * fade)
        }
        // Cut or fill to the road. Bridges are left alone so that the valley stays open below them.
        if (!wet) {
            val hit = JkRoads.near(x, z, ground = true)
            if (hit != null) {
                val flat = hit.seg.half + 18f
                h = hit.blendY + (h - hit.blendY) * smooth((hit.dist - flat) / 26f)
            }
        }
        // Under and beside bridges the ground may be lower than the deck but never higher
        // Only where the bridge is the closest road, so that the climbing road beyond it is not cut
        val deck = JkRoads.near(x, z)
        if (deck != null && deck.seg.kind == JkRoads.Kind.BRIDGE && deck.dist < deck.seg.half + 30f) h = min(h, deck.y - 0.15f)
        return h
    }

    /** Water surface height at (x, z) if there is a river or lake here. [margin] widens the area. */
    fun waterLevel(x: Float, z: Float, margin: Float = 0f): Float? {
        for (lake in lakes) if (lake.radial(x, z) <= 1f + margin / lake.rz) return lake.level
        for (river in riverList) if (river.dist(x, z) <= RIVER_HALF_W + 4f + margin) return JkRoads.field(x, z)[1] - river.drop
        return null
    }

    /** Path of the falling water from the cliff top down into the pool. */
    fun waterfall(): List<FloatArray> = (0..16).map {
        val z = FALL_Z - 36f + it * 2.7f
        floatArrayOf(FALL_X, max(height(FALL_X, z), pool.level) + 0.9f, z)
    }

    /** Boulder in 40 m cell (i, k): [x, z, radius], or null. */
    const val ROCK_CELL = 40f
    fun rockAt(i: Int, k: Int): FloatArray? {
        if (hash(i, k, 21) > 0.3f) return null
        val x = (i + 0.1f + 0.8f * hash(i, k, 22)) * ROCK_CELL
        val z = (k + 0.1f + 0.8f * hash(i, k, 23)) * ROCK_CELL
        val field = JkRoads.field(x, z)
        if (JkRoads.near(x, z)?.let { it.dist < 24f } == true || waterLevel(x, z, 4f) != null) return null
        if (height(x, z) - field[1] < 4f && hash(i, k, 24) > 0.2f) return null
        val s = hash(i, k, 25)
        return floatArrayOf(x, z, 0.7f + 3.3f * s * s)
    }

    fun blocks(x: Float, z: Float, r: Float): Boolean {
        val h = height(x, z)
        val level = waterLevel(x, z)
        if (level != null && h < level - 0.5f) return true
        if (JkRoads.near(x, z)?.let { it.dist < it.seg.half + 8f } != true) {
            val gx = (height(x + 1.5f, z) - height(x - 1.5f, z)) / 3f
            val gz = (height(x, z + 1.5f) - height(x, z - 1.5f)) / 3f
            if (gx * gx + gz * gz > 0.72f) return true     // steeper than about 40 degrees
        }
        val i = floor(x / ROCK_CELL).toInt(); val k = floor(z / ROCK_CELL).toInt()
        for (a in i - 1..i + 1) for (b in k - 1..k + 1) {
            val rock = rockAt(a, b) ?: continue
            val reach = r + rock[2] * 0.85f
            if (rock[2] > 1.1f && (x - rock[0]) * (x - rock[0]) + (z - rock[1]) * (z - rock[1]) < reach * reach) return true
        }
        return false
    }
}
