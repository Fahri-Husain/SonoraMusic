package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lama pergantian cover <-> bar ritme di daftar lagu (ms). */
private const val PLAYING_SWAP_MS = 250

/**
 * Cover lagu di daftar yang berganti jadi bar ritme saat lagunya sedang diputar, dan sebaliknya.
 * Berganti dengan fade (bukan langsung tukar), baik saat lagu diketuk maupun saat pindah ke lagu lain.
 *
 * [active] true = tampilkan bar ritme; [isPlaying] dikirim ke bar (bergerak/diam); [cover] adalah
 * thumbnail biasa. Ukuran keduanya sama ([size]), jadi tata letak baris tidak bergeser.
 */
@Composable
internal fun PlayingThumbSwap(
    active: Boolean,
    isPlaying: Boolean,
    size: Dp,
    cover: @Composable () -> Unit
) {
    Crossfade(
        targetState = active,
        animationSpec = tween(PLAYING_SWAP_MS),
        label = "playingThumbSwap"
    ) { showBars ->
        if (showBars) PlayingThumb(isPlaying = isPlaying, size = size) else cover()
    }
}

/**
 * Bar ritme kecil di sebelah kiri durasi (halaman Album/Replay). Muncul dengan fade sambil melebar,
 * jadi durasi di sebelah kanannya bergeser mulus, bukan melompat.
 */
@Composable
internal fun RowScope.PlayingBarsSlot(visible: Boolean, isPlaying: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + expandHorizontally(tween(250)),
        exit = fadeOut(tween(160)) + shrinkHorizontally(tween(250))
    ) {
        PlayingBars(isPlaying = isPlaying, modifier = Modifier.padding(start = 12.dp))
    }
}
