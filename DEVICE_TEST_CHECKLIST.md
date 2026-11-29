# Physical Device Test Checklist (`MPCS Audit Report Generator`)

Fill out this checklist on a physical Android phone (minimum Android 8.0 / API 26, recommended 360dp phone or 800dp tablet) and return the Pass/Fail results + notes.

## Device & Build Info
- **Phone Model / Screen Width:** ______________________
- **Android OS Version:** ______________________
- **Build Tested:** `[ ] Debug (app-debug.apk)   [ ] Signed Release (app-release-signed.apk)`
- **Date / Tester:** ______________________

---

## 0. USB Build & Installation

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **0.1** | Build debug APK: `./gradlew :app:assembleDebug` | Succeeds; outputs `app/build/outputs/apk/debug/app-debug.apk`. | `[ ] PASS  [ ] FAIL` | |
| **0.2** | Connect phone via USB (`adb devices -l`), run `adb install -r app/build/outputs/apk/debug/app-debug.apk` | Installs cleanly without permission warnings (`INTERNET` permission is not requested). | `[ ] PASS  [ ] FAIL` | |
| **0.3** | *(Optional instrumented UI suite)* Run `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mpcs.audit.Phase3BFlowTest` and `adb pull /data/local/tmp/mpcs_screens ./device_screenshots/` | All 5 split `Phase3BFlowTest` classes run cleanly over USB and screenshots pull locally. | `[ ] PASS  [ ] FAIL` | |

---

## 1. Bilingual UI, Tamil IME Input, Help Guides & 200% Display Scaling

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **1.1** | Fresh-launch app and choose **தமிழ் + English (Bilingual)** on onboarding. | App switches immediately; bundled **Noto Sans Tamil** renders crisp stacked conjuncts (`ஸ்ரீ`, `க்ஷ`, `கொள`). | `[ ] PASS  [ ] FAIL` | |
| **1.2** | Switch language toggle `த | EN | த+EN` in top bar without leaving an edit screen. | UI updates language immediately without losing unsaved/saved database rows. | `[ ] PASS  [ ] FAIL` | |
| **1.3** | Type Tamil text using phone Gboard/Tamil99 keyboard into Society Name and Day Book Note, and type Tamil numerals (`௧௨௩௪.௫௦`) or comma decimal (`1234,50`) into a Money field. | All characters save cleanly; Tamil digits parse to exact ₹1,234.50 without error. | `[ ] PASS  [ ] FAIL` | |
| **1.4** | Tap **`?`** help icon in TopAppBar across Society, Opening, Milk, Day Book, Bank, Union, Schedules, Check Centre, Report, Settings. | Help dialog displays localized **What to enter** and **Where it posts** sections for every screen. | `[ ] PASS  [ ] FAIL` | |
| **1.5** | Set Android **Settings → Display → Font Size = Largest (~200%)** and narrow width (`360dp`), then browse Day Book, Schedules grid, Check Centre badge bar. | Zero truncated/clipped Tamil glyphs (`ா`, `ி`, `ீ`, `ு`, `ூ`), zero overlapping controls, horizontal table scrolling works smoothly. | `[ ] PASS  [ ] FAIL` | |

---

## 2. App Lock, PBKDF2 PIN, Biometric & Recents Privacy (`FLAG_SECURE`)

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **2.1** | Go to **Settings → Security & Privacy**, tap **Set App PIN** (e.g., `2468`) -> enable **App Lock** and **Biometric Unlock** (if enrolled). | Keystore wraps PIN hash cleanly and enables App Lock without errors. | `[ ] PASS  [ ] FAIL` | |
| **2.2** | Verify **Hide screen content in Recents** switch (`OFF` by default in debug build, `ON` by default in release build). Turn it **ON**, press Android **Recents / Overview** button. | App preview card in Recents switcher appears black/blank (screenshot capture blocked by `FLAG_SECURE`). | `[ ] PASS  [ ] FAIL` | |
| **2.3** | Set Lock Timeout to **Immediate (0s)** or **30s**, send app to background past the timeout, and reopen. | **App Lock Gate** blocks all financial screens until wrong PIN is rejected and right PIN or Biometric prompt unlocks. | `[ ] PASS  [ ] FAIL` | |

---

