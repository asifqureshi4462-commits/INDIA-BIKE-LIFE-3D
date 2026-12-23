package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Generates crisp, mipmapped procedural OpenGL ES textures on startup (offline, zero bloat)
 * so roads, terrain, glass skyscrapers, sandstone monuments, village walls, water, and
 * contact shadows have genuine rich surface detail instead of flat plastic colors.
 */
class TextureBitmaps(
    val asphalt: Bitmap,
    val terrain: Bitmap,
    val skyscraper: Bitmap,
    val sandstone: Bitmap,
    val villageWall: Bitmap,
    val concrete: Bitmap,
    val water: Bitmap,
    val shadow: Bitmap,
    val white: Bitmap
) {
    fun recycleAll() {
        listOf(asphalt, terrain, skyscraper, sandstone, villageWall, concrete, water, shadow, white)
            .forEach { if (!it.isRecycled) it.recycle() }
    }
}

class TextureLibrary(bitmaps: TextureBitmaps = generateBitmaps()) {
    val asphaltTex: Int
    val terrainTex: Int
    val skyscraperTex: Int
    val sandstoneTex: Int
    val villageWallTex: Int
    val concreteTex: Int
    val waterTex: Int
    val shadowTex: Int
    val whiteTex: Int

    init {
        asphaltTex = upload(bitmaps.asphalt, repeat = true)
        terrainTex = upload(bitmaps.terrain, repeat = true)
        skyscraperTex = upload(bitmaps.skyscraper, repeat = true)
        sandstoneTex = upload(bitmaps.sandstone, repeat = true)
        villageWallTex = upload(bitmaps.villageWall, repeat = true)
        concreteTex = upload(bitmaps.concrete, repeat = true)
        waterTex = upload(bitmaps.water, repeat = true)
        shadowTex = upload(bitmaps.shadow, repeat = false)
        whiteTex = upload(bitmaps.white, repeat = false)
    }

    fun delete() {
        val ids = intArrayOf(
            asphaltTex, terrainTex, skyscraperTex, sandstoneTex,
            villageWallTex, concreteTex, waterTex, shadowTex, whiteTex
        )
        GLES20.glDeleteTextures(ids.size, ids, 0)
    }

    private fun upload(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_S,
            if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (repeat) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (repeat) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        bmp.recycle()
        return id
    }

