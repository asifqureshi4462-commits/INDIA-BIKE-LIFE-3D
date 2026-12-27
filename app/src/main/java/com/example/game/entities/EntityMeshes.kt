package com.example.game.entities

import com.example.data.VehicleStyle
import com.example.game.gl.CpuMeshData
import com.example.game.gl.GpuMesh
import com.example.game.gl.LoftSection
import com.example.game.gl.MeshBuilder

data class CpuVehicleMeshSet(
    val body: CpuMeshData,
    val wheel: CpuMeshData,
    val wheelPositions: List<Triple<Float, Float, Float>>,
    val frontWheelSteerIndices: Set<Int>,
    val rearWheel: CpuMeshData? = null
) {
    fun upload(): VehicleMeshSet = VehicleMeshSet(
        body = body.upload(),
        wheel = wheel.upload(),
        wheelPositions = wheelPositions,
        frontWheelSteerIndices = frontWheelSteerIndices,
        rearWheel = rearWheel?.upload()
    )
}

class CpuEntityMeshes(
    val vehicles: Map<VehicleStyle, CpuVehicleMeshSet>,
    val riderOnBike: CpuMeshData,
    val playerTorsoHead: CpuMeshData,
    val playerArm: CpuMeshData,
    val playerLeg: CpuMeshData,
    val pedTorsoHead: CpuMeshData,
    val pedArm: CpuMeshData,
    val pedLeg: CpuMeshData
) {
    fun upload(): EntityMeshes = EntityMeshes(
        vehicles = vehicles.mapValues { it.value.upload() },
        riderOnBike = riderOnBike.upload(),
        playerTorsoHead = playerTorsoHead.upload(),
        playerArm = playerArm.upload(),
        playerLeg = playerLeg.upload(),
        pedTorsoHead = pedTorsoHead.upload(),
        pedArm = pedArm.upload(),
        pedLeg = pedLeg.upload()
    )
}

data class VehicleMeshSet(
    val body: GpuMesh,
    val wheel: GpuMesh,
    val wheelPositions: List<Triple<Float, Float, Float>>,
    val frontWheelSteerIndices: Set<Int>,
    val rearWheel: GpuMesh? = null
)

