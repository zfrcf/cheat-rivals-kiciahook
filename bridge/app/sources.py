"""Sources audio/vidéo : la vraie PS5 (via ps5rp/chiaki-ng) ou une mire de test."""
from __future__ import annotations

import asyncio
import json
import logging
import struct
import time
from dataclasses import dataclass
from typing import Any, Callable

from .config import Config

log = logging.getLogger("passerelle.source")

VideoCb = Callable[[bytes, int, int], None]  # (annexb, horodatage_us, images_perdues)
AudioHeaderCb = Callable[[dict], None]
AudioCb = Callable[[bytes, int], None]
EventCb = Callable[[dict], None]

CONTROLLER_STATE_SIZE = 20


@dataclass
class StreamSettings:
    resolution: int = 720   # 720 ou 1080
    fps: int = 60           # 30 ou 60
    bitrate: int = 0        # kbit/s, 0 = valeur par défaut de la PS5 (10 000 en 720p, 15 000 en 1080p)

    @classmethod
    def from_dict(cls, data: dict | None) -> "StreamSettings":
        data = data or {}
        res = 1080 if int(data.get("resolution", 720)) >= 1080 else 720
        fps = 30 if int(data.get("fps", 60)) <= 30 else 60
        bitrate = int(data.get("bitrate", 0) or 0)
        bitrate = 0 if bitrate <= 0 else max(2000, min(bitrate, 50000))
        return cls(res, fps, bitrate)


def monotonic_us() -> int:
    return time.monotonic_ns() // 1000


class Source:
    """Interface commune. Les rappels sont appelés dans la boucle asyncio."""

    def __init__(self) -> None:
        self.on_video: VideoCb | None = None
        self.on_audio_header: AudioHeaderCb | None = None
        self.on_audio: AudioCb | None = None
        self.on_event: EventCb | None = None
        self.running = False

    async def start(self, settings: StreamSettings) -> None:  # pragma: no cover - interface
        raise NotImplementedError

    async def stop(self) -> None:  # pragma: no cover - interface
        raise NotImplementedError

    def send_controller(self, state: bytes) -> None:  # pragma: no cover - interface
        raise NotImplementedError

    def request_idr(self) -> None:  # pragma: no cover - interface
        raise NotImplementedError

    def standby(self) -> None:  # pragma: no cover - interface
        raise NotImplementedError

    def _emit_event(self, event: dict) -> None:
        if self.on_event:
            self.on_event(event)


# ---------------------------------------------------------------------------
# Vraie PS5
# ---------------------------------------------------------------------------

class Ps5Source(Source):
    """Lance `ps5rp stream` et relaie son protocole binaire (voir native/ps5rp.c)."""

    def __init__(self, config: Config) -> None:
        super().__init__()
        self.config = config
        self.proc: asyncio.subprocess.Process | None = None
        self._tasks: list[asyncio.Task] = []

    async def start(self, settings: StreamSettings) -> None:
        if self.running:
            return
        args = [self.config.ps5rp_bin, "stream", "--res", str(settings.resolution), "--fps", str(settings.fps)]
        if settings.bitrate:
            args += ["--bitrate", str(settings.bitrate)]
        log.info("Ouverture de la session PS5 (%sp, %s ips, %s kbit/s)", settings.resolution, settings.fps,
                 settings.bitrate or "défaut")
        self.proc = await asyncio.create_subprocess_exec(
            *args,
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
            env=self.config.ps5_env(),
            limit=8 * 1024 * 1024,
        )
        self.running = True
        self._tasks = [
            asyncio.create_task(self._read_stdout()),
            asyncio.create_task(self._read_stderr()),
        ]

    async def _read_stdout(self) -> None:
        assert self.proc and self.proc.stdout
        reader = self.proc.stdout
        try:
            while True:
                header = await reader.readexactly(13)
                kind = header[0:1]
                (length,) = struct.unpack_from("<I", header, 1)
                (ts_us,) = struct.unpack_from("<Q", header, 5)
                payload = await reader.readexactly(length) if length else b""
                if kind == b"V":
                    frames_lost, = struct.unpack_from("<i", payload, 0)
                    if self.on_video:
                        self.on_video(payload[5:], ts_us, frames_lost)
                elif kind == b"A":
                    if self.on_audio:
                        self.on_audio(payload, ts_us)
                elif kind == b"H":
                    channels, bits = payload[0], payload[1]
                    rate, frame_size = struct.unpack_from("<II", payload, 2)
                    info = {"channels": channels, "bits": bits, "rate": rate, "frame_size": frame_size}
                    log.info("Entête audio PS5 : %s", info)
                    if self.on_audio_header:
                        self.on_audio_header(info)
                elif kind == b"E":
                    event = json.loads(payload.decode("utf-8", "replace"))
                    self._log_event(event)
                    self._emit_event(event)
        except asyncio.IncompleteReadError:
            pass
        except Exception:  # pragma: no cover - journalisation défensive
            log.exception("Erreur de lecture du flux ps5rp")
        finally:
            code = await self.proc.wait() if self.proc else None
            self.running = False
            log.info("ps5rp terminé (code %s)", code)
            self._emit_event({"type": "ended", "code": code})

    def _log_event(self, event: dict) -> None:
        kind = event.get("type")
        if kind == "connected":
            log.info("Session Remote Play ouverte ✅")
        elif kind == "quit":
            level = logging.ERROR if event.get("error") else logging.INFO
            log.log(level, "Session fermée : %s %s", event.get("reason"), event.get("detail") or "")
        elif kind == "login_pin_request":
            log.warning("La PS5 demande le code de connexion du profil (PS5_LOGIN_PIN)")
        elif kind not in ("rumble",):
            log.info("Événement PS5 : %s", event)

    async def _read_stderr(self) -> None:
        assert self.proc and self.proc.stderr
        async for line in self.proc.stderr:
            text = line.decode("utf-8", "replace").rstrip()
            if text:
                log.info("%s", text)

    def _write(self, kind: bytes, payload: bytes = b"") -> None:
        if not self.proc or not self.proc.stdin or self.proc.stdin.is_closing():
            return
        try:
            self.proc.stdin.write(kind + struct.pack("<H", len(payload)) + payload)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def send_controller(self, state: bytes) -> None:
        if len(state) == CONTROLLER_STATE_SIZE:
            self._write(b"C", state)

    def request_idr(self) -> None:
        self._write(b"I")

    def standby(self) -> None:
        self._write(b"B")

    def send_login_pin(self, pin: str) -> None:
        self._write(b"P", pin.encode("ascii"))

    async def stop(self) -> None:
        if not self.proc:
            return
        self._write(b"S")
        try:
            if self.proc.stdin:
                self.proc.stdin.close()
            await asyncio.wait_for(self.proc.wait(), timeout=5)
        except asyncio.TimeoutError:
            log.warning("ps5rp ne s'arrête pas, arrêt forcé")
            self.proc.kill()
            await self.proc.wait()
        for task in self._tasks:
            task.cancel()
        self.proc = None
        self.running = False


