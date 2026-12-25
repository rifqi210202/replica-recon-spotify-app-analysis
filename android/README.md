# Pemutar Musik (nama sementara)

Pemutar musik Android untuk file yang tersimpan di HP. Tanpa akun, tanpa server,
tanpa izin internet. Rancangannya ada di `../replica/architecture.md`.

**Versi 0.1 (milestone 1):** izin akses, pindai lagu, daftar lagu, mini player,
layar pemutar, pemutaran di latar belakang. Belum ada: acak, ulang, antrean,
playlist, pencarian, dan melanjutkan lagu setelah aplikasi ditutup.

## Build

Perlu JDK 21 dan Android SDK (platform 37.2), dengan `ANDROID_HOME` terpasang.

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleRelease

Hasilnya di `app/build/outputs/apk/release/`. Build ini ditandatangani dengan
kunci debug mesin yang membuatnya, jadi APK dari mesin lain harus dipasang ulang
dari awal. Jangan pernah menyimpan kunci tanda tangan di repo ini.

Setel `SHOTS=/folder` saat menjalankan tes untuk menyimpan gambar layar.
