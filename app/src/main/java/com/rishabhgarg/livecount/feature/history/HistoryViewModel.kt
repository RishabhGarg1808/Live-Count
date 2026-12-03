package com.rishabhgarg.livecount.feature.history

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class HistoryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    fun addRecord(record: HistoryRecord) {
        val sanitizedRecord = record.copy(
            totalCount = record.totalCount.coerceAtLeast(0),
            averageConfidence = record.averageConfidence.coerceIn(0f, 1f)
        )
        _uiState.update { state ->
            state.copy(
                records = listOf(sanitizedRecord) + state.records.filterNot { it.id == sanitizedRecord.id },
                statusMessage = null
            )
        }
    }

    fun addDetectionRecord(
        timestampLabel: String,
        classCounts: Map<String, Int>,
        averageConfidence: Float,
        id: String = UUID.randomUUID().toString()
    ) {
        val sanitizedCounts = classCounts.filterValues { it > 0 }
        addRecord(
            HistoryRecord(
                id = id,
                timestampLabel = timestampLabel,
                totalCount = sanitizedCounts.values.sum(),
                classCounts = sanitizedCounts,
                averageConfidence = averageConfidence
            )
        )
    }

    fun setRecords(records: List<HistoryRecord>) {
        _uiState.update {
            it.copy(
                records = records.map { record ->
                    record.copy(
                        totalCount = record.totalCount.coerceAtLeast(0),
                        averageConfidence = record.averageConfidence.coerceIn(0f, 1f)
                    )
                },
                isLoading = false
            )
        }
    }

    fun deleteRecord(recordId: String) {
        _uiState.update { state ->
            val updatedRecords = state.records.filterNot { it.id == recordId }
            val wasDeleted = updatedRecords.size != state.records.size
            state.copy(
                records = updatedRecords,
                statusMessage = if (wasDeleted) "Record deleted" else state.statusMessage
            )
        }
    }

    fun clearHistory() {
        _uiState.update { state ->
            if (state.records.isEmpty()) {
                state
            } else {
                state.copy(
                    records = emptyList(),
                    statusMessage = "History cleared"
                )
            }
        }
    }

    fun setLoading(isLoading: Boolean) {
        _uiState.update {
            it.copy(isLoading = isLoading)
        }
    }

    fun clearStatusMessage() {
        _uiState.update {
            it.copy(statusMessage = null)
        }
    }
}
