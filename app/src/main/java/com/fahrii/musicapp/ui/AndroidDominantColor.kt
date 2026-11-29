package com.fahrii.musicapp.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult

/**
 * Warna dominan dari [models] (url/file cover; kalau lebih dari satu, digabung). Null kalau daftarnya
 * kosong atau gambarnya gagal dimuat. Dipakai juga oleh widget.
 */
internal suspend fun dominantColorOf(context: Context, models: List<Any?>): Color? {
    val accumulator = DominantColorAccumulator()
    for (model in models.filterNotNull().take(4)) {
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(model)
                .size(64)
                .allowHardware(false)
                .build()
        )
        val bitmap = (result as? SuccessResult)?.drawable?.toBitmap() ?: continue
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        accumulator.addPixels(pixels)
    }
    return accumulator.result()
}

/** Penyedia warna dominan untuk Android, dipasang di [LocalDominantColorResolver] oleh MainActivity. */
class AndroidDominantColorResolver(private val context: Context) : DominantColorResolver {
    override suspend fun resolve(models: List<Any?>): Color? = dominantColorOf(context, models)
}