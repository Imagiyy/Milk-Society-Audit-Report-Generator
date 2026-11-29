# Real Audited Society Comparison Sheet (`REAL_DATA_COMPARISON.md`)

Use this checklist and reconciliation template to enter **one real previously audited MPCS society (fully anonymised)** into the app and verify every line against the **signed physical/PDF audit report**.

> [!CAUTION]
> **Privacy Rule:** Replace the society's real name, registration code, bank account numbers, and FD numbers with anonymous labels (e.g., `ANON-01`, `Sample Village MPCS`) before saving or sharing notes from this sheet. **Never commit real society data to Git.**

---

## 0. Audit Metadata & Global Pre-Checks

- **Anonymised Code / Name:** _________________________
- **Audit Year Compared:** `________–________` (`Apr 1` to `Mar 31`)
- **Active Accounting Assumptions:**
  - Sch 6 Base Profit Mode: `[ ] Editable Default O/B   [ ] Locked to O/B`
  - Sch 6 % Rounding Mode: `[ ] Each Exact Half-Up   [ ] Push Residual when 100%`
  - Net Prior Profit & Loss on Carry-Forward: `[ ] ON   [ ] OFF`
- **Opening Balance Agreement (`Opening Assets == Opening Liabilities`):**
  - Signed Report Total: `₹ ____________` | App Total: `₹ ____________` | Difference: `₹ ________`
- **Union Reconciliation Check (`Check #5`):**
  - Calculated Union Receipt: `₹ ____________` | Bank Entered Union Receipt: `₹ ____________` | Diff: `₹ ________`
- **App Check Centre Result:** `____ / 10 PASS`

---

## 1. Receipts & Charges Statement (`வரவு செலவு கணக்கு`)

### 1A. Receipts (`வரவுகள்`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Opening Balance – Cash in hand / தொடக்க ரொக்கம் | | | | Verify `Cash O/B` separate from `Bank O/B`. |
| Share Capital Received / பங்குத் தொகை வரவு | | | | Verify Day Book `1a` receipts vs Share Capital net. |
| Sch 3 Misc Income Received (`Col A`) / அட்டவணை 3 இதர வரவுகள் | | | | Check Bank Misc Income vs Day Book `1b` + Union Sec 2 `Other` mapped to Sch 3. |
| Milk Sales (`Local + Union + Staff Free + Other`) / பால் விற்பனை | | | | Check Q11/Q12: verify Staff Free Milk included in gross Sales + Sch 2 A. Check Union deductions not subtracted from Sales. |
| Adjustment Entries – Sundry Creditors (`Sch 4 B`) / சரிசெய்தல் – கொடுபட வேண்டியவை | | | | Includes Milk Purchases (`Sch 4 B`) + Union Additions (`BMC` etc.) + Day Book `1d`. |
| Adjustment Entries – Sundry Debtors (`Sch 5 C`) / சரிசெய்தல் – வரவேண்டியவை | | | | Includes Union Gross Clearance (`O/B + Sales − Pending`) per Q1/Q2 + Cattle Feed recoveries (`1c`). |
| Amount Received from Bank (`Bank Debits`) / வங்கியில் இருந்து பெற்றது | | | | Verify whether Bank charges/commissions are included in `Bank Debits` vs netted directly. |
| Fixed Deposit Received / Matured (`Sch 8 C`) / நிரந்தர வைப்பு வசூல் | | | | Verify FD matured entered once in Sch 8 (not duplicated in Day Book manual receipts). |
| Divided Share (`Sch 6 B`) / பிரித்த இலாபம் (சரிசெய்தல்) | | | | Check whether signed report includes R&C contra `Divided Share` on both Receipts & Charges (Q6/Q7). |
| **Total Receipts / மொத்த வரவுகள்** | | | | Must match Total Charges when Checks #1 & #5 pass. |

