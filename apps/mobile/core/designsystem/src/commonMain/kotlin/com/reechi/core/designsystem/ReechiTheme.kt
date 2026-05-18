package com.reechi.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Reechi design tokens. Two themes:
 *   - Light: pastel default
 *   - Night Live: dark with neon accents (used during voice rooms / games)
 *
 * Use [LocalDataSaver] to short-circuit expensive UI when data saver is on.
 */
@Composable
fun ReechiTheme(
    dark: Boolean = false,
    dataSaver: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = if (dark) ReechiDarkScheme else ReechiLightScheme

    CompositionLocalProvider(
        LocalDataSaver provides dataSaver,
        LocalReechiSpacing provides ReechiSpacing,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ReechiTypography,
            shapes = ReechiShapes,
            content = content,
        )
    }
}

private val ReechiLightScheme = lightColorScheme(
    primary = ReechiColors.Coral500,
    onPrimary = ReechiColors.White,
    secondary = ReechiColors.Indigo500,
    background = ReechiColors.Cream50,
    surface = ReechiColors.White,
    error = ReechiColors.Red500,
)

private val ReechiDarkScheme = darkColorScheme(
    primary = ReechiColors.Coral400,
    onPrimary = ReechiColors.Black,
    secondary = ReechiColors.Indigo300,
    background = ReechiColors.Ink900,
    surface = ReechiColors.Ink800,
    error = ReechiColors.Red300,
)

val LocalDataSaver = staticCompositionLocalOf { false }
