# Accountant Review Guide / தணிக்கையாளர் சரிபார்ப்பு வழிகாட்டி

**Purpose (நோக்கம்):**  
This document explains every open cooperative accounting policy choice used by the Milk Society Audit app in plain **English** and **Tamil (தமிழ்)**. For each point, it states:
1. **The default rule** the app currently uses.
2. **What changes** in the financial statements if an auditor disagrees and chooses another method.
3. **A simple worked example with numbers (எடுத்துக்காட்டு கணக்கு).**

---

## Q1 — Union Pending Section (March Bill / `Last Year + Current Year − Pending`)
### Q1 — ஒன்றிய பால் பில் நிலுவைப் பகுதி (`கடந்த ஆண்டு + நடப்பு ஆண்டு − நிலுவை`)

- **Default used by the app (பயன்படுத்தும் இயல்புநிலை முறை):**  
  For Union deductions (cattle feed, LN2, bonus splits, TDS, insurance) and Union additions (BMC honorarium, others), the app computes:  
  **Net Settled Amount = Last Year Settled + Current Year Gross (all 12 months) − Pending (March unsettled bill)**  
  Only the **Net Settled Amount** enters Receipts & Charges and bank reconciliation. The **Pending** part stays inside the Closing Balance of Sundry Debtors (Union Milk Sales) or the respective pending schedule.
  *(தமிழ்)*: ஒன்றிய பிடித்தங்கள் மற்றும் கூடுதல் வரவுகளுக்கு **கடந்த ஆண்டு வசூலானது + நடப்பு ஆண்டு (12 மாத மொத்தம்) − மார்ச் நிலுவைப் பில்** என்ற முறையில் நிகரத் தொகை கணக்கிடப்பட்டு வங்கி மற்றும் வரவு செலவு கணக்கில் சேர்க்கப்படுகிறது. நிலுவைப் பகுதி அடுத்த ஆண்டு வரவேண்டிய இருப்பாகத் தொடரும்.

- **What changes if an accountant disagrees (மாற்றம் கோரினால் என்ன மாறும்):**  
  If the society already removed March pending deductions from the Current Year table (so Current Year shows only 11 cash-settled months), entering those same deductions again inside the Pending section would subtract them **twice** and fail the Union-vs-Bank cross-check. In that case, the Pending deductions/additions column should be entered as `₹0` (or the Current Year table should include all 12 months).

- **Worked Example (எடுத்துக்காட்டு):**  
  - Opening Union Due (Last Year Pending): `₹50,000`  
  - 12-Month Union Milk Sales: `₹10,00,000`  
  - March Unpaid Union Milk Bill (Pending Due): `₹90,000`  
  - Current-Year 12-Month Cattle Feed Deduction: `₹1,10,000`, of which March Pending Cattle Feed is `₹10,000`  
  - **App Calculation:**  
    - Net Settled Union Milk Due = `₹50,000 + ₹10,00,000 − ₹90,000 = ₹9,60,000`  
    - Net Settled Cattle Feed Deduction = `₹0 + ₹1,10,000 − ₹10,000 = ₹1,00,000`  
    - Expected Bank Receipt from Union = `₹9,60,000 − ₹1,00,000 = ₹8,60,000`  
    - Closing Union Receivable in Schedule 5 = `₹90,000`

- **Decision (முடிவு):** `[ ] Agree with default (சரி)   [ ] Change needed (மாற்றம் தேவை)`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q2 — Union Received Column (Schedule 5 Column C) When Bank Receipt Differs
### Q2 — வங்கி வரவு வேறுபடும் போது அட்டவணை 5 ஒன்றிய வரவு (பத்தி C) கணக்கீடு

- **Default used by the app:**  
  Schedule 5 (`Union milk sales – Received`) uses the **calculated settled milk due** (`Opening Due + Current Sales − Closing Pending Due`) so Schedule 5 Closing always equals the entered March Pending Due, while the **Union Receipt Cross-Check** turns red whenever Bank cash differs from the calculated receipt.
  *(தமிழ்)*: அட்டவணை 5-ல் `ஒன்றிய பால் விற்பனை – வசூலானது (C)` மதிப்பு `தொடக்க நிலுவை + விற்பனை − இறுதி நிலுவை` அடிப்படையில் கணக்கிடப்படுகிறது. இதனால் இறுதி இருப்பு எப்போதும் மார்ச் நிலுவையாக இருக்கும்; வங்கி வரவு வேறுபட்டால் சரிபார்ப்பு மையத்தில் சிவப்பு எச்சரிக்கை காட்டும்.

