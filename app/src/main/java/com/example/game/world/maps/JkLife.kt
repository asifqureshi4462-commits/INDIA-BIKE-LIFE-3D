package com.example.game.world.maps

import kotlin.math.*

/** Moving trucks and walking people. Updated and drawn on the simulation (GL) thread. */
internal object JkLife {
    private const val TRUCK_SPEED = 11f
    private const val WHEEL_RADIUS = 0.4f
    private const val STRIDE_SECONDS = 1.15f
    private const val WALK_SPEED = 1.2f
    /** Wheel axle positions (height, along the truck), measured from the model. */
    private val axles = arrayOf(floatArrayOf(0.399f, -2.407f), floatArrayOf(0.399f, 1.928f), floatArrayOf(0.4f, 3.217f))

    /** Something that travels back and forth along a stretch of one road. */
    class Mover(val road: JkRoads.Road, val from: Float, val to: Float, var s: Float, var dir: Int, val side: Float, val speed: Float) {
        var x = 0f
        var y = 0f
        var z = 0f
        var fx = 0f
        var fy = 0f
        var fz = 1f
        var travelled = 0f
    }

    private fun length(road: JkRoads.Road) = road.segments.sumOf { it.len.toDouble() }.toFloat()

    private fun locate(m: Mover, onGround: Boolean) {
        var left = m.s
        var seg = m.road.segments.last()
        for (s in m.road.segments) {
            if (left <= s.len) { seg = s; break }
            left -= s.len
        }
        val t = (left / seg.len).coerceIn(0f, 1f)
        val ux = seg.ux * m.dir
        val uz = seg.uz * m.dir
        // India drives on the left
        m.x = seg.a[0] + (seg.b[0] - seg.a[0]) * t + uz * m.side
        m.z = seg.a[2] + (seg.b[2] - seg.a[2]) * t - ux * m.side
        m.y = if (onGround) JkTerrain.height(m.x, m.z) else seg.a[1] + (seg.b[1] - seg.a[1]) * t + 0.16f
        val slope = (seg.b[1] - seg.a[1]) / seg.len * m.dir
        val n = sqrt(1f + slope * slope)
        m.fx = ux / n; m.fy = slope / n; m.fz = uz / n
    }

    val trucks: List<Mover> by lazy {
        val highway = JkRoads.roads[0]
        val total = length(highway)
        val list = ArrayList<Mover>()
        for (i in 0 until 4) list.add(Mover(highway, 20f, total - 20f, total * (i + 0.5f) / 4f, if (i % 2 == 0) 1 else -1, 3.4f, TRUCK_SPEED))
        for (i in 1..3) {
            val road = JkRoads.roads[i]
            list.add(Mover(road, 40f, length(road) - 20f, length(road) * 0.55f, if (i % 2 == 0) 1 else -1, 2.6f, TRUCK_SPEED * 0.85f))
        }
        list.onEach { locate(it, false) }
    }

    val people: List<Mover> by lazy {
        val list = ArrayList<Mover>()
        for ((roadIndex, start) in listOf(0 to 10f, 1 to 8f, 2 to 8f, 3 to 8f)) {
            val road = JkRoads.roads[roadIndex]
            val count = if (roadIndex == 0) 6 else 3
            for (i in 0 until count) {
                val from = start + i * 17f
                list.add(Mover(road, from, from + 45f, from + (i * 13f) % 45f, if (i % 2 == 0) 1 else -1, road.half + 3.6f, WALK_SPEED))
            }
        }
        list.onEach { locate(it, true) }
    }

    /** True if the player is close in front of this mover. */
    private fun playerAhead(m: Mover, px: Float, pz: Float, reach: Float, width: Float): Boolean {
        val dx = px - m.x
        val dz = pz - m.z
        val ahead = dx * m.fx + dz * m.fz
        return ahead > 0f && ahead < reach && abs(dx * m.fz - dz * m.fx) < width
    }

    fun update(dt: Float, px: Float, pz: Float) {
        for (m in trucks) {
            val blocked = playerAhead(m, px, pz, 17f, 2.8f) ||
                trucks.any { it !== m && playerAhead(m, it.x, it.z, 16f, 2f) }
            advance(m, dt, blocked, false, px, pz)
        }
        for (m in people) advance(m, dt, playerAhead(m, px, pz, 2.5f, 1.2f), true, px, pz)
    }

    private fun advance(m: Mover, dt: Float, blocked: Boolean, person: Boolean, px: Float, pz: Float) {
        if (blocked) return
        val step = m.speed * dt
        var next = m.s + step * m.dir
        if (next > m.to || next < m.from) {
            // Trucks turn round at the end of a road only when nobody is near enough to see it
            if (!person && hypot(px - m.x, pz - m.z) < 120f) return
            m.dir = -m.dir
            next = m.s
        }
        m.s = next
        m.travelled += step
        locate(m, person)
    }

    /** Stops the player riding or walking through a truck. */
    fun hitsTruck(x: Float, z: Float, r: Float, y: Float): Boolean = trucks.any {
        val dx = x - it.x
        val dz = z - it.z
        val flat = hypot(it.fx, it.fz)
        abs(y - it.y) < 4f && abs(dx * it.fx + dz * it.fz) / flat < 4.6f + r && abs(dx * it.fz - dz * it.fx) / flat < 1.1f + r
    }

    /** Column-major model matrix: z is the direction of travel. */
    private fun matrix(m: Mover): FloatArray {
        val flat = hypot(m.fx, m.fz)
        val xx = m.fz / flat
        val xz = -m.fx / flat
        return floatArrayOf(
            xx, 0f, xz, 0f,
            m.fy * xz, m.fz * xx - m.fx * xz, -m.fy * xx, 0f,
            m.fx, m.fy, m.fz, 0f,
            m.x, m.y, m.z, 1f
        )
    }

    /** Places a wheel on the truck and spins it about its axle. */
    private fun wheel(truck: FloatArray, up: Float, along: Float, angle: Float): FloatArray {
        val c = cos(angle)
        val s = sin(angle)
        val out = truck.copyOf()
        for (i in 0..2) {
            out[4 + i] = truck[4 + i] * c + truck[8 + i] * s
            out[8 + i] = -truck[4 + i] * s + truck[8 + i] * c
            out[12 + i] = truck[12 + i] + truck[4 + i] * up + truck[8 + i] * along
        }
        return out
    }

    fun actors(x: Float, z: Float): List<Actor> {
        val out = ArrayList<Actor>()
        for (m in trucks) {
            if (hypot(x - m.x, z - m.z) > 280f) continue
            val base = matrix(m)
            out.add(Actor("truck_body", base))
            axles.forEachIndexed { i, a -> out.add(Actor("truck_wheel$i", wheel(base, a[0], a[1], m.travelled / WHEEL_RADIUS))) }
        }
        for (m in people) {
            if (hypot(x - m.x, z - m.z) > 110f) continue
            val frame = ((m.travelled / WALK_SPEED / STRIDE_SECONDS * 8f).toInt() % 8 + 8) % 8
            val flat = floatArrayOf(m.fz, 0f, -m.fx, 0f, 0f, 1f, 0f, 0f, m.fx, 0f, m.fz, 0f, m.x, m.y, m.z, 1f)
            val n = hypot(m.fx, m.fz)
            for (i in intArrayOf(0, 2, 8, 10)) flat[i] /= n
            out.add(Actor("man$frame", flat))
        }
        return out
    }
}
