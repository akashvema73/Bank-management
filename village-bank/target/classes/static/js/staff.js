const ROLE = localStorage.getItem('role');
if (!token() || (ROLE !== 'ADMIN' && ROLE !== 'EMPLOYEE')) location.href = '/index.html';
$('who').textContent = localStorage.getItem('name') + ' (' + ROLE + ')';
const ALL = [['pending','Pending Accounts',0],['customers','Customers',0],['cash','Cash Counter',0],['passbook','Passbook',0],['loans','Loans',1],['complaints','Complaints',0],['report','Reports',1],['alerts','Fraud Alerts',1],['rules','Rules and Interest',1],['audit','Audit Log',1],['employees','Employees',1],['password','Change Password',0]];
const TABS = ALL.filter(t => !t[2] || ROLE === 'ADMIN');
ALL.forEach(t => { if (t[2] && ROLE !== 'ADMIN') $('s-' + t[0]).remove(); });
$('nav').innerHTML = TABS.map(t => `<button id="b-${t[0]}" data-i18n onclick="show('${t[0]}')">${t[1]}</button>`).join('');
const LOAD = { pending: loadPending, customers: loadCustomers, cash: () => {}, passbook: () => {}, loans: loadLoans, complaints: loadComplaints, report: loadReport, alerts: loadAlerts, rules: loadRules, audit: loadAudit, employees: loadEmployees, password: () => {} };
function show(t) {
  stopScan();
  TABS.forEach(x => { $('s-' + x[0]).style.display = x[0] === t ? 'block' : 'none'; $('b-' + x[0]).classList.toggle('on', x[0] === t); });
  run(LOAD[t]); applyLang();
}
async function loadPending() {
  const l = await api('/staff/pending');
  $('pendlist').innerHTML = table(['Account','Name','Mobile','Aadhaar','Type','Group',''], l.map(a => [esc(a.accountNumber), esc(a.name), esc(a.mobile), esc(a.aadhaar), esc(a.type), esc(a.shgName),
    `<button class="sm" onclick="acct(${a.id},'approve')">Approve</button><button class="sm red" onclick="acct(${a.id},'reject')">Reject</button>`]));
}
async function acct(id, action) { run(async () => { const r = await api('/staff/accounts/' + id + '/' + action, 'POST'); flash(r.message); loadPending(); loadCustomers(); }); }
async function loadCustomers() {
  const l = await api('/staff/customers?q=' + encodeURIComponent($('q').value));
  $('custlist').innerHTML = table(['Account','Name','Mobile','Type','Balance','Status','Login','Actions'], l.map(a => [esc(a.accountNumber), esc(a.name), esc(a.mobile), esc(a.type) + (a.shgName ? ' / ' + esc(a.shgName) : ''), money(a.balance), tag(a.status), a.locked ? '<span class="tag BLOCKED">LOCKED</span>' : 'OK',
    ROLE === 'ADMIN' ? ((a.status === 'BLOCKED' ? `<button class="sm" onclick="acct(${a.id},'unblock')">Unblock</button>` : (a.status === 'ACTIVE' ? `<button class="sm red" onclick="acct(${a.id},'block')">Block</button>` : '')) + (a.locked ? `<button class="sm" onclick="unlock(${a.userId})">Unlock login</button>` : '') + `<button class="sm" onclick="resetPw(${a.userId})">Reset password</button>`) : '']));
}
async function unlock(id) { run(async () => { const r = await api('/staff/users/' + id + '/unlock', 'POST'); flash(r.message); loadCustomers(); }); }
async function cash(kind) { run(async () => {
  const r = await api('/staff/cash', 'POST', { kind, accountNumber: $('c_acc').value.trim(), amount: $('c_amt').value, description: kind === 'SCHEME' ? $('c_scheme').value : '' });
  flash(r.message); $('c_amt').value = '';
}); }
async function passbook() { run(async () => {
  const no = $('pb_acc').value.trim();
  const l = await api('/staff/statement/' + encodeURIComponent(no));
  $('pblist').innerHTML = '<h3>Account ' + esc(no) + '</h3>' + table(['Date','Type','Amount','Balance','Details'], l.map(t => [dt(t.createdAt), esc(t.type), money(t.amount), money(t.balanceAfter), esc(t.description)]));
}); }
async function loadLoans() {
  const l = await api('/staff/loans/pending');
  $('loanlist').innerHTML = '<p class="muted">Score is a rule-based help for the manager (not real AI): HIGH 70+, MEDIUM 40-69, LOW below 40. Hover on the score to see why.</p>' + table(['#','Account','Type','Amount','Months','Land / Crop','Purpose','Score','Interest %',''], l.map(x => [x.id, esc(x.accountNumber), esc(x.loanType) + (x.cropSeason ? ' (' + esc(x.cropSeason) + ')' : ''), money(x.amount), x.months, x.acres ? esc(x.acres) + ' acre ' + esc(x.crop) : '-', esc(x.purpose),
    `<span class="tag ${x.rating === 'HIGH' ? 'ACTIVE' : (x.rating === 'MEDIUM' ? 'PENDING' : 'BLOCKED')}" title="${esc(x.details)}">${x.score} ${esc(x.rating)}</span>`,
    `<input id="rt${x.id}" type="number" step="0.25" style="width:80px" value="${x.loanType === 'KCC' ? 7 : (x.loanType === 'GOLD' ? 9 : 12)}">`,
    `<button class="sm" onclick="loanAct(${x.id},'approve')">Approve</button><button class="sm red" onclick="loanAct(${x.id},'reject')">Reject</button>`]));
}
async function loanAct(id, a) { run(async () => { const r = await api('/staff/loans/' + id + '/' + a, 'POST', { rate: a === 'approve' ? $('rt' + id).value : 0 }); flash(r.message); loadLoans(); }); }
async function loadComplaints() {
  const l = await api('/staff/complaints');
  $('cmlist').innerHTML = table(['Date','From','Message','Status','Reply'], l.map(c => [dt(c.createdAt), esc(c.username), esc(c.message), tag(c.status),
    c.status === 'OPEN' ? `<input id="rc${c.id}" style="width:180px"><button class="sm" onclick="reply(${c.id})">Send</button>` : esc(c.reply)]));
}
async function reply(id) { run(async () => { const r = await api('/staff/complaints/' + id + '/reply', 'POST', { reply: $('rc' + id).value }); flash(r.message); loadComplaints(); }); }
async function loadReport() {
  const r = await api('/staff/report');
  const mx = Math.max(1, ...r.last7days.map(d => Math.max(d.deposit, d.withdraw)));
  $('rep').innerHTML = `<div class="grid">
   <div class="stat">Total accounts<b>${r.totalAccounts}</b></div><div class="stat">Active accounts<b>${r.activeAccounts}</b></div><div class="stat">Pending accounts<b>${r.pendingAccounts}</b></div>
   <div class="stat">Total deposits (balance)<b>${money(r.totalDeposits)}</b></div><div class="stat">Active loans<b>${r.activeLoans}</b></div><div class="stat">Loan outstanding<b>${money(r.loanOutstanding)}</b></div>
   <div class="stat">Pending loans<b>${r.pendingLoans}</b></div><div class="stat">Active FDs<b>${r.activeFds}</b></div><div class="stat">FD amount<b>${money(r.fdAmount)}</b></div><div class="stat">Open fraud alerts<b>${r.openAlerts}</b></div></div>
   <h3 style="margin-top:20px">Last 7 days (green = deposit, red = withdraw)</h3>
   <div class="bar">${r.last7days.map(d => `<div><span style="height:${d.deposit / mx * 110}px;background:#43a047"></span><span style="height:${d.withdraw / mx * 110}px;background:#e53935"></span><br>${d.date.slice(5)}<br>${money(d.deposit).replace('.00', '')}<br>${money(d.withdraw).replace('.00', '')}</div>`).join('')}</div>`;
}
async function loadAudit() {
  const l = await api('/staff/audit');
  $('audlist').innerHTML = table(['Time','User','Action'], l.map(a => [dt(a.createdAt), esc(a.username), esc(a.action)]));
}
async function addEmp() { run(async () => { const r = await api('/staff/employees', 'POST', { fullName: $('e_name').value, username: $('e_user').value, mobile: $('e_mob').value, password: $('e_pass').value }); flash(r.message); ['e_name','e_user','e_mob','e_pass'].forEach(i => $(i).value = ''); loadEmployees(); }); }
function pdfPassbook() {
  const no = $('pb_acc').value.trim();
  if (!no) { flash('Enter the account number first', false); return; }
  downloadPdf('/staff/passbook/' + encodeURIComponent(no) + '/pdf', 'passbook-' + no + '.pdf');
}
async function resetPw(id) {
  if (!confirm('Reset this password? A temporary password will be shown once.')) return;
  run(async () => {
    const r = await api('/staff/users/' + id + '/reset-password', 'POST');
    alert('Temporary password: ' + r.password + '\n\nTell the user to login and change it (Change Password).');
    if ($('s-employees').style.display === 'block') loadEmployees(); else loadCustomers();
  });
}
async function loadAlerts() {
  const l = await api('/staff/alerts');
  $('alertlist').innerHTML = table(['Time','Account','Amount','Risk','Why flagged','Status',''], l.map(a => [dt(a.createdAt), esc(a.accountNumber), money(a.amount), `<span class="tag ${a.riskScore >= 70 ? 'BLOCKED' : 'PENDING'}">${a.riskScore}</span>`, esc(a.reason), tag(a.status), a.status === 'OPEN' ? `<button class="sm" onclick="reviewAlert(${a.id})">Mark reviewed</button>` : '']));
}
async function reviewAlert(id) { run(async () => { const r = await api('/staff/alerts/' + id + '/review', 'POST'); flash(r.message); loadAlerts(); }); }
async function loadRules() {
  const r = await api('/me/rules');
  $('ruleslist').innerHTML = `<div class="grid"><div class="stat">Savings interest<b>${r.interestRate}% a year</b></div><div class="stat">Minimum balance (Savings)<b>${money(r.minBalance)}</b></div><div class="stat">Daily withdraw + transfer limit<b>${money(r.dailyLimit)}</b></div><div class="stat">Fraud alert for amount from<b>${money(r.fraudLargeAmount)}</b></div></div><p class="muted">Change these values in application.properties (bank.*). Interest is added automatically on the 1st of every month, or with the button below (only once a month per account).</p>`;
}
async function runInterest() {
  if (!confirm("Credit this month's interest to all active accounts? Each account gets it only once a month.")) return;
  run(async () => { const r = await api('/staff/interest/run', 'POST'); flash(r.message); });
}
async function loadEmployees() {
  const l = await api('/staff/employees');
  $('emplist').innerHTML = table(['Name','Username','Mobile','Login',''], l.map(e => [esc(e.fullName), esc(e.username), esc(e.mobile), e.locked ? '<span class="tag BLOCKED">LOCKED</span>' : 'OK', (e.locked ? `<button class="sm" onclick="unlockEmp(${e.id})">Unlock login</button>` : '') + `<button class="sm" onclick="resetPw(${e.id})">Reset password</button>`]));
}
async function unlockEmp(id) { run(async () => { const r = await api('/staff/users/' + id + '/unlock', 'POST'); flash(r.message); loadEmployees(); }); }
show('pending');
