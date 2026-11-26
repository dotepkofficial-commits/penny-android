package com.penny.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.penny.app.data.repository.PennyRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores the floating spending bubble after device reboot ONLY if the user
 * explicitly enabled it and overlay permission is still granted.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: PennyRepository

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = repository.observeSettings().first()
                if (settings.overlayEnabled && Settings.canDrawOverlays(context)) {
                    FloatingBubbleService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