    companion object {
        fun generateBitmaps(): TextureBitmaps = TextureBitmaps(
            asphalt = createAsphaltBitmap(),
            terrain = createTerrainBitmap(),
            skyscraper = createSkyscraperBitmap(),
            sandstone = createSandstoneBitmap(),
            villageWall = createVillageWallBitmap(),
            concrete = createConcreteBitmap(),
            water = createWaterBitmap(),
            shadow = createShadowBitmap(),
            white = createWhiteBitmap()
        )

        private fun createWhiteBitmap(): Bitmap {
            return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.WHITE)
            }
        }

    private fun createAsphaltBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rnd = Random(101)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val wearTrack = if ((y in 42..76) || (y in 180..214)) -10 else 0
            for (x in 0 until size) {
                val n = rnd.nextInt(-22, 23)
                val pebble = if (rnd.nextFloat() < 0.06f) 28 else 0
                val v = (182 + n + pebble + wearTrack).coerceIn(105, 240)
                pixels[y * size + x] = Color.rgb(v, v, (v + 3).coerceAtMost(255))
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        val c = Canvas(bmp)
        val crack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 50, 52, 58)
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        c.drawLine(18f, 0f, 34f, 92f, crack)
        c.drawLine(34f, 92f, 22f, 178f, crack)
        c.drawLine(170f, 40f, 198f, 150f, crack)
        c.drawLine(198f, 150f, 186f, 256f, crack)
        return bmp
    }

    private fun createTerrainBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rnd = Random(202)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 218, 218))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Organic mottled grass/earth patches
        for (i in 0 until 260) {
            val shade = rnd.nextInt(162, 248)
            p.color = Color.argb(80, shade, (shade + 8).coerceAtMost(255), (shade - 10).coerceAtLeast(0))
            c.drawCircle(rnd.nextFloat() * size, rnd.nextFloat() * size, rnd.nextFloat() * 14f + 4f, p)
        }
        // Fine grass blade / grit strokes
        p.strokeWidth = 1.6f
        for (i in 0 until 1100) {
            val x = rnd.nextFloat() * size
            val y = rnd.nextFloat() * size
            val bright = rnd.nextInt(135, 255)
            p.color = Color.argb(110, bright, bright, (bright - 16).coerceAtLeast(0))
            c.drawLine(x, y, x + rnd.nextFloat() * 4f - 2f, y + rnd.nextFloat() * 5f + 2f, p)
        }
        return bmp
    }

    private fun createSkyscraperBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(303)
        // Concrete/aluminum facade spandrel base
        c.drawColor(Color.rgb(190, 198, 208))

        val rows = 8
        val cols = 6
        val cw = size / cols.toFloat()
        val rh = size / rows.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        for (r in 0 until rows) {
            val y0 = r * rh
            // Subtle floor ledge shadow
            p.color = Color.rgb(112, 122, 136)
            c.drawRect(0f, y0, size.toFloat(), y0 + 5f, p)
            // Concrete balcony stripe
            p.color = Color.rgb(218, 224, 232)
            c.drawRect(0f, y0 + 5f, size.toFloat(), y0 + 9f, p)

            for (col in 0 until cols) {
                val x0 = col * cw
                val lit = rnd.nextFloat() < 0.38f
                val grad = LinearGradient(
                    x0, y0 + 10f, x0 + cw, y0 + rh - 3f,
                    if (lit) Color.rgb(255, 232, 168) else Color.rgb(110, 152, 196),
                    if (lit) Color.rgb(225, 185, 118) else Color.rgb(66, 98, 134),
                    Shader.TileMode.CLAMP
                )
                p.shader = grad
                c.drawRect(x0 + 3f, y0 + 10f, x0 + cw - 3f, y0 + rh - 3f, p)
                p.shader = null

                // Diagonal glass reflection highlight
                p.color = Color.argb(65, 255, 255, 255)
                c.drawLine(x0 + 5f, y0 + 14f, x0 + cw * 0.65f, y0 + rh - 5f, p)
            }
        }
        return bmp
    }

    private fun createSandstoneBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(404)
        c.drawColor(Color.rgb(212, 200, 185))
        val p = Paint()
        val rows = 8
        val cols = 4
        val rh = size / rows.toFloat()
        val cw = size / cols.toFloat()
        for (r in 0 until rows) {
            val offset = if (r % 2 == 0) 0f else cw * 0.5f
            for (col in -1..cols) {
                val shade = rnd.nextInt(192, 245)
                p.color = Color.rgb(shade, (shade - 6).coerceAtLeast(0), (shade - 18).coerceAtLeast(0))
                val x0 = col * cw + offset
                val y0 = r * rh
                c.drawRect(x0 + 2f, y0 + 2f, x0 + cw - 2f, y0 + rh - 2f, p)
            }
        }
        // Subtle weathered horizontal stain streaks
        for (i in 0 until 120) {
            p.color = Color.argb(28, 120, 90, 65)
            c.drawCircle(rnd.nextFloat() * size, rnd.nextFloat() * size, rnd.nextFloat() * 12f + 2f, p)
        }
        return bmp
    }

    private fun createVillageWallBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(505)
        c.drawColor(Color.rgb(228, 224, 218))
        val p = Paint()
        // Stucco mottling
        for (i in 0 until 320) {
            val v = rnd.nextInt(185, 250)
            p.color = Color.argb(65, v, (v - 4).coerceAtLeast(0), (v - 10).coerceAtLeast(0))
            c.drawCircle(rnd.nextFloat() * size, rnd.nextFloat() * size, rnd.nextFloat() * 10f + 3f, p)
        }
        // Subtle horizontal plaster/brick base band
        p.color = Color.argb(70, 145, 118, 92)
        c.drawRect(0f, size * 0.80f, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun createConcreteBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rnd = Random(606)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val seam = if (y % 64 < 2) -26 else 0
            for (x in 0 until size) {
                val n = rnd.nextInt(-18, 19)
                val v = (205 + n + seam).coerceIn(130, 245)
                pixels[y * size + x] = Color.rgb(v, v, v)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }

    private fun createWaterBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(707)
        c.drawColor(Color.rgb(185, 228, 245))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        for (i in 0 until 90) {
            val y = rnd.nextFloat() * size
            val x = rnd.nextFloat() * size
            val len = rnd.nextFloat() * 44f + 16f
            p.color = Color.argb(rnd.nextInt(55, 125), 255, 255, 255)
            c.drawArc(x - len * 0.5f, y - 6f, x + len * 0.5f, y + 6f, 0f, 180f, false, p)
        }
        return bmp
    }

    private fun createShadowBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.5f, size * 0.5f, size * 0.48f,
                intArrayOf(
                    Color.argb(175, 4, 8, 14),
                    Color.argb(110, 4, 8, 14),
                    Color.argb(0, 4, 8, 14)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.48f, p)
        return bmp
    }
    }
}
