<p align="center">
  <img src="docs/screenshots/banner.png" alt="SonoraMusic" width="100%">
</p>

# SonoraMusic

Pemutar musik Android dengan lirik tersinkron, crossfade, dan rekap dengar bulanan. Ditulis dengan Kotlin dan Jetpack Compose.

[![Rilis terbaru](https://img.shields.io/github/v/release/Fahri-Husain/SonoraMusic?color=3DDC84)](https://github.com/Fahri-Husain/SonoraMusic/releases/latest)
[![Unduhan](https://img.shields.io/github/downloads/Fahri-Husain/SonoraMusic/total?color=3DDC84)](https://github.com/Fahri-Husain/SonoraMusic/releases)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

#### Unduh

[![Unduh APK](https://img.shields.io/badge/Unduh%20APK-Rilis%20terbaru-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Fahri-Husain/SonoraMusic/releases/latest)

Pasang di Android 8.0 (API 26) ke atas. Kalau diminta, izinkan *Install dari sumber tidak dikenal* untuk browser atau file manager yang dipakai.

## Fitur

- Beranda dengan Pilihan Cepat (berganti tiap minggu), rilis baru, lagu trending, dan jelajah genre
- Cari lagu atau artis, langsung putar dari hasil pencarian
- Tiga tampilan pemutar yang bisa dipilih di Pengaturan (baru di 1.1.5)
- Tema gelap, terang, atau ikut sistem, plus warna accent (baru di 1.1.5)
- Lirik tersinkron dari LRCLIB, bisa dibagikan sebagai gambar kartu
- Crossfade dengan durasi yang bisa diatur dan lewati bagian senyap
- Equalizer dan opsi menyamakan volume antar lagu
- Putar otomatis lagu yang mirip saat antrean habis
- Unduh lagu untuk diputar tanpa internet, kualitas streaming dan unduhan diatur terpisah
- Favorit, Paling Sering Diputar, dan riwayat putar
- Replay: rekap menit dengar, artis teratas, dan lagu teratas per bulan
- Playlist sendiri, atau impor dari link YouTube / YouTube Music (sampai 500 lagu) dan Spotify (playlist publik, sekitar 100 lagu pertama)
- Halaman artis dengan bio dan lagu populer
- Timer tidur, goyang HP untuk ganti lagu (hanya saat aplikasi terbuka), dan jeda otomatis saat headset dicabut
- Widget layar utama berupa piringan hitam dengan cover lagu yang sedang diputar
- Ekspor dan impor cadangan data

> [!NOTE]
> AutoMix (transisi yang mengikuti tempo lagu) sudah ada barisnya di Pengaturan, tapi belum berfungsi. Versi desktop Windows masih dikerjakan dan belum dirilis.

## Screenshot

<p align="center">
<a href="docs/screenshots/01-beranda.png"><img src="docs/screenshots/01-beranda.png" width="24%" alt="Beranda"></a>
<a href="docs/screenshots/02-pencarian.png"><img src="docs/screenshots/02-pencarian.png" width="24%" alt="Pencarian"></a>
<a href="docs/screenshots/03-koleksi.png"><img src="docs/screenshots/03-koleksi.png" width="24%" alt="Koleksi"></a>
<a href="docs/screenshots/04-replay.png"><img src="docs/screenshots/04-replay.png" width="24%" alt="Replay"></a>
</p>

<p align="center">
<a href="docs/screenshots/05-pemutar-default.png"><img src="docs/screenshots/05-pemutar-default.png" width="24%" alt="Pemutar default"></a>
<a href="docs/screenshots/06-pemutar-cakram.png"><img src="docs/screenshots/06-pemutar-cakram.png" width="24%" alt="Pemutar cakram"></a>
<a href="docs/screenshots/07-pemutar-kartu.png"><img src="docs/screenshots/07-pemutar-kartu.png" width="24%" alt="Pemutar kartu"></a>
<a href="docs/screenshots/08-playlist.png"><img src="docs/screenshots/08-playlist.png" width="24%" alt="Playlist"></a>
</p>

<p align="center">
<a href="docs/screenshots/09-lirik.png"><img src="docs/screenshots/09-lirik.png" width="24%" alt="Lirik"></a>
<a href="docs/screenshots/10-kartu-lirik.png"><img src="docs/screenshots/10-kartu-lirik.png" width="24%" alt="Kartu lirik"></a>
<a href="docs/screenshots/11-equalizer.png"><img src="docs/screenshots/11-equalizer.png" width="24%" alt="Equalizer"></a>
<a href="docs/screenshots/12-crossfade.png"><img src="docs/screenshots/12-crossfade.png" width="24%" alt="Crossfade"></a>
</p>

<p align="center">
<a href="docs/screenshots/13-beranda-terang.png"><img src="docs/screenshots/13-beranda-terang.png" width="24%" alt="Tema terang"></a>
<a href="docs/screenshots/14-pengaturan.png"><img src="docs/screenshots/14-pengaturan.png" width="24%" alt="Pengaturan"></a>
<a href="docs/screenshots/15-artis.png"><img src="docs/screenshots/15-artis.png" width="24%" alt="Halaman artis"></a>
<a href="docs/screenshots/16-import-playlist.png"><img src="docs/screenshots/16-import-playlist.png" width="24%" alt="Impor playlist"></a>
</p>

## Tampilan pemutar

Pilih di Pengaturan, bagian UI Pemutaran:

- **Default**: cover melingkar, warna latar mengikuti warna dominan sampul.
- **Opsi 2**: cakram bertumpuk. Geser untuk ganti lagu, dan terlihat beberapa lagu berikutnya.
- **Opsi 3**: cover kotak dengan bingkai progres, lirik di bawah judul, dan daftar lagu berikutnya.

Di semua tampilan, ketuk nama artis untuk membuka halaman artisnya, tarik layar ke bawah untuk menutup pemutar, dan ketuk dua kali cover untuk memfavoritkan lagu.

## FAQ

**Kenapa lirik kadang tidak muncul?**
Lirik hanya dipakai kalau durasinya cocok dengan lagu (selisih maksimal 8 detik) dan jumlah barisnya cukup (minimal 5). Lirik yang salah waktu lebih mengganggu daripada tidak ada lirik sama sekali.

**Bisa dipakai tanpa internet?**
Bisa, untuk lagu yang sudah diunduh. Lagu yang belum diunduh di-stream, jadi butuh koneksi.

**Kenapa impor playlist Spotify cuma sebagian?**
Daftar lagu dibaca dari halaman embed publik Spotify, yang hanya memuat sekitar 100 lagu pertama. Tiap lagu lalu dicocokkan ke hasil pertama pencarian YouTube Music, jadi sesekali bisa meleset ke versi lain, dan lagu yang tidak ketemu dicatat di hasil impor. Playlist YouTube bisa sampai 500 lagu, tapi Mix atau radio otomatis YouTube tidak bisa diimpor.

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

## Lisensi

SonoraMusic dilisensikan di bawah [GNU General Public License v3.0](LICENSE).

Copyright (C) 2026 Fahri Husain

Program ini adalah perangkat lunak bebas: kamu boleh menyebarluaskan dan/atau memodifikasinya sesuai ketentuan GPL v3 yang diterbitkan oleh Free Software Foundation. Program ini dibagikan dengan harapan bermanfaat, tetapi **tanpa jaminan apa pun**.

Proyek ini memakai [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) dan pustaka pihak ketiga lain yang masing-masing punya lisensi sendiri.
