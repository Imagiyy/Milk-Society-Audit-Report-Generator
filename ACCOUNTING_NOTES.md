# Accounting Proofs & Questions for Cooperative Auditor (`ACCOUNTING_NOTES.md`)

This document states the exact algebraic argument showing why **Receipts & Charges (R&C)** and the **Balance Sheet** balance whenever opening balances agree (`Opening Liabilities == Opening Assets`) and all entries are mapped through `PostingRuleTable`.

Every step that depends on cooperative accounting policy rather than pure algebraic identity is explicitly flagged in **Section 3 (Questions for Accountant Review)** instead of guessing.

---

## 1. Proof That Receipts & Charges (R&C) Balances

Let all amounts be in exact integer paise (`Money`).

### 1.1 Day Book (Cash) Identity (Section 7.4)
By definition in `StatementBuilder`:
$$\text{Cash}_{CB} = \text{Cash}_{OB} + \text{DB}_1 - \text{DB}_2$$
Rearranging:
$$\text{Cash}_{OB} + \text{DB}_{1,\text{manual}} + \text{DB}_{1,\text{auto}} = \text{DB}_{2,\text{manual}} + \text{DB}_{2,\text{auto}} + \text{Cash}_{CB}$$
where:
- $\text{DB}_{1,\text{auto}} = \text{LocalMilkSales} + \text{BankCashWithdrawn} + \text{FDMatured}$
- $\text{DB}_{2,\text{auto}} = \text{BankCashDeposited} + \text{FDPlaced}$

### 1.2 Bank Identity (Section 7.6)
$$\text{Bank}_{Dr} = \text{BankCashWithdrawn} + \text{BankCommission} + \text{Bank}_{Dr,\text{Other}}$$
$$\text{Bank}_{Cr} = \text{UnionCashEntered} + \text{BankMiscIncome} + \text{ErrorReversals} + \text{BankCashDeposited} + \text{Bank}_{Cr,\text{Other}}$$

### 1.3 Pairing Every R&C Line Across Receipts & Charges
Every non-zero entry maps onto R&C Receipts and R&C Charges in equal-and-opposite pairs:

1. **Cash Book Manual Items (`DB_1_manual` vs `DB_2_manual`):**
   - `1a` Share Capital Rec = Receipts #1 (`Share Capital`)
   - `1b` Direct Misc Income = Receipts #2 (`Sch 3 A`)
   - `1c` Debtors Received = Receipts #4 (`Sch 5 C`)
   - `1d` Creditors Received = Receipts #4 (`Sch 4 B`)
   - `2a` Trade Expenses = Charges #3 (`Sch 1 A`)
   - `2b` E&C Expenses = Charges #4 (`Sch 2 A`)
   - `2c` Debtors Paid = Charges #5 (`Sch 5 B`)
   - `2d` Creditors Paid = Charges #5 (`Sch 4 C`)
   - `2f` Net Profit Share Paid = Charges #9 (`Sch 6 C`)
   - `2g` Share Capital Returned = Charges #1 (`Share Capital returned`)
   - `2i` Funds Utilised = Charges #10 (`Sch 7 C`)
   - `2j` Fixed Assets Purchased = Charges #11 (`Fixed assets purchased`)
2. **Inter-Book Transfers (`Bank ↔ Cash`):**
   - `BankCashWithdrawn` in `DB_1_auto` cancels inside Receipts #5 (`Amount received from Bank = Bank_Dr`).
   - `BankCashDeposited` in `DB_2_auto` cancels inside Charges #6 (`Amount deposited in Bank = Bank_Cr`).
3. **Fixed Deposits (`Sch 8`):**
   - `FDMatured` in `DB_1_auto` maps to Receipts #6 (`Fixed Deposit received`).
   - `FDPlaced` in `DB_2_auto` maps to Charges #7 (`Fixed Deposit paid`).
4. **Milk Purchase & Milk Sales (Sections 7.2, 7.3):**
   - `MilkPurchase` posts `+M` to Charges #2 (`Purchases`) and `+M` to Receipts #4 (`Sch 4 B`).
   - `MilkSale LOCAL` posts `+L` to Receipts #3 (`Sales`) and `+L` to `Cash_CB` (Charges #12 via `DB_1_auto`).
   - `MilkSale UNION_*` posts `+U` to Receipts #3 (`Sales`) and `+U` to Charges #5 (`Sch 5 B`).
   - `MilkSale STAFF_FREE` posts `+F` to Receipts #3 (`Sales`) and `+F` to Charges #4 (`Sch 2 A`).
   - `MilkSale OTHER` posts `+X` to Receipts #3 (`Sales`) and `+X` to its configured counter-leg (`DayBookReceipt`, `Sch 5 B`, `Sch 2 A`, or `BankCredit`).
5. **Non-Cash Bank Items (Section 7.6):**
   - `BankCommission` (`+K`) appears in Receipts #5 (`Bank_Dr`) and Charges #4 (`Sch 2 A`).
   - `BankMiscIncome` (`+I`) appears in Charges #6 (`Bank_Cr`) and Receipts #2 (`Sch 3 A`).
   - `PaymentReturnedError` (`+R`) adds `+R` in Charges #6 (`Bank_Cr`) and `-R` in the reversed Charge schedule cell (`Charges` net change = `+R - R = 0`).
   - `Bank D_OTHER / C_OTHER` resolves sign by whether the mapped target area is an outflow (Charges) or inflow (Receipts).
