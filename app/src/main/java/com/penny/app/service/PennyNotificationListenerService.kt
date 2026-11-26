package com.penny.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.penny.app.data.repository.PennyRepository
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.parser.TransactionParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Listens to notifications from user-selected bank and UPI apps.
 * Parses amount/merchant/account hint strictly in-memory and discards raw text immediately.
 */
@AndroidEntryPoint
class PennyNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var parser: TransactionParser
    @Inject lateinit var repository: PennyRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        serviceScope.launch {
            val settings = repository.observeSettings().first()
            if (!settings.notificationCaptureEnabled) return@launch

            val allowedPackages = settings.enabledNotificationPackagesCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
                .ifEmpty { TransactionParser.SUPPORTED_PACKAGES }

            if (pkg !in allowedPackages) return@launch

            val candidate = parser.parse(
                title = title,
                body = text,
                sourcePackage = pkg,
                timestampEpochMillis = postTime,
                source = DetectionSource.NOTIFICATION
            ) ?: return@launch

            repository.ingestDetectedCandidate(candidate)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
