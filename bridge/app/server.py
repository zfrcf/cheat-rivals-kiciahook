"""Serveur HTTP : PWA statique, connexion, signalisation WebRTC et commandes console."""
from __future__ import annotations

import asyncio
import logging
import ssl
import time
from pathlib import Path

from aiohttp import web

from .auth import COOKIE_NAME, AuthManager
from .config import Config
from .mock import MockSource
from .sources import Ps5Source, StreamSettings, ps5_discover, ps5_ensure_awake, ps5_wakeup
from .webrtc import StreamHub

log = logging.getLogger("passerelle.http")

PUBLIC_API = {"/api/login", "/api/health", "/api/me"}

CSP = (
    "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
    "connect-src 'self'; media-src 'self' blob:; manifest-src 'self'; worker-src 'self'; "
    "frame-ancestors 'none'; base-uri 'none'; form-action 'self'"
)


def client_ip(request: web.Request) -> str:
    # Derrière `tailscale serve` / cloudflared, l'IP réelle arrive dans X-Forwarded-For
    # depuis 127.0.0.1 uniquement.
    peer = request.remote or "?"
    if peer in ("127.0.0.1", "::1"):
        forwarded = request.headers.get("X-Forwarded-For", "")
        if forwarded:
            return forwarded.split(",")[0].strip()
    return peer


@web.middleware
async def security_headers(request: web.Request, handler):
    response = await handler(request)
    response.headers.setdefault("Content-Security-Policy", CSP)
    response.headers.setdefault("X-Content-Type-Options", "nosniff")
    response.headers.setdefault("X-Frame-Options", "DENY")
    response.headers.setdefault("Referrer-Policy", "no-referrer")
    response.headers.setdefault("Permissions-Policy", "gamepad=(self), screen-wake-lock=(self), fullscreen=(self)")
    if request.secure or request.headers.get("X-Forwarded-Proto") == "https":
        response.headers.setdefault("Strict-Transport-Security", "max-age=31536000")
    if request.path.startswith("/api/"):
        response.headers["Cache-Control"] = "no-store"
    return response


def make_auth_middleware(auth: AuthManager):
    @web.middleware
    async def auth_middleware(request: web.Request, handler):
        if request.path.startswith("/api/") and request.path not in PUBLIC_API:
            if not auth.check(request.cookies.get(COOKIE_NAME)):
                return web.json_response({"error": "non authentifié"}, status=401)
            if request.method == "POST":
                # Anti-CSRF : cookie SameSite=Strict + Origin identique + JSON obligatoire.
                origin = request.headers.get("Origin")
                if origin and origin.split("://", 1)[-1] != request.host:
                    return web.json_response({"error": "origine refusée"}, status=403)
                if request.content_type != "application/json":
                    return web.json_response({"error": "JSON attendu"}, status=415)
        return await handler(request)
    return auth_middleware


