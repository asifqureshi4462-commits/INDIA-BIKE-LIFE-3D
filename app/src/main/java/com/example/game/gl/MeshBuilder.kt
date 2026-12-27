package com.example.game.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout (12 floats = 48 bytes per vertex):
 * pos.xyz (0..2), normal.xyz (3..5), color.rgba (6..9), mat(gloss/spec, emissive) (10..11)
 * color.a = 1.0 marks paintable tintable panels for vehicle color customization.
 */
class CpuMeshData(val data: FloatArray, val vertexCount: Int) {
    fun upload(): GpuMesh = GpuMesh(data, vertexCount)
}

class GpuMesh(data: FloatArray, val vertexCount: Int) {
    val vboId: Int

    init {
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

    fun draw(aPos: Int, aNormal: Int, aColor: Int, aMat: Int) {
        if (vertexCount <= 0 || vboId == 0) return
        val stride = STRIDE_BYTES
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        if (aPos >= 0) {
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        }
        if (aNormal >= 0) {
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        }
        if (aColor >= 0) {
            GLES20.glEnableVertexAttribArray(aColor)
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 6 * 4)
        }
        if (aMat >= 0) {
            GLES20.glEnableVertexAttribArray(aMat)
            GLES20.glVertexAttribPointer(aMat, 2, GLES20.GL_FLOAT, false, stride, 10 * 4)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun delete() {
        if (vboId != 0) GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 12
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

/** Smooth 2D cross-section ring for lofted organic/automotive bodies along Z axis */
data class LoftSection(
    val z: Float,
    val yCenter: Float,
    val halfW: Float,
    val halfH: Float,
    val roundness: Float = 0.65f, // 0 = boxy, 1 = pure ellipse
    val topPinch: Float = 1.0f    // narrower top for aerodynamic cabins/tanks
)

class MeshBuilder(initialFloats: Int = 12288) {
    private var data = FloatArray(initialFloats)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            val newCap = maxOf(data.size * 2, size + extra + 4096)
            data = data.copyOf(newCap)
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        paintable: Float = 0f,
        spec: Float = 0.1f,
        emissive: Float = 0f
    ) {
        ensure(12)
        val i = size
        data[i] = x; data[i + 1] = y; data[i + 2] = z
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz
        data[i + 6] = r; data[i + 7] = g; data[i + 8] = b; data[i + 9] = paintable
        data[i + 10] = spec; data[i + 11] = emissive
        size += 12
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        paintable: Float = 0f,
        spec: Float = 0.1f,
        emissive: Float = 0f
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, paintable, spec, emissive)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, paintable, spec, emissive)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, paintable, spec, emissive)
    }

