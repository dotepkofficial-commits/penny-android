package com.penny.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.penny.app.data.local.entity.TransactionEntity
import com.penny.app.domain.model.BudgetHealthState
import com.penny.app.domain.util.MoneyUtils
import com.penny.app.ui.theme.PennyColors

@Composable
fun DashboardScreen(
    onOpenFullEntry: () -> Unit,
    onOpenReviewQueue: () -> Unit,
    onOpenBudget: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var quickAmount by remember { mutableStateOf("") }
    var quickMerchant by remember { mutableStateOf("") }

    val healthColor = when (state.adaptiveTarget.healthState) {
        BudgetHealthState.SAFE_GREEN -> PennyColors.SafeGreen
        BudgetHealthState.WARNING_AMBER -> PennyColors.WarningAmber
        BudgetHealthState.OVERSPENT_RED -> PennyColors.OverspendRed
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenFullEntry,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add transaction")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("PENNY", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Every rupee counts.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.pendingDetectionsCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(PennyColors.WarningAmber.copy(alpha = 0.16f))
                                .border(1.dp, PennyColors.WarningAmber, RoundedCornerShape(20.dp))
                                .clickable { onOpenReviewQueue() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = PennyColors.WarningAmber)
                            Spacer(Modifier.padding(3.dp))
                            Text(
                                "${state.pendingDetectionsCount} to review",
                                color = PennyColors.WarningAmber,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Hero Spending Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Today's Spending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = MoneyUtils.formatInr(state.todaySpentPaise),
                            style = MaterialTheme.typography.displaySmall,
                            color = healthColor
                        )
                        val progress = if (state.adaptiveTarget.todayTargetPaise > 0L) {
                            (state.todaySpentPaise.toFloat() / state.adaptiveTarget.todayTargetPaise.toFloat()).coerceIn(0f, 1f)
                        } else if (state.todaySpentPaise > 0L) 1f else 0f

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = healthColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricColumn("Daily Target", MoneyUtils.formatInr(state.adaptiveTarget.todayTargetPaise, includePaise = false))
                            MetricColumn("Remaining Month", MoneyUtils.formatInr(state.adaptiveTarget.remainingBudgetNowPaise, includePaise = false))
                            MetricColumn("Tomorrow Est.", MoneyUtils.formatInr(state.adaptiveTarget.tomorrowProjectedTargetPaise, includePaise = false))
                        }

                        if (state.adaptiveTarget.eligibleMonthlyBudgetPaise <= 0L) {
                            Text(
                                "Set a monthly budget to unlock adaptive daily targets ->",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { onOpenBudget() }
                            )
                        }
                    }
                }
            }

            // Inline Quick-Add Expense Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quick Add Expense", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quickAmount,
                                onValueChange = { quickAmount = it },
                                label = { Text("₹ Amount") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = quickMerchant,
                                onValueChange = { quickMerchant = it },
                                label = { Text("Merchant") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                        Button(
                            onClick = {
                                val paise = MoneyUtils.parseRupeesToPaise(quickAmount) ?: return@Button
                                val defaultAcc = state.accounts.firstOrNull()?.id ?: "acc_cash_default"
                                val defaultCat = state.categories.firstOrNull()?.id ?: "cat_other"
                                viewModel.quickAddExpense(paise, quickMerchant, defaultCat, defaultAcc)
                                quickAmount = ""
                                quickMerchant = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Record Expense")
                        }
                    }
                }
            }

            item {
                Text("Recent Transactions", style = MaterialTheme.typography.titleMedium)
            }

            if (state.recentTransactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No transactions recorded yet. Add your first expense above or tap +.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.recentTransactions, key = { it.id }) { tx ->
                    TransactionRowCard(tx)
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TransactionRowCard(tx: TransactionEntity) {
    val amountColor = when {
        tx.netExpenseImpactPaise > 0L -> MaterialTheme.colorScheme.onSurface
        tx.netExpenseImpactPaise < 0L -> PennyColors.SafeGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.merchant, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${tx.localDateIso} • ${tx.type.name.replace('_', ' ')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = MoneyUtils.formatInr(tx.amountPaise),
                style = MaterialTheme.typography.titleMedium,
                color = amountColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
