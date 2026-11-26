package com.penny.app.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.AccountEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.util.MoneyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val repository: PennyRepository
) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = repository.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addAccount(
        name: String,
        type: AccountType,
        institution: String,
        lastFour: String,
        balanceRupees: String,
        creditLimitRupees: String,
        statementDay: Int?,
        dueDay: Int?
    ) {
        if (name.isBlank()) return
        val bal = MoneyUtils.parseRupeesToPaise(balanceRupees) ?: 0L
        val limit = MoneyUtils.parseRupeesToPaise(creditLimitRupees) ?: 0L
        viewModelScope.launch {
            repository.saveAccount(
                AccountEntity(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    type = type,
                    institution = institution.trim(),
                    lastFourDigits = lastFour.trim().takeIf { it.length == 4 },
                    balancePaise = bal,
                    creditLimitPaise = limit,
                    statementDayOfMonth = statementDay,
                    dueDayOfMonth = dueDay
                )
            )
        }
    }
}
