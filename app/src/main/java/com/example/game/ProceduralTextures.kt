package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Generates crisp procedural industrial-horror textures in memory so the APK stays tiny
 * and adapts cleanly across Low / Medium / High graphics presets.
 */
object ProceduralTextures {

    class TextureSet(
        val wall: Int,
        val floor: Int,
        val ceiling: Int,
        val door: Int,
        val crate: Int,
        val metal: Int,
        val porcelain: Int,
        val white: Int
    )

    fun create(theme: Int, texSize: Int): TextureSet {
        return TextureSet(
            wall = uploadBitmap(genWall(theme, texSize)),
            floor = uploadBitmap(genFloor(theme, texSize)),
            ceiling = uploadBitmap(genCeiling(theme, texSize)),
            door = uploadBitmap(genDoor(texSize)),
            crate = uploadBitmap(genCrate(texSize)),
            metal = uploadBitmap(genMetal(texSize)),
            porcelain = uploadBitmap(genPorcelain(texSize)),
            white = uploadSolidWhite()
        )
    }

    fun release(set: TextureSet?) {
        set ?: return
        val ids = intArrayOf(
            set.wall, set.floor, set.ceiling, set.door,
            set.crate, set.metal, set.porcelain, set.white
        )
        GLES20.glDeleteTextures(ids.size, ids, 0)
    }

    private fun uploadSolidWhite(): Int {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return uploadBitmap(bmp)
    }

    private fun uploadBitmap(bmp: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }

