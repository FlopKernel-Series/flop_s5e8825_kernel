package me.weishu.kernelsu.ui.coui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.theme.CouiPresets

val CouiShapes = androidx.compose.material3.Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * The Material theme mirror of COUI's own preset palette, so components that still read the
 * Material scheme on a COUI page (icons, dialogs, not-yet-migrated screens) share the same
 * materials instead of the Material ones.
 */
fun nativeCouiColorScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    val colors = if (dark) CouiPresets.Dark else CouiPresets.Light
    val inverse = if (dark) CouiPresets.Light else CouiPresets.Dark
    val card = colors.card.compositeOver(colors.background)
    val accentContainer = colors.accent.copy(alpha = 0.12f).compositeOver(card)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val errorColor = CouiDialogDefaults.colors(dark).destructive
    val scheme = base.withCouiSurfaces(dark, amoled).copy(
        primary = colors.accentOnSurface,
        onPrimary = colors.onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = colors.onSurface,
        inversePrimary = inverse.accentOnSurface,
        secondary = colors.onSurfaceVariant,
        onSecondary = colors.surface,
        tertiary = colors.accentOnSurface,
        onTertiary = colors.onAccent,
        tertiaryContainer = accentContainer,
        onTertiaryContainer = colors.onSurface,
        primaryFixed = accentContainer,
        primaryFixedDim = colors.accent,
        onPrimaryFixed = colors.onSurface,
        onPrimaryFixedVariant = colors.onSurfaceVariant,
        secondaryFixed = colors.container,
        secondaryFixedDim = card,
        onSecondaryFixed = colors.onSurface,
        onSecondaryFixedVariant = colors.onSurfaceVariant,
        tertiaryFixed = accentContainer,
        tertiaryFixedDim = colors.accent,
        onTertiaryFixed = colors.onSurface,
        onTertiaryFixedVariant = colors.onSurfaceVariant,
        error = errorColor,
        onError = Color.White,
        errorContainer = errorColor.copy(alpha = 0.12f).compositeOver(card),
        onErrorContainer = errorColor,
    )
    if (!dark || !amoled) return scheme
    return scheme.copy(
        background = Color.Black,
        onBackground = colors.onSurface,
        surface = colors.surface,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = card,
        surfaceContainer = card,
    )
}

private fun ColorScheme.withCouiSurfaces(dark: Boolean, amoled: Boolean): ColorScheme {
    val colors = if (dark) CouiPresets.Dark else CouiPresets.Light
    val inverse = if (dark) CouiPresets.Light else CouiPresets.Dark
    val card = colors.card.compositeOver(colors.background)
    val errorColor = CouiDialogDefaults.colors(dark).destructive
    return copy(
        secondaryContainer = colors.container,
        onSecondaryContainer = colors.onSurface,
        background = if (dark && amoled) Color.Black else colors.background,
        onBackground = colors.onSurface,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.container,
        onSurfaceVariant = colors.onSurfaceVariant,
        surfaceTint = Color.Transparent,
        inverseSurface = inverse.surface,
        inverseOnSurface = inverse.onSurface,
        error = errorColor,
        onError = Color.White,
        errorContainer = errorColor.copy(alpha = 0.12f).compositeOver(card),
        onErrorContainer = errorColor,
        outline = colors.onSurfaceVariant,
        outlineVariant = colors.outlineVariant,
        surfaceDim = if (dark && amoled) Color.Black else colors.background,
        surfaceBright = card,
        surfaceContainerLowest = if (dark && amoled) Color.Black else colors.background,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = colors.surface,
        surfaceContainerHighest = colors.container,
    )
}
