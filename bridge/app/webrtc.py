"""Relais WebRTC : vidéo H.264 et audio Opus sans ré-encodage, entrées manette en DataChannel."""
from __future__ import annotations

import asyncio
import json
import logging
import struct
import time
import uuid
from collections import deque
from fractions import Fraction
from typing import Any, Callable

import av
from aiortc import RTCConfiguration, RTCIceServer, RTCPeerConnection, RTCRtpSender, RTCSessionDescription
from aiortc.codecs import CODECS
from aiortc.mediastreams import MediaStreamError, MediaStreamTrack
from aiortc.rtcrtpparameters import RTCRtcpFeedback, RTCRtpCodecParameters

from .h264 import AccessUnitFixer
from .sources import CONTROLLER_STATE_SIZE, Source, StreamSettings, monotonic_us

log = logging.getLogger("passerelle.webrtc")

VIDEO_TIME_BASE = Fraction(1, 90000)
AUDIO_TIME_BASE = Fraction(1, 48000)
INPUT_PACKET_SIZE = 4 + CONTROLLER_STATE_SIZE  # u8 version | u8 drapeaux | u16 seq | état (20 o)
INPUT_VERSION = 1
FLAG_ACK = 0x01
MAX_VIDEO_QUEUE = 3     # au-delà, le lien est saturé : on vide et on redemande une IDR
IDR_MIN_INTERVAL = 0.5  # s, limite les demandes d'IDR à la PS5


def _register_h264_high_profiles() -> None:
    """aiortc n'annonce que le profil Baseline. La PS5 envoie du High : on l'annonce aussi
    pour que le SDP décrive honnêtement le flux relayé tel quel."""
    existing = {c.parameters.get("profile-level-id") for c in CODECS["video"] if c.mimeType == "video/H264"}
    used_pt = {c.payloadType for c in CODECS["video"]}
    pt = max(used_pt) + 1
    for profile in ("640c1f", "64001f", "640032", "4d001f"):
        if profile in existing:
            continue
        CODECS["video"].append(RTCRtpCodecParameters(
            mimeType="video/H264", clockRate=90000, payloadType=pt,
            rtcpFeedback=[RTCRtcpFeedback(type="nack"), RTCRtcpFeedback(type="nack", parameter="pli"),
                          RTCRtcpFeedback(type="goog-remb")],
            parameters={"level-asymmetry-allowed": "1", "packetization-mode": "1", "profile-level-id": profile},
        ))
        CODECS["video"].append(RTCRtpCodecParameters(
            mimeType="video/rtx", clockRate=90000, payloadType=pt + 1, parameters={"apt": pt}))
        pt += 2


_register_h264_high_profiles()


def h264_preferences():
    """Codecs vidéo acceptés : H.264 uniquement, profil High d'abord (celui de la PS5)."""
    caps = RTCRtpSender.getCapabilities("video").codecs

    def rank(c) -> int:
        profile = (c.parameters or {}).get("profile-level-id", "42e01f")[:2]
        return {"64": 0, "4d": 1, "42": 2}.get(profile, 3)

    h264 = sorted((c for c in caps if c.mimeType == "video/H264"), key=rank)
    rtx = [c for c in caps if c.mimeType == "video/rtx"]
    return h264 + rtx[:1]


