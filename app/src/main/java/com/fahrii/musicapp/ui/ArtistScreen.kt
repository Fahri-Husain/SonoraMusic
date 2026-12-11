package com.fahrii.musicapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.fahrii.musicapp.data.ArtistAlbum
import com.fahrii.musicapp.data.Song
import java.util.Locale

/** Foto artis dibuat hitam-putih seperti mockup; ubah ke false untuk warna asli. */
private const val HERO_GRAYSCALE = false

private val HeroImageHeight = 420.dp
private val BioColor: Color get() = if (Sonora.isDark) Color(0xFFD0D0D5) else Color(0xFF3A3A3F)
private val GrayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Bayangan tipis supaya teks kecil di atas foto tetap terbaca walau fotonya terang. */
private val HeroTextShadow = TextStyle(
    shadow = Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 2f), blurRadius = 8f)
)

/**
 * Halaman artis: foto besar + nama + bio, tombol Listen/About, daftar lagu populer,
 * lalu (setelah di-scroll ke bawah) album-albumnya.
 */
@Composable
fun ArtistScreen(
    state: ArtistUiState,
    currentSongUrl: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    modifier: Modifier = Modifier,
    onAlbumClick: (ArtistAlbum) -> Unit = {}
) {
    val listState = rememberLazyListState()
    // Backdrop lokal: hanya daftar/hero yang jadi sumber blur, bar kaca ada di luarnya
    val backdrop = rememberGlassBackdrop()
    var bioExpanded by remember { mutableStateOf(false) }
    var albumsExpanded by rememberSaveable { mutableStateOf(false) }

    var titleBottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val statusBarBottom = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    // Bar atas baru muncul setelah nama di hero mepet/lewat status bar (atau hero sudah lewat)
    val titleCovered by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || titleBottom <= statusBarBottom }
    }
    val barAlpha by animateFloatAsState(
        targetValue = if (titleCovered) 1f else 0f,
        animationSpec = tween(180),
        label = "artistBar"
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().glassSource(backdrop),
            contentPadding = PaddingValues(bottom = 24.dp + LocalBottomInset.current)
        ) {
            item {
                ArtistHero(
                    state = state,
                    bioExpanded = bioExpanded,
                    onToggleBio = { bioExpanded = !bioExpanded },
                    onListen = { onPlay(state.songs, 0) },
                    onTitleBottom = { titleBottom = it }
                )
            }

            // Lagu populer
            item { SectionTitle("Popular Songs", topPadding = 8.dp) }
            when {
                state.songs.isNotEmpty() -> {
                    itemsIndexed(state.songs, key = { index, song -> "$index-${song.url}" }) { index, song ->
                        PopularSongRow(
                            number = index + 1,
                            song = song,
                            isCurrent = song.url == currentSongUrl,
                            isPlaying = isPlaying,
                            onClick = { onPlay(state.songs, index) }
                        )
                    }
                }
                state.songsLoading -> item { LoadingRow("Memuat lagu…") }
                else -> item {
                    Text(
                        text = "Lagu artis ini tidak ditemukan.",
                        fontSize = 14.sp,
                        color = LocalSonoraPalette.current.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }

            // Album, muncul setelah daftar lagu. Awalnya 10 saja; panah di judul membuka semuanya.
            if (state.albums.isNotEmpty() || state.albumsLoading) {
                val canExpand = state.albums.size > ALBUM_PREVIEW_COUNT
                item {
                    AlbumsHeader(
                        expandable = canExpand,
                        expanded = albumsExpanded,
                        onToggle = { albumsExpanded = !albumsExpanded }
                    )
                }
                if (state.albums.isEmpty()) {
                    item { LoadingRow("Memuat album…") }
                } else {
                    item {
                        AlbumsSection(
                            albums = state.albums,
                            showAll = albumsExpanded && canExpand,
                            onAlbumClick = onAlbumClick
                        )
                    }
                }
            }
        }

        // Bar atas: kaca blur + panah kembali + nama artis, muncul setelah nama di hero mepet status bar
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = barAlpha }
                    .glassFadeBar(backdrop)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 12.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(enabled = titleCovered, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.BackArrow,
                        contentDescription = "Kembali",
                        tint = Sonora.Ink,
                        modifier = Modifier.size(20.dp).alpha(barAlpha)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = state.name,
                    fontFamily = outfitFamily(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(barAlpha)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }

        // Tombol kembali di hero: bulatan kaca yang ikut bergeser naik bersama isi saat di-scroll
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 12.dp, top = 8.dp)
                .graphicsLayer {
                    val scrolled = if (listState.firstVisibleItemIndex == 0) {
                        listState.firstVisibleItemScrollOffset.toFloat()
                    } else {
                        Float.MAX_VALUE
                    }
                    translationY = -scrolled.coerceAtMost(100_000f)
                    alpha = if (listState.firstVisibleItemIndex == 0) 1f else 0f
                }
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.matchParentSize().glass(backdrop, CircleShape))
            Icon(
                imageVector = AppIcons.BackArrow,
                contentDescription = "Kembali",
                tint = Sonora.Ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ArtistHero(
    state: ArtistUiState,
    bioExpanded: Boolean,
    onToggleBio: () -> Unit,
    onListen: () -> Unit,
    onTitleBottom: (Float) -> Unit
) {
    val palette = LocalSonoraPalette.current
    // 0f = bio ringkas, 1f = bio terbuka (About diklik): foto digelapkan lebih awal dan lebih pekat
    val dim by animateFloatAsState(
        targetValue = if (bioExpanded) 1f else 0f,
        animationSpec = tween(250),
        label = "heroDim"
    )

    Box(modifier = Modifier.fillMaxWidth().heightIn(min = HeroImageHeight)) {
        if (state.imageUrl != null) {
            AsyncImage(
                model = state.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                colorFilter = if (HERO_GRAYSCALE) GrayFilter else null,
                modifier = Modifier.fillMaxWidth().height(HeroImageHeight)
            )
        }
        // Atas sedikit digelapkan (di belakang status bar), bawah memudar ke warna background
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.30f),
                        lerp(0.30f, 0.12f, dim) to palette.background.copy(alpha = 0.40f * dim),
                        lerp(0.55f, 0.38f, dim) to palette.background.copy(alpha = lerp(0.55f, 0.88f, dim)),
                        0.95f to palette.background
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "ARTIST",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
                color = palette.textSecondary,
                style = HeroTextShadow
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.name,
                fontFamily = outfitFamily(),
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.onGloballyPositioned { onTitleBottom(it.boundsInRoot().bottom) }
            )
            if (state.subscribers >= 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${compactCount(state.subscribers)} subscribers",
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    style = HeroTextShadow
                )
            }
            if (state.bio != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.bio,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = BioColor,
                    style = HeroTextShadow,
                    maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArtistPill(
                    text = "Listen",
                    icon = AppIcons.Play,
                    filled = true,
                    enabled = state.songs.isNotEmpty(),
                    onClick = onListen
                )
                ArtistPill(
                    text = "About",
                    icon = null,
                    filled = false,
                    enabled = state.bio != null,
                    onClick = onToggleBio
                )
            }
        }
    }
}

