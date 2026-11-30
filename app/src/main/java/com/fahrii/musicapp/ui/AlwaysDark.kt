package com.fahrii.musicapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Membungkus layar yang desainnya memang selalu gelap (Replay, Sedang Diputar): latar gelap, skema
 * Material gelap, dan teks bawaan putih, apa pun tema yang dipilih di Pengaturan.
 */
@Composable
fun AlwaysDark(
    modifier: Modifier = Modifier,
    background: Color = Sonora.DarkBackground,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = sonoraColorScheme(dark = true),
        typography = MaterialTheme.typography
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(modifier = modifier.fillMaxSize().background(background)) {
                content()
            }
        }
    }
}
