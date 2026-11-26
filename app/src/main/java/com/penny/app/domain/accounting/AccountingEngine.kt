package com.penny.app.domain.accounting

import com.penny.app.domain.model.AccountType
import com.penny.app.domain.model.AccountingResult
import com.penny.app.domain.model.LedgerAccountKind
import com.penny.app.domain.model.LedgerDirection
import com.penny.app.domain.model.LedgerPosting
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Auditable Double-Entry Ledger Engine for PENNY.
 *
 * Enforces all core accounting invariants in integer paise:
 * 1. Purchases (Cash, Bank, or Credit Card) are expenses -> Debit Expense, Credit Asset/Liability.
 * 2. Income is NOT negative spending -> Debit Asset, Credit Income (netExpenseImpact = 0).
 * 3. Own-account transfers are NOT expenses -> Debit Dest Asset, Credit Source Asset (netExpenseImpact = 0).
 * 4. Credit card repayments are NOT new expenses -> Debit CC Liability, Credit Bank/Cash Asset (netExpenseImpact = 0).
 * 5. Refunds reverse original expenses -> Debit Asset/CC Liability, Credit Contra-Expense (netExpenseImpact = -amount).
 * 6. Cash withdrawals transfer between bank and cash wallet (netExpenseImpact = 0).
 * 7. Loan repayments split principal (reduces Loan Liability, NOT expense) and interest/fees (IS expense).
 *
 * Every AccountingResult guarantees sum(DEBIT) == sum(CREDIT).
 */
@Singleton
class AccountingEngine @Inject constructor() {

    companion object {
        const val NOMINAL_EXPENSE_ACCOUNT = "NOMINAL_EXPENSE"
        const val NOMINAL_INCOME_ACCOUNT = "NOMINAL_INCOME"
        const val NOMINAL_REFUND_ACCOUNT = "NOMINAL_REFUND"
        const val NOMINAL_LOAN_INTEREST_ACCOUNT = "NOMINAL_LOAN_INTEREST"
    }

    fun compute(
        draft: TransactionDraft,
        sourceAccountType: AccountType,
        destinationAccountType: AccountType? = null
    ): AccountingResult {
        require(draft.amountPaise > 0L) { "Transaction amount must be strictly positive paise." }

        val result = when (draft.type) {
            TransactionType.EXPENSE -> computeExpense(draft, sourceAccountType)
            TransactionType.INCOME -> computeIncome(draft, sourceAccountType)
            TransactionType.TRANSFER -> computeTransfer(draft, sourceAccountType, destinationAccountType)
            TransactionType.CASH_WITHDRAWAL -> computeCashWithdrawal(draft, sourceAccountType, destinationAccountType)
            TransactionType.CREDIT_CARD_REPAYMENT -> computeCreditCardRepayment(draft, sourceAccountType, destinationAccountType)
            TransactionType.REFUND -> computeRefund(draft, sourceAccountType)
            TransactionType.LOAN_REPAYMENT -> computeLoanRepayment(draft, sourceAccountType, destinationAccountType)
        }

        val totalDebits = result.postings.filter { it.direction == LedgerDirection.DEBIT }.sumOf { it.amountPaise }
        val totalCredits = result.postings.filter { it.direction == LedgerDirection.CREDIT }.sumOf { it.amountPaise }
        check(totalDebits == totalCredits) {
            "Double-entry invariant violated: debits=$totalDebits != credits=$totalCredits"
        }
        return result
    }

    private fun computeExpense(draft: TransactionDraft, sourceType: AccountType): AccountingResult {
        val creditKind = if (sourceType == AccountType.CREDIT_CARD) {
            LedgerAccountKind.LIABILITY
        } else {
            LedgerAccountKind.ASSET
        }
        // For Asset (Bank/Cash), spending decreases balance (-amount).
        // For Liability (Credit Card), spending increases outstanding debt (+amount stored as balancePaise).
        val sourceDelta = if (sourceType == AccountType.CREDIT_CARD) draft.amountPaise else -draft.amountPaise
        val postings = listOf(
            LedgerPosting(NOMINAL_EXPENSE_ACCOUNT, LedgerAccountKind.EXPENSE_NOMINAL, LedgerDirection.DEBIT, draft.amountPaise, true),
            LedgerPosting(draft.sourceAccountId, creditKind, LedgerDirection.CREDIT, draft.amountPaise, false)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = draft.amountPaise,
            sourceAccountDeltaPaise = sourceDelta,
            destinationAccountDeltaPaise = 0L
        )
    }

    private fun computeIncome(draft: TransactionDraft, sourceType: AccountType): AccountingResult {
        require(sourceType == AccountType.BANK || sourceType == AccountType.CASH) {
            "Income must be deposited into a Bank or Cash account."
        }
        val postings = listOf(
            LedgerPosting(draft.sourceAccountId, LedgerAccountKind.ASSET, LedgerDirection.DEBIT, draft.amountPaise, false),
            LedgerPosting(NOMINAL_INCOME_ACCOUNT, LedgerAccountKind.INCOME_NOMINAL, LedgerDirection.CREDIT, draft.amountPaise, false)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = 0L,
            sourceAccountDeltaPaise = draft.amountPaise,
            destinationAccountDeltaPaise = 0L
        )
    }