@Composable
private fun ArtistPill(
    text: String,
    icon: ImageVector?,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    // Redup saat disabled lewat warna, bukan Modifier.alpha(): alpha() menambah/membuang graphics
    // layer saat `enabled` berubah (mis. lagu selesai dimuat), dan itu membuat background + border
    // pill tidak tergambar sampai layar dibuka ulang.
    val fade = if (enabled) 1f else 0.4f
    val background = if (filled) Sonora.Ink.copy(alpha = fade) else Sonora.Ink.copy(alpha = 0.08f * fade)
    val content = (if (filled) Sonora.OnInk else Sonora.Ink).copy(alpha = fade)
    val borderColor = Sonora.Ink.copy(alpha = 0.25f * fade)

    Row(
        modifier = Modifier
            .width(124.dp)
            .height(44.dp)
            .clip(CircleShape)
            .background(background)
            .then(
                if (filled) Modifier
                else Modifier.border(1.dp, borderColor, CircleShape)
            )
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = content, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SectionTitle(text: String, topPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    Text(
        text = text,
        fontFamily = outfitFamily(),
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = topPadding, bottom = 10.dp)
    )
}

/** Jumlah album yang tampil sebelum panah "lihat semua" dibuka. */
private const val ALBUM_PREVIEW_COUNT = 10

/** Durasi animasi buka/tutup album (ms), dipakai juga oleh putaran panah. */
private const val ALBUM_EXPAND_MS = 520

/** Porsi awal animasi yang dipakai untuk menggeser waktu mulai tiap baris (0..1). */
private const val ALBUM_STAGGER_SHARE = 0.4f

/** Maksimal baris yang diberi jeda bertahap; baris di bawahnya ikut baris terakhir ini. */
private const val ALBUM_STAGGER_MAX_ROWS = 5

private val ALBUM_TILE_WIDTH = 140.dp
private val ALBUM_TILE_GAP = 14.dp
private val ALBUM_ROW_GAP = 18.dp
private val ALBUM_SIDE_PADDING = 20.dp

/** Jarak geser naik tile yang muncul (bukan yang bergerak dari carousel). */
private val ALBUM_SLIDE = 32.dp

/** Kurva "emphasized": mulai tegas, mendarat halus di akhir. */
private val AlbumEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Carousel 10 album <-> grid semua album sebagai satu morph, bukan pergantian konten.
 *
 * Saat tertutup yang tampil carousel biasa ([LazyRow], bisa di-scroll). Begitu dibuka, carousel diganti
 * [AlbumsMorph] pada frame yang sama TANPA perubahan visual: tile-tilenya ditaruh persis di posisi
 * carousel (termasuk posisi scroll-nya), lalu satu `progress` (0..1) menggerakkan tiap tile ke posisi
 * grid-nya sambil tinggi area ikut membesar. Tutup = kebalikannya, lalu kembali ke carousel yang
 * posisi scroll-nya masih sama. Karena `progress` satu nilai, membalik arah di tengah tetap mulus.
 * Cover album di-prefetch lebih dulu supaya tile tidak muncul kosong lalu "pop".
 */
@Composable
private fun AlbumsSection(
    albums: List<ArtistAlbum>,
    showAll: Boolean,
    onAlbumClick: (ArtistAlbum) -> Unit
) {
    // Kalau halaman dibuka lagi (mis. back dari album) saat grid sudah terbuka, langsung mulai
    // dari grid tanpa animasi; kalau tidak, state ini hilang dan tampilan balik ke carousel.
    var showGrid by remember { mutableStateOf(showAll) }
    var scrollPx by remember { mutableFloatStateOf(0f) }
    val listState = rememberLazyListState()
    val progress = remember { Animatable(if (showAll) 1f else 0f) }
    val density = LocalDensity.current

    // Muat cover album yang belum terlihat (di luar carousel) ke cache sejak awal
    val context = LocalContext.current
    val tileSizePx = with(density) { ALBUM_TILE_WIDTH.roundToPx() }
    LaunchedEffect(albums) {
        albums.drop(ALBUM_PREVIEW_COUNT).forEach { album ->
            val url = album.coverUrl ?: return@forEach
            context.imageLoader.enqueue(
                ImageRequest.Builder(context).data(url).size(tileSizePx).build()
            )
        }
    }

    LaunchedEffect(showAll) {
        if (showAll) {
            if (!showGrid) {
                // Simpan posisi scroll carousel supaya morph mulai dari posisi yang sama persis
                val stridePx = with(density) { (ALBUM_TILE_WIDTH + ALBUM_TILE_GAP).toPx() }
                scrollPx = listState.firstVisibleItemIndex * stridePx + listState.firstVisibleItemScrollOffset
                showGrid = true
                // Tunggu tile selesai disusun dan diukur dulu; kalau animasi sudah jalan saat frame berat,
                // beberapa frame awal "terlompati" dan terlihat patah. Selama progress 0 tampilannya
                // identik dengan carousel, jadi jeda ini tidak terlihat.
                withFrameNanos { }
                withFrameNanos { }
            }
            progress.animateTo(1f, tween(ALBUM_EXPAND_MS, easing = AlbumEasing))
        } else if (showGrid) {
            progress.animateTo(0f, tween(ALBUM_EXPAND_MS, easing = AlbumEasing))
            showGrid = false
        }
    }

    if (showGrid) {
        AlbumsMorph(
            albums = albums,
            progress = progress,
            scrollPx = scrollPx,
            onAlbumClick = onAlbumClick
        )
    } else {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = ALBUM_SIDE_PADDING),
            horizontalArrangement = Arrangement.spacedBy(ALBUM_TILE_GAP)
        ) {
            itemsIndexed(
                albums.take(ALBUM_PREVIEW_COUNT),
                key = { index, album -> "$index-${album.url}" }
            ) { _, album ->
                AlbumTile(album, onClick = { onAlbumClick(album) }, subtitle = albumSubtitle(album))
            }
        }
    }
}

