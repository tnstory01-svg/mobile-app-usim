package com.tnstory.mobileappusim.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class SemanticStatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successAccent: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val warningAccent: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val infoAccent: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val errorAccent: Color,
)

private val LightSemanticColors = SemanticStatusColors(
    successContainer = Color(0xFFDFF4EA),
    onSuccessContainer = Color(0xFF0A472C),
    successAccent = Color(0xFF0E6B42),
    warningContainer = Color(0xFFFFF1D6),
    onWarningContainer = Color(0xFF5C3A00),
    warningAccent = Color(0xFF9C6000),
    infoContainer = Color(0xFFE0F2F7),
    onInfoContainer = Color(0xFF003B48),
    infoAccent = Color(0xFF005B6E),
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF6B1414),
    errorAccent = Color(0xFFB3261E),
)

private val DarkSemanticColors = SemanticStatusColors(
    successContainer = Color(0xFF123828),
    onSuccessContainer = Color(0xFFB4F0D2),
    successAccent = Color(0xFF6ADBA6),
    warningContainer = Color(0xFF422C05),
    onWarningContainer = Color(0xFFFFE0A3),
    warningAccent = Color(0xFFFFC15E),
    infoContainer = Color(0xFF0A323D),
    onInfoContainer = Color(0xFFBDEEFF),
    infoAccent = Color(0xFF6CD4EE),
    errorContainer = Color(0xFF4C1717),
    onErrorContainer = Color(0xFFFFCFCF),
    errorAccent = Color(0xFFFF8982),
)

val LocalSemanticStatusColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF005B6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC4ECFA),
    onPrimaryContainer = Color(0xFF001F27),
    secondary = Color(0xFF2B6359),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCECE5),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF6B4E00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDF9B),
    onTertiaryContainer = Color(0xFF241A00),
    background = Color(0xFFF6F9FA),
    onBackground = Color(0xFF141D20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141D20),
    surfaceVariant = Color(0xFFE7EFF1),
    onSurfaceVariant = Color(0xFF3E4C50),
    outline = Color(0xFF637378),
    outlineVariant = Color(0xFFC4D1D5),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF6B1414),
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF6CD4EE),
    onPrimary = Color(0xFF003642),
    primaryContainer = Color(0xFF004D5E),
    onPrimaryContainer = Color(0xFFC4ECFA),
    secondary = Color(0xFF8CD5C8),
    onSecondary = Color(0xFF003730),
    secondaryContainer = Color(0xFF1A4F46),
    onSecondaryContainer = Color(0xFFCCECE5),
    tertiary = Color(0xFFF0C25B),
    onTertiary = Color(0xFF3D2C00),
    tertiaryContainer = Color(0xFF563F00),
    onTertiaryContainer = Color(0xFFFFDF9B),
    background = Color(0xFF0F1618),
    onBackground = Color(0xFFE3ECEE),
    surface = Color(0xFF161F22),
    onSurface = Color(0xFFE3ECEE),
    surfaceVariant = Color(0xFF263337),
    onSurfaceVariant = Color(0xFFC1CFD3),
    outline = Color(0xFF89999E),
    outlineVariant = Color(0xFF3A494E),
    error = Color(0xFFFF8982),
    onError = Color(0xFF5A0A0A),
    errorContainer = Color(0xFF4C1717),
    onErrorContainer = Color(0xFFFFCFCF),
)

// Generous line heights (~1.45x) tailored for Korean readability and up to 200% font scaling.
private val UsimTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun UsimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticStatusColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UsimTypography,
            content = content,
        )
    }
}
