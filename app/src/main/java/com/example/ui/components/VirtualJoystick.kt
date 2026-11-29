package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Multi-touch friendly analog thumbstick for third-person walking/running or vehicle steering.
 */
@Composable
fun VirtualJoystick(
  modifier: Modifier = Modifier,
  size: Dp = 136.dp,
  isDrivingMode: Boolean = false,
  onVectorChanged: (x: Float, y: Float) -> Unit,
) {
  val density = LocalDensity.current
  val maxRadiusPx = with(density) { (size.toPx() * 0.36f) }
  var knobOffset by remember { mutableStateOf(Offset.Zero) }
  var isActive by remember { mutableStateOf(false) }

  val primaryColor = MaterialTheme.colorScheme.primary
  val tealColor = MaterialTheme.colorScheme.secondary

  Box(
    modifier =
      modifier
        .size(size)
        .testTag("virtual_joystick")
        .pointerInput(isDrivingMode) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointerId = down.id
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            isActive = true

            fun updateFromPosition(pos: Offset) {
              val dx = pos.x - center.x
              val dy = pos.y - center.y
              val dist = sqrt(dx * dx + dy * dy)
              val clampedDist = min(dist, maxRadiusPx)
              val scale = if (dist > 1e-4f) clampedDist / dist else 0f
              val clampedOffset = Offset(dx * scale, dy * scale)
              knobOffset = clampedOffset
              val normX = (clampedOffset.x / maxRadiusPx).coerceIn(-1f, 1f)
              val normY = (-clampedOffset.y / maxRadiusPx).coerceIn(-1f, 1f)
              onVectorChanged(normX, if (isDrivingMode) 0f else normY)
            }

            try {
              updateFromPosition(down.position)
              down.consume()

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) {
                  change.consume()
                  break
                }
                updateFromPosition(change.position)
                change.consume()
              }
            } finally {
              knobOffset = Offset.Zero
              isActive = false
              onVectorChanged(0f, 0f)
            }
          }
        }
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      val center = Offset(this.size.width / 2f, this.size.height / 2f)
      val outerR = this.size.minDimension * 0.46f

      // Translucent base plate
      drawCircle(
        color = Color(0x700B1620),
        radius = outerR,
        center = center,
      )
      drawCircle(
        color = if (isActive) primaryColor.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.25f),
        radius = outerR,
        center = center,
        style = Stroke(width = 2.dp.toPx()),
      )

      if (!isDrivingMode) {
        // Inner walk/run threshold ring
        drawCircle(
          color = Color.White.copy(alpha = 0.14f),
          radius = outerR * 0.64f,
          center = center,
          style = Stroke(width = 1.dp.toPx()),
        )
      } else {
        // Left/Right steering axis ticks
        drawLine(
          color = tealColor.copy(alpha = 0.45f),
          start = Offset(center.x - outerR * 0.7f, center.y),
          end = Offset(center.x + outerR * 0.7f, center.y),
          strokeWidth = 2.dp.toPx(),
        )
      }

      // Movable thumb puck
      val knobPos = center + knobOffset
      val puckColor = if (isDrivingMode) tealColor else primaryColor
      drawCircle(
        color = puckColor.copy(alpha = if (isActive) 0.92f else 0.75f),
        radius = outerR * 0.36f,
        center = knobPos,
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = outerR * 0.36f,
        center = knobPos,
        style = Stroke(width = 1.8.dp.toPx()),
      )
    }
  }
}