### 1B. Charges (`செலவுகள்`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Share Capital Returned / பங்குத் தொகை திருப்பியது | | | | Verify Day Book `2g` entries vs Bank error reversals targeting Share Capital. |
| Milk Purchases (`Cow + Buffalo + Custom`) / பால் கொள்முதல் | | | | Verify Cattle Feed / other Union `1a` deductions are included (`Q1` net settled) if signed report nets them inside Purchases. |
| Sch 1 Trade Expenses (`Col A`) / அட்டவணை 1 வியாபாரச் செலவுகள் | | | | Includes Day Book `2a` + Union `1b` Trade Deductions (`Flag Day`, `LN2`, `MPCS Incentive`) minus Bank error reversals. |
| Sch 2 E&C Expenses (`Col A`) / அட்டவணை 2 நிருவாகச் செலவுகள் | | | | Includes Day Book `2b` + Staff Free Milk + Bank Commission + Union split Society shares (`1d`) minus Bank error reversals (`Q8`). |
| Adjustment Entries – Sundry Creditors (`Sch 4 C`) / சரிசெய்தல் – கொடுபட வேண்டியவை paid | | | | Verify Producer payments (`Day Book 2d`) match signed report gross/net basis. |
| Adjustment Entries – Sundry Debtors (`Sch 5 B`) / சரிசெய்தல் – வரவேண்டியவை paid | | | | Includes Union Milk Sales + Union `1a..1d` Member deductions + Day Book `2c` advances. Check Sch 5 `Col B=Paid, Col C=Received` swap! |
| Amount Deposited in Bank (`Bank Credits`) / வங்கியில் செலுத்தியது | | | | Verify Bank Misc Income & Union cash & Cash Deposits (`Q12`). |
| Fixed Deposit Paid / Placed (`Sch 8 B`) / நிரந்தர வைப்பு செலுத்தியது | | | | Verify FD placed entered only in Sch 8. |
| Divided Share (`Sch 6 B`) / பிரித்த இலாபம் (சரிசெய்தல்) | | | | Matches Receipts `Divided Share`. |
| Divided Profit Paid (`Sch 6 C`) / பிரித்த இலாபம் செலுத்தியது | | | | Check Day Book `2f` vs Sch 6 Payable heads (`Q6`). |
| Funds Utilised (`Sch 7 C`) / நிதி செலவிடப்பட்டது | | | | Check Day Book `2i` vs Retained reserve utilisation (`Q6`). |
| Fixed Assets Purchased / நிரந்தர சொத்துகள் வாங்கியது | | | | Check Day Book `2j` vs direct Bank `D_OTHER` asset purchases. |
| Closing Balance – Cash in hand / இறுதி ரொக்கம் | | | | `Cash O/B + P1 - P2`; check duplicate manual Cash Book rows for Bank/FD/Local milk (`Q12`). |
| **Total Charges / மொத்த செலவுகள்** | | | | Diff against Total Receipts should be `₹0.00`. |

---

## 2. Schedules 1–8 Comparison (`அட்டவணைகள் 1–8`)

| Schedule (`அட்டவணை`) | Col A (Report / App / Diff) | Col B (Report / App / Diff) | Col C (Report / App / Diff) | Closing / Total (Report / App / Diff) | Probable Explaining Rule (if Mismatch) |
|---|---|---|---|---|---|
| **Sch 1 — Trading Expenses** (`A + B − C`) | | | | | Check prior due `C` entered in Opening Wizard & Bank error reversal (`Q8`). |
| **Sch 2 — E&C Expenses** (`A + B − C`) | | | | | Check Staff Free Milk, Bank Commission (`Q12`), Society Share splits (`Q10`), Bank return (`Q8`). |
| **Sch 3 — Misc Income** (`A + B − C`) | | | | | Check Bank Interest / FD Interest mapping (`Q12`) & prior receivable `C`. |
| **Sch 4 — Sundry Creditors** (`A + B − C`) | | | | | Check Producer Purchase credit `B` vs Producer Paid `C`, and `BMC Honorarium` (`Q1` Union Sec 2). |
| **Sch 5 — Sundry Debtors** (`A + B − C`) | | | | | **Frequent trap:** Verify manual report did not flip `B = Received` / `C = Paid`; check Q1 Pending netting on Union deductions & Q2 on Union Received `C`. |
| **Sch 6 — Net Profit Share** (`A + B − C`, Payable Closing only) | | | | | Check Q6 (`Retained` heads have `A=0, C=0` and move to Sch 7; only `Payable` closes on BS) and Q7 (`Base Profit` & `HALF_UP` vs residual push). |
| **Sch 7 — Reserves & Funds** (`A + B − C`) | | | | | Check Q6 (`Col B` comes automatically from Sch 6 Retained allocations, never typed twice). |
| **Sch 8 — Fixed Deposits** (`O/B + Placed − Matured`) | | | | | Verify bank-wise FDs entered in Sch 8 (`Col A/B/C`) and not duplicated in Balance Sheet adjustments. |

