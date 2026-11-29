package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Holdable multi-touch driving pedal (Gas or Brake/Reverse) with continuous press state.
 */
@Composable
fun DrivePedal(
  label: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
  onPressedChanged: (Boolean) -> Unit,
) {
  var isPressed by remember { mutableStateOf(false) }

  Column(
    modifier =
      modifier
        .defaultMinSize(minWidth = 68.dp, minHeight = 82.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(
          if (isPressed) accentColor.copy(alpha = 0.88f)
          else Color(0xB80B1620)
        )
        .border(
          width = 1.5.dp,
          color = if (isPressed) Color.White.copy(alpha = 0.9f) else accentColor.copy(alpha = 0.65f),
          shape = RoundedCornerShape(16.dp),
        )
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointerId = down.id
            try {
              isPressed = true
              onPressedChanged(true)
              down.consume()

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) {
                  change.consume()
                  break
                }
                change.consume()
              }
            } finally {
              isPressed = false
              onPressedChanged(false)
            }
          }
        }
        .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (isPressed) Color(0xFF0B1620) else accentColor,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (isPressed) Color(0xFF0B1620) else Color.White,
    )
  }
}
