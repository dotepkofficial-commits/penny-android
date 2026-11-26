package com.penny.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.DetectionEventEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.parser.TransactionParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DetectionReviewViewModel @Inject constructor(
    private val repository: PennyRepository,
    private val parser: TransactionParser
) : ViewModel() {

    val pendingEvents: StateFlow<List<DetectionEventEntity>> = repository.observePendingDetections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun approve(eventId: String) {
        viewModelScope.launch { repository.approveDetectionEvent(eventId) }
    }

    fun ignore(eventId: String) {
        viewModelScope.launch { repository.ignoreDetectionEvent(eventId) }
    }

    /** Policy-compliant manual paste fallback for bank SMS or payment alerts. */
    fun parsePastedAlert(rawAlert: String) {
        val candidate = parser.parse(
            title = "Pasted Alert",
            body = rawAlert,
            sourcePackage = "manual.paste",
            timestampEpochMillis = System.currentTimeMillis(),
            source = DetectionSource.PASTED_TEXT
        ) ?: return
        viewModelScope.launch { repository.ingestDetectedCandidate(candidate) }
    }
}
