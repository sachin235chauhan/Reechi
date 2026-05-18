package app.reechi.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Reechi brand palette. Names express semantic intent, not raw colour, so
 * dark-mode-only or light-mode-only redefinitions stay readable.
 *
 * Brand chosen to feel Indian (saffron + indigo) without being kitsch.
 */
@Immutable
data class ReechiColors(
    val brandSaffron: Color,
    val brandIndigo: Color,
    val giftGoldStart: Color,
    val giftGoldEnd: Color,
    val roomBg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
)

internal val ReechiColorsDark = ReechiColors(
    brandSaffron    = Color(0xFFFF6B2C),
    brandIndigo     = Color(0xFF1A1B4B),
    giftGoldStart   = Color(0xFFFFD86B),
    giftGoldEnd     = Color(0xFFFF9A1F),
    roomBg          = Color(0xFF0E0F1F),
    surface         = Color(0xFF14152B),
    surfaceElevated = Color(0xFF1E2040),
    onSurface       = Color(0xFFECEEF7),
    onSurfaceMuted  = Color(0xFF8A8FB0),
    success         = Color(0xFF2BBF7C),
    danger          = Color(0xFFFF4D6D),
    warning         = Color(0xFFF2B441),
)

internal val ReechiColorsLight = ReechiColors(
    brandSaffron    = Color(0xFFFF6B2C),
    brandIndigo     = Color(0xFF1A1B4B),
    giftGoldStart   = Color(0xFFFFD86B),
    giftGoldEnd     = Color(0xFFFF9A1F),
    roomBg          = Color(0xFF0E0F1F),   // rooms stay dark even in light theme
    surface         = Color(0xFFFFF8F2),
    surfaceElevated = Color(0xFFFFFFFF),
    onSurface       = Color(0xFF14152B),
    onSurfaceMuted  = Color(0xFF6E7287),
    success         = Color(0xFF1B9E63),
    danger          = Color(0xFFD0395A),
    warning         = Color(0xFFC79023),
)
