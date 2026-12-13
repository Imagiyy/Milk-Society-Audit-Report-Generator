# Milk Society Audit Report Generator (MPCS)

Offline-first, fully bilingual (Tamil + English) Android app that generates the complete annual audit report of a Tamil Nadu Primary Milk Producers' Cooperative Society (MPCS) from year-total inputs.

> **Latest Release (`v1.6.0`):** Download Android APKs, Windows `.exe` Setup Wizards, and Linux `.deb`/`.tar.gz` builds from [GitHub Releases](https://github.com/Imagiyy/Milk-Society-Audit-Report-Generator/releases/tag/v1.6.0).

## Architecture & Module Layout

- `:core:model` — Pure Kotlin JVM module (`Money`, `Litres`, `BasisPoints`, `BilingualText`, `AccountingAssumptions`, `GeneratedGlossary`, domain & result types). Zero Android dependencies.
- `:core:engine` — Pure Kotlin JVM accounting engine (data-driven `PostingRuleTable`, Schedules 1–8, R&C, Trading, P&L, Balance Sheet, Union reconciliation, `CheckEngine`). Zero Android dependencies.
- `:core:data` — Room SQLite persistence (exported schemas v1–v3 in `core/data/schemas/`), repositories, encrypted/portable `.msar` backup/restore, Keystore PIN security, rolling local backups, year-end close & carry-forward, `PRAGMA quick_check` integrity checks.
- `:core:export` — Android `PdfDocument` (embedded static Noto Sans Tamil + Noto Sans) and Excel `.xlsx` renderers supporting both **Full Report** and **individual statement/schedule/Union sheet** exports, consuming `AuditResult` only.
- `:core:ui` — Material 3 theme, bundled Noto fonts (SIL OFL 1.1), `glossary.csv`-generated bilingual resources (`values/` & `values-ta/`), adaptive Tamil-safe Compose components, top-bar `த | EN | த+EN` switcher, and per-screen bilingual `?` help guides.
- `:feature:*` — `society`, `opening`, `milk`, `daybook`, `bank`, `union`, `schedules`, `statements`, `checks`, `report`.
- `:app` — Navigation, Hilt DI root, App Lock gate (PIN + Biometric + timeout + `FLAG_SECURE`), first-run language onboarding, and Settings/Assumptions.

Documentation:
- Posting rules reference: [posting_rules.md](posting_rules.md)
- Accounting invariants & open assumptions: [ACCOUNTING_NOTES.md](ACCOUNTING_NOTES.md)
- Specification traceability matrix (Sections 1–16 & 3A): [TRACEABILITY.md](TRACEABILITY.md)
- Golden TPD 728 accountant review table: [GOLDEN_TPD728_REVIEW.md](GOLDEN_TPD728_REVIEW.md)

## Toolchain & JDK / AGP Compatibility

- **Gradle:** `9.6.1` (wrapper jar & properties committed in `gradle/wrapper/`)
- **Android Gradle Plugin:** `9.5.0` (built-in Kotlin enabled, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **Kotlin / KSP:** `2.2.10` / `2.3.12`
- **JDK:** Compatible with **JDK 17–25** (bytecode target JVM 17). If Gradle is invoked from a JRE-only runtime lacking `javac`, the root `build.gradle.kts` automatically configures Gradle Java Toolchains to locate a full JDK matching the running Java version (no manual `JAVA_HOME` export needed).

## Security, Privacy & Backup Architecture

- **Cloud & Device Transfer Exclusion:** `android:allowBackup="false"`, `android:dataExtractionRules="@xml/data_extraction_rules"` (API 31+), and `android:fullBackupContent="@xml/backup_rules"` exclude Room databases, `rolling_backups/`, `files/`, and `shared_pref/` from Android Auto Backup and D2D transfer.
- **App Lock PIN Storage:** 4–8 digit PINs are salted (16-byte `SecureRandom`) and derived with `PBKDF2WithHmacSHA256` (`120,000` iterations, constant-time `MessageDigest.isEqual`). The hash record is wrapped using **Android Keystore** AES-256-GCM (`mpcs_audit_pin_wrap_v1`). Production builds have **no JVM/plaintext fallback** — if device Keystore wrapping fails, PIN creation is refused cleanly with an error. Optional platform `BiometricPrompt` (API 28+) and background lock timeout (`0s`/`30s`/`2m`/`5m`) protect re-entry.
- **Hide Contents in Recents (`FLAG_SECURE`):** Controlled by `WindowManager.LayoutParams.FLAG_SECURE`. Defaults **ON** in release builds (`!FLAG_DEBUGGABLE`) and **OFF** in debug/`androidTest` builds so local debugging/screenshots remain captureable; user toggles in **Settings → Security & Privacy** override permanently.
- **Portable `.msar` Archives & Encryption:**
  - Supports password-encrypted `.msar` archives (`MSARENC1` header v1: PBKDF2-HMAC-SHA256 `120,000` iterations + 16-byte salt + 12-byte IV + AES-256-GCM with full header AAD verification) alongside plain `.msar` zip archives.
  - Password encryption defaults **ON** when App Lock is enabled during export. Importing validates schema compatibility (`schemaVersion`) and prompts before overwriting an existing `(societyCode, yearLabel)`.
  - Up to **5 rolling local backups** are retained in app-private storage (`filesDir/rolling_backups/`). When App Lock is enabled, rolling backups are encrypted using Android Keystore AES-256-GCM (`MSARKS01`).
- **Ephemeral Report Exports:** Exported PDF/XLSX files are written exclusively to `cacheDir/reports/`, shared individually via `FileProvider`, and pruned automatically after 24 hours on app launch.
- **Year-End Close & Reopen Guard:** Closing year `N` runs all 10 validation checks (blocking if any fail), locks `N`, saves a rolling backup, carries forward all closing balances and 8 prior comparative statements to `N+1` (with diff preview if reopened & re-closed). Reopening a closed year `N` requires confirmation and is blocked if its carried-forward successor `N+1` is `CLOSED`.
- **Logging & Font Licensing:** Production code never logs financial figures or credentials. Noto Sans Tamil and Noto Sans fonts follow **SIL Open Font License 1.1** (`licenses/OFL-Noto-Fonts.txt`, `licenses/NOTICES.md`, viewable in Settings).

## Build & Verification

Gradle memory and worker caps are configured in `gradle.properties` (`org.gradle.jvmargs=-Xmx2g`, `kotlin.daemon.jvmargs=-Xmx1g`, `org.gradle.workers.max=2`) so builds stay safe on 16 GB machines.

### Fast JVM & Robolectric Tests (No Emulator Required)

```bash
./gradlew verifyBilingualResources test testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin :app:assembleRelease
```

### Build Debug APK & Install Over USB

1. Connect the Android phone with **Developer Options → USB Debugging** enabled and verify ADB sees `device`:
   ```bash
   ./gradlew :app:assembleDebug
   adb devices -l
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   *(Output APK path: `app/build/outputs/apk/debug/app-debug.apk`)*

### Release Signing Instructions & Keystore Backup (Never Commit Keys)

Release builds enable R8 code shrinking (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and keep rules in `app/proguard-rules.pro` (`app/build/outputs/mapping/release/mapping.txt`). `local.properties` and any keystore files (`*.jks`, `*.keystore`) are git-ignored and **must never be committed to Git**.

1. Generate a local release keystore **outside** the repository directory:
   ```bash
   keytool -genkeypair -v -keystore ~/mpcs-release-key.jks \
     -alias mpcs_release -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Back up the keystore immediately (mandatory before distributing APKs):**
   - Android permanently rejects app updates signed with a different key. Losing `mpcs-release-key.jks` or its passwords means existing users cannot upgrade in-place without uninstalling (which destroys local app-private audit databases and local rolling backups!).
   - Store a copy of `~/mpcs-release-key.jks`, the SHA-256 certificate fingerprint (`keytool -list -v -keystore ~/mpcs-release-key.jks`), keystore password, key alias (`mpcs_release`), and key password in **two separate offline/secure locations**:
     1. An encrypted password manager (attachment + credentials entry).
     2. An offline encrypted USB drive / hardware backup vault stored separately from your development laptop.
   - Verify permissions on Linux (`chmod 600 ~/mpcs-release-key.jks`) and never place `.jks` or password files inside the project tree or CI secrets for a shared/public repo.
3. Assemble the unsigned release APK:
   ```bash
   ./gradlew :app:assembleRelease
   ```
4. Align and sign using Android SDK `apksigner`:
   ```bash
   SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
   BUILD_TOOLS="$(ls -d "$SDK"/build-tools/* | sort -V | tail -n 1)"
   "$BUILD_TOOLS/zipalign" -p -f -v 4 \
     app/build/outputs/apk/release/app-release-unsigned.apk \
     app/build/outputs/apk/release/app-release-aligned.apk
   "$BUILD_TOOLS/apksigner" sign \
     --ks ~/mpcs-release-key.jks --ks-key-alias mpcs_release \
     --out app/build/outputs/apk/release/app-release-signed.apk \
     app/build/outputs/apk/release/app-release-aligned.apk
   "$BUILD_TOOLS/apksigner" verify --verbose app/build/outputs/apk/release/app-release-signed.apk
   adb install -r app/build/outputs/apk/release/app-release-signed.apk
   ```

### Performance Traces (Phone Measurement Guide)

- `AuditApplication` emits system trace section `mpcs:app.startup_checks` (plus `mpcs:AuditApplication.onCreate`).
- `AuditWorkspaceUseCases.observeLiveAudit` emits `mpcs:AuditEngine.compute` around background engine recomputation (and records non-financial millisecond latency in `lastRecomputeElapsedMs`).
- **What to measure on a physical phone:**
  1. Capture a system trace (`perfetto` / Android Studio System Trace or `adb shell perfetto`) covering cold launch + editing a Day Book/Union row with a full society year:
     - Check cold launch TTID (`Displayed com.mpcs.audit/.MainActivity`), `mpcs:app.startup_checks` duration (`PRAGMA quick_check` + cache prune), and `mpcs:AuditEngine.compute` slice duration (target `< 300 ms`).
  2. Scroll long Day Book / Schedules tables and verify no main-thread frame drops (`Choreographer#doFrame > 16.6ms`) during debounced background recompute.

### Physical Android Device Testing (USB) & Release Smoke Checklist

See [DEVICE_TEST_CHECKLIST.md](DEVICE_TEST_CHECKLIST.md) for the complete step-by-step phone verification protocol and Pass/Fail log, [ACCOUNTANT_REVIEW.md](ACCOUNTANT_REVIEW.md) for bilingual cooperative auditor sign-off questions (`Q1–Q12`), and [REAL_DATA_COMPARISON.md](REAL_DATA_COMPARISON.md) for line-by-line reconciliation against a signed audit report.

- **Ready-to-import fake sample society (pass-all-checks):**
  ```bash
  adb push samples/SAMPLE_000_Demo_Society_2024-25.msar /sdcard/Download/
  ```
  Then open the Societies screen → **Import .msar Backup** → select `SAMPLE_000_Demo_Society_2024-25.msar` (`DEMO 000`, `2024-25`).

1. Connect phone with **USB Debugging** enabled (`adb devices -l` shows `device`).
2. Run the 5 split Phase 3B tests (replacing or complementing emulator runs):
   ```bash
   ./gradlew :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.class=com.mpcs.audit.Phase3BFlowTest
   adb pull /data/local/tmp/mpcs_screens ./device_screenshots/
   ```
3. **Release APK Smoke-Test Checklist (on signed release build installed on phone):**
   - Install `app-release-signed.apk` (`adb install -r app-release-signed.apk`) and confirm clean cold launch.
   - Complete language onboarding (`த | EN | த+EN`), verify `?` Help dialog opens in Tamil and English on every screen.
   - Verify App Lock: configure PIN in **Settings → Security & Privacy**, background the app past the chosen timeout, return -> **App Lock gate** blocks UI; verify **Recents** switcher masks content (`FLAG_SECURE` ON by default in release); test Biometric unlock if enrolled.
   - Create society + year, enter sample Milk/Day Book/Bank/Union entries -> verify live Check badge updates cleanly and all 10 checks pass.
   - Export **Full Report** + individual **Balance Sheet / Schedule 6 / Union** PDF & `.xlsx` -> inspect Tamil conjuncts (`ஸ்ரீ`, `க்ஷ`) in PDF viewer and live formulas in spreadsheet app.
   - Export password-encrypted `.msar`, uninstall/reinstall or switch society, test wrong password error, then restore with right password.
   - Close year `2024-25`, verify `2025-26` carries forward all balances cleanly passing Check #7; attempt reopening `2024-25` while `2025-26` is closed (blocked cleanly).

### Low-Resource Emulator Setup (Optional)

If running `:app:connectedDebugAndroidTest` on an AVD instead of USB hardware, cap RAM at **2 GB** and **2 cores** with software rendering:

```bash
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
"$SDK/cmdline-tools/latest/bin/avdmanager" create avd \
  -n MPCS_LowMem_API34 -k "system-images;android-34;google_apis_playstore;x86_64" -d pixel_6 --force
cat >> "$HOME/.android/avd/MPCS_LowMem_API34.avd/config.ini" <<'EOF'
hw.ramSize=2048
hw.cpu.ncore=2
vm.heapSize=256
EOF
"$SDK/emulator/emulator" -avd MPCS_LowMem_API34 -memory 2048 -cores 2 -no-snapshot -no-audio -gpu swiftshader_indirect &
```
