// Application principale : vues, réglages, plein écran, boucle d'entrées.
import {
  BTN, REMAP_AXES, REMAP_BUTTONS, Rumble, activeGamepad, detectAxis, detectButton, emptyState, gamepadLabel,
  isAtRest, loadPadMap, mergeStates, readGamepad, savePadMap, snapshot,
} from './controller.js';
import { BarcodeLatency } from './latency.js';
import { StreamSession } from './session.js';
import { TouchControls } from './touch.js';

const $ = (id) => document.getElementById(id);

// ---------------------------------------------------------------- réglages
const DEFAULTS = { resolution: 720, fps: 60, bitrate: 0, deadzone: 0.08, touch: 'auto', overlay: true, phoneVibrate: false };
function loadSettings() {
  try { return { ...DEFAULTS, ...JSON.parse(localStorage.getItem('rp-settings') || '{}') }; } catch (e) { return { ...DEFAULTS }; }
}
function saveSettings() {
  try { localStorage.setItem('rp-settings', JSON.stringify(settings)); } catch (e) { /* stockage indisponible */ }
}
const settings = loadSettings();

const QUIT_REASONS = {
  'Session Request: Remote Play already in use': 'La lecture à distance est déjà utilisée par un autre appareil.',
  'Session Request: Connection Refused': 'La PS5 a refusé la connexion (clés d\'enregistrement invalides ?).',
  'Session Request: Remote Play crashed': 'Le service de lecture à distance de la PS5 a planté. Réessaie.',
  'Session Request: Version Mismatch': 'Version du protocole incompatible : mets à jour chiaki-ng (voir README).',
  'Stream Connection: Remote disconnected': 'La PS5 a fermé la connexion.',
  'Stream Connection: Remote shut down': 'La PS5 s\'est mise en veille ou s\'est éteinte.',
  'Stopped': 'Session terminée.',
};

// ---------------------------------------------------------------- état global
let session = null;
let wakeLock = null;
let latency = null;
let statusTimer = null;
let source = 'ps5';
const virtual = { buttons: 0 };           // boutons de l'overlay (PS, Share, Options)
const touch = new TouchControls($('touch'));
const rumble = new Rumble(() => settings.phoneVibrate);

function show(view) {
  for (const id of ['view-login', 'view-home', 'view-player']) $(id).hidden = id !== view;
}

async function api(path, body) {
  const opts = body === undefined
    ? { credentials: 'same-origin' }
    : { method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
  const res = await fetch(path, opts);
  const data = await res.json().catch(() => ({}));
  if (res.status === 401 && path !== '/api/login') { show('view-login'); throw new Error('Session expirée'); }
  if (!res.ok) throw new Error(data.error || `Erreur ${res.status}`);
  return data;
}

// ---------------------------------------------------------------- connexion
$('login-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  $('login-error').textContent = '';
  try {
    await api('/api/login', { password: $('login-password').value, code: $('login-code').value });
    $('login-password').value = '';
    $('login-code').value = '';
    await enterHome();
  } catch (err) {
    $('login-error').textContent = err.message;
  }
});

$('btn-logout').addEventListener('click', async () => {
  try { await api('/api/logout', {}); } catch (e) { /* ignoré */ }
  clearInterval(statusTimer);
  show('view-login');
});

// ---------------------------------------------------------------- accueil
function bindSettings() {
  const res = $('set-resolution'), fps = $('set-fps'), br = $('set-bitrate'), dz = $('set-deadzone');
  const tc = $('set-touch'), ov = $('set-overlay'), pv = $('set-phone-vibrate');
  res.value = String(settings.resolution); fps.value = String(settings.fps);
  br.value = String(settings.bitrate); dz.value = String(settings.deadzone);
  tc.value = settings.touch; ov.checked = settings.overlay; pv.checked = settings.phoneVibrate;
  const render = () => {
    $('out-bitrate').textContent = settings.bitrate ? `${(settings.bitrate / 1000).toFixed(0)} Mb/s` : 'auto (PS5)';
    $('out-deadzone').textContent = `${Math.round(settings.deadzone * 100)} %`;
  };
  const update = () => {
    settings.resolution = Number(res.value); settings.fps = Number(fps.value);
    settings.bitrate = Number(br.value); settings.deadzone = Number(dz.value);
    settings.touch = tc.value; settings.overlay = ov.checked; settings.phoneVibrate = pv.checked;
    saveSettings(); render();
  };
  for (const el of [res, fps, br, dz, tc, ov, pv]) el.addEventListener('input', update);
  render();
}

