package com.penny.app.data.repository

import androidx.room.withTransaction
import com.penny.app.data.local.PennyDatabase
import com.penny.app.data.local.entity.AccountEntity
import com.penny.app.data.local.entity.AppSettingsEntity
import com.penny.app.data.local.entity.BudgetEntity
import com.penny.app.data.local.entity.CategoryEntity
import com.penny.app.data.local.entity.DailySnapshotEntity
import com.penny.app.data.local.entity.DetectionEventEntity
import com.penny.app.data.local.entity.LedgerEntryEntity
import com.penny.app.data.local.entity.MerchantRuleEntity
import com.penny.app.data.local.entity.RecurringExpenseEntity
import com.penny.app.data.local.entity.TransactionEntity
import com.penny.app.domain.accounting.AccountingEngine
import com.penny.app.domain.budget.AdaptiveBudgetEngine
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.AdaptiveTargetInput
import com.penny.app.domain.model.AdaptiveTargetResult
import com.penny.app.domain.model.DetectionStatus
import com.penny.app.domain.model.ParsedTransactionCandidate
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.parser.DeduplicationEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PennyRepository @Inject constructor(
    private val db: PennyDatabase,
    private val accountingEngine: AccountingEngine,
    private val adaptiveBudgetEngine: AdaptiveBudgetEngine,
    private val deduplicationEngine: DeduplicationEngine
) {
    fun observeAccounts(): Flow<List<AccountEntity>> = db.accountDao().observeActiveAccounts()
    fun observeCategories(): Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    fun observeRecentTransactions(limit: Int = 50): Flow<List<TransactionEntity>> = db.transactionDao().observeRecent(limit)
    fun observeTransactionsInRange(start: LocalDate, end: LocalDate): Flow<List<TransactionEntity>> =
        db.transactionDao().observeInDateRange(start.toString(), end.toString())
    fun observePendingDetections(): Flow<List<DetectionEventEntity>> =
        db.detectionEventDao().observeByStatus(DetectionStatus.PENDING_REVIEW)
    fun observeRecurringExpenses(): Flow<List<RecurringExpenseEntity>> = db.recurringExpenseDao().observeActive()
    fun observeSettings(): Flow<AppSettingsEntity> = db.appSettingsDao().observe().map { it ?: AppSettingsEntity() }
    fun observeBudget(yearMonth: YearMonth): Flow<BudgetEntity?> = db.budgetDao().observeForMonth(yearMonth.toString())

    fun observeNetSpentForDate(date: LocalDate): Flow<Long> =
        db.transactionDao().observeNetSpentForDate(date.toString())

    fun observeTodayAdaptiveTarget(today: LocalDate = LocalDate.now()): Flow<AdaptiveTargetResult> {
        val ym = YearMonth.from(today)
        val monthStart = ym.atDay(1).toString()
        val todayIso = today.toString()
        return combine(
            db.budgetDao().observeForMonth(ym.toString()),
            db.recurringExpenseDao().observePlannedBillsTotalPaise(),
            db.transactionDao().observeNetSpentInHalfOpenRange(monthStart, todayIso),
            db.transactionDao().observeNetSpentForDate(todayIso)
        ) { budget, recurringPlanned, spentBeforeToday, spentToday ->
            val plannedBills = maxOf(budget?.plannedBillsPaise ?: 0L, recurringPlanned)
            adaptiveBudgetEngine.calculate(
                AdaptiveTargetInput(
                    monthlyBudgetPaise = budget?.monthlyBudgetPaise ?: 0L,
                    plannedBillsPaise = plannedBills,
                    budgetOverridePaise = budget?.overrideBudgetPaise,
                    spentBeforeTodayPaise = spentBeforeToday,
                    spentTodayPaise = spentToday,
                    today = today,
                    monthEnd = ym.atEndOfMonth()
                )
            )
        }
    }

    suspend fun ensureSeedData() {
        db.withTransaction {
            if (db.categoryDao().getAll().isEmpty()) {
                db.categoryDao().upsertAll(defaultCategories())
            }
            if (db.accountDao().getActiveAccounts().isEmpty()) {
                db.accountDao().upsert(
                    AccountEntity(
                        id = "acc_cash_default",
                        name = "Cash Wallet",
                        type = AccountType.CASH,
                        institution = "Cash",
                        balancePaise = 0L
                    )
                )
                db.accountDao().upsert(
                    AccountEntity(
                        id = "acc_bank_primary",
                        name = "Primary Bank",
                        type = AccountType.BANK,
                        institution = "Bank",
                        balancePaise = 0L
                    )
                )
            }
            if (db.appSettingsDao().get() == null) {
                db.appSettingsDao().upsert(AppSettingsEntity())
            }
        }
    }

    /**
     * Atomically records a transaction, posts balanced double-entry ledger rows,
     * updates account balances/liabilities, updates merchant rule, and refreshes today's snapshot
     * (without ever overwriting locked historical daily targets).
     */
    suspend fun recordTransaction(draft: TransactionDraft): String {
        val txId = draft.id ?: UUID.randomUUID().toString()
        db.withTransaction {
            val sourceAccount = requireNotNull(db.accountDao().getById(draft.sourceAccountId)) {
                "Source account not found: ${draft.sourceAccountId}"
            }
            val destAccount = draft.destinationAccountId?.let { id ->
                requireNotNull(db.accountDao().getById(id)) { "Destination account not found: $id" }
            }

            val accounting = accountingEngine.compute(
                draft = draft,
                sourceAccountType = sourceAccount.type,
                destinationAccountType = destAccount?.type
            )

            val txEntity = TransactionEntity(
                id = txId,
                type = draft.type,
                amountPaise = draft.amountPaise,
                netExpenseImpactPaise = accounting.netExpenseImpactPaise,
                timestampEpochMillis = draft.timestampEpochMillis,
                localDateIso = draft.localDate.toString(),
                merchant = draft.merchant.trim().ifEmpty { "General" },
                categoryId = draft.categoryId,
                sourceAccountId = draft.sourceAccountId,
                destinationAccountId = draft.destinationAccountId,
                linkedOriginalTransactionId = draft.linkedOriginalTransactionId,
                principalAmountPaise = draft.principalAmountPaise,
                interestAndFeesPaise = draft.interestAndFeesPaise,
                notes = draft.notes.trim(),
                detectionSource = draft.detectionSource,
                fingerprint = draft.fingerprint
            )
            db.transactionDao().insert(txEntity)

            val ledgerEntries = accounting.postings.map { posting ->
                LedgerEntryEntity(
                    id = UUID.randomUUID().toString(),
                    transactionId = txId,
                    accountId = posting.accountId,
                    accountKind = posting.accountKind,
                    direction = posting.direction,
                    amountPaise = posting.amountPaise,
                    impactsSpendingTotal = posting.impactsSpendingTotal
                )
            }
            db.ledgerEntryDao().insertAll(ledgerEntries)

            if (accounting.sourceAccountDeltaPaise != 0L) {
                db.accountDao().adjustBalance(sourceAccount.id, accounting.sourceAccountDeltaPaise)
            }
            if (destAccount != null && accounting.destinationAccountDeltaPaise != 0L) {
                db.accountDao().adjustBalance(destAccount.id, accounting.destinationAccountDeltaPaise)
            }

            // Learn merchant -> category mapping for future detections
            if (!draft.categoryId.isNullOrBlank() && draft.merchant.isNotBlank()) {
                val pattern = draft.merchant.lowercase().replace(Regex("[^a-z0-9]"), "")
                if (pattern.length >= 2) {
                    val existing = db.merchantRuleDao().findByPattern(pattern)
                    db.merchantRuleDao().upsert(
                        MerchantRuleEntity(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            normalizedMerchantPattern = pattern,
                            displayMerchantName = draft.merchant.trim(),
                            categoryId = draft.categoryId,
                            defaultAccountId = draft.sourceAccountId,
                            hitCount = (existing?.hitCount ?: 0) + 1
                        )
                    )
                }
            }

            refreshTodaySnapshotLockedSafe(draft.localDate)
        }
        return txId
    }

    /**
     * Ingests a parsed notification or SMS candidate with strict deduplication.
     * Never persists raw notification/SMS text.
     * Returns true if queued for review, false if deduplicated.
     */
    suspend fun ingestDetectedCandidate(candidate: ParsedTransactionCandidate): Boolean {
        val fingerprint = deduplicationEngine.computeFingerprint(candidate)
        return db.withTransaction {
            // 1. Exact fingerprint hit
            if (db.detectionEventDao().findByFingerprint(fingerprint) != null) {
                return@withTransaction false
            }

            // 2. Fuzzy cross-channel window hit (e.g. SMS + Notification for same UPI payment)
            val windowStart = candidate.timestampEpochMillis - DeduplicationEngine.DUPLICATE_WINDOW_MILLIS
            val windowEnd = candidate.timestampEpochMillis + DeduplicationEngine.DUPLICATE_WINDOW_MILLIS
            val nearby = db.detectionEventDao().getInTimeWindow(windowStart, windowEnd)
            val isDup = nearby.any { existing ->
                deduplicationEngine.isLikelyDuplicate(
                    incoming = candidate,
                    existingAmountPaise = existing.amountPaise,
                    existingTypeName = existing.parsedType.name,
                    existingTimestampMillis = existing.timestampEpochMillis,
                    existingMerchant = existing.merchant,
                    existingAccountHint = existing.accountHint,
                    existingReferenceId = existing.referenceId
                )
            }

            val event = DetectionEventEntity(
                id = UUID.randomUUID().toString(),
                source = candidate.source,
                sourcePackage = candidate.sourcePackage,
                amountPaise = candidate.amountPaise,
                parsedType = candidate.type,
                merchant = candidate.merchant,
                accountHint = candidate.accountHint,
                referenceId = candidate.referenceId,
                confidenceScore = candidate.confidenceScore,
                fingerprint = fingerprint,
                status = if (isDup) DetectionStatus.DUPLICATE else DetectionStatus.PENDING_REVIEW,
                timestampEpochMillis = candidate.timestampEpochMillis
            )
            db.detectionEventDao().upsert(event)
            !isDup
        }
    }

    suspend fun approveDetectionEvent(
        eventId: String,
        overrideMerchant: String? = null,
        overrideCategoryId: String? = null,
        overrideAccountId: String? = null
    ): String? {
        val event = db.detectionEventDao().getById(eventId) ?: return null
        val matchedAccount = overrideAccountId
            ?: event.accountHint?.let { db.accountDao().findByLastFour(it)?.id }
            ?: db.appSettingsDao().get()?.defaultAccountId
            ?: "acc_bank_primary"

        val pattern = (overrideMerchant ?: event.merchant).lowercase().replace(Regex("[^a-z0-9]"), "")
        val learnedCategory = overrideCategoryId ?: db.merchantRuleDao().findByPattern(pattern)?.categoryId ?: "cat_other"
        val date = Instant.ofEpochMilli(event.timestampEpochMillis).atZone(ZoneId.systemDefault()).toLocalDate()

        val txId = recordTransaction(
            TransactionDraft(
                type = event.parsedType,
                amountPaise = event.amountPaise,
                timestampEpochMillis = event.timestampEpochMillis,
                localDate = date,
                merchant = overrideMerchant ?: event.merchant,
                categoryId = learnedCategory,
                sourceAccountId = matchedAccount,
                detectionSource = event.source,
                fingerprint = event.fingerprint
            )
        )
        db.detectionEventDao().updateStatus(eventId, DetectionStatus.APPROVED, txId)
        return txId
    }

    suspend fun ignoreDetectionEvent(eventId: String) {
        db.detectionEventDao().updateStatus(eventId, DetectionStatus.IGNORED, null)
    }

    suspend fun saveAccount(account: AccountEntity) = db.accountDao().upsert(account)

    suspend fun saveBudget(budget: BudgetEntity) {
        db.withTransaction {
            db.budgetDao().upsert(budget)
            refreshTodaySnapshotLockedSafe(LocalDate.now())
        }
    }

    suspend fun saveRecurringExpense(item: RecurringExpenseEntity) = db.recurringExpenseDao().upsert(item)
    suspend fun removeRecurringExpense(id: String) = db.recurringExpenseDao().deactivate(id)
    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = db.appSettingsDao().get() ?: AppSettingsEntity()
        db.appSettingsDao().upsert(transform(current))
    }

    /**
     * Locks yesterday's snapshot so historical daily targets are never rewritten,
     * and updates today's snapshot.
     */
    suspend fun lockPastSnapshotsAndRefreshToday(today: LocalDate = LocalDate.now()) {
        db.withTransaction {
            val yesterday = today.minusDays(1)
            val existingYesterday = db.dailySnapshotDao().getForDate(yesterday.toString())
            if (existingYesterday != null && !existingYesterday.isLockedHistorical) {
                val actualYesterday = db.transactionDao().getNetSpentForDate(yesterday.toString())
                db.dailySnapshotDao().upsert(
                    existingYesterday.copy(
                        actualSpentPaise = actualYesterday,
                        isLockedHistorical = true,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                )
            }
            refreshTodaySnapshotLockedSafe(today)
        }
    }

    private suspend fun refreshTodaySnapshotLockedSafe(date: LocalDate) {
        val today = LocalDate.now()
        val existing = db.dailySnapshotDao().getForDate(date.toString())
        if (existing?.isLockedHistorical == true || date.isBefore(today)) {
            // Historical target is immutable; only update actualSpentPaise if a backdated tx was logged.
            if (existing != null) {
                val actual = db.transactionDao().getNetSpentForDate(date.toString())
                db.dailySnapshotDao().upsert(existing.copy(actualSpentPaise = actual))
            }
            return
        }
        val ym = YearMonth.from(date)
        val budget = db.budgetDao().getForMonth(ym.toString())
        val spentBefore = db.transactionDao().getNetSpentInHalfOpenRange(ym.atDay(1).toString(), date.toString())
        val spentToday = db.transactionDao().getNetSpentForDate(date.toString())
        val calc = adaptiveBudgetEngine.calculate(
            AdaptiveTargetInput(
                monthlyBudgetPaise = budget?.monthlyBudgetPaise ?: 0L,
                plannedBillsPaise = budget?.plannedBillsPaise ?: 0L,
                budgetOverridePaise = budget?.overrideBudgetPaise,
                spentBeforeTodayPaise = spentBefore,
                spentTodayPaise = spentToday,
                today = date,
                monthEnd = ym.atEndOfMonth()
            )
        )
        db.dailySnapshotDao().upsert(
            DailySnapshotEntity(
                localDateIso = date.toString(),
                yearMonth = ym.toString(),
                targetPaise = calc.todayTargetPaise,
                actualSpentPaise = spentToday,
                remainingMonthlyBudgetPaise = calc.remainingBudgetNowPaise,
                isLockedHistorical = false
            )
        )
    }

    suspend fun exportTransactionsCsv(): String {
        val txs = db.transactionDao().getAllActive()
        val accounts = db.accountDao().getActiveAccounts().associateBy { it.id }
        val categories = db.categoryDao().getAll().associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("id,date,type,amount_paise,net_expense_paise,merchant,category,source_account,destination_account,source,notes")
        txs.forEach { tx ->
            val cat = categories[tx.categoryId]?.name.orEmpty()
            val src = accounts[tx.sourceAccountId]?.name.orEmpty()
            val dst = accounts[tx.destinationAccountId]?.name.orEmpty()
            sb.appendLine(
                listOf(
                    tx.id, tx.localDateIso, tx.type.name, tx.amountPaise.toString(),
                    tx.netExpenseImpactPaise.toString(), escapeCsv(tx.merchant),
                    escapeCsv(cat), escapeCsv(src), escapeCsv(dst),
                    tx.detectionSource.name, escapeCsv(tx.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace(""", """")
        return ""$escaped""
    }

    private fun defaultCategories(): List<CategoryEntity> = listOf(
        CategoryEntity("cat_food", "Food & Dining", "restaurant", 0xFFFF8A65, true, 1),
        CategoryEntity("cat_groceries", "Groceries", "shopping_cart", 0xFF81C784, true, 2),
        CategoryEntity("cat_transport", "Transport & Fuel", "directions_car", 0xFF64B5F6, true, 3),
        CategoryEntity("cat_bills", "Bills & Utilities", "bolt", 0xFFFFD54F, true, 4),
        CategoryEntity("cat_shopping", "Shopping", "shopping_bag", 0xFFBA68C8, true, 5),
        CategoryEntity("cat_health", "Health & Medical", "medical_services", 0xFFE57373, true, 6),
        CategoryEntity("cat_entertainment", "Entertainment", "movie", 0xFF4DD0E1, true, 7),
        CategoryEntity("cat_rent", "Rent & Housing", "home", 0xFFA1887F, true, 8),
        CategoryEntity("cat_travel", "Travel", "flight", 0xFF7986CB, true, 9),
        CategoryEntity("cat_other", "Other", "category", 0xFF90A4AE, true, 10)
    )
}