---

## 3. Trading Account (`வியாபாரக் கணக்கு`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Opening Stock / தொடக்க இருப்பு | | | | Verify Opening Stock items (`Qty × Rate` or manual override). |
| Purchases (`Milk Purchase + Union Cattle Feed/By-prod deductions?`) / கொள்முதல் | | | | Check whether signed report routes Union cattle feed sales through Trading Purchases + Sales or Sundry Debtors (`Q1` / Stock items). |
| Trade Expenses (`Sch 1 Closing`) / வியாபாரச் செலவுகள் | | | | Should match Schedule 1 Total above. |
| **Gross Profit c/d** *(or Gross Loss)* / **மொத்த இலாபம் / நட்டம்** | | | | Driven strictly by the 5 lines above. |
| Sales (`All Milk Sales`) / விற்பனை | | | | Verify Staff Free Milk (`₹` in Sales & Sch 2 A) & Q3 custom sales heads. |
| Closing Stock / இறுதி இருப்பு | | | | Check Closing Stock `Qty × Rate` rounding (`HALF_UP` to paise) vs rounded rupees in signed report. |
| **Trading Account Total** | | | | Check prior-year comparative alignment too. |

---

## 4. Profit & Loss Account (`இலாப நட்டக் கணக்கு`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Gross Profit b/d *(or Gross Loss b/d)* | | | | Carried straight from Trading Account. |
| Misc Income (`Sch 3 Closing`) / இதர வருமானம் | | | | Should match Schedule 3 Total above. |
| E&C Expenses (`Sch 2 Closing`) / நிருவாகச் செலவுகள் | | | | Should match Schedule 2 Total above. |
| Depreciation on Fixed Assets / தேய்மானம் | | | | Entered in Manual Adjustments; verify rounded rupee vs exact paisa in signed report. |
| Other Provisions / பிற ஒதுக்கீடுகள் | | | | Check Q4/Q5: Audit fee reserve / bad-debt provision entered here flows to BS Provisions. |
| **Net Profit c/d** *(or Net Loss c/d)* / **நிகர இலாபம் / நட்டம்** | | | | Explains any accumulated difference from Trading + Sch 2 + Sch 3 + Depreciation/Provisions. |
| **P&L Total** | | | | |

---

## 5. Balance Sheet (`இருப்புநிலைக் குறிப்பு`)

