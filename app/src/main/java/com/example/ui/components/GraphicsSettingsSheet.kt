package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.engine.GameTelemetry
import com.example.game.graphics.GraphicsConfig
import com.example.game.graphics.GraphicsQuality

@Composable
fun GraphicsSettingsSheet(
  currentQuality: GraphicsQuality,
  telemetry: GameTelemetry,
  onSelectQuality: (GraphicsQuality) -> Unit,
  onDismiss: () -> Unit,
) {
  val config = GraphicsConfig.forQuality(currentQuality)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .widthIn(max = 460.dp)
          .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp)),
      shape = RoundedCornerShape(22.dp),
      color = Color(0xF00E1B26),
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "HIMILO ROLEPLAY",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.graphics_title),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GraphicsQuality.entries.forEach { quality ->
            val selected = quality == currentQuality
            val label =
              when (quality) {
                GraphicsQuality.LOW -> stringResource(R.string.graphics_low)
                GraphicsQuality.MEDIUM -> stringResource(R.string.graphics_medium)
                GraphicsQuality.HIGH -> stringResource(R.string.graphics_high)
              }
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color(0xFF1A2D3D)
                  )
                  .clickable { onSelectQuality(quality) }
                  .testTag("graphics_${quality.name.lowercase()}_button")
                  .padding(vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) Color(0xFF0B1620) else Color.White,
              )
            }
          }
        }

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0x80081119))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val shadowText =
            when {
              !config.shadowsEnabled -> "Disabled (Max Performance)"
              !telemetry.shadowsSupported -> "Unavailable on GPU"
              config.shadowPcfSamples >= 9 -> "2048px 3x3 PCF Soft"
              else -> "1024px Directional"
            }
          SpecRow("Shadows", shadowText)
          SpecRow("Draw Distance", "${config.drawDistance.toInt()} m")
          SpecRow("Specular & Water", if (config.specularEnabled) "Enabled" else "Simplified")
          SpecRow("GPU Renderer", telemetry.gpuRenderer.take(28))
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

        Text(
          text = stringResource(R.string.controls_guide_title),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
        )
        Text(
          text =
            "• Left Stick: Move (outer ring sprints) / Steer SUV\n" +
              "• Drag Screen: 360° camera rotation\n" +
              "• Approach the white SUV on Lido Corniche and tap Enter SUV to drive.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
          onClick = onDismiss,
          modifier = Modifier.fillMaxWidth().testTag("close_settings_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = Color(0xFF0B1620),
            ),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(text = stringResource(R.string.close), style = MaterialTheme.typography.titleMedium)
        }
      }
    }
  }
}

@Composable
private fun SpecRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFAAB8C5))
    Text(text = value, style = MaterialTheme.typography.labelSmall, color = Color.White)
  }
}
