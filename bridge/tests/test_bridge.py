"""Tests unitaires de la passerelle (sans PS5 ni navigateur)."""
from __future__ import annotations

import asyncio
import struct
import sys
import time
from pathlib import Path

import pyotp
import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.auth import AuthManager, hash_password  # noqa: E402
from app.h264 import AccessUnitFixer, parse_sps, split_nals  # noqa: E402
from app.sources import StreamSettings  # noqa: E402
from app.webrtc import INPUT_PACKET_SIZE, StreamHub, h264_preferences  # noqa: E402

SPS = bytes([0x67, 0x64, 0x00, 0x1F, 0xAC, 0xD9])
PPS = bytes([0x68, 0xEB, 0xE3, 0xCB])
IDR = bytes([0x65, 0x88, 0x84, 0x00, 0x33])
P = bytes([0x41, 0x9A, 0x02, 0x11])
SC = b"\x00\x00\x00\x01"


# ---------------------------------------------------------------- H.264
def test_split_nals_strips_padding():
    buf = SC + SPS + SC + PPS + b"\x00" * 64 + SC + IDR
    assert split_nals(buf) == [SPS, PPS, IDR]


def test_parse_sps_high_profile():
    info = parse_sps(SPS)
    assert info and info.profile_name == "High" and info.profile_level_id == "64001f"


def test_fixer_waits_for_idr_and_injects_headers():
    fixer = AccessUnitFixer()
    # Entête seule (comme chiaki-ng) : mémorisée, rien n'est envoyé.
    assert fixer.process(SC + SPS + SC + PPS + b"\x00" * 64) == (None, False)
    # Image P avant toute IDR : retenue.
    assert fixer.process(SC + P) == (None, False)
    data, is_idr = fixer.process(SC + IDR)
    assert is_idr and split_nals(data) == [SPS, PPS, IDR]
    data, is_idr = fixer.process(SC + P)
    assert not is_idr and split_nals(data) == [P]
    # Nouveau navigateur : on attend de nouveau une IDR.
    fixer.reset_for_new_peer()
    assert fixer.process(SC + P) == (None, False)


# ---------------------------------------------------------------- réglages
def test_stream_settings_clamped():
    s = StreamSettings.from_dict({"resolution": 4000, "fps": 144, "bitrate": 999999})
    assert (s.resolution, s.fps, s.bitrate) == (1080, 60, 50000)
    s = StreamSettings.from_dict({"resolution": 480, "fps": 24, "bitrate": 0})
    assert (s.resolution, s.fps, s.bitrate) == (720, 30, 0)


def test_h264_preferences_high_first():
    prefs = h264_preferences()
    assert prefs[0].mimeType == "video/H264"
    assert prefs[0].parameters["profile-level-id"].startswith("64")
    assert all(c.mimeType in ("video/H264", "video/rtx") for c in prefs)


# ---------------------------------------------------------------- entrées
class FakeSource:
    def __init__(self):
        self.states = []
        self.running = True
        self.on_video = self.on_audio = self.on_audio_header = self.on_event = None

    def send_controller(self, state):
        self.states.append(state)

    def request_idr(self):
        pass


def _packet(seq, buttons=0, lx=0):
    return struct.pack("<BBHIBBhhhhBBHH", 1, 0, seq, buttons, 0, 0, lx, 0, 0, 0, 0, 0, 0, 0)


def test_input_packet_size():
    assert len(_packet(1)) == INPUT_PACKET_SIZE == 24


def test_input_ordering_and_dedup():
    src = FakeSource()
    hub = StreamHub(src)  # type: ignore[arg-type]
    hub._on_input(_packet(10, buttons=1))
    hub._on_input(_packet(9, buttons=2))      # plus ancien : ignoré
    hub._on_input(_packet(11, buttons=1))     # identique : pas renvoyé à la PS5
    hub._on_input(_packet(12, lx=32767))
    hub._on_input(_packet(0xFFFF, buttons=8)) # « plus ancien » malgré la valeur haute
    assert [struct.unpack_from("<I", s)[0] for s in src.states] == [1, 0]
    assert struct.unpack_from("<h", src.states[1], 6)[0] == 32767
    # Passage par zéro du compteur de séquence
    hub._last_seq = 0xFFFE
    hub._on_input(_packet(0x0001, buttons=4))
    assert struct.unpack_from("<I", src.states[-1])[0] == 4


