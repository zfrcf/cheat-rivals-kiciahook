"""Mire de test : remplace la PS5 pour valider toute la chaîne sans console.

La mire encode en H.264 (profil High, comme la PS5) avec libx264 en mode
« zerolatency », et inscrit en haut de l'image un code-barres de 42 bits
contenant l'heure murale (ms) de création de l'image. Le navigateur le relit
pour mesurer la latence réelle « création → affichage » de la chaîne
passerelle + WebRTC + décodage + affichage.
"""
from __future__ import annotations

import asyncio
import logging
import math
import struct
import time
from fractions import Fraction

import av
import numpy as np

from .sources import Source, StreamSettings, monotonic_us

log = logging.getLogger("passerelle.mire")

BARCODE_BITS = 42
BARCODE_CELL = 24      # px par bit (largeur)
BARCODE_HEIGHT = 32    # px
BARCODE_X0 = 32        # marge gauche (après le repère de début)


def draw_barcode(img: np.ndarray, value: int) -> None:
    """Écrit `value` en binaire (bit de poids fort à gauche) en haut de l'image Y (luma)."""
    img[0:BARCODE_HEIGHT, :] = 16
    # Repères : blanc / noir / blanc pour caler la lecture.
    img[0:BARCODE_HEIGHT, 0:8] = 235
    img[0:BARCODE_HEIGHT, 16:24] = 235
    for i in range(BARCODE_BITS):
        bit = (value >> (BARCODE_BITS - 1 - i)) & 1
        x = BARCODE_X0 + i * BARCODE_CELL
        img[0:BARCODE_HEIGHT, x:x + BARCODE_CELL] = 235 if bit else 16


