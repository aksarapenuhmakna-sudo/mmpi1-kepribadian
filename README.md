# MMPI-1 Kepribadian (Android, offline)

Aplikasi skoring MMPI-1 untuk Android. Berjalan sepenuhnya offline: manifest tidak memiliki izin INTERNET, dan semua data (butir, norma, kunci skala, teks interpretasi) sudah tertanam di aplikasi.

## Fitur
- Identitas klien (nama, usia, pendidikan, jenis kelamin).
- 566 butir dengan pilihan YA / TIDAK, dan tombol Sebelumnya, Berikutnya, Lewati.
- Jawaban disimpan otomatis setiap kali diubah, sehingga tes bisa dilanjutkan setelah aplikasi ditutup.
- Hasil: skala validitas (?/P, L, F, K), profil T-skor 10 skala klinis (grafik), interpretasi per skala, dan bagikan teks ringkasan.
- Riwayat tes tersimpan di perangkat, dengan opsi hapus.

## Cara membangun APK
1. Buka folder ini di Android Studio (Koala atau lebih baru, JDK 17).
2. Jika Android Studio meminta Gradle wrapper, jalankan `gradle wrapper --gradle-version 8.9` di folder ini, lalu Sync.
3. Run, atau `./gradlew assembleDebug`. Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

## Sumber data dan verifikasi
- `engine/MmpiData.kt` berisi data dari `79318fe2-11Software_Skoring_MMPI.xlsx` (sheet Test, Hasil, Norma).
- Dicocokkan otomatis dengan workbook: 566 teks butir, kunci YA/TIDAK 13 skala, tabel koreksi K, seluruh tabel norma laki-laki dan perempuan (131 baris), dan aturan interpretasi.
- Mesin `Mmpi1Engine` diuji dengan 400 profil acak (5.600 pemeriksaan skala) terhadap perhitungan ulang workbook di LibreOffice. Hasilnya identik, kecuali satu hal: teks default skala K di workbook menulis "strenght", aplikasi menulis "strength".
- Harness uji: `verify/VerifyMain.kt`.

## Catatan
- Aplikasi tidak memiliki status jawaban ganda (kolom "Error" di workbook). Setiap butir hanya bisa YA, TIDAK, atau kosong.
- Butir dan norma MMPI-1 adalah materi berhak cipta (University of Minnesota / Pearson). Pastikan lisensi penggunaan tes sudah dimiliki.
- Hasil adalah alat bantu. Interpretasi wajib dilakukan oleh psikolog atau tenaga profesional yang berwenang.
