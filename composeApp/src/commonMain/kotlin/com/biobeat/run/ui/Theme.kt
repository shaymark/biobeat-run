package com.biobeat.run.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.biobeat.run.generated.resources.Res
import com.biobeat.run.generated.resources.heebo_regular
import org.jetbrains.compose.resources.Font

val Navy = Color(0xFF1E293B)
val NavyDeep = Color(0xFF0F172A)
val Cyan = Color(0xFF0099BC)
val Amber = Color(0xFFD97706)
val Green = Color(0xFF16A34A)
val StopRed = Color(0xFFDC2626)
val Ice = Color(0xFFF8FAFC)
val CardIce = Color(0xFFFFFFFF)
val SoftBlue = Color(0xFF7DD3FC)
val IndigoCalm = Color(0xFF6366F1)
val WalkGreenSoft = Color(0xFFE8F8E4)
val RunCyanSoft = Color(0xFFE0F7FC)
val TextMuted = Color(0xFF334155)
val BorderSubtle = Color(0xFFE2E8F0)

@Composable
fun heeboFamily(): FontFamily {
    val regular = Font(Res.font.heebo_regular, FontWeight.Normal)
    val medium = Font(Res.font.heebo_regular, FontWeight.Medium)
    val bold = Font(Res.font.heebo_regular, FontWeight.Bold)
    return remember(regular, medium, bold) { FontFamily(regular, medium, bold) }
}

@Composable
fun BiobeatTheme(content: @Composable () -> Unit) {
    val family = heeboFamily()
    val typography = Typography(
        displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 40.sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 28.sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    )
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Cyan,
            onPrimary = Color.White,
            secondary = Amber,
            tertiary = Green,
            background = Ice,
            surface = CardIce,
            onBackground = NavyDeep,
            onSurface = NavyDeep,
            primaryContainer = RunCyanSoft,
            secondaryContainer = Color(0xFFFFF4D6),
        ),
        typography = typography,
        content = content,
    )
}
