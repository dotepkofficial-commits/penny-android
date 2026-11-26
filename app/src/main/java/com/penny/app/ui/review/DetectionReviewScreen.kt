package com.penny.app.ui.review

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
import androidx.compose.material3.OutlinedButton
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
fun DetectionReviewScreen(viewModel: DetectionReviewViewModel = hiltViewModel()) {
    val events by viewModel.pendingEvents.collectAsState()
    var pastedAlert by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Detected Transactions", style = MaterialTheme.typography.headlineSmall) }

        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste Bank/UPI Alert (Offline Parser)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = pastedAlert,
                        onValueChange = { pastedAlert = it },
                        label = { Text("Paste SMS or notification text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            viewModel.parsePastedAlert(pastedAlert)
                            pastedAlert = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Parse & Queue") }
                }
            }
        }

        if (events.isEmpty()) {
            item { Text("No pending detections to review.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(events, key = { it.id }) { event ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${event.merchant} • ${MoneyUtils.formatInr(event.amountPaise)}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Source: ${event.source.name} • Confidence: ${(event.confidenceScore * 100).toInt()}% • Acct: ${event.accountHint ?: "—"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.approve(event.id) }, modifier = Modifier.weight(1f)) {
                                Text("Approve")
                            }
                            OutlinedButton(onClick = { viewModel.ignore(event.id) }, modifier = Modifier.weight(1f)) {
                                Text("Ignore")
                            }
                        }
                    }
                }
            }
        }
    }
}
