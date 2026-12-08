# MMPI-1 Kepribadian

Aplikasi Android untuk mengadministrasikan dan menskor tes MMPI-1 (566 butir) secara offline. Mesin skoringnya meniru perhitungan pada software skoring MMPI berbasis Excel: skor mentah per skala, koreksi K, konversi ke T-skor memakai tabel norma, lalu interpretasi per skala.

> **Penting:** aplikasi ini hanya alat bantu. Interpretasi hasil wajib dilakukan oleh psikolog atau tenaga profesional yang berwenang.

## Fitur

- Tes baru dengan 566 butir, jawaban YA / TIDAK, atau lewati
- Isian identitas klien (nama, usia, pendidikan terakhir, jenis kelamin)
- Tes yang belum selesai tersimpan sebagai draft dan bisa dilanjutkan
- Skala validitas (?/P, L, F, K) dan skala klinis (Hs, D, Hy, Pd, Mf, Pa, Pt, Sc, Ma, Si)
- Grafik profil T-skor dan interpretasi per skala
- Hasil bisa diunduh sebagai PDF (tersimpan di folder Downloads) atau dibagikan sebagai teks
- Riwayat tes, bisa dibuka ulang dan dihapus
- Halaman "Tentang & Disclaimer"

Semua data disimpan di penyimpanan internal aplikasi. Aplikasi tidak meminta izin internet dan tidak mengirim data ke mana pun.

## Teknologi

- Kotlin dan Jetpack Compose (Material 3)
- Gradle Kotlin DSL
- minSdk 24, targetSdk 35, compileSdk 35
- Versi saat ini: 1.0.0 (`versionCode` 1)

## Struktur proyek

```
app/src/main/java/com/mmpi1/kepribadian/
├── engine/   Mesin skoring (Mmpi1Engine) dan data butir, kunci, norma
├── data/     Penyimpanan draft dan riwayat (Storage)
├── pdf/      Pembuatan PDF hasil
└── ui/       Layar, tema, dan grafik profil
verify/       Harness uji skoring (VerifyMain.kt)
```

## Cara build

Butuh JDK 17 dan Android SDK.

```bash
./gradlew assembleDebug
```

APK hasil build ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Hak cipta dan lisensi tes

Butir, kunci, dan norma MMPI-1 adalah materi berhak cipta (University of Minnesota / Pearson). Pastikan Anda memiliki lisensi penggunaan tes sebelum memakai atau mendistribusikan aplikasi ini.
