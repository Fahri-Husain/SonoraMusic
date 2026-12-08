package com.fahrii.musicapp.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fahrii.musicapp.data.ArtistAlbum
import com.fahrii.musicapp.data.ArtistResult
import com.fahrii.musicapp.data.MusicRepository
import com.fahrii.musicapp.data.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.fahrii.musicapp.data.SearchHistoryRepository
import com.fahrii.musicapp.data.getInstance

data class SearchUiState(
    val query: String = "",
    val results: List<Song> = emptyList(),
    /** Artis yang cocok; ditampilkan di atas daftar lagu pada hasil pencarian (bukan di saran). */
    val artists: List<ArtistResult> = emptyList(),
    /** Album yang cocok; ditampilkan di bawah daftar lagu pada hasil pencarian (bukan di saran). */
    val albums: List<ArtistAlbum> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
    /** Lagu yang cocok dengan ketikan saat ini (dimuat otomatis, ditampilkan sebagai saran). */
    val suggestions: List<Song> = emptyList(),
    val suggestionsLoading: Boolean = false,
    /** Saran kata kunci (teks saja) untuk ketikan saat ini; ketuk = cari, panah = isi kotak. */
    val textSuggestions: List<String> = emptyList()
)

class SearchViewModel(app: Application) : AndroidViewModel(app) {

    private val historyRepo = SearchHistoryRepository.getInstance(app)

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    /** Riwayat pencarian, yang terbaru di paling atas. */
    val history: StateFlow<List<String>> = historyRepo.items

    private var searchJob: Job? = null
    private var suggestJob: Job? = null
    private var prefetchJob: Job? = null

    /**
     * Ambil rekomendasi untuk lagu-lagu teratas di [songs] selagi pengguna melihat daftarnya, supaya
     * begitu salah satunya ditekan, lagu lanjutan di antrean langsung ada.
     */
    private fun prefetchRelated(songs: List<Song>) {
        prefetchJob?.cancel()
        if (songs.isEmpty()) return
        prefetchJob = viewModelScope.launch { MusicRepository.prefetchRelated(songs) }
    }

    /** Kata kunci yang hasilnya sedang ada di [SearchUiState.suggestions] dan [suggestionArtists]. */
    private var suggestionsFor: String? = null

    /**
     * Artis untuk [suggestionsFor], dimuat bersama saran tapi tidak ditampilkan di saran;
     * dipakai langsung saat pengguna menekan cari, supaya hasilnya muncul tanpa menunggu lagi.
     */
    private var suggestionArtists: List<ArtistResult> = emptyList()

    /** Album untuk [suggestionsFor]; dimuat bersama saran dan dipakai langsung saat menekan cari. */
    private var suggestionAlbums: List<ArtistAlbum> = emptyList()

    private var textSuggestJob: Job? = null

    /** Kata kunci yang hasilnya sedang ada di [SearchUiState.textSuggestions]. */
    private var textSuggestionsFor: String? = null

    fun onQueryChange(newQuery: String) {
        _state.update { it.copy(query = newQuery) }
        scheduleSuggestions(newQuery.trim())
        scheduleTextSuggestions(newQuery.trim())
    }

