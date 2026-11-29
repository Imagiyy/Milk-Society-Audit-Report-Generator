# Milk Society Audit Report Generator (MPCS)

Offline-first, fully bilingual (Tamil + English) Android app that generates the complete annual audit report of a Tamil Nadu Primary Milk Producers' Cooperative Society (MPCS) from year-total inputs.

## Architecture & Module Layout

- `:core:model` — Pure Kotlin JVM module (`Money`, `Litres`, `BasisPoints`, `BilingualText`, `AccountingAssumptions`, `GeneratedGlossary`, domain & result types). Zero Android dependencies.
- `:core:engine` — Pure Kotlin JVM accounting engine (data-driven posting table, Schedules 1–8, R&C, Trading, P&L, Balance Sheet, Union reconciliation, CheckEngine). Zero Android dependencies.
- `:core:data` — Room SQLite persistence (exported schemas in `core/data/schemas/`), repositories, `.msar` zipped-JSON backup/restore, rolling backups, integrity checks.
- `:core:export` — Android `PdfDocument` (embedded static Noto Sans Tamil + Noto Sans) and Excel `.xlsx` renderers consuming `AuditResult` only.
- `:core:ui` — Material 3 theme, bundled Noto fonts (SIL OFL 1.1), `glossary.csv`-generated bilingual resources (`values/` & `values-ta/`), adaptive Tamil-safe Compose components, top-bar `த | EN | த+EN` switcher.
- `:feature:*` — `society`, `opening`, `milk`, `daybook`, `bank`, `union`, `schedules`, `statements`, `checks`, `report`.
- `:app` — Navigation, Hilt DI root, first-run language onboarding, and Settings/Assumptions.

## Toolchain & JDK / AGP Compatibility

- **Gradle:** `9.6.1` (wrapper jar & properties committed in `gradle/wrapper/`)
- **Android Gradle Plugin:** `9.5.0` (built-in Kotlin enabled, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`)
- **Kotlin / KSP:** `2.2.10` / `2.3.12`
- **JDK:** Compatible with **JDK 17–25** (bytecode target JVM 17). If Gradle is invoked from a JRE-only runtime lacking `javac`, the root `build.gradle.kts` automatically configures Gradle Java Toolchains to locate a full JDK matching the running Java version (no manual `JAVA_HOME` export needed).

## Key Domain & Security Specifications

- **Monetary Precision:** All currency values are stored as integer paise (`Long`) and computed with `BigDecimal` scale 2 (`RoundingMode.HALF_UP`).
- **Schedule 6 Percentage Scale:** Percentages in `Schedule6Row.valueScaled` (when `mode == PERCENT`) are stored in **basis points** (`BasisPoints`: `100 bps = 1.00%`, `10_000 bps = 100.00%`, precision `0.01%`). No profit-division rates are hard-coded in production code.
- **Mapping Rule:** Day Book, Bank, and Union entries store `category + headId`; target schedule and column are resolved by `PostingRuleTable`. Only `"Others"` (and payment-returned reversal) entries persist explicit mapping overrides.
- **Bilingual Glossary:** `glossary/glossary.csv` is the single source of truth for statement/schedule/head labels (`./gradlew generateGlossaryResources verifyBilingualResources`); all entries start with `reviewed=false` awaiting domain auditor approval.
- **Security & Restore Roadmap (Phases 5–6):** App Lock PIN storage will use salted slow key derivation (PBKDF2-HMAC-SHA256) with Android Keystore key wrapping for local DB/backup encryption, and `.msar` restore will require explicit user confirmation before overwriting an existing society-year after validating schema compatibility.
- **Font Licensing:** Embedded Noto Sans Tamil and Noto Sans TTF fonts are licensed under the **SIL Open Font License 1.1** (`licenses/OFL-Noto-Fonts.txt` and `licenses/NOTICES.md`, also viewable in-app under Settings → Font & Open Source Licenses).

## Build & Verification

Gradle memory and worker caps are configured in `gradle.properties` (`org.gradle.jvmargs=-Xmx2g`, `kotlin.daemon.jvmargs=-Xmx1g`, `org.gradle.workers.max=2`) so builds stay safe on 16 GB developer machines without starving the OS.

### Fast JVM & Robolectric Checks (No Emulator Required)

```bash
./gradlew verifyBilingualResources :core:model:test :core:engine:test :core:export:testDebugUnitTest testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin
```

### Low-Resource Emulator Setup & UI Instrumentation Tests

To run `:app:connectedDebugAndroidTest` without freezing the host machine, create a lightweight `x86_64` API 34 AVD capped at **2 GB RAM** and **2 CPU cores** (if Android SDK `cmdline-tools` is not yet installed, install *Android SDK Command-line Tools* via Android Studio SDK Manager, or adjust `~/.android/avd/<AVD>.avd/config.ini` directly):

```bash
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"

# 1. Create low-resource x86_64 AVD (requires cmdline-tools; use "google_apis" if installed, or "google_apis_playstore")
"$SDK/cmdline-tools/latest/bin/avdmanager" create avd \
  -n MPCS_LowMem_API34 \
  -k "system-images;android-34;google_apis_playstore;x86_64" \
  -d pixel_6 --force

# 2. Enforce 2 GB RAM, 2 CPU cores, and 1080x2400 phone sizing in config.ini
cat >> "$HOME/.android/avd/MPCS_LowMem_API34.avd/config.ini" <<'EOF'
hw.ramSize=2048
hw.cpu.ncore=2
vm.heapSize=256
EOF

# 3. Boot headless/low-overhead (software GPU, no audio, no snapshot bloat)
"$SDK/emulator/emulator" -avd MPCS_LowMem_API34 \
  -memory 2048 -cores 2 -no-snapshot -no-audio -gpu swiftshader_indirect &

"$SDK/platform-tools/adb" wait-for-device
./gradlew :app:connectedDebugAndroidTest
```

If an existing AVD (such as `Pixel_8_API_34`) is already present in `~/.android/avd/`, verify `hw.ramSize = 2048` and `hw.cpu.ncore = 2` in its `config.ini` and pass `-memory 2048 -cores 2 -no-snapshot -no-audio -gpu swiftshader_indirect` on launch.

### Running Instrumentation Tests on a Physical Android Device (USB)

1. Enable **Developer Options** and **USB Debugging** on the Android phone/tablet and connect via USB.
2. Verify ADB authorization (`device`, not `unauthorized` or `offline`):

```bash
adb devices -l
```

3. Run a single suite or all instrumentation tests directly on the USB device (skipping emulator overhead):

```bash
./gradlew :app:connectedDebugAndroidTest
# Or target one test class (e.g. Phase3BFlowTest):
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mpcs.audit.Phase3BFlowTest
```
