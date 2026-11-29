package com.fahrii.musicapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * RGB (0..255) ke HSV tanpa API Android: hue 0..360, saturasi dan nilai 0..1. Hasilnya ditulis ke
 * [out] (panjang 3), supaya pemanggil yang memproses ribuan piksel tidak membuat array tiap kali.
 */
internal fun rgbToHsv(r: Int, g: Int, b: Int, out: FloatArray) {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val max = maxOf(rf, gf, bf)
    val min = minOf(rf, gf, bf)
    val delta = max - min
    var hue = when {
        delta == 0f -> 0f
        max == rf -> ((gf - bf) / delta) % 6f
        max == gf -> (bf - rf) / delta + 2f
        else -> (rf - gf) / delta + 4f
    } * 60f
    if (hue < 0f) hue += 360f
    out[0] = hue
    out[1] = if (max == 0f) 0f else delta / max
    out[2] = max
}

/** HSV warna ini: [0] hue 0..360, [1] saturasi 0..1, [2] nilai (kecerahan) 0..1. */
internal fun Color.toHsv(): FloatArray {
    val argb = toArgb()
    return FloatArray(3).also {
        rgbToHsv((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF, it)
    }
}

internal fun hsvToColor(hsv: FloatArray): Color = Color.hsv(hsv[0], hsv[1], hsv[2])

/** True kalau warna ini nyaris abu-abu (tidak punya rona berarti), jadi tidak layak dijadikan tema. */
fun Color.isGrayish(): Boolean = toHsv()[1] < 0.1f