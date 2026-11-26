package com.penny.app

import com.google.common.truth.Truth.assertThat
import com.penny.app.domain.accounting.AccountingEngine
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.LedgerDirection
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.model.TransactionType
import org.junit.Test
import java.time.LocalDate

class AccountingEngineTest {

    private val engine = AccountingEngine()
    private val today = LocalDate.of(2026, 11, 26)

    @Test
    fun `cash or bank purchase increases expense and decreases asset`() {
        val res = engine.compute(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                amountPaise = 45_000L, // ₹450.00
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Swiggy",
                categoryId = "cat_food",
                sourceAccountId = "acc_bank"
            ),
            sourceAccountType = AccountType.BANK
        )
        assertThat(res.netExpenseImpactPaise).isEqualTo(45_000L)
        assertThat(res.sourceAccountDeltaPaise).isEqualTo(-45_000L)
        assertBalanced(res)
    }

    @Test
    fun `credit card purchase increases expense and increases card debt`() {
        val res = engine.compute(
            TransactionDraft(
                type = TransactionType.EXPENSE,
                amountPaise = 120_000L, // ₹1,200.00
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Amazon",
                categoryId = "cat_shopping",
                sourceAccountId = "acc_cc"
            ),
            sourceAccountType = AccountType.CREDIT_CARD
        )
        assertThat(res.netExpenseImpactPaise).isEqualTo(120_000L)
        assertThat(res.sourceAccountDeltaPaise).isEqualTo(120_000L)
        assertBalanced(res)
    }

    @Test
    fun `credit card repayment is NOT a new expense and reduces both bank and card debt`() {
        val res = engine.compute(
            TransactionDraft(
                type = TransactionType.CREDIT_CARD_REPAYMENT,
                amountPaise = 120_000L,
                timestampEpochMillis = 2_000L,
                localDate = today,
                merchant = "HDFC Card Bill",
                categoryId = null,
                sourceAccountId = "acc_bank",
                destinationAccountId = "acc_cc"
            ),
            sourceAccountType = AccountType.BANK,
            destinationAccountType = AccountType.CREDIT_CARD
        )
        assertThat(res.netExpenseImpactPaise).isEqualTo(0L)
        assertThat(res.sourceAccountDeltaPaise).isEqualTo(-120_000L)
        assertThat(res.destinationAccountDeltaPaise).isEqualTo(-120_000L)
        assertBalanced(res)
    }

    @Test
    fun `income is NOT negative spending`() {
        val res = engine.compute(
            TransactionDraft(
                type = TransactionType.INCOME,
                amountPaise = 8_000_000L,
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Salary",
                categoryId = null,
                sourceAccountId = "acc_bank"
            ),
            sourceAccountType = AccountType.BANK
        )
        assertThat(res.netExpenseImpactPaise).isEqualTo(0L)
        assertThat(res.sourceAccountDeltaPaise).isEqualTo(8_000_000L)
        assertBalanced(res)
    }

    @Test
    fun `own account transfer and cash withdrawal have zero expense impact`() {
        val transfer = engine.compute(
            TransactionDraft(
                type = TransactionType.TRANSFER,
                amountPaise = 500_000L,
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Self Transfer",
                categoryId = null,
                sourceAccountId = "acc_bank_1",
                destinationAccountId = "acc_bank_2"
            ),
            sourceAccountType = AccountType.BANK,
            destinationAccountType = AccountType.BANK
        )
        assertThat(transfer.netExpenseImpactPaise).isEqualTo(0L)
        assertThat(transfer.sourceAccountDeltaPaise).isEqualTo(-500_000L)
        assertThat(transfer.destinationAccountDeltaPaise).isEqualTo(500_000L)

        val atm = engine.compute(
            TransactionDraft(
                type = TransactionType.CASH_WITHDRAWAL,
                amountPaise = 200_000L,
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "ATM",
                categoryId = null,
                sourceAccountId = "acc_bank_1",
                destinationAccountId = "acc_cash"
            ),
            sourceAccountType = AccountType.BANK,
            destinationAccountType = AccountType.CASH
        )
        assertThat(atm.netExpenseImpactPaise).isEqualTo(0L)
        assertBalanced(transfer)
        assertBalanced(atm)
    }

    @Test
    fun `refund reverses original expense`() {
        val bankRefund = engine.compute(
            TransactionDraft(
                type = TransactionType.REFUND,
                amountPaise = 25_000L,
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Swiggy Refund",
                categoryId = "cat_food",
                sourceAccountId = "acc_bank"
            ),
            sourceAccountType = AccountType.BANK
        )
        assertThat(bankRefund.netExpenseImpactPaise).isEqualTo(-25_000L)
        assertThat(bankRefund.sourceAccountDeltaPaise).isEqualTo(25_000L)

        val ccRefund = engine.compute(
            TransactionDraft(
                type = TransactionType.REFUND,
                amountPaise = 25_000L,
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Amazon Refund",
                categoryId = "cat_shopping",
                sourceAccountId = "acc_cc"
            ),
            sourceAccountType = AccountType.CREDIT_CARD
        )
        assertThat(ccRefund.netExpenseImpactPaise).isEqualTo(-25_000L)
        assertThat(ccRefund.sourceAccountDeltaPaise).isEqualTo(-25_000L)
        assertBalanced(bankRefund)
        assertBalanced(ccRefund)
    }

    @Test
    fun `loan repayment counts only interest and fees as expense, not principal`() {
        val res = engine.compute(
            TransactionDraft(
                type = TransactionType.LOAN_REPAYMENT,
                amountPaise = 1_500_000L,         // ₹15,000 EMI
                principalAmountPaise = 1_100_000L,// ₹11,000 principal
                interestAndFeesPaise = 400_000L,  // ₹4,000 interest
                timestampEpochMillis = 1_000L,
                localDate = today,
                merchant = "Home Loan EMI",
                categoryId = "cat_bills",
                sourceAccountId = "acc_bank",
                destinationAccountId = "acc_loan"
            ),
            sourceAccountType = AccountType.BANK,
            destinationAccountType = AccountType.LOAN
        )
        assertThat(res.netExpenseImpactPaise).isEqualTo(400_000L)
        assertThat(res.sourceAccountDeltaPaise).isEqualTo(-1_500_000L)
        assertThat(res.destinationAccountDeltaPaise).isEqualTo(-1_100_000L)
        assertBalanced(res)
    }

    private fun assertBalanced(result: com.penny.app.domain.model.AccountingResult) {
        val debits = result.postings.filter { it.direction == LedgerDirection.DEBIT }.sumOf { it.amountPaise }
        val credits = result.postings.filter { it.direction == LedgerDirection.CREDIT }.sumOf { it.amountPaise }
        assertThat(debits).isEqualTo(credits)
    }
}
