package com.penny.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.AccountEntity
import com.penny.app.data.local.entity.CategoryEntity
import com.penny.app.data.local.entity.DetectionEventEntity
import com.penny.app.data.local.entity.TransactionEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.AdaptiveTargetResult
import com.penny.app.domain.model.BudgetHealthState
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DashboardUiState(
    val todaySpentPaise: Long = 0L,
    val yesterdaySpentPaise: Long = 0L,
    val adaptiveTarget: AdaptiveTargetResult = AdaptiveTargetResult(
        eligibleMonthlyBudgetPaise = 0L,
        remainingBudgetStartOfDayPaise = 0L,
        remainingBudgetNowPaise = 0L,
        remainingDaysIncludingToday = 1,
        todayTargetPaise = 0L,
        tomorrowProjectedTargetPaise = 0L,
        usageRatio = 0.0,
        healthState = BudgetHealthState.SAFE_GREEN
    ),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val pendingDetectionsCount: Int = 0,
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val overlayEnabled: Boolean = false
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: PennyRepository
) : ViewModel() {

    private val today = LocalDate.now()

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeNetSpentForDate(today),
        repository.observeNetSpentForDate(today.minusDays(1)),
        repository.observeTodayAdaptiveTarget(today),
        repository.observeRecentTransactions(15),
        repository.observePendingDetections(),
        repository.observeAccounts(),
        repository.observeCategories(),
        repository.observeSettings()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        DashboardUiState(
            todaySpentPaise = values[0] as Long,
            yesterdaySpentPaise = values[1] as Long,
            adaptiveTarget = values[2] as AdaptiveTargetResult,
            recentTransactions = values[3] as List<TransactionEntity>,
            pendingDetectionsCount = (values[4] as List<DetectionEventEntity>).size,
            accounts = values[5] as List<AccountEntity>,
            categories = values[6] as List<CategoryEntity>,
            overlayEnabled = (values[7] as com.penny.app.data.local.entity.AppSettingsEntity).overlayEnabled
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun quickAddExpense(amountPaise: Long, merchant: String, categoryId: String, accountId: String) {
        if (amountPaise <= 0L) return
        viewModelScope.launch {
            repository.recordTransaction(
                TransactionDraft(
                    type = TransactionType.EXPENSE,
                    amountPaise = amountPaise,
                    timestampEpochMillis = System.currentTimeMillis(),
                    localDate = LocalDate.now(),
                    merchant = merchant.ifBlank { "Quick Expense" },
                    categoryId = categoryId,
                    sourceAccountId = accountId
                )
            )
        }
    }
}
