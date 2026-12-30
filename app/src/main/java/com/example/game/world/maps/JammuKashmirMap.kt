package com.example.game.world.maps

import com.example.game.gl.CpuMeshData
import com.example.game.gl.MeshBuilder
import com.example.game.world.*
import kotlin.math.*

/**
 * Jammu & Kashmir-inspired map. Stage 2A terrain and Stage 2B roads, bridges and tunnels.
 * Vegetation and buildings (2C) and traffic (2D) come later.
 */
object JammuKashmirMap : GameMap {
    override val id = "jammu_kashmir"
    override val title = "Jammu & Kashmir"
    override val halfSize = 3000f
    override val chunkSize = 200f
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

    override val routes: List<List<WorldWaypoint>> get() = JkRoads.polylines
    override val waterways: List<List<WorldWaypoint>> = JkTerrain.rivers + JkTerrain.lakes.map { l ->
        List(13) { val t = it * 2 * PI.toFloat() / 12; WorldWaypoint(l.x + cos(t) * l.rx, l.z + sin(t) * l.rz) }
    }
    override val lodChunks = true

    override val spawnX = 0f
    override val spawnZ = 2400f
    /** Heading along the highway towards Patnitop. */
    override val spawnYawDeg = Math.toDegrees(atan2(40.0, -200.0)).toFloat()

    override val landmarks: List<MapLandmark> = regions.map { r ->
        val p = nearestRoadPoint(r.x, r.z)
        MapLandmark(r.name, p.x, p.z, r.mapColor, p.yawDeg)
    }

    override fun nearestRoadPoint(x: Float, z: Float): RoadRespawnPoint {
        val s = JkRoads.segments.minByOrNull { (it.mx - x) * (it.mx - x) + (it.mz - z) * (it.mz - z) }!!
        return RoadRespawnPoint(s.mx, s.mz, Math.toDegrees(atan2(s.ux, s.uz).toDouble()).toFloat())
    }

    override fun driveHeight(x: Float, z: Float) = driveHeight(x, z, Float.MAX_VALUE)

    override fun driveHeight(x: Float, z: Float, y: Float): Float {
        val deck = JkRoads.near(x, z, only = JkRoads.Kind.BRIDGE)
        if (deck != null && deck.dist < deck.seg.half + 0.6f && y >= deck.y - 3f) return max(deck.y, terrainHeight(x, z))
        return terrainHeight(x, z)
    }

    override fun hitsStatic(x: Float, z: Float, r: Float) = hitsStatic(x, z, r, Float.MAX_VALUE)

    override fun hitsStatic(x: Float, z: Float, r: Float, y: Float): Boolean {
        if (JkBuildings.hits(x, z, r) || JkLife.hitsTruck(x, z, r, if (y == Float.MAX_VALUE) terrainHeight(x, z) else y)) return true
        val hit = JkRoads.near(x, z)
        if (hit != null) {
            val lat = abs(hit.lateral)
            val seg = hit.seg
            when (seg.kind) {
                JkRoads.Kind.BRIDGE -> if (hit.dist < seg.half + 3f && y >= hit.y - 3f) return lat > seg.half - r * 0.4f
                JkRoads.Kind.TUNNEL -> if (hit.dist < 56f) return lat > JkStructures.boreHalf(seg) - r * 0.6f
                JkRoads.Kind.GROUND -> if (seg.rail != 0 && hit.lateral * seg.rail > seg.half + 1.1f &&
                    hit.lateral * seg.rail < seg.half + 2.4f) return true
            }
        }
        return JkTerrain.blocks(x, z, r)
    }

    override fun updateActors(dt: Float, playerX: Float, playerZ: Float) = JkLife.update(dt, playerX, playerZ)
    override fun actors(x: Float, z: Float) = JkLife.actors(x, z)
    override fun actorMesh(name: String) = JkAssets.mesh(name)

    override fun isInTunnel(x: Float, z: Float): Boolean {
        val hit = JkRoads.near(x, z) ?: return false
        return hit.seg.kind == JkRoads.Kind.TUNNEL && hit.dist < JkStructures.boreHalf(hit.seg)
    }

