package com.example.game.engine

import android.content.Context
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay

class HimiloGLSurfaceView(
  context: Context,
  val renderer: HimiloRenderer,
) : GLSurfaceView(context) {
  init {
    setEGLContextClientVersion(3)
    setEGLConfigChooser(SafeEs3ConfigChooser())
    preserveEGLContextOnPause = true
    setRenderer(renderer)
    renderMode = RENDERMODE_CONTINUOUSLY
  }

  /**
   * Selects an OpenGL ES 3.0 compatible config with 24-bit depth when supported,
   * gracefully falling back to 16-bit depth or RGB565 on older/virtual GPUs.
   */
  private class SafeEs3ConfigChooser : EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
      val eglOpenglEs3Bit = 0x0040
      val candidates =
        listOf(
          intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 24,
            EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs3Bit,
            EGL10.EGL_NONE,
          ),
          intArrayOf(
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs3Bit,
            EGL10.EGL_NONE,
          ),
          intArrayOf(
            EGL10.EGL_RED_SIZE, 5,
            EGL10.EGL_GREEN_SIZE, 6,
            EGL10.EGL_BLUE_SIZE, 5,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_RENDERABLE_TYPE, eglOpenglEs3Bit,
            EGL10.EGL_NONE,
          ),
        )

      val numConfigs = IntArray(1)
      val configs = arrayOfNulls<EGLConfig>(1)
      for (attribs in candidates) {
        if (egl.eglChooseConfig(display, attribs, configs, 1, numConfigs) && numConfigs[0] > 0) {
          configs[0]?.let { return it }
        }
      }
      throw IllegalStateException("No OpenGL ES 3.0 EGLConfig available on this device.")
    }
  }
}
