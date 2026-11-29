package com.example.game.player

import android.opengl.Matrix
import com.example.game.graphics.MeshBuilder
import com.example.game.graphics.RenderContext
import com.example.game.input.GameInputState
import com.example.game.math.MathUtils
import com.example.game.math.Vec3
import com.example.game.vehicle.DrivableVehicle
import com.example.game.world.MogadishuWorld
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Articulated third-person 3D human character (~1.78m realistic proportions) with procedural
 * walking, running, and idle kinematics plus hierarchical transform rendering.
 */
class PlayerCharacter {
  val position = Vec3(5.8f, 0.14f, 6.5f)
  var yawDeg: Float = 25f
  var isInVehicle: Boolean = false
  var speedNorm: Float = 0f // 0 = idle, ~0.45 = walk, 1.0 = run
  var currentSpeedMps: Float = 0f

  private var gaitPhase: Float = 0f
  private var idlePhase: Float = 0f
  private val velocity = Vec3()

  private val unitCube = MeshBuilder.createUnitCube()
  private val unitSphere = MeshBuilder.createUnitSphere(12, 16)
  private val unitCylinder = MeshBuilder.createUnitCylinder(12)

  // Scratch matrices for hierarchical limbs
  private val rootMat = FloatArray(16)
  private val tempMat = FloatArray(16)

  fun update(
    dt: Float,
    input: GameInputState,
    cameraYawDeg: Float,
    world: MogadishuWorld,
    vehicle: DrivableVehicle,
  ) {
    idlePhase += dt * 1.9f

    if (isInVehicle) {
      position.set(vehicle.position)
      yawDeg = vehicle.yawDeg
      currentSpeedMps = abs(vehicle.speed)
      speedNorm = 0f
      return
    }

    val rawX = input.moveX
    val rawY = input.moveY // +1 = push stick up (forward away from camera)
    val mag = min(1f, sqrt(rawX * rawX + rawY * rawY))

    if (mag > 0.06f) {
      // Camera forward on XZ plane: camera sits behind target along (-sin(yaw), -cos(yaw)),
      // so camera forward is (sin(yaw), cos(yaw))? Wait: let's match ThirdPersonCamera convention!
      // In ThirdPersonCamera: camPos = target + (sin(yaw)*cos(pitch), sin(pitch), cos(yaw)*cos(pitch)) * dist
      // So look direction from camera to target on XZ is (-sin(yaw), -cos(yaw)), right is (cos(yaw), -sin(yaw)).
      val fwdX = -MathUtils.sinDeg(cameraYawDeg)
      val fwdZ = -MathUtils.cosDeg(cameraYawDeg)
      val rightX = MathUtils.cosDeg(cameraYawDeg)
      val rightZ = -MathUtils.sinDeg(cameraYawDeg)

      var moveDirX = rightX * rawX + fwdX * rawY
      var moveDirZ = rightZ * rawX + fwdZ * rawY
      val len = sqrt(moveDirX * moveDirX + moveDirZ * moveDirZ)
      if (len > 1e-5f) {
        moveDirX /= len
        moveDirZ /= len
      }

      // Walk up to ~0.72 stick or when not sprinting; run at full outer ring or Sprint button
      val wantsRun = input.isSprinting || mag > 0.82f
      val maxSpeed = if (wantsRun) 5.8f else 2.55f
      val targetSpeed = maxSpeed * mag

      currentSpeedMps = MathUtils.lerp(currentSpeedMps, targetSpeed, MathUtils.clamp(dt * 11f, 0f, 1f))
      velocity.x = moveDirX * currentSpeedMps
      velocity.z = moveDirZ * currentSpeedMps

      val targetYaw = MathUtils.atan2Deg(moveDirX, moveDirZ)
      yawDeg = MathUtils.lerpAngleDeg(yawDeg, targetYaw, MathUtils.clamp(dt * 12f, 0f, 1f))
    } else {
      currentSpeedMps = MathUtils.lerp(currentSpeedMps, 0f, MathUtils.clamp(dt * 14f, 0f, 1f))
      velocity.x = MathUtils.sinDeg(yawDeg) * currentSpeedMps
      velocity.z = MathUtils.cosDeg(yawDeg) * currentSpeedMps
    }

    position.x += velocity.x * dt
    position.z += velocity.z * dt

    // Resolve collision with world buildings & props
    val groundY = world.getGroundHeight(position.x, position.z)
    MathUtils.resolveCircleVsAabbs(
      pos = position,
      radius = 0.36f,
      entityBottomY = groundY,
      entityTopY = groundY + 1.78f,
      colliders = world.colliders,
    )

    // Resolve collision against parked/exterior SUV body
    vehicle.pushOutFootPlayer(position, playerRadius = 0.36f)

    world.clampToPlayableBounds(position, margin = 0.6f)
    position.y = world.getGroundHeight(position.x, position.z)

    speedNorm = MathUtils.clamp(currentSpeedMps / 5.8f, 0f, 1f)
    if (currentSpeedMps > 0.15f) {
      val cycleFreq = MathUtils.lerp(5.2f, 10.6f, speedNorm)
      gaitPhase += dt * cycleFreq
    } else {
      gaitPhase = MathUtils.lerp(gaitPhase, 0f, dt * 6f)
    }
  }

