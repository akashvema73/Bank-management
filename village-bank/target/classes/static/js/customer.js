if (!token() || localStorage.getItem('role') !== 'CUSTOMER') location.href = '/index.html';
const TABS = [['dash','Home'],['transfer','Transfer'],['qr','My QR'],['statement','Statement'],['loans','Loans'],['fd','Fixed Deposit'],['complaints','Complaints'],['voice','Voice Assistant'],['profile','Profile']];
$('nav').innerHTML = TABS.map(t => `<button id="b-${t[0]}" data-i18n onclick="show('${t[0]}')">${t[1]}</button>`).join('');
$('who').textContent = localStorage.getItem('name');
const LOAD = { dash: loadDash, transfer: () => { stopScan(); }, qr: loadQr, statement: loadStatement, loans: loadLoans, fd: loadFd, complaints: loadComplaints, voice: voiceInit, profile: loadProfile };
function show(t) {
  stopScan();
  TABS.forEach(x => { $('s-' + x[0]).style.display = x[0] === t ? 'block' : 'none'; $('b-' + x[0]).classList.toggle('on', x[0] === t); });
  run(LOAD[t]); applyLang();
}
const CREDIT = ['DEPOSIT','TRANSFER_IN','SCHEME','LOAN_DISBURSE','FD_CLOSE','INTEREST'];
const txRows = l => l.map(t => [dt(t.createdAt), esc(t.type), (CREDIT.includes(t.type) ? '+' : '-') + money(t.amount), money(t.balanceAfter), esc(t.description)]);
const txHead = ['Date', 'Type', 'Amount', 'Balance', 'Details'];

