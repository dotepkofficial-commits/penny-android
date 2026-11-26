package com.penny.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.penny.app.service.FloatingBubbleService
import com.penny.app.sms.SmsCaptureProvider

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val status by viewModel.statusMessage.collectAsState()
    val hasOverlayPermission = Settings.canDrawOverlays(context)

    var pinInput by remember { mutableStateOf("") }
    var backupPassphrase by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Settings & Privacy", style = MaterialTheme.typography.headlineSmall) }

        // Theme
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DARK", "LIGHT", "SYSTEM").forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode) }
                            )
                        }
                    }
                }
            }
        }

        // Floating Bubble
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Floating Spending Bubble", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = settings.overlayEnabled && hasOverlayPermission,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasOverlayPermission) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                } else {
                                    viewModel.setOverlayEnabled(enabled)
                                    if (enabled) FloatingBubbleService.start(context) else FloatingBubbleService.stop(context)
                                }
                            }
                        )
                    }
                    Text(
                        if (hasOverlayPermission) {
                            "Overlay permission granted. Android battery savers may pause overlays when idle; exempt PENNY in Battery settings if needed."
                        } else {
                            "Requires 'Display over other apps' permission. PENNY works fully without it via the in-app dashboard."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Notification & Policy-Compliant SMS Capture
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bank/UPI Notification Capture", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = settings.notificationCaptureEnabled,
                            onCheckedChange = { viewModel.setNotificationCaptureEnabled(it) }
                        )
                    }
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open Android Notification Access Settings") }

                    Text(
                        "Privacy guarantee: PENNY parses notifications strictly in memory and never stores raw message bodies or OTPs.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (SmsCaptureProvider.IS_SUPPORTED) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Optional SMS Capture (Sideload)")
                            Switch(checked = settings.smsCaptureOptIn, onCheckedChange = { viewModel.setSmsOptIn(it) })
                        }
                    }
                    Text(
                        SmsCaptureProvider.POLICY_EXPLANATION,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Security & Encrypted Backup
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Lock & Encrypted Backup", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = { Text("Set 4–8 digit PIN") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.configurePinLock(pinInput); pinInput = "" }, modifier = Modifier.weight(1f)) {
                            Text("Enable PIN")
                        }
                        OutlinedButton(onClick = { viewModel.disableAppLock() }, modifier = Modifier.weight(1f)) {
                            Text("Disable Lock")
                        }
                    }
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = { Text("Backup Encryption Passphrase") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.generateEncryptedBackupPreview(backupPassphrase) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Create AES-256-GCM Encrypted Backup") }
                    status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    }
}
