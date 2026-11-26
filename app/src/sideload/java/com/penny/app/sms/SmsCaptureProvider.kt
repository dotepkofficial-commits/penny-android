package com.penny.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.parser.TransactionParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

object SmsCaptureProvider {
    const val IS_SUPPORTED: Boolean = true
    const val POLICY_EXPLANATION: String =
        "Sideload build supports optional runtime RECEIVE_SMS capture. SMS bodies are parsed in memory and never stored; duplicates with app notifications are automatically filtered."
}

@AndroidEntryPoint
class SmsTransactionReceiver : BroadcastReceiver() {

    @Inject lateinit var parser: TransactionParser
    @Inject lateinit var repository: PennyRepository

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.originatingAddress.orEmpty()
        val body = messages.joinToString("") { it.messageBody.orEmpty() }
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
        if (body.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = repository.observeSettings().first()
                if (!settings.smsCaptureOptIn) return@launch
                val candidate = parser.parse(
                    title = sender,
                    body = body,
                    sourcePackage = "sms:$sender",
                    timestampEpochMillis = timestamp,
                    source = DetectionSource.SMS
                ) ?: return@launch
                repository.ingestDetectedCandidate(candidate)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
