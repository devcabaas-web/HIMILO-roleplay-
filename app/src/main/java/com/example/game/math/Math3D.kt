package com.example.game.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(
  var x: Float = 0f,
  var y: Float = 0f,
  var z: Float = 0f,
) {
  fun set(nx: Float, ny: Float, nz: Float): Vec3 {
    x = nx
    y = ny
    z = nz
    return this
  }

  fun set(other: Vec3): Vec3 {
    x = other.x
    y = other.y
    z = other.z
    return this
  }

  fun copyValues(): Vec3 = Vec3(x, y, z)

  fun length(): Float = sqrt(x * x + y * y + z * z)

  fun lengthXZ(): Float = sqrt(x * x + z * z)

  fun normalize(): Vec3 {
    val len = length()
    if (len > 1e-6f) {
      x /= len
      y /= len
      z /= len
    }
    return this
  }

  fun distanceTo(other: Vec3): Float {
    val dx = x - other.x
    val dy = y - other.y
    val dz = z - other.z
    return sqrt(dx * dx + dy * dy + dz * dz)
  }

  fun distanceXZ(other: Vec3): Float {
    val dx = x - other.x
    val dz = z - other.z
    return sqrt(dx * dx + dz * dz)
  }
}

data class ColliderAabb(
  val minX: Float,
  val maxX: Float,
  val minY: Float,
  val maxY: Float,
  val minZ: Float,
  val maxZ: Float,
  val blocksCamera: Boolean = true,
)

object MathUtils {
  const val DEG_TO_RAD = (PI / 180.0).toFloat()
  const val RAD_TO_DEG = (180.0 / PI).toFloat()

  fun clamp(value: Float, minVal: Float, maxVal: Float): Float =
    max(minVal, min(maxVal, value))

  fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  fun normalizeAngleDeg(angle: Float): Float {
    var a = angle % 360f
    if (a > 180f) a -= 360f
    if (a < -180f) a += 360f
    return a
  }

  fun lerpAngleDeg(current: Float, target: Float, t: Float): Float {
    val diff = normalizeAngleDeg(target - current)
    return current + diff * clamp(t, 0f, 1f)
  }

  fun sinDeg(deg: Float): Float = sin(deg * DEG_TO_RAD)

  fun cosDeg(deg: Float): Float = cos(deg * DEG_TO_RAD)

  fun atan2Deg(y: Float, x: Float): Float = atan2(y, x) * RAD_TO_DEG

  /**
   * Resolves horizontal circle vs AABB collisions smoothly so entities slide along walls.
   */
  fun resolveCircleVsAabbs(
    pos: Vec3,
    radius: Float,
    entityBottomY: Float,
    entityTopY: Float,
    colliders: List<ColliderAabb>,
  ): Boolean {
    var collided = false
    for (i in colliders.indices) {
      val box = colliders[i]
      if (entityTopY <= box.minY || entityBottomY >= box.maxY) continue

      val closestX = clamp(pos.x, box.minX, box.maxX)
      val closestZ = clamp(pos.z, box.minZ, box.maxZ)
      val dx = pos.x - closestX
      val dz = pos.z - closestZ
      val distSq = dx * dx + dz * dz

      if (distSq < radius * radius) {
        collided = true
        if (distSq > 1e-6f) {
          val dist = sqrt(distSq)
          val push = radius - dist
          pos.x += (dx / dist) * push
          pos.z += (dz / dist) * push
        } else {
          // Center is inside AABB; push out along shortest axis
          val leftPen = abs(pos.x - box.minX)
          val rightPen = abs(box.maxX - pos.x)
          val backPen = abs(pos.z - box.minZ)
          val frontPen = abs(box.maxZ - pos.z)
          val minPen = min(min(leftPen, rightPen), min(backPen, frontPen))
          when (minPen) {
            leftPen -> pos.x = box.minX - radius
            rightPen -> pos.x = box.maxX + radius
            backPen -> pos.z = box.minZ - radius
            else -> pos.z = box.maxZ + radius
          }
        }
      }
    }
    return collided
  }

  /**
   * Slab intersection for ray vs AABB. Returns t in [0, 1] along segment (origin -> origin + dir)
   * or 1f if no intersection.
   */
  fun intersectSegmentAabb(
    ox: Float,
    oy: Float,
    oz: Float,
    dx: Float,
    dy: Float,
    dz: Float,
    box: ColliderAabb,
  ): Float {
    var tMin = 0f
    var tMax = 1f

    // X slab
    if (abs(dx) < 1e-6f) {
      if (ox < box.minX || ox > box.maxX) return 1f
    } else {
      val inv = 1f / dx
      var t1 = (box.minX - ox) * inv
      var t2 = (box.maxX - ox) * inv
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return 1f
    }

    // Y slab
    if (abs(dy) < 1e-6f) {
      if (oy < box.minY || oy > box.maxY) return 1f
    } else {
      val inv = 1f / dy
      var t1 = (box.minY - oy) * inv
      var t2 = (box.maxY - oy) * inv
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return 1f
    }

    // Z slab
    if (abs(dz) < 1e-6f) {
      if (oz < box.minZ || oz > box.maxZ) return 1f
    } else {
      val inv = 1f / dz
      var t1 = (box.minZ - oz) * inv
      var t2 = (box.maxZ - oz) * inv
      if (t1 > t2) {
        val tmp = t1
        t1 = t2
        t2 = tmp
      }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return 1f
    }

    return tMin
  }
}
