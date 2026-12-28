package com.biobeat.run.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Platform WebView that loads the shared stretching page.
 *
 * [reloadToken] changes force a fresh load (used by Retry).
 */
@Composable
expect fun StretchWebView(
    url: String,
    reloadToken: Int,
    backgroundColorArgb: Int,
    modifier: Modifier = Modifier,
    onLoadingChange: (Boolean) -> Unit,
    onError: () -> Unit,
)
