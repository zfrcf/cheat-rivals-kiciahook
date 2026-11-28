// Session WebRTC avec la passerelle : réception audio/vidéo, envoi des entrées, statistiques.
import { encodeState } from './controller.js';

const ACK_EVERY = 30;          // un paquet sur 30 demande un accusé (mesure de latence d'entrée)
const INPUT_HZ = 120;

export class StreamSession extends EventTarget {
  constructor(video, settings) {
    super();
    this.video = video;
    this.settings = settings;
    this.pc = null;
    this.input = null;
    this.control = null;
    this.seq = 0;
    this.ackSent = new Map();
    this.inputRtt = [];
    this.pingSent = new Map();
    this.pingRtt = null;
    this.bridgeStats = null;
    this.prevStats = null;
    this.stats = {};
    this.timers = [];
    this.getState = null;
    this.closed = false;
  }

  async start(getState) {
    this.getState = getState;
    // Serveurs ICE : vides avec Tailscale (connexion directe), TURN si la passerelle en fournit un.
    let iceServers = [];
    try { iceServers = (await (await fetch('/api/ice', { credentials: 'same-origin' })).json()).iceServers || []; } catch (e) { /* aucun */ }
    const pc = new RTCPeerConnection({ iceServers, bundlePolicy: 'max-bundle' });
    this.pc = pc;
    const stream = new MediaStream();
    this.video.srcObject = stream;

    const videoTr = pc.addTransceiver('video', { direction: 'recvonly' });
    preferH264(videoTr);
    pc.addTransceiver('audio', { direction: 'recvonly' });
    pc.ontrack = (ev) => {
      // Latence minimale : pas de tampon de gigue supplémentaire côté navigateur.
      try { if ('jitterBufferTarget' in ev.receiver) ev.receiver.jitterBufferTarget = 0; } catch (e) { /* ignoré */ }
      try { if ('playoutDelayHint' in ev.receiver) ev.receiver.playoutDelayHint = 0; } catch (e) { /* ignoré */ }
      stream.addTrack(ev.track);
      this.video.play().catch(() => {});
    };
    pc.onconnectionstatechange = () => {
      this.dispatchEvent(new CustomEvent('state', { detail: pc.connectionState }));
    };

    // Entrées : non fiable + non ordonné = jamais de blocage de file (head-of-line).
    this.input = pc.createDataChannel('input', { ordered: false, maxRetransmits: 0 });
    this.input.binaryType = 'arraybuffer';
    this.input.onmessage = (ev) => this._onAck(ev.data);
    this.control = pc.createDataChannel('control');
    this.control.onmessage = (ev) => this._onControl(ev.data);
    this.control.onopen = () => this.dispatchEvent(new Event('control-open'));

    const offer = await pc.createOffer();
    await pc.setLocalDescription(offer);
    await waitIceGathering(pc, 1500);

    const res = await fetch('/api/offer', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'same-origin',
      body: JSON.stringify({ sdp: pc.localDescription.sdp, type: pc.localDescription.type, settings: this.settings }),
    });
    const body = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(body.error || `Erreur ${res.status}`);
    await pc.setRemoteDescription(body);