# ---------------------------------------------------------------------------
# Commandes ponctuelles sur la console
# ---------------------------------------------------------------------------

async def _run_ps5rp(config: Config, *args: str, timeout: float = 40.0) -> tuple[int, dict[str, Any]]:
    proc = await asyncio.create_subprocess_exec(
        config.ps5rp_bin, *args,
        stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.PIPE, env=config.ps5_env(),
    )
    try:
        out, err = await asyncio.wait_for(proc.communicate(), timeout=timeout)
    except asyncio.TimeoutError:
        proc.kill()
        await proc.wait()
        return 1, {"ok": False, "error": "délai dépassé"}
    for line in err.decode("utf-8", "replace").splitlines():
        log.debug("%s", line)
    text = out.decode("utf-8", "replace").strip().splitlines()
    data: dict[str, Any] = {}
    if text:
        try:
            data = json.loads(text[-1])
        except json.JSONDecodeError:
            data = {"raw": text[-1]}
    if proc.returncode != 0 and "error" not in data and err:
        data["error"] = err.decode("utf-8", "replace").strip().splitlines()[-1]
    return proc.returncode or 0, data


async def ps5_discover(config: Config, timeout: float = 2.0) -> dict[str, Any]:
    _, data = await _run_ps5rp(config, "discover", "--timeout", str(timeout), timeout=timeout + 3)
    return data or {"state": "unreachable"}


async def ps5_wakeup(config: Config) -> dict[str, Any]:
    _, data = await _run_ps5rp(config, "wakeup", timeout=10)
    return data


async def ps5_register(config: Config, pin: str) -> dict[str, Any]:
    _, data = await _run_ps5rp(config, "register", "--pin", pin, timeout=40)
    return data


async def ps5_ensure_awake(config: Config, timeout: float = 45.0,
                           progress: Callable[[str], None] | None = None) -> bool:
    """Réveille la PS5 si elle est en veille et attend qu'elle soit prête."""
    status = await ps5_discover(config)
    state = str(status.get("state", "")).lower()
    if state == "ready":
        return True
    if state == "unreachable":
        # Une PS5 en veille profonde ne répond pas toujours ; on tente quand même un réveil.
        log.warning("PS5 injoignable par découverte : tentative de réveil quand même")
    if progress:
        progress("Réveil de la PS5…")
    await ps5_wakeup(config)
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        await asyncio.sleep(2)
        status = await ps5_discover(config)
        if str(status.get("state", "")).lower() == "ready":
            log.info("PS5 réveillée ✅ (%s)", status.get("host_name"))
            await asyncio.sleep(2)  # la PS5 accepte les sessions quelques secondes après « ready »
            return True
    log.error("La PS5 ne s'est pas réveillée en %.0f s", timeout)
    return False