async function refreshStatus() {
  try {
    const st = await api('/api/status');
    source = st.source;
    const c = st.console || {};
    const dot = $('console-dot');
    dot.className = 'dot';
    const name = c.host_name ? ` « ${c.host_name} »` : '';
    if (c.state === 'ready') { dot.classList.add('ok'); $('console-status').textContent = `PS5${name} allumée${c.running_app_name ? ` — ${c.running_app_name}` : ''}`; }
    else if (c.state === 'standby') { dot.classList.add('warn'); $('console-status').textContent = `PS5${name} en veille (réveil automatique en jouant)`; }
    else { dot.classList.add('bad'); $('console-status').textContent = 'PS5 injoignable depuis la passerelle'; }
  } catch (e) {
    $('console-status').textContent = e.message;
  }
}

// Mapping personnalisé mis en cache par manette (pas de lecture du stockage à 120 Hz).
const padMaps = new Map();
function padMapFor(gp) {
  if (!gp) return null;
  if (!padMaps.has(gp.id)) padMaps.set(gp.id, loadPadMap(gp));
  return padMaps.get(gp.id);
}

function updateGamepadText() {
  const gp = activeGamepad();
  const custom = gp && padMapFor(gp);
  let text = '🎮 Aucune manette détectée — appuie sur un bouton de la manette.';
  if (gp) {
    text = `🎮 ${gamepadLabel(gp)} connectée`;
    if (custom) text += ' (boutons configurés manuellement)';
    else if (gp.mapping !== 'standard') text += ' — mapping non standard : lance « Configurer les boutons » si les touches sont mélangées.';
  }
  $('gamepad-home').textContent = text;
  $('btn-remap').hidden = !gp;
  $('btn-remap-reset').hidden = !custom;
  updateTouchVisibility();
}

// ---------------------------------------------------------------- assistant de configuration
let remap = null;
function remapStep() {
  const steps = [...REMAP_BUTTONS.map(([k, l]) => ({ kind: 'b', k, l })), ...REMAP_AXES.map(([k, l]) => ({ kind: 'a', k, l }))];
  return { steps, index: 0, map: { b: {}, a: {} }, base: null, waitRelease: false, timer: null };
}
function remapRender() {
  const st = remap.steps[remap.index];
  $('remap-progress').textContent = `Étape ${remap.index + 1} / ${remap.steps.length} — manette au repos, puis :`;
  $('remap-prompt').textContent = st.kind === 'b' ? `Appuie sur ${st.l}` : st.l;
}
function remapNext() {
  remap.index += 1;
  remap.base = null;
  if (remap.index >= remap.steps.length) {
    const gp = activeGamepad();
    if (gp) { savePadMap(gp, remap.map); padMaps.set(gp.id, remap.map); }
    remapStop();
    updateGamepadText();
    return;
  }
  remapRender();
}
function remapStop() {
  if (remap) clearInterval(remap.timer);
  remap = null;
  $('remap').hidden = true;
}
function remapTick() {
  const gp = activeGamepad();
  if (!gp || !remap) return;
  if (!remap.base) { remap.base = snapshot(gp); return; }
  if (remap.waitRelease) {
    if (isAtRest(gp, remap.base)) { remap.waitRelease = false; remapNext(); }
    return;
  }
  const st = remap.steps[remap.index];
  const found = st.kind === 'b' ? detectButton(gp, remap.base) : detectAxis(gp, remap.base);
  if (found) {
    if (st.kind === 'b') remap.map.b[st.k] = found; else remap.map.a[st.k] = found;
    $('remap-prompt').textContent = '✔ Relâche…';
    remap.waitRelease = true;
  }
}
$('btn-remap').addEventListener('click', () => {
  remap = remapStep();
  $('remap').hidden = false;
  remapRender();
  remap.timer = setInterval(remapTick, 16);
});
$('remap-skip').addEventListener('click', () => { if (remap) { remap.waitRelease = false; remapNext(); } });
$('remap-cancel').addEventListener('click', remapStop);
$('btn-remap-reset').addEventListener('click', () => {
  const gp = activeGamepad();
  if (gp) { savePadMap(gp, null); padMaps.set(gp.id, null); }
  updateGamepadText();
});
window.addEventListener('gamepadconnected', updateGamepadText);
window.addEventListener('gamepaddisconnected', updateGamepadText);

