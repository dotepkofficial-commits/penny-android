package com.penny.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.penny.app.domain.util.MoneyUtils
import com.penny.app.ui.theme.PennyColors

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Analytics", style = MaterialTheme.typography.headlineSmall) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = state.period == p,
                        onClick = { viewModel.selectPeriod(p) },
                        label = { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Total Net Spending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(MoneyUtils.formatInr(state.totalSpentPaise), style = MaterialTheme.typography.displaySmall)
                    val delta = state.totalSpentPaise - state.previousPeriodSpentPaise
                    Text(
                        text = "vs Previous Period: ${MoneyUtils.formatInr(delta, showSign = true)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (delta > 0L) PennyColors.WarningAmber else PennyColors.SafeGreen
                    )
                    Text(
                        text = "Avg Daily: ${MoneyUtils.formatInr(state.averageDailyPaise)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Highest Day", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            state.highestDay?.let { MoneyUtils.formatInr(it.totalPaise, includePaise = false) } ?: "—",
                            style = MaterialTheme.typography.titleMedium,
                            color = PennyColors.OverspendRed
                        )
                        Text(state.highestDay?.dateIso ?: "No spend", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Lowest Active Day", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            state.lowestDay?.let { MoneyUtils.formatInr(it.totalPaise, includePaise = false) } ?: "—",
                            style = MaterialTheme.typography.titleMedium,
                            color = PennyColors.SafeGreen
                        )
                        Text(state.lowestDay?.dateIso ?: "No spend", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item { Text("Category Breakdown", style = MaterialTheme.typography.titleMedium) }
        if (state.categoryBreakdown.isEmpty()) {
            item { Text("No expense data in this period.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(state.categoryBreakdown) { row ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.categoryName, fontWeight = FontWeight.Medium)
                        Text(MoneyUtils.formatInr(row.totalPaise))
                    }
                    LinearProgressIndicator(
                        progress = { row.shareFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        item { Text("Spending Calendar", style = MaterialTheme.typography.titleMedium) }
        items(state.calendarDailyTotals.entries.sortedByDescending { it.key }) { (date, sum) ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(date, style = MaterialTheme.typography.bodyMedium)
                Text(MoneyUtils.formatInr(sum), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
