![Pods Manager Pro](docs/banner.png)

# Pods Manager Pro

Aplikasi open source untuk memantau baterai TWS di Android, tanpa iklan dan tanpa akun.

*Open-source Android app that shows left, right and case battery for AirPods-compatible earbuds.*

[![Build](https://github.com/rizkyy-cell/pods-manager-pro/actions/workflows/build.yml/badge.svg)](https://github.com/rizkyy-cell/pods-manager-pro/actions/workflows/build.yml)

> Masih tahap awal. Laporan hasil di TWS lain sangat membantu.

![Tampilan aplikasi](docs/screenshots.png)

## Fitur

**Baterai**
- Kiri, kanan, dan case, dengan angka yang tidak loncat-loncat
- Status mengisi daya, dipakai, dan di dalam case
- Kuning saat hampir habis, merah saat kritis
- Peringatan lemah, penuh, dan tidak mengisi, bisa dibacakan
- Riwayat per earbud dan case, dengan perkiraan sisa waktu

**Popup**
- Muncul sekali saat TWS tersambung atau case dibuka
- Gambar earbud dan case yang bergerak, putih atau hitam
- Tema bawaan, tema buatan sendiri, stiker, dan video pembuka
- Latar kaca, warna, foto, GIF, atau video, dengan blur

**Widget**
- Cincin, bar, gambar, daftar, strip, minimal, musik, dan vinyl
- Warna, foto, transparansi, dan baterai HP
- Tombol Control Center untuk baterai, popup, dan suara latar

**Suara dan kontrol**
- Equalizer 10 band, pustaka efek, simpan, bagikan, dan impor
- Ganti fungsi tombol TWS saat musik diputar
- Jeda dan lanjut musik otomatis, kalau TWS mengirim tanda dipakai
- Suara latar, timer tidur, dan jeda saat tertidur
- Dengar sekitar lewat mikrofon HP
- Catatan paparan suara 7 hari
- Notifikasi dan panggilan masuk dibacakan
- Mode ANC lewat sambungan langsung (uji coba)

**Cari TWS**
- Bunyikan earbud kiri, kanan, atau keduanya
- Perkiraan jarak dari sinyal Bluetooth
- Lokasi HP saat TWS terakhir tersambung

**Lainnya**
- Tema gelap, terang, atau mengikuti sistem, dengan warna aksen
- Nama TWS bisa diganti di dalam aplikasi
- Update dicek, diunduh, dan dipasang dari dalam aplikasi

## Pasang

1. Buka [rilis terbaru](https://github.com/rizkyy-cell/pods-manager-pro/releases/latest) dan unduh file `.apk`.
2. Buka file itu, lalu izinkan pemasangan.
3. Buka aplikasi dan beri izin Bluetooth.

Butuh Android 8.0 atau lebih baru.

## Dukungan TWS

| TWS | Status |
| --- | --- |
| Minibest M8 Pro ANC | Target utama, sedang diuji |
| TWS lain yang kompatibel dengan AirPods | Seharusnya terbaca |
| TWS biasa | Satu angka baterai, kalau dikirim ke Android |

Angka per earbud datang dari TWS dalam kelipatan 10%.

TWS tidak terbaca? Buka **Setelan → Diagnosa → Salin**, lalu tempel di [Issue baru](https://github.com/rizkyy-cell/pods-manager-pro/issues/new).

## Privasi

Data baterai, riwayat, foto, dan lokasi hanya disimpan di HP. Lokasi baru disimpan kalau kamu menyalakannya.

- Mikrofon hanya dipakai saat Dengar sekitar berjalan, dan suaranya tidak direkam.
- Akses notifikasi dipakai untuk membacakan notifikasi, info lagu, dan tombol TWS. Isi notifikasi hanya dibaca kalau kamu menyalakannya, dan tidak disimpan.

Internet hanya dipakai untuk mengecek dan mengunduh update dari GitHub.

## Build sendiri

```
./gradlew assembleDebug
```

Butuh JDK 17 dan Android SDK 35.

## Terima kasih

Format data TWS dipelajari dari dokumentasi [LibrePods](https://github.com/kavishdevar/librepods) dan komunitas [CAPod](https://github.com/d4rken-org/capod).

## Lisensi

[GPL-3.0](LICENSE)

Proyek independen, tidak berafiliasi dengan atau didukung oleh Apple. AirPods adalah merek dagang Apple Inc.

Made by JR乂REZKYY
