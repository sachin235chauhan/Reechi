package app.reechi.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Local providers expose the bespoke Reechi tokens to every Composable. */
val LocalReechiColors = staticCompositionLocalOf<ReechiColors> {
    error("ReechiTheme not applied")
}

object ReechiTheme {
    val colors: ReechiColors
        @Composable @ReadOnlyComposable
        get() = LocalReechiColors.current
}

@Composable
fun ReechiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val tokens = if (darkTheme) ReechiColorsDark else ReechiColorsLight

    val materialColors = if (darkTheme) {
        darkColorScheme(
            primary    = tokens.brandSaffron,
            secondary  = tokens.brandIndigo,
            background = tokens.roomBg,
            surface    = tokens.surface,
            error      = tokens.danger,
            onSurface  = tokens.onSurface,
            onPrimary  = tokens.onSurface,
        )
    } else {
        lightColorScheme(
            primary    = tokens.brandSaffron,
            secondary  = tokens.brandIndigo,
            background = tokens.surface,
            surface    = tokens.surfaceElevated,
            error      = tokens.danger,
            onSurface  = tokens.onSurface,
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small      = RoundedCornerShape(12.dp),
        medium     = RoundedCornerShape(16.dp),
        large      = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

    CompositionLocalProvider(LocalReechiColors provides tokens) {
        MaterialTheme(
            colorScheme = materialColors,
            shapes      = shapes,
            typography  = Typography(),  // override per-style in Phase 4 once fonts are bundled
            content     = content,
        )
    }
}
