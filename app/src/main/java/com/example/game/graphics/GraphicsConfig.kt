package com.example.game.graphics

enum class GraphicsQuality(val displayName: String) {
  LOW("Low"),
  MEDIUM("Medium"),
  HIGH("High"),
}

data class GraphicsConfig(
  val quality: GraphicsQuality,
  val shadowsEnabled: Boolean,
  val shadowMapSize: Int,
  val shadowPcfSamples: Int, // 0 = off, 1 = single tap, 9 = 3x3 PCF
  val drawDistance: Float,
  val fogStart: Float,
  val specularEnabled: Boolean,
  val waterWavesEnabled: Boolean,
  val highDetailProps: Boolean,
  val headlightSpotEnabled: Boolean,
) {
  companion object {
    fun forQuality(quality: GraphicsQuality): GraphicsConfig =
      when (quality) {
        GraphicsQuality.LOW ->
          GraphicsConfig(
            quality = GraphicsQuality.LOW,
            shadowsEnabled = false,
            shadowMapSize = 0,
            shadowPcfSamples = 0,
            drawDistance = 175f,
            fogStart = 85f,
            specularEnabled = false,
            waterWavesEnabled = false,
            highDetailProps = false,
            headlightSpotEnabled = false,
          )
        GraphicsQuality.MEDIUM ->
          GraphicsConfig(
            quality = GraphicsQuality.MEDIUM,
            shadowsEnabled = true,
            shadowMapSize = 1024,
            shadowPcfSamples = 1,
            drawDistance = 245f,
            fogStart = 125f,
            specularEnabled = true,
            waterWavesEnabled = true,
            highDetailProps = true,
            headlightSpotEnabled = true,
          )
        GraphicsQuality.HIGH ->
          GraphicsConfig(
            quality = GraphicsQuality.HIGH,
            shadowsEnabled = true,
            shadowMapSize = 2048,
            shadowPcfSamples = 9,
            drawDistance = 340f,
            fogStart = 170f,
            specularEnabled = true,
            waterWavesEnabled = true,
            highDetailProps = true,
            headlightSpotEnabled = true,
          )
      }
  }
}
