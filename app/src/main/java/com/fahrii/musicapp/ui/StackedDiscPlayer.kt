package com.fahrii.musicapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.fahrii.musicapp.CrossfadeState
import com.fahrii.musicapp.data.ChartRepository
import com.fahrii.musicapp.data.LyricLine
import com.fahrii.musicapp.data.MusicRepository
import com.fahrii.musicapp.data.Song
import com.fahrii.musicapp.player.RepeatMode
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tampilan halaman Sedang Diputar untuk [com.fahrii.musicapp.data.PlayerUiStyle.OPTION_2]:
 * cakram cover bertumpuk, seekbar melengkung di sisi bawah cakram, dan satu baris lirik di antara
 * cakram dan kontrol (diketuk untuk membuka lirik penuh). Tidak ada bar navigasi bawah.
 *
 * Ikon antrean membuka "mode antrean" di tempat (bukan bottom sheet): tumpukan cakram naik ke atas sampai
 * cakram utama dekat bar atas, busur seekbar dan baris lirik memudar, lalu daftar lagu berikutnya (judul dan
 * durasi) muncul di bawah cakram. Ikon antrean berganti panah ke bawah untuk menutupnya, seperti desain referensi.
 *
 * Hanya isi layarnya. State, pemuatan lirik, dialog, antrean, dan lirik penuh tetap dikelola
 * [NowPlayingScreen], supaya perilakunya sama dengan gaya Default.
 */

// Warna gaya ini mengikuti tema: gelap = latar sama dengan beranda, ikon putih, garis belakang cakram accent;
// terang = latar gradasi accent yang dipucatkan, ikon hampir hitam, garis belakang cakram accent (lebih gelap). Sama dengan
// pratinjau di Pengaturan. Getter (bukan nilai tetap) supaya ikut berganti saat tema diubah.
private val DiscDark: Boolean get() = Sonora.isDark
private val DiscBg: Brush
    get() = if (DiscDark) Brush.verticalGradient(listOf(Sonora.DarkBackground, Sonora.DarkBackground))
    else Brush.verticalGradient(listOf(Sonora.PlayerLightTop, Sonora.PlayerLightBottom))
private val DiscInk: Color get() = if (DiscDark) Color.White else Color(0xFF151517) // ikon dan teks
private val DiscOnInk: Color get() = if (DiscDark) Sonora.DarkBackground else Color.White // isi di atas elemen DiscInk
private val DiscTrack: Color get() = Sonora.AccentFill // kolom dan jalur busur: warna yang sama dengan toggle dan navbar
// Kolom di belakang cakram: accent di mode gelap, putih transparan di mode terang (jalur busur tetap accent)
private val DiscColumn: Color get() = if (DiscDark) Sonora.AccentFill else Color.White
private val DiscColumnAlphaTop: Float get() = if (DiscDark) 0.18f else 0.35f
private val DiscColumnAlphaBottom: Float get() = if (DiscDark) 0.32f else 0.55f
private val DiscTrackAlpha: Float get() = if (DiscDark) 0.5f else 0.7f
private val DiscGlow: Color get() = if (DiscDark) Sonora.accentFor(dark = true) else Color.White
private val DiscGlowAlpha: Float get() = if (DiscDark) 0.28f else 0.9f
private val DiscEdge: Color get() = if (DiscDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
private val DiscFallback = Color(0xFF2B2B2E)

// Geometri tumpukan, dalam satuan jari-jari cakram utama (R)
// Ukuran cakram mengikuti desain referensi: diameter cakram utama sekitar 56% lebar layar, jadi busur seekbar
// (1,21 R) kira-kira 70% lebar layar dan tidak mepet ke tepi layar.
// Tumpukan tetap menempel ke TEPI ATAS LAYAR (bar notifikasi): ujung atas cakram ke-4 selalu pas di tepi layar.
// Karena cakram dikecilkan, jarak antar cakram menyesuaikan sisa tinggi layar (lihat SLOT3_MIN_R / SLOT3_MAX_R).
private const val FRONT_WIDTH_FRACTION = 0.56f // diameter cakram utama / lebar layar
private const val SLOT3_MIN_R = 2.2f // jarak pusat cakram ke-4 ke pusat cakram utama: paling rapat
private const val SLOT3_MAX_R = 3.3f // paling renggang (di atas ini cakram mulai terpisah satu sama lain)
private const val SLOT2_RATIO = 0.567f // posisi cakram ke-3 sebagai rasio dari jarak cakram ke-2 sampai ke-4
private const val ARC_RADIUS_R = 1.21f
private const val ARC_BOTTOM_PAD_R = 0.14f // ruang di bawah busur sebelum baris lirik
private const val ARC_REST_ALPHA = 0.9f // alfa busur progres saat tidak crossfade
private const val ARC_RAINBOW_CYCLE_MS = 4_000 // satu putaran warna pelangi busur (UI default 1 detik)
private const val ARC_RAINBOW_VALUE = 0.72f // kecerahan pelangi busur; di bawah 1 = lebih gelap
private const val CROSSFADE_LABEL_MS = 300 // lama label "Crossfading" muncul/hilang
private const val ARC_START_DEG = 0f
private const val ARC_END_DEG = 180f
private const val BACK_DISC_SCALE = 0.895f // skala cakram yang mengintip; lebar kolom abu mengikutinya

// Animasi "tempat pengambilan bola bowling" saat lagu berganti: cakram paling bawah keluar, lalu cakram di
// atasnya meluncur turun satu per satu berurutan, masing-masing mendarat dengan dua pantulan kecil.
private const val CASCADE_STAGGER = 0.07f // detik: jeda antar cakram (yang di atas menyusul yang di bawah)
private const val CASCADE_DROP = 0.40f // detik: satu cakram jatuh sampai selesai memantul
private const val CASCADE_PREV = 0.28f // detik: animasi ke lagu sebelumnya (halus, tanpa pantulan)
private const val CASCADE_REBOUND_1 = 0.14f // tinggi pantulan pertama, satuan langkah slot (1 = jarak antar cakram)
private const val CASCADE_REBOUND_2 = 0.04f // tinggi pantulan kedua

/** Lagu di tengah beserta lagu di atas (berikutnya) dan di bawah (sebelumnya) yang sedang ditampilkan. */
private data class DiscStackSnapshot(val url: String, val nextUrl: String?, val prevUrl: String?)

/** Awalan URL cakram kosong yang menahan tempat selama lagu rekomendasi diambil; bukan lagu sungguhan. */
private const val DISC_PLACEHOLDER_PREFIX = "placeholder-disc:"

private fun placeholderDiscSong(slot: Int) = Song(
    url = "$DISC_PLACEHOLDER_PREFIX$slot",
    title = "",
    artist = "",
    thumbnailUrl = null,
    durationSeconds = -1L
)

/**
 * Kerangka cakram yang sedang dimuat: lingkaran gelap dengan kilau yang bergerak melintang. Kalau [withLines],
 * ada dua garis di tengah yang menggantikan artis dan judul.
 */
@Composable
private fun DiscShimmer(withLines: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "discShimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1500, easing = LinearEasing)),
        label = "discShimmerShift"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(DiscFallback)
            .drawBehind {
                // Dibaca di fase gambar, jadi kilau bergerak tanpa recompose
                val w = size.width
                val x = shift * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent),
                        start = Offset(x - w * 0.4f, 0f),
                        end = Offset(x + w * 0.4f, size.height * 0.3f)
                    )
                )
            }
            .border(1.dp, DiscEdge, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (withLines) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth(0.34f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.58f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                )
            }
        }
    }
}

