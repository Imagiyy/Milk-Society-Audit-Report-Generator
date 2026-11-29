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

```bash
./gradlew verifyBilingualResources :core:model:test :core:ui:testDebugUnitTest :core:data:testDebugUnitTest :feature:society:testDebugUnitTest :app:assembleDebug
```
