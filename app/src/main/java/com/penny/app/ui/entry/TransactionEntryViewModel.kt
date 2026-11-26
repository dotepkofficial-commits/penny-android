package com.penny.app.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.AccountEntity
import com.penny.app.data.local.entity.CategoryEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.TransactionDraft
import com.penny.app.domain.model.TransactionType
import com.penny.app.domain.util.MoneyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class TransactionEntryUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val errorMessage: String? = null,
    val savedSuccessfully: Boolean = false
)

@HiltViewModel
class TransactionEntryViewModel @Inject constructor(
    private val repository: PennyRepository
) : ViewModel() {

    private val errorState = MutableStateFlow<String?>(null)
    private val savedState = MutableStateFlow(false)

    val uiState: StateFlow<TransactionEntryUiState> = combine(
        repository.observeAccounts(),
        repository.observeCategories(),
        errorState,
        savedState
    ) { accounts, categories, error, saved ->
        TransactionEntryUiState(accounts, categories, error, saved)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionEntryUiState())

    fun saveTransaction(
        type: TransactionType,
        amountInput: String,
        merchant: String,
        categoryId: String?,
        sourceAccountId: String,
        destinationAccountId: String?,
        principalInput: String,
        interestInput: String,
        date: LocalDate,
        time: LocalTime,
        notes: String
    ) {
        val amountPaise = MoneyUtils.parseRupeesToPaise(amountInput)
        if (amountPaise == null || amountPaise <= 0L) {
            errorState.value = "Enter a valid positive INR amount."
            return
        }

        val principalPaise = if (type == TransactionType.LOAN_REPAYMENT) {
            MoneyUtils.parseRupeesToPaise(principalInput) ?: 0L
        } else 0L
        val interestPaise = if (type == TransactionType.LOAN_REPAYMENT) {
            MoneyUtils.parseRupeesToPaise(interestInput) ?: 0L
        } else 0L

        val epochMillis = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        viewModelScope.launch {
            runCatching {
                repository.recordTransaction(
                    TransactionDraft(
                        type = type,
                        amountPaise = amountPaise,
                        timestampEpochMillis = epochMillis,
                        localDate = date,
                        merchant = merchant,
                        categoryId = categoryId,
                        sourceAccountId = sourceAccountId,
                        destinationAccountId = destinationAccountId,
                        principalAmountPaise = principalPaise,
                        interestAndFeesPaise = interestPaise,
                        notes = notes
                    )
                )
            }.onSuccess {
                errorState.value = null
                savedState.value = true
            }.onFailure { err ->
                errorState.value = err.message ?: "Could not save transaction."
            }
        }
    }
}
