package com.biobeat.run.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS uses the in-app top back button; system swipe is handled by the host.
}
