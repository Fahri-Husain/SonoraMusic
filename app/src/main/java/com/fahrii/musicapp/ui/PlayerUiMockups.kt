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
    val borderColor = if (selected) Sonora.AccentFill else Color.White.copy(alpha = 0.12f)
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
// Opsi 2: cakram bertumpuk + seekbar melengkung (mengikuti tema, cover berikutnya mengintip di atas)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawStackedDiscMock() {
    // Mengikuti tema: gelap (latar beranda, ikon putih, garis sage) atau terang (tampilan awal)
    val dark = Sonora.isDark
    val ink = if (dark) Color.White else Color.Black
    val bg = if (dark) Color(0xFF060606) else Color.White
    val track = Sonora.AccentFill
    val column = if (dark) track else Color.White // kolom di belakang cakram: putih transparan di mode terang
    if (dark) {
        drawRect(bg)
    } else {
        drawRect(
            Brush.verticalGradient(
                listOf(Sonora.PlayerLightTop, Sonora.PlayerLightBottom),
                startY = 0f,
                endY = MOCK_H
            )
        )
    }

    // Empat cakram: cakram utama (R = 38) + tiga cakram belakang berskala 0.895. Tumpukan menempel ke tepi
    // atas layar: cakram ke-4 naik sampai bar notifikasi dan sedikit terpotong. Jarak antar pusat mengikuti
    // geometri di layar pemutar (1.0R, 1.68R, 2.2R di atas pusat cakram utama; pusat utama 2.95R dari atas).
    val r = 38f
    val rBack = r * 0.895f
    val cy = r * 2.95f // pusat cakram utama
    val c1 = cy - r * 1.0f
    val c2 = cy - r * 1.68f
    val c3 = cy - r * 2.2f

    // Latar abu berbentuk kolom di belakang tumpukan cakram: selebar cakram belakang (kiri-kanan mentok ke
    // tepinya), dari pusat cakram ke-4 sampai pusat cakram utama. Sudut atasnya tertutup cakram ke-4, jadi
    // kotak abunya tidak kelihatan.
    drawRect(
        Brush.verticalGradient(
            listOf(column.copy(alpha = if (dark) 0.18f else 0.35f), column.copy(alpha = if (dark) 0.32f else 0.55f)),
            startY = c3,
            endY = cy
        ),
        topLeft = Offset(64f - rBack, c3),
        size = Size(rBack * 2f, cy - c3)
    )

    // Cakram bertumpuk: yang paling belakang digambar paling awal, cakram utama paling akhir
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF4A62C8), Color(0xFF0F1A45)),
            center = Offset(64f, c3),
            radius = rBack + 2f
        ),
        radius = rBack,
        center = Offset(64f, c3)
    )
    drawCircle(Color(0xFF2E9C8A), radius = rBack, center = Offset(64f, c2))
    drawCircle(Color(0xFFE5392B), radius = rBack, center = Offset(64f, c1))
    dot(64f, c1 - 2f, 8f, Color.White)
    dot(64f, c1 - 2f, 3.2f, Color(0xFFE5392B))
    // Bayangan sage lembut (glow) di sekeliling cakram utama
    drawCircle(
        Brush.radialGradient(
            0.8f to (if (dark) Sonora.accentFor(dark = true).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.9f)),
            1f to Color.Transparent,
            center = Offset(64f, cy),
            radius = r * 1.15f
        ),
        radius = r * 1.15f,
        center = Offset(64f, cy)
    )
    drawCircle(Color(0xFF2B2B2E), radius = r, center = Offset(64f, cy))

    // Teks di dalam cakram utama
    pill(54f, cy - 12f, 20f, 2.2f, Color.White.copy(alpha = 0.45f))
    pill(44f, cy - 3f, 40f, 4f, Color.White)
    pill(50f, cy + 6f, 28f, 2.2f, Color.White.copy(alpha = 0.45f))

    // Seekbar melingkar di sisi bawah cakram, lengkap dengan penanda posisi
    val arcRadius = r * 1.21f
    val arcTopLeft = Offset(64f - arcRadius, cy - arcRadius)
    val arcSize = Size(arcRadius * 2, arcRadius * 2)
    drawArc(
        track.copy(alpha = if (dark) 0.5f else 0.7f), startAngle = 0f, sweepAngle = 180f, useCenter = false,
        topLeft = arcTopLeft, size = arcSize, style = Stroke(width = 2f, cap = StrokeCap.Round)
    )
    drawArc(
        ink.copy(alpha = 0.85f), startAngle = 150f, sweepAngle = 30f, useCenter = false,
        topLeft = arcTopLeft, size = arcSize, style = Stroke(width = 2f, cap = StrokeCap.Round)
    )
    val knobAngle = 150.0 * PI / 180.0
    val knob = Offset(
        64f + arcRadius * cos(knobAngle).toFloat(),
        cy + arcRadius * sin(knobAngle).toFloat()
    )
    dot(knob.x, knob.y, 4.2f, ink.copy(alpha = 0.85f))
    dot(knob.x, knob.y, 2f, bg)

    // Header: kembali dan menu
    pill(12f, 18f, 7f, 1.8f, ink.copy(alpha = 0.7f))
    dot(114f, 14f, 1.3f, ink.copy(alpha = 0.7f))
    dot(114f, 18f, 1.3f, ink.copy(alpha = 0.7f))
    dot(114f, 22f, 1.3f, ink.copy(alpha = 0.7f))

    // Satu baris lirik di tengah antara cakram dan kontrol, di atas waktu
    pill(12f, 168f, 84f, 3.6f, ink.copy(alpha = 0.7f))

    // Waktu di tengah; antrean (tiga garis) di atas shuffle, suka di atas repeat
    pill(46f, 184f, 36f, 3f, ink.copy(alpha = 0.45f))
    pill(10f, 181f, 8f, 1.4f, ink.copy(alpha = 0.7f))
    pill(10f, 184.5f, 8f, 1.4f, ink.copy(alpha = 0.7f))
    pill(10f, 188f, 8f, 1.4f, ink.copy(alpha = 0.7f))
    dot(114f, 185f, 3.4f, ink.copy(alpha = 0.7f))

    // Kontrol
    val y = 210f
    dot(14f, y, 3.6f, ink.copy(alpha = 0.6f))
    dot(38f, y, 3.8f, ink.copy(alpha = 0.7f))
    dot(64f, y, 13f, ink.copy(alpha = if (dark) 1f else 0.92f))
    playTriangle(64f, y, 8f, bg)
    dot(90f, y, 3.8f, ink.copy(alpha = 0.7f))
    dot(114f, y, 3.6f, ink.copy(alpha = 0.6f))
}
// ---------------------------------------------------------------------------------------------
// Opsi 3: cover kotak berbingkai progres (accent), lirik, dan daftar "Berikutnya"
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawSquareCardMock() {
    // Mengikuti tema dan warna accent, sama seperti layar aslinya
    val dark = Sonora.isDark
    val ink = if (dark) Color.White else Color(0xFF151517)
    val bg = if (dark) Color(0xFF060606) else Color.White
    val accent = Sonora.Accent
    val fill = Sonora.AccentFill
    if (dark) {
        drawRect(bg)
    } else {
        drawRect(
            Brush.verticalGradient(
                listOf(Sonora.PlayerLightTop, Sonora.PlayerLightBottom),
                startY = 0f,
                endY = MOCK_H
            )
        )
    }

    // Header: kembali, judul halaman, menu
    pill(10f, 16f, 6f, 1.8f, ink.copy(alpha = 0.7f))
    pill(44f, 16f, 40f, 3.2f, ink.copy(alpha = 0.85f))
    dot(114f, 12f, 1.3f, ink.copy(alpha = 0.7f))
    dot(114f, 16f, 1.3f, ink.copy(alpha = 0.7f))
    dot(114f, 20f, 1.3f, ink.copy(alpha = 0.7f))

    // Cover kotak + bingkai progres (accent), mulai dari tengah sisi atas searah jarum jam
    drawRoundRect(
        fill.copy(alpha = if (dark) 0.30f else 0.60f), Offset(22f, 26f), Size(84f, 84f),
        CornerRadius(20f), style = Stroke(2.6f)
    )
    val progress = Path().apply {
        moveTo(64f, 26f)
        lineTo(86f, 26f)
        arcTo(androidx.compose.ui.geometry.Rect(66f, 26f, 106f, 66f), 270f, 90f, false)
        lineTo(106f, 90f)
        arcTo(androidx.compose.ui.geometry.Rect(66f, 70f, 106f, 110f), 0f, 90f, false)
        lineTo(42f, 110f)
    }
    drawPath(progress, accent, style = Stroke(2.6f, cap = StrokeCap.Round))
    dot(42f, 110f, 4f, accent)
    dot(42f, 110f, 1.8f, bg)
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

    // Waktu
    pill(50f, 118f, 28f, 2.4f, ink.copy(alpha = 0.4f))

    // Suka (accent) di kiri, judul + artis di tengah, bagikan di kanan
    dot(14f, 137f, 3.6f, accent)
    pill(36f, 134f, 56f, 7f, ink)
    pill(50f, 146f, 28f, 3.4f, ink.copy(alpha = 0.4f))
    dot(114f, 137f, 3.4f, ink.copy(alpha = 0.5f))

    // Lirik menggantikan gelombang suara: baris aktif (accent) dan baris berikutnya (redup), rata tengah
    pill(26f, 161f, 76f, 4.2f, accent)
    pill(38f, 171f, 52f, 3f, ink.copy(alpha = 0.28f))

    // Kontrol: tombol play berwarna accent
    val y = 190f
    dot(14f, y, 3.2f, ink.copy(alpha = 0.55f))
    dot(40f, y, 3.6f, ink.copy(alpha = 0.8f))
    dot(64f, y, 10f, fill)
    playTriangle(64f, y, 5.5f, Color(0xFF151517))
    dot(88f, y, 3.6f, ink.copy(alpha = 0.8f))
    dot(114f, y, 3.2f, ink.copy(alpha = 0.55f))

    // "Berikutnya"
    pill(12f, 205f, 30f, 3.2f, ink.copy(alpha = 0.8f))
    pill(90f, 205f, 26f, 2.6f, accent)
    drawRoundRect(
        if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.7f),
        Offset(10f, 211f), Size(108f, 18f), CornerRadius(8f)
    )
    drawRoundRect(ink.copy(alpha = 0.18f), Offset(14f, 214f), Size(12f, 12f), CornerRadius(3f))
    pill(31f, 217f, 20f, 2.2f, ink.copy(alpha = 0.4f))
    pill(31f, 223f, 34f, 3.2f, ink.copy(alpha = 0.85f))
    dot(108f, 220f, 4.6f, fill)
    playTriangle(108f, 220f, 2.6f, Color(0xFF151517))
}