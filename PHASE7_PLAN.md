# Phase 7 Architecture & Delivery Plan — Windows Desktop App & Release Distribution (`PHASE7_PLAN.md`)

**Status:** `Phase 7A` accepted with changes. **Approved now: `7B.0` (isolated Tamil PDF + `.xlsx` Proof-of-Concept module only).** Do **not** start `7B.1–7B.3`, do **not** change any existing Android code, do **not** create any public repo, do **not** add GitHub Actions secrets, and do **not** boot an emulator.

---

## 1. Scope Understanding & Architectural Recommendation (Compose Desktop vs. WebView2 "Lite")

### What Phase 7 Covers
Phase 7 extends the verified offline-first Android audit application to Windows Desktop while preserving:
- Identical integer-paisa (`Money`) cooperative accounting results (`R&C`, `Schedules 1–8`, `Union`, `Trading`, `Profit & Loss`, `Balance Sheet`, and `Checks 1–10`).
- Seamless two-way file portability via `.msar` (`PortableAuditBundle`, supporting unencrypted Zip, `MSARENC1` password AES-256-GCM, and local machine-bound rolling backups).
- Crisp bilingual Tamil (`Noto Sans Tamil`) + English (`Noto Sans`) screen rendering, PDF export, and formula-live `.xlsx` export.
- Strict offline privacy (`zero` network permissions on Android, private source repository, separated binary-only public distribution).

### Recommendation on WebView2 "Lite": **Do NOT Build It**
I **strongly agree** with your view: **build one Windows application using Compose Multiplatform for Desktop (`Kotlin/JVM + Skiko`), and skip the WebView2/JavaScript "Lite" version completely.**

| Factor | Single Compose Desktop App (Recommended) | Separate WebView2 + JS "Lite" App |
|---|---|---|
| **Accounting Parity** | **Exact 100% single source of truth** — runs the exact Kotlin `:core:engine` (`AuditEngine`, `PostingRuleTable`, `ScheduleBuilder`, `StatementBuilder`, `CheckEngine`). | **High audit-drift risk** — re-implementing `HALF_UP` `BigDecimal` splits, Check #1–#10, and carry-forward netting in JavaScript invites silent ₹0.01–₹1,000+ divergences between phone and PC. |
| **Maintenance & Bilingual Parity** | Reuses `GeneratedGlossary` (`181` terms) and resource key generation from `values/` & `values-ta/` (`verifyBilingualResources`). | Requires maintaining and syncing a second translation bundle, Tamil numeral normalizer, and Tanglish search engine in JS. |
| **Offline & Security** | Zero browser runtime surface; native JVM memory/file access; runs uniformly on Windows 10/11 without Edge WebView2 version drift. | Relies on Evergreen WebView2 runtime installed on target PCs and introduces HTML/JS/IPC boilerplate (`host <-> WebView2` bridge) for `.msar`/`.xlsx`/SQLite access. |
| **Download Size** | ~65–85 MB bundled `.msi` (with trimmed `jlink` JRE — one-click offline install, no external Java required). | Smaller (~5–15 MB) only if WebView2 is pre-installed, otherwise pulls Edge WebView2 bootstrapper (~100+ MB anyway) and still needs a backend for `.msar` crypto/SQLite. |

**Conclusion:** If a "quick-entry / read-only" mode is ever wanted on desktop, expose it as a simplified window/tab inside the **same** Compose Desktop app rather than duplicating any business rules in JavaScript.

---

## 2. Module Plan, Shared Persistence & Migration Parity

### A. Module Split (Preserving Existing Android App Behavior Unchanged)

Inspection of the current Gradle modules confirms clean separation is already nearly complete:

1. **Already 100% Pure Kotlin/JVM (Zero changes needed — shared directly by Desktop & Android):**
   - `:core:model` — `Money`, `Litres`, `BasisPoints`, `NumericInputNormalizer`, `IndianNumberFormatter`, `BilingualText`, `GeneratedGlossary`, `SystemHeadSeeds`, `AccountingAssumptions`, all domain models.
   - `:core:engine` — `AuditEngine`, `PostingRuleTable`, `ScheduleBuilder`, `StatementBuilder`, `CheckEngine`, `GoldenDataset`, benchmark & property tests.