    /**
     * Saran teks dimuat terpisah dari saran lagu: permintaannya ringan, jadi barisnya muncul
     * duluan tanpa menunggu lagu/artis/album selesai dimuat.
     */
    private fun scheduleTextSuggestions(query: String) {
        textSuggestJob?.cancel()

        if (query.isEmpty()) {
            textSuggestionsFor = null
            _state.update { it.copy(textSuggestions = emptyList()) }
            return
        }
        if (query == textSuggestionsFor) return

        textSuggestJob = viewModelScope.launch {
            delay(TEXT_SUGGEST_DEBOUNCE_MS)
            try {
                val list = MusicRepository.searchSuggestions(query)
                textSuggestionsFor = query
                _state.update { it.copy(textSuggestions = list) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Saran teks hanya pelengkap: gagal dimuat tidak perlu menampilkan error
            }
        }
    }

    /** Ketuk teks saran: isi kotak dengan teks itu lalu langsung cari (tampil sebagai daftar hasil). */
    fun searchFromSuggestion(text: String) {
        onQueryChange(text)
        search(saveToHistory = true)
    }

    /** Ketuk panah ↗ di saran: hanya mengisi kotak pencarian, belum mencari. */
    fun fillQuery(text: String) = onQueryChange(text)

    private class Found(
        val songs: List<Song>,
        val artists: List<ArtistResult>,
        val albums: List<ArtistAlbum>
    )

    /**
     * Lagu, artis, dan album untuk [query], dimuat bersamaan. Gagal memuat artis atau album
     * tidak membatalkan lagu.
     */
    private suspend fun fetchAll(query: String): Found = coroutineScope {
        val songs = async { MusicRepository.search(query) }
        val artists = async {
            try {
                MusicRepository.searchArtists(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
        val albums = async {
            try {
                MusicRepository.searchAlbums(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
        Found(songs.await(), artists.await(), albums.await())
    }

    /** Muat saran setelah pengguna berhenti mengetik sebentar, supaya tidak mencari tiap huruf. */
    private fun scheduleSuggestions(query: String) {
        suggestJob?.cancel()

        if (query.isEmpty()) {
            suggestionsFor = null
            suggestionArtists = emptyList()
            suggestionAlbums = emptyList()
            _state.update { it.copy(suggestions = emptyList(), suggestionsLoading = false) }
            return
        }
        if (query == suggestionsFor) {
            _state.update { it.copy(suggestionsLoading = false) }
            return
        }

        suggestJob = viewModelScope.launch {
            delay(SUGGEST_DEBOUNCE_MS)
            _state.update { it.copy(suggestionsLoading = true) }
            try {
                val found = fetchAll(query)
                suggestionsFor = query
                suggestionArtists = found.artists
                suggestionAlbums = found.albums
                _state.update { it.copy(suggestions = found.songs, suggestionsLoading = false) }
                prefetchRelated(found.songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(suggestionsLoading = false) }
            }
        }
    }

    /**
     * Cari lagu dan artis untuk kata kunci saat ini. [saveToHistory] = true untuk pencarian yang
     * diketik pengguna sendiri (bukan dari klik genre/artis di Beranda).
     */
    fun search(saveToHistory: Boolean = false) {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return

        if (saveToHistory) historyRepo.add(query)

        suggestJob?.cancel()
        searchJob?.cancel()

        // Hasil untuk kata kunci yang sama sudah dimuat sebagai saran: langsung dipakai
        if (suggestionsFor == query && _state.value.suggestions.isNotEmpty()) {
            _state.update {
                it.copy(
                    results = it.suggestions,
                    artists = suggestionArtists,
                    albums = suggestionAlbums,
                    isLoading = false,
                    error = null,
                    hasSearched = true,
                    suggestionsLoading = false
                )
            }
            prefetchRelated(_state.value.results)
            return
        }

        searchJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, suggestionsLoading = false) }
            try {
                val found = fetchAll(query)
                suggestionsFor = query
                suggestionArtists = found.artists
                suggestionAlbums = found.albums
                _state.update {
                    it.copy(
                        results = found.songs,
                        artists = found.artists,
                        albums = found.albums,
                        isLoading = false,
                        hasSearched = true,
                        suggestions = found.songs
                    )
                }
                prefetchRelated(found.songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        error = e.message ?: "Gagal mencari lagu"
                    )
                }
            }
        }
    }

    /** Kosongkan kotak pencarian beserta hasil dan sarannya: kembali ke tampilan awal halaman Cari. */
    fun clearSearch() {
        searchJob?.cancel()
        suggestJob?.cancel()
        prefetchJob?.cancel()
        suggestionsFor = null
        suggestionArtists = emptyList()
        suggestionAlbums = emptyList()
        textSuggestJob?.cancel()
        textSuggestionsFor = null
        _state.value = SearchUiState()
    }

    fun addToHistory(text: String) = historyRepo.add(text)

    fun removeFromHistory(text: String) = historyRepo.remove(text)

    fun clearHistory() = historyRepo.clear()

    private companion object {
        const val SUGGEST_DEBOUNCE_MS = 350L
        const val TEXT_SUGGEST_DEBOUNCE_MS = 150L
    }
}