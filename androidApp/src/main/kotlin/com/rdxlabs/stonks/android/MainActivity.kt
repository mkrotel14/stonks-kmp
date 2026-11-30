package com.rdxlabs.stonks.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rdxlabs.stonks.android.design.StonksColors
import com.rdxlabs.stonks.android.design.StonksTheme
import com.rdxlabs.stonks.feature.settings.preferences.domain.model.Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        setContent {
            val container = (application as StonksApplication).container
            val preferences by container.clientPreferences.collectAsStateWithLifecycle()
            val darkTheme = when (preferences.appearance.theme) {
                Theme.DARK -> true
                Theme.LIGHT -> false
                Theme.SYSTEM -> isSystemInDarkTheme()
            }
            val accent = remember(preferences.appearance.accent.value) {
                parseAccent(preferences.appearance.accent.value)
            }
            StonksTheme(darkTheme = darkTheme, accent = accent) {
                AppRoot(container)
            }
        }
    }

    private fun parseAccent(hex: String): Color =
        runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }
            .getOrDefault(StonksColors.Accent)
}
