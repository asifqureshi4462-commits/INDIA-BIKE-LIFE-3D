package com.example.game.gl

import com.example.game.world.OuterWorld
import com.example.game.world.maps.GameMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.*

/** Builds chunk meshes off the GL thread; uploads and frees them on it. */
class ChunkStreamer(val map: GameMap, val res: Int) {
    class Gpu(
        val terrain: GpuMesh,
        val roads: GpuMesh,
        val trees: GpuMesh,
        val buildings: GpuMesh,
        val water: GpuMesh,
        val res: Int,
        /** min x, y, z then max x, y, z of everything in the chunk. */
        val box: FloatArray
    ) {
        fun delete() {
            terrain.delete()
            roads.delete()
            trees.delete()
            buildings.delete()
            water.delete()
        }
    }

    private class Built(val key: Pair<Int, Int>, val chunk: OuterWorld.Chunk, val res: Int)

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "IBL3D-ChunkWorker").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }
    private val done = ConcurrentLinkedQueue<Built>()
    private val pending = HashSet<Pair<Int, Int>>()
    @Volatile private var closed = false
    val loaded = HashMap<Pair<Int, Int>, Gpu>()

    @Volatile private var farCpu: CpuMeshData? = null
    private var farRequested = false
    var farMesh: GpuMesh? = null
        private set

    private val hidden = HashSet<Pair<Int, Int>>()
    private var cullX = Float.MAX_VALUE
    private var cullY = 0f
    private var cullZ = 0f
    private var cullCount = -1

    private fun dist(k: Pair<Int, Int>, x: Float, z: Float): Float {
        val size = map.chunkSize
        val dx = max(0f, max(k.first * size - x, x - (k.first + 1) * size))
        val dz = max(0f, max(k.second * size - z, z - (k.second + 1) * size))
        return sqrt(dx * dx + dz * dz)
    }

    /** Mesh resolution for a chunk this far away. The gap between the limits stops flicker. */
    private fun wantedRes(d: Float, current: Int?): Int {
        if (!map.lodChunks) return res
        val low = max(10, res / 2)
        return when {
            d < 150f -> res
            d > 230f -> low
            else -> current ?: res
        }
    }

    fun update(x: Float, z: Float, radius: Float) {
        if (closed) return
        val size = map.chunkSize
        val n = (map.halfSize / size).roundToInt()
        if (map.lodChunks && !farRequested) {
            farRequested = true
            submit { farCpu = map.buildFarTerrain() }
        }
        farCpu?.let { farMesh = it.upload(); farCpu = null }

        val px = floor(x / size).toInt()
        val pz = floor(z / size).toInt()
        val reach = ceil(radius / size).toInt()
        // Nearest chunks first, and only a short queue so that fast travel never waits on stale work.
        val wanted = ArrayList<Pair<Int, Int>>()
        for (i in px - reach..px + reach) for (k in pz - reach..pz + reach) {
            val key = i to k
            val d = dist(key, x, z)
            if (i < -n || i >= n || k < -n || k >= n || d > radius) continue
            val current = loaded[key]?.res
            if (key !in pending && current != wantedRes(d, current)) wanted.add(key)
        }
        wanted.sortBy { dist(it, x, z) }
        for (key in wanted) {
            if (pending.size >= MAX_PENDING) break
            val target = wantedRes(dist(key, x, z), loaded[key]?.res)
            pending.add(key)
            if (!submit { done.add(Built(key, map.buildChunk(key.first, key.second, target), target)) }) pending.remove(key)
        }
        done.poll()?.let { b ->   // one upload per frame to avoid GL stalls
            pending.remove(b.key)
            if (!closed) {
                val c = b.chunk
                val box = bounds(b.key, c)
                loaded.put(
                    b.key,
                    Gpu(c.terrain.upload(), c.roads.upload(), c.trees.upload(), c.buildings.upload(), c.water.upload(), b.res, box)
                )?.delete()
                cullCount = -1
            }
        }
        val it = loaded.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (dist(e.key, x, z) > radius + size) {
                e.value.delete()
                it.remove()
                cullCount = -1
            }
        }
    }

    private fun submit(job: () -> Unit): Boolean = try {
        worker.execute { if (!closed) job() }
        true
    } catch (_: RejectedExecutionException) {
        false
    }

    /**
     * Chunks worth drawing from this camera. [vp] is the column-major view-projection matrix.
     * Chunks outside the view, or wholly behind a ridge, are skipped.
     */
    fun visible(vp: FloatArray, x: Float, y: Float, z: Float): List<Gpu> {
        if (!map.lodChunks) return loaded.values.toList()
        if (cullCount != loaded.size || abs(x - cullX) + abs(y - cullY) + abs(z - cullZ) > 4f) {
            hidden.clear()
            for ((key, gpu) in loaded) if (dist(key, x, z) > 120f && behindRidge(key, gpu.box[4], x, y, z)) hidden.add(key)
            cullX = x; cullY = y; cullZ = z; cullCount = loaded.size
        }
        return loaded.entries.filter { (key, g) -> key !in hidden && inView(vp, g.box) }.map { it.value }
    }

    /** Structures can reach past the chunk edge, so measure the real geometry. */
    private fun bounds(key: Pair<Int, Int>, c: OuterWorld.Chunk): FloatArray {
        val s = map.chunkSize
        val box = floatArrayOf(key.first * s, Float.MAX_VALUE, key.second * s, (key.first + 1) * s, -Float.MAX_VALUE, (key.second + 1) * s)
        for (mesh in listOf(c.terrain, c.roads, c.trees, c.buildings, c.water)) {
            val d = mesh.data
            for (i in d.indices step GpuMesh.FLOATS_PER_VERTEX) for (a in 0..2) {
                box[a] = min(box[a], d[i + a]); box[a + 3] = max(box[a + 3], d[i + a])
            }
        }
        return box
    }

    internal fun inView(vp: FloatArray, box: FloatArray): Boolean {
        for (axis in 0..2) for (sign in intArrayOf(1, -1)) {
            val a = vp[3] + sign * vp[axis]
            val b = vp[7] + sign * vp[4 + axis]
            val c = vp[11] + sign * vp[8 + axis]
            val d = vp[15] + sign * vp[12 + axis]
            // Corner of the box furthest along the plane normal
            val px = if (a > 0) box[3] else box[0]
            val py = if (b > 0) box[4] else box[1]
            val pz = if (c > 0) box[5] else box[2]
            if (a * px + b * py + c * pz + d < 0f) return false
        }
        return true
    }

    /** True only if the ground blocks the sight line to every sampled point on top of the chunk. */
    private fun behindRidge(key: Pair<Int, Int>, top: Float, x: Float, y: Float, z: Float): Boolean {
        for (i in 0..4) for (k in 0..4) {
            val tx = (key.first + i / 4f) * map.chunkSize
            val tz = (key.second + k / 4f) * map.chunkSize
            val steps = (hypot(tx - x, tz - z) / 20f).toInt()
            var blocked = false
            for (s in 1 until steps) {
                val t = s.toFloat() / steps
                if (map.terrainHeight(x + (tx - x) * t, z + (tz - z) * t) > y + (top - y) * t + 6f) { blocked = true; break }
            }
            if (!blocked) return false
        }
        return true
    }

    private companion object { const val MAX_PENDING = 4 }

    /** Call on GL thread if GL context is alive to delete GPU buffers and stop worker. */
    fun releaseOnGlThread() {
        loaded.values.forEach { it.delete() }
        loaded.clear()
        farMesh?.delete()
        farMesh = null
        shutdown()
    }

    fun shutdown() {
        closed = true
        pending.clear()
        done.clear()
        farCpu = null
        worker.shutdownNow()
    }
}
