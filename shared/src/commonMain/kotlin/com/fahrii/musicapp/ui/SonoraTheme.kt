package com.fahrii.musicapp.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Sonora {
    val Background = Color(0xFF060606)
    val Surface = Color(0xFF101010)
    val SurfaceHigh = Color(0xFF1A1A1A)
    val Border = Color(0xFF262626)
    val TextSecondary = Color(0xFFA3A3A3)
    val Accent = Color(0xFFA3BE9C)   // hijau sage lembut
}

val SonoraColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Sonora.Background,
    onBackground = Color.White,
    surface = Sonora.Surface,
    onSurface = Color.White,
    surfaceVariant = Sonora.SurfaceHigh,
    onSurfaceVariant = Sonora.TextSecondary,
    surfaceTint = Color.Transparent,
    outline = Sonora.Border
)

/** Tinggi bar mengambang di bawah, supaya daftar bisa di-scroll sampai tidak tertutup. */
val LocalBottomInset = compositionLocalOf<Dp> { 0.dp }