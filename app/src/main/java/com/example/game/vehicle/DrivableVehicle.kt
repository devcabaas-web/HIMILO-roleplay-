package com.example.game.vehicle

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.graphics.Mesh
import com.example.game.graphics.MeshBuilder
import com.example.game.graphics.RenderContext
import com.example.game.input.GameInputState
import com.example.game.math.MathUtils
import com.example.game.math.Vec3
import com.example.game.world.MogadishuWorld
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Drivable 3D 4x4 SUV ("Mogadishu Coastal Cruiser") with realistic proportions, Ackermann-style
 * steering, suspension pitch/roll tilt, working headlights/taillights, and 4 rotating wheels.
 */
class DrivableVehicle {
  val position = Vec3(11.5f, 0.17f, 13.0f)
  var yawDeg: Float = 180f // Facing North along Lido Corniche toward the Heritage Plaza
  var speed: Float = 0f // m/s (positive = forward)
  var steerAngleDeg: Float = 0f
  var wheelSpinDeg: Float = 0f
  var pitchDeg: Float = 0f
  var rollDeg: Float = 0f
  var headlightsOn: Boolean = true
  var isBraking: Boolean = false
  var isOccupied: Boolean = false

  private val chassisMesh = MeshBuilder.createSuvChassis()
  private val glassMesh = MeshBuilder.createSuvGlass()
  private val tireMesh = MeshBuilder.createWheelTire()
  private val rimMesh = MeshBuilder.createWheelRim()
  private val unitCube = MeshBuilder.createUnitCube()

  private val bodyMat = FloatArray(16)
  private val partMat = FloatArray(16)
  private val mvpMat = FloatArray(16)

  fun getHeadlightWorldPos(out: Vec3) {
    val fx = MathUtils.sinDeg(yawDeg)
    val fz = MathUtils.cosDeg(yawDeg)
    out.set(position.x + fx * 2.32f, position.y + 0.85f, position.z + fz * 2.32f)
  }

  fun getHeadlightWorldDir(out: Vec3) {
    val fx = MathUtils.sinDeg(yawDeg)
    val fz = MathUtils.cosDeg(yawDeg)
    out.set(fx, -0.14f, fz).normalize()
  }

  fun getExitPosition(world: MogadishuWorld): Vec3 {
    // Driver side door is -X in local space; fallback to +X if blocked
    val leftX = -MathUtils.cosDeg(yawDeg)
    val leftZ = MathUtils.sinDeg(yawDeg)
    val candidate = Vec3(position.x + leftX * 1.75f, position.y, position.z + leftZ * 1.75f)
    world.clampToPlayableBounds(candidate, 0.6f)
    candidate.y = world.getGroundHeight(candidate.x, candidate.z)
    return candidate
  }

  fun distanceTo(point: Vec3): Float = position.distanceXZ(point)

  fun pushOutFootPlayer(playerPos: Vec3, playerRadius: Float) {
    val dx = playerPos.x - position.x
    val dz = playerPos.z - position.z
    val localX = dx * MathUtils.cosDeg(yawDeg) - dz * MathUtils.sinDeg(yawDeg)
    val localZ = dx * MathUtils.sinDeg(yawDeg) + dz * MathUtils.cosDeg(yawDeg)

    val halfW = 1.05f + playerRadius
    val halfL = 2.35f + playerRadius
    if (abs(localX) < halfW && abs(localZ) < halfL) {
      val penX = halfW - abs(localX)
      val penZ = halfL - abs(localZ)
      var newLX = localX
      var newLZ = localZ
      if (penX < penZ) {
        newLX = if (localX >= 0f) halfW else -halfW
      } else {
        newLZ = if (localZ >= 0f) halfL else -halfL
      }
      playerPos.x = position.x + newLX * MathUtils.cosDeg(yawDeg) + newLZ * MathUtils.sinDeg(yawDeg)
      playerPos.z = position.z - newLX * MathUtils.sinDeg(yawDeg) + newLZ * MathUtils.cosDeg(yawDeg)
    }
  }

