package com.example.game.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.camera.ThirdPersonCamera
import com.example.game.graphics.GraphicsConfig
import com.example.game.graphics.GraphicsQuality
import com.example.game.graphics.Mesh
import com.example.game.graphics.MeshBuilder
import com.example.game.graphics.ProceduralTextures
import com.example.game.graphics.RenderContext
import com.example.game.graphics.ShaderLibrary
import com.example.game.graphics.ShadowMapFbo
import com.example.game.input.GameInputState
import com.example.game.math.Vec3
import com.example.game.player.PlayerCharacter
import com.example.game.vehicle.DrivableVehicle
import com.example.game.world.MogadishuWorld
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.roundToInt

class HimiloRenderer(
  private val input: GameInputState,
  private val onTelemetry: (GameTelemetry) -> Unit,
  private val onWorldLayoutReady: (MinimapWorldLayout) -> Unit,
) : GLSurfaceView.Renderer {

  @Volatile
  private var requestedQuality: GraphicsQuality = GraphicsQuality.MEDIUM

  private var shaders: ShaderLibrary? = null
  private var textures: ProceduralTextures? = null
  private var shadowMapFbo: ShadowMapFbo? = null
  private var renderCtx: RenderContext? = null
  private var skyDomeMesh: Mesh? = null

  private var world: MogadishuWorld? = null
  private var player: PlayerCharacter? = null
  private var vehicle: DrivableVehicle? = null
  private val camera = ThirdPersonCamera()

  private var viewportWidth = 1280
  private var viewportHeight = 720
  private var gpuName = "OpenGL ES 3.0"

  private val projMatrix = FloatArray(16)
  private val viewMatrix = FloatArray(16)
  private val lightProjMatrix = FloatArray(16)
  private val lightViewMatrix = FloatArray(16)

  private val sunDir = Vec3(0.54f, 0.75f, 0.38f).normalize()
  private val headlightPos = Vec3()
  private val headlightDir = Vec3()

  private var lastFrameNanos = 0L
  private var elapsedSec = 0f
  private var fpsAccumulator = 0f
  private var fpsFrames = 0
  private var currentFps = 60
  private var lastTelemetryMs = 0L

  fun setGraphicsQuality(quality: GraphicsQuality) {
    requestedQuality = quality
  }

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    GLES30.glEnable(GLES30.GL_CULL_FACE)
    GLES30.glCullFace(GLES30.GL_BACK)
    GLES30.glClearColor(0.56f, 0.77f, 0.90f, 1.0f)

    gpuName = GLES30.glGetString(GLES30.GL_RENDERER) ?: "OpenGL ES 3.0"

    val shaderLib = ShaderLibrary()
    val procTextures = ProceduralTextures()
    val shadowFbo = ShadowMapFbo()
    val ctx = RenderContext(shaderLib, procTextures)
    val cityWorld = MogadishuWorld()
    val hero = PlayerCharacter()
    val suv = DrivableVehicle()
    val skyMesh = MeshBuilder.createUnitSphere(14, 24)

    shaders = shaderLib
    textures = procTextures
    shadowMapFbo = shadowFbo
    renderCtx = ctx
    world = cityWorld
    player = hero
    vehicle = suv
    skyDomeMesh = skyMesh

    lastFrameNanos = System.nanoTime()
    onWorldLayoutReady(
      MinimapWorldLayout(
        buildings = cityWorld.minimapBuildings.toList(),
        roads = cityWorld.minimapRoads.toList(),
        shorelineX = 44f,
      )
    )
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    viewportWidth = width.coerceAtLeast(1)
    viewportHeight = height.coerceAtLeast(1)
    GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
  }

  override fun onDrawFrame(gl: GL10?) {
    val ctx = renderCtx ?: return
    val cityWorld = world ?: return
    val hero = player ?: return
    val suv = vehicle ?: return
    val shadowFbo = shadowMapFbo ?: return

    val now = System.nanoTime()
    val rawDt = if (lastFrameNanos == 0L) 0.016f else (now - lastFrameNanos) / 1_000_000_000f
    lastFrameNanos = now
    val dt = rawDt.coerceIn(0.001f, 0.05f)
    elapsedSec += dt

    fpsAccumulator += rawDt
    fpsFrames++
    if (fpsAccumulator >= 0.4f) {
      currentFps = (fpsFrames / fpsAccumulator).roundToInt().coerceIn(1, 240)
      fpsAccumulator = 0f
      fpsFrames = 0
    }

    val gfxConfig = GraphicsConfig.forQuality(requestedQuality)
    ctx.graphicsConfig = gfxConfig

    // Handle discrete player/vehicle actions
    if (input.consumeVehicleToggle()) {
      if (hero.isInVehicle) {
        val exitPos = suv.getExitPosition(cityWorld)
        hero.position.set(exitPos)
        hero.yawDeg = suv.yawDeg
        hero.isInVehicle = false
        suv.isOccupied = false
      } else if (suv.distanceTo(hero.position) <= 4.5f) {
        hero.isInVehicle = true
        suv.isOccupied = true
      }
    }
    if (input.consumeHeadlightToggle()) {
      suv.headlightsOn = !suv.headlightsOn
    }

    // Step simulation
    suv.update(dt, input, cityWorld)
    hero.update(dt, input, camera.yawDeg, cityWorld, suv)

    val camTargetPos = if (hero.isInVehicle) suv.position else hero.position
    val camTargetYaw = if (hero.isInVehicle) suv.yawDeg else hero.yawDeg
    camera.update(
      dt = dt,
      input = input,
      targetPos = camTargetPos,
      targetYawDeg = camTargetYaw,
      isDriving = hero.isInVehicle,
      vehicleSpeed = suv.speed,
      world = cityWorld,
    )

    // 1. Directional Shadow Depth Pass (Medium / High where supported)
    var shadowsActive = false
    if (gfxConfig.shadowsEnabled && shadowFbo.ensureSize(gfxConfig.shadowMapSize)) {
      shadowsActive = true
      val focusX = camTargetPos.x
      val focusZ = camTargetPos.z
      Matrix.orthoM(lightProjMatrix, 0, -56f, 56f, -56f, 56f, 1f, 195f)
      Matrix.setLookAtM(
        lightViewMatrix,
        0,
        focusX + sunDir.x * 88f,
        sunDir.y * 88f,
        focusZ + sunDir.z * 88f,
        focusX,
        0f,
        focusZ,
        0f,
        1f,
        0f,
      )
      Matrix.multiplyMM(ctx.lightSpaceMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

      ctx.isShadowPass = true
      ctx.shaders.depthShadowShader.use()
      shadowFbo.bindForWrite()
      cityWorld.render(ctx, camera.cameraPos.x, camera.cameraPos.z)
      suv.render(ctx)
      hero.render(ctx)
      shadowFbo.unbind()
    } else if (!gfxConfig.shadowsEnabled) {
      shadowFbo.ensureSize(0)
    }

    // 2. Main Forward Lit Pass
    ctx.isShadowPass = false
    GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

    val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
    Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.25f, gfxConfig.drawDistance + 180f)
    Matrix.setLookAtM(
      viewMatrix,
      0,
      camera.cameraPos.x,
      camera.cameraPos.y,
      camera.cameraPos.z,
      camera.lookTarget.x,
      camera.lookTarget.y,
      camera.lookTarget.z,
      0f,
      1f,
      0f,
    )
    Matrix.multiplyMM(ctx.viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

    val lit = ctx.shaders.worldLitShader
    lit.use()
    lit.setMat4("uViewProj", ctx.viewProjMatrix)
    lit.setMat4("uLightSpaceMat", ctx.lightSpaceMatrix)
    lit.setVec3("uCameraPos", camera.cameraPos.x, camera.cameraPos.y, camera.cameraPos.z)
    lit.setVec3("uSunDir", sunDir.x, sunDir.y, sunDir.z)
    lit.setVec3("uSunColor", 1.04f, 0.96f, 0.84f)
    lit.setVec3("uSkyAmbient", 0.36f, 0.46f, 0.56f)
    lit.setVec3("uGroundAmbient", 0.34f, 0.29f, 0.23f)
    lit.setInt("uTexture", 0)
    lit.setInt("uShadowMap", 1)
    lit.setInt("uShadowQuality", if (shadowsActive) gfxConfig.shadowPcfSamples else 0)
    val texel = if (shadowFbo.size > 0) 1f / shadowFbo.size else 1f / 1024f
    lit.setVec2("uShadowTexelSize", texel, texel)
    lit.setInt("uSpecularEnabled", if (gfxConfig.specularEnabled) 1 else 0)
    lit.setInt("uWaterWavesEnabled", if (gfxConfig.waterWavesEnabled) 1 else 0)
    lit.setFloat("uTime", elapsedSec)
    lit.setVec3("uFogColor", 0.78f, 0.85f, 0.89f)
    lit.setFloat("uFogStart", gfxConfig.fogStart)
    lit.setFloat("uFogEnd", gfxConfig.drawDistance)

    val showHeadlights = gfxConfig.headlightSpotEnabled && suv.headlightsOn && hero.isInVehicle
    lit.setInt("uHeadlightOn", if (showHeadlights) 1 else 0)
    if (showHeadlights) {
      suv.getHeadlightWorldPos(headlightPos)
      suv.getHeadlightWorldDir(headlightDir)
      lit.setVec3("uHeadlightPos", headlightPos.x, headlightPos.y, headlightPos.z)
      lit.setVec3("uHeadlightDir", headlightDir.x, headlightDir.y, headlightDir.z)
    }

    if (shadowsActive) {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowFbo.depthTextureId)
    } else {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ctx.textures.solidWhite)
    }

    cityWorld.render(ctx, camera.cameraPos.x, camera.cameraPos.z)
    suv.render(ctx)
    hero.render(ctx)

    // 3. Atmospheric Sky Dome Pass (drawn last with LEQUAL depth test)
    skyDomeMesh?.let { sky ->
      GLES30.glDepthFunc(GLES30.GL_LEQUAL)
      GLES30.glCullFace(GLES30.GL_FRONT)
      val skyShader = ctx.shaders.skyDomeShader
      skyShader.use()
      skyShader.setMat4("uViewProj", ctx.viewProjMatrix)
      skyShader.setVec3("uCameraPos", camera.cameraPos.x, camera.cameraPos.y, camera.cameraPos.z)
      skyShader.setVec3("uSunDir", sunDir.x, sunDir.y, sunDir.z)
      skyShader.setVec3("uZenithColor", 0.16f, 0.45f, 0.76f)
      skyShader.setVec3("uHorizonColor", 0.76f, 0.85f, 0.90f)
      skyShader.setVec3("uSunGlowColor", 1.0f, 0.88f, 0.66f)
      sky.draw()
      GLES30.glCullFace(GLES30.GL_BACK)
      GLES30.glDepthFunc(GLES30.GL_LESS)
    }

    // 4. Throttled HUD Telemetry Sync (~16 Hz)
    val nowMs = System.currentTimeMillis()
    if (nowMs - lastTelemetryMs >= 60L) {
      lastTelemetryMs = nowMs
      val distToVehicle = suv.distanceTo(hero.position)
      val speedKmh =
        if (hero.isInVehicle) (abs(suv.speed) * 3.6f).roundToInt()
        else (hero.currentSpeedMps * 3.6f).roundToInt()
      onTelemetry(
        GameTelemetry(
          fps = currentFps,
          speedKmh = speedKmh,
          isInVehicle = hero.isInVehicle,
          nearVehicle = !hero.isInVehicle && distToVehicle <= 4.5f,
          distanceToVehicleMeters = distToVehicle,
          headlightsOn = suv.headlightsOn,
          zoneNameResId = cityWorld.getZoneNameResId(camTargetPos.x, camTargetPos.z),
          playerX = hero.position.x,
          playerZ = hero.position.z,
          playerYawDeg = hero.yawDeg,
          vehicleX = suv.position.x,
          vehicleZ = suv.position.z,
          vehicleYawDeg = suv.yawDeg,
          cameraYawDeg = camera.yawDeg,
          graphicsQuality = requestedQuality,
          shadowsActive = shadowsActive,
          shadowsSupported = shadowFbo.isSupported,
          gpuRenderer = gpuName,
        )
      )
    }
  }

  fun release() {
    world?.release()
    player?.release()
    vehicle?.release()
    skyDomeMesh?.release()
    shadowMapFbo?.release()
    textures?.release()
    shaders?.release()
  }
}
