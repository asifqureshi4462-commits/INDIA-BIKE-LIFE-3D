package com.example.game.world

import com.example.game.gl.CpuMeshData
import com.example.game.gl.GpuMesh
import com.example.game.gl.MeshBuilder
import com.example.game.gl.ShadowQuadMesh
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class CpuWorldMeshes(
    val terrainMesh: CpuMeshData,
    val roadsMesh: CpuMeshData,
    val skyscrapersMesh: CpuMeshData,
    val monumentMesh: CpuMeshData,
    val villageMesh: CpuMeshData,
    val concreteMesh: CpuMeshData,
    val foliageMesh: CpuMeshData,
    val waterMesh: CpuMeshData,
    val propsEmissiveMesh: CpuMeshData,
    val airplaneMesh: CpuMeshData,
    val helicopterMesh: CpuMeshData,
    val heliRotorMesh: CpuMeshData,
    val checkpointMesh: CpuMeshData,
    val coinMesh: CpuMeshData,
    val skyDomeMesh: CpuMeshData,
    val signalLampMesh: CpuMeshData,
    val garagePlatformMesh: CpuMeshData
) {
    fun upload(): WorldMeshes = WorldMeshes(
        terrainMesh = terrainMesh.upload(),
        roadsMesh = roadsMesh.upload(),
        skyscrapersMesh = skyscrapersMesh.upload(),
        monumentMesh = monumentMesh.upload(),
        villageMesh = villageMesh.upload(),
        concreteMesh = concreteMesh.upload(),
        foliageMesh = foliageMesh.upload(),
        waterMesh = waterMesh.upload(),
        propsEmissiveMesh = propsEmissiveMesh.upload(),
        airplaneMesh = airplaneMesh.upload(),
        helicopterMesh = helicopterMesh.upload(),
        heliRotorMesh = heliRotorMesh.upload(),
        checkpointMesh = checkpointMesh.upload(),
        coinMesh = coinMesh.upload(),
        skyDomeMesh = skyDomeMesh.upload(),
        signalLampMesh = signalLampMesh.upload(),
        garagePlatformMesh = garagePlatformMesh.upload(),
        shadowQuad = ShadowQuadMesh()
    )
}

