// Test de bout en bout (jalons 2 à 6) avec la mire de test et Chromium sans écran.
//
// Usage : BRIDGE_URL=http://127.0.0.1:8099 RP_PASSWORD=... RP_TOTP_SECRET=... node tests/e2e/e2e.cjs
// Vérifie : connexion mot de passe + TOTP, vidéo décodée, audio reçu, manette -> passerelle,
// vibration -> manette, overlay, et mesure les latences.
const { chromium } = require('playwright');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const URL = process.env.BRIDGE_URL || 'http://127.0.0.1:8099';
const PASSWORD = process.env.RP_PASSWORD;
const SECRET = process.env.RP_TOTP_SECRET;
const DURATION = Number(process.env.MEASURE_SECONDS || 20);
const RES = Number(process.env.RES || 720);
const FPS = Number(process.env.FPS || 60);

function base32Decode(s) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const c of s.replace(/=+$/, '').toUpperCase()) bits += alphabet.indexOf(c).toString(2).padStart(5, '0');
  const out = [];
  for (let i = 0; i + 8 <= bits.length; i += 8) out.push(parseInt(bits.slice(i, i + 8), 2));
  return Buffer.from(out);
}
function totp(secret, t = Date.now()) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(t / 1000 / 30)));
  const h = crypto.createHmac('sha1', base32Decode(secret)).update(counter).digest();
  const o = h[h.length - 1] & 0xf;
  const code = ((h.readUInt32BE(o) & 0x7fffffff) % 1e6).toString().padStart(6, '0');
  return code;
}

// Manette virtuelle injectée avant le chargement de la page (mapping standard DualSense).
const FAKE_PAD = () => {
  const pad = {
    id: 'DualSense Wireless Controller (STANDARD GAMEPAD Vendor: 054c Product: 0ce6)',
    index: 0, connected: true, mapping: 'standard', timestamp: performance.now(),
    axes: [0, 0, 0, 0],
    buttons: Array.from({ length: 18 }, () => ({ pressed: false, touched: false, value: 0 })),
    vibrationActuator: {
      type: 'dual-rumble',
      calls: [],
      playEffect(type, params) { this.calls.push({ type, ...params, at: Date.now() }); return Promise.resolve('complete'); },
      reset() { this.calls.push({ type: 'reset', at: Date.now() }); return Promise.resolve('complete'); },
    },
  };
  window.__fakePad = pad;
  navigator.getGamepads = () => [pad, null, null, null];
  window.__setPad = (patch) => {
    if (patch.axes) pad.axes = patch.axes;
    if (patch.buttons) for (const [i, v] of Object.entries(patch.buttons)) pad.buttons[i] = { pressed: v > 0.5, touched: v > 0, value: v };
    pad.timestamp = performance.now();
  };
};

function median(a) { const s = [...a].sort((x, y) => x - y); return s[Math.floor(s.length / 2)]; }

