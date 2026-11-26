package com.penny.app.ui.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.penny.app.domain.util.MoneyUtils

@Composable
fun BudgetScreen(viewModel: BudgetViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var monthlyInput by remember(state.budget) {
        mutableStateOf(state.budget?.let { (it.monthlyBudgetPaise / 100L).toString() } ?: "")
    }
    var billsInput by remember(state.budget) {
        mutableStateOf(state.budget?.let { (it.plannedBillsPaise / 100L).toString() } ?: "0")
    }
    var overrideInput by remember(state.budget) {
        mutableStateOf(state.budget?.overrideBudgetPaise?.let { (it / 100L).toString() } ?: "")
    }
    var billTitle by remember { mutableStateOf("") }
    var billAmount by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Budget • ${state.yearMonth}", style = MaterialTheme.typography.headlineSmall) }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Eligible Monthly Budget: ${MoneyUtils.formatInr(state.adaptiveTarget.eligibleMonthlyBudgetPaise)}")
                    Text("Remaining Now: ${MoneyUtils.formatInr(state.adaptiveTarget.remainingBudgetNowPaise)}")
                    Text("Today's Adaptive Target: ${MoneyUtils.formatInr(state.adaptiveTarget.todayTargetPaise)}")
                    Text("Tomorrow's Projected Target: ${MoneyUtils.formatInr(state.adaptiveTarget.tomorrowProjectedTargetPaise)}")
                    Text("Remaining Days: ${state.adaptiveTarget.remainingDaysIncludingToday}")
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Configure Monthly Budget", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = monthlyInput, onValueChange = { monthlyInput = it }, label = { Text("Monthly Budget (₹)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = billsInput, onValueChange = { billsInput = it }, label = { Text("Planned Fixed Bills (₹)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = overrideInput, onValueChange = { overrideInput = it }, label = { Text("One-off Month Override (₹, optional)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.saveMonthlyBudget(monthlyInput, billsInput, overrideInput) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Budget") }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Planned Recurring Bills", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = billTitle, onValueChange = { billTitle = it }, label = { Text("Bill Name") }, modifier = Modifier.weight(1.3f))
                        OutlinedTextField(value = billAmount, onValueChange = { billAmount = it }, label = { Text("₹") }, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            viewModel.addRecurringBill(billTitle, billAmount, 5)
                            billTitle = ""
                            billAmount = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Planned Bill") }
                }
            }
        }

        items(state.recurringBills, key = { it.id }) { bill ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${bill.title} (Day ${bill.dueDayOfMonth})")
                Text(MoneyUtils.formatInr(bill.amountPaise))
            }
        }
    }
}
