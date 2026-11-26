package com.penny.app.data.local

import androidx.room.TypeConverter
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.model.DetectionStatus
import com.penny.app.domain.model.LedgerAccountKind
import com.penny.app.domain.model.LedgerDirection
import com.penny.app.domain.model.TransactionType

class Converters {
    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromAccountType(v: AccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): AccountType = AccountType.valueOf(v)

    @TypeConverter fun fromLedgerDirection(v: LedgerDirection): String = v.name
    @TypeConverter fun toLedgerDirection(v: String): LedgerDirection = LedgerDirection.valueOf(v)

    @TypeConverter fun fromLedgerAccountKind(v: LedgerAccountKind): String = v.name
    @TypeConverter fun toLedgerAccountKind(v: String): LedgerAccountKind = LedgerAccountKind.valueOf(v)

    @TypeConverter fun fromDetectionSource(v: DetectionSource): String = v.name
    @TypeConverter fun toDetectionSource(v: String): DetectionSource = DetectionSource.valueOf(v)

    @TypeConverter fun fromDetectionStatus(v: DetectionStatus): String = v.name
    @TypeConverter fun toDetectionStatus(v: String): DetectionStatus = DetectionStatus.valueOf(v)
}
