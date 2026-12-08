package com.fahrii.musicapp.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fahrii.musicapp.CrossfadeState
import com.fahrii.musicapp.data.LyricLine
import com.fahrii.musicapp.data.Song
import com.fahrii.musicapp.player.RepeatMode

/**
 * Tampilan halaman Sedang Diputar untuk [com.fahrii.musicapp.data.PlayerUiStyle.OPTION_3]: cover kotak
 * berbingkai progres (bingkainya sekaligus seekbar, bisa diketuk dan digeser), judul dan artis di tengah,
 * lirik yang sedang dinyanyikan, kontrol, lalu kartu "Berikutnya". Tidak ada bar navigasi bawah.
 *
 * Warna mengikuti tema dan warna accent: latar sama dengan Opsi 2, sedangkan bingkai progres, lirik aktif,
 * tombol suka, dan tombol play memakai accent. Selama crossfade bingkai progres berputar warna pelangi
 * (pelan dan agak gelap, sama seperti busur di Opsi 2).
 *
 * Hanya isi layarnya. State, pemuatan lirik, lirik penuh, antrean, dan dialog tetap dikelola
 * [NowPlayingScreen], supaya perilakunya sama dengan gaya lain.
 */

private val CardDark: Boolean get() = Sonora.isDark
private val CardBg: Brush
    get() = if (CardDark) Brush.verticalGradient(listOf(Sonora.DarkBackground, Sonora.DarkBackground))
    else Brush.verticalGradient(listOf(Sonora.PlayerLightTop, Sonora.PlayerLightBottom))
private val CardInk: Color get() = if (CardDark) Color.White else Color(0xFF151517)
private val CardOnInk: Color get() = if (CardDark) Sonora.DarkBackground else Color.White
private val CardAccent: Color get() = Sonora.Accent // garis, teks, ikon
private val CardAccentFill: Color get() = Sonora.AccentFill // isian tombol
private val CardOnAccentFill: Color get() = Sonora.onAccentFill(Color(0xFF151517))
private val CardTrack: Color get() = CardInk.copy(alpha = if (CardDark) 0.25f else 0.20f) // abu-abu: bagian yang belum dilewati
private val CardSurface: Color get() = if (CardDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.6f)

private val CoverCorner = SquareCoverCorner // sudut cover
private val CoverShape = SquareCoverMorphShape // sudut cover ikut morph dari/ke mini player (mini player memakai bentuk yang sama saat Opsi 3)
private val FrameGap = 14.dp // jarak bingkai progres ke tepi cover
private val FrameTouchInset = 6.dp // sentuhan sampai sejauh ini ke dalam cover masih dihitung sebagai seek bingkai
private val FrameStroke = 3.dp
private const val FRAME_SAMPLES = 360 // titik contoh di keliling bingkai untuk mencari posisi seek dari sentuhan
private const val FRAME_RAINBOW_CYCLE_MS = 4_000
private const val FRAME_RAINBOW_VALUE = 0.72f
private const val LABEL_MS = 300

// Label "Crossfading": fade + expand/shrink berdurasi sama supaya waktu di bawahnya bergeser halus bersamaan
private val LabelEnter: EnterTransition =
    fadeIn(tween(LABEL_MS, easing = FastOutSlowInEasing)) +
            expandVertically(tween(LABEL_MS, easing = FastOutSlowInEasing), expandFrom = Alignment.Top)