6. **Union Calculation & Deductions/Additions (Section 7.5, Mode `NET_SETTLED_MINUS_PENDING`):**
   - Let $D_{\text{net}} = D_{\text{LY}} + D_{\text{CY}} - D_{\text{Pend}}$ and $A_{\text{net}} = A_{\text{LY}} + A_{\text{CY}} - A_{\text{Pend}}$.
   - Calculated Union cash receipt: $\text{UnionCash}_{\text{calc}} = (U_{OB} + U_{\text{Sales}} - U_{\text{Pend}}) - D_{\text{net}} + A_{\text{net}}$.
   - When Check #5 passes, $\text{UnionCash}_{\text{entered}} = \text{UnionCash}_{\text{calc}}$ appears in Charges #6 (`Bank_Cr`).
   - `Sch 5 Union Received (C)` (Receipts #4) equals $\text{UnionCash}_{\text{calc}} + D_{\text{net}} - A_{\text{net}} = U_{OB} + U_{\text{Sales}} - U_{\text{Pend}}$.
   - Union deductions post $D_{\text{net}}$ net on the Charges side:
     - Purchases (`1a`): `+D_a` (Charges Purchases) `+ D_a` (Charges Sch 5 B) `- D_a` (Receipts Sales) = `+D_a` net Charges.
     - Trade expenses (`1b`), Other dues (`1c`), Split member+society (`1d`, exact paise remainder): `+D_b + D_c + D_d` net Charges.
   - Union additions post $A_{\text{net}}$ net on the Receipts side (`Sch 4 B` / mapped inflow).
   - Therefore: $\text{Receipts} - \text{Charges} = (\text{UnionCash}_{\text{calc}} + D_{\text{net}} - A_{\text{net}}) - \text{UnionCash}_{\text{entered}} - D_{\text{net}} + A_{\text{net}} = 0$.
7. **Schedule 6 Divided Share:**
   - $\Sigma B$ appears identically on Receipts #7 and Charges #8 (`Divided Share`).

Hence **$\text{R\&C Receipts} \equiv \text{R\&C Charges}$** to the paisa whenever Check #5 passes and every entry is mapped.

---

## 2. Proof That the Balance Sheet Balances

Assume Opening Balance Sheet agrees: $\text{Opening Assets} = \text{Opening Liabilities}$.

Let $\Delta X = X_{\text{closing}} - X_{\text{opening}}$. From the R&C identity ($\text{Receipts} - \text{Charges} = 0$), separating Cash, Bank, FD, Debtors, Creditors, Share Capital, Fixed Assets, Sch 6/7 cash outflows, and Revenue/Expense cash-settled totals gives:

$$\Delta \text{Cash} + \Delta \text{Bank} + \Delta \text{FD} + \Delta \text{Debtors} + \text{FA}_{\text{purch}} - \Delta \text{ShareCapital} - \Delta \text{Creditors} + \Sigma C_{\text{Sch6}} + \Sigma C_{\text{Sch7}} = \text{Sales} - \text{Purchases} + \text{Sch3}_A - \text{Sch1}_A - \text{Sch2}_A$$

Now examine the remaining Balance Sheet deltas (when `ManualAdjustments.otherLiabilities == 0`):
- $\Delta \text{Stock} = \text{ClosingStock} - \text{OpeningStock}$
- $\Delta \text{IncomeReceivable} = \text{Sch3}_B - \text{Sch3}_C$
- $\Delta \text{OutstandingExpenses} = (\text{Sch1}_B + \text{Sch2}_B) - (\text{Sch1}_C + \text{Sch2}_C)$
- $\Delta \text{FixedAssets}_{\text{non-cash}} = -\text{Depreciation}$
- $\Delta \text{Provisions} = +\text{OtherProvisions}$
- $\Delta \text{Reserves (Sch 7)} = \Sigma B_{\text{retained}} - \Sigma C_{\text{Sch7}}$
- $\Delta \text{Sch6 Payable} = \Sigma B_{\text{payable}} - \Sigma C_{\text{Sch6}}$
- $\Delta \text{Undivided Profit (pre-current)} = -\Sigma B = -(\Sigma B_{\text{retained}} + \Sigma B_{\text{payable}})$

Summing the Trading + P&L accrual adjustments:
$$\text{NetProfit} - \text{NetLoss} = (\text{Sales} + \text{ClosingStock} - \text{OpeningStock} - \text{Purchases} - \text{Sch1}_{\text{total}}) + \text{Sch3}_{\text{total}} - \text{Sch2}_{\text{total}} - \text{Depreciation} - \text{OtherProvisions}$$
where $\text{Sch1}_{\text{total}} = \text{Sch1}_A + \text{Sch1}_B - \text{Sch1}_C$, etc.

Substituting into $\Delta \text{Assets} - \Delta \text{Liabilities}$:
- All reserve/profit-division terms cancel: $(\Sigma B_{\text{retained}} - \Sigma C_{\text{Sch7}}) + (\Sigma B_{\text{payable}} - \Sigma C_{\text{Sch6}}) - \Sigma B + \Sigma C_{\text{Sch6}} + \Sigma C_{\text{Sch7}} = 0$.
- Every revenue, purchase, expense, accrual delta, stock delta, depreciation, and provision cancels identically against $(\text{NetProfit} - \text{NetLoss})$.

Hence **$\text{BS Liabilities} \equiv \text{BS Assets}$** to the paisa.

---

## 3. Questions for Cooperative Accountant Review (Instead of Guessing)

1. **Q1 — Union Pending Section (`D3` / `A3`) Treatment (D2):**
   - Our default (`NET_SETTLED_MINUS_PENDING`) posts `LastYear (+1) + CurrentYear (+1) - Pending (-1)` into Purchases, Sales, Sch 1, Sch 2, Sch 4, and Sch 5 so that R&C balances and Year $N$ pending deductions/additions flow cleanly into Year $N+1$ `LastYear`.
   - *Question:* In TN MPCS practice, does `Section 2 (Current-year)` include all 12 months' deductions (including March's pending bill `Section 3`) so that subtracting `Section 3` gives the actual cash-settled deductions for the audit year, OR does `Section 2` already exclude pending deductions?
