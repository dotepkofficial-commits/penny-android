package com.penny.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.penny.app.data.local.dao.AccountDao
import com.penny.app.data.local.dao.AppSettingsDao
import com.penny.app.data.local.dao.BudgetDao
import com.penny.app.data.local.dao.CategoryDao
import com.penny.app.data.local.dao.DailySnapshotDao
import com.penny.app.data.local.dao.DetectionEventDao
import com.penny.app.data.local.dao.LedgerEntryDao
import com.penny.app.data.local.dao.MerchantRuleDao
import com.penny.app.data.local.dao.RecurringExpenseDao
import com.penny.app.data.local.dao.TransactionDao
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

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        LedgerEntryEntity::class,
        BudgetEntity::class,
        DailySnapshotEntity::class,
        DetectionEventEntity::class,
        MerchantRuleEntity::class,
        RecurringExpenseEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class PennyDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun ledgerEntryDao(): LedgerEntryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun dailySnapshotDao(): DailySnapshotDao
    abstract fun detectionEventDao(): DetectionEventDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun recurringExpenseDao(): RecurringExpenseDao
    abstract fun appSettingsDao(): AppSettingsDao
}
