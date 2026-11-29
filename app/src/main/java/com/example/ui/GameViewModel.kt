package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.data.GraphicsPreferencesRepository
import com.example.game.engine.GameTelemetry
import com.example.game.engine.MinimapWorldLayout
import com.example.game.graphics.GraphicsQuality
import com.example.game.input.GameInputState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameUiState(
  val telemetry: GameTelemetry = GameTelemetry(),
  val minimapLayout: MinimapWorldLayout = MinimapWorldLayout(),
  val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
  val isSprintLocked: Boolean = false,
  val isSettingsOpen: Boolean = false,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = GraphicsPreferencesRepository(application)
  val inputState = GameInputState()

  private val _uiState = MutableStateFlow(GameUiState())
  val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      prefsRepo.graphicsQuality.collect { savedQuality ->
        _uiState.update { it.copy(graphicsQuality = savedQuality) }
      }
    }
  }

  fun onTelemetryUpdate(telemetry: GameTelemetry) {
    _uiState.update { it.copy(telemetry = telemetry) }
  }

  fun onWorldLayoutReady(layout: MinimapWorldLayout) {
    _uiState.update { it.copy(minimapLayout = layout) }
  }

  fun setGraphicsQuality(quality: GraphicsQuality) {
    _uiState.update { it.copy(graphicsQuality = quality) }
    viewModelScope.launch { prefsRepo.setGraphicsQuality(quality) }
  }

  fun toggleSprintLock() {
    val next = !_uiState.value.isSprintLocked
    inputState.isSprinting = next
    _uiState.update { it.copy(isSprintLocked = next) }
  }

  fun setSettingsOpen(open: Boolean) {
    _uiState.update { it.copy(isSettingsOpen = open) }
  }

  fun toggleVehicle() {
    inputState.requestVehicleToggle()
  }

  fun toggleHeadlights() {
    inputState.requestHeadlightToggle()
  }

  fun resetCamera() {
    inputState.requestCameraReset()
  }
}
