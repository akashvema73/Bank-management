// Hindi voice assistant (read-only). Uses the browser's Speech Recognition + Speech Synthesis (Chrome / Edge).
const VOICE = { rec: null, listening: false, greeted: false };
const TX_HI = { DEPOSIT: 'जमा', WITHDRAW: 'निकासी', SCHEME: 'सरकारी योजना का पैसा', TRANSFER_IN: 'पैसे मिले', TRANSFER_OUT: 'पैसे भेजे',
                LOAN_DISBURSE: 'लोन मिला', LOAN_EMI: 'लोन की किश्त', FD_OPEN: 'एफडी खोली', FD_CLOSE: 'एफडी बंद', INTEREST: 'ब्याज मिला' };

function addMsg(who, text) {
  const d = document.createElement('div'); d.className = 'msg ' + who; d.textContent = text;
  const b = $('vlog'); b.appendChild(d); b.scrollTop = b.scrollHeight;
}
function say(text) {
  addMsg('bot', text);
  if (!('speechSynthesis' in window)) return;
  window.speechSynthesis.cancel();
  const u = new SpeechSynthesisUtterance(text); u.lang = 'hi-IN'; u.rate = 0.95;
  const v = window.speechSynthesis.getVoices().find(x => x.lang && x.lang.toLowerCase().startsWith('hi'));
  if (v) u.voice = v;
  window.speechSynthesis.speak(u);
}
const has = (t, words) => words.some(w => t.includes(w));

async function handleCommand(raw) {
  const t = (raw || '').toLowerCase().trim();
  if (!t) return;
  addMsg('me', raw);
  try {
    if (has(t, ['balance', 'बैलेंस', 'बैलन्स', 'कितना पैसा', 'कितने पैसे', 'शेष'])) {
      const a = await api('/customer/account');
      say('आपके खाते ' + a.accountNumber + ' में ' + Math.round(a.balance) + ' रुपये हैं।' + (a.status !== 'ACTIVE' ? ' आपका खाता अभी चालू नहीं है।' : ''));
    } else if (has(t, ['statement', 'स्टेटमेंट', 'transaction', 'ट्रांजैक्शन', 'लेन', 'आखिरी', 'आख़िरी', 'पासबुक', 'passbook'])) {
      const l = await api('/customer/statement?limit=3');
      if (!l.length) say('अभी कोई लेन-देन नहीं हुआ है।');
      else say('आपके आखिरी ' + l.length + ' लेन-देन: ' + l.map(x => (TX_HI[x.type] || x.type) + ' ' + Math.round(x.amount) + ' रुपये').join(', ') + '।');
    } else if (has(t, ['loan', 'लोन', 'कर्ज', 'कर्ज़'])) {
      const l = await api('/customer/loans');
      const act = l.filter(x => x.status === 'ACTIVE'), pen = l.filter(x => x.status === 'PENDING');
      if (!l.length) say('आपका कोई लोन नहीं है।');
      else say('आपके ' + act.length + ' चालू लोन हैं, जिनमें ' + Math.round(act.reduce((s, x) => s + Number(x.outstanding), 0)) + ' रुपये बाकी हैं।' + (pen.length ? ' ' + pen.length + ' लोन मंजूरी का इंतज़ार कर रहे हैं।' : ''));
    } else if (has(t, ['fd', 'एफडी', 'एफ डी', 'फिक्स्ड', 'fixed'])) {
      const l = (await api('/customer/fds')).filter(x => x.status === 'ACTIVE');
      say(l.length ? 'आपकी ' + l.length + ' चालू एफडी हैं, कुल ' + Math.round(l.reduce((s, x) => s + Number(x.amount), 0)) + ' रुपये की।' : 'आपकी कोई चालू एफडी नहीं है।');
    } else if (has(t, ['account number', 'खाता नंबर', 'खाता संख्या', 'अकाउंट नंबर', 'अकाउंट'])) {
      const a = await api('/customer/account');
      say('आपका खाता नंबर ' + a.accountNumber.split('').join(' ') + ' है।');
    } else {
      say('मैं समझ नहीं पाया। आप कह सकते हैं: बैलेंस बताओ, स्टेटमेंट, लोन, एफडी, या खाता नंबर।');
    }
  } catch (e) { say('माफ़ कीजिए, अभी जानकारी नहीं मिल पाई।'); }
}

function toggleMic() {
  const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SR) { say('इस ब्राउज़र में आवाज़ पहचान नहीं है। कृपया Chrome इस्तेमाल करें, या नीचे लिखकर पूछें।'); return; }
  if (VOICE.listening) { VOICE.rec.stop(); return; }
  const r = new SR(); r.lang = 'hi-IN'; r.interimResults = false; r.maxAlternatives = 1;
  r.onstart = () => { VOICE.listening = true; $('micbtn').classList.add('on'); $('vstatus').textContent = 'सुन रहा हूँ... बोलिए'; };
  r.onend = () => { VOICE.listening = false; $('micbtn').classList.remove('on'); $('vstatus').textContent = 'माइक दबाकर बोलिए'; };
  r.onerror = () => { say('आवाज़ सुन नहीं पाया। कृपया दोबारा कोशिश करें।'); };
  r.onresult = e => handleCommand(e.results[0][0].transcript);
  VOICE.rec = r; r.start();
}

function voiceInit() {
  if (VOICE.greeted) return;
  VOICE.greeted = true;
  addMsg('bot', 'नमस्ते ' + (localStorage.getItem('name') || '') + '! मैं आपका बैंक सहायक हूँ। माइक दबाकर या बटन दबाकर पूछिए।');
}
