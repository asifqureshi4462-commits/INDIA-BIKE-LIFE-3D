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
            val heli = buildSmoothHelicopter()

            val checkpoint = MeshBuilder(2048).apply {
                addHollowRingY(0f, 0.1f, 0f, 3.6f, 4.15f, 3.4f, 24, 0xF5B700, emissive = 1.0f)
                addHollowRingY(0f, 3.6f, 0f, 3.85f, 4.15f, 0.55f, 24, 0xFF7A00, emissive = 1.0f)
            }.buildCpu()
            val coin = MeshBuilder(1024).apply {
                addCylinderY(0f, -0.55f, 0.55f, 0f, 0.55f, 0.55f, 16, 0xFFD54F, 0f, 0.92f, 0.65f, true, true)
                addCylinderY(0f, -0.18f, 0.18f, 0f, 0.64f, 0.64f, 16, 0xF5B700, 0f, 0.92f, 0.8f, true, true)
            }.buildCpu()
            val skyDome = buildSkyDome()
            val signalLamp = MeshBuilder(256).apply {
                addEllipsoid(0f, 0f, 0f, 0.34f, 0.34f, 0.22f, 0xFFFFFF, 6, 10, 1f, 0.3f, 1.25f)
            }.buildCpu()
            val garagePlatform = MeshBuilder(1536).apply {
                addCylinderY(0f, -0.35f, 0f, 0f, 5.2f, 5.0f, 32, 0x162030, 0f, 0.80f, 0.05f, true, true)
                addCylinderY(0f, -0.35f, -0.02f, 0f, 5.45f, 5.35f, 32, 0xF5B700, 0f, 0.92f, 0.50f, true, false)
            }.buildCpu()

            return CpuWorldMeshes(
                terrain, roads, skyscrapers, monument, village, concrete,
                foliage, water, emissive, plane, heli, checkpoint, coin,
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
                    mb.addTri(x0, h00, z0, x0, h01, z1, x1, h11, z1, r, g, b, 0f, 0.05f, 0f)
                    mb.addTri(x0, h00, z0, x1, h11, z1, x1, h10, z0, r, g, b, 0f, 0.05f, 0f)
                }
            }
            return mb.buildCpu()
        }

        private fun terrainColor(x: Float, z: Float, h: Float): Int {
            val riverD = abs(x - (WorldData.RIVER_CENTER_X + sin(z * 0.018f) * 3.5f))
            if (riverD < WorldData.RIVER_HALF_W + 3.5f && h < 0.1f) {
                return if (h < -1.5f) 0x516B66 else 0xCBB17D
            }
            if (h > 19f) return 0x7A7E82
            if (h > 11f) return 0x547A46
            if (h > 3.5f) return 0x458038
            if (x < -64f && z < 76f) return if (((x.toInt() / 16 + z.toInt() / 16) and 1) == 0) 0x7C9E4F else 0x9C8F5C
            if (x < -64f && z >= 76f) return if (((x.toInt() / 14 + z.toInt() / 14) and 1) == 0) 0x266A29 else 0x317A34
            if (x > -24f && x < 118f && z > -86f && z < 86f) {
                return if (abs(x) < 16f && abs(z + 20f) < 16f) 0xCCB996 else 0x588C4C
            }
            return 0x467F3F
        }

        private fun buildRoadsAndSidewalks(): CpuMeshData {
            val mb = MeshBuilder(16384)
            val y = 0.09f
            val asphalt = 0x353B46
            val sidewalk = 0xB4BCC8
            val whiteLine = 0xEDF2F7
            val yellowLine = 0xF5B700

            fun addRoadX(x0: Float, x1: Float, zCenter: Float, halfW: Float = 6.2f, stripe: Boolean = true) {
                mb.addQuad(x0, y, zCenter - halfW, x1, y, zCenter - halfW, x1, y, zCenter + halfW, x0, y, zCenter + halfW, asphalt, 0f, 0.18f, 0f)
                mb.addQuad(x0, y + 0.06f, zCenter - halfW - 1.5f, x1, y + 0.06f, zCenter - halfW - 1.5f, x1, y + 0.06f, zCenter - halfW, x0, y + 0.06f, zCenter - halfW, sidewalk, 0f, 0.08f, 0f)
                mb.addQuad(x0, y + 0.06f, zCenter + halfW, x1, y + 0.06f, zCenter + halfW, x1, y + 0.06f, zCenter + halfW + 1.5f, x0, y + 0.06f, zCenter + halfW + 1.5f, sidewalk, 0f, 0.08f, 0f)
                if (stripe) {
                    var sx = x0 + 2f
                    while (sx + 4f < x1) {
                        mb.addQuad(sx, y + 0.03f, zCenter - 0.15f, sx + 4f, y + 0.03f, zCenter - 0.15f, sx + 4f, y + 0.03f, zCenter + 0.15f, sx, y + 0.03f, zCenter + 0.15f, whiteLine, 0f, 0.1f, 0.08f)
                        sx += 9f
                    }
                    mb.addQuad(x0, y + 0.03f, zCenter - halfW + 0.28f, x1, y + 0.03f, zCenter - halfW + 0.28f, x1, y + 0.03f, zCenter - halfW + 0.50f, x0, y + 0.03f, zCenter - halfW + 0.50f, yellowLine, 0f, 0.1f, 0.05f)
                    mb.addQuad(x0, y + 0.03f, zCenter + halfW - 0.50f, x1, y + 0.03f, zCenter + halfW - 0.50f, x1, y + 0.03f, zCenter + halfW - 0.28f, x0, y + 0.03f, zCenter + halfW - 0.28f, yellowLine, 0f, 0.1f, 0.05f)
                }
            }

            fun addRoadZ(z0: Float, z1: Float, xCenter: Float, halfW: Float = 6.2f, stripe: Boolean = true) {
                mb.addQuad(xCenter - halfW, y, z0, xCenter - halfW, y, z1, xCenter + halfW, y, z1, xCenter + halfW, y, z0, asphalt, 0f, 0.18f, 0f)
                mb.addQuad(xCenter - halfW - 1.5f, y + 0.06f, z0, xCenter - halfW - 1.5f, y + 0.06f, z1, xCenter - halfW, y + 0.06f, z1, xCenter - halfW, y + 0.06f, z0, sidewalk, 0f, 0.08f, 0f)
                mb.addQuad(xCenter + halfW, y + 0.06f, z0, xCenter + halfW, y + 0.06f, z1, xCenter + halfW + 1.5f, y + 0.06f, z1, xCenter + halfW + 1.5f, y + 0.06f, z0, sidewalk, 0f, 0.08f, 0f)
                if (stripe) {
                    var sz = z0 + 2f
                    while (sz + 4f < z1) {
                        mb.addQuad(xCenter - 0.15f, y + 0.03f, sz, xCenter - 0.15f, y + 0.03f, sz + 4f, xCenter + 0.15f, y + 0.03f, sz + 4f, xCenter + 0.15f, y + 0.03f, sz, whiteLine, 0f, 0.1f, 0.08f)
                        sz += 9f
                    }
                    mb.addQuad(xCenter - halfW + 0.28f, y + 0.03f, z0, xCenter - halfW + 0.28f, y + 0.03f, z1, xCenter - halfW + 0.50f, y + 0.03f, z1, xCenter - halfW + 0.50f, y + 0.03f, z0, yellowLine, 0f, 0.1f, 0.05f)
                    mb.addQuad(xCenter + halfW - 0.50f, y + 0.03f, z0, xCenter + halfW - 0.50f, y + 0.03f, z1, xCenter + halfW - 0.28f, y + 0.03f, z1, xCenter + halfW - 0.28f, y + 0.03f, z0, yellowLine, 0f, 0.1f, 0.05f)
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

            // Crosswalk zebra stripes at main intersection (0, 0)
            for (s in -4..4 step 2) {
                mb.addQuad(s - 0.45f, y + 0.04f, -8.5f, s + 0.45f, y + 0.04f, -8.5f, s + 0.45f, y + 0.04f, -6.4f, s - 0.45f, y + 0.04f, -6.4f, whiteLine, 0f, 0.1f, 0.08f)
                mb.addQuad(s - 0.45f, y + 0.04f, 6.4f, s + 0.45f, y + 0.04f, 6.4f, s + 0.45f, y + 0.04f, 8.5f, s - 0.45f, y + 0.04f, 8.5f, whiteLine, 0f, 0.1f, 0.08f)
            }

            // Mountain switchback road
            val hillPts = listOf(Pair(75f, -75f), Pair(96f, -96f), Pair(118f, -118f), Pair(132f, -138f), Pair(105f, -158f), Pair(62f, -165f))
            for (i in 0 until hillPts.size - 1) {
                val (ax, az) = hillPts[i]; val (bx, bz) = hillPts[i + 1]
                val dx = bx - ax; val dz = bz - az
                val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
                val nx = -dz / len * 4.6f; val nz = dx / len * 4.6f
                val ay = WorldData.getTerrainHeight(ax, az) + 0.18f
                val by = WorldData.getTerrainHeight(bx, bz) + 0.18f
                mb.addQuad(ax - nx, ay, az - nz, bx - nx, by, bz - nz, bx + nx, by, bz + nz, ax + nx, ay, az + nz, 0x3A414C, 0f, 0.14f, 0f)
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
                    mb.addQuad(ax0, ay0, bz - 6.3f, ax1, ay1, bz - 6.3f, ax1, ay1, bz + 6.3f, ax0, ay0, bz + 6.3f, 0x363D49, 0f, 0.18f, 0f)
                    if (i % 2 == 0) {
                        mb.addQuad(ax0 + 0.3f, ay0 + 0.03f, bz - 0.15f, ax1 - 0.3f, ay1 + 0.03f, bz - 0.15f, ax1 - 0.3f, ay1 + 0.03f, bz + 0.15f, ax0 + 0.3f, ay0 + 0.03f, bz + 0.15f, whiteLine, 0f, 0.1f, 0.08f)
                    }
                }
            }

            // Elevated Highway Flyover deck running North-South over East-Central City!
            mb.addBox(38f, 8.2f, 0f, 9.2f, 0.45f, 78f, asphalt, 0f, 0.18f, 0f)
            return mb.buildCpu()
        }

        private fun buildSkyscrapersAndSpire(): CpuMeshData {
            val mb = MeshBuilder(12288)
            // Multi-story textured glass skyscrapers with setbacks & rooftop penthouses
            addDetailedTower(mb, 29f, -52f, 13f, 15f, 36f, 0x4D80B0)
            addDetailedTower(mb, 51f, -50f, 17f, 15f, 44f, 0x3E648E)
            addDetailedTower(mb, 28.5f, -31f, 12f, 13f, 24f, 0xCFD6DF)
            addDetailedTower(mb, 55f, 32f, 13f, 15f, 32f, 0x4B76A4)
            addDetailedTower(mb, 27f, 28f, 13f, 11f, 20f, 0xD2A08A)
            addDetailedTower(mb, 100f, 35f, 15f, 17f, 26f, 0x5A7EA0)
            addDetailedTower(mb, 100f, 60f, 15f, 15f, 18f, 0xDFC7A8)
            addDetailedTower(mb, 101f, -45f, 17f, 17f, 30f, 0x406086)

            // Sleek curved Observation Spire Tower (matching logo skyline!)
            mb.addCylinderY(98f, 0f, 42f, -6f, 3.2f, 1.0f, 18, 0xC8D6E6, 0f, 0.65f, 0.04f)
            mb.addEllipsoid(98f, 34.8f, -6f, 6.0f, 2.8f, 6.0f, 0xDCE6F2, 10, 18, 0f, 0.85f, 0.08f)
            mb.addCylinderY(98f, 34.0f, 35.6f, -6f, 6.1f, 6.1f, 18, 0x48C9FF, 0f, 0.92f, 0.90f)
            mb.addCylinderY(98f, 42f, 56f, -6f, 0.35f, 0.06f, 8, 0xE52421, 0f, 0.6f, 0.45f)
            return mb.buildCpu()
        }

        private fun addDetailedTower(mb: MeshBuilder, cx: Float, cz: Float, w: Float, d: Float, h: Float, tintHex: Int) {
            mb.addBox(cx, h * 0.5f, cz, w, h, d, tintHex, 0f, 0.72f, 0.03f)
            // Architectural setback crown & penthouse
            mb.addBox(cx, h + 0.9f, cz, w * 0.82f, 1.8f, d * 0.82f, 0x263140, 0f, 0.65f, 0.04f)
            mb.addBox(cx, h + 2.8f, cz, w * 0.46f, 2.2f, d * 0.46f, 0x334155, 0f, 0.5f, 0.02f)
            mb.addCylinderY(cx, h + 3.8f, h + 8.5f, cz, 0.16f, 0.06f, 6, 0x94A3B8, 0f, 0.7f, 0.05f)
        }

        private fun buildIndiaGateAndTemple(): CpuMeshData {
            val mb = MeshBuilder(8192)
            // Monumental sandstone plaza
            mb.addCylinderY(0f, 0.02f, 0.11f, -20f, 17.5f, 17.5f, 28, 0xD2BC95, 0f, 0.08f, 0f, true, false)

            // India Gate textured sandstone masonry arch
            val gx = 0f; val gz = -20f
            val sandLight = 0xE0A86B; val sandDark = 0xB87E45; val sandGold = 0xF0C782
            mb.addBox(gx - 6.2f, 7.5f, gz, 4.6f, 15f, 5.8f, sandLight, 0f, 0.12f, 0.02f)
            mb.addBox(gx + 6.2f, 7.5f, gz, 4.6f, 15f, 5.8f, sandLight, 0f, 0.12f, 0.02f)
            mb.addBox(gx - 6.2f, 1.2f, gz, 5.8f, 2.4f, 7.0f, sandDark, 0f, 0.10f, 0f)
            mb.addBox(gx + 6.2f, 1.2f, gz, 5.8f, 2.4f, 7.0f, sandDark, 0f, 0.10f, 0f)
            mb.addBox(gx, 16.5f, gz, 17.8f, 3.6f, 6.2f, sandLight, 0f, 0.12f, 0.03f)
            mb.addBox(gx, 18.9f, gz, 19.2f, 1.2f, 7.2f, sandDark, 0f, 0.12f, 0f)
            mb.addBox(gx, 20.4f, gz, 16.2f, 1.8f, 5.6f, sandGold, 0f, 0.16f, 0.05f)
            mb.addBox(gx, 22.0f, gz, 11.4f, 1.4f, 4.2f, sandDark, 0f, 0.12f, 0f)
            // Curved inner arch haunches
            mb.addEllipsoid(gx - 3.6f, 14.3f, gz, 1.4f, 1.4f, 2.9f, sandDark, 6, 10, 0f, 0.12f, 0f)
            mb.addEllipsoid(gx + 3.6f, 14.3f, gz, 1.4f, 1.4f, 2.9f, sandDark, 6, 10, 0f, 0.12f, 0f)

            // Village Temple with curved shikhar dome
            mb.addBox(-141f, 3.2f, -47f, 12f, 6.4f, 12f, 0xF5D99D, 0f, 0.12f, 0.06f)
            mb.addEllipsoid(-141f, 9.6f, -47f, 4.6f, 4.4f, 4.6f, 0xEE9634, 10, 14, 0f, 0.22f, 0.08f)
            mb.addCylinderY(-141f, 13.6f, 16.2f, -47f, 1.1f, 0.15f, 10, 0xF5B700, 0f, 0.85f, 0.25f)

            // Jungle stone shrine
            val jy = WorldData.getTerrainHeight(-110f, 116f)
            mb.addBox(-110f, jy + 2.4f, 116f, 6.5f, 4.8f, 6.5f, 0xC6A97B, 0f, 0.12f, 0.05f)
            mb.addEllipsoid(-110f, jy + 6.4f, 116f, 3.0f, 2.6f, 3.0f, 0xDA7D2E, 8, 12, 0f, 0.2f, 0.12f)
            return mb.buildCpu()
        }

        private fun buildVillageAndShops(): CpuMeshData {
            val mb = MeshBuilder(8192)
            addVillageHouse(mb, -100f, 28f, 11f, 10f, 5.2f, 0xE67E51, 0x8E3B25)
            addVillageHouse(mb, -129f, -26f, 12f, 11f, 5.6f, 0xF0C04E, 0x9F472A)
            addVillageHouse(mb, -148f, 19f, 11f, 12f, 5.0f, 0x3DA6A6, 0x7A422B)
            addVillageHouse(mb, -101f, -36f, 12f, 10f, 5.2f, 0xF28482, 0x6F3C26)
            addVillageHouse(mb, -156f, -8f, 10f, 10f, 5.0f, 0xE9DFCC, 0xA8442C)

            // Colorful market stalls with rounded striped awnings
            addMarketStall(mb, -118f, 14f, 0xE52421)
            addMarketStall(mb, -112f, 14f, 0x138808)
            addMarketStall(mb, 16f, 12f, 0xFF7A00)
            addMarketStall(mb, 21f, 12f, 0x0E76D8)

            // City Garage building
            mb.addBox(38f, 4.2f, 58f, 16f, 8.4f, 4.0f, 0x263242, 0f, 0.35f, 0.04f)
            mb.addBox(38f, 8.6f, 54f, 16.8f, 1.2f, 12f, 0xF5B700, 0f, 0.45f, 0.2f)
            mb.addBox(38f, 7.2f, 48.2f, 15.8f, 1.1f, 0.5f, 0xE52421, 0f, 0.35f, 0.45f)
            mb.addBox(30.4f, 4.0f, 48.8f, 0.8f, 8.0f, 0.8f, 0xDCE3ED, 0f, 0.35f, 0f)
            mb.addBox(45.6f, 4.0f, 48.8f, 0.8f, 8.0f, 0.8f, 0xDCE3ED, 0f, 0.35f, 0f)

            // Village Workshop
            mb.addBox(-128f, 3.0f, 38f, 11f, 6f, 6f, 0x1E6A8A, 0f, 0.25f, 0.05f)
            mb.addBox(-128f, 6.2f, 36.5f, 12f, 0.8f, 9f, 0xF5B700, 0f, 0.35f, 0.15f)

            // Smooth organic village cows
            addSmoothCow(mb, -88f, -20f, 0.4f)
            addSmoothCow(mb, -92f, 44f, 2.1f)
            addSmoothCow(mb, -124f, -6f, -0.8f)

            // Green highway directional signs
            addHighwaySign(mb, 11f, -9f, 0f)
            addHighwaySign(mb, -15f, 10f, 0f)
            addHighwaySign(mb, -64f, 66f, 0f)
            addHighwaySign(mb, 64f, -66f, 0.7f)
            return mb.buildCpu()
        }

        private fun buildBridgesFlyoverAndFuel(): CpuMeshData {
            val mb = MeshBuilder(8192)
            // Bridge parapets, piers & golden arches
            for (bz in listOf(0f, 75f)) {
                val segs = 14
                val xStart = WorldData.RIVER_CENTER_X - 16f
                val step = 32f / segs
                for (i in 0 until segs) {
                    val ax0 = xStart + i * step; val ax1 = ax0 + step
                    val ay = (WorldData.getBridgeDeckHeight(ax0) + WorldData.getBridgeDeckHeight(ax1)) * 0.5f
                    mb.addBox((ax0 + ax1) * 0.5f, ay + 0.72f, bz - 6.7f, step + 0.1f, 1.3f, 0.55f, 0xCBD3DF, 0f, 0.16f, 0f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay + 0.72f, bz + 6.7f, step + 0.1f, 1.3f, 0.55f, 0xCBD3DF, 0f, 0.16f, 0f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay - 0.55f, bz - 6.6f, step + 0.1f, 0.85f, 0.6f, 0xF5B700, 0f, 0.35f, 0.05f)
                    mb.addBox((ax0 + ax1) * 0.5f, ay - 0.55f, bz + 6.6f, step + 0.1f, 0.85f, 0.6f, 0xF5B700, 0f, 0.35f, 0.05f)
                }
                mb.addCylinderY(WorldData.RIVER_CENTER_X - 7f, -2.5f, 3.2f, bz - 5.5f, 1.1f, 0.95f, 12, 0x9DA6B3, 0f, 0.12f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X - 7f, -2.5f, 3.2f, bz + 5.5f, 1.1f, 0.95f, 12, 0x9DA6B3, 0f, 0.12f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X + 7f, -2.5f, 3.2f, bz - 5.5f, 1.1f, 0.95f, 12, 0x9DA6B3, 0f, 0.12f, 0f)
                mb.addCylinderY(WorldData.RIVER_CENTER_X + 7f, -2.5f, 3.2f, bz + 5.5f, 1.1f, 0.95f, 12, 0x9DA6B3, 0f, 0.12f, 0f)
            }

            // Elevated Highway Flyover side walls & cylindrical concrete piers!
            mb.addBox(38f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xD2DAE4, 0f, 0.16f, 0f)
            mb.addBox(33.5f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xD2DAE4, 0f, 0.16f, 0f)
            mb.addBox(42.5f, 8.8f, 0f, 0.5f, 1.1f, 78f, 0xD2DAE4, 0f, 0.16f, 0f)
            for (pz in listOf(-28f, -12f, 12f, 28f)) {
                mb.addCylinderY(38f, 0f, 8.1f, pz, 1.35f, 1.15f, 14, 0xA8B1BE, 0f, 0.12f, 0f)
                mb.addBox(38f, 7.6f, pz, 8.8f, 0.9f, 2.2f, 0x939DAC, 0f, 0.12f, 0f)
            }

            // Fuel stations (City + Village)
            addFuelStation(mb, 48f, -15f)
            addFuelStation(mb, -102f, -12f)

            // Traffic signal poles & housings
            for (sig in WorldData.SIGNALS) {
                mb.addCylinderY(sig.x + 7.2f, 0f, 6.8f, sig.z + 7.2f, 0.18f, 0.14f, 8, 0x454E5A, 0f, 0.5f, 0f)
                mb.addBox(sig.x + 4.0f, 6.2f, sig.z + 7.2f, 6.4f, 0.35f, 0.35f, 0x454E5A, 0f, 0.5f, 0f)
                mb.addBox(sig.x + 1.2f, 6.0f, sig.z + 7.2f, 0.8f, 2.0f, 0.45f, 0x161B22, 0f, 0.3f, 0f)
            }

            // Stunt ramps
            for (ramp in WorldData.RAMPS) {
                val c = cos(ramp.yawRad); val s = sin(ramp.yawRad)
                fun px(lx: Float, lz: Float) = ramp.x + lx * c + lz * s
                fun pz(lx: Float, lz: Float) = ramp.z - lx * s + lz * c
                val hw = ramp.halfW; val hl = ramp.length * 0.5f; val rh = ramp.height
                mb.addQuad(px(-hw, -hl), 0.08f, pz(-hw, -hl), px(hw, -hl), 0.08f, pz(hw, -hl), px(hw, hl), rh, pz(hw, hl), px(-hw, hl), rh, pz(-hw, hl), 0xF5B700, 0f, 0.25f, 0.08f)
                mb.addTri(px(-hw, -hl), 0f, pz(-hw, -hl), px(-hw, hl), rh, pz(-hw, hl), px(-hw, hl), 0f, pz(-hw, hl), 0.16f, 0.19f, 0.22f)
                mb.addTri(px(hw, -hl), 0f, pz(hw, -hl), px(hw, hl), 0f, pz(hw, hl), px(hw, hl), rh, pz(hw, hl), 0.16f, 0.19f, 0.22f)
                mb.addQuad(px(-hw, hl), 0f, pz(-hw, hl), px(hw, hl), 0f, pz(hw, hl), px(hw, hl), rh, pz(hw, hl), px(-hw, hl), rh, pz(-hw, hl), 0xE52421, 0f, 0.2f, 0.05f)
            }
            return mb.buildCpu()
        }

        private fun addFuelStation(mb: MeshBuilder, cx: Float, cz: Float) {
            mb.addBox(cx, 0.05f, cz, 15f, 0.1f, 12f, 0x626C78, 0f, 0.16f, 0f)
            mb.addBox(cx, 5.4f, cz, 12f, 0.9f, 9f, 0xF4F7FB, 0f, 0.35f, 0.1f)
            mb.addBox(cx, 6.0f, cz, 12.2f, 0.45f, 9.2f, 0xFF7A00, 0f, 0.35f, 0.25f)
            mb.addBox(cx, 4.9f, cz, 12.2f, 0.35f, 9.2f, 0x138808, 0f, 0.35f, 0.2f)
            mb.addCylinderY(cx - 4.5f, 0f, 5.0f, cz - 3.0f, 0.32f, 0.32f, 10, 0xDCE3ED, 0f, 0.5f, 0f)
            mb.addCylinderY(cx + 4.5f, 0f, 5.0f, cz - 3.0f, 0.32f, 0.32f, 10, 0xDCE3ED, 0f, 0.5f, 0f)
            mb.addBox(cx - 2.2f, 1.0f, cz - 3.0f, 0.9f, 2.0f, 0.7f, 0xE52421, 0f, 0.4f, 0.15f)
            mb.addBox(cx + 2.2f, 1.0f, cz - 3.0f, 0.9f, 2.0f, 0.7f, 0x138808, 0f, 0.4f, 0.15f)
        }

        private fun addVillageHouse(mb: MeshBuilder, cx: Float, cz: Float, w: Float, d: Float, h: Float, wallHex: Int, roofHex: Int) {
            val y = WorldData.getTerrainHeight(cx, cz)
            mb.addBox(cx, y + h * 0.5f, cz, w, h, d, wallHex, 0f, 0.08f, 0.02f)
            mb.addBox(cx, y + h + 0.45f, cz, w + 1.5f, 0.85f, d + 1.5f, roofHex, 0f, 0.08f, 0f)
            mb.addBox(cx, y + h + 1.25f, cz, w * 0.72f, 0.95f, d * 0.72f, roofHex, 0f, 0.08f, 0f)
            mb.addBox(cx, y + 1.6f, cz + d * 0.5f + 0.06f, 1.8f, 3.0f, 0.15f, 0x5A3620, 0f, 0.1f, 0f)
            mb.addBox(cx - 2.6f, y + 2.8f, cz + d * 0.5f + 0.08f, 1.4f, 1.2f, 0.14f, 0xFFD97D, 0f, 0.4f, 0.48f)
            mb.addBox(cx + 2.6f, y + 2.8f, cz + d * 0.5f + 0.08f, 1.4f, 1.2f, 0.14f, 0xFFD97D, 0f, 0.4f, 0.48f)
        }

        private fun addMarketStall(mb: MeshBuilder, x: Float, z: Float, awningHex: Int) {
            val y = WorldData.getTerrainHeight(x, z)
            mb.addBox(x, y + 1.15f, z, 3.6f, 0.85f, 1.8f, 0x8F5E38, 0f, 0.08f, 0f)
            mb.addCylinderY(x - 1.6f, y, y + 3.4f, z - 0.7f, 0.08f, 0.08f, 6, 0x5A3B22)
            mb.addCylinderY(x + 1.6f, y, y + 3.4f, z - 0.7f, 0.08f, 0.08f, 6, 0x5A3B22)
            mb.addEllipsoid(x, y + 3.35f, z, 2.2f, 0.35f, 1.45f, awningHex, 6, 10, 0f, 0.15f, 0.04f)
        }

        private fun addHighwaySign(mb: MeshBuilder, x: Float, z: Float, yaw: Float) {
            mb.addCylinderY(x, 0f, 5.2f, z, 0.16f, 0.14f, 8, 0xBAC5D4, 0f, 0.5f, 0f)
            mb.addRotatedBoxY(x, 4.4f, z, 3.6f, 2.2f, 0.22f, yaw, 0x127A3A, 0f, 0.28f, 0.12f)
            mb.addRotatedBoxY(x, 4.9f, z + 0.14f, 2.6f, 0.22f, 0.08f, yaw, 0xFFFFFF, 0f, 0.1f, 0.2f)
            mb.addRotatedBoxY(x, 4.35f, z + 0.14f, 2.2f, 0.22f, 0.08f, yaw, 0xFFFFFF, 0f, 0.1f, 0.2f)
            mb.addRotatedBoxY(x, 3.8f, z + 0.14f, 2.8f, 0.22f, 0.08f, yaw, 0xF5B700, 0f, 0.1f, 0.2f)
        }

        private fun addSmoothCow(mb: MeshBuilder, x: Float, z: Float, yaw: Float) {
            val y = WorldData.getTerrainHeight(x, z)
            val c = cos(yaw); val s = sin(yaw)
            mb.addEllipsoid(x, y + 1.05f, z, 0.42f, 0.42f, 0.85f, 0xEDE5D8, 8, 10, 0f, 0.12f, 0f)
            mb.addEllipsoid(x + s * 0.92f, y + 1.32f, z + c * 0.92f, 0.22f, 0.22f, 0.30f, 0xDFD5C5, 7, 10, 0f, 0.12f, 0f)
            for (lx in listOf(-0.22f, 0.22f)) {
                for (lz in listOf(-0.5f, 0.5f)) {
                    val wx = x + lx * c + lz * s; val wz = z - lx * s + lz * c
                    mb.addTube(wx, y + 0.82f, wz, 0.08f, wx, y + 0.04f, wz, 0.055f, 0xD2C6B5, 6, 0f, 0.1f, 0f)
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

            // Lush branching jungle trees & curved coconut palms
            val jungleCount = if (lowQuality) 28 else 54
            for (i in 0 until jungleCount) {
                val tx = -175f + rand() * 108f; val tz = 82f + rand() * 98f
                if (WorldData.isOnRoad(tx, tz) || WorldData.isInDeepWater(tx, tz)) continue
                val ty = WorldData.getTerrainHeight(tx, tz)
                if (rand() < 0.32f) mb.addPalmTree(tx, ty, tz, 9.5f + rand() * 4.5f)
                else mb.addTree(tx, ty, tz, 8f + rand() * 5f, if (i % 3 == 0) 0x287E2E else if (i % 3 == 1) 0x359638 else 0x1F6A26)
            }

            // Village palms & banyans
            val villageSpots = listOf(Pair(-88f, -12f), Pair(-114f, 44f), Pair(-135f, 52f), Pair(-164f, 34f), Pair(-122f, -58f), Pair(-82f, 28f), Pair(-158f, -42f))
            for ((idx, p) in villageSpots.withIndex()) {
                val ty = WorldData.getTerrainHeight(p.first, p.second)
                if (idx % 2 == 0) mb.addPalmTree(p.first, ty, p.second, 11.5f) else mb.addTree(p.first, ty, p.second, 9.5f, 0x348E34)
            }

            // City boulevard avenue trees
            for (z in listOf(-60f, -34f, 18f, 44f, 64f)) {
                if (!WorldData.isOnRoad(-12f, z)) mb.addTree(-12f, 0f, z, 8.2f, 0x32963A)
                if (!WorldData.isOnRoad(84f, z)) mb.addPalmTree(84f, 0f, z, 11f)
            }

            // Mountain forest trees & mossy boulders
            val mtnCount = if (lowQuality) 20 else 42
            for (i in 0 until mtnCount) {
                val tx = 20f + rand() * 140f; val tz = -175f + rand() * 88f
                val ty = WorldData.getTerrainHeight(tx, tz)
                if (ty < 1.5f || ty > 22f || WorldData.isOnRoad(tx, tz)) continue
                mb.addTree(tx, ty, tz, 6.8f + rand() * 4.5f, if (i % 2 == 0) 0x257439 else 0x388B40)
            }
            // Organic boulders along riverbanks & jungle
            for (i in 0 until 18) {
                val rx = WorldData.RIVER_CENTER_X + (if (i % 2 == 0) -15f else 15f) + (rand() - 0.5f) * 6f
                val rz = -140f + i * 16f
                if (abs(rz) < 12f || abs(rz - 75f) < 12f) continue
                mb.addEllipsoid(rx, WorldData.getTerrainHeight(rx, rz) + 0.35f, rz, 1.4f + rand(), 0.8f + rand() * 0.6f, 1.2f + rand(), 0x7A7E82, 5, 7, 0f, 0.1f, 0f)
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
                mb.addQuad(cx0 - 16f, wl, z0, cx0 + 16f, wl, z0, cx1 + 16f, wl, z1, cx1 - 16f, wl, z1, 0x1E9CD6, 0f, 0.94f, 0.16f)
            }
            // Mountain waterfall + splash mist
            mb.addQuad(46f, 0f, -158f, 58f, 0f, -158f, 58f, 24f, -172f, 46f, 24f, -172f, 0x62CCF7, 0f, 0.9f, 0.62f)
            mb.addEllipsoid(52f, 0.4f, -156f, 8.2f, 1.2f, 4.5f, 0xDDF6FF, 6, 12, 0f, 0.6f, 0.72f)
            return mb.buildCpu()
        }

        private fun buildStreetLightsAndSignals(): CpuMeshData {
            val mb = MeshBuilder(4096)
            // Indian Tricolor Flag on tall gleaming pole beside India Gate!
            val gx = 0f; val gz = -20f
            mb.addCylinderY(gx - 12.5f, 0f, 22f, gz + 3.5f, 0.22f, 0.12f, 8, 0xDCE3ED, 0f, 0.75f, 0f)
            mb.addBox(gx - 9.8f, 20.6f, gz + 3.5f, 5.2f, 1.05f, 0.16f, 0xFF7A00, 0f, 0.15f, 0.16f)
            mb.addBox(gx - 9.8f, 19.55f, gz + 3.5f, 5.2f, 1.05f, 0.16f, 0xFFFFFF, 0f, 0.15f, 0.16f)
            mb.addBox(gx - 9.8f, 18.5f, gz + 3.5f, 5.2f, 1.05f, 0.16f, 0x138808, 0f, 0.15f, 0.16f)
            mb.addBox(gx - 9.8f, 19.55f, gz + 3.5f, 0.55f, 0.55f, 0.22f, 0x0B4F9E, 0f, 0.2f, 0.2f)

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
                mb.addEllipsoid(bx, by + 4.5f, -6.7f, 0.34f, 0.18f, 0.34f, 0xFFE69A, 5, 8, 0f, 0.6f, 1.3f)
                mb.addCylinderY(bx, by, by + 4.4f, 6.7f, 0.12f, 0.08f, 6, 0x454E5A)
                mb.addEllipsoid(bx, by + 4.5f, 6.7f, 0.34f, 0.18f, 0.34f, 0xFFE69A, 5, 8, 0f, 0.6f, 1.3f)
            }
            return mb.buildCpu()
        }

        private fun addLampPost(mb: MeshBuilder, x: Float, z: Float) {
            mb.addCylinderY(x, 0f, 5.6f, z, 0.14f, 0.09f, 6, 0x3D4654, 0f, 0.5f, 0f)
            mb.addEllipsoid(x, 5.75f, z, 0.38f, 0.18f, 0.38f, 0xFFE69A, 5, 8, 0f, 0.6f, 1.3f)
        }

        private fun buildSmoothAirplane(): CpuMeshData {
            val mb = MeshBuilder(1536)
            mb.addEllipsoid(0f, 0f, 0f, 0.85f, 0.85f, 5.2f, 0xF4F7FC, 8, 12, 0f, 0.85f, 0.12f)
            mb.addEllipsoid(0f, 0.05f, -0.2f, 6.2f, 0.16f, 1.2f, 0xDCE6F2, 5, 10, 0f, 0.7f, 0.06f)
            mb.addEllipsoid(0f, 0.18f, -4.4f, 2.2f, 0.12f, 0.65f, 0x0E76D8, 5, 8, 0f, 0.7f, 0.1f)
            mb.addEllipsoid(0f, 1.3f, -4.4f, 0.15f, 1.25f, 0.85f, 0x0E76D8, 5, 8, 0f, 0.7f, 0.12f)
            return mb.buildCpu()
        }

        private fun buildSmoothHelicopter(): CpuMeshData {
            val mb = MeshBuilder(1536)
            mb.addEllipsoid(0f, 0f, 0.4f, 0.95f, 0.82f, 1.95f, 0xEEF3F8, 8, 12, 0f, 0.8f, 0.14f)
            mb.addEllipsoid(0f, 0.22f, 1.82f, 0.76f, 0.48f, 0.68f, 0x0E76D8, 6, 10, 0f, 0.92f, 0.3f)
            mb.addTube(0f, 0.25f, -1.2f, 0.28f, 0f, 0.35f, -4.9f, 0.14f, 0x1E2E4A, 8, 0f, 0.6f, 0f)
            mb.addEllipsoid(0f, 0.95f, -5.0f, 0.12f, 0.68f, 0.38f, 0xE52421, 5, 8, 0f, 0.5f, 0.2f)
            mb.addBox(0f, 1.05f, 0.2f, 7.6f, 0.08f, 0.28f, 0x1F242B, 0f, 0.6f, 0f)
            mb.addBox(0f, 1.05f, 0.2f, 0.28f, 0.08f, 7.6f, 0x1F242B, 0f, 0.6f, 0f)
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