2. **Q2 — Schedule 5 Union `Received (C)` When Check #5 Differs:**
   - Currently `Sch 5 Union Received (C)` uses `Calculated Union Receipt + netDeductions - netAdditions` (`= O/B + UnionSales - Pending`), so `Sch 5` closing due always equals the entered `Pending` due while Check #5 flags any mismatch with Bank.
   - *Question:* Confirm this is desired rather than populating `Sch 5` directly from the Bank entry before Check #5 passes.
3. **Q3 — Milk Sales `OTHER` Counter-Posting Leg (Section 7.3):**
   - Section 7.3 specifies R&C Sales and Trading Income for extra milk sales heads without specifying the balancing debit leg.
   - *Question:* Confirm whether extra milk sales heads can settle via Cash (Day Book Part 1), Sundry Debtor (`Sch 5 B`), E&C Expense (`Sch 2 A`), or direct Bank deposit, or whether only Cash/Debtor apply.
4. **Q4 — `ManualAdjustments.otherLiabilities` Double-Entry Offset (Section 4 & 12):**
   - Entering a non-zero `ManualAdjustments.otherLiabilities` in the current year without an offsetting Opening Balance, Creditor, Cash, or Expense entry will cause Balance Sheet Liabilities to exceed Assets by that amount.
   - *Question:* Should current-year `Other liabilities` always originate from Opening Balance / Sundry Creditors, or is there an associated P&L charge/asset head?
5. **Q5 — Carry-Forward of Prior `Provisions` & `Accumulated Loss` (Sections 7.1 & 12):**
   - Section 7.1 omits `Provisions O/B` and `Accumulated Loss O/B` even though Section 12 includes both on the Balance Sheet. We added `PROVISIONS_OB`, `OTHER_LIABILITIES_OB`, and `ACCUMULATED_LOSS_OB` so Year $N \to N+1$ carry-forward balances.
   - *Question:* When Year $N$ closes with both `Undivided Profit` and `Accumulated Loss`, should Year $N+1$ net them into one equity figure (`netPriorProfitAndLossOnCarryForward = true`) or keep both separate until a general-body write-off resolution?
6. **Q6 — Schedule 6 `RETAINED` Heads `A`/`C` & Custom `RETAINED` Pairing:**
   - Confirm that `RETAINED` heads in Schedule 6 (`Reserve Fund`, `Building Fund`, `Cattle Dev Fund`, `General Welfare Fund`) always have `Last-year payable (A) = 0` and `Paid (C) = 0` in Sch 6 (since utilization happens via `Sch 7 Utilised C`), and any user-added `RETAINED` head in Sch 6 requires a linked head in Sch 7.
7. **Q7 — Schedule 6 Base Profit Override & Rounding (D4 / D5):**
   - Confirm whether statutory percentages (e.g. Reserve Fund, Co-op Education, R&D) apply to `Undivided Profit O/B` or solely to the immediate prior year's `Net Profit`, and confirm `HALF_UP` paise rounding per head.
8. **Q8 — Bank `D_OTHER` / `C_OTHER` / Error Reversals:**
   - Confirm whether "Payment returned due to error" (`Bank Credit c`) can reverse any Charge-side target (`Sch 1 A`, `Sch 2 A`, `Sch 4 C`, `Sch 5 B`, `Sch 6 C`, `Sch 7 C`, `Fixed Assets`, `Share Capital returned`) with a negative sign.
9. **Q9 — Tamil Glossary & `TPD 728` Golden Dataset:**
   - All 181 entries in `glossary/glossary.csv` currently have `reviewed=false`, and `Tpd728GoldenDataset` is marked **`UNVERIFIED BY ACCOUNTANT`** pending real audited society numbers.

