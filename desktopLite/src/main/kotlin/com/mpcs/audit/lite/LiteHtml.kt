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
    <span class="badge">v1.3.0 · Offline Vault</span>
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
      <div class="pointer">Pointer: Switch tabs to record Opening Balance, Day Book, or Bank transactions.</div>
      <div class="tabs">
        <button class="tab active" onclick="showEntryTab('db', this)">Day Book / நாள் புத்தகம்</button>
        <button class="tab" onclick="showEntryTab('ob', this)">Opening / தொடக்கம்</button>
        <button class="tab" onclick="showEntryTab('bk', this)">Bank / வங்கி</button>
      </div>
      <div id="tab-db">
        <div class="row">
          <select id="part">
            <option value="RECEIPT">RECEIPT / வரவு</option>
            <option value="PAYMENT">PAYMENT / செலவு</option>
          </select>
          <select id="cat">
            <option value="R1B_DIRECT_INCOME_MISC">Misc Income (Sch 3A)</option>
            <option value="P2A_TRADE_EXPENSE">Trade Expense (Sch 1A)</option>
            <option value="P2B_EC_EXPENSE">EC Expense (Sch 2A)</option>
          </select>
        </div>
        <div class="row">
          <input id="amt" placeholder="Amount (₹, Tamil digits OK)"/>
          <input id="note" placeholder="Note"/>
          <button class="shu" onclick="addDayBook()">Save</button>
        </div>
      </div>
      <div id="tab-ob" style="display:none">
        <div class="row">
          <select id="obKind">
            <option value="CASH_OB">Cash O/B</option>
            <option value="BANK_OB">Bank O/B</option>
            <option value="SHARE_CAPITAL_OB">Share Capital O/B</option>
            <option value="UNDIVIDED_PROFIT_OB">Undivided Profit O/B</option>
          </select>
          <input id="obAmt" placeholder="Opening Amount (₹)"/>
          <button class="shu" onclick="saveOpening()">Save O/B</button>
        </div>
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
  ['db','ob','bk'].forEach(k => document.getElementById('tab-'+k).style.display = (k===which?'block':'none'));
  document.querySelectorAll('.tab').forEach(b => b.classList.remove('active'));
  btn.classList.add('active');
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
  document.getElementById('socSel').innerHTML = s.societies.map(x => `<option value="${'$'}{esc(x.id)}" ${'$'}{x.id===s.selectedSocietyId?'selected':''}>${'$'}{esc(x.code)} - ${'$'}{esc(x.nameEn)}</option>`).join('');
  document.getElementById('yrSel').innerHTML = s.years.map(x => `<option value="${'$'}{esc(x.id)}" ${'$'}{x.id===s.selectedYearId?'selected':''}>${'$'}{esc(x.label)} (${'$'}{esc(x.status)})</option>`).join('');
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
async function addDayBook() { const d = await api('/api/daybook', {part: part.value, category: cat.value, amount: amt.value, note: note.value}); if (d) { amt.value=''; note.value=''; render(d); showMsg('Day Book entry saved.'); } }
async function saveOpening() { const d = await api('/api/opening', {kind: obKind.value, amount: obAmt.value}); if (d) { obAmt.value=''; render(d); showMsg('Opening balance saved.'); } }
async function addBank() { const d = await api('/api/bank', {side: bkSide.value, category: bkCat.value, amount: bkAmt.value, note: bkNote.value}); if (d) { bkAmt.value=''; bkNote.value=''; render(d); showMsg('Bank entry saved.'); } }
async function doExport(kind) { const r = await api('/api/export', {kind}); if (r && r.exported) showMsg('Exported: ' + r.exported); }
refresh();
</script>
</body>
</html>
""".trimIndent()
