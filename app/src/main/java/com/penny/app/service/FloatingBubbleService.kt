package com.penny.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.penny.app.MainActivity
import com.penny.app.R
import com.penny.app.data.repository.PennyRepository
import com.penny.app.ui.overlay.OverlayBubbleContent
import com.penny.app.ui.overlay.OverlayBubbleUiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Foreground service hosting PENNY's draggable floating overlay bubble via Android WindowManager.
 * Verifies Settings.canDrawOverlays() before attaching; gracefully stops if revoked.
 */
@AndroidEntryPoint
class FloatingBubbleService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        private const val CHANNEL_ID = "penny_floating_bubble"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBubbleService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }

    @Inject lateinit var repository: PennyRepository

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val uiState = MutableStateFlow(OverlayBubbleUiState())

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildForegroundNotification())

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        attachBubbleOverlay()
        observeSpendingData()
    }

    private fun attachBubbleOverlay() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 280
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setContent {
                val state by uiState.collectAsState()
                OverlayBubbleContent(
                    state = state,
                    onToggleExpand = {
                        uiState.value = uiState.value.copy(isExpanded = !uiState.value.isExpanded)
                    },
                    onDrag = { dx, dy ->
                        val p = layoutParams ?: return@OverlayBubbleContent
                        p.x += dx.roundToInt()
                        p.y += dy.roundToInt()
                        runCatching { windowManager.updateViewLayout(this, p) }
                    },
                    onOpenApp = {
                        val openIntent = Intent(this@FloatingBubbleService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(openIntent)
                    }
                )
            }
        }
        overlayView = view
        runCatching { windowManager.addView(view, params) }
            .onFailure { stopSelf() }
    }

    private fun observeSpendingData() {
        serviceScope.launch {
            val today = LocalDate.now()
            val yesterday = today.minusDays(1)
            combine(
                repository.observeNetSpentForDate(yesterday),
                repository.observeNetSpentForDate(today),
                repository.observeTodayAdaptiveTarget(today)
            ) { yesterdaySpent, todaySpent, adaptive ->
                uiState.value.copy(
                    yesterdaySpentPaise = yesterdaySpent,
                    todaySpentPaise = todaySpent,
                    todayTargetPaise = adaptive.todayTargetPaise,
                    tomorrowTargetPaise = adaptive.tomorrowProjectedTargetPaise,
                    healthState = adaptive.healthState
                )
            }.collect { updated ->
                uiState.value = updated
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = getString(R.string.overlay_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("PENNY floating bubble active")
            .setContentText("Tap bubble to view Yesterday, Today & Tomorrow target")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        serviceScope.cancel()
    }
}
