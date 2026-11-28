// Contrôles tactiles de secours (multi-touch via Pointer Events).
import { BTN, TOUCHPAD_H, TOUCHPAD_W, emptyState } from './controller.js';

export class TouchControls {
  constructor(root) {
    this.root = root;
    this.state = emptyState();
    this.pressed = new Map();      // pointerId -> nom du bouton
    this.sticks = { left: null, right: null }; // { id, cx, cy, r }
    this.touchpadPointer = null;
    this._bind();
  }

  _setButton(name, down) {
    if (name === 'l2') { this.state.l2 = down ? 255 : 0; return; }
    if (name === 'r2') { this.state.r2 = down ? 255 : 0; return; }
    const bit = BTN[name];
    if (!bit) return;
    if (down) this.state.buttons |= bit; else this.state.buttons &= ~bit;
  }

  _bind() {
    for (const el of this.root.querySelectorAll('[data-btn]')) {
      const name = el.dataset.btn;
      el.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        el.setPointerCapture(e.pointerId);
        this.pressed.set(e.pointerId, name);
        el.classList.add('pressed');
        this._setButton(name, true);
      });
      const up = (e) => {
        if (this.pressed.get(e.pointerId) !== name) return;
        this.pressed.delete(e.pointerId);
        el.classList.remove('pressed');
        this._setButton(name, false);
      };
      el.addEventListener('pointerup', up);
      el.addEventListener('pointercancel', up);
      el.addEventListener('contextmenu', (e) => e.preventDefault());
    }

    for (const el of this.root.querySelectorAll('[data-stick]')) {
      const side = el.dataset.stick;
      const knob = el.querySelector('.t-knob');
      const move = (e) => {
        const s = this.sticks[side];
        if (!s || s.id !== e.pointerId) return;
        let dx = (e.clientX - s.cx) / s.r;
        let dy = (e.clientY - s.cy) / s.r;
        const mag = Math.hypot(dx, dy);
        if (mag > 1) { dx /= mag; dy /= mag; }
        knob.style.transform = `translate(${dx * s.r * 0.6}px, ${dy * s.r * 0.6}px)`;
        const x = Math.round(dx * 32767), y = Math.round(dy * 32767);
        if (side === 'left') { this.state.lx = x; this.state.ly = y; }
        else { this.state.rx = x; this.state.ry = y; }
      };
      el.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        el.setPointerCapture(e.pointerId);
        const r = el.getBoundingClientRect();
        this.sticks[side] = { id: e.pointerId, cx: r.left + r.width / 2, cy: r.top + r.height / 2, r: r.width / 2 };
        move(e);
      });
      el.addEventListener('pointermove', move);
      const release = (e) => {
        const s = this.sticks[side];
        if (!s || s.id !== e.pointerId) return;
        this.sticks[side] = null;
        knob.style.transform = '';
        if (side === 'left') { this.state.lx = 0; this.state.ly = 0; }
        else { this.state.rx = 0; this.state.ry = 0; }
      };
      el.addEventListener('pointerup', release);
      el.addEventListener('pointercancel', release);
    }

    const pad = this.root.querySelector('[data-touchpad]');
    if (pad) {
      const pos = (e) => {
        const r = pad.getBoundingClientRect();
        this.state.tx = Math.round(Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)) * TOUCHPAD_W);
        this.state.ty = Math.round(Math.max(0, Math.min(1, (e.clientY - r.top) / r.height)) * TOUCHPAD_H);
      };
      pad.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        pad.setPointerCapture(e.pointerId);
        this.touchpadPointer = e.pointerId;
        this.state.touch = true;
        pos(e);
      });
      pad.addEventListener('pointermove', (e) => { if (e.pointerId === this.touchpadPointer) pos(e); });
      const end = (e) => {
        if (e.pointerId !== this.touchpadPointer) return;
        this.touchpadPointer = null;
        this.state.touch = false;
      };
      pad.addEventListener('pointerup', end);
      pad.addEventListener('pointercancel', end);
    }
  }

  reset() {
    this.state = emptyState();
    this.pressed.clear();
    for (const el of this.root.querySelectorAll('.pressed')) el.classList.remove('pressed');
  }
}
