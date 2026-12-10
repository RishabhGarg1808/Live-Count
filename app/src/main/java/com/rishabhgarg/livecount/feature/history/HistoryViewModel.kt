package com.rishabhgarg.livecount.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rishabhgarg.livecount.core.common.DetectionResults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class HistoryViewModel(
    private val historyStore: HistoryStore? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        historyStore?.let { store ->
            viewModelScope.launch {
                store.historyFlow.collect { entities ->
                    _uiState.update { state ->
                        state.copy(
                            records = entities.map { it.toHistoryRecord() },
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun saveCapture(
        results: DetectionResults,
        imagePath: String = "",
        date: Date = Date(),
    ) {
        val store = historyStore
        if (store != null) {
            viewModelScope.launch {
                store.insertDetection(
                    results = results,
                    imagePath = imagePath,
                    date = date,
                )
            }
        } else {
            addDetectionRecord(
                timestampLabel = formatTimestamp(date),
                classCounts = results.classCounts,
                averageConfidence = results.averageConfidence,
            )
        }
    }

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
        val store = historyStore
        if (store != null) {
            val id = recordId.toIntOrNull() ?: return
            viewModelScope.launch {
                val deletedRows = store.deleteHistoryById(id)
                if (deletedRows > 0) {
                    _uiState.update { it.copy(statusMessage = "Record deleted") }
                }
            }
            return
        }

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
        val store = historyStore
        if (store != null) {
            if (_uiState.value.records.isEmpty()) return
            viewModelScope.launch {
                store.clearHistory()
                _uiState.update { it.copy(statusMessage = "History cleared") }
            }
            return
        }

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

    private fun History.toHistoryRecord(): HistoryRecord {
        val detectionResult = result
        return HistoryRecord(
            id = id.toString(),
            timestampLabel = formatTimestamp(imageInfo.date),
            totalCount = detectionResult?.totalCount ?: count.toIntOrNull() ?: 0,
            classCounts = detectionResult?.classCounts ?: emptyMap(),
            averageConfidence = detectionResult?.averageConfidence ?: 0f,
        )
    }

    private fun formatTimestamp(date: Date): String {
        val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        return formatter.format(date)
    }
}