  fun render(ctx: RenderContext) {
    if (isInVehicle) return

    val tex = ctx.textures
    val moveBlend = MathUtils.clamp(currentSpeedMps / 2.2f, 0f, 1f)
    val runBlend = MathUtils.clamp((currentSpeedMps - 2.6f) / 3.0f, 0f, 1f)

    val strideAngle = MathUtils.lerp(28f, 54f, runBlend) * moveBlend
    val legSwing = sin(gaitPhase) * strideAngle
    val kneeL = (cos(gaitPhase).coerceAtLeast(0f) * MathUtils.lerp(26f, 65f, runBlend)) * moveBlend
    val kneeR = ((-cos(gaitPhase)).coerceAtLeast(0f) * MathUtils.lerp(26f, 65f, runBlend)) * moveBlend
    val armSwing = -legSwing * 0.78f
    val bobY = abs(sin(gaitPhase)) * MathUtils.lerp(0.03f, 0.085f, runBlend) * moveBlend +
      sin(idlePhase) * 0.008f * (1f - moveBlend)
    val forwardLean = MathUtils.lerp(3f, 13f, runBlend) * moveBlend

    // Pelvis height ~0.92m
    val baseY = position.y + bobY

    // Skin, clothing, and shoe tones (realistic urban coastal attire)
    val skinR = 0.44f
    val skinG = 0.28f
    val skinB = 0.19f
    val shirtR = 0.88f
    val shirtG = 0.85f
    val shirtB = 0.78f
    val vestR = 0.20f
    val vestG = 0.27f
    val vestB = 0.24f
    val pantsR = 0.21f
    val pantsG = 0.24f
    val pantsB = 0.28f

    // 1. Pelvis
    drawLocalPart(ctx, baseY + 0.90f, 0f, 0f, forwardLean * 0.3f, 0f, 0.30f, 0.16f, 0.20f, tex.solidWhite, pantsR, pantsG, pantsB, 0.85f)

    // 2. Torso (Shirt + Jacket/Vest)
    val torsoCenterY = baseY + 1.22f
    drawLocalPart(ctx, torsoCenterY, 0f, 0.02f * moveBlend, forwardLean, 0f, 0.36f, 0.48f, 0.22f, tex.solidWhite, shirtR, shirtG, shirtB, 0.85f)
    drawLocalPart(ctx, torsoCenterY + 0.01f, 0f, 0.02f * moveBlend, forwardLean, 0f, 0.38f, 0.42f, 0.24f, tex.solidWhite, vestR, vestG, vestB, 0.88f)

    // 3. Neck & Head
    drawLocalPart(ctx, baseY + 1.50f, 0f, 0.05f * moveBlend, forwardLean * 0.5f, 0f, 0.10f, 0.10f, 0.10f, tex.solidWhite, skinR, skinG, skinB, 0.65f)

    // Head sphere
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(rootMat, 0, position.x, baseY + 1.65f, position.z)
    Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.translateM(rootMat, 0, 0f, 0f, 0.06f * moveBlend)
    Matrix.scaleM(rootMat, 0, 0.115f, 0.132f, 0.125f)
    drawRawMatrix(ctx, unitSphere, rootMat, tex.solidWhite, skinR, skinG, skinB, 0.62f)

    // Short hair cap
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(rootMat, 0, position.x, baseY + 1.69f, position.z)
    Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.translateM(rootMat, 0, 0f, 0f, 0.05f * moveBlend)
    Matrix.scaleM(rootMat, 0, 0.118f, 0.105f, 0.126f)
    drawRawMatrix(ctx, unitSphere, rootMat, tex.solidWhite, 0.09f, 0.08f, 0.08f, 0.90f)

    // 4. Left & Right Arms (shoulder at y = baseY + 1.41f)
    renderLimb(
      ctx = ctx,
      hipX = -0.24f,
      hipY = baseY + 1.40f,
      hipZ = 0.02f * moveBlend,
      upperPitch = armSwing,
      lowerPitch = -14f - abs(armSwing) * 0.4f,
      upperLen = 0.27f,
      lowerLen = 0.25f,
      upperThick = 0.095f,
      lowerThick = 0.080f,
      upperR = shirtR,
      upperG = shirtG,
      upperB = shirtB,
      lowerR = skinR,
      lowerG = skinG,
      lowerB = skinB,
    )
    renderLimb(
      ctx = ctx,
      hipX = 0.24f,
      hipY = baseY + 1.40f,
      hipZ = 0.02f * moveBlend,
      upperPitch = -armSwing,
      lowerPitch = -14f - abs(armSwing) * 0.4f,
      upperLen = 0.27f,
      lowerLen = 0.25f,
      upperThick = 0.095f,
      lowerThick = 0.080f,
      upperR = shirtR,
      upperG = shirtG,
      upperB = shirtB,
      lowerR = skinR,
      lowerG = skinG,
      lowerB = skinB,
    )

    // 5. Left & Right Legs (hip at y = baseY + 0.85f)
    renderLimb(
      ctx = ctx,
      hipX = -0.105f,
      hipY = baseY + 0.85f,
      hipZ = 0f,
      upperPitch = legSwing,
      lowerPitch = kneeL,
      upperLen = 0.42f,
      lowerLen = 0.39f,
      upperThick = 0.13f,
      lowerThick = 0.105f,
      upperR = pantsR,
      upperG = pantsG,
      upperB = pantsB,
      lowerR = pantsR,
      lowerG = pantsG,
      lowerB = pantsB,
      footShoe = true,
    )
    renderLimb(
      ctx = ctx,
      hipX = 0.105f,
      hipY = baseY + 0.85f,
      hipZ = 0f,
      upperPitch = -legSwing,
      lowerPitch = kneeR,
      upperLen = 0.42f,
      lowerLen = 0.39f,
      upperThick = 0.13f,
      lowerThick = 0.105f,
      upperR = pantsR,
      upperG = pantsG,
      upperB = pantsB,
      lowerR = pantsR,
      lowerG = pantsG,
      lowerB = pantsB,
      footShoe = true,
    )
  }

