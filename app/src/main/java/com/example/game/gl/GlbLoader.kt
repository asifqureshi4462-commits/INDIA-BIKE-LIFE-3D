package com.example.game.gl

import android.content.res.AssetManager
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GlbWheelPart(
    val mesh: CpuMeshData,
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val isFront: Boolean
)

data class GlbVehicleParts(
    val body: CpuMeshData,
    val wheels: List<GlbWheelPart>
)

data class GlbLoadResult(
    val mesh: CpuMeshData?,
    val status: String,
    val triangleCount: Int = 0,
    val usesTextures: Boolean = false,
    val parts: GlbVehicleParts? = null
)

/**
 * Lightweight, zero-dependency glTF 2.0 Binary (.glb) loader for OpenGL ES 2.0.
 *
 * Features:
 *  - Splits wheel nodes (tire + rim + disc) into separate GlbWheelPart meshes centered
 *    at each wheel's exact axle pivot so front wheels steer & all wheels spin!
 *  - Converts glTF linear PBR baseColorFactor -> sRGB so bikes aren't crushed dark.
 *  - Auto-retries all nodes if LOD1 selection yields 0 triangles.
 *  - Detects Draco compression & embedded baseColorTextures cleanly.
 *  - Centers X/Z to 0, aligns bottom (minY) flush to y=0, normalizes length & yaw.
 */
object GlbLoader {
    private const val TAG = "IBL3D-GlbLoader"
    private const val GLB_MAGIC = 0x46546C67       // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A      // "JSON"
    private const val CHUNK_BIN = 0x004E4942       // "BIN\0"
    private const val COMP_FLOAT = 5126
    private const val COMP_UBYTE = 5121
    private const val COMP_USHORT = 5123
    private const val COMP_UINT = 5125
    private const val MAX_TRIS_SAFE = 120_000

