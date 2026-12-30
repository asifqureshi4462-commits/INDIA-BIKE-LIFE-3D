package com.example.game.gl

import android.content.res.AssetManager
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.data.GraphicsQuality
import com.example.data.VehicleCategory
import com.example.data.VehicleStyle
import com.example.game.entities.CpuEntityMeshes
import com.example.game.entities.EntityMeshes
import com.example.game.simulation.GameSimulation
import com.example.game.simulation.SimMode
import com.example.game.world.CpuWorldMeshes
import com.example.game.world.WorldData
import com.example.game.world.WorldMeshes
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class GameRenderer(
    private val sim: GameSimulation,
    private val assets: AssetManager? = null,
    private val onWorldReady: () -> Unit = {},
    private val onLoadProgress: (Float, String) -> Unit = { _, _ -> }
) : GLSurfaceView.Renderer {

    private class GlbWheelGpu(
        val mesh: GpuMesh,
        val posX: Float,
        val posY: Float,
        val posZ: Float,
        val isFront: Boolean
    )

    private class GlbVehicleGpu(
        val body: GpuMesh,
        val wheels: List<GlbWheelGpu>
    ) {
        fun delete() {
            body.delete()
            wheels.forEach { it.mesh.delete() }
        }
    }

    private var worldShader: ShaderProgram? = null
    private var skyShader: ShaderProgram? = null
    private var shadowShader: ShaderProgram? = null
    private var textures: TextureLibrary? = null
    private var worldMeshes: WorldMeshes? = null
    private var entityMeshes: EntityMeshes? = null

    // Real GLB 3D models loaded from app/src/main/assets/models/
    private var glbVehicles: Map<VehicleStyle, GlbVehicleGpu> = emptyMap()
    private var glbPlayer: GpuMesh? = null
    private var builtLowQuality = false

    // Diagnostic status shown as a toast once player enters gameplay
    @Volatile private var glbDiagnosticMsg: String? = null
    private var glbToastShown = false

    // Async off-GL-thread staging so Frame 1 completes in <5ms
    @Volatile private var pendingBitmaps: TextureBitmaps? = null
    @Volatile private var pendingWorldCpu: CpuWorldMeshes? = null
    @Volatile private var pendingEntityCpu: CpuEntityMeshes? = null
    @Volatile private var pendingGlbVehiclesCpu: Map<VehicleStyle, GlbVehicleParts>? = null
    @Volatile private var pendingGlbPlayerCpu: CpuMeshData? = null
    @Volatile private var glbUploaded = false
    @Volatile private var loaderThread: Thread? = null
    @Volatile private var released = false
    private var framesDrawn = 0
    private var shadersReady = false

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val childMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
    private val heliMatrix = FloatArray(16)

    // World shader handles
    private var uMVP = -1; private var uModel = -1
    private var uTex = -1; private var uUseTex = -1; private var uTexScale = -1; private var uTexScroll = -1
    private var uTintColor = -1; private var uTintAmount = -1
    private var uCamPos = -1; private var uSunDir = -1; private var uSunColor = -1
    private var uSkyAmbient = -1; private var uGroundAmbient = -1
    private var uFogColor = -1; private var uFogDensity = -1
    private var uNightFactor = -1; private var uAlpha = -1
    private var uHeadlightOn = -1; private var uHeadlightPos = -1; private var uHeadlightDir = -1
    private var aPos = -1; private var aNormal = -1; private var aColor = -1; private var aMat = -1

    private var lastTimeNs = 0L
    private val farProj = FloatArray(16)
    private val farVp = FloatArray(16)
    private val actorMeshes = HashMap<String, GpuMesh?>()
    private var actorMapId = ""
    private var viewportW = 1280
    private var viewportH = 720
    private var readyFired = false

    @Volatile private var chunks: ChunkStreamer? = null

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        actorMeshes.clear()
        deleteGlResources()
        shadersReady = false
        glbUploaded = false
        glbToastShown = false
        framesDrawn = 0
        readyFired = false
        released = false

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glClearColor(0.043f, 0.067f, 0.110f, 1f)
        lastTimeNs = System.nanoTime()

        builtLowQuality = sim.settings.graphicsQuality == GraphicsQuality.LOW
        startAsyncAssetBuild(builtLowQuality)
    }

    private fun startAsyncAssetBuild(lowQuality: Boolean) {
        if (loaderThread?.isAlive == true) return
        val thread = Thread({
            if (released || Thread.currentThread().isInterrupted) return@Thread
            onLoadProgress(0.16f, "Generating road & building textures...")
            val bitmaps = TextureLibrary.generateBitmaps()
            if (released || Thread.currentThread().isInterrupted) {
                bitmaps.recycleAll()
                return@Thread
            }
            pendingBitmaps = bitmaps

            onLoadProgress(0.42f, "Sculpting City, Village & Jungle...")
            val worldCpu = WorldMeshes.buildCpu(lowQuality)
            if (released || Thread.currentThread().isInterrupted) return@Thread
            pendingWorldCpu = worldCpu

            onLoadProgress(0.68f, "Assembling bikes, cars & riders...")
            val entityCpu = EntityMeshes.buildCpu()
            if (released || Thread.currentThread().isInterrupted) return@Thread
            pendingEntityCpu = entityCpu

            // Auto-scan app/src/main/assets/models/ for ANY .glb filenames (including man-slim.glb!)
            val glbMap = HashMap<VehicleStyle, GlbVehicleParts>()
            var playerGlb: CpuMeshData? = null
            var diagMsg: String? = null

            val am = assets
            if (am == null) {
                diagMsg = "GLB off: AssetManager null"
            } else {
                onLoadProgress(0.84f, "Scanning assets/models/ for GLB files...")
                val files = GlbLoader.listModelFiles(am)
                Log.i(TAG, "assets/models/ GLB files found: $files")

                if (files.isEmpty()) {
                    diagMsg = "No .glb in assets/models/ (built-in meshes active)"
                } else {
                    val loadedNames = mutableListOf<String>()
                    val errors = mutableListOf<String>()

                    for (fileName in files) {
                        if (released || Thread.currentThread().isInterrupted) return@Thread
                        val lower = fileName.lowercase()
                        val fullPath = "models/$fileName"

                        val isPlayer = lower == "man-slim.glb" || listOf(
                            "char", "player", "human", "man", "lion", "hero", "rider"
                        ).any { lower.contains(it) }
                        if (isPlayer && playerGlb == null) {
                            val res = GlbLoader.loadFromAssetsDetailed(
                                am, fullPath, null, PLAYER_GLB_YAW_FIX,
                                preferLod1 = true, splitWheels = false
                            )
                            if (res.mesh != null) {
                                playerGlb = scaleHeightIfNeeded(res.mesh, 1.78f)
                                loadedNames.add("$fileName→PLAYER")
                            } else {
                                errors.add(res.status)
                            }
                            continue
                        }

                        val matchedStyle = matchVehicleStyle(lower)
                        val targetStyle = matchedStyle ?: if (VehicleStyle.SPORTS_BIKE !in glbMap) VehicleStyle.SPORTS_BIKE else null
                        if (targetStyle != null && targetStyle !in glbMap) {
                            val targetLen = defaultTargetLength(targetStyle)
                            val yawFix = GLB_YAW_FIX[targetStyle] ?: 0f
                            val res = GlbLoader.loadFromAssetsDetailed(
                                am, fullPath, targetLen, yawFix,
                                preferLod1 = true, splitWheels = true
                            )
                            val parts = res.parts
                            if (parts != null) {
                                glbMap[targetStyle] = parts
                                loadedNames.add("$fileName (${parts.wheels.size}w)")
                            } else {
                                errors.add(res.status)
                            }
                        }
                    }

                    diagMsg = when {
                        loadedNames.isNotEmpty() -> "GLB: ${loadedNames.joinToString(", ")}"
                        errors.isNotEmpty() -> "GLB error: ${errors.first()}"
                        else -> "GLB skipped (check names in assets/models/)"
                    }
                }
            }

            if (released || Thread.currentThread().isInterrupted) return@Thread
            glbDiagnosticMsg = diagMsg
            Log.i(TAG, "GLB Summary: $diagMsg")
            pendingGlbVehiclesCpu = glbMap
            pendingGlbPlayerCpu = playerGlb
            onLoadProgress(0.92f, "Uploading 3D world to GPU...")
        }, "IBL3D-AssetLoader").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
        loaderThread = thread
        thread.start()
    }

    private fun matchVehicleStyle(lowerName: String): VehicleStyle? = when {
        listOf("patrol", "sport", "pulsar", "ninja", "apache", "r1", "cbr").any { lowerName.contains(it) } -> VehicleStyle.SPORTS_BIKE
        listOf("street", "commuter", "glamour", "splendor").any { lowerName.contains(it) } -> VehicleStyle.STREET_BIKE
        listOf("cruiser", "chopper", "bullet", "bonneville", "royal").any { lowerName.contains(it) } -> VehicleStyle.CRUISER_BIKE
        listOf("dirt", "enduro", "adventure", "trail").any { lowerName.contains(it) } -> VehicleStyle.DIRT_BIKE
        listOf("scooter", "activa", "vespa", "moped").any { lowerName.contains(it) } -> VehicleStyle.SCOOTER
        listOf("super", "h2", "race").any { lowerName.contains(it) } -> VehicleStyle.SUPERBIKE
        listOf("auto", "rickshaw", "tuk").any { lowerName.contains(it) } -> VehicleStyle.AUTO_RICKSHAW
        listOf("bus", "coach").any { lowerName.contains(it) } -> VehicleStyle.BUS
        listOf("truck", "cargo", "lorry").any { lowerName.contains(it) } -> VehicleStyle.TRUCK
        listOf("jeep", "offroad").any { lowerName.contains(it) } -> VehicleStyle.JEEP
        listOf("suv", "thar", "fortuner", "scorpio").any { lowerName.contains(it) } -> VehicleStyle.SUV
        listOf("sedan", "car", "verna").any { lowerName.contains(it) } -> VehicleStyle.SEDAN_CAR
        else -> null
    }

    private fun defaultTargetLength(style: VehicleStyle): Float = when (style) {
        VehicleStyle.SPORTS_BIKE -> 2.24f
        VehicleStyle.STREET_BIKE -> 2.10f
        VehicleStyle.CRUISER_BIKE -> 2.30f
        VehicleStyle.DIRT_BIKE -> 2.15f
        VehicleStyle.SCOOTER -> 1.85f
        VehicleStyle.SUPERBIKE -> 2.22f
        VehicleStyle.AUTO_RICKSHAW -> 2.65f
        VehicleStyle.SEDAN_CAR -> 4.35f
        VehicleStyle.SUV -> 4.70f
        VehicleStyle.JEEP -> 3.90f
        VehicleStyle.BUS -> 8.40f
        VehicleStyle.TRUCK -> 7.60f
    }

    private fun scaleHeightIfNeeded(mesh: CpuMeshData, targetHeight: Float): CpuMeshData {
        val d = mesh.data
        val stride = GpuMesh.FLOATS_PER_VERTEX
        var maxY = 0.01f
        var i = 1
        while (i < d.size) {
            if (d[i] > maxY) maxY = d[i]
            i += stride
        }
        val s = targetHeight / maxY
        if (abs(s - 1f) < 0.05f) return mesh
        i = 0
        while (i < d.size) {
            d[i] *= s
            d[i + 1] *= s
            d[i + 2] *= s
            i += stride
        }
        return mesh
    }

    private fun compileShaders() {
        worldShader = ShaderProgram(ShaderProgram.WORLD_VERT, ShaderProgram.WORLD_FRAG, "world").also { s ->
            uMVP = s.uniform("uMVP"); uModel = s.uniform("uModel")
            uTex = s.uniform("uTex"); uUseTex = s.uniform("uUseTex")
            uTexScale = s.uniform("uTexScale"); uTexScroll = s.uniform("uTexScroll")
            uTintColor = s.uniform("uTintColor"); uTintAmount = s.uniform("uTintAmount")
            uCamPos = s.uniform("uCameraPos"); uSunDir = s.uniform("uSunDir"); uSunColor = s.uniform("uSunColor")
            uSkyAmbient = s.uniform("uSkyAmbient"); uGroundAmbient = s.uniform("uGroundAmbient")
            uFogColor = s.uniform("uFogColor"); uFogDensity = s.uniform("uFogDensity")
            uNightFactor = s.uniform("uNightFactor"); uAlpha = s.uniform("uAlpha")
            uHeadlightOn = s.uniform("uHeadlightOn"); uHeadlightPos = s.uniform("uHeadlightPos"); uHeadlightDir = s.uniform("uHeadlightDir")
            aPos = s.attr("aPos"); aNormal = s.attr("aNormal"); aColor = s.attr("aColor"); aMat = s.attr("aMat")
        }
        skyShader = ShaderProgram(ShaderProgram.SKY_VERT, ShaderProgram.SKY_FRAG, "sky")
        shadowShader = ShaderProgram(ShaderProgram.SHADOW_VERT, ShaderProgram.SHADOW_FRAG, "shadow")
        shadersReady = true
    }

    private fun deleteGlResources() {
        worldShader?.delete(); worldShader = null
        skyShader?.delete(); skyShader = null
        shadowShader?.delete(); shadowShader = null
        textures?.delete(); textures = null
        worldMeshes?.delete(); worldMeshes = null
        chunks?.releaseOnGlThread()
        chunks = null
        entityMeshes?.delete(); entityMeshes = null
        glbVehicles.values.forEach { it.delete() }
        glbVehicles = emptyMap()
        glbPlayer?.delete(); glbPlayer = null
    }

    fun release() {
        released = true
        loaderThread?.interrupt()
        loaderThread = null
        chunks?.shutdown()
        pendingBitmaps?.recycleAll()
        pendingBitmaps = null
        pendingWorldCpu = null
        pendingEntityCpu = null
        pendingGlbVehiclesCpu = null
        pendingGlbPlayerCpu = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastTimeNs = now

        if (framesDrawn == 0) {
            framesDrawn++
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }
        framesDrawn++

        if (!shadersReady) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            compileShaders()
            return
        }
        if (textures == null) {
            val bmps = pendingBitmaps
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (bmps != null) {
                pendingBitmaps = null
                textures = TextureLibrary(bmps)
            }
            return
        }
        if (worldMeshes == null) {
            val cpuW = pendingWorldCpu
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (cpuW != null) {
                pendingWorldCpu = null
                worldMeshes = cpuW.upload()
            }
            return
        }
        if (entityMeshes == null) {
            val cpuE = pendingEntityCpu
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (cpuE != null) {
                pendingEntityCpu = null
                entityMeshes = cpuE.upload()
            }
            return
        }
        if (!glbUploaded) {
            val cpuGlb = pendingGlbVehiclesCpu
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (cpuGlb != null) {
                pendingGlbVehiclesCpu = null
                glbVehicles = cpuGlb.mapValues { (_, parts) ->
                    GlbVehicleGpu(
                        body = parts.body.upload(),
                        wheels = parts.wheels.map { w ->
                            GlbWheelGpu(w.mesh.upload(), w.posX, w.posY, w.posZ, w.isFront)
                        }
                    )
                }
                pendingGlbPlayerCpu?.let { p ->
                    pendingGlbPlayerCpu = null
                    glbPlayer = p.upload()
                }
                glbUploaded = true
                if (!readyFired) {
                    readyFired = true
                    onLoadProgress(1f, glbDiagnosticMsg ?: "Ready to ride!")
                    onWorldReady()
                }
            }
            return
        }

        if (!glbToastShown && sim.mode == SimMode.PLAYING && glbDiagnosticMsg != null) {
            glbToastShown = true
            sim.listener?.onToast(glbDiagnosticMsg!!)
        }

        sim.step(dt)

        val ws = worldShader ?: return
        val wm = worldMeshes ?: return
        val em = entityMeshes ?: return
        val tx = textures ?: return

        val quality = sim.settings.graphicsQuality
        val desiredChunkRes = when (quality) {
            GraphicsQuality.LOW -> 12
            GraphicsQuality.MEDIUM -> 18
            GraphicsQuality.HIGH -> 22
        }
        val map = sim.map
        if (chunks != null && (chunks?.res != desiredChunkRes || chunks?.map !== map)) {
            chunks?.releaseOnGlThread()
            chunks = null
        }

        val isGarage = sim.mode == SimMode.GARAGE_SHOWCASE
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val speedFov = if (sim.mode == SimMode.PLAYING && sim.inVehicle) sim.snapshot.speedRatio * 10f else 0f
        Matrix.perspectiveM(projMatrix, 0, 56f + speedFov, aspect, 0.25f, quality.drawDistance + 160f)

        val dayP = sim.dayProgress
        val sunAngle = (dayP - 0.25f) * (2f * PI.toFloat())
        val sunY = sin(sunAngle)
        val sunX = cos(sunAngle) * 0.75f
        val sunZ = -0.45f
        val nightFactor = if (isGarage) 0f else ((-sunY + 0.12f) / 0.45f).coerceIn(0f, 1f)
        val sunsetFactor = if (isGarage) 0f else (1f - abs(sunY) / 0.28f).coerceIn(0f, 1f)

        val topR = mix(mix(0.10f, 0.26f, sunsetFactor), 0.04f, nightFactor)
        val topG = mix(mix(0.46f, 0.22f, sunsetFactor), 0.07f, nightFactor)
        val topB = mix(mix(0.84f, 0.42f, sunsetFactor), 0.17f, nightFactor)
        val horR = mix(mix(0.68f, 0.94f, sunsetFactor), 0.07f, nightFactor)
        val horG = mix(mix(0.82f, 0.54f, sunsetFactor), 0.10f, nightFactor)
        val horB = mix(mix(0.93f, 0.34f, sunsetFactor), 0.19f, nightFactor)

        val sunR = if (isGarage) 1.0f else mix(mix(1.0f, 1.0f, sunsetFactor), 0.38f, nightFactor)
        val sunG = if (isGarage) 0.98f else mix(mix(0.95f, 0.64f, sunsetFactor), 0.46f, nightFactor)
        val sunB = if (isGarage) 0.94f else mix(mix(0.86f, 0.40f, sunsetFactor), 0.70f, nightFactor)

        // Bright studio showroom lighting inside Garage so dark GLB bikes gleam clearly!
        val skyAmbR = if (isGarage) 0.85f else mix(0.56f, 0.30f, nightFactor)
        val skyAmbG = if (isGarage) 0.89f else mix(0.67f, 0.33f, nightFactor)
        val skyAmbB = if (isGarage) 0.95f else mix(0.80f, 0.45f, nightFactor)
        val grdAmbR = if (isGarage) 0.50f else mix(0.32f, 0.20f, nightFactor)
        val grdAmbG = if (isGarage) 0.52f else mix(0.29f, 0.18f, nightFactor)
        val grdAmbB = if (isGarage) 0.56f else mix(0.24f, 0.17f, nightFactor)

        val lightDirX = if (isGarage) 0.45f else if (nightFactor > 0.7f) -sunX else sunX
        val lightDirY = if (isGarage) 0.78f else if (nightFactor > 0.7f) 0.62f else sunY.coerceAtLeast(0.16f)
        val lightDirZ = if (isGarage) 0.85f else sunZ

        val camX: Float; val camY: Float; val camZ: Float
        val lookX: Float; val lookY: Float; val lookZ: Float
        if (isGarage) {
            val dist = if (sim.showcaseSpec.length > 6f) 10.6f else if (sim.showcaseSpec.category == VehicleCategory.BIKE) 4.1f else 6.4f
            camX = 0f; camY = if (sim.showcaseSpec.length > 6f) 3.4f else 1.8f; camZ = dist
            lookX = 0f; lookY = if (sim.showcaseSpec.length > 6f) 1.5f else 0.9f; lookZ = 0f
        } else {
            camX = sim.camX; camY = sim.camY; camZ = sim.camZ
            lookX = sim.lookX; lookY = sim.lookY; lookZ = sim.lookZ
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Dynamic Sky Dome
        skyShader?.let { ss ->
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            ss.use()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ss.uniform("uMVP"), 1, false, mvpMatrix, 0)
            GLES20.glUniform3f(ss.uniform("uTopColor"), topR, topG, topB)
            GLES20.glUniform3f(ss.uniform("uHorizonColor"), horR, horG, horB)
            GLES20.glUniform3f(ss.uniform("uBottomColor"), grdAmbR, grdAmbG, grdAmbB)
            GLES20.glUniform3f(ss.uniform("uSunDir"), lightDirX, lightDirY, lightDirZ)
            GLES20.glUniform3f(
                ss.uniform("uSunDiscColor"),
                if (nightFactor > 0.6f) 0.85f else 1.0f,
                if (nightFactor > 0.6f) 0.9f else 0.92f,
                if (nightFactor > 0.6f) 1.0f else 0.62f
            )
            GLES20.glUniform1f(ss.uniform("uTime"), sim.elapsedTime)
            wm.skyDomeMesh.draw(ss.attr("aPos"), -1, -1, -1)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
        }

        // 2. Bind World Lit Shader
        ws.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(uSunDir, lightDirX, lightDirY, lightDirZ)
        GLES20.glUniform3f(uSunColor, sunR, sunG, sunB)
        GLES20.glUniform3f(uSkyAmbient, skyAmbR, skyAmbG, skyAmbB)
        GLES20.glUniform3f(uGroundAmbient, grdAmbR, grdAmbG, grdAmbB)
        GLES20.glUniform3f(uFogColor, horR, horG, horB)
        GLES20.glUniform1f(uFogDensity, quality.fogDensity * (if (isGarage) 0.22f else 1f))
        GLES20.glUniform1f(uNightFactor, nightFactor)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glUniform1f(uTintAmount, 0f)
        GLES20.glUniform2f(uTexScroll, 0f, 0f)

        val activeVeh = sim.worldVehicles.getOrNull(sim.activeVehicleIndex)
        val hlOn = !isGarage && sim.inVehicle && activeVeh != null && (sim.headlightsToggle || nightFactor > 0.45f || sim.map.isInTunnel(activeVeh.x, activeVeh.z))
        GLES20.glUniform1f(uHeadlightOn, if (hlOn) 1f else 0f)
        if (hlOn && activeVeh != null) {
            val fx = sin(activeVeh.yaw); val fz = cos(activeVeh.yaw)
            GLES20.glUniform3f(uHeadlightPos, activeVeh.x + fx * 1.1f, activeVeh.y + 1.0f, activeVeh.z + fz * 1.1f)
            GLES20.glUniform3f(uHeadlightDir, fx, -0.14f, fz)
        }

        if (isGarage) {
            drawGarageShowcase(em, wm, tx)
            return
        }

        // 3. Textured Static Open World Batches
        Matrix.setIdentityM(modelMatrix, 0)
        setModelAndMVP(modelMatrix)

        val streamer = chunks ?: ChunkStreamer(map, desiredChunkRes).also { chunks = it }
        streamer.update(camX, camZ, quality.drawDistance + 100f)

        // Distant mountains: separate far plane and thinner haze, then start depth afresh
        val fogScale = if (map.lodChunks) 0.45f else 1f
        streamer.farMesh?.let { far ->
            Matrix.perspectiveM(farProj, 0, 56f + speedFov, aspect, 5f, 6000f)
            Matrix.multiplyMM(farVp, 0, farProj, 0, viewMatrix, 0)
            GLES20.glUniformMatrix4fv(uMVP, 1, false, farVp, 0)
            GLES20.glUniform1f(uFogDensity, 0.0009f)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            bindNoTex(tx.whiteTex)
            far.draw(aPos, aNormal, aColor, aMat)
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            setModelAndMVP(modelMatrix)
        }
        GLES20.glUniform1f(uFogDensity, quality.fogDensity * fogScale)
        val drawn = streamer.visible(vpMatrix, camX, camY, camZ)

        GLES20.glDisable(GLES20.GL_CULL_FACE)
        bindTex(tx.terrainTex, 0.085f)
        if (map.isClassic) wm.terrainMesh.draw(aPos, aNormal, aColor, aMat)
        drawn.forEach { it.terrain.draw(aPos, aNormal, aColor, aMat) }

        bindTex(tx.asphaltTex, 0.16f)
        if (map.isClassic) wm.roadsMesh.draw(aPos, aNormal, aColor, aMat)
        drawn.forEach { it.roads.draw(aPos, aNormal, aColor, aMat) }

        bindTex(tx.waterTex, 0.06f, 0f, sim.elapsedTime * 0.08f)
        if (map.isClassic) wm.waterMesh.draw(aPos, aNormal, aColor, aMat)
        drawn.forEach { it.water.draw(aPos, aNormal, aColor, aMat) }

        GLES20.glUniform2f(uTexScroll, 0f, 0f)
        bindNoTex(tx.whiteTex)
        if (map.isClassic) wm.foliageMesh.draw(aPos, aNormal, aColor, aMat)
        drawn.forEach { it.trees.draw(aPos, aNormal, aColor, aMat) }
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        bindTex(tx.villageWallTex, 0.16f)
        if (map.isClassic) wm.villageMesh.draw(aPos, aNormal, aColor, aMat)
        drawn.forEach { it.buildings.draw(aPos, aNormal, aColor, aMat) }

        // Moving models of the active map (trucks, wheels, people)
        if (actorMapId != map.id) {
            actorMeshes.values.forEach { it?.delete() }
            actorMeshes.clear()
            actorMapId = map.id
        }
        val actors = map.actors(camX, camZ)
        if (actors.isNotEmpty()) {
            bindNoTex(tx.whiteTex)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            for (actor in actors) {
                val mesh = actorMeshes.getOrPut(actor.mesh) { map.actorMesh(actor.mesh)?.upload() } ?: continue
                setModelAndMVP(actor.matrix)
                mesh.draw(aPos, aNormal, aColor, aMat)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            setModelAndMVP(modelMatrix)
        }

        // Hand-built landmarks, signals and aircraft belong to the original map only.
        if (map.isClassic) {
            bindTex(tx.skyscraperTex, 0.055f)
            wm.skyscrapersMesh.draw(aPos, aNormal, aColor, aMat)
            bindTex(tx.sandstoneTex, 0.14f)
            wm.monumentMesh.draw(aPos, aNormal, aColor, aMat)
            bindTex(tx.concreteTex, 0.14f)
            wm.concreteMesh.draw(aPos, aNormal, aColor, aMat)

            bindNoTex(tx.whiteTex)
            wm.propsEmissiveMesh.draw(aPos, aNormal, aColor, aMat)

            // 4. Dynamic Traffic Signal Lamps
            val xRed = sim.trafficSignalPhase in 7f..10f || sim.trafficSignalPhase in 15f..18f
            for (sig in WorldData.SIGNALS) {
                val isRed = if (sig.axisX) xRed else !xRed
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sig.x + 1.2f, if (isRed) 6.55f else 5.45f, sig.z + 7.2f)
                setModelAndMVP(modelMatrix)
                if (isRed) setTint(0xFF2B2B, 1f) else setTint(0x2EFF5E, 1f)
                wm.signalLampMesh.draw(aPos, aNormal, aColor, aMat)
            }
            setTint(0xFFFFFF, 0f)

            // 5. Sky Airplane & Helicopter with SPINNING Rotor Blades
            val planeA = sim.elapsedTime * 0.14f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cos(planeA) * 95f, 54f, sin(planeA) * 95f - 20f)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees((-planeA).toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 14f, 0f, 0f, 1f)
            setModelAndMVP(modelMatrix)
            wm.airplaneMesh.draw(aPos, aNormal, aColor, aMat)

            val heliA = -sim.elapsedTime * 0.24f + 1.6f
            Matrix.setIdentityM(heliMatrix, 0)
            Matrix.translateM(heliMatrix, 0, 45f + cos(heliA) * 48f, 34f + sin(sim.elapsedTime * 1.4f) * 1.6f, -35f + sin(heliA) * 48f)
            Matrix.rotateM(heliMatrix, 0, Math.toDegrees((-heliA + PI).toDouble()).toFloat(), 0f, 1f, 0f)
            setModelAndMVP(heliMatrix)
            wm.helicopterMesh.draw(aPos, aNormal, aColor, aMat)

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, 1.12f, 0.2f)
            Matrix.rotateM(childMatrix, 0, (sim.elapsedTime * 960f) % 360f, 0f, 1f, 0f)
            Matrix.multiplyMM(modelMatrix, 0, heliMatrix, 0, childMatrix, 0)
            setModelAndMVP(modelMatrix)
            wm.heliRotorMesh.draw(aPos, aNormal, aColor, aMat)
        }

        // 6. Collectible Coins & Active Mission Checkpoint
        for (i in sim.map.coins.indices) {
            if (i in sim.collectedCoins) continue
            val c = sim.map.coins[i]
            val cy = sim.map.driveHeight(c.x, c.z) + 1.25f + sin(sim.elapsedTime * 3.2f + i) * 0.25f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, cy, c.z)
            Matrix.rotateM(modelMatrix, 0, (sim.elapsedTime * 110f + i * 30f) % 360f, 0f, 1f, 0f)
            setModelAndMVP(modelMatrix)
            wm.coinMesh.draw(aPos, aNormal, aColor, aMat)
        }

        val m = sim.activeMission
        if (m != null && sim.checkpointIdx < m.checkpoints.size) {
            val cp = m.checkpoints[sim.checkpointIdx]
            val cy = sim.map.driveHeight(cp.x, cp.z) + 0.1f + sin(sim.elapsedTime * 4f) * 0.25f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cp.x, cy, cp.z)
            Matrix.rotateM(modelMatrix, 0, sim.elapsedTime * 45f, 0f, 1f, 0f)
            setModelAndMVP(modelMatrix)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            wm.checkpointMesh.draw(aPos, aNormal, aColor, aMat)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
        }

        // 7. Drivable World Vehicles (hide rider in cockpit/driver view!)
        val isDriverView = sim.cameraMode.name == "COCKPIT"
        for ((idx, v) in sim.worldVehicles.withIndex()) {
            val isPlayerRiding = sim.inVehicle && idx == sim.activeVehicleIndex
            drawVehicle(
                em, wm, v.spec.style, v.x, v.y, v.z,
                v.yaw, v.pitch, v.roll, v.steerAngle, v.wheelSpin,
                v.colorHex,
                drawRider = isPlayerRiding && v.spec.category == VehicleCategory.BIKE && !isDriverView,
                braking = isPlayerRiding && v.braking,
                length = v.spec.length,
                width = v.spec.width
            )
        }

        // 8. Autonomous Indian Traffic Pool
        val tCount = sim.traffic.size
        for (i in 0 until tCount) {
            if (!sim.trafficActive(i)) continue
            val t = sim.traffic[i]
            drawVehicle(
                em, wm, t.style, t.x, t.y, t.z,
                t.yaw, 0f, 0f, 0f, t.wheelSpin,
                t.colorHex, t.style == VehicleStyle.STREET_BIKE || t.style == VehicleStyle.SCOOTER,
                braking = t.speed < t.cruiseSpeed * 0.45f,
                length = t.length,
                width = t.width
            )
        }

        // 9. Autonomous Animated Sidewalk Pedestrians
        for (ped in sim.pedestrians) {
            drawHuman(
                em.pedTorsoHead, em.pedArm, em.pedLeg,
                ped.x, ped.y, ped.z, ped.yaw,
                sin(ped.walkCycle) * 28f, ped.shirtColorHex
            )
        }

        // 10. On-Foot Player Character (uses real man-slim.glb / character.glb if present!)
        if (!sim.inVehicle) {
            val pGlb = glbPlayer
            if (pGlb != null) {
                val bob = if (sim.playerMoveSpeed > 0.4f) abs(sin(sim.playerWalkCycle)) * 0.06f else 0f
                val sway = if (sim.playerMoveSpeed > 0.4f) sin(sim.playerWalkCycle) * 3.5f else 0f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.playerX, sim.playerY + bob, sim.playerZ)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(sim.playerYaw.toDouble()).toFloat(), 0f, 1f, 0f)
                if (sway != 0f) Matrix.rotateM(modelMatrix, 0, sway, 0f, 0f, 1f)
                setModelAndMVP(modelMatrix)
                setTint(0xFFFFFF, 0f)
                pGlb.draw(aPos, aNormal, aColor, aMat)
            } else {
                val swing = sin(sim.playerWalkCycle) * (if (sim.playerMoveSpeed > 0.4f) 34f else 0f)
                drawHuman(em.playerTorsoHead, em.playerArm, em.playerLeg, sim.playerX, sim.playerY, sim.playerZ, sim.playerYaw, swing, 0x171B22)
            }
        }

        // 11. Slope-Aligned Soft Ground Contact Shadows
        drawAllContactShadows(wm, tx, tCount, nightFactor)
    }

    private fun drawAllContactShadows(wm: WorldMeshes, tx: TextureLibrary, tCount: Int, nightFactor: Float) {
        val ss = shadowShader ?: return
        val strength = (0.58f * (1f - nightFactor * 0.45f)).coerceIn(0.2f, 0.65f)
        ss.use()
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tx.shadowTex)
        GLES20.glUniform1i(ss.uniform("uTex"), 0)
        GLES20.glUniform1f(ss.uniform("uStrength"), strength)

        val suMVP = ss.uniform("uMVP")
        val saPos = ss.attr("aPos")
        val saUV = ss.attr("aUV")

        fun stampShadow(x: Float, y: Float, z: Float, yawRad: Float, sx: Float, sz: Float) {
            val gy = sim.map.driveHeight(x, z) + 0.08f
            val lift = (y - gy).coerceAtLeast(0f)
            if (lift > 6f) return
            val fx = sin(yawRad); val fz = cos(yawRad)
            val rx = cos(yawRad); val rz = -sin(yawRad)
            val hF = sim.map.driveHeight(x + fx * 1.1f, z + fz * 1.1f)
            val hB = sim.map.driveHeight(x - fx * 1.1f, z - fz * 1.1f)
            val hR = sim.map.driveHeight(x + rx * 0.8f, z + rz * 0.8f)
            val hL = sim.map.driveHeight(x - rx * 0.8f, z - rz * 0.8f)
            val pitchDeg = -Math.toDegrees(atan2((hF - hB).toDouble(), 2.2)).toFloat().coerceIn(-30f, 30f)
            val rollDeg = Math.toDegrees(atan2((hR - hL).toDouble(), 1.6)).toFloat().coerceIn(-25f, 25f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, gy, z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
            if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
            if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, 1f, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(suMVP, 1, false, mvpMatrix, 0)
            wm.shadowQuad.draw(saPos, saUV)
        }

        for (v in sim.worldVehicles) {
            val sx = if (v.spec.category == VehicleCategory.BIKE) 1.15f else v.spec.width * 1.25f
            val sz = v.spec.length * 1.18f
            stampShadow(v.x, v.y, v.z, v.yaw, sx, sz)
        }
        for (i in 0 until tCount) {
            if (!sim.trafficActive(i)) continue
            val t = sim.traffic[i]
            stampShadow(t.x, t.y, t.z, t.yaw, t.width * 1.28f, t.length * 1.16f)
        }
        for (ped in sim.pedestrians) {
            stampShadow(ped.x, ped.y, ped.z, ped.yaw, 0.95f, 0.95f)
        }
        if (!sim.inVehicle) {
            stampShadow(sim.playerX, sim.playerY, sim.playerZ, sim.playerYaw, 1.05f, 1.05f)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun drawGarageShowcase(em: EntityMeshes, wm: WorldMeshes, tx: TextureLibrary) {
        bindNoTex(tx.whiteTex)
        Matrix.setIdentityM(modelMatrix, 0)
        setModelAndMVP(modelMatrix)
        setTint(0xFFFFFF, 0f)
        wm.garagePlatformMesh.draw(aPos, aNormal, aColor, aMat)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.05f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.92f, 0.08f, 0.92f)
        setModelAndMVP(modelMatrix)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        wm.checkpointMesh.draw(aPos, aNormal, aColor, aMat)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        drawVehicle(
            em, wm, sim.showcaseSpec.style, 0f, 0.02f, 0f,
            sim.showcaseYaw, 0f, 0f, 8f, sim.elapsedTime * 1.8f, sim.showcaseColorHex, false,
            braking = false, length = sim.showcaseSpec.length, width = sim.showcaseSpec.width
        )

        shadowShader?.let { ss ->
            ss.use()
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tx.shadowTex)
            GLES20.glUniform1i(ss.uniform("uTex"), 0)
            GLES20.glUniform1f(ss.uniform("uStrength"), 0.65f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0.03f, 0f)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(sim.showcaseYaw.toDouble()).toFloat(), 0f, 1f, 0f)
            val sx = if (sim.showcaseSpec.category == VehicleCategory.BIKE) 1.35f else sim.showcaseSpec.width * 1.3f
            Matrix.scaleM(modelMatrix, 0, sx, 1f, sim.showcaseSpec.length * 1.22f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(ss.uniform("uMVP"), 1, false, mvpMatrix, 0)
            wm.shadowQuad.draw(ss.attr("aPos"), ss.attr("aUV"))
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    private fun drawVehicle(
        em: EntityMeshes, wm: WorldMeshes, style: VehicleStyle,
        x: Float, y: Float, z: Float,
        yawRad: Float, pitchDeg: Float, rollDeg: Float,
        steerDeg: Float, wheelSpinRad: Float,
        colorHex: Int, drawRider: Boolean,
        braking: Boolean, length: Float, width: Float
    ) {
        val ms = em.vehicles[style] ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)

        val spinDeg = Math.toDegrees(wheelSpinRad.toDouble()).toFloat()
        val glbVeh = glbVehicles[style]
        if (glbVeh != null) {
            setModelAndMVP(modelMatrix)
            setTint(0xFFFFFF, 0f)
            glbVeh.body.draw(aPos, aNormal, aColor, aMat)

            // Spin & steer each split GLB wheel around its REAL axle pivot!
            for (w in glbVeh.wheels) {
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, w.posX, w.posY, w.posZ)
                if (w.isFront && steerDeg != 0f) {
                    Matrix.rotateM(childMatrix, 0, -steerDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(childMatrix, 0, spinDeg, 1f, 0f, 0f)
                Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, childMatrix, 0)
                setModelAndMVP(wheelMatrix)
                w.mesh.draw(aPos, aNormal, aColor, aMat)
            }
        } else {
            setModelAndMVP(modelMatrix)
            setTint(colorHex, 1f)
            ms.body.draw(aPos, aNormal, aColor, aMat)
            setTint(0xFFFFFF, 0f)

            for ((wIdx, pos) in ms.wheelPositions.withIndex()) {
                val isFront = wIdx in ms.frontWheelSteerIndices
                val wheelMesh = if (!isFront && ms.rearWheel != null) ms.rearWheel else ms.wheel
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, pos.first, pos.second, pos.third)
                if (isFront && steerDeg != 0f) {
                    Matrix.rotateM(childMatrix, 0, -steerDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(childMatrix, 0, spinDeg, 1f, 0f, 0f)
                Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, childMatrix, 0)
                setModelAndMVP(wheelMatrix)
                wheelMesh.draw(aPos, aNormal, aColor, aMat)
            }
        }

        if (drawRider) {
            setModelAndMVP(modelMatrix)
            em.riderOnBike.draw(aPos, aNormal, aColor, aMat)
        }

        if (braking) {
            setTint(0xFF1E1E, 1f)
            val tailZ = -length * 0.485f
            val tailY = if (style == VehicleStyle.BUS || style == VehicleStyle.TRUCK) 0.94f else 0.78f
            val isBike = style in setOf(
                VehicleStyle.SPORTS_BIKE, VehicleStyle.STREET_BIKE,
                VehicleStyle.SUPERBIKE, VehicleStyle.CRUISER_BIKE,
                VehicleStyle.DIRT_BIKE, VehicleStyle.SCOOTER
            )
            val spread = if (isBike) 0f else width * 0.34f
            if (spread == 0f) {
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, 0f, tailY + 0.14f, tailZ)
                Matrix.scaleM(childMatrix, 0, 0.55f, 0.25f, 0.28f)
                Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, childMatrix, 0)
                setModelAndMVP(wheelMatrix)
                wm.signalLampMesh.draw(aPos, aNormal, aColor, aMat)
            } else {
                for (side in floatArrayOf(-spread, spread)) {
                    Matrix.setIdentityM(childMatrix, 0)
                    Matrix.translateM(childMatrix, 0, side, tailY, tailZ)
                    Matrix.scaleM(childMatrix, 0, 0.62f, 0.28f, 0.30f)
                    Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, childMatrix, 0)
                    setModelAndMVP(wheelMatrix)
                    wm.signalLampMesh.draw(aPos, aNormal, aColor, aMat)
                }
            }
            setTint(0xFFFFFF, 0f)
        }
    }

    private fun drawHuman(
        torsoMesh: GpuMesh, armMesh: GpuMesh, legMesh: GpuMesh,
        x: Float, y: Float, z: Float, yawRad: Float, swingDeg: Float, shirtHex: Int
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        setModelAndMVP(modelMatrix)
        setTint(shirtHex, 1f)
        torsoMesh.draw(aPos, aNormal, aColor, aMat)
        drawLimb(armMesh, -0.26f, 1.38f, 0f, swingDeg)
        drawLimb(armMesh, 0.26f, 1.38f, 0f, -swingDeg)
        setTint(0xFFFFFF, 0f)
        drawLimb(legMesh, -0.11f, 0.80f, 0f, -swingDeg)
        drawLimb(legMesh, 0.11f, 0.80f, 0f, swingDeg)
    }

    private fun drawLimb(mesh: GpuMesh, ox: Float, oy: Float, oz: Float, angleDeg: Float) {
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        Matrix.rotateM(childMatrix, 0, angleDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(wheelMatrix, 0, modelMatrix, 0, childMatrix, 0)
        setModelAndMVP(wheelMatrix)
        mesh.draw(aPos, aNormal, aColor, aMat)
    }

    private fun bindTex(texId: Int, scale: Float, scrollU: Float = 0f, scrollV: Float = 0f) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1f(uUseTex, 1f)
        GLES20.glUniform1f(uTexScale, scale)
        GLES20.glUniform2f(uTexScroll, scrollU, scrollV)
    }

    private fun bindNoTex(whiteTex: Int) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, whiteTex)
        GLES20.glUniform1f(uUseTex, 0f)
    }

    private fun setModelAndMVP(m: FloatArray) {
        GLES20.glUniformMatrix4fv(uModel, 1, false, m, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, m, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
    }

    private fun setTint(hex: Int, amount: Float) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        GLES20.glUniform3f(uTintColor, r, g, b)
        GLES20.glUniform1f(uTintAmount, amount)
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    companion object {
        private const val TAG = "IBL3D-Renderer"
        private const val PLAYER_GLB_YAW_FIX = 0f
        private val GLB_YAW_FIX: Map<VehicleStyle, Float> = mapOf(
            VehicleStyle.SPORTS_BIKE to 0f,
            VehicleStyle.STREET_BIKE to 0f,
            VehicleStyle.CRUISER_BIKE to 0f,
            VehicleStyle.DIRT_BIKE to 0f,
            VehicleStyle.SCOOTER to 0f,
            VehicleStyle.SUPERBIKE to 0f,
            VehicleStyle.SEDAN_CAR to 0f,
            VehicleStyle.SUV to 0f,
            VehicleStyle.JEEP to 0f,
            VehicleStyle.BUS to 0f,
            VehicleStyle.TRUCK to 0f,
            VehicleStyle.AUTO_RICKSHAW to 0f
        )
    }
}
