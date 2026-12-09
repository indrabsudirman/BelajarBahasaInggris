# AGENTS.md — Belajar Bahasa Inggris

Panduan singkat untuk agent/AI (dan manusia) yang bekerja di repo ini.
Ditulis dalam Bahasa Indonesia karena seluruh komentar kode memakai Bahasa Indonesia.

## Ringkasan proyek

Aplikasi Android native (Java) untuk belajar 16 tenses Bahasa Inggris.
Sudah live di Google Play: <https://play.google.com/store/apps/details?id=id.indrasudirman.belajarbahasainggris>

- Package / applicationId: `id.indrasudirman.belajarbahasainggris`
- minSdk **23**, compileSdk **36**, targetSdk **36** (Android 16)
- versionCode **7**, versionName **1.6**
- Satu module Gradle: `:app`, tanpa Kotlin, tanpa library arsitektur (no MVVM/Room/DI)
- Semua konten materi masih hardcoded di layout XML + array di Java

## Build & tooling

| Item | Nilai |
|---|---|
| Android Gradle Plugin | 9.1.0 (`build.gradle` root, style `buildscript`) |
| Gradle wrapper | 9.3.1 (`gradle/wrapper/gradle-wrapper.properties`) |
| Java source/target | 17 (JDK yang dipakai di mesin dev: 24) |
| Repositori | `google()`, `mavenCentral()`, `jitpack.io` |
| View binding | aktif (`buildFeatures { viewBinding true }`) |
| BuildConfig | aktif |

Perintah penting (jalankan dari root repo):

```bash
# Debug APK
env -u ANDROID_SDK_ROOT ./gradlew :app:assembleDebug

# Release AAB (butuh keystore, lihat bagian Gotcha)
env -u ANDROID_SDK_ROOT ./gradlew :app:bundleRelease

# Lint (harus 0 error sebelum kirim ke Play)
env -u ANDROID_SDK_ROOT ./gradlew :app:lintDebug

# Install ke device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Gotcha environment

1. **Konflik SDK path.** Mesin ini mengekspor `ANDROID_HOME` dan `ANDROID_SDK_ROOT`
   ke folder berbeda, sehingga Gradle gagal dengan error
   "Several environment variables and/or system properties contain different paths to the SDK".
   Solusi: `env -u ANDROID_SDK_ROOT ./gradlew ...` atau samakan kedua variabel.
2. **`local.properties` tidak ada** (gitignored). Build mengandalkan `ANDROID_HOME`.
3. **Keystore release gitignored** (`app/key-store-belajar-bahasa-inggris.jks`).
   File ini ada di mesin dev tapi tidak ikut repo, jadi `assembleRelease`/`bundleRelease`
   gagal di clone baru. Alias `keyBelajarBahasaInggris`, SHA-256
   `97:8D:EA:2D:8C:37:76:7B:3A:AC:E7:7C:1E:67:42:F0:BA:D6:38:A5:04:8F:F0:89:1F:78:93:D8:79:E8:59:1C`.
   Password/alias masih hardcoded di `app/build.gradle` (lihat Tech debt).
4. `android.enableJetifier=true` masih dipakai (deprecated, akan dihapus di AGP 10);
   jangan dimatikan tanpa mengecek dependency lama (ShowcaseView, uCrop, dll).
5. Build output lama: `app/release/app-release.aab` ikut ter-commit (artefak, bukan source).

## Struktur direktori

```
app/src/main/java/id/indrasudirman/belajarbahasainggris/
├── SplashScreen.java            # launcher (custom splash + Thread delay 3.5s)
├── MainMenu.java                # grid 16 tense, auto-login "device@local.app", gating score
├── AccountActivity.java         # profil, skor, ganti foto (ViewBinding)
├── ChangeImageProfileActivity.java  # helper kamera/galeri + uCrop
├── <Tense>Activity.java         # 16 activity tense (SimplePast…PastFuturePerfectContinuous)
├── adapter/                     # RecyclerView + FragmentStateAdapter per tense
├── <tense>/<Tense>FragmentN.java # isi tiap tab (materi + kuis drag/drop)
├── model/                       # EnglishList, User
├── sqlite/SQLiteHelper.java     # tabel Users: nama, email, salt, password, photo_path, score
└── utils/                       # MyScrollView, PasswordMD5WithSalt, RecyclerItemClickListener

