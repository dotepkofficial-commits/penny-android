package com.penny.app.domain.model

import java.time.LocalDate

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
    CREDIT_CARD_REPAYMENT,
    REFUND,
    CASH_WITHDRAWAL,
    LOAN_REPAYMENT
}

enum class AccountType {
    CASH,
    BANK,
    CREDIT_CARD,
    LOAN
}

enum class LedgerDirection {
    DEBIT,
    CREDIT
}

enum class LedgerAccountKind {
    ASSET,
    LIABILITY,
    EXPENSE_NOMINAL,
    INCOME_NOMINAL,
    REFUND_CONTRA_EXPENSE
}

enum class DetectionSource {
    MANUAL,
    NOTIFICATION,
    SMS,
    PASTED_TEXT
}

enum class DetectionStatus {
    PENDING_REVIEW,
    APPROVED,
    IGNORED,
    DUPLICATE
}

enum class BudgetHealthState {
    SAFE_GREEN,      // < 75% of daily target
    WARNING_AMBER,   // 75%..100% of daily target
    OVERSPENT_RED    // > 100% of daily target (or target <= 0 with spend > 0)
}

data class MoneyPaise(val value: Long) {
    operator fun plus(other: MoneyPaise) = MoneyPaise(value + other.value)
    operator fun minus(other: MoneyPaise) = MoneyPaise(value - other.value)
    operator fun unaryMinus() = MoneyPaise(-value)
    companion object {
        val ZERO = MoneyPaise(0L)
        fun fromRupees(rupees: Long, paise: Long = 0L): MoneyPaise = MoneyPaise(rupees * 100L + paise)
    }
}

data class TransactionDraft(
    val id: String? = null,
    val type: TransactionType,
    val amountPaise: Long,
    val timestampEpochMillis: Long,
    val localDate: LocalDate,
    val merchant: String,
    val categoryId: String?,
    val sourceAccountId: String,
    val destinationAccountId: String? = null,
    val linkedOriginalTransactionId: String? = null,
    val principalAmountPaise: Long = 0L,
    val interestAndFeesPaise: Long = 0L,
    val notes: String = "",
    val detectionSource: DetectionSource = DetectionSource.MANUAL,
    val fingerprint: String? = null
)

data class LedgerPosting(
    val accountId: String,
    val accountKind: LedgerAccountKind,
    val direction: LedgerDirection,
    val amountPaise: Long,
    val impactsSpendingTotal: Boolean
)

data class AccountingResult(
    val postings: List<LedgerPosting>,
    val netExpenseImpactPaise: Long,
    val sourceAccountDeltaPaise: Long,
    val destinationAccountDeltaPaise: Long
)

data class AdaptiveTargetInput(
    val monthlyBudgetPaise: Long,
    val plannedBillsPaise: Long,
    val budgetOverridePaise: Long?,
    val spentBeforeTodayPaise: Long,
    val spentTodayPaise: Long,
    val today: LocalDate,
    val monthEnd: LocalDate
)

data class AdaptiveTargetResult(
    val eligibleMonthlyBudgetPaise: Long,
    val remainingBudgetStartOfDayPaise: Long,
    val remainingBudgetNowPaise: Long,
    val remainingDaysIncludingToday: Int,
    val todayTargetPaise: Long,
    val tomorrowProjectedTargetPaise: Long,
    val usageRatio: Double,
    val healthState: BudgetHealthState
)

data class ParsedTransactionCandidate(
    val amountPaise: Long,
    val type: TransactionType,
    val merchant: String,
    val accountHint: String?,
    val timestampEpochMillis: Long,
    val sourcePackage: String,
    val source: DetectionSource,
    val confidenceScore: Float,
    val referenceId: String?
)
