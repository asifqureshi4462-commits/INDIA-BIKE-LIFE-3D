package com.example.game.world.maps

import com.example.game.gl.CpuMeshData
import com.example.game.world.*

/** A moving model: its mesh name and column-major model matrix. */
class Actor(val mesh: String, val matrix: FloatArray)

/** Everything the simulation, renderer and map screens need from a world. Add new maps to [Maps.ALL]. */
interface GameMap {
    val id: String
    val title: String
    val halfSize: Float
    val chunkSize: Float
    /** True for the original world, which also has hand-built core meshes, traffic and pedestrians. */
    val isClassic: Boolean get() = false

    val spawnX: Float
    val spawnZ: Float
    val spawnYawDeg: Float

    val landmarks: List<MapLandmark>
    val serviceZones: List<ServiceZone> get() = emptyList()
    val parkedVehicles: List<ParkedVehicleSpot> get() = emptyList()
    val coins: List<CoinSpot> get() = emptyList()
    val signals: List<TrafficSignal> get() = emptyList()
    /** Road polylines drawn on the minimap and world map. */
    val routes: List<List<WorldWaypoint>> get() = emptyList()

    /** River and lake outlines drawn on the minimap and world map. */
    val waterways: List<List<WorldWaypoint>> get() = emptyList()
    /** True if distant chunks may use a coarser mesh and hidden chunks may be skipped. */
    val lodChunks: Boolean get() = false
    /** Coarse mesh of the whole map for the skyline, or null. Worker thread only. */
    fun buildFarTerrain(): CpuMeshData? = null

    fun terrainHeight(x: Float, z: Float): Float
    fun driveHeight(x: Float, z: Float): Float = terrainHeight(x, z)
    /** Height under a body that is currently at [y]; lets roads pass over and under terrain. */
    fun driveHeight(x: Float, z: Float, y: Float): Float = driveHeight(x, z)
    fun hitsStatic(x: Float, z: Float, r: Float, y: Float): Boolean = hitsStatic(x, z, r)
    fun isInTunnel(x: Float, z: Float): Boolean = false
    /** Adjusted camera position inside enclosed places, or null. */
    fun constrainCamera(x: Float, y: Float, z: Float): FloatArray? = null
    /** Moving things. All three are called on the simulation (GL) thread. */
    fun updateActors(dt: Float, playerX: Float, playerZ: Float) {}
    fun actors(x: Float, z: Float): List<Actor> = emptyList()
    fun actorMesh(name: String): CpuMeshData? = null
    fun isInDeepWater(x: Float, z: Float): Boolean = false
    /** X direction that pushes a vehicle out of deep water. */
    fun waterPushDir(x: Float): Float = 1f
    fun hitsStatic(x: Float, z: Float, r: Float): Boolean = false
    fun zoneName(x: Float, z: Float): String
    fun nearestRoadPoint(x: Float, z: Float): RoadRespawnPoint
    /** Called on the chunk worker thread; must not touch GL or mutable game state. */
    fun buildChunk(cx: Int, cz: Int, res: Int): OuterWorld.Chunk
}

object Maps {
    val ALL: List<GameMap> = listOf(ClassicIndiaMap, JammuKashmirMap)
    fun byId(id: String): GameMap = ALL.firstOrNull { it.id == id } ?: ClassicIndiaMap
}