/** Arah perpindahan dari tumpukan [prev] ke lagu [newUrl]: 1 = berikutnya, -1 = sebelumnya, 0 = loncat. */
private fun discTransitionDir(prev: DiscStackSnapshot, newUrl: String): Int = when (newUrl) {
    prev.nextUrl -> 1
    prev.prevUrl -> -1
    else -> 0
}

/** Lama seluruh animasi (detik): sampai cakram teratas selesai memantul. */
private fun cascadeTotal(dir: Int): Float = if (dir > 0) CASCADE_DROP + 4 * CASCADE_STAGGER else CASCADE_PREV

/**
 * Sisa jarak jatuh satu cakram pada waktu relatif [u] (0..1): 1 = masih di posisi awal (satu langkah di atas),
 * 0 = mendarat. Jatuh dengan percepatan (seperti gravitasi), lalu memantul naik dua kali dengan tinggi mengecil.
 */
private fun dropRemaining(u: Float): Float {
    val fall = 0.55f
    val bounce1 = 0.28f
    return when {
        u <= 0f -> 1f
        u < fall -> 1f - (u / fall) * (u / fall)
        u < fall + bounce1 -> {
            val v = (u - fall) / bounce1
            4f * CASCADE_REBOUND_1 * v * (1f - v)
        }
        u < 1f -> {
            val v = (u - fall - bounce1) / (1f - fall - bounce1)
            4f * CASCADE_REBOUND_2 * v * (1f - v)
        }
        else -> 0f
    }
}

/**
 * Kemajuan (0..1) cakram yang tadinya di slot [k] pada [t] detik sejak animasi dimulai. Untuk lagu berikutnya
 * (dir > 0) cakram di slot 0 (yang selesai) keluar duluan ke bawah tanpa pantulan; tiap cakram di atasnya mulai
 * [CASCADE_STAGGER] detik setelah cakram di bawahnya, jadi seperti bola yang menggelinding turun satu per satu.
 */