2. **Safe Refactor Needed Later (Shared JVM Logic vs. Platform Drivers — zero behavior change on Android):**
   - `:core:export` split into:
     - **Pure JVM `:core:export-common` (or `:core:export` switched to `kotlin.jvm` + thin `:core:export-android`):**
       - Moves `AuditReportDocument`, `ReportExportModels`, `XlsxAuditReportWriter` (**currently 0 Android imports!**), plus shared TTF font bytes (`noto_sans_regular.ttf`, `noto_sans_bold.ttf`, `noto_sans_tamil_regular.ttf`, `noto_sans_tamil_bold.ttf`) onto pure JVM classpath resources.
     - **Android-only `:core:export-android`:** Keeps `PdfAuditReportExporter` (`android.graphics.pdf.PdfDocument` + `StaticLayout`) and `ReportCacheStorage` (`context.cacheDir` + `FileProvider`) untouched.
     - **Desktop-only `:core:export-desktop`:** Implements Desktop PDF generation using the shared `AuditReportDocument` model (see Section 3).
   - `:core:data` split into:
     - **Pure JVM `:core:usecases` + `:core:data-core` (Phase 7B.1 — no Android changes during 7B.0):**
       - Business rules extracted behind a pure-Kotlin `AuditStoragePort` interface (see **Section 2C** below).
       - Pure JVM backup/crypto codecs (`MsarCrypto` `MSARENC1`, `PinHasher` PBKDF2, `PortableAuditBundle` ZIP codec, DTO domain mappers).
     - **Android-only `:core:data` (`android.library`):** Keeps existing Room SQLite (`AuditDatabase` v1→v3), `AndroidKeyStorePinProtector`, and rolling backup directory under `filesDir`, acting as the `RoomAuditStorage` implementation of `AuditStoragePort`.
     - **Desktop-only `:core:data-desktop`:** SQLite persistence (`DesktopSqliteAuditStorage`) + Windows DPAPI Key Protector (details below).

### C. Extracting Business Rules Behind a Storage Interface (Phase 7B.1 Plan — No Android Changes Yet)

Currently, several domain business rules live inside `AuditWorkspaceUseCases` and `AuditRepository` (`:core:data`) alongside Android Room DAOs and transactions. In **Phase 7B.1** (never touched in `7B.0`), those rules move into a pure-Kotlin JVM module behind a storage interface (`AuditStoragePort` / `AuditTransactionRunner`), with two interchangeable storage implementations (`RoomAuditStorage` on Android and `DesktopSqliteAuditStorage` on Windows):

| Rule Category | Exact Functions Moving to Pure-Kotlin Rules Module | Backing Storage Calls Needed via `AuditStoragePort` |
|---|---|---|
| **Year Close & Carry-Forward** | `previewCloseAndCarryForward`, `closeYearAndCarryForward`, `computeCarryForwardDiffs`, `nextYearLabelAndDates`, `importFromPreviousYear`, plus closing-balance mapping (`netPriorProfitAndLossOnCarryForward`, `carryForwardExtendedBsItems`, 8 comparative statement snapshots) | `runInTransaction`, `loadAuditInput`, `getYearById`, `getCarriedForwardTarget`, `upsertAuditYear`, `replaceOpeningBalances`, `replacePriorStatements` |
| **Closed-Year Lock & Reopen Guard** | `requireUnlockedYear`, `setYearStatus`, `reopenAuditYear` (`ReopenBlockedByClosedSuccessorException` when `N+1` is `CLOSED`, `YearLockedException`), `updateYearAssumptions` lock check | `getYearById`, `getCarriedForwardTarget`, `updateAuditYear` |
| **Manual Head Creation, Alias Mapping & Sch 7 Pairing** | `createManualHead` (incl. `SCH_6` `RETAINED` → automatic companion head creation in `SCH_7` via shared `conceptGroupId`), `updateHeadBilingualNames`, `deleteHeadSafely` (dependency check across 8 tables), `resolveUnmatchedOldHead` | `getHeadsForSociety`, `insertHeads`, `updateHead`, `countHeadDependencies`, `deleteHeadById`, `upsertHeadMappingAliases` |
| **Schedule 6 Cap Enforcement** | `saveSch6BaseOverride`, `saveSchedule6Row` (candidate `AuditEngine.compute` check enforcing `ΣB <= Undivided Profit O/B` → `Sch6CapExceededException`, plus dynamic Sch 7 companion creation for custom `RETAINED` rows) | `loadAuditInput`, `getYearById`, `updateAuditYear`, `upsertSchedule6Rows`, `insertHeads` |
| **Confirmations & Validation Status** | `negativePartyStatuses`, `confirmNegativeParty` (snapshot signature matching exact closing `paise`), `clearNegativePartyConfirmation`, `missingTranslationHeads` | `loadAuditInput`, `deleteConfirmationByTarget`, `upsertConfirmations` |
| **Entry & Society/Year Domain Guards** | `createSociety`, `updateSociety`, `createAuditYear` (duplicate code/label normalization, Apr 1–Mar 31 date parsing, system head seeding), `saveScalarOpeningBalance`, `upsertHeadOpeningBalance`, `saveMilkPurchase`, `saveMilkSale`, `saveDayBookEntry`, `saveBankEntry`, `saveUnionLine` (rational `0..den` split bounds), `saveScheduleDueColB`, `saveScheduleLfNumber`, `saveStockItem`, `saveFixedDeposit`, `saveManualAdjustments`, `extractAutoDayBookRows`, `resolveTraces` | CRUD operations on `societies`, `audit_years`, `heads`, and year-scoped entry tables inside `runInTransaction` |

