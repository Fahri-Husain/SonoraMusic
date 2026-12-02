# SonoraMusic

Pemutar musik Android dengan lirik tersinkron, crossfade, dan rekap dengar bulanan. Lagu di-stream lewat NewPipeExtractor, ditulis dengan Kotlin dan Jetpack Compose.

<p align="center">
  <img src="docs/screenshots/01-beranda.png" width="210" alt="Beranda">
  <img src="docs/screenshots/02-sedang-diputar.png" width="210" alt="Sedang diputar">
  <img src="docs/screenshots/03-lirik.png" width="210" alt="Lirik">
  <img src="docs/screenshots/06-replay.png" width="210" alt="Replay">
</p>

**[Unduh APK terbaru](https://github.com/Fahri-Husain/SonoraMusic/releases/latest)** · butuh Android 8.0 (API 26) ke atas

<details>
<summary>Screenshot lainnya</summary>
<br>
<p align="center">
  <img src="docs/screenshots/04-kartu-lirik.png" width="190" alt="Kartu lirik">
  <img src="docs/screenshots/05-koleksi.png" width="190" alt="Koleksi">
  <img src="docs/screenshots/07-pengaturan.png" width="190" alt="Pengaturan">
  <img src="docs/screenshots/08-playlist.png" width="190" alt="Playlist">
  <img src="docs/screenshots/09-artis.png" width="190" alt="Halaman artis">
  <img src="docs/screenshots/10-pencarian.png" width="190" alt="Pencarian">
  <img src="docs/screenshots/11-import-playlist.png" width="190" alt="Import playlist">
</p>
</details>

## Isinya

### Beranda dan pencarian

Beranda berisi Pilihan Cepat (kartu genre dengan tombol play, isinya berganti tiap minggu), rilis baru, dan lagu trending. Di bawahnya ada daftar genre untuk dijelajahi. Pencarian bisa untuk lagu maupun artis, dan hasilnya langsung bisa diputar. Kalau yang diketuk lagu dari hasil pencarian, lagu setelahnya diambil dari lagu yang mirip, bukan dari urutan hasil pencarian.

### Pemutar

Halaman Sedang Diputar punya tiga tampilan yang bisa dipilih di Pengaturan:

- **Default**: cover melingkar, warna latar mengikuti warna dominan sampul.
- **Opsi 2**: cakram bertumpuk. Geser untuk ganti lagu, dan terlihat beberapa lagu berikutnya.
- **Opsi 3**: cover kotak dengan bingkai progres, lirik di bawah judul, dan daftar lagu berikutnya.

Ketuk nama artis untuk buka halaman artisnya (kalau artisnya lebih dari satu, kamu diminta memilih). Tarik layar ke bawah untuk menutup pemutar. Ketuk dua kali cover untuk memfavoritkan lagu. Musik tetap jalan di latar belakang lewat MediaSession, lengkap dengan notifikasi, dan ada widget layar utama berupa piringan hitam dengan cover lagu yang sedang diputar.

### Lirik

Lirik berformat LRC diambil dari [LRCLIB](https://lrclib.net), tidak perlu API key. Baris yang sedang dinyanyikan disorot dan layar ikut bergulir. Lirik hanya dipakai kalau durasinya cocok dengan lagu (selisih maksimal 8 detik) dan jumlah barisnya cukup, karena lirik yang salah waktu lebih mengganggu daripada tidak ada lirik sama sekali. Hasilnya di-cache.

Potongan lirik (sampai 3 baris) bisa dijadikan gambar kartu dengan pilihan warna lalu dibagikan ke aplikasi lain.

### Koleksi, Replay, dan playlist

Koleksi memuat Favorit, Paling Sering Diputar, Diunduh (bisa diputar tanpa internet), dan riwayat putar.

Replay adalah rekap dengar yang bisa dilihat per bulan: total menit, artis teratas, dan lagu teratas. Semua dihitung di perangkat.

Playlist bisa dibuat sendiri, diganti judul dan covernya, atau diimpor dari link:

- YouTube / YouTube Music, sampai 500 lagu.
- Spotify, untuk playlist publik. Lagunya dicocokkan ke lagu yang bisa diputar, dan lagu yang tidak ketemu dicatat di hasil impor.

### Pengaturan

- **Audio**: kualitas streaming dan unduhan diatur terpisah (rendah ±50 kbps, sedang ±128 kbps, tinggi terbaik yang tersedia). Ada equalizer dan opsi menyamakan volume antar lagu.
- **Pemutaran**: crossfade dengan durasi yang bisa diatur, transisi ala DJ, lewati bagian senyap, putar otomatis lagu mirip saat antrean habis, timer tidur, dan jeda otomatis saat headset dicabut atau Bluetooth putus. Goyang HP untuk ganti lagu juga ada, tapi hanya jalan saat aplikasi terbuka.
- **Tampilan**: tema gelap, terang, atau ikut sistem, warna accent, ukuran lirik, dan blur lirik (Android 12 ke atas).
- **Unduhan**: opsi hanya lewat Wi-Fi, hapus cache, dan hapus semua unduhan.
- **Cadangan**: ekspor dan impor data ke file.

AutoMix (transisi yang mengikuti tempo lagu) sudah ada barisnya di Pengaturan, tapi belum berfungsi.

## Pasang

Ambil APK dari halaman [Releases](https://github.com/Fahri-Husain/SonoraMusic/releases/latest), lalu pasang di HP. Kalau Android minta izin *Install dari sumber tidak dikenal*, aktifkan untuk browser atau file manager yang dipakai.

## Build dari source

```bash
git clone https://github.com/Fahri-Husain/SonoraMusic.git
cd SonoraMusic
./gradlew assembleDebug
```

APK debug ada di `app/build/outputs/apk/debug/`. Bisa juga dibuka langsung di Android Studio lalu Run.

Gradle di proyek ini meminta JDK 25 (lihat `gradle/gradle-daemon-jvm.properties`). Kalau belum terpasang, Gradle akan mencoba mengunduhnya sendiri. Kode Kotlin-nya sendiri di-compile untuk target JVM 17.

## Struktur proyek

```
app/          aplikasi Android: layar Compose, PlaybackService, crossfade, widget
shared/       kode bersama (Compose Multiplatform): tema, komponen UI, repository, pengaturan
desktopApp/   versi desktop Windows (masih dikerjakan, belum dirilis)
```

Di dalam `app/`, pemutarnya ada di `audio/` (`QueuePlayer`, `TrackPlayer`, crossfade, equalizer, fokus audio), data di `data/`, dan layar di `ui/`.

Yang dipakai:

- Kotlin, Jetpack Compose, Material 3
- AndroidX Media3 (ExoPlayer dan MediaSession) dengan crossfade buatan sendiri
- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) untuk sumber stream
- API publik Deezer untuk chart dan rilis baru
- [LRCLIB](https://lrclib.net) untuk lirik
- OkHttp dan Coil
- [Haze](https://github.com/chrisbanes/haze) dan [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) untuk efek kaca
- Phosphor Icons, font Outfit dan Inter

Versi desktop memakai Compose Desktop dengan libmpv sebagai pemutar. Installer Windows (`.msi` dan `.exe`) dibuat lewat workflow GitHub Actions *Desktop Windows* yang dijalankan manual.

## Catatan

SonoraMusic dibuat untuk penggunaan pribadi. Audio, sampul, dan lirik milik pemegang hak ciptanya masing-masing, jadi pakai sesuai ketentuan layanan sumbernya.

Ada bug atau saran? Buka [issue](https://github.com/Fahri-Husain/SonoraMusic/issues).