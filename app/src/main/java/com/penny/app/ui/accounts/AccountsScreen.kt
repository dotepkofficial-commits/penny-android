package com.penny.app.ui.accounts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.penny.app.domain.model.AccountType
import com.penny.app.domain.util.MoneyUtils
import com.penny.app.ui.theme.PennyColors

@Composable
fun AccountsScreen(viewModel: AccountsViewModel = hiltViewModel()) {
    val accounts by viewModel.accounts.collectAsState()
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var lastFour by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Accounts & Credit Cards", style = MaterialTheme.typography.headlineSmall) }

        items(accounts, key = { it.id }) { acc ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(acc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(acc.type.name.replace('_', ' '), style = MaterialTheme.typography.labelMedium)
                    }
                    if (acc.type == AccountType.CREDIT_CARD) {
                        Text("Outstanding Debt: ${MoneyUtils.formatInr(acc.balancePaise)}", color = PennyColors.WarningAmber)
                        Text("Credit Limit: ${MoneyUtils.formatInr(acc.creditLimitPaise)} • Available: ${MoneyUtils.formatInr(acc.availableCreditPaise)}")
                        Text(
                            "Statement Day: ${acc.statementDayOfMonth ?: "—"} • Due Day: ${acc.dueDayOfMonth ?: "—"} • Min Due: ${MoneyUtils.formatInr(acc.minimumDuePaise)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (acc.type == AccountType.LOAN) {
                        Text("Remaining Principal: ${MoneyUtils.formatInr(acc.balancePaise)}", color = PennyColors.WarningAmber)
                    } else {
                        Text("Balance: ${MoneyUtils.formatInr(acc.balancePaise)}", color = PennyColors.SafeGreen)
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Account / Card", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccountType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name.replace('_', ' ')) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Name") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = lastFour, onValueChange = { lastFour = it }, label = { Text("Last 4 Digits") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = balance,
                            onValueChange = { balance = it },
                            label = { Text(if (type == AccountType.CREDIT_CARD) "Outstanding (₹)" else "Balance (₹)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (type == AccountType.CREDIT_CARD) {
                        OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("Credit Limit (₹)") }, modifier = Modifier.fillMaxWidth())
                    }
                    Button(
                        onClick = {
                            viewModel.addAccount(name, type, "", lastFour, balance, limit, if (type == AccountType.CREDIT_CARD) 15 else null, if (type == AccountType.CREDIT_CARD) 5 else null)
                            name = ""
                            lastFour = ""
                            balance = ""
                            limit = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Account") }
                }
            }
        }
    }
}
