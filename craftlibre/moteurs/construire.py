#!/usr/bin/env python3
"""Fabrique les moteurs Java de CraftLibre (OpenJDK pour Android).

Source : les paquets OpenJDK de Termux (compilés pour bionic, la libc d'Android), vérifiés
par SHA-256. jlink en tire une version réduite aux modules utiles à un serveur Minecraft.

Usage : construire.py <version 17|21|25> <arch arm64|x86_64> <dossier de sortie>
Il faut un JDK hôte de la même version majeure : variable JDK_<version> ou /usr/lib/jvm.
"""
import hashlib, json, os, pathlib, re, shutil, subprocess, sys, tempfile, urllib.request, zipfile

DEPOT = "https://packages.termux.dev/apt/termux-main"
ARCHS = {"arm64": "aarch64", "x86_64": "x86_64"}
DEPS = ["libc++", "libandroid-shmem", "libandroid-spawn", "libiconv", "zlib", "littlecms", "libjpeg-turbo"]
MODULES = [
    "java.se", "jdk.unsupported", "jdk.crypto.ec", "jdk.crypto.cryptoki", "jdk.zipfs", "jdk.management",
    "jdk.naming.dns", "jdk.httpserver", "jdk.charsets", "jdk.jfr", "jdk.net", "jdk.nio.mapmode",
    "jdk.incubator.vector", "jdk.security.auth", "jdk.dynalink", "jdk.jdwp.agent", "jdk.xml.dom",
    "jdk.management.agent", "jdk.sctp", "jdk.accessibility",
]

def lire(url):
    with urllib.request.urlopen(url, timeout=300) as r:
        return r.read()

def index(arch):
    paquets = {}
    for bloc in lire(f"{DEPOT}/dists/stable/main/binary-{arch}/Packages").decode().split("\n\n"):
        champs = dict(re.findall(r"^([\w-]+): (.*)$", bloc, re.M))
        if "Package" in champs:
            paquets[champs["Package"]] = champs
    return paquets

def extraire(paquets, nom, dossier):
    p = paquets[nom]
    data = lire(f"{DEPOT}/{p['Filename']}")
    if hashlib.sha256(data).hexdigest() != p["SHA256"]:
        sys.exit(f"empreinte incorrecte : {nom}")
    deb = dossier / f"{nom}.deb"
    deb.write_bytes(data)
    cible = dossier / nom
    subprocess.run(["dpkg-deb", "-x", deb, cible], check=True, stderr=subprocess.DEVNULL)
    return cible / "data/data/com.termux/files/usr", p["Version"]

# Bibliothèques présentes sur tout Android : les seules qu'un moteur a le droit de ne pas fournir.
SYSTEME = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so", "libOpenSLES.so"}

def verifier(image):
    """Chaque bibliothèque réclamée doit être fournie, sinon Java meurt au démarrage sur le téléphone."""
    fournies = {f.name for f in image.rglob("*.so*")} | SYSTEME
    manques = {}
    for f in [image / "bin/java", *image.rglob("*.so*")]:
        sortie = subprocess.run(["readelf", "-d", f], capture_output=True, text=True).stdout
        for lib in re.findall(r"NEEDED.*\[(.+?)\]", sortie):
            if lib not in fournies:
                manques.setdefault(lib, []).append(f.name)
    if manques:
        sys.exit(f"bibliothèques manquantes : {manques}")

def main():
    version, arch, sortie = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3])
    sortie.mkdir(parents=True, exist_ok=True)
    jdk = os.environ.get(f"JDK_{version}") or f"/usr/lib/jvm/java-{version}-openjdk-amd64"
    paquets = index(ARCHS[arch])
    with tempfile.TemporaryDirectory() as tmp:
        tmp = pathlib.Path(tmp)
        usr, v_jdk = extraire(paquets, f"openjdk-{version}", tmp)
        jmods = usr / f"lib/jvm/java-{version}-openjdk/jmods"
        # java.desktop (images des cartes et icônes) est livré à part par Termux.
        usr_x, _ = extraire(paquets, f"openjdk-{version}-x", tmp)
        shutil.copy(usr_x / f"lib/jvm/java-{version}-openjdk/jmods/java.desktop.jmod", jmods)
        presents = {f.stem for f in jmods.glob("*.jmod")}
        image = tmp / "image"
        subprocess.run([f"{jdk}/bin/jlink", "--module-path", jmods, "--add-modules",
                        ",".join(m for m in MODULES if m in presents), "--strip-java-debug-attributes",
                        "--no-header-files", "--no-man-pages", "--output", image], check=True)
        deps = image / "lib/deps"
        deps.mkdir()
        for nom in DEPS:
            lib, _ = extraire(paquets, nom, tmp)
            for so in (lib / "lib").glob("*.so*"):
                if so.exists():  # copie le contenu réel des liens (zip n'a pas de liens)
                    shutil.copy(so.resolve(), deps / so.name)
        ca, _ = extraire(paquets, "ca-certificates-java", tmp)
        magasin = next(p for p in ca.rglob("cacerts") if p.is_file())
        shutil.copy(magasin, image / "lib/security/cacerts")
        # Son, fenêtres et polices : rien de tout cela n'existe sur un serveur, et il faudrait X11.
        for inutile in ["libjsound.so", "libawt_xawt.so", "libsplashscreen.so", "libjawt.so", "libfontmanager.so"]:
            (image / "lib" / inutile).unlink(missing_ok=True)
        verifier(image)
        nom = f"java-{version}-{arch}.zip"
        taille = 0
        with zipfile.ZipFile(sortie / nom, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for f in sorted(image.rglob("*")):
                if f.is_file():
                    taille += f.stat().st_size
                    info = zipfile.ZipInfo(str(f.relative_to(image)), (2026, 1, 1, 0, 0, 0))
                    info.compress_type = zipfile.ZIP_DEFLATED
                    info.external_attr = 0o644 << 16
                    z.writestr(info, f.read_bytes())
    brut = (sortie / nom).read_bytes()
    fiche = {"fichier": nom, "version": int(version), "arch": arch, "openjdk": v_jdk,
             "taille": len(brut), "taille_installee": taille, "sha256": hashlib.sha256(brut).hexdigest()}
    (sortie / f"{nom}.json").write_text(json.dumps(fiche, indent=1))
    print(json.dumps(fiche))

main()