### 5A. Liabilities (`பொறுப்புகள்`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Share Capital Closing / பங்கு மூலதனம் | | | | `O/B + Received (1a) − Returned (2g)`. |
| Reserves & Funds (`Sch 7 Closing`) / காப்பு & பிற நிதிகள் | | | | `Sch 7 O/B + Retained Sch 6 B − Utilised (2i)` (Q6). |
| Net Profit Share Payable (`Sch 6 Payable Closing`) / செலுத்த வேண்டிய இலாபப் பங்கு | | | | `Sch 6 Payable O/B + Payable B − Paid (2f)` (Q6). |
| Sundry Creditors (`Sch 4 Closing`) / கொடுபட வேண்டிய இனங்கள் | | | | Matches Schedule 4 Total. |
| Outstanding Expenses (`Sch 1 B + Sch 2 B`) / கொடுபட வேண்டிய செலவுகள் | | | | Verify any Sch 1 / Sch 2 `Col B` year-end dues missed or entered in Other Liabilities. |
| Provisions (`O/B + Current P&L`) / ஒதுக்கீடுகள் | | | | Check Q5 (`Provisions O/B` carried forward vs shown under Other Liabilities in signed report). |
| Undivided Profit of Earlier Years (`O/B − Sch 6 ΣB`) / முந்தைய பிரிக்கப்படாத இலாபம் | | | | Check Q5 (`netPriorProfitAndLossOnCarryForward` ON vs OFF) and Q7 (`Sch 6 ΣB` base / rounding). |
| Net Profit of the Year / நடப்பு ஆண்டு நிகர இலாபம் | | | | Kept separate from Earlier Years' Undivided Profit on Balance Sheet per Spec §12. |
| Other Liabilities / பிற பொறுப்புகள் | | | | Check Q4 (must come from `Other Liabilities O/B` unless offset properly). |
| **Total Liabilities / மொத்தப் பொறுப்புகள்** | | | | |

### 5B. Assets (`சொத்துக்கள்`)

| Line Item (`EN / தமிழ்`) | Signed Report (₹) | App Output (₹) | Difference (Report − App) | Probable Explaining Rule (if Difference ≠ 0) |
|---|---:|---:|---:|---|
| Cash in hand (`Day Book Closing`) / கை ரொக்கம் | | | | Check `Q12` (no duplicate manual Day Book entries for Bank/FD/Local sales). |
| Cash at Bank (`Bank Closing`) / வங்கி இருப்பு | | | | `Bank O/B + Credits − Debits`. |
| Fixed Deposits (`Sch 8 Closing`) / நிரந்தர வைப்புகள் | | | | Matches Schedule 8 Total. |
| Sundry Debtors (`Sch 5 Closing`) / வரவேண்டிய இனங்கள் | | | | Matches Schedule 5 Total (check Q1 Pending Union due!). |
| Income Receivable (`Sch 3 B`) / வரவேண்டிய வருமானம் | | | | Verify year-end accrued FD/Bank interest (`Sch 3 Col B`). |
| Closing Stock / இறுதி சரக்கு இருப்பு | | | | Matches Trading Closing Stock. |
| Fixed Assets Net (`O/B + Purch − Dep`) / நிகர நிரந்தர சொத்துக்கள் | | | | Verify opening Net Assets + Day Book `2j` purchases − P&L Depreciation. |
| Accumulated Loss / திரண்ட நட்டம் | | | | Check Q5 (separate asset line vs netted into Undivided Profit on carry-forward). |
| Net Loss of the Year / நடப்பு ஆண்டு நிகர நட்டம் | | | | Zero when Net Profit > 0. |
| **Total Assets / மொத்தச் சொத்துக்கள்** | | | | Must match Total Liabilities to `₹0.00`. |

---

## 6. Quick Root-Cause Lookup for Mismatches

1. **Difference = `₹0.01` to `₹0.99` (Paise Rounding):** Signed audit reports in Tamil Nadu sometimes round Balance Sheet / Trading lines to whole rupees (`₹1`) or distribute `100%` profit-share residual (`Q7`), whereas the app stores exact paise (`HALF_UP`).
2. **Difference = Exact March Union Pending Bill (`₹X`):** Check **Q1** (whether March deductions were already excluded from Current Year deductions before also entering them in Pending).
3. **Difference = Schedule 5 `Col B` & `Col C` Swapped:** Cooperative schedules for Debtors (`Col B = Paid`, `Col C = Received`) use the opposite sense from Creditors (`Col B = Received`, `Col C = Paid`).
4. **Difference = Undivided Profit / Accumulated Loss Offset (`Q5`):** Toggle **Net Prior Profit & Loss on Carry-Forward** if the signed report displays gross Profit (`Liabilities`) and gross Loss (`Assets`) separately.
5. **Difference = Unbalanced by Fixed Deposit / Bank Cash Entry:** Check that Cash Withdrawn/Deposited and FD Placed/Matured were **not** entered twice manually inside the Day Book (`Q12`).

