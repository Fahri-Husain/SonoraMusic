package com.fahrii.musicapp.ui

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fahrii.musicapp.R
import com.fahrii.musicapp.data.LibraryState
import com.fahrii.musicapp.data.PlayedSong
import com.fahrii.musicapp.data.Playlist
import com.fahrii.musicapp.data.Song
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.graphics.graphicsLayer


private val PillSelected: Color get() = Sonora.AccentFill
private val AccentFavorite = Color(0xFFFF7A9C)
private val AccentReplay = Color(0xFFFFD166)
private val AccentMostPlayed = Color(0xFF6FB5FF)
private val AccentDownloads = Color(0xFF7CE08A)

/** Jumlah lagu riwayat yang ditampilkan di halaman Koleksi (daftar lengkap ada di Replay). */
private const val HISTORY_PREVIEW = 30

/** Jumlah kolom di grid playlist. */
private const val PLAYLIST_COLUMNS = 3

@Composable
fun LibraryScreen(
    library: LibraryState,
    history: List<PlayedSong>,
    currentSongUrl: String?,
    isPlaying: Boolean,
    onOpenFavorites: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onPlayHistory: (List<Song>, Int) -> Unit,
    onRemoveHistory: (Song) -> Unit,
    importState: PlaylistImportState,
    onImportPlaylist: (String) -> Unit,
    onCancelImport: () -> Unit,
    onImportConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreate by remember { mutableStateOf(false) }
    var showLibraryMenu by remember { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    // 0 = Your Library, 1 = Your Playlist
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val recent = remember(history) { history.take(HISTORY_PREVIEW).map { it.song } }
    // Isi tab baru memudar masuk sambil bergeser dari arah tab-nya
    var slideDir by remember { mutableIntStateOf(1) }
    var animateTab by remember { mutableStateOf(false) }
    val enter = remember(tab) { Animatable(if (animateTab) 0f else 1f) }
    LaunchedEffect(tab) {
        if (animateTab) enter.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }
    val tabEnter = Modifier.graphicsLayer {
        alpha = enter.value
        translationX = (1f - enter.value) * 40.dp.toPx() * slideDir
    }

    val menuAlpha by animateFloatAsState(
        targetValue = if (tab == 1) 1f else 0f,
        animationSpec = tween(200),
        label = "menuAlpha"
    )

    // Impor selesai: tutup dialog, kabarkan hasilnya, lalu buka playlist barunya
    LaunchedEffect(importState) {
        if (importState is PlaylistImportState.Done) {
            showImport = false
            val message = buildString {
                append("Playlist \"${importState.name}\" diimpor (${importState.songCount} lagu)")
                importState.note?.let { append(". ").append(it) }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            onImportConsumed()
            tab = 1
            onOpenPlaylist(importState.playlistId)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = LocalBottomInset.current)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Koleksi",
                    fontFamily = outfitFamily(),
                    fontSize = 20.sp, // sama dengan teks "SonoraMusic" di beranda
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                // Ruangnya selalu ada (tinggi header tetap saat pindah tab); tombolnya hanya di "Your Playlist"
                Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    if (menuAlpha > 0f) {
                        IconButton(
                            onClick = { showLibraryMenu = true },
                            enabled = tab == 1,
                            modifier = Modifier
                                .size(32.dp)
                                .graphicsLayer {
                                    alpha = menuAlpha
                                    scaleX = menuAlpha
                                    scaleY = menuAlpha
                                }
                        ) {
                            Icon(AppIcons.MoreVert, contentDescription = "Opsi playlist", modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibraryPill("Your Library", selected = tab == 0) {
                    if (tab != 0) { slideDir = -1; animateTab = true; tab = 0 }
                }
                LibraryPill("Your Playlist", selected = tab == 1) {
                    if (tab != 1) { slideDir = 1; animateTab = true; tab = 1 }
                }
            }
        }

        if (tab == 0) {
            item {
                Column(
                    modifier = tabEnter.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CollectionCard(
                            title = "Favorit",
                            accent = AccentFavorite,
                            icon = AppIcons.HeartFilled,
                            onClick = onOpenFavorites,
                            modifier = Modifier.weight(1f)
                        )
                        CollectionCard(
                            title = "Replay",
                            accent = AccentReplay,
                            icon = AppIcons.Replay,
                            onClick = onOpenReplay,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CollectionCard(
                            title = "Paling Sering Diputar",
                            accent = AccentMostPlayed,
                            icon = AppIcons.Trending,
                            onClick = onOpenMostPlayed,
                            modifier = Modifier.weight(1f)
                        )
                        CollectionCard(
                            title = "Diunduh",
                            accent = AccentDownloads,
                            icon = AppIcons.Download,
                            onClick = onOpenDownloads,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "History",
                    fontFamily = outfitFamily(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = tabEnter.padding(top = 28.dp, bottom = 8.dp)
                )
            }

            if (recent.isEmpty()) {
                item {
                    Text(
                        text = "Belum ada riwayat. Lagu yang kamu putar akan muncul di sini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = tabEnter.padding(top = 8.dp)
                    )
                }
            } else {
                itemsIndexed(recent, key = { _, song -> song.url }) { index, song ->
                    Box(modifier = tabEnter) {
                        HistoryRow(
                            song = song,
                            isCurrent = song.url == currentSongUrl,
                            isPlaying = isPlaying,
                            onClick = { onPlayHistory(recent, index) },
                            onRemove = { onRemoveHistory(song) }
                        )
                    }
                }
            }
        } else {
            // Grid 3 kolom: tile "+" di dalam kotak jadi sel pertama, playlist berikutnya
            // mengisi kolom lalu turun ke baris di bawahnya.
            val cells: List<Playlist?> = listOf<Playlist?>(null) + library.playlists
            val rows = cells.chunked(PLAYLIST_COLUMNS)
            items(rows, key = { row -> row.first()?.id ?: "create" }) { row ->
                Row(
                    modifier = tabEnter.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { playlist ->
                        if (playlist == null) {
                            PlaylistTile(
                                title = "Buat playlist",
                                subtitle = null,
                                onClick = { showCreate = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_plus),
                                        contentDescription = "Playlist baru",
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        } else {
                            PlaylistTile(
                                title = playlist.name,
                                subtitle = "Kamu",
                                onClick = { onOpenPlaylist(playlist.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                val cover = playlist.thumbnailPath?.let { android.net.Uri.fromFile(java.io.File(it)).toString() }
                                    ?: playlist.songs.firstOrNull()?.thumbnailUrl
                                if (cover != null) {
                                    AsyncImage(
                                        model = cover,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(AppIcons.MusicNote, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                    // Baris terakhir yang belum penuh: isi sisa kolom supaya ukuran tile tetap sama
                    repeat(PLAYLIST_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // Teks merek di tengah layar, di bawah grid playlist
            item(key = "brand-footer") {
                Column(modifier = tabEnter) {
                    Spacer(Modifier.height(28.dp))
                    BrandFooter()
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showCreate) {
        NameDialog(
            title = "Playlist baru",
            confirmText = "Buat",
            onConfirm = {
                onCreatePlaylist(it)
                showCreate = false
                tab = 1
            },
            onDismiss = { showCreate = false }
        )
    }

    if (showLibraryMenu) {
        LibraryOptionsSheet(
            onDismiss = { showLibraryMenu = false },
            onImportPlaylist = { showImport = true }
        )
    }

    if (showImport) {
        ImportPlaylistDialog(
            state = importState,
            onImport = onImportPlaylist,
            onDismiss = {
                showImport = false
                onCancelImport()
            }
        )
    }
}

@Composable
private fun LibraryPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    val background by animateColorAsState(if (selected) PillSelected else Color.Transparent, tween(250), label = "pillBg")
    val borderColor by animateColorAsState(if (selected) PillSelected else outline, tween(250), label = "pillBorder")
    val textColor by animateColorAsState(if (selected) Sonora.onAccentFill(Color.Black) else Sonora.Ink, tween(250), label = "pillText")
    // Pil yang dipilih membesar sedikit dengan pantulan, yang lain sedikit mengecil
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.95f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 400f),
        label = "pillScale"
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

@Composable
private fun CollectionCard(
    title: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Gaya sama dengan GenrePill di Beranda: latar gelap + garis tepi gradien aksen
    val shape = RoundedCornerShape(12.dp)
    val borderBrush = Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.25f)))

    Row(
        modifier = modifier
            .height(44.dp)
            .pressClickable(shape = shape, onClick = onClick)
            .background(Sonora.Surface)
            .border(1.dp, borderBrush, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoryRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val songMenu = LocalSongMenu.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(pressedScale = PRESS_SCALE_ROW, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayingThumbSwap(active = isCurrent && isPlaying, isPlaying = true, size = 48.dp) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontFamily = outfitFamily(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
            ArtistLine(song.url) { mod ->
                Text(
                    text = artistLabel(song),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = mod.basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
        IconButton(onClick = { songMenu.show(song, SongMenuRemove("Hapus dari riwayat", onRemove)) }) {
            Icon(AppIcons.MoreVert, contentDescription = "Opsi")
        }
    }
}

/** Satu sel di grid playlist: cover persegi, nama di bawahnya, lalu teks kecil (opsional). */
@Composable
private fun PlaylistTile(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cover: @Composable () -> Unit
) {
    Column(modifier = modifier.pressClickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            cover()
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            fontFamily = outfitFamily(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}