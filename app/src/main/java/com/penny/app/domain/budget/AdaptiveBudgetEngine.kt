package com.penny.app.domain.budget

import com.penny.app.domain.model.AdaptiveTargetInput
import com.penny.app.domain.model.AdaptiveTargetResult
import com.penny.app.domain.model.BudgetHealthState
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adaptive Daily Target Engine.
 *
 * Formula:
 *   eligibleMonthlyBudget = (override ?: monthlyBudget) - plannedBills
 *   remainingBudgetStartOfDay = eligibleMonthlyBudget - spentBeforeToday
 *   todayTarget = floor(remainingBudgetStartOfDay / remainingDaysIncludingToday)
 *   tomorrowProjectedTarget =
 *     if today == monthEnd -> floor(eligibleMonthlyBudget / nextMonthDays)  // month transition preview
 *     else -> floor((remainingBudgetStartOfDay - spentToday) / (remainingDaysIncludingToday - 1))
 *
 * Zero & negative remaining budgets clamp daily target to 0 paise for display while
 * preserving exact signed remainingBudgetNowPaise for transparency.
 * Historical daily targets stored in `daily_snapshots` are NEVER rewritten retroactively.
 */
@Singleton
class AdaptiveBudgetEngine @Inject constructor() {

    fun calculate(input: AdaptiveTargetInput): AdaptiveTargetResult {
        val baseBudget = input.budgetOverridePaise ?: input.monthlyBudgetPaise
        val eligibleMonthly = baseBudget - input.plannedBillsPaise

        val remainingDaysIncludingToday = (ChronoUnit.DAYS.between(input.today, input.monthEnd).toInt() + 1)
            .coerceAtLeast(1)

        val remainingStartOfDay = eligibleMonthly - input.spentBeforeTodayPaise
        val remainingNow = remainingStartOfDay - input.spentTodayPaise

        // Integer division towards zero for positive budgets; clamp negative targets to 0
        val todayTarget = if (remainingStartOfDay <= 0L) {
            0L
        } else {
            remainingStartOfDay / remainingDaysIncludingToday.toLong()
        }

        val tomorrowProjectedTarget = if (remainingDaysIncludingToday <= 1) {
            // Month transition: tomorrow is Day 1 of next month.
            val nextMonthDays = input.today.plusDays(1).lengthOfMonth().toLong()
            if (eligibleMonthly <= 0L) 0L else eligibleMonthly / nextMonthDays
        } else {
            val remainingDaysTomorrow = (remainingDaysIncludingToday - 1).toLong()
            if (remainingNow <= 0L) 0L else remainingNow / remainingDaysTomorrow
        }

        val (ratio, state) = evaluateHealth(spentTodayPaise = input.spentTodayPaise, targetPaise = todayTarget)

        return AdaptiveTargetResult(
            eligibleMonthlyBudgetPaise = eligibleMonthly,
            remainingBudgetStartOfDayPaise = remainingStartOfDay,
            remainingBudgetNowPaise = remainingNow,
            remainingDaysIncludingToday = remainingDaysIncludingToday,
            todayTargetPaise = todayTarget,
            tomorrowProjectedTargetPaise = tomorrowProjectedTarget,
            usageRatio = ratio,
            healthState = state
        )
    }

    fun evaluateHealth(spentTodayPaise: Long, targetPaise: Long): Pair<Double, BudgetHealthState> {
        if (spentTodayPaise <= 0L) {
            return 0.0 to BudgetHealthState.SAFE_GREEN
        }
        if (targetPaise <= 0L) {
            return Double.POSITIVE_INFINITY to BudgetHealthState.OVERSPENT_RED
        }
        val ratio = spentTodayPaise.toDouble() / targetPaise.toDouble()
        val state = when {
            ratio < 0.75 -> BudgetHealthState.SAFE_GREEN
            ratio <= 1.0 -> BudgetHealthState.WARNING_AMBER
            else -> BudgetHealthState.OVERSPENT_RED
        }
        return ratio to state
    }
}