**Same Contract Tests on Both Implementations:**
- Extract a shared pure-JVM JUnit **Storage + Business Rules Contract Test Suite (`AuditRulesContractTest`)** testing every rule above (close year blocking/success/idempotency/diff preview, reopen guard when `N+1` closed, manual head + Sch 7 pairing, Sch 6 cap exceeded, negative-party confirmation invalidation, alias resolution, delete-head block).
- Run `AuditRulesContractTest` against **both** `RoomAuditStorage` (Robolectric SQLite) and `DesktopSqliteAuditStorage` (JVM SQLite) on every build.

**Risks to the Existing Android App (and Mitigations for 7B.1):**
1. **Room Transaction + Reactive `Flow` Invalidation Coupling:** Room's `db.withTransaction { ... }` coordinates with SQLite `InvalidationTracker` so `observeLiveAudit` recomputes cleanly right after multi-table writes (`closeYearAndCarryForward`, `saveSchedule6Row`). Mitigate by implementing `RoomAuditStorage.runInTransaction` directly via `db.withTransaction` and keeping thin `@Singleton` Hilt facades (`AuditWorkspaceUseCases`, `AuditRepository`) preserving exact public signatures for existing ViewModels.
2. **Hilt / KSP Refactor Regression in ViewModels:** Feature ViewModels inject concrete Android `@HiltViewModel` classes. Keep signatures/exceptions unchanged and validate all feature ViewModel Robolectric tests + `Phase5DataFlowTest` after extraction.
3. **Zero Risk During 7B.0:** Existing Android code, Gradle modules, and `AuditUseCases`/`AuditRepository` stay **100% untouched** during `7B.0`.

3. **Desktop UI & Shell (New `:desktopApp` + optional shared UI tokens/strings generator):**
   - `:core:ui` and `:feature:*` currently use Android plugins (`android.library`, `stringResource(R.string.*)`, Hilt `@HiltViewModel`, `ActivityResultContracts`).
   - Rather than rewriting all 10 Android feature modules into Compose Multiplatform immediately (high risk to working phone UI), `:desktopApp` should:
     - Generate typed Kotlin string tables directly from `core/ui/src/main/res/values/strings.xml` and `values-ta/strings.xml` via Gradle task (guaranteeing exact EN/TA string parity with Android!).
     - Use the same state-holder workflows (`Opening`, `Milk`, `DayBook`, `Bank`, `Union`, `Schedules 1–8`, `Stock & Manual`, `Statements`, `Check Centre`, `Report Export`, `Settings`) adapted ergonomically for desktop: persistent left rail, resizable multi-column ledger grids, keyboard navigation (`Tab`/`Enter`/`Ctrl+S`/`Ctrl+E`), native file Open/Save dialogs (`FileDialog` / JNA Windows picker), and instant preview pane.
   - **Invariant:** During Phase 7B, Android `:app` and `:feature:*` screens will **not** be altered beyond importing shared pure-JVM `:core:*` artifacts with identical APIs.

### B. Desktop Persistence & Migration / Parity Strategy

