package com.penny.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.penny.app.data.repository.PennyRepository
import com.penny.app.ui.navigation.PennyAppRoot
import com.penny.app.ui.theme.PennyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var repository: PennyRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by repository.observeSettings().collectAsState(
                initial = com.penny.app.data.local.entity.AppSettingsEntity()
            )
            PennyTheme(themeMode = settings.themeMode) {
                PennyAppRoot()
            }
        }
    }
}
