package com.example.game.world.maps

import com.example.game.gl.CpuMeshData
import com.example.game.gl.MeshBuilder
import java.io.DataInputStream

/** Optimised copies of the owner's models. Ten floats per vertex: position, normal, colour, shine. */
internal object JkAssets {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, FloatArray>()

    fun raw(name: String): FloatArray = cache.getOrPut(name) {
        val bytes = JkAssets::class.java.getResourceAsStream("/jk/$name.bin")!!.use { it.readBytes() }
        val input = DataInputStream(bytes.inputStream())
        FloatArray(bytes.size / 4) { input.readFloat() }
    }

    /** Adds a model turned so that its x axis points along (ax, az). */
    fun place(m: MeshBuilder, name: String, x: Float, y: Float, z: Float, ax: Float = 1f, az: Float = 0f) {
        val d = raw(name)
        for (i in d.indices step 10) m.addVertex(
            x + ax * d[i] - az * d[i + 2], y + d[i + 1], z + az * d[i] + ax * d[i + 2],
            ax * d[i + 3] - az * d[i + 5], d[i + 4], az * d[i + 3] + ax * d[i + 5],
            d[i + 6], d[i + 7], d[i + 8], 0f, d[i + 9], 0f
        )
    }

    fun mesh(name: String): CpuMeshData = MeshBuilder().also { place(it, name, 0f, 0f, 0f) }.buildCpu()
}