class WorldMeshes(
    val terrainMesh: GpuMesh,
    val roadsMesh: GpuMesh,
    val skyscrapersMesh: GpuMesh,
    val monumentMesh: GpuMesh,
    val villageMesh: GpuMesh,
    val concreteMesh: GpuMesh,
    val foliageMesh: GpuMesh,
    val waterMesh: GpuMesh,
    val propsEmissiveMesh: GpuMesh,
    val airplaneMesh: GpuMesh,
    val helicopterMesh: GpuMesh,
    val heliRotorMesh: GpuMesh,
    val checkpointMesh: GpuMesh,
    val coinMesh: GpuMesh,
    val skyDomeMesh: GpuMesh,
    val signalLampMesh: GpuMesh,
    val garagePlatformMesh: GpuMesh,
    val shadowQuad: ShadowQuadMesh
) {
    fun delete() {
        terrainMesh.delete()
        roadsMesh.delete()
        skyscrapersMesh.delete()
        monumentMesh.delete()
        villageMesh.delete()
        concreteMesh.delete()
        foliageMesh.delete()
        waterMesh.delete()
        propsEmissiveMesh.delete()
        airplaneMesh.delete()
        helicopterMesh.delete()
        heliRotorMesh.delete()
        checkpointMesh.delete()
        coinMesh.delete()
        skyDomeMesh.delete()
        signalLampMesh.delete()
        garagePlatformMesh.delete()
        shadowQuad.delete()
    }

    companion object {
        fun buildAll(lowQuality: Boolean): WorldMeshes = buildCpu(lowQuality).upload()

        fun buildCpu(lowQuality: Boolean): CpuWorldMeshes {
            val terrain = buildTerrain(if (lowQuality) 64 else 84)
            val roads = buildRoadsAndSidewalks()
            val skyscrapers = buildSkyscrapersAndSpire()
            val monument = buildIndiaGateAndTemple()
            val village = buildVillageAndShops()
            val concrete = buildBridgesFlyoverAndFuel()
            val foliage = buildLushFoliageAndRocks(lowQuality)
            val water = buildWaterAndWaterfall()
            val emissive = buildStreetLightsAndSignals()
            val plane = buildSmoothAirplane()
            val heli = buildSmoothHelicopterBody()
            val heliRotor = buildHelicopterRotor()

            val checkpoint = MeshBuilder(2048).apply {
                addHollowRingY(0f, 0.1f, 0f, 3.6f, 4.15f, 3.4f, 24, 0xF5B700, emissive = 0.95f)
                addHollowRingY(0f, 3.6f, 0f, 3.85f, 4.15f, 0.55f, 24, 0xFF7A00, emissive = 0.95f)
            }.buildCpu()
            val coin = MeshBuilder(1024).apply {
                addCylinderY(0f, -0.55f, 0.55f, 0f, 0.55f, 0.55f, 16, 0xFFD54F, 0f, 0.88f, 0.55f, true, true)
                addCylinderY(0f, -0.18f, 0.18f, 0f, 0.64f, 0.64f, 16, 0xF5B700, 0f, 0.90f, 0.72f, true, true)
            }.buildCpu()
            val skyDome = buildSkyDome()
            val signalLamp = MeshBuilder(256).apply {
                addEllipsoid(0f, 0f, 0f, 0.34f, 0.34f, 0.22f, 0xFFFFFF, 6, 10, 1f, 0.3f, 1.25f)
            }.buildCpu()
            val garagePlatform = MeshBuilder(1536).apply {
                addCylinderY(0f, -0.35f, 0f, 0f, 5.2f, 5.0f, 32, 0x162030, 0f, 0.70f, 0.04f, true, true)
                addCylinderY(0f, -0.35f, -0.02f, 0f, 5.45f, 5.35f, 32, 0xE8AE08, 0f, 0.88f, 0.42f, true, false)
            }.buildCpu()

            return CpuWorldMeshes(
                terrain, roads, skyscrapers, monument, village, concrete,
                foliage, water, emissive, plane, heli, heliRotor, checkpoint, coin,
                skyDome, signalLamp, garagePlatform
            )
        }

        private fun buildTerrain(res: Int): CpuMeshData {
            val mb = MeshBuilder(res * res * 6 * 12)
            val half = WorldData.WORLD_HALF
            val step = (half * 2f) / res
            for (iz in 0 until res) {
                val z0 = -half + iz * step; val z1 = z0 + step
                for (ix in 0 until res) {
                    val x0 = -half + ix * step; val x1 = x0 + step
                    val h00 = WorldData.getTerrainHeight(x0, z0)
                    val h10 = WorldData.getTerrainHeight(x1, z0)
                    val h11 = WorldData.getTerrainHeight(x1, z1)
                    val h01 = WorldData.getTerrainHeight(x0, z1)
                    val col = terrainColor((x0 + x1) * 0.5f, (z0 + z1) * 0.5f, (h00 + h10 + h11 + h01) * 0.25f)
                    val r = ((col shr 16) and 0xFF) / 255f
                    val g = ((col shr 8) and 0xFF) / 255f
                    val b = (col and 0xFF) / 255f
                    mb.addTri(x0, h00, z0, x0, h01, z1, x1, h11, z1, r, g, b, 0f, 0.04f, 0f)
                    mb.addTri(x0, h00, z0, x1, h11, z1, x1, h10, z0, r, g, b, 0f, 0.04f, 0f)
                }
            }
            return mb.buildCpu()
        }

        private fun terrainColor(x: Float, z: Float, h: Float): Int {
            val riverD = abs(x - (WorldData.RIVER_CENTER_X + sin(z * 0.018f) * 3.5f))
            if (riverD < WorldData.RIVER_HALF_W + 3.5f && h < 0.1f) {
                return if (h < -1.5f) 0x4E6560 else 0xBCA374
            }
            if (h > 19f) return 0x767A7E
            if (h > 11f) return 0x527248
            if (h > 3.5f) return 0x49763E

            // Smooth organic patches (fixes ugly Minecraft-style checkerboard squares!)
            val patch = sin(x * 0.042f) * cos(z * 0.042f) + sin(x * 0.095f - z * 0.085f) * 0.35f
            if (x < -64f && z < 76f) {
                return blendRgb(0x6D8249, 0x8F8A5B, ((patch + 1.1f) * 0.45f).coerceIn(0f, 1f))
            }
            if (x < -64f && z >= 76f) {
                return blendRgb(0x28562A, 0x3A6E38, ((patch + 1.1f) * 0.45f).coerceIn(0f, 1f))
            }
            if (x > -24f && x < 118f && z > -86f && z < 86f) {
                return if (abs(x) < 16f && abs(z + 20f) < 16f) 0xC6B28F else 0x587F4D
            }
            return blendRgb(0x46723E, 0x537D47, ((patch + 1.0f) * 0.45f).coerceIn(0f, 1f))
        }

        private fun blendRgb(a: Int, b: Int, t: Float): Int {
            val ar = (a shr 16) and 0xFF; val ag = (a shr 8) and 0xFF; val ab = a and 0xFF
            val br = (b shr 16) and 0xFF; val bg = (b shr 8) and 0xFF; val bb = b and 0xFF
            val r = (ar + (br - ar) * t).toInt().coerceIn(0, 255)
            val g = (ag + (bg - ag) * t).toInt().coerceIn(0, 255)
            val bl = (ab + (bb - ab) * t).toInt().coerceIn(0, 255)
            return (r shl 16) or (g shl 8) or bl
        }

        private fun buildRoadsAndSidewalks(): CpuMeshData {
            val mb = MeshBuilder(16384)
            val y = 0.09f
            val asphalt = 0x353B46
            val sidewalk = 0xB0B7C0
            val whiteLine = 0xEEF1F4
            val yellowLine = 0xE8B21E

            fun addRoadX(x0: Float, x1: Float, zCenter: Float, halfW: Float = 6.2f, stripe: Boolean = true) {
                mb.addQuad(x0, y, zCenter - halfW, x1, y, zCenter - halfW, x1, y, zCenter + halfW, x0, y, zCenter + halfW, asphalt, 0f, 0.16f, 0f)
                mb.addQuad(x0, y + 0.06f, zCenter - halfW - 1.5f, x1, y + 0.06f, zCenter - halfW - 1.5f, x1, y + 0.06f, zCenter - halfW, x0, y + 0.06f, zCenter - halfW, sidewalk, 0f, 0.06f, 0f)
                mb.addQuad(x0, y + 0.06f, zCenter + halfW, x1, y + 0.06f, zCenter + halfW, x1, y + 0.06f, zCenter + halfW + 1.5f, x0, y + 0.06f, zCenter + halfW + 1.5f, sidewalk, 0f, 0.06f, 0f)
                if (stripe) {
                    var sx = x0 + 2f
                    while (sx + 4f < x1) {
                        mb.addQuad(sx, y + 0.03f, zCenter - 0.15f, sx + 4f, y + 0.03f, zCenter - 0.15f, sx + 4f, y + 0.03f, zCenter + 0.15f, sx, y + 0.03f, zCenter + 0.15f, whiteLine, 0f, 0.08f, 0.06f)
                        sx += 9f
                    }
                    mb.addQuad(x0, y + 0.03f, zCenter - halfW + 0.28f, x1, y + 0.03f, zCenter - halfW + 0.28f, x1, y + 0.03f, zCenter - halfW + 0.50f, x0, y + 0.03f, zCenter - halfW + 0.50f, yellowLine, 0f, 0.08f, 0.04f)
                    mb.addQuad(x0, y + 0.03f, zCenter + halfW - 0.50f, x1, y + 0.03f, zCenter + halfW - 0.50f, x1, y + 0.03f, zCenter + halfW - 0.28f, x0, y + 0.03f, zCenter + halfW - 0.28f, yellowLine, 0f, 0.08f, 0.04f)
                }
            }

            fun addRoadZ(z0: Float, z1: Float, xCenter: Float, halfW: Float = 6.2f, stripe: Boolean = true) {
                mb.addQuad(xCenter - halfW, y, z0, xCenter - halfW, y, z1, xCenter + halfW, y, z1, xCenter + halfW, y, z0, asphalt, 0f, 0.16f, 0f)
                mb.addQuad(xCenter - halfW - 1.5f, y + 0.06f, z0, xCenter - halfW - 1.5f, y + 0.06f, z1, xCenter - halfW, y + 0.06f, z1, xCenter - halfW, y + 0.06f, z0, sidewalk, 0f, 0.06f, 0f)
                mb.addQuad(xCenter + halfW, y + 0.06f, z0, xCenter + halfW, y + 0.06f, z1, xCenter + halfW + 1.5f, y + 0.06f, z1, xCenter + halfW + 1.5f, y + 0.06f, z0, sidewalk, 0f, 0.06f, 0f)
                if (stripe) {
                    var sz = z0 + 2f
                    while (sz + 4f < z1) {
                        mb.addQuad(xCenter - 0.15f, y + 0.03f, sz, xCenter - 0.15f, y + 0.03f, sz + 4f, xCenter + 0.15f, y + 0.03f, sz + 4f, xCenter + 0.15f, y + 0.03f, sz, whiteLine, 0f, 0.08f, 0.06f)
                        sz += 9f
                    }
                    mb.addQuad(xCenter - halfW + 0.28f, y + 0.03f, z0, xCenter - halfW + 0.28f, y + 0.03f, z1, xCenter - halfW + 0.50f, y + 0.03f, z1, xCenter - halfW + 0.50f, y + 0.03f, z0, yellowLine, 0f, 0.08f, 0.04f)
                    mb.addQuad(xCenter + halfW - 0.50f, y + 0.03f, z0, xCenter + halfW - 0.50f, y + 0.03f, z1, xCenter + halfW - 0.28f, y + 0.03f, z1, xCenter + halfW - 0.28f, y + 0.03f, z0, yellowLine, 0f, 0.08f, 0.04f)
                }
            }

            addRoadX(-152f, -62f, 0f)
            addRoadX(-30f, 124f, 0f)
            addRoadX(-146f, -62f, 75f)
            addRoadX(-30f, 84f, 75f)
            addRoadX(-8f, 84f, -75f)
            addRoadZ(-84f, 84f, 0f)
            addRoadZ(-84f, 84f, 75f)
            addRoadZ(-54f, 75f, -138f, 4.6f, false)
            addRoadZ(75f, 144f, -138f, 4.8f, false)
            addRoadZ(75f, 144f, -78f, 4.8f, false)
            addRoadX(-142f, -74f, 138f, 4.8f, false)

            for (s in -4..4 step 2) {
                mb.addQuad(s - 0.45f, y + 0.04f, -8.5f, s + 0.45f, y + 0.04f, -8.5f, s + 0.45f, y + 0.04f, -6.4f, s - 0.45f, y + 0.04f, -6.4f, whiteLine, 0f, 0.08f, 0.06f)
                mb.addQuad(s - 0.45f, y + 0.04f, 6.4f, s + 0.45f, y + 0.04f, 6.4f, s + 0.45f, y + 0.04f, 8.5f, s - 0.45f, y + 0.04f, 8.5f, whiteLine, 0f, 0.08f, 0.06f)
            }

            // Subdivided terrain-hugging mountain switchback road
            val hillPts = listOf(Pair(75f, -75f), Pair(96f, -96f), Pair(118f, -118f), Pair(132f, -138f), Pair(105f, -158f), Pair(62f, -165f))
            val subSteps = 8
            for (i in 0 until hillPts.size - 1) {
                val (ax, az) = hillPts[i]; val (bx, bz) = hillPts[i + 1]
                val dx = bx - ax; val dz = bz - az
                val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
                val nx = -dz / len * 4.6f; val nz = dx / len * 4.6f
                for (s in 0 until subSteps) {
                    val t0 = s.toFloat() / subSteps
                    val t1 = (s + 1).toFloat() / subSteps
                    val x0 = ax + dx * t0; val z0 = az + dz * t0
                    val x1 = ax + dx * t1; val z1 = az + dz * t1
                    val ly0 = WorldData.getTerrainHeight(x0 - nx, z0 - nz) + 0.16f
                    val ry0 = WorldData.getTerrainHeight(x0 + nx, z0 + nz) + 0.16f
                    val ly1 = WorldData.getTerrainHeight(x1 - nx, z1 - nz) + 0.16f
                    val ry1 = WorldData.getTerrainHeight(x1 + nx, z1 + nz) + 0.16f
                    mb.addQuad(x0 - nx, ly0, z0 - nz, x1 - nx, ly1, z1 - nz, x1 + nx, ry1, z1 + nz, x0 + nx, ry0, z0 + nz, 0x3A414C, 0f, 0.12f, 0f)
                }
            }

            // Arched bridge asphalt decks
            for (bz in listOf(0f, 75f)) {
                val segs = 14
                val xStart = WorldData.RIVER_CENTER_X - 16f
                val step = 32f / segs
                for (i in 0 until segs) {
                    val ax0 = xStart + i * step; val ax1 = ax0 + step
                    val ay0 = WorldData.getBridgeDeckHeight(ax0) + 0.09f
                    val ay1 = WorldData.getBridgeDeckHeight(ax1) + 0.09f
                    mb.addQuad(ax0, ay0, bz - 6.3f, ax1, ay1, bz - 6.3f, ax1, ay1, bz + 6.3f, ax0, ay0, bz + 6.3f, 0x363D49, 0f, 0.16f, 0f)
                    if (i % 2 == 0) {
                        mb.addQuad(ax0 + 0.3f, ay0 + 0.03f, bz - 0.15f, ax1 - 0.3f, ay1 + 0.03f, bz - 0.15f, ax1 - 0.3f, ay1 + 0.03f, bz + 0.15f, ax0 + 0.3f, ay0 + 0.03f, bz + 0.15f, whiteLine, 0f, 0.08f, 0.06f)
                    }
                }
            }

            mb.addBox(38f, 8.2f, 0f, 9.2f, 0.45f, 78f, asphalt, 0f, 0.16f, 0f)
            return mb.buildCpu()
        }

        private fun buildSkyscrapersAndSpire(): CpuMeshData {
            val mb = MeshBuilder(12288)
            addDetailedTower(mb, 29f, -52f, 13f, 15f, 36f, 0x527BA3)
            addDetailedTower(mb, 51f, -50f, 17f, 15f, 44f, 0x43668C)
            addDetailedTower(mb, 28.5f, -31f, 12f, 13f, 24f, 0xC8CFD8)
            addDetailedTower(mb, 55f, 32f, 13f, 15f, 32f, 0x4E7299)
            addDetailedTower(mb, 27f, 28f, 13f, 11f, 20f, 0xC89B87)
            addDetailedTower(mb, 100f, 35f, 15f, 17f, 26f, 0x5D7E9D)
            addDetailedTower(mb, 100f, 60f, 15f, 15f, 18f, 0xD6C1A6)
            addDetailedTower(mb, 101f, -45f, 17f, 17f, 30f, 0x446282)

            mb.addCylinderY(98f, 0f, 42f, -6f, 3.2f, 1.0f, 18, 0xC2D0DE, 0f, 0.6f, 0.03f)
            mb.addEllipsoid(98f, 34.8f, -6f, 6.0f, 2.8f, 6.0f, 0xD4DFE9, 10, 18, 0f, 0.78f, 0.05f)
            mb.addCylinderY(98f, 34.0f, 35.6f, -6f, 6.1f, 6.1f, 18, 0x44B6E8, 0f, 0.88f, 0.80f)
            mb.addCylinderY(98f, 42f, 56f, -6f, 0.35f, 0.06f, 8, 0xD92B28, 0f, 0.55f, 0.42f)
            return mb.buildCpu()
        }

        private fun addDetailedTower(mb: MeshBuilder, cx: Float, cz: Float, w: Float, d: Float, h: Float, tintHex: Int) {
            mb.addBox(cx, h * 0.5f, cz, w, h, d, tintHex, 0f, 0.62f, 0.02f)
            val rnd = kotlin.random.Random((cx * 31f + cz).toInt())
            // Floor slabs and randomly lit windows on all four sides
            var y = 5.2f
            while (y < h - 1f) {
                mb.addBox(cx, y - 1.5f, cz, w + 0.35f, 0.22f, d + 0.35f, 0xC9C2B4, 0f, 0.15f, 0f)
                for (s in intArrayOf(-1, 1)) {
                    var x = -w / 2 + 1.6f
                    while (x < w / 2 - 1f) {
                        if (rnd.nextInt(10) < 3) mb.addBox(cx + x, y, cz + s * (d / 2 + 0.05f), 1.5f, 1.5f, 0.08f,
                            if (rnd.nextBoolean()) 0xFFD68A else 0xCFE8FF, 0f, 0.3f, 0.55f)
                        x += 2.6f
                    }
                    var z = -d / 2 + 1.6f
                    while (z < d / 2 - 1f) {
                        if (rnd.nextInt(10) < 3) mb.addBox(cx + s * (w / 2 + 0.05f), y, cz + z, 0.08f, 1.5f, 1.5f,
                            if (rnd.nextBoolean()) 0xFFD68A else 0xCFE8FF, 0f, 0.3f, 0.55f)
                        z += 2.6f
                    }
                }
                y += 3.4f
            }
            // Corner pillars
            for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1))
                mb.addBox(cx + sx * w / 2, h / 2, cz + sz * d / 2, 0.6f, h, 0.6f, 0xB8AF9F, 0f, 0.15f, 0f)
            // Ground floor shops: awnings and glowing signboards
            val colors = intArrayOf(0xE53935, 0x2E7D32, 0x1565C0, 0xF9A825)
            for ((i, s) in intArrayOf(-1, 1).withIndex()) {
                mb.addBox(cx, 2.9f, cz + s * (d / 2 + 0.6f), w * 0.9f, 0.18f, 1.2f, colors[i], 0f, 0.2f, 0f)
                mb.addBox(cx, 3.5f, cz + s * (d / 2 + 0.15f), w * 0.8f, 0.9f, 0.15f, colors[i + 2], 0f, 0.2f, 0.45f)
                mb.addBox(cx + s * (w / 2 + 0.6f), 2.9f, cz, 1.2f, 0.18f, d * 0.9f, colors[i + 2], 0f, 0.2f, 0f)
                mb.addBox(cx + s * (w / 2 + 0.15f), 3.5f, cz, 0.15f, 0.9f, d * 0.8f, colors[i], 0f, 0.2f, 0.45f)
            }
            mb.addBox(cx, h + 0.9f, cz, w * 0.82f, 1.8f, d * 0.82f, 0x263140, 0f, 0.55f, 0.03f)
            mb.addBox(cx, h + 2.8f, cz, w * 0.46f, 2.2f, d * 0.46f, 0x334155, 0f, 0.45f, 0.02f)
            mb.addCylinderY(cx, h + 3.8f, h + 8.5f, cz, 0.16f, 0.06f, 6, 0x94A3B8, 0f, 0.65f, 0.04f)
        }

        private fun buildIndiaGateAndTemple(): CpuMeshData {
            val mb = MeshBuilder(8192)
            mb.addCylinderY(0f, 0.02f, 0.11f, -20f, 17.5f, 17.5f, 28, 0xCCB794, 0f, 0.06f, 0f, true, false)

            val gx = 0f; val gz = -20f
            val sandLight = 0xD8A26A; val sandDark = 0xAE7944; val sandGold = 0xE6BF7E
            mb.addBox(gx - 6.2f, 7.5f, gz, 4.6f, 15f, 5.8f, sandLight, 0f, 0.10f, 0.02f)
            mb.addBox(gx + 6.2f, 7.5f, gz, 4.6f, 15f, 5.8f, sandLight, 0f, 0.10f, 0.02f)
            mb.addBox(gx - 6.2f, 1.2f, gz, 5.8f, 2.4f, 7.0f, sandDark, 0f, 0.08f, 0f)
            mb.addBox(gx + 6.2f, 1.2f, gz, 5.8f, 2.4f, 7.0f, sandDark, 0f, 0.08f, 0f)
            mb.addBox(gx, 16.5f, gz, 17.8f, 3.6f, 6.2f, sandLight, 0f, 0.10f, 0.02f)
            mb.addBox(gx, 18.9f, gz, 19.2f, 1.2f, 7.2f, sandDark, 0f, 0.10f, 0f)
            mb.addBox(gx, 20.4f, gz, 16.2f, 1.8f, 5.6f, sandGold, 0f, 0.14f, 0.04f)
            mb.addBox(gx, 22.0f, gz, 11.4f, 1.4f, 4.2f, sandDark, 0f, 0.10f, 0f)
            mb.addEllipsoid(gx - 3.6f, 14.3f, gz, 1.4f, 1.4f, 2.9f, sandDark, 6, 10, 0f, 0.10f, 0f)
            mb.addEllipsoid(gx + 3.6f, 14.3f, gz, 1.4f, 1.4f, 2.9f, sandDark, 6, 10, 0f, 0.10f, 0f)

            mb.addBox(-141f, 3.2f, -47f, 12f, 6.4f, 12f, 0xEAD099, 0f, 0.10f, 0.04f)
            mb.addEllipsoid(-141f, 9.6f, -47f, 4.6f, 4.4f, 4.6f, 0xDF8E36, 10, 14, 0f, 0.18f, 0.06f)
            mb.addCylinderY(-141f, 13.6f, 16.2f, -47f, 1.1f, 0.15f, 10, 0xE8AE08, 0f, 0.80f, 0.22f)

            val jy = WorldData.getTerrainHeight(-110f, 116f)
            mb.addBox(-110f, jy + 2.4f, 116f, 6.5f, 4.8f, 6.5f, 0xBE9F74, 0f, 0.10f, 0.04f)
            mb.addEllipsoid(-110f, jy + 6.4f, 116f, 3.0f, 2.6f, 3.0f, 0xCE7830, 8, 12, 0f, 0.18f, 0.10f)
            return mb.buildCpu()
        }

        private fun buildVillageAndShops(): CpuMeshData {
            val mb = MeshBuilder(8192)
            addVillageHouse(mb, -100f, 28f, 11f, 10f, 5.2f, 0xD9825A, 0x863D29)
            addVillageHouse(mb, -129f, -26f, 12f, 11f, 5.6f, 0xDFB759, 0x94482D)
            addVillageHouse(mb, -148f, 19f, 11f, 12f, 5.0f, 0x489B9B, 0x74402B)
            addVillageHouse(mb, -101f, -36f, 12f, 10f, 5.2f, 0xDF8882, 0x6A3C28)
            addVillageHouse(mb, -156f, -8f, 10f, 10f, 5.0f, 0xDFD6C4, 0x9B462E)

            addMarketStall(mb, -118f, 14f, 0xD4342F)
            addMarketStall(mb, -112f, 14f, 0x227D28)
            addMarketStall(mb, 16f, 12f, 0xE27920)
            addMarketStall(mb, 21f, 12f, 0x1E6BB2)

            mb.addBox(38f, 4.2f, 58f, 16f, 8.4f, 4.0f, 0x263242, 0f, 0.30f, 0.03f)
            mb.addBox(38f, 8.6f, 54f, 16.8f, 1.2f, 12f, 0xE5AE12, 0f, 0.38f, 0.16f)
            mb.addBox(38f, 7.2f, 48.2f, 15.8f, 1.1f, 0.5f, 0xD92B28, 0f, 0.30f, 0.38f)
            mb.addBox(30.4f, 4.0f, 48.8f, 0.8f, 8.0f, 0.8f, 0xD2DAE4, 0f, 0.30f, 0f)
            mb.addBox(45.6f, 4.0f, 48.8f, 0.8f, 8.0f, 0.8f, 0xD2DAE4, 0f, 0.30f, 0f)

            mb.addBox(-128f, 3.0f, 38f, 11f, 6f, 6f, 0x256582, 0f, 0.22f, 0.04f)
            mb.addBox(-128f, 6.2f, 36.5f, 12f, 0.8f, 9f, 0xE5AE12, 0f, 0.30f, 0.12f)

            addSmoothCow(mb, -88f, -20f, 0.4f)
            addSmoothCow(mb, -92f, 44f, 2.1f)
            addSmoothCow(mb, -124f, -6f, -0.8f)

            addHighwaySign(mb, 11f, -9f, 0f)
            addHighwaySign(mb, -15f, 10f, 0f)
            addHighwaySign(mb, -64f, 66f, 0f)
            addHighwaySign(mb, 64f, -66f, 0.7f)
            return mb.buildCpu()
        }

        private fun buildBridgesFlyoverAndFuel(): CpuMeshData {
            val mb = MeshBuilder(8192)
            for (bz in listOf(0f, 75f)) {
                val segs = 14
                val xStart = WorldData.RIVER_CENTER_X - 16f
                val step = 32f / segs
                for (i in 0 until segs) {
                    val ax0 = xStart + i * step; val ax1 = ax0 + step
                    val ay = (WorldData.getBridgeDeckHeight(ax0) + WorldData.getBridgeDeckHeight(ax1)) * 0.5f
                    mb.addBox((ax0 + ax1) * 0.5f, ay + 0.72f, bz - 6.7f, step + 0.1f, 1.3f, 0.55f, 0xC4CCD7, 0f, 0.14f, 0f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay + 0.72f, bz + 6.7f, step + 0.1f, 1.3f, 0.55f, 0xC4CCD7, 0f, 0.14f, 0f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay - 0.55f, bz - 6.6f, step + 0.1f, 0.85f, 0.6f, 0xE5AE12, 0f, 0.28f, 0.04f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay - 0.55f, bz + 6.6f, step + 0.1f, 0.85f, 0.6f, 0xE5AE12, 0f, 0.28f, 0.04f)
                }
                mb.addCylinderY(WorldData.RIVER_CENTER_X - 7f, -2.5f, 3.2f, bz - 5.5f, 1.1f, 0.95f, 12, 0x98A1AE, 0f, 0.10f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X - 7f, -2.5f, 3.2f, bz + 5.5f, 1.1f, 0.95f, 12, 0x98A1AE, 0f, 0.10f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X + 7f, -2.5f, 3.2f, bz - 5.5f, 1.1f, 0.95f, 12, 0x98A1AE, 0f, 0.10f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X + 7f, -2.5f, 3.2f, bz + 5.5f, 1.1f, 0.95f, 12, 0x98A1AE, 0f, 0.10f, 0f)
            }

            mb.addBox(38f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xCCD4DF, 0f, 0.14f, 0f)
            mb.addBox(33.5f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xCCD4DF, 0f, 0.14f, 0f)
            mb.addBox(42.5f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xCCD4DF, 0f, 0.14f, 0f)
            for (pz in listOf(-28f, -12f, 12f, 28f)) {
                mb.addCylinderY(38f, 0f, 8.1f, pz, 1.35f, 1.15f, 14, 0xA2ABB8, 0f, 0.10f, 0f)
                mb.addBox(38f, 7.6f, pz, 8.8f, 0.9f, 2.2f, 0x8E97A6, 0f, 0.10f, 0f)
            }

            addFuelStation(mb, 48f, -15f)
            addFuelStation(mb, -102f, -12f)

            for (sig in WorldData.SIGNALS) {
                mb.addCylinderY(sig.x + 7.2f, 0f, 6.8f, sig.z + 7.2f, 0.18f, 0.14f, 8, 0x454E5A, 0f, 0.45f, 0f)
                mb.addBox(sig.x + 4.0f, 6.2f, sig.z + 7.2f, 6.4f, 0.35f, 0.35f, 0x454E5A, 0f, 0.45f, 0f)
                mb.addBox(sig.x + 1.2f, 6.0f, sig.z + 7.2f, 0.8f, 2.0f, 0.45f, 0x161B22, 0f, 0.25f, 0f)
            }

            for (ramp in WorldData.RAMPS) {
                val c = cos(ramp.yawRad); val s = sin(ramp.yawRad)
                fun px(lx: Float, lz: Float) = ramp.x + lx * c + lz * s
                fun pz(lx: Float, lz: Float) = ramp.z - lx * s + lz * c
                val hw = ramp.halfW; val hl = ramp.length * 0.5f; val rh = ramp.height
                mb.addQuad(px(-hw, -hl), 0.08f, pz(-hw, -hl), px(hw, -hl), 0.08f, pz(hw, -hl), px(hw, hl), rh, pz(hw, hl), px(-hw, hl), rh, pz(-hw, hl), 0xE8B21E, 0f, 0.2f, 0.06f)
                mb.addTri(px(-hw, -hl), 0f, pz(-hw, -hl), px(-hw, hl), rh, pz(-hw, hl), px(-hw, hl), 0f, pz(-hw, hl), 0.16f, 0.19f, 0.22f)
                mb.addTri(px(hw, -hl), 0f, pz(hw, -hl), px(hw, hl), 0f, pz(hw, hl), px(hw, hl), rh, pz(hw, hl), 0.16f, 0.19f, 0.22f)
                mb.addQuad(px(-hw, hl), 0f, pz(-hw, hl), px(hw, hl), 0f, pz(hw, hl), px(hw, hl), rh, pz(hw, hl), px(-hw, hl), rh, pz(-hw, hl), 0xD92B28, 0f, 0.18f, 0.04f)
            }
            return mb.buildCpu()
        }

        private fun addFuelStation(mb: MeshBuilder, cx: Float, cz: Float) {
            mb.addBox(cx, 0.05f, cz, 15f, 0.1f, 12f, 0x5E6772, 0f, 0.14f, 0f)
            mb.addBox(cx, 5.4f, cz, 12f, 0.9f, 9f, 0xE8ECF2, 0f, 0.30f, 0.08f)
            mb.addBox(cx, 6.0f, cz, 12.2f, 0.45f, 9.2f, 0xE67A1E, 0f, 0.30f, 0.20f)
            mb.addBox(cx, 4.9f, cz, 12.2f, 0.35f, 9.2f, 0x1A7D18, 0f, 0.30f, 0.16f)
            mb.addCylinderY(cx - 4.5f, 0f, 5.0f, cz - 3.0f, 0.32f, 0.32f, 10, 0xD2DAE4, 0f, 0.45f, 0f)
            mb.addCylinderY(cx + 4.5f, 0f, 5.0f, cz - 3.0f, 0.32f, 0.32f, 10, 0xD2DAE4, 0f, 0.45f, 0f)
            mb.addBox(cx - 2.2f, 1.0f, cz - 3.0f, 0.9f, 2.0f, 0.7f, 0xD92B28, 0f, 0.35f, 0.12f)
            mb.addBox(cx + 2.2f, 1.0f, cz - 3.0f, 0.9f, 2.0f, 0.7f, 0x1A7D18, 0f, 0.35f, 0.12f)
        }

        private fun addVillageHouse(mb: MeshBuilder, cx: Float, cz: Float, w: Float, d: Float, h: Float, wallHex: Int, roofHex: Int) {
            val y = WorldData.getTerrainHeight(cx, cz)
            mb.addBox(cx, y + h * 0.5f, cz, w, h, d, wallHex, 0f, 0.06f, 0.02f)
            mb.addBox(cx, y + h + 0.45f, cz, w + 1.5f, 0.85f, d + 1.5f, roofHex, 0f, 0.06f, 0f)
            mb.addBox(cx, y + h + 1.25f, cz, w * 0.72f, 0.95f, d * 0.72f, roofHex, 0f, 0.06f, 0f)
            mb.addBox(cx, y + 1.6f, cz + d * 0.5f + 0.06f, 1.8f, 3.0f, 0.15f, 0x523420, 0f, 0.08f, 0f)
            mb.addBox(cx - 2.6f, y + 2.8f, cz + d * 0.5f + 0.08f, 1.4f, 1.2f, 0.14f, 0xF2CC74, 0f, 0.35f, 0.42f)
            mb.addBox(cx + 2.6f, y + 2.8f, cz + d * 0.5f + 0.08f, 1.4f, 1.2f, 0.14f, 0xF2CC74, 0f, 0.35f, 0.42f)
        }

        private fun addMarketStall(mb: MeshBuilder, x: Float, z: Float, awningHex: Int) {
            val y = WorldData.getTerrainHeight(x, z)
            mb.addBox(x, y + 1.15f, z, 3.6f, 0.85f, 1.8f, 0x865A38, 0f, 0.06f, 0f)
            mb.addCylinderY(x - 1.6f, y, y + 3.4f, z - 0.7f, 0.08f, 0.08f, 6, 0x543822)
            mb.addCylinderY(x + 1.6f, y, y + 3.4f, z - 0.7f, 0.08f, 0.08f, 6, 0x543822)
            mb.addEllipsoid(x, y + 3.35f, z, 2.2f, 0.35f, 1.45f, awningHex, 6, 10, 0f, 0.12f, 0.03f)
        }

        private fun addHighwaySign(mb: MeshBuilder, x: Float, z: Float, yaw: Float) {
            mb.addCylinderY(x, 0f, 5.2f, z, 0.16f, 0.14f, 8, 0xB6C0CE, 0f, 0.45f, 0f)
            mb.addRotatedBoxY(x, 4.4f, z, 3.6f, 2.2f, 0.22f, yaw, 0x167038, 0f, 0.24f, 0.10f)
            mb.addRotatedBoxY(x, 4.9f, z + 0.14f, 2.6f, 0.22f, 0.08f, yaw, 0xFFFFFF, 0f, 0.1f, 0.18f)
            mb.addRotatedBoxY(x, 4.35f, z + 0.14f, 2.2f, 0.22f, 0.08f, yaw, 0xFFFFFF, 0f, 0.1f, 0.18f)
            mb.addRotatedBoxY(x, 3.8f, z + 0.14f, 2.8f, 0.22f, 0.08f, yaw, 0xE8B21E, 0f, 0.1f, 0.18f)
        }

        private fun addSmoothCow(mb: MeshBuilder, x: Float, z: Float, yaw: Float) {
            val y = WorldData.getTerrainHeight(x, z)
            val c = cos(yaw); val s = sin(yaw)
            mb.addEllipsoid(x, y + 1.05f, z, 0.42f, 0.42f, 0.85f, 0xE4DCCE, 8, 10, 0f, 0.10f, 0f)
            val hx = x + s * 0.92f; val hz = z + c * 0.92f
            mb.addEllipsoid(hx, y + 1.32f, hz, 0.22f, 0.22f, 0.30f, 0xD6CBB8, 7, 10, 0f, 0.10f, 0f)
            mb.addTube(hx - c * 0.12f, y + 1.48f, hz + s * 0.12f, 0.03f, hx - c * 0.26f, y + 1.62f, hz + s * 0.26f, 0.015f, 0x6E5D4E, 5, 0f, 0.15f, 0f)
            mb.addTube(hx + c * 0.12f, y + 1.48f, hz - s * 0.12f, 0.03f, hx + c * 0.26f, y + 1.62f, hz - s * 0.26f, 0.015f, 0x6E5D4E, 5, 0f, 0.15f, 0f)
            mb.addTube(x - s * 0.78f, y + 1.15f, z - c * 0.78f, 0.035f, x - s * 0.96f, y + 0.58f, z - c * 0.96f, 0.02f, 0x6E5D4E, 5, 0f, 0.1f, 0f)
            for (lx in listOf(-0.22f, 0.22f)) {
                for (lz in listOf(-0.5f, 0.5f)) {
                    val wx = x + lx * c + lz * s; val wz = z - lx * s + lz * c
                    mb.addTube(wx, y + 0.82f, wz, 0.08f, wx, y + 0.04f, wz, 0.055f, 0xCCC0AE, 6, 0f, 0.08f, 0f)
                }
            }
        }

        private fun buildLushFoliageAndRocks(lowQuality: Boolean): CpuMeshData {
            val mb = MeshBuilder(24576)
            var seed = 4242
            fun rand(): Float {
                seed = seed * 1664525 + 1013904223
                return ((seed ushr 16) and 0x7FFF) / 32767f
            }

            val jungleCount = if (lowQuality) 28 else 54
            for (i in 0 until jungleCount) {
                val tx = -175f + rand() * 108f; val tz = 82f + rand() * 98f
                if (WorldData.isOnRoad(tx, tz) || WorldData.isInDeepWater(tx, tz)) continue
                val ty = WorldData.getTerrainHeight(tx, tz)
                if (rand() < 0.32f) mb.addPalmTree(tx, ty, tz, 9.5f + rand() * 4.5f)
                else mb.addTree(tx, ty, tz, 8f + rand() * 5f, if (i % 3 == 0) 0x2F6E33 else if (i % 3 == 1) 0x3A823C else 0x265E2B)
            }

            val villageSpots = listOf(Pair(-88f, -12f), Pair(-114f, 44f), Pair(-135f, 52f), Pair(-164f, 34f), Pair(-122f, -58f), Pair(-82f, 28f), Pair(-158f, -42f))
            for ((idx, p) in villageSpots.withIndex()) {
                val ty = WorldData.getTerrainHeight(p.first, p.second)
                if (idx % 2 == 0) mb.addPalmTree(p.first, ty, p.second, 11.5f) else mb.addTree(p.first, ty, p.second, 9.5f, 0x387B38)
            }

            for (z in listOf(-60f, -34f, 18f, 44f, 64f)) {
                if (!WorldData.isOnRoad(-12f, z)) mb.addTree(-12f, 0f, z, 8.2f, 0x36823C)
                if (!WorldData.isOnRoad(84f, z)) mb.addPalmTree(84f, 0f, z, 11f)
            }

            val mtnCount = if (lowQuality) 20 else 42
            for (i in 0 until mtnCount) {
                val tx = 20f + rand() * 140f; val tz = -175f + rand() * 88f
                val ty = WorldData.getTerrainHeight(tx, tz)
                if (ty < 1.5f || ty > 22f || WorldData.isOnRoad(tx, tz)) continue
                mb.addTree(tx, ty, tz, 6.8f + rand() * 4.5f, if (i % 2 == 0) 0x2A693A else 0x3B7D42)
            }
            for (i in 0 until 18) {
                val rx = WorldData.RIVER_CENTER_X + (if (i % 2 == 0) -15f else 15f) + (rand() - 0.5f) * 6f
                val rz = -140f + i * 16f
                if (abs(rz) < 12f || abs(rz - 75f) < 12f) continue
                mb.addEllipsoid(rx, WorldData.getTerrainHeight(rx, rz) + 0.35f, rz, 1.4f + rand(), 0.8f + rand() * 0.6f, 1.2f + rand(), 0x767A7E, 5, 7, 0f, 0.08f, 0f)
            }
            return mb.buildCpu()
        }

        private fun buildWaterAndWaterfall(): CpuMeshData {
            val mb = MeshBuilder(2048)
            val wl = WorldData.WATER_LEVEL
            for (iz in -210 until 210 step 12) {
                val z0 = iz.toFloat(); val z1 = (iz + 12).toFloat()
                val cx0 = WorldData.RIVER_CENTER_X + sin(z0 * 0.018f) * 3.5f
                val cx1 = WorldData.RIVER_CENTER_X + sin(z1 * 0.018f) * 3.5f
                mb.addQuad(cx0 - 16f, wl, z0, cx0 + 16f, wl, z0, cx1 + 16f, wl, z1, cx1 - 16f, wl, z1, 0x248CB8, 0f, 0.88f, 0.12f)
            }
            mb.addQuad(47f, 11f, -164f, 57f, 11f, -164f, 57f, 25f, -173f, 47f, 25f, -173f, 0x5ABCE0, 0f, 0.82f, 0.45f)
            mb.addQuad(45.5f, 0f, -157f, 58.5f, 0f, -157f, 57f, 12f, -164f, 47f, 12f, -164f, 0x8ED8F0, 0f, 0.78f, 0.55f)
            mb.addEllipsoid(52f, 11.4f, -163.5f, 6.2f, 0.9f, 2.2f, 0xD8F0F8, 5, 10, 0f, 0.45f, 0.55f)
            mb.addEllipsoid(52f, 0.6f, -155.8f, 8.8f, 1.3f, 4.6f, 0xDCF2FA, 6, 12, 0f, 0.4f, 0.60f)
            mb.addEllipsoid(46.5f, 0.4f, -157f, 4.2f, 0.9f, 3.2f, 0xCFEBF5, 5, 8, 0f, 0.35f, 0.52f)
            mb.addEllipsoid(57.5f, 0.4f, -157f, 4.2f, 0.9f, 3.2f, 0xCFEBF5, 5, 8, 0f, 0.35f, 0.52f)
            return mb.buildCpu()
        }

        private fun buildStreetLightsAndSignals(): CpuMeshData {
            val mb = MeshBuilder(4096)
            val gx = 0f; val gz = -20f
            mb.addCylinderY(gx - 12.5f, 0f, 22f, gz + 3.5f, 0.22f, 0.12f, 8, 0xDCE3ED, 0f, 0.70f, 0f)
            for (seg in 0 until 4) {
                val fx = gx - 11.7f + seg * 1.25f
                val fz = gz + 3.5f + sin(seg * 1.3f) * 0.22f
                mb.addBox(fx, 20.6f, fz, 1.28f, 1.05f, 0.14f, 0xF07814, 0f, 0.12f, 0.14f)
                mb.addBox(fx, 19.55f, fz, 1.28f, 1.05f, 0.14f, 0xF5F6F8, 0f, 0.12f, 0.14f)
                mb.addBox(fx, 18.5f, fz, 1.28f, 1.05f, 0.14f, 0x168010, 0f, 0.12f, 0.14f)
            }
            mb.addBox(gx - 9.8f, 19.55f, gz + 3.68f, 0.55f, 0.55f, 0.18f, 0x0B4F9E, 0f, 0.2f, 0.2f)

            for (z in -68..68 step 24) {
                addLampPost(mb, -8.5f, z.toFloat())
                addLampPost(mb, 8.5f, z.toFloat())
                addLampPost(mb, 66.5f, z.toFloat())
            }
            for (x in -24..68 step 24) {
                addLampPost(mb, x.toFloat(), -8.5f)
                addLampPost(mb, x.toFloat(), 8.5f)
            }
            for (bx in listOf(-56f, -46f, -36f)) {
                val by = WorldData.getBridgeDeckHeight(bx)
                mb.addCylinderY(bx, by, by + 4.4f, -6.7f, 0.12f, 0.08f, 6, 0x454E5A)
                mb.addEllipsoid(bx, by + 4.5f, -6.7f, 0.34f, 0.18f, 0.34f, 0xFFE69A, 5, 8, 0f, 0.55f, 1.25f)
                mb.addCylinderY(bx, by, by + 4.4f, 6.7f, 0.12f, 0.08f, 6, 0x454E5A)
                mb.addEllipsoid(bx, by + 4.5f, 6.7f, 0.34f, 0.18f, 0.34f, 0xFFE69A, 5, 8, 0f, 0.55f, 1.25f)
            }
            return mb.buildCpu()
        }

        private fun addLampPost(mb: MeshBuilder, x: Float, z: Float) {
            mb.addCylinderY(x, 0f, 5.6f, z, 0.14f, 0.09f, 6, 0x3D4654, 0f, 0.45f, 0f)
            mb.addEllipsoid(x, 5.75f, z, 0.38f, 0.18f, 0.38f, 0xFFE69A, 5, 8, 0f, 0.55f, 1.25f)
        }

        private fun buildSmoothAirplane(): CpuMeshData {
            val mb = MeshBuilder(1536)
            mb.addEllipsoid(0f, 0f, 0f, 0.85f, 0.85f, 5.2f, 0xEEF2F7, 8, 12, 0f, 0.78f, 0.10f)
            mb.addEllipsoid(0f, 0.05f, -0.2f, 6.2f, 0.16f, 1.2f, 0xD2DDE9, 5, 10, 0f, 0.65f, 0.05f)
            mb.addEllipsoid(0f, 0.18f, -4.4f, 2.2f, 0.12f, 0.65f, 0x166FC4, 5, 8, 0f, 0.65f, 0.08f)
            mb.addEllipsoid(0f, 1.3f, -4.4f, 0.15f, 1.25f, 0.85f, 0x166FC4, 5, 8, 0f, 0.65f, 0.10f)
            return mb.buildCpu()
        }

        private fun buildSmoothHelicopterBody(): CpuMeshData {
            val mb = MeshBuilder(1536)
            mb.addEllipsoid(0f, 0f, 0.4f, 0.95f, 0.82f, 1.95f, 0xE8EEF5, 8, 12, 0f, 0.75f, 0.12f)
            mb.addEllipsoid(0f, 0.22f, 1.82f, 0.76f, 0.48f, 0.68f, 0x166FC4, 6, 10, 0f, 0.90f, 0.22f)
            mb.addTube(0f, 0.25f, -1.2f, 0.28f, 0f, 0.35f, -4.9f, 0.14f, 0x1E2E4A, 8, 0f, 0.55f, 0f)
            mb.addEllipsoid(0f, 0.95f, -5.0f, 0.12f, 0.68f, 0.38f, 0xD92B28, 5, 8, 0f, 0.45f, 0.18f)
            mb.addTube(-0.78f, -0.82f, -0.8f, 0.06f, -0.78f, -0.82f, 1.4f, 0.06f, 0x20262E, 6, 0f, 0.4f, 0f)
            mb.addTube(0.78f, -0.82f, -0.8f, 0.06f, 0.78f, -0.82f, 1.4f, 0.06f, 0x20262E, 6, 0f, 0.4f, 0f)
            mb.addCylinderY(0f, 0.75f, 1.12f, 0.2f, 0.10f, 0.08f, 8, 0x1E232B, 0f, 0.55f, 0f)
            return mb.buildCpu()
        }

        private fun buildHelicopterRotor(): CpuMeshData {
            val mb = MeshBuilder(512)
            mb.addCylinderY(0f, -0.06f, 0.08f, 0f, 0.22f, 0.18f, 10, 0x232933, 0f, 0.65f, 0f, true, true)
            mb.addBox(0f, 0f, 0f, 7.8f, 0.06f, 0.26f, 0x1C2128, 0f, 0.55f, 0f)
            mb.addBox(0f, 0f, 0f, 0.26f, 0.06f, 7.8f, 0x1C2128, 0f, 0.55f, 0f)
            mb.addBox(3.75f, 0.01f, 0f, 0.35f, 0.07f, 0.27f, 0xF5B700, 0f, 0.4f, 0.25f)
            mb.addBox(-3.75f, 0.01f, 0f, 0.35f, 0.07f, 0.27f, 0xF5B700, 0f, 0.4f, 0.25f)
            return mb.buildCpu()
        }

        private fun buildSkyDome(): CpuMeshData {
            val mb = MeshBuilder(4096)
            val stacks = 14; val slices = 24; val radius = 380f
            for (i in 0 until stacks) {
                val p0 = -0.3f + (i.toFloat() / stacks) * (Math.PI.toFloat() * 0.5f + 0.3f)
                val p1 = -0.3f + ((i + 1).toFloat() / stacks) * (Math.PI.toFloat() * 0.5f + 0.3f)
                val y0 = sin(p0) * radius; val r0 = cos(p0) * radius
                val y1 = sin(p1) * radius; val r1 = cos(p1) * radius
                for (j in 0 until slices) {
                    val t0 = (j.toFloat() / slices) * (Math.PI.toFloat() * 2f)
                    val t1 = ((j + 1).toFloat() / slices) * (Math.PI.toFloat() * 2f)
                    mb.addTri(cos(t0) * r0, y0, sin(t0) * r0, cos(t1) * r0, y0, sin(t1) * r0, cos(t1) * r1, y1, sin(t1) * r1, 1f, 1f, 1f)
                    mb.addTri(cos(t0) * r0, y0, sin(t0) * r0, cos(t1) * r1, y1, sin(t1) * r1, cos(t0) * r1, y1, sin(t0) * r1, 1f, 1f, 1f)
                }
            }
            return mb.buildCpu()
        }
    }
}
