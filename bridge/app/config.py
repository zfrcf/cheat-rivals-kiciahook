"""Configuration lue exclusivement depuis l'environnement (aucun secret dans le code)."""
from __future__ import annotations

import os
import shutil
from dataclasses import dataclass, field
from pathlib import Path


def _env(name: str, default: str | None = None) -> str | None:
    value = os.environ.get(name)
    if value is None or value.strip() == "":
        return default
    return value.strip()


def _env_bool(name: str, default: bool) -> bool:
    value = _env(name)
    if value is None:
        return default
    return value.lower() in ("1", "true", "yes", "oui", "on")


@dataclass
class Config:
    # Console
    ps5_host: str | None
    ps5_regist_key: str | None
    ps5_rp_key: str | None
    psn_account_id: str | None
    # Source : "ps5" (vraie console) ou "mock" (mire de test pour valider la chaîne sans PS5)
    source: str
    ps5rp_bin: str
    # Serveur
    listen_host: str
    listen_port: int
    tls_cert: str | None
    tls_key: str | None
    web_dir: Path
    # Authentification
    password_hash: str | None
    totp_secret: str | None
    secure_cookies: bool
    session_hours: float
    # TURN (uniquement pour la voie Cloudflare Tunnel, inutile avec Tailscale)
    turn_url: str | None
    turn_username: str | None
    turn_credential: str | None
    # Divers
    av_sync: bool
    auto_wake: bool
    log_level: str
    extra: dict = field(default_factory=dict)

    @classmethod
    def from_env(cls) -> "Config":
        here = Path(__file__).resolve().parent
        default_web = (here.parent.parent / "web") if (here.parent.parent / "web").exists() else Path("/app/web")
        ps5rp = _env("PS5RP_BIN") or shutil.which("ps5rp") or "/usr/local/bin/ps5rp"
        return cls(
            ps5_host=_env("PS5_HOST"),
            ps5_regist_key=_env("PS5_REGIST_KEY"),
            ps5_rp_key=_env("PS5_RP_KEY"),
            psn_account_id=_env("PSN_ACCOUNT_ID"),
            source=(_env("BRIDGE_SOURCE", "ps5") or "ps5").lower(),
            ps5rp_bin=ps5rp,
            listen_host=_env("BRIDGE_HOST", "127.0.0.1") or "127.0.0.1",
            listen_port=int(_env("BRIDGE_PORT", "8080") or "8080"),
            tls_cert=_env("BRIDGE_TLS_CERT"),
            tls_key=_env("BRIDGE_TLS_KEY"),
            web_dir=Path(_env("BRIDGE_WEB_DIR", str(default_web)) or str(default_web)),
            password_hash=_env("BRIDGE_PASSWORD_HASH"),
            totp_secret=_env("BRIDGE_TOTP_SECRET"),
            secure_cookies=_env_bool("BRIDGE_SECURE_COOKIES", True),
            session_hours=float(_env("BRIDGE_SESSION_HOURS", "12") or "12"),
            turn_url=_env("BRIDGE_TURN_URL"),
            turn_username=_env("BRIDGE_TURN_USERNAME"),
            turn_credential=_env("BRIDGE_TURN_CREDENTIAL"),
            av_sync=_env_bool("BRIDGE_AV_SYNC", False),
            auto_wake=_env_bool("BRIDGE_AUTO_WAKE", True),
            log_level=(_env("BRIDGE_LOG_LEVEL", "INFO") or "INFO").upper(),
        )

    def ps5_env(self) -> dict[str, str]:
        """Variables transmises au processus ps5rp (jamais en argument de ligne de commande)."""
        env = {"PATH": os.environ.get("PATH", "/usr/bin:/bin")}
        for key, value in (
            ("PS5_HOST", self.ps5_host),
            ("PS5_REGIST_KEY", self.ps5_regist_key),
            ("PS5_RP_KEY", self.ps5_rp_key),
            ("PSN_ACCOUNT_ID", self.psn_account_id),
        ):
            if value:
                env[key] = value
        if os.environ.get("PS5RP_VERBOSE"):
            env["PS5RP_VERBOSE"] = "1"
        return env

    def ice_servers(self) -> list[dict]:
        if not self.turn_url:
            return []
        return [{"urls": [u.strip() for u in self.turn_url.split(",") if u.strip()],
                 "username": self.turn_username or "", "credential": self.turn_credential or ""}]

    def check(self) -> list[str]:
        """Retourne la liste des problèmes de configuration bloquants."""
        problems: list[str] = []
        if not self.password_hash:
            problems.append("BRIDGE_PASSWORD_HASH manquant (python -m app hash-password)")
        if not self.totp_secret:
            problems.append("BRIDGE_TOTP_SECRET manquant (python -m app totp-setup)")
        if self.source == "ps5":
            for name in ("ps5_host", "ps5_regist_key", "ps5_rp_key"):
                if not getattr(self, name):
                    problems.append(f"{name.upper()} manquant (voir README, étape « Enregistrement »)")
            if not Path(self.ps5rp_bin).exists():
                problems.append(f"binaire ps5rp introuvable : {self.ps5rp_bin}")
        elif self.source != "mock":
            problems.append("BRIDGE_SOURCE doit valoir « ps5 » ou « mock »")
        if not self.web_dir.exists():
            problems.append(f"dossier web introuvable : {self.web_dir}")
        return problems
