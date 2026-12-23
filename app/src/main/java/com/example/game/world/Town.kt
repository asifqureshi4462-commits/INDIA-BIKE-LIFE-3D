package com.example.game.world

import com.example.game.gl.MeshBuilder
import kotlin.math.*
import kotlin.random.Random

/** Highway town east of the core. Flat ground, deterministic layout. */
object Town {
    const val MIN_X = 430f; const val MAX_X = 860f
    const val MIN_Z = -170f; const val MAX_Z = 170f
    val CROSS_X = floatArrayOf(480f, 560f, 720f, 800f)
    val STREET_Z = floatArrayOf(-70f, 70f)

    enum class Kind { HOUSE, SHOP, HOTEL, HOSPITAL, SCHOOL, POLICE, GARAGE, PUMP, PARK, TICKETS }
    class Lot(val x: Float, val z: Float, val w: Float, val d: Float, val floors: Int,
              val color: Int, val kind: Kind, val faceX: Float, val faceZ: Float)

    fun contains(x: Float, z: Float) = x in MIN_X..MAX_X && z in MIN_Z..MAX_Z
    /** 0 inside the town, easing to 1 over 60 m outside it. */
    fun flatten(x: Float, z: Float): Float {
        val t = (hypot(x - x.coerceIn(MIN_X, MAX_X), z - z.coerceIn(MIN_Z, MAX_Z)) / 60f).coerceAtMost(1f)
        return t * t * (3f - 2f * t)
    }
    fun isStreet(x: Float, z: Float) = contains(x, z) && (abs(z) < 6.5f ||
        STREET_Z.any { abs(z - it) < 5f } || (abs(z) < 140f && CROSS_X.any { abs(x - it) < 5f }))
    private val inStand = { x: Float, z: Float -> x in 590f..700f && z in 6f..64f }

    val LOTS: List<Lot> by lazy {
        val out = ArrayList<Lot>()
        fun free(l: Lot): Boolean {
            val x0 = l.x - l.w / 2; val x1 = l.x + l.w / 2; val z0 = l.z - l.d / 2; val z1 = l.z + l.d / 2
            if (z0 < 9f && z1 > -9f) return false
            if (STREET_Z.any { z0 < it + 8f && z1 > it - 8f }) return false
            if (CROSS_X.any { x0 < it + 8f && x1 > it - 8f && z0 < 140f }) return false
            if (x0 < 700f && x1 > 590f && z0 < 64f && z1 > 6f) return false
            return out.none { abs(it.x - l.x) < (it.w + l.w) / 2 + 1f && abs(it.z - l.z) < (it.d + l.d) / 2 + 1f }
        }
        fun put(l: Lot) { if (free(l)) out.add(l) }
        put(Lot(520f, -30f, 34f, 20f, 3, 0xF4F4F0, Kind.HOSPITAL, 0f, 1f))
        put(Lot(640f, -100f, 46f, 22f, 2, 0xE8C27A, Kind.SCHOOL, 0f, 1f))
        put(Lot(760f, -28f, 24f, 16f, 2, 0xC9B08A, Kind.POLICE, 0f, 1f))
        put(Lot(520f, 30f, 24f, 18f, 1, 0xD9D9D9, Kind.PUMP, 0f, -1f))
        put(Lot(760f, 28f, 20f, 14f, 1, 0x7F8C99, Kind.GARAGE, 0f, -1f))
        put(Lot(640f, -40f, 40f, 30f, 0, 0x4C9A3F, Kind.PARK, 0f, 1f))
        val rnd = Random(2026)
        val paint = intArrayOf(0xE9B872, 0xD96C5F, 0x7FB7BE, 0xF2E3C6, 0xA7C957, 0xC39BD3, 0xF4A259, 0x8DA9C4)
        fun random(x: Float, z: Float, fx: Float, fz: Float) {
            val roll = rnd.nextInt(10)
            val kind = if (roll < 5) Kind.HOUSE else if (roll < 9) Kind.SHOP else Kind.HOTEL
            val floors = if (kind == Kind.HOTEL) 4 else 1 + rnd.nextInt(3)
            put(Lot(x, z, 9f + rnd.nextInt(5), 9f + rnd.nextInt(4), floors, paint[rnd.nextInt(paint.size)], kind, fx, fz))
        }
        var x = MIN_X + 10f
        while (x < MAX_X - 10f) {
            for (s in floatArrayOf(0f, -70f, 70f)) { random(x, s - 17f, 0f, 1f); random(x, s + 17f, 0f, -1f) }
            random(x, -150f, 0f, 1f); random(x, 150f, 0f, -1f)
            x += 15f
        }
        out
    }