- **What changes if an accountant disagrees:**  
  If Schedule 5 Received were taken directly from raw Bank credits before fixing Union deductions/pending, Schedule 5 Closing would temporarily distort the actual March bill receivable until all Union lines match, and Receipts & Charges could still stay balanced around an unverified receivable. The app instead requires fixing the discrepancy so Final export is unlocked only when Bank matches Union.

- **Worked Example:**  
  - Opening Due `₹50,000` + Sales `₹10,00,000` − Closing Pending `₹90,000` = `₹9,60,000` gross Union clearance (`₹8,60,000` net Bank cash after `₹1,00,000` deductions).  
  - If user mistakenly types `₹8,50,000` in Bank, Schedule 5 Closing stays `₹90,000`, and the Union Cross-Check alerts a `₹10,000` mismatch pointing straight to Union/Bank.

- **Decision:** `[ ] Agree with default   [ ] Change needed`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q3 — Counter-Entry Leg for Custom/Extra Milk Sales
### Q3 — பிற / கூடுதல் பால் விற்பனை வகைகளுக்கான எதிர் பதிவு

- **Default used by the app:**  
  - **Local Sales (`உள்ளூர் விற்பனை`)** go to Receipts & Charges (Sales) + Trading Income + Day Book Cash Receipts (cash increases).  
  - **Union Cow / Buffalo (`ஒன்றியம் – பசு / எருமை`)** go to R&C Sales + Trading + Schedule 5 Union Receivable (`Col B Paid`).  
  - **Staff Free Milk (`ஊழியர் இலவசப் பால்`)** goes to R&C Sales + Trading + Schedule 2 E&C Expenses (`Col A Paid`).  
  - **Any manually added Extra Milk Sale** defaults to **Cash Receipt (Day Book)** unless the user picks Sundry Debtor (`Sch 5`), Expense (`Sch 2`), or direct Bank Receipt.

- **What changes if an accountant disagrees:**  
  If a society sells milk on credit to a hostel or private buyer instead of cash, picking **Sundry Debtor (`Sch 5`)** moves the balance into Closing Sundry Debtors on the Balance Sheet instead of Cash in hand.

- **Worked Example:**  
  Hostel milk sale `₹12,000` on credit → Sales increase by `₹12,000`; selecting **Sundry Debtor** puts `₹12,000` in Schedule 5 (Asset) and keeps Cash untouched until payment arrives in Cash Book / Bank.

- **Decision:** `[ ] Agree with default   [ ] Change needed`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q4 — "Other Liabilities" Entered Directly Without a Matching Asset / Opening Entry
### Q4 — நேரடியாக உள்ளிடப்படும் "பிற பொறுப்புகள்" சமநிலை விளைவு

- **Default used by the app:**  
  Adding a non-zero current-year amount inside **Other Liabilities** on the Manual Adjustments screen increases Balance Sheet Liabilities directly by that amount **without** creating cash, bank, purchase, or expense on Receipts & Charges or P&L. Therefore, the **Balance Sheet Agreement Check** will fail unless an equal asset/expense/creditor adjustment already exists or that liability came from **Opening Balance** or **Schedule 4 Sundry Creditors**.
  *(தமிழ்)*: நடப்பு ஆண்டில் "பிற பொறுப்புகள்" என நேரடியாக ஒரு தொகையை உள்ளீடு செய்தால், இருப்புநிலைக் குறிப்பில் பொறுப்புகள் மட்டும் அதிகரித்து சொத்துகளுக்குச் சமமாகாது. எனவே உண்மையான புதிய பொறுப்புகளை **அட்டவணை 4 (கொடுபட வேண்டியவை)** மூலமாகவோ அல்லது முந்தைய ஆண்டு வந்திருந்தால் **தொடக்க இருப்பு** மூலமாகவோ பதிவு செய்ய வேண்டும்.

- **What changes if an accountant disagrees:**  
  If cooperative audit rules have a specific Balance Sheet "Other Liabilities" provision created directly out of Profit & Loss (`Debit P&L Expense / Credit Other Liabilities`), that amount should be entered in **Other Provisions** (`P&L` → `Balance Sheet Provisions`) rather than unlinked `Other Liabilities`, or paired with a Sundry Debtor / Expense schedule line so double-entry holds.

