package com.penny.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.repository.PennyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class AnalyticsPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

data class CategoryBreakdownRow(
    val categoryName: String,
    val totalPaise: Long,
    val shareFraction: Float
)

data class DaySpendSummary(
    val dateIso: String,
    val totalPaise: Long
)

data class AnalyticsUiState(
    val period: AnalyticsPeriod = AnalyticsPeriod.MONTHLY,
    val totalSpentPaise: Long = 0L,
    val previousPeriodSpentPaise: Long = 0L,
    val averageDailyPaise: Long = 0L,
    val highestDay: DaySpendSummary? = null,
    val lowestDay: DaySpendSummary? = null,
    val categoryBreakdown: List<CategoryBreakdownRow> = emptyList(),
    val calendarDailyTotals: Map<String, Long> = emptyMap()
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: PennyRepository
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(AnalyticsPeriod.MONTHLY)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AnalyticsUiState> = selectedPeriod.flatMapLatest { period ->
        val today = LocalDate.now()
        val (start, end, prevStart, prevEnd) = dateBoundsFor(period, today)
        combine(
            repository.observeTransactionsInRange(start, end),
            repository.observeTransactionsInRange(prevStart, prevEnd),
            repository.observeCategories()
        ) { currentTxs, prevTxs, categories ->
            val catMap = categories.associateBy { it.id }
            val totalSpent = currentTxs.sumOf { it.netExpenseImpactPaise }
            val prevSpent = prevTxs.sumOf { it.netExpenseImpactPaise }
            val days = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
            val avgDaily = totalSpent / days

            val byDay = currentTxs
                .groupBy { it.localDateIso }
                .mapValues { (_, list) -> list.sumOf { it.netExpenseImpactPaise } }
                .filterValues { it > 0L }

            val highest = byDay.maxByOrNull { it.value }?.let { DaySpendSummary(it.key, it.value) }
            val lowest = byDay.minByOrNull { it.value }?.let { DaySpendSummary(it.key, it.value) }

            val byCategory = currentTxs
                .filter { it.netExpenseImpactPaise != 0L }
                .groupBy { it.categoryId ?: "cat_other" }
                .mapValues { (_, list) -> list.sumOf { it.netExpenseImpactPaise } }
                .filterValues { it > 0L }
                .entries
                .sortedByDescending { it.value }
                .map { (catId, sum) ->
                    val share = if (totalSpent > 0L) (sum.toFloat() / totalSpent.toFloat()).coerceIn(0f, 1f) else 0f
                    CategoryBreakdownRow(catMap[catId]?.name ?: "Other", sum, share)
                }

            AnalyticsUiState(
                period = period,
                totalSpentPaise = totalSpent,
                previousPeriodSpentPaise = prevSpent,
                averageDailyPaise = avgDaily,
                highestDay = highest,
                lowestDay = lowest,
                categoryBreakdown = byCategory,
                calendarDailyTotals = byDay
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    fun selectPeriod(period: AnalyticsPeriod) {
        selectedPeriod.value = period
    }

    private fun dateBoundsFor(period: AnalyticsPeriod, today: LocalDate): List<LocalDate> = when (period) {
        AnalyticsPeriod.DAILY -> listOf(today, today, today.minusDays(1), today.minusDays(1))
        AnalyticsPeriod.WEEKLY -> listOf(today.minusDays(6), today, today.minusDays(13), today.minusDays(7))
        AnalyticsPeriod.MONTHLY -> {
            val ym = YearMonth.from(today)
            val prevYm = ym.minusMonths(1)
            listOf(ym.atDay(1), ym.atEndOfMonth(), prevYm.atDay(1), prevYm.atEndOfMonth())
        }
        AnalyticsPeriod.YEARLY -> {
            val start = LocalDate.of(today.year, 1, 1)
            val end = LocalDate.of(today.year, 12, 31)
            listOf(start, end, start.minusYears(1), end.minusYears(1))
        }
    }
}
