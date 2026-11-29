# Milk Society Audit Report Generator (MPCS)

Offline-first, fully bilingual (Tamil + English) Android app that generates the complete annual audit report of a Tamil Nadu Primary Milk Producers' Cooperative Society (MPCS) from year-total inputs.

## Architecture & Module Layout

- `:core:model` — Pure Kotlin JVM module (`Money`, `Litres`, `BasisPoints`, `BilingualText`, `AccountingAssumptions`, `GeneratedGlossary`, domain & result types). Zero Android dependencies.
- `:core:engine` — Pure Kotlin JVM accounting engine (data-driven posting table, Schedules 1–8, R&C, Trading, P&L, Balance Sheet, Union reconciliation, CheckEngine). Zero Android dependencies.
- `:core:data` — Room SQLite persistence (exported schemas in `core/data/schemas/`), repositories, `.msar` zipped-JSON backup/restore, rolling backups, integrity checks.
- `:core:export` — Android `PdfDocument` (embedded static Noto Sans Tamil + Noto Sans) and Excel `.xlsx` renderers consuming `AuditResult` only.
- `:core:ui` — Material 3 theme, bundled Noto fonts, `glossary.csv`-generated bilingual resources (`values/` & `values-ta/`), adaptive Tamil-safe Compose components, top-bar `த | EN | த+EN` switcher.
- `:feature:*` — `society`, `opening`, `milk`, `daybook`, `bank`, `union`, `schedules`, `statements`, `checks`, `report`.
- `:app` — Navigation, Hilt DI root, first-run language onboarding, and Settings/Assumptions.

## Key Domain Specifications

- **Monetary Precision:** All currency values are stored as integer paise (`Long`) and computed with `BigDecimal` scale 2 (`RoundingMode.HALF_UP`).
- **Schedule 6 Percentage Scale:** Percentages in `Schedule6Row.valueScaled` (when `mode == PERCENT`) are stored in **basis points** (`BasisPoints`: `100 bps = 1.00%`, `10_000 bps = 100.00%`, precision `0.01%`). No profit-division rates are hard-coded in production code.
- **Mapping Rule:** Day Book, Bank, and Union entries store `category + headId`; target schedule and column are resolved by `PostingRuleTable`. Only `"Others"` (and payment-returned reversal) entries persist explicit mapping overrides.
- **Bilingual Glossary:** `glossary/glossary.csv` is the single source of truth for statement/schedule/head labels (`./gradlew generateGlossaryResources verifyBilingualResources`).

## Build & Verification

Ensure `JAVA_HOME` points to a full JDK 25 installation containing `javac` (not a headless JRE-only runtime):

```bash
./gradlew :core:model:test :core:data:testDebugUnitTest verifyBilingualResources :app:assembleDebug
```

