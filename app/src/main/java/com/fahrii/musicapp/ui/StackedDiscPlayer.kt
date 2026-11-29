package com.fahrii.musicapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.verticalDrag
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.fahrii.musicapp.data.LyricLine
import com.fahrii.musicapp.data.Song
import com.fahrii.musicapp.player.RepeatMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tampilan halaman Sedang Diputar untuk [com.fahrii.musicapp.data.PlayerUiStyle.OPTION_2]:
 * cakram cover bertumpuk, seekbar melengkung di sisi bawah cakram, dan satu baris lirik di bawah
 * kontrol (diketuk untuk membuka lirik penuh). Tidak ada bar navigasi bawah.
 *
 * Hanya isi layarnya. State, pemuatan lirik, dialog, antrean, dan lirik penuh tetap dikelola
 * [NowPlayingScreen], supaya perilakunya sama dengan gaya Default.
 */

// Warna tema terang untuk gaya ini (sama dengan pratinjau di Pengaturan)
private val DiscBgTop = Color(0xFFD5D5D8)
private val DiscBgBottom = Color(0xFFEEEEEF)
private val DiscInk = Color(0xFF151517)
private val DiscFallback = Color(0xFF2B2B2E)

// Geometri tumpukan, dalam satuan jari-jari cakram utama (R)
private const val FRONT_CENTER_R = 2.625f // pusat cakram utama dari tepi atas area
private const val FRONT_TOP_R = FRONT_CENTER_R - 1f
private const val STACK_HEIGHT_R = 3.95f // tinggi seluruh tumpukan + busur
private const val ARC_RADIUS_R = 1.21f
private const val ARC_START_DEG = 20f
private const val ARC_END_DEG = 180f

// Posisi tiap "slot" tumpukan. Slot 0 = cakram utama, 1 dan 2 = lagu berikutnya yang mengintip di atas,
// -1 = lagu sebelumnya (tersembunyi di bawah, masuk saat digeser ke atas). Nilai pecahan = sedang bergeser.
private fun slotOffset(s: Float): Float = when {
    s <= -1f -> 1.15f
    s <= 0f -> lerp(1.15f, 0f, s + 1f)
    s <= 1f -> lerp(0f, -1f, s)
    s <= 2f -> lerp(-1f, -1.68f, s - 1f)
    else -> lerp(-1.68f, -2.2f, (s - 2f).coerceAtMost(1f))
}

private fun slotScale(s: Float): Float = when {
    s <= -1f -> 0.895f
    s < 0f -> lerp(0.895f, 1f, s + 1f)
    s < 1f -> lerp(1f, 0.895f, s)
    else -> 0.895f
}

private fun slotAlpha(s: Float): Float = when {
    s <= -1f -> 0f
    s < 0f -> s + 1f
    s <= 2f -> 1f
    s < 3f -> 3f - s
    else -> 0f
}

private fun angleOf(center: Offset, point: Offset): Float {
    var a = Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())).toFloat()
    if (a < 0f) a += 360f
    return a
}

/** Sudut sentuhan -> progres 0..1. Busur berjalan dari kiri (180°) lewat bawah ke kanan (20°). */
private fun seekFraction(angle: Float): Float = when {
    angle in ARC_START_DEG..ARC_END_DEG -> (ARC_END_DEG - angle) / (ARC_END_DEG - ARC_START_DEG)
    angle > ARC_END_DEG && angle <= 270f -> 0f
    else -> 1f
}