(async () => {
  if (!PASSWORD || !SECRET) throw new Error('RP_PASSWORD et RP_TOTP_SECRET requis');
  const results = { url: URL, resolution: RES, fps: FPS, checks: {} };
  const browser = await chromium.launch({ args: ['--autoplay-policy=no-user-gesture-required'] });
  const context = await browser.newContext({ viewport: { width: 915, height: 412 }, deviceScaleFactor: 1 });
  await context.addInitScript(FAKE_PAD);
  const page = await context.newPage();
  const consoleErrors = [];
  page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(m.text()); });
  page.on('pageerror', (e) => consoleErrors.push(String(e)));

  await page.goto(URL);
  await page.waitForSelector('#view-login:not([hidden])');
  await page.addInitScript((s) => localStorage.setItem('rp-settings', JSON.stringify(s)),
    { resolution: RES, fps: FPS, bitrate: 0, deadzone: 0.08, touch: 'auto', overlay: true, phoneVibrate: false });

  // Mauvais code TOTP refusé
  await page.fill('#login-password', PASSWORD);
  await page.fill('#login-code', '000000');
  await page.click('#login-form button[type=submit]');
  await page.waitForFunction(() => document.querySelector('#login-error').textContent.length > 0);
  results.checks.badTotpRejected = true;

  await page.fill('#login-password', PASSWORD);
  await page.fill('#login-code', totp(SECRET));
  await page.click('#login-form button[type=submit]');
  await page.waitForSelector('#view-home:not([hidden])', { timeout: 10000 });
  results.checks.login = true;
  await page.evaluate((s) => localStorage.setItem('rp-settings', JSON.stringify(s)),
    { resolution: RES, fps: FPS, bitrate: 0, deadzone: 0.08, touch: 'auto', overlay: true, phoneVibrate: false });
  await page.reload();
  await page.waitForSelector('#view-home:not([hidden])');
  await page.evaluate(() => window.dispatchEvent(new Event('gamepadconnected')));
  results.checks.gamepadDetectedText = await page.textContent('#gamepad-home');

  const tStart = Date.now();
  await page.click('#btn-play');
  await page.waitForFunction(() => {
    const v = document.querySelector('#video');
    return v && v.videoWidth > 0 && v.currentTime > 0.3;
  }, null, { timeout: 30000 });
  results.timeToFirstFrameMs = Date.now() - tStart;
  results.checks.videoPlaying = true;

  // Mesure pendant DURATION secondes
  const samples = [];
  for (let i = 0; i < DURATION; i++) {
    await page.waitForTimeout(1000);
    samples.push(await page.evaluate(() => ({ ...(window.__rp.session && window.__rp.session.stats) })));
  }
  const stable = samples.slice(3);
  const pick = (k) => stable.map((s) => s[k]).filter((v) => typeof v === 'number');
  results.video = await page.evaluate(() => {
    const v = document.querySelector('#video');
    return { width: v.videoWidth, height: v.videoHeight };
  });
  results.stats = {
    fps_median: median(pick('fps')), mbps_median: median(pick('mbps')),
    ping_ms_median: median(pick('pingMs')), bridge_ms_median: median(pick('bridgeMs')),
    jitter_buffer_ms_median: median(pick('jitterMs')), decode_ms_median: median(pick('decodeMs')),
    processing_ms_median: median(pick('processingMs')), input_rtt_ms_median: median(pick('inputRttMs')),
    h264_profile: stable.length ? stable[stable.length - 1].profile : null,
    decoder: stable.length ? stable[stable.length - 1].decoder : null,
  };
  results.glassToGlass = await page.evaluate(() => window.__rp.latency);
  results.overlayText = await page.textContent('#overlay-stats');

  // Audio : octets reçus sur la piste Opus
  results.audio = await page.evaluate(async () => {
    const rep = await window.__rp.session.pc.getStats();
    let a = null;
    rep.forEach((s) => { if (s.type === 'inbound-rtp' && s.kind === 'audio') a = s; });
    let codec = null;
    if (a) rep.forEach((s) => { if (s.id === a.codecId) codec = s.mimeType; });
    return a ? { packetsReceived: a.packetsReceived, bytesReceived: a.bytesReceived, codec, totalSamplesReceived: a.totalSamplesReceived } : null;
  });
  results.videoCodec = await page.evaluate(async () => {
    const rep = await window.__rp.session.pc.getStats();
    let v = null, codec = null;
    rep.forEach((s) => { if (s.type === 'inbound-rtp' && s.kind === 'video') v = s; });
    rep.forEach((s) => { if (v && s.id === v.codecId) codec = `${s.mimeType} ${s.sdpFmtpLine || ''}`; });
    return codec;
  });

  // Manette -> passerelle : stick gauche à fond à droite + ✕ + R2 à moitié
  const api = (p) => page.evaluate(async (p) => (await fetch(p)).json(), p);
  const before = await api('/api/debug/input');
  const tPress = Date.now();
  await page.evaluate(() => window.__setPad({ axes: [1, 0, 0, 0], buttons: { 0: 1, 7: 0.5 } }));
  let after = before;
  for (let i = 0; i < 100; i++) {
    after = await api('/api/debug/input');
    if (after.state_hex && after.state_hex !== before.state_hex && after.state_hex.startsWith('01000000')) break;
    await page.waitForTimeout(5);
  }
  results.input = {
    state_hex: after.state_hex,
    expected_prefix: '01000000' + '00' + '80' + 'ff7f',
    gamepad_to_bridge_ms: after.received_at * 1000 - tPress,
  };
  results.checks.inputReachedBridge = !!after.state_hex && after.state_hex.startsWith('0100000000' + '80' + 'ff7f');
  await page.waitForTimeout(300);
  results.rumbleCalls = await page.evaluate(() => window.__fakePad.vibrationActuator.calls.slice(0, 3));
  results.checks.rumbleReachedGamepad = results.rumbleCalls.some((c) => c.type === 'dual-rumble' && c.strongMagnitude > 0.5);
  await page.evaluate(() => window.__setPad({ axes: [0, 0, 0, 0], buttons: { 0: 0, 7: 0 } }));

  fs.mkdirSync(path.join(__dirname, 'out'), { recursive: true });
  await page.screenshot({ path: path.join(__dirname, 'out', `player-${RES}p${FPS}.png`) });

  // Quitter proprement
  await page.click('#ov-quit');
  await page.waitForSelector('#view-home:not([hidden])', { timeout: 10000 });
  results.checks.quitBackHome = true;
  results.consoleErrors = consoleErrors;
  await browser.close();

  const out = path.join(__dirname, 'out', `results-${RES}p${FPS}.json`);
  fs.writeFileSync(out, JSON.stringify(results, null, 2));
  console.log(JSON.stringify(results, null, 2));
})().catch((e) => { console.error(e); process.exit(1); });
