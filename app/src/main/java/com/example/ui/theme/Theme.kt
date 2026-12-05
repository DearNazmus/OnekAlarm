package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LavenderLightColorScheme = lightColorScheme(
    primary = LavenderPrimaryLight,
    onPrimary = LavenderOnPrimaryLight,
    primaryContainer = LavenderPrimaryContainerLight,
    onPrimaryContainer = LavenderOnPrimaryContainerLight,
    secondary = LavenderSecondaryLight,
    onSecondary = LavenderOnSecondaryLight,
    secondaryContainer = LavenderSecondaryContainerLight,
    onSecondaryContainer = LavenderOnSecondaryContainerLight,
    tertiary = LavenderTertiaryLight,
    onTertiary = LavenderOnTertiaryLight,
    tertiaryContainer = LavenderTertiaryContainerLight,
    onTertiaryContainer = LavenderOnTertiaryContainerLight,
    error = LavenderErrorLight,
    onError = LavenderOnErrorLight,
    errorContainer = LavenderErrorContainerLight,
    onErrorContainer = LavenderOnErrorContainerLight,
    background = LavenderBackgroundLight,
    onBackground = LavenderOnBackgroundLight,
    surface = LavenderSurfaceLight,
    onSurface = LavenderOnSurfaceLight,
    surfaceVariant = LavenderSurfaceVariantLight,
    onSurfaceVariant = LavenderOnSurfaceVariantLight,
    outline = LavenderOutlineLight,
    outlineVariant = LavenderOutlineVariantLight,
    surfaceContainerLowest = LavenderSurfaceContainerLowestLight,
    surfaceContainerLow = LavenderSurfaceContainerLowLight,
    surfaceContainer = LavenderSurfaceContainerLight,
    surfaceContainerHigh = LavenderSurfaceContainerHighLight,
    surfaceContainerHighest = LavenderSurfaceContainerHighestLight
)

private val LavenderDarkColorScheme = darkColorScheme(
    primary = LavenderPrimaryDark,
    onPrimary = LavenderOnPrimaryDark,
    primaryContainer = LavenderPrimaryContainerDark,
    onPrimaryContainer = LavenderOnPrimaryContainerDark,
    secondary = LavenderSecondaryDark,
    onSecondary = LavenderOnSecondaryDark,
    secondaryContainer = LavenderSecondaryContainerDark,
    onSecondaryContainer = LavenderOnSecondaryContainerDark,
    tertiary = LavenderTertiaryDark,
    onTertiary = LavenderOnTertiaryDark,
    tertiaryContainer = LavenderTertiaryContainerDark,
    onTertiaryContainer = LavenderOnTertiaryContainerDark,
    error = LavenderErrorDark,
    onError = LavenderOnErrorDark,
    errorContainer = LavenderErrorContainerDark,
    onErrorContainer = LavenderOnErrorContainerDark,
    background = LavenderBackgroundDark,
    onBackground = LavenderOnBackgroundDark,
    surface = LavenderSurfaceDark,
    onSurface = LavenderOnSurfaceDark,
    surfaceVariant = LavenderSurfaceVariantDark,
    onSurfaceVariant = LavenderOnSurfaceVariantDark,
    outline = LavenderOutlineDark,
    outlineVariant = LavenderOutlineVariantDark,
    surfaceContainerLowest = LavenderSurfaceContainerLowestDark,
    surfaceContainerLow = LavenderSurfaceContainerLowDark,
    surfaceContainer = LavenderSurfaceContainerDark,
    surfaceContainerHigh = LavenderSurfaceContainerHighDark,
    surfaceContainerHighest = LavenderSurfaceContainerHighestDark
)

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun IZOnekAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LavenderDarkColorScheme else LavenderLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ExpressiveShapes,
        content = content
    )
}

@Composable
fun OnekAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    IZOnekAlarmTheme(darkTheme = darkTheme, content = content)
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    IZOnekAlarmTheme(darkTheme = darkTheme, content = content)
}