    this.timers.push(setInterval(() => this._sendInput(), 1000 / INPUT_HZ));
    this.timers.push(setInterval(() => this._ping(), 1000));
    this.timers.push(setInterval(() => this._collectStats(), 1000));
  }

  _sendInput() {
    if (!this.input || this.input.readyState !== 'open' || !this.getState) return;
    // Limite le tampon si le lien sature : un état récent vaut mieux que dix anciens.
    if (this.input.bufferedAmount > 2400) return;
    this.seq = (this.seq + 1) & 0xffff;
    const wantAck = this.seq % ACK_EVERY === 0;
    if (wantAck) this.ackSent.set(this.seq, performance.now());
    this.input.send(encodeState(this.getState(), this.seq, wantAck ? 1 : 0));
  }

  _onAck(data) {
    if (!(data instanceof ArrayBuffer) || data.byteLength !== 3) return;
    const v = new DataView(data);
    if (v.getUint8(0) !== 0xac) return;
    const seq = v.getUint16(1, true);
    const t0 = this.ackSent.get(seq);
    if (t0 === undefined) return;
    this.ackSent.delete(seq);
    this.inputRtt.push(performance.now() - t0);
    if (this.inputRtt.length > 60) this.inputRtt.shift();
  }

  _ping() {
    if (!this.control || this.control.readyState !== 'open') return;
    const id = Math.floor(Math.random() * 1e9);
    this.pingSent.set(id, performance.now());
    this.control.send(JSON.stringify({ t: 'ping', id }));
  }

  _onControl(raw) {
    let msg;
    try { msg = JSON.parse(raw); } catch (e) { return; }
    if (msg.t === 'pong') {
      const t0 = this.pingSent.get(msg.id);
      if (t0 !== undefined) { this.pingRtt = performance.now() - t0; this.pingSent.delete(msg.id); }
    } else if (msg.t === 'stats') {
      this.bridgeStats = msg;
    } else if (msg.t === 'rumble') {
      this.dispatchEvent(new CustomEvent('rumble', { detail: msg }));
    } else if (msg.t === 'event') {
      this.dispatchEvent(new CustomEvent('ps5event', { detail: msg }));
    }
  }

  send(obj) {
    if (this.control && this.control.readyState === 'open') this.control.send(JSON.stringify(obj));
  }

  async _collectStats() {
    if (!this.pc) return;
    const report = await this.pc.getStats();
    let video = null, pair = null;
    report.forEach((s) => {
      if (s.type === 'inbound-rtp' && s.kind === 'video') video = s;
      if (s.type === 'candidate-pair' && s.nominated && s.state === 'succeeded') pair = s;
    });
    const now = performance.now();
    const out = { pingMs: this.pingRtt };
    if (pair && pair.currentRoundTripTime !== undefined) out.iceRttMs = pair.currentRoundTripTime * 1000;
    if (video) {
      const prev = this.prevStats;
      out.fps = video.framesPerSecond ?? null;
      out.width = video.frameWidth; out.height = video.frameHeight;
      out.packetsLost = video.packetsLost;
      out.freezes = video.freezeCount;
      out.decoder = video.decoderImplementation;
      if (prev) {
        const dt = (now - prev.t) / 1000;
        out.mbps = ((video.bytesReceived - prev.bytes) * 8) / dt / 1e6;
        const dFrames = video.framesDecoded - prev.framesDecoded;
        const dEmit = (video.jitterBufferEmittedCount ?? 0) - prev.jbEmitted;
        if (dEmit > 0) out.jitterMs = (((video.jitterBufferDelay ?? 0) - prev.jbDelay) / dEmit) * 1000;
        if (dFrames > 0) out.decodeMs = (((video.totalDecodeTime ?? 0) - prev.decodeTime) / dFrames) * 1000;
        if (dFrames > 0 && video.totalProcessingDelay !== undefined) {
          out.processingMs = ((video.totalProcessingDelay - prev.processing) / dFrames) * 1000;
        }
        if (out.fps == null && dt > 0) out.fps = dFrames / dt;
      }
      this.prevStats = {
        t: now, bytes: video.bytesReceived, framesDecoded: video.framesDecoded,
        jbEmitted: video.jitterBufferEmittedCount ?? 0, jbDelay: video.jitterBufferDelay ?? 0,
        decodeTime: video.totalDecodeTime ?? 0, processing: video.totalProcessingDelay ?? 0,
      };
    }
    if (this.inputRtt.length) {
      const sorted = [...this.inputRtt].sort((a, b) => a - b);
      out.inputRttMs = sorted[Math.floor(sorted.length / 2)];
    }
    if (this.bridgeStats) {
      out.bridgeMs = this.bridgeStats.bridge_ms;
      out.bridgeFps = this.bridgeStats.fps_in;
      out.profile = this.bridgeStats.profile;
      out.framesLostPs5 = this.bridgeStats.frames_lost;
    }
    this.stats = out;
    this.dispatchEvent(new CustomEvent('stats', { detail: out }));
  }

  requestKeyframe() { this.send({ t: 'idr' }); }

  async close() {
    if (this.closed) return;
    this.closed = true;
    for (const t of this.timers) clearInterval(t);
    this.timers = [];
    try { await fetch('/api/hangup', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' }); } catch (e) { /* ignoré */ }
    if (this.pc) this.pc.close();
    this.pc = null;
    if (this.video.srcObject) {
      for (const t of this.video.srcObject.getTracks()) t.stop();
      this.video.srcObject = null;
    }
  }
}

// La PS5 n'envoie que du H.264 : on ne propose que lui (profil High d'abord).
function preferH264(transceiver) {
  try {
    if (!transceiver.setCodecPreferences || !RTCRtpReceiver.getCapabilities) return;
    const caps = RTCRtpReceiver.getCapabilities('video').codecs;
    const rank = (c) => ({ '64': 0, '4d': 1, '42': 2 }[(/profile-level-id=(..)/.exec(c.sdpFmtpLine || '') || [])[1]] ?? 3);
    const h264 = caps.filter((c) => c.mimeType === 'video/H264' && /packetization-mode=1/.test(c.sdpFmtpLine || ''))
      .sort((a, b) => rank(a) - rank(b));
    const rtx = caps.filter((c) => c.mimeType === 'video/rtx');
    if (h264.length) transceiver.setCodecPreferences([...h264, ...rtx]);
  } catch (e) { /* navigateur ancien : la passerelle filtre de toute façon */ }
}

function waitIceGathering(pc, timeoutMs) {
  if (pc.iceGatheringState === 'complete') return Promise.resolve();
  return new Promise((resolve) => {
    const done = () => { pc.removeEventListener('icegatheringstatechange', check); resolve(); };
    const check = () => { if (pc.iceGatheringState === 'complete') done(); };
    pc.addEventListener('icegatheringstatechange', check);
    setTimeout(done, timeoutMs);
  });
}
