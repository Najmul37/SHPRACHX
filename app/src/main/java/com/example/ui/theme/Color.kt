package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.composed

// Global Reactive Theme State for Active Screen Tracking
var globalActiveScreen by mutableStateOf("home")

// Approved Color Palette for Light Mode (No Pure White Surfaces)
val PaletteDeepSage = Color(0xFF3D6763)
val PaletteFoggyBlue = Color(0xFF7189A3)
val PaletteBayView = Color(0xFF677F9E)
val PaletteAstroBound = Color(0xFF899FBC)
val PaletteMintCloud = Color(0xFFDFF4EC)
val PaletteVanillaCream = Color(0xFFF7EAD3)
val PaletteLilacMist = Color(0xFFE1D8E7)
val PaletteEliteWisteria = Color(0xFF9881AC)
val PaletteMosslands = Color(0xFF7B9762)
val PaletteArylideYellow = Color(0xFFDDC464)

// Screen-specific background and card color resolution helpers
fun getScreenBackground(screen: String, isDark: Boolean): Color {
    if (isDark) return DuoDarkBg
    return PaletteMosslands
}

fun getCardBgColorForScreen(screen: String): Color {
    return when (screen) {
        "profile" -> PaletteMintCloud
        "stats" -> PaletteVanillaCream
        "workspace" -> PaletteAstroBound
        "learn", "practice", "revision", "connectors", "prepositions", "sentence_patterns",
        "practice_nouns", "practice_verbs", "practice_adjectives", "practice_others" -> PaletteMintCloud
        "add_vocab", "easy_words", "done_archive" -> PaletteLilacMist
        "leaderboard" -> PaletteVanillaCream
        else -> PaletteVanillaCream
    }
}

// Reactive Dynamic Duolingo Mechanics Theme Colors
val DuoGreen: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF58CC02) else PaletteDeepSage

val DuoGreenDark: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF46A302) else Color(0xFF2B4D4B) // Darker Sage for shadows

val DuoGreenLight: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFE8F8DE) else PaletteMintCloud

val DuoBlue: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF1CB0F6) else PaletteFoggyBlue

val DuoBlueDark: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF1899D6) else Color(0xFF506883) // Darker Foggy Blue

val DuoBlueLight: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFE0F4FE) else PaletteAstroBound

val DuoOrange: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFF9600) else PaletteVanillaCream

val DuoOrangeDark: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFE68500) else Color(0xFFDCA963) // Darker Vanilla Cream

val DuoOrangeLight: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFFF4EB) else PaletteVanillaCream

val DuoYellow: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFFC800) else PaletteArylideYellow

val DuoYellowDark: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFE6B400) else Color(0xFFBDA442) // Darker Arylide Yellow

val DuoYellowLight: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFFF9E6) else PaletteArylideYellow

val DuoRed: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFF4B4B) else Color(0xFFEF5350) // Soft Red

val DuoRedDark: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFEA2B2B) else Color(0xFFC62828)

val DuoRedLight: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFFF0F0) else Color(0xFFFFECEF) // Soft Pink/Rose

// Mossy Sage Background Colors (Legacy Static Constants, kept for backwards compatibility)
val SageTop = Color(0xFFC7D7BF)
val SageMiddle = Color(0xFFB7C9AE)
val SageBottom = Color(0xFFAFC2A1)

// Legacy Pastel Accents (now resolve dynamically, kept static for backwards compatibility)
val DuoLearnLight = Color(0xFFA2C1C9)
val DuoGoalLight = Color(0xFF8FCB8B)
val DuoPracticeLight = Color(0xFFFFD6A5)
val DuoRevisionLight = Color(0xFFC7B4E8)
val DuoStatsLight = Color(0xFFB7D7F2)
val DuoXPLight = Color(0xFFF4E8B2)

// Reactive Text and Surface Slate Scale (Strict Text & Surface Rules Compliance)
val DuoNaturalBg: Color
    @Composable
    get() = getScreenBackground(globalActiveScreen, false)

val DuoSlate: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFFFFFFFF) else Color(0xFF000000) // Primary Text Black (#000000)

val DuoGray: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF94A3B8) else Color(0xFF424242) // Secondary Text Dark Gray (#424242)

val DuoLightGray: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF1E2E4A) else Color(0xFF757575) // Disabled Text Medium Gray (#757575)

val DuoSoftGray: Color
    @Composable
    get() = if (LocalThemeIsDark.current) Color(0xFF152033) else getCardBgColorForScreen(globalActiveScreen)

// Premium Dark Theme Essentials (Unmodified Navy #0B1220 Style)
val DuoDarkBg = Color(0xFF0B1220)
val DuoDarkCard = Color(0xFF152033)
val DuoDarkText = Color(0xFFFFFFFF)
val DuoDarkBorder = Color(0xFF1E2E4A)
val DuoDarkSurface = Color(0xFF0F172A)

// Premium UI Re-creation Specific Colors
val PremiumBgStart = Color(0xFF090E1F)
val PremiumBgEnd = Color(0xFF05070D)
val PremiumNavySoft = Color(0xFF16203D)
val PremiumNavyBorder = Color(0xFF22365A)
val PremiumLogoGreen = Color(0xFF2BC677)

// Card Gradient Colors (Vibrant Gradients)
val PremiumGreenStart = Color(0xFF22C55E)
val PremiumGreenEnd = Color(0xFF15803D)
val PremiumBlueStart = Color(0xFF3B82F6)
val PremiumBlueEnd = Color(0xFF1D4ED8)
val PremiumPurpleStart = Color(0xFF8B5CF6)
val PremiumPurpleEnd = Color(0xFF6D28D9)
val PremiumOrangeStart = Color(0xFFF97316)
val PremiumOrangeEnd = Color(0xFFC2410C)
val PremiumCyanStart = Color(0xFF06B6D4)
val PremiumCyanEnd = Color(0xFF0E7490)

// Reactive Dynamic Theme Properties for Premium Redesign
val themeBgColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkBg else getScreenBackground(globalActiveScreen, false)

val themeCardBgColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkCard else DuoSoftGray

val themeBorderColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkBorder else Color(0x1F000000)

val themeTextColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkText else Color(0xFF000000) // Black

val themeSecondaryTextColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkText.copy(alpha = 0.75f) else Color(0xFF424242) // Dark Gray

val themeHintTextColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkText.copy(alpha = 0.5f) else Color(0xFF8A8A8A) // Gray

val themeDisabledTextColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkText.copy(alpha = 0.35f) else Color(0xFF757575) // Medium Gray

val themeSurfaceColor: Color
    @Composable
    get() = if (LocalThemeIsDark.current) DuoDarkSurface else PaletteVanillaCream

/**
 * Renders a gorgeous, custom premium background.
 * In Dark Mode: A rich deep-navy gradient to black.
 * In Light Mode: A dynamic theme-integrated soft backdrop.
 */
fun Modifier.premiumBackground(isDark: Boolean): Modifier = this.composed {
    val bg = if (isDark) {
        Color(0xFF0B1220)
    } else {
        getScreenBackground(globalActiveScreen, false)
    }
    this.drawBehind {
        if (isDark) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B1220),
                        Color(0xFF070B14)
                    )
                )
            )
        } else {
            drawRect(color = bg)
        }
    }
}
