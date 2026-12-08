package com.fahrii.musicapp.ui


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.State
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.lerp
import kotlin.math.floor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import com.fahrii.musicapp.R
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fahrii.musicapp.data.ArtistAlbum
import com.fahrii.musicapp.data.ArtistStat
import com.fahrii.musicapp.data.Song
import com.fahrii.musicapp.data.isAlbumEntry
import com.fahrii.musicapp.data.toAlbumRef
import kotlinx.coroutines.delay
import java.util.Calendar
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.unit.Dp

/** Jumlah lagu yang tampil di baris beranda; sisanya ada di halaman daftar lengkap. */
private const val HOME_ROW_LIMIT = 10
private const val TRENDING_LIMIT = 5

private data class Genre(val name: String, val query: String, val accent: Color)

private val genres = listOf(
    Genre("Pop", "pop hits", Color(0xFF7FB8FF)),
    Genre("K-Pop", "K-Pop hits", Color(0xFFFF7A9C)),
    Genre("R&B & Soul", "r&b soul", Color(0xFFB48CFF)),
    Genre("Dance &\nElektronik", "electronic dance music", Color(0xFF7CE08A)),
    Genre("Hip-Hop", "hip hop", Color(0xFFFFD166)),
    Genre("Indonesia Pop", "lagu pop indonesia", Color(0xFFFFA45C)),
    Genre("J-Pop", "J-Pop hits", Color(0xFFFF8FB8)),
    Genre("Jazz", "jazz", Color(0xFF6FB5FF)),
    Genre("Klasik", "classical music", Color(0xFFC9A0FF)),
    Genre("Metal", "metal", Color(0xFF9A9AA5)),
    Genre("Rock", "rock hits", Color(0xFFFF7A7A)),
    Genre("Pop Punk", "pop punk", Color(0xFFFF6FA0))
)

fun greetingForHour(hour: Int): String = when (hour) {
    in 5..10 -> "Selamat Pagi"
    in 11..14 -> "Selamat Siang"
    in 15..17 -> "Selamat Sore"
    else -> "Selamat Malam"
}

private fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onPlay: (List<Song>, Int, String) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    onGenreClick: (name: String, query: String, accentArgb: Int) -> Unit,
    onArtistClick: (String) -> Unit,
    onPickClick: (Int) -> Unit,
    onSeeAllForYou: () -> Unit,
    onSeeAllNewReleases: () -> Unit,
    onSeeAllTrending: () -> Unit,
    listState: LazyListState,
    currentSongUrl: String? = null,
    isPlaying: Boolean = false,
    onTogglePlay: () -> Unit = {},
    topInset: Dp,
    modifier: Modifier = Modifier,
    /** Dipanggil tiap Beranda di-refresh dengan ditarik, mis. untuk memulihkan pemutar yang error. */
    onPullRefresh: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val subscribers by viewModel.subscribers.collectAsState()
    val pullState = rememberPullToRefreshState()
    val forYouRowState = rememberLazyListState()
    val newReleasesRowState = rememberLazyListState()

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = {
            onPullRefresh()
            viewModel.pullRefresh()
        },
        state = pullState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            val palette = LocalSonoraPalette.current
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topInset),
                containerColor = palette.surfaceHigh,
                color = palette.accent
            )
        }
    ) {

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset + 12.dp, bottom = 24.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            if (state.error != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.error ?: "",
                            fontSize = 13.sp,
                            color = LocalSonoraPalette.current.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::refresh) { Text("Coba lagi") }
                    }
                }
            }

            item {
                Column {
                    SectionTitle("Pilihan Cepat")
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.quickPicks.chunked(2).forEachIndexed { rowIndex, rowPicks ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowPicks.forEachIndexed { colIndex, pick ->
                                    QuickPickChip(
                                        pick = pick,
                                        loading = state.isLoading || (state.quickPicksLoading && pick.songs.isEmpty()),
                                        onClick = { onPickClick(rowIndex * 2 + colIndex) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPicks.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (state.forYouEligible && (state.isLoading || state.forYouLoading || state.forYou.isNotEmpty())) {
                item {
                    Column {
                        SectionTitle("Untukmu", onSeeAll = onSeeAllForYou)
                        SongCardRow(
                            state.forYou.take(HOME_ROW_LIMIT),
                            "Untukmu",
                            state.isLoading || (state.forYouLoading && state.forYou.isEmpty()),
                            onPlay,
                            onOpenAlbum,
                            forYouRowState
                        )
                    }
                }
            }

            if (state.isLoading || state.newReleases.isNotEmpty()) {
                item {
                    Column {
                        SectionTitle("Rilis Baru", onSeeAll = onSeeAllNewReleases)
                        SongCardRow(state.newReleases.take(HOME_ROW_LIMIT), "Rilis Baru", state.isLoading, onPlay, onOpenAlbum, newReleasesRowState)
                    }
                }
            }

            item {
                Column {
                    SectionTitle("Lagu Trending", onSeeAll = onSeeAllTrending)
                    TrendingList(
                        songs = state.trending.take(TRENDING_LIMIT),
                        loading = state.isLoading,
                        currentSongUrl = currentSongUrl,
                        isPlaying = isPlaying,
                        onPlay = onPlay,
                        onTogglePlay = onTogglePlay
                    )
                }
            }

            item {
                Column {
                    SectionTitle("Genre")
                    GenreGrid(loading = state.isLoading, onGenreClick = onGenreClick)
                }
            }

            item {
                Column {
                    SectionTitle("Artis Pilihan")
                    LoadingSwap(state.isLoading, modifier = Modifier.fillMaxWidth()) { isLoading ->
                        Column {
                            if (isLoading) {
                                repeat(3) { index -> ArtistRowSkeleton(rank = index + 1) }
                            } else {
                                artists.forEachIndexed { index, artist ->
                                    ArtistRow(
                                        rank = index + 1,
                                        artist = artist,
                                        subscribers = subscribers[artist.name],
                                        onClick = { onArtistClick(artist.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Skeleton -> konten: memudar halus dan tingginya ikut menyesuaikan, bukan langsung tukar. */
@Composable
private fun LoadingSwap(
    loading: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit
) {
    AnimatedContent(
        targetState = loading,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(320)) togetherWith fadeOut(tween(160))).using(SizeTransform(clip = false))
        },
        label = "loadingSwap"
    ) { isLoading -> content(isLoading) }
}

private val HomeGlowPalette = listOf(
    Color(0xFFFF9F0A),
    Color(0xFFE5173F),
    Color(0xFFB5179E),
    Color(0xFF5E5CE6),
    Color(0xFF0A84FF),
    Color(0xFF1FC8B4)
)

private const val GLOW_STEP_MS = 5000

private fun glowColor(position: Float): Color {
    val n = HomeGlowPalette.size
    val base = floor(position).toInt()
    val fraction = position - floor(position)
    return lerp(HomeGlowPalette[base % n], HomeGlowPalette[(base + 1) % n], fraction)
}

/** Posisi warna di palet (0..jumlah warna), berputar terus. Dibagi ke gradasi atas dan garis kartu. */
@Composable
private fun rememberGlowPosition(): State<Float> {
    val transition = rememberInfiniteTransition(label = "homeGlow")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = HomeGlowPalette.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(HomeGlowPalette.size * GLOW_STEP_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "homeGlowPosition"
    )
}

/** Campur [base] ke warna sampul sebanyak alpha [album] (0 = tetap [base], 1 = penuh warna sampul). */
private fun withAlbumGlow(base: Color, album: Color): Color =
    if (album.alpha <= 0f) base else lerp(base, album.copy(alpha = 1f), album.alpha)

/** Gradasi hangat seperti di Replay, tapi pelan-pelan berganti warna mengitari palet. */
@Composable
private fun HomeGlow(position: State<Float>, modifier: Modifier = Modifier) {
    val albumGlow = LocalSonoraPalette.current.glow
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(380.dp)
            .drawBehind {
                // Ada lagu diputar: gradasi beralih dari warna berputar bawaan ke warna sampul
                val top = withAlbumGlow(glowColor(position.value), albumGlow)
                val middle = withAlbumGlow(glowColor(position.value + 1f), albumGlow)
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            top.copy(alpha = 0.50f),
                            middle.copy(alpha = 0.30f),
                            Color.Transparent
                        )
                    )
                )
            }
    )
}


@Composable
fun HomeHeader(
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hour by remember { mutableIntStateOf(currentHour()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            hour = currentHour()
        }
    }

    Row(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "SonoraMusic",
                fontFamily = outfitFamily(),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(greetingForHour(hour), fontSize = 13.sp, color = Sonora.TextSecondary)
        }
        IconButton(onClick = onHistoryClick) {
            Icon(AppIcons.History, contentDescription = "Riwayat", modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = onSettingsClick) {
            Icon(AppIcons.Settings, contentDescription = "Pengaturan", modifier = Modifier.size(24.dp))
        }
    }
}

/** Judul bagian; [onSeeAll] menampilkan panah kanan di ujung (sama seperti di Replay) untuk membuka daftar lengkapnya. */
@Composable
private fun SectionTitle(title: String, onSeeAll: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontFamily = outfitFamily(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (onSeeAll != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pressClickable(shape = CircleShape, pressedScale = PRESS_SCALE_BUTTON, onClick = onSeeAll),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_right_arrow),
                    contentDescription = "Lihat semua",
                    tint = Sonora.Ink,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}


private val QuickPickFrontHeight = 164.dp
private val QuickPickLip = 8.dp
private val QuickPickBackExtra = 18.dp
private val QuickPickRadius = 26.dp
private val QuickPickBezel = 7.dp
private val QuickPickPanelHeight = 92.dp
private const val PANEL_LEFT_FRACTION = 0.74f

/**
 * Kartu Pilihan Cepat: lapisan hitam bertumpuk dengan garis warna di sela-selanya (warnanya ikut
 * gradasi beranda), panel cover yang bagian bawahnya melandai ke kanan, tombol putar di kiri atas
 * panel, dan teks di ceruk kiri bawah.
 */
@Composable
private fun QuickPickCard(
    pick: QuickPick,
    loading: Boolean,
    glowPosition: State<Float>,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(QuickPickRadius)
    val panelShape = remember { StepPanelShape(QuickPickRadius - QuickPickBezel) }
    val albumGlow = LocalSonoraPalette.current.glow

    Box(
        modifier = modifier
            .height(QuickPickFrontHeight + QuickPickBackExtra)
            .pressClickable(enabled = !loading, shape = cardShape, onClick = onOpen)
            .drawBehind {
                val r = CornerRadius(QuickPickRadius.toPx())
                val frontH = QuickPickFrontHeight.toPx()
                val c1 = withAlbumGlow(glowColor(glowPosition.value), albumGlow)
                val c2 = withAlbumGlow(glowColor(glowPosition.value + 1f), albumGlow)
                drawRoundRect(Color.Black, size = size, cornerRadius = r)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            c1.copy(alpha = 0.55f),
                            lerp(c1, c2, 0.5f).copy(alpha = 0.50f),
                            c2.copy(alpha = 0.45f)
                        )
                    ),
                    topLeft = Offset(0f, QuickPickLip.toPx()),
                    size = Size(size.width, frontH),
                    cornerRadius = r
                )
                drawRoundRect(Color.Black, size = Size(size.width, frontH), cornerRadius = r)
            }
    ) {
        Box(
            modifier = Modifier
                .padding(QuickPickBezel)
                .fillMaxWidth()
                .height(QuickPickPanelHeight)
                .clip(panelShape)
                .drawBehind {
                    val c1 = withAlbumGlow(glowColor(glowPosition.value), albumGlow)
                    val c2 = withAlbumGlow(glowColor(glowPosition.value + 1f), albumGlow)
                    drawRect(Brush.linearGradient(listOf(c1, c2), Offset.Zero, Offset(size.width, size.height)))
                }
        ) {
            val covers = pick.songs.take(4).map { it.thumbnailUrl }
            if (covers.isNotEmpty()) {
                BlendedCovers(urls = covers, modifier = Modifier.fillMaxSize())
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = 0.16f),
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.28f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.04f))),
                        panelShape
                    )
            )
            // Shimmer memudar keluar, tombol putar muncul membesar halus saat data siap
            AnimatedVisibility(
                visible = loading,
                modifier = Modifier.matchParentSize(),
                enter = EnterTransition.None,
                exit = fadeOut(tween(320))
            ) {
                Box(modifier = Modifier.fillMaxSize().shimmerBackground())
            }
            AnimatedVisibility(
                visible = !loading,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp),
                enter = fadeIn(tween(320)) + scaleIn(initialScale = 0.6f, animationSpec = tween(320)),
                exit = ExitTransition.None
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .pressClickable(shape = CircleShape, pressedScale = PRESS_SCALE_BUTTON, onClick = onPlay)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Play,
                        contentDescription = "Putar",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(
                    start = QuickPickBezel + 10.dp,
                    top = QuickPickBezel + QuickPickPanelHeight * PANEL_LEFT_FRACTION + 8.dp,
                    end = 14.dp
                )
        ) {
            Crossfade(targetState = loading, animationSpec = tween(320), label = "pickText") { isLoading ->
                Column {
                    if (isLoading) {
                        Spacer(Modifier.height(3.dp))
                        Box(modifier = Modifier.width(88.dp).height(13.dp).shimmerBackground(RoundedCornerShape(6.dp)))
                        Spacer(Modifier.height(7.dp))
                        Box(modifier = Modifier.width(130.dp).height(11.dp).shimmerBackground(RoundedCornerShape(6.dp)))
                    } else {
                        Text(pick.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(pick.subtitle, fontSize = 12.sp, color = LocalSonoraPalette.current.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * Cover berjejer, tiap cover saling tumpang tindih dan memudar halus dari tepi kirinya sehingga
 * perpindahan antar foto menyatu (tidak ada garis patah).
 */
@Composable
private fun BlendedCovers(urls: List<String?>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val n = urls.size
        val segment = maxWidth / n
        val overlap = segment * 0.6f
        urls.forEachIndexed { index, url ->
            val blended = index > 0
            val start = if (blended) segment * index - overlap else 0.dp
            val width = if (blended) segment + overlap else segment
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = start)
                    .width(width)
                    .fillMaxHeight()
                    .then(if (blended) Modifier.fadeInFromLeft(overlap / width) else Modifier)
            )
        }
    }
}

/** Membuat bagian kiri (sebesar [fraction] lebar) memudar dari transparan ke penuh, dengan kurva halus. */
private fun Modifier.fadeInFromLeft(fraction: Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                fraction * 0.35f to Color.Black.copy(alpha = 0.18f),
                fraction * 0.70f to Color.Black.copy(alpha = 0.75f),
                fraction to Color.Black,
                1f to Color.Black
            ),
            blendMode = BlendMode.DstIn
        )
    }

/** Persegi panjang bersudut membulat; sisi bawahnya lebih rendah di kanan, disambung kurva S yang halus. */
private class StepPanelShape(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { radius.toPx() }
        val yl = h * PANEL_LEFT_FRACTION
        val xa = w * 0.40f
        val xb = w * 0.58f
        val k = (xb - xa) * 0.55f
        val path = Path().apply {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            arcTo(Rect(w - 2 * r, 0f, w, 2 * r), -90f, 90f, false)
            lineTo(w, h - r)
            arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
            lineTo(xb, h)
            cubicTo(xb - k, h, xa + k, yl, xa, yl)
            lineTo(r, yl)
            arcTo(Rect(0f, yl - 2 * r, 2 * r, yl), 90f, 90f, false)
            lineTo(0f, r)
            arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
            close()
        }
        return Outline.Generic(path)
    }
}


@Composable
private fun SongCardRow(
    songs: List<Song>,
    source: String,
    loading: Boolean,
    onPlay: (List<Song>, Int, String) -> Unit,
    onOpenAlbum: (ArtistAlbum) -> Unit,
    listState: LazyListState
) {
    // Skeleton dan daftar asli ditukar dengan fade sebagai satu kesatuan. Dulu keduanya item di
    // LazyRow yang sama dengan animateItem(): saat refresh dari posisi tergeser, kartu lama masih
    // "hantu" di belakang skeleton karena baru memudar keluar di posisi lamanya.
    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            (fadeIn(tween(320)) togetherWith fadeOut(tween(160))).using(SizeTransform(clip = false))
        },
        label = "songCardRowSwap"
    ) { isLoading ->
        if (isLoading) {
            // Kembalikan geseran baris ke awal, tapi baru setelah daftar lama selesai memudar
            // supaya tidak terlihat melompat. Skeleton memakai state sendiri, bukan listState.
            LaunchedEffect(Unit) {
                snapshotFlow { transition.currentState == transition.targetState }.first { it }
                listState.requestScrollToItem(0)
            }
            // LazyRow (tanpa geser) supaya tata letaknya sama persis dengan daftar asli: kartu
            // yang melewati tepi layar terpotong layar, bukan ikut menyempit seperti di Row biasa.
            LazyRow(
                state = rememberLazyListState(),
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(4) { SongCardSkeleton() }
            }
        } else {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (songs.isNotEmpty()) {
                    itemsIndexed(songs, key = { index, song -> "$index-${song.url}" }) { index, song ->
                        SongCard(
                            song = song,
                            onClick = {
                                if (song.isAlbumEntry()) {
                                    onOpenAlbum(song.toAlbumRef())
                                } else {
                                    val playable = songs.filterNot { it.isAlbumEntry() }
                                    val start = playable.indexOfFirst { it.url == song.url }
                                    if (start >= 0) onPlay(playable, start, source)
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tinggi baris teks kartu lagu. Dipakai bersama oleh [SongCard] dan [SongCardSkeleton] supaya
 * tinggi keduanya persis sama; kalau tidak, section di bawahnya bergeser saat skeleton berganti
 * jadi data (atau sebaliknya). Satuannya sp supaya ikut skala font sistem seperti teksnya.
 */
private val SongCardTitleLine = 18.sp
private val SongCardArtistLine = 16.sp

/** Penanda kartu lagu selagi memuat: tingginya sama persis dengan [SongCard] (cover, judul, artis). */
@Composable
private fun SongCardSkeleton(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val titleLine = with(density) { SongCardTitleLine.toDp() }
    val artistLine = with(density) { SongCardArtistLine.toDp() }
    Column(modifier = modifier.width(132.dp)) {
        Box(modifier = Modifier.size(132.dp).shimmerBackground(RoundedCornerShape(14.dp)))
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().height(titleLine), contentAlignment = Alignment.CenterStart) {
            Box(modifier = Modifier.width(96.dp).height(12.dp).shimmerBackground(RoundedCornerShape(6.dp)))
        }
        Box(modifier = Modifier.fillMaxWidth().height(artistLine), contentAlignment = Alignment.CenterStart) {
            Box(modifier = Modifier.width(70.dp).height(11.dp).shimmerBackground(RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val palette = LocalSonoraPalette.current

    Column(modifier = modifier.width(132.dp).pressClickable(onClick = onClick)) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(132.dp)
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.border, shape)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            fontFamily = outfitFamily(),
            fontSize = 13.sp,
            lineHeight = SongCardTitleLine,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (song.isAlbumEntry()) "Album • ${artistLabel(song)}" else artistLabel(song),
            fontSize = 12.sp,
            lineHeight = SongCardArtistLine,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickPickChip(
    pick: QuickPick,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSonoraPalette.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(56.dp)
            .pressClickable(enabled = !loading, shape = shape, onClick = onClick)
            .background(palette.surface)
            .border(1.dp, palette.border, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Crossfade(targetState = loading, animationSpec = tween(320), label = "chipSwap") { isLoading ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    // Skeleton: gambar dan teks disembunyikan sampai semua section selesai dimuat
                    Box(modifier = Modifier.size(56.dp).shimmerBackground())
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .width(72.dp)
                            .height(13.dp)
                            .shimmerBackground(RoundedCornerShape(6.dp))
                    )
                } else {
                    AsyncImage(
                        model = pick.songs.firstOrNull()?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).background(palette.surfaceHigh)
                    )
                    Text(
                        text = pick.label,
                        fontFamily = outfitFamily(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}
private fun formatTrackDuration(totalSeconds: Long): String =
    "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)

@Composable
private fun TrendingList(
    songs: List<Song>,
    loading: Boolean,
    currentSongUrl: String?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Int, String) -> Unit,
    onTogglePlay: () -> Unit
){
    val palette = LocalSonoraPalette.current
    val playable = songs.filterNot { it.isAlbumEntry() }
    LoadingSwap(loading, modifier = Modifier.fillMaxWidth()) { isLoading ->
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isLoading) {
                repeat(TRENDING_LIMIT) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(32.dp))
                        Box(modifier = Modifier.size(48.dp).shimmerBackground(RoundedCornerShape(10.dp)))
                        Spacer(Modifier.width(12.dp))
                        Box(modifier = Modifier.width(140.dp).height(12.dp).shimmerBackground(RoundedCornerShape(6.dp)))
                    }
                }
            } else {
                playable.forEachIndexed { index, song ->
                    val isCurrent = song.url == currentSongUrl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .pressClickable(pressedScale = PRESS_SCALE_ROW) {
                                if (isCurrent) onTogglePlay() else onPlay(playable, index, "Lagu Trending")
                            }
                            .padding(start = 20.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontFamily = outfitFamily(),
                            fontSize = 17.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (index == 0) palette.textSecondary else palette.textSecondary,
                            modifier = Modifier.width(32.dp)
                        )
                        AsyncImage(
                            model = song.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(palette.surface)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = song.title, fontFamily = outfitFamily(), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(text = artistLabel(song), fontSize = 13.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (song.durationSeconds > 0) {
                            Text(
                                text = formatTrackDuration(song.durationSeconds),
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1
                            )
                        }
                        PlayPauseIcon(
                            isPlaying = isCurrent && isPlaying,
                            tint = Sonora.Ink,
                            modifier = Modifier.padding(12.dp).size(20.dp),
                            playDescription = "Putar",
                            pauseDescription = "Jeda"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreGrid(loading: Boolean, onGenreClick: (name: String, query: String, accentArgb: Int) -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        genres.chunked(3).forEach { column ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                column.forEach { genre ->
                    Crossfade(targetState = loading, animationSpec = tween(320), label = "genreCell") { isLoading ->
                        if (isLoading) {
                            Box(modifier = Modifier.size(width = 124.dp, height = 44.dp).shimmerBackground(RoundedCornerShape(12.dp)))
                        } else {
                            GenrePill(
                                genre = genre,
                                onClick = {
                                    onGenreClick(genre.name.replace("\n", " "), genre.query, genre.accent.toArgb())
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenrePill(genre: Genre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val palette = LocalSonoraPalette.current

    Row(
        modifier = modifier
            .size(width = 124.dp, height = 44.dp)
            .pressClickable(shape = shape, onClick = onClick)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(genre.accent))
        Spacer(Modifier.width(8.dp))
        Text(text = genre.name, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2)
    }
}


/** Penanda baris artis selagi memuat: nomor urut, foto bulat, nama, dan jumlah subscriber. */
@Composable
private fun ArtistRowSkeleton(rank: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$rank",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(32.dp)
        )
        Box(modifier = Modifier.size(52.dp).shimmerBackground(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column {
            Box(modifier = Modifier.width(110.dp).height(13.dp).shimmerBackground(RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.width(80.dp).height(11.dp).shimmerBackground(RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
private fun ArtistRow(rank: Int, artist: ArtistStat, subscribers: Long?, onClick: () -> Unit) {
    val palette = LocalSonoraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(pressedScale = PRESS_SCALE_ROW, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$rank",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(32.dp)
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = artist.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).background(palette.surfaceHigh)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = artist.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subscribers != null && subscribers >= 0) {
                    Text(
                        text = "${compactCount(subscribers)} subscribers",
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}