package com.fahrii.musicapp.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap
import org.schabi.newpipe.extractor.MediaFormat
import com.fahrii.musicapp.data.MusicRepository
import com.fahrii.musicapp.data.PlayerUiStyle
import com.fahrii.musicapp.data.SettingsRepository

data class ArtistProfile(
    val name: String,
    val imageUrl: String?,
    val bio: String?,
    /** -1 kalau tidak diketahui. */
    val subscribers: Long
)

/** Lagu yang benar-benar diputar untuk entri "sonora://search", beserta daftar artisnya satu per satu. */
data class ResolvedSong(val song: Song, val artists: List<String>)

/** Artis di hasil pencarian: nama + foto profil. */
data class ArtistResult(
    val name: String,
    val imageUrl: String?
)


/** Album lengkap: sampul dan semua lagunya sesuai urutan tracklist. */
data class AlbumTracks(
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val songs: List<Song>
)

object MusicRepository {

    private val albumCache = ConcurrentHashMap<String, AlbumTracks>()
    private val yearScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val URL_TTL_MS = 20 * 60 * 1000L

    /** Bitrate (kbps) yang dituju untuk kualitas "Sedang". */
    private const val NORMAL_TARGET_KBPS = 128

    private data class CachedUrl(val url: String, val expiresAtMs: Long)

    private val urlCache = ConcurrentHashMap<String, CachedUrl>()

