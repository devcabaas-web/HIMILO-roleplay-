package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.engine.GameTelemetry
import com.example.game.engine.MinimapWorldLayout
import com.example.game.math.MathUtils

/**
 * Live North-up tactical radar showing the Mogadishu district roads, buildings, Lido Beach,
 * Indian Ocean coastline, SUV marker, and player heading.
 */
@Composable
fun MinimapRadar(
  telemetry: GameTelemetry,
  layout: MinimapWorldLayout,
  modifier: Modifier = Modifier,
  size: Dp = 92.dp,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val tealColor = MaterialTheme.colorScheme.secondary

  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(Color(0xC00B1620))
        .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val radius = this.size.minDimension * 0.5f
      val center = Offset(this.size.width / 2f, this.size.height / 2f)
      val scale = radius / 82f // ~82m radar radius

      val clipCircle =
        Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, this@Canvas.size.width, this@Canvas.size.height)) }

      clipPath(clipCircle) {
        val px = telemetry.playerX
        val pz = telemetry.playerZ

        fun toScreen(wx: Float, wz: Float): Offset =
          Offset(center.x + (wx - px) * scale, center.y + (wz - pz) * scale)

        // Lido Beach sand band (x in 24..44)
        val beachLeft = toScreen(24f, pz - 150f).x
        val shoreX = toScreen(layout.shorelineX, pz - 150f).x
        drawRect(
          color = Color(0xFFD6BA8A).copy(alpha = 0.42f),
          topLeft = Offset(beachLeft, 0f),
          size = Size((shoreX - beachLeft).coerceAtLeast(0f), this.size.height),
        )

        // Indian Ocean (x > 44)
        drawRect(
          color = Color(0xFF176B87).copy(alpha = 0.72f),
          topLeft = Offset(shoreX, 0f),
          size = Size((this.size.width - shoreX).coerceAtLeast(0f), this.size.height),
        )

        // Paved Roads
        for (r in layout.roads) {
          val tl = toScreen(r.minX, r.minZ)
          val br = toScreen(r.maxX, r.maxZ)
          drawRect(
            color = Color(0xFF4B5563).copy(alpha = 0.85f),
            topLeft = tl,
            size = Size(br.x - tl.x, br.y - tl.y),
          )
        }

        // Mogadishu Buildings
        for (b in layout.buildings) {
          val tl = toScreen(b.minX, b.minZ)
          val br = toScreen(b.maxX, b.maxZ)
          drawRect(
            color = Color(0xFFD6C7B2).copy(alpha = 0.78f),
            topLeft = tl,
            size = Size(br.x - tl.x, br.y - tl.y),
          )
        }

        // SUV Marker
        if (!telemetry.isInVehicle) {
          val vPos = toScreen(telemetry.vehicleX, telemetry.vehicleZ)
          drawCircle(
            color = tealColor,
            radius = 4.5.dp.toPx(),
            center = vPos,
          )
          drawCircle(
            color = Color.White,
            radius = 4.5.dp.toPx(),
            center = vPos,
            style = Stroke(width = 1.dp.toPx()),
          )
        }

        // Player directional triangle at center
        val yaw = telemetry.playerYawDeg
        val fx = MathUtils.sinDeg(yaw)
        val fz = MathUtils.cosDeg(yaw)
        val rx = MathUtils.cosDeg(yaw)
        val rz = -MathUtils.sinDeg(yaw)
        val tip = Offset(center.x + fx * 6.5.dp.toPx(), center.y + fz * 6.5.dp.toPx())
        val left = Offset(center.x - fx * 4.dp.toPx() - rx * 4.dp.toPx(), center.y - fz * 4.dp.toPx() - rz * 4.dp.toPx())
        val right = Offset(center.x - fx * 4.dp.toPx() + rx * 4.dp.toPx(), center.y - fz * 4.dp.toPx() + rz * 4.dp.toPx())
        val arrow =
          Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(left.x, left.y)
            lineTo(right.x, right.y)
            close()
          }
        drawPath(arrow, color = primaryColor)
      }
    }
  }
}
