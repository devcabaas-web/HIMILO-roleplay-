package com.example.game.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.graphics.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.graphicsDataStore by preferencesDataStore(name = "himilo_graphics_prefs")

class GraphicsPreferencesRepository(private val context: Context) {
  private val qualityKey = stringPreferencesKey("graphics_quality")

  val graphicsQuality: Flow<GraphicsQuality> =
    context.graphicsDataStore.data.map { prefs ->
      val saved = prefs[qualityKey]
      GraphicsQuality.entries.firstOrNull { it.name == saved } ?: GraphicsQuality.MEDIUM
    }

  suspend fun setGraphicsQuality(quality: GraphicsQuality) {
    context.graphicsDataStore.edit { prefs -> prefs[qualityKey] = quality.name }
  }
}
