package com.example.game.camera

import com.example.game.input.GameInputState
import com.example.game.math.MathUtils
import com.example.game.math.Vec3
import com.example.game.world.MogadishuWorld
import kotlin.math.abs

/**
 * 360-degree third-person orbit camera with smooth spring follow, speed-reactive distance
 * when driving, and AABB collision raycasting so the camera never clips inside buildings.
 */
class ThirdPersonCamera {
  var yawDeg: Float = 205f // Starts looking north-east over the character toward the SUV & Lido Ocean
  var pitchDeg: Float = 18f

  val cameraPos = Vec3()
  val lookTarget = Vec3()

  private var currentDist: Float = 4.6f
  private val smoothedTarget = Vec3(5.8f, 1.45f, 6.5f)

  fun resetBehind(targetYawDeg: Float) {
    yawDeg = (targetYawDeg + 180f) % 360f
    pitchDeg = 17f
  }

  fun update(
    dt: Float,
    input: GameInputState,
    targetPos: Vec3,
    targetYawDeg: Float,
    isDriving: Boolean,
    vehicleSpeed: Float,
    world: MogadishuWorld,
  ) {
    val (deltaYaw, deltaPitch) = input.consumeCameraDrag()
    yawDeg = (yawDeg - deltaYaw * 0.24f) % 360f
    if (yawDeg < 0f) yawDeg += 360f
    pitchDeg = MathUtils.clamp(pitchDeg + deltaPitch * 0.18f, -6f, 64f)

    if (input.consumeCameraReset()) {
      resetBehind(targetYawDeg)
    }

    val targetOffsetY = if (isDriving) 1.55f else 1.42f
    val desiredTargetX = targetPos.x
    val desiredTargetY = targetPos.y + targetOffsetY
    val desiredTargetZ = targetPos.z

    val followLerp = MathUtils.clamp(dt * (if (isDriving) 12f else 10f), 0f, 1f)
    smoothedTarget.x = MathUtils.lerp(smoothedTarget.x, desiredTargetX, followLerp)
    smoothedTarget.y = MathUtils.lerp(smoothedTarget.y, desiredTargetY, followLerp)
    smoothedTarget.z = MathUtils.lerp(smoothedTarget.z, desiredTargetZ, followLerp)

    lookTarget.set(smoothedTarget)

    val speedExtra = if (isDriving) MathUtils.clamp(abs(vehicleSpeed) * 0.11f, 0f, 2.2f) else 0f
    val desiredDist = (if (isDriving) 6.9f else 4.5f) + speedExtra
    currentDist = MathUtils.lerp(currentDist, desiredDist, MathUtils.clamp(dt * 6f, 0f, 1f))

    // Spherical offset around lookTarget
    val cosP = MathUtils.cosDeg(pitchDeg)
    val sinP = MathUtils.sinDeg(pitchDeg)
    val sinY = MathUtils.sinDeg(yawDeg)
    val cosY = MathUtils.cosDeg(yawDeg)

    val dirX = sinY * cosP
    val dirY = sinP
    val dirZ = cosY * cosP

    // Raycast against blocking building colliders so camera never clips inside architecture
    var safeT = 1f
    val rayDx = dirX * currentDist
    val rayDy = dirY * currentDist
    val rayDz = dirZ * currentDist
    for (i in world.colliders.indices) {
      val box = world.colliders[i]
      if (!box.blocksCamera) continue
      val t =
        MathUtils.intersectSegmentAabb(
          smoothedTarget.x,
          smoothedTarget.y,
          smoothedTarget.z,
          rayDx,
          rayDy,
          rayDz,
          box,
        )
      if (t < safeT) safeT = t
    }

    val clampedDist = (currentDist * safeT - 0.35f).coerceAtLeast(1.1f)
    cameraPos.x = smoothedTarget.x + dirX * clampedDist
    cameraPos.y = smoothedTarget.y + dirY * clampedDist
    cameraPos.z = smoothedTarget.z + dirZ * clampedDist

    // Never dip below ground + 0.35m
    val minCamY = world.getGroundHeight(cameraPos.x, cameraPos.z) + 0.42f
    if (cameraPos.y < minCamY) {
      cameraPos.y = minCamY
    }
  }
}
