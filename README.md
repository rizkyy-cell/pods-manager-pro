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
- Muncul saat TWS tersambung dan tiap case dibuka, dengan kalibrasi buka tutup
- Gambar earbud dan case yang bergerak, putih atau hitam
- Tema bawaan, tema buatan sendiri, stiker, dan video pembuka
- Latar kaca, warna, foto, GIF, atau video, dengan blur
- Geser, perbesar, dan pilih bentuk gambar: lebar, kotak, atau potret
- Cek otomatis kalau popup tidak muncul

**Widget**
- Cincin, bar, gambar, daftar, strip, minimal, musik, dan vinyl
- Tema siap pakai, foto, album lagu, warna, sudut, dan transparansi
- Gambar earbud dan case sendiri, dan gaya yang bisa disimpan
- Tombol Control Center untuk baterai, popup, dan suara latar

**Suara dan kontrol**
- Equalizer 10 band, keseimbangan kiri dan kanan, reverb, pustaka efek, simpan, bagikan, dan impor
- Tes earbud kiri dan kanan, cek kesehatan earbud, dan tes mic TWS
- Tes tombol: ketuk, tekan lama, dan geser volume
- Ubah fungsi tombol TWS saat musik diputar
- Saat tersambung: cegah atau lanjutkan musik, batasi volume, bisukan notifikasi, buka aplikasi
- Jeda dan lanjut musik otomatis, kalau TWS mengirim tanda dipakai
- 15 suara latar (desis, hujan, alam, kota), timer tidur, dan jeda saat tertidur
- Mikrofon HP ke TWS, mono atau stereo, dengan fokus suara orang atau suara sekitar
- Lama mendengarkan 7 hari
- Notifikasi dan panggilan masuk dibacakan
- Peredam bising lewat sambungan langsung (uji coba)

**Cari TWS**
- Bunyikan earbud kiri, kanan, atau keduanya
- Perkiraan jarak dari sinyal Bluetooth
- Lokasi HP saat TWS terakhir tersambung, dengan peta di dalam aplikasi
- Daftar earbud terdekat

**Lainnya**
- Tema gelap, terang, atau mengikuti sistem, dengan warna aksen
- Nama TWS bisa diganti di dalam aplikasi
- Tutorial dengan tangan penunjuk, bantuan, dan tips
- Cadangkan dan pulihkan pengaturan
- Navigasi liquid glass yang mengecil saat digeser, dan bisa dimatikan
- Pencarian yang paham persamaan kata dan salah ketik
- 17 bahasa
- Update dicek, diunduh, dan dipasang dari dalam aplikasi, bisa otomatis saat HP dicas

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
| TWS, headphone, dan headset Bluetooth lain | Satu angka baterai, kalau dikirim ke Android |
| Headset kabel | Popup, equalizer, dan suara, tanpa baterai |

Angka per earbud datang dari TWS dalam kelipatan 10%.

TWS tidak terbaca atau punya saran? Buka **Pengaturan → Laporan masalah**, isi, lalu kirim. Bisa juga lewat [Issue baru](https://github.com/rizkyy-cell/pods-manager-pro/issues/new).

## Privasi

Data baterai, riwayat, foto, dan lokasi hanya disimpan di HP. Lokasi baru disimpan kalau kamu menyalakannya.

- Mikrofon hanya dipakai saat Mikrofon HP ke TWS atau Tes mic TWS berjalan. Mikrofon HP ke TWS tidak merekam. Rekaman Tes mic hanya ada di memori dan hilang saat halaman ditutup.
- Akses notifikasi dipakai untuk membacakan notifikasi, info lagu, dan tombol TWS. Isi notifikasi hanya dibaca kalau kamu menyalakannya, dan tidak disimpan.

Internet dipakai untuk mengecek dan mengunduh update dari GitHub. Gambar peta diunduh dari OpenStreetMap hanya saat halaman peta dibuka, jadi server peta menerima area yang kamu lihat.

Hapus latar foto berjalan di HP dengan ML Kit dari Google, jadi fotonya tidak dikirim. Modelnya diunduh lewat layanan Google Play, dan ML Kit bisa mengirim data pemakaian teknis ke Google.

Laporan masalah hanya dikirim saat kamu menekan Kirim. Isinya melewati layanan [FormSubmit](https://formsubmit.co) menuju email pengembang: jenis, detail, gambar, serta nama, kontak, dan info HP kalau kamu sertakan.

## Build sendiri

```
./gradlew assembleDebug
```

Butuh JDK 17 dan Android SDK 35.

## Bantu terjemahan

Teks ada di `app/src/main/assets/lang`. Kunci di sebelah kiri adalah teks Indonesia, nilainya terjemahan. Bagian seperti `{0}` jangan dihapus.

## Dukung

Aplikasi ini gratis. Kalau terbantu, kamu bisa [traktir kopi](https://sociabuzz.com/rizkyy_25/tribe).

## Terima kasih

Format data TWS dipelajari dari dokumentasi [LibrePods](https://github.com/kavishdevar/librepods) dan komunitas [CAPod](https://github.com/d4rken-org/capod).

Peta: © kontributor [OpenStreetMap](https://www.openstreetmap.org/copyright).

Navigasi kaca diadaptasi dari [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) (Apache 2.0).

Rekaman suara latar berasal dari [Blanket](https://github.com/rafaelmardojai/blanket). Pembuat dan lisensinya ada di [CREDITS.md](docs/CREDITS.md).

## Lisensi

[GPL-3.0](LICENSE)

Proyek independen, tidak berafiliasi dengan atau didukung oleh Apple. AirPods adalah merek dagang Apple Inc.

Made by JR乂REZKYY