class App:
    def __init__(self, config: Config) -> None:
        self.config = config
        self.auth = AuthManager(config.password_hash, config.totp_secret, config.session_hours * 3600)
        if config.source == "mock":
            self.source = MockSource()
            self.hub = StreamHub(self.source, ice_servers=config.ice_servers(), av_sync=config.av_sync)
        else:
            self.source = Ps5Source(config)
            self.hub = StreamHub(self.source, before_start=self._wake_before_start,
                                 ice_servers=config.ice_servers(), av_sync=config.av_sync)
        self._status_cache: tuple[float, dict] = (0.0, {})

    async def _wake_before_start(self) -> bool:
        if not self.config.auto_wake:
            return True
        return await ps5_ensure_awake(self.config)

    # -- routes --------------------------------------------------------------------
    async def health(self, request: web.Request) -> web.Response:
        return web.json_response({"ok": True})

    async def login(self, request: web.Request) -> web.Response:
        if request.content_type != "application/json":
            return web.json_response({"error": "JSON attendu"}, status=415)
        try:
            body = await request.json()
        except Exception:
            return web.json_response({"error": "requête invalide"}, status=400)
        ip = client_ip(request)
        token, message = self.auth.login(ip, str(body.get("password", "")), str(body.get("code", "")))
        if not token:
            await asyncio.sleep(1.0)  # ralentit le bourrage
            return web.json_response({"error": message}, status=401)
        response = web.json_response({"ok": True})
        response.set_cookie(
            COOKIE_NAME, token, httponly=True, secure=self.config.secure_cookies,
            samesite="Strict", max_age=int(self.config.session_hours * 3600), path="/",
        )
        return response

    async def logout(self, request: web.Request) -> web.Response:
        self.auth.logout(request.cookies.get(COOKIE_NAME))
        await self.hub.disconnect()
        response = web.json_response({"ok": True})
        response.del_cookie(COOKIE_NAME, path="/")
        return response

    async def me(self, request: web.Request) -> web.Response:
        if not self.auth.check(request.cookies.get(COOKIE_NAME)):
            return web.json_response({"authenticated": False})
        return web.json_response({"authenticated": True, "source": self.config.source})

    async def ice(self, request: web.Request) -> web.Response:
        return web.json_response({"iceServers": self.config.ice_servers()})

    async def status(self, request: web.Request) -> web.Response:
        data: dict = {"source": self.config.source, "streaming": self.source.running,
                      "peer": self.hub.pc is not None}
        if self.config.source == "ps5":
            cached_at, cached = self._status_cache
            if time.monotonic() - cached_at > 3:
                cached = await ps5_discover(self.config, timeout=1.5)
                self._status_cache = (time.monotonic(), cached)
            data["console"] = cached
        else:
            data["console"] = {"state": "ready", "host_name": "Mire de test"}
        return web.json_response(data)

    async def wake(self, request: web.Request) -> web.Response:
        if self.config.source != "ps5":
            return web.json_response({"ok": True})
        result = await ps5_wakeup(self.config)
        self._status_cache = (0.0, {})
        return web.json_response(result, status=200 if result.get("ok") else 502)

    async def standby(self, request: web.Request) -> web.Response:
        if self.source.running:
            self.source.standby()
            await asyncio.sleep(1.0)
        await self.hub.disconnect()
        return web.json_response({"ok": True})

    async def offer(self, request: web.Request) -> web.Response:
        body = await request.json()
        sdp, kind = body.get("sdp"), body.get("type")
        if not isinstance(sdp, str) or kind != "offer":
            return web.json_response({"error": "offre SDP invalide"}, status=400)
        settings = StreamSettings.from_dict(body.get("settings"))
        try:
            answer = await self.hub.connect(sdp, kind, settings)
        except RuntimeError as exc:
            return web.json_response({"error": str(exc)}, status=503)
        except Exception:
            log.exception("Échec de la négociation WebRTC")
            return web.json_response({"error": "échec de la négociation WebRTC"}, status=500)
        return web.json_response({"sdp": answer.sdp, "type": answer.type})

    async def hangup(self, request: web.Request) -> web.Response:
        await self.hub.disconnect()
        return web.json_response({"ok": True})

    async def debug_input(self, request: web.Request) -> web.Response:
        """Mire uniquement : dernier état manette reçu (sert aux tests automatisés)."""
        src = self.source
        if not isinstance(src, MockSource):
            return web.json_response({"error": "réservé à la mire"}, status=404)
        state = src.last_controller
        return web.json_response({
            "updates": src.controller_updates,
            "received_at": src.controller_received_at,
            "state_hex": state.hex() if state else None,
        })

    async def index(self, request: web.Request) -> web.FileResponse:
        return web.FileResponse(self.config.web_dir / "index.html")

    async def on_shutdown(self, app: web.Application) -> None:
        await self.hub.shutdown()

    def build(self) -> web.Application:
        app = web.Application(middlewares=[security_headers, make_auth_middleware(self.auth)],
                              client_max_size=256 * 1024)
        app.router.add_get("/api/health", self.health)
        app.router.add_post("/api/login", self.login)
        app.router.add_post("/api/logout", self.logout)
        app.router.add_get("/api/me", self.me)
        app.router.add_get("/api/status", self.status)
        app.router.add_get("/api/ice", self.ice)
        app.router.add_post("/api/wake", self.wake)
        app.router.add_post("/api/standby", self.standby)
        app.router.add_post("/api/offer", self.offer)
        app.router.add_post("/api/hangup", self.hangup)
        app.router.add_get("/api/debug/input", self.debug_input)
        app.router.add_get("/", self.index)
        web_dir: Path = self.config.web_dir
        app.router.add_static("/", web_dir, show_index=False, follow_symlinks=False)
        app.on_shutdown.append(self.on_shutdown)
        return app


def run(config: Config) -> None:
    app = App(config).build()
    ssl_ctx = None
    if config.tls_cert and config.tls_key:
        ssl_ctx = ssl.create_default_context(ssl.Purpose.CLIENT_AUTH)
        ssl_ctx.load_cert_chain(config.tls_cert, config.tls_key)
    scheme = "https" if ssl_ctx else "http"
    log.info("Passerelle à l'écoute sur %s://%s:%d (source : %s)", scheme, config.listen_host,
             config.listen_port, config.source)
    web.run_app(app, host=config.listen_host, port=config.listen_port, ssl_context=ssl_ctx,
                print=None, access_log=None)
