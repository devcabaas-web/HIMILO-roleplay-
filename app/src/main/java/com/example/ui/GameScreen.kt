package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.engine.HimiloGLSurfaceView
import com.example.game.engine.HimiloRenderer
import com.example.ui.components.DrivePedal
import com.example.ui.components.GraphicsSettingsSheet
import com.example.ui.components.MinimapRadar
import com.example.ui.components.VirtualJoystick
import kotlin.math.roundToInt

@Composable
fun GameScreen(viewModel: GameViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val renderer =
    remember(viewModel) {
      HimiloRenderer(
        input = viewModel.inputState,
        onTelemetry = viewModel::onTelemetryUpdate,
        onWorldLayoutReady = viewModel::onWorldLayoutReady,
      )
    }

  val glSurfaceView =
    remember(context, renderer) { HimiloGLSurfaceView(context, renderer) }

  LaunchedEffect(uiState.graphicsQuality) {
    renderer.setGraphicsQuality(uiState.graphicsQuality)
  }

  DisposableEffect(lifecycleOwner, glSurfaceView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
        Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      glSurfaceView.queueEvent { renderer.release() }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // 1. Real-time OpenGL ES 3.0 3D Viewport
    AndroidView(
      factory = { glSurfaceView },
      modifier = Modifier.fillMaxSize().testTag("gl_surface_view"),
    )

    // 2. Multi-touch 360-degree camera orbit layer (captures unconsumed touches outside HUD controls)
    Box(
      modifier =
        Modifier.fillMaxSize().pointerInput(Unit) {
          awaitPointerEventScope {
            var activeCameraPointerId: PointerId? = null
            var lastPos: Offset? = null
            while (true) {
              val event = awaitPointerEvent()
              if (activeCameraPointerId == null) {
                val candidate =
                  event.changes.firstOrNull {
                    it.pressed && !it.isConsumed && it.changedToDown()
                  }
                if (candidate != null) {
                  activeCameraPointerId = candidate.id
                  lastPos = candidate.position
                  candidate.consume()
                }
              } else {
                val change = event.changes.firstOrNull { it.id == activeCameraPointerId }
                if (change == null || !change.pressed) {
                  activeCameraPointerId = null
                  lastPos = null
                } else if (!change.isConsumed) {
                  val prev = lastPos ?: change.position
                  val delta = change.position - prev
                  lastPos = change.position
                  if (delta.x != 0f || delta.y != 0f) {
                    viewModel.inputState.addCameraDrag(delta.x, delta.y)
                  }
                  change.consume()
                }
              }
            }
          }
        }
    )

    // 3. Tactical Game HUD Overlay inside safe display insets
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      // Top-Left: Minimap Radar + District & Performance Pill
      Row(
        modifier = Modifier.align(Alignment.TopStart),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MinimapRadar(
          telemetry = uiState.telemetry,
          layout = uiState.minimapLayout,
          size = 86.dp,
        )

        Column(
          modifier =
            Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(Color(0xB80B1620))
              .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = stringResource(uiState.telemetry.zoneNameResId),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "${uiState.graphicsQuality.displayName.uppercase()} • ${uiState.telemetry.fps} FPS",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
            Text(
              text = if (uiState.telemetry.shadowsActive) "SHADOWS ON" else "SHADOWS OFF",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (uiState.telemetry.shadowsActive) MaterialTheme.colorScheme.secondary
                else Color(0xFFAAB8C5),
            )
          }
        }
      }

      // Top-Right: Camera Reset + Graphics Settings
      Row(
        modifier = Modifier.align(Alignment.TopEnd),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = viewModel::resetCamera,
          modifier =
            Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(CircleShape)
              .background(Color(0xB80B1620))
              .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
              .testTag("reset_camera_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = stringResource(R.string.action_reset_camera),
            tint = Color.White,
          )
        }

        Row(
          modifier =
            Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(Color(0xB80B1620))
              .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
              .clickable { viewModel.setSettingsOpen(true) }
              .testTag("settings_button")
              .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Settings,
            contentDescription = stringResource(R.string.action_settings),
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = uiState.graphicsQuality.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
          )
        }
      }

      // Bottom-Left: Virtual Analog Joystick (Walk/Run on foot, Steer in SUV)
      Column(
        modifier = Modifier.align(Alignment.BottomStart),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        VirtualJoystick(
          size = 136.dp,
          isDrivingMode = uiState.telemetry.isInVehicle,
          onVectorChanged = { x, y ->
            if (uiState.telemetry.isInVehicle) {
              viewModel.inputState.steer = x
              viewModel.inputState.moveX = 0f
              viewModel.inputState.moveY = 0f
            } else {
              viewModel.inputState.moveX = x
              viewModel.inputState.moveY = y
              viewModel.inputState.steer = 0f
            }
          },
        )
        Text(
          text = if (uiState.telemetry.isInVehicle) "STEER" else "WALK / RUN",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.78f),
        )
      }

      // Bottom-Right: Context-Sensitive Actions (Foot vs Vehicle)
      if (!uiState.telemetry.isInVehicle) {
        Column(
          modifier = Modifier.align(Alignment.BottomEnd),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Enter SUV button (highlighted when within range, shows distance when far)
          val canEnter = uiState.telemetry.nearVehicle
          Row(
            modifier =
              Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  if (canEnter) MaterialTheme.colorScheme.secondary
                  else Color(0xA80B1620)
                )
                .border(
                  1.5.dp,
                  if (canEnter) Color.White else Color.White.copy(alpha = 0.22f),
                  RoundedCornerShape(16.dp),
                )
                .clickable(enabled = canEnter) { viewModel.toggleVehicle() }
                .testTag("vehicle_toggle_button")
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.DirectionsCar,
              contentDescription = stringResource(R.string.action_enter_vehicle),
              tint = if (canEnter) Color(0xFF0B1620) else MaterialTheme.colorScheme.secondary,
            )
            Text(
              text =
                if (canEnter) stringResource(R.string.action_enter_vehicle)
                else "SUV ${uiState.telemetry.distanceToVehicleMeters.roundToInt()}m",
              style = MaterialTheme.typography.titleMedium,
              color = if (canEnter) Color(0xFF0B1620) else Color.White,
            )
          }

          // Sprint Toggle Button
          Row(
            modifier =
              Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  if (uiState.isSprintLocked) MaterialTheme.colorScheme.primary
                  else Color(0xB80B1620)
                )
                .border(
                  1.5.dp,
                  if (uiState.isSprintLocked) Color.White
                  else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                  RoundedCornerShape(16.dp),
                )
                .clickable { viewModel.toggleSprintLock() }
                .testTag("sprint_button")
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
              contentDescription = stringResource(R.string.action_sprint),
              tint =
                if (uiState.isSprintLocked) Color(0xFF0B1620)
                else MaterialTheme.colorScheme.primary,
            )
            Text(
              text = stringResource(R.string.action_sprint),
              style = MaterialTheme.typography.titleMedium,
              color = if (uiState.isSprintLocked) Color(0xFF0B1620) else Color.White,
            )
          }
        }
      } else {
        // Driving HUD cluster
        Column(
          modifier = Modifier.align(Alignment.BottomEnd),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Speedometer + Headlights + Exit SUV row
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Digital Speedometer
            Row(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(0xC80B1620))
                  .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.Bottom,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "${uiState.telemetry.speedKmh}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "KM/H",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFAAB8C5),
              )
            }

            IconButton(
              onClick = viewModel::toggleHeadlights,
              modifier =
                Modifier
                  .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                  .clip(CircleShape)
                  .background(
                    if (uiState.telemetry.headlightsOn) MaterialTheme.colorScheme.primary
                    else Color(0xB80B1620)
                  )
                  .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                  .testTag("headlights_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Highlight,
                contentDescription = stringResource(R.string.action_headlights),
                tint =
                  if (uiState.telemetry.headlightsOn) Color(0xFF0B1620) else Color.White,
              )
            }

            Row(
              modifier =
                Modifier
                  .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(0xC80B1620))
                  .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                  .clickable { viewModel.toggleVehicle() }
                  .testTag("vehicle_toggle_button")
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = stringResource(R.string.action_exit_vehicle),
                tint = MaterialTheme.colorScheme.tertiary,
              )
              Text(
                text = stringResource(R.string.action_exit_vehicle),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
              )
            }
          }

          // Brake/Reverse & Gas Pedals
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DrivePedal(
              label = "BRAKE",
              icon = Icons.Default.ArrowDownward,
              accentColor = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.testTag("brake_button"),
              onPressedChanged = { pressed ->
                viewModel.inputState.brakeReverse = if (pressed) 1f else 0f
              },
            )
            Spacer(modifier = Modifier.width(2.dp))
            DrivePedal(
              label = "GAS",
              icon = Icons.Default.ArrowUpward,
              accentColor = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.testTag("gas_button"),
              onPressedChanged = { pressed ->
                viewModel.inputState.throttle = if (pressed) 1f else 0f
              },
            )
          }
        }
      }
    }

    if (uiState.isSettingsOpen) {
      GraphicsSettingsSheet(
        currentQuality = uiState.graphicsQuality,
        telemetry = uiState.telemetry,
        onSelectQuality = viewModel::setGraphicsQuality,
        onDismiss = { viewModel.setSettingsOpen(false) },
      )
    }
  }
}