class PacketTrack(MediaStreamTrack):
    """Piste qui fournit à aiortc des paquets déjà encodés (aiortc les « empaquette » seulement)."""

    def __init__(self, kind: str, on_first_recv: Callable[[], None] | None = None) -> None:
        super().__init__()
        self.kind = kind
        self._queue: asyncio.Queue[tuple[av.Packet, int]] = asyncio.Queue()
        self.latency_samples: deque[float] = deque(maxlen=240)
        # aiortc ne consomme la piste qu'une fois DTLS établi : avant, rien n'est mis en file.
        self.consuming = False
        self._on_first_recv = on_first_recv

    def push(self, packet: av.Packet, source_ts_us: int) -> None:
        self._queue.put_nowait((packet, source_ts_us))

    def queued(self) -> int:
        return self._queue.qsize()

    def clear(self) -> None:
        while not self._queue.empty():
            self._queue.get_nowait()

    async def recv(self) -> av.Packet:  # type: ignore[override]
        if self.readyState != "live":
            raise MediaStreamError
        if not self.consuming:
            self.consuming = True
            if self._on_first_recv:
                self._on_first_recv()
        packet, ts = await self._queue.get()
        # Latence interne de la passerelle : réception de la trame PS5 -> remise au paquetiseur RTP.
        self.latency_samples.append((monotonic_us() - ts) / 1000.0)
        return packet