- **Local Desktop Database:**
  - Use **SQLite on JVM** (either `androidx.room:room-runtime` KMP with `BundledSQLiteDriver` or lightweight JDBC SQLite / SQLDelight) stored under `%LOCALAPPDATA%\MpcsAudit\mpcs_audit.db` with `PRAGMA foreign_keys = ON` and `PRAGMA quick_check` on launch.
  - Enforce the **exact same 20-table schema (`version = 3`)** and **exact same `MIGRATION_1_2` and `MIGRATION_2_3` SQL migrations**, with **zero `fallbackToDestructiveMigration`**.
- **Single-Source `.msar` Portability (Android ↔ Windows):**
  - Both Android and Windows read and write **identical** `PortableAuditBundle` (`schemaVersion = 1` inside ZIP, `audit_bundle.json` + `manifest.json`) and identical `MSARENC1` password-encrypted payloads.
  - A year created on an auditor's Windows laptop exports to `*.msar` (`MSARENC1`), imports directly onto a society secretary's Android phone, and vice versa — with identical `AuditResult` numbers to the paisa.
- **Desktop App Lock & Local Rolling Backups (Windows equivalent of Android Keystore):**
  - `PinHasher` (PBKDF2 120,000 iterations) stays identical.
  - Replace `AndroidKeyStorePinProtector` with **`WindowsDpapiPinProtector`** (`CryptProtectData` / `CryptUnprotectData` via JNA).
  - **DPAPI Portability Warning:** Windows DPAPI keys are **strictly Windows-user-bound** (and bound to the local Windows machine/user credentials). A DPAPI-encrypted PIN hash or local rolling backup (`*.msar.enc`) **cannot be decrypted** after reinstalling Windows, switching Windows accounts, or copying files to another PC or Android phone. Therefore, **password-protected `.msar` (`MSARENC1`) is the ONLY portable backup** across machines, OS reinstalls, or Windows ↔ Android. Desktop Settings must display this same warning + password export CTA prominently.
  - *Note on screen capture protection:* On Windows 10 (build 2004+) / Windows 11, optional "Hide window in screen capture / Task View" uses Win32 `SetWindowDisplayAffinity(hwnd, WDA_EXCLUDEFROMCAPTURE)`.

---

## 3. Tamil PDF & Excel (`.xlsx`) Strategy on Windows Desktop + Mandatory PoC

### Why Naive JVM PDF Libraries Fail on Tamil
Plain Java PDFBox 2.x or OpenPDF `PDPageContentStream.showText(...)` writes raw Unicode characters sequentially without an OpenType shaper. That breaks Tamil complex-script rendering (`GSUB` ligatures like **`ஸ்ரீ`**, **`க்ஷ`**, pulli dot placement, pre-base left-side vowels **`ெ`**, **`ே`**, **`ை`**, and two-part split vowels **`ொ` = `ெ + ா`**, **`ோ`**, **`ௌ`**). Android avoided this only because `PdfDocument` renders via `Canvas` + **Minikin/HarfBuzz**.

### 7B.0 Empirical Finding: Why Skiko Fails Vector PDF (and What Works)
Our **7B.0 Proof-of-Concept** (`:desktop-poc`, `DesktopPocVerificationTest`) established three facts empirically:
1. **Skiko HarfBuzz UI Rendering (`PASS`):** `skiko-awt:0.9.22.2` (`ParagraphBuilder` + `Shaper` + `TypefaceFontProvider`) shapes **`ஸ்ரீ`**, **`க்ஷ`**, **`கொ`**, vowel signs, and **`₹12,34,567.00`** with `0` unresolved glyphs on raster/UI surfaces (`desktop-poc/build/poc_output/skiko_tamil_sample_page.png`). Compose Desktop screen rendering works cleanly.
2. **Skiko Native PDF Generation (`FAIL`):** JetBrains **`skiko-awt` (`0.9.22.2`, `0.144.6`, and `0.156.1`) AND upstream `skija-shared` omit `SkDocument` / `SkPDF` completely** (`org.jetbrains.skia.Document` does not exist). Embedding Skiko PNG bitmaps inside a PDF wrapper is rejected because it cannot embed subset `Noto Sans Tamil` TTF fonts (`PDFont.isEmbedded`) and produces empty text on `PDFTextStripper` copy-paste/extraction.
3. **Pure-JVM `.xlsx` Export (`PASS` on JVM, awaiting Windows Excel visual verification):** `XlsxAuditReportWriter` compiled unmodified on pure Desktop JVM and exported `desktop-poc/build/poc_output/desktop_demo_000.xlsx` (`87` Excel formulas verified, `0` mismatches, frozen panes + Tamil text preserved).