private fun cascadeProgress(dir: Int, k: Int, t: Float): Float {
    if (dir > 0) {
        if (k <= 0) {
            val u = (t / (CASCADE_DROP * 0.45f)).coerceIn(0f, 1f)
            return u * u
        }
        val u = ((t - k.coerceAtMost(4) * CASCADE_STAGGER) / CASCADE_DROP).coerceIn(0f, 1f)
        return 1f - dropRemaining(u)
    }
    val inv = 1f - (t / CASCADE_PREV).coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

// Mode antrean
private val LyricStripSpace = 72.dp // baris lirik (56 dp) + padding atas dan bawah 8 dp; sekarang ada di dasar area cakram
private val QueueDiscTopGap = 12.dp // jarak ujung atas cakram utama ke bar atas saat mode antrean
private val QueueListGap = 16.dp // jarak ujung bawah cakram utama ke daftar lagu
private val QueueRowHeight = 56.dp
private const val QUEUE_DURATION_LOOKUPS = 12 // paling banyak berapa lagu teratas di antrean yang durasinya dicari

// Bar atas (kembali, suka, opsi, antrean): padding atas + tinggi. Dipakai untuk menarik kolom abu sampai ke atas layar.
private val TopBarPadTop = 8.dp
private val TopBarHeight = 48.dp

// Posisi tiap "slot" tumpukan. Slot 0 = cakram utama, 1 sampai 3 = lagu berikutnya yang mengintip di atas
// (slot 4 tersembunyi, masuk ke slot 3 saat digeser), -1 = lagu sebelumnya (tersembunyi di bawah, masuk saat
// digeser ke atas). Nilai pecahan = sedang bergeser.
private fun slotOffset(s: Float, slot3: Float): Float {
    val slot2 = 1f + (slot3 - 1f) * SLOT2_RATIO // jarak (ke atas) cakram ke-3
    return when {
        s <= -1f -> 1.15f
        s <= 0f -> lerp(1.15f, 0f, s + 1f)
        s <= 1f -> lerp(0f, -1f, s)
        s <= 2f -> lerp(-1f, -slot2, s - 1f)
        s <= 3f -> lerp(-slot2, -slot3, s - 2f)
        else -> lerp(-slot3, -(slot3 + 0.4f), (s - 3f).coerceAtMost(1f))
    }
}

private fun slotScale(s: Float): Float = when {
    s <= -1f -> BACK_DISC_SCALE
    s < 0f -> lerp(BACK_DISC_SCALE, 1f, s + 1f)
    s < 1f -> lerp(1f, BACK_DISC_SCALE, s)
    else -> BACK_DISC_SCALE
}

private fun slotAlpha(s: Float): Float = when {
    s <= -1f -> 0f
    s < 0f -> ((s + 1f) / 0.75f).coerceIn(0f, 1f) // tetap pekat sedikit melewati tengah (pantulan)
    s <= 3f -> 1f
    s < 4f -> 4f - s
    else -> 0f
}

private fun angleOf(center: Offset, point: Offset): Float {
    var a = Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())).toFloat()
    if (a < 0f) a += 360f
    return a
}