async function enterHome() {
  show('view-home');
  updateGamepadText();
  await refreshStatus();
  clearInterval(statusTimer);
  statusTimer = setInterval(() => { if (!$('view-home').hidden && !document.hidden) refreshStatus(); }, 5000);
}

$('btn-wake').addEventListener('click', async () => {
  $('home-error').textContent = '';
  $('console-status').textContent = 'Réveil envoyé…';
  try { await api('/api/wake', {}); } catch (e) { $('home-error').textContent = e.message; }
  setTimeout(refreshStatus, 4000);
});

$('btn-standby').addEventListener('click', async () => {
  $('home-error').textContent = '';
  try { await api('/api/standby', {}); $('console-status').textContent = 'Mise en veille demandée'; } catch (e) { $('home-error').textContent = e.message; }
});

// ---------------------------------------------------------------- lecteur
function updateTouchVisibility() {
  const hasPad = !!activeGamepad();
  const visible = settings.touch === 'always' || (settings.touch === 'auto' && !hasPad);
  $('touch').hidden = !visible;
}

function currentState() {
  const gp = activeGamepad();
  const padState = readGamepad(gp, settings.deadzone, padMapFor(gp));
  const touchState = $('touch').hidden ? emptyState() : touch.state;
  const merged = mergeStates(padState, touchState);
  merged.buttons |= virtual.buttons;
  return merged;
}

async function enterFullscreen() {
  const el = document.documentElement;
  try {
    if (el.requestFullscreen) await el.requestFullscreen({ navigationUI: 'hide' });
    else if (el.webkitRequestFullscreen) el.webkitRequestFullscreen();
  } catch (e) { /* iPhone : pas d'API plein écran, utiliser l'écran d'accueil */ }
  try { await screen.orientation.lock('landscape'); } catch (e) { /* non supporté (iOS) : indication « tourne ton téléphone » */ }
}

async function acquireWakeLock() {
  try {
    if ('wakeLock' in navigator) {
      wakeLock = await navigator.wakeLock.request('screen');
      wakeLock.addEventListener('release', () => { wakeLock = null; });
    }
  } catch (e) { /* refusé (batterie faible…) : la vidéo en lecture garde souvent l'écran allumé */ }
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible' && session) {
    if (!wakeLock) acquireWakeLock();
    session.requestKeyframe();
  }
});

function setMessage(text) {
  const el = $('player-message');
  el.textContent = text || '';
  el.hidden = !text;
}

function fmt(v, digits = 0) { return v === null || v === undefined || Number.isNaN(v) ? '—' : v.toFixed(digits); }

function renderStats(s) {
  const pad = activeGamepad();
  $('st-ping').textContent = `ping ${fmt(s.pingMs ?? s.iceRttMs)} ms`;
  $('st-fps').textContent = `${fmt(s.fps)} ips`;
  $('st-rate').textContent = `${fmt(s.mbps, 1)} Mb/s`;
  $('st-pad').textContent = pad ? `🎮 ${gamepadLabel(pad)}` : ($('touch').hidden ? '🎮 aucune' : '👆 tactile');
  const lat = latency && latency.summary();
  if (lat) {
    $('st-latency').textContent = `latence mire ${fmt(lat.p50)} ms (p95 ${fmt(lat.p95)})`;
  } else {
    // Estimation hors console : réseau aller + passerelle + tampon de gigue + décodage.
    const parts = [(s.pingMs ?? s.iceRttMs ?? 0) / 2, s.bridgeMs ?? 0, s.jitterMs ?? 0, s.decodeMs ?? 0];
    $('st-latency').textContent = `≈${fmt(parts.reduce((a, b) => a + b, 0))} ms hors PS5`;
  }
  $('overlay-stats').classList.toggle('hidden-stats', !settings.overlay);
}