- **Worked Example:**  
  - Suppose Opening Balance is balanced at `₹5,00,000 = ₹5,00,000`.  
  - Entering `₹15,000` in Manual "Other Liabilities" makes Liabilities `₹5,15,000` vs Assets `₹5,00,000` → Check #6 blocks Final export (`₹15,000` difference).  
  - Moving that `₹15,000` into **Other Provisions** (when charged to current-year P&L) reduces Net Profit by `₹15,000` and increases Provisions by `₹15,000` → Liabilities remain `₹5,00,000`, perfectly balanced.

- **Decision:** `[ ] Agree with default   [ ] Change needed`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q5 — Carrying Forward Provisions, Other Liabilities, and Netting Undivided Profit vs Accumulated Loss
### Q5 — அடுத்த ஆண்டிற்கு ஒதுக்கீடுகள், பிற பொறுப்புகள் மற்றும் இலாப–நட்ட நிகர மாற்றம்

- **Default used by the app:**  
  1. When closing Year `N` and opening Year `N+1`, **Provisions**, **Other Liabilities**, and **Accumulated Loss** closing balances carry forward automatically into Year `N+1` Opening Balances so the Opening Balance Sheet matches `N`'s Closing Balance Sheet to the paisa.
  2. By default (`Net Prior Profit & Loss on Carry-Forward = ON`), Year `N`'s remaining Undivided Profit (`Opening Undivided Profit − Sch 6 Appropriations + Current Net Profit`) and Accumulated Loss (`Opening Accumulated Loss + Current Net Loss`) are **netted into one figure** for Year `N+1` Opening:
     - If net > 0 → carries into `N+1` **Undivided Profit O/B**.
     - If net < 0 → carries into `N+1` **Accumulated Loss O/B**.
  *(தமிழ்)*: ஆண்டு முடிவில் `ஒதுக்கீடுகள்`, `பிற பொறுப்புகள்`, `திரண்ட நட்டம்` ஆகியவை அடுத்த ஆண்டின் தொடக்க இருப்பாக தானாக எடுத்துச் செல்லப்படும். மேலும், `முந்தைய பிரித்த இலாபம் + நடப்பு இலாபம்` மற்றும் `திரண்ட நட்டம் + நடப்பு நட்டம்` ஆகியவை நிகரப்படுத்தப்பட்டு ஒன்றாக அடுத்த ஆண்டிற்குக் கொண்டு செல்லப்படும்.

- **What changes if an accountant disagrees:**  
  In Settings → Accounting Assumptions (while the year is still Draft), turning **Net Prior Profit & Loss = OFF** keeps prior Undivided Profit (`Liabilities side`) and Accumulated Loss (`Assets side`) as **two separate gross lines** on Year `N+1` until the General Body passes a write-off resolution.

- **Worked Example:**  
  - At closing of `2024-25`, Society has unappropriated `Undivided Profit = ₹25,000` and `Prior Accumulated Loss = ₹40,000`.  
  - **With Netting ON (Default):** `2025-26` starts with `Undivided Profit O/B = ₹0` and `Accumulated Loss O/B = ₹15,000`.  
  - **With Netting OFF:** `2025-26` starts with BOTH `Undivided Profit O/B = ₹25,000` (Liabilities) AND `Accumulated Loss O/B = ₹40,000` (Assets). Both sides stay balanced either way.

- **Decision:** `[ ] Keep Netting ON (Default)   [ ] Switch Netting OFF (Keep Separate)`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q6 — Schedule 6 "Retained Funds" (`Col A = 0`, `Col C = 0`) & Mandatory Pairing with Schedule 7
### Q6 — அட்டவணை 6 தக்கவைக்கப்பட்ட நிதிகள் (A = 0, C = 0) மற்றும் அட்டவணை 7 இணைப்பு

