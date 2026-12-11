package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.delay

/**
 * Animasi kembali ala Telegram untuk halaman detail (artis, album, playlist, dst.).
 *
 * Saat geser dari tepi layar (predictive back), progres jari mengendalikan transisi NavHost.
 *  - Selama jari masih menahan: halaman HANYA mengecil dan sudutnya membulat. Sejauh apa pun
 *    jari digeser (sampai mentok), halaman tidak bergeser ke kanan.
 *  - Setelah dilepas (atau kembali lewat tombol): halaman meluncur keluar ke kanan. Geseran ini
 *    digerakkan sendiri oleh [BackSwipePage], bukan oleh progres jari.
 * Halaman di bawahnya ikut membesar pelan dari belakang.
 *
 * Durasi transisi sengaja dibuat panjang ([BACK_SWIPE_MS]) padahal mengecilnya selesai di
 * [SHRINK_END]. Sisa durasi itu menjaga halaman tetap ada selama meluncur keluar setelah jari
 * dilepas, supaya tidak hilang mendadak.
 */
internal const val BACK_SWIPE_MS = 600

/** Progres tempat halaman sudah mengecil ke [SHRINK_SCALE]. */
private const val SHRINK_FAST_END = 0.25f

/** Progres tempat mengecil selesai. Setelah ini halaman diam sampai dilepas. */
private const val SHRINK_END = 0.5f

/** Lama halaman meluncur keluar ke kanan setelah jari dilepas (ms). */
private const val SLIDE_OUT_MS = 200

private const val SHRINK_SCALE = 0.9f

/** Ukuran akhir sebelum meluncur; sedikit lebih kecil dari [SHRINK_SCALE] supaya tidak terasa diam. */
private const val SHRINK_SCALE_END = 0.86f
private const val BEHIND_SCALE = 0.94f
private val SHRINK_CORNER = 28.dp

/** Porsi "mengecil" (0..1) di progres [SHRINK_FAST_END]: bagian dari total mengecil ke [SHRINK_SCALE_END]. */
private const val SHRINK_FAST_SHARE = (1f - SHRINK_SCALE) / (1f - SHRINK_SCALE_END)

/**
 * Mengecil cepat sampai [SHRINK_SCALE] di [SHRINK_FAST_END], lalu pelan ke [SHRINK_SCALE_END] di
 * [SHRINK_END] (supaya tidak ada jeda mati), lalu diam.
 */
private val BackShrinkEasing = Easing { f ->
    if (f < SHRINK_FAST_END) {
        SHRINK_FAST_SHARE * FastOutSlowInEasing.transform(f / SHRINK_FAST_END)
    } else {
        val t = ((f - SHRINK_FAST_END) / (SHRINK_END - SHRINK_FAST_END)).coerceIn(0f, 1f)
        SHRINK_FAST_SHARE + (1f - SHRINK_FAST_SHARE) * t
    }
}

/**
 * Transisi keluar halaman detail saat kembali: hanya mengecil. Meluncur ke kanan ditangani
 * [BackSwipePage] supaya baru terjadi setelah jari dilepas.
 */
internal fun backSwipeExit(): ExitTransition =
    scaleOut(tween(BACK_SWIPE_MS, easing = BackShrinkEasing), targetScale = SHRINK_SCALE_END)

/** Transisi masuk halaman di bawahnya saat kembali: membesar pelan dari belakang. */
internal fun backSwipeEnter(): EnterTransition =
    scaleIn(tween(BACK_SWIPE_MS, easing = BackShrinkEasing), initialScale = BEHIND_SCALE)

/**
 * Menjawab apakah [NavBackStackEntry] hanya tertutup halaman baru di atasnya (maju ke halaman
 * detail lain), bukan dikembalikan. Halaman yang tertutup tidak boleh meluncur ke kanan.
 * Diisi oleh AppRoot.
 */
internal val LocalIsCoveredByPush = compositionLocalOf<(NavBackStackEntry) -> Boolean> { { false } }

/**
 * Id entri yang sedang aktif di back stack. Selama jari masih menahan gesture back, entri halaman
 * detail masih aktif; baru setelah dilepas (gesture dikonfirmasi) back stack berubah. Itu sinyal
 * "sudah dilepas" yang pasti, tidak bergantung pada status seeking transisi. Diisi oleh AppRoot.
 */
internal val LocalCurrentEntryId = compositionLocalOf<String?> { null }

/**
 * Halaman detail diberi latar solid dan sudut yang ikut membulat saat mengecil. Tanpa latar solid,
 * isi halaman di bawahnya tembus pandang dan bertumpuk dengan halaman yang sedang mengecil.
 *
 * Halaman ini juga yang meluncur keluar ke kanan, hanya setelah jari dilepas (lihat [backSwipeExit]).
 */
@Composable
private fun AnimatedContentScope.BackSwipePage(
    entry: NavBackStackEntry,
    content: @Composable () -> Unit
) {
    val background = LocalSonoraPalette.current.background
    val isCoveredByPush = LocalIsCoveredByPush.current
    val corner by transition.animateDp(
        transitionSpec = { tween(BACK_SWIPE_MS, easing = BackShrinkEasing) },
        label = "backSwipeCorner"
    ) { state -> if (state == EnterExitState.PostExit) SHRINK_CORNER else 0.dp }

    var widthPx by remember { mutableIntStateOf(0) }
    val slide = remember { Animatable(0f) }

    val leaving = transition.targetState == EnterExitState.PostExit

    // Selama jari menahan, back stack belum berubah (entri ini masih aktif). Begitu dilepas atau
    // kembali lewat tombol, back stack berubah dan entri ini bukan lagi yang aktif.
    val currentEntryId = LocalCurrentEntryId.current
    val released = currentEntryId != entry.id

    // Ingat bahwa jari pernah menahan halaman ini: setelah dilepas tidak perlu menunggu fase
    // mengecil lagi, karena sudah dimainkan mengikuti jari.
    var heldByFinger by remember { mutableStateOf(false) }
    SideEffect { if (leaving && !released) heldByFinger = true }

    LaunchedEffect(leaving, released) {
        when {
            // Jari masih menahan: tidak ada geseran ke kanan, sejauh apa pun digeser
            leaving && !released -> Unit
            // Dilepas/kembali, kecuali halaman hanya tertutup halaman baru di atasnya (maju)
            leaving && !isCoveredByPush(entry) -> {
                if (!heldByFinger) delay((BACK_SWIPE_MS * SHRINK_END * 0.6f).toLong())
                slide.animateTo(1f, tween(SLIDE_OUT_MS, easing = FastOutSlowInEasing))
            }
            !leaving -> {
                // Gesture dibatalkan atau halaman muncul kembali
                heldByFinger = false
                slide.snapTo(0f)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { widthPx = it.width }
            // Halaman sudah mengecil (~0.86), jadi perlu jarak lebih dari lebar layar agar benar-benar keluar
            .graphicsLayer { translationX = slide.value * widthPx * 1.2f }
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
        BackSwipePage(entry) { content(entry) }
    }
}
