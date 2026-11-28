package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OdiopeDarkColorScheme = darkColorScheme(
    primary = OdiopePrimary,
    onPrimary = Color.White,
    primaryContainer = OdiopePrimary.copy(alpha = 0.2f),
    onPrimaryContainer = OdiopePrimaryGlow,
    secondary = OdiopePrimaryGlow,
    onSecondary = Color.Black,
    secondaryContainer = OdiopePrimaryGlow.copy(alpha = 0.2f),
    onSecondaryContainer = Color.White,
    tertiary = OdiopeSecondary,
    onTertiary = Color.Black,
    background = OdiopeBackground,
    onBackground = OdiopeTextPrimary,
    surface = OdiopeSurface,
    onSurface = OdiopeTextPrimary,
    surfaceVariant = OdiopeSurfaceVariant,
    onSurfaceVariant = OdiopeTextSecondary,
    outline = OdiopeBorder,
    outlineVariant = OdiopeBorderLight,
    error = OdiopeError,
    onError = Color.White
)

@Composable
fun OdiopeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OdiopeDarkColorScheme,
        typography = OdiopeTypography,
        content = content
    )
}