private val LabelExit: ExitTransition =
    fadeOut(tween(LABEL_MS, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(LABEL_MS, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top)

private fun formatCardTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
internal fun SquareCardBody(
    viewModel: PlayerViewModel,
    state: PlayerUiState,
    song: Song,
    displayArtist: String,
    /** Posisi bar progres 0..1 (sudah memperhitungkan geseran jari). */
    sliderValue: Float,
    shownPositionMs: Long,
    shownDurationMs: Long,
    /** Posisi putar asli, dipakai untuk memilih baris lirik. */
    lyricPositionMs: Long,
    seekEnabled: Boolean,
    isLiked: Boolean,
    lyrics: List<LyricLine>?,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenQueue: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isCrossfading by CrossfadeState.isCrossfading.collectAsState()
    val isCrossfadePreparing by CrossfadeState.isPreparing.collectAsState()
    val showCrossfadeLabel = isCrossfading || isCrossfadePreparing
    val frameColor = rememberCrossfadeTrackColorProvider(
        active = isCrossfading,
        rest = CardAccent,
        cycleMs = FRAME_RAINBOW_CYCLE_MS,
        rainbowValue = FRAME_RAINBOW_VALUE
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CardBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Bar atas: kembali, judul halaman, opsi
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardIconButton(onClick = onBack) {
                    Icon(AppIcons.BackArrow, "Kembali", tint = CardInk, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = "Sedang diputar",
                    fontFamily = outfitFamily(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CardInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                CardIconButton(onClick = onOpenMenu) {
                    Icon(AppIcons.MoreVert, "Opsi", tint = CardInk, modifier = Modifier.size(22.dp))
                }
            }

            // Cover kotak berbingkai progres; ukurannya menyesuaikan sisa ruang layar
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val frameSize = minOf(maxWidth * 0.9f, maxHeight - 8.dp).coerceAtLeast(120.dp)
                SquareProgressFrame(
                    frameSize = frameSize,
                    progress = sliderValue,
                    enabled = seekEnabled,
                    color = frameColor,
                    onChange = onSeekChange,
                    onFinish = onSeekFinish
                ) {
                    Crossfade(
                        targetState = song.thumbnailUrl,
                        animationSpec = tween(400),
                        label = "squareCover"
                    ) { url ->
                        // Hanya cover lagu yang sedang tampil yang ikut transisi ke mini player. Cover lama
                        // yang sedang memudar (saat lagu berganti) tidak boleh memakai kunci yang sama.
                        val coverModifier = if (url == song.thumbnailUrl) {
                            Modifier
                                .fillMaxSize()
                                .coverSharedElement(song.url)
                                .clip(CoverShape)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        AsyncImage(
                            model = url,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = coverModifier
                                .background(CardInk.copy(alpha = 0.10f))
                        )
                    }
                }
            }

            // Waktu; label "Crossfading" muncul di atasnya. Tinggi blok dikunci supaya cover tidak ikut
            // berubah ukuran saat label muncul/hilang.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CrossfadingLabel(
                        visible = showCrossfadeLabel,
                        style = TextStyle(fontSize = 13.sp),
                        baseColor = CardInk,
                        highlight = if (CardDark) Color.White
                        else androidx.compose.ui.graphics.lerp(CardInk, Color.White, 0.78f),
                        baseAlpha = if (CardDark) 0.45f else 1f,
                        shimmerSpanPx = if (CardDark) 140f else 80f,
                        enter = LabelEnter,
                        exit = LabelExit
                    )
                    Text(
                        text = "${formatCardTime(shownPositionMs)} / ${formatCardTime(shownDurationMs)}",
                        fontSize = 12.sp,
                        color = CardInk.copy(alpha = 0.55f)
                    )
                }
            }

            // Suka di kiri, judul dan artis di tengah, bagikan di kanan
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardIconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) AppIcons.HeartFilled else AppIcons.Heart,
                        contentDescription = "Suka",
                        tint = if (isLiked) CardAccent else CardInk.copy(alpha = 0.7f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = song.title,
                        fontFamily = outfitFamily(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CardInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displayArtist,
                        fontSize = 14.sp,
                        color = CardInk.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenArtist)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                CardIconButton(
                    onClick = {
                        val text = buildString {
                            append(song.title).append(" - ").append(displayArtist)
                            if (song.url.startsWith("http")) append('\n').append(song.url)
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(
                            Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                ) {
                    Icon(AppIcons.Share, "Bagikan", tint = CardInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(6.dp))

            // Lirik menggantikan garis gelombang suara; diketuk untuk membuka lirik penuh
            CardLyrics(
                lines = lyrics,
                positionMs = lyricPositionMs,
                onClick = onOpenLyrics
            )

            state.error?.let {
                Text(text = it, fontSize = 12.sp, color = Color(0xFFD64545), textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(4.dp))

            // Kontrol
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CardIconButton(onClick = viewModel::toggleShuffle) {
                    Icon(
                        imageVector = AppIcons.Shuffle,
                        contentDescription = "Shuffle",
                        tint = CardInk.copy(alpha = if (state.shuffleEnabled) 1f else 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                CardIconButton(onClick = viewModel::previous, modifier = Modifier.size(56.dp)) {
                    Icon(AppIcons.SkipPrevious, "Sebelumnya", tint = CardInk, modifier = Modifier.size(28.dp))
                }
                CardIconButton(
                    onClick = viewModel::togglePlayPause,
                    modifier = Modifier
                        .size(64.dp)
                        .background(CardAccentFill, CircleShape)
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = CardOnAccentFill
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = CardOnAccentFill,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                CardIconButton(
                    onClick = viewModel::next,
                    enabled = state.hasNext,
                    modifier = Modifier
                        .size(56.dp)
                        .alpha(if (state.hasNext) 1f else 0.4f)
                ) {
                    Icon(AppIcons.SkipNext, "Berikutnya", tint = CardInk, modifier = Modifier.size(28.dp))
                }
                CardIconButton(onClick = viewModel::cycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) AppIcons.RepeatOne else AppIcons.Repeat,
                        contentDescription = "Repeat",
                        tint = CardInk.copy(alpha = if (state.repeatMode != RepeatMode.OFF) 1f else 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // "Berikutnya": satu kartu lagu berikutnya; "Lihat semua" membuka antrean
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Berikutnya",
                    fontFamily = outfitFamily(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CardInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Lihat semua",
                    fontSize = 13.sp,
                    color = CardAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenQueue)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            NextUpCard(next = state.nextSong, loading = state.isLoadingRelated, onPlay = viewModel::next)
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Bingkai progres
// ---------------------------------------------------------------------------------------------

/**
 * Garis bingkai persegi bersudut bulat, mulai dari tengah sisi atas lalu searah jarum jam. Dipakai untuk
 * menggambar jalur progres, mencari posisi penanda, dan menghitung progres dari titik sentuhan.
 */
private class FrameGeometry(size: Float, radius: Float, inset: Float) {
    val path: Path = Path().apply {
        val l = inset
        val t = inset
        val r = size - inset
        val b = size - inset
        val rr = radius.coerceAtLeast(0f)
        moveTo(size / 2f, t)
        lineTo(r - rr, t)
        arcTo(Rect(r - 2 * rr, t, r, t + 2 * rr), -90f, 90f, false)
        lineTo(r, b - rr)
        arcTo(Rect(r - 2 * rr, b - 2 * rr, r, b), 0f, 90f, false)
        lineTo(l + rr, b)
        arcTo(Rect(l, b - 2 * rr, l + 2 * rr, b), 90f, 90f, false)
        lineTo(l, t + rr)
        arcTo(Rect(l, t, l + 2 * rr, t + 2 * rr), 180f, 90f, false)
        lineTo(size / 2f, t)
    }
    private val measure = PathMeasure().apply { setPath(path, false) }
    private val length = measure.length
    private val samples = Array(FRAME_SAMPLES + 1) { measure.getPosition(length * it / FRAME_SAMPLES) }

    /** Isi [dest] dengan bagian garis dari awal sampai [fraction] (0..1). */
    fun segment(fraction: Float, dest: Path) {
        dest.reset()
        measure.getSegment(0f, length * fraction, dest, true)
    }

    fun position(fraction: Float): Offset = measure.getPosition(length * fraction)

    /** Progres (0..1) di titik keliling yang paling dekat dengan [point]. */
    fun fractionAt(point: Offset): Float {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in samples.indices) {
            val dx = samples[i].x - point.x
            val dy = samples[i].y - point.y
            val d = dx * dx + dy * dy
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best.toFloat() / FRAME_SAMPLES
    }
}

/**
 * Bingkai progres di sekeliling [content] (cover). Menyentuh atau menggeser di sekitar bingkai memindahkan
 * posisi putar; sentuhan di tengah cover tidak dipakai (dibiarkan untuk gestur lain, mis. geser turun).
 */
@Composable
private fun SquareProgressFrame(
    frameSize: Dp,
    progress: Float,
    enabled: Boolean,
    color: () -> Color,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val framePx = with(density) { frameSize.toPx() }
    val strokePx = with(density) { FrameStroke.toPx() }
    val outerRadiusPx = with(density) { (CoverCorner + FrameGap).toPx() }
    val ignoreInsetPx = with(density) { (FrameGap + FrameTouchInset).toPx() }
    val geometry = remember(framePx, strokePx, outerRadiusPx) {
        FrameGeometry(framePx, outerRadiusPx - strokePx / 2f, strokePx / 2f)
    }
    val segment = remember { Path() }
    // Nilai terbaru untuk dibaca dari pointerInput, yang tidak dibuat ulang tiap recompose
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinish by rememberUpdatedState(onFinish)

    Box(
        modifier = Modifier
            .size(frameSize)
            .pointerInput(enabled, geometry, ignoreInsetPx) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val p = down.position
                    val inCover = p.x > ignoreInsetPx && p.x < size.width - ignoreInsetPx &&
                            p.y > ignoreInsetPx && p.y < size.height - ignoreInsetPx
                    if (inCover) return@awaitEachGesture
                    down.consume()
                    currentOnChange(geometry.fractionAt(p))
                    drag(down.id) { change ->
                        change.consume()
                        currentOnChange(geometry.fractionAt(change.position))
                    }
                    currentOnFinish()
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = progress.coerceIn(0f, 1f)
            val c = color()
            drawPath(geometry.path, CardTrack, style = Stroke(width = strokePx, cap = StrokeCap.Round))
            if (p > 0f) {
                geometry.segment(p, segment)
                drawPath(segment, c, style = Stroke(width = strokePx, cap = StrokeCap.Round))
            }
            val knob = geometry.position(p)
            if (knob.isSpecified) {
                drawCircle(c, radius = 7.dp.toPx(), center = knob)
                drawCircle(CardOnInk, radius = 3.dp.toPx(), center = knob)
            }
        }
        Box(
            modifier = Modifier
                .padding(FrameGap)
                .fillMaxSize()
                .shadow(10.dp, RoundedCornerShape(CoverCorner), clip = true),
            content = content
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Lirik, kartu berikutnya, dan tombol
// ---------------------------------------------------------------------------------------------

/**
 * Tiga baris lirik rata tengah: sebelumnya (redup), sekarang (accent), berikutnya (redup), dengan ukuran kecil.
 * Ujung atas dan bawah memudar (gradasi) seperti tampilan lirik di player default.
 * Tingginya dikunci supaya kontrol di bawahnya tidak bergeser saat lirik berganti, atau belum/tidak ada.
 */
@Composable
private fun CardLyrics(
    lines: List<LyricLine>?,
    positionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasLyrics = !lines.isNullOrEmpty()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clickable(
                enabled = hasLyrics,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        when {
            lines == null -> Text("Memuat lirik…", fontSize = 14.sp, color = CardInk.copy(alpha = 0.5f))
            lines.isEmpty() -> Text("Lirik tidak tersedia", fontSize = 14.sp, color = CardInk.copy(alpha = 0.5f))
            else -> {
                val index = lines.indexOfLast { it.timeMs <= positionMs }
                AnimatedContent(
                    targetState = index,
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInVertically(tween(300)) { dir * it / 4 } + fadeIn(tween(300))) togetherWith
                                (slideOutVertically(tween(300)) { -dir * it / 4 } + fadeOut(tween(200)))
                    },
                    label = "cardLyrics"
                ) { i ->
                    // Baris kosong (jeda instrumental) ditandai not; baris yang tidak ada dibiarkan kosong
                    val previous = lines.getOrNull(i - 1)?.text?.ifBlank { "♪" }.orEmpty()
                    val current = if (i >= 0) lines[i].text.ifBlank { "♪" } else ""
                    val next = lines.getOrNull(i + 1)?.text?.ifBlank { "♪" }.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                // Ujung atas (lirik sebelumnya) dan bawah (lirik berikutnya) memudar.
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.3f to Color.Black,
                                        0.7f to Color.Black,
                                        1f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CardLyricLine(previous, current = false)
                        CardLyricLine(current, current = true)
                        CardLyricLine(next, current = false)
                    }
                }
            }
        }
    }
}

/** Satu lirik; kalau panjang turun ke baris berikutnya (tanpa titik-titik), seperti di player default. */
@Composable
private fun CardLyricLine(text: String, current: Boolean) {
    Text(
        text = text,
        fontSize = if (current) 16.sp else 13.sp,
        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
        color = if (current) CardAccent else CardInk.copy(alpha = 0.35f),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    )
}

/** Kartu lagu berikutnya: cover kecil, artis, judul, dan tombol putar. Mengetuknya memutar lagu itu. */
@Composable
private fun NextUpCard(next: Song?, loading: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CardSurface)
            .clickable(enabled = next != null, onClick = onPlay)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (next == null) {
            Text(
                text = if (loading) "Memuat lagu berikutnya…" else "Tidak ada lagu berikutnya",
                fontSize = 14.sp,
                color = CardInk.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            return@Row
        }
        AsyncImage(
            model = next.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CardInk.copy(alpha = 0.10f))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = next.artist,
                fontSize = 11.sp,
                color = CardInk.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = next.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CardInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(CardAccentFill, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(AppIcons.Play, "Putar", tint = CardOnAccentFill, modifier = Modifier.size(16.dp))
        }
    }
}

/** Tombol tanpa latar dengan area ketuk 44 dp. */
@Composable
private fun CardIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}