    private fun computeTransfer(
        draft: TransactionDraft,
        sourceType: AccountType,
        destType: AccountType?
    ): AccountingResult {
        val destId = requireNotNull(draft.destinationAccountId) { "Transfer requires destinationAccountId." }
        require(destId != draft.sourceAccountId) { "Source and destination accounts cannot be identical." }
        require(destType != null) { "Transfer requires destination account type." }
        val postings = listOf(
            LedgerPosting(destId, accountKindOf(destType), LedgerDirection.DEBIT, draft.amountPaise, false),
            LedgerPosting(draft.sourceAccountId, accountKindOf(sourceType), LedgerDirection.CREDIT, draft.amountPaise, false)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = 0L,
            sourceAccountDeltaPaise = -draft.amountPaise,
            destinationAccountDeltaPaise = draft.amountPaise
        )
    }

    private fun computeCashWithdrawal(
        draft: TransactionDraft,
        sourceType: AccountType,
        destType: AccountType?
    ): AccountingResult {
        val destId = requireNotNull(draft.destinationAccountId) { "Cash withdrawal requires a destination Cash wallet." }
        require(sourceType == AccountType.BANK) { "Cash withdrawal must originate from a Bank account." }
        require(destType == AccountType.CASH) { "Cash withdrawal destination must be a Cash wallet." }
        val postings = listOf(
            LedgerPosting(destId, LedgerAccountKind.ASSET, LedgerDirection.DEBIT, draft.amountPaise, false),
            LedgerPosting(draft.sourceAccountId, LedgerAccountKind.ASSET, LedgerDirection.CREDIT, draft.amountPaise, false)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = 0L,
            sourceAccountDeltaPaise = -draft.amountPaise,
            destinationAccountDeltaPaise = draft.amountPaise
        )
    }

    private fun computeCreditCardRepayment(
        draft: TransactionDraft,
        sourceType: AccountType,
        destType: AccountType?
    ): AccountingResult {
        val cardId = requireNotNull(draft.destinationAccountId) { "Credit card repayment requires destination card account." }
        require(sourceType == AccountType.BANK || sourceType == AccountType.CASH) {
            "Credit card repayment must be paid from Bank or Cash."
        }
        require(destType == AccountType.CREDIT_CARD) {
            "Destination account for credit card repayment must be a CREDIT_CARD."
        }
        // Paying down a liability debits the liability (reducing outstanding debt by -amount)
        // and credits the bank/cash asset (reducing balance by -amount). Zero new expense.
        val postings = listOf(
            LedgerPosting(cardId, LedgerAccountKind.LIABILITY, LedgerDirection.DEBIT, draft.amountPaise, false),
            LedgerPosting(draft.sourceAccountId, LedgerAccountKind.ASSET, LedgerDirection.CREDIT, draft.amountPaise, false)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = 0L,
            sourceAccountDeltaPaise = -draft.amountPaise,
            destinationAccountDeltaPaise = -draft.amountPaise
        )
    }

    private fun computeRefund(draft: TransactionDraft, sourceType: AccountType): AccountingResult {
        // Refund reverses prior spending: netExpenseImpactPaise = -amountPaise.
        // If refunded to Bank/Cash, asset balance increases (+amount).
        // If refunded to Credit Card, outstanding card debt decreases (-amount).
        val accountDelta = if (sourceType == AccountType.CREDIT_CARD) -draft.amountPaise else draft.amountPaise
        val postings = listOf(
            LedgerPosting(draft.sourceAccountId, accountKindOf(sourceType), LedgerDirection.DEBIT, draft.amountPaise, false),
            LedgerPosting(NOMINAL_REFUND_ACCOUNT, LedgerAccountKind.REFUND_CONTRA_EXPENSE, LedgerDirection.CREDIT, draft.amountPaise, true)
        )
        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = -draft.amountPaise,
            sourceAccountDeltaPaise = accountDelta,
            destinationAccountDeltaPaise = 0L
        )
    }

    private fun computeLoanRepayment(
        draft: TransactionDraft,
        sourceType: AccountType,
        destType: AccountType?
    ): AccountingResult {
        val loanId = requireNotNull(draft.destinationAccountId) { "Loan repayment requires destination loan account." }
        require(sourceType == AccountType.BANK || sourceType == AccountType.CASH) {
            "Loan repayment must be paid from Bank or Cash."
        }
        require(destType == AccountType.LOAN) { "Destination must be a LOAN account." }

        val principal = draft.principalAmountPaise
        val interestAndFees = draft.interestAndFeesPaise
        require(principal >= 0L && interestAndFees >= 0L) { "Principal and interest/fees must be non-negative." }
        require(principal + interestAndFees == draft.amountPaise) {
            "Principal ($principal) + interest/fees ($interestAndFees) must equal total amount (${draft.amountPaise})."
        }

        val postings = buildList {
            if (principal > 0L) {
                add(LedgerPosting(loanId, LedgerAccountKind.LIABILITY, LedgerDirection.DEBIT, principal, false))
            }
            if (interestAndFees > 0L) {
                add(LedgerPosting(NOMINAL_LOAN_INTEREST_ACCOUNT, LedgerAccountKind.EXPENSE_NOMINAL, LedgerDirection.DEBIT, interestAndFees, true))
            }
            add(LedgerPosting(draft.sourceAccountId, LedgerAccountKind.ASSET, LedgerDirection.CREDIT, draft.amountPaise, false))
        }

        return AccountingResult(
            postings = postings,
            netExpenseImpactPaise = interestAndFees,
            sourceAccountDeltaPaise = -draft.amountPaise,
            destinationAccountDeltaPaise = -principal
        )
    }

    private fun accountKindOf(type: AccountType): LedgerAccountKind = when (type) {
        AccountType.CASH, AccountType.BANK -> LedgerAccountKind.ASSET
        AccountType.CREDIT_CARD, AccountType.LOAN -> LedgerAccountKind.LIABILITY
    }
}