  private fun renderLimb(
    ctx: RenderContext,
    hipX: Float,
    hipY: Float,
    hipZ: Float,
    upperPitch: Float,
    lowerPitch: Float,
    upperLen: Float,
    lowerLen: Float,
    upperThick: Float,
    lowerThick: Float,
    upperR: Float,
    upperG: Float,
    upperB: Float,
    lowerR: Float,
    lowerG: Float,
    lowerB: Float,
    footShoe: Boolean = false,
  ) {
    val tex = ctx.textures
    // Joint root at hip/shoulder
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(rootMat, 0, position.x, hipY, position.z)
    Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.translateM(rootMat, 0, hipX, 0f, hipZ)
    Matrix.rotateM(rootMat, 0, upperPitch, 1f, 0f, 0f)

    // Upper segment
    Matrix.setIdentityM(tempMat, 0)
    Matrix.translateM(tempMat, 0, rootMat, 0, 0f, -upperLen * 0.5f, 0f)
    Matrix.scaleM(tempMat, 0, upperThick, upperLen, upperThick)
    drawRawMatrix(ctx, unitCube, tempMat, tex.solidWhite, upperR, upperG, upperB, 0.85f)

    // Elbow / knee joint
    Matrix.translateM(rootMat, 0, 0f, -upperLen, 0f)
    Matrix.rotateM(rootMat, 0, lowerPitch, 1f, 0f, 0f)

    // Lower segment
    Matrix.setIdentityM(tempMat, 0)
    Matrix.translateM(tempMat, 0, rootMat, 0, 0f, -lowerLen * 0.5f, 0f)
    Matrix.scaleM(tempMat, 0, lowerThick, lowerLen, lowerThick)
    drawRawMatrix(ctx, unitCube, tempMat, tex.solidWhite, lowerR, lowerG, lowerB, 0.82f)

    if (footShoe) {
      Matrix.setIdentityM(tempMat, 0)
      Matrix.translateM(tempMat, 0, rootMat, 0, 0f, -lowerLen - 0.025f, 0.045f)
      Matrix.scaleM(tempMat, 0, 0.115f, 0.08f, 0.22f)
      drawRawMatrix(ctx, unitCube, tempMat, tex.solidWhite, 0.12f, 0.12f, 0.13f, 0.72f)
    }
  }

