package com.example.game.world.maps

import com.example.game.gl.MeshBuilder
import com.example.game.world.maps.JkRoads.Kind
import com.example.game.world.maps.JkRoads.Seg
import kotlin.math.*

/** Bridge, tunnel, guard rail, sign and lamp geometry, built segment by segment into chunk meshes. */
internal object JkStructures {
    private const val RIDGE_HALF = 58f
    fun boreHalf(s: Seg) = s.half + 1.2f

    private fun MeshBuilder.quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, hex: Int, glow: Float = 0f) {
        val r = ((hex shr 16) and 255) / 255f; val g = ((hex shr 8) and 255) / 255f; val bl = (hex and 255) / 255f
        addTri(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], r, g, bl, 0f, 0.05f, glow)
        addTri(a[0], a[1], a[2], c[0], c[1], c[2], d[0], d[1], d[2], r, g, bl, 0f, 0.05f, glow)
    }

    /** Position beside a segment end: [w] metres sideways, [up] above the road. */
    private fun at(p: FloatArray, nx: Float, nz: Float, w: Float, up: Float) = floatArrayOf(p[0] + nx * w, p[1] + up, p[2] + nz * w)

    /** Sideways direction at each end of a segment, shared with its neighbour so that sweeps have no gaps. */
    fun normals(s: Seg): FloatArray {
        val list = s.road.segments; val i = list.indexOf(s)
        val p = list[max(i - 1, 0)]; val q = list[min(i + 1, list.size - 1)]
        fun unit(x: Float, z: Float) = hypot(x, z).let { floatArrayOf(x / it, z / it) }
        val a = unit(-(p.uz + s.uz), p.ux + s.ux); val b = unit(-(q.uz + s.uz), q.ux + s.ux)
        return floatArrayOf(a[0], a[1], b[0], b[1])
    }

    private fun MeshBuilder.box(x: Float, z: Float, y0: Float, y1: Float, ux: Float, uz: Float, hu: Float, hv: Float, hex: Int, glow: Float = 0f) {
        fun c(i: Int, y: Float): FloatArray {
            val a = if (i == 1 || i == 2) hu else -hu; val b = if (i >= 2) hv else -hv
            return floatArrayOf(x + ux * a - uz * b, y, z + uz * a + ux * b)
        }
        for (i in 0 until 4) quad(c(i, y0), c((i + 1) % 4, y0), c((i + 1) % 4, y1), c(i, y1), hex, glow)
        quad(c(0, y1), c(1, y1), c(2, y1), c(3, y1), hex, glow)
    }

    fun bridge(m: MeshBuilder, s: Seg, index: Int) {
        val n = normals(s)
        val w = s.half + 0.4f
        for (side in floatArrayOf(-1f, 1f)) {
            val a = at(s.a, n[0], n[1], side * w, 0.12f); val b = at(s.b, n[2], n[3], side * w, 0.12f)
            fun up(v: FloatArray, h: Float) = floatArrayOf(v[0], v[1] + h, v[2])
            m.quad(a, b, up(b, -1.1f), up(a, -1.1f), 0x8D8A84)          // deck edge
            m.quad(a, b, up(b, 1.0f), up(a, 1.0f), if (index % 2 == 0) 0xC9C5BC else 0xB4B0A8)  // parapet
        }
        m.quad(at(s.a, n[0], n[1], -w, -1f), at(s.b, n[2], n[3], -w, -1f), at(s.b, n[2], n[3], w, -1f), at(s.a, n[0], n[1], w, -1f), 0x6F6C66)
        if (index % 5 == 2) {
            val bottom = JkTerrain.height(s.mx, s.mz) - 1.5f
            val top = (s.a[1] + s.b[1]) / 2 - 1f
            if (top - bottom > 2f) m.box(s.mx, s.mz, bottom, top, s.ux, s.uz, 1.1f, s.half * 0.6f, 0x9A968E)
        }
    }

    /** Height of the hill over the tunnel at [w] metres from the centre line. */
    private fun hill(s: Seg, p: FloatArray, nx: Float, nz: Float, w: Float): FloatArray {
        val rise = 33f * (1f - JkTerrain.smooth((abs(w) - boreHalf(s)) / (RIDGE_HALF - boreHalf(s)))) - 1f
        val x = p[0] + nx * w; val z = p[2] + nz * w
        return floatArrayOf(x, max(p[1] + rise, JkTerrain.height(x, z) - 0.6f), z)
    }

    private fun profile(s: Seg) = boreHalf(s).let { floatArrayOf(-RIDGE_HALF, -40f, -24f, -it - 3f, -it, 0f, it, it + 3f, 24f, 40f, RIDGE_HALF) }

    private fun bore(s: Seg): List<Pair<Float, Float>> {
        val b = boreHalf(s)
        return listOf(-b to -0.2f, -b to 4f, -b * 0.65f to 6.1f, 0f to 6.9f, b * 0.65f to 6.1f, b to 4f, b to -0.2f)
    }

    /** [ground] adds one triangle of hillside, coloured like the rest of the terrain. */
    fun tunnel(m: MeshBuilder, terrain: MeshBuilder, s: Seg, index: Int, ground: MeshBuilder.(FloatArray, FloatArray, FloatArray) -> Unit) {
        val n = normals(s)
        val inner = bore(s)
        for (i in 0 until inner.size - 1) {
            val (w0, h0) = inner[i]; val (w1, h1) = inner[i + 1]
            m.quad(at(s.a, n[0], n[1], w0, h0), at(s.b, n[2], n[3], w0, h0), at(s.b, n[2], n[3], w1, h1), at(s.a, n[0], n[1], w1, h1),
                if (i == 0 || i == 5) 0xB9B4A6 else 0x77736B, 0.3f)
        }
        if (index % 3 == 0) m.quad(
            at(s.a, n[0], n[1], -0.35f, 6.8f), at(s.b, n[2], n[3], -0.35f, 6.8f),
            at(s.b, n[2], n[3], 0.35f, 6.8f), at(s.a, n[0], n[1], 0.35f, 6.8f), 0xFFE7B0, 1f)
        val lat = profile(s)
        for (i in 0 until lat.size - 1) {
            val a = hill(s, s.a, n[0], n[1], lat[i]); val b = hill(s, s.b, n[2], n[3], lat[i])
            val c = hill(s, s.b, n[2], n[3], lat[i + 1]); val d = hill(s, s.a, n[0], n[1], lat[i + 1])
            terrain.ground(a, b, c); terrain.ground(a, c, d)
        }
        val list = s.road.segments; val i = list.indexOf(s)
        if (i == 0 || list[i - 1].kind != Kind.TUNNEL) portal(m, s, s.a, n[0], n[1])
        if (i == list.size - 1 || list[i + 1].kind != Kind.TUNNEL) portal(m, s, s.b, n[2], n[3])
    }

    /** Stone face that closes the hill around the tunnel mouth. */
    private fun portal(m: MeshBuilder, s: Seg, p: FloatArray, nx: Float, nz: Float) {
        val b = boreHalf(s)
        val lat = profile(s)
        for (i in 0 until lat.size - 1) {
            val w0 = lat[i]; val w1 = lat[i + 1]
            if (w0 >= -b - 0.01f && w1 <= b + 0.01f) continue
            m.quad(at(p, nx, nz, w0, -3f), at(p, nx, nz, w1, -3f), hill(s, p, nx, nz, w1), hill(s, p, nx, nz, w0), 0x8F8A80)
        }
        val arch = bore(s)
        for (i in 1 until arch.size - 2) {
            val (w0, h0) = arch[i]; val (w1, h1) = arch[i + 1]
            m.quad(at(p, nx, nz, w0, h0), at(p, nx, nz, w1, h1), hill(s, p, nx, nz, w1), hill(s, p, nx, nz, w0), 0x8F8A80)
            m.quad(at(p, nx, nz, w0, h0), at(p, nx, nz, w1, h1), at(p, nx, nz, w1 * 1.1f, h1 + 0.7f), at(p, nx, nz, w0 * 1.1f, h0 + 0.7f), 0xD9B44A, 0.3f)
        }
    }

    fun rail(m: MeshBuilder, s: Seg) {
        val side = s.rail
        if (side == 0) return
        val n = normals(s)
        val w = side * (s.half + 1.6f)
        val a = at(s.a, n[0], n[1], w, 0.55f); val b = at(s.b, n[2], n[3], w, 0.55f)
        m.quad(a, b, floatArrayOf(b[0], b[1] + 0.35f, b[2]), floatArrayOf(a[0], a[1] + 0.35f, a[2]), 0xD4D8DD)
        m.box(a[0], a[2], a[1] - 0.8f, a[1] + 0.35f, s.ux, s.uz, 0.08f, 0.08f, 0x7A8088)
    }

    /** Yellow and black chevron board on the outside of a sharp bend. */
    fun bendSign(m: MeshBuilder, s: Seg, index: Int) {
        val list = s.road.segments
        if (index < 1 || index % 3 != 0 || index + 2 >= list.size || s.kind != Kind.GROUND) return
        val turn = s.ux * list[index + 2].uz - s.uz * list[index + 2].ux
        if (abs(turn) < 0.2f) return
        val w = -sign(turn) * (s.half + 3f)
        val x = s.a[0] - s.uz * w; val z = s.a[2] + s.ux * w
        val y = s.a[1]
        m.box(x, z, y - 0.3f, y + 1f, s.ux, s.uz, 0.07f, 0.07f, 0x555A60)
        m.box(x, z, y + 1f, y + 2f, s.ux, s.uz, 0.9f, 0.05f, 0xF2C200, 0.25f)
        for (k in -1..1) m.box(x + s.ux * k * 0.55f, z + s.uz * k * 0.55f, y + 1.2f, y + 1.8f, s.ux, s.uz, 0.14f, 0.07f, 0x17181A)
    }

    fun lamp(m: MeshBuilder, s: Seg) {
        val w = s.half + 2f
        val x = s.a[0] - s.uz * w; val z = s.a[2] + s.ux * w
        m.box(x, z, s.a[1] - 0.3f, s.a[1] + 6f, s.ux, s.uz, 0.11f, 0.11f, 0x5B626B)
        m.box(x + s.uz * 0.8f, z - s.ux * 0.8f, s.a[1] + 5.8f, s.a[1] + 6.1f, s.ux, s.uz, 0.3f, 0.9f, 0xFFE9A8, 1f)
    }

    private val font = mapOf(
        'A' to "01110 10001 11111 10001 10001", 'B' to "11110 10001 11110 10001 11110", 'G' to "01111 10000 10111 10001 01110",
        'H' to "10001 10001 11111 10001 10001", 'I' to "11111 00100 00100 00100 11111", 'J' to "00111 00010 00010 10010 01100",
        'L' to "10000 10000 10000 10000 11111", 'M' to "10001 11011 10101 10001 10001", 'N' to "10001 11001 10101 10011 10001",
        'O' to "01110 10001 10001 10001 01110", 'P' to "11110 10001 11110 10000 10000", 'R' to "11110 10001 11110 10010 10001",
        'S' to "01111 10000 01110 00001 11110", 'T' to "11111 00100 00100 00100 00100", 'U' to "10001 10001 10001 10001 01110",
    )

    /** Green roadside board with the place name, readable to a rider heading along (ux, uz). */
    fun nameSign(m: MeshBuilder, name: String, x: Float, y: Float, z: Float, ux: Float, uz: Float) {
        val dot = 0.13f
        val half = name.length * 6 * dot / 2 + 0.3f
        val rx = -uz; val rz = ux
        fun p(a: Float, h: Float, off: Float) = floatArrayOf(x + rx * a - ux * off, y + h, z + rz * a - uz * off)
        for (side in floatArrayOf(-half + 0.3f, half - 0.3f)) m.box(p(side, 0f, 0f)[0], p(side, 0f, 0f)[2], y - 0.5f, y + 1.8f, ux, uz, 0.08f, 0.08f, 0x8A9096)
        m.quad(p(-half, 1.8f, 0f), p(half, 1.8f, 0f), p(half, 3f, 0f), p(-half, 3f, 0f), 0x0E6B38, 0.2f)
        var left = -half + 0.3f
        for (ch in name.uppercase()) {
            font[ch]?.split(' ')?.forEachIndexed { row, bits ->
                bits.forEachIndexed { col, bit ->
                    if (bit == '1') {
                        val a = left + col * dot; val h = 2.75f - row * dot
                        m.quad(p(a, h - dot, 0.03f), p(a + dot, h - dot, 0.03f), p(a + dot, h, 0.03f), p(a, h, 0.03f), 0xFFFFFF, 0.5f)
                    }
                }
            }
            left += 6 * dot
        }
    }
}