    private fun genWall(theme: Int, s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(100 + theme * 31)

        val upper = when (theme) {
            0 -> Color.rgb(112, 92, 62)   // Faded mustard reception
            1 -> Color.rgb(66, 72, 78)    // Industrial assembly slate
            else -> Color.rgb(74, 58, 52) // Boiler brick-concrete
        }
        val lower = when (theme) {
            0 -> Color.rgb(42, 72, 72)    // Peeling teal dado
            1 -> Color.rgb(42, 48, 58)    // Dark steel lower
            else -> Color.rgb(52, 40, 38) // Soaked rust lower
        }
        val splitY = (s * 0.58f).toInt()
        p.color = upper
        c.drawRect(0f, 0f, s.toFloat(), splitY.toFloat(), p)
        p.color = lower
        c.drawRect(0f, splitY.toFloat(), s.toFloat(), s.toFloat(), p)

        // Trim stripe
        p.color = if (theme == 0) Color.rgb(156, 124, 54) else Color.rgb(92, 62, 42)
        c.drawRect(0f, (splitY - s * 0.03f), s.toFloat(), (splitY + s * 0.03f), p)

        // Vertical panel seams
        p.color = Color.argb(95, 10, 8, 8)
        p.strokeWidth = (s / 64f).coerceAtLeast(1f)
        for (i in 0..3) {
            val x = i * (s / 4f)
            c.drawLine(x, 0f, x, s.toFloat(), p)
        }

        // Grime, peeling paint & rust streaks
        for (i in 0 until 240) {
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            val w = 2f + rng.nextFloat() * (s / 14f)
            val h = 2f + rng.nextFloat() * (s / 9f)
            p.color = if (rng.nextBoolean()) {
                Color.argb(24 + rng.nextInt(38), 18, 12, 10)
            } else {
                Color.argb(18 + rng.nextInt(30), 86, 48, 28)
            }
            c.drawRect(x, y, x + w, y + h, p)
        }

        // Top & bottom ambient occlusion vignette baked into wall
        for (i in 0 until 18) {
            val alpha = ((18 - i) * 6).coerceIn(0, 120)
            p.color = Color.argb(alpha, 0, 0, 0)
            val step = s * 0.012f
            c.drawRect(0f, i * step, s.toFloat(), (i + 1) * step, p)
            c.drawRect(0f, s - (i + 1) * step, s.toFloat(), s - i * step, p)
        }

        // Hazard scuff on baseboard
        p.color = Color.argb(120, 18, 15, 14)
        c.drawRect(0f, s * 0.91f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun genFloor(theme: Int, s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(200 + theme * 19)

        val tileA = when (theme) {
            0 -> Color.rgb(68, 66, 60)
            1 -> Color.rgb(48, 52, 56)
            else -> Color.rgb(44, 40, 38)
        }
        val tileB = when (theme) {
            0 -> Color.rgb(52, 50, 48)
            1 -> Color.rgb(38, 42, 46)
            else -> Color.rgb(34, 30, 29)
        }
        val tiles = 4
        val step = s / tiles
        for (ty in 0 until tiles) {
            for (tx in 0 until tiles) {
                p.color = if ((tx + ty) % 2 == 0) tileA else tileB
                c.drawRect(
                    Rect(tx * step + 2, ty * step + 2, (tx + 1) * step - 2, (ty + 1) * step - 2),
                    p
                )
            }
        }
        // Grout lines
        p.color = Color.rgb(18, 16, 15)
        p.strokeWidth = 3f
        for (i in 0..tiles) {
            val pos = i * step.toFloat()
            c.drawLine(pos, 0f, pos, s.toFloat(), p)
            c.drawLine(0f, pos, s.toFloat(), pos, p)
        }
        // Dirt & oil stains
        for (i in 0 until 180) {
            p.color = Color.argb(20 + rng.nextInt(42), 14, 12, 10)
            val rx = rng.nextFloat() * s
            val ry = rng.nextFloat() * s
            c.drawCircle(rx, ry, 2f + rng.nextFloat() * (s / 18f), p)
        }
        return bmp
    }

    private fun genCeiling(theme: Int, s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        bmp.eraseColor(if (theme == 2) Color.rgb(30, 24, 22) else Color.rgb(36, 36, 38))
        p.color = Color.rgb(20, 20, 22)
        for (i in 0..4) {
            val pos = i * (s / 4f)
            c.drawRect(pos - 3f, 0f, pos + 3f, s.toFloat(), p)
            c.drawRect(0f, pos - 3f, s.toFloat(), pos + 3f, p)
        }
        val rng = Random(303)
        for (i in 0 until 90) {
            p.color = Color.argb(35, 10, 8, 8)
            c.drawRect(
                rng.nextFloat() * s,
                rng.nextFloat() * s,
                rng.nextFloat() * s,
                rng.nextFloat() * s,
                p
            )
        }
        return bmp
    }

    private fun genDoor(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        bmp.eraseColor(Color.rgb(66, 68, 72))

        // Inner armored panel
        p.color = Color.rgb(48, 52, 56)
        c.drawRect(s * 0.08f, s * 0.06f, s * 0.92f, s * 0.94f, p)

        // Caution stripes across bottom
        val stripeTop = s * 0.78f
        p.color = Color.rgb(212, 168, 36)
        c.drawRect(0f, stripeTop, s.toFloat(), s * 0.90f, p)
        p.color = Color.rgb(24, 22, 20)
        for (i in -2..8) {
            val x0 = i * (s / 6f)
            c.drawLine(x0, s * 0.90f, x0 + s * 0.14f, stripeTop, p.apply { strokeWidth = s / 16f })
        }

        // Rivets and frame
        p.style = Paint.Style.STROKE
        p.strokeWidth = s / 28f
        p.color = Color.rgb(28, 28, 30)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)

        // Small observation slit
        p.style = Paint.Style.FILL
        p.color = Color.rgb(18, 26, 30)
        c.drawRect(s * 0.3f, s * 0.2f, s * 0.7f, s * 0.38f, p)
        return bmp
    }

    private fun genCrate(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        bmp.eraseColor(Color.rgb(112, 78, 44))
        p.color = Color.rgb(84, 56, 30)
        for (i in 0..5) {
            val y = i * (s / 6f)
            c.drawRect(0f, y, s.toFloat(), y + 4f, p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = s / 14f
        p.color = Color.rgb(74, 48, 26)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        c.drawLine(0f, 0f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun genMetal(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(77)
        bmp.eraseColor(Color.rgb(70, 73, 76))

        // Fine brushed steel grain: restrained alternating hairlines catch the light naturally.
        for (i in 0 until s) {
            val value = if (i % 3 == 0) 18 else if (i % 3 == 1) 8 else 0
            p.color = Color.argb(20, 185 + value, 188 + value, 190 + value)
            c.drawLine(0f, i.toFloat(), s.toFloat(), i.toFloat(), p)
        }

        // Randomized shallow scratches with valid bounds (the old version sometimes inverted them).
        for (i in 0 until 170) {
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            val w = 2f + rng.nextFloat() * (s * 0.22f)
            val h = 1f + rng.nextFloat() * 2f
            p.color = if (rng.nextBoolean()) Color.argb(45, 190, 185, 168) else Color.argb(48, 22, 18, 16)
            c.drawRect(x, y, (x + w).coerceAtMost(s.toFloat()), (y + h).coerceAtMost(s.toFloat()), p)
        }

        // Oxidized seams and grime gathered along the lower edge.
        p.color = Color.argb(80, 76, 37, 25)
        c.drawRect(0f, s * 0.80f, s.toFloat(), s.toFloat(), p)
        p.color = Color.argb(130, 24, 24, 25)
        p.strokeWidth = (s / 160f).coerceAtLeast(1f)
        c.drawLine(0f, s * 0.16f, s.toFloat(), s * 0.16f, p)
        c.drawLine(0f, s * 0.84f, s.toFloat(), s * 0.84f, p)

        // Recessed fasteners with a small worn highlight.
        val inset = s * 0.07f
        for (x in listOf(inset, s - inset)) {
            for (y in listOf(inset, s - inset)) {
                p.color = Color.argb(150, 24, 25, 26)
                c.drawCircle(x, y, (s / 38f).coerceAtLeast(2f), p)
                p.color = Color.argb(120, 154, 151, 142)
                c.drawCircle(x - s * 0.006f, y - s * 0.006f, (s / 75f).coerceAtLeast(1f), p)
            }
        }
        return bmp
    }

    private fun genPorcelain(s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        bmp.eraseColor(Color.rgb(218, 206, 190))
        // Hairline cracks
        p.color = Color.argb(170, 32, 22, 20)
        p.strokeWidth = 2.5f
        c.drawLine(s * 0.15f, 0f, s * 0.42f, s * 0.45f, p)
        c.drawLine(s * 0.42f, s * 0.45f, s * 0.35f, s * 0.85f, p)
        c.drawLine(s * 0.42f, s * 0.45f, s * 0.72f, s * 0.62f, p)
        // Dirt patches
        val rng = Random(91)
        for (i in 0 until 60) {
            p.color = Color.argb(25, 80, 56, 42)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, 4f + rng.nextFloat() * 14f, p)
        }
        return bmp
    }
}
