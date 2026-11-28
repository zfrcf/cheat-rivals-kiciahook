// Lecture de la manette (Gamepad API) et encodage de l'état envoyé à la passerelle.
//
// Format du paquet (24 octets, petit-boutiste) — identique côté passerelle (webrtc.py) et ps5rp.c :
//   u8 version=1 | u8 drapeaux (bit0 = demande d'accusé) | u16 séquence |
//   u32 boutons | u8 L2 | u8 R2 | i16 LX | i16 LY | i16 RX | i16 RY |
//   u8 doigt_posé | u8 réservé | u16 X | u16 Y   (pavé tactile, 1920x1079)

export const BTN = {
  cross: 1 << 0, circle: 1 << 1, square: 1 << 2, triangle: 1 << 3,
  left: 1 << 4, right: 1 << 5, up: 1 << 6, down: 1 << 7,
  l1: 1 << 8, r1: 1 << 9, l3: 1 << 10, r3: 1 << 11,
  options: 1 << 12, share: 1 << 13, touchpad: 1 << 14, ps: 1 << 15,
};

// Mapping « standard » W3C -> boutons PlayStation (identique pour DualSense et Xbox).
const STANDARD_MAP = [
  BTN.cross,    // 0  A / ✕
  BTN.circle,   // 1  B / ○
  BTN.square,   // 2  X / □
  BTN.triangle, // 3  Y / △
  BTN.l1,       // 4  LB / L1
  BTN.r1,       // 5  RB / R1
  0,            // 6  LT / L2 (analogique, traité à part)
  0,            // 7  RT / R2 (analogique, traité à part)
  BTN.share,    // 8  View / Créer
  BTN.options,  // 9  Menu / Options
  BTN.l3,       // 10
  BTN.r3,       // 11
  BTN.up,       // 12
  BTN.down,     // 13
  BTN.left,     // 14
  BTN.right,    // 15
  BTN.ps,       // 16 Xbox / PS
  BTN.touchpad, // 17 clic du pavé tactile DualSense (Chrome)
];

export const PACKET_SIZE = 24;
export const TOUCHPAD_W = 1920;
export const TOUCHPAD_H = 1079;

export function emptyState() {
  return { buttons: 0, l2: 0, r2: 0, lx: 0, ly: 0, rx: 0, ry: 0, touch: false, tx: 0, ty: 0 };
}

// Zone morte radiale + remise à l'échelle (pas de « saut » en sortie de zone morte).
export function applyDeadzone(x, y, dz) {
  const mag = Math.hypot(x, y);
  if (mag <= dz || mag === 0) return [0, 0];
  const scaled = Math.min(1, (mag - dz) / (1 - dz));
  return [(x / mag) * scaled, (y / mag) * scaled];
}

const toI16 = (v) => Math.max(-32768, Math.min(32767, Math.round(v * 32767)));
const toU8 = (v) => Math.max(0, Math.min(255, Math.round(v * 255)));

export function gamepadLabel(gp) {
  const id = gp.id.toLowerCase();
  if (id.includes('dualsense') || id.includes('054c') && id.includes('0ce6')) return 'DualSense';
  if (id.includes('dualshock') || id.includes('054c')) return 'DualShock';
  if (id.includes('xbox') || id.includes('045e')) return 'Xbox';
  return gp.id.replace(/\(.*?\)/g, '').trim().slice(0, 24) || 'Manette';
}

// Retourne la manette active (celle qui a bougé en dernier) ou null.
export function activeGamepad() {
  const pads = (navigator.getGamepads ? navigator.getGamepads() : []) || [];
  let best = null;
  for (const gp of pads) {
    if (!gp || !gp.connected) continue;
    if (!best || gp.timestamp > best.timestamp) best = gp;
  }
  return best;
}

export function readGamepad(gp, deadzone) {
  const s = emptyState();
  if (!gp) return s;
  const pressed = (i) => {
    const b = gp.buttons[i];
    return !!b && (b.pressed || b.value > 0.5);
  };
  for (let i = 0; i < STANDARD_MAP.length && i < gp.buttons.length; i++) {
    if (STANDARD_MAP[i] && pressed(i)) s.buttons |= STANDARD_MAP[i];
  }
  s.l2 = toU8(gp.buttons[6] ? gp.buttons[6].value : 0);
  s.r2 = toU8(gp.buttons[7] ? gp.buttons[7].value : 0);
  const ax = (i) => (gp.axes.length > i ? gp.axes[i] : 0);
  const [lx, ly] = applyDeadzone(ax(0), ax(1), deadzone);
  const [rx, ry] = applyDeadzone(ax(2), ax(3), deadzone);
  s.lx = toI16(lx); s.ly = toI16(ly); s.rx = toI16(rx); s.ry = toI16(ry);
  return s;
}

// Fusion manette + tactile : boutons combinés, gâchettes au maximum, stick non nul prioritaire.
export function mergeStates(a, b) {
  const pick = (x, y) => (x !== 0 ? x : y);
  return {
    buttons: a.buttons | b.buttons,
    l2: Math.max(a.l2, b.l2), r2: Math.max(a.r2, b.r2),
    lx: pick(a.lx, b.lx), ly: pick(a.ly, b.ly), rx: pick(a.rx, b.rx), ry: pick(a.ry, b.ry),
    touch: a.touch || b.touch, tx: a.touch ? a.tx : b.tx, ty: a.touch ? a.ty : b.ty,
  };
}

export function encodeState(state, seq, flags = 0) {
  const buf = new ArrayBuffer(PACKET_SIZE);
  const v = new DataView(buf);
  v.setUint8(0, 1);
  v.setUint8(1, flags);
  v.setUint16(2, seq & 0xffff, true);
  v.setUint32(4, state.buttons >>> 0, true);
  v.setUint8(8, state.l2);
  v.setUint8(9, state.r2);
  v.setInt16(10, state.lx, true);
  v.setInt16(12, state.ly, true);
  v.setInt16(14, state.rx, true);
  v.setInt16(16, state.ry, true);
  v.setUint8(18, state.touch ? 1 : 0);
  v.setUint8(19, 0);
  v.setUint16(20, state.tx, true);
  v.setUint16(22, state.ty, true);
  return buf;
}

// Vibration : la PS5 envoie l'intensité des deux moteurs à chaque changement.
export class Rumble {
  constructor(getPhoneFallback) {
    this.getPhoneFallback = getPhoneFallback;
    this.left = 0; this.right = 0;
    this.timer = null;
  }

  set(left, right) {
    this.left = left; this.right = right;
    clearInterval(this.timer);
    this.timer = null;
    this.play();
    if (left || right) this.timer = setInterval(() => this.play(), 900); // entretien de l'effet
  }

  play() {
    const gp = activeGamepad();
    const act = gp && gp.vibrationActuator;
    const on = this.left || this.right;
    if (act && typeof act.playEffect === 'function') {
      try {
        if (on) {
          act.playEffect('dual-rumble', {
            startDelay: 0, duration: 1000,
            strongMagnitude: this.left / 255, weakMagnitude: this.right / 255,
          }).catch(() => {});
        } else if (typeof act.reset === 'function') {
          act.reset().catch(() => {});
        }
      } catch (e) { /* non supporté : on ignore sans bloquer */ }
      return;
    }
    if (this.getPhoneFallback() && navigator.vibrate) {
      try { navigator.vibrate(on ? 1000 : 0); } catch (e) { /* ignoré */ }
    }
  }

  stop() { this.set(0, 0); }
}