class StreamHub:
    """Fait le lien entre la source (PS5 ou mire) et le pair WebRTC actif (un seul à la fois)."""

    def __init__(self, source: Source, before_start: Callable[[], Any] | None = None,
                 ice_servers: list[dict] | None = None, av_sync: bool = False) -> None:
        self.source = source
        self.av_sync = av_sync
        self.ice_servers = [RTCIceServer(urls=s["urls"], username=s.get("username"), credential=s.get("credential"))
                            for s in (ice_servers or [])]
        self.before_start = before_start
        self.fixer = AccessUnitFixer()
        self.pc: RTCPeerConnection | None = None
        self.video: PacketTrack | None = None
        self.audio: PacketTrack | None = None
        self.control = None
        self.input = None
        self.settings: StreamSettings | None = None
        self._stop_timer: asyncio.TimerHandle | None = None
        self._last_idr_request = 0.0
        self._audio_pts = 0
        self._audio_frame_size = 480
        self._last_seq: int | None = None
        self._last_state: bytes | None = None
        self._stats_task: asyncio.Task | None = None
        self._lock = asyncio.Lock()
        # Compteurs
        self.frames_in = 0
        self.bytes_in = 0
        self.frames_lost = 0
        self.inputs_in = 0
        self.last_event: dict | None = None
        source.on_video = self._on_video
        source.on_audio = self._on_audio
        source.on_audio_header = self._on_audio_header
        source.on_event = self._on_event

    # -- source -> pair ---------------------------------------------------------
    def _on_video(self, sample: bytes, ts_us: int, frames_lost: int) -> None:
        if frames_lost > 0:
            self.frames_lost += frames_lost
        data, is_idr = self.fixer.process(sample)
        if data is None:
            if self.video is not None and self.video.consuming and not self.fixer.seen_idr:
                self.request_idr()
            return
        self.frames_in += 1
        self.bytes_in += len(data)
        if self.video is None or not self.video.consuming:
            return
        if self.video.queued() >= MAX_VIDEO_QUEUE and not is_idr:
            log.warning("File vidéo saturée : purge et demande d'image clé")
            self.video.clear()
            self.fixer.reset_for_new_peer()
            self.request_idr()
            return
        packet = av.Packet(data)
        packet.pts = ts_us * 9 // 100   # µs -> horloge RTP 90 kHz
        packet.time_base = VIDEO_TIME_BASE
        self.video.push(packet, ts_us)

    def _on_audio_header(self, info: dict) -> None:
        self._audio_frame_size = int(info.get("frame_size") or 480)
        if int(info.get("rate", 48000)) != 48000:
            log.error("Fréquence audio inattendue (%s Hz) : l'Opus WebRTC suppose 48 kHz", info.get("rate"))

    def _on_audio(self, frame: bytes, ts_us: int) -> None:
        if self.audio is None or not self.audio.consuming:
            return
        packet = av.Packet(frame)
        packet.pts = self._audio_pts
        packet.time_base = AUDIO_TIME_BASE
        self._audio_pts += self._audio_frame_size
        if self.audio.queued() > 20:
            self.audio.clear()  # l'audio ne doit jamais accumuler de retard
        self.audio.push(packet, ts_us)

    def _on_event(self, event: dict) -> None:
        self.last_event = event
        kind = event.get("type")
        if kind == "rumble":
            self._send_control({"t": "rumble", "left": event.get("left", 0), "right": event.get("right", 0)})
        elif kind in ("quit", "ended", "login_pin_request", "connected", "nickname", "starting"):
            self._send_control({"t": "event", **event})

    def _on_video_consumer_ready(self) -> None:
        # Le navigateur est prêt : on repart d'une image clé fraîche.
        self.fixer.reset_for_new_peer()
        self._last_idr_request = 0.0
        self.request_idr()

    def request_idr(self) -> None:
        now = time.monotonic()
        if now - self._last_idr_request < IDR_MIN_INTERVAL:
            return
        self._last_idr_request = now
        self.source.request_idr()

    # -- pair -> source -----------------------------------------------------------
    def _on_input(self, message: Any) -> None:
        if not isinstance(message, (bytes, bytearray)) or len(message) != INPUT_PACKET_SIZE:
            return
        version, flags, seq = struct.unpack_from("<BBH", message, 0)
        if version != INPUT_VERSION:
            return
        # Canal non ordonné : on ignore un paquet plus ancien que le dernier appliqué.
        if self._last_seq is not None:
            delta = (seq - self._last_seq) & 0xFFFF
            if delta == 0 or delta > 0x8000:
                return
        self._last_seq = seq
        state = bytes(message[4:])
        self.inputs_in += 1
        if state != self._last_state:
            self._last_state = state
            self.source.send_controller(state)
        if flags & FLAG_ACK and self.input is not None and self.input.readyState == "open":
            try:
                self.input.send(b"\xac" + struct.pack("<H", seq))
            except Exception:  # pragma: no cover
                pass

    def _on_control(self, message: Any) -> None:
        if not isinstance(message, str):
            return
        try:
            msg = json.loads(message)
        except json.JSONDecodeError:
            return
        kind = msg.get("t")
        if kind == "ping":
            self._send_control({"t": "pong", "id": msg.get("id")})
        elif kind == "idr":
            self.request_idr()
        elif kind == "standby":
            log.info("Mise en veille demandée depuis le navigateur")
            self.source.standby()
        elif kind == "login_pin" and hasattr(self.source, "send_login_pin"):
            self.source.send_login_pin(str(msg.get("pin", "")))

    def _send_control(self, payload: dict) -> None:
        if self.control is not None and self.control.readyState == "open":
            try:
                self.control.send(json.dumps(payload))
            except Exception:  # pragma: no cover
                pass

    async def _stats_loop(self) -> None:
        last_frames, last_bytes, last_t = self.frames_in, self.bytes_in, time.monotonic()
        while True:
            await asyncio.sleep(1.0)
            now = time.monotonic()
            dt = max(now - last_t, 1e-3)
            samples = list(self.video.latency_samples) if self.video else []
            self._send_control({
                "t": "stats",
                "fps_in": round((self.frames_in - last_frames) / dt, 1),
                "kbps_in": round((self.bytes_in - last_bytes) * 8 / 1000 / dt),
                "bridge_ms": round(sum(samples) / len(samples), 2) if samples else None,
                "bridge_ms_max": round(max(samples), 2) if samples else None,
                "frames_lost": self.frames_lost,
                "profile": self.fixer.sps_info.profile_name if self.fixer.sps_info else None,
                "inputs": self.inputs_in,
            })
            last_frames, last_bytes, last_t = self.frames_in, self.bytes_in, now

    # -- cycle de vie ---------------------------------------------------------------
    async def connect(self, offer_sdp: str, offer_type: str, settings: StreamSettings,
                      progress: Callable[[str], None] | None = None) -> RTCSessionDescription:
        async with self._lock:
            if self._stop_timer:
                self._stop_timer.cancel()
                self._stop_timer = None
            await self._close_peer()

            if self.source.running and self.settings and self.settings != settings:
                log.info("Nouveaux réglages : redémarrage de la session")
                await self.source.stop()
            if not self.source.running:
                if self.before_start:
                    ok = await self.before_start()
                    if ok is False:
                        raise RuntimeError("La PS5 n'a pas pu être réveillée")
                self.fixer = AccessUnitFixer()
                self._audio_pts = 0
                await self.source.start(settings)
            self.settings = settings
            self.fixer.reset_for_new_peer()

            # Sans serveur ICE : candidats locaux uniquement (LAN + interface Tailscale 100.x).
            pc = RTCPeerConnection(RTCConfiguration(iceServers=self.ice_servers))
            self.pc = pc
            self.video = PacketTrack("video", on_first_recv=self._on_video_consumer_ready)
            self.audio = PacketTrack("audio")
            self._last_seq = None
            self._last_state = None

            @pc.on("datachannel")
            def on_datachannel(channel) -> None:
                if channel.label == "input":
                    self.input = channel
                    channel.on("message", self._on_input)
                elif channel.label == "control":
                    self.control = channel
                    channel.on("message", self._on_control)
                    if self.last_event and self.last_event.get("type") == "connected":
                        self._send_control({"t": "event", "type": "connected"})

            @pc.on("connectionstatechange")
            async def on_state() -> None:
                log.info("WebRTC : %s", pc.connectionState)
                if pc.connectionState in ("failed", "closed") and self.pc is pc:
                    await self._close_peer()
                    self._schedule_stop()

            # Les transceivers sont créés AVANT de lire l'offre : aiortc applique alors la
            # préférence « H.264 uniquement » pendant la négociation (sinon il répond VP8).
            video_tr = pc.addTransceiver(self.video, direction="sendonly")
            video_tr.setCodecPreferences(h264_preferences())
            audio_tr = pc.addTransceiver(self.audio, direction="sendonly")
            if not self.av_sync:
                # Flux (msid) distinct pour l'audio : le navigateur ne retarde plus la vidéo
                # pour la caler sur le tampon audio (lip-sync). Gain de latence vidéo.
                audio_tr.sender._stream_id = str(uuid.uuid4())
            await pc.setRemoteDescription(RTCSessionDescription(sdp=offer_sdp, type=offer_type))
            video_sender = video_tr.sender

            # PLI du navigateur -> demande d'IDR à la PS5 (pas de ré-encodage possible ici).
            original = video_sender._send_keyframe

            def on_keyframe_request() -> None:
                original()
                self.request_idr()

            video_sender._send_keyframe = on_keyframe_request  # type: ignore[method-assign]

            answer = await pc.createAnswer()
            await pc.setLocalDescription(answer)
            if self._stats_task is None or self._stats_task.done():
                self._stats_task = asyncio.create_task(self._stats_loop())
            return pc.localDescription

    async def _close_peer(self) -> None:
        pc, self.pc = self.pc, None
        for track in (self.video, self.audio):
            if track:
                track.stop()
        self.video = self.audio = None
        self.control = self.input = None
        if pc:
            await pc.close()

    def _schedule_stop(self, delay: float = 15.0) -> None:
        """Garde la session PS5 ouverte quelques secondes pour une reconnexion rapide."""
        loop = asyncio.get_running_loop()
        if self._stop_timer:
            self._stop_timer.cancel()

        def _stop() -> None:
            if self.pc is None:
                log.info("Plus de navigateur connecté : fermeture de la session")
                asyncio.ensure_future(self.source.stop())

        self._stop_timer = loop.call_later(delay, _stop)

    async def disconnect(self) -> None:
        async with self._lock:
            await self._close_peer()
            self._schedule_stop(0.1)

    async def shutdown(self) -> None:
        await self._close_peer()
        if self._stats_task:
            self._stats_task.cancel()
        await self.source.stop()
