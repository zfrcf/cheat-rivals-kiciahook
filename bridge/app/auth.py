"""Authentification mono-utilisateur : mot de passe (Argon2id) + code TOTP.

Pourquoi ce choix plutôt qu'une passkey : fonctionne à l'identique sur Chrome
Android et Safari iOS, sans dépendre d'un nom de domaine fixe (RP ID) ni d'un
stockage de clés côté serveur ; deux facteurs indépendants restent exigés.
"""
from __future__ import annotations

import hmac
import logging
import secrets
import time
from dataclasses import dataclass, field

import pyotp
from argon2 import PasswordHasher
from argon2.exceptions import InvalidHashError, VerificationError

log = logging.getLogger("passerelle.auth")

COOKIE_NAME = "rp_session"
MAX_FAILURES_PER_IP = 5
IP_LOCK_SECONDS = 15 * 60
MAX_FAILURES_GLOBAL = 20          # mono-utilisateur : on verrouille tout au-delà
GLOBAL_WINDOW_SECONDS = 60 * 60
GLOBAL_LOCK_SECONDS = 60 * 60


@dataclass
class _Failures:
    count: int = 0
    locked_until: float = 0.0


@dataclass
class AuthManager:
    password_hash: str | None
    totp_secret: str | None
    session_seconds: float = 12 * 3600
    _sessions: dict[str, float] = field(default_factory=dict)
    _ip_failures: dict[str, _Failures] = field(default_factory=dict)
    _global_failures: list[float] = field(default_factory=list)
    _global_locked_until: float = 0.0
    _last_totp_step: int = -1
    _hasher: PasswordHasher = field(default_factory=PasswordHasher)

    # -- verrouillage ---------------------------------------------------------
    def locked(self, ip: str) -> float:
        """Secondes restantes de verrouillage (0 si libre)."""
        now = time.time()
        remaining = max(self._global_locked_until - now, 0)
        fail = self._ip_failures.get(ip)
        if fail:
            remaining = max(remaining, fail.locked_until - now)
        return remaining

    def _record_failure(self, ip: str) -> None:
        now = time.time()
        fail = self._ip_failures.setdefault(ip, _Failures())
        fail.count += 1
        if fail.count >= MAX_FAILURES_PER_IP:
            fail.locked_until = now + IP_LOCK_SECONDS
            fail.count = 0
            log.warning("Trop d'échecs depuis %s : verrouillage %d min", ip, IP_LOCK_SECONDS // 60)
        self._global_failures = [t for t in self._global_failures if now - t < GLOBAL_WINDOW_SECONDS]
        self._global_failures.append(now)
        if len(self._global_failures) >= MAX_FAILURES_GLOBAL:
            self._global_locked_until = now + GLOBAL_LOCK_SECONDS
            self._global_failures.clear()
            log.error("Verrouillage global de la connexion pendant %d min", GLOBAL_LOCK_SECONDS // 60)

    # -- vérification ---------------------------------------------------------
    def _check_password(self, password: str) -> bool:
        if not self.password_hash:
            return False
        try:
            return self._hasher.verify(self.password_hash, password)
        except (VerificationError, InvalidHashError):
            return False

    def _check_totp(self, code: str) -> bool:
        if not self.totp_secret:
            return False
        code = "".join(ch for ch in code if ch.isdigit())
        if len(code) != 6:
            return False
        totp = pyotp.TOTP(self.totp_secret)
        # Fenêtre ±1 pas de 30 s ; un code déjà utilisé est refusé (anti-rejeu).
        for offset in (-1, 0, 1):
            step = totp.timecode(time.time()) + offset
            if step <= self._last_totp_step:
                continue
            expected = totp.generate_otp(step)
            if hmac.compare_digest(expected, code):
                self._last_totp_step = step
                return True
        return False

    def login(self, ip: str, password: str, code: str) -> tuple[str | None, str]:
        """Retourne (jeton de session, message). Jeton None si refusé."""
        remaining = self.locked(ip)
        if remaining > 0:
            return None, f"Trop de tentatives. Réessaie dans {int(remaining // 60) + 1} min."
        # Les deux facteurs sont toujours évalués (pas d'indice sur lequel est faux).
        ok_password = self._check_password(password)
        ok_totp = self._check_totp(code) if ok_password else False
        if not (ok_password and ok_totp):
            self._record_failure(ip)
            return None, "Mot de passe ou code invalide."
        self._ip_failures.pop(ip, None)
        token = secrets.token_urlsafe(32)
        self._sessions[token] = time.time() + self.session_seconds
        log.info("Connexion réussie depuis %s", ip)
        return token, "ok"

    def check(self, token: str | None) -> bool:
        if not token:
            return False
        expiry = self._sessions.get(token)
        if expiry is None:
            return False
        if expiry < time.time():
            self._sessions.pop(token, None)
            return False
        return True

    def logout(self, token: str | None) -> None:
        if token:
            self._sessions.pop(token, None)


def hash_password(password: str) -> str:
    return PasswordHasher().hash(password)


def new_totp_secret() -> str:
    return pyotp.random_base32()


def provisioning_uri(secret: str, name: str = "moi", issuer: str = "PS5 Remote Web") -> str:
    return pyotp.TOTP(secret).provisioning_uri(name=name, issuer_name=issuer)
