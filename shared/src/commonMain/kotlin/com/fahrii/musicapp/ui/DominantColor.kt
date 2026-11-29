package com.fahrii.musicapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HUE_BINS = 24

/** Pengambil warna dominan dari gambar. Tiap platform punya implementasinya sendiri (cara decode gambar beda). */
fun interface DominantColorResolver {
    /** Warna dominan dari [models] (URL/file cover; kalau lebih dari satu, digabung), atau null kalau gagal. */
    suspend fun resolve(models: List<Any?>): Color?
}

/** Tanpa penyedia, hasilnya selalu null, jadi tampilan memakai warna bawaan. */
val LocalDominantColorResolver = staticCompositionLocalOf { DominantColorResolver { null } }

/**
 * Warna dominan dari [models]. Null selama belum selesai dihitung, kalau daftarnya kosong, atau
 * kalau gambarnya gagal dimuat.
 */
@Composable
fun rememberDominantColor(models: List<Any?>): Color? {
    val resolver = LocalDominantColorResolver.current
    var color by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(models, resolver) {
        color = withContext(Dispatchers.Default) {
            try {
                resolver.resolve(models)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    return color
}

/**
 * Pilih warna yang paling "terasa" di gambar: piksel yang berwarna dan terang dikelompokkan per
 * rona (hue), kelompok dengan bobot terbesar menang. Gambar yang nyaris hitam-putih tidak punya
 * kelompok berarti, jadi dipakai rata-rata seluruh piksel. Piksel diberikan platform lewat
 * [addPixels] (boleh dipanggil beberapa kali untuk beberapa gambar), hasilnya diambil lewat [result].
 */
class DominantColorAccumulator {
    private val weight = FloatArray(HUE_BINS)
    private val sumR = FloatArray(HUE_BINS)
    private val sumG = FloatArray(HUE_BINS)
    private val sumB = FloatArray(HUE_BINS)
    private var allR = 0L
    private var allG = 0L
    private var allB = 0L
    private var pixelCount = 0L
    private val hsv = FloatArray(3)

    /** Tambahkan piksel satu gambar dalam format ARGB. */
    fun addPixels(pixels: IntArray) {
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            allR += r
            allG += g
            allB += b
            pixelCount++

            rgbToHsv(r, g, b, hsv)
            if (hsv[1] < 0.2f || hsv[2] < 0.15f) continue // abu-abu atau gelap: tidak menentukan warna
            val wgt = hsv[1] * hsv[2]
            val bin = ((hsv[0] / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
            weight[bin] += wgt
            sumR[bin] += r * wgt
            sumG[bin] += g * wgt
            sumB[bin] += b * wgt
        }
    }

    fun result(): Color? {
        if (pixelCount == 0L) return null

        // Skor satu rona = bin itu + dua tetangganya, supaya satu warna tidak terpecah di perbatasan bin
        var bestBin = -1
        var bestScore = 0f
        for (i in 0 until HUE_BINS) {
            val score = weight[(i + HUE_BINS - 1) % HUE_BINS] + weight[i] + weight[(i + 1) % HUE_BINS]
            if (score > bestScore) {
                bestScore = score
                bestBin = i
            }
        }

        // Terlalu sedikit piksel berwarna: anggap gambar abu-abu
        if (bestBin < 0 || bestScore < pixelCount * 0.02f) {
            return Color(
                red = allR.toFloat() / pixelCount / 255f,
                green = allG.toFloat() / pixelCount / 255f,
                blue = allB.toFloat() / pixelCount / 255f
            )
        }

        var r = 0f
        var g = 0f
        var b = 0f
        var w = 0f
        for (d in -1..1) {
            val i = (bestBin + d + HUE_BINS) % HUE_BINS
            r += sumR[i]
            g += sumG[i]
            b += sumB[i]
            w += weight[i]
        }
        return Color(red = r / w / 255f, green = g / w / 255f, blue = b / w / 255f)
    }
}

/**
 * Versi gelap warna ini untuk latar halaman: rona dipertahankan, saturasi dibatasi supaya tidak
 * menyala, dan kecerahan dipatok ke [value] (0..1). Warna nyaris abu-abu dibuat lebih gelap lagi.
 */
fun Color.asBackdrop(value: Float, maxSaturation: Float = 0.55f): Color {
    val hsv = toHsv()
    val grayish = hsv[1] < 0.1f
    hsv[1] = hsv[1].coerceAtMost(maxSaturation)
    hsv[2] = if (grayish) value * 0.6f else value
    return hsvToColor(hsv)
}