function bindHoldButton(id, bit) {
  const el = $(id);
  const down = (e) => { e.preventDefault(); virtual.buttons |= bit; };
  const up = () => { virtual.buttons &= ~bit; };
  el.addEventListener('pointerdown', down);
  el.addEventListener('pointerup', up);
  el.addEventListener('pointercancel', up);
  el.addEventListener('pointerleave', up);
}
bindHoldButton('ov-ps', BTN.ps);
bindHoldButton('ov-share', BTN.share);
bindHoldButton('ov-options', BTN.options);
$('ov-stats').addEventListener('click', () => { settings.overlay = !settings.overlay; saveSettings(); $('set-overlay').checked = settings.overlay; });
$('ov-quit').addEventListener('click', () => stopPlaying());

$('btn-play').addEventListener('click', () => startPlaying());

async function startPlaying() {
  $('home-error').textContent = '';
  show('view-player');
  updateTouchVisibility();
  const video = $('video');
  // Déverrouille la lecture audio (iOS) pendant le geste utilisateur.
  video.muted = false;
  video.srcObject = new MediaStream();
  video.play().catch(() => {});
  await enterFullscreen();
  await acquireWakeLock();
  setMessage(source === 'ps5' ? 'Connexion à la PS5… (réveil automatique si besoin, jusqu\'à 45 s)' : 'Connexion à la mire de test…');

  session = new StreamSession(video, { resolution: settings.resolution, fps: settings.fps, bitrate: settings.bitrate });
  session.addEventListener('stats', (e) => renderStats(e.detail));
  session.addEventListener('rumble', (e) => rumble.set(e.detail.left, e.detail.right));
  session.addEventListener('state', (e) => {
    if (e.detail === 'failed') setMessage('Connexion WebRTC perdue. Vérifie le réseau (Tailscale ?) puis relance.');
  });
  session.addEventListener('ps5event', (e) => {
    const ev = e.detail;
    if (ev.type === 'quit') {
      const reason = QUIT_REASONS[ev.reason] || `Session terminée : ${ev.reason} ${ev.detail || ''}`;
      setMessage(reason);
      setTimeout(() => stopPlaying(reason), 4000);
    } else if (ev.type === 'login_pin_request') {
      const pin = window.prompt(ev.incorrect ? 'Code incorrect. Code de connexion du profil PS5 :' : 'Code de connexion du profil PS5 :');
      if (pin) session.send({ t: 'login_pin', pin });
    }
  });
  video.addEventListener('playing', () => setMessage(''), { once: true });
  video.addEventListener('resize', () => setMessage(''), { once: true });

  if (source === 'mock') {
    latency = new BarcodeLatency(video, $('barcode-canvas'));
    latency.start();
  }
  try {
    await session.start(currentState);
  } catch (err) {
    setMessage(`Impossible de démarrer : ${err.message}`);
    setTimeout(() => stopPlaying(err.message), 3500);
  }
}

async function stopPlaying(reason) {
  if (latency) { latency.stop(); }
  rumble.stop();
  touch.reset();
  virtual.buttons = 0;
  if (session) { await session.close(); session = null; }
  if (wakeLock) { try { await wakeLock.release(); } catch (e) { /* ignoré */ } wakeLock = null; }
  try { if (document.fullscreenElement) await document.exitFullscreen(); } catch (e) { /* ignoré */ }
  try { screen.orientation.unlock(); } catch (e) { /* ignoré */ }
  setMessage('');
  await enterHome();
  if (reason) $('home-error').textContent = reason;
}

// ---------------------------------------------------------------- démarrage
function installHint() {
  const ios = /iphone|ipad|ipod/i.test(navigator.userAgent);
  const standalone = window.matchMedia('(display-mode: fullscreen), (display-mode: standalone)').matches || navigator.standalone;
  if (ios && !standalone) $('install-hint').textContent = 'iPhone : Partager → « Sur l\'écran d\'accueil » pour jouer en vrai plein écran.';
}

async function boot() {
  bindSettings();
  installHint();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js').catch(() => {});
  try {
    const me = await api('/api/me');
    if (!me.authenticated) { show('view-login'); return; }
    source = me.source;
    await enterHome();
  } catch (e) {
    show('view-login');
  }
}

// Accès pour les tests automatisés et le débogage (aucune donnée sensible).
window.__rp = {
  get session() { return session; },
  get latency() { return latency && latency.summary(); },
  currentState,
};

boot();
