# Kamera (Android, CameraX + Compose)

Tahap 1: preview, foto, video (EIS on/off, 4K/1080p), ganti kamera, dan tombol Info
untuk melihat kemampuan kamera HP (OIS, stabilisasi, resolusi, zoom).

## Cara dapat APK (tanpa Android Studio)
1. Buat repo baru di GitHub (kosong).
2. Upload SEMUA isi folder ini ke repo, termasuk folder tersembunyi `.github`.
   (Paling aman lewat VS Code / git push, atau GitHub Desktop.)
3. Buka tab **Actions** di repo, tunggu workflow "Build APK" selesai (hijau).
   Bisa juga jalankan manual: Actions > Build APK > Run workflow.
4. Klik run yang berhasil, download artifact **kamera-debug-apk**, ekstrak zip-nya.
5. Kirim `app-debug.apk` ke HP, install (izinkan "install dari sumber tidak dikenal").
6. Buka aplikasi, beri izin, lalu tekan **Info** dan kirim isinya ke Claude.

Kalau build merah, buka log langkah "Build debug APK" dan kirim error-nya ke Claude.
