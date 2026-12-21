package com.biobeat.run

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.ComposeUIViewController
import com.biobeat.run.ui.BiobeatRunApp

fun MainViewController() = ComposeUIViewController {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BiobeatRunApp()
    }
}
