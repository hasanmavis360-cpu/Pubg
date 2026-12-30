package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TacticalDarkColorScheme = darkColorScheme(
    primary = VoltCyan,
    onPrimary = ObsidianBg,
    primaryContainer = VoltCyanSoft,
    onPrimaryContainer = VoltCyan,
    secondary = RadarAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = RadarAmberSoft,
    onSecondaryContainer = RadarAmber,
    tertiary = LockEmerald,
    onTertiary = ObsidianBg,
    tertiaryContainer = LockEmeraldSoft,
    onTertiaryContainer = LockEmerald,
    error = SignalCoral,
    onError = ObsidianBg,
    errorContainer = SignalCoralSoft,
    onErrorContainer = SignalCoral,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = GunmetalContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = GunmetalContainer,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = ElevatedSlate,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.6f),
)

@Composable
fun TaktikHzTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