/**
 * Semua tile album dalam satu layout. Posisi tile = interpolasi antara posisi carousel dan posisi grid:
 *  - tile yang terlihat di carousel (termasuk yang nongol separuh di tepi) benar-benar bergerak ke
 *    tempatnya di grid: turun dulu, baru geser ke samping, jadi tidak menabrak tile lain;
 *  - tile lain (di luar layar carousel atau album ke-11 dst.) muncul di tempatnya dengan fade + geser
 *    naik, bertahap per baris.
 * Tinggi area = interpolasi tinggi satu baris -> tinggi seluruh grid. Posisi dibaca di fase layout,
 * jadi tidak ada recomposition per frame.
 */
@Composable
private fun AlbumsMorph(
    albums: List<ArtistAlbum>,
    progress: Animatable<Float, *>,
    scrollPx: Float,
    onAlbumClick: (ArtistAlbum) -> Unit
) {
    Layout(
        content = {
            albums.forEach { album ->
                key(album.url) { AlbumTile(album, onClick = { onAlbumClick(album) }, subtitle = albumSubtitle(album)) }
            }
        },
        modifier = Modifier.fillMaxWidth().clipToBounds()
    ) { measurables, constraints ->
        val tileW = ALBUM_TILE_WIDTH.roundToPx()
        val pad = ALBUM_SIDE_PADDING.roundToPx()
        val gap = ALBUM_TILE_GAP.roundToPx()
        val rowGap = ALBUM_ROW_GAP.roundToPx()
        val slide = ALBUM_SLIDE.toPx()
        val width = constraints.maxWidth

        val placeables = measurables.map { it.measure(Constraints.fixedWidth(tileW)) }
        val tileH = placeables.maxOfOrNull { it.height } ?: 0
        val stride = tileW + gap
        val columns = ((width - pad * 2 + gap) / stride).coerceAtLeast(1)
        val rows = (placeables.size + columns - 1) / columns
        val gridH = rows * tileH + (rows - 1).coerceAtLeast(0) * rowGap
        val height = (tileH + (gridH - tileH) * progress.value).toInt()

        layout(width, height) {
            val pr = progress.value
            placeables.forEachIndexed { i, placeable ->
                val col = i % columns
                val row = i / columns
                val gx = (pad + col * stride).toFloat()
                val gy = (row * (tileH + rowGap)).toFloat()

                // Tiap baris punya jendela waktunya sendiri di dalam progress; makin ke bawah makin telat
                val k = (row - 1).coerceIn(0, ALBUM_STAGGER_MAX_ROWS - 1)
                val start = ALBUM_STAGGER_SHARE * k / (ALBUM_STAGGER_MAX_ROWS - 1)
                val p = ((pr - start) / (1f - ALBUM_STAGGER_SHARE)).coerceIn(0f, 1f)

                // Posisi tile ini di carousel (sesuai posisi scroll saat dibuka)
                val cx = pad + i * stride - scrollPx
                val visibleInCarousel = i < ALBUM_PREVIEW_COUNT && cx + tileW > 0f && cx < width

                if (visibleInCarousel) {
                    // Turun dulu (p), geser ke samping menyusul (p*p)
                    val x = cx + (gx - cx) * p * p
                    val y = gy * p
                    placeable.placeWithLayer(x.toInt(), y.toInt())
                } else {
                    placeable.placeWithLayer(gx.toInt(), (gy + (1f - p) * slide).toInt()) {
                        alpha = p
                        // Tanpa buffer offscreen; cukup untuk fade gambar dan jauh lebih ringan
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
            }
        }
    }
}

/** Judul "Albums" + panah di kanan (hanya kalau album lebih dari [ALBUM_PREVIEW_COUNT]) untuk buka/tutup semua. */
@Composable
private fun AlbumsHeader(expandable: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(ALBUM_EXPAND_MS, easing = FastOutSlowInEasing),
        label = "albumsArrow"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Albums",
            fontFamily = outfitFamily(),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .weight(1f)
                .padding(start = 20.dp, end = 8.dp, bottom = 10.dp)
        )
        if (expandable) {
            IconButton(onClick = onToggle, modifier = Modifier.padding(end = 8.dp, bottom = 4.dp)) {
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = if (expanded) "Tutup semua album" else "Lihat semua album",
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation }
                )
            }
        }
    }
}

