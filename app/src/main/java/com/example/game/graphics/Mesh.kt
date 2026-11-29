package com.example.game.graphics

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * OpenGL ES 3.0 VAO/VBO/EBO mesh wrapper with vertex layout:
 * position (3 floats), normal (3 floats), uv (2 floats).
 */
class Mesh(vertices: FloatArray, indices: IntArray) {
  private val vaoId: Int
  private val vboId: Int
  private val eboId: Int
  val indexCount: Int = indices.size

  init {
    val vaos = IntArray(1)
    val vbos = IntArray(2)
    GLES30.glGenVertexArrays(1, vaos, 0)
    GLES30.glGenBuffers(2, vbos, 0)
    vaoId = vaos[0]
    vboId = vbos[0]
    eboId = vbos[1]

    val vBuffer =
      ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(vertices)
    vBuffer.position(0)

    val iBuffer =
      ByteBuffer.allocateDirect(indices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asIntBuffer()
        .put(indices)
    iBuffer.position(0)

    GLES30.glBindVertexArray(vaoId)

    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      vertices.size * 4,
      vBuffer,
      GLES30.GL_STATIC_DRAW,
    )

    GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)
    GLES30.glBufferData(
      GLES30.GL_ELEMENT_ARRAY_BUFFER,
      indices.size * 4,
      iBuffer,
      GLES30.GL_STATIC_DRAW,
    )

    val stride = 8 * 4
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
    GLES30.glEnableVertexAttribArray(2)
    GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

    GLES30.glBindVertexArray(0)
  }

  fun draw() {
    GLES30.glBindVertexArray(vaoId)
    GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    GLES30.glBindVertexArray(0)
  }

  fun release() {
    GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
    GLES30.glDeleteBuffers(2, intArrayOf(vboId, eboId), 0)
  }
}

class MeshBuilder {
  private val verts = ArrayList<Float>(1024)
  private val inds = ArrayList<Int>(512)

  private fun addVertex(
    px: Float,
    py: Float,
    pz: Float,
    nx: Float,
    ny: Float,
    nz: Float,
    u: Float,
    v: Float,
  ): Int {
    val idx = verts.size / 8
    verts.add(px)
    verts.add(py)
    verts.add(pz)
    verts.add(nx)
    verts.add(ny)
    verts.add(nz)
    verts.add(u)
    verts.add(v)
    return idx
  }

  fun addQuad(
    x0: Float,
    y0: Float,
    z0: Float,
    x1: Float,
    y1: Float,
    z1: Float,
    x2: Float,
    y2: Float,
    z2: Float,
    x3: Float,
    y3: Float,
    z3: Float,
    nx: Float,
    ny: Float,
    nz: Float,
    uScale: Float = 1f,
    vScale: Float = 1f,
  ) {
    val i0 = addVertex(x0, y0, z0, nx, ny, nz, 0f, vScale)
    val i1 = addVertex(x1, y1, z1, nx, ny, nz, uScale, vScale)
    val i2 = addVertex(x2, y2, z2, nx, ny, nz, uScale, 0f)
    val i3 = addVertex(x3, y3, z3, nx, ny, nz, 0f, 0f)
    inds.add(i0)
    inds.add(i1)
    inds.add(i2)
    inds.add(i0)
    inds.add(i2)
    inds.add(i3)
  }

