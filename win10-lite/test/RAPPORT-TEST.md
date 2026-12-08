# Rapport du dernier test — Win10 Lite FR

- **ISO testée** : `Win10Lite_22H2_FR_x64.iso`, 5 855 029 248 octets,
  SHA-256 `2b1bb228382741b42fe567590f747b10f524963c353b3e8c929ceb0d50312cd1` (commit `b4fd86f`).
- **Banc** : QEMU en émulation (TCG, sans KVM), UEFI, 3 processeurs virtuels, 4 Go de RAM, disque virtuel vierge,
  fichier de réponses 100 % automatique du kit de test (`test/build-testkit.sh`).
- **Déroulé** : installation complète depuis l'ISO → passe *specialize* (applis, réglages, runtimes, pilotes,
  Open-Shell, TaskbarX, Compact OS) → OOBE → 1ʳᵉ session (stockage réservé, .NET 3.5, Windhawk) →
  **phase 1** (auto-test) → redémarrage → **phase 2** (auto-test + mod Windhawk témoin).
- **Date** : 8 décembre 2026, environ 2 h de l'amorçage à la 1ʳᵉ session en émulation.

## Résultat : 0 échec

| Phase | Contrôles réussis | Échecs |
|---|---|---|
| Phase 1 (1ʳᵉ session) | 51 | 0 |
| Phase 2 (après redémarrage) | 52 (dont le mod Windhawk témoin) | 0 |

Contrôles couverts : build 19045, applis inutiles retirées, Cortana absente et coupée, recherche Bing,
Copilot (machine, utilisateur, Edge), applis sponsorisées, Actualités/Météo, pas de bascule vers
Windows 11, DiagTrack, OneDrive, fichier hosts intact, Internet Explorer retiré, thème sombre, TaskbarX,
Open-Shell + skin « Win10 Lite 11 » centré, bouton Démarrer d'origine masqué, **.NET 3.5 activé**,
Visual C++ 2005 → 2022 (x86 + x64), DirectX 9 et **DirectX 11** (d3d11, dxgi, D3DX11, D3DCompiler 43),
pilotes NVIDIA (affichage, audio HDMI, USB-C), Intel AX210 Wi-Fi et Bluetooth présents dans le magasin
de pilotes, PhysX, Microsoft Store, hibernation coupée, **Compact OS**, **stockage réservé désactivé**,
SysMain actif, fond d'écran, Windhawk installé et lancé, **moteur Windhawk injecté dans explorer.exe**,
**mod témoin chargé et fonction interceptée** (`hook=OK`), aucun plantage.

## Mesures (VM, 4 Go de RAM)

| | Phase 1 | Phase 2 |
|---|---|---|
| Disque C: utilisé | 13,0 Go | 12,9 Go |
| RAM utilisée au repos | 1,68 Go | 1,56 Go |
| Processus | 114 | 100 |
| Services actifs | 79 | 75 |

Sur le vrai PC (16 Go, pilotes NVIDIA actifs), la RAM au repos sera un peu plus haute : le pilote
graphique et ses services ne tournent pas dans la VM.

## Corrigé par ce test (par rapport à l'ISO précédente)

L'ISO précédente échouait sur 3 contrôles : .NET 3.5, Internet Explorer et stockage réservé.
**Cause** : .NET 3.5, activé pendant l'installation, se finalisait au redémarrage suivant, pendant la
création des comptes (OOBE). Cette finalisation échouait (`0x800f0922`) et Windows annulait alors toutes
les modifications en attente, dont le retrait d'IE. En plus, l'OOBE réactivait le stockage réservé.
**Correctif** : .NET 3.5 et le stockage réservé sont réglés à la 1ʳᵉ session (`FirstLogon.ps1`), et
`ShippedWithReserves=0` est posé dans `machine.reg`.

## Ce que la VM ne peut pas prouver

- Le fonctionnement réel des pilotes sur le matériel : la VM n'a ni RTX 2060 ni AX210. Le test vérifie
  qu'ils sont installés dans le magasin de pilotes, pas qu'ils pilotent le matériel.
- Le démarrage en BIOS hérité (MBR) de l'ASUS M5A78L-M LX3 : la VM démarre en UEFI. L'ISO est bien
  amorçable en BIOS et en UEFI.
- Le comportement sur un disque dur à côté de Linux (choix de la partition, GRUB) : voir le README.
- Les performances : l'émulation est 10 à 50 fois plus lente qu'un vrai PC.

## Point visuel relevé (non bloquant)

La colonne gauche du menu Démarrer est vide sur un compte neuf. Elle ne se remplit pas non plus à
l'usage, car le suivi local des programmes lancés est coupé (`Start_TrackProgs=0`). On peut épingler
ses applis à la main (clic droit → « Épingler au menu Démarrer »).
