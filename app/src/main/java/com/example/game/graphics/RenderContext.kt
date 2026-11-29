package com.example.game.graphics

import android.opengl.GLES30
import android.opengl.Matrix

/**
 * Shared OpenGL ES 3.0 draw context passed to World, Player, and Vehicle modules so they remain
 * cleanly decoupled from raw GL state management.
 */
class RenderContext(
  val shaders: ShaderLibrary,
  val textures: ProceduralTextures,
) {
  val viewProjMatrix = FloatArray(16)
  val lightSpaceMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)

  var isShadowPass: Boolean = false
  var graphicsConfig: GraphicsConfig = GraphicsConfig.forQuality(GraphicsQuality.MEDIUM)

  fun setIdentityModel() {
    Matrix.setIdentityM(modelMatrix, 0)
  }

  fun setModelTransform(
    tx: Float,
    ty: Float,
    tz: Float,
    yawDeg: Float = 0f,
    pitchDeg: Float = 0f,
    rollDeg: Float = 0f,
    sx: Float = 1f,
    sy: Float = 1f,
    sz: Float = 1f,
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, tx, ty, tz)
    if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
    if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
    if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
    if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
  }

  fun drawMesh(
    mesh: Mesh,
    textureId: Int = textures.solidWhite,
    r: Float = 1f,
    g: Float = 1f,
    b: Float = 1f,
    a: Float = 1f,
    roughness: Float = 0.72f,
    metallic: Float = 0.0f,
    emissiveR: Float = 0f,
    emissiveG: Float = 0f,
    emissiveB: Float = 0f,
    uvScaleX: Float = 1f,
    uvScaleY: Float = 1f,
    isWater: Boolean = false,
  ) {
    if (isShadowPass) {
      Matrix.multiplyMM(mvpMatrix, 0, lightSpaceMatrix, 0, modelMatrix, 0)
      shaders.depthShadowShader.setMat4("uLightMvp", mvpMatrix)
      mesh.draw()
      return
    }

    val shader = shaders.worldLitShader
    shader.setMat4("uModel", modelMatrix)
    shader.setVec2("uUvScale", uvScaleX, uvScaleY)
    shader.setVec4("uBaseColor", r, g, b, a)
    shader.setVec3("uEmissiveColor", emissiveR, emissiveG, emissiveB)
    shader.setFloat("uRoughness", roughness)
    shader.setFloat("uMetallic", metallic)
    shader.setFloat("uIsWater", if (isWater) 1f else 0f)

    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    mesh.draw()
  }

  fun drawBox(
    unitCube: Mesh,
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    textureId: Int,
    r: Float = 1f,
    g: Float = 1f,
    b: Float = 1f,
    roughness: Float = 0.78f,
    metallic: Float = 0f,
    uvScaleX: Float = 1f,
    uvScaleY: Float = 1f,
    yawDeg: Float = 0f,
    emissiveR: Float = 0f,
    emissiveG: Float = 0f,
    emissiveB: Float = 0f,
  ) {
    setModelTransform(cx, cy, cz, yawDeg = yawDeg, sx = sx, sy = sy, sz = sz)
    drawMesh(
      mesh = unitCube,
      textureId = textureId,
      r = r,
      g = g,
      b = b,
      roughness = roughness,
      metallic = metallic,
      emissiveR = emissiveR,
      emissiveG = emissiveG,
      emissiveB = emissiveB,
      uvScaleX = uvScaleX,
      uvScaleY = uvScaleY,
    )
  }
}
