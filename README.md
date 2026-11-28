# Kamera (Android, CameraX + Compose)

Build: Gradle 8.9 (via Gradle Wrapper) + Android Gradle Plugin 8.7.3 + Kotlin 2.0.21 + JDK 17.

## Dapat APK tanpa Android Studio
1. Upload isi folder ini ke repo GitHub (termasuk `.github`, `gradle`, `gradlew`, `gradlew.bat`).
2. Tab **Actions** > workflow "Build APK" jalan otomatis (atau Run workflow manual).
3. Klik run yang hijau > download artifact **kamera-debug-apk** > ekstrak > `app-debug.apk`.
4. Kirim APK ke HP, install, beri izin kamera dan mikrofon, tekan **Info**.

Catatan: upload lewat browser tidak menyimpan izin "executable" pada `gradlew`.
Itu sudah ditangani oleh langkah `chmod +x gradlew` di workflow.
