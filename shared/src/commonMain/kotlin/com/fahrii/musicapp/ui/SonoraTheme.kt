package com.fahrii.musicapp.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Warna dasar app. Semua warna di sini mengikuti tema aktif ([isDark]), jadi layar yang memakai
 * `Sonora.Background`, `Sonora.Ink`, dst. otomatis ikut berganti saat tema diubah di Pengaturan.
 *
 * [isDark] adalah state Compose: dibaca dari composable atau fase gambar akan memicu recompose/redraw
 * saat berubah. Nilainya diisi dari MainActivity sesuai pengaturan Tema (Gelap, Terang, Sistem).
 *
 * Layar yang memang selalu gelap (Replay, Sedang Diputar gaya Default, lirik penuh) memakai konstanta
 * `Dark*` di bawah supaya tidak ikut berubah.
 */
object Sonora {
    /** True = tema gelap. Diatur oleh MainActivity. */
    var isDark by mutableStateOf(true)

    // Selalu gelap (tidak ikut tema)
    val DarkBackground = Color(0xFF060606)
    val DarkSurface = Color(0xFF101010)
    val DarkSurfaceHigh = Color(0xFF1A1A1A)
    val DarkBorder = Color(0xFF262626)
    val DarkTextSecondary = Color(0xFFA3A3A3)
    val DarkAccent = Color(0xFFA3BE9C) // hijau sage lembut

    // Tema terang
    val LightBackground = Color(0xFFF4F4F2)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceHigh = Color(0xFFE9E9E6)
    val LightBorder = Color(0xFFD8D8D4)
    val LightTextSecondary = Color(0xFF66666C)
    val LightAccent = Color(0xFF6F8F68) // sage lebih tua supaya terbaca di latar terang

    // Mengikuti tema
    val Background: Color get() = if (isDark) DarkBackground else LightBackground
    val Surface: Color get() = if (isDark) DarkSurface else LightSurface
    val SurfaceHigh: Color get() = if (isDark) DarkSurfaceHigh else LightSurfaceHigh
    val Border: Color get() = if (isDark) DarkBorder else LightBorder
    val TextSecondary: Color get() = if (isDark) DarkTextSecondary else LightTextSecondary
    val Accent: Color get() = if (isDark) DarkAccent else LightAccent

    /** Teks dan ikon utama di atas [Background] (putih di gelap, hampir hitam di terang). */
    val Ink: Color get() = if (isDark) Color.White else Color(0xFF151517)

    /** Isi di atas elemen berwarna [Ink], misalnya ikon play di tombol bulat [Ink]. */
    val OnInk: Color get() = if (isDark) Color.Black else Color.White
}

fun sonoraColorScheme(dark: Boolean): ColorScheme =
    if (dark) {
        darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            background = Sonora.DarkBackground,
            onBackground = Color.White,
            surface = Sonora.DarkSurface,
            onSurface = Color.White,
            surfaceVariant = Sonora.DarkSurfaceHigh,
            onSurfaceVariant = Sonora.DarkTextSecondary,
            surfaceTint = Color.Transparent,
            outline = Sonora.DarkBorder
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF151517),
            onPrimary = Color.White,
            background = Sonora.LightBackground,
            onBackground = Color(0xFF151517),
            surface = Sonora.LightSurface,
            onSurface = Color(0xFF151517),
            surfaceVariant = Sonora.LightSurfaceHigh,
            onSurfaceVariant = Sonora.LightTextSecondary,
            surfaceTint = Color.Transparent,
            outline = Sonora.LightBorder
        )
    }

/** Skema gelap (dipakai desktop, yang belum punya pilihan tema). */
val SonoraColorScheme = sonoraColorScheme(dark = true)

/** Tinggi bar mengambang di bawah, supaya daftar bisa di-scroll sampai tidak tertutup. */
val LocalBottomInset = compositionLocalOf<Dp> { 0.dp }