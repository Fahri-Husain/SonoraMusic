package com.fahrii.musicapp.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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
    /**
     * Warna accent pilihan user (RGB opak), atau null untuk hijau sage bawaan. State Compose, jadi
     * mengubahnya langsung menggambar ulang semua yang membaca [Accent] / [AccentFill].
     */
    var customAccent: Color? by mutableStateOf(null)

    /** Accent untuk teks/ikon/garis: bawaan sage, atau warna pilihan yang disesuaikan dengan tema. */
    val Accent: Color get() = accentFor(isDark)

    /** Accent untuk isian (track toggle, pil terpilih, sorotan). Bawaan sage `9CAF88` di kedua tema. */
    val AccentFill: Color get() = customAccent?.let { toneForTheme(it, isDark) } ?: Color(0xFF9CAF88)

    /** Gradasi latar pemutar di light mode: accent dicampur putih (atas lebih berwarna, bawah hampir putih). */
    val PlayerLightTop: Color get() = lerp(AccentFill, Color.White, 0.60f)
    val PlayerLightBottom: Color get() = lerp(AccentFill, Color.White, 0.88f)

    /** Accent untuk tema tertentu, dipakai layar yang selalu gelap (mis. pemutar) walau app terang. */
    fun accentFor(dark: Boolean): Color =
        customAccent?.let { toneForTheme(it, dark) } ?: if (dark) DarkAccent else LightAccent

    /**
     * Warna konten (teks/bulatan) di atas [AccentFill]. Tanpa accent pilihan memakai [default]
     * supaya tampilan bawaan tidak berubah; dengan accent pilihan dihitung dari kecerahannya.
     */
    fun onAccentFill(default: Color): Color {
        val c = customAccent?.let { toneForTheme(it, isDark) } ?: return default
        return if (c.luminance() > 0.5f) Color(0xFF151517) else Color.White
    }

    /** Light mode: digelapkan sedikit. Dark mode: diterangkan sedikit. Supaya terbaca di kedua latar. */
    private fun toneForTheme(base: Color, dark: Boolean): Color {
        val (h, sat, l) = rgbToHsl(base)
        val tuned = if (dark) max(l + (1f - l) * 0.18f, 0.58f) else min(l * 0.82f, 0.55f)
        return hslToColor(h, sat, tuned)
    }

    private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

    private fun rgbToHsl(c: Color): Triple<Float, Float, Float> {
        val mx = max(c.red, max(c.green, c.blue))
        val mn = min(c.red, min(c.green, c.blue))
        val l = (mx + mn) / 2f
        val d = mx - mn
        if (d == 0f) return Triple(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f))
        val h = when (mx) {
            c.red -> ((c.green - c.blue) / d).let { if (it < 0f) it + 6f else it }
            c.green -> (c.blue - c.red) / d + 2f
            else -> (c.red - c.green) / d + 4f
        } * 60f
        return Triple(h, s, l)
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }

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