app/src/main/res/
├── layout/                      # 19 activity_*.xml + ~100 fragment_*.xml
├── layout-large/, layout-xlarge/# override untuk tablet
├── menu/, drawable*/, anim/, values/, xml/file_paths.xml
```

## Alur aplikasi

1. `SplashScreen` (launcher) → tunggu 3,5 detik → `MainMenu`.
2. `MainMenu` otomatis membuat/memakai user `device@local.app` (login/register sudah dihapus
   di versi 1.5) lalu menyimpan email ke SharedPreferences `sharedPrefLogin`.
3. Grid 16 tense. Tense ke-N hanya bisa dibuka kalau `score >= posisi` (skor disimpan
   sebagai TEXT di SQLite, dibaca dengan `Integer.parseInt`).
4. Tiap `<Tense>Activity`: `ViewPager2` (input user dimatikan) + `TabLayout` + FAB next;
   tab terakhir berisi kuis, jawaban benar menaikkan skor lewat `SQLiteHelper`.
5. `AccountActivity`: tampilkan skor + checklist, ganti foto profil.

## Konvensi kode

- Java 8-style lambda boleh dipakai (source/target 17), tidak ada Kotlin.
- Nama activity/layout/fragment mengikuti pola `<Tense>Activity`, `activity_<tense>.xml`,
  `<Tense>Fragment<N>`. Ikuti pola ini kalau menambah tense/materi.
- `AccountActivity` memakai ViewBinding; activity lain `findViewById`.
- Teks UI masih hardcoded di XML (Indonesia + Inggris). Jangan refactor besar ke `strings.xml`
  kecuali diminta.
- Query SQLite memakai `getColumnIndexOrThrow` (sudah diperbaiki dari `getColumnIndex`
  agar lint bersih dan tidak ada nilai -1).
- Jangan menambah override `onBackPressed()` baru. Target 36 memakai predictive back —
  pakai `getOnBackPressedDispatcher().addCallback(...)` seperti di `MainMenu`/`AccountActivity`.

## Catatan kompatibilitas API 36 (Android 16)

Perubahan yang relevan untuk app ini (target 36):

1. **Predictive back aktif default** dan `onBackPressed()` **tidak dipanggil lagi** di
   Android 16. Sudah dimigrasikan ke `OnBackPressedCallback` di `MainMenu` dan
   `AccountActivity` (perilaku: tekan back 2x untuk keluar).
2. **Edge-to-edge dipaksa**, opt-out (`windowOptOutEdgeToEdgeEnforcement`) diabaikan.
   Root layout `activity_main_menu.xml` sudah `fitsSystemWindows="true"`; layout tense
   belum menangani insets — cek di device saat testing (TabLayout bisa tertutup status bar).
3. **Orientasi/resizability diabaikan di layar sw >= 600dp.** 20 activity masih
   `android:screenOrientation="portrait"`; di tablet/foldable layar akan mengikuti device.
   Layout `layout-xlarge/` hanya ada untuk main menu, jadi tampilan tablet perlu diverifikasi.
4. **Scoped storage:** foto profil disimpan via MediaStore (`RELATIVE_PATH Pictures/<app>`)
   dan dibaca kembali dengan query MediaStore, bukan path file langsung.
   Permission `WRITE_EXTERNAL_STORAGE` dibatasi `maxSdkVersion="28"` dan hanya diminta
   di API <= 28. Jangan menambah permission storage global lagi.
5. **Package visibility:** manifest punya `<queries>` untuk `IMAGE_CAPTURE`, dibutuhkan
   agar `resolveActivity()` intent kamera tidak null di Android 11+.
6. `elegantTextHeight` diabaikan di target 36 (tidak dipakai di sini).
7. 16 KB page size **tidak relevan** — app tidak punya native library.

## Testing

- Tidak ada unit test yang berarti. `app/src/androidTest/.../ExampleInstrumentedTest.java`
  hanya template.
- **Testing build wajib pakai device fisik milik owner.** Jangan jalankan install/uji
  otomatis tanpa meminta owner mencolok device lebih dulu (tanyakan, lalu tunggu).
- Checklist manual setelah install debug APK:
  1. Splash → MainMenu tampil, tidak ada konten tertutup status bar.
  2. Tap tense ke-2 sebelum skor cukup → muncul Toast "harus menyelesaikan pembelajaran sebelumnya".
  3. Selesaikan kuis satu tense → skor naik, tense berikutnya terbuka, checklist di profil terisi.
  4. Profil → ganti foto via kamera dan galeri → foto tampil; tutup app, buka lagi → foto tetap tampil.
  5. Back 2x di MainMenu/Profil → keluar ke home (predictive back).
  6. Rotate device / tablet: cek layout tetap terpakai (target 36 mengabaikan portrait lock di sw>=600dp).
- Perintah device: `adb devices`, `adb install -r ...`, `adb logcat -s AndroidRuntime`.

## Checklist rilis ke Play Store

1. Naikkan `versionCode` (dan `versionName`) di `app/build.gradle`.
2. `./gradlew :app:lintDebug` → 0 error (warning masih banyak, tidak memblokir).
3. `./gradlew :app:bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`.
4. Pastikan keystore release tersedia dan sama dengan yang dipakai versi sebelumnya.
5. Upload ke Internal testing dulu, jalankan checklist manual, baru promote ke production.
6. Play mewajibkan target API terbaru; per Desember 2026 target minimum adalah **API 36**.

## Known issues / tech debt

- Credential keystore hardcoded di `app/build.gradle` — sebaiknya pindah ke
  `local.properties`/environment variable.
- Banyak warning lint: `HardcodedText` (452), `DefaultLocale` (206), `RtlHardcoded` (129),
  `UnusedResources` (67), `LockedOrientationActivity` (20).
- Dependency cukup tua: AppCompat 1.6.1, Material 1.11.0, core 1.9.0 (transitif),
  `androidx.legacy:legacy-support-v4` masih dipakai padahal tidak diperlukan.
- Custom splash (`SplashScreen` + `Thread.sleep`) memunculkan double splash di Android 12+
  dan bukan praktik yang dianjurkan; kandidat refactor ke SplashScreen API.
- `SQLiteHelper.onUpgrade` melakukan DROP TABLE (data user/skor hilang saat versi DB naik).
- Pola `MainMenu` (16 blok `if (position == n)`) sangat repetitif; kandidat refactor
  ke map/array `Class<?>` kalau ada perubahan besar.
- File `f` (dump `git config`) dan `kode_warna.txt` ter-commit dan tidak dipakai kode —
  jangan hapus tanpa konfirmasi owner.

## Aturan untuk agent

- Jangan ubah `applicationId`, nama tabel/kolom SQLite, atau skema SharedPreferences
  tanpa migrasi — akan merusak data pengguna yang sudah install.
- Jangan menaikkan `minSdk` tanpa persetujuan owner.
- Perubahan yang menyentuh build/test wajib dilaporkan beserta perintah yang dijalankan
  dan hasilnya (`BUILD SUCCESSFUL`, jumlah error lint, dll).
- Untuk perubahan UI, minta owner mencolok device dan verifikasi manual dulu sebelum
  build release/AAB.