class EntityMeshes(
    val vehicles: Map<VehicleStyle, VehicleMeshSet>,
    val riderOnBike: GpuMesh,
    val playerTorsoHead: GpuMesh,
    val playerArm: GpuMesh,
    val playerLeg: GpuMesh,
    val pedTorsoHead: GpuMesh,
    val pedArm: GpuMesh,
    val pedLeg: GpuMesh
) {
    fun delete() {
        vehicles.values.forEach {
            it.body.delete()
            it.wheel.delete()
            it.rearWheel?.delete()
        }
        riderOnBike.delete()
        playerTorsoHead.delete()
        playerArm.delete()
        playerLeg.delete()
        pedTorsoHead.delete()
        pedArm.delete()
        pedLeg.delete()
    }

    companion object {
        fun buildAll(): EntityMeshes = buildCpu().upload()

        fun buildCpu(): CpuEntityMeshes {
            val map = mapOf(
                VehicleStyle.SPORTS_BIKE to buildSportsBike(),
                VehicleStyle.STREET_BIKE to buildStreetBike(),
                VehicleStyle.CRUISER_BIKE to buildCruiserBike(),
                VehicleStyle.DIRT_BIKE to buildDirtBike(),
                VehicleStyle.SCOOTER to buildScooter(),
                VehicleStyle.SUPERBIKE to buildSuperbike(),
                VehicleStyle.SEDAN_CAR to buildSedan(),
                VehicleStyle.SUV to buildSuv(),
                VehicleStyle.JEEP to buildJeep(),
                VehicleStyle.BUS to buildBus(),
                VehicleStyle.TRUCK to buildTruck(),
                VehicleStyle.AUTO_RICKSHAW to buildAutoRickshaw(),
            )
            return CpuEntityMeshes(
                vehicles = map,
                riderOnBike = buildSeatedRider(),
                playerTorsoHead = buildSmoothHumanTorsoHead(shirtHex = 0x171B22, paintableShirt = false, withGlasses = true, withHood = true),
                playerArm = buildSmoothArm(0x171B22, 0xCC9568, paintable = false),
                playerLeg = buildSmoothLeg(0x264166, 0xDDE3EA, 0x1B2028),
                pedTorsoHead = buildSmoothHumanTorsoHead(shirtHex = 0xD87628, paintableShirt = true, withGlasses = false, withHood = false),
                pedArm = buildSmoothArm(0xD87628, 0xC48B5D, paintable = true),
                pedLeg = buildSmoothLeg(0x2E3744, 0x48382C, 0x20242A),
            )
        }

        // Helper for realistic seated driver inside open-top vehicles (Jeep & Auto-Rickshaw)
        private fun MeshBuilder.addOpenDriver(x: Float, yBase: Float, z: Float, shirtHex: Int, withGlasses: Boolean) {
            // Torso & shoulders
            addTube(x, yBase + 0.08f, z - 0.06f, 0.17f, x, yBase + 0.56f, z, 0.19f, shirtHex, 10, 0f, 0.14f, 0f)
            // Head + hair + sunglasses
            addTube(x, yBase + 0.58f, z, 0.065f, x, yBase + 0.68f, z + 0.01f, 0.058f, 0xC99062, 8, 0f, 0.14f, 0f)
            addEllipsoid(x, yBase + 0.78f, z + 0.02f, 0.11f, 0.135f, 0.12f, 0xC99062, 7, 10, 0f, 0.14f, 0f)
            addEllipsoid(x, yBase + 0.86f, z, 0.115f, 0.08f, 0.125f, 0x171412, 6, 10, 0f, 0.2f, 0f)
            if (withGlasses) {
                addEllipsoid(x, yBase + 0.78f, z + 0.125f, 0.085f, 0.024f, 0.022f, 0x0E121A, 4, 8, 0f, 0.92f, 0.04f)
            }
            // Arms reaching forward to steering wheel / handlebar
            addTube(x - 0.20f, yBase + 0.50f, z + 0.02f, 0.055f, x - 0.18f, yBase + 0.42f, z + 0.38f, 0.044f, shirtHex, 7, 0f, 0.14f, 0f)
            addTube(x + 0.20f, yBase + 0.50f, z + 0.02f, 0.055f, x + 0.18f, yBase + 0.42f, z + 0.38f, 0.044f, shirtHex, 7, 0f, 0.14f, 0f)
        }

        // Helper for crisp Indian number plate
        private fun MeshBuilder.addPlate(cx: Float, cy: Float, cz: Float, w: Float, h: Float, commercialYellow: Boolean = false) {
            addBox(cx, cy, cz, w + 0.03f, h + 0.03f, 0.02f, 0x181C22, 0f, 0.25f, 0f)
            val faceZ = if (cz < 0f) cz - 0.012f else cz + 0.012f
            addBox(cx, cy, faceZ, w, h, 0.01f, if (commercialYellow) 0xF2BE22 else 0xF0F3F6, 0f, 0.25f, 0.05f)
        }

        // === 6 MOTORCYCLES ===
        private fun buildSportsBike(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.98f, 0.98f, 0.08f, 0.05f, 0.85f, 0.9f),
                    LoftSection(-0.68f, 0.93f, 0.19f, 0.13f, 0.78f, 0.7f),
                    LoftSection(-0.34f, 0.82f, 0.17f, 0.16f, 0.7f, 0.9f),
                    LoftSection(0.14f, 0.82f, 0.27f, 0.28f, 0.82f, 0.65f),
                    LoftSection(0.46f, 0.85f, 0.29f, 0.28f, 0.82f, 0.75f),
                    LoftSection(0.76f, 0.90f, 0.25f, 0.20f, 0.88f, 0.75f),
                    LoftSection(0.95f, 0.89f, 0.12f, 0.09f, 0.92f, 0.9f)
                ),
                hex = 0xE52421, ringSegs = 14, paintable = 1f, spec = 0.80f, emissive = 0.02f
            )
            mb.addEllipsoid(0f, 1.00f, 0.18f, 0.24f, 0.18f, 0.36f, 0xE52421, 8, 12, 1f, 0.82f, 0.02f)
            // Metallic fuel filler cap
            mb.addCylinderY(0f, 1.15f, 1.185f, 0.24f, 0.06f, 0.06f, 10, 0xC8D2DE, 0f, 0.92f, 0f)
            // Dark belly pan & exposed engine block
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.42f, 0.44f, 0.16f, 0.12f, 0.55f),
                    LoftSection(0.06f, 0.48f, 0.21f, 0.18f, 0.52f),
                    LoftSection(0.44f, 0.50f, 0.18f, 0.15f, 0.55f)
                ),
                hex = 0x1A1F28, ringSegs = 10, paintable = 0f, spec = 0.38f, emissive = 0f
            )
            // Smoked curved bubble windscreen
            mb.addEllipsoid(0f, 1.11f, 0.62f, 0.19f, 0.13f, 0.25f, 0x101E30, 7, 10, 0f, 0.92f, 0.05f)
            // Twin slanted LED headlights
            mb.addEllipsoid(-0.14f, 0.91f, 0.88f, 0.08f, 0.04f, 0.05f, 0x9EE7FF, 5, 8, 0f, 0.9f, 1.35f)
            mb.addEllipsoid(0.14f, 0.91f, 0.88f, 0.08f, 0.04f, 0.05f, 0x9EE7FF, 5, 8, 0f, 0.9f, 1.35f)
            // Taillight blade & rear license plate holder
            mb.addEllipsoid(0f, 0.97f, -0.96f, 0.11f, 0.03f, 0.04f, 0xFF2828, 4, 8, 0f, 0.7f, 1.2f)
            mb.addTube(0f, 0.90f, -0.90f, 0.02f, 0f, 0.74f, -1.04f, 0.02f, 0x1E232B, 5, 0f, 0.3f, 0f)
            mb.addPlate(0f, 0.72f, -1.05f, 0.20f, 0.11f)
            // Sculpted matte leather rider saddle
            mb.addEllipsoid(0f, 0.85f, -0.32f, 0.18f, 0.07f, 0.28f, 0x16191F, 6, 10, 0f, 0.14f, 0f)
            // Angled gold USD telescopic front forks & steering triple clamp
            mb.addTube(-0.14f, 0.36f, 0.72f, 0.035f, -0.14f, 1.00f, 0.48f, 0.040f, 0xE8AD08, 8, 0f, 0.9f, 0.04f)
            mb.addTube(0.14f, 0.36f, 0.72f, 0.035f, 0.14f, 1.00f, 0.48f, 0.040f, 0xE8AD08, 8, 0f, 0.9f, 0.04f)
            mb.addEllipsoid(0f, 0.68f, 0.73f, 0.12f, 0.05f, 0.24f, 0xE52421, 6, 10, 1f, 0.80f, 0.02f)
            // Swept clip-on handlebars + mirrors
            mb.addTube(-0.36f, 1.02f, 0.40f, 0.024f, 0.36f, 1.02f, 0.40f, 0.024f, 0x222831, 6, 0f, 0.55f, 0f)
            mb.addTube(-0.22f, 1.12f, 0.62f, 0.015f, -0.36f, 1.24f, 0.64f, 0.015f, 0x1A1E24, 5, 0f, 0.5f, 0f)
            mb.addEllipsoid(-0.39f, 1.25f, 0.64f, 0.06f, 0.04f, 0.025f, 0x1D222B, 5, 8, 0f, 0.8f, 0f)
            mb.addTube(0.22f, 1.12f, 0.62f, 0.015f, 0.36f, 1.24f, 0.64f, 0.015f, 0x1A1E24, 5, 0f, 0.5f, 0f)
            mb.addEllipsoid(0.39f, 1.25f, 0.64f, 0.06f, 0.04f, 0.025f, 0x1D222B, 5, 8, 0f, 0.8f, 0f)
            // Rear swingarm & titanium exhaust muffler
            mb.addTube(-0.14f, 0.42f, -0.15f, 0.04f, -0.14f, 0.35f, -0.72f, 0.032f, 0x353C46, 6, 0f, 0.65f, 0f)
            mb.addTube(0.14f, 0.42f, -0.15f, 0.04f, 0.14f, 0.35f, -0.72f, 0.032f, 0x353C46, 6, 0f, 0.65f, 0f)
            mb.addTube(0.22f, 0.38f, -0.16f, 0.04f, 0.25f, 0.56f, -0.82f, 0.068f, 0xC8D2DE, 10, 0f, 0.92f, 0.02f)

            val frontWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.35f, 0.15f, 20, 0x15181E, 0xE8AD08) }.buildCpu()
            val rearWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.35f, 0.22f, 20, 0x15181E, 0xE8AD08) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), frontWheel, listOf(Triple(0f, 0.35f, 0.72f), Triple(0f, 0.35f, -0.72f)), setOf(0), rearWheel)
        }

        private fun buildStreetBike(): CpuVehicleMeshSet {
            val mb = MeshBuilder(6144)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.88f, 0.86f, 0.10f, 0.06f, 0.82f),
                    LoftSection(-0.46f, 0.78f, 0.18f, 0.12f, 0.76f),
                    LoftSection(0.16f, 0.92f, 0.24f, 0.20f, 0.88f, 0.75f),
                    LoftSection(0.46f, 0.84f, 0.19f, 0.18f, 0.78f)
                ),
                hex = 0x0E76D8, ringSegs = 12, paintable = 1f, spec = 0.78f, emissive = 0.02f
            )
            mb.addEllipsoid(0f, 0.52f, 0.08f, 0.18f, 0.20f, 0.32f, 0x1B222C, 6, 10, 0f, 0.42f, 0f)
            mb.addEllipsoid(0f, 0.83f, -0.34f, 0.19f, 0.08f, 0.34f, 0x16191F, 6, 10, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 0.88f, 0.68f, 0.16f, 0.15f, 0.13f, 0x0E76D8, 7, 10, 1f, 0.76f, 0.02f)
            mb.addEllipsoid(0f, 0.88f, 0.78f, 0.11f, 0.08f, 0.04f, 0xFFF4C8, 5, 8, 0f, 0.9f, 1.25f)
            mb.addEllipsoid(0f, 0.88f, -0.88f, 0.10f, 0.04f, 0.04f, 0xFF2828, 4, 8, 0f, 0.7f, 1.15f)
            mb.addPlate(0f, 0.68f, -0.94f, 0.20f, 0.11f)
            mb.addTube(-0.13f, 0.34f, 0.68f, 0.032f, -0.13f, 1.02f, 0.44f, 0.036f, 0xC8D2DE, 8, 0f, 0.88f, 0f)
            mb.addTube(0.13f, 0.34f, 0.68f, 0.032f, 0.13f, 1.02f, 0.44f, 0.036f, 0xC8D2DE, 8, 0f, 0.88f, 0f)
            mb.addTube(-0.39f, 1.07f, 0.42f, 0.025f, 0.39f, 1.07f, 0.42f, 0.025f, 0x262D38, 6, 0f, 0.55f, 0f)
            mb.addTube(0.20f, 0.36f, -0.14f, 0.04f, 0.22f, 0.50f, -0.78f, 0.06f, 0xBCC6D4, 8, 0f, 0.90f, 0f)
            mb.addEllipsoid(0f, 0.66f, 0.68f, 0.11f, 0.04f, 0.22f, 0x0E76D8, 5, 8, 1f, 0.74f, 0.02f)

            val frontWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.34f, 0.14f, 20, 0x15181E, 0xC8D2DE) }.buildCpu()
            val rearWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.34f, 0.19f, 20, 0x15181E, 0xC8D2DE) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), frontWheel, listOf(Triple(0f, 0.34f, 0.68f), Triple(0f, 0.34f, -0.68f)), setOf(0), rearWheel)
        }

        private fun buildCruiserBike(): CpuVehicleMeshSet {
            val mb = MeshBuilder(6144)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.98f, 0.72f, 0.14f, 0.09f, 0.85f),
                    LoftSection(-0.38f, 0.64f, 0.24f, 0.16f, 0.82f),
                    LoftSection(0.22f, 0.84f, 0.28f, 0.20f, 0.92f, 0.8f),
                    LoftSection(0.54f, 0.72f, 0.19f, 0.16f, 0.88f)
                ),
                hex = 0x22262C, ringSegs = 14, paintable = 1f, spec = 0.80f, emissive = 0.01f
            )
            mb.addEllipsoid(0f, 0.75f, -0.36f, 0.21f, 0.08f, 0.32f, 0x4A2E20, 6, 10, 0f, 0.16f, 0f)
            mb.addEllipsoid(0f, 0.88f, 0.72f, 0.14f, 0.14f, 0.12f, 0xDDE4EE, 8, 12, 0f, 0.94f, 0.02f)
            mb.addEllipsoid(0f, 0.88f, 0.82f, 0.11f, 0.11f, 0.04f, 0xFFEFA8, 6, 10, 0f, 0.9f, 1.25f)
            mb.addTube(-0.45f, 1.12f, 0.40f, 0.026f, 0.45f, 1.12f, 0.40f, 0.026f, 0xDDE4EE, 7, 0f, 0.94f, 0.02f)
            mb.addTube(-0.15f, 0.36f, 0.82f, 0.036f, -0.15f, 1.00f, 0.48f, 0.040f, 0xDDE4EE, 8, 0f, 0.94f, 0f)
            mb.addTube(0.15f, 0.36f, 0.82f, 0.036f, 0.15f, 1.00f, 0.48f, 0.040f, 0xDDE4EE, 8, 0f, 0.94f, 0f)
            mb.addTube(-0.24f, 0.36f, 0.0f, 0.04f, -0.26f, 0.40f, -0.98f, 0.058f, 0xDDE4EE, 9, 0f, 0.94f, 0.02f)
            mb.addTube(0.24f, 0.36f, 0.0f, 0.04f, 0.26f, 0.40f, -0.98f, 0.058f, 0xDDE4EE, 9, 0f, 0.94f, 0.02f)
            mb.addEllipsoid(0f, 0.72f, -0.96f, 0.10f, 0.06f, 0.04f, 0xFF2828, 5, 8, 0f, 0.75f, 1.15f)
            mb.addPlate(0f, 0.56f, -1.03f, 0.22f, 0.12f)

            val frontWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.35f, 0.16f, 20, 0x15181E, 0xDDE4EE) }.buildCpu()
            val rearWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.35f, 0.23f, 20, 0x15181E, 0xDDE4EE) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), frontWheel, listOf(Triple(0f, 0.35f, 0.82f), Triple(0f, 0.35f, -0.78f)), setOf(0), rearWheel)
        }

        private fun buildDirtBike(): CpuVehicleMeshSet {
            val mb = MeshBuilder(6144)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.92f, 0.95f, 0.10f, 0.05f, 0.82f),
                    LoftSection(-0.26f, 0.92f, 0.16f, 0.10f, 0.78f),
                    LoftSection(0.24f, 0.98f, 0.19f, 0.16f, 0.82f),
                    LoftSection(0.62f, 0.86f, 0.13f, 0.06f, 0.86f),
                    LoftSection(0.95f, 0.84f, 0.09f, 0.03f, 0.9f)
                ),
                hex = 0xFF7A00, ringSegs = 12, paintable = 1f, spec = 0.58f, emissive = 0.02f
            )
            mb.addEllipsoid(0f, 0.98f, -0.26f, 0.14f, 0.07f, 0.36f, 0x171B22, 5, 10, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 0.62f, 0.06f, 0.14f, 0.18f, 0.26f, 0x20262E, 6, 8, 0f, 0.35f, 0f)
            mb.addTube(-0.13f, 0.40f, 0.74f, 0.030f, -0.13f, 1.14f, 0.44f, 0.034f, 0xC8D2DE, 8, 0f, 0.86f, 0f)
            mb.addTube(0.13f, 0.40f, 0.74f, 0.030f, 0.13f, 1.14f, 0.44f, 0.034f, 0xC8D2DE, 8, 0f, 0.86f, 0f)
            mb.addTube(-0.42f, 1.18f, 0.42f, 0.025f, 0.42f, 1.18f, 0.42f, 0.025f, 0x1E232B, 6, 0f, 0.55f, 0f)
            mb.addEllipsoid(0f, 1.05f, 0.62f, 0.11f, 0.10f, 0.07f, 0xF0F3F6, 5, 8, 0f, 0.45f, 0.05f)
            mb.addEllipsoid(0f, 1.05f, 0.68f, 0.08f, 0.05f, 0.03f, 0xFFF4C4, 4, 8, 0f, 0.85f, 1.2f)
            mb.addTube(0.17f, 0.46f, -0.12f, 0.036f, 0.19f, 0.80f, -0.82f, 0.052f, 0xBCC6D4, 8, 0f, 0.82f, 0f)
            mb.addPlate(0f, 0.76f, -0.96f, 0.18f, 0.10f)

            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.39f, 0.15f, 20, 0x15181E, 0xBCC6D4) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, listOf(Triple(0f, 0.39f, 0.74f), Triple(0f, 0.39f, -0.74f)), setOf(0))
        }

        private fun buildScooter(): CpuVehicleMeshSet {
            val mb = MeshBuilder(6144)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.84f, 0.64f, 0.16f, 0.16f, 0.90f),
                    LoftSection(-0.44f, 0.62f, 0.28f, 0.22f, 0.90f, 0.85f),
                    LoftSection(-0.08f, 0.56f, 0.22f, 0.14f, 0.86f)
                ),
                hex = 0x19A8A8, ringSegs = 14, paintable = 1f, spec = 0.72f, emissive = 0.02f
            )
            mb.addLoftZ(
                listOf(
                    LoftSection(0.38f, 0.68f, 0.24f, 0.28f, 0.88f, 0.8f),
                    LoftSection(0.62f, 0.68f, 0.22f, 0.26f, 0.90f, 0.75f),
                    LoftSection(0.74f, 0.54f, 0.14f, 0.12f, 0.90f)
                ),
                hex = 0x19A8A8, ringSegs = 14, paintable = 1f, spec = 0.72f, emissive = 0.02f
            )
            mb.addEllipsoid(0f, 0.42f, 0.08f, 0.24f, 0.06f, 0.34f, 0x1E232B, 5, 10, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 0.84f, -0.44f, 0.22f, 0.08f, 0.34f, 0x4E3323, 6, 10, 0f, 0.16f, 0f)
            mb.addEllipsoid(0f, 1.07f, 0.48f, 0.24f, 0.09f, 0.12f, 0xFFF3D4, 6, 10, 0f, 0.65f, 0.03f)
            mb.addEllipsoid(0f, 1.07f, 0.59f, 0.11f, 0.06f, 0.03f, 0xFFF4C8, 5, 8, 0f, 0.9f, 1.2f)
            mb.addTube(-0.34f, 1.08f, 0.46f, 0.022f, 0.34f, 1.08f, 0.46f, 0.022f, 0x22272F, 6, 0f, 0.5f, 0f)
            mb.addTube(0f, 0.52f, 0.60f, 0.028f, 0f, 0.28f, 0.58f, 0.026f, 0x94A3B8, 6, 0f, 0.7f, 0f)
            mb.addEllipsoid(0f, 0.72f, -0.84f, 0.12f, 0.05f, 0.03f, 0xFF2828, 4, 8, 0f, 0.7f, 1.05f)
            mb.addPlate(0f, 0.52f, -0.86f, 0.20f, 0.10f)

            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.25f, 0.15f, 18, 0x15181E, 0xD2DAE4) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, listOf(Triple(0f, 0.25f, 0.58f), Triple(0f, 0.25f, -0.60f)), setOf(0))
        }

        private fun buildSuperbike(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.05f, 1.00f, 0.09f, 0.05f, 0.85f),
                    LoftSection(-0.68f, 0.94f, 0.22f, 0.14f, 0.82f),
                    LoftSection(-0.28f, 0.84f, 0.21f, 0.18f, 0.72f),
                    LoftSection(0.18f, 0.86f, 0.31f, 0.30f, 0.82f, 0.68f),
                    LoftSection(0.56f, 0.88f, 0.32f, 0.28f, 0.82f, 0.78f),
                    LoftSection(0.84f, 0.92f, 0.26f, 0.19f, 0.88f),
                    LoftSection(1.04f, 0.90f, 0.11f, 0.08f, 0.92f)
                ),
                hex = 0x181B22, ringSegs = 16, paintable = 1f, spec = 0.85f, emissive = 0.02f
            )
            mb.addEllipsoid(0f, 1.02f, 0.16f, 0.26f, 0.18f, 0.38f, 0x181B22, 8, 12, 1f, 0.85f, 0.02f)
            mb.addCylinderY(0f, 1.18f, 1.215f, 0.22f, 0.06f, 0.06f, 10, 0xD2DAE4, 0f, 0.94f, 0f)
            mb.addEllipsoid(-0.34f, 0.86f, 0.62f, 0.14f, 0.03f, 0.12f, 0xE52421, 5, 8, 0f, 0.8f, 0.08f)
            mb.addEllipsoid(0.34f, 0.86f, 0.62f, 0.14f, 0.03f, 0.12f, 0xE52421, 5, 8, 0f, 0.8f, 0.08f)
            mb.addEllipsoid(0f, 1.15f, 0.64f, 0.20f, 0.13f, 0.28f, 0x0C1A2B, 7, 10, 0f, 0.92f, 0.05f)
            mb.addEllipsoid(-0.16f, 0.93f, 0.96f, 0.08f, 0.04f, 0.05f, 0x5CE1FF, 5, 8, 0f, 0.9f, 1.45f)
            mb.addEllipsoid(0.16f, 0.93f, 0.96f, 0.08f, 0.04f, 0.05f, 0x5CE1FF, 5, 8, 0f, 0.9f, 1.45f)
            mb.addEllipsoid(0f, 0.99f, -1.03f, 0.13f, 0.04f, 0.04f, 0xFF2828, 4, 8, 0f, 0.75f, 1.3f)
            mb.addPlate(0f, 0.76f, -1.09f, 0.20f, 0.11f)
            mb.addTube(-0.15f, 0.37f, 0.76f, 0.038f, -0.15f, 1.02f, 0.48f, 0.042f, 0xE52421, 8, 0f, 0.88f, 0.04f)
            mb.addTube(0.15f, 0.37f, 0.76f, 0.038f, 0.15f, 1.02f, 0.48f, 0.042f, 0xE52421, 8, 0f, 0.88f, 0.04f)
            mb.addTube(-0.24f, 0.42f, -0.18f, 0.042f, -0.27f, 0.62f, -0.88f, 0.068f, 0xC8D2DE, 10, 0f, 0.92f, 0.02f)
            mb.addTube(0.24f, 0.42f, -0.18f, 0.042f, 0.27f, 0.62f, -0.88f, 0.068f, 0xC8D2DE, 10, 0f, 0.92f, 0.02f)
            mb.addTube(-0.37f, 1.04f, 0.42f, 0.025f, 0.37f, 1.04f, 0.42f, 0.025f, 0x222730, 6, 0f, 0.6f, 0f)

            val frontWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.36f, 0.17f, 20, 0x13161B, 0xE52421) }.buildCpu()
            val rearWheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.36f, 0.26f, 20, 0x13161B, 0xE52421) }.buildCpu()
            return CpuVehicleMeshSet(mb.buildCpu(), frontWheel, listOf(Triple(0f, 0.36f, 0.76f), Triple(0f, 0.36f, -0.76f)), setOf(0), rearWheel)
        }

        // === 6 FOUR/THREE-WHEELED VEHICLES ===
        private fun buildSedan(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-2.14f, 0.64f, 0.76f, 0.28f, 0.62f, 0.95f),
                    LoftSection(-1.60f, 0.70f, 0.90f, 0.34f, 0.50f, 0.92f),
                    LoftSection(1.25f, 0.70f, 0.90f, 0.34f, 0.50f, 0.90f),
                    LoftSection(1.92f, 0.62f, 0.84f, 0.28f, 0.60f, 0.88f),
                    LoftSection(2.16f, 0.56f, 0.68f, 0.22f, 0.76f, 0.90f)
                ),
                hex = 0xDCE3ED, ringSegs = 16, paintable = 1f, spec = 0.78f, emissive = 0.01f
            )
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.38f, 1.02f, 0.78f, 0.14f, 0.62f, 0.82f),
                    LoftSection(-0.82f, 1.24f, 0.76f, 0.28f, 0.60f, 0.80f),
                    LoftSection(0.18f, 1.25f, 0.76f, 0.29f, 0.60f, 0.80f),
                    LoftSection(0.88f, 1.02f, 0.78f, 0.14f, 0.62f, 0.85f)
                ),
                hex = 0x162C47, ringSegs = 14, paintable = 0f, spec = 0.92f, emissive = 0.08f
            )
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.90f, 1.46f, 0.60f, 0.07f, 0.72f),
                    LoftSection(0.24f, 1.48f, 0.60f, 0.07f, 0.72f)
                ),
                hex = 0xDCE3ED, ringSegs = 12, paintable = 1f, spec = 0.80f, emissive = 0.01f
            )
            // Front grille, lower splitter lip, shark-fin antenna, Indian plates
            mb.addBox(0f, 0.40f, 2.13f, 1.28f, 0.08f, 0.12f, 0x1A2029, 0f, 0.25f, 0f)
            mb.addEllipsoid(0f, 0.56f, 2.13f, 0.42f, 0.11f, 0.05f, 0x1B222C, 5, 10, 0f, 0.65f, 0f)
            mb.addPlate(0f, 0.44f, 2.18f, 0.46f, 0.12f)
            mb.addPlate(0f, 0.58f, -2.16f, 0.46f, 0.12f)
            mb.addBox(0f, 1.56f, -0.70f, 0.06f, 0.12f, 0.20f, 0x1E2530, 0f, 0.5f, 0f)
            mb.addEllipsoid(-0.62f, 0.68f, 2.08f, 0.16f, 0.07f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(0.62f, 0.68f, 2.08f, 0.16f, 0.07f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(-0.62f, 0.72f, -2.08f, 0.18f, 0.07f, 0.06f, 0xFF2828, 5, 8, 0f, 0.8f, 1.1f)
            mb.addEllipsoid(0.62f, 0.72f, -2.08f, 0.18f, 0.07f, 0.06f, 0xFF2828, 5, 8, 0f, 0.8f, 1.1f)
            mb.addEllipsoid(-0.96f, 1.06f, 0.56f, 0.10f, 0.06f, 0.07f, 0xDCE3ED, 5, 8, 1f, 0.78f, 0.01f)
            mb.addEllipsoid(0.96f, 1.06f, 0.56f, 0.10f, 0.06f, 0.07f, 0xDCE3ED, 5, 8, 1f, 0.78f, 0.01f)
            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.36f, 0.25f, 18, 0x15181E, 0xCBD3DF) }.buildCpu()
            val wp = listOf(Triple(-0.88f, 0.36f, 1.32f), Triple(0.88f, 0.36f, 1.32f), Triple(-0.88f, 0.36f, -1.32f), Triple(0.88f, 0.36f, -1.32f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0, 1))
        }

        private fun buildSuv(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-2.30f, 0.82f, 0.88f, 0.38f, 0.44f, 0.96f),
                    LoftSection(-1.60f, 0.86f, 0.98f, 0.42f, 0.40f, 0.94f),
                    LoftSection(1.55f, 0.86f, 0.98f, 0.42f, 0.40f, 0.92f),
                    LoftSection(2.30f, 0.80f, 0.88f, 0.36f, 0.48f, 0.90f)
                ),
                hex = 0xF2F5FA, ringSegs = 16, paintable = 1f, spec = 0.75f, emissive = 0.01f
            )
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.98f, 1.50f, 0.86f, 0.34f, 0.42f, 0.88f),
                    LoftSection(0.68f, 1.52f, 0.86f, 0.36f, 0.42f, 0.88f),
                    LoftSection(1.24f, 1.24f, 0.84f, 0.16f, 0.48f, 0.88f)
                ),
                hex = 0x162A42, ringSegs = 14, paintable = 0f, spec = 0.90f, emissive = 0.08f
            )
            mb.addLoftZ(
                listOf(LoftSection(-1.96f, 1.84f, 0.78f, 0.08f, 0.45f), LoftSection(0.76f, 1.86f, 0.78f, 0.08f, 0.45f)),
                hex = 0xF2F5FA, ringSegs = 12, paintable = 1f, spec = 0.78f, emissive = 0.01f
            )
            mb.addTube(-0.62f, 1.94f, -1.65f, 0.03f, -0.62f, 1.94f, 0.45f, 0.03f, 0x202732, 6, 0f, 0.5f, 0f)
            mb.addTube(0.62f, 1.94f, -1.65f, 0.03f, 0.62f, 1.94f, 0.45f, 0.03f, 0x202732, 6, 0f, 0.5f, 0f)
            mb.addBox(0f, 0.48f, 2.28f, 1.44f, 0.16f, 0.14f, 0x222933, 0f, 0.35f, 0f) // front skid plate
            mb.addPlate(0f, 0.60f, 2.34f, 0.48f, 0.13f)
            mb.addPlate(0f, 0.72f, -2.32f, 0.48f, 0.13f)
            mb.addEllipsoid(0f, 0.82f, 2.30f, 0.48f, 0.16f, 0.06f, 0x1A2029, 5, 10, 0f, 0.55f, 0f)
            mb.addEllipsoid(-0.68f, 0.92f, 2.24f, 0.18f, 0.09f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.25f)
            mb.addEllipsoid(0.68f, 0.92f, 2.24f, 0.18f, 0.09f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.25f)
            mb.addEllipsoid(-0.72f, 1.00f, -2.26f, 0.15f, 0.16f, 0.06f, 0xFF2828, 5, 8, 0f, 0.8f, 1.1f)
            mb.addEllipsoid(0.72f, 1.00f, -2.26f, 0.15f, 0.16f, 0.06f, 0xFF2828, 5, 8, 0f, 0.8f, 1.1f)
            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.44f, 0.29f, 18, 0x15181E, 0xCBD3DF) }.buildCpu()
            val wp = listOf(Triple(-0.96f, 0.44f, 1.48f), Triple(0.96f, 0.44f, 1.48f), Triple(-0.96f, 0.44f, -1.48f), Triple(0.96f, 0.44f, -1.48f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0, 1))
        }

        private fun buildJeep(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.90f, 0.78f, 0.86f, 0.34f, 0.38f),
                    LoftSection(0.60f, 0.80f, 0.90f, 0.36f, 0.38f),
                    LoftSection(1.92f, 0.80f, 0.84f, 0.34f, 0.42f)
                ),
                hex = 0xE8ECEF, ringSegs = 14, paintable = 1f, spec = 0.58f, emissive = 0.01f
            )
            // Classic interior seats, dashboard, steering wheel & VISIBLE DRIVER!
            mb.addBox(0f, 1.10f, 0.46f, 1.46f, 0.28f, 0.28f, 0x1E232A, 0f, 0.25f, 0f)
            mb.addBox(-0.42f, 1.14f, -0.35f, 0.52f, 0.48f, 0.20f, 0x262C34, 0f, 0.2f, 0f)
            mb.addBox(0.42f, 1.14f, -0.35f, 0.52f, 0.48f, 0.20f, 0x262C34, 0f, 0.2f, 0f)
            // Right-hand drive Indian steering wheel!
            mb.addTube(0.38f, 1.12f, 0.42f, 0.03f, 0.38f, 1.24f, 0.22f, 0.03f, 0x181C22, 6, 0f, 0.4f, 0f)
            mb.addEllipsoid(0.38f, 1.24f, 0.20f, 0.17f, 0.17f, 0.04f, 0x181C22, 5, 10, 0f, 0.35f, 0f)
            mb.addOpenDriver(x = 0.38f, yBase = 0.88f, z = -0.22f, shirtHex = 0x2E4A36, withGlasses = true)

            // Front grille slots, round headlights, bullbar & plates
            for (gx in listOf(-0.34f, -0.17f, 0f, 0.17f, 0.34f)) {
                mb.addBox(gx, 0.84f, 1.93f, 0.09f, 0.28f, 0.04f, 0x1B2028, 0f, 0.25f, 0f)
            }
            mb.addPlate(0f, 0.56f, 1.96f, 0.44f, 0.12f)
            mb.addPlate(0f, 0.58f, -1.94f, 0.44f, 0.12f)
            mb.addEllipsoid(-0.62f, 0.92f, 1.92f, 0.14f, 0.14f, 0.06f, 0xFFF3C4, 6, 10, 0f, 0.9f, 1.25f)
            mb.addEllipsoid(0.62f, 0.92f, 1.92f, 0.14f, 0.14f, 0.06f, 0xFFF3C4, 6, 10, 0f, 0.9f, 1.25f)
            // Roll cage tubes
            mb.addTube(-0.78f, 1.12f, -0.96f, 0.045f, -0.78f, 1.76f, -0.82f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addTube(0.78f, 1.12f, -0.96f, 0.045f, 0.78f, 1.76f, -0.82f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addTube(-0.78f, 1.76f, -0.82f, 0.045f, -0.78f, 1.76f, 0.58f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addTube(0.78f, 1.76f, -0.82f, 0.045f, 0.78f, 1.76f, 0.58f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addTube(-0.78f, 1.12f, 0.64f, 0.045f, -0.78f, 1.76f, 0.58f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addTube(0.78f, 1.12f, 0.64f, 0.045f, 0.78f, 1.76f, 0.58f, 0.045f, 0x1E232B, 7, 0f, 0.5f, 0f)
            mb.addBox(0f, 1.44f, 0.60f, 1.52f, 0.58f, 0.08f, 0x1A3452, 0f, 0.90f, 0.08f)
            mb.addBox(0f, 1.77f, -0.12f, 1.56f, 0.08f, 1.42f, 0x20262E, 0f, 0.25f, 0f)
            mb.addWheelX(0f, 0.98f, -1.98f, 0.36f, 0.22f, 14, 0x15181E, 0xBFC9D6)
            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.43f, 0.29f, 18, 0x15181E, 0xBFC9D6) }.buildCpu()
            val wp = listOf(Triple(-0.92f, 0.43f, 1.24f), Triple(0.92f, 0.43f, 1.24f), Triple(-0.92f, 0.43f, -1.24f), Triple(0.92f, 0.43f, -1.24f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0, 1))
        }

        private fun buildBus(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            mb.addLoftZ(
                listOf(
                    LoftSection(-4.15f, 1.66f, 1.15f, 1.06f, 0.32f, 0.96f),
                    LoftSection(-3.70f, 1.68f, 1.22f, 1.12f, 0.28f, 0.97f),
                    LoftSection(3.65f, 1.68f, 1.22f, 1.12f, 0.28f, 0.97f),
                    LoftSection(4.15f, 1.60f, 1.12f, 1.04f, 0.42f, 0.92f)
                ),
                hex = 0xEEF2F6, ringSegs = 16, paintable = 1f, spec = 0.58f, emissive = 0.01f
            )
            mb.addBox(0f, 1.06f, 0f, 2.46f, 0.42f, 7.6f, 0x0E76D8, 0f, 0.48f, 0.03f)
            mb.addBox(0f, 0.74f, 0f, 2.46f, 0.20f, 7.6f, 0xFF7A00, 0f, 0.48f, 0.03f)
            mb.addBox(0f, 1.98f, 0f, 2.46f, 0.84f, 7.0f, 0x152E4A, 0f, 0.90f, 0.12f)
            mb.addBox(0f, 1.98f, 4.02f, 2.18f, 1.08f, 0.10f, 0x1A3D61, 0f, 0.92f, 0.12f)
            // Side mirrors, front bumper, rooftop AC pods, yellow commercial plates
            mb.addBox(-1.34f, 1.88f, 3.88f, 0.14f, 0.46f, 0.18f, 0x1E232B, 0f, 0.5f, 0f)
            mb.addBox(1.34f, 1.88f, 3.88f, 0.14f, 0.46f, 0.18f, 0x1E232B, 0f, 0.5f, 0f)
            mb.addPlate(0f, 0.68f, 4.16f, 0.56f, 0.16f, commercialYellow = true)
            mb.addPlate(0f, 0.68f, -4.16f, 0.56f, 0.16f, commercialYellow = true)
            mb.addEllipsoid(0f, 2.86f, 0.6f, 0.72f, 0.18f, 1.45f, 0xDCE3ED, 6, 10, 0f, 0.42f, 0.01f)
            mb.addBox(0f, 2.58f, 4.08f, 1.5f, 0.26f, 0.08f, 0xF5B700, 0f, 0.45f, 0.90f)
            mb.addEllipsoid(-0.84f, 0.94f, 4.06f, 0.22f, 0.11f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(0.84f, 0.94f, 4.06f, 0.22f, 0.11f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(-0.86f, 0.96f, -4.08f, 0.18f, 0.14f, 0.06f, 0xFF2828, 5, 8, 0f, 0.75f, 1.05f)
            mb.addEllipsoid(0.86f, 0.96f, -4.08f, 0.18f, 0.14f, 0.06f, 0xFF2828, 5, 8, 0f, 0.75f, 1.05f)
            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.52f, 0.34f, 18, 0x15181E, 0xB8C5D6) }.buildCpu()
            val wp = listOf(Triple(-1.18f, 0.52f, 2.65f), Triple(1.18f, 0.52f, 2.65f), Triple(-1.18f, 0.52f, -2.55f), Triple(1.18f, 0.52f, -2.55f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0, 1))
        }

        private fun buildTruck(): CpuVehicleMeshSet {
            val mb = MeshBuilder(8192)
            // Classic Indian truck cab (crisper bevels, less rubbery!)
            mb.addLoftZ(
                listOf(
                    LoftSection(1.38f, 1.50f, 1.14f, 0.92f, 0.30f, 0.94f),
                    LoftSection(2.90f, 1.50f, 1.14f, 0.92f, 0.32f, 0.92f),
                    LoftSection(3.52f, 1.24f, 1.04f, 0.64f, 0.44f, 0.88f)
                ),
                hex = 0xFF7A00, ringSegs = 14, paintable = 1f, spec = 0.48f, emissive = 0.02f
            )
            // Iconic Indian decorative crown roof & bull bar
            mb.addBox(0f, 2.50f, 2.24f, 2.12f, 0.36f, 1.28f, 0xE8B408, 0f, 0.32f, 0.06f)
            mb.addBox(0f, 1.78f, 3.44f, 1.98f, 0.76f, 0.10f, 0x1A3452, 0f, 0.88f, 0.08f)
            mb.addBox(0f, 0.70f, 3.58f, 2.18f, 0.28f, 0.18f, 0x1E232B, 0f, 0.5f, 0f) // front bullbar bumper
            mb.addPlate(0f, 0.70f, 3.68f, 0.56f, 0.16f, commercialYellow = true)
            // Crisp painted Indian cargo carrier body
            mb.addLoftZ(
                listOf(
                    LoftSection(-3.55f, 1.92f, 1.20f, 1.32f, 0.18f, 0.98f),
                    LoftSection(1.26f, 1.92f, 1.20f, 1.32f, 0.18f, 0.98f)
                ),
                hex = 0x138808, ringSegs = 14, paintable = 0f, spec = 0.22f, emissive = 0.01f
            )
            mb.addBox(0f, 2.28f, -1.14f, 2.44f, 0.34f, 4.7f, 0xE8B408, 0f, 0.22f, 0.05f)
            mb.addBox(0f, 1.48f, -1.14f, 2.44f, 0.34f, 4.7f, 0xD62828, 0f, 0.22f, 0.04f)
            mb.addPlate(0f, 0.72f, -3.56f, 0.56f, 0.16f, commercialYellow = true)
            mb.addEllipsoid(-0.78f, 0.94f, 3.52f, 0.18f, 0.11f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(0.78f, 0.94f, 3.52f, 0.18f, 0.11f, 0.06f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(-0.86f, 0.92f, -3.55f, 0.16f, 0.12f, 0.06f, 0xFF2828, 5, 8, 0f, 0.75f, 1.0f)
            mb.addEllipsoid(0.86f, 0.92f, -3.55f, 0.16f, 0.12f, 0.06f, 0xFF2828, 5, 8, 0f, 0.75f, 1.0f)
            val wheel = MeshBuilder(2048).apply { addWheelX(0f, 0f, 0f, 0.54f, 0.36f, 18, 0x15181E, 0xB8C5D6) }.buildCpu()
            val wp = listOf(Triple(-1.18f, 0.54f, 2.55f), Triple(1.18f, 0.54f, 2.55f), Triple(-1.18f, 0.54f, -2.15f), Triple(1.18f, 0.54f, -2.15f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0, 1))
        }

        private fun buildAutoRickshaw(): CpuVehicleMeshSet {
            val mb = MeshBuilder(6144)
            // Paintable classic curved lower Indian auto-rickshaw body
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.28f, 0.64f, 0.62f, 0.34f, 0.58f, 0.96f),
                    LoftSection(0.45f, 0.62f, 0.66f, 0.34f, 0.58f, 0.95f),
                    LoftSection(1.24f, 0.62f, 0.36f, 0.32f, 0.85f, 0.9f)
                ),
                hex = 0x138808, ringSegs = 14, paintable = 1f, spec = 0.56f, emissive = 0.02f
            )
            // Proper connected front wheel mudguard + steel fork stem!
            mb.addTube(0f, 0.24f, 1.02f, 0.036f, 0f, 0.74f, 0.88f, 0.042f, 0x262D36, 8, 0f, 0.6f, 0f)
            mb.addEllipsoid(0f, 0.44f, 1.02f, 0.14f, 0.08f, 0.24f, 0x138808, 5, 8, 1f, 0.56f, 0.02f)
            // Handlebar & visible seated Auto Driver!
            mb.addTube(-0.26f, 0.88f, 0.68f, 0.024f, 0.26f, 0.88f, 0.68f, 0.024f, 0x22272F, 6, 0f, 0.5f, 0f)
            mb.addOpenDriver(x = 0f, yBase = 0.58f, z = 0.26f, shirtHex = 0x2B4C7E, withGlasses = false)
            // Iconic yellow rounded canvas canopy roof + thin rear pillars
            mb.addTube(-0.56f, 0.88f, -1.10f, 0.026f, -0.56f, 1.32f, -1.04f, 0.024f, 0x1F242C, 6, 0f, 0.4f, 0f)
            mb.addTube(0.56f, 0.88f, -1.10f, 0.026f, 0.56f, 1.32f, -1.04f, 0.024f, 0x1F242C, 6, 0f, 0.4f, 0f)
            mb.addLoftZ(
                listOf(
                    LoftSection(-1.22f, 1.46f, 0.60f, 0.28f, 0.72f, 0.86f),
                    LoftSection(0.28f, 1.50f, 0.62f, 0.26f, 0.74f, 0.84f),
                    LoftSection(0.92f, 1.42f, 0.54f, 0.20f, 0.82f, 0.80f)
                ),
                hex = 0xE8BA08, ringSegs = 14, paintable = 0f, spec = 0.25f, emissive = 0.03f
            )
            mb.addEllipsoid(0f, 1.24f, 0.88f, 0.48f, 0.22f, 0.08f, 0x1A3452, 6, 10, 0f, 0.88f, 0.06f)
            mb.addEllipsoid(0f, 0.70f, 1.26f, 0.12f, 0.10f, 0.05f, 0xFFF3C4, 5, 8, 0f, 0.9f, 1.2f)
            mb.addEllipsoid(-0.46f, 0.66f, -1.28f, 0.10f, 0.07f, 0.04f, 0xFF2828, 4, 8, 0f, 0.75f, 1.0f)
            mb.addEllipsoid(0.46f, 0.66f, -1.28f, 0.10f, 0.07f, 0.04f, 0xFF2828, 4, 8, 0f, 0.75f, 1.0f)
            mb.addPlate(0f, 0.50f, 1.25f, 0.34f, 0.11f, commercialYellow = true)
            mb.addPlate(0f, 0.50f, -1.30f, 0.34f, 0.11f, commercialYellow = true)

            val wheel = MeshBuilder(1536).apply { addWheelX(0f, 0f, 0f, 0.24f, 0.15f, 16, 0x15181E, 0xC8D2DE) }.buildCpu()
            val wp = listOf(Triple(0f, 0.24f, 1.02f), Triple(-0.66f, 0.24f, -0.78f), Triple(0.66f, 0.24f, -0.78f))
            return CpuVehicleMeshSet(mb.buildCpu(), wheel, wp, setOf(0))
        }

        // === SMOOTH ANATOMICAL HUMAN CHARACTERS ===
        private fun buildSmoothHumanTorsoHead(
            shirtHex: Int,
            paintableShirt: Boolean,
            withGlasses: Boolean,
            withHood: Boolean
        ): CpuMeshData {
            val mb = MeshBuilder(6144)
            val p = if (paintableShirt) 1f else 0f
            mb.addEllipsoid(0f, 0.84f, 0f, 0.185f, 0.11f, 0.135f, if (paintableShirt) 0x2D3748 else 0x264166, 8, 12, 0f, 0.12f, 0f)
            mb.addLoftZ(
                listOf(
                    LoftSection(-0.125f, 1.16f, 0.22f, 0.29f, 0.74f, 1.08f),
                    LoftSection(0.0f, 1.16f, 0.235f, 0.305f, 0.76f, 1.12f),
                    LoftSection(0.13f, 1.16f, 0.21f, 0.28f, 0.74f, 1.05f)
                ),
                hex = shirtHex, ringSegs = 14, paintable = p, spec = 0.14f, emissive = 0f
            )
            mb.addEllipsoid(-0.24f, 1.38f, 0f, 0.095f, 0.09f, 0.095f, shirtHex, 7, 10, p, 0.14f, 0f)
            mb.addEllipsoid(0.24f, 1.38f, 0f, 0.095f, 0.09f, 0.095f, shirtHex, 7, 10, p, 0.14f, 0f)
            if (withHood) {
                mb.addEllipsoid(0f, 1.46f, -0.07f, 0.14f, 0.09f, 0.12f, 0x1E232B, 6, 10, 0f, 0.14f, 0f)
                mb.addEllipsoid(0f, 1.24f, -0.142f, 0.09f, 0.08f, 0.015f, 0xF0F3F6, 5, 8, 0f, 0.2f, 0.08f)
            }
            mb.addTube(0f, 1.44f, 0f, 0.068f, 0f, 1.56f, 0.01f, 0.062f, 0xCC9568, 10, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 1.68f, 0.01f, 0.115f, 0.145f, 0.128f, 0xCC9568, 10, 14, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 1.60f, 0.045f, 0.082f, 0.075f, 0.090f, 0xC28B5E, 7, 10, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 1.66f, 0.132f, 0.018f, 0.032f, 0.025f, 0xC28B5E, 5, 6, 0f, 0.14f, 0f)
            mb.addEllipsoid(-0.118f, 1.67f, 0f, 0.018f, 0.034f, 0.024f, 0xBF885A, 4, 6, 0f, 0.14f, 0f)
            mb.addEllipsoid(0.118f, 1.67f, 0f, 0.018f, 0.034f, 0.024f, 0xBF885A, 4, 6, 0f, 0.14f, 0f)
            mb.addEllipsoid(0f, 1.77f, -0.015f, 0.122f, 0.095f, 0.132f, 0x171412, 8, 12, 0f, 0.22f, 0f)
            mb.addEllipsoid(0f, 1.80f, 0.045f, 0.102f, 0.055f, 0.095f, 0x1E1916, 6, 10, 0f, 0.22f, 0f)
            if (withGlasses) {
                mb.addEllipsoid(0f, 1.685f, 0.126f, 0.095f, 0.028f, 0.026f, 0x0D1118, 6, 10, 0f, 0.92f, 0.04f)
            } else {
                mb.addEllipsoid(-0.04f, 1.685f, 0.122f, 0.014f, 0.012f, 0.01f, 0x181412, 4, 6, 0f, 0.45f, 0f)
                mb.addEllipsoid(0.04f, 1.685f, 0.122f, 0.014f, 0.012f, 0.01f, 0x181412, 4, 6, 0f, 0.45f, 0f)
            }
            return mb.buildCpu()
        }

        private fun buildSmoothArm(sleeveHex: Int, skinHex: Int, paintable: Boolean): CpuMeshData {
            val mb = MeshBuilder(2048)
            val p = if (paintable) 1f else 0f
            mb.addTube(0f, 0f, 0f, 0.062f, 0f, -0.28f, 0.01f, 0.052f, sleeveHex, 10, p, 0.14f, 0f)
            mb.addTube(0f, -0.28f, 0.01f, 0.050f, 0f, -0.53f, 0.04f, 0.042f, sleeveHex, 10, p, 0.14f, 0f)
            mb.addEllipsoid(0f, -0.58f, 0.05f, 0.038f, 0.056f, 0.034f, skinHex, 6, 8, 0f, 0.14f, 0f)
            return mb.buildCpu()
        }

        private fun buildSmoothLeg(pantsHex: Int, shoeHex: Int, soleHex: Int): CpuMeshData {
            val mb = MeshBuilder(2048)
            mb.addTube(0f, 0f, 0f, 0.088f, 0f, -0.37f, 0.02f, 0.068f, pantsHex, 10, 0f, 0.12f, 0f)
            mb.addTube(0f, -0.37f, 0.02f, 0.066f, 0f, -0.71f, -0.01f, 0.052f, pantsHex, 10, 0f, 0.12f, 0f)
            mb.addEllipsoid(0f, -0.76f, 0.05f, 0.058f, 0.048f, 0.125f, shoeHex, 7, 10, 0f, 0.38f, 0f)
            mb.addEllipsoid(0f, -0.795f, 0.05f, 0.062f, 0.018f, 0.13f, soleHex, 5, 10, 0f, 0.15f, 0f)
            return mb.buildCpu()
        }

        private fun buildSeatedRider(): CpuMeshData {
            val mb = MeshBuilder(6144)
            mb.addTube(0f, 0.92f, -0.30f, 0.18f, 0f, 1.38f, -0.08f, 0.21f, 0x171B22, 12, 0f, 0.18f, 0f)
            mb.addEllipsoid(0f, 1.28f, -0.26f, 0.12f, 0.16f, 0.10f, 0x1E242D, 7, 10, 0f, 0.22f, 0f)
            mb.addEllipsoid(0f, 1.26f, -0.34f, 0.08f, 0.07f, 0.02f, 0xF0F3F6, 5, 8, 0f, 0.2f, 0.08f)
            mb.addTube(-0.22f, 1.34f, -0.06f, 0.068f, -0.27f, 1.18f, 0.18f, 0.054f, 0x171B22, 8, 0f, 0.16f, 0f)
            mb.addTube(-0.27f, 1.18f, 0.18f, 0.052f, -0.32f, 1.03f, 0.42f, 0.044f, 0x1A1F26, 8, 0f, 0.16f, 0f)
            mb.addTube(0.22f, 1.34f, -0.06f, 0.068f, 0.27f, 1.18f, 0.18f, 0.054f, 0x171B22, 8, 0f, 0.16f, 0f)
            mb.addTube(0.27f, 1.18f, 0.18f, 0.052f, 0.32f, 1.03f, 0.42f, 0.044f, 0x1A1F26, 8, 0f, 0.16f, 0f)

            mb.addTube(-0.15f, 0.88f, -0.28f, 0.09f, -0.23f, 0.78f, 0.14f, 0.074f, 0x264166, 9, 0f, 0.12f, 0f)
            mb.addTube(-0.23f, 0.78f, 0.14f, 0.070f, -0.24f, 0.46f, -0.06f, 0.056f, 0x264166, 9, 0f, 0.12f, 0f)
            mb.addEllipsoid(-0.24f, 0.42f, 0.02f, 0.058f, 0.048f, 0.12f, 0x191C22, 6, 8, 0f, 0.32f, 0f)

            mb.addTube(0.15f, 0.88f, -0.28f, 0.09f, 0.23f, 0.78f, 0.14f, 0.074f, 0x264166, 9, 0f, 0.12f, 0f)
            mb.addTube(0.23f, 0.78f, 0.14f, 0.070f, 0.24f, 0.46f, -0.06f, 0.056f, 0x264166, 9, 0f, 0.12f, 0f)
            mb.addEllipsoid(0.24f, 0.42f, 0.02f, 0.058f, 0.048f, 0.12f, 0x191C22, 6, 8, 0f, 0.32f, 0f)

            // Glossy full-face racing helmet
            mb.addEllipsoid(0f, 1.56f, 0.02f, 0.145f, 0.152f, 0.168f, 0x14171D, 10, 14, 0f, 0.88f, 0.02f)
            mb.addEllipsoid(0f, 1.62f, -0.06f, 0.042f, 0.095f, 0.135f, 0xE52421, 6, 10, 0f, 0.84f, 0.08f)
            mb.addEllipsoid(0f, 1.55f, 0.138f, 0.124f, 0.062f, 0.062f, 0x102238, 7, 10, 0f, 0.94f, 0.10f)
            return mb.buildCpu()
        }
    }
}