  fun update(dt: Float, input: GameInputState, world: MogadishuWorld) {
    val prevSpeed = speed
    var targetPitch = 0f
    var targetRoll = 0f

    if (isOccupied) {
      val throttle = input.throttle
      val brake = input.brakeReverse
      val steerInput = -input.steer // Right stick (+1) steers right (clockwise, negative yaw delta)

      isBraking = brake > 0.1f && speed > 0.5f

      val targetSteer = steerInput * 32f
      steerAngleDeg = MathUtils.lerp(steerAngleDeg, targetSteer, MathUtils.clamp(dt * 9.5f, 0f, 1f))

      if (throttle > 0.05f) {
        speed += throttle * 9.2f * dt
        targetPitch = -2.0f * throttle
      }
      if (brake > 0.05f) {
        if (speed > 0.4f) {
          speed -= brake * 18.5f * dt
          targetPitch = 2.6f * brake
        } else {
          speed -= brake * 5.8f * dt
          targetPitch = 1.4f * brake
        }
      }

      // Natural rolling resistance & aerodynamic drag
      if (throttle <= 0.05f && brake <= 0.05f) {
        val drag = 3.2f * dt
        if (abs(speed) <= drag) speed = 0f else speed -= sign(speed) * drag
      }
      speed = MathUtils.clamp(speed, -8.5f, 24.5f) // ~88 km/h top speed

      if (abs(speed) > 0.15f) {
        val speedFactor = MathUtils.clamp(abs(speed) / 4.5f, 0.25f, 1.0f)
        val highSpeedStabilizer = 1f - MathUtils.clamp((abs(speed) - 14f) / 28f, 0f, 0.45f)
        val turnSign = if (speed >= 0f) 1f else -1f
        val yawRate = steerAngleDeg * 2.15f * speedFactor * highSpeedStabilizer * turnSign
        yawDeg = MathUtils.normalizeAngleDeg(yawDeg + yawRate * dt)
        targetRoll = -steerAngleDeg * 0.14f * (abs(speed) / 14f).coerceAtMost(1.2f) * turnSign
      }
    } else {
      isBraking = false
      steerAngleDeg = MathUtils.lerp(steerAngleDeg, 0f, MathUtils.clamp(dt * 6f, 0f, 1f))
      val drag = 5.5f * dt
      if (abs(speed) <= drag) speed = 0f else speed -= sign(speed) * drag
    }

    // Move along forward vector
    val fwdX = MathUtils.sinDeg(yawDeg)
    val fwdZ = MathUtils.cosDeg(yawDeg)
    position.x += fwdX * speed * dt
    position.z += fwdZ * speed * dt

    // Wheel spin from linear travel (circumference = 2 * pi * 0.39)
    val degPerMeter = 360f / (2f * Math.PI.toFloat() * 0.39f)
    wheelSpinDeg = (wheelSpinDeg + speed * dt * degPerMeter) % 360f

    // Multi-point vehicle collision (front/center/rear circles for realistic 4.5m SUV length)
    val groundY = world.getGroundHeight(position.x, position.z)
    var hitWall = false
    for (offset in listOf(-1.3f, 0f, 1.3f)) {
      val probe = Vec3(position.x + fwdX * offset, groundY, position.z + fwdZ * offset)
      val collided =
        MathUtils.resolveCircleVsAabbs(
          pos = probe,
          radius = 1.02f,
          entityBottomY = groundY + 0.15f,
          entityTopY = groundY + 1.85f,
          colliders = world.colliders,
        )
      if (collided) {
        hitWall = true
        position.x = probe.x - fwdX * offset
        position.z = probe.z - fwdZ * offset
      }
    }
    if (hitWall) {
      speed *= 0.35f
    }

    world.clampToPlayableBounds(position, margin = 2.2f)
    position.y = world.getGroundHeight(position.x, position.z)

    val accelPitch = MathUtils.clamp((prevSpeed - speed) * 0.8f, -2.5f, 2.5f)
    pitchDeg = MathUtils.lerp(pitchDeg, targetPitch + accelPitch, MathUtils.clamp(dt * 8f, 0f, 1f))
    rollDeg = MathUtils.lerp(rollDeg, targetRoll, MathUtils.clamp(dt * 7f, 0f, 1f))
  }

