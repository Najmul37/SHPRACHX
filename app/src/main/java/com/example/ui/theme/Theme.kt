package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

// Global Theme State CompositionLocal
val LocalThemeIsDark = compositionLocalOf { true }

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false, // Set to false to force our beautiful gamified color theme
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = Color(0xFF58CC02),
            onPrimary = Color.White,
            secondary = Color(0xFF1CB0F6),
            onSecondary = Color.White,
            tertiary = Color(0xFFFF9600),
            background = DuoDarkBg,
            surface = DuoDarkCard,
            onBackground = DuoDarkText,
            onSurface = DuoDarkText,
            surfaceVariant = DuoDarkSurface,
            onSurfaceVariant = DuoDarkText,
            outline = DuoDarkBorder
        )
        else -> lightColorScheme(
            primary = PaletteDeepSage,
            onPrimary = Color.White,
            secondary = PaletteFoggyBlue,
            onSecondary = Color.White,
            tertiary = PaletteArylideYellow,
            background = getScreenBackground(globalActiveScreen, false),
            surface = getCardBgColorForScreen(globalActiveScreen),
            onBackground = Color(0xFF000000), // Primary Text Black (#000000)
            onSurface = Color(0xFF000000), // Primary Text Black (#000000)
            surfaceVariant = PaletteAstroBound,
            onSurfaceVariant = Color(0xFF424242), // Secondary Text Dark Gray (#424242)
            outline = Color(0xFF757575) // Disabled Text Medium Gray (#757575)
        )
    }

    CompositionLocalProvider(LocalThemeIsDark provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
