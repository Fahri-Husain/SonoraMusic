package com.fahrii.musicapp.data

/**
 * Sumber nama artis lengkap sebuah lagu. Data awal biasanya hanya memuat artis pertama, jadi nama
 * kolaborasi baru lengkap setelah dicari. Cara mencarinya bergantung platform (saat ini lewat
 * NewPipeExtractor di JVM), jadi layar hanya bicara ke antarmuka ini.
 */
interface ArtistNameSource {
    /** Nama lengkap yang sudah pernah didapat, atau null kalau belum. */
    fun cached(song: Song): String?

    /** Nama untuk ditampilkan; kalau tidak bisa dilengkapi, yang dikembalikan tetap [Song.artist]. */
    suspend fun resolve(song: Song): String
}

/**
 * Tempat platform memasang [ArtistNameSource]. Diisi sekali saat aplikasi dibuka, sebelum layar
 * pertama tampil. Sebelum itu (atau di platform yang belum memasang apa pun), nama artis dipakai
 * apa adanya.
 */
object ArtistNameProvider {
    var source: ArtistNameSource = AsIs

    private object AsIs : ArtistNameSource {
        override fun cached(song: Song): String? = null
        override suspend fun resolve(song: Song): String = song.artist
    }
}
