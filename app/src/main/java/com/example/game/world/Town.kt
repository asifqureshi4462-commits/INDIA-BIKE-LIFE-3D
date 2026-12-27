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
    class Lot(
        val x: Float, val z: Float, val w: Float, val d: Float, val floors: Int,
        val color: Int, val kind: Kind, val faceX: Float, val faceZ: Float
    )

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
        put(Lot(520f, -30f, 34f, 20f, 3, 0xECECE6, Kind.HOSPITAL, 0f, 1f))
        put(Lot(640f, -100f, 46f, 22f, 2, 0xDEC089, Kind.SCHOOL, 0f, 1f))
        put(Lot(760f, -28f, 24f, 16f, 2, 0xC8B092, Kind.POLICE, 0f, 1f))
        put(Lot(520f, 30f, 24f, 18f, 1, 0xD9D9D9, Kind.PUMP, 0f, -1f))
        put(Lot(760f, 28f, 20f, 14f, 1, 0x7A8793, Kind.GARAGE, 0f, -1f))
        put(Lot(640f, -40f, 40f, 30f, 0, 0x4C9A3F, Kind.PARK, 0f, 1f))
        val rnd = Random(2026)
        // Warm, realistic Indian plaster/stucco palette
        val paint = intArrayOf(0xDFC195, 0xCFA08A, 0x9FB7B9, 0xE6DAC3, 0xB8C49B, 0xC7B6BE, 0xDCB287, 0x9FAFC0)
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

    fun hits(x: Float, z: Float, r: Float): Boolean {
        if (!contains(x, z)) return false
        for (l in LOTS) {
            when (l.kind) {
                Kind.PARK -> continue
                Kind.PUMP -> {
                    // Collide with canopy steel pillars & fuel dispenser islands (drive freely through center!)
                    for (side in intArrayOf(-1, 1)) {
                        if (abs(x - (l.x + side * 8f)) < 0.3f + r && abs(z - l.z) < 0.3f + r) return true
                        if (abs(x - (l.x + side * 4f)) < 0.45f + r && abs(z - l.z) < 0.3f + r) return true
                    }
                }
                else -> {
                    if (abs(x - l.x) < l.w / 2 + r && abs(z - l.z) < l.d / 2 + r) return true
                }
            }
        }
        return false
    }

    private fun MeshBuilder.building(l: Lot) {
        val h = l.floors * 3.3f
        addBox(l.x, h / 2, l.z, l.w, h, l.d, l.color, 0f, 0.12f, 0.02f)
        addBox(l.x, h + 0.25f, l.z, l.w + 0.5f, 0.5f, l.d + 0.5f, 0x826C5B, 0f, 0.1f, 0f)      // parapet
        addBox(l.x - l.w / 4, h + 1.2f, l.z, 1.5f, 1.4f, 1.5f, 0x202830, 0f, 0.25f, 0f)         // water tank
        val front = l.z + l.faceZ * (l.d / 2 + 0.06f)
        addBox(l.x, 0.3f, l.z, l.w + 0.16f, 0.6f, l.d + 0.16f, 0x6B625A, 0f, 0.08f, 0f)        // plinth
        for (f in 1 until l.floors) addBox(l.x, f * 3.3f, l.z, l.w + 0.24f, 0.16f, l.d + 0.24f, 0xD8D1C3, 0f, 0.1f, 0f) // slab bands
        // side windows so walls are not blank
        for (f in 0 until l.floors) for (s in intArrayOf(-1, 1)) for (o in intArrayOf(-1, 1)) {
            val sx = l.x + s * (l.w / 2 + 0.05f)
            val sz = l.z + o * l.d / 4
            addBox(sx, f * 3.3f + 1.9f, sz, 0.1f, 1.3f, 1.2f, 0x23415C, 0f, 0.85f, 0.08f)
            addBox(sx, f * 3.3f + 2.65f, sz, 0.45f, 0.1f, 1.5f, 0xBDB3A4, 0f, 0.1f, 0f)         // chajja
        }
        addBox(l.x + l.w / 4, h + 1.4f, l.z, 2.4f, 2.2f, 2.4f, l.color, 0f, 0.1f, 0f)          // stair room
        addBox(l.x + l.w / 2 - 0.3f, h / 2, front, 0.14f, h, 0.14f, 0x4A4A4A, 0f, 0.3f, 0f)    // drain pipe
        for (f in 0 until l.floors) {
            var wx = l.x - l.w / 2 + 1.6f
            while (wx < l.x + l.w / 2 - 1f) {
                addBox(wx, f * 3.3f + 1.9f, front, 1.3f, 1.4f, 0.1f, 0x23415C, 0f, 0.85f, 0.08f)
                addBox(wx, f * 3.3f + 1.9f, front + l.faceZ * 0.07f, 0.08f, 1.4f, 0.04f, 0xE8E2D5, 0f, 0.2f, 0f)  // frame
                addBox(wx, f * 3.3f + 2.75f, front + l.faceZ * 0.2f, 1.6f, 0.1f, 0.45f, 0xBDB3A4, 0f, 0.1f, 0f)   // chajja
                if (f > 0 && ((wx.toInt() + f) and 1) == 0) // AC unit
                    addBox(wx, f * 3.3f + 0.95f, front + l.faceZ * 0.2f, 0.8f, 0.45f, 0.35f, 0xD9DDE0, 0f, 0.35f, 0f)
                wx += 2.8f
            }
            if (f > 0 && l.kind == Kind.HOUSE) {
                addBox(l.x, f * 3.3f + 0.1f, front + l.faceZ * 0.5f, l.w * 0.8f, 0.2f, 1f, 0xD8D1C3, 0f, 0.12f, 0f)
            }
        }
        addBox(l.x, 1.1f, front + l.faceZ * 0.05f, 1.4f, 2.2f, 0.12f, 0x523724, 0f, 0.15f, 0f)  // door
        if (l.kind == Kind.SHOP || l.kind == Kind.HOTEL || l.kind == Kind.TICKETS) {
            val awning = intArrayOf(0xC93632, 0x227834, 0x1E65A6, 0xDAA21C)[abs(l.x.toInt()) % 4]
            addBox(l.x, 2.8f, front + l.faceZ * 0.8f, l.w, 0.18f, 1.6f, awning, 0f, 0.18f, 0f)
            addBox(l.x, 3.35f, front, l.w * 0.9f, 0.8f, 0.2f, 0xF7E4A6, 0f, 0.25f, 0.35f)       // sign board
        }
        if (l.kind == Kind.HOSPITAL) {
            addBox(l.x, h - 1f, front + 0.1f, 3f, 0.8f, 0.1f, 0xD62828, 0f, 0.2f, 0.45f)
            addBox(l.x, h - 1f, front + 0.1f, 0.8f, 3f, 0.1f, 0xD62828, 0f, 0.2f, 0.45f)
        }
        if (l.kind == Kind.POLICE) addBox(l.x, 3.3f, front + 0.1f, l.w, 0.7f, 0.1f, 0x1D4E89, 0f, 0.25f, 0.2f)
        if (l.kind == Kind.SCHOOL) addCylinderY(l.x, h, h + 4.2f, l.z, 0.08f, 0.06f, 6, 0xCBD5E1, 0f, 0.6f, 0f)
    }

    /** Adds the parts of the town that fall in the chunk [x0,x1) x [z0,z1). */
    fun addTo(
        roads: MeshBuilder,
        foliage: MeshBuilder,
        buildings: MeshBuilder,
        x0: Float, z0: Float, x1: Float, z1: Float
    ) {
        if (x1 <= MIN_X || x0 >= MAX_X || z1 <= MIN_Z || z0 >= MAX_Z) return

        fun flat(ax: Float, az: Float, bx: Float, bz: Float, y: Float, hex: Int) {
            val l = max(ax, x0); val r = min(bx, x1); val t = max(az, z0); val b = min(bz, z1)
            if (l >= r || t >= b) return
            val cr = ((hex shr 16) and 255) / 255f
            val cg = ((hex shr 8) and 255) / 255f
            val cb = (hex and 255) / 255f
            roads.addTri(l, y, t, l, y, b, r, y, b, cr, cg, cb, 0f, 0.08f, 0f)
            roads.addTri(l, y, t, r, y, b, r, y, t, cr, cg, cb, 0f, 0.08f, 0f)
        }

        // Cross-streets & sidewalks with clean height separation (zero z-fighting!)
        for (s in STREET_Z) {
            flat(MIN_X, s - 7.5f, MAX_X, s - 5.0f, 0.10f, 0xB4BCC4)
            flat(MIN_X, s + 5.0f, MAX_X, s + 7.5f, 0.10f, 0xB4BCC4)
            flat(MIN_X, s - 5f, MAX_X, s + 5f, 0.07f, 0x353B46)
        }
        for (c in CROSS_X) {
            // North half & South half stop flush at main highway edge (z = ±6.5)
            flat(c - 7.5f, -140f, c - 5.0f, -6.5f, 0.10f, 0xB4BCC4)
            flat(c + 5.0f, -140f, c + 7.5f, -6.5f, 0.10f, 0xB4BCC4)
            flat(c - 5f, -140f, c + 5f, -6.5f, 0.08f, 0x353B46)

            flat(c - 7.5f, 6.5f, c - 5.0f, 140f, 0.10f, 0xB4BCC4)
            flat(c + 5.0f, 6.5f, c + 7.5f, 140f, 0.10f, 0xB4BCC4)
            flat(c - 5f, 6.5f, c + 5f, 140f, 0.08f, 0x353B46)

            // Zebra crossings
            for (k in -5..4) flat(c - 9f, k * 1.2f + 0.2f, c - 6f, k * 1.2f + 0.8f, 0.13f, 0xEFF2F5)
        }
        // Main highway edge line accents & bus stand yard
        flat(590f, 6.6f, 700f, 62f, 0.06f, 0x62676E)

        fun mine(x: Float, z: Float) = x >= x0 && x < x1 && z >= z0 && z < z1
        for (l in LOTS) if (mine(l.x, l.z)) {
            when (l.kind) {
                Kind.PARK -> for (i in -1..1) for (k in -1..1) {
                    if (i != 0 || k != 0) foliage.addTree(l.x + i * 14f, 0f, l.z + k * 10f, 6.0f, 0x2F6B2C)
                }
                Kind.PUMP -> with(buildings) {
                    addBox(l.x, 5f, l.z, l.w, 0.6f, l.d, 0xE67A1E, 0f, 0.35f, 0.08f)
                    addBox(l.x, 4.6f, l.z, l.w + 0.2f, 0.25f, l.d + 0.2f, 0x138808, 0f, 0.25f, 0.08f)
                    for (i in intArrayOf(-1, 1)) {
                        addCylinderY(l.x + i * 8f, 0f, 4.8f, l.z, 0.28f, 0.28f, 8, 0xE2E6EC, 0f, 0.45f, 0f)
                        addBox(l.x + i * 4f, 0.8f, l.z, 0.85f, 1.6f, 0.52f, 0xD62828, 0f, 0.35f, 0.1f)
                    }
                }
                else -> buildings.building(l)
            }
        }

        // Street lamps and electric poles with wires along the highway
        var x = MIN_X + 5f
        while (x < MAX_X) {
            for (s in intArrayOf(-1, 1)) {
                if (mine(x, s * 8f) && !(s == 1 && x in 590f..700f) && CROSS_X.none { abs(x - it) < 9f }) {
                    buildings.addCylinderY(x, 0f, 6.0f, s * 8f, 0.12f, 0.08f, 6, 0x4C545E, 0f, 0.5f, 0f)
                    buildings.addBox(x, 6f, s * 7.2f, 0.3f, 0.2f, 1.6f, 0xFFE9A8, 0f, 0.5f, 0.9f)
                    if (s == -1) buildings.addBox(x + 10f, 5.6f, -8f, 20f, 0.04f, 0.04f, 0x222222, 0f, 0.1f, 0f)
                }
            }
            x += 20f
        }

        // Bus stand: platform, shelter, benches, ticket counter, detailed parked buses with round wheels!
        if (mine(650f, 30f)) with(buildings) {
            addBox(650f, 0.15f, 30f, 36f, 0.3f, 8f, 0xC9C3B8, 0f, 0.12f, 0f)
            addBox(650f, 3.4f, 30f, 34f, 0.25f, 6f, 0x1D7874, 0f, 0.35f, 0.02f)
            for (i in -2..2) {
                addCylinderY(650f + i * 8f, 0f, 3.4f, 30f, 0.14f, 0.14f, 6, 0xDCE3ED, 0f, 0.5f, 0f)
                addBox(654f + i * 7f, 0.75f, 28f, 2.4f, 0.15f, 0.7f, 0x8B5A2B, 0f, 0.1f, 0f)
            }
            building(Lot(650f, 57f, 20f, 8f, 1, 0xDFC195, Kind.TICKETS, 0f, -1f))
            for (bx in floatArrayOf(600f, 610f, 690f)) {
                val bodyCol = if (bx == 610f) 0xD62828 else 0x1D6FB8
                addBox(bx, 1.72f, 34f, 2.45f, 2.4f, 8.2f, bodyCol, 0f, 0.55f, 0.03f)
                addBox(bx, 2.98f, 34f, 2.35f, 0.24f, 8.0f, 0xE6ECF2, 0f, 0.55f, 0.02f)
                addBox(bx, 2.24f, 34f, 2.52f, 0.85f, 7.5f, 0x182C42, 0f, 0.9f, 0.1f)
                // Headlights & taillights
                addEllipsoid(bx - 0.8f, 0.95f, 38.1f, 0.2f, 0.1f, 0.06f, 0xFFF3C4, 4, 6, 0f, 0.9f, 1.1f)
                addEllipsoid(bx + 0.8f, 0.95f, 38.1f, 0.2f, 0.1f, 0.06f, 0xFFF3C4, 4, 6, 0f, 0.9f, 1.1f)
                addEllipsoid(bx - 0.8f, 0.95f, 29.9f, 0.2f, 0.12f, 0.06f, 0xFF2828, 4, 6, 0f, 0.8f, 0.95f)
                addEllipsoid(bx + 0.8f, 0.95f, 29.9f, 0.2f, 0.12f, 0.06f, 0xFF2828, 4, 6, 0f, 0.8f, 0.95f)
                // Proper round rubber wheels with alloy rims!
                for (side in intArrayOf(-1, 1)) {
                    for (axle in intArrayOf(-1, 1)) {
                        addWheelX(bx + side * 1.16f, 0.5f, 34f + axle * 2.65f, 0.5f, 0.34f, 12, 0x15181E, 0xB8C5D6)
                    }
                }
            }
        }
    }

    fun hitsStand(x: Float, z: Float, r: Float) = inStand(x, z) && (
        floatArrayOf(600f, 610f, 690f).any { abs(x - it) < 1.3f + r && abs(z - 34f) < 4.1f + r } ||
        (abs(x - 650f) < 10f + r && abs(z - 57f) < 4f + r)
    )
}