    fun hits(x: Float, z: Float, r: Float) = contains(x, z) && LOTS.any {
        it.kind != Kind.PARK && it.kind != Kind.PUMP &&
            abs(x - it.x) < it.w / 2 + r && abs(z - it.z) < it.d / 2 + r
    }

    private fun MeshBuilder.building(l: Lot) {
        val h = l.floors * 3.3f
        addBox(l.x, h / 2, l.z, l.w, h, l.d, l.color)
        addBox(l.x, h + 0.25f, l.z, l.w + 0.5f, 0.5f, l.d + 0.5f, 0x8A6F5A)          // parapet
        addBox(l.x - l.w / 4, h + 1.2f, l.z, 1.6f, 1.4f, 1.6f, 0x1F2933)              // water tank
        val front = l.z + l.faceZ * (l.d / 2 + 0.06f)
        for (f in 0 until l.floors) {
            var wx = l.x - l.w / 2 + 1.6f
            while (wx < l.x + l.w / 2 - 1f) {
                addBox(wx, f * 3.3f + 1.9f, front, 1.3f, 1.4f, 0.1f, 0x2B4A66, spec = 0.7f)
                wx += 2.8f
            }
            if (f > 0 && l.kind == Kind.HOUSE) addBox(l.x, f * 3.3f + 0.1f, front + l.faceZ * 0.5f, l.w * 0.8f, 0.2f, 1f, 0xDDD6C8)
        }
        addBox(l.x, 1.1f, front + l.faceZ * 0.05f, 1.4f, 2.2f, 0.12f, 0x5A3D28)       // door
        if (l.kind == Kind.SHOP || l.kind == Kind.HOTEL || l.kind == Kind.TICKETS) {
            val awning = intArrayOf(0xE52421, 0x138808, 0x0E76D8, 0xF5B700)[abs(l.x.toInt()) % 4]
            addBox(l.x, 2.8f, front + l.faceZ * 0.8f, l.w, 0.18f, 1.6f, awning)
            addBox(l.x, 3.35f, front, l.w * 0.9f, 0.8f, 0.2f, 0xFFF1B8)               // sign board
        }
        if (l.kind == Kind.HOSPITAL) {
            addBox(l.x, h - 1f, front + 0.1f, 3f, 0.8f, 0.1f, 0xD62828)
            addBox(l.x, h - 1f, front + 0.1f, 0.8f, 3f, 0.1f, 0xD62828)
        }
        if (l.kind == Kind.POLICE) addBox(l.x, 3.3f, front + 0.1f, l.w, 0.7f, 0.1f, 0x1D4E89)
        if (l.kind == Kind.SCHOOL) addBox(l.x, h + 2.5f, l.z, 0.15f, 4f, 0.15f, 0xCCCCCC)
    }

