package com.example.game.world.maps

import com.example.game.world.*

/** The original world. Only delegates: WorldData, OuterWorld and Town are unchanged. */
object ClassicIndiaMap : GameMap {
    override val id = "india_classic"
    override val title = "India Roads"
    override val halfSize = OuterWorld.HALF
    override val chunkSize = OuterWorld.CHUNK
    override val isClassic = true
    override val spawnX = 0f
    override val spawnZ = 14f
    override val spawnYawDeg = 180f
    override val landmarks get() = WorldData.LANDMARKS
    override val serviceZones get() = WorldData.SERVICE_ZONES
    override val parkedVehicles get() = WorldData.PARKED_VEHICLES
    override val coins get() = WorldData.COINS
    override val signals get() = WorldData.SIGNALS

    override fun terrainHeight(x: Float, z: Float) = WorldData.getTerrainHeight(x, z)
    override fun driveHeight(x: Float, z: Float) = WorldData.getDriveHeight(x, z)
    override fun isInDeepWater(x: Float, z: Float) = WorldData.isInDeepWater(x, z)
    override fun waterPushDir(x: Float) = if (x > WorldData.RIVER_CENTER_X) 1f else -1f
    override fun zoneName(x: Float, z: Float) = WorldData.getZoneName(x, z)
    override fun nearestRoadPoint(x: Float, z: Float) = WorldData.findNearestRoadPoint(x, z)
    override fun buildChunk(cx: Int, cz: Int, res: Int) = OuterWorld.buildChunk(cx, cz, res)

    override fun hitsStatic(x: Float, z: Float, r: Float): Boolean {
        if (!OuterWorld.isCore(x, z) && OuterWorld.hitsTree(x, z, r)) return true
        if (Town.hits(x, z, r) || Town.hitsStand(x, z, r)) return true
        return WorldData.COLLIDERS.any { c ->
            x + r > c.minX && x - r < c.maxX && z + r > c.minZ && z - r < c.maxZ
        }
    }
}
