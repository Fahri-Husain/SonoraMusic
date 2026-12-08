package com.fahrii.musicapp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fahrii.musicapp.data.Song
import kotlinx.coroutines.launch

private val SheetBg = Color(0xFF1F1F1F)

/**
 * Bottom sheet bagikan lagu, seperti Spotify: pratinjau kartu lagu dengan warna latar dari
 * warna dominan cover, deretan warna lain untuk dipilih, lalu tombol bagikan gambar kartunya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongShareSheet(
    song: Song,
    artist: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var cover by remember { mutableStateOf<Bitmap?>(null) }
    // Warna dominan cover lebih dulu, lalu warna lain dari cover, terakhir hitam
    var swatches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var cardColor by remember { mutableStateOf<Int?>(null) }
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var sharing by remember { mutableStateOf(false) }

    // Cover dimuat besar (1024 px) supaya tajam di kartu 1080 px
    LaunchedEffect(song.thumbnailUrl) {
        val bmp = LyricsCard.loadCover(context, song.thumbnailUrl, size = 1024)
        val colors = LyricsCard.palette(bmp, max = 5)
        cover = bmp
        swatches = colors + android.graphics.Color.BLACK
        cardColor = colors.first()
    }

    // Kartu digambar ulang tiap warna berganti; kartu lama tetap tampil selama menggambar (tanpa berkedip)
    LaunchedEffect(cardColor) {
        val color = cardColor ?: return@LaunchedEffect
        card = LyricsCard.renderSong(context, cover, song.title, artist, color)
    }

    val shareText = remember(song.url, song.title, artist) { songShareText(song, artist) }
    val hasLink = song.url.startsWith("http")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBg,
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pratinjau: gambar yang sama persis dengan yang akan dibagikan
            Box(
                modifier = Modifier
                    .height(380.dp)
                    .aspectRatio(CARD_ASPECT),
                contentAlignment = Alignment.Center
            ) {
                val preview = card
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Pratinjau kartu lagu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp, color = Color.White)
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                swatches.forEach { swatch ->
                    val chosen = swatch == cardColor
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(
                                width = if (chosen) 3.dp else 1.dp,
                                color = if (chosen) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable { cardColor = swatch }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasLink) {
                    ShareActionButton(
                        text = "Salin link",
                        filled = false,
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        onClick = { copyLink(context, song.url) }
                    )
                }
                ShareActionButton(
                    text = "Bagikan",
                    filled = true,
                    enabled = card != null && !sharing,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val bmp = card ?: return@ShareActionButton
                        scope.launch {
                            sharing = true
                            try {
                                LyricsCard.share(
                                    context = context,
                                    bitmap = bmp,
                                    chooserTitle = "Bagikan lagu",
                                    filePrefix = "lagu",
                                    text = shareText
                                )
                            } finally {
                                sharing = false
                            }
                        }
                    }
                )
            }
        }
    }
}

/** Perbandingan sisi kartu (1080 x 1350), sama dengan ukuran gambar di [LyricsCard]. */
private const val CARD_ASPECT = 1080f / 1350f

/** "Judul - Artis" + link kalau lagunya punya link web. */
private fun songShareText(song: Song, artist: String): String = buildString {
    append(song.title).append(" - ").append(artist)
    if (song.url.startsWith("http")) append('\n').append(song.url)
}

private fun copyLink(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Link lagu", url))
    Toast.makeText(context, "Link disalin", Toast.LENGTH_SHORT).show()
}

@Composable
private fun ShareActionButton(
    text: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        filled && enabled -> Color.White
        filled -> Color.White.copy(alpha = 0.25f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) Color.Black else Color.White
        )
    }
}