  fun addBox(
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    uvTile: Float = 1f,
  ) {
    val hx = sx * 0.5f
    val hy = sy * 0.5f
    val hz = sz * 0.5f
    val x0 = cx - hx
    val x1 = cx + hx
    val y0 = cy - hy
    val y1 = cy + hy
    val z0 = cz - hz
    val z1 = cz + hz

    // Front (+Z)
    addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, sx * uvTile, sy * uvTile)
    // Back (-Z)
    addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, sx * uvTile, sy * uvTile)
    // Right (+X)
    addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, sz * uvTile, sy * uvTile)
    // Left (-X)
    addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, sz * uvTile, sy * uvTile)
    // Top (+Y)
    addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, sx * uvTile, sz * uvTile)
    // Bottom (-Y)
    addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, sx * uvTile, sz * uvTile)
  }

  /**
   * Builds a tapered prism / sloped box where top face can have a different X/Z size and Z offset
   * (ideal for realistic automotive hoods, cabins, roofs, and fenders).
   */
  fun addTaperedBox(
    cx: Float,
    cy: Float,
    cz: Float,
    bottomSx: Float,
    bottomSz: Float,
    topSx: Float,
    topSz: Float,
    topOffsetZ: Float,
    height: Float,
  ) {
    val y0 = cy - height * 0.5f
    val y1 = cy + height * 0.5f
    val bx0 = cx - bottomSx * 0.5f
    val bx1 = cx + bottomSx * 0.5f
    val bz0 = cz - bottomSz * 0.5f
    val bz1 = cz + bottomSz * 0.5f

    val tx0 = cx - topSx * 0.5f
    val tx1 = cx + topSx * 0.5f
    val tz0 = cz + topOffsetZ - topSz * 0.5f
    val tz1 = cz + topOffsetZ + topSz * 0.5f

    addFaceWithComputedNormal(bx0, y0, bz1, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz1)
    addFaceWithComputedNormal(bx1, y0, bz0, bx0, y0, bz0, tx0, y1, tz0, tx1, y1, tz0)
    addFaceWithComputedNormal(bx1, y0, bz1, bx1, y0, bz0, tx1, y1, tz0, tx1, y1, tz1)
    addFaceWithComputedNormal(bx0, y0, bz0, bx0, y0, bz1, tx0, y1, tz1, tx0, y1, tz0)
    addFaceWithComputedNormal(tx0, y1, tz1, tx1, y1, tz1, tx1, y1, tz0, tx0, y1, tz0)
    addFaceWithComputedNormal(bx0, y0, bz0, bx1, y0, bz0, bx1, y0, bz1, bx0, y0, bz1)
  }

  private fun addFaceWithComputedNormal(
    x0: Float,
    y0: Float,
    z0: Float,
    x1: Float,
    y1: Float,
    z1: Float,
    x2: Float,
    y2: Float,
    z2: Float,
    x3: Float,
    y3: Float,
    z3: Float,
  ) {
    val ux = x1 - x0
    val uy = y1 - y0
    val uz = z1 - z0
    val vx = x3 - x0
    val vy = y3 - y0
    val vz = z3 - z0
    var nx = uy * vz - uz * vy
    var ny = uz * vx - ux * vz
    var nz = ux * vy - uy * vx
    val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
    if (len > 1e-6f) {
      nx /= len
      ny /= len
      nz /= len
    }
    addQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, 1f, 1f)
  }

  fun addCylinderY(
    cx: Float,
    bottomY: Float,
    cz: Float,
    radiusBottom: Float,
    radiusTop: Float,
    height: Float,
    segments: Int = 16,
  ) {
    val baseIdx = verts.size / 8
    val topY = bottomY + height
    for (i in 0..segments) {
      val t = i.toFloat() / segments
      val angle = t * (2.0 * PI).toFloat()
      val cosA = cos(angle)
      val sinA = sin(angle)
      addVertex(
        cx + cosA * radiusBottom,
        bottomY,
        cz + sinA * radiusBottom,
        cosA,
        0f,
        sinA,
        t * 2f,
        0f,
      )
      addVertex(
        cx + cosA * radiusTop,
        topY,
        cz + sinA * radiusTop,
        cosA,
        0f,
        sinA,
        t * 2f,
        1f,
      )
    }
    for (i in 0 until segments) {
      val i0 = baseIdx + i * 2
      val i1 = i0 + 1
      val i2 = i0 + 2
      val i3 = i0 + 3
      inds.add(i0)
      inds.add(i1)
      inds.add(i2)
      inds.add(i2)
      inds.add(i1)
      inds.add(i3)
    }
    // Top cap
    if (radiusTop > 0.001f) {
      val centerTop = addVertex(cx, topY, cz, 0f, 1f, 0f, 0.5f, 0.5f)
      val ringStart = verts.size / 8
      for (i in 0..segments) {
        val angle = i.toFloat() / segments * (2.0 * PI).toFloat()
        val cosA = cos(angle)
        val sinA = sin(angle)
        addVertex(cx + cosA * radiusTop, topY, cz + sinA * radiusTop, 0f, 1f, 0f, cosA * 0.5f + 0.5f, sinA * 0.5f + 0.5f)
      }
      for (i in 0 until segments) {
        inds.add(centerTop)
        inds.add(ringStart + i + 1)
        inds.add(ringStart + i)
      }
    }
  }

  /**
   * Builds a wheel cylinder aligned along the X axis (tire + axle axis).
   */
  fun addWheelX(radius: Float, width: Float, segments: Int = 20) {
    val hx = width * 0.5f
    val baseIdx = verts.size / 8
    for (i in 0..segments) {
      val t = i.toFloat() / segments
      val angle = t * (2.0 * PI).toFloat()
      val cosA = cos(angle)
      val sinA = sin(angle)
      addVertex(-hx, cosA * radius, sinA * radius, 0f, cosA, sinA, t * 2f, 0f)
      addVertex(hx, cosA * radius, sinA * radius, 0f, cosA, sinA, t * 2f, 1f)
    }
    for (i in 0 until segments) {
      val i0 = baseIdx + i * 2
      inds.add(i0)
      inds.add(i0 + 2)
      inds.add(i0 + 1)
      inds.add(i0 + 2)
      inds.add(i0 + 3)
      inds.add(i0 + 1)
    }
    // Left and right wheel faces
    for (side in listOf(-1f, 1f)) {
      val nx = side
      val cx = side * hx
      val center = addVertex(cx, 0f, 0f, nx, 0f, 0f, 0.5f, 0.5f)
      val ring = verts.size / 8
      for (i in 0..segments) {
        val angle = i.toFloat() / segments * (2.0 * PI).toFloat()
        val cosA = cos(angle)
        val sinA = sin(angle)
        addVertex(cx, cosA * radius, sinA * radius, nx, 0f, 0f, cosA * 0.5f + 0.5f, sinA * 0.5f + 0.5f)
      }
      for (i in 0 until segments) {
        if (side > 0) {
          inds.add(center)
          inds.add(ring + i)
          inds.add(ring + i + 1)
        } else {
          inds.add(center)
          inds.add(ring + i + 1)
          inds.add(ring + i)
        }
      }
    }
  }

  fun addSphere(cx: Float, cy: Float, cz: Float, radius: Float, stacks: Int = 12, slices: Int = 16) {
    val baseIdx = verts.size / 8
    for (s in 0..stacks) {
      val v = s.toFloat() / stacks
      val phi = v * PI.toFloat()
      val sinP = sin(phi)
      val cosP = cos(phi)
      for (sl in 0..slices) {
        val u = sl.toFloat() / slices
        val theta = u * (2.0 * PI).toFloat()
        val nx = sinP * cos(theta)
        val ny = cosP
        val nz = sinP * sin(theta)
        addVertex(cx + nx * radius, cy + ny * radius, cz + nz * radius, nx, ny, nz, u, v)
      }
    }
    val stride = slices + 1
    for (s in 0 until stacks) {
      for (sl in 0 until slices) {
        val i0 = baseIdx + s * stride + sl
        val i1 = i0 + stride
        inds.add(i0)
        inds.add(i0 + 1)
        inds.add(i1)
        inds.add(i0 + 1)
        inds.add(i1 + 1)
        inds.add(i1)
      }
    }
  }

  fun build(): Mesh = Mesh(verts.toFloatArray(), inds.toIntArray())

  companion object {
    fun createUnitCube(): Mesh =
      MeshBuilder().apply { addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f) }.build()

    fun createUnitSphere(stacks: Int = 14, slices: Int = 20): Mesh =
      MeshBuilder().apply { addSphere(0f, 0f, 0f, 1f, stacks, slices) }.build()

    fun createUnitCylinder(segments: Int = 14): Mesh =
      MeshBuilder().apply { addCylinderY(0f, 0f, 0f, 1f, 1f, 1f, segments) }.build()

    fun createGroundPlane(width: Float, depth: Float, uvScaleX: Float, uvScaleZ: Float): Mesh =
      MeshBuilder().apply {
        val hx = width * 0.5f
        val hz = depth * 0.5f
        addQuad(-hx, 0f, hz, hx, 0f, hz, hx, 0f, -hz, -hx, 0f, -hz, 0f, 1f, 0f, uvScaleX, uvScaleZ)
      }.build()

    /**
     * Sloped coastal beach mesh spanning x in [xStart, xEnd], z in [zStart, zEnd].
     */
    fun createBeachSlope(
      xStart: Float,
      xEnd: Float,
      zStart: Float,
      zEnd: Float,
      yStart: Float,
      yEnd: Float,
      xSteps: Int = 10,
      zSteps: Int = 18,
    ): Mesh {
      val b = MeshBuilder()
      val baseIdx = b.verts.size / 8
      for (zi in 0..zSteps) {
        val tz = zi.toFloat() / zSteps
        val z = zStart + (zEnd - zStart) * tz
        for (xi in 0..xSteps) {
          val tx = xi.toFloat() / xSteps
          val x = xStart + (xEnd - xStart) * tx
          val y = yStart + (yEnd - yStart) * tx
          val slopeDx = (yEnd - yStart) / (xEnd - xStart)
          val ny = 1f / kotlin.math.sqrt(1f + slopeDx * slopeDx)
          val nx = -slopeDx * ny
          b.addVertex(x, y, z, nx, ny, 0f, tx * 6f, tz * 28f)
        }
      }
      val stride = xSteps + 1
      for (zi in 0 until zSteps) {
        for (xi in 0 until xSteps) {
          val i0 = baseIdx + zi * stride + xi
          val i1 = i0 + 1
          val i2 = i0 + stride
          val i3 = i2 + 1
          b.inds.add(i0)
          b.inds.add(i2)
          b.inds.add(i1)
          b.inds.add(i1)
          b.inds.add(i2)
          b.inds.add(i3)
        }
      }
      return b.build()
    }

    /**
     * Realistic multi-segment palm frond canopy mesh.
     */
    fun createPalmCanopy(frondCount: Int = 9): Mesh {
      val b = MeshBuilder()
      for (f in 0 until frondCount) {
        val yaw = (f.toFloat() / frondCount) * (2.0 * PI).toFloat()
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val rx = -sinY
        val rz = cosY
        var prevX = 0f
        var prevY = 0.25f
        var prevZ = 0f
        val segs = 5
        val frondLen = 3.2f
        for (s in 1..segs) {
          val t = s.toFloat() / segs
          val dist = t * frondLen
          val archY = 0.25f + sin(t * PI.toFloat() * 0.72f) * 0.85f - t * t * 1.45f
          val curX = cosY * dist
          val curZ = sinY * dist
          val halfW = (1f - t * 0.75f) * 0.42f + 0.08f
          b.addFaceWithComputedNormal(
            prevX - rx * halfW,
            prevY,
            prevZ - rz * halfW,
            prevX + rx * halfW,
            prevY,
            prevZ + rz * halfW,
            curX + rx * (halfW * 0.7f),
            archY,
            curZ + rz * (halfW * 0.7f),
            curX - rx * (halfW * 0.7f),
            archY,
            curZ - rz * (halfW * 0.7f),
          )
          // Underside for double-sided visibility from ground
          b.addFaceWithComputedNormal(
            prevX + rx * halfW,
            prevY - 0.02f,
            prevZ + rz * halfW,
            prevX - rx * halfW,
            prevY - 0.02f,
            prevZ - rz * halfW,
            curX - rx * (halfW * 0.7f),
            archY - 0.02f,
            curZ - rz * (halfW * 0.7f),
            curX + rx * (halfW * 0.7f),
            archY - 0.02f,
            curZ + rz * (halfW * 0.7f),
          )
          prevX = curX
          prevY = archY
          prevZ = curZ
        }
      }
      return b.build()
    }

    /**
     * Realistic SUV 4x4 chassis body mesh (facing +Z, length ~4.6m, width ~1.92m).
     */
    fun createSuvChassis(): Mesh {
      val b = MeshBuilder()
      // Lower body skirt & rocker panels
      b.addBox(0f, 0.56f, 0f, 1.92f, 0.46f, 4.52f, 0.5f)
      // Hood (sloped forward toward +Z)
      b.addTaperedBox(0f, 0.94f, 1.48f, 1.88f, 1.48f, 1.78f, 1.35f, -0.05f, 0.34f)
      // Mid cabin beltline
      b.addTaperedBox(0f, 0.96f, -0.72f, 1.90f, 2.94f, 1.84f, 2.86f, 0f, 0.36f)
      // Upper greenhouse roof & pillars frame
      b.addTaperedBox(0f, 1.42f, -0.76f, 1.82f, 2.66f, 1.54f, 2.12f, -0.14f, 0.56f)
      // Front & rear bumpers
      b.addBox(0f, 0.42f, 2.28f, 1.90f, 0.24f, 0.18f, 0.5f)
      b.addBox(0f, 0.44f, -2.28f, 1.90f, 0.26f, 0.18f, 0.5f)
      // Side mirrors
      b.addBox(-1.02f, 1.18f, 0.52f, 0.18f, 0.12f, 0.14f, 0.5f)
      b.addBox(1.02f, 1.18f, 0.52f, 0.18f, 0.12f, 0.14f, 0.5f)
      // Roof rails
      b.addBox(-0.62f, 1.74f, -0.90f, 0.07f, 0.06f, 1.90f, 0.5f)
      b.addBox(0.62f, 1.74f, -0.90f, 0.07f, 0.06f, 1.90f, 0.5f)
      return b.build()
    }

    /**
     * Tinted SUV glass overlay (windshield, side windows, rear glass).
     */
    fun createSuvGlass(): Mesh {
      val b = MeshBuilder()
      // Slightly larger on X/Z so glass sits cleanly in window recesses
      b.addTaperedBox(0f, 1.41f, -0.76f, 1.85f, 2.48f, 1.57f, 1.96f, -0.14f, 0.48f)
      return b.build()
    }

    fun createWheelTire(): Mesh = MeshBuilder().apply { addWheelX(0.39f, 0.27f, 20) }.build()

    fun createWheelRim(): Mesh = MeshBuilder().apply { addWheelX(0.24f, 0.285f, 16) }.build()
  }
}
