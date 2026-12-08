package com.fahrii.musicapp.ui

import com.fahrii.musicapp.data.Song

/**
 * Kunci item daftar lagu yang tetap sama walau ada lagu lain yang dihapus atau urutannya bergeser,
 * supaya `Modifier.animateItem()` bisa menganimasikan perpindahannya. Lagu yang sama (url sama)
 * boleh muncul dua kali di satu daftar, jadi kuncinya diberi nomor kemunculan: "url#1", "url#2".
 */
internal fun stableSongKeys(songs: List<Song>): List<String> {
    val seen = HashMap<String, Int>()
    return songs.map { song ->
        val n = (seen[song.url] ?: 0) + 1
        seen[song.url] = n
        "${song.url}#$n"
    }
}
