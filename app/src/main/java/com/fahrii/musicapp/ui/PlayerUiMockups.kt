package com.fahrii.musicapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.fahrii.musicapp.data.PlayerUiStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Lebar dan tinggi kanvas mockup, dalam satuan gambar (1 satuan = 1 dp). */
private const val MOCK_W = 128f
private const val MOCK_H = 232f

/**
 * Pratinjau skematis halaman Sedang Diputar untuk tiap [PlayerUiStyle], digambar langsung dengan
 * Canvas supaya tidak perlu aset gambar. Semua koordinat di bawah memakai ruang 128 x 232 yang
 * diskalakan otomatis ke ukuran kanvas.
 */
@Composable
internal fun PlayerUiMockup(
    style: PlayerUiStyle,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) Color(0xFF9CAF88) else Color.White.copy(alpha = 0.12f)
    Canvas(
        modifier = modifier
            .size(width = MOCK_W.dp, height = MOCK_H.dp)
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
    ) {
        scale(scale = size.width / MOCK_W, pivot = Offset.Zero) {
            when (style) {
                PlayerUiStyle.DEFAULT -> drawDefaultMock()
                PlayerUiStyle.OPTION_2 -> drawStackedDiscMock()
                PlayerUiStyle.OPTION_3 -> drawSquareCardMock()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Helper gambar kecil
// ---------------------------------------------------------------------------------------------

private fun DrawScope.pill(x: Float, y: Float, w: Float, h: Float, color: Color) =
    drawRoundRect(color, Offset(x, y - h / 2f), Size(w, h), CornerRadius(h / 2f))

private fun DrawScope.dot(cx: Float, cy: Float, r: Float, color: Color) =
    drawCircle(color, r, Offset(cx, cy))

private fun DrawScope.playTriangle(cx: Float, cy: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(cx - r * 0.45f, cy - r * 0.7f)
        lineTo(cx + r * 0.75f, cy)
        lineTo(cx - r * 0.45f, cy + r * 0.7f)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.pauseBars(cx: Float, cy: Float, r: Float, color: Color) {
    val w = r * 0.38f
    val h = r * 1.3f
    drawRoundRect(color, Offset(cx - r * 0.55f, cy - h / 2), Size(w, h), CornerRadius(1f))
    drawRoundRect(color, Offset(cx + r * 0.17f, cy - h / 2), Size(w, h), CornerRadius(1f))
}

private fun DrawScope.homeIndicator(color: Color) =
    pill(MOCK_W / 2f - 22f, MOCK_H - 7f, 44f, 2.2f, color)

// ---------------------------------------------------------------------------------------------
// Default: cover melingkar, latar mengikuti warna sampul (seperti halaman Sedang Diputar sekarang)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawDefaultMock() {
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFFB8243F),
            0.55f to Color(0xFF1A0D14),
            1f to Color(0xFF0C0C0E),
            startY = 0f,
            endY = MOCK_H
        )
    )

    // Header: tombol kembali, judul, tombol favorit
    dot(18f, 22f, 7.5f, Color.White.copy(alpha = 0.2f))
    dot(110f, 22f, 7.5f, Color.White.copy(alpha = 0.2f))
    pill(46f, 17f, 36f, 2.6f, Color.White.copy(alpha = 0.5f))
    pill(40f, 25f, 48f, 4.2f, Color.White.copy(alpha = 0.9f))

    // Cover melingkar
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF7A2C52), Color(0xFF1B0F19)),
            center = Offset(56f, 76f),
            radius = 46f
        ),
        radius = 42f,
        center = Offset(64f, 84f)
    )
    dot(78f, 70f, 3f, Color.White.copy(alpha = 0.55f))
    dot(54f, 72f, 3f, Color.White.copy(alpha = 0.35f))

    // Judul dan artis
    pill(34f, 142f, 60f, 6.5f, Color.White)
    pill(50f, 155f, 28f, 3.6f, Color.White.copy(alpha = 0.4f))

    // Baris lirik
    pill(38f, 170f, 52f, 2.6f, Color.White.copy(alpha = 0.18f))

    // Seekbar
    pill(14f, 186f, 100f, 2.2f, Color.White.copy(alpha = 0.25f))
    pill(14f, 186f, 28f, 2.2f, Color.White)
    dot(42f, 186f, 3.2f, Color.White)

    // Kontrol
    val y = 210f
    dot(18f, y, 4.2f, Color.White.copy(alpha = 0.45f))
    dot(42f, y, 4.8f, Color.White.copy(alpha = 0.85f))
    dot(64f, y, 13f, Color.White)
    playTriangle(64f, y, 8f, Color(0xFF111111))
    dot(86f, y, 4.8f, Color.White.copy(alpha = 0.85f))
    dot(110f, y, 4.2f, Color.White.copy(alpha = 0.45f))
}