def test_input_rejects_bad_packets():
    src = FakeSource()
    hub = StreamHub(src)  # type: ignore[arg-type]
    hub._on_input(b"\x02" + _packet(1)[1:])   # mauvaise version
    hub._on_input(_packet(1)[:10])            # trop court
    hub._on_input("texte")
    assert src.states == []


# ---------------------------------------------------------------- authentification
@pytest.fixture()
def auth():
    secret = pyotp.random_base32()
    return AuthManager(hash_password("un-mot-de-passe-solide"), secret), secret


def test_login_success_and_session(auth):
    mgr, secret = auth
    token, _ = mgr.login("1.2.3.4", "un-mot-de-passe-solide", pyotp.TOTP(secret).now())
    assert token and mgr.check(token)
    mgr.logout(token)
    assert not mgr.check(token)


def test_totp_replay_refused(auth):
    mgr, secret = auth
    code = pyotp.TOTP(secret).now()
    assert mgr.login("1.2.3.4", "un-mot-de-passe-solide", code)[0]
    assert mgr.login("1.2.3.4", "un-mot-de-passe-solide", code)[0] is None


def test_wrong_password_or_code(auth):
    mgr, secret = auth
    assert mgr.login("1.2.3.4", "faux", pyotp.TOTP(secret).now())[0] is None
    assert mgr.login("1.2.3.5", "un-mot-de-passe-solide", "000000")[0] is None


def test_lockout_after_failures(auth):
    mgr, secret = auth
    for _ in range(5):
        mgr.login("6.6.6.6", "faux", "123456")
    assert mgr.locked("6.6.6.6") > 0
    token, msg = mgr.login("6.6.6.6", "un-mot-de-passe-solide", pyotp.TOTP(secret).now())
    assert token is None and "Trop de tentatives" in msg
    # Une autre IP n'est pas bloquée
    assert mgr.locked("7.7.7.7") == 0


def test_session_expiry(auth):
    mgr, secret = auth
    mgr.session_seconds = -1
    token, _ = mgr.login("1.2.3.4", "un-mot-de-passe-solide", pyotp.TOTP(secret).now())
    assert not mgr.check(token)


# ---------------------------------------------------------------- serveur HTTP
@pytest.fixture()
def server_app(monkeypatch, auth):
    from app.config import Config
    from app.server import App

    _, secret = auth
    monkeypatch.setenv("BRIDGE_SOURCE", "mock")
    monkeypatch.setenv("BRIDGE_PASSWORD_HASH", hash_password("un-mot-de-passe-solide"))
    monkeypatch.setenv("BRIDGE_TOTP_SECRET", secret)
    monkeypatch.setenv("BRIDGE_SECURE_COOKIES", "0")
    return App(Config.from_env()).build(), secret


async def test_api_requires_auth(aiohttp_client, server_app):
    app, secret = server_app
    client = await aiohttp_client(app)
    assert (await client.get("/api/status")).status == 401
    assert (await client.post("/api/offer", json={})).status == 401
    me = await (await client.get("/api/me")).json()
    assert me == {"authenticated": False}
    r = await client.post("/api/login", json={"password": "un-mot-de-passe-solide", "code": pyotp.TOTP(secret).now()})
    assert r.status == 200
    assert (await client.get("/api/status")).status == 200
    # Anti-CSRF : origine étrangère refusée
    r = await client.post("/api/wake", json={}, headers={"Origin": "https://evil.example"})
    assert r.status == 403


async def test_security_headers(aiohttp_client, server_app):
    app, _ = server_app
    client = await aiohttp_client(app)
    r = await client.get("/")
    assert r.status == 200
    assert "frame-ancestors 'none'" in r.headers["Content-Security-Policy"]
    assert r.headers["X-Frame-Options"] == "DENY"


# ---------------------------------------------------------------- PSN
def test_psn_account_id_helpers():
    from app.psn import account_id_to_base64, code_from_redirect

    assert code_from_redirect("https://remoteplay.dl.playstation.net/remoteplay/redirect?code=AbC123&cid=x") == "AbC123"
    with pytest.raises(ValueError):
        code_from_redirect("https://example.com/?nocode=1")
    # 8 octets petit-boutiste en base64, comme chiaki-ng
    assert account_id_to_base64(1) == "AQAAAAAAAAA="
