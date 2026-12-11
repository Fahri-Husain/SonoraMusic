package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/**
 * Animasi kembali ala Telegram untuk halaman detail (artis, album, playlist, dst.).
 *
 * Seluruh animasi dikendalikan satu progres 0..1. Saat geser dari tepi layar (predictive back),
 * progres itu mengikuti jari; kalau dipicu tombol/aplikasi, animasinya berjalan sendiri.
 *  - 0 .. [SLIDE_START]: halaman hanya mengecil dan sudutnya membulat. Di sini jari masih
 *    menahan, jadi tidak ada geseran ke kanan.
 *  - [SLIDE_START] .. 1: halaman meluncur keluar ke kanan. Fase ini praktis hanya terlihat
 *    setelah dilepas, karena sisa progres dimainkan otomatis begitu gesture dikonfirmasi.
 * Halaman di bawahnya ikut membesar pelan dari belakang.
 */
internal const val BACK_SWIPE_MS = 380

/** Progres tempat halaman sudah mengecil ke [SHRINK_SCALE]. */
private const val SHRINK_FAST_END = 0.3f

/** Progres tempat mengecil berhenti dan geseran ke kanan dimulai. */
private const val SLIDE_START = 0.5f

private const val SHRINK_SCALE = 0.9f

/** Ukuran akhir sebelum meluncur; sedikit lebih kecil dari [SHRINK_SCALE] supaya tidak terasa diam. */
private const val SHRINK_SCALE_END = 0.86f
private const val BEHIND_SCALE = 0.94f
private val SHRINK_CORNER = 28.dp

/** Porsi "mengecil" (0..1) di progres [SHRINK_FAST_END]: bagian dari total mengecil ke [SHRINK_SCALE_END]. */
private const val SHRINK_FAST_SHARE = (1f - SHRINK_SCALE) / (1f - SHRINK_SCALE_END)

/**
 * Mengecil cepat sampai [SHRINK_SCALE] di [SHRINK_FAST_END], lalu pelan ke [SHRINK_SCALE_END] di
 * [SLIDE_START] (supaya tidak ada jeda mati sebelum meluncur), lalu diam.
 */
private val BackShrinkEasing = Easing { f ->
    if (f < SHRINK_FAST_END) {
        SHRINK_FAST_SHARE * FastOutSlowInEasing.transform(f / SHRINK_FAST_END)
    } else {
        val t = ((f - SHRINK_FAST_END) / (SLIDE_START - SHRINK_FAST_END)).coerceIn(0f, 1f)
        SHRINK_FAST_SHARE + (1f - SHRINK_FAST_SHARE) * t
    }
}

/** Posisi geser: diam sampai [SLIDE_START], lalu meluncur keluar. */
private val BackSlideEasing = Easing { f ->
    FastOutSlowInEasing.transform(((f - SLIDE_START) / (1f - SLIDE_START)).coerceIn(0f, 1f))
}

/** Transisi keluar halaman detail saat kembali. */
internal fun backSwipeExit(): ExitTransition =
    scaleOut(tween(BACK_SWIPE_MS, easing = BackShrinkEasing), targetScale = SHRINK_SCALE_END) +
        slideOutHorizontally(tween(BACK_SWIPE_MS, easing = BackSlideEasing)) { it }

/** Transisi masuk halaman di bawahnya saat kembali: membesar pelan dari belakang. */
internal fun backSwipeEnter(): EnterTransition =
    scaleIn(tween(BACK_SWIPE_MS, easing = BackShrinkEasing), initialScale = BEHIND_SCALE)

/**
 * Halaman detail diberi latar solid dan sudut yang ikut membulat saat mengecil. Tanpa latar solid,
 * isi halaman di bawahnya tembus pandang dan bertumpuk dengan halaman yang sedang mengecil.
 */
@Composable
private fun AnimatedContentScope.BackSwipePage(content: @Composable () -> Unit) {
    val background = LocalSonoraPalette.current.background
    val corner by transition.animateDp(
        transitionSpec = { tween(BACK_SWIPE_MS, easing = BackShrinkEasing) },
        label = "backSwipeCorner"
    ) { state -> if (state == EnterExitState.PostExit) SHRINK_CORNER else 0.dp }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (corner > 0.dp) Modifier.clip(RoundedCornerShape(corner)) else Modifier)
            .background(background)
    ) {
        content()
    }
}

/** Seperti `composable`, tapi untuk halaman detail yang memakai animasi kembali ala Telegram. */
internal fun NavGraphBuilder.detailComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable(route = route, arguments = arguments) { entry ->
        BackSwipePage { content(entry) }
    }
}