    fun addSmoothQuad(
        x1: Float, y1: Float, z1: Float, n1x: Float, n1y: Float, n1z: Float,
        x2: Float, y2: Float, z2: Float, n2x: Float, n2y: Float, n2z: Float,
        x3: Float, y3: Float, z3: Float, n3x: Float, n3y: Float, n3z: Float,
        x4: Float, y4: Float, z4: Float, n4x: Float, n4y: Float, n4z: Float,
        r: Float, g: Float, b: Float,
        paintable: Float, spec: Float, emissive: Float
    ) {
        addVertex(x1, y1, z1, n1x, n1y, n1z, r, g, b, paintable, spec, emissive)
        addVertex(x2, y2, z2, n2x, n2y, n2z, r, g, b, paintable, spec, emissive)
        addVertex(x3, y3, z3, n3x, n3y, n3z, r, g, b, paintable, spec, emissive)
        addVertex(x1, y1, z1, n1x, n1y, n1z, r, g, b, paintable, spec, emissive)
        addVertex(x3, y3, z3, n3x, n3y, n3z, r, g, b, paintable, spec, emissive)
        addVertex(x4, y4, z4, n4x, n4y, n4z, r, g, b, paintable, spec, emissive)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        hex: Int,
        paintable: Float = 0f,
        spec: Float = 0.1f,
        emissive: Float = 0f
    ) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, paintable, spec, emissive)
        addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, paintable, spec, emissive)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        hex: Int,
        paintable: Float = 0f,
        spec: Float = 0.15f,
        emissive: Float = 0f
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, hex, paintable, spec, emissive)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, hex, paintable, spec, emissive)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, hex, paintable, spec, emissive)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, hex, paintable, spec, emissive)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, hex, paintable, spec, emissive)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, hex, paintable, spec, emissive)
    }

    fun addRotatedBoxY(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        yawRad: Float,
        hex: Int,
        paintable: Float = 0f,
        spec: Float = 0.15f,
        emissive: Float = 0f
    ) {
        val c = cos(yawRad); val s = sin(yawRad)
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        fun px(lx: Float, lz: Float) = cx + lx * c + lz * s
        fun pz(lx: Float, lz: Float) = cz - lx * s + lz * c
        val p0x = px(-hx, hz); val p0z = pz(-hx, hz)
        val p1x = px(hx, hz); val p1z = pz(hx, hz)
        val p2x = px(hx, -hz); val p2z = pz(hx, -hz)
        val p3x = px(-hx, -hz); val p3z = pz(-hx, -hz)
        val y0 = cy - hy; val y1 = cy + hy
        addQuad(p0x, y0, p0z, p1x, y0, p1z, p1x, y1, p1z, p0x, y1, p0z, hex, paintable, spec, emissive)
        addQuad(p2x, y0, p2z, p3x, y0, p3z, p3x, y1, p3z, p2x, y1, p2z, hex, paintable, spec, emissive)
        addQuad(p3x, y0, p3z, p0x, y0, p0z, p0x, y1, p0z, p3x, y1, p3z, hex, paintable, spec, emissive)
        addQuad(p1x, y0, p1z, p2x, y0, p2z, p2x, y1, p2z, p1x, y1, p1z, hex, paintable, spec, emissive)
        addQuad(p0x, y1, p0z, p1x, y1, p1z, p2x, y1, p2z, p3x, y1, p3z, hex, paintable, spec, emissive)
        addQuad(p3x, y0, p3z, p2x, y0, p2z, p1x, y0, p1z, p0x, y0, p0z, hex, paintable, spec, emissive)
    }

    /** Smooth curved ellipsoid with vertex normals for realistic organic heads, torsos, tanks, and foliage */
    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        hex: Int,
        stacks: Int = 10,
        slices: Int = 14,
        paintable: Float = 0f,
        spec: Float = 0.25f,
        emissive: Float = 0f
    ) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        for (i in 0 until stacks) {
            val v0 = (-0.5f + i.toFloat() / stacks) * PI.toFloat()
            val v1 = (-0.5f + (i + 1).toFloat() / stacks) * PI.toFloat()
            val cv0 = cos(v0); val sv0 = sin(v0)
            val cv1 = cos(v1); val sv1 = sin(v1)
            for (j in 0 until slices) {
                val u0 = (j.toFloat() / slices) * 2f * PI.toFloat()
                val u1 = ((j + 1).toFloat() / slices) * 2f * PI.toFloat()
                val cu0 = cos(u0); val su0 = sin(u0)
                val cu1 = cos(u1); val su1 = sin(u1)

                val n1x = cv0 * cu0; val n1y = sv0; val n1z = cv0 * su0
                val n2x = cv0 * cu1; val n2y = sv0; val n2z = cv0 * su1
                val n3x = cv1 * cu1; val n3y = sv1; val n3z = cv1 * su1
                val n4x = cv1 * cu0; val n4y = sv1; val n4z = cv1 * su0

                addSmoothQuad(
                    cx + n1x * rx, cy + n1y * ry, cz + n1z * rz, n1x, n1y, n1z,
                    cx + n4x * rx, cy + n4y * ry, cz + n4z * rz, n4x, n4y, n4z,
                    cx + n3x * rx, cy + n3y * ry, cz + n3z * rz, n3x, n3y, n3z,
                    cx + n2x * rx, cy + n2y * ry, cz + n2z * rz, n2x, n2y, n2z,
                    r, g, b, paintable, spec, emissive
                )
            }
        }
    }

    /** Smooth tapered limb/tube segment connecting (x0,y0,z0) -> (x1,y1,z1) with rounded joint caps */
    fun addTube(
        x0: Float, y0: Float, z0: Float, r0: Float,
        x1: Float, y1: Float, z1: Float, r1: Float,
        hex: Int,
        segments: Int = 10,
        paintable: Float = 0f,
        spec: Float = 0.25f,
        emissive: Float = 0f,
        capped: Boolean = true
    ) {
        val cr = ((hex shr 16) and 0xFF) / 255f
        val cg = ((hex shr 8) and 0xFF) / 255f
        val cb = (hex and 0xFF) / 255f

        var dx = x1 - x0; var dy = y1 - y0; var dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        dx /= len; dy /= len; dz /= len

        // Orthonormal basis (t1, t2) perpendicular to axis d
        val ax = if (abs(dy) < 0.9f) 0f else 1f
        val ay = if (abs(dy) < 0.9f) 1f else 0f
        var t1x = dy * 0f - dz * ay
        var t1y = dz * ax - dx * 0f
        var t1z = dx * ay - dy * ax
        val l1 = sqrt(t1x * t1x + t1y * t1y + t1z * t1z).coerceAtLeast(1e-5f)
        t1x /= l1; t1y /= l1; t1z /= l1
        val t2x = dy * t1z - dz * t1y
        val t2y = dz * t1x - dx * t1z
        val t2z = dx * t1y - dy * t1x

        val slopeTilt = (r0 - r1) / len
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val r0x = t1x * cos(a0) + t2x * sin(a0)
            val r0y = t1y * cos(a0) + t2y * sin(a0)
            val r0z = t1z * cos(a0) + t2z * sin(a0)
            val r1x = t1x * cos(a1) + t2x * sin(a1)
            val r1y = t1y * cos(a1) + t2y * sin(a1)
            val r1z = t1z * cos(a1) + t2z * sin(a1)

            // Tilt normals accurately when tube tapers (e.g., arms, forks, exhausts)
            var n0x = r0x + dx * slopeTilt; var n0y = r0y + dy * slopeTilt; var n0z = r0z + dz * slopeTilt
            val ln0 = sqrt(n0x * n0x + n0y * n0y + n0z * n0z).coerceAtLeast(1e-5f)
            n0x /= ln0; n0y /= ln0; n0z /= ln0

            var n1x = r1x + dx * slopeTilt; var n1y = r1y + dy * slopeTilt; var n1z = r1z + dz * slopeTilt
            val ln1 = sqrt(n1x * n1x + n1y * n1y + n1z * n1z).coerceAtLeast(1e-5f)
            n1x /= ln1; n1y /= ln1; n1z /= ln1

            addSmoothQuad(
                x0 + r0x * r0, y0 + r0y * r0, z0 + r0z * r0, n0x, n0y, n0z,
                x1 + r0x * r1, y1 + r0y * r1, z1 + r0z * r1, n0x, n0y, n0z,
                x1 + r1x * r1, y1 + r1y * r1, z1 + r1z * r1, n1x, n1y, n1z,
                x0 + r1x * r0, y0 + r1y * r0, z0 + r1z * r0, n1x, n1y, n1z,
                cr, cg, cb, paintable, spec, emissive
            )
        }
        if (capped) {
            addEllipsoid(x0, y0, z0, r0, r0, r0, hex, 5, segments, paintable, spec, emissive)
            addEllipsoid(x1, y1, z1, r1, r1, r1, hex, 5, segments, paintable, spec, emissive)
        }
    }

    /**
     * Sculpted automotive/motorcycle body lofted along Z with REAL surface & slope normals!
     * Boxy sections (low roundness) keep crisp flat panels instead of pillowy balloon shading,
     * while curved sections (high roundness) get smooth reflections including accurate Z-slope.
     */
    fun addLoftZ(
        sections: List<LoftSection>,
        hex: Int,
        ringSegs: Int = 16,
        paintable: Float = 1f,
        spec: Float = 0.85f,
        emissive: Float = 0.03f,
        xOffset: Float = 0f
    ) {
        if (sections.size < 2) return
        val cr = ((hex shr 16) and 0xFF) / 255f
        val cg = ((hex shr 8) and 0xFF) / 255f
        val cb = (hex and 0xFF) / 255f

        fun ringPoint(sec: LoftSection, a: Float): FloatArray {
            val c = cos(a); val s = sin(a)
            val exp = 1f - sec.roundness * 0.55f // superellipse exponent for automotive curvature
            val sx = if (c >= 0f) 1f else -1f
            val sy = if (s >= 0f) 1f else -1f
            val rx = sx * abs(c).toDouble().pow(exp.toDouble()).toFloat()
            val ry = sy * abs(s).toDouble().pow(exp.toDouble()).toFloat()
            val pinch = if (ry > 0f) (1f - (1f - sec.topPinch) * ry) else 1f
            val px = xOffset + rx * sec.halfW * pinch
            val py = sec.yCenter + ry * sec.halfH
            return floatArrayOf(px, py, sec.z, c, s)
        }

        fun normalize3(x: Float, y: Float, z: Float): FloatArray {
            val l = sqrt(x * x + y * y + z * z)
            return if (l > 1e-5f) floatArrayOf(x / l, y / l, z / l) else floatArrayOf(0f, 1f, 0f)
        }

        for (i in 0 until sections.size - 1) {
            val s0 = sections[i]; val s1 = sections[i + 1]
            val avgRound = (s0.roundness + s1.roundness) * 0.5f
            // Sharp flat normals for boxy cargo/buses; smooth blended normals for rounded cars/bikes
            val smoothBlend = ((avgRound - 0.45f) / 0.45f).coerceIn(0f, 1f)

            for (j in 0 until ringSegs) {
                val a0 = (j.toFloat() / ringSegs) * 2f * PI.toFloat()
                val a1 = ((j + 1).toFloat() / ringSegs) * 2f * PI.toFloat()
                val p00 = ringPoint(s0, a0); val p01 = ringPoint(s0, a1)
                val p11 = ringPoint(s1, a1); val p10 = ringPoint(s1, a0)

                // Exact outward quad face normal (includes real hood/windshield/fairing Z slope!)
                val ux = p01[0] - p00[0]; val uy = p01[1] - p00[1]; val uz = p01[2] - p00[2]
                val vx = p10[0] - p00[0]; val vy = p10[1] - p00[1]; val vz = p10[2] - p00[2]
                val fn = normalize3(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)

                val n0 = if (smoothBlend > 0.05f) {
                    val sn = normalize3(p00[3], p00[4], fn[2])
                    normalize3(fn[0] + (sn[0] - fn[0]) * smoothBlend, fn[1] + (sn[1] - fn[1]) * smoothBlend, fn[2] + (sn[2] - fn[2]) * smoothBlend)
                } else fn
                val n1 = if (smoothBlend > 0.05f) {
                    val sn = normalize3(p01[3], p01[4], fn[2])
                    normalize3(fn[0] + (sn[0] - fn[0]) * smoothBlend, fn[1] + (sn[1] - fn[1]) * smoothBlend, fn[2] + (sn[2] - fn[2]) * smoothBlend)
                } else fn

                addSmoothQuad(
                    p00[0], p00[1], p00[2], n0[0], n0[1], n0[2],
                    p01[0], p01[1], p01[2], n1[0], n1[1], n1[2],
                    p11[0], p11[1], p11[2], n1[0], n1[1], n1[2],
                    p10[0], p10[1], p10[2], n0[0], n0[1], n0[2],
                    cr, cg, cb, paintable, spec, emissive
                )
            }
        }
        // Cap both ends cleanly with exact flat -Z / +Z normals
        val first = sections.first()
        for (j in 0 until ringSegs) {
            val a0 = (j.toFloat() / ringSegs) * 2f * PI.toFloat()
            val a1 = ((j + 1).toFloat() / ringSegs) * 2f * PI.toFloat()
            val p0 = ringPoint(first, a0); val p1 = ringPoint(first, a1)
            addVertex(xOffset, first.yCenter, first.z, 0f, 0f, -1f, cr, cg, cb, paintable, spec, emissive)
            addVertex(p1[0], p1[1], p1[2], 0f, 0f, -1f, cr, cg, cb, paintable, spec, emissive)
            addVertex(p0[0], p0[1], p0[2], 0f, 0f, -1f, cr, cg, cb, paintable, spec, emissive)
        }
        val last = sections.last()
        for (j in 0 until ringSegs) {
            val a0 = (j.toFloat() / ringSegs) * 2f * PI.toFloat()
            val a1 = ((j + 1).toFloat() / ringSegs) * 2f * PI.toFloat()
            val p0 = ringPoint(last, a0); val p1 = ringPoint(last, a1)
            addVertex(xOffset, last.yCenter, last.z, 0f, 0f, 1f, cr, cg, cb, paintable, spec, emissive)
            addVertex(p0[0], p0[1], p0[2], 0f, 0f, 1f, cr, cg, cb, paintable, spec, emissive)
            addVertex(p1[0], p1[1], p1[2], 0f, 0f, 1f, cr, cg, cb, paintable, spec, emissive)
        }
    }

    fun addCylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        rBottom: Float, rTop: Float,
        segments: Int,
        hex: Int,
        paintable: Float = 0f,
        spec: Float = 0.1f,
        emissive: Float = 0f,
        capTop: Boolean = true,
        capBottom: Boolean = false
    ) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        val dy = (y1 - y0).coerceAtLeast(1e-5f)
        val dr = rBottom - rTop
        val invLen = 1f / sqrt(dy * dy + dr * dr)
        val nRad = dy * invLen
        val nY = dr * invLen

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val bx0 = cx + c0 * rBottom; val bz0 = cz + s0 * rBottom
            val bx1 = cx + c1 * rBottom; val bz1 = cz + s1 * rBottom
            val tx0 = cx + c0 * rTop; val tz0 = cz + s0 * rTop
            val tx1 = cx + c1 * rTop; val tz1 = cz + s1 * rTop
            addSmoothQuad(
                bx0, y0, bz0, c0 * nRad, nY, s0 * nRad,
                tx0, y1, tz0, c0 * nRad, nY, s0 * nRad,
                tx1, y1, tz1, c1 * nRad, nY, s1 * nRad,
                bx1, y0, bz1, c1 * nRad, nY, s1 * nRad,
                r, g, b, paintable, spec, emissive
            )
            if (capTop && rTop > 0.001f) {
                addVertex(cx, y1, cz, 0f, 1f, 0f, r, g, b, paintable, spec, emissive)
                addVertex(tx1, y1, tz1, 0f, 1f, 0f, r, g, b, paintable, spec, emissive)
                addVertex(tx0, y1, tz0, 0f, 1f, 0f, r, g, b, paintable, spec, emissive)
            }
            if (capBottom && rBottom > 0.001f) {
                addVertex(cx, y0, cz, 0f, -1f, 0f, r, g, b, paintable, spec, emissive)
                addVertex(bx0, y0, bz0, 0f, -1f, 0f, r, g, b, paintable, spec, emissive)
                addVertex(bx1, y0, bz1, 0f, -1f, 0f, r, g, b, paintable, spec, emissive)
            }
        }
    }

    /** High-detail curved rubber tire with rounded profile, multi-spoke alloy rim, and brake disc */
    fun addWheelX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float,
        segments: Int = 20,
        tireHex: Int = 0x16191F,
        rimHex: Int = 0xC8D2DE
    ) {
        val hw = width * 0.5f
        val tr = ((tireHex shr 16) and 0xFF) / 255f
        val tg = ((tireHex shr 8) and 0xFF) / 255f
        val tb = (tireHex and 0xFF) / 255f
        val rr = ((rimHex shr 16) and 0xFF) / 255f
        val rg = ((rimHex shr 8) and 0xFF) / 255f
        val rb = (rimHex and 0xFF) / 255f

        val rimR = radius * 0.64f
        val shoulderR = radius * 0.94f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val y0 = cy + c0 * radius; val z0 = cz + s0 * radius
            val y1 = cy + c1 * radius; val z1 = cz + s1 * radius
            val sy0 = cy + c0 * shoulderR; val sz0 = cz + s0 * shoulderR
            val sy1 = cy + c1 * shoulderR; val sz1 = cz + s1 * shoulderR
            val ry0 = cy + c0 * rimR; val rz0 = cz + s0 * rimR
            val ry1 = cy + c1 * rimR; val rz1 = cz + s1 * rimR

            // Smooth rounded rubber tread + beveled shoulders
            addSmoothQuad(cx - hw * 0.72f, y0, z0, 0f, c0, s0, cx + hw * 0.72f, y0, z0, 0f, c0, s0, cx + hw * 0.72f, y1, z1, 0f, c1, s1, cx - hw * 0.72f, y1, z1, 0f, c1, s1, tr, tg, tb, 0f, 0.12f, 0f)
            addSmoothQuad(cx - hw, sy0, sz0, -0.6f, c0 * 0.8f, s0 * 0.8f, cx - hw * 0.72f, y0, z0, -0.2f, c0, s0, cx - hw * 0.72f, y1, z1, -0.2f, c1, s1, cx - hw, sy1, sz1, -0.6f, c1 * 0.8f, s1 * 0.8f, tr, tg, tb, 0f, 0.12f, 0f)
            addSmoothQuad(cx + hw * 0.72f, y0, z0, 0.2f, c0, s0, cx + hw, sy0, sz0, 0.6f, c0 * 0.8f, s0 * 0.8f, cx + hw, sy1, sz1, 0.6f, c1 * 0.8f, s1 * 0.8f, cx + hw * 0.72f, y1, z1, 0.2f, c1, s1, tr, tg, tb, 0f, 0.12f, 0f)

            // Sidewalls
            addTri(cx - hw, ry0, rz0, cx - hw, sy0, sz0, cx - hw, sy1, sz1, tr * 1.15f, tg * 1.15f, tb * 1.15f, 0f, 0.14f, 0f)
            addTri(cx - hw, ry0, rz0, cx - hw, sy1, sz1, cx - hw, ry1, rz1, tr * 1.15f, tg * 1.15f, tb * 1.15f, 0f, 0.14f, 0f)
            addTri(cx + hw, ry0, rz0, cx + hw, sy1, sz1, cx + hw, sy0, sz0, tr * 1.15f, tg * 1.15f, tb * 1.15f, 0f, 0.14f, 0f)
            addTri(cx + hw, ry0, rz0, cx + hw, ry1, rz1, cx + hw, sy1, sz1, tr * 1.15f, tg * 1.15f, tb * 1.15f, 0f, 0.14f, 0f)

            // Recessed alloy spokes with dark hub cavity contrast
            val spoke = if (i % 2 == 0) 1.0f else 0.22f
            addTri(cx - hw * 0.85f, cy, cz, cx - hw * 0.92f, ry0, rz0, cx - hw * 0.92f, ry1, rz1, rr * spoke, rg * spoke, rb * spoke, 0f, 0.86f, 0.02f)
            addTri(cx + hw * 0.85f, cy, cz, cx + hw * 0.92f, ry1, rz1, cx + hw * 0.92f, ry0, rz0, rr * spoke, rg * spoke, rb * spoke, 0f, 0.86f, 0.02f)
        }
        // Metallic brake rotor disc accent
        addEllipsoid(cx + hw * 0.7f, cy, cz, 0.02f, rimR * 0.6f, rimR * 0.6f, 0xD2D8E0, 6, 12, 0f, 0.9f, 0f)
    }

    /** Organic multi-clustered branching tree with natural desaturated foliage tones */
    fun addTree(x: Float, y: Float, z: Float, height: Float, crownHex: Int, trunkHex: Int = 0x563B27) {
        addTube(x, y, z, 0.36f, x + 0.14f, y + height * 0.48f, z - 0.1f, 0.19f, trunkHex, 6, 0f, 0.04f, 0f, capped = false)
        addTube(x + 0.08f, y + height * 0.32f, z, 0.16f, x + 1.45f, y + height * 0.60f, z + 0.85f, 0.08f, trunkHex, 5, 0f, 0.04f, 0f, capped = false)
        addTube(x + 0.08f, y + height * 0.36f, z, 0.15f, x - 1.35f, y + height * 0.64f, z - 0.75f, 0.08f, trunkHex, 5, 0f, 0.04f, 0f, capped = false)

        val d = darken(crownHex, 0.74f)
        val b = darken(crownHex, 1.08f)
        val rMain = height * 0.30f
        // Flatter layered canopies look more like real neem/banyan trees than round lollipops
        addEllipsoid(x, y + height * 0.74f, z, rMain * 1.28f, rMain * 0.68f, rMain * 1.15f, crownHex, 5, 8, 0f, 0.05f, 0f)
        addEllipsoid(x + rMain * 0.78f, y + height * 0.62f, z + rMain * 0.48f, rMain * 0.90f, rMain * 0.56f, rMain * 0.82f, d, 4, 7, 0f, 0.05f, 0f)
        addEllipsoid(x - rMain * 0.72f, y + height * 0.66f, z - rMain * 0.44f, rMain * 0.86f, rMain * 0.54f, rMain * 0.78f, d, 4, 7, 0f, 0.05f, 0f)
        addEllipsoid(x + rMain * 0.22f, y + height * 0.86f, z - rMain * 0.25f, rMain * 0.76f, rMain * 0.50f, rMain * 0.72f, b, 4, 7, 0f, 0.06f, 0f)
    }

    /** Curved realistic Indian Coconut/Date Palm tree */
    fun addPalmTree(x: Float, y: Float, z: Float, height: Float) {
        val midX = x + 0.55f
        val topX = x + 1.05f
        val topY = y + height * 0.9f
        addTube(x, y, z, 0.30f, midX, y + height * 0.48f, z + 0.2f, 0.22f, 0x6F5036, 6, 0f, 0.04f, 0f, capped = false)
        addTube(midX, y + height * 0.48f, z + 0.2f, 0.22f, topX, topY, z + 0.35f, 0.15f, 0x7A593C, 6, 0f, 0.04f, 0f, capped = false)
        for (i in 0 until 7) {
            val a = i * (2f * PI.toFloat() / 7f)
            val fx = topX + cos(a) * 3.1f
            val fz = z + 0.35f + sin(a) * 3.1f
            val col = if (i % 2 == 0) 0x2E7D32 else 0x236527
            addTube(topX, topY, z + 0.35f, 0.14f, (topX + fx) * 0.5f, topY + 0.75f, (z + 0.35f + fz) * 0.5f, 0.26f, col, 4, 0f, 0.06f, 0f, capped = false)
            addTube((topX + fx) * 0.5f, topY + 0.75f, (z + 0.35f + fz) * 0.5f, 0.24f, fx, topY - 0.55f, fz, 0.05f, col, 4, 0f, 0.06f, 0f, capped = false)
        }
    }

    fun addHollowRingY(
        cx: Float, y: Float, cz: Float,
        innerR: Float, outerR: Float, height: Float,
        segments: Int, hex: Int, emissive: Float = 0.85f
    ) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addTri(cx + c0 * outerR, y, cz + s0 * outerR, cx + c0 * outerR, y + height, cz + s0 * outerR, cx + c1 * outerR, y + height, cz + s1 * outerR, r, g, b, 0f, 0.5f, emissive)
            addTri(cx + c0 * outerR, y, cz + s0 * outerR, cx + c1 * outerR, y + height, cz + s1 * outerR, cx + c1 * outerR, y, cz + s1 * outerR, r, g, b, 0f, 0.5f, emissive)
            addTri(cx + c0 * innerR, y, cz + s0 * innerR, cx + c1 * innerR, y + height, cz + s1 * innerR, cx + c0 * innerR, y + height, cz + s0 * innerR, r, g, b, 0f, 0.5f, emissive)
            addTri(cx + c0 * innerR, y, cz + s0 * innerR, cx + c1 * innerR, y, cz + s1 * innerR, cx + c1 * innerR, y + height, cz + s1 * innerR, r, g, b, 0f, 0.5f, emissive)
        }
    }

    fun buildCpu(): CpuMeshData = CpuMeshData(data.copyOf(size), size / GpuMesh.FLOATS_PER_VERTEX)
    fun build(): GpuMesh = buildCpu().upload()
    fun vertexCount(): Int = size / GpuMesh.FLOATS_PER_VERTEX

    private fun darken(hex: Int, f: Float): Int {
        val r = (((hex shr 16) and 0xFF) * f).toInt().coerceIn(0, 255)
        val g = (((hex shr 8) and 0xFF) * f).toInt().coerceIn(0, 255)
        val b = ((hex and 0xFF) * f).toInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or b
    }
}
