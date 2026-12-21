package com.biobeat.run.platform

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
actual fun ApplySystemBars(isDarkTheme: Boolean, headerIsDark: Boolean, followSystem: Boolean) {
    // followSystem is resolved by commonMain before this call; icon appearance uses the active theme.
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !headerIsDark
        controller.isAppearanceLightNavigationBars = !isDarkTheme
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = if (isDarkTheme) 0xFF0B1220.toInt() else 0xFFFFFFFF.toInt()
    }
}
