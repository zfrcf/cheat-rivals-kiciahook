"""Point d'entrée : `python -m app <commande>`.

Commandes :
  serve                  lance la passerelle (par défaut)
  check                  vérifie la configuration
  hash-password          génère BRIDGE_PASSWORD_HASH
  totp-setup             génère BRIDGE_TOTP_SECRET + QR code à scanner
  discover               état de la PS5 sur le réseau
  wake                   réveille la PS5
  psn-account-id         obtient PSN_ACCOUNT_ID (connexion Sony dans ton navigateur)
  register --pin XXXXXXXX  lie la passerelle à la PS5 (affiche PS5_REGIST_KEY / PS5_RP_KEY)
  test-session [--seconds N]  jalon 1 : réveil + ouverture de session + réception d'images
"""
from __future__ import annotations

import argparse
import asyncio
import getpass
import logging
import os
import sys
import time

from .auth import hash_password, new_totp_secret, provisioning_uri
from .config import Config


# En mode script (RP_SCRIPT=1, utilisé par scripts/install-linux.sh), les messages vont sur
# stderr et seules les lignes « CLÉ=valeur » destinées à .env sortent sur stdout.
SCRIPT_MODE = os.environ.get("RP_SCRIPT") == "1"


def say(*args, **kwargs) -> None:
    print(*args, file=sys.stderr if SCRIPT_MODE else sys.stdout, **kwargs)


def env_line(line: str) -> None:
    print(line, flush=True)


def ask(prompt: str) -> str:
    sys.stderr.write(prompt)
    sys.stderr.flush()
    return sys.stdin.readline().strip()


def setup_logging(level: str) -> None:
    logging.basicConfig(
        level=getattr(logging, level, logging.INFO),
        format="%(asctime)s %(levelname)-7s %(name)s : %(message)s",
        datefmt="%H:%M:%S",
    )
    logging.getLogger("aioice").setLevel(logging.WARNING)
    logging.getLogger("aiortc").setLevel(logging.WARNING)


def cmd_hash_password() -> int:
    if SCRIPT_MODE:  # l'installateur lit le mot de passe sans écho et le transmet sur stdin
        pw1 = sys.stdin.readline().rstrip("\n")
        pw2 = sys.stdin.readline().rstrip("\n")
        if len(pw1) < 12 or pw1 != pw2:
            say("Mot de passe trop court ou confirmation différente.")
            return 1
        env_line(f"BRIDGE_PASSWORD_HASH='{hash_password(pw1)}'")
        return 0
    pw1 = getpass.getpass("Nouveau mot de passe (12 caractères minimum) : ")
    if len(pw1) < 12:
        say("Trop court.")
        return 1
    pw2 = getpass.getpass("Confirme : ")
    if pw1 != pw2:
        say("Les deux saisies diffèrent.")
        return 1
    say("\nAjoute cette ligne dans .env (guillemets simples obligatoires, le hash contient des $) :")
    env_line(f"BRIDGE_PASSWORD_HASH='{hash_password(pw1)}'")
    return 0


def cmd_totp_setup() -> int:
    secret = new_totp_secret()
    uri = provisioning_uri(secret)
    say("Ajoute cette ligne dans .env :")
    env_line(f"BRIDGE_TOTP_SECRET={secret}")
    say("Puis ajoute le compte dans ton application d'authentification")
    say("(Google Authenticator, Aegis, 1Password…) avec ce lien ou la clé ci-dessus :")
    say(uri)
    try:
        import qrcode  # type: ignore

        qr = qrcode.QRCode(border=1)
        qr.add_data(uri)
        qr.print_ascii(out=sys.stderr if SCRIPT_MODE else sys.stdout, invert=True)
    except ImportError:
        say("(installe le paquet « qrcode » pour afficher un QR code ici)")
    return 0


async def cmd_discover(config: Config) -> int:
    from .sources import ps5_discover

    data = await ps5_discover(config)
    state = data.get("state")
    names = {"ready": "allumée ✅", "standby": "en veille 💤", "unreachable": "injoignable ❌"}
    say(f"PS5 {config.ps5_host} : {names.get(str(state), state)}")
    for key in ("host_name", "system_version", "host_id", "running_app_name"):
        if data.get(key):
            say(f"  {key} : {data[key]}")
    return 0 if state in ("ready", "standby") else 1


async def cmd_wake(config: Config) -> int:
    from .sources import ps5_ensure_awake

    ok = await ps5_ensure_awake(config)
    say("PS5 prête ✅" if ok else "La PS5 ne répond pas ❌")
    return 0 if ok else 1


async def cmd_psn_account_id() -> int:
    from .psn import LOGIN_URL, fetch_account_id

    say("1) Ouvre ce lien dans ton navigateur et connecte-toi à ton compte PlayStation :\n")
    say(LOGIN_URL)
    say("\n2) Une fois connecté, la page affiche « redirect » : copie l'adresse complète")
    say("   de la barre d'adresse et colle-la ici.")
    url = ask("> ")
    try:
        account_id = await fetch_account_id(url)
    except Exception as exc:  # message clair pour l'utilisateur
        say(f"Échec : {exc}")
        return 1
    say("\nAjoute cette ligne dans .env :")
    env_line(f"PSN_ACCOUNT_ID={account_id}")
    return 0


