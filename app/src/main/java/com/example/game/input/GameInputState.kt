package com.example.game.input

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Thread-safe bridge between Jetpack Compose touch HUD controls and the OpenGL render thread.
 */
class GameInputState {
  @Volatile var moveX: Float = 0f
  @Volatile var moveY: Float = 0f
  @Volatile var isSprinting: Boolean = false

  @Volatile var throttle: Float = 0f
  @Volatile var brakeReverse: Float = 0f
  @Volatile var steer: Float = 0f

  private val cameraLock = Any()
  private var pendingCameraYaw: Float = 0f
  private var pendingCameraPitch: Float = 0f

  private val pendingVehicleToggle = AtomicBoolean(false)
  private val pendingHeadlightToggle = AtomicBoolean(false)
  private val pendingCameraReset = AtomicBoolean(false)

  fun addCameraDrag(deltaYawDeg: Float, deltaPitchDeg: Float) {
    synchronized(cameraLock) {
      pendingCameraYaw += deltaYawDeg
      pendingCameraPitch += deltaPitchDeg
    }
  }

  fun consumeCameraDrag(): Pair<Float, Float> =
    synchronized(cameraLock) {
      val yaw = pendingCameraYaw
      val pitch = pendingCameraPitch
      pendingCameraYaw = 0f
      pendingCameraPitch = 0f
      yaw to pitch
    }

  fun requestVehicleToggle() {
    pendingVehicleToggle.set(true)
  }

  fun consumeVehicleToggle(): Boolean = pendingVehicleToggle.getAndSet(false)

  fun requestHeadlightToggle() {
    pendingHeadlightToggle.set(true)
  }

  fun consumeHeadlightToggle(): Boolean = pendingHeadlightToggle.getAndSet(false)

  fun requestCameraReset() {
    pendingCameraReset.set(true)
  }

  fun consumeCameraReset(): Boolean = pendingCameraReset.getAndSet(false)
}
