package com.example.game.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Unit XZ plane quad (-0.5..+0.5) with UV coordinates for soft ground contact shadows */
class ShadowQuadMesh {
    private val vboId: Int

    init {
        val data = floatArrayOf(
            // x, y, z, u, v
            -0.5f, 0f, -0.5f, 0f, 0f,
            -0.5f, 0f,  0.5f, 0f, 1f,
             0.5f, 0f,  0.5f, 1f, 1f,
            -0.5f, 0f, -0.5f, 0f, 0f,
             0.5f, 0f,  0.5f, 1f, 1f,
             0.5f, 0f, -0.5f, 1f, 0f
        )
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buf.position(0)
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun draw(aPos: Int, aUV: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        if (aPos >= 0) {
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 20, 0)
        }
        if (aUV >= 0) {
            GLES20.glEnableVertexAttribArray(aUV)
            GLES20.glVertexAttribPointer(aUV, 2, GLES20.GL_FLOAT, false, 20, 12)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun delete() {
        if (vboId != 0) GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }
}
