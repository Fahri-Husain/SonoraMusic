package com.fahrii.musicapp.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.fahrii.musicapp.R
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import androidx.compose.foundation.border
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.lerp as colorLerp


enum class BottomTab { HOME, COLLECTION, SEARCH }

private val BarItemWidth = 96.dp
private val CircleSize = 64.dp
private val SideMargin = 12.dp
private val ItemGap = 12.dp
private val RowTop = 6.dp
private val RowBottom = 10.dp
private val SageGreen: Color get() = Sonora.AccentFill

/** Penanda tiap bagian bar di dalam Layout (MiniPlayer bisa tidak ada kalau belum ada lagu). */
private enum class BarSlot { Mini, Pill, Circle }

/**
 * Bar mengambang di bawah: mini player, pill Beranda/Koleksi, dan bulatan cari.
 *
 * - [compact] = false (Beranda, Koleksi, dll.): mini player di atas, di bawahnya pill + bulatan cari.
 * - [compact] = true (halaman Cari): bulatan cari di kiri, mini player di kanannya, pill hilang.
 *
 * Perpindahan keduanya dianimasikan: bulatan cari bergeser ke kiri, mini player turun dan
 * bergeser ke kanan (lebarnya menyusut dari sisi kiri), pill memudar.
 *
 * [onSelect] dipanggil untuk Beranda/Koleksi; bulatan cari memanggil [onSearchClick].
 */
@Composable
fun SonoraBottomBars(
    selected: BottomTab,
    compact: Boolean,
    playerState: PlayerUiState,
    backdrop: GlassBackdrop,
    onSelect: (BottomTab) -> Unit,
    onSearchClick: () -> Unit,
    onToggle: () -> Unit,
    onPlayerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 0f = tampilan penuh, 1f = ringkas. Dibaca di fase layout/draw saja, tanpa recompose per frame
    val progress = animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = tween(TAB_SLIDE_MS, easing = FastOutSlowInEasing),
        label = "barCompact"
    )

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        content = {
            MiniPlayer(
                state = playerState,
                backdrop = backdrop,
                onToggle = onToggle,
                onClick = onPlayerClick,
                modifier = Modifier.layoutId(BarSlot.Mini)
            )
            Box(
                modifier = Modifier
                    .layoutId(BarSlot.Pill)
                    .graphicsLayer { alpha = (1f - progress.value * 1.5f).coerceIn(0f, 1f) }
            ) {
                NavPill(selected = selected, backdrop = backdrop, onSelect = onSelect)
            }
            Box(modifier = Modifier.layoutId(BarSlot.Circle)) {
                SearchCircle(
                    searchSelected = selected == BottomTab.SEARCH,
                    backdrop = backdrop,
                    onClick = onSearchClick
                )
            }
        }
    ) { measurables, constraints ->
        val t = progress.value.coerceIn(0f, 1f)
        val maxW = constraints.maxWidth
        val margin = SideMargin.roundToPx()
        val circleSize = CircleSize.roundToPx()
        val gap = ItemGap.roundToPx()
        val rowTop = RowTop.roundToPx()
        val rowBottom = RowBottom.roundToPx()

        val loose = Constraints(maxWidth = maxW)
        val pill = measurables.first { it.layoutId == BarSlot.Pill }.measure(loose)
        val circle = measurables.first { it.layoutId == BarSlot.Circle }.measure(loose)

        // Mini player: penuh lebar saat tampilan penuh; saat ringkas sisi kirinya
        // bergeser ke kanan bulatan cari (padding 12dp miliknya jadi jarak ke bulatan)
        val miniX = lerp(0, margin + circleSize, t)
        val mini = measurables
            .firstOrNull { it.layoutId == BarSlot.Mini }
            ?.measure(Constraints.fixedWidth(maxW - miniX))
        val miniH = mini?.height ?: 0

        // Tinggi: tampilan penuh = mini player + baris pill; ringkas = satu baris
        val compactRowH = maxOf(circleSize, miniH)
        val fullH = miniH + rowTop + circleSize + rowBottom
        val compactH = rowTop + compactRowH + rowBottom
        val totalH = lerp(fullH, compactH, t)

        // Posisi baris pill + bulatan: di tengah saat penuh, bulatan ke tepi kiri saat ringkas
        val fullStartX = (maxW - (pill.width + gap + circle.width)) / 2
        val circleX = lerp(fullStartX + pill.width + gap, margin, t)
        val rowY = lerp(miniH + rowTop, rowTop + (compactRowH - circleSize) / 2, t)
        val miniY = lerp(0, rowTop + (compactRowH - miniH) / 2, t)

        layout(maxW, totalH) {
            mini?.place(miniX, miniY)
            // Pill sudah transparan saat ringkas; tidak ditempatkan supaya tidak menangkap sentuhan
            if (t < 1f) pill.place(fullStartX, rowY)
            circle.place(circleX, rowY)
        }
    }
}