    /** URL stream yang pernah menghasilkan error HTTP (mis. 403/410); tidak dipilih lagi kalau ada alternatif. */
    private val failedStreamUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(DownloaderImpl.getInstance())
                    initialized = true
                }
            }
        }
    }

    private fun hdThumbnail(url: String?): String? {
        if (url == null) return null
        return when {
            "googleusercontent.com" in url || "ggpht.com" in url ->
                url.replace(Regex("=(w\\d+-h\\d+|s\\d+).*$"), "=w800-h800-l90-rj")
            else -> url
        }
    }

    suspend fun search(query: String): List<Song> = withContext(Dispatchers.IO) {
        ensureInit()

        val extractor = ServiceList.YouTube.getSearchExtractor(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            ""
        )
        extractor.fetchPage()

        extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .map { item ->
                Song(
                    url = item.url,
                    title = item.name,
                    artist = item.uploaderName ?: "Unknown artist",
                    thumbnailUrl = hdThumbnail(item.thumbnails.lastOrNull()?.url),
                    durationSeconds = item.duration
                )
            }
    }

    /**
     * Saran kata kunci untuk [query] (autocomplete YouTube), mis. "ico" -> "iconic heart",
     * "icona pop". Hanya teks; dipakai untuk baris saran ketik di halaman Cari.
     */
    suspend fun searchSuggestions(query: String, limit: Int = 8): List<String> =
        withContext(Dispatchers.IO) {
            ensureInit()

            ServiceList.YouTube.suggestionExtractor.suggestionList(query)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .take(limit)
        }

    /** Artis yang cocok dengan [query] (pencarian artis YouTube Music), beserta foto profilnya. */
    suspend fun searchArtists(query: String, limit: Int = 3): List<ArtistResult> =
        withContext(Dispatchers.IO) {
            ensureInit()

            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS),
                ""
            )
            extractor.fetchPage()

            extractor.initialPage.items
                .filterIsInstance<ChannelInfoItem>()
                .map { item ->
                    ArtistResult(
                        name = item.name,
                        imageUrl = hdThumbnail(item.thumbnails.lastOrNull()?.url)
                    )
                }
                .distinctBy { it.name.lowercase() }
                .take(limit)
        }

    /**
     * Album yang cocok dengan [query] (pencarian album YouTube Music), untuk bagian "Album" di
     * hasil pencarian. Hanya rilisan asli (album/single/EP); kalau tidak ada yang cocok dengan
     * penanda album, pakai semua hasil supaya bagian ini tidak kosong.
     */
    suspend fun searchAlbums(query: String, limit: Int = 5): List<ArtistAlbum> =
        withContext(Dispatchers.IO) {
            ensureInit()

            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS),
                ""
            )
            extractor.fetchPage()

            val allItems = extractor.initialPage.items.filterIsInstance<PlaylistInfoItem>()
            val items = allItems.filter { isAlbumPlaylistUrl(it.url) }.ifEmpty { allItems }

            items
                .map { item ->
                    ArtistAlbum(
                        title = item.name,
                        artist = item.uploaderName?.takeIf { it.isNotBlank() } ?: "",
                        coverUrl = hdThumbnail(item.thumbnails.lastOrNull()?.url),
                        url = item.url
                    )
                }
                .distinctBy { it.url }
                .take(limit)
        }

    /**
     * Cari foto profil artis di YouTube Music (fallback: pencarian channel biasa).
     * Mengembalikan null kalau tidak ketemu.
     */
    suspend fun findArtistImage(name: String): String? = withContext(Dispatchers.IO) {
        ensureInit()

        fun pick(filter: String): String? {
            val extractor = ServiceList.YouTube.getSearchExtractor(name, listOf(filter), "")
            extractor.fetchPage()
            val channels = extractor.initialPage.items.filterIsInstance<ChannelInfoItem>()
            val best = channels.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: channels.firstOrNull()
            return hdThumbnail(best?.thumbnails?.lastOrNull()?.url)
        }

        runCatching { pick(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS) }.getOrNull()
            ?: runCatching { pick(YoutubeSearchQueryHandlerFactory.CHANNELS) }.getOrNull()
    }

    /**
     * Profil artis untuk halaman artis: foto, bio (dari halaman channel, fallback ke cuplikan
     * hasil pencarian), dan jumlah subscriber. Null kalau artisnya tidak ketemu.
     */
    suspend fun findArtistProfile(name: String): ArtistProfile? = withContext(Dispatchers.IO) {
        ensureInit()

        fun pick(filter: String): ChannelInfoItem? {
            val extractor = ServiceList.YouTube.getSearchExtractor(name, listOf(filter), "")
            extractor.fetchPage()
            val channels = extractor.initialPage.items.filterIsInstance<ChannelInfoItem>()
            return channels.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: channels.firstOrNull()
        }

        val best = runCatching { pick(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS) }.getOrNull()
            ?: runCatching { pick(YoutubeSearchQueryHandlerFactory.CHANNELS) }.getOrNull()

        if (best == null) {
            null
        } else {
            val bio = runCatching { ChannelInfo.getInfo(ServiceList.YouTube, best.url).description }
                .getOrNull()
                ?.trim()?.takeIf { it.isNotEmpty() }
                ?: best.description?.trim()?.takeIf { it.isNotEmpty() }

            ArtistProfile(
                name = best.name,
                imageUrl = hdThumbnail(best.thumbnails.lastOrNull()?.url),
                bio = bio,
                subscribers = best.subscriberCount
            )
        }
    }

    /** Lagu-lagu populer sebuah artis (hasil teratas pencarian lagu YouTube Music). */
    suspend fun searchArtistSongs(name: String, limit: Int = 10): List<Song> {
        val all = search(name)
        val own = all.filter { it.artist.contains(name, ignoreCase = true) }
        return own.ifEmpty { all }.take(limit)
    }

    /**
     * Album-album sebuah artis. Daftarnya diambil dari diskografi artis di Deezer (berdasarkan ID artis,
     * jadi lengkap dan tidak tercampur rilisan artis lain), lengkap dengan tahun dan jenis rilisan.
     * Pencarian album YouTube Music tetap dijalankan bersamaan hanya untuk mencarikan URL playlist
     * tiap album supaya bisa dibuka langsung; album tanpa pasangan dibuka lewat judul + artis.
     * Kalau Deezer tidak punya artisnya atau gagal, dipakai hasil pencarian YouTube Music saja.
     */
    suspend fun searchArtistAlbums(name: String, limit: Int = 100, maxPages: Int = 5): List<ArtistAlbum> =
        withContext(Dispatchers.IO) {
            ensureInit()

            // Dijalankan di scope terpisah karena withContext menunggu semua anaknya, sehingga timeout
            // di bawah tidak akan berlaku kalau Deezer lambat.
            val discographyDeferred = yearScope.async {
                try {
                    ChartRepository.artistDiscography(name)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }

            val youtube = try {
                searchArtistAlbumsYoutube(name, maxPages)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }

            val discography = withTimeoutOrNull(6_000) { discographyDeferred.await() }
                ?: emptyList<ArtistAlbum>().also { discographyDeferred.cancel() }
            if (discography.isEmpty()) return@withContext youtube.take(limit)

            val urls = youtube
                .groupBy { ChartRepository.albumTitleKey(it.title) }
                .mapValues { (_, list) -> list.first().url }
            discography
                .map { it.copy(url = urls[ChartRepository.albumTitleKey(it.title)].orEmpty()) }
                .take(limit)
        }

    /**
     * Album-album sebuah artis dari pencarian album YouTube Music, disaring menurut nama artis.
     * Semua halaman hasil pencarian diambil (sampai [maxPages] halaman). Ini pencarian, bukan daftar
     * diskografi, jadi bisa tidak lengkap; dipakai untuk URL playlist dan sebagai cadangan.
     */
    private suspend fun searchArtistAlbumsYoutube(name: String, maxPages: Int): List<ArtistAlbum> {
        val extractor = ServiceList.YouTube.getSearchExtractor(
            name,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS),
            ""
        )
        extractor.fetchPage()

        val allItems = extractor.initialPage.items.filterIsInstance<PlaylistInfoItem>().toMutableList()
        var page = extractor.initialPage.nextPage
        var guard = 1
        while (page != null && guard++ < maxPages) {
            // Halaman lanjutan yang gagal tidak boleh membuang halaman yang sudah didapat
            val more = try {
                extractor.getPage(page)
            } catch (e: Exception) {
                break
            }
            allItems += more.items.filterIsInstance<PlaylistInfoItem>()
            page = more.nextPage
        }

        // Album/single/EP rilisan asli punya ID playlist berawalan "OLAK5uy_"; kumpulan lagu
        // biasa (playlist buatan pengguna, mix, dsb.) tidak. Kalau tidak ada satu pun yang
        // cocok (format ID berubah), pakai semua hasil supaya bagian album tidak kosong.
        val items = allItems.filter { isAlbumPlaylistUrl(it.url) }.ifEmpty { allItems }
        // Kalau nama artis di hasil tersedia, pakai untuk menyaring album artis lain.
        // Harus cocok persis dengan salah satu nama artis album (bukan sekadar mengandung nama),
        // kalau tidak "Oasis" ikut menarik album milik artis lain seperti "Next Oasis".
        val hasArtist = items.any { !it.uploaderName.isNullOrBlank() }
        val own = if (hasArtist) {
            items.filter { isSameArtist(it.uploaderName, name) }
                // Format nama artis di hasil bisa berubah; kalau tidak ada yang cocok persis,
                // baru pakai pencocokan longgar supaya bagian album tidak kosong.
                .ifEmpty {
                    items.filter { it.uploaderName?.contains(name, ignoreCase = true) == true }
                }
        } else {
            items
        }

        return own
            .map { item ->
                ArtistAlbum(
                    title = item.name,
                    artist = item.uploaderName?.takeIf { it.isNotBlank() } ?: name,
                    coverUrl = hdThumbnail(item.thumbnails.lastOrNull()?.url),
                    url = item.url
                )
            }
            .distinctBy { it.url }
    }

    private fun isAlbumPlaylistUrl(url: String): Boolean = "list=OLAK5uy_" in url

    private val artistSeparator = Regex(
        """\s*[•·,;&/]\s*|\s+(?:feat\.?|ft\.?|featuring|and|x)\s+""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeArtist(s: String): String =
        s.lowercase()
            .removeSuffix(" - topic")
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()

    /**
     * Apakah [uploader] (nama artis di hasil pencarian album, bisa berisi beberapa artis atau
     * format "Album • Artis • Tahun") memuat artis [name] secara utuh. Tidak cukup sekadar
     * mengandung nama: "Next Oasis" bukan "Oasis".
     */
    private fun isSameArtist(uploader: String?, name: String): Boolean {
        if (uploader.isNullOrBlank()) return false
        val target = normalizeArtist(name)
        if (target.isEmpty()) return false
        if (normalizeArtist(uploader) == target) return true
        // Nama artis yang sendirinya berisi "&" (mis. "Simon & Garfunkel") dicek per bagian bullet dulu
        val bulletParts = uploader.split('•', '·')
        if (bulletParts.any { normalizeArtist(it) == target }) return true
        return uploader.split(artistSeparator).any { normalizeArtist(it) == target }
    }

    /**
     * Playlist YouTube / YouTube Music dari ID-nya ("list=..." di link) untuk fitur impor playlist.
     * Maksimal [maxSongs] lagu; melempar exception kalau playlist tidak ada atau bersifat pribadi.
     */
    suspend fun loadYouTubePlaylist(listId: String, maxSongs: Int): ImportedPlaylist =
        withContext(Dispatchers.IO) {
            ensureInit()
            val url = "https://www.youtube.com/playlist?list=$listId"
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)

            val streams = info.relatedItems.filterIsInstance<StreamInfoItem>().toMutableList()
            var page = info.nextPage
            while (page != null && streams.size < maxSongs) {
                val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, url, page)
                streams += more.items.filterIsInstance<StreamInfoItem>()
                page = more.nextPage
            }

            val capped = streams.size > maxSongs || (page != null && streams.size >= maxSongs)
            ImportedPlaylist(
                name = info.name?.takeIf { it.isNotBlank() } ?: "Playlist YouTube",
                songs = streams.take(maxSongs)
                    .map { item ->
                        Song(
                            url = item.url,
                            title = item.name,
                            // Kanal YouTube Music resmi bernama "Artis - Topic"
                            artist = (item.uploaderName ?: "").removeSuffix(" - Topic").ifBlank { "Unknown artist" },
                            thumbnailUrl = hdThumbnail(item.thumbnails.lastOrNull()?.url),
                            durationSeconds = item.duration
                        )
                    }
                    .distinctBy { it.url },
                note = if (capped) "Hanya $maxSongs lagu pertama yang diimpor." else null
            )
        }

    /** Ambil semua lagu dari playlist album [playlistUrl] (maksimal beberapa halaman). Null kalau kosong. */
    private fun loadAlbumPlaylist(
        playlistUrl: String,
        title: String,
        artist: String,
        coverUrl: String?
    ): AlbumTracks? {
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
        val streams = info.relatedItems.filterIsInstance<StreamInfoItem>().toMutableList()
        var page = info.nextPage
        var guard = 0
        while (page != null && guard++ < 3) {
            val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, playlistUrl, page)
            streams += more.items.filterIsInstance<StreamInfoItem>()
            page = more.nextPage
        }
        if (streams.isEmpty()) return null

        val cover = coverUrl ?: hdThumbnail(streams.first().thumbnails.lastOrNull()?.url)
        return AlbumTracks(
            title = title,
            artist = artist,
            coverUrl = cover,
            songs = streams.map { item ->
                Song(
                    url = item.url,
                    title = item.name,
                    artist = item.uploaderName?.takeIf { it.isNotBlank() } ?: artist,
                    thumbnailUrl = cover ?: hdThumbnail(item.thumbnails.lastOrNull()?.url),
                    durationSeconds = item.duration
                )
            }
        )
    }

    /**
     * Tracklist album langsung dari URL playlist albumnya (dipakai halaman artis, yang sudah
     * punya URL-nya, jadi tidak perlu mencari album lagi). Di-cache selama aplikasi hidup.
     */
    suspend fun findAlbumTracksByUrl(
        url: String,
        title: String,
        artist: String,
        coverUrl: String?
    ): AlbumTracks? = withContext(Dispatchers.IO) {
        ensureInit()
        val cacheKey = "url|$url"
        albumCache[cacheKey]?.let { return@withContext it }

        val result = loadAlbumPlaylist(url, title, artist, coverUrl) ?: return@withContext null
        albumCache[cacheKey] = result
        result
    }

    /**
     * Tracklist lengkap sebuah album: cari album di YouTube Music dari [title] + [artist],
     * lalu ambil semua lagunya. Null kalau albumnya tidak ketemu. Hasilnya di-cache selama
     * aplikasi hidup.
     */
    suspend fun findAlbumTracks(title: String, artist: String): AlbumTracks? =
        withContext(Dispatchers.IO) {
            ensureInit()

            val cacheKey = title.trim().lowercase() + "|" + artist.trim().lowercase()
            albumCache[cacheKey]?.let { return@withContext it }

            val extractor = ServiceList.YouTube.getSearchExtractor(
                "$title $artist",
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS),
                ""
            )
            extractor.fetchPage()
            val items = extractor.initialPage.items.filterIsInstance<PlaylistInfoItem>()

            fun sameTitle(it: PlaylistInfoItem) = it.name.trim().equals(title.trim(), ignoreCase = true)
            fun sameArtist(it: PlaylistInfoItem) =
                it.uploaderName?.contains(artist, ignoreCase = true) == true

            // Judul dari Deezer kadang beda tanda baca/huruf besar dari YouTube Music
            fun norm(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()
            fun fuzzyTitle(it: PlaylistInfoItem): Boolean {
                val a = norm(it.name)
                val b = norm(title)
                return a.isNotEmpty() && b.isNotEmpty() && (a == b || a.contains(b) || b.contains(a))
            }

            val best = items.firstOrNull { sameTitle(it) && sameArtist(it) }
                ?: items.firstOrNull { sameTitle(it) }
                ?: items.firstOrNull { fuzzyTitle(it) && sameArtist(it) }
                ?: return@withContext null

            val result = loadAlbumPlaylist(
                playlistUrl = best.url,
                title = best.name,
                artist = best.uploaderName?.takeIf { it.isNotBlank() } ?: artist,
                coverUrl = hdThumbnail(best.thumbnails.lastOrNull()?.url)
            ) ?: return@withContext null
            albumCache[cacheKey] = result
            result
        }

    /**
     * Cari nama album sebuah lagu dari deskripsi videonya. Lagu resmi di YouTube Music punya
     * deskripsi otomatis berformat:
     *
     *     Provided to YouTube by <label>
     *
     *     <Judul> · <Artis>
     *
     *     <Album>
     *
     *     ℗ <tahun> ...
     *
     * Mengembalikan null kalau formatnya tidak cocok (mis. video yang diunggah sendiri).
     */
    suspend fun findAlbumName(videoUrl: String): String? = withContext(Dispatchers.IO) {
        ensureInit()
        val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
        parseAlbumFromDescription(info.description?.content)
    }

    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val blockEndRegex = Regex("</(p|div)\\s*>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val numericEntityRegex = Regex("&#(x?[0-9a-fA-F]+);")

    /**
     * NewPipe memberi deskripsi YouTube dalam bentuk HTML: baris baru jadi `<br>`, link jadi `<a>`,
     * dan karakter khusus jadi entity. Diubah dulu ke teks biasa supaya bisa dipecah per baris.
     */
    internal fun htmlToPlainText(html: String): String {
        val withoutTags = html
            .replace(brRegex, "\n")
            .replace(blockEndRegex, "\n")
            .replace(tagRegex, "")
        val decoded = numericEntityRegex.replace(withoutTags) { m ->
            val v = m.groupValues[1]
            val cp = if (v.startsWith("x", ignoreCase = true)) v.drop(1).toIntOrNull(16) else v.toIntOrNull()
            if (cp != null && cp in 1..0x10FFFF) String(Character.toChars(cp)) else m.value
        }
        return decoded
            .replace("&nbsp;", " ")
            .replace("&middot;", "·")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace('\u00a0', ' ')
    }

    /**
     * Semua artis sebuah lagu dari baris "Judul · Artis 1 · Artis 2" di deskripsi otomatis YouTube
     * Music. NewPipe hanya memberi artis pertama di hasil pencarian, jadi kolaborasi (mis. "Olivia
     * Rodrigo" + "Chappell Roan") baru lengkap di sini. Null kalau formatnya tidak cocok.
     */
    /** Semua artis video YouTube [videoUrl] dari deskripsinya. Null kalau formatnya tidak cocok. */
    suspend fun fetchArtistsByUrl(videoUrl: String): List<String>? = withContext(Dispatchers.IO) {
        ensureInit()
        parseArtistsFromDescription(StreamInfo.getInfo(ServiceList.YouTube, videoUrl).description?.content)
    }

    internal fun parseArtistsFromDescription(description: String?): List<String>? {
        if (description.isNullOrBlank()) return null
        val lines = htmlToPlainText(description).lines().map { it.trim() }
        val provided = lines.indexOfFirst { it.startsWith("Provided to YouTube by", ignoreCase = true) }
        if (provided < 0) return null
        val titleLine = (provided + 1 until lines.size).firstOrNull { " · " in lines[it] } ?: return null
        val artists = lines[titleLine].split(" · ").drop(1).map { it.trim() }.filter { it.isNotEmpty() }
        return artists.ifEmpty { null }
    }

    internal fun parseAlbumFromDescription(description: String?): String? {
        if (description.isNullOrBlank()) return null
        val lines = htmlToPlainText(description).lines().map { it.trim() }
        val provided = lines.indexOfFirst { it.startsWith("Provided to YouTube by", ignoreCase = true) }
        if (provided < 0) return null
        // Baris "Judul · Artis", lalu baris berikutnya yang tidak kosong adalah album
        val titleLine = (provided + 1 until lines.size).firstOrNull { " · " in lines[it] } ?: return null
        return lines.drop(titleLine + 1)
            .firstOrNull { it.isNotEmpty() }
            ?.takeUnless { it.startsWith("℗") || it.startsWith("Released on", ignoreCase = true) }
    }

    /**
     * Versi blocking, dipanggil dari background thread milik ExoPlayer (PlaybackService).
     * Hasilnya di-cache 20 menit supaya seek/retry nggak ambil ulang dari YouTube.
     */
    fun resolveAudioUrlBlocking(videoUrl: String, quality: AudioQuality = AudioQuality.HIGH): String {
        val now = System.currentTimeMillis()
        // Kunci cache menyertakan kualitas, supaya ganti kualitas tidak memakai URL lama
        val cacheKey = "$videoUrl|${quality.name}"
        urlCache[cacheKey]?.let { if (it.expiresAtMs > now) return it.url }

        ensureInit()

        val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
        val candidates = info.audioStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }

        // Utamakan M4A (paling kompatibel); kalau tidak ada, pakai format apa pun
        val pool = candidates.filter { it.format == MediaFormat.M4A }.ifEmpty { candidates }
        // Lewati stream yang tadi error; kalau semuanya pernah error, pakai semuanya lagi
        val usable = pool.filter { it.content !in failedStreamUrls }.ifEmpty { pool }
        val audio = pickByQuality(usable, quality)
            ?: throw IllegalStateException("Stream audio tidak ditemukan")

        val url = audio.content
        urlCache[cacheKey] = CachedUrl(url, now + URL_TTL_MS)
        return url
    }

    /**
     * Dipanggil saat lagu [songUrl] gagal diputar karena stream-nya error (mis. HTTP 403/410 karena URL
     * kedaluwarsa atau ditolak). URL stream-nya dibuang dari cache dan ditandai gagal, sehingga percobaan
     * ulang benar-benar mengambil stream baru, bukan memakai URL rusak yang sama selama 20 menit.
     */
    fun invalidateStream(songUrl: String) {
        val videoUrl = if (urlScheme(songUrl) == "sonora") {
            searchCache[urlQueryParam(songUrl, "q").orEmpty()]
        } else songUrl
        if (videoUrl.isNullOrBlank()) return
        val prefix = "$videoUrl|"
        urlCache.entries.removeIf { (key, cached) ->
            val match = key.startsWith(prefix)
            if (match) failedStreamUrls.add(cached.url)
            match
        }
    }

    /** Pilih stream sesuai [quality]; bitrate yang tidak diketahui (<= 0) dianggap paling rendah. */
    private fun <T : org.schabi.newpipe.extractor.stream.AudioStream> pickByQuality(
        streams: List<T>,
        quality: AudioQuality
    ): T? {
        if (streams.isEmpty()) return null
        val known = streams.filter { it.averageBitrate > 0 }
        if (known.isEmpty()) return streams.first()
        return when (quality) {
            AudioQuality.HIGH -> known.maxByOrNull { it.averageBitrate }
            AudioQuality.LOW -> known.minByOrNull { it.averageBitrate }
            AudioQuality.NORMAL -> known.minByOrNull { kotlin.math.abs(it.averageBitrate - NORMAL_TARGET_KBPS) }
        }
    }

    /**
     * URL stream audio untuk [songUrl] (kunci lagu di aplikasi), dengan aturan yang sama seperti
     * di PlaybackService: "sonora://search?q=..." dicari dulu di YouTube Music, link YouTube
     * langsung diambil streamnya. Dipakai pengunduh; blocking, panggil dari thread background.
     */
    fun resolvePlayableUrlBlocking(songUrl: String, quality: AudioQuality = AudioQuality.HIGH): String {
        return when {
            urlScheme(songUrl) == "sonora" -> {
                val query = urlQueryParam(songUrl, "q").orEmpty()
                resolveAudioUrlBlocking(findVideoUrlBlocking(query), quality)
            }
            else -> resolveAudioUrlBlocking(songUrl, quality)
        }
    }

    private val searchCache = ConcurrentHashMap<String, String>()
    private val durationCache = ConcurrentHashMap<String, Long>()

    /**
     * Durasi (detik) lagu yang akan diputar untuk [query]: hasil pertama pencarian YouTube Music,
     * sama dengan yang dipilih [findVideoUrlBlocking], jadi menit yang tampil cocok dengan yang
     * terdengar. Null kalau tidak ada hasil atau durasinya tidak diketahui. Melempar exception
     * kalau pencarian gagal.
     */
    suspend fun findSongDuration(query: String): Long? = withContext(Dispatchers.IO) {
        val cached = durationCache[query]
        if (cached != null) return@withContext cached

        ensureInit()
        val extractor = ServiceList.YouTube.getSearchExtractor(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            ""
        )
        extractor.fetchPage()

        val seconds = extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .firstOrNull()
            ?.duration
            ?: -1L
        if (seconds > 0) {
            durationCache[query] = seconds
            seconds
        } else {
            null
        }
    }

    private val resolvedSongCache = ConcurrentHashMap<String, ResolvedSong>()

    /**
     * Lagu dari Beranda (Deezer) hanya membawa satu nama artis utama, padahal yang diputar adalah
     * hasil pertama pencarian YouTube Music, yang bisa saja versi kolaborasi (mis. "Olivia Rodrigo &
     * Chappell Roan"). Fungsi ini mengembalikan judul dan artis lengkap dari hasil yang sama dengan
     * yang diputar [findVideoUrlBlocking], supaya lirik dan tampilan artis cocok dengan lagu yang
     * terdengar. Null kalau lagu bukan "sonora://search" atau tidak ditemukan. Melempar exception
     * kalau pencarian gagal.
     */
    suspend fun resolveSongMeta(songUrl: String): ResolvedSong? = withContext(Dispatchers.IO) {
        if (urlScheme(songUrl) != "sonora") return@withContext null
        val query = urlQueryParam(songUrl, "q").orEmpty()
        if (query.isBlank()) return@withContext null
        resolvedSongCache[query]?.let { return@withContext it }

        ensureInit()
        val extractor = ServiceList.YouTube.getSearchExtractor(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            ""
        )
        extractor.fetchPage()

        val first = extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .firstOrNull()
            ?: return@withContext null

        // Hasil pencarian hanya memuat artis pertama, jadi baca daftar lengkapnya dari deskripsi video.
        val allArtists = runCatching {
            parseArtistsFromDescription(StreamInfo.getInfo(ServiceList.YouTube, first.url).description?.content)
        }.getOrNull()
        val artists = allArtists
            ?: listOf((first.uploaderName ?: "").removeSuffix(" - Topic").trim()).filter { it.isNotEmpty() }
        if (artists.isEmpty()) return@withContext null

        val song = Song(
            url = first.url,
            title = first.name,
            artist = artists.joinToString(" & "),
            thumbnailUrl = hdThumbnail(first.thumbnails.lastOrNull()?.url),
            durationSeconds = first.duration
        )
        val resolved = ResolvedSong(song, artists)
        resolvedSongCache[query] = resolved
        resolved
    }

    /** Judul yang menandakan itu video (klip, live, lirik, dsb.), bukan rekaman lagunya. */
    private val videoTitleRegex = Regex(
        """(?i)(official\s+(music\s+)?video|music\s+video|lyrics?\s+video|video\s+clip|visuali[sz]er|""" +
                """\(\s*mv\s*\)|\[\s*mv\s*\]|\bm/v\b|\blive\s+(at|from|in|on|session|performance)\b|""" +
                """\(\s*live\s*\)|\[\s*live\s*\]|reaction|trailer|full\s+album|podcast|interview)"""
    )

    /**
     * Item YouTube yang berupa lagu, bukan video: diunggah oleh channel otomatis "Nama Artis - Topic"
     * (rilis audio resmi YouTube Music) dan judulnya tidak bertanda video.
     */
    private fun isSongItem(item: StreamInfoItem): Boolean =
        (item.uploaderName ?: "").trimEnd().endsWith(" - Topic") && !videoTitleRegex.containsMatchIn(item.name)

    private fun StreamInfoItem.toSong(): Song = Song(
        url = url,
        title = name,
        artist = (uploaderName ?: "").removeSuffix(" - Topic").ifBlank { "Unknown artist" },
        thumbnailUrl = hdThumbnail(thumbnails.lastOrNull()?.url),
        durationSeconds = duration
    )

    /** Kunci nama artis (huruf kecil, dipecah di "&", koma, "feat", dsb.) untuk membandingkan apakah artisnya sama. */
    private fun artistKeys(artist: String): Set<String> =
        artist.lowercase()
            .split(Regex("""\s*(?:&|,|;|\s+x\s+|\s+(?:feat\.?|ft\.?|featuring|with)\s+)\s*"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    /** Hasil pencarian khusus lagu (filter "Songs" YouTube Music): sudah berupa lagu, bukan video. */
    private fun songSearch(query: String): List<StreamInfoItem> {
        val extractor = ServiceList.YouTube.getSearchExtractor(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            ""
        )
        extractor.fetchPage()
        return extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
    }

    /** Artis video [videoUrl] dan rekomendasi YouTube-nya (video apa pun yang durasinya wajar), tanpa video itu sendiri. */
    private fun relatedItemsOf(videoUrl: String): Pair<String, List<StreamInfoItem>> {
        // Tahap cepat ([fetchQuickRelatedSongs]) dan tahap lengkap ([fetchRelatedSongs]) meminta lagu yang sama
        // berurutan; cache supaya panggilan jaringan yang berat ini tidak diulang.
        relatedCache[videoUrl]?.let { return it }
        val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
        val artist = (info.uploaderName ?: "").removeSuffix(" - Topic").trim()
        val items = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { it.duration in 60L..600L && it.url != videoUrl }
        return (artist to items).also {
            if (relatedCache.size >= RELATED_CACHE_MAX) relatedCache.clear()
            relatedCache[videoUrl] = it
        }
    }

    private val relatedCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, List<StreamInfoItem>>>()
    private const val RELATED_CACHE_MAX = 64

    /**
     * Panaskan cache rekomendasi untuk [count] lagu pertama di [songs] (hasil pencarian atau saran), supaya saat salah
     * satunya ditekan, [fetchQuickRelatedSongs] langsung dapat jawaban tanpa menunggu jaringan. Kegagalan diabaikan.
     */
    suspend fun prefetchRelated(songs: List<Song>, count: Int = PREFETCH_COUNT) = coroutineScope {
        songs.take(count).map { song -> async { fetchQuickRelatedSongs(song.url) } }.awaitAll()
        Unit
    }

    /** Berapa lagu teratas di hasil pencarian yang rekomendasinya diambil lebih dulu. */
    private const val PREFETCH_COUNT = 3

    /**
     * Versi cepat [fetchRelatedSongs]: hanya satu panggilan jaringan, dan hanya rekomendasi yang sudah berupa
     * lagu (tanpa mencarikan versi lagu untuk video). Dipakai supaya antrean langsung terisi, sementara
     * [fetchRelatedSongs] melengkapinya. Bisa kosong; itu bukan kegagalan.
     */
    suspend fun fetchQuickRelatedSongs(songUrl: String, limit: Int = 6): List<Song> =
        withContext(Dispatchers.IO) {
            runCatching {
                val videoUrl = if (songUrl.startsWith("sonora://")) {
                    resolveSongMeta(songUrl)?.song?.url
                } else songUrl
                if (videoUrl.isNullOrBlank()) return@runCatching emptyList<Song>()

                ensureInit()
                val perArtist = HashMap<String, Int>()
                val picked = mutableListOf<Song>()
                for (item in relatedItemsOf(videoUrl).second.filter { isSongItem(it) }.shuffled()) {
                    if (picked.size >= limit) break
                    val song = item.toSong()
                    val keys = artistKeys(song.artist)
                    if (keys.isEmpty() || keys.any { (perArtist[it] ?: 0) >= MAX_PER_ARTIST }) continue
                    keys.forEach { perArtist[it] = (perArtist[it] ?: 0) + 1 }
                    picked.add(song)
                }
                picked
            }.getOrDefault(emptyList())
        }

    /**
     * Ubah item rekomendasi jadi lagu. Yang sudah berupa lagu (channel "- Topic") dipakai langsung. Yang
     * berupa video (klip resmi, live, dsb.) dicarikan versi lagunya lewat pencarian khusus lagu, jadi yang
     * masuk antrean tetap lagu. Null kalau versi lagunya tidak ketemu.
     */
    private fun toSongVersion(item: StreamInfoItem): Song? {
        if (isSongItem(item)) return item.toSong()
        val artist = (item.uploaderName ?: "").removeSuffix(" - Topic")
            .replace(Regex("""(?i)\s*(vevo|official)$"""), "").trim()
        val title = item.name.replace(videoTitleRegex, " ").replace(Regex("""[\(\[][^)\]]*[\)\]]"""), " ")
            .replace(Regex("""\s+"""), " ").trim()
        if (title.isEmpty()) return null
        return runCatching {
            songSearch("$title $artist".trim())
                .firstOrNull { it.duration in 60L..600L && !videoTitleRegex.containsMatchIn(it.name) }
                ?.toSong()
        }.getOrNull()
    }

    /**
     * "Radio" ala Spotify untuk [songUrl]: campuran sedikit lagu dari artis yang sama ([SEED_ARTIST_SHARE]) dan
     * sisanya dari artis lain yang segenre (rekomendasi YouTube), diacak. Tiap artis lain dibatasi
     * [MAX_PER_ARTIST] lagu supaya tidak ada yang dominan. Lagu dari Beranda ("sonora://search") dicari dulu
     * video aslinya. Hanya lagu yang masuk: rekomendasi yang berupa video diganti versi lagunya, dan yang
     * terlalu pendek atau panjang dibuang. Kalau rekomendasi gagal, antrean diisi lagu-lagu artis yang sama
     * supaya tidak kosong ([artistHint] = nama artis dari pemutar, dipakai kalau YouTube tidak memberi artisnya).
     * Kosong hanya kalau semuanya gagal.
     */
    suspend fun fetchRelatedSongs(songUrl: String, limit: Int = 12, artistHint: String? = null): List<Song> =
        withContext(Dispatchers.IO) {
            runCatching {
                val videoUrl = if (songUrl.startsWith("sonora://")) {
                    resolveSongMeta(songUrl)?.song?.url
                } else songUrl
                if (videoUrl.isNullOrBlank()) return@runCatching emptyList<Song>()

                ensureInit()
                // Kalau rekomendasi gagal dimuat, nama artis dari pemutar ([artistHint]) tetap dipakai untuk mengisi antrean
                val (infoArtist, firstItems) = runCatching { relatedItemsOf(videoUrl) }
                    .getOrDefault("" to emptyList<StreamInfoItem>())
                val sourceArtist = infoArtist.ifBlank { artistHint.orEmpty() }.trim()
                val seedKeys = artistKeys(sourceArtist)

                // Sekaligus: lagu lain dari artis yang sama, dan rekomendasi langsung (video diubah jadi versi lagunya)
                val (seedPool, firstHop) = coroutineScope {
                    val seedJob = async {
                        if (sourceArtist.isBlank()) emptyList()
                        else runCatching {
                            val found = songSearch(sourceArtist)
                                .filter { it.duration in 60L..600L && !videoTitleRegex.containsMatchIn(it.name) }
                                .map { it.toSong() }
                                .distinctBy { it.url }
                            // Utamakan yang memang artis itu; kalau namanya tidak cocok sama sekali, pakai apa adanya
                            found.filter { song -> artistKeys(song.artist).any { it in seedKeys } }.ifEmpty { found }
                        }.getOrDefault(emptyList())
                    }
                    val hopJobs = firstItems.take(14).map { item -> async { toSongVersion(item) } }
                    seedJob.await() to hopJobs.awaitAll().filterNotNull()
                }

                // Rekomendasi dari lagu-lagu terkait (artis berbeda-beda) untuk memperluas pilihan;
                // di sini hanya yang sudah berupa lagu, supaya tidak menambah banyak pencarian
                val seeds = firstHop.distinctBy { artistKeys(it.artist) }.shuffled().take(SEED_COUNT)
                val secondHop = coroutineScope {
                    seeds.map { seed ->
                        async {
                            runCatching {
                                relatedItemsOf(seed.url).second.filter { isSongItem(it) }.map { it.toSong() }
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }.flatten()

                val seenUrls = mutableSetOf(videoUrl)

                // Sedikit lagu dari artis yang sama dengan yang diputar
                val seedSongs = seedPool.filter { it.url !in seenUrls }.shuffled().take(SEED_ARTIST_SHARE)
                seedSongs.forEach { seenUrls.add(it.url) }

                // Sisanya dari artis lain; artis yang diputar sudah dapat jatahnya di atas
                val relatedLimit = limit - seedSongs.size
                val perArtist = HashMap<String, Int>()
                seedKeys.forEach { perArtist[it] = MAX_PER_ARTIST }
                val picked = mutableListOf<Song>()
                fun tryAdd(song: Song) {
                    if (picked.size >= relatedLimit || song.url in seenUrls) return
                    val keys = artistKeys(song.artist)
                    if (keys.isEmpty() || keys.any { (perArtist[it] ?: 0) >= MAX_PER_ARTIST }) return
                    seenUrls.add(song.url)
                    keys.forEach { perArtist[it] = (perArtist[it] ?: 0) + 1 }
                    picked.add(song)
                }

                // Yang paling mirip (langsung dari lagu yang diputar) didahulukan, baru yang dari lagu-lagu terkait
                firstHop.shuffled().forEach(::tryAdd)
                secondHop.shuffled().forEach(::tryAdd)

                if (picked.isEmpty()) {
                    // Rekomendasi gagal: isi dengan lagu-lagu artis yang sama supaya tidak ada antrean kosong
                    seedPool.filter { it.url != videoUrl }.shuffled().take(limit)
                } else {
                    (picked + seedSongs).shuffled()
                }
            }.getOrDefault(emptyList())
        }

    /** Paling banyak berapa lagu dari satu artis di antrean putar otomatis. */
    private const val MAX_PER_ARTIST = 2

    /** Dari berapa lagu terkait (artis berbeda) rekomendasi tambahan diambil. */
    private const val SEED_COUNT = 4

    /** Berapa lagu dari artis yang sama dengan yang diputar di antrean putar otomatis. */
    private const val SEED_ARTIST_SHARE = 3

    /**
     * Cari lagu di YouTube Music dan kembalikan URL video hasil pertama.
     * Dipanggil dari thread background milik player (untuk lagu dari Beranda).
     */
    fun findVideoUrlBlocking(query: String): String {
        searchCache[query]?.let { return it }
        ensureInit()

        val extractor = ServiceList.YouTube.getSearchExtractor(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            ""
        )
        extractor.fetchPage()

        val first = extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .firstOrNull()
            ?: throw IllegalStateException("Lagu tidak ditemukan: $query")

        searchCache[query] = first.url
        return first.url
    }
}