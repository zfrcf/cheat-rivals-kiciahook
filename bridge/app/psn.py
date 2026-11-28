"""Récupération de l'identifiant de compte PSN (PSN_ACCOUNT_ID), nécessaire à l'enregistrement.

Même procédure que le script `scripts/psn-account-id.py` de chiaki-ng : connexion
OAuth Sony dans ton navigateur, puis échange du code contre l'identifiant.
Les identifiants client ci-dessous sont ceux, publics, de l'application
Remote Play pour Windows (repris de chiaki-ng). Aucun mot de passe ne transite
par la passerelle.
"""
from __future__ import annotations

import base64
from urllib.parse import parse_qs, quote, urlparse

import aiohttp

CLIENT_ID = "ba495a24-818c-472b-b12d-ff231c1b5745"
CLIENT_SECRET = "mvaiZkRsAsI1IBkY"
REDIRECT = "https://remoteplay.dl.playstation.net/remoteplay/redirect"
LOGIN_URL = (
    "https://auth.api.sonyentertainmentnetwork.com/2.0/oauth/authorize?service_entity=urn:service-entity:psn"
    f"&response_type=code&client_id={CLIENT_ID}&redirect_uri={REDIRECT}&scope=psn:clientapp"
    "&request_locale=fr_FR&ui=pr&service_logo=ps&layout_type=popup&smcid=remoteplay&prompt=always"
    "&PlatformPrivacyWs1=minimal&"
)
TOKEN_URL = "https://auth.api.sonyentertainmentnetwork.com/2.0/oauth/token"


def code_from_redirect(url: str) -> str:
    query = parse_qs(urlparse(url.strip()).query)
    code = (query.get("code") or [""])[0]
    if not code:
        raise ValueError("l'URL collée ne contient pas de paramètre « code »")
    return code


def account_id_to_base64(user_id: int | str) -> str:
    return base64.b64encode(int(user_id).to_bytes(8, "little")).decode()


async def fetch_account_id(redirect_url: str) -> str:
    code = code_from_redirect(redirect_url)
    auth = aiohttp.BasicAuth(CLIENT_ID, CLIENT_SECRET)
    async with aiohttp.ClientSession() as http:
        body = f"grant_type=authorization_code&code={code}&redirect_uri={REDIRECT}&"
        async with http.post(TOKEN_URL, auth=auth, data=body.encode("ascii"),
                             headers={"Content-Type": "application/x-www-form-urlencoded"}) as r:
            if r.status != 200:
                raise RuntimeError(f"échec de l'obtention du jeton Sony (HTTP {r.status})")
            token = (await r.json()).get("access_token")
        if not token:
            raise RuntimeError("réponse Sony sans access_token")
        async with http.get(f"{TOKEN_URL}/{quote(token)}", auth=auth) as r:
            if r.status != 200:
                raise RuntimeError(f"échec de la lecture du compte (HTTP {r.status})")
            info = await r.json()
    if "user_id" not in info:
        raise RuntimeError("réponse Sony sans user_id")
    return account_id_to_base64(info["user_id"])
