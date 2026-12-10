package com.rishabhgarg.livecount.feature.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import okio.IOException

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class Settings (
    private val dataStore: DataStore<Preferences>
){
  constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    private object Keys{
        val CONFIDENCE_THRESHOLD = floatPreferencesKey("confidence_threshold")
        val IOU_THRESHOLD = floatPreferencesKey("iou_threshold")
        val MAX_DETECTIONS = intPreferencesKey("max_detections")
        val USE_GPU = booleanPreferencesKey("use_gpu_acceleration")
        val SHOW_CONFIDENCE = booleanPreferencesKey("show_confidence_score")
        val SHOW_BOXES = booleanPreferencesKey("show_bounding_boxes")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_captures")
    }

    val settingsFlow : Flow<SettingsUiState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { prefs ->
            val defaults = SettingsUiState()
            SettingsUiState(
                confidenceThreshold = prefs[Keys.CONFIDENCE_THRESHOLD] ?: defaults.confidenceThreshold,
                iouThreshold = prefs[Keys.IOU_THRESHOLD] ?: defaults.iouThreshold,
                maxDetections = prefs[Keys.MAX_DETECTIONS] ?: defaults.maxDetections,
                useGpuAcceleration = prefs[Keys.USE_GPU] ?: defaults.useGpuAcceleration,
                showConfidenceScore = prefs[Keys.SHOW_CONFIDENCE] ?: defaults.showConfidenceScore,
                showBoundingBoxes = prefs[Keys.SHOW_BOXES] ?: defaults.showBoundingBoxes,
                autoSaveCaptures = prefs[Keys.AUTO_SAVE] ?: defaults.autoSaveCaptures,
            )
        }
    suspend fun updateConfidenceThreshold(value: Float){
        dataStore.edit { it[Keys.CONFIDENCE_THRESHOLD ] = value }
    }

    suspend fun updateIouThreshold(value: Float){
        dataStore.edit { it[Keys.IOU_THRESHOLD] = value }
    }
    suspend fun updateMaxDetections(value: Int) {
        dataStore.edit { it[Keys.MAX_DETECTIONS] = value }
    }

    suspend fun setGpuAcceleration(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_GPU] = enabled }
    }

    suspend fun setShowBoundingBoxes(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_BOXES] = show }
    }

    suspend fun setShowConfidenceScore(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_CONFIDENCE] = show }
    }

    suspend fun setAutoSaveCaptures(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }
}