    override fun constrainCamera(x: Float, y: Float, z: Float): FloatArray? {
        val hit = JkRoads.near(x, z) ?: return null
        if (hit.seg.kind != JkRoads.Kind.TUNNEL || hit.dist > 56f) return null
        val limit = JkStructures.boreHalf(hit.seg) - 1f
        val shift = hit.lateral.coerceIn(-limit, limit) - hit.lateral
        return floatArrayOf(x - hit.seg.uz * shift, y.coerceIn(hit.y + 1.2f, hit.y + 5.4f), z + hit.seg.ux * shift)
    }

    override fun terrainHeight(x: Float, z: Float) = JkTerrain.height(x, z)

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
            val road = JkRoads.near(x, z)
            val bed = if (road != null && road.dist < road.seg.half + 26f) 0.55f else 0f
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
        fun inChunk(x: Float, z: Float) = x >= ox && x < ox + chunkSize && z >= oz && z < oz + chunkSize
        for (road in JkRoads.roads) for ((i, s) in road.segments.withIndex()) {
            if (!inChunk(s.mx, s.mz)) continue
            val n = JkStructures.normals(s)
            fun ribbon(left: Float, right: Float, lift: Float, hex: Int) {
                fun a(w: Float) = floatArrayOf(s.a[0] + n[0] * w, s.a[1] + lift, s.a[2] + n[1] * w)
                fun b(w: Float) = floatArrayOf(s.b[0] + n[2] * w, s.b[1] + lift, s.b[2] + n[3] * w)
                roads.quad(a(left), b(left), b(right), a(right), hex)
            }
            val half = s.half
            // Small height steps between road classes stop the surfaces fighting at junctions
            val lift = 0.14f + half * 0.004f
            if (s.kind == JkRoads.Kind.GROUND) for (edge in floatArrayOf(-1f, 1f)) {
                // Gravel verge slopes down to the ground, which sits a little below the asphalt
                fun a(w: Float, dy: Float) = floatArrayOf(s.a[0] + n[0] * edge * w, s.a[1] + dy, s.a[2] + n[1] * edge * w)
                fun b(w: Float, dy: Float) = floatArrayOf(s.b[0] + n[2] * edge * w, s.b[1] + dy, s.b[2] + n[3] * edge * w)
                terrain.quad(a(half, lift), b(half, lift), b(half + 2f, -0.62f), a(half + 2f, -0.62f), 0x8A8170)
            }
            ribbon(-half, half, lift, if (half < 4f) 0x4A4A4C else 0x353B46)
            if (half >= 4f) {
                if (i % 3 != 2) ribbon(-0.16f, 0.16f, lift + 0.03f, 0xEDF0E6)
                ribbon(-half + 0.25f, -half + 0.45f, lift + 0.03f, 0xE6B325)
                ribbon(half - 0.45f, half - 0.25f, lift + 0.03f, 0xE6B325)
            }
            when (s.kind) {
                JkRoads.Kind.BRIDGE -> JkStructures.bridge(rocks, s, i)
                JkRoads.Kind.TUNNEL -> JkStructures.tunnel(rocks, terrain, s, i) { a, b, c -> ground(a, b, c) }
                JkRoads.Kind.GROUND -> JkStructures.rail(rocks, s)
            }
            JkStructures.bendSign(rocks, s, i)
            val town = hypot(s.mx - jammu.x, s.mz - jammu.z) < 350f || hypot(s.mx - srinagar.x, s.mz - srinagar.z) < 300f
            if (town && i % 9 == 4 && s.kind == JkRoads.Kind.GROUND) JkStructures.lamp(rocks, s)
        }
        for (region in regions) {
            // Stand the board beside the road a short way from the fast-travel point
            val s = JkRoads.segments.filter { it.kind == JkRoads.Kind.GROUND }
                .minByOrNull { abs(hypot(it.mx - region.x, it.mz - region.z) - 45f) }!!
            val w = s.half + 4.5f
            val x = s.mx - s.uz * w; val z = s.mz + s.ux * w
            if (inChunk(x, z)) JkStructures.nameSign(rocks, region.name.substringBefore(' '), x, (s.a[1] + s.b[1]) / 2, z, s.ux, s.uz)
        }
        for (place in JkBuildings.places) if (inChunk(place.x, place.z)) JkBuildings.mesh(rocks, place)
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
