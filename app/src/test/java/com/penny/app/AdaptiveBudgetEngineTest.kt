package com.penny.app

import com.google.common.truth.Truth.assertThat
import com.penny.app.domain.budget.AdaptiveBudgetEngine
import com.penny.app.domain.model.AdaptiveTargetInput
import com.penny.app.domain.model.BudgetHealthState
import org.junit.Test
import java.time.LocalDate

class AdaptiveBudgetEngineTest {

    private val engine = AdaptiveBudgetEngine()

    @Test
    fun `calculates remaining eligible budget divided by remaining days`() {
        val res = engine.calculate(
            AdaptiveTargetInput(
                monthlyBudgetPaise = 3_000_000L, // ₹30,000
                plannedBillsPaise = 1_000_000L,  // ₹10,000 planned bills -> ₹20,000 eligible
                budgetOverridePaise = null,
                spentBeforeTodayPaise = 1_000_000L, // ₹10,000 spent -> ₹10,000 left
                spentTodayPaise = 50_000L,          // ₹500 spent today
                today = LocalDate.of(2026, 11, 21),
                monthEnd = LocalDate.of(2026, 11, 30) // 10 days remaining incl today
            )
        )
        assertThat(res.eligibleMonthlyBudgetPaise).isEqualTo(2_000_000L)
        assertThat(res.todayTargetPaise).isEqualTo(100_000L) // ₹1,000/day
        assertThat(res.tomorrowProjectedTargetPaise).isEqualTo(950_000L / 9L)
        assertThat(res.healthState).isEqualTo(BudgetHealthState.SAFE_GREEN)
    }

    @Test
    fun `color thresholds strictly follow green under 75, amber 75 to 100, red over 100`() {
        assertThat(engine.evaluateHealth(74_999L, 100_000L).second).isEqualTo(BudgetHealthState.SAFE_GREEN)
        assertThat(engine.evaluateHealth(75_000L, 100_000L).second).isEqualTo(BudgetHealthState.WARNING_AMBER)
        assertThat(engine.evaluateHealth(100_000L, 100_000L).second).isEqualTo(BudgetHealthState.WARNING_AMBER)
        assertThat(engine.evaluateHealth(100_001L, 100_000L).second).isEqualTo(BudgetHealthState.OVERSPENT_RED)
    }

    @Test
    fun `month boundary projects next month day 1 target`() {
        val res = engine.calculate(
            AdaptiveTargetInput(
                monthlyBudgetPaise = 3_100_000L,
                plannedBillsPaise = 0L,
                budgetOverridePaise = null,
                spentBeforeTodayPaise = 2_900_000L,
                spentTodayPaise = 100_000L,
                today = LocalDate.of(2026, 11, 30), // last day of Nov; Dec has 31 days
                monthEnd = LocalDate.of(2026, 11, 30)
            )
        )
        assertThat(res.remainingDaysIncludingToday).isEqualTo(1)
        assertThat(res.todayTargetPaise).isEqualTo(200_000L)
        assertThat(res.tomorrowProjectedTargetPaise).isEqualTo(3_100_000L / 31L)
    }

    @Test
    fun `zero and negative remaining budget clamp targets to zero and mark overspent`() {
        val res = engine.calculate(
            AdaptiveTargetInput(
                monthlyBudgetPaise = 1_000_000L,
                plannedBillsPaise = 200_000L,
                budgetOverridePaise = null,
                spentBeforeTodayPaise = 900_000L, // already ₹1,000 over eligible budget
                spentTodayPaise = 10_000L,
                today = LocalDate.of(2026, 11, 25),
                monthEnd = LocalDate.of(2026, 11, 30)
            )
        )
        assertThat(res.todayTargetPaise).isEqualTo(0L)
        assertThat(res.tomorrowProjectedTargetPaise).isEqualTo(0L)
        assertThat(res.remainingBudgetNowPaise).isEqualTo(-110_000L)
        assertThat(res.healthState).isEqualTo(BudgetHealthState.OVERSPENT_RED)
    }

    @Test
    fun `budget override takes precedence over base monthly budget`() {
        val res = engine.calculate(
            AdaptiveTargetInput(
                monthlyBudgetPaise = 2_000_000L,
                plannedBillsPaise = 0L,
                budgetOverridePaise = 3_000_000L,
                spentBeforeTodayPaise = 0L,
                spentTodayPaise = 0L,
                today = LocalDate.of(2026, 11, 1),
                monthEnd = LocalDate.of(2026, 11, 30)
            )
        )
        assertThat(res.todayTargetPaise).isEqualTo(100_000L)
    }
}