### Proposed PDF Fallback Options (Awaiting Approval Before Implementation)
- **Fallback Option 1 — Pure-JVM `Apache FOP 2.10` (`org.apache.xmlgraphics:fop-core:2.10`, Apache 2.0):**
  - *Why:* Maven bytecode confirms `fop-core:2.10` bundles `org.apache.fop.complexscripts.scripts.TamilScriptProcessor` (`TamilSyllabizer`), writes vector PDFs directly in Java (zero browser/native dependencies, Linux CI & Windows identical), embeds subset TTF fonts, and preserves Unicode text extraction.
  - *Caveat to test first in `7B.0b`:* Verify `TamilScriptProcessor` handles all stacked conjuncts (`ஸ்ரீ`, `க்ஷ`, `கொ`) cleanly on raster PNG + Windows Edge/Adobe Reader.
- **Fallback Option 2 — Headless Microsoft Edge / WebView2 `PrintToPdfAsync` (Dumb Render Sink Only):**
  - *Why:* Uses Chromium/Blink's **HarfBuzz** shaper (guaranteed conjunct fidelity identical to Chromium PDF), embeds `@font-face` subsetted `Noto Sans Tamil` TTFs directly from local classpath resources, and preserves copy-pasteable Unicode text without any JS accounting logic (all rows formatted purely in Kotlin `AuditReportDocument` → static HTML table).
  - *Caveat:* Requires Microsoft Edge / WebView2 runtime on Windows host (built into Windows 11 and most Windows 10 systems).
- **Fallback Option 3 — Skiko HarfBuzz `Shaper` + Custom PDFBox `Type0 / Identity-H / ActualText` Writer:**
  - *Caveat:* High complexity (FontBox `TTFSubsetter` does not directly expose non-cmap ligature GID subsetting without low-level patching); not recommended unless Options 1 & 2 both prove unsuitable.

---

## 4. Cross-Platform Parity Tests

Before shipping any desktop feature, a shared parity suite must prove **byte-level numerical equivalence** between Android and Desktop:

1. **Engine & Property Parity (Shared `:core:engine`):**
   - `GoldenDatasetEngineTest`, `PropertyAccountingTest` (thousands of randomized years, zero violations), `FocusedRulesTest`, `D2AndCheck7EngineTest`, and `PerformanceBenchmarkTest` (`2,108` rows `< 300 ms`) execute on Windows/Linux JVM directly against the exact engine artifacts used by Android.
