package com.fahrii.musicapp

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory

/**
 * Application kustom, tugasnya satu: mengatur ImageLoader Coil bawaan untuk seluruh aplikasi.
 *
 * Crossfade dinyalakan supaya cover memudar halus saat selesai dimuat, bukan muncul mendadak.
 * Coil melewati crossfade kalau gambar sudah ada di memory cache, jadi cover yang sudah pernah
 * tampil tidak memudar ulang saat di-scroll atau saat kembali ke layar sebelumnya.
 */
class SonoraApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .crossfade(250)
            .build()
}
