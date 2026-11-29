package com.example.game.engine

import com.example.R
import com.example.game.graphics.GraphicsQuality
import com.example.game.world.WorldRect

data class GameTelemetry(
  val fps: Int = 60,
  val speedKmh: Int = 0,
  val isInVehicle: Boolean = false,
  val nearVehicle: Boolean = true,
  val distanceToVehicleMeters: Float = 8f,
  val headlightsOn: Boolean = true,
  val zoneNameResId: Int = R.string.zone_corniche,
  val playerX: Float = 5.8f,
  val playerZ: Float = 6.5f,
  val playerYawDeg: Float = 25f,
  val vehicleX: Float = 11.5f,
  val vehicleZ: Float = 13.0f,
  val vehicleYawDeg: Float = 180f,
  val cameraYawDeg: Float = 205f,
  val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
  val shadowsActive: Boolean = true,
  val shadowsSupported: Boolean = true,
  val gpuRenderer: String = "OpenGL ES 3.0",
)

data class MinimapWorldLayout(
  val buildings: List<WorldRect> = emptyList(),
  val roads: List<WorldRect> = emptyList(),
  val shorelineX: Float = 44f,
)
