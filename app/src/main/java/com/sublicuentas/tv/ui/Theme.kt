package com.sublicuentas.tv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Colores de Sublicuentas: negro, rojo del logo, blanco y gris. Sin neón. */
object Subli {
    val Bg = Color(0xFF0B0B0C)
    val Surface = Color(0xFF151517)
    val Card = Color(0xFF1E1E21)
    val CardHi = Color(0xFF2A2A2E)
    val Red = Color(0xFFD90A14)
    val RedDark = Color(0xFF8E0A10)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFF9E9E9E)
    val Line = Color(0xFF2E2E32)
    val Gold = Color(0xFFF5C518)
    val Green = Color(0xFF3FB950)
}

@Composable
fun SubliTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Subli.Red,
            onPrimary = Color.White,
            secondary = Subli.RedDark,
            background = Subli.Bg,
            surface = Subli.Surface,
            onBackground = Subli.Text,
            onSurface = Subli.Text,
            surfaceVariant = Subli.Card,
            onSurfaceVariant = Subli.Muted,
            outline = Subli.Line
        ),
        content = content
    )
}
