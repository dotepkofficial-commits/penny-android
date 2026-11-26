package com.penny.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.penny.app.data.local.PennyDatabase
import com.penny.app.data.local.entity.AccountEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.accounting.AccountingEngine
import com.penny.app.domain.budget.AdaptiveBudgetEngine
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.model.TransactionType
import com.penny.app.domain.parser.DeduplicationEngine
import com.penny.app.domain.parser.TransactionParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PennyRepositoryIntegrationTest {

    private lateinit var db: PennyDatabase
    private lateinit var repo: PennyRepository
    private val parser = TransactionParser()

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PennyDatabase::class.java).build()
        repo = PennyRepository(db, AccountingEngine(), AdaptiveBudgetEngine(), DeduplicationEngine())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun atomicLedgerAndSmsNotificationDeduplicationWorkEndToEnd() = runTest {
        repo.ensureSeedData()
        repo.saveAccount(
            AccountEntity(
                id = "acc_hdfc",
                name = "HDFC Savings",
                type = AccountType.BANK,
                lastFourDigits = "4821",
                balancePaise = 1_000_000L
            )
        )

        val now = System.currentTimeMillis()
        val fromNotif = parser.parse("GPay", "Paid ₹250 to Swiggy A/c XX4821 Ref 99112233", "com.google.android.apps.nbu.paisa.user", now, DetectionSource.NOTIFICATION)!!
        val fromSms = parser.parse("HDFCBK", "Rs 250.00 debited from A/c XX4821 at SWIGGY Ref 99112233", "sms:HDFCBK", now + 15_000L, DetectionSource.SMS)!!

        val firstQueued = repo.ingestDetectedCandidate(fromNotif)
        val secondQueued = repo.ingestDetectedCandidate(fromSms)

        assertThat(firstQueued).isTrue()
        assertThat(secondQueued).isFalse()
        assertThat(repo.observePendingDetections().first()).hasSize(1)

        val eventId = repo.observePendingDetections().first().first().id
        repo.approveDetectionEvent(eventId)

        assertThat(repo.observeNetSpentForDate(LocalDate.now()).first()).isEqualTo(25_000L)
        assertThat(db.accountDao().getById("acc_hdfc")!!.balancePaise).isEqualTo(975_000L)
    }

    @Test
    fun creditCardPurchaseAndRepaymentPreserveNetSpending() = runTest {
        repo.ensureSeedData()
        repo.saveAccount(AccountEntity("acc_cc", "Millennia CC", AccountType.CREDIT_CARD, creditLimitPaise = 5_000_000L))
        repo.saveAccount(AccountEntity("acc_bank", "SBI", AccountType.BANK, balancePaise = 2_000_000L))

        val today = LocalDate.now()
        repo.recordTransaction(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                amountPaise = 100_000L,
                timestampEpochMillis = System.currentTimeMillis(),
                localDate = today,
                merchant = "Flipkart",
                categoryId = "cat_shopping",
                sourceAccountId = "acc_cc"
            )
        )
        repo.recordTransaction(
            TransactionDraft(
                type = TransactionType.CREDIT_CARD_REPAYMENT,
                amountPaise = 100_000L,
                timestampEpochMillis = System.currentTimeMillis(),
                localDate = today,
                merchant = "CC Bill Pay",
                categoryId = null,
                sourceAccountId = "acc_bank",
                destinationAccountId = "acc_cc"
            )
        )

        assertThat(repo.observeNetSpentForDate(today).first()).isEqualTo(100_000L)
        assertThat(db.accountDao().getById("acc_cc")!!.balancePaise).isEqualTo(0L)
        assertThat(db.accountDao().getById("acc_bank")!!.balancePaise).isEqualTo(1_900_000L)
    }
}