    fun listModelFiles(assets: AssetManager): List<String> {
        return runCatching {
            assets.list("models")
                ?.filter { it.lowercase().endsWith(".glb") }
                ?.sorted()
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun loadFromAssets(
        assets: AssetManager,
        assetPath: String,
        targetLengthMeters: Float? = null,
        yawOffsetDeg: Float = 0f,
        preferLod1: Boolean = true
    ): CpuMeshData? {
        return loadFromAssetsDetailed(assets, assetPath, targetLengthMeters, yawOffsetDeg, preferLod1).mesh
    }

    fun loadFromAssetsDetailed(
        assets: AssetManager,
        assetPath: String,
        targetLengthMeters: Float? = null,
        yawOffsetDeg: Float = 0f,
        preferLod1: Boolean = true,
        splitWheels: Boolean = false
    ): GlbLoadResult {
        val bytes = runCatching {
            assets.open(assetPath).use { it.readBytes() }
        }.getOrElse {
            Log.w(TAG, "GLB not found at assets/$assetPath — using fallback mesh.")
            return GlbLoadResult(null, "Missing: $assetPath")
        }
        return parseGlb(bytes, assetPath, targetLengthMeters, yawOffsetDeg, preferLod1, splitWheels)
    }

    private class RawWheel(
        val nameLower: String,
        val mb: MeshBuilder = MeshBuilder(initialFloats = 40_000)
    )

    private fun isWheelNodeName(nameLower: String): Boolean {
        val looksLikeWheel = nameLower.contains("wheel") ||
            nameLower.contains("tyre") ||
            nameLower.contains("tire")
        if (!looksLikeWheel) return false
        val excluded = nameLower.contains("well") ||
            nameLower.contains("steering") ||
            nameLower.contains("steer_wheel") ||
            nameLower.contains("flywheel") ||
            nameLower.contains("spare") ||
            nameLower.contains("arch") ||
            nameLower.contains("fender") ||
            nameLower.contains("mudguard") ||
            nameLower.contains("guard") ||
            nameLower.contains("cover") ||
            nameLower.contains("housing")
        return !excluded
    }

    private fun linearToSrgb(c: Float): Float {
        val v = c.coerceIn(0f, 1f)
        return if (v <= 0.0031308f) {
            v * 12.92f
        } else {
            (1.055f * v.toDouble().pow(1.0 / 2.4).toFloat() - 0.055f).coerceIn(0f, 1f)
        }
    }

    private fun parseGlb(
        bytes: ByteArray,
        label: String,
        targetLengthMeters: Float?,
        yawOffsetDeg: Float,
        preferLod1: Boolean,
        splitWheels: Boolean
    ): GlbLoadResult {
        if (bytes.size < 20) return GlbLoadResult(null, "Invalid (too small): $label")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        val totalLen = buf.int
        if (magic != GLB_MAGIC || version != 2) {
            Log.e(TAG, "Invalid GLB header in $label (magic=$magic, v=$version)")
            return GlbLoadResult(null, "Invalid GLB v$version: $label")
        }

        var jsonStr: String? = null
        var binOffset = -1
        var binLen = 0
        var pos = 12
        val end = min(totalLen, bytes.size)
        while (pos + 8 <= end) {
            buf.position(pos)
            val chunkLen = buf.int
            val chunkType = buf.int
            val dataStart = pos + 8
            if (chunkLen < 0 || dataStart + chunkLen > bytes.size) break
            when (chunkType) {
                CHUNK_JSON -> jsonStr = String(bytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
                CHUNK_BIN -> {
                    binOffset = dataStart
                    binLen = chunkLen
                }
            }
            pos = dataStart + chunkLen
        }
        if (jsonStr == null || binOffset < 0) {
            Log.e(TAG, "Missing JSON or BIN chunk in $label")
            return GlbLoadResult(null, "Corrupt GLB chunks: $label")
        }

        val root = runCatching { JSONObject(jsonStr) }.getOrElse {
            return GlbLoadResult(null, "Bad GLB JSON: $label")
        }

        val extRequired = root.optJSONArray("extensionsRequired")
        if (extRequired != null) {
            for (i in 0 until extRequired.length()) {
                val ext = extRequired.optString(i)
                if (ext.contains("draco", ignoreCase = true)) {
                    Log.e(TAG, "Draco compressed GLB not supported: $label")
                    return GlbLoadResult(null, "Draco compressed (re-export uncompressed): $label")
                }
            }
        }

        val nodes = root.optJSONArray("nodes") ?: return GlbLoadResult(null, "No nodes in $label")
        val meshes = root.optJSONArray("meshes") ?: return GlbLoadResult(null, "No meshes in $label")
        val accessors = root.optJSONArray("accessors") ?: return GlbLoadResult(null, "No accessors in $label")
        val bufferViews = root.optJSONArray("bufferViews") ?: return GlbLoadResult(null, "No bufferViews in $label")
        val materials = root.optJSONArray("materials")

        var usesTextures = false
        if (materials != null) {
            for (i in 0 until materials.length()) {
                val pbr = materials.optJSONObject(i)?.optJSONObject("pbrMetallicRoughness")
                if (pbr?.has("baseColorTexture") == true) {
                    usesTextures = true
                    break
                }
            }
        }

        var hasLod0 = false
        var hasLod1 = false
        for (i in 0 until nodes.length()) {
            val name = nodes.optJSONObject(i)?.optString("name", "")?.lowercase() ?: ""
            if (name.contains("lod0") || name.contains("lod_0")) hasLod0 = true
            if (name.contains("lod1") || name.contains("lod_1")) hasLod1 = true
        }
        val initialLod = when {
            preferLod1 && hasLod1 -> 1
            hasLod0 -> 0
            hasLod1 -> 1
            else -> -1
        }

        val binBuf = ByteBuffer.wrap(bytes, binOffset, binLen)
            .order(ByteOrder.LITTLE_ENDIAN)
            .slice()
            .order(ByteOrder.LITTLE_ENDIAN)

        var parsed = buildPartsWithLod(root, nodes, meshes, accessors, bufferViews, materials, binBuf, initialLod, splitWheels)
        var usedLod = initialLod
        if (parsed.totalTris == 0 && initialLod != -1) {
            Log.w(TAG, "LOD=$initialLod produced 0 tris in $label; retrying with all nodes...")
            parsed = buildPartsWithLod(root, nodes, meshes, accessors, bufferViews, materials, binBuf, -1, splitWheels)
            usedLod = -1
        }

        if (parsed.totalTris == 0) {
            Log.w(TAG, "No triangles parsed from $label")
            return GlbLoadResult(null, "0 triangles parsed: $label", 0, usesTextures)
        }

        // Compute global bounding box across body + all wheels together
        val rawBody = parsed.bodyMb.buildCpu()
        val rawWheels = parsed.wheels.filter { it.mb.vertexCount() > 0 }.map { it.nameLower to it.mb.buildCpu() }

        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        fun expandBounds(d: FloatArray) {
            val stride = GpuMesh.FLOATS_PER_VERTEX
            var i = 0
            while (i < d.size) {
                val x = d[i]; val y = d[i + 1]; val z = d[i + 2]
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                i += stride
            }
        }
        expandBounds(rawBody.data)
        rawWheels.forEach { expandBounds(it.second.data) }

        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val curLen = max(maxX - minX, maxZ - minZ).coerceAtLeast(0.01f)
        val scale = if (targetLengthMeters != null && targetLengthMeters > 0.1f) targetLengthMeters / curLen else 1f
        val rad = Math.toRadians(yawOffsetDeg.toDouble())
        val cy = cos(rad).toFloat()
        val sy = sin(rad).toFloat()

        // Normalize body in vehicle space (Y=0 at bottom of tyres, centered X/Z)
        transformMeshInPlace(rawBody, cx, minY, cz, scale, cy, sy)

        // Normalize each wheel around its own axle pivot (0,0,0) so it spins cleanly without wobble!
        val wheelParts = rawWheels.map { (nameLower, wCpu) ->
            val d = wCpu.data
            val stride = GpuMesh.FLOATS_PER_VERTEX
            var wMinX = Float.MAX_VALUE; var wMaxX = -Float.MAX_VALUE
            var wMinY = Float.MAX_VALUE; var wMaxY = -Float.MAX_VALUE
            var wMinZ = Float.MAX_VALUE; var wMaxZ = -Float.MAX_VALUE
            var i = 0
            while (i < d.size) {
                val x = d[i]; val y = d[i + 1]; val z = d[i + 2]
                if (x < wMinX) wMinX = x; if (x > wMaxX) wMaxX = x
                if (y < wMinY) wMinY = y; if (y > wMaxY) wMaxY = y
                if (z < wMinZ) wMinZ = z; if (z > wMaxZ) wMaxZ = z
                i += stride
            }
            val wcx = (wMinX + wMaxX) * 0.5f
            val wcy = (wMinY + wMaxY) * 0.5f
            val wcz = (wMinZ + wMaxZ) * 0.5f

            // Wheel center position in normalized vehicle space
            val px = (wcx - cx) * scale
            val py = (wcy - minY) * scale
            val pz = (wcz - cz) * scale
            val posX = px * cy + pz * sy
            val posZ = -px * sy + pz * cy

            // Transform wheel vertices relative to its own axle center (0,0,0)
            transformMeshInPlace(wCpu, wcx, wcy, wcz, scale, cy, sy)

            val isFront = when {
                nameLower.contains("front") || nameLower.contains("_fr") || nameLower.contains("_fl") || nameLower.contains("steer") -> true
                nameLower.contains("rear") || nameLower.contains("back") || nameLower.contains("_rr") || nameLower.contains("_rl") -> false
                else -> posZ > 0f
            }
            GlbWheelPart(wCpu, posX, py, posZ, isFront)
        }

        val texNote = if (usesTextures) " [uses tex]" else ""
        Log.i(TAG, "Loaded GLB $label -> ${parsed.totalTris} tris, ${wheelParts.size} wheel parts (LOD=$usedLod)$texNote")
        return GlbLoadResult(
            mesh = rawBody,
            status = "Loaded $label (${parsed.totalTris} tris, ${wheelParts.size} wheels)$texNote",
            triangleCount = parsed.totalTris,
            usesTextures = usesTextures,
            parts = GlbVehicleParts(rawBody, wheelParts)
        )
    }

    private class ParsedParts(
        val bodyMb: MeshBuilder,
        val wheels: List<RawWheel>,
        val totalTris: Int
    )

    private fun buildPartsWithLod(
        root: JSONObject,
        nodes: JSONArray,
        meshes: JSONArray,
        accessors: JSONArray,
        bufferViews: JSONArray,
        materials: JSONArray?,
        binBuf: ByteBuffer,
        activeLod: Int,
        splitWheels: Boolean
    ): ParsedParts {
        val bodyMb = MeshBuilder(initialFloats = 200_000)
        val wheels = mutableListOf<RawWheel>()
        var trisEmitted = 0

        fun matFromNode(node: JSONObject): FloatArray {
            if (node.has("matrix")) {
                val arr = node.getJSONArray("matrix")
                return FloatArray(16) { arr.getDouble(it).toFloat() }
            }
            val t = node.optJSONArray("translation")
            val r = node.optJSONArray("rotation")
            val s = node.optJSONArray("scale")
            val tx = t?.optDouble(0, 0.0)?.toFloat() ?: 0f
            val ty = t?.optDouble(1, 0.0)?.toFloat() ?: 0f
            val tz = t?.optDouble(2, 0.0)?.toFloat() ?: 0f
            val qx = r?.optDouble(0, 0.0)?.toFloat() ?: 0f
            val qy = r?.optDouble(1, 0.0)?.toFloat() ?: 0f
            val qz = r?.optDouble(2, 0.0)?.toFloat() ?: 0f
            val qw = r?.optDouble(3, 1.0)?.toFloat() ?: 1f
            val sx = s?.optDouble(0, 1.0)?.toFloat() ?: 1f
            val sy = s?.optDouble(1, 1.0)?.toFloat() ?: 1f
            val sz = s?.optDouble(2, 1.0)?.toFloat() ?: 1f
            return composeTRS(tx, ty, tz, qx, qy, qz, qw, sx, sy, sz)
        }

        fun shouldSkipNode(nameLower: String): Boolean {
            if (nameLower.contains("collision") || nameLower.contains("collider") ||
                nameLower.contains("hitbox") || nameLower.contains("proxy") ||
                nameLower.contains("shadow_plane") || nameLower.contains("ground_plane")
            ) return true
            if (activeLod == 0 && (nameLower.contains("lod1") || nameLower.contains("lod_1") || nameLower.contains("lod2") || nameLower.contains("lod_2"))) return true
            if (activeLod == 1 && (nameLower.contains("lod0") || nameLower.contains("lod_0") || nameLower.contains("lod2") || nameLower.contains("lod_2"))) return true
            return false
        }

        fun visitNode(nodeIdx: Int, parentWorld: FloatArray, skippedByLod: Boolean, activeWheel: RawWheel?) {
            if (trisEmitted >= MAX_TRIS_SAFE) return
            val node = nodes.optJSONObject(nodeIdx) ?: return
            val nameLower = node.optString("name", "").lowercase()
            val skip = skippedByLod || shouldSkipNode(nameLower)
            val local = matFromNode(node)
            val world = mulMat4(parentWorld, local)

            val wheelForSubtree = if (!skip && splitWheels && activeWheel == null && isWheelNodeName(nameLower)) {
                RawWheel(nameLower).also { wheels.add(it) }
            } else {
                activeWheel
            }
            val targetMb = wheelForSubtree?.mb ?: bodyMb

            if (!skip && node.has("mesh")) {
                val mesh = meshes.optJSONObject(node.getInt("mesh"))
                val prims = mesh?.optJSONArray("primitives")
                if (prims != null) {
                    for (pIdx in 0 until prims.length()) {
                        if (trisEmitted >= MAX_TRIS_SAFE) break
                        val prim = prims.optJSONObject(pIdx) ?: continue
                        val mode = prim.optInt("mode", 4)
                        if (mode != 4) continue
                        val attrs = prim.optJSONObject("attributes") ?: continue
                        if (!attrs.has("POSITION")) continue

                        val posAcc = accessors.optJSONObject(attrs.getInt("POSITION")) ?: continue
                        val normAcc = if (attrs.has("NORMAL")) accessors.optJSONObject(attrs.getInt("NORMAL")) else null
                        val colAcc = if (attrs.has("COLOR_0")) accessors.optJSONObject(attrs.getInt("COLOR_0")) else null

                        val positions = readVec3Floats(posAcc, bufferViews, binBuf) ?: continue
                        val normals = if (normAcc != null) readVec3Floats(normAcc, bufferViews, binBuf) else null
                        val vColors = if (colAcc != null) readVec3Or4Colors(colAcc, bufferViews, binBuf) else null

                        var cr = 0.78f; var cg = 0.78f; var cb = 0.78f
                        var spec = 0.45f; var emissive = 0f
                        if (prim.has("material") && materials != null) {
                            val mat = materials.optJSONObject(prim.getInt("material"))
                            if (mat != null) {
                                val pbr = mat.optJSONObject("pbrMetallicRoughness")
                                if (pbr != null) {
                                    val bcf = pbr.optJSONArray("baseColorFactor")
                                    if (bcf != null && bcf.length() >= 3) {
                                        // Convert glTF LINEAR baseColor -> sRGB so dark paints & chrome look right!
                                        cr = linearToSrgb(bcf.getDouble(0).toFloat())
                                        cg = linearToSrgb(bcf.getDouble(1).toFloat())
                                        cb = linearToSrgb(bcf.getDouble(2).toFloat())
                                    }
                                    val metallic = pbr.optDouble("metallicFactor", 0.2).toFloat().coerceIn(0f, 1f)
                                    val rough = pbr.optDouble("roughnessFactor", 0.55).toFloat().coerceIn(0f, 1f)
                                    spec = ((1f - rough) * 0.75f + metallic * 0.25f).coerceIn(0.08f, 0.96f)
                                    // Slightly brighten pure metallic chrome/steel bases under ES 2.0 diffuse lighting
                                    if (metallic > 0.6f) {
                                        cr = max(cr, 0.48f)
                                        cg = max(cg, 0.48f)
                                        cb = max(cb, 0.50f)
                                    }
                                }
                                val ef = mat.optJSONArray("emissiveFactor")
                                if (ef != null && ef.length() >= 3) {
                                    val er = linearToSrgb(ef.getDouble(0).toFloat())
                                    val eg = linearToSrgb(ef.getDouble(1).toFloat())
                                    val eb = linearToSrgb(ef.getDouble(2).toFloat())
                                    emissive = max(er, max(eg, eb)).coerceIn(0f, 1.4f)
                                    if (emissive > 0.15f && cr < 0.2f && cg < 0.2f && cb < 0.2f) {
                                        cr = er; cg = eg; cb = eb
                                    }
                                }
                            }
                        }

                        val vertCount = positions.size / 3
                        val indices = if (prim.has("indices")) {
                            readIndices(accessors.optJSONObject(prim.getInt("indices")), bufferViews, binBuf)
                        } else {
                            IntArray(vertCount) { it }
                        } ?: continue

                        val triCount = indices.size / 3
                        for (t in 0 until triCount) {
                            if (trisEmitted >= MAX_TRIS_SAFE) break
                            val i0 = indices[t * 3]
                            val i1 = indices[t * 3 + 1]
                            val i2 = indices[t * 3 + 2]
                            if (i0 < 0 || i1 < 0 || i2 < 0 || i0 >= vertCount || i1 >= vertCount || i2 >= vertCount) continue

                            val p0 = xformPos(world, positions[i0 * 3], positions[i0 * 3 + 1], positions[i0 * 3 + 2])
                            val p1 = xformPos(world, positions[i1 * 3], positions[i1 * 3 + 1], positions[i1 * 3 + 2])
                            val p2 = xformPos(world, positions[i2 * 3], positions[i2 * 3 + 1], positions[i2 * 3 + 2])

                            val n0: FloatArray; val n1: FloatArray; val n2: FloatArray
                            if (normals != null && normals.size >= vertCount * 3) {
                                n0 = xformNormal(world, normals[i0 * 3], normals[i0 * 3 + 1], normals[i0 * 3 + 2])
                                n1 = xformNormal(world, normals[i1 * 3], normals[i1 * 3 + 1], normals[i1 * 3 + 2])
                                n2 = xformNormal(world, normals[i2 * 3], normals[i2 * 3 + 1], normals[i2 * 3 + 2])
                            } else {
                                val fn = faceNormal(p0, p1, p2)
                                n0 = fn; n1 = fn; n2 = fn
                            }

                            val c0r: Float; val c0g: Float; val c0b: Float
                            val c1r: Float; val c1g: Float; val c1b: Float
                            val c2r: Float; val c2g: Float; val c2b: Float
                            if (vColors != null && vColors.size >= vertCount * 3) {
                                c0r = cr * vColors[i0 * 3]; c0g = cg * vColors[i0 * 3 + 1]; c0b = cb * vColors[i0 * 3 + 2]
                                c1r = cr * vColors[i1 * 3]; c1g = cg * vColors[i1 * 3 + 1]; c1b = cb * vColors[i1 * 3 + 2]
                                c2r = cr * vColors[i2 * 3]; c2g = cg * vColors[i2 * 3 + 1]; c2b = cb * vColors[i2 * 3 + 2]
                            } else {
                                c0r = cr; c0g = cg; c0b = cb
                                c1r = cr; c1g = cg; c1b = cb
                                c2r = cr; c2g = cg; c2b = cb
                            }

                            targetMb.addVertex(p0[0], p0[1], p0[2], n0[0], n0[1], n0[2], c0r, c0g, c0b, 0f, spec, emissive)
                            targetMb.addVertex(p1[0], p1[1], p1[2], n1[0], n1[1], n1[2], c1r, c1g, c1b, 0f, spec, emissive)
                            targetMb.addVertex(p2[0], p2[1], p2[2], n2[0], n2[1], n2[2], c2r, c2g, c2b, 0f, spec, emissive)
                            trisEmitted++
                        }
                    }
                }
            }

            val children = node.optJSONArray("children")
            if (children != null) {
                for (c in 0 until children.length()) {
                    visitNode(children.getInt(c), world, skip, wheelForSubtree)
                }
            }
        }

        val identity = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f
        )
        val scenes = root.optJSONArray("scenes")
        val sceneIdx = root.optInt("scene", 0)
        val rootNodes = scenes?.optJSONObject(sceneIdx)?.optJSONArray("nodes")
        if (rootNodes != null) {
            for (i in 0 until rootNodes.length()) {
                visitNode(rootNodes.getInt(i), identity, false, null)
            }
        } else {
            for (i in 0 until nodes.length()) {
                visitNode(i, identity, false, null)
            }
        }
        return ParsedParts(bodyMb, wheels, trisEmitted)
    }

    private fun transformMeshInPlace(
        mesh: CpuMeshData,
        ox: Float, oy: Float, oz: Float,
        scale: Float, cy: Float, sy: Float
    ) {
        val d = mesh.data
        val stride = GpuMesh.FLOATS_PER_VERTEX
        var i = 0
        while (i < d.size) {
            val x = (d[i] - ox) * scale
            val y = (d[i + 1] - oy) * scale
            val z = (d[i + 2] - oz) * scale
            d[i] = x * cy + z * sy
            d[i + 1] = y
            d[i + 2] = -x * sy + z * cy

            val nx = d[i + 3]; val ny = d[i + 4]; val nz = d[i + 5]
            val rnx = nx * cy + nz * sy
            val rnz = -nx * sy + nz * cy
            val nl = sqrt(rnx * rnx + ny * ny + rnz * rnz)
            if (nl > 1e-5f) {
                d[i + 3] = rnx / nl
                d[i + 4] = ny / nl
                d[i + 5] = rnz / nl
            } else {
                d[i + 3] = 0f; d[i + 4] = 1f; d[i + 5] = 0f
            }
            i += stride
        }
    }

    private fun readVec3Floats(acc: JSONObject, bufferViews: JSONArray, bin: ByteBuffer): FloatArray? {
        if (acc.optInt("componentType") != COMP_FLOAT) return null
        val bv = bufferViews.optJSONObject(acc.optInt("bufferView", -1)) ?: return null
        val count = acc.optInt("count", 0)
        val bvOff = bv.optInt("byteOffset", 0)
        val accOff = acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", 12).let { if (it <= 0) 12 else it }
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val base = bvOff + accOff + i * stride
            if (base + 12 > bin.limit()) break
            out[i * 3] = bin.getFloat(base)
            out[i * 3 + 1] = bin.getFloat(base + 4)
            out[i * 3 + 2] = bin.getFloat(base + 8)
        }
        return out
    }

    private fun readVec3Or4Colors(acc: JSONObject, bufferViews: JSONArray, bin: ByteBuffer): FloatArray? {
        val bv = bufferViews.optJSONObject(acc.optInt("bufferView", -1)) ?: return null
        val count = acc.optInt("count", 0)
        val type = acc.optString("type", "VEC3")
        val compCount = if (type == "VEC4") 4 else 3
        val compType = acc.optInt("componentType")
        val compBytes = when (compType) {
            COMP_FLOAT -> 4
            COMP_USHORT -> 2
            COMP_UBYTE -> 1
            else -> return null
        }
        val bvOff = bv.optInt("byteOffset", 0)
        val accOff = acc.optInt("byteOffset", 0)
        val defaultStride = compCount * compBytes
        val stride = bv.optInt("byteStride", defaultStride).let { if (it <= 0) defaultStride else it }
        val out = FloatArray(count * 3)
        for (i in 0 until count) {
            val base = bvOff + accOff + i * stride
            if (base + compCount * compBytes > bin.limit()) break
            for (c in 0 until 3) {
                val off = base + c * compBytes
                out[i * 3 + c] = when (compType) {
                    COMP_FLOAT -> bin.getFloat(off).coerceIn(0f, 1f)
                    COMP_USHORT -> (bin.getShort(off).toInt() and 0xFFFF) / 65535f
                    else -> (bin.get(off).toInt() and 0xFF) / 255f
                }
            }
        }
        return out
    }

    private fun readIndices(acc: JSONObject?, bufferViews: JSONArray, bin: ByteBuffer): IntArray? {
        if (acc == null) return null
        val bv = bufferViews.optJSONObject(acc.optInt("bufferView", -1)) ?: return null
        val count = acc.optInt("count", 0)
        val compType = acc.optInt("componentType")
        val base = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val out = IntArray(count)
        for (i in 0 until count) {
            when (compType) {
                COMP_UBYTE -> {
                    if (base + i >= bin.limit()) break
                    out[i] = bin.get(base + i).toInt() and 0xFF
                }
                COMP_USHORT -> {
                    if (base + i * 2 + 2 > bin.limit()) break
                    out[i] = bin.getShort(base + i * 2).toInt() and 0xFFFF
                }
                COMP_UINT -> {
                    if (base + i * 4 + 4 > bin.limit()) break
                    out[i] = bin.getInt(base + i * 4)
                }
                else -> return null
            }
        }
        return out
    }

    private fun composeTRS(
        tx: Float, ty: Float, tz: Float,
        qx: Float, qy: Float, qz: Float, qw: Float,
        sx: Float, sy: Float, sz: Float
    ): FloatArray {
        val x2 = qx + qx; val y2 = qy + qy; val z2 = qz + qz
        val xx = qx * x2; val xy = qx * y2; val xz = qx * z2
        val yy = qy * y2; val yz = qy * z2; val zz = qz * z2
        val wx = qw * x2; val wy = qw * y2; val wz = qw * z2
        return floatArrayOf(
            (1f - (yy + zz)) * sx, (xy + wz) * sx, (xz - wy) * sx, 0f,
            (xy - wz) * sy, (1f - (xx + zz)) * sy, (yz + wx) * sy, 0f,
            (xz + wy) * sz, (yz - wx) * sz, (1f - (xx + yy)) * sz, 0f,
            tx, ty, tz, 1f
        )
    }

    private fun mulMat4(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                r[col * 4 + row] =
                    a[0 * 4 + row] * b[col * 4 + 0] +
                    a[1 * 4 + row] * b[col * 4 + 1] +
                    a[2 * 4 + row] * b[col * 4 + 2] +
                    a[3 * 4 + row] * b[col * 4 + 3]
            }
        }
        return r
    }

    private fun xformPos(m: FloatArray, x: Float, y: Float, z: Float): FloatArray = floatArrayOf(
        m[0] * x + m[4] * y + m[8] * z + m[12],
        m[1] * x + m[5] * y + m[9] * z + m[13],
        m[2] * x + m[6] * y + m[10] * z + m[14]
    )

    private fun xformNormal(m: FloatArray, x: Float, y: Float, z: Float): FloatArray {
        val nx = m[0] * x + m[4] * y + m[8] * z
        val ny = m[1] * x + m[5] * y + m[9] * z
        val nz = m[2] * x + m[6] * y + m[10] * z
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        return if (l > 1e-5f) floatArrayOf(nx / l, ny / l, nz / l) else floatArrayOf(0f, 1f, 0f)
    }

    private fun faceNormal(a: FloatArray, b: FloatArray, c: FloatArray): FloatArray {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        return if (l > 1e-5f) floatArrayOf(nx / l, ny / l, nz / l) else floatArrayOf(0f, 1f, 0f)
    }
}
