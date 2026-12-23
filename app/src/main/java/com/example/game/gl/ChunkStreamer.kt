package com.example.game.gl

import com.example.game.world.OuterWorld
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.math.*

/** Builds chunk meshes off the GL thread; uploads and frees them on it. */
class ChunkStreamer(private val res: Int) {
    class Gpu(val terrain: GpuMesh, val roads: GpuMesh, val trees: GpuMesh, val water: GpuMesh) {
        fun delete() { terrain.delete(); roads.delete(); trees.delete(); water.delete() }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val done = ConcurrentLinkedQueue<Pair<Pair<Int, Int>, OuterWorld.Chunk>>()
    private val pending = HashSet<Pair<Int, Int>>()
    val loaded = HashMap<Pair<Int, Int>, Gpu>()

    fun update(x: Float, z: Float, radius: Float) {
        val size = OuterWorld.CHUNK
        val n = OuterWorld.CHUNKS_PER_SIDE
        fun dist(k: Pair<Int, Int>): Float {
            val dx = max(0f, max(k.first * size - x, x - (k.first + 1) * size))
            val dz = max(0f, max(k.second * size - z, z - (k.second + 1) * size))
            return sqrt(dx * dx + dz * dz)
        }
        val px = floor(x / size).toInt(); val pz = floor(z / size).toInt()
        val reach = ceil(radius / size).toInt()
        for (i in px - reach..px + reach) for (k in pz - reach..pz + reach) {
            val key = i to k
            if (i < -n || i >= n || k < -n || k >= n || dist(key) > radius) continue
            if (key in loaded || !pending.add(key)) continue
            worker.execute { done.add(key to OuterWorld.buildChunk(i, k, res)) }
        }
        done.poll()?.let { (key, c) ->   // one upload per frame
            pending.remove(key)
            loaded[key] = Gpu(c.terrain.upload(), c.roads.upload(), c.trees.upload(), c.water.upload())
        }
        val it = loaded.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (dist(e.key) > radius + size) { e.value.delete(); it.remove() }
        }
    }

    fun shutdown() { worker.shutdownNow() }
}
