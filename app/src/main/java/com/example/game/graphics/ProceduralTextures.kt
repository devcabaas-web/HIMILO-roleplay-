package com.example.game.graphics

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ProceduralTextures {
  val coralLimestone: Int
  val terracottaPlaster: Int
  val whitewashPlaster: Int
  val asphaltRoad: Int
  val sidewalkPaver: Int
  val beachSand: Int
  val oceanWater: Int
  val darkGlass: Int
  val suvPaint: Int
  val tireRubber: Int
  val palmBark: Int
  val palmFrond: Int
  val marketCanopy: Int
  val solidWhite: Int

  private val allTextures = mutableListOf<Int>()

  init {
    coralLimestone = uploadBitmap(generateMasonry(256, 0xFFE6D7BE.toInt(), 0xFFD2BE9E.toInt(), 42))
    terracottaPlaster = uploadBitmap(generateMasonry(256, 0xFFCF8A5C.toInt(), 0xFFB87046.toInt(), 99))
    whitewashPlaster = uploadBitmap(generateStucco(256, 0xFFF3EEE3.toInt(), 12, 17))
    asphaltRoad = uploadBitmap(generateAsphalt(256))
    sidewalkPaver = uploadBitmap(generatePavers(256))
    beachSand = uploadBitmap(generateSand(256))
    oceanWater = uploadBitmap(generateWater(256))
    darkGlass = uploadBitmap(generateGlass(128))
    suvPaint = uploadBitmap(generateStucco(128, 0xFFECEFF3.toInt(), 4, 7))
    tireRubber = uploadBitmap(generateTire(128))
    palmBark = uploadBitmap(generateBark(128))
    palmFrond = uploadBitmap(generateFrond(128))
    marketCanopy = uploadBitmap(generateAwning(128))
    solidWhite = uploadBitmap(generateSolid(16, Color.WHITE))
  }

  private fun uploadBitmap(bitmap: Bitmap): Int {
    val ids = IntArray(1)
    GLES30.glGenTextures(1, ids, 0)
    val id = ids[0]
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
    GLES30.glTexParameteri(
      GLES30.GL_TEXTURE_2D,
      GLES30.GL_TEXTURE_MIN_FILTER,
      GLES30.GL_LINEAR_MIPMAP_LINEAR,
    )
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
    GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
    GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    bitmap.recycle()
    allTextures.add(id)
    return id
  }

  fun release() {
    if (allTextures.isNotEmpty()) {
      GLES30.glDeleteTextures(allTextures.size, allTextures.toIntArray(), 0)
      allTextures.clear()
    }
  }

  private fun generateSolid(size: Int, color: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(color)
    return bmp
  }

  private fun generateStucco(size: Int, baseColor: Int, grainRange: Int, seed: Int): Bitmap {
    val rng = Random(seed)
    val pixels = IntArray(size * size)
    val r0 = Color.red(baseColor)
    val g0 = Color.green(baseColor)
    val b0 = Color.blue(baseColor)
    for (i in pixels.indices) {
      val n = rng.nextInt(-grainRange, grainRange + 1)
      pixels[i] =
        Color.rgb(
          (r0 + n).coerceIn(0, 255),
          (g0 + n).coerceIn(0, 255),
          (b0 + n).coerceIn(0, 255),
        )
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateMasonry(size: Int, stoneColor: Int, mortarColor: Int, seed: Int): Bitmap {
    val rng = Random(seed)
    val pixels = IntArray(size * size)
    val sr = Color.red(stoneColor)
    val sg = Color.green(stoneColor)
    val sb = Color.blue(stoneColor)
    val mr = Color.red(mortarColor)
    val mg = Color.green(mortarColor)
    val mb = Color.blue(mortarColor)

    val rowH = size / 8
    val colW = size / 4
    for (y in 0 until size) {
      val row = y / rowH
      val localY = y % rowH
      val xShift = if (row % 2 == 1) colW / 2 else 0
      for (x in 0 until size) {
        val sx = (x + xShift) % size
        val localX = sx % colW
        val isMortar = localY < 2 || localX < 2
        val noise = rng.nextInt(-10, 11)
        val blockTint = ((row * 7 + (sx / colW) * 13) % 11) - 5
        if (isMortar) {
          pixels[y * size + x] =
            Color.rgb(
              (mr + noise / 2).coerceIn(0, 255),
              (mg + noise / 2).coerceIn(0, 255),
              (mb + noise / 2).coerceIn(0, 255),
            )
        } else {
          pixels[y * size + x] =
            Color.rgb(
              (sr + noise + blockTint).coerceIn(0, 255),
              (sg + noise + blockTint).coerceIn(0, 255),
              (sb + noise + blockTint).coerceIn(0, 255),
            )
        }
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateAsphalt(size: Int): Bitmap {
    val rng = Random(77)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val grain = rng.nextInt(-13, 14)
        val tireWear = (sin(x.toFloat() / size * Math.PI * 2.0) * 6.0).toInt()
        val base = 54 + grain + tireWear
        pixels[y * size + x] =
          Color.rgb(base.coerceIn(24, 92), base.coerceIn(24, 92), (base + 3).coerceIn(26, 96))
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generatePavers(size: Int): Bitmap {
    val rng = Random(51)
    val pixels = IntArray(size * size)
    val tile = size / 6
    for (y in 0 until size) {
      for (x in 0 until size) {
        val seam = (x % tile < 2) || (y % tile < 2)
        val noise = rng.nextInt(-8, 9)
        val baseR = if (seam) 142 else 198 + noise
        val baseG = if (seam) 134 else 186 + noise
        val baseB = if (seam) 122 else 168 + noise
        pixels[y * size + x] =
          Color.rgb(baseR.coerceIn(0, 255), baseG.coerceIn(0, 255), baseB.coerceIn(0, 255))
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateSand(size: Int): Bitmap {
    val rng = Random(204)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val ripple = (sin((y * 0.16f + sin(x * 0.08f) * 1.6f)) * 7f).toInt()
        val grain = rng.nextInt(-9, 10)
        val r = (224 + ripple + grain).coerceIn(0, 255)
        val g = (198 + ripple + grain).coerceIn(0, 255)
        val b = (156 + ripple / 2 + grain).coerceIn(0, 255)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateWater(size: Int): Bitmap {
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val wave =
          (sin(x * 0.12f) * cos(y * 0.10f) * 14f + cos((x + y) * 0.09f) * 8f).toInt()
        val r = (22 + wave / 2).coerceIn(0, 255)
        val g = (118 + wave).coerceIn(0, 255)
        val b = (146 + wave).coerceIn(0, 255)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateGlass(size: Int): Bitmap {
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val vRatio = y.toFloat() / size
      for (x in 0 until size) {
        val diag = abs((x - y).toFloat() / size)
        val sheen = if (diag < 0.14f) 26 else 0
        val r = (36 + sheen + (1f - vRatio) * 18).toInt().coerceIn(0, 255)
        val g = (52 + sheen + (1f - vRatio) * 24).toInt().coerceIn(0, 255)
        val b = (66 + sheen + (1f - vRatio) * 32).toInt().coerceIn(0, 255)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateTire(size: Int): Bitmap {
    val rng = Random(13)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val tread = if ((y % 16) < 4) -10 else 0
        val noise = rng.nextInt(-5, 6)
        val c = (36 + tread + noise).coerceIn(18, 60)
        pixels[y * size + x] = Color.rgb(c, c, c + 2)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateBark(size: Int): Bitmap {
    val rng = Random(31)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val ring = if (y % 14 < 3) -22 else 0
      for (x in 0 until size) {
        val noise = rng.nextInt(-10, 11)
        val r = (122 + ring + noise).coerceIn(0, 255)
        val g = (94 + ring + noise).coerceIn(0, 255)
        val b = (68 + ring + noise).coerceIn(0, 255)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateFrond(size: Int): Bitmap {
    val rng = Random(64)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      for (x in 0 until size) {
        val vein = if (abs(x - size / 2) < 3 || ((x + y) % 10 < 2)) -16 else 0
        val noise = rng.nextInt(-8, 9)
        val r = (46 + vein + noise).coerceIn(0, 255)
        val g = (98 + vein + noise).coerceIn(0, 255)
        val b = (42 + vein + noise).coerceIn(0, 255)
        pixels[y * size + x] = Color.rgb(r, g, b)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }

  private fun generateAwning(size: Int): Bitmap {
    val pixels = IntArray(size * size)
    val stripeW = size / 6
    for (y in 0 until size) {
      for (x in 0 until size) {
        val even = (x / stripeW) % 2 == 0
        pixels[y * size + x] =
          if (even) Color.rgb(178, 72, 48) else Color.rgb(235, 224, 202)
      }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
  }
}
