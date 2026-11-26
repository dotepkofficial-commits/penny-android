package com.penny.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import com.penny.app.domain.model.DetectionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY createdAtEpochMillis ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY createdAtEpochMillis ASC")
    suspend fun getActiveAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE lastFourDigits = :lastFour AND isArchived = 0 LIMIT 1")
    suspend fun findByLastFour(lastFour: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Query("UPDATE accounts SET balancePaise = balancePaise + :deltaPaise WHERE id = :accountId")
    suspend fun adjustBalance(accountId: String, deltaPaise: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY timestampEpochMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 AND localDateIso BETWEEN :startIso AND :endIso ORDER BY timestampEpochMillis DESC")
    fun observeInDateRange(startIso: String, endIso: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 AND localDateIso BETWEEN :startIso AND :endIso ORDER BY timestampEpochMillis DESC")
    suspend fun getInDateRange(startIso: String, endIso: String): List<TransactionEntity>

    @Query("SELECT COALESCE(SUM(netExpenseImpactPaise), 0) FROM transactions WHERE isDeleted = 0 AND localDateIso = :dateIso")
    fun observeNetSpentForDate(dateIso: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(netExpenseImpactPaise), 0) FROM transactions WHERE isDeleted = 0 AND localDateIso = :dateIso")
    suspend fun getNetSpentForDate(dateIso: String): Long

    @Query("SELECT COALESCE(SUM(netExpenseImpactPaise), 0) FROM transactions WHERE isDeleted = 0 AND localDateIso >= :startIso AND localDateIso < :endExclusiveIso")
    fun observeNetSpentInHalfOpenRange(startIso: String, endExclusiveIso: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(netExpenseImpactPaise), 0) FROM transactions WHERE isDeleted = 0 AND localDateIso >= :startIso AND localDateIso < :endExclusiveIso")
    suspend fun getNetSpentInHalfOpenRange(startIso: String, endExclusiveIso: String): Long

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY timestampEpochMillis DESC")
    suspend fun getAllActive(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1 WHERE id = :id")
    suspend fun softDelete(id: String)
}

@Dao
interface LedgerEntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<LedgerEntryEntity>)

    @Query("SELECT * FROM ledger_entries WHERE transactionId = :txId")
    suspend fun getForTransaction(txId: String): List<LedgerEntryEntity>

    @Query("DELETE FROM ledger_entries WHERE transactionId = :txId")
    suspend fun deleteForTransaction(txId: String)

    @Query("SELECT * FROM ledger_entries ORDER BY createdAtEpochMillis ASC")
    suspend fun getAll(): List<LedgerEntryEntity>
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth")
    fun observeForMonth(yearMonth: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth")
    suspend fun getForMonth(yearMonth: String): BudgetEntity?

    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC")
    suspend fun getAll(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)
}

@Dao
interface DailySnapshotDao {
    @Query("SELECT * FROM daily_snapshots WHERE localDateIso = :dateIso")
    fun observeForDate(dateIso: String): Flow<DailySnapshotEntity?>

    @Query("SELECT * FROM daily_snapshots WHERE localDateIso = :dateIso")
    suspend fun getForDate(dateIso: String): DailySnapshotEntity?

    @Query("SELECT * FROM daily_snapshots WHERE yearMonth = :yearMonth ORDER BY localDateIso ASC")
    fun observeForMonth(yearMonth: String): Flow<List<DailySnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: DailySnapshotEntity)
}

@Dao
interface DetectionEventDao {
    @Query("SELECT * FROM detection_events WHERE status = :status ORDER BY timestampEpochMillis DESC")
    fun observeByStatus(status: DetectionStatus = DetectionStatus.PENDING_REVIEW): Flow<List<DetectionEventEntity>>

    @Query("SELECT * FROM detection_events WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): DetectionEventEntity?

    @Query("SELECT * FROM detection_events WHERE timestampEpochMillis BETWEEN :fromMillis AND :toMillis")
    suspend fun getInTimeWindow(fromMillis: Long, toMillis: Long): List<DetectionEventEntity>

    @Query("SELECT * FROM detection_events WHERE id = :id")
    suspend fun getById(id: String): DetectionEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: DetectionEventEntity)

    @Query("UPDATE detection_events SET status = :status, linkedTransactionId = :txId WHERE id = :id")
    suspend fun updateStatus(id: String, status: DetectionStatus, txId: String? = null)
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules WHERE normalizedMerchantPattern = :pattern LIMIT 1")
    suspend fun findByPattern(pattern: String): MerchantRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MerchantRuleEntity)
}

@Dao
interface RecurringExpenseDao {
    @Query("SELECT * FROM recurring_expenses WHERE isActive = 1 ORDER BY dueDayOfMonth ASC")
    fun observeActive(): Flow<List<RecurringExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM recurring_expenses WHERE isActive = 1 AND includeInPlannedBills = 1")
    fun observePlannedBillsTotalPaise(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecurringExpenseEntity)

    @Query("UPDATE recurring_expenses SET isActive = 0 WHERE id = :id")
    suspend fun deactivate(id: String)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