/** Sudut sentuhan -> progres 0..1. Busur simetris: dari kiri (180°) lewat bawah ke kanan (0°). */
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
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var heartBurst by remember { mutableStateOf(HeartBurst()) }

    // Mode antrean: 0 = tampilan biasa, 1 = tumpukan cakram sudah naik dan daftar antrean terlihat.
    // Dibaca hanya di fase gambar/layout (lambda graphicsLayer, drawBehind, Canvas) supaya animasinya
    // tidak memicu recompose tiap frame.
    var queueOpen by remember { mutableStateOf(false) }
    val queueProgress = remember { Animatable(0f) }
    val queueVisible by remember { derivedStateOf { queueProgress.value > 0f } }
    // Tanda crossfade seperti UI default: busur progres berwarna pelangi dan label "Crossfading" di dekat waktu
    val isCrossfading by CrossfadeState.isCrossfading.collectAsState()
    val isCrossfadePreparing by CrossfadeState.isPreparing.collectAsState()
    val showCrossfadeLabel = isCrossfading || isCrossfadePreparing
    // Alfa 0,85 hanya berlaku saat biasa; selama crossfade pelanginya solid (alfa 1) seperti seekbar UI default.
    // Dengan alfa transparan pelangi jadi pucat/terlalu terang di atas latar tema.
    val arcProgressColor = rememberCrossfadeTrackColorProvider(
        active = isCrossfading,
        rest = DiscInk,
        restAlpha = ARC_REST_ALPHA,
        cycleMs = ARC_RAINBOW_CYCLE_MS,
        rainbowValue = ARC_RAINBOW_VALUE
    )

    fun setQueueOpen(open: Boolean) {
        queueOpen = open
        scope.launch {
            queueProgress.animateTo(
                targetValue = if (open) 1f else 0f,
                animationSpec = tween(if (open) 420 else 360, easing = FastOutSlowInEasing)
            )
        }
    }
    // Tombol back menutup antrean dulu, baru menutup pemutar
    BackHandler(enabled = queueOpen) { setQueueOpen(false) }

    // Durasi lagu di antrean yang tidak diketahui dari sumbernya (mis. lagu dari chart): dicari saat antrean
    // dibuka, dua pencarian sekaligus karena tiap pencarian cukup berat. Kunci = url lagu; nilai <= 0 berarti
    // sudah dicoba tapi tidak ketemu (tidak dicoba lagi).
    val queueDurations = remember { mutableStateMapOf<String, Long>() }
    LaunchedEffect(queueOpen, state.queue, state.currentIndex) {
        if (!queueOpen) return@LaunchedEffect
        val pending = state.queue
            .drop(state.currentIndex + 1)
            .take(QUEUE_DURATION_LOOKUPS)
            .filter { it.durationSeconds <= 0 && it.url !in queueDurations }
        if (pending.isEmpty()) return@LaunchedEffect
        val gate = Semaphore(2)
        coroutineScope {
            pending.forEach { queued ->
                launch {
                    gate.withPermit {
                        val query = ChartRepository.searchQuery(queued.title, queued.artist)
                        var found: Long? = null
                        for (attempt in 0..1) {
                            val result = runCatching { MusicRepository.findSongDuration(query) }
                            if (result.isSuccess) {
                                found = result.getOrNull()
                                break
                            }
                            delay(1500)
                        }
                        queueDurations[queued.url] = found ?: -1L
                    }
                }
            }
        }
    }

    // Geser cakram: t > 0 = menuju lagu berikutnya (cakram digeser ke bawah), t < 0 = lagu sebelumnya.
    // Satuan t = satu langkah slot (jarak cakram utama ke cakram di atasnya).
    var dragT by remember { mutableFloatStateOf(0f) }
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

    // Animasi "tempat pengambilan bola bowling" saat lagu berganti. [cascadeT] = waktu (detik) sejak animasi
    // dimulai; posisi tiap cakram dihitung dari waktu itu oleh [slotPos]. [shownSlots] mencatat lagu di tengah
    // beserta lagu di atas dan di bawahnya, untuk mengetahui arah perpindahan saat lagu berganti.
    var cascadeDir by remember { mutableIntStateOf(0) } // 0 = diam, 1 = ke lagu berikutnya, -1 = ke sebelumnya
    var cascadeBase by remember { mutableFloatStateOf(0f) } // jarak (langkah slot) yang sudah ditempuh jari
    var cascadeSwapped by remember { mutableStateOf(false) } // true = lagu sudah berganti, tumpukan baru dipakai
    val cascadeT = remember { Animatable(0f) }
    var shownSlots by remember {
        mutableStateOf(DiscStackSnapshot(song.url, state.nextSong?.url, state.previousSong?.url))
    }

    // Menjalankan waktu animasi sampai selesai. Kalau lagu sudah berganti, kembali ke keadaan diam (posisi akhir
    // animasi sama persis dengan posisi diam, jadi tidak ada loncatan); kalau belum, efek pergantian lagu yang
    // menutupnya.
    suspend fun playCascade(dir: Int) {
        val total = cascadeTotal(dir)
        cascadeT.animateTo(total, tween((total * 1000).toInt(), easing = LinearEasing))
        if (cascadeSwapped) {
            cascadeDir = 0
            cascadeSwapped = false
            cascadeBase = 0f
        }
    }

    // Lagu berganti (geser, tombol next/previous, atau otomatis).
    LaunchedEffect(song.url) {
        val prev = shownSlots
        if (prev.url == song.url) return@LaunchedEffect // tampil pertama kali
        val snapshot = DiscStackSnapshot(song.url, state.nextSong?.url, state.previousSong?.url)
        if (cascadeDir != 0 && !cascadeSwapped) {
            // Lanjutan geseran: animasi sudah berjalan di tumpukan lama, tinggal pindah ke tumpukan baru
            cascadeSwapped = true
            shownSlots = snapshot
            if (cascadeT.value >= cascadeTotal(cascadeDir)) {
                cascadeDir = 0
                cascadeSwapped = false
                cascadeBase = 0f
            }
            return@LaunchedEffect
        }
        val dir = discTransitionDir(prev, song.url)
        if (dir == 0) {
            // Loncat jauh di antrean: ganti langsung tanpa animasi
            cascadeDir = 0
            cascadeSwapped = false
            cascadeBase = 0f
            dragT = 0f
            shownSlots = snapshot
            return@LaunchedEffect
        }
        val base = abs(dragT)
        cascadeT.snapTo(0f)
        cascadeBase = base
        cascadeSwapped = true
        cascadeDir = dir
        dragT = 0f
        shownSlots = snapshot
        playCascade(dir)
    }
    // Lagu di atas/bawah bisa berubah tanpa lagu tengah berganti (antrean diubah, shuffle): catat supaya arah
    // perpindahan berikutnya tetap benar. Dideklarasikan setelah efek di atas, jadi saat lagu berganti efek
    // di atas jalan lebih dulu.
    LaunchedEffect(state.nextSong?.url, state.previousSong?.url) {
        if (shownSlots.url == song.url) {
            shownSlots = DiscStackSnapshot(song.url, state.nextSong?.url, state.previousSong?.url)
        }
    }

    // Posisi cakram di slot [slot]: 0 = di tengah, 1 = satu langkah di atas, -1 = satu langkah di bawah.
    // Diam: semua cakram ikut jari (dragT). Saat animasi, cakram yang tadinya di slot k pindah ke slot k - dir;
    // setelah lagu berganti nomor slot bergeser dir langkah, jadi k = slot + dir.
    fun slotPos(slot: Int): Float {
        val prev = shownSlots
        var dir = cascadeDir
        var swapped = cascadeSwapped
        var base = cascadeBase
        var t = cascadeT.value
        if (prev.url != currentSong.url) {
            // Lagu sudah berganti tapi efek pergantian belum jalan (frame pertama): tumpukan baru harus tampak
            // sama dengan tumpukan lama supaya tidak ada kedipan.
            if (dir != 0 && !swapped) {
                swapped = true // lanjutan geseran: animasi sudah jalan, tinggal pakai tumpukan baru
            } else {
                dir = discTransitionDir(prev, currentSong.url)
                swapped = true
                base = abs(dragT)
                t = 0f
            }
        }
        if (dir == 0) return slot - dragT
        val k = if (swapped) slot + dir else slot
        val eff = base + (1f - base) * cascadeProgress(dir, k, t)
        return k - dir * eff
    }

    // Cakram yang ditampilkan per slot. Slot 2 sampai 4 memakai urutan putar sebenarnya ([PlayerUiState.upcoming]),
    // jadi tumpukannya tetap penuh dan benar walau shuffle menyala.
    val slots = remember(song, state.nextSong, state.previousSong, state.upcoming, state.isLoadingRelated) {
        buildList<Pair<Int, Song>> {
            val seen = HashSet<String>()
            fun put(slot: Int, s: Song?) {
                if (s != null && seen.add(s.url)) add(slot to s)
            }
            put(0, song)
            put(1, state.nextSong)
            put(-1, state.previousSong)
            for (k in 2..4) put(k, state.upcoming.getOrNull(k - 1))
            // Lagu rekomendasi masih diambil: slot di depan yang belum terisi diberi cakram kerangka (shimmer),
            // supaya tumpukan langsung terlihat penuh dan cakram aslinya tinggal menggantikan.
            if (state.isLoadingRelated) {
                val filled = map { it.first }.toSet()
                for (k in 1..4) if (k !in filled) add(k to placeholderDiscSong(k))
            }
        }.sortedByDescending { it.first } // yang paling belakang digambar paling awal
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DiscBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Bar atas: kembali di kiri; opsi (titik tiga) di kanan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(1f) // di atas kolom abu yang menjulur sampai ke atas layar
                    .padding(top = TopBarPadTop)
                    .height(TopBarHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscIconButton(onClick = onBack) {
                    Icon(AppIcons.BackArrow, "Kembali", tint = DiscInk, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                DiscIconButton(onClick = onOpenMenu) {
                    Icon(AppIcons.MoreVert, "Opsi", tint = DiscInk, modifier = Modifier.size(22.dp))
                }
            }

            // Area cakram + busur progres. Ukurannya menyesuaikan sisa ruang layar.
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val density = LocalDensity.current
                // Jarak dari atas area ini sampai tepi atas layar (bar notifikasi + bar atas)
                val topExtraPx = WindowInsets.statusBars.getTop(density) +
                        with(density) { (TopBarPadTop + TopBarHeight).toPx() }
                val topExtra = with(density) { topExtraPx.toDp() }
                // Lebar layar penuh = lebar area ini + padding samping (20 dp kiri dan kanan)
                val screenWidth = maxWidth + 40.dp
                // Tinggi dari tepi atas layar sampai ujung bawah area ini
                // Area ini sekarang ikut memuat baris lirik di dasarnya, jadi ruangnya dikurangi supaya ukuran
                // cakram sama seperti sebelumnya
                val totalH = maxHeight + topExtra - LyricStripSpace
                // Ukuran acuan: cakram utama setara desain referensi (bukan sebesar mungkin)
                val refRadius = screenWidth * (FRONT_WIDTH_FRACTION / 2f)
                // Batas dari tinggi layar: tumpukan (cakram ke-4 sampai busur) harus muat antara
                // tepi atas layar dan lirik, dengan jarak antar cakram di antara SLOT3_MIN_R dan SLOT3_MAX_R
                val stackExtraR = BACK_DISC_SCALE + ARC_RADIUS_R + ARC_BOTTOM_PAD_R
                val minRadius = totalH / (SLOT3_MAX_R + stackExtraR)
                val maxRadius = totalH / (SLOT3_MIN_R + stackExtraR)
                // Batas dari lebar: busur seekbar tidak boleh lebih lebar dari layar (sisakan 8 dp dari tepi)
                val widthLimit = (maxWidth + 24.dp) / (2f * ARC_RADIUS_R)
                val radius = refRadius
                    .coerceAtLeast(minRadius)
                    .coerceAtMost(maxRadius)
                    .coerceAtMost(widthLimit)
                    .coerceAtLeast(40.dp)
                // Jarak cakram ke-4 dari cakram utama: dihitung supaya ujung atasnya pas di tepi atas layar
                val slot3 = (totalH / radius - stackExtraR).coerceIn(SLOT3_MIN_R, SLOT3_MAX_R)
                // Tumpukan dimulai di tepi atas layar, yaitu di atas area ini (koordinat negatif)
                val topPad = -topExtra
                val centerY = topPad + radius * (slot3 + BACK_DISC_SCALE)
                val discTop = centerY - radius
                val radiusPx = with(density) { radius.toPx() }
                val centerYPx = with(density) { centerY.toPx() }

                // Mode antrean: cakram utama naik sampai ujung atasnya tepat di bawah bar atas, lalu daftar
                // lagu dimulai di bawahnya sampai dasar area (menimpa tempat baris lirik)
                val queueCenterY = QueueDiscTopGap + radius
                val queueShiftPx = with(density) { (centerY - queueCenterY).coerceAtLeast(0.dp).toPx() }
                val topPadPx = -topExtraPx
                val listTop = queueCenterY + radius + QueueListGap
                val listHeight = (maxHeight - listTop - 4.dp).coerceAtLeast(0.dp)

                fun onDragDelta(dy: Float) {
                    if (committing || cascadeDir != 0) return
                    val target = dragT + dy / radiusPx
                    // Tidak ada lagu di arah itu: geseran terasa berat
                    val hasTarget = if (target > 0f) hasNextSong else hasPreviousSong
                    val factor = if (hasTarget) 1f else 0.25f
                    dragT = (dragT + dy / radiusPx * factor).coerceIn(-1f, 1f)
                }

                fun onDragEnd(velocityY: Float) {
                    if (committing || cascadeDir != 0) return
                    val t = dragT
                    val goingNext = t > 0f
                    val hasTarget = if (goingNext) hasNextSong else hasPreviousSong
                    val farEnough = abs(t) > 0.3f
                    val fastEnough = abs(velocityY) > 1200f && velocityY * t > 0f && abs(t) > 0.08f
                    scope.launch {
                        if (hasTarget && (farEnough || fastEnough)) {
                            committing = true
                            val startUrl = currentSong.url
                            val dir = if (goingNext) 1 else -1
                            // Animasi langsung jalan dari posisi jari di tumpukan lama; begitu lagu berganti,
                            // efek pergantian lagu memindahkannya ke tumpukan baru tanpa putus
                            cascadeT.snapTo(0f)
                            cascadeBase = abs(t)
                            cascadeSwapped = false
                            cascadeDir = dir
                            dragT = 0f
                            if (goingNext) viewModel.next() else viewModel.skipToPrevious()
                            val cascadeJob = launch { playCascade(dir) }
                            val changed = withTimeoutOrNull(1_500) {
                                snapshotFlow { currentSong.url }.first { it != startUrl }
                            }
                            if (changed == null) {
                                // Lagu tidak berganti (mis. gagal): kembalikan tumpukan ke tengah. Posisi akhir
                                // animasi sama dengan geseran penuh (dragT = dir), lalu dikembalikan ke 0.
                                cascadeJob.join()
                                cascadeDir = 0
                                cascadeSwapped = false
                                cascadeBase = 0f
                                dragT = dir.toFloat()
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
                        // Latar abu berbentuk kolom di belakang tumpukan cakram: selebar cakram yang mengintip
                        // (kiri-kanannya mentok ke tepi cakram belakang). Mulai dari pusat cakram ke-4, jadi sudutnya
                        // tertutup cakram itu dan kotak abu tidak kelihatan di atas. Ujung atas dan bawahnya memudar
                        // halus: saat tumpukan digeser, cakram pindah dan tidak lagi menutupi ujung kolom.
                        .drawBehind {
                            val colW = radiusPx * 2f * BACK_DISC_SCALE
                            // Mode antrean: kolom ikut naik bersama cakram utama dan memanjang sampai tepi atas layar
                            val qv = queueProgress.value
                            val cy = centerYPx - queueShiftPx * qv
                            val top = lerp(centerYPx - radiusPx * slot3, topPadPx, qv)
                            val topFadeEnd = top + radiusPx * 0.3f
                            val bottomFadeStart = cy - radiusPx * 0.4f
                            val bottom = cy + radiusPx * 0.4f
                            val total = bottom - top
                            val columnBrush = Brush.verticalGradient(
                                0f to DiscColumn.copy(alpha = 0f),
                                ((topFadeEnd - top) / total) to DiscColumn.copy(alpha = DiscColumnAlphaTop),
                                ((bottomFadeStart - top) / total) to DiscColumn.copy(alpha = DiscColumnAlphaBottom),
                                1f to DiscColumn.copy(alpha = 0f),
                                startY = top,
                                endY = bottom
                            )
                            drawRect(
                                brush = columnBrush,
                                topLeft = Offset((size.width - colW) / 2f, top),
                                size = Size(colW, total)
                            )
                        }
                        // Ketuk dua kali cakram utama = suka
                        .pointerInput(radiusPx, centerYPx) {
                            detectTapGestures(onDoubleTap = { pos ->
                                val c = Offset(size.width / 2f, centerYPx)
                                if (queueProgress.value == 0f && (pos - c).getDistance() <= radiusPx * 1.1f) {
                                    val willLike = !currentIsLiked
                                    onToggleLikeNow()
                                    heartBurst = HeartBurst(id = heartBurst.id + 1, liked = willLike)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            })
                        }
                        // Sentuhan di busur = seek; sentuhan di area cover = geser vertikal ganti lagu;
                        // sentuhan di tempat lain (samping, bawah busur) diabaikan
                        .pointerInput(radiusPx, centerYPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                // Mode antrean: seek dan geser cakram dimatikan (daftar antrean yang menerima sentuhan)
                                if (queueProgress.value > 0f || queueOpen) return@awaitEachGesture
                                val center = Offset(size.width / 2f, centerYPx)
                                val dist = (down.position - center).getDistance()
                                val angle = angleOf(center, down.position)
                                val bandInner = radiusPx * 1.08f
                                val bandOuter = radiusPx * ARC_RADIUS_R + 28.dp.toPx()
                                // Area cover: selebar cakram, dari atas tumpukan sampai tepi bawah cakram utama
                                val inCover = abs(down.position.x - center.x) <= radiusPx * 1.05f &&
                                        down.position.y <= center.y + radiusPx * 1.05f
                                val onRing = seekableNow && dist in bandInner..bandOuter && (angle <= 195f || angle >= 345f)
                                if (onRing) {
                                    down.consume()
                                    onSeekChangeNow(seekFraction(angle))
                                    drag(down.id) { change ->
                                        change.consume()
                                        onSeekChangeNow(seekFraction(angleOf(center, change.position)))
                                    }
                                    onSeekFinishNow()
                                } else if (inCover) {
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
                        val qv = queueProgress.value
                        // Busur memudar cepat dan ikut naik bersama cakram saat antrean dibuka
                        val fade = (1f - qv * 2.2f).coerceIn(0f, 1f)
                        if (fade <= 0f) return@Canvas
                        val c = Offset(size.width / 2f, centerYPx - queueShiftPx * qv)
                        val r = radiusPx * ARC_RADIUS_R
                        val topLeft = Offset(c.x - r, c.y - r)
                        val arcSize = Size(r * 2f, r * 2f)
                        val strokeW = 3.dp.toPx()
                        val p = sliderValue.coerceIn(0f, 1f)
                        val sweepTotal = ARC_END_DEG - ARC_START_DEG
                        drawArc(
                            color = DiscTrack.copy(alpha = DiscTrackAlpha * fade),
                            startAngle = ARC_START_DEG,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val knobAngle = ARC_END_DEG - sweepTotal * p
                        // Dibaca di fase gambar: saat crossfade berputar pelangi tanpa recompose layar
                        val progressColor = arcProgressColor()
                        drawArc(
                            color = progressColor.copy(alpha = progressColor.alpha * fade),
                            startAngle = knobAngle,
                            sweepAngle = ARC_END_DEG - knobAngle,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val rad = Math.toRadians(knobAngle.toDouble())
                        val knob = Offset(c.x + r * cos(rad).toFloat(), c.y + r * sin(rad).toFloat())
                        drawCircle(progressColor.copy(alpha = progressColor.alpha * fade), radius = 7.dp.toPx(), center = knob)
                        drawCircle(DiscOnInk.copy(alpha = fade), radius = 3.dp.toPx(), center = knob)
                    }

                    // Cakram bertumpuk: yang paling belakang digambar lebih dulu
                    slots.forEach { (slot, s) ->
                        key(s.url) {
                            DiscLayer(
                                song = s,
                                slot = slot,
                                position = { slotPos(slot) },
                                slot3 = slot3,
                                queueProgress = { queueProgress.value },
                                queueShiftPx = queueShiftPx,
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

                    // Satu baris lirik di dasar area, di antara cakram dan kontrol; diketuk untuk membuka lirik
                    // penuh. Memudar saat mode antrean.
                    LyricLineStrip(
                        lines = lyrics,
                        positionMs = lyricPositionMs,
                        color = DiscInk,
                        onClick = { if (!queueOpen) onOpenLyrics() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(vertical = 8.dp)
                            .graphicsLayer { alpha = 1f - queueProgress.value }
                    )

                    // Daftar lagu berikutnya di bawah cakram (mode antrean). Muncul belakangan dari cakram yang naik.
                    if (queueVisible) {
                        QueueList(
                            songs = state.queue.drop(state.currentIndex + 1),
                            firstIndex = state.currentIndex + 1,
                            durations = queueDurations,
                            loading = state.isLoadingRelated,
                            onPlay = viewModel::skipToQueueItem,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = listTop)
                                .fillMaxWidth()
                                .height(listHeight)
                                .graphicsLayer {
                                    val q = queueProgress.value
                                    alpha = ((q - 0.3f) / 0.7f).coerceIn(0f, 1f)
                                    translationY = (1f - q) * 48.dp.toPx()
                                }
                        )
                    }
                }
            }

            // Biasa: antrean di atas shuffle, suka di atas repeat (lebar tombol sama dengan baris kontrol di bawah,
            // jadi posisinya sejajar), waktu di tengah.
            // Mode antrean: hanya panah ke bawah di tengah untuk menutup antrean (seperti desain referensi).
            Crossfade(
                targetState = queueOpen,
                animationSpec = tween(260),
                label = "discRowSwap"
            ) { open ->
                if (open) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        DiscIconButton(onClick = { setQueueOpen(false) }) {
                            Icon(AppIcons.MoveDown, "Tutup antrean", tint = DiscInk, modifier = Modifier.size(24.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DiscIconButton(onClick = { setQueueOpen(true) }) {
                            Icon(AppIcons.Queue, "Antrean", tint = DiscInk, modifier = Modifier.size(24.dp))
                        }
                        // Label "Crossfading" ditumpuk di atas waktu. Dua baris teks (13sp + 12sp) lebih rendah dari
                        // tombol ikon (44 dp), jadi tinggi baris tidak berubah. Label muncul/hilang dengan fade
                        // + expand/shrink yang durasinya sama, jadi waktu turun/naik halus bersamaan dengan
                        // label (bukan loncat sebelum atau sesudah label selesai memudar).
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CrossfadingLabel(
                                visible = showCrossfadeLabel,
                                style = TextStyle(fontSize = 13.sp),
                                baseColor = DiscInk,
                                // Dark: dasar abu-abu, kilau putih. Light: dasar gelap, kilau abu-abu terang
                                // (kilau gelap di atas dasar gelap cuma terlihat sebagai hitam yang berjalan).
                                highlight = if (DiscDark) Color.White else androidx.compose.ui.graphics.lerp(DiscInk, Color.White, 0.78f),
                                baseAlpha = if (DiscDark) 0.45f else 1f,
                                shimmerSpanPx = if (DiscDark) 140f else 80f,
                                enter = fadeIn(tween(CROSSFADE_LABEL_MS, easing = FastOutSlowInEasing)) +
                                        expandVertically(
                                            animationSpec = tween(CROSSFADE_LABEL_MS, easing = FastOutSlowInEasing),
                                            expandFrom = Alignment.Top
                                        ),
                                exit = fadeOut(tween(CROSSFADE_LABEL_MS, easing = FastOutSlowInEasing)) +
                                        shrinkVertically(
                                            animationSpec = tween(CROSSFADE_LABEL_MS, easing = FastOutSlowInEasing),
                                            shrinkTowards = Alignment.Top
                                        )
                            )
                            Text(
                                text = "${formatDiscTime(shownPositionMs)} / ${formatDiscTime(shownDurationMs)}",
                                fontSize = 12.sp,
                                color = DiscInk.copy(alpha = 0.55f)
                            )
                        }
                        DiscIconButton(onClick = onToggleLike) {
                            Icon(
                                imageVector = if (isLiked) AppIcons.HeartFilled else AppIcons.Heart,
                                contentDescription = "Suka",
                                tint = if (isLiked) HeartColor else DiscInk,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
            state.error?.let {
                Spacer(Modifier.height(4.dp))
                Text(text = it, fontSize = 12.sp, color = Color(0xFFD64545), textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(4.dp))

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
                            color = DiscOnInk
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = DiscOnInk,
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

            Spacer(Modifier.height(20.dp))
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
    position: () -> Float,
    slot3: Float,
    queueProgress: () -> Float,
    queueShiftPx: Float,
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
                val s = position()
                val qv = queueProgress()
                // Mode antrean: seluruh tumpukan naik; cakram yang mengintip di atas memudar, cakram utama tetap
                translationY = slotOffset(s, slot3) * radius.toPx() - queueShiftPx * qv
                val sc = slotScale(s)
                scaleX = sc
                scaleY = sc
                alpha = slotAlpha(s) * (if (isFront) 1f else 1f - qv)
                // Tanpa buffer terpisah: dengan alpha < 1 buffer itu memotong gambar yang keluar dari kotak
                // cakram, sehingga glow di bawah ikut terpotong jadi kotak saat cakram digeser.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            // Bayangan sage lembut (glow) di sekeliling cakram. Kekuatannya mengikuti kedekatan cakram dengan
            // posisi utama (sama seperti teks di dalam cakram), jadi tidak muncul tiba-tiba saat berganti lagu.
            .drawBehind {
                val strength = (1f - abs(position())).coerceIn(0f, 1f)
                if (strength > 0f) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.8f to DiscGlow.copy(alpha = DiscGlowAlpha * strength),
                            1f to DiscGlow.copy(alpha = 0f),
                            center = center,
                            radius = r * 1.15f
                        ),
                        radius = r * 1.15f,
                        center = center
                    )
                }
            }
    ) {
        val isPlaceholder = song.url.startsWith(DISC_PLACEHOLDER_PREFIX)
        if (isPlaceholder) {
            DiscShimmer(withLines = slot == 1, modifier = Modifier.fillMaxSize())
        } else {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(sharedModifier)
                    .clip(if (isFront) CoverMorphShape else CircleShape)
                    .background(DiscFallback)
                    .border(1.dp, DiscEdge, CircleShape)
            )
        }
        // Judul dan artis di dalam cakram; memudar saat cakram menjauh dari posisi utama
        if (slot in -1..1 && !isPlaceholder) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val d = abs(position())
                        alpha = (1f - (d - 0.2f).coerceAtLeast(0f) / 0.8f).coerceIn(0f, 1f)
                    }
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
 * Daftar lagu berikutnya di mode antrean: judul di kiri, durasi di kanan, tanpa gambar seperti desain referensi.
 * Mengetuk satu baris langsung memutar lagu itu. [firstIndex] = posisi lagu pertama daftar di antrean pemutar.
 */
@Composable
private fun QueueList(
    songs: List<Song>,
    firstIndex: Int,
    /** Durasi (detik) yang dicari belakangan untuk lagu yang durasinya belum diketahui, per url lagu. */
    durations: Map<String, Long>,
    /** Lagu rekomendasi masih diambil: tampilkan "memuat", bukan "tidak ada lagu". */
    loading: Boolean,
    onPlay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (songs.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
            Text(
                text = if (loading) "Memuat lagu berikutnya…" else "Tidak ada lagu berikutnya",
                fontSize = 14.sp,
                color = DiscInk.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 24.dp)
            )
        }
        return
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        itemsIndexed(songs) { i, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(QueueRowHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPlay(firstIndex + i) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = song.title,
                    fontFamily = outfitFamily(),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = DiscInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val seconds = song.durationSeconds.takeIf { it > 0 } ?: durations[song.url] ?: -1L
                if (seconds > 0) {
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = formatDiscTime(seconds * 1000),
                        fontSize = 15.sp,
                        color = DiscInk.copy(alpha = 0.6f)
                    )
                }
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