async function loadDash() {
  const a = await api('/customer/account');
  $('accbox').innerHTML = `<div class="grid">
    <div class="stat">Balance<b class="bal">${money(a.balance)}</b></div>
    <div class="stat">Account No.<b>${esc(a.accountNumber)}</b></div>
    <div class="stat">Type<b>${esc(a.accountType)}</b>${a.shgName ? esc(a.shgName) : ''}</div>
    <div class="stat">Status<b>${tag(a.status)}</b></div></div>`;
  if (a.status === 'PENDING') $('accbox').innerHTML += '<p class="muted">Your account is waiting for bank approval. You can transact once it is active.</p>';
  const rl = await api('/me/rules');
  $('rulesbox').innerHTML = `<p class="muted">Rules: Savings account minimum balance ${money(rl.minBalance)} (Jan Dhan: none) | Daily withdraw + transfer limit ${money(rl.dailyLimit)} | Savings interest ${rl.interestRate}% a year, added every month</p>`;
  $('mini').innerHTML = table(txHead, txRows(await api('/customer/statement?limit=10')));
}
async function transfer() { run(async () => {
  const r = await api('/customer/transfer', 'POST', { to: $('t_to').value, amount: $('t_amt').value, remark: $('t_rem').value });
  flash(r.message); $('t_to').value = $('t_amt').value = $('t_rem').value = '';
}); }
async function loadStatement() {
  const a = await api('/customer/account');
  $('stmt').innerHTML = `<h3>${esc(localStorage.getItem('name'))} - ${esc(a.accountNumber)} (Balance ${money(a.balance)})</h3>` + table(txHead, txRows(await api('/customer/statement?limit=100')));
}
async function loadLoans() {
  await fillCrops(); loanTypeChanged();
  const l = await api('/customer/loans');
  $('loanlist').innerHTML = table(['#','Type','Amount','Months','Rate','EMI / Total due','Outstanding','Status','Pay'], l.map(x => [x.id, esc(x.loanType) + (x.cropSeason ? ' (' + esc(x.cropSeason) + ')' : '') + (x.acres ? '<br><small>' + esc(x.acres) + ' acre ' + esc(x.crop) + '</small>' : ''), money(x.amount), x.months, x.rate ? x.rate + '%' : '-', x.emi ? money(x.emi) : '-', x.outstanding ? money(x.outstanding) : '-', tag(x.status),
    x.status === 'ACTIVE' ? `<input id="rp${x.id}" type="number" style="width:100px" value="${x.emi}"><button class="sm" onclick="repay(${x.id})">Pay</button>` : '']));
}
async function applyLoan() { run(async () => {
  const r = await api('/customer/loans', 'POST', { loanType: $('ln_type').value, amount: $('ln_amt').value, months: $('ln_months').value, purpose: $('ln_purpose').value, cropSeason: $('ln_type').value === 'KCC' ? $('ln_season').value : '', crop: $('ln_crop').value, acres: $('ln_acres').value });
  flash(r.message); loadLoans();
}); }
let CROPS = null;
async function fillCrops() {
  if (!CROPS) CROPS = await api('/customer/kcc-crops');
  const opts = Object.keys(CROPS).map(c => `<option>${esc(c)}</option>`).join('');
  ['kc_crop', 'ln_crop'].forEach(id => { if (!$(id).options.length) $(id).innerHTML = opts; });
}
function loanTypeChanged() {
  const k = $('ln_type').value === 'KCC';
  $('seasonrow').style.display = k ? 'block' : 'none'; $('kccrow').style.display = k ? 'block' : 'none';
}
async function kccCalc() { run(async () => {
  const r = await api('/customer/kcc-limit?crop=' + encodeURIComponent($('kc_crop').value) + '&acres=' + encodeURIComponent($('kc_acres').value) + '&months=' + encodeURIComponent($('ln_months').value || 12));
  $('kc_out').innerHTML = `Your KCC limit: <b>${money(r.limit)}</b> (${money(r.perAcre)} per acre x ${esc(r.acres)} acre)<br>If you take the full limit for ${r.months} months at demo rate ${r.rate}%, total to pay after harvest: <b>${money(r.totalPayable)}</b>`;
  $('ln_type').value = 'KCC'; loanTypeChanged(); $('ln_amt').value = r.limit; $('ln_crop').value = $('kc_crop').value; $('ln_acres').value = $('kc_acres').value;
}); }
async function previewLoan() { run(async () => {
  const t = $('ln_type').value, rate = t === 'KCC' ? 7 : (t === 'GOLD' ? 9 : 12);
  const r = await api(`/customer/loan-preview?type=${t}&amount=${encodeURIComponent($('ln_amt').value)}&months=${encodeURIComponent($('ln_months').value)}&rate=${rate}`);
  $('ln_preview').innerHTML = `Demo rate ${rate}% : ${t === 'KCC' ? 'pay after harvest' : 'EMI per month'} <b>${money(r.emi)}</b> | Total payable <b>${money(r.totalPayable)}</b> | Interest <b>${money(r.interest)}</b><br><span class="muted">The bank manager sets the final rate when approving.</span>`;
}); }
async function repay(id) { run(async () => { const r = await api('/customer/loans/' + id + '/repay', 'POST', { amount: $('rp' + id).value }); flash(r.message); loadLoans(); }); }
async function loadFd() {
  const l = await api('/customer/fds');
  $('fdlist').innerHTML = table(['#','Amount','Rate','Months','Start','Maturity date','Maturity amount','Status',''], l.map(f => [f.id, money(f.amount), f.rate + '%', f.months, f.startDate, f.maturityDate, money(f.maturityAmount), tag(f.status), f.status === 'ACTIVE' ? `<button class="sm red" onclick="closeFd(${f.id})">Close</button>` : '']));
}
async function openFd() { run(async () => { const r = await api('/customer/fds', 'POST', { amount: $('fd_amt').value, months: $('fd_months').value }); flash(r.message); loadFd(); }); }
async function closeFd(id) { if (!confirm('Close this FD? Before maturity you get only the principal.')) return; run(async () => { const r = await api('/customer/fds/' + id + '/close', 'POST'); flash(r.message); loadFd(); }); }
async function loadComplaints() {
  const l = await api('/customer/complaints');
  $('cmlist').innerHTML = table(['Date','Message','Status','Bank reply'], l.map(c => [dt(c.createdAt), esc(c.message), tag(c.status), esc(c.reply)]));
}
async function addComplaint() { run(async () => { const r = await api('/customer/complaints', 'POST', { message: $('cm_msg').value }); flash(r.message); $('cm_msg').value = ''; loadComplaints(); }); }
async function loadProfile() {
  const p = await api('/customer/profile');
  $('pinfo').innerHTML = `<p><b>${esc(p.fullName)}</b><br>Mobile: ${esc(p.mobile)}<br>Aadhaar: XXXXXXXX${esc((p.aadhaar || '').slice(-4))}</p>`;
  $('pf_addr').value = p.address || ''; $('pf_nom').value = p.nominee || '';
}
async function saveProfile() { run(async () => { const r = await api('/customer/profile', 'PUT', { address: $('pf_addr').value, nominee: $('pf_nom').value }); flash(r.message); }); }
show('dash');