async def cmd_register(config: Config, pin: str) -> int:
    from .sources import ps5_register

    if not config.psn_account_id:
        say("PSN_ACCOUNT_ID manquant dans .env (voir README).")
        return 1
    data = await ps5_register(config, pin)
    if not data.get("ok"):
        say(f"Échec de l'enregistrement : {data.get('error')}")
        return 1
    say(f"Enregistré auprès de « {data.get('nickname')} » ✅\nAjoute ces lignes dans .env :")
    env_line(f"PS5_REGIST_KEY={data['regist_key']}")
    env_line(f"PS5_RP_KEY={data['rp_key']}")
    return 0


async def cmd_test_session(config: Config, seconds: float, res: int, fps: int) -> int:
    """Jalon 1 : réveil + session + réception de vidéo/audio, sans navigateur."""
    from .h264 import AccessUnitFixer
    from .sources import Ps5Source, StreamSettings, ps5_ensure_awake

    log = logging.getLogger("passerelle.test")
    if not await ps5_ensure_awake(config):
        return 1
    source = Ps5Source(config)
    fixer = AccessUnitFixer()
    counters = {"video": 0, "video_bytes": 0, "idr": 0, "audio": 0, "connected": False, "quit": None}
    first_frame_at: list[float] = []
    t0 = time.monotonic()

    def on_video(sample: bytes, ts: int, lost: int) -> None:
        data, is_idr = fixer.process(sample)
        if data:
            counters["video"] += 1
            counters["video_bytes"] += len(data)
            counters["idr"] += int(is_idr)
            if not first_frame_at:
                first_frame_at.append(time.monotonic() - t0)

    def on_audio(frame: bytes, ts: int) -> None:
        counters["audio"] += 1

    def on_event(event: dict) -> None:
        if event.get("type") == "connected":
            counters["connected"] = True
        if event.get("type") in ("quit", "ended"):
            counters["quit"] = event

    source.on_video, source.on_audio, source.on_event = on_video, on_audio, on_event
    await source.start(StreamSettings(res, fps, 0))
    end = time.monotonic() + seconds
    while time.monotonic() < end and counters["quit"] is None:
        await asyncio.sleep(0.5)
    await source.stop()
    duration = seconds
    log.info("—— Bilan du test de session ——")
    log.info("Session ouverte : %s", "oui ✅" if counters["connected"] else "non ❌")
    if first_frame_at:
        log.info("Première image après %.2f s", first_frame_at[0])
    log.info("Images vidéo : %d (%.1f ips), dont %d IDR, débit moyen %.1f Mbit/s",
             counters["video"], counters["video"] / duration, counters["idr"],
             counters["video_bytes"] * 8 / duration / 1e6)
    if fixer.sps_info:
        log.info("Flux H.264 : profil %s, niveau %.1f (profile-level-id %s)", fixer.sps_info.profile_name,
                 fixer.sps_info.level_idc / 10, fixer.sps_info.profile_level_id)
    log.info("Trames audio Opus : %d", counters["audio"])
    if counters["quit"]:
        log.info("Fin : %s", counters["quit"])
    return 0 if counters["connected"] and counters["video"] > 0 else 1


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="python -m app", description="Passerelle PS5 Remote Play → WebRTC")
    sub = parser.add_subparsers(dest="cmd")
    sub.add_parser("serve")
    sub.add_parser("check")
    sub.add_parser("hash-password")
    sub.add_parser("totp-setup")
    sub.add_parser("discover")
    sub.add_parser("wake")
    sub.add_parser("psn-account-id")
    p_reg = sub.add_parser("register")
    p_reg.add_argument("--pin", required=True)
    p_test = sub.add_parser("test-session")
    p_test.add_argument("--seconds", type=float, default=10)
    p_test.add_argument("--res", type=int, default=720)
    p_test.add_argument("--fps", type=int, default=60)
    args = parser.parse_args(argv)

    config = Config.from_env()
    setup_logging(config.log_level)
    cmd = args.cmd or "serve"

    if cmd == "hash-password":
        return cmd_hash_password()
    if cmd == "totp-setup":
        return cmd_totp_setup()
    if cmd == "check":
        problems = config.check()
        for p in problems:
            say(f"❌ {p}")
        if not problems:
            say("✅ Configuration complète")
        return 1 if problems else 0
    if cmd == "discover":
        return asyncio.run(cmd_discover(config))
    if cmd == "wake":
        return asyncio.run(cmd_wake(config))
    if cmd == "psn-account-id":
        return asyncio.run(cmd_psn_account_id())
    if cmd == "register":
        return asyncio.run(cmd_register(config, args.pin))
    if cmd == "test-session":
        return asyncio.run(cmd_test_session(config, args.seconds, args.res, args.fps))

    problems = config.check()
    if problems:
        for p in problems:
            logging.error("Configuration : %s", p)
        return 1
    from .server import run

    run(config)
    return 0


if __name__ == "__main__":
    sys.exit(main())
