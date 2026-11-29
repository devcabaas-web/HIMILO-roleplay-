package com.example

import com.example.game.camera.ThirdPersonCamera
import com.example.game.data.AdminSetupGuard
import com.example.game.graphics.GraphicsConfig
import com.example.game.graphics.GraphicsQuality
import com.example.game.input.GameInputState
import com.example.game.math.ColliderAabb
import com.example.game.math.MathUtils
import com.example.game.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HimiloSimulationTest {

  @Test
  fun `empty admin setup key generates valid String and keeps first-admin setup disabled`() {
    val key: String = BuildConfig.HIMILO_ADMIN_SETUP_KEY
    assertNotNull(key)
    assertFalse(AdminSetupGuard.isFirstAdminSetupEnabled(""))
    assertFalse(AdminSetupGuard.isFirstAdminSetupEnabled("   "))
    assertFalse(AdminSetupGuard.verifyAdminSetupKey("", ""))
    assertFalse(AdminSetupGuard.verifyAdminSetupKey("anything", ""))
    if (key.isBlank()) {
      assertFalse(AdminSetupGuard.isFirstAdminSetupEnabled())
    }
  }

  @Test
  fun `circle vs AABB pushes entity cleanly outside building wall`() {
    val building =
      listOf(ColliderAabb(minX = -10f, maxX = 10f, minY = 0f, maxY = 12f, minZ = -10f, maxZ = 10f))
    val pos = Vec3(9.8f, 0f, 0f)
    val collided =
      MathUtils.resolveCircleVsAabbs(
        pos = pos,
        radius = 0.5f,
        entityBottomY = 0f,
        entityTopY = 1.8f,
        colliders = building,
      )
    assertTrue(collided)
    assertEquals(10.5f, pos.x, 0.01f)
  }

  @Test
  fun `camera raycast stops before intersecting building wall`() {
    val wall = ColliderAabb(minX = 4f, maxX = 8f, minY = 0f, maxY = 10f, minZ = -4f, maxZ = 4f)
    val t = MathUtils.intersectSegmentAabb(0f, 2f, 0f, 10f, 0f, 0f, wall)
    assertEquals(0.4f, t, 0.01f)
  }

  @Test
  fun `third person camera supports full 360 wraparound and pitch clamping`() {
    val cam = ThirdPersonCamera()
    val input = GameInputState()

    // Rotate 400 degrees worth of drag -> should wrap smoothly inside [0, 360)
    input.addCameraDrag(-1600f, 999f)
    val (dy, dp) = input.consumeCameraDrag()
    cam.yawDeg = (cam.yawDeg - dy * 0.24f) % 360f
    if (cam.yawDeg < 0f) cam.yawDeg += 360f
    cam.pitchDeg = MathUtils.clamp(cam.pitchDeg + dp * 0.18f, -6f, 64f)

    assertTrue(cam.yawDeg in 0f..360f)
    assertEquals(64f, cam.pitchDeg, 0.01f)

    cam.resetBehind(180f)
    assertEquals(0f, cam.yawDeg, 0.01f)
    assertEquals(17f, cam.pitchDeg, 0.01f)
  }

  @Test
  fun `graphics quality presets scale shadows and draw distance`() {
    val low = GraphicsConfig.forQuality(GraphicsQuality.LOW)
    val med = GraphicsConfig.forQuality(GraphicsQuality.MEDIUM)
    val high = GraphicsConfig.forQuality(GraphicsQuality.HIGH)

    assertFalse(low.shadowsEnabled)
    assertTrue(med.shadowsEnabled)
    assertEquals(1024, med.shadowMapSize)
    assertEquals(1, med.shadowPcfSamples)
    assertTrue(high.shadowsEnabled)
    assertEquals(2048, high.shadowMapSize)
    assertEquals(9, high.shadowPcfSamples)
    assertTrue(high.drawDistance > med.drawDistance && med.drawDistance > low.drawDistance)
  }

  @Test
  fun `input state consumes camera drag and toggles atomically`() {
    val input = GameInputState()
    input.addCameraDrag(12f, -4f)
    input.addCameraDrag(3f, 1f)
    val (yaw, pitch) = input.consumeCameraDrag()
    assertEquals(15f, yaw, 0.001f)
    assertEquals(-3f, pitch, 0.001f)
    val (yaw2, pitch2) = input.consumeCameraDrag()
    assertEquals(0f, yaw2, 0.001f)
    assertEquals(0f, pitch2, 0.001f)

    input.requestVehicleToggle()
    assertTrue(input.consumeVehicleToggle())
    assertFalse(input.consumeVehicleToggle())

    input.requestHeadlightToggle()
    assertTrue(input.consumeHeadlightToggle())
    assertFalse(input.consumeHeadlightToggle())

    input.requestCameraReset()
    assertTrue(input.consumeCameraReset())
    assertFalse(input.consumeCameraReset())
  }
}
