// Mesure de latence réelle avec la mire de test : le haut de chaque image contient l'heure
// (ms) à laquelle la passerelle l'a créée, codée sur 42 bits. On la relit au moment où
// l'image est présentée à l'écran (requestVideoFrameCallback).
// Valable uniquement si la passerelle et le navigateur partagent la même horloge
// (même machine, ou horloges synchronisées NTP à ±1 ms près).

const BITS = 42;
const CELL = 24;
const X0 = 32;
const STRIP_H = 32;

export class BarcodeLatency {
  constructor(video, canvas) {
    this.video = video;
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d', { willReadFrequently: true });
    this.samples = [];
    this.running = false;
    this.handle = null;
  }

  start() {
    if (!('requestVideoFrameCallback' in HTMLVideoElement.prototype)) return false;
    this.running = true;
    const onFrame = (now, meta) => {
      if (!this.running) return;
      this._measure(meta);
      this.handle = this.video.requestVideoFrameCallback(onFrame);
    };
    this.handle = this.video.requestVideoFrameCallback(onFrame);
    return true;
  }

  stop() {
    this.running = false;
    if (this.handle !== null && this.video.cancelVideoFrameCallback) this.video.cancelVideoFrameCallback(this.handle);
  }

  _measure(meta) {
    const vw = this.video.videoWidth;
    if (!vw) return;
    if (this.canvas.width !== Math.round(vw / 2)) this.canvas.width = Math.round(vw / 2);
    const scale = this.canvas.width / vw;
    // Ne lit que la bande du haut (32 px), réduite : coût négligeable.
    this.ctx.drawImage(this.video, 0, 0, vw, STRIP_H, 0, 0, this.canvas.width, this.canvas.height);
    const y = Math.floor(this.canvas.height / 2);
    const row = this.ctx.getImageData(0, y, this.canvas.width, 1).data;
    const lum = (x) => {
      const i = Math.min(this.canvas.width - 1, Math.max(0, Math.round(x * scale))) * 4;
      return 0.299 * row[i] + 0.587 * row[i + 1] + 0.114 * row[i + 2];
    };
    // Repères blanc / noir / blanc.
    if (!(lum(4) > 128 && lum(12) < 128 && lum(20) > 128)) return;
    let value = 0;
    for (let i = 0; i < BITS; i++) {
      value = value * 2 + (lum(X0 + i * CELL + CELL / 2) > 128 ? 1 : 0);
    }
    const shownAt = performance.timeOrigin + (meta.expectedDisplayTime ?? performance.now());
    const latency = shownAt - value;
    if (latency > -50 && latency < 5000) {
      this.samples.push(latency);
      if (this.samples.length > 600) this.samples.shift();
    }
  }

  summary() {
    if (!this.samples.length) return null;
    const s = [...this.samples].sort((a, b) => a - b);
    const q = (p) => s[Math.min(s.length - 1, Math.floor(p * s.length))];
    return { n: s.length, p50: q(0.5), p95: q(0.95), min: s[0], max: s[s.length - 1] };
  }
}