// ---------------------------------------------------------------------------------------------
// Opsi 2: cakram bertumpuk + seekbar melengkung (latar terang, cover berikutnya mengintip di atas)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawStackedDiscMock() {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFFD5D5D8), Color(0xFFEEEEEF)),
            startY = 0f,
            endY = MOCK_H
        )
    )

    // Cakram bertumpuk: yang paling bawah digambar paling awal, cakram utama paling akhir
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF4A62C8), Color(0xFF0F1A45)),
            center = Offset(64f, 38f),
            radius = 36f
        ),
        radius = 34f,
        center = Offset(64f, 38f)
    )
    drawCircle(Color(0xFFE5392B), radius = 34f, center = Offset(64f, 64f))
    dot(64f, 62f, 8f, Color.White)
    dot(64f, 62f, 3.2f, Color(0xFFE5392B))
    drawCircle(Color(0xFF2B2B2E), radius = 38f, center = Offset(64f, 102f))

    // Teks di dalam cakram utama
    pill(54f, 90f, 20f, 2.2f, Color.White.copy(alpha = 0.45f))
    pill(44f, 99f, 40f, 4f, Color.White)
    pill(50f, 108f, 28f, 2.2f, Color.White.copy(alpha = 0.45f))

    // Seekbar melingkar di sisi bawah cakram, lengkap dengan penanda posisi
    val arcRadius = 46f
    val arcTopLeft = Offset(64f - arcRadius, 102f - arcRadius)
    val arcSize = Size(arcRadius * 2, arcRadius * 2)
    drawArc(
        Color.Black.copy(alpha = 0.28f), startAngle = 20f, sweepAngle = 160f, useCenter = false,
        topLeft = arcTopLeft, size = arcSize, style = Stroke(width = 2f, cap = StrokeCap.Round)
    )
    drawArc(
        Color.Black.copy(alpha = 0.85f), startAngle = 150f, sweepAngle = 30f, useCenter = false,
        topLeft = arcTopLeft, size = arcSize, style = Stroke(width = 2f, cap = StrokeCap.Round)
    )
    val knobAngle = 150.0 * PI / 180.0
    val knob = Offset(64f + arcRadius * cos(knobAngle).toFloat(), 102f + arcRadius * sin(knobAngle).toFloat())
    dot(knob.x, knob.y, 4.2f, Color.Black.copy(alpha = 0.85f))
    dot(knob.x, knob.y, 2f, Color.White)

    // Header: kembali dan menu
    pill(12f, 18f, 7f, 1.8f, Color.Black.copy(alpha = 0.7f))
    pill(110f, 15f, 8f, 1.6f, Color.Black.copy(alpha = 0.7f))
    pill(110f, 18f, 8f, 1.6f, Color.Black.copy(alpha = 0.7f))
    pill(110f, 21f, 8f, 1.6f, Color.Black.copy(alpha = 0.7f))

    // Waktu
    pill(46f, 154f, 36f, 3f, Color.Black.copy(alpha = 0.45f))

    // Kontrol
    val y = 178f
    dot(14f, y, 3.6f, Color.Black.copy(alpha = 0.6f))
    dot(38f, y, 3.8f, Color.Black.copy(alpha = 0.7f))
    dot(64f, y, 13f, Color(0xFF151517))
    playTriangle(64f, y, 8f, Color.White)
    dot(90f, y, 3.8f, Color.Black.copy(alpha = 0.7f))
    dot(114f, y, 3.6f, Color.Black.copy(alpha = 0.6f))

    // Bar navigasi bawah
    val navY = 208f
    listOf(22f, 50f, 78f, 106f).forEachIndexed { i, x ->
        dot(x, navY, 3.4f, Color.Black.copy(alpha = if (i == 0) 0.7f else 0.35f))
        pill(x - 7f, navY + 9f, 14f, 2f, Color.Black.copy(alpha = if (i == 0) 0.6f else 0.3f))
    }
    homeIndicator(Color.Black.copy(alpha = 0.7f))
}