- **Default used by the app:**  
  - Heads marked **Retained** in Schedule 6 (**Reserve Fund / காப்புநிதி**, **Building Fund**, **Cattle Development Fund**, **General Welfare Fund**) always transfer 100% of their allocated `Col B` directly into **Schedule 7 (`Transfer from profit Col B`)**. They never accumulate payable balances (`A = 0`, `C = 0`) in Schedule 6; any spending from those funds is recorded via Day Book `2i` → **Schedule 7 `Utilised (Col C)`**.
  - Any custom **Retained** head added to Schedule 6 must have a matching fund head in Schedule 7, otherwise checks block Final export.
  - Heads marked **Payable** (**Co-op R&D Fund**, **Co-op Education Fund**, **Employees Bonus**, **Members Dividend**, **Members Bonus**) stay in Schedule 6, track `Col A` (O/B Payable) + `Col B` (New Share) − `Col C` (Paid), and only **Payable closing balances** appear on the Balance Sheet under Net Profit Share Payable.
  *(தமிழ்)*: காப்புநிதி, கட்டிட நிதி போன்ற **தக்கவைக்கப்பட்ட நிதிகள் (Retained)** அட்டவணை 6-ல் இருந்து நேரடியாக **அட்டவணை 7 (நிரந்தர நிதிகள்)**-க்கு மாற்றப்படும்; இவற்றின் பயன்பாடு அட்டவணை 7 பத்தி C-ல் மட்டுமே பதியப்படும். கல்வி நிதி, R&D நிதி, ஊழியர்/உறுப்பினர் போனஸ், டிவிடெண்ட் ஆகிய **செலுத்த வேண்டியவை (Payable)** மட்டுமே அட்டவணை 6-ல் நிலுவை காட்டும்.

- **What changes if an accountant disagrees:**  
  If an auditor treats a statutory fund (for example, Building Fund or Reserve Fund) as a cash-payable statutory remittance to the department instead of a permanent society reserve, it must be marked **Payable** instead of Retained so its unpaid closing balance appears under Schedule 6 Liabilities rather than Schedule 7 Reserves.

- **Worked Example:**  
  - Undivided Profit O/B = `₹1,00,000`. Society allocates `25% Reserve Fund (₹25,000)` and `₹10,000 Co-op Education Fund`.  
  - Reserve Fund `₹25,000` moves into **Schedule 7 Col B** (added to `₹1,50,000` Reserve O/B → `₹1,75,000` Reserve on Balance Sheet).  
  - Co-op Education Fund `₹10,000` stays in **Schedule 6** (`O/B ₹3,000 + ₹10,000 − Paid ₹3,000 = ₹10,000` Payable on Balance Sheet).

- **Decision:** `[ ] Agree with default   [ ] Change needed`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q7 — Schedule 6 Base Profit (`Undivided Profit O/B` vs Editable Override) & Percentage Rounding
### Q7 — அட்டவணை 6 சதவீத கணக்கீட்டு அடிப்படைத் தொகை மற்றும் பைசா முழுமையாக்கல்