## 3. Full End-to-End Audit Flow (`Create Society -> Balance All 10 Checks`)

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **3.1** | Create Society `TPD 728` (EN + TA names) and Year `2024-25` (`2024-04-01` to `2025-03-31`). Test duplicate code rejection. | Society & year created; duplicate society code/year label rejected cleanly. | `[ ] PASS  [ ] FAIL` | |
| **3.2** | Open **Opening Wizard** -> enter Cash O/B (`₹20,000`), Bank O/B (`₹1,00,000`), Fixed Assets (`₹50,000`), Share Capital (`₹60,000`), Undivided Profit (`₹70,000`), Sch 7 Reserve O/B (`₹90,000`), Sch 4 Creditor O/B (`₹20,000`), Sch 5 Union Debtor O/B (`₹10,000`), FD O/B (`₹80,000`), Provisions (`₹10,000`), Other Liabilities (`₹10,000`), Opening Stock, and Prior Year comparatives. | Opening Assets (`₹2,60,000`) equal Opening Liabilities (`₹2,60,000`) with zero mismatch banner. | `[ ] PASS  [ ] FAIL` | |
| **3.3** | Enter **Milk Purchase** (Cow Milk `1,000 L`, `₹40,000`) and **Milk Sales** (Local `200 L` = `₹9,000`; Union Cow `800 L` = `₹36,000`). Add one custom head via **"Others – add manually"** using Tanglish search (e.g., `"kaapu"`). | Auto-postings propagate immediately to Day Book, Schedules 4 & 5, R&C, and Trading Account; tapping any **ComputedTraceCard** shows clickable source breakdown. | `[ ] PASS  [ ] FAIL` | |
| **3.4** | Open **Day Book** & **Bank**: verify locked auto-rows cannot be broken directly (navigate to source on tap); enter Day Book Salary `₹8,000`, Bank NEFT Union receipt `₹32,000`, Bank Cash Deposit/Withdrawal & one error reversal. | Cash C/B (`O/B + P1 - P2`) and Bank C/B (`O/B + Credits - Debits`) update live with zero frame stutter. | `[ ] PASS  [ ] FAIL` | |
| **3.5** | Open **Union Calculation**: enter `10/11 & 1/11` deduction (`Anna Fund ₹1,100`) and `Pending Due` (`₹2,900` so `36,000 + 10,000 - 1,100 - 2,900` matches or verify reconciliation vs Bank credit `₹32,000`). | Union split rounds cleanly (`1,000 + 100 = 1,100`); Check #5 passes when Union Net matches Bank Credit. | `[ ] PASS  [ ] FAIL` | |
| **3.6** | Inspect **Schedules 1–8**: verify frozen columns when scrolling horizontally, enter Sch 6 appropriations (e.g., `25%` Reserve Fund retained -> feeds Sch 7), test Sch 6 cap (`>` Undivided Profit O/B triggers Check #8 failure), enter Closing Stock (`Qty × Rate` + override test) and Manual Depreciation/Provisions. | Every schedule `Closing = Col A + Col B - Col C`; Sch 7 Retained adds from Sch 6; Stock & Manual adjustments flow to Trading/P&L/Balance Sheet. | `[ ] PASS  [ ] FAIL` | |
| **3.7** | Open **Check Centre** and trigger a negative Creditor/Debtor to fail Check #9; confirm with checkbox/action, then edit amount to invalidate; restore balanced figures until **10/10 Checks PASS**. | Persistent footer Check badge flips Red (`Checks Blocked`) -> Green (`All Checks Pass`) live; Check #9 confirmation invalidates automatically upon amount change; Go-Fix navigates directly to offending screen. | `[ ] PASS  [ ] FAIL` | |

---

## 4. Report Preview, PDF (TA / EN / BILINGUAL) & Excel (`.xlsx`) Verification

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **4.1** | Before all checks pass, go to **Export & Share**: tap **Final Report** vs **Draft Report**. | **Final** export button is blocked until all 10 checks pass; **Draft** PDF generates with bold diagonal `DRAFT` watermark across pages. | `[ ] PASS  [ ] FAIL` | |
| **4.2** | Once 10/10 checks pass, export **Full Report PDF** in all 3 Report Languages: **Tamil (`TA`)**, **English (`EN`)**, and **Bilingual (`BILINGUAL`)**. Open via Share/View sheet in phone PDF viewer. | Dark-blue `#1F3A5F` repeating headers, `Page x of y`, Indian grouping (`12,34,567.00`), crisp Tamil conjuncts (`ஸ்ரீ`, `க்ஷ`, `காப்புநிதி`, `இருப்புநிலைக் குறிப்பு`), zero `DRAFT` watermark. **Inspect pages:** Cover & Checks summary (p.1), R&C (p.2–3), Trading & P&L, Balance Sheet, Sch 6 & 7, Union Sheet. | `[ ] PASS  [ ] FAIL` | |
| **4.3** | Select individual report scopes (**Balance Sheet**, **Schedule 6**, **Union Sheet**) and export PDF + `.xlsx`. | Single-statement PDF & `.xlsx` contain only the chosen sheet/scope cleanly. | `[ ] PASS  [ ] FAIL` | |
| **4.4** | Open **Full `.xlsx` workbook** in Excel / Google Sheets / WPS Office on phone. | Header rows frozen while scrolling; tabular Indian number formatting displays cleanly; edit a cell in Sheet inputs and confirm `SUM` / `A+B-C` formula cells recalculate without `#REF!` or `#VALUE!`. | `[ ] PASS  [ ] FAIL` | |
| **4.5** | Verify Android Files / Downloads folder contains no unshared financial files (`cacheDir/reports/` only; shared strictly via `FileProvider`). | No automatic writes into `/sdcard/Documents` or public storage. | `[ ] PASS  [ ] FAIL` | |

---

## 5. Backup & Restore (`.msar` Portability vs Device-Bound Rolling Backups)

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **5.1** | Open **Settings → Local Rolling Backups**. Read notice card and tap **"Export Password-Protected Backup (.msar)"**. | Clear warning states rolling backups only work on this phone/install; CTA opens export options with password encryption enforced ON. | `[ ] PASS  [ ] FAIL` | |
| **5.2** | Export `TPD_728_2024-25.msar` with password (e.g. `MilkAudit#25`) via Android SAF file picker to Downloads/USB. | Archive saves cleanly; Settings Local Rolling Backups list shows encrypted `.msar.enc` snapshot (`<= 5` kept). | `[ ] PASS  [ ] FAIL` | |
| **5.3** | Import `TPD_728_2024-25.msar`: (a) enter wrong password, (b) enter right password (`MilkAudit#25`), (c) test **Overwrite Existing** and **Import Copy** conflict options. | Wrong password fails safely; right password previews conflict dialog accurately and restores every row & figure. | `[ ] PASS  [ ] FAIL` | |
| **5.4** | *(Cross-install portability check)* Clear app data or uninstall + reinstall debug APK, then import saved `TPD_728_2024-25.msar`. | All societies, years, custom heads, entries, confirmations, and statements restore cleanly on the fresh install; old local rolling backups are no longer present/valid across uninstall as documented. | `[ ] PASS  [ ] FAIL` | |

---

## 6. Year-End Close, Carry-Forward (`Check #7`) & Reopen Guard

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **6.1** | On year `2024-25` (10/10 PASS), tap **Close Year & Carry Forward**. | `2024-25` becomes **CLOSED** (read-only lock across all tabs + Settings Assumptions read-only) and creates `2025-26` in **DRAFT**. | `[ ] PASS  [ ] FAIL` | |
| **6.2** | Open `2025-26` → inspect **Opening Balances**, **Comparative Prior Year Column** in R&C/Trading/P&L/Balance Sheet, and **Check Centre → Check #7**. | Closing Cash, Bank, SC, FA, FD, Stock, Sch 1–7 closing balances & all 8 comparative statements match `2024-25`; **Check #7 PASSES**. | `[ ] PASS  [ ] FAIL` | |
| **6.3** | Close `2025-26` as well, then go back and tap **Reopen `2024-25`**. | Confirmation / error dialog **BLOCKS** reopening `2024-25` with explicit message that successor year `2025-26` is closed. | `[ ] PASS  [ ] FAIL` | |
| **6.4** | Reopen `2025-26` -> Reopen `2024-25` (confirm dialog) -> add `+₹1,000` Salary in `2024-25` -> tap **Close Year & Carry Forward** again. | **Diff Preview dialog** shows exact old vs new delta for **Cash** and **Undivided Profit**; confirming updates `2025-26` idempotently while Check #7 continues to pass. | `[ ] PASS  [ ] FAIL` | |

---

## 7. TalkBack Accessibility & Real-Device Performance Trace

| Step | Action | Expected Result | Status | Notes |
|---|---|---|---|---|
| **7.1** | Enable Android **TalkBack** (`Settings → Accessibility`), navigate Societies, Day Book, Schedules, Check Centre badge, Report Export, Settings in Tamil mode and English mode. | Every button/switch/icon (`?`, Settings, Check badge, Edit, Delete, Export) announces meaningful localized Tamil/English `contentDescription`; all targets comfortable (`>= 48dp`). | `[ ] PASS  [ ] FAIL` | |
| **7.2** | *(Optional Perfetto / Logcat check)* Monitor cold start & Day Book edit recompute responsiveness. | App launches cleanly; live recalculation feels instantaneous (`< 300ms` target); `adb logcat` contains zero sensitive rupees/litres/PINs in logs. | `[ ] PASS  [ ] FAIL` | |

---

## Final Summary Sign-Off

- **Total Checks Run:** ______ / 33
- **Passed:** ______
- **Failed:** ______
- **Blocking Issues Found (if any):**
  1. __________________________________________________________________
  2. __________________________________________________________________

