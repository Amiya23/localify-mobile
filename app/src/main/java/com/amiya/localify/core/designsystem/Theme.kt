package com.amiya.localify.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Localify Material 3 dark color scheme — red/black identity.
 * No gradients, no emojis.
 */
private val DarkColorScheme = darkColorScheme(
    // Background
    background = LocalifyColors.BackgroundPrimary,
    surface = LocalifyColors.Surface,
    surfaceContainerLow = LocalifyColors.Surface,
    surfaceContainer = LocalifyColors.Surface,
    surfaceContainerHigh = LocalifyColors.SurfaceElevated,
    surfaceContainerHighest = LocalifyColors.SurfaceElevated,

    // Primary (Red)
    primary = LocalifyColors.PrimaryRed,
    onPrimary = Color.White,
    primaryContainer = LocalifyColors.PrimaryRedSoft,
    onPrimaryContainer = Color.White,

    // Secondary (Muted red)
    secondary = LocalifyColors.PrimaryRedSoft,
    onSecondary = Color.White,
    secondaryContainer = LocalifyColors.PrimaryRedSoft.copy(alpha = 0.2f),
    onSecondaryContainer = Color.White,

    // Tertiary (not used prominently)
    tertiary = LocalifyColors.PrimaryRed.copy(alpha = 0.8f),
    onTertiary = Color.White,
    tertiaryContainer = LocalifyColors.PrimaryRed.copy(alpha = 0.15f),
    onTertiaryContainer = Color.White,

    // Error
    error = LocalifyColors.Error,
    onError = Color.White,
    errorContainer = LocalifyColors.Error.copy(alpha = 0.2f),
    onErrorContainer = Color.White,

    // Outline/Divider
    outline = LocalifyColors.Divider,
    outlineVariant = LocalifyColors.Divider.copy(alpha = 0.5f),

    // Surface tint (not used)
    surfaceTint = Color.Transparent,

    // Inverse
    inverseSurface = LocalifyColors.BackgroundSecondary,
    inverseOnSurface = LocalifyColors.TextPrimary,
    inversePrimary = LocalifyColors.PrimaryRed
)

/**
 * LocalifyTheme — entry point for the design system.
 *
 * Dark only, always: DESIGN.md §2 defines a red/black identity with no light variant, so
 * there is no `darkTheme` switch to pass. The window theme in res/values/themes.xml is
 * pinned to the same background so the first frame cannot flash white.
 */
@Composable
fun LocalifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = LocalifyTypography.typography,
        shapes = LocalifyShapes.shapes,
        content = content
    )
}
