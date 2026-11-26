package com.penny.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.penny.app.data.local.entity.AppSettingsEntity
import com.penny.app.data.repository.PennyRepository
import com.penny.app.data.security.AppLockManager
import com.penny.app.data.security.BackupCryptoManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: PennyRepository,
    private val appLockManager: AppLockManager,
    private val backupCryptoManager: BackupCryptoManager
) : ViewModel() {

    val settings: StateFlow<AppSettingsEntity> = repository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettingsEntity())

    val statusMessage = MutableStateFlow<String?>(null)

    fun setThemeMode(mode: String) {
        viewModelScope.launch { repository.updateSettings { it.copy(themeMode = mode) } }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(overlayEnabled = enabled) } }
    }

    fun setNotificationCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(notificationCaptureEnabled = enabled) } }
    }

    fun setSmsOptIn(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(smsCaptureOptIn = enabled) } }
    }

    fun configurePinLock(pin: String) {
        runCatching { appLockManager.createSaltedPinHash(pin) }
            .onSuccess { (hash, salt) ->
                viewModelScope.launch {
                    repository.updateSettings {
                        it.copy(appLockEnabled = true, pinHashSha256 = hash, pinSaltHex = salt)
                    }
                    statusMessage.value = "PIN lock enabled."
                }
            }
            .onFailure { statusMessage.value = it.message }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(appLockEnabled = false, biometricLockEnabled = false) }
            statusMessage.value = "App lock disabled."
        }
    }

    fun generateEncryptedBackupPreview(passphrase: String) {
        if (passphrase.length < 6) {
            statusMessage.value = "Passphrase must be at least 6 characters."
            return
        }
        viewModelScope.launch {
            val csv = repository.exportTransactionsCsv()
            val encrypted = backupCryptoManager.encryptPortableBackup(csv, passphrase.toCharArray())
            statusMessage.value = "Encrypted AES-256-GCM backup ready (${encrypted.size} bytes)."
        }
    }
}
