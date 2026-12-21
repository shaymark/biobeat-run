package com.biobeat.run.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow

@Composable
actual fun ApplySystemBars(isDarkTheme: Boolean, headerIsDark: Boolean, followSystem: Boolean) {
    SideEffect {
        val style = when {
            followSystem -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            isDarkTheme -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
            else -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
        }
        val window = UIApplication.sharedApplication.keyWindow
            ?: UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow
        window?.overrideUserInterfaceStyle = style
        window?.rootViewController?.setNeedsStatusBarAppearanceUpdate()
    }
}