// ---------------------------------------------------------------------------------------------
// Opsi 3: cover kotak berbingkai progres, gelombang suara, dan daftar "Berikutnya"
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawSquareCardMock() {
    val blue = Color(0xFF3D63E8)
    drawRect(Color(0xFFF6F8FE))

    // Header
    pill(10f, 16f, 6f, 1.8f, Color(0xFF222633))
    pill(46f, 16f, 36f, 3.2f, Color(0xFF222633).copy(alpha = 0.85f))
    drawRoundRect(
        Color(0xFF222633).copy(alpha = 0.6f), Offset(104f, 11f), Size(10f, 10f),
        CornerRadius(2.5f), style = Stroke(1.4f)
    )

    // Cover kotak + bingkai progres
    drawRoundRect(
        Color(0xFF3D63E8).copy(alpha = 0.14f), Offset(22f, 26f), Size(84f, 84f),
        CornerRadius(20f), style = Stroke(2.6f)
    )
    val progress = Path().apply {
        moveTo(54f, 26f)
        lineTo(86f, 26f)
        arcTo(androidx.compose.ui.geometry.Rect(66f, 26f, 106f, 66f), 270f, 90f, false)
        lineTo(106f, 90f)
    }
    drawPath(progress, blue, style = Stroke(2.6f, cap = StrokeCap.Round))
    drawRoundRect(
        Brush.verticalGradient(
            listOf(Color(0xFF232C57), Color(0xFF0C102C)),
            startY = 30f, endY = 106f
        ),
        Offset(27f, 31f), Size(74f, 74f), CornerRadius(14f)
    )
    dot(56f, 70f, 8f, Color(0xFF9DB4F2))
    dot(70f, 80f, 6f, Color(0xFF7C95E0))
    dot(76f, 62f, 5f, Color(0xFFB8C8F6))

    pill(54f, 118f, 20f, 2.4f, Color(0xFF222633).copy(alpha = 0.3f))

    // Judul + artis + favorit/bagikan
    dot(14f, 136f, 3.6f, blue)
    pill(36f, 134f, 56f, 7f, Color(0xFF14172A))
    pill(50f, 147f, 28f, 3.4f, Color(0xFF14172A).copy(alpha = 0.35f))
    dot(114f, 136f, 3.4f, Color(0xFF14172A).copy(alpha = 0.35f))

    // Gelombang suara; bagian yang sudah lewat berwarna biru
    val bars = 27
    val left = 12f
    val step = (MOCK_W - 24f) / bars
    for (i in 0 until bars) {
        val h = 4f + 11f * (0.5f + 0.5f * sin(i * 0.9f)) * (0.55f + 0.45f * cos(i * 0.37f))
        val color = if (i < bars * 0.45f) blue else Color(0xFFB9C4EC)
        val x = left + i * step
        drawLine(color, Offset(x, 166f - h / 2), Offset(x, 166f + h / 2), 1.6f, StrokeCap.Round)
    }

    // Kontrol
    val y = 188f
    dot(14f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))
    dot(40f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))
    dot(52f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))
    pauseBars(64f, y, 6f, Color(0xFF14172A))
    dot(76f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))
    dot(88f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))
    dot(114f, y, 3.2f, Color(0xFF14172A).copy(alpha = 0.55f))

    // "Berikutnya"
    pill(12f, 203f, 30f, 3.2f, Color(0xFF14172A).copy(alpha = 0.8f))
    pill(90f, 203f, 26f, 2.6f, Color(0xFF14172A).copy(alpha = 0.3f))
    drawRoundRect(Color(0xFFE9EEFC), Offset(10f, 210f), Size(108f, 18f), CornerRadius(8f))
    drawRoundRect(Color(0xFF8DA2E8), Offset(14f, 213f), Size(12f, 12f), CornerRadius(3f))
    pill(31f, 216f, 20f, 2.2f, Color(0xFF14172A).copy(alpha = 0.35f))
    pill(31f, 222f, 34f, 3.2f, Color(0xFF14172A).copy(alpha = 0.85f))
    dot(108f, 219f, 4.6f, Color(0xFF14172A).copy(alpha = 0.9f))
    playTriangle(108f, 219f, 3.2f, Color.White)
}