class MockSource(Source):
    def __init__(self) -> None:
        super().__init__()
        self._task: asyncio.Task | None = None
        self._audio_task: asyncio.Task | None = None
        self._force_idr = False
        self.last_controller: bytes | None = None
        self.controller_updates = 0
        self.controller_received_at = 0.0

    async def start(self, settings: StreamSettings) -> None:
        if self.running:
            return
        self.running = True
        self.settings = settings
        self._force_idr = True
        self._task = asyncio.create_task(self._video_loop())
        self._audio_task = asyncio.create_task(self._audio_loop())
        self._emit_event({"type": "starting", "width": 0, "height": settings.resolution, "fps": settings.fps})
        self._emit_event({"type": "connected"})

    def _make_encoder(self, width: int, height: int, fps: int, bitrate_kbps: int) -> av.CodecContext:
        enc = av.CodecContext.create("libx264", "w")
        enc.width, enc.height = width, height
        enc.pix_fmt = "yuv420p"
        enc.time_base = Fraction(1, 90000)
        enc.framerate = Fraction(fps, 1)
        enc.bit_rate = bitrate_kbps * 1000
        enc.gop_size = 100000          # comme la PS5 : pas d'IDR périodique, IDR à la demande
        enc.max_b_frames = 0
        enc.options = {
            "preset": "superfast", "tune": "zerolatency", "profile": "high", "forced-idr": "1",
            "x264-params": f"keyint=100000:min-keyint=100000:scenecut=0:repeat-headers=1:vbv-maxrate={bitrate_kbps}:vbv-bufsize={max(1, bitrate_kbps // fps)}",
        }
        enc.open()
        return enc

    async def _video_loop(self) -> None:
        s = self.settings
        width, height = (1920, 1080) if s.resolution >= 1080 else (1280, 720)
        bitrate = s.bitrate or (15000 if s.resolution >= 1080 else 10000)
        enc = self._make_encoder(width, height, s.fps, bitrate)
        loop = asyncio.get_running_loop()
        frame_interval = 1.0 / s.fps
        next_t = time.monotonic()
        n = 0
        uv = np.full((height // 2, width // 2), 128, dtype=np.uint8)
        y_base = np.tile(np.linspace(40, 200, width, dtype=np.uint8), (height, 1))
        rng = np.random.default_rng(1)
        noise_h = height // 3   # bande de bruit : force un débit proche de celui d'un vrai jeu
        noise_bank = [rng.integers(30, 220, size=(noise_h, width), dtype=np.uint8) for _ in range(7)]
        log.info("Mire démarrée : %dx%d à %d ips, %d kbit/s", width, height, s.fps, bitrate)
        try:
            while self.running:
                y = y_base.copy()
                y[height - noise_h:, :] = noise_bank[n % len(noise_bank)]
                # Barre mobile + cercle piloté par le stick gauche (retour visuel de la manette).
                bar_x = int((n * 8) % width)
                y[BARCODE_HEIGHT:, bar_x:bar_x + 16] = 235
                lx, ly = self._stick_left()
                cx = int(width / 2 + lx * width / 3)
                cy = int(height / 2 + ly * height / 3)
                y[max(cy - 30, BARCODE_HEIGHT):cy + 30, max(cx - 30, 0):cx + 30] = 16
                draw_barcode(y, int(time.time() * 1000))
                frame = av.VideoFrame.from_numpy_buffer(
                    np.concatenate([y.ravel(), uv.ravel(), uv.ravel()]).reshape(height * 3 // 2, width),
                    format="yuv420p",
                )
                frame.pts = n * (90000 // s.fps)
                frame.time_base = Fraction(1, 90000)
                if self._force_idr:
                    frame.pict_type = av.video.frame.PictureType.I
                    self._force_idr = False
                packets = await loop.run_in_executor(None, enc.encode, frame)
                # Horodatage APRÈS encodage : équivalent du moment où ps5rp reçoit l'image de la PS5.
                ts = monotonic_us()
                for packet in packets:
                    if self.on_video:
                        self.on_video(bytes(packet), ts, 0)
                n += 1
                next_t += frame_interval
                delay = next_t - time.monotonic()
                if delay > 0:
                    await asyncio.sleep(delay)
                else:
                    next_t = time.monotonic()
        except asyncio.CancelledError:
            pass
        except Exception:  # pragma: no cover
            log.exception("Erreur de la mire vidéo")

    async def _audio_loop(self) -> None:
        enc = av.CodecContext.create("libopus", "w")
        enc.sample_rate = 48000
        enc.layout = "stereo"
        enc.format = "s16"
        enc.bit_rate = 128000
        enc.options = {"frame_duration": "10", "application": "lowdelay"}
        enc.open()
        if self.on_audio_header:
            self.on_audio_header({"channels": 2, "bits": 16, "rate": 48000, "frame_size": 480})
        frame_size = 480
        t = 0
        next_t = time.monotonic()
        try:
            while self.running:
                samples = np.arange(t, t + frame_size)
                tone = (np.sin(2 * math.pi * 440 * samples / 48000) * 3000).astype(np.int16)
                pcm = np.repeat(tone, 2).reshape(1, -1)
                frame = av.AudioFrame.from_ndarray(pcm, format="s16", layout="stereo")
                frame.sample_rate = 48000
                frame.pts = t
                t += frame_size
                for packet in enc.encode(frame):
                    if self.on_audio:
                        self.on_audio(bytes(packet), monotonic_us())
                next_t += frame_size / 48000
                delay = next_t - time.monotonic()
                if delay > 0:
                    await asyncio.sleep(delay)
        except asyncio.CancelledError:
            pass
        except Exception:  # pragma: no cover
            log.exception("Erreur de la mire audio")

    def _stick_left(self) -> tuple[float, float]:
        if not self.last_controller:
            return 0.0, 0.0
        lx, ly = struct.unpack_from("<hh", self.last_controller, 6)
        return lx / 32767, ly / 32767

    def send_controller(self, state: bytes) -> None:
        previous = self.last_controller
        self.last_controller = state
        self.controller_updates += 1
        self.controller_received_at = time.time()
        # Démonstration de la vibration : ✕ enfoncé = vibration forte, relâché = arrêt.
        cross_now = bool(state[0] & 1)
        cross_before = bool(previous[0] & 1) if previous else False
        if cross_now != cross_before:
            self._emit_event({"type": "rumble", "left": 200 if cross_now else 0, "right": 120 if cross_now else 0})

    def request_idr(self) -> None:
        self._force_idr = True

    def standby(self) -> None:
        log.info("Mire : mise en veille simulée")

    async def stop(self) -> None:
        self.running = False
        for task in (self._task, self._audio_task):
            if task:
                task.cancel()
        self._task = self._audio_task = None
