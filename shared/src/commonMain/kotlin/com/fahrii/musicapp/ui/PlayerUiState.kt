package com.fahrii.musicapp.ui

import com.fahrii.musicapp.data.Song
import com.fahrii.musicapp.player.RepeatMode

data class PlayerUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val hasNext: Boolean = false,
    /** Lagu yang akan diputar kalau next/previous ditekan; null kalau tidak ada. Dipakai untuk pratinjau saat cover digeser. */
    val nextSong: Song? = null,
    val previousSong: Song? = null,
    /** Seluruh antrean sesuai urutan di pemutar, dan posisi lagu yang sedang diputar di dalamnya. */
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    /** Sampai 4 lagu berikutnya sesuai urutan putar sebenarnya (mengikuti shuffle dan ulang); untuk tumpukan cakram. */
    val upcoming: List<Song> = emptyList(),
    /** Lagu rekomendasi untuk menyambung antrean sedang diambil; dipakai untuk menampilkan "memuat" alih-alih "tidak ada lagu". */
    val isLoadingRelated: Boolean = false,
    val error: String? = null,
    /** Dari mana lagu diputar, mis. Playlist "my gweh". */
    val sourceLabel: String? = null
)

data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)