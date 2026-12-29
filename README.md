![Pods Manager Pro](docs/banner.png)

# Pods Manager Pro

Aplikasi open source untuk memantau baterai TWS di Android, tanpa iklan dan tanpa akun.

*Open-source Android app that shows left, right and case battery for AirPods-compatible earbuds.*

[![Build](https://github.com/rizkyy-cell/pods-manager-pro/actions/workflows/build.yml/badge.svg)](https://github.com/rizkyy-cell/pods-manager-pro/actions/workflows/build.yml)

> Masih tahap awal. Laporan hasil di TWS lain sangat membantu.

## Fitur

**Baterai**
- Kiri, kanan, dan case, lengkap dengan status mengisi daya
- Status earbud dipakai atau dilepas
- Baterai gabungan untuk TWS yang tidak mengirim data terpisah

**Popup**
- Muncul sekali saat TWS tersambung, tidak berulang saat sinyal putus-nyambung
- Lama tampil dan jeda antar popup bisa diatur

**Tampilan**
- Tema gelap, terang, atau mengikuti sistem

**Update**
- Versi baru dicek, diunduh, dan dipasang dari dalam aplikasi

## Rencana

- Latar popup kustom (foto, GIF, video)
- Widget dan tile Control Center
- Auto pause saat earbud dilepas
- Jepret kamera lewat TWS
- Lokasi terakhir TWS
- Mode ANC, kalau TWS mendukung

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

TWS tidak terbaca? Buka **Pengaturan → Diagnosa → Salin**, lalu tempel di [Issue baru](https://github.com/rizkyy-cell/pods-manager-pro/issues/new).

## Privasi

Data baterai tidak dikirim ke mana pun. Internet hanya dipakai untuk mengecek dan mengunduh update dari GitHub.

## Build sendiri

```
./gradlew assembleDebug
```

Butuh JDK 17 dan Android SDK 35.

## Lisensi

[GPL-3.0](LICENSE)

Proyek independen, tidak berafiliasi dengan atau didukung oleh Apple. AirPods adalah merek dagang Apple Inc.

Made by JR乂REZKYY