- **Default used by the app:**  
  1. **Base Profit:** Percentage rows in Schedule 6 calculate against **Undivided Profit O/B** by default (`Editable Default O/B`). If an officer enters an override base (e.g., excluding prior accumulated balances and using only last year's Net Profit), the app still enforces **Check #8**: total allocations (`ΣB`) cannot exceed `Undivided Profit O/B`. No percentages (`25%`, `2%`, etc.) are hard-coded; the user enters every rate/amount.
  2. **Percentage Rounding:** Each percentage head rounds independently to exact paise (`HALF_UP`), and any 1–2 paise difference stays in Undivided Profit (`Each Head Exact Half-Up`).
  *(தமிழ்)*: அட்டவணை 6 சதவீதங்கள் இயல்புநிலையாக **முந்தைய ஆண்டு பிரிக்கப்படாத இலாபம் (Undivided Profit O/B)** மீது கணக்கிடப்படும் (தேவையானால் மாற்றிக் கொள்ளலாம்; ஆனால் மொத்தப் பகிர்வு பிரிக்கப்படாத இலாபத்தை விட அதிகமாகக் கூடாது). ஒவ்வொரு தலைப்பும் தனித்தனியாக பைசாவிற்கு முழுமையாக்கப்படும்.

- **What changes if an accountant disagrees:**  
  In Settings → Accounting Assumptions:  
  - Switch Base Mode to **Locked to Undivided Profit O/B** if manual base overrides must be forbidden.  
  - Switch Percentage Rounding to **Push Residual When Total = 100%** so when percentages add up to exactly `100.00%`, any 1–2 paise rounding residual is automatically absorbed into the last percentage row so unallocated profit is `₹0.00`.

- **Worked Example:**  
  - Suppose Base Profit = `₹100.01`, divided `50.00%` Reserve + `50.00%` Bonus = `₹50.005 + ₹50.005`.  
  - **Default (`Each Exact Half-Up`):** Both round to `₹50.01 + ₹50.01 = ₹100.02` → Wait: `100.01 × 33.33%` vs `1/3`! Let's take `₹100.00` split `33.33% + 33.33% + 33.34%` on `₹100.01`: `33.33 + 33.33 + 33.34 = ₹100.00` (`₹0.01` residual stays in Undivided Profit under Default, whereas **Push Residual When 100%** adds `₹0.01` to the final head so `33.33 + 33.33 + 33.35 = ₹100.01`!).

- **Decision:** `[ ] Agree with defaults   [ ] Lock Base / Change Rounding Mode`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q8 — Bank "Payment Returned Due to Error" (Negative Expense / Liability Reversal)
### Q8 — தவறுதலாகச் சென்ற வங்கித் தொகை திரும்புதல் (எதிர்மறைச் சரிசெய்தல்)

- **Default used by the app:**  
  When an amount paid earlier comes back into the Bank due to an error (`Bank Credit – Payment returned due to error`), the app **does not** show it as Misc Income (`Sch 3`). Instead, the user picks the original target (e.g., `Schedule 2 – Salary`, `Schedule 4 – Creditor`, etc.) and the app **subtracts** it from that original Charge column (`negative posting`), keeping R&C balanced and Expenses accurate.
  *(தமிழ்)*: முன்பு செலுத்திய தொகை தவறால் வங்கிக்குத் திரும்ப வரும் போது, அதைப் `பிற வருமானம்` எனக் காட்டாமல் முதலில் பதிந்த செலவு/கொடுபட வேண்டிய தலைப்பில் இருந்து **கழித்து (எதிர்மறைப் பதிவு)** காட்டுகிறது.

- **What changes if an accountant disagrees:**  
  If cooperative audit prefers showing returned prior-year payments as Misc Income (`Schedule 3`) instead of netting against current-year Expense, the entry should be entered under **Bank Credit – Misc Income (`Sch 3 A`)** instead of Error Return.

- **Worked Example:**  
  - Staff Salary paid in cash = `₹72,000` (`Sch 2 A`). Excess NEFT refund credited back in Bank = `₹2,000`.  
  - **App Net Salary (`Sch 2`):** `₹72,000 − ₹2,000 = ₹70,000` on P&L, Bank increases by `+₹2,000`.

- **Decision:** `[ ] Agree with default (Net against original head)   [ ] Treat prior-year refunds as Misc Income`  
  **Auditor Note / குறிப்பு:** ____________________________________________________

---

## Q9 — Verification of Standard Bilingual Glossary (`181` Terms)
### Q9 — தமிழ்–ஆங்கில சொற்களஞ்சியம் (181 சொற்கள்) சரிபார்ப்பு

- **Default used by the app:**  
  The app bundles a bilingual cooperative audit dictionary covering schedules, column headings, statutory funds, and validation messages. All `181` terms are currently marked **Unreviewed** (`Settings → Unreviewed Glossary Terms`) until a cooperative auditor verifies the official department Tamil phrasing.
- **What changes if an accountant disagrees:**  
  Any phrasing changes identified during review can be updated cleanly in the glossary list before producing final signed annual reports.

- **Decision:** `[ ] Reviewed & Approved (Attached corrections if any)`

---

## Q10 *(New)* — Split Deduction Odd-Paise Remainder (e.g., Anna Fund `10/11` & `1/11`)
### Q10 *(புதியது)* — பங்கு பிரிக்கும் பிடித்தங்களில் ஒற்றை பைசா மீதி ஒதுக்கீடு

- **Default used by the app:**  
  When a Union deduction is split between Members (Schedule 5) and Society (Schedule 2) — such as **Anna Fund `10/11` Member + `1/11` Society**, **Ex-Gratia `1/2` + `1/2`**, or a custom `X of Y` split — the app calculates:  
  - **Member Share** = rounded to nearest paisa (`Half-Up`), and  
  - **Society Share** = **Total Deduction − Member Share** (so `Member + Society` ALWAYS equals the exact `Total` down to the last paisa).
  *(தமிழ்)*: உறுப்பினர் பங்கு (`X/Y`) பைசாவிற்கு முழுமையாக்கப்பட்டு, **சங்கப் பங்கு = மொத்தத் தொகை − உறுப்பினர் பங்கு** எனப் பிரிக்கப்படுவதால் இரண்டும் சேர்ந்து எப்போதும் மொத்தத் தொகைக்குச் சமமாக இருக்கும்.

- **What changes if an accountant disagrees:**  
  For large-rupee splits where paise are zero (most multiples of ₹11), both methods match identically. On odd paise, rounding both shares independently could drift from the bank settlement by `₹0.01`, breaking R&C by 1 paisa; subtracting from total avoids 1-paisa imbalances.

- **Worked Example:**  
  Anna Fund total deduction = `₹100.00`.  
  - `10/11` of `₹100.00` = `₹90.9090…` → Member Share rounds to **`₹90.91`**.  
  - Society Share = `₹100.00 − ₹90.91` = **`₹9.09`**.  
  - `₹90.91 + ₹9.09 = ₹100.00` (zero drift).

- **Decision:** `[ ] Agree with default   [ ] Society share primary / Member remainder`

---

## Q11 *(New)* — Blocking Final Export on Negative Creditor/Debtor Unless Confirmed
### Q11 *(புதியது)* — எதிர்மறை வரவேண்டிய / கொடுபட வேண்டிய இருப்புகளை உறுதிப்படுத்துதல்

- **Default used by the app:**  
  Whenever any Schedule 4 Creditor or Schedule 5 Debtor closes below `₹0.00`, **Check #9** flags it as an error (usually caused by a misposted receipt/payment or flipped creditor/debtor head) and **blocks Final PDF/Excel export**. Only if the accountant explicitly reviews and confirms that exact closing figure (e.g., genuine member overpayment / advance) does Check #9 pass; if the balance later changes by even `₹0.01`, confirmation resets automatically.

- **What changes if an accountant disagrees:**  
  Nothing changes in numbers; this is purely an audit safeguard preventing accidental posting errors from slipping into final signed statements.

- **Worked Example:**  
  - Cattle Feed Receivable (`Sch 5`) has Opening `₹5,000` + Paid `₹10,000` − Received `₹18,000` = **`−₹3,000`**.  
  - App blocks Final export until either fixed or explicitly confirmed as a `₹3,000` member advance credit; changing Paid to `₹12,000` makes Closing `−₹1,000` and forces re-confirmation.

- **Decision:** `[ ] Keep safeguard ON (Default)   [ ] Change warning threshold`

---

## Q12 *(New)* — Automatic Double-Entry for Cash, Bank Transfers & Fixed Deposits (No Manual Duplicate Entry)
### Q12 *(புதியது)* — ரொக்கம், வங்கிப் பரிமாற்றம் மற்றும் நிரந்தர வைப்பு தானியங்கி பதிவுகள்

- **Default used by the app:**  
  - Local milk sales entered on **Milk Data**, Cash deposits/withdrawals entered on **Bank**, and Fixed Deposits placed/matured entered on **Schedule 8** automatically appear as locked rows on the **Day Book** (and R&C).  
  - FD Interest and Bank Interest received in Bank/Day Book go to **Schedule 3 (`Misc Income`)**, while Bank Commission paid in Bank goes to **Schedule 2 (`E&C Expenses`)**.  
  - Users never type Bank transfers or FD cash legs twice manually in Day Book.

- **What changes if an accountant disagrees:**  
  If a staff member types a Bank Cash Withdrawal again inside Day Book manual receipts, Cash in hand will double-count that withdrawal and fail R&C / Balance Sheet checks until the duplicate manual row is removed.

- **Worked Example:**  
  - FD Matured = `₹50,000` entered once in **Schedule 8**.  
  - App automatically posts `+₹50,000` to Day Book Receipts (increasing Cash C/B), `+₹50,000` to R&C Receipts (`FD Received`), and subtracts `₹50,000` from Schedule 8 Closing FD Asset — balanced automatically.

- **Decision:** `[ ] Agree with single-source automation   [ ] Adjust rule`

---

## Sign-Off / ஒப்புதல்
- **Cooperative Auditor / Senior Accountant Name:** _______________________________
- **Signature & Seal / கையொப்பம் & முத்திரை:** _______________________________
- **Date / தேதி:** _______________________________

