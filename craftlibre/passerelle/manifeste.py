#!/usr/bin/env python3
"""Décrit les Geyser publiés : pour quels loaders et versions du jeu, avec leur empreinte."""
import hashlib, json, pathlib, sys
dossier, base = pathlib.Path(sys.argv[1]), sys.argv[2]
FICHIERS = [  # Geyser demande Java 21 : Paper 1.20.5 au minimum. Les versions mods ne visent que la 26.4.
    ("Geyser-Spigot.jar", ["paper", "purpur"], "1.20.5", "99"),
    ("Geyser-Fabric.jar", ["fabric"], "26.4", "26.4.99"),
    ("Geyser-NeoForge.jar", ["neoforge"], "26.4", "26.4.99"),
]
def fiche(nom, loaders, depuis, jusqua):
    d = (dossier / nom).read_bytes()
    return {"fichier": nom, "loaders": loaders, "depuis": depuis, "jusqua": jusqua, "taille": len(d), "sha256": hashlib.sha256(d).hexdigest()}
print(json.dumps({"base": base, "fichiers": [fiche(*f) for f in FICHIERS]}, indent=1))