    /** Adds the parts of the town that fall in the chunk [x0,x1) x [z0,z1). */
    fun addTo(roads: MeshBuilder, solids: MeshBuilder, x0: Float, z0: Float, x1: Float, z1: Float) {
        if (x1 <= MIN_X || x0 >= MAX_X || z1 <= MIN_Z || z0 >= MAX_Z) return
        fun flat(ax: Float, az: Float, bx: Float, bz: Float, y: Float, hex: Int) {
            val l = max(ax, x0); val r = min(bx, x1); val t = max(az, z0); val b = min(bz, z1)
            if (l >= r || t >= b) return
            val cr = ((hex shr 16) and 255) / 255f; val cg = ((hex shr 8) and 255) / 255f; val cb = (hex and 255) / 255f
            roads.addTri(l, y, t, l, y, b, r, y, b, cr, cg, cb, 0f, 0.05f, 0f)
            roads.addTri(l, y, t, r, y, b, r, y, t, cr, cg, cb, 0f, 0.05f, 0f)
        }
        for (s in STREET_Z) {
            flat(MIN_X, s - 7.5f, MAX_X, s + 7.5f, 0.03f, 0xB7AFA3)   // sidewalks
            flat(MIN_X, s - 5f, MAX_X, s + 5f, 0.06f, 0x3A3D42)
        }
        for (c in CROSS_X) {
            flat(c - 7.5f, -140f, c + 7.5f, 140f, 0.02f, 0xB7AFA3)
            flat(c - 5f, -140f, c + 5f, 140f, 0.05f, 0x3A3D42)
        }
        flat(MIN_X, -6.2f, MAX_X, -5.9f, 0.1f, 0xF2F2E8); flat(MIN_X, 5.9f, MAX_X, 6.2f, 0.1f, 0xF2F2E8)
        for (c in CROSS_X) for (k in -5..4) flat(c - 9f, k * 1.2f + 0.2f, c - 6f, k * 1.2f + 0.8f, 0.11f, 0xF2F2E8) // zebra crossings
        flat(590f, 7f, 700f, 62f, 0.04f, 0x6E6A66)                    // bus stand yard

        fun mine(x: Float, z: Float) = x >= x0 && x < x1 && z >= z0 && z < z1
        for (l in LOTS) if (mine(l.x, l.z)) with(solids) {
            when (l.kind) {
                Kind.PARK -> for (i in -1..1) for (k in -1..1) if (i != 0 || k != 0) addTree(l.x + i * 14f, 0f, l.z + k * 10f, 5f, 0x2F6B2C)
                Kind.PUMP -> {
                    addBox(l.x, 5f, l.z, l.w, 0.6f, l.d, 0xFF7A00)
                    for (i in intArrayOf(-1, 1)) { addBox(l.x + i * 8f, 2.5f, l.z, 0.4f, 5f, 0.4f, 0xEEEEEE); addBox(l.x + i * 4f, 0.8f, l.z, 0.8f, 1.6f, 0.5f, 0xE52421) }
                }
                else -> building(l)
            }
        }
        // Street lamps and electric poles with wires along the highway
        var x = MIN_X + 5f
        while (x < MAX_X) {
            for (s in intArrayOf(-1, 1)) if (mine(x, s * 8f) && !(s == 1 && x in 590f..700f) && CROSS_X.none { abs(x - it) < 9f }) {
                solids.addBox(x, 3f, s * 8f, 0.18f, 6f, 0.18f, 0x555B63)
                solids.addBox(x, 6f, s * 7.2f, 0.3f, 0.2f, 1.6f, 0xFFE9A8, emissive = 0.6f)
                if (s == -1) solids.addBox(x + 10f, 5.6f, -8f, 20f, 0.04f, 0.04f, 0x222222)
            }
            x += 20f
        }
        // Bus stand: platform, shelter, benches, ticket counter, parked buses
        if (mine(650f, 30f)) with(solids) {
            addBox(650f, 0.15f, 30f, 36f, 0.3f, 8f, 0xC9C3B8)
            addBox(650f, 3.4f, 30f, 34f, 0.25f, 6f, 0x1D7874)
            for (i in -2..2) { addBox(650f + i * 8f, 1.7f, 30f, 0.25f, 3.4f, 0.25f, 0xDDDDDD); addBox(654f + i * 7f, 0.75f, 28f, 2.4f, 0.15f, 0.7f, 0x8B5A2B) }
            building(Lot(650f, 57f, 20f, 8f, 1, 0xE9B872, Kind.TICKETS, 0f, -1f))
            for (bx in floatArrayOf(600f, 610f, 690f)) {
                addBox(bx, 1.8f, 34f, 2.5f, 2.6f, 8.2f, if (bx == 610f) 0xD62828 else 0x1D6FB8)
                addBox(bx, 2.3f, 34f, 2.56f, 0.9f, 7.4f, 0x22303C, spec = 0.7f)
                for (i in intArrayOf(-1, 1)) for (k in intArrayOf(-1, 1)) addBox(bx + i * 1.15f, 0.5f, 34f + k * 2.7f, 0.35f, 1f, 1f, 0x111111)
            }
        }
    }

    fun hitsStand(x: Float, z: Float, r: Float) = inStand(x, z) && (
        floatArrayOf(600f, 610f, 690f).any { abs(x - it) < 1.3f + r && abs(z - 34f) < 4.1f + r } ||
        (abs(x - 650f) < 10f + r && abs(z - 57f) < 4f + r))
}
