package com.penny.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.model.DetectionStatus
import com.penny.app.domain.model.LedgerAccountKind
import com.penny.app.domain.model.LedgerDirection
import com.penny.app.domain.model.TransactionType

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: AccountType,
    val institution: String = "",
    val lastFourDigits: String? = null,
    /** For CASH/BANK: current balance in paise. For CREDIT_CARD/LOAN: current outstanding debt in paise. */
    val balancePaise: Long = 0L,
    /** Credit card limit in paise (0 for non-credit accounts). */
    val creditLimitPaise: Long = 0L,
    /** Day of month (1..28) when statement generates. */
    val statementDayOfMonth: Int? = null,
    /** Day of month (1..28) when payment is due. */
    val dueDayOfMonth: Int? = null,
    val minimumDuePaise: Long = 0L,
    val isArchived: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    val availableCreditPaise: Long
        get() = if (type == AccountType.CREDIT_CARD) (creditLimitPaise - balancePaise).coerceAtLeast(0L) else 0L
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isSystemDefault: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("localDateIso"),
        Index("sourceAccountId"),
        Index("categoryId"),
        Index("fingerprint")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: TransactionType,
    val amountPaise: Long,
    /** Signed impact on spending totals: +amount for expense, -amount for refund, +interest for loan, 0 for transfer/income/cc repayment. */
    val netExpenseImpactPaise: Long,
    val timestampEpochMillis: Long,
    /** ISO-8601 date string YYYY-MM-DD for reliable local-day grouping. */
    val localDateIso: String,
    val merchant: String,
    val categoryId: String?,
    val sourceAccountId: String,
    val destinationAccountId: String? = null,
    val linkedOriginalTransactionId: String? = null,
    val principalAmountPaise: Long = 0L,
    val interestAndFeesPaise: Long = 0L,
    val notes: String = "",
    val detectionSource: DetectionSource = DetectionSource.MANUAL,
    val fingerprint: String? = null,
    val isDeleted: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId"), Index("accountId")]
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val accountId: String,
    val accountKind: LedgerAccountKind,
    val direction: LedgerDirection,
    val amountPaise: Long,
    val impactsSpendingTotal: Boolean,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["yearMonth"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey val yearMonth: String, // YYYY-MM
    val monthlyBudgetPaise: Long,
    val plannedBillsPaise: Long = 0L,
    val overrideBudgetPaise: Long? = null,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

/**
 * Immutable historical record of each day's target & actual spending.
 * Once a day ends, its targetPaise is preserved and NEVER rewritten.
 */
@Entity(tableName = "daily_snapshots")
data class DailySnapshotEntity(
    @PrimaryKey val localDateIso: String, // YYYY-MM-DD
    val yearMonth: String,                // YYYY-MM
    val targetPaise: Long,
    val actualSpentPaise: Long,
    val remainingMonthlyBudgetPaise: Long,
    val isLockedHistorical: Boolean = false,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

/**
 * Stores minimal metadata + SHA-256 fingerprint for auto-detected events.
 * Raw SMS / Notification body text is NEVER persisted here by default.
 */
@Entity(
    tableName = "detection_events",
    indices = [Index("fingerprint"), Index("status"), Index("timestampEpochMillis")]
)
data class DetectionEventEntity(
    @PrimaryKey val id: String,
    val source: DetectionSource,
    val sourcePackage: String,
    val amountPaise: Long,
    val parsedType: TransactionType,
    val merchant: String,
    val accountHint: String?,
    val referenceId: String?,
    val confidenceScore: Float,
    val fingerprint: String,
    val status: DetectionStatus,
    val linkedTransactionId: String? = null,
    val timestampEpochMillis: Long,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["normalizedMerchantPattern"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey val id: String,
    val normalizedMerchantPattern: String,
    val displayMerchantName: String,
    val categoryId: String,
    val defaultAccountId: String? = null,
    val hitCount: Int = 1,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "recurring_expenses")
data class RecurringExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountPaise: Long,
    val categoryId: String,
    val accountId: String,
    val dueDayOfMonth: Int,
    val includeInPlannedBills: Boolean = true,
    val isActive: Boolean = true
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: String = "DARK", // DARK, LIGHT, SYSTEM
    val overlayEnabled: Boolean = false,
    val overlayLastX: Int = 24,
    val overlayLastY: Int = 280,
    val notificationCaptureEnabled: Boolean = false,
    val enabledNotificationPackagesCsv: String = "",
    val smsCaptureOptIn: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val pinHashSha256: String? = null,
    val pinSaltHex: String? = null,
    val defaultAccountId: String = "acc_cash_default",
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)