2. **Cross-Platform `.msar` Round-Trip Suite:**
   - Import `samples/SAMPLE_000_Demo_Society_2024-25.msar` into Desktop persistence → compute `AuditResult` → re-export as password-encrypted `MSARENC1` `.msar` → import into Android Robolectric Room DB → re-compute `AuditResult`.
   - Assert **every single figure** (`rcReceiptsTotal`, `grossProfit`, `netProfit`, `bsAssetsTotal`, all 8 schedule totals, Check #1–#10 statuses) matches with **0 paise difference**.
3. **Export Parity Suite:**
   - Feed identical `AuditResult` from `DEMO 000` to both Android & Desktop `.xlsx` writers → compare all cell values and formulas across every worksheet (must be **100% identical**).
   - Compare extracted PDF section totals and Tamil/English headings across Android PDF and Desktop PDF (`PdfAuditReportExporter` vs `DesktopPdfAuditReportExporter`).

---

## 5. Distribution Plan, Code Signing, Updates & Release-Only Public Repo

### A. Windows Installer & Update Model
- **Primary Installer Format:** **Windows `.msi` via `jpackage`** (`wix` toolset / WiX 3+), bundling a minimal `jlink`-trimmed JVM + Skiko runtime (~65–85 MB). Double-click install on Windows 10/11, Start Menu shortcut, optional `.msar` file-type association so double-clicking a `.msar` launches the import prompt directly.
- **Secondary Format:** Portable `.zip` archive (extract & run `MpcsAudit.exe`) for auditors running from an encrypted USB drive.
- **Offline Update Rule (Privacy Guarantee):**
  - **Android keeps zero `INTERNET` permission** — never adds network code or background updaters.
  - **Desktop also operates 100% offline** (no automatic background update pings, no telemetry, no analytics; upgrades happen by downloading a new signed `.msi` and verifying `SHA256SUMS.txt` + digital signature).

### B. Windows Code Signing & Microsoft Defender SmartScreen Status
- **If unsigned:** Windows displays **"Windows protected your PC" (Microsoft Defender SmartScreen)** warnings on downloaded `.msi`/`.exe` binaries ("Unknown publisher → More info → Run anyway"), which can alarm village cooperative staff.
- **Code Signing Options *(pricing & eligibility marked "to verify" at time of purchase)*:**
  1. **Microsoft Azure Trusted Signing:** Cloud HSM signing; current pricing and **eligibility for individual/organization publishers in India must be checked against Microsoft's official documentation at purchase time ("to verify")**.
  2. **Commercial OV / EV Code Signing Certificate (e.g., DigiCert / Sectigo / GlobalSign via FIPS HSM / cloud signing):** Exact annual subscription pricing, GST, and token shipping/cloud HSM fees are **to verify** with the CA; EV/supported cloud-HSM certs clear SmartScreen faster than standard OV certs that require building download reputation.
  3. **Interim Pilot Approach:** Ship unsigned `.msi`/`.zip` **only during private pilot with known testers**, paired with published `SHA-256` checksums in `SHA256SUMS.txt` and verification instructions until a signing certificate choice is finalized.

### C. Public "Release-Only" Repository (`Milk-Society-Audit-Releases` or similar)
If created later (only when you approve), the public repository must contain **strictly**:
- GitHub Releases holding:
  - Signed Android APK (`mpcs-audit-vX.Y.Z-signed.apk`)
  - Signed/checksummed Windows `.msi` & portable `.zip` (`MpcsAudit-vX.Y.Z.msi`, `MpcsAudit-vX.Y.Z-win-x64.zip`)
  - `SHA256SUMS.txt` (plus detached `.sig` / verification instructions)
- Root files ONLY:
  - Clean user-facing `README.md` (install steps for phone & Windows, SmartScreen/verification guide, offline privacy guarantee, backup instructions)
  - `CHANGELOG.md` / `RELEASE_NOTES.md`
  - `licenses/` (`Noto Sans` & `Noto Sans Tamil` SIL OFL 1.1 notice — legally required when redistributing the bundled fonts)
- **STRICTLY EXCLUDED from the public repo:** Zero `.kt`/source code, zero Gradle scripts, zero `glossary.csv`, zero `samples/*.msar`, zero screenshots containing society data, zero internal architecture docs (`TRACEABILITY.md`, `ACCOUNTING_NOTES.md`), zero keys/certificates.

---

## 6. Security & CI Governance

1. **Private Source Repo Always:** `Imagiyy/Milk-Society-Audit-Report-Generator` remains **PRIVATE**. Never enable public visibility on the source repo.
2. **Zero Keys/Secrets in Git:** Keystores (`*.jks`, `*.keystore`), Windows `.pfx`/`.p12` certificates, HSM tokens, and passwords never enter Git history.
3. **Explicit Gate on CI Secrets:** Build workflows stay manual/unsigned in CI until you explicitly approve adding encrypted GitHub Environment secrets (`ANDROID_KEYSTORE_BASE64`, signing passwords, Windows certificate credentials) under a protected release tag workflow.
4. **Windows Host Hardening:** Local DB + DPAPI-encrypted rolling backups live strictly under the logged-in user profile (`%LOCALAPPDATA%\MpcsAudit`), never world-readable shared folders (`C:\Users\Public`); exported PDF/XLSX temp previews are pruned cleanly just like Android's 24h cleanup.

---

## 7. Key Risks, Effort Estimate & Decisions Required Before Phase 7B

### Top Risks & Mitigations

| Risk | Severity | Mitigation |
|---|---|---|
| **Tamil OpenType shaping (`ஸ்ரீ`, `க்ஷ`, `ொ`/`ோ`/`ௌ`) garbled in JVM PDF** | **HIGH** | Run **7B.0 Skiko HarfBuzz PDF PoC** first; fallback to headless WebView2 `PrintToPdfAsync` if Skia PDF fails viewer checks. |
| **Desktop DB schema / `.msar` divergence from Android** | **HIGH** | Share `:core:data-core` mappers + `MsarBackupManager` zip codec directly; gate CI on cross-platform `.msar` round-trip tests. |
| **Windows Defender SmartScreen blocking unsigned `.msi`** | **MEDIUM** | Decide between Azure Trusted Signing (*eligibility/price to verify*), commercial OV/EV certificate (*price to verify*), or checksum-verified pilot builds. |
| **Building Windows UI accidentally breaks Android feature modules** | **MEDIUM** | Keep existing `:app`, `:core:ui`, `:feature:*` untouched during `7B.0`; extract pure-JVM `:core:usecases` + `:core:export-common` + `:core:data-core` behind `AuditStoragePort` in `7B.1` covered by shared `AuditRulesContractTest`. |
| **Cross-building Windows `.msi` on Linux host** | **MEDIUM** | **`jpackage` requires Windows or a Windows GitHub Actions CI runner** to assemble `.msi` installers (WiX toolset). Linux builds/tests JVM code & PDF/XLSX logic only. |

### Revised Effort Breakdown

| Sub-Phase | Scope | Status / Estimate |
|---|---|---|
| **7B.0 *(Done)*** | Isolated `:desktop-poc` module (zero Android edits): verified Skiko HarfBuzz UI Tamil shaping + `.xlsx` pure-JVM (`87` formulas, `0` mismatches) + proved Skiko lacks `SkDocument` PDF backend | **Completed** |
| **7B.0b *(Next PoC)*** | Implement user-approved PDF fallback PoC (`Apache FOP 2.10` or Edge/WebView2 print) outputting vector Tamil PDF + raster PNG + Edge/Acrobat Windows review | **1 day** |
| **7B.1** | Pure-JVM rules extraction (`:core:usecases` + `AuditStoragePort` + `:core:export-common` + `:core:data-core`), `RoomAuditStorage` + `DesktopSqliteAuditStorage` (v1→v3 migrations), shared `AuditRulesContractTest`, Windows **DPAPI** protector, cross-platform `.msar` round-trip tests | **3–4 days** |
| **7B.2** | Compose Desktop UI (`:desktopApp`) covering all 10 workspaces + Societies/Years + EN/TA/Bilingual resource parity + keyboard shortcuts + `.msar` DPAPI notice & export | **5–7 days** |
| **7B.3** | **Requires Windows or a Windows CI runner:** `jpackage` `.msi` + portable `.zip` packaging, Edge/Acrobat/Excel smoke test on Windows, optional user-approved release-only public repo + `SHA256SUMS.txt` (no signing secrets without approval) | **1.5–3 days** |

---

### Decisions Needed From You Next (`After 7B.0 Finding`)

1. **Choose Desktop PDF Fallback (`7B.0b` PoC):** Skiko lacks `SkDocument` native PDF support. Which fallback should I prototype next for Windows Edge & Adobe Reader review?
   - `[ ] Fallback 1: Apache FOP 2.10` *(pure JVM with `TamilScriptProcessor`, zero external browser runtime — will test `ஸ்ரீ`/`க்ஷ` shaping first)*
   - `[ ] Fallback 2: Headless Edge/WebView2 PrintToPdf` *(Chromium/HarfBuzz shaping guaranteed; static HTML from `AuditReportDocument`, zero JS logic; Windows Edge runtime needed at PDF export)*
2. **After inspecting `desktop-poc/build/poc_output/desktop_demo_000.xlsx` in Excel and `skiko_tamil_sample_page.png`:** Do formatting, Tamil font rendering, and `.xlsx` formulas look good on Windows? `[ ] Verified on Windows` / `[ ] Fixes needed`
3. **Proceed to `7B.1` (`AuditStoragePort` + pure-JVM extraction + desktop SQLite + contract tests) after `7B.0b` PDF passes on Windows?** `[ ] Yes` / `[ ] Wait for phone/accountant sign-off`
4. **Windows Code Signing Choice:** `[ ] Unsigned pilot with SHA-256 checksums` / `[ ] Azure Trusted Signing (India eligibility & pricing to verify)` / `[ ] Commercial OV/EV Cert (pricing to verify)`
5. **Windows `.msi` Packaging Host:** Build `.msi` locally on a **Windows machine** or via a **Windows GitHub Actions CI runner** (unsigned until signing secrets are explicitly approved)? `[ ] Local Windows PC` / `[ ] Windows CI runner (unsigned)`
6. **Release-Only Public Repo Approval:** Keep untouched until final verified `.apk` + `.msi` binaries exist? `[ ] Keep separate until final approval`

