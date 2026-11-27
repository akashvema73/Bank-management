// ---------- QR code: show my QR, and scan another account's QR ----------
// QR text format:  GRAMBANK:VB100001   (only the account number, never money)
// Uses js/qrcode.js (MIT, makes the QR) and js/jsQR.js (Apache-2.0, reads the QR). Both work offline.

async function loadQr() {
  const a = await api('/customer/account');
  drawQr(a);
}

function drawQr(a) {
  const qr = qrcode(0, 'M');
  qr.addData('GRAMBANK:' + a.accountNumber);
  qr.make();
  const n = qr.getModuleCount(), cell = 8, quiet = 4, size = (n + quiet * 2) * cell;
  const cv = $('qr_card');
  cv.width = size + 40; cv.height = size + 126;
  const x = cv.getContext('2d');
  x.fillStyle = '#ffffff'; x.fillRect(0, 0, cv.width, cv.height);
  x.fillStyle = '#F26B1F'; x.fillRect(0, 0, cv.width, 46);
  x.fillStyle = '#ffffff'; x.font = 'bold 22px Arial'; x.textAlign = 'center';
  x.fillText('Gram Bank - Pay me', cv.width / 2, 31);
  x.fillStyle = '#000000';
  for (let r = 0; r < n; r++) for (let c = 0; c < n; c++)
    if (qr.isDark(r, c)) x.fillRect(20 + (c + quiet) * cell, 56 + (r + quiet) * cell, cell, cell);
  x.fillStyle = '#222222'; x.font = 'bold 18px Arial';
  x.fillText(localStorage.getItem('name') || '', cv.width / 2, 56 + size + 24);
  x.font = '16px Arial';
  x.fillText('Account: ' + a.accountNumber, cv.width / 2, 56 + size + 48);
}

function downloadQr() {
  const a = document.createElement('a');
  a.href = $('qr_card').toDataURL('image/png');
  a.download = 'gram-bank-qr.png';
  document.body.appendChild(a); a.click(); a.remove();
}

// ---- scanning ----
let SCAN = null;

function applyQr(text, target) {
  const m = String(text).match(/VB\d+/i);
  if (!m) { flash('This QR is not a Gram Bank account QR', false); return false; }
  $(target).value = m[0].toUpperCase();
  flash('Account ' + m[0].toUpperCase() + ' filled from QR');
  return true;
}

async function startScan(target) {
  stopScan();
  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
    flash('Camera is not available here. Use Chrome or Edge on localhost, or upload a QR picture.', false); return;
  }
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
    const v = $('qr_video');
    v.srcObject = stream; await v.play();
    $('scanbox').style.display = 'block';
    SCAN = { stream, on: true, last: '' };
    const c = document.createElement('canvas'), x = c.getContext('2d', { willReadFrequently: true });
    const tick = () => {
      if (!SCAN || !SCAN.on) return;
      if (v.readyState === v.HAVE_ENOUGH_DATA && v.videoWidth) {
        c.width = v.videoWidth; c.height = v.videoHeight;
        x.drawImage(v, 0, 0);
        const d = x.getImageData(0, 0, c.width, c.height);
        const r = jsQR(d.data, d.width, d.height);
        if (r && r.data && r.data !== SCAN.last) {
          SCAN.last = r.data;
          if (applyQr(r.data, target)) { stopScan(); return; }
        }
      }
      requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  } catch (e) { flash('Could not open the camera: ' + e.message, false); }
}

function stopScan() {
  if (SCAN) { SCAN.on = false; SCAN.stream.getTracks().forEach(t => t.stop()); SCAN = null; }
  const b = $('scanbox'); if (b) b.style.display = 'none';
}

// scan from a picture (works without a camera)
function scanFile(inp, target) {
  const f = inp.files && inp.files[0];
  if (!f) return;
  const img = new Image();
  img.onload = () => {
    const c = document.createElement('canvas'); c.width = img.width; c.height = img.height;
    const x = c.getContext('2d'); x.drawImage(img, 0, 0);
    const d = x.getImageData(0, 0, c.width, c.height);
    const r = jsQR(d.data, d.width, d.height);
    if (r && r.data) applyQr(r.data, target); else flash('No QR code found in this picture', false);
    URL.revokeObjectURL(img.src); inp.value = '';
  };
  img.onerror = () => flash('Could not read this picture', false);
  img.src = URL.createObjectURL(f);
}
