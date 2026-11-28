// Test de l'assistant de configuration avec une manette au mapping NON standard
// (cas typique d'une DualSense sur Android 10) : boutons permutés, croix sur un axe « hat »,
// gâchettes sur des axes au repos à -1.
const { chromium } = require('playwright');
const crypto = require('crypto');

const URL = process.env.BRIDGE_URL || 'http://127.0.0.1:8099';
function b32(s) { const a = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'; let bits = ''; for (const c of s) bits += a.indexOf(c).toString(2).padStart(5, '0'); const o = []; for (let i = 0; i + 8 <= bits.length; i += 8) o.push(parseInt(bits.slice(i, i + 8), 2)); return Buffer.from(o); }
function totp(s) { const c = Buffer.alloc(8); c.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000))); const h = crypto.createHmac('sha1', b32(s)).update(c).digest(); const o = h[19] & 15; return ((h.readUInt32BE(o) & 0x7fffffff) % 1e6).toString().padStart(6, '0'); }

const FAKE = () => {
  const pad = {
    id: 'Wireless Controller (Vendor: 054c Product: 0ce6)', index: 0, connected: true, mapping: '',
    timestamp: 0, axes: [0, 0, 0, -1, -1, 0, 0, 0, 0, 1.2857], buttons: Array.from({ length: 16 }, () => ({ pressed: false, value: 0 })),
  };
  navigator.getGamepads = () => [pad];
  window.__pad = pad;
};

// Disposition non standard simulée
const BTN_IDX = { cross: 1, circle: 2, square: 0, triangle: 3, l1: 4, r1: 5, share: 8, options: 9, l3: 10, r3: 11, ps: 12, touchpad: 13 };
const HAT = { up: -1, right: -0.4286, down: 0.1429, left: 0.7143 };
const TRIG = { l2: 3, r2: 4 };
const STICK = { lx: [0, 1], ly: [1, 1], rx: [2, 1], ry: [5, 1] };
const ORDER = ['cross', 'circle', 'square', 'triangle', 'l1', 'r1', 'l2', 'r2', 'share', 'options', 'l3', 'r3', 'up', 'down', 'left', 'right', 'ps', 'touchpad', 'lx', 'ly', 'rx', 'ry'];

(async () => {
  const browser = await chromium.launch({ args: ['--autoplay-policy=no-user-gesture-required'] });
  const page = await (await browser.newContext()).newPage();
  await page.addInitScript(FAKE);
  await page.goto(URL);
  await page.fill('#login-password', process.env.RP_PASSWORD);
  await page.fill('#login-code', totp(process.env.RP_TOTP_SECRET));
  await page.click('#login-form button[type=submit]');
  await page.waitForSelector('#view-home:not([hidden])');
  await page.evaluate(() => window.dispatchEvent(new Event('gamepadconnected')));
  const before = await page.textContent('#gamepad-home');
  await page.click('#btn-remap');
  for (const name of ORDER) {
    await page.waitForTimeout(60);
    await page.evaluate(({ name, BTN_IDX, HAT, TRIG, STICK }) => {
      const p = window.__pad;
      if (name in BTN_IDX) p.buttons[BTN_IDX[name]] = { pressed: true, value: 1 };
      else if (name in HAT) p.axes[9] = HAT[name];
      else if (name in TRIG) p.axes[TRIG[name]] = 1;
      else if (name in STICK) p.axes[STICK[name][0]] = STICK[name][1];
    }, { name, BTN_IDX, HAT, TRIG, STICK });
    await page.waitForTimeout(60);
    await page.evaluate(() => {
      const p = window.__pad;
      p.buttons = p.buttons.map(() => ({ pressed: false, value: 0 }));
      p.axes = [0, 0, 0, -1, -1, 0, 0, 0, 0, 1.2857];
    });
  }
  await page.waitForSelector('#remap', { state: 'hidden', timeout: 5000 });
  const after = await page.textContent('#gamepad-home');

  // ✕ + croix ↑ + L2 à fond + stick gauche à droite
  await page.evaluate(() => {
    const p = window.__pad;
    p.buttons[1] = { pressed: true, value: 1 };
    p.axes[9] = -1; p.axes[3] = 1; p.axes[0] = 1;
  });
  const state = await page.evaluate(() => window.__rp.currentState());
  const ok = state.buttons === ((1 << 0) | (1 << 6)) && state.l2 === 255 && state.lx === 32767 && state.r2 === 0;
  console.log(JSON.stringify({ before, after, state, ok }, null, 1));
  await browser.close();
  process.exit(ok ? 0 : 1);
})().catch((e) => { console.error(e); process.exit(1); });
