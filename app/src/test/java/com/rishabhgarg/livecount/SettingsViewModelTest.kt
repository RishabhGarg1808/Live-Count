package com.rishabhgarg.livecount

import com.rishabhgarg.livecount.feature.settings.SettingsUiState
import com.rishabhgarg.livecount.feature.settings.SettingsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun thresholdsAndMaxDetections_areClampedToSupportedRanges() {
        val viewModel = SettingsViewModel()

        viewModel.updateConfidenceThreshold(0.01f)
        assertEquals(0.1f, viewModel.uiState.value.confidenceThreshold, 0.0001f)

        viewModel.updateConfidenceThreshold(0.99f)
        assertEquals(0.95f, viewModel.uiState.value.confidenceThreshold, 0.0001f)

        viewModel.updateIouThreshold(0.0f)
        assertEquals(0.1f, viewModel.uiState.value.iouThreshold, 0.0001f)

        viewModel.updateIouThreshold(1.5f)
        assertEquals(0.95f, viewModel.uiState.value.iouThreshold, 0.0001f)

        viewModel.updateMaxDetections(1)
        assertEquals(5, viewModel.uiState.value.maxDetections)

        viewModel.updateMaxDetections(250)
        assertEquals(100, viewModel.uiState.value.maxDetections)
    }

    @Test
    fun togglesAndResetToDefaults_updateStateCorrectly() {
        val viewModel = SettingsViewModel()

        viewModel.updateConfidenceThreshold(0.75f)
        viewModel.updateIouThreshold(0.3f)
        viewModel.updateMaxDetections(42)
        viewModel.setGpuAccelerationEnabled(false)
        viewModel.setShowBoundingBoxes(false)
        viewModel.setShowConfidenceScore(false)
        viewModel.setAutoSaveCaptures(true)

        val modified = viewModel.uiState.value
        assertEquals(0.75f, modified.confidenceThreshold, 0.0001f)
        assertEquals(0.3f, modified.iouThreshold, 0.0001f)
        assertEquals(42, modified.maxDetections)
        assertFalse(modified.useGpuAcceleration)
        assertFalse(modified.showBoundingBoxes)
        assertFalse(modified.showConfidenceScore)
        assertTrue(modified.autoSaveCaptures)

        viewModel.resetToDefaults()
        assertEquals(SettingsUiState(), viewModel.uiState.value)
    }
}
