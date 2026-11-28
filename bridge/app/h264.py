"""Outils Annex-B H.264 pour le relais sans ré-encodage (passthrough)."""
from __future__ import annotations

from dataclasses import dataclass

NAL_SLICE = 1
NAL_IDR = 5
NAL_SEI = 6
NAL_SPS = 7
NAL_PPS = 8
NAL_AUD = 9

START = b"\x00\x00\x00\x01"


def split_nals(buf: bytes) -> list[bytes]:
    """Découpe un flux Annex-B en NAL (sans code de début, zéros de fin retirés)."""
    nals: list[bytes] = []
    i = buf.find(b"\x00\x00\x01")
    while i != -1:
        start = i + 3
        nxt = buf.find(b"\x00\x00\x01", start)
        end = len(buf) if nxt == -1 else nxt
        nal = buf[start:end].rstrip(b"\x00")
        if nal:
            nals.append(nal)
        i = nxt
    return nals


def nal_type(nal: bytes) -> int:
    return nal[0] & 0x1F


def join_nals(nals: list[bytes]) -> bytes:
    return b"".join(START + n for n in nals)


@dataclass
class SpsInfo:
    profile_idc: int
    constraint_flags: int
    level_idc: int

    @property
    def profile_name(self) -> str:
        return {66: "Baseline", 77: "Main", 88: "Extended", 100: "High", 110: "High10",
                122: "High422", 244: "High444"}.get(self.profile_idc, f"profil {self.profile_idc}")

    @property
    def profile_level_id(self) -> str:
        return f"{self.profile_idc:02x}{self.constraint_flags:02x}{self.level_idc:02x}"


def parse_sps(nal: bytes) -> SpsInfo | None:
    if len(nal) < 4 or nal_type(nal) != NAL_SPS:
        return None
    return SpsInfo(profile_idc=nal[1], constraint_flags=nal[2], level_idc=nal[3])


class AccessUnitFixer:
    """Prépare chaque échantillon vidéo de la PS5 pour WebRTC.

    - chiaki-ng livre l'entête SPS/PPS comme un échantillon séparé : on le garde
      en mémoire et on le ré-injecte devant chaque IDR (un décodeur WebRTC qui
      rejoint en cours de route a besoin de SPS/PPS + IDR dans la même trame) ;
    - les zéros de bourrage sont retirés ;
    - les trames sont retenues tant qu'aucune IDR n'a été vue (sinon le
      navigateur décode des références absentes et affiche du gris).
    """

    def __init__(self) -> None:
        self.sps: bytes | None = None
        self.pps: bytes | None = None
        self.sps_info: SpsInfo | None = None
        self.seen_idr = False

    def reset_for_new_peer(self) -> None:
        self.seen_idr = False

    def process(self, sample: bytes) -> tuple[bytes | None, bool]:
        """Retourne (unité d'accès Annex-B prête à envoyer ou None, est_idr)."""
        nals = split_nals(sample)
        if not nals:
            return None, False
        has_slice = False
        is_idr = False
        has_sps = has_pps = False
        kept: list[bytes] = []
        for nal in nals:
            t = nal_type(nal)
            if t == NAL_SPS:
                self.sps = nal
                self.sps_info = parse_sps(nal) or self.sps_info
                has_sps = True
            elif t == NAL_PPS:
                self.pps = nal
                has_pps = True
            elif t == NAL_IDR:
                is_idr = True
                has_slice = True
            elif t == NAL_SLICE:
                has_slice = True
            if t != NAL_AUD:
                kept.append(nal)
        if not has_slice:
            # Échantillon « entête seule » : mémorisé, pas envoyé.
            return None, False
        if is_idr:
            prefix: list[bytes] = []
            if not has_sps and self.sps:
                prefix.append(self.sps)
            if not has_pps and self.pps:
                prefix.append(self.pps)
            kept = prefix + kept
            self.seen_idr = True
        if not self.seen_idr:
            return None, False
        return join_nals(kept), is_idr
