# Muse Car Launcher

Launcher Android ringan untuk head unit mobil (diuji pada head unit Orca Allwinner K2501, Android 10, layar 1024×600). Dibangun sepenuhnya dengan Java + Android SDK tanpa Gradle — proses build memakai `aapt2` → `javac` → `d8` → `zipalign` → `apksigner` lewat satu skrip `build.sh`.

## Tampilan

![Muse Car Launcher berjalan di head unit Orca Allwinner K2501](docs/screenshot.jpg)

## Fitur

- **Jam besar + tanggal Bahasa Indonesia** dan panel kecepatan GPS (km/h) real-time.
- **Panel peta hidup** OpenStreetMap yang digambar sendiri (tanpa pustaka peta), mengikuti posisi GPS, dengan cache ubin di disk agar area yang pernah dilihat tetap tampil offline. Ketuk peta untuk membuka aplikasi peta.
- **Widget Jadwal Sholat + Adzan** bernuansa hijau zamrud & emas:
  - 8 waktu: Imsak, Subuh, Terbit, Dhuha, Zuhur, Ashar, Maghrib, Isya.
  - Hisab lokal sepenuhnya offline dengan parameter Kemenag RI (Subuh 20°, Isya 18°, Ashar Syafi'i, ihtiyath +2 menit).
  - Lokasi otomatis dari GPS (label kota terdekat) atau pilih manual dari 27 kota di Indonesia.
  - Waktu berikutnya disorot dengan hitung mundur.
  - Suara adzan pada 5 waktu wajib lewat alarm eksak (tetap berbunyi walau aplikasi lain di depan), dapat diaktifkan/dinonaktifkan dari widget. Adzan Subuh memakai rekaman khusus bertatswib (*ash-shalatu khairum minan-naum*), berbeda dari adzan waktu lainnya.
- **Widget YouTube Music**: mengendalikan sesi media YouTube Music (putar/jeda/berikutnya/sebelumnya + judul & artis) lewat MediaSession.
- **Ubin pintasan besar** ramah sentuhan saat berkendara: Maps, Peta Offline (Organic Maps), YouTube, YouTube Music, Telepon (aplikasi telepon bawaan unit), Gemini, Google, Pengaturan, dan Semua Aplikasi (daftar semua aplikasi yang bisa diluncurkan).
- Wallpaper pemandangan dengan ubin transparan; dapat menjadi launcher bawaan (role HOME).

## Kebutuhan Build

- JDK 17
- Android SDK platform android-29 (`android.jar`) dan build-tools 34.0.0 (aapt2, d8, zipalign, apksigner)
- Atur lokasi toolchain lewat variabel lingkungan `ANDROID_TOOLS` (default `~/android-tools`) dengan struktur:
  - `$ANDROID_TOOLS/jdk`
  - `$ANDROID_TOOLS/sdk/platforms/android-29/android.jar`
  - `$ANDROID_TOOLS/sdk/build-tools/34.0.0/`

## Build & Pasang

```bash
export ANDROID_TOOLS=~/android-tools
export KEYSTORE_PASS=<kata-sandi-keystore-anda>   # keystore dibuat otomatis bila belum ada
./build.sh
adb install -r build/MuseCarLauncher.apk
```

Izin yang dipakai: lokasi (GPS & jadwal), internet (ubin peta), wake lock (adzan), dan akses notifikasi (agar widget dapat mengendalikan sesi YouTube Music — aktifkan untuk "Muse Car Launcher" di Pengaturan → Akses notifikasi, atau lewat `adb shell cmd notification allow_listener id.muse.carlauncher/id.muse.carlauncher.MusicListenerService`).

## Cara Pasang ke Head Unit

### Cara 1 — Lewat ADB (USB / Wi-Fi), disarankan

1. Di head unit, aktifkan **Opsi Pengembang**: Pengaturan → Tentang → ketuk **Nomor Bentukan** 7 kali, lalu nyalakan **USB debugging** (dan **Wireless debugging** bila ada).
2. Dari komputer pada jaringan yang sama:
   ```bash
   adb connect <IP-head-unit>:5555      # lewati bila memakai kabel USB
   adb install -r MuseCarLauncher.apk
   ```
3. Jadikan launcher bawaan — tekan tombol **Home** lalu pilih launcher ini → **Selalu**, atau lewat ADB:
   ```bash
   adb shell cmd role add-role-holder android.app.role.HOME id.muse.carlauncher
   ```
4. Berikan izin lokasi (untuk kecepatan GPS, peta, dan jadwal sholat):
   ```bash
   adb shell pm grant id.muse.carlauncher android.permission.ACCESS_FINE_LOCATION
   ```
5. Aktifkan akses notifikasi agar widget dapat mengendalikan YouTube Music:
   ```bash
   adb shell cmd notification allow_listener id.muse.carlauncher/id.muse.carlauncher.MusicListenerService
   ```

### Cara 2 — Lewat Flashdisk (tanpa komputer)

1. Salin `MuseCarLauncher.apk` ke flashdisk, colokkan ke head unit.
2. Buka pengelola berkas, ketuk APK-nya, dan izinkan pemasangan dari sumber tidak dikenal bila diminta.
3. Tekan **Home** → pilih launcher ini → **Selalu**.
4. Berikan izin secara manual: Pengaturan → Aplikasi → Muse Car Launcher → Izin → **Lokasi**; dan Pengaturan → Akses notifikasi → aktifkan untuk launcher ini.

Persyaratan minimum: Android 8.0 (API 26); teruji pada Android 10, layar lanskap 1024×600.

## Struktur

- `src/id/muse/carlauncher/` — seluruh kode Java: `MainActivity` (layar utama), `MapPanelView` (peta OSM), `PrayerTimes` (hisab), `AdzanService`/`AdzanReceiver` (adzan), `MusicListenerService` (sesi media), `AppListActivity` (semua aplikasi).
- `res/` — ikon, wallpaper, dan berkas suara adzan.
- `build.sh` — pipa build tanpa Gradle.

## Kredit

- Suara adzan: berkas "Adhan.ogg" dari Wikimedia Commons (lisensi CC0). Adzan Subuh (bertatswib): berkas `adzan-subuh` dari proyek [Masjid Raya](https://github.com/99apps-id/masjid-raya).
- Wallpaper: foto Gunung Bromo dari Wikimedia Commons.
- Ubin peta: © kontributor OpenStreetMap.

## Lisensi

Apache License 2.0 — lihat berkas `LICENSE`.