  private fun drawLocalPart(
    ctx: RenderContext,
    worldY: Float,
    localX: Float,
    localZ: Float,
    pitchDeg: Float,
    rollDeg: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    textureId: Int,
    r: Float,
    g: Float,
    b: Float,
    roughness: Float,
  ) {
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(rootMat, 0, position.x, worldY, position.z)
    Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
    Matrix.translateM(rootMat, 0, localX, 0f, localZ)
    if (pitchDeg != 0f) Matrix.rotateM(rootMat, 0, pitchDeg, 1f, 0f, 0f)
    if (rollDeg != 0f) Matrix.rotateM(rootMat, 0, rollDeg, 0f, 0f, 1f)
    Matrix.scaleM(rootMat, 0, sx, sy, sz)
    drawRawMatrix(ctx, unitCube, rootMat, textureId, r, g, b, roughness)
  }

  private fun drawRawMatrix(
    ctx: RenderContext,
    mesh: com.example.game.graphics.Mesh,
    matrix: FloatArray,
    textureId: Int,
    r: Float,
    g: Float,
    b: Float,
    roughness: Float,
  ) {
    if (ctx.isShadowPass) {
      Matrix.multiplyMM(tempMat, 0, ctx.lightSpaceMatrix, 0, matrix, 0)
      ctx.shaders.depthShadowShader.setMat4("uLightMvp", tempMat)
      mesh.draw()
      return
    }
    val shader = ctx.shaders.worldLitShader
    shader.setMat4("uModel", matrix)
    shader.setVec2("uUvScale", 1f, 1f)
    shader.setVec4("uBaseColor", r, g, b, 1f)
    shader.setVec3("uEmissiveColor", 0f, 0f, 0f)
    shader.setFloat("uRoughness", roughness)
    shader.setFloat("uMetallic", 0f)
    shader.setFloat("uIsWater", 0f)
    android.opengl.GLES30.glActiveTexture(android.opengl.GLES30.GL_TEXTURE0)
    android.opengl.GLES30.glBindTexture(android.opengl.GLES30.GL_TEXTURE_2D, textureId)
    mesh.draw()
  }

  fun release() {
    unitCube.release()
    unitSphere.release()
    unitCylinder.release()
  }
}