private fun formatDiscTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
internal fun StackedDiscBody(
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
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var heartBurst by remember { mutableStateOf(HeartBurst()) }

    // Geser cakram: t > 0 = menuju lagu berikutnya (cakram digeser ke bawah), t < 0 = lagu sebelumnya.
    // Satuan t = satu langkah slot (jarak cakram utama ke cakram di atasnya).
    var dragT by remember { mutableFloatStateOf(0f) }
    var committedFromUrl by remember { mutableStateOf<String?>(null) }
    var committing by remember { mutableStateOf(false) }

    // Nilai terbaru untuk dibaca dari pointerInput, yang tidak dibuat ulang tiap recompose
    val currentSong by rememberUpdatedState(song)
    val currentIsLiked by rememberUpdatedState(isLiked)
    val hasNextSong by rememberUpdatedState(state.nextSong != null)
    val hasPreviousSong by rememberUpdatedState(state.previousSong != null)
    val seekableNow by rememberUpdatedState(seekEnabled)
    val onSeekChangeNow by rememberUpdatedState(onSeekChange)
    val onSeekFinishNow by rememberUpdatedState(onSeekFinish)
    val onToggleLikeNow by rememberUpdatedState(onToggleLike)

    // Setelah lagu berganti lewat geseran, cakram baru sudah di tengah: reset posisi geser
    LaunchedEffect(song.url) {
        dragT = 0f
        committedFromUrl = null
    }

    // Selama menunggu lagu berganti, posisi tetap di sisi tujuan; begitu lagu berganti posisi langsung 0
    // (di frame yang sama) supaya tidak ada kedipan.
    fun shift(): Float =
        if (committedFromUrl != null && currentSong.url != committedFromUrl) 0f else dragT

    // Cakram yang ditampilkan per slot. Untuk slot 2 dan 3 dipakai urutan antrean, jadi hanya saat shuffle mati
    // (dengan shuffle, urutan putar sebenarnya tidak sama dengan urutan antrean).
    val slots = remember(song, state.nextSong, state.previousSong, state.queue, state.currentIndex, state.shuffleEnabled) {
        buildList<Pair<Int, Song>> {
            val seen = HashSet<String>()
            fun put(slot: Int, s: Song?) {
                if (s != null && seen.add(s.url)) add(slot to s)
            }
            put(0, song)
            put(1, state.nextSong)
            put(-1, state.previousSong)
            if (!state.shuffleEnabled) {
                put(2, state.queue.getOrNull(state.currentIndex + 2))
                put(3, state.queue.getOrNull(state.currentIndex + 3))
            }
        }.sortedByDescending { it.first } // yang paling belakang digambar paling awal
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DiscBgTop, DiscBgBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Bar atas: kembali di kiri; suka, opsi, dan antrean di kanan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscIconButton(onClick = onBack) {
                    Icon(AppIcons.BackArrow, "Kembali", tint = DiscInk, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                DiscIconButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (isLiked) AppIcons.HeartFilled else AppIcons.Heart,
                        contentDescription = "Suka",
                        tint = if (isLiked) HeartColor else DiscInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
                DiscIconButton(onClick = onOpenMenu) {
                    Icon(AppIcons.MoreVert, "Opsi", tint = DiscInk, modifier = Modifier.size(22.dp))
                }
                DiscIconButton(onClick = onOpenQueue) {
                    Icon(AppIcons.Queue, "Antrean", tint = DiscInk, modifier = Modifier.size(22.dp))
                }
            }

            // Area cakram + busur progres. Ukurannya menyesuaikan sisa ruang layar.
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val radius = minOf(maxWidth / 2.6f, maxHeight / STACK_HEIGHT_R).coerceAtLeast(40.dp)
                val topPad = ((maxHeight - radius * STACK_HEIGHT_R) / 2f).coerceAtLeast(0.dp)
                val discTop = topPad + radius * FRONT_TOP_R
                val centerY = topPad + radius * FRONT_CENTER_R
                val density = LocalDensity.current
                val radiusPx = with(density) { radius.toPx() }
                val centerYPx = with(density) { centerY.toPx() }

                fun onDragDelta(dy: Float) {
                    if (committing) return
                    val target = dragT + dy / radiusPx
                    // Tidak ada lagu di arah itu: geseran terasa berat
                    val hasTarget = if (target > 0f) hasNextSong else hasPreviousSong
                    val factor = if (hasTarget) 1f else 0.25f
                    dragT = (dragT + dy / radiusPx * factor).coerceIn(-1f, 1f)
                }

                fun onDragEnd(velocityY: Float) {
                    if (committing) return
                    val t = dragT
                    val goingNext = t > 0f
                    val hasTarget = if (goingNext) hasNextSong else hasPreviousSong
                    val farEnough = abs(t) > 0.3f
                    val fastEnough = abs(velocityY) > 1200f && velocityY * t > 0f && abs(t) > 0.08f
                    scope.launch {
                        if (hasTarget && (farEnough || fastEnough)) {
                            committing = true
                            val startUrl = currentSong.url
                            committedFromUrl = startUrl
                            animate(t, if (goingNext) 1f else -1f, animationSpec = tween(180)) { v, _ -> dragT = v }
                            if (goingNext) viewModel.next() else viewModel.skipToPrevious()
                            val changed = withTimeoutOrNull(1_500) {
                                snapshotFlow { currentSong.url }.first { it != startUrl }
                            }
                            if (changed == null) {
                                // Lagu tidak berganti (mis. gagal): kembalikan tumpukan ke tengah
                                committedFromUrl = null
                                animate(dragT, 0f, animationSpec = tween(320)) { v, _ -> dragT = v }
                            }
                            committing = false
                        } else {
                            animate(t, 0f, animationSpec = tween(320)) { v, _ -> dragT = v }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Ketuk dua kali cakram utama = suka
                        .pointerInput(radiusPx, centerYPx) {
                            detectTapGestures(onDoubleTap = { pos ->
                                val c = Offset(size.width / 2f, centerYPx)
                                if ((pos - c).getDistance() <= radiusPx * 1.1f) {
                                    val willLike = !currentIsLiked
                                    onToggleLikeNow()
                                    heartBurst = HeartBurst(id = heartBurst.id + 1, liked = willLike)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            })
                        }
                        // Sentuhan di busur = seek; sentuhan di tempat lain = geser vertikal ganti lagu
                        .pointerInput(radiusPx, centerYPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val center = Offset(size.width / 2f, centerYPx)
                                val dist = (down.position - center).getDistance()
                                val angle = angleOf(center, down.position)
                                val bandInner = radiusPx * 1.08f
                                val bandOuter = radiusPx * ARC_RADIUS_R + 28.dp.toPx()
                                val onRing = seekableNow && dist in bandInner..bandOuter && angle in 5f..195f
                                if (onRing) {
                                    down.consume()
                                    onSeekChangeNow(seekFraction(angle))
                                    drag(down.id) { change ->
                                        change.consume()
                                        onSeekChangeNow(seekFraction(angleOf(center, change.position)))
                                    }
                                    onSeekFinishNow()
                                } else {
                                    val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                        change.consume()
                                        onDragDelta(overSlop)
                                    }
                                    if (slop != null) {
                                        val tracker = VelocityTracker()
                                        tracker.addPosition(slop.uptimeMillis, slop.position)
                                        val finished = verticalDrag(slop.id) { change ->
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            onDragDelta(change.positionChange().y)
                                            change.consume()
                                        }
                                        onDragEnd(if (finished) tracker.calculateVelocity().y else 0f)
                                    }
                                }
                            }
                        }
                ) {
                    // Busur progres di sisi bawah cakram utama, lengkap dengan penanda posisi
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, centerYPx)
                        val r = radiusPx * ARC_RADIUS_R
                        val topLeft = Offset(c.x - r, c.y - r)
                        val arcSize = Size(r * 2f, r * 2f)
                        val strokeW = 3.dp.toPx()
                        val p = sliderValue.coerceIn(0f, 1f)
                        val sweepTotal = ARC_END_DEG - ARC_START_DEG
                        drawArc(
                            color = DiscInk.copy(alpha = 0.28f),
                            startAngle = ARC_START_DEG,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val knobAngle = ARC_END_DEG - sweepTotal * p
                        drawArc(
                            color = DiscInk.copy(alpha = 0.85f),
                            startAngle = knobAngle,
                            sweepAngle = ARC_END_DEG - knobAngle,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val rad = Math.toRadians(knobAngle.toDouble())
                        val knob = Offset(c.x + r * cos(rad).toFloat(), c.y + r * sin(rad).toFloat())
                        drawCircle(DiscInk.copy(alpha = 0.9f), radius = 7.dp.toPx(), center = knob)
                        drawCircle(Color.White, radius = 3.dp.toPx(), center = knob)
                    }

                    // Cakram bertumpuk: yang paling belakang digambar lebih dulu
                    slots.forEach { (slot, s) ->
                        key(s.url) {
                            DiscLayer(
                                song = s,
                                slot = slot,
                                shift = { shift() },
                                radius = radius,
                                top = discTop,
                                artist = if (slot == 0) displayArtist else s.artist,
                                onArtistClick = onOpenArtist
                            )
                        }
                    }

                    // Hati yang muncul di tengah cakram utama setelah diketuk dua kali
                    DoubleTapHeartBurst(
                        burst = heartBurst,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = discTop)
                            .size(radius * 2)
                    )
                }
            }

            Text(
                text = "${formatDiscTime(shownPositionMs)} / ${formatDiscTime(shownDurationMs)}",
                fontSize = 12.sp,
                color = DiscInk.copy(alpha = 0.55f)
            )
            state.error?.let {
                Spacer(Modifier.height(4.dp))
                Text(text = it, fontSize = 12.sp, color = Color(0xFFD64545), textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(16.dp))

            // Kontrol
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscIconButton(onClick = viewModel::toggleShuffle) {
                    Icon(
                        imageVector = AppIcons.Shuffle,
                        contentDescription = "Shuffle",
                        tint = DiscInk.copy(alpha = if (state.shuffleEnabled) 1f else 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                DiscIconButton(onClick = viewModel::previous, modifier = Modifier.size(56.dp)) {
                    Icon(AppIcons.SkipPrevious, "Sebelumnya", tint = DiscInk, modifier = Modifier.size(28.dp))
                }
                DiscIconButton(
                    onClick = viewModel::togglePlayPause,
                    modifier = Modifier
                        .size(64.dp)
                        .background(DiscInk, CircleShape)
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                DiscIconButton(
                    onClick = viewModel::next,
                    enabled = state.hasNext,
                    modifier = Modifier
                        .size(56.dp)
                        .alpha(if (state.hasNext) 1f else 0.4f)
                ) {
                    Icon(AppIcons.SkipNext, "Berikutnya", tint = DiscInk, modifier = Modifier.size(28.dp))
                }
                DiscIconButton(onClick = viewModel::cycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) AppIcons.RepeatOne else AppIcons.Repeat,
                        contentDescription = "Repeat",
                        tint = DiscInk.copy(alpha = if (state.repeatMode != RepeatMode.OFF) 1f else 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Satu baris lirik ala Spotify, rata kiri; diketuk untuk membuka lirik penuh
            LyricLineStrip(
                lines = lyrics,
                positionMs = lyricPositionMs,
                color = DiscInk,
                onClick = onOpenLyrics
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Satu cakram dalam tumpukan. Posisi, ukuran, dan transparansinya dihitung dari selisih [slot] dengan
 * [shift] di fase gambar, jadi menggeser tumpukan tidak memicu recompose tiap frame.
 */
@Composable
private fun BoxScope.DiscLayer(
    song: Song,
    slot: Int,
    shift: () -> Float,
    radius: Dp,
    top: Dp,
    artist: String,
    onArtistClick: () -> Unit
) {
    val isFront = slot == 0
    // Hanya cakram utama yang ikut transisi cover dengan mini player
    val sharedModifier = if (isFront) Modifier.coverSharedElement(song.url) else Modifier
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = top)
            .size(radius * 2)
            .graphicsLayer {
                val s = slot - shift()
                translationY = slotOffset(s) * radius.toPx()
                val sc = slotScale(s)
                scaleX = sc
                scaleY = sc
                alpha = slotAlpha(s)
            }
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(sharedModifier)
                .clip(if (isFront) CoverMorphShape else CircleShape)
                .background(DiscFallback)
                .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
        )
        // Judul dan artis di dalam cakram; memudar saat cakram menjauh dari posisi utama
        if (slot in -1..1) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (1f - abs(slot - shift())).coerceIn(0f, 1f) }
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.12f),
                            1f to Color.Black.copy(alpha = 0.55f)
                        )
                    )
                    .padding(horizontal = radius * 0.3f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = artist,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(
                        enabled = isFront,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onArtistClick
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = song.title,
                    fontFamily = outfitFamily(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Satu baris lirik yang sedang dinyanyikan, rata kiri seperti di Spotify. Lirik panjang membungkus
 * sampai dua baris. Tingginya dikunci supaya kontrol di atasnya tidak bergeser saat lirik berganti,
 * atau saat lirik belum/tidak ada (ruangnya tetap disisakan, isinya kosong).
 */
@Composable
private fun LyricLineStrip(
    lines: List<LyricLine>?,
    positionMs: Long,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasLyrics = !lines.isNullOrEmpty()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(
                enabled = hasLyrics,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (lines != null && lines.isNotEmpty()) {
            val index = lines.indexOfLast { it.timeMs <= positionMs }
            AnimatedContent(
                targetState = index,
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInVertically(tween(300)) { dir * it / 3 } + fadeIn(tween(300))) togetherWith
                            (slideOutVertically(tween(300)) { -dir * it / 3 } + fadeOut(tween(200)))
                },
                label = "lyricStrip"
            ) { i ->
                // Baris kosong (jeda instrumental) ditandai not, sebelum baris pertama dikosongkan
                val text = if (i >= 0) lines[i].text.ifBlank { "♪" } else ""
                Text(
                    text = text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** Tombol tanpa latar dengan area ketuk 44 dp. */
@Composable
private fun DiscIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        // Ukuran dari pemanggil (kalau ada) dipasang lebih dulu, jadi menang atas 44 dp bawaan
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}