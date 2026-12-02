package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.TextStyle

/**
 * Tanda visual crossfade, mengikuti SimpMusic: bar progres berganti warna pelangi dan muncul
 * label "Crossfading" dengan kilau yang bergerak.
 */

/** Lama satu putaran warna pelangi di bar progres. */
private const val RAINBOW_CYCLE_MS = 1_000

/** Lama kilau menyapu label dari kiri ke kanan. */
private const val SWEEP_CYCLE_MS = 3_200

/** Lebar sapuan kilau (px) dan seberapa jauh ia melewati ujung teks sebelum mengulang. */
private const val SHIMMER_SPAN_PX = 140f

/**
 * Warna bar progres. Selama [active] berputar melewati seluruh warna pelangi, setelahnya kembali
 * halus ke [rest]. Animasi putarnya hanya dibuat saat [active], jadi di luar crossfade tidak ada
 * animasi tak berujung yang terus meminta frame.
 */
@Composable
fun rememberCrossfadeTrackColor(active: Boolean, rest: Color = Color.White): Color {
    val target = if (active) rainbowColor() else rest
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(300),
        label = "crossfadeTrackColor"
    )
    return color
}

/**
 * Versi hemat dari [rememberCrossfadeTrackColor]: mengembalikan fungsi yang dibaca di fase GAMBAR
 * (mis. di dalam Canvas), jadi putaran warna pelangi tidak membuat layar induk recompose tiap frame.
 * Animasi putarnya hanya hidup selama [active] (dan selama peralihan 300 ms kembali ke [rest]).
 */
@Composable
fun rememberCrossfadeTrackColorProvider(
    active: Boolean,
    rest: Color,
    /** Alfa warna [rest]; selama crossfade alfa naik halus ke 1 supaya pelanginya solid seperti UI default. */
    restAlpha: Float = 1f,
    /** Lama satu putaran warna pelangi (ms); makin besar makin pelan. */
    cycleMs: Int = RAINBOW_CYCLE_MS,
    /** Kecerahan warna pelangi (0-1); di bawah 1 membuatnya lebih gelap. */
    rainbowValue: Float = 1f
): () -> Color {
    val blend = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(300),
        label = "crossfadeBlend"
    )
    val running = active || blend.value > 0f
    val hue: State<Float>? = if (running) {
        rememberInfiniteTransition(label = "crossfadeRainbowLazy").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rainbowHueLazy"
        )
    } else null
    return {
        val b = blend.value
        val base = rest.copy(alpha = restAlpha)
        if (b <= 0f) base else lerp(base, Color.hsv(hue?.value ?: 0f, 1f, rainbowValue), b)
    }
}

@Composable
private fun rainbowColor(): Color {
    val transition = rememberInfiniteTransition(label = "crossfadeRainbow")
    val hue by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(RAINBOW_CYCLE_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rainbowHue"
    )
    return Color.hsv(hue, 1f, 1f)
}

/**
 * Label "Crossfading" yang muncul/hilang dengan memudar. Kilaunya dilukis langsung di huruf
 * (brush pada [TextStyle]), jadi tidak butuh lapisan tambahan dan tetap benar berapa pun lebar teksnya.
 *
 * @param baseColor warna dasar huruf; bagian di luar kilau memakainya dengan alfa rendah.
 */
@Composable
fun CrossfadingLabel(
    visible: Boolean,
    style: TextStyle,
    baseColor: Color,
    modifier: Modifier = Modifier,
    /** Warna puncak kilau. Putih untuk latar gelap; di latar terang pakai warna gelap supaya terlihat. */
    highlight: Color = Color.White,
    /** Alfa [baseColor] di luar kilau. Di latar terang naikkan (teks gelap) dan pakai [highlight] lebih terang agar kilau terlihat. */
    baseAlpha: Float = 0.45f,
    /** Lebar pita kilau (px). Makin sempit, kilau makin terlihat sebagai sapuan terpisah dari teks. */
    shimmerSpanPx: Float = SHIMMER_SPAN_PX,
    /** Transisi muncul/hilang. Tambahkan expand/shrink jika tinggi label ikut menggeser tetangganya. */
    enter: EnterTransition = fadeIn(),
    exit: ExitTransition = fadeOut()
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit
    ) {
        // Berada di dalam AnimatedVisibility: animasi kilau hanya hidup selama label terlihat
        val transition = rememberInfiniteTransition(label = "crossfadeSweep")
        val sweep by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(SWEEP_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sweepHead"
        )
        val head = sweep * (shimmerSpanPx * 3f) - shimmerSpanPx
        Text(
            text = "Crossfading",
            maxLines = 1,
            style = style.copy(
                brush = Brush.horizontalGradient(
                    0f to baseColor.copy(alpha = baseAlpha),
                    // Puncak kilau harus kontras dengan warna dasar: putih di atas dasar abu-abu (latar gelap),
                    // atau abu-abu terang di atas dasar gelap (latar terang).
                    0.5f to highlight,
                    1f to baseColor.copy(alpha = baseAlpha),
                    startX = head,
                    endX = head + shimmerSpanPx,
                    tileMode = TileMode.Clamp
                )
            )
        )
    }
}