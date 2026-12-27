package com.example.game.gl

import com.example.game.world.OuterWorld
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.*

/** Builds chunk meshes off the GL thread; uploads and frees them on it. */
class ChunkStreamer(val res: Int) {
    class Gpu(
        val terrain: GpuMesh,
        val roads: GpuMesh,
        val trees: GpuMesh,
        val buildings: GpuMesh,
        val water: GpuMesh
    ) {
        fun delete() {
            terrain.delete()
            roads.delete()
            trees.delete()
            buildings.delete()
            water.delete()
        }
    }

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "IBL3D-ChunkWorker").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }
    private val done = ConcurrentLinkedQueue<Pair<Pair<Int, Int>, OuterWorld.Chunk>>()
    private val pending = HashSet<Pair<Int, Int>>()
    @Volatile private var closed = false
    val loaded = HashMap<Pair<Int, Int>, Gpu>()

    fun update(x: Float, z: Float, radius: Float) {
        if (closed) return
        val size = OuterWorld.CHUNK
        val n = OuterWorld.CHUNKS_PER_SIDE
        fun dist(k: Pair<Int, Int>): Float {
            val dx = max(0f, max(k.first * size - x, x - (k.first + 1) * size))
            val dz = max(0f, max(k.second * size - z, z - (k.second + 1) * size))
            return sqrt(dx * dx + dz * dz)
        }
        val px = floor(x / size).toInt()
        val pz = floor(z / size).toInt()
        val reach = ceil(radius / size).toInt()
        for (i in px - reach..px + reach) for (k in pz - reach..pz + reach) {
            val key = i to k
            if (i < -n || i >= n || k < -n || k >= n || dist(key) > radius) continue
            if (key in loaded || !pending.add(key)) continue
            try {
                worker.execute {
                    if (!closed) {
                        done.add(key to OuterWorld.buildChunk(i, k, res))
                    }
                }
            } catch (_: RejectedExecutionException) {
                pending.remove(key)
            }
        }
        done.poll()?.let { (key, c) ->   // one upload per frame to avoid GL stalls
            pending.remove(key)
            if (!closed) {
                loaded[key] = Gpu(
                    terrain = c.terrain.upload(),
                    roads = c.roads.upload(),
                    trees = c.trees.upload(),
                    buildings = c.buildings.upload(),
                    water = c.water.upload()
                )
            }
        }
        val it = loaded.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (dist(e.key) > radius + size) {
                e.value.delete()
                it.remove()
            }
        }
    }

    /** Call on GL thread if GL context is alive to delete GPU buffers and stop worker. */
    fun releaseOnGlThread() {
        loaded.values.forEach { it.delete() }
        loaded.clear()
        shutdown()
    }

    fun shutdown() {
        closed = true
        pending.clear()
        done.clear()
        worker.shutdownNow()
    }
}