/** Pill Beranda/Koleksi dengan penanda tab aktif yang bergeser di antara keduanya. */
@Composable
private fun NavPill(
    selected: BottomTab,
    backdrop: GlassBackdrop,
    onSelect: (BottomTab) -> Unit
) {
    val searchSelected = selected == BottomTab.SEARCH

    // Posisi pill terakhir di Beranda/Koleksi; saat tab Cari aktif pill memudar di tempatnya
    var pillTab by remember { mutableStateOf(if (searchSelected) BottomTab.HOME else selected) }
    LaunchedEffect(selected) { if (selected != BottomTab.SEARCH) pillTab = selected }

    val pillOffset by animateDpAsState(
        targetValue = if (pillTab == BottomTab.COLLECTION) BarItemWidth else 0.dp,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
        label = "pillOffset"
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (searchSelected) 0f else 1f,
        animationSpec = tween(200),
        label = "pillAlpha"
    )

    val fraction = (pillOffset / BarItemWidth).coerceIn(0f, 1f)
    val homeWeight = (1f - fraction) * pillAlpha
    val collectionWeight = fraction * pillAlpha
    val homeTint = colorLerp(Sonora.Ink, SageGreen, homeWeight)
    val collectionTint = colorLerp(Sonora.Ink, SageGreen, collectionWeight)

    Box(
        modifier = Modifier
            .height(CircleSize)
            .glass(backdrop, CircleShape)
            .padding(6.dp)
    ) {
        // Pill penanda tab aktif: satu elemen yang bergeser di antara Beranda <-> Koleksi
        Box(
            modifier = Modifier
                .offset { IntOffset(pillOffset.roundToPx(), 0) }
                .width(BarItemWidth)
                .fillMaxHeight()
                .graphicsLayer { alpha = pillAlpha }
                // Blur saja: tanpa lensa, vibrancy, gradien, maupun border kaca
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = { blur(32f.dp.toPx()) },                         // sebelumnya 12f
                    onDrawSurface = {
                        drawRect(if (Sonora.isDark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.6f))
                    }
                )
                .clip(CircleShape)
                .border(1.dp, Sonora.Ink.copy(alpha = 0.10f), CircleShape)
        )

        Row(
            modifier = Modifier.fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarItem(
                icon = {
                    NavIcon(
                        on = R.drawable.ic_home_on,
                        off = R.drawable.ic_home_off,
                        selected = homeWeight > 0.5f,
                        tint = homeTint
                    )
                },
                label = "Beranda",
                tint = homeTint
            ) {
                pillTab = BottomTab.HOME
                onSelect(BottomTab.HOME)
            }

            BarItem(
                icon = {
                    NavIcon(
                        on = R.drawable.ic_collection_on,
                        off = R.drawable.ic_collection_off,
                        selected = collectionWeight > 0.5f,
                        tint = collectionTint
                    )
                },
                label = "Koleksi",
                tint = collectionTint
            ) {
                pillTab = BottomTab.COLLECTION
                onSelect(BottomTab.COLLECTION)
            }
        }
    }
}

/** Bulatan cari; latarnya menyala tipis saat halaman Cari sedang aktif. */
@Composable
private fun SearchCircle(
    searchSelected: Boolean,
    backdrop: GlassBackdrop,
    onClick: () -> Unit
) {
    val highlight by animateFloatAsState(
        targetValue = if (searchSelected) 0.12f else 0f,
        animationSpec = tween(200),
        label = "searchHighlight"
    )

    Box(
        modifier = Modifier
            .size(CircleSize)
            .glass(backdrop, CircleShape)
            .background(Sonora.Ink.copy(alpha = highlight), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        NavIcon(
            on = R.drawable.ic_search,
            off = R.drawable.ic_search,
            selected = searchSelected,
            // Dipakai langsung tanpa animasi warna: ikon ini satu warna, dan animasinya bikin kedip
            // sendiri saat tema berganti sementara bagian bar lain langsung berubah
            tint = Sonora.Ink
        )
    }
}

@Composable
private fun BarItem(
    icon: @Composable () -> Unit,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {

    // Latar pill digambar terpisah di NavPill supaya bisa bergeser antar item
    Column(
        modifier = Modifier
            .width(BarItemWidth)
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tint)
    }
}