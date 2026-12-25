package com.chesscoach.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.i18n.stringsFor
import com.chesscoach.app.ui.ChessCoachApp
import com.chesscoach.app.ui.theme.ChessCoachTheme
import com.chesscoach.core.data.settings.AppSettings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ChessCoachApplication).container
        setContent {
            val loadedSettings by container.settingsRepository.settingsFlow.collectAsState(initial = null)
            val settings = loadedSettings ?: AppSettings()
            CompositionLocalProvider(LocalStrings provides stringsFor(settings.language)) {
                ChessCoachTheme(themeMode = settings.themeMode) {
                    ChessCoachApp(
                        container = container,
                        settings = settings,
                        settingsLoaded = loadedSettings != null
                    )
                }
            }
        }
    }
}