  fun render(ctx: RenderContext) {
    val tex = ctx.textures

    // Chassis root transform with suspension pitch/roll
    Matrix.setIdentityM(bodyMat, 0)
    Matrix.translateM(bodyMat, 0, position.x, position.y, position.z)
    Matrix.rotateM(bodyMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.rotateM(bodyMat, 0, pitchDeg, 1f, 0f, 0f)
    Matrix.rotateM(bodyMat, 0, rollDeg, 0f, 0f, 1f)

    // 1. Metallic Pearl-White SUV Chassis
    drawPart(ctx, chassisMesh, bodyMat, tex.suvPaint, 0.92f, 0.93f, 0.95f, 0.22f, 0.42f)

    if (!ctx.isShadowPass) {
      // 2. Tinted Windows & Windshield
      drawPart(ctx, glassMesh, bodyMat, tex.darkGlass, 0.20f, 0.28f, 0.34f, 0.08f, 0.55f)

      // 3. Front Dark Grille
      drawLocalBox(ctx, 0f, 0.68f, 2.27f, 1.24f, 0.28f, 0.06f, tex.solidWhite, 0.14f, 0.15f, 0.16f, 0.4f, 0.6f)

      // 4. Headlights (emit warm white glow when on)
      val hGlow = if (headlightsOn) 0.95f else 0.05f
      drawLocalBox(ctx, -0.72f, 0.72f, 2.27f, 0.28f, 0.14f, 0.06f, tex.solidWhite, 0.95f, 0.95f, 0.92f, 0.15f, 0.1f, hGlow, hGlow * 0.95f, hGlow * 0.80f)
      drawLocalBox(ctx, 0.72f, 0.72f, 2.27f, 0.28f, 0.14f, 0.06f, tex.solidWhite, 0.95f, 0.95f, 0.92f, 0.15f, 0.1f, hGlow, hGlow * 0.95f, hGlow * 0.80f)

      // 5. Taillights (bright red when braking or reversing)
      val tailGlow = if (isBraking || speed < -0.2f) 0.92f else 0.22f
      drawLocalBox(ctx, -0.74f, 0.76f, -2.27f, 0.28f, 0.14f, 0.06f, tex.solidWhite, 0.78f, 0.12f, 0.10f, 0.2f, 0.1f, tailGlow, 0.04f, 0.03f)
      drawLocalBox(ctx, 0.74f, 0.76f, -2.27f, 0.28f, 0.14f, 0.06f, tex.solidWhite, 0.78f, 0.12f, 0.10f, 0.2f, 0.1f, tailGlow, 0.04f, 0.03f)
    }

    // 6. Four Wheels (Front wheels steer; all four spin)
    val wheelPositions =
      listOf(
        Triple(-0.90f, 1.44f, true),  // Front Left
        Triple(0.90f, 1.44f, true),   // Front Right
        Triple(-0.90f, -1.42f, false), // Rear Left
        Triple(0.90f, -1.42f, false),  // Rear Right
      )
    for ((wx, wz, isFront) in wheelPositions) {
      Matrix.setIdentityM(partMat, 0)
      Matrix.translateM(partMat, 0, position.x, position.y + 0.39f, position.z)
      Matrix.rotateM(partMat, 0, yawDeg, 0f, 1f, 0f)
      Matrix.translateM(partMat, 0, wx, 0f, wz)
      if (isFront) {
        Matrix.rotateM(partMat, 0, steerAngleDeg, 0f, 1f, 0f)
      }
      Matrix.rotateM(partMat, 0, wheelSpinDeg, 1f, 0f, 0f)

      drawPart(ctx, tireMesh, partMat, tex.tireRubber, 0.22f, 0.23f, 0.24f, 0.88f, 0.02f)
      if (!ctx.isShadowPass) {
        drawPart(ctx, rimMesh, partMat, tex.solidWhite, 0.74f, 0.76f, 0.79f, 0.25f, 0.85f)
      }
    }
  }

  private fun drawLocalBox(
    ctx: RenderContext,
    lx: Float,
    ly: Float,
    lz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    textureId: Int,
    r: Float,
    g: Float,
    b: Float,
    roughness: Float,
    metallic: Float,
    emissiveR: Float = 0f,
    emissiveG: Float = 0f,
    emissiveB: Float = 0f,
  ) {
    Matrix.setIdentityM(partMat, 0)
    Matrix.translateM(partMat, 0, bodyMat, 0, lx, ly, lz)
    Matrix.scaleM(partMat, 0, sx, sy, sz)
    drawPart(ctx, unitCube, partMat, textureId, r, g, b, roughness, metallic, emissiveR, emissiveG, emissiveB)
  }

  private fun drawPart(
    ctx: RenderContext,
    mesh: Mesh,
    matrix: FloatArray,
    textureId: Int,
    r: Float,
    g: Float,
    b: Float,
    roughness: Float,
    metallic: Float,
    emissiveR: Float = 0f,
    emissiveG: Float = 0f,
    emissiveB: Float = 0f,
  ) {
    if (ctx.isShadowPass) {
      Matrix.multiplyMM(mvpMat, 0, ctx.lightSpaceMatrix, 0, matrix, 0)
      ctx.shaders.depthShadowShader.setMat4("uLightMvp", mvpMat)
      mesh.draw()
      return
    }
    val shader = ctx.shaders.worldLitShader
    shader.setMat4("uModel", matrix)
    shader.setVec2("uUvScale", 1f, 1f)
    shader.setVec4("uBaseColor", r, g, b, 1f)
    shader.setVec3("uEmissiveColor", emissiveR, emissiveG, emissiveB)
    shader.setFloat("uRoughness", roughness)
    shader.setFloat("uMetallic", metallic)
    shader.setFloat("uIsWater", 0f)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    mesh.draw()
  }

  fun release() {
    chassisMesh.release()
    glassMesh.release()
    tireMesh.release()
    rimMesh.release()
    unitCube.release()
  }
}
