package com.example.game.graphics

import android.opengl.GLES30
import android.util.Log

/**
 * Manages the directional sun depth FBO for real-time shadow mapping where supported by the GPU.
 * Tries 24-bit depth first and falls back to 16-bit depth before gracefully disabling shadows.
 */
class ShadowMapFbo {
  var fboId: Int = 0
    private set
  var depthTextureId: Int = 0
    private set
  var size: Int = 0
    private set
  var isSupported: Boolean = true
    private set

  fun ensureSize(targetSize: Int): Boolean {
    if (targetSize <= 0) {
      release()
      return false
    }
    if (!isSupported) return false
    if (targetSize == size && fboId != 0 && depthTextureId != 0) return true

    release()
    if (create(targetSize, GLES30.GL_DEPTH_COMPONENT24, GLES30.GL_UNSIGNED_INT)) {
      return true
    }
    if (create(targetSize, GLES30.GL_DEPTH_COMPONENT16, GLES30.GL_UNSIGNED_SHORT)) {
      return true
    }
    Log.w("ShadowMapFbo", "Depth FBO unsupported on this GPU; disabling real-time shadows.")
    isSupported = false
    return false
  }

  private fun create(targetSize: Int, internalFormat: Int, type: Int): Boolean {
    val fbos = IntArray(1)
    val textures = IntArray(1)
    GLES30.glGenFramebuffers(1, fbos, 0)
    GLES30.glGenTextures(1, textures, 0)

    fboId = fbos[0]
    depthTextureId = textures[0]
    size = targetSize

    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthTextureId)
    GLES30.glTexImage2D(
      GLES30.GL_TEXTURE_2D,
      0,
      internalFormat,
      targetSize,
      targetSize,
      0,
      GLES30.GL_DEPTH_COMPONENT,
      type,
      null,
    )
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
    GLES30.glFramebufferTexture2D(
      GLES30.GL_FRAMEBUFFER,
      GLES30.GL_DEPTH_ATTACHMENT,
      GLES30.GL_TEXTURE_2D,
      depthTextureId,
      0,
    )
    GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
    GLES30.glReadBuffer(GLES30.GL_NONE)

    val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

    if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
      release()
      return false
    }
    return true
  }

  fun bindForWrite() {
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
    GLES30.glViewport(0, 0, size, size)
    GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
  }

  fun unbind() {
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
  }

  fun release() {
    if (fboId != 0) {
      GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
      fboId = 0
    }
    if (depthTextureId != 0) {
      GLES30.glDeleteTextures(1, intArrayOf(depthTextureId), 0)
      depthTextureId = 0
    }
    size = 0
  }
}
