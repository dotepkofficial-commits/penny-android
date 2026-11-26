package com.penny.app.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.BudgetEntity
import com.penny.app.data.local.entity.RecurringExpenseEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.AdaptiveTargetResult
import com.penny.app.domain.model.BudgetHealthState
import com.penny.app.domain.util.MoneyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

data class BudgetUiState(
    val yearMonth: String = YearMonth.now().toString(),
    val budget: BudgetEntity? = null,
    val adaptiveTarget: AdaptiveTargetResult = AdaptiveTargetResult(0, 0, 0, 1, 0, 0, 0.0, BudgetHealthState.SAFE_GREEN),
    val recurringBills: List<RecurringExpenseEntity> = emptyList()
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val repository: PennyRepository
) : ViewModel() {

    private val currentYm = YearMonth.now()

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.observeBudget(currentYm),
        repository.observeTodayAdaptiveTarget(LocalDate.now()),
        repository.observeRecurringExpenses()
    ) { budget, target, bills ->
        BudgetUiState(currentYm.toString(), budget, target, bills)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetUiState())

    fun saveMonthlyBudget(monthlyRupees: String, plannedBillsRupees: String, overrideRupees: String) {
        val monthlyPaise = MoneyUtils.parseRupeesToPaise(monthlyRupees) ?: return
        val plannedPaise = MoneyUtils.parseRupeesToPaise(plannedBillsRupees) ?: 0L
        val overridePaise = if (overrideRupees.isBlank()) null else MoneyUtils.parseRupeesToPaise(overrideRupees)
        viewModelScope.launch {
            repository.saveBudget(
                BudgetEntity(
                    yearMonth = currentYm.toString(),
                    monthlyBudgetPaise = monthlyPaise,
                    plannedBillsPaise = plannedPaise,
                    overrideBudgetPaise = overridePaise
                )
            )
        }
    }

    fun addRecurringBill(title: String, amountRupees: String, dueDay: Int) {
        val amountPaise = MoneyUtils.parseRupeesToPaise(amountRupees) ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveRecurringExpense(
                RecurringExpenseEntity(
                    id = UUID.randomUUID().toString(),
                    title = title.trim(),
                    amountPaise = amountPaise,
                    categoryId = "cat_bills",
                    accountId = "acc_bank_primary",
                    dueDayOfMonth = dueDay.coerceIn(1, 28)
                )
            )
        }
    }
}
