package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
    darkColorScheme(
        primary = EmeraldPrimaryDark,
        onPrimary = EmeraldOnPrimaryDark,
        primaryContainer = EmeraldPrimaryContainerDark,
        onPrimaryContainer = EmeraldOnPrimaryContainerDark,
        secondary = MintSecondaryDark,
        onSecondary = MintOnSecondaryDark,
        secondaryContainer = MintSecondaryContainerDark,
        onSecondaryContainer = MintOnSecondaryContainerDark,
        tertiary = AmberTertiaryDark,
        onTertiary = AmberOnTertiaryDark,
        tertiaryContainer = AmberTertiaryContainerDark,
        onTertiaryContainer = AmberOnTertiaryContainerDark,
        error = CoralErrorDark,
        onError = CoralOnErrorDark,
        errorContainer = CoralErrorContainerDark,
        onErrorContainer = CoralOnErrorContainerDark,
        background = DarkBackground,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainer = DarkSurfaceVariant,
        surfaceContainerHigh = DarkSurfaceHigh,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = EmeraldPrimaryLight,
        onPrimary = EmeraldOnPrimaryLight,
        primaryContainer = EmeraldPrimaryContainerLight,
        onPrimaryContainer = EmeraldOnPrimaryContainerLight,
        secondary = MintSecondaryLight,
        onSecondary = MintOnSecondaryLight,
        secondaryContainer = MintSecondaryContainerLight,
        onSecondaryContainer = MintOnSecondaryContainerLight,
        tertiary = AmberTertiaryLight,
        onTertiary = AmberOnTertiaryLight,
        tertiaryContainer = AmberTertiaryContainerLight,
        onTertiaryContainer = AmberOnTertiaryContainerLight,
        error = CoralErrorLight,
        onError = CoralOnErrorLight,
        errorContainer = CoralErrorContainerLight,
        onErrorContainer = CoralOnErrorContainerLight,
        background = LightBackground,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainer = LightSurfaceVariant,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
    )

private val DailyThumbShapes =
    Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
    )

@Composable
fun DailyThumbTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DailyThumbTypography,
        shapes = DailyThumbShapes,
        content = content,
    )
}
