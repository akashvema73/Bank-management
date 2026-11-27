const $ = id => document.getElementById(id);
const token = () => localStorage.getItem('token');
let WRITING = false;   // stops double-click: only one POST/PUT can run at a time
async function api(path, method = 'GET', body) {
  if (method !== 'GET') {
    if (WRITING) throw new Error('Please wait, the previous request is still running');
    WRITING = true;
  }
  try { return await apiCall(path, method, body); }
  finally { if (method !== 'GET') WRITING = false; }
}
async function apiCall(path, method, body) {
  const r = await fetch('/api' + path, { method, headers: { 'Content-Type': 'application/json', 'X-Auth-Token': token() || '' }, body: body ? JSON.stringify(body) : undefined });
  let d = null; try { d = await r.json(); } catch (e) {}
  if (r.status === 401 && token()) { logout(); throw new Error('Session expired'); }
  if (!r.ok) throw new Error((d && d.message) || 'Something went wrong');
  return d;
}
function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }
function money(n) { return '₹' + Number(n || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }); }
function dt(s) { return s ? String(s).replace('T', ' ').substring(0, 16) : ''; }
function tag(s) { return '<span class="tag ' + esc(s) + '">' + esc(s) + '</span>'; }
function table(h, rows) {
  if (!rows.length) return '<p class="muted">No records</p>';
  return '<div class="scroll"><table><tr>' + h.map(x => '<th>' + x + '</th>').join('') + '</tr>' + rows.map(r => '<tr>' + r.map(c => '<td>' + c + '</td>').join('') + '</tr>').join('') + '</table></div>';
}
function flash(msg, ok = true) {
  let t = $('toast'); if (!t) { t = document.createElement('div'); t.id = 'toast'; document.body.appendChild(t); }
  t.textContent = msg; t.style.background = ok ? '#2e7d32' : '#c62828'; t.style.display = 'block';
  clearTimeout(t.h); t.h = setTimeout(() => t.style.display = 'none', 3500);
}
function logout() { ['token', 'role', 'name'].forEach(k => localStorage.removeItem(k)); location.href = '/index.html'; }
async function run(fn) { try { await fn(); } catch (e) { flash(e.message, false); } }

// ---- Hindi / English toggle ----
const HI = {
 'Gram Bank':'ग्राम बैंक','Login':'लॉगिन','Open Account':'खाता खोलें','Mobile Number':'मोबाइल नंबर','Password':'पासवर्ड',
 'Full Name':'पूरा नाम','Aadhaar Number':'आधार नंबर','Address':'पता','Nominee':'नॉमिनी','Account Type':'खाते का प्रकार',
 'Logout':'लॉगआउट','Home':'होम','Transfer':'पैसे भेजें','Statement':'स्टेटमेंट','Loans':'लोन','Fixed Deposit':'फिक्स्ड डिपॉजिट',
 'Complaints':'शिकायत','Profile':'प्रोफाइल','Account Number':'खाता संख्या','Amount':'राशि','Remark':'टिप्पणी',
 'Send Money':'पैसे भेजें','Print Passbook':'पासबुक प्रिंट करें','Apply for Loan':'लोन के लिए आवेदन','My Loans':'मेरे लोन',
 'Last 10 Transactions':'आखिरी 10 लेन-देन','Submit':'जमा करें','Save':'सेव करें','Pending Accounts':'लंबित खाते','Customers':'ग्राहक',
 'Cash Counter':'कैश काउंटर','Passbook':'पासबुक','Reports':'रिपोर्ट','Audit Log':'ऑडिट लॉग','Employees':'कर्मचारी','Deposit':'जमा','Withdraw':'निकासी',
 'Loan Type':'लोन का प्रकार','Months':'महीने','Purpose':'उद्देश्य','Crop Season':'फसल का मौसम','Search':'खोजें','Voice Assistant':'आवाज़ सहायक','Govt Scheme Credit':'सरकारी योजना का पैसा'
};
function applyLang() {
  const hi = localStorage.getItem('lang') === 'hi';
  document.querySelectorAll('[data-i18n]').forEach(e => {
    if (!e.dataset.en) e.dataset.en = e.textContent.trim();
    e.textContent = hi ? (HI[e.dataset.en] || e.dataset.en) : e.dataset.en;
  });
}
function toggleLang() { localStorage.setItem('lang', localStorage.getItem('lang') === 'hi' ? 'en' : 'hi'); applyLang(); }
document.addEventListener('DOMContentLoaded', applyLang);

// ---- PDF download (needs the login token, so we use fetch and then save the file) ----
async function downloadPdf(path, name) {
  try {
    const r = await fetch('/api' + path, { headers: { 'X-Auth-Token': token() || '' } });
    if (!r.ok) { let d = null; try { d = await r.json(); } catch (e) {} throw new Error((d && d.message) || 'Download failed'); }
    const b = await r.blob(); const a = document.createElement('a');
    a.href = URL.createObjectURL(b); a.download = name; document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  } catch (e) { flash(e.message, false); }
}
// ---- change my own password (customer, employee, admin) ----
function changePw() { run(async () => {
  const r = await api('/me/password', 'POST', { oldPassword: $('pw_old').value, newPassword: $('pw_new').value });
  flash(r.message); $('pw_old').value = ''; $('pw_new').value = '';
}); }
