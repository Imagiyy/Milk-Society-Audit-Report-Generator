package com.mpcs.audit.lite

internal fun liteHtmlPage(token: String): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<title>Milk Audit Lite (WebView2)</title>
<style>
  body { font-family: "Noto Sans", "Noto Sans Tamil", Segoe UI, sans-serif; margin: 0; background: #f3f7fb; color: #10202f; }
  header { background: linear-gradient(90deg, #0a2e4d, #0d3b66, #0e5a6a); color: #fff; padding: 14px 20px; display: flex; justify-content: space-between; align-items: center; }
  header h1 { margin: 0; font-size: 18px; }
  .badge { background: #00897b; padding: 4px 10px; border-radius: 12px; font-size: 12px; }
  main { padding: 16px 20px; display: grid; grid-template-columns: 1fr 1fr; gap: 16px; max-width: 1120px; margin: 0 auto; }
  .card { background: #fff; border-radius: 12px; padding: 16px; box-shadow: 0 2px 8px rgba(13,59,102,0.08); }
  h2 { margin: 0 0 10px 0; font-size: 15px; color: #0d3b66; }
  input, select, button { padding: 8px 10px; border-radius: 8px; border: 1px solid #cbd8e6; font-size: 13px; }
  button { background: #0d3b66; color: #fff; border: none; cursor: pointer; font-weight: 600; }
  button.teal { background: #00897b; }
  .row { display: flex; gap: 8px; margin-bottom: 8px; flex-wrap: wrap; }
  .kpi { display: flex; justify-content: space-between; padding: 6px 0; border-bottom: 1px solid #eef3f8; font-size: 13px; }
  .pass { color: #1b5e20; font-weight: bold; }
  .fail { color: #b71c1c; font-weight: bold; }
  #msg { grid-column: 1 / -1; background: #e0f2f1; color: #004d40; padding: 10px 14px; border-radius: 8px; display: none; }
</style>
</head>
<body>
<header>
  <h1>🥛 MPCS Audit Lite · பால் சங்க தணிக்கை (WebView2)</h1>
  <span class="badge">Kotlin Engine · 100% Parity</span>
</header>
<main>
  <div id="msg"></div>
  <div class="card">
    <h2>1. Society &amp; Year / சங்கம் &amp; ஆண்டு</h2>
    <div class="row">
      <select id="socSel" onchange="selectSoc(this.value)"></select>
      <select id="yrSel" onchange="selectYr(this.value)"></select>
    </div>
    <div class="row">
      <input id="code" placeholder="Code (e.g. TPD728)" size="12"/>
      <input id="nameEn" placeholder="Society Name (EN)"/>
      <button onclick="addSoc()">+ Society</button>
    </div>
    <div class="row">
      <input id="yrLabel" value="2024-25" size="10"/>
      <button class="teal" onclick="addYr()">+ Year</button>
    </div>
  </div>

  <div class="card">
    <h2>2. Quick Day Book Entry / விரைவு நாள் புத்தகம்</h2>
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
      <input id="amt" placeholder="Amount (₹)" size="12"/>
      <input id="note" placeholder="Note"/>
      <button onclick="addDayBook()">Save Entry</button>
    </div>
  </div>

  <div class="card">
    <h2>3. Live Computed Totals / நேரடி கணக்கீடு</h2>
    <div id="kpis"></div>
    <div class="row" style="margin-top:12px">
      <button onclick="doExport('pdf')">Export PDF</button>
      <button class="teal" onclick="doExport('xlsx')">Export Excel</button>
      <button onclick="doExport('msar')">Export .msar</button>
    </div>
  </div>

  <div class="card">
    <h2>4. Audit Checks / தணிக்கை சரிபார்ப்பு</h2>
    <div id="checks" style="max-height:220px;overflow:auto;"></div>
  </div>
</main>
<script>
const TOK = "$token";
async function api(url, body) {
  const opts = body ? { method: 'POST', headers: {'X-Lite-Token': TOK, 'Content-Type':'application/x-www-form-urlencoded'}, body: new URLSearchParams(body) }
                    : { headers: {'X-Lite-Token': TOK} };
  const r = await fetch(url, opts);
  const data = await r.json();
  if (!r.ok) { showMsg(data.error || 'Error'); return null; }
  return data;
}
function showMsg(t) { const m = document.getElementById('msg'); m.textContent = t; m.style.display = 'block'; }
function render(s) {
  if (!s) return;
  document.getElementById('socSel').innerHTML = s.societies.map(x => `<option value="${'$'}{x.id}" ${'$'}{x.id===s.selectedSocietyId?'selected':''}>${'$'}{x.code} - ${'$'}{x.nameEn}</option>`).join('');
  document.getElementById('yrSel').innerHTML = s.years.map(x => `<option value="${'$'}{x.id}" ${'$'}{x.id===s.selectedYearId?'selected':''}>${'$'}{x.label} (${'$'}{x.status})</option>`).join('');
  document.getElementById('kpis').innerHTML = [
    ['R&C Receipts', s.rcReceiptsTotal], ['R&C Charges', s.rcChargesTotal],
    ['Gross Profit', s.grossProfit], ['Net Profit', s.netProfit],
    ['BS Assets', s.bsAssetsTotal], ['BS Liabilities', s.bsLiabilitiesTotal],
    ['Day Book / Bank entries', s.dayBookCount + ' / ' + s.bankCount]
  ].map(([k,v]) => `<div class="kpi"><span>${'$'}{k}</span><b>${'$'}{v}</b></div>`).join('');
  document.getElementById('checks').innerHTML = s.checks.map(c =>
    `<div class="kpi"><span class="${'$'}{c.status==='PASS'?'pass':'fail'}">${'$'}{c.id} (${'$'}{c.status})</span><span>${'$'}{c.message}</span></div>`
  ).join('');
}
async function refresh() { render(await api('/api/state')); }
async function selectSoc(id) { render(await api('/api/select', {societyId: id})); }
async function selectYr(id) { render(await api('/api/select', {yearId: id})); }
async function addSoc() { render(await api('/api/society', {code: code.value, nameEn: nameEn.value})); }
async function addYr() { render(await api('/api/year', {label: yrLabel.value})); }
async function addDayBook() { render(await api('/api/daybook', {part: part.value, category: cat.value, amount: amt.value, note: note.value})); amt.value=''; note.value=''; }
async function doExport(kind) { const r = await api('/api/export', {kind}); if (r && r.exported) showMsg('Exported: ' + r.exported); }
refresh();
</script>
</body>
</html>
""".trimIndent()
