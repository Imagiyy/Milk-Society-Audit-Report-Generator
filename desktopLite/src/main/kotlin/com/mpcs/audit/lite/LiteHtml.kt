package com.mpcs.audit.lite

internal fun liteHtmlPage(token: String): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1"/>
<title>Milk Audit Lite · Sanzo Wada Edition</title>
<style>
  :root {
    --washi: #faf7f0;
    --washi-sub: #f3efe6;
    --card: #ffffff;
    --border: #e2dcd0;
    --sumi: #1b212a;
    --nezumi: #4a5462;
    --ai: #1b365d;
    --ai-dark: #122643;
    --ai-wash: #e9eff7;
    --shu: #b03f24;
    --shu-wash: #fbece8;
    --pass: #1a5e43;
    --pass-bg: #e5f3ec;
    --warn: #8a510a;
    --warn-bg: #faf1de;
    --fail: #a3262a;
    --fail-bg: #fce8e8;
  }
  * { box-sizing: border-box; }
  body {
    font-family: "Noto Sans", "Noto Sans Tamil", "Segoe UI", sans-serif;
    margin: 0; background: var(--washi); color: var(--sumi);
    font-size: clamp(13px, 1vw + 10px, 15px); line-height: 1.5;
  }
  header {
    background: linear-gradient(90deg, var(--ai-dark), var(--ai), #234678);
    color: #fff; padding: 14px clamp(14px, 3vw, 28px);
    display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px;
  }
  header h1 { margin: 0; font-size: clamp(16px, 2vw, 20px); }
  header small { display: block; color: #dbe6f4; font-size: 12px; margin-top: 2px; }
  .header-actions { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
  .btn-outline-light {
    background: rgba(255,255,255,0.12); border: 1px solid rgba(255,255,255,0.55);
    color: #fff; padding: 7px 12px; border-radius: 8px; cursor: pointer; font-weight: 600;
  }
  .badge { background: var(--shu); color: #fff; padding: 5px 11px; border-radius: 999px; font-size: 12px; font-weight: 700; }
  .wrap { max-width: 1180px; margin: 0 auto; padding: 16px clamp(12px, 2.5vw, 24px); }
  .walkthrough {
    background: var(--card); border: 1px solid var(--border); border-left: 5px solid var(--shu);
    border-radius: 12px; padding: 14px 16px; margin-bottom: 16px;
    box-shadow: 0 2px 10px rgba(27,54,93,0.06);
  }
  .walkthrough-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
  .walkthrough-steps { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 10px; margin-top: 12px; }
  .step-box { background: var(--washi); border: 1px solid var(--border); border-radius: 10px; padding: 10px; }
  .step-box b { color: var(--shu); font-size: 12px; text-transform: uppercase; letter-spacing: 0.03em; }
  .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 420px), 1fr)); gap: 16px; }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 14px;
    padding: 16px; box-shadow: 0 2px 10px rgba(27,54,93,0.05);
  }
  .card-title { display: flex; align-items: center; gap: 8px; margin: 0 0 6px 0; font-size: 16px; color: var(--ai); font-weight: 700; }
  .step-num {
    width: 24px; height: 24px; border-radius: 50%; background: var(--shu); color: #fff;
    display: inline-flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; flex-shrink: 0;
  }
  .pointer {
    background: var(--ai-wash); color: var(--ai); border-radius: 8px; padding: 7px 10px;
    font-size: 12px; margin-bottom: 12px; border: 1px solid #d5e0ef;
  }
  input, select, button {
    padding: 8px 11px; border-radius: 8px; border: 1px solid var(--border); font-size: 13px;
    font-family: inherit;
  }
  input:focus, select:focus { outline: 2px solid var(--ai); border-color: var(--ai); }
  button { background: var(--ai); color: #fff; border: none; cursor: pointer; font-weight: 600; min-height: 36px; }
  button.shu { background: var(--shu); }
  button.ghost { background: #fff; color: var(--ai); border: 1px solid var(--ai); }
  .row { display: flex; gap: 8px; margin-bottom: 10px; flex-wrap: wrap; align-items: center; }
  .row > * { flex: 1 1 auto; }
  .row > button { flex: 0 0 auto; }
  .tabs { display: flex; gap: 6px; margin-bottom: 10px; flex-wrap: wrap; }
  .tab { background: var(--washi-sub); color: var(--sumi); border: 1px solid var(--border); padding: 6px 12px; border-radius: 8px; }
  .tab.active { background: var(--ai); color: #fff; border-color: var(--ai); }
  .kpi { display: flex; justify-content: space-between; gap: 10px; padding: 7px 0; border-bottom: 1px solid #eeeae0; font-size: 13px; }
  .pill { padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 700; }
  .pass { background: var(--pass-bg); color: var(--pass); }
  .warn { background: var(--warn-bg); color: var(--warn); }
  .fail { background: var(--fail-bg); color: var(--fail); }
  #msg {
    background: var(--pass-bg); color: var(--pass); border: 1px solid #b8dfcb;
    padding: 10px 14px; border-radius: 10px; margin-bottom: 14px; display: none; font-weight: 600;
  }
</style>
</head>
<body>
<header>
  <div>
    <h1>🥛 MPCS Audit Lite · பால் சங்க தணிக்கை (WebView2)</h1>
    <small>Japanese 3-Color Editorial UI · Same Kotlin Accounting Engine as Android</small>
  </div>
  <div class="header-actions">
    <button class="btn-outline-light" onclick="toggleGuide()">How It Works / வழிகாட்டி</button>
    <span class="badge">v1.5.0 · Offline Vault</span>
  </div>
</header>

<div class="wrap">
  <div id="msg"></div>

  <div id="tour" class="walkthrough">
    <div class="walkthrough-head">
      <strong style="color:var(--ai)">Walkthrough · எப்படி பயன்படுத்துவது</strong>
      <button class="ghost" onclick="toggleGuide()">Hide / மறை</button>
    </div>
    <div class="walkthrough-steps">
      <div class="step-box"><b>Step 1 · Society &amp; Year</b><br/>Create a Society (e.g. TPD728) and open a Financial Year (2024-25).</div>
      <div class="step-box"><b>Step 2 · Quick Entries</b><br/>Switch tabs inside Step 2 for Opening O/B, Cash Day Book, or Bank Debits/Credits.</div>
      <div class="step-box"><b>Step 3 · Live Totals &amp; Export</b><br/>Kotlin computes R&amp;C, Profit &amp; Balance Sheet live. Export PDF, Excel, or .msar.</div>
      <div class="step-box"><b>Step 4 · Clear Checks</b><br/>Review all 10 Audit Checks before transferring .msar to Desktop Full or Android.</div>
    </div>
  </div>

  <div class="grid">
    <div class="card">
      <h2 class="card-title"><span class="step-num">1</span> Society &amp; Year / சங்கம் &amp; ஆண்டு</h2>
      <div class="pointer">Pointer: Select an active society &amp; audit year, or create a new one below.</div>
      <div class="row">
        <select id="socSel" onchange="selectSoc(this.value)"></select>
        <select id="yrSel" onchange="selectYr(this.value)"></select>
      </div>
      <div class="row">
        <input id="code" placeholder="Code (e.g. TPD728)"/>
        <input id="nameEn" placeholder="Society Name (EN)"/>
        <button class="shu" onclick="addSoc()">+ Society</button>
      </div>
      <div class="row">
        <input id="yrLabel" value="2024-25"/>
        <button onclick="addYr()">+ Year</button>
      </div>
    </div>

    <div class="card">
      <h2 class="card-title"><span class="step-num">2</span> Quick Ledger Entry / விரைவுப் பதிவு</h2>
      <div class="pointer">Pointer: Switch tabs to record Opening Balance, Day Book, Bank, or Union transactions.</div>
      <div class="tabs">
        <button class="tab active" onclick="showEntryTab('db', this)">Day Book / நாள் புத்தகம்</button>
        <button class="tab" onclick="showEntryTab('mk', this)">Milk / பால்</button>
        <button class="tab" onclick="showEntryTab('ob', this)">Opening / தொடக்கம்</button>
        <button class="tab" onclick="showEntryTab('bk', this)">Bank / வங்கி</button>
        <button class="tab" onclick="showEntryTab('un', this)">Union / ஒன்றியம்</button>
        <button class="tab" onclick="showEntryTab('s9', this)">Sch 9 / அட். 9</button>
      </div>
      <div id="tab-mk" style="display:none">
        <b style="font-size:12px;color:var(--ai)">Milk Purchase / பால் கொள்முதல்</b>
        <div class="row" style="margin-top:4px">
          <select id="mpHead"></select>
          <input id="mpLit" placeholder="Litres (L)"/>
          <input id="mpAmt" placeholder="Amount (₹)"/>
          <button class="shu" id="mpBtn" onclick="saveMilkPurchase()">Save Purchase</button>
          <button class="ghost" id="mpCancel" style="display:none" onclick="resetMilkPurchase()">Cancel</button>
        </div>
        <div id="mpList" style="max-height:110px;overflow:auto;margin-bottom:8px"></div>
        <b style="font-size:12px;color:var(--ai)">Milk Sales / பால் விற்பனை</b>
        <div class="row" style="margin-top:4px">
          <select id="msType" onchange="syncSaleHeadForType()">
            <option value="LOCAL">LOCAL</option>
            <option value="UNION_COW">UNION_COW</option>
            <option value="UNION_BUFFALO">UNION_BUFFALO</option>
            <option value="STAFF_FREE">STAFF_FREE</option>
            <option value="OTHER">OTHER</option>
          </select>
          <select id="msHead"></select>
          <input id="msLit" placeholder="Litres (L)"/>
          <input id="msAmt" placeholder="Amount (₹)"/>
          <button class="shu" id="msBtn" onclick="saveMilkSale()">Save Sale</button>
          <button class="ghost" id="msCancel" style="display:none" onclick="resetMilkSale()">Cancel</button>
        </div>
        <div id="msList" style="max-height:110px;overflow:auto"></div>
      </div>
      <div id="tab-db">
        <div class="row">
          <select id="part" onchange="syncDbCategories()">
            <option value="RECEIPT">RECEIPT / வரவு</option>
            <option value="PAYMENT">PAYMENT / செலவு</option>
          </select>
          <select id="cat" onchange="syncDbHeadingUi()"></select>
        </div>
        <div class="row" id="dbOtherRow" style="display:none">
          <select id="dbOtherHead" onchange="syncDbOtherHead()"></select>
          <input id="dbOtherNote" placeholder="Notes (e.g. details)"/>
        </div>
        <div class="row">
          <select id="dbHead"></select>
          <input id="amt" placeholder="Amount (₹, Tamil digits OK)"/>
          <input id="note" placeholder="Note"/>
          <button class="shu" id="dbBtn" onclick="addDayBook()">Save</button>
          <button class="ghost" id="dbCancel" style="display:none" onclick="resetDb()">Cancel</button>
        </div>
        <div id="dbList" style="max-height:110px;overflow:auto"></div>
      </div>
      <div id="tab-ob" style="display:none">
        <div class="row">
          <select id="obKind" onchange="syncObSubHeads()">
            <option value="CASH_OB">Cash in hand O/B</option>
            <option value="BANK_OB">Cash at bank O/B</option>
            <option value="SHARE_CAPITAL_OB">Share Capital O/B</option>
            <option value="FIXED_ASSETS_OB">Fixed Assets O/B</option>
            <option value="UNDIVIDED_PROFIT_OB">Undivided Profit O/B</option>
            <option value="PROVISIONS_OB">Provisions O/B</option>
            <option value="OTHER_LIABILITIES_OB">Other Liabilities O/B</option>
            <option value="ACCUMULATED_LOSS_OB">Accumulated Loss O/B</option>
            <option value="SCH1_LAST_YEAR_DUE_C">Schedule 1 – Trading Due</option>
            <option value="SCH2_LAST_YEAR_DUE_C">Schedule 2 – E&amp;C Due</option>
            <option value="SCH3_LAST_YEAR_DUE_C">Schedule 3 – Misc Income Due</option>
            <option value="SCH4_CREDITOR_OB">Sundry Creditors O/B (Sch 4)</option>
            <option value="SCH5_DEBTOR_OB">Sundry Debtors O/B (Sch 5)</option>
            <option value="SCH6_PAYABLE_OB">Schedule 6 – Payable O/B</option>
            <option value="SCH7_RESERVE_OB">Schedule 7 – Reserves O/B</option>
            <option value="SCH9_NON_STATUTORY_RESERVE_OB">Schedule 9 – Non-Statutory Reserves O/B</option>
          </select>
        </div>
        <div class="row">
          <select id="obSubHead"></select>
          <input id="obNote" placeholder="Notes"/>
        </div>
        <div class="row">
          <input id="obAmt" placeholder="Opening Amount (₹)"/>
          <button class="shu" id="obBtn" onclick="saveOpening()">Save O/B</button>
          <button class="ghost" id="obCancel" style="display:none" onclick="resetOb()">Cancel</button>
        </div>
        <div class="row">
          <button class="ghost" style="font-size:11px;padding:4px 8px;min-height:28px" onclick="quickObPreset('SCH5_DEBTOR_OB','sys_sch5_union_milk_sales')">Union: Net receivable A (Debtors)</button>
          <button class="ghost" style="font-size:11px;padding:4px 8px;min-height:28px" onclick="quickObPreset('SCH4_CREDITOR_OB','sys_sch4_milk_purchase_payable')">Milk: Net payable A (Creditors)</button>
        </div>
        <div class="row" style="margin-top:4px">
          <input id="priorNsrAmt" placeholder="Prior BS: Non-Statutory Reserves Total (₹)"/>
          <button class="ghost" onclick="savePriorNsr()">Save Prior Non-Statutory Total</button>
          <span id="priorNsrCur" style="font-size:11px;color:var(--nezumi)"></span>
        </div>
        <div id="obList" style="max-height:110px;overflow:auto;margin-bottom:8px"></div>
        <b style="font-size:12px;color:var(--ai)">Schedule 8 – Opening Fixed Deposits (FD) / நிரந்தர வைப்பு</b>
        <div class="row" style="margin-top:4px">
          <select id="fdHead" onchange="toggleFdOther()"></select>
          <input id="fdOtherNote" placeholder="Other Sub-Heading Note" style="display:none"/>
          <input id="fdBank" placeholder="Bank Name"/>
          <input id="fdNo" placeholder="FD #"/>
          <input id="fdOb" placeholder="O/B (₹)"/>
          <button class="shu" id="fdBtn" onclick="saveFd()">Save FD</button>
          <button class="ghost" id="fdCancel" style="display:none" onclick="resetFd()">Cancel</button>
        </div>
        <div id="fdList" style="max-height:95px;overflow:auto;margin-bottom:8px"></div>
        <b style="font-size:12px;color:var(--ai)">Opening Stock / தொடக்க சரக்கு</b>
        <div class="row" style="margin-top:4px">
          <select id="stHead"></select>
          <input id="stQty" placeholder="Qty" value="1.00"/>
          <input id="stRate" placeholder="Rate (₹)"/>
          <button class="shu" id="stBtn" onclick="saveSt()">Save Stock</button>
          <button class="ghost" id="stCancel" style="display:none" onclick="resetSt()">Cancel</button>
        </div>
        <div id="stList" style="max-height:95px;overflow:auto"></div>
      </div>
      <div id="tab-bk" style="display:none">
        <div class="row">
          <select id="bkSide">
            <option value="CREDIT">CREDIT / வரவு</option>
            <option value="DEBIT">DEBIT / பற்று</option>
          </select>
          <select id="bkCat">
            <option value="C_UNION_BILL_PAYMENT">Union Bill Payment</option>
            <option value="C_CASH_DEPOSIT">Cash Deposit</option>
            <option value="D_CASH_WITHDRAWN">Cash Withdrawn</option>
            <option value="D_BANK_COMMISSION">Bank Charges</option>
          </select>
        </div>
        <div class="row">
          <input id="bkAmt" placeholder="Bank Amount (₹)"/>
          <input id="bkNote" placeholder="Note"/>
          <button class="shu" onclick="addBank()">Save Bank</button>
        </div>
      </div>
      <div id="tab-un" style="display:none">
        <div class="row">
          <input id="unPend" placeholder="Union Pending Due C (₹)"/>
          <button class="ghost" onclick="saveUnionPending()">Update Pending</button>
          <span id="unPendCur" style="font-size:12px;color:var(--nezumi)"></span>
        </div>
        <div class="row">
          <select id="unSec">
            <option value="CURRENT_YEAR">CURRENT_YEAR</option>
            <option value="LAST_YEAR">LAST_YEAR</option>
            <option value="PENDING">PENDING</option>
          </select>
          <select id="unDir">
            <option value="DEDUCTION">DEDUCTION (-)</option>
            <option value="ADDITION">ADDITION (+)</option>
          </select>
          <select id="unCat" onchange="syncUnionHeads(false)"></select>
        </div>
        <div class="row">
          <select id="unHead"></select>
          <input id="unAmt" placeholder="Amount (₹)"/>
          <button class="shu" id="unBtn" onclick="saveUn()">Add Union Line</button>
          <button class="ghost" id="unCancel" style="display:none" onclick="resetUn()">Cancel</button>
        </div>
        <div id="unKpis" style="margin-bottom:6px"></div>
        <div id="unList" style="max-height:140px;overflow:auto"></div>
      </div>
      <div id="tab-s9" style="display:none">
        <b style="font-size:12px;color:var(--ai)">Schedule 9 – Non-Statutory Reserves / சட்டப்பூர்வமற்ற காப்பு நிதிகள்</b>
        <div class="row" style="margin-top:4px">
          <select id="s9Head" onchange="toggleS9Other()"></select>
          <input id="s9Other" placeholder="Others – Manual Head Name" style="display:none"/>
        </div>
        <div class="row">
          <input id="s9A" placeholder="O/B A (₹)"/>
          <input id="s9B" placeholder="Reservation Made B (₹)"/>
          <input id="s9C" placeholder="Reservation Released C (₹)"/>
          <button class="shu" onclick="saveSch9()">Save Sch 9</button>
        </div>
        <div id="s9List" style="max-height:160px;overflow:auto"></div>
      </div>
    </div>

    <div class="card">
      <h2 class="card-title"><span class="step-num">3</span> Computed Totals &amp; Export / கணக்கீடு</h2>
      <div class="pointer">Pointer: Files save to your MPCS_Lite_Exports folder; .msar syncs with Android &amp; Desktop Full.</div>
      <div id="kpis"></div>
      <div class="row" style="margin-top:12px">
        <button class="shu" onclick="doExport('pdf')">Export PDF</button>
        <button onclick="doExport('xlsx')">Export Excel (.xlsx)</button>
        <button class="ghost" onclick="doExport('msar')">Export .msar</button>
      </div>
    </div>

    <div class="card">
      <h2 class="card-title"><span class="step-num">4</span> Audit Checks / தணிக்கை சரிபார்ப்பு</h2>
      <div class="pointer">Pointer: All blocking checks must be PASS before final audit submission.</div>
      <div id="checks" style="max-height:240px;overflow:auto;"></div>
    </div>
  </div>
</div>

<script>
const TOK = "$token";
if (window.history && window.location.search.includes('token=')) {
  window.history.replaceState(null, '', '/');
}
function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}
function toggleGuide() {
  const el = document.getElementById('tour');
  el.style.display = (el.style.display === 'none') ? 'block' : 'none';
}
function showEntryTab(which, btn) {
  ['db','mk','ob','bk','un','s9'].forEach(k => document.getElementById('tab-'+k).style.display = (k===which?'block':'none'));
  document.querySelectorAll('.tab').forEach(b => b.classList.remove('active'));
  btn.classList.add('active');
}
let editingMpId = '', editingMsId = '', editingDbId = '', editingObId = '', editingUnId = '', editingFdId = '', editingStId = '', lastLiteState = null;
const DB_CATS = {
  RECEIPT: [
    ['R1B_DIRECT_INCOME_MISC','Misc Income (Sch 3A)'],
    ['R1A_SHARE_CAPITAL_RECEIVED','Share Capital Received'],
    ['R1C_SUNDRY_DEBTOR_RECEIVED','Sundry Debtor Received (Sch 5C)'],
    ['R1D_SUNDRY_CREDITOR_RECEIVED','Sundry Creditor Received (Sch 4B)'],
    ['R1_OTHER','R1_OTHER (Sch_3_Other Incomes / Custom)']
  ],
  PAYMENT: [
    ['P2A_TRADE_EXPENSE','Trade Expense (Sch 1A)'],
    ['P2B_EC_EXPENSE','EC Expense (Sch 2A)'],
    ['P2C_SUNDRY_DEBTOR_PAID','Sundry Debtor Paid (Sch 5B)'],
    ['P2D_SUNDRY_CREDITOR_PAID','Sundry Creditor Paid (Sch 4C)'],
    ['P2F_NET_PROFIT_SHARE_PAID','Net Profit Share Paid (Sch 6C)'],
    ['P2G_SHARE_CAPITAL_RETURNED','Share Capital Returned'],
    ['P2I_FUNDS_UTILISED','Funds Utilised (Sch 7C)'],
    ['P2J_FIXED_ASSET_PURCHASED','Fixed Asset Purchased'],
    ['P2_OTHER','P2_OTHER (Sch_1 / Sch_2 Other Expenses)']
  ]
};
const OB_SCHED_MAP = {
  SCH1_LAST_YEAR_DUE_C:'SCH_1_TRADING_EXPENSES',
  SCH2_LAST_YEAR_DUE_C:'SCH_2_EC_EXPENSES',
  SCH3_LAST_YEAR_DUE_C:'SCH_3_MISC_INCOME',
  SCH4_CREDITOR_OB:'SCH_4_SUNDRY_CREDITORS',
  SCH5_DEBTOR_OB:'SCH_5_SUNDRY_DEBTORS',
  SCH6_PAYABLE_OB:'SCH_6_NET_PROFIT_SHARE',
  SCH7_RESERVE_OB:'SCH_7_RESERVES_FUNDS',
  SCH9_NON_STATUTORY_RESERVE_OB:'SCH_9_NON_STATUTORY_RESERVES'
};
function dbSchedFor(c) {
  return ({
    R1A_SHARE_CAPITAL_RECEIVED:'SHARE_CAPITAL', P2G_SHARE_CAPITAL_RETURNED:'SHARE_CAPITAL',
    R1B_DIRECT_INCOME_MISC:'SCH_3_MISC_INCOME',
    R1C_SUNDRY_DEBTOR_RECEIVED:'SCH_5_SUNDRY_DEBTORS', P2C_SUNDRY_DEBTOR_PAID:'SCH_5_SUNDRY_DEBTORS',
    R1D_SUNDRY_CREDITOR_RECEIVED:'SCH_4_SUNDRY_CREDITORS', P2D_SUNDRY_CREDITOR_PAID:'SCH_4_SUNDRY_CREDITORS',
    P2A_TRADE_EXPENSE:'SCH_1_TRADING_EXPENSES', P2B_EC_EXPENSE:'SCH_2_EC_EXPENSES',
    P2F_NET_PROFIT_SHARE_PAID:'SCH_6_NET_PROFIT_SHARE', P2I_FUNDS_UTILISED:'SCH_7_RESERVES_FUNDS',
    P2J_FIXED_ASSET_PURCHASED:'FIXED_ASSETS',
    R1_OTHER:'SCH_3_MISC_INCOME', P2_OTHER:'SCH_1_TRADING_EXPENSES'
  })[c] || 'SCH_2_EC_EXPENSES';
}
async function api(url, body) {
  const opts = body ? { method: 'POST', headers: {'X-Lite-Token': TOK, 'Content-Type':'application/x-www-form-urlencoded'}, body: new URLSearchParams(body) }
                    : { headers: {'X-Lite-Token': TOK} };
  const r = await fetch(url, opts);
  const data = await r.json();
  if (!r.ok) { showMsg(data.error || 'Error', true); return null; }
  return data;
}
function showMsg(t, isErr) {
  const m = document.getElementById('msg');
  m.textContent = t;
  m.style.background = isErr ? 'var(--fail-bg)' : 'var(--pass-bg)';
  m.style.color = isErr ? 'var(--fail)' : 'var(--pass)';
  m.style.display = 'block';
}
function render(s) {
  if (!s) return;
  lastLiteState = s;
  document.getElementById('socSel').innerHTML = s.societies.map(x => `<option value="${'$'}{esc(x.id)}" ${'$'}{x.id===s.selectedSocietyId?'selected':''}>${'$'}{esc(x.code)} - ${'$'}{esc(x.nameEn)}</option>`).join('');
  document.getElementById('yrSel').innerHTML = s.years.map(x => `<option value="${'$'}{esc(x.id)}" ${'$'}{x.id===s.selectedYearId?'selected':''}>${'$'}{esc(x.label)} (${'$'}{esc(x.status)})</option>`).join('');
  const prevMpH = document.getElementById('mpHead').value;
  document.getElementById('mpHead').innerHTML = (s.milkPurchaseHeads || []).map(h => `<option value="${'$'}{esc(h.id)}">${'$'}{esc(h.label)}</option>`).join('');
  if (prevMpH) document.getElementById('mpHead').value = prevMpH;
  const prevMsH = document.getElementById('msHead').value;
  document.getElementById('msHead').innerHTML = (s.milkSaleHeads || []).map(h => `<option value="${'$'}{esc(h.id)}">${'$'}{esc(h.label)}</option>`).join('');
  if (prevMsH) document.getElementById('msHead').value = prevMsH;
  document.getElementById('mpList').innerHTML = (s.milkPurchases || []).map(p => `<div class="kpi"><span>${'$'}{esc(p.label)} (${'$'}{esc(p.litres)} L)</span><span><b>${'$'}{esc(p.amount)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editMilkPurchase('${'$'}{esc(p.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delMilkPurchase('${'$'}{esc(p.id)}')">Del</button></span></div>`).join('');
  document.getElementById('msList').innerHTML = (s.milkSales || []).map(x => `<div class="kpi"><span>${'$'}{esc(x.label)} (${'$'}{esc(x.litres)} L)</span><span><b>${'$'}{esc(x.amount)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editMilkSale('${'$'}{esc(x.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delMilkSale('${'$'}{esc(x.id)}')">Del</button></span></div>`).join('');
  document.getElementById('dbList').innerHTML = (s.dayBookEntries || []).map(e => `<div class="kpi"><span>${'$'}{esc(e.label)} ${'$'}{e.note?'('+esc(e.note)+')':''}</span><span><b>${'$'}{esc(e.amount)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editDb('${'$'}{esc(e.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delDb('${'$'}{esc(e.id)}')">Del</button></span></div>`).join('');
  document.getElementById('obList').innerHTML = (s.openingBalances || []).map(o => `<div class="kpi"><span>${'$'}{esc(o.label)}</span><span><b>${'$'}{esc(o.amount)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editOb('${'$'}{esc(o.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delOb('${'$'}{esc(o.id)}')">Del</button></span></div>`).join('');
  document.getElementById('fdList').innerHTML = (s.fixedDeposits || []).map(x => `<div class="kpi"><span>${'$'}{esc(x.label)}</span><span><b>${'$'}{esc(x.ob)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editFd('${'$'}{esc(x.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delFd('${'$'}{esc(x.id)}')">Del</button></span></div>`).join('');
  document.getElementById('stList').innerHTML = (s.stockItems || []).filter(x => x.isOpening).map(x => `<div class="kpi"><span>${'$'}{esc(x.label)} (${'$'}{esc(x.qty)})</span><span><b>${'$'}{esc(x.value)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editSt('${'$'}{esc(x.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delSt('${'$'}{esc(x.id)}')">Del</button></span></div>`).join('');
  document.getElementById('unList').innerHTML = (s.unionLines || []).map(u => `<div class="kpi"><span>${'$'}{esc(u.label)}</span><span><b>${'$'}{esc(u.amount)}</b> <button class="ghost" style="padding:2px 6px;min-height:24px" onclick="editUn('${'$'}{esc(u.id)}')">Edit</button> <button class="ghost" style="padding:2px 6px;min-height:24px;color:var(--fail);border-color:var(--fail)" onclick="delUn('${'$'}{esc(u.id)}')">Del</button></span></div>`).join('');
  document.getElementById('unPendCur').textContent = 'Current C: ' + (s.unionPendingDue || '0.00');
  if (!editingUnId && !unPend.value) unPend.value = s.rawUnionPendingDue || '';
  document.getElementById('unKpis').innerHTML = s.unionSummary ? (
    `<div class="kpi"><span>A: ${'$'}{esc(s.unionSummary.lastA)} · B: ${'$'}{esc(s.unionSummary.curB)} · C: ${'$'}{esc(s.unionSummary.pendC)}</span><b>A+B-C: ${'$'}{esc(s.unionSummary.calcReceipt)} (Diff: ${'$'}{esc(s.unionSummary.diff)})</b></div>`
  ) : '';
  if (!document.getElementById('cat').innerHTML) syncDbCategories(); else syncDbHeads();
  if (!document.getElementById('unCat').innerHTML) syncUnionCats(); else syncUnionHeads(true);
  syncObSubHeads(true);
  syncFdHeads(true);
  syncStockHeads(true);
  syncSch9Heads(true);
  document.getElementById('priorNsrCur').textContent = 'Prior BS: ' + (s.priorNonStatRes || '0.00');
  if (!priorNsrAmt.value && s.rawPriorNonStatRes && s.rawPriorNonStatRes !== '0.00' && s.rawPriorNonStatRes !== '0') priorNsrAmt.value = s.rawPriorNonStatRes;
  document.getElementById('s9List').innerHTML = (s.sch9Rows || []).map(r =>
    `<div class="kpi" style="cursor:pointer" onclick="pickS9Row('${'$'}{esc(r.headId)}')"><span>${'$'}{esc(r.label)}<br/><small>A: ${'$'}{esc(r.obA)} · B: ${'$'}{esc(r.madeB)} · C: ${'$'}{esc(r.releasedC)}</small></span><b>${'$'}{esc(r.balance)}</b></div>`
  ).join('');
  document.getElementById('kpis').innerHTML = [
    ['R&C Receipts', s.rcReceiptsTotal], ['R&C Charges', s.rcChargesTotal],
    ['Gross Profit', s.grossProfit], ['Net Profit', s.netProfit],
    ['BS Assets', s.bsAssetsTotal], ['BS Liabilities', s.bsLiabilitiesTotal],
    ['Day Book / Bank entries', s.dayBookCount + ' / ' + s.bankCount]
  ].map(([k,v]) => `<div class="kpi"><span>${'$'}{esc(k)}</span><b>${'$'}{esc(v)}</b></div>`).join('');
  document.getElementById('checks').innerHTML = s.checks.map(c => {
    const cls = c.status==='PASS' ? 'pass' : (c.status==='WARNING' ? 'warn' : 'fail');
    return `<div class="kpi"><span><b>${'$'}{esc(c.id)}</b> · ${'$'}{esc(c.message)}</span><span class="pill ${'$'}{cls}">${'$'}{esc(c.status)}</span></div>`;
  }).join('');
}
async function refresh() { render(await api('/api/state')); }
async function selectSoc(id) { render(await api('/api/select', {societyId: id})); }
async function selectYr(id) { render(await api('/api/select', {yearId: id})); }
async function addSoc() { const d = await api('/api/society', {code: code.value, nameEn: nameEn.value}); if (d) { render(d); showMsg('Society created.'); } }
async function addYr() { const d = await api('/api/year', {label: yrLabel.value}); if (d) { render(d); showMsg('Audit year created.'); } }
function syncDbCategories() {
  const prevCat = cat.value;
  cat.innerHTML = (DB_CATS[part.value] || []).map(([k,lbl]) => `<option value="${'$'}{k}">${'$'}{lbl}</option>`).join('');
  if ([...cat.options].some(o => o.value===prevCat)) cat.value = prevCat;
  syncDbHeadingUi();
}
function syncDbHeadingUi() {
  const c = cat.value;
  const isO = (c === 'P2_OTHER' || c === 'R1_OTHER');
  dbOtherRow.style.display = isO ? 'flex' : 'none';
  note.style.display = isO ? 'none' : 'block';
  if (isO) {
    const opts = (c === 'P2_OTHER')
      ? [['SCH1_OTHER','Sch_1_Other Expenses (→ Sch 1)'], ['SCH2_OTHER','Sch_2_Other Expenses (→ Sch 2)']]
      : [['SCH3_OTHER','Sch_3_Other Incomes (→ Sch 3)']];
    const prev = dbOtherHead.value;
    dbOtherHead.innerHTML = opts.map(([k,l]) => `<option value="${'$'}{k}">${'$'}{l}</option>`).join('');
    if ([...dbOtherHead.options].some(o => o.value===prev)) dbOtherHead.value = prev;
  }
  syncDbOtherHead();
}
function syncDbOtherHead() { syncDbHeads(); }
function syncDbHeads() {
  const heads = lastLiteState?.allHeads || [];
  let sched = dbSchedFor(cat.value);
  let preferKey = null;
  if (cat.value === 'P2_OTHER') {
    if (dbOtherHead.value === 'SCH2_OTHER') { sched = 'SCH_2_EC_EXPENSES'; preferKey = 'sys_sch2_other_expenses'; }
    else { sched = 'SCH_1_TRADING_EXPENSES'; preferKey = 'sys_sch1_other_expenses'; }
  } else if (cat.value === 'R1_OTHER') {
    sched = 'SCH_3_MISC_INCOME'; preferKey = 'sys_sch3_other_incomes';
  }
  const filtered = heads.filter(h => h.schedule === sched);
  const prevH = dbHead.value;
  dbHead.innerHTML = (filtered.length ? filtered : heads).map(h => `<option value="${'$'}{esc(h.id)}">${'$'}{esc(h.label)}</option>`).join('');
  if (preferKey) {
    const found = filtered.find(h => h.systemKey === preferKey);
    if (found) dbHead.value = found.id;
  } else if (prevH && [...dbHead.options].some(o => o.value===prevH)) {
    dbHead.value = prevH;
  }
}
function resetDb() { editingDbId=''; amt.value=''; note.value=''; dbOtherNote.value=''; dbBtn.textContent='Save'; dbCancel.style.display='none'; }
function editDb(id) {
  const e = (lastLiteState?.dayBookEntries||[]).find(x => x.id===id); if (!e) return;
  editingDbId = e.id; part.value = e.part; syncDbCategories(); cat.value = e.category;
  if (e.category === 'P2_OTHER') dbOtherHead.value = (e.customTargetSchedule==='SCH_2_EC_EXPENSES') ? 'SCH2_OTHER' : 'SCH1_OTHER';
  if (e.category === 'R1_OTHER') dbOtherHead.value = 'SCH3_OTHER';
  syncDbHeadingUi(); dbHead.value = e.headId; amt.value = e.rawAmount;
  if (e.category==='P2_OTHER'||e.category==='R1_OTHER') dbOtherNote.value = e.note; else note.value = e.note;
  dbBtn.textContent='Update'; dbCancel.style.display='inline-block';
}
async function addDayBook() {
  const isO = (cat.value==='P2_OTHER'||cat.value==='R1_OTHER');
  const d = await api('/api/daybook', {
    id: editingDbId, part: part.value, category: cat.value, headId: dbHead.value,
    otherHeading: isO ? dbOtherHead.value : '', amount: amt.value,
    note: isO ? dbOtherNote.value : note.value
  });
  if (d) { resetDb(); render(d); showMsg('Day Book entry saved.'); }
}
async function delDb(id) {
  const d = await api('/api/daybook/delete', {id});
  if (d) { if (editingDbId===id) resetDb(); render(d); showMsg('Day Book entry deleted.'); }
}
const OB_SCALAR_SCHED_MAP = {
  SHARE_CAPITAL_OB:'SHARE_CAPITAL',
  FIXED_ASSETS_OB:'FIXED_ASSETS'
};
function syncObSubHeads(preserve) {
  const sched = OB_SCHED_MAP[obKind.value];
  const scalarSched = OB_SCALAR_SCHED_MAP[obKind.value];
  const prev = preserve ? obSubHead.value : '';
  const all = lastLiteState?.allHeads || [];
  const cyNotes = lastLiteState?.currentYearNotesBySchedule || {};
  if (!sched) {
    let html = '<option value="">Standard / Primary</option>';
    if (scalarSched) {
      all.filter(h => h.schedule === scalarSched || (h.activeSchedules || []).includes(scalarSched)).forEach(h => {
        const isCy = (h.activeSchedules || []).includes(scalarSched);
        const tag = isCy ? '★ ' + h.label + ' (Current Year)' : h.label;
        html += '<option value="__SCALAR_NOTE__:' + esc(h.label.split(' / ')[0]) + '">' + esc(tag) + '</option>';
      });
      (cyNotes[scalarSched] || []).forEach(n => {
        html += '<option value="__SCALAR_NOTE__:' + esc(n) + '">★ ' + esc(n) + ' (Current Year)</option>';
      });
    }
    html += '<option value="__OTHER_SCALAR__">Other (with Notes)</option>';
    obSubHead.innerHTML = html;
    if (prev && [...obSubHead.options].some(o => o.value===prev)) obSubHead.value = prev;
    return;
  }
  const heads = all.filter(h => h.schedule === sched || (h.activeSchedules || []).includes(sched));
  heads.sort((a, b) => ((b.activeSchedules || []).includes(sched) ? 1 : 0) - ((a.activeSchedules || []).includes(sched) ? 1 : 0));
  let html = heads.map(h => {
    const isCy = (h.activeSchedules || []).includes(sched);
    const lbl = isCy ? '★ ' + h.label + ' (Current Year)' : h.label;
    return '<option value="' + esc(h.id) + '">' + esc(lbl) + '</option>';
  }).join('');
  (cyNotes[sched] || []).forEach(n => {
    html += '<option value="__CY_NOTE__:' + esc(n) + '">★ ' + esc(n) + ' (Current Year)</option>';
  });
  html += '<option value="__OTHER__">Other (with Notes)</option>';
  obSubHead.innerHTML = html;
  if (prev && [...obSubHead.options].some(o => o.value===prev)) obSubHead.value = prev;
}
function quickObPreset(k, sysKey) {
  editingObId=''; obKind.value = k; syncObSubHeads(false);
  const found = (lastLiteState?.allHeads||[]).find(h => h.systemKey===sysKey);
  if (found) obSubHead.value = found.id;
}
function resetOb() { editingObId=''; obAmt.value=''; obNote.value=''; obBtn.textContent='Save O/B'; obCancel.style.display='none'; }
function editOb(id) {
  const o = (lastLiteState?.openingBalances||[]).find(x => x.id===id); if (!o) return;
  editingObId = o.id; obKind.value = o.kind; syncObSubHeads(false);
  if (o.headId) obSubHead.value = o.headId;
  obNote.value = o.note || ''; obAmt.value = o.rawAmount;
  obBtn.textContent='Update O/B'; obCancel.style.display='inline-block';
}
async function saveOpening() {
  const val = obSubHead.value;
  let subHead = '';
  let headId = '';
  let noteVal = obNote.value;
  if (val === '__OTHER__') {
    subHead = '__OTHER__';
  } else if (val.startsWith('__CY_NOTE__:')) {
    subHead = '__OTHER__';
    if (!noteVal) noteVal = val.slice(12);
  } else if (val.startsWith('__SCALAR_NOTE__:')) {
    if (!noteVal) noteVal = val.slice(16);
  } else if (val && val !== '__OTHER_SCALAR__') {
    headId = val;
  }
  const d = await api('/api/opening', {id: editingObId, kind: obKind.value, headId, subHead, note: noteVal, amount: obAmt.value});
  if (d) { resetOb(); render(d); showMsg('Opening balance saved.'); }
}
async function delOb(id) {
  const d = await api('/api/opening/delete', {id});
  if (d) { if (editingObId===id) resetOb(); render(d); showMsg('Opening balance deleted.'); }
}
function syncFdHeads(preserve) {
  const sched = 'SCH_8_FIXED_DEPOSITS';
  const prev = preserve ? fdHead.value : '';
  const all = lastLiteState?.allHeads || [];
  const cyNotes = lastLiteState?.currentYearNotesBySchedule?.[sched] || [];
  const heads = all.filter(h => h.schedule === sched || (h.activeSchedules || []).includes(sched));
  let html = heads.map(h => {
    const isCy = (h.activeSchedules || []).includes(sched);
    return '<option value="' + esc(h.id) + '">' + esc(isCy ? '★ ' + h.label + ' (Current Year)' : h.label) + '</option>';
  }).join('');
  cyNotes.forEach(n => {
    html += '<option value="__CY_NOTE__:' + esc(n) + '">★ ' + esc(n) + ' (Current Year)</option>';
  });
  html += '<option value="__OTHER__">Other (with Notes)</option>';
  fdHead.innerHTML = html;
  if (prev && [...fdHead.options].some(o => o.value===prev)) fdHead.value = prev;
  toggleFdOther();
}
function toggleFdOther() {
  const v = fdHead.value;
  const isO = (v === '__OTHER__' || v.startsWith('__CY_NOTE__:'));
  fdOtherNote.style.display = isO ? 'inline-block' : 'none';
  if (v.startsWith('__CY_NOTE__:')) fdOtherNote.value = v.slice(12);
}
function resetFd() { editingFdId=''; fdBank.value=''; fdNo.value=''; fdOb.value=''; fdOtherNote.value=''; fdBtn.textContent='Save FD'; fdCancel.style.display='none'; toggleFdOther(); }
function editFd(id) {
  const x = (lastLiteState?.fixedDeposits||[]).find(item => item.id===id); if (!x) return;
  editingFdId = x.id; syncFdHeads(false); fdHead.value = x.headId; toggleFdOther();
  fdBank.value = x.bankName; fdNo.value = x.fdNumber; fdOb.value = x.rawOb;
  fdBtn.textContent='Update FD'; fdCancel.style.display='inline-block';
}
async function saveFd() {
  const rawH = fdHead.value;
  const headId = rawH.startsWith('__CY_NOTE__:') ? '__OTHER__' : rawH;
  const d = await api('/api/fd', {id: editingFdId, headId, otherNote: fdOtherNote.value, bankName: fdBank.value, fdNumber: fdNo.value, ob: fdOb.value});
  if (d) { resetFd(); render(d); showMsg('Fixed deposit saved.'); }
}
async function delFd(id) {
  const d = await api('/api/fd/delete', {id});
  if (d) { if (editingFdId===id) resetFd(); render(d); showMsg('Fixed deposit deleted.'); }
}
function syncStockHeads(preserve) {
  const sched = 'SCH_5_SUNDRY_DEBTORS';
  const prev = preserve ? stHead.value : '';
  const heads = (lastLiteState?.allHeads || []).filter(h => h.schedule === sched || (h.activeSchedules || []).includes(sched));
  stHead.innerHTML = heads.map(h => '<option value="' + esc(h.id) + '">' + esc(h.label) + '</option>').join('');
  if (prev && [...stHead.options].some(o => o.value===prev)) stHead.value = prev;
}
function resetSt() { editingStId=''; stQty.value='1.00'; stRate.value=''; stBtn.textContent='Save Stock'; stCancel.style.display='none'; }
function editSt(id) {
  const x = (lastLiteState?.stockItems||[]).find(item => item.id===id); if (!x) return;
  editingStId = x.id; syncStockHeads(false); stHead.value = x.headId;
  stQty.value = x.rawQty; stRate.value = x.rawRate;
  stBtn.textContent='Update Stock'; stCancel.style.display='inline-block';
}
async function saveSt() {
  const d = await api('/api/stock', {id: editingStId, headId: stHead.value, qty: stQty.value, rate: stRate.value, isOpening: 'true'});
  if (d) { resetSt(); render(d); showMsg('Opening stock saved.'); }
}
async function delSt(id) {
  const d = await api('/api/stock/delete', {id});
  if (d) { if (editingStId===id) resetSt(); render(d); showMsg('Stock item deleted.'); }
}
const UNION_CATS = [
  'DED_PURCHASE_CATTLE_FEED','DED_PURCHASE_BY_PRODUCTS','DED_PURCHASE_MINERAL_MIXTURE','DED_PURCHASE_SEMEN','DED_PURCHASE_OTHER',
  'DED_DUES_TDS_Q','DED_DUES_NLM_INSURANCE','DED_DUES_KALAIGNAR_FUND','DED_DUES_OTHER',
  'DED_TRADE_FLAG_DAY','DED_TRADE_LN2','DED_TRADE_MPCS_INCENTIVE','DED_TRADE_OTHER',
  'DED_SPLIT_ANNA_FUND','DED_SPLIT_EX_GRATIA','DED_SPLIT_OTHER',
  'ADD_BMC_HONORARIUM','ADD_OTHER'
];
function syncUnionCats() {
  const prev = unCat.value;
  unCat.innerHTML = UNION_CATS.map(c => '<option value="' + c + '">' + c + '</option>').join('');
  if (prev && UNION_CATS.includes(prev)) unCat.value = prev;
  syncUnionHeads(false);
}
function syncUnionHeads(preserve) {
  const prev = preserve ? unHead.value : '';
  const heads = [...(lastLiteState?.allHeads || [])];
  const c = unCat.value || '';
  const pref = c.startsWith('DED_TRADE_') ? 'SCH_1_TRADING_EXPENSES' : (c === 'ADD_OTHER' ? 'SCH_3_MISC_INCOME' : (c === 'ADD_BMC_HONORARIUM' ? 'SCH_4_SUNDRY_CREDITORS' : 'SCH_5_SUNDRY_DEBTORS'));
  heads.sort((a, b) => (b.schedule === pref ? 1 : 0) - (a.schedule === pref ? 1 : 0));
  unHead.innerHTML = heads.map(h => '<option value="' + esc(h.id) + '">' + esc(h.label) + '</option>').join('');
  if (prev && [...unHead.options].some(o => o.value===prev)) unHead.value = prev;
}
function resetUn() { editingUnId=''; unAmt.value=''; unBtn.textContent='Add Union Line'; unCancel.style.display='none'; }
function editUn(id) {
  const u = (lastLiteState?.unionLines||[]).find(x => x.id===id); if (!u) return;
  editingUnId = u.id; unSec.value = u.section; unDir.value = u.direction;
  if (!unCat.innerHTML) syncUnionCats();
  unCat.value = u.category; syncUnionHeads(false); unHead.value = u.headId; unAmt.value = u.rawAmount;
  unBtn.textContent='Update Union Line'; unCancel.style.display='inline-block';
}
async function saveUn() {
  const d = await api('/api/union', {id: editingUnId, section: unSec.value, direction: unDir.value, category: unCat.value, headId: unHead.value, amount: unAmt.value});
  if (d) { resetUn(); render(d); showMsg('Union line saved.'); }
}
async function delUn(id) {
  const d = await api('/api/union/delete', {id});
  if (d) { if (editingUnId===id) resetUn(); render(d); showMsg('Union line deleted.'); }
}
async function saveUnionPending() {
  const d = await api('/api/union/pending', {amount: unPend.value});
  if (d) { render(d); showMsg('Union pending due updated.'); }
}
async function addBank() { const d = await api('/api/bank', {side: bkSide.value, category: bkCat.value, amount: bkAmt.value, note: bkNote.value}); if (d) { bkAmt.value=''; bkNote.value=''; render(d); showMsg('Bank entry saved.'); } }
function resetMilkPurchase() { editingMpId=''; mpLit.value=''; mpAmt.value=''; mpBtn.textContent='Save Purchase'; mpCancel.style.display='none'; }
function editMilkPurchase(id) {
  const p = (lastLiteState?.milkPurchases||[]).find(x => x.id===id); if (!p) return;
  editingMpId = p.id; mpHead.value = p.headId; mpLit.value = p.rawLitres; mpAmt.value = p.rawAmount;
  mpBtn.textContent='Update Purchase'; mpCancel.style.display='inline-block';
}
async function saveMilkPurchase() {
  const d = await api('/api/milk/purchase', {id: editingMpId, headId: mpHead.value, litres: mpLit.value, amount: mpAmt.value});
  if (d) { resetMilkPurchase(); render(d); showMsg('Milk purchase saved.'); }
}
async function delMilkPurchase(id) {
  const d = await api('/api/milk/purchase/delete', {id});
  if (d) { if (editingMpId===id) resetMilkPurchase(); render(d); showMsg('Milk purchase deleted.'); }
}
function syncSaleHeadForType() {
  const map = {LOCAL:'sys_milk_sale_local',UNION_COW:'sys_milk_sale_union_cow',UNION_BUFFALO:'sys_milk_sale_union_buffalo',STAFF_FREE:'sys_milk_sale_staff_free'};
  const k = map[msType.value]; const found = (lastLiteState?.milkSaleHeads||[]).find(h => h.systemKey===k);
  if (found) msHead.value = found.id;
}
function resetMilkSale() { editingMsId=''; msLit.value=''; msAmt.value=''; msBtn.textContent='Save Sale'; msCancel.style.display='none'; }
function editMilkSale(id) {
  const x = (lastLiteState?.milkSales||[]).find(item => item.id===id); if (!x) return;
  editingMsId = x.id; msType.value = x.saleType; msHead.value = x.headId; msLit.value = x.rawLitres; msAmt.value = x.rawAmount;
  msBtn.textContent='Update Sale'; msCancel.style.display='inline-block';
}
async function saveMilkSale() {
  const d = await api('/api/milk/sale', {id: editingMsId, saleType: msType.value, headId: msHead.value, litres: msLit.value, amount: msAmt.value});
  if (d) { resetMilkSale(); render(d); showMsg('Milk sale saved.'); }
}
async function delMilkSale(id) {
  const d = await api('/api/milk/sale/delete', {id});
  if (d) { if (editingMsId===id) resetMilkSale(); render(d); showMsg('Milk sale deleted.'); }
}
function syncSch9Heads(preserve) {
  const prev = preserve ? s9Head.value : '';
  const rows = lastLiteState?.sch9Rows || [];
  let html = rows.map(r => '<option value="' + esc(r.headId) + '">' + esc(r.label) + '</option>').join('');
  html += '<option value="__OTHER__">Others – Manual entry</option>';
  s9Head.innerHTML = html;
  if (prev && [...s9Head.options].some(o => o.value === prev)) s9Head.value = prev;
  toggleS9Other();
}
function toggleS9Other() {
  s9Other.style.display = (s9Head.value === '__OTHER__') ? 'inline-block' : 'none';
}
function pickS9Row(headId) {
  const r = (lastLiteState?.sch9Rows || []).find(x => x.headId === headId);
  if (!r) return;
  s9Head.value = r.headId; toggleS9Other();
  s9A.value = r.rawObA; s9B.value = r.rawMadeB; s9C.value = r.rawReleasedC;
}
async function saveSch9() {
  const d = await api('/api/schedule9', {headId: s9Head.value, otherName: s9Other.value, obA: s9A.value, madeB: s9B.value, releasedC: s9C.value});
  if (d) { s9Other.value = ''; render(d); showMsg('Schedule 9 Non-Statutory Reserve saved.'); }
}
async function savePriorNsr() {
  const d = await api('/api/prior/nsr', {amount: priorNsrAmt.value});
  if (d) { render(d); showMsg('Prior BS Non-Statutory Reserves saved.'); }
}
async function doExport(kind) { const r = await api('/api/export', {kind}); if (r && r.exported) showMsg('Exported: ' + r.exported); }
refresh();
</script>
</body>
</html>
""".trimIndent()
