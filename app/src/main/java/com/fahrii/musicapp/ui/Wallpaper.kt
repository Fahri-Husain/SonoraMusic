package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fahrii.musicapp.data.SettingsRepository
import com.fahrii.musicapp.data.getInstance
import java.io.File

/** Tinggi blur maksimum (dp) saat slider blur di 100%. Blur hanya berefek di Android 12 ke atas. */
private const val WALLPAPER_MAX_BLUR_DP = 24

/** Kepekatan lapisan latar di atas wallpaper. Otomatis per tema: ubah angka di sini kalau terasa kurang pas. */
private const val WALLPAPER_DIM_DARK = 0.50f
private const val WALLPAPER_DIM_LIGHT = 0.55f

internal fun wallpaperDimAlpha(): Float = if (Sonora.isDark) WALLPAPER_DIM_DARK else WALLPAPER_DIM_LIGHT

/** Radius blur (dp) untuk nilai slider 0..100; dipakai layer wallpaper dan pratinjaunya. */
internal fun wallpaperBlurDp(blur: Int): Float = blur / 100f * WALLPAPER_MAX_BLUR_DP

/**
 * Wallpaper kustom di belakang halaman. Digambar di luar NavHost, jadi tidak ikut tertangkap
 * `glassSource` dan kaca mini player/navigasi tetap persis seperti tanpa wallpaper.
 * Tanpa wallpaper terpilih, layer ini tidak menggambar apa pun.
 */
@Composable
fun WallpaperLayer(visible: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repo = remember(context) { SettingsRepository.getInstance(context.applicationContext) }
    val path by repo.wallpaperPath.collectAsState()
    val blur by repo.wallpaperBlur.collectAsState()
    val file = path ?: return

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300)),
        exit = fadeOut(tween(200)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            AsyncImage(
                model = File(file),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(wallpaperBlurDp(blur).dp, BlurredEdgeTreatment.Unbounded)
            )
            // Lapisan warna latar tema (gelap/terang) supaya teks dan kartu tetap terbaca
            Box(Modifier.fillMaxSize().background(Sonora.Background.copy(alpha = wallpaperDimAlpha())))
        }
    }
}