@Composable
private fun LoadingRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, color = LocalSonoraPalette.current.textSecondary)
    }
}

@Composable
private fun PopularSongRow(
    number: Int,
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val thumbShape = RoundedCornerShape(8.dp)
    val songMenu = LocalSongMenu.current
    val palette = LocalSonoraPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "%02d".format(number),
            fontSize = 13.sp,
            color = palette.textSecondary,
            modifier = Modifier.width(30.dp)
        )
        PlayingThumbSwap(active = isCurrent && isPlaying, isPlaying = isPlaying, size = 48.dp) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(thumbShape)
                    .background(palette.surface)
                    .border(1.dp, palette.border, thumbShape)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontFamily = outfitFamily(),
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ArtistLine(song.url) { mod ->
                Text(
                    text = artistLabel(song),
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = mod
                )
            }
        }
        IconButton(onClick = { songMenu.show(song) }) {
            Icon(AppIcons.MoreVert, contentDescription = "Opsi")
        }
    }
}

/** Baris kedua tile album seperti di Spotify: "1994 • Album"; yang tidak diketahui dilewati. */
private fun albumSubtitle(album: ArtistAlbum): String =
    listOfNotNull(album.year, album.type).joinToString(" • ").ifEmpty { "Album" }

@Composable
internal fun AlbumTile(
    album: ArtistAlbum,
    onClick: () -> Unit,
    /** Teks baris kedua. Standarnya nama artis; halaman artis menggantinya dengan tahun rilis. */
    subtitle: String = album.artist
) {
    val shape = RoundedCornerShape(12.dp)
    val palette = LocalSonoraPalette.current
    Column(
        modifier = Modifier
            .width(140.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = album.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(140.dp)
                .clip(shape)
                .background(palette.surfaceHigh)
                .border(1.dp, palette.border, shape)
        )
        Text(
            text = album.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun compactCount(n: Long): String = when {
    n >= 1_000_000_000L -> "%.1fB".format(Locale.US, n / 1_000_000_000.0)
    n >= 1_000_000L -> "%.1fM".format(Locale.US, n / 1_000_000.0)
    n >= 1_000L -> "%.1fK".format(Locale.US, n / 1_000.0)
    else -> "$n"
}.replace(".0", "")