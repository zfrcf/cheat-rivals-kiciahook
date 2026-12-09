# Rapport du dernier test — Win10 Lite FR

- **ISO testée** : `Win10Lite_22H2_FR_x64.iso`, 5 840 005 120 octets,
  SHA-256 `fabe47a19efaa2efcc5fb90275b669091ff205693b6247276ba9226edd3c583f` (commit `0530d55`).
- **Banc** : QEMU en émulation (TCG, sans KVM), UEFI, 3 processeurs virtuels, 4 Go de RAM, disque virtuel vierge,
  fichier de réponses 100 % automatique du kit de test (`test/build-testkit.sh`).
- **Déroulé** : installation complète depuis l'ISO → passe *specialize* (applis, réglages, runtimes, pilotes,
  **LiteStart**, TaskbarX, Compact OS) → OOBE → 1ʳᵉ session (stockage réservé, .NET 3.5, Windhawk) →
  **phase 1** (auto-test) → redémarrage → **phase 2** (auto-test + mod Windhawk témoin).
- **Date** : 9 décembre 2026 ; amorçage à 13 h 09, 1ʳᵉ session à 15 h 56 (≈ 2 h 50 en émulation), fin à 16 h 21.

## Résultat : 0 échec

| Phase | Contrôles réussis | Échecs |
|---|---|---|
| Phase 1 (1ʳᵉ session) | 54 | 0 |
| Phase 2 (après redémarrage) | 55 (dont le mod Windhawk témoin) | 0 |

Contrôles couverts : build 19045, applis inutiles retirées, Cortana absente et coupée, recherche Bing,
Copilot (machine, utilisateur, Edge), applis sponsorisées, Actualités/Météo, pas de bascule vers
Windows 11, DiagTrack, OneDrive, fichier hosts intact, Internet Explorer retiré, thème sombre, TaskbarX,
**menu Démarrer LiteStart** (lancé à l'ouverture de session avec droits élevés, applis listées, touche
Windows captée, menu qui **s'ouvre, reste ouvert 12 s et se ferme** à la touche Windows, bouton
Démarrer centré épinglé), Open-Shell absent, bouton Démarrer d'origine masqué, **.NET 3.5 activé**,
Visual C++ 2005 → 2022 (x86 + x64), DirectX 9 et **DirectX 11** (d3d11, dxgi, D3DX11, D3DCompiler 43),
pilotes NVIDIA (affichage, audio HDMI, USB-C), Intel AX210 Wi-Fi et Bluetooth présents dans le magasin
de pilotes, PhysX, Microsoft Store, hibernation coupée, **Compact OS**, **stockage réservé désactivé**,
SysMain actif, fond d'écran, Windhawk installé et lancé, **moteur Windhawk injecté dans explorer.exe**,
**mod témoin chargé et fonction interceptée** (`hook=OK`), aucun plantage
(explorer, LiteStart, TaskbarX, Windhawk).

Captures : menu à la 1ʳᵉ session (phase 1), menu après redémarrage (phase 2), bureau final.

## Mesures (VM, 4 Go de RAM)

| | Phase 1 | Phase 2 |
|---|---|---|
| Disque C: utilisé | 12,9 Go | 12,9 Go |
| RAM utilisée au repos | 1,73 Go | 1,20 Go |
| Processus | 112 | 102 |
| Services actifs | 78 | 77 |
| Mémoire de LiteStart | 4,5 Mo | 2,7 Mo |

Sur le vrai PC (16 Go, pilotes NVIDIA actifs), la RAM au repos sera un peu plus haute : le pilote
graphique et ses services ne tournent pas dans la VM.

## Corrigé depuis la v1 (Open-Shell → LiteStart)

- **Menu Démarrer** : Open-Shell est remplacé par **LiteStart** (`startmenu/LiteStart.cpp`), un menu
  maison façon Windows 11 (C++, Direct2D) : recherche, épingles, toutes les applications, recommandé,
  compte et alimentation, animation à l'ouverture.
- **Menu refermé au 1ᵉʳ appui juste après l'ouverture de session** (1 échec par phase aux deux tests
  complets précédents ; le 2ᵉ appui marchait). Reproduit en 15 min sans réinstaller (VM installée, exe
  remplacé, test lancé 5 min après un redémarrage). Corrigé et vérifié par cette reproduction puis par
  ce test complet :
  - l'appui sur Windows est retenu dans le crochet clavier jusqu'au relâchement : Windows ne voit
    jamais un appui seul (raccourcis Windows + touche rejoués ; Win+R et Win+E vérifiés) ;
  - le chemin du crochet est verrouillé en mémoire vive et le crochet est reposé toutes les 15 s ;
  - si la fenêtre d'avant reprend le premier plan dans les 2,5 s, le menu le reprend au lieu de se fermer.
- **Preuve d'un défaut latent de l'ancienne version** : un crochet ralenti exprès à 1,5 s laissait passer
  l'appui seul à Windows (ouverture de la fenêtre « Recherche ») ; la nouvelle version ne laisse rien passer.
- **Barre des tâches** : seul Démarrer est épinglé ; un commentaire XML dans `TaskbarPinList` empêchait
  la pose des épingles (Windows gardait les siennes).
- **Autotest** : faux échec corrigé (en PowerShell, `$null` passé à un paramètre `string` de P/Invoke
  devient `""`, donc `FindWindow` ne trouvait rien).

## Raccourcis clavier de Windows : 54 testés, 54 OK

Banc : VM installée, LiteStart à jour, agent `test/raccourcis/k.ps1` dans la VM qui demande chaque
touche à l'hôte (`host.py`, QEMU `sendkey`) puis vérifie le résultat (fenêtre ouverte, premier plan,
presse-papiers, position des fenêtres, comparaison d'écran pour les panneaux sans fenêtre). Lancé en
début de session, comme un utilisateur. Une 2ᵉ passe sans LiteStart sert de référence.

- **Menu Démarrer** : Windows seul, 2ᵉ appui, Ctrl+Échap, Windows+1 ouvrent/ferment LiteStart ; le menu
  d'origine et la recherche ne s'ouvrent jamais en plus.
- **Raccourcis système** : Windows+R, E, I, Pause, U, X, A, S, Q, Tab, P, K, V, point (emoji), H (dictée),
  T, B, 2, Maj+S, Ctrl+O (clavier visuel), Ctrl+Entrée (Narrateur), + / Échap (Loupe),
  Ctrl+Maj+Échap, Ctrl+Alt+Suppr, Windows+L (verrouillage puis déverrouillage).
- **Captures** : Impr. écran, Alt+Impr. écran, Windows+Impr. écran (fichier dans Images\Captures d'écran).
- **Fenêtres** : Windows+D, M / Maj+M, Début, Gauche, Droite, Haut, Bas, Maj+Haut, Alt+Tab, Alt+Espace,
  Alt+F4, bureaux virtuels (Windows+Ctrl+D / Gauche / Droite / F4).
- **Édition** : Ctrl+A, C, X, V, Z, F, S (Bloc-notes) ; Explorateur Ctrl+Maj+N, Ctrl+N, Alt+Haut.
- **Fonctions retirées volontairement** (Cortana, Hub de commentaires, Assistance rapide, Windows Ink,
  Game Bar) : Windows+C, F, Ctrl+Q, W, G n'ouvrent rien, sans erreur.

Corrigé pendant ce test : l'ancien crochet de LiteStart retenait l'appui sur Windows puis le rejouait, ce
qui cassait Windows+Q. Désormais l'appui passe tel quel à Windows ; seul le relâchement d'un appui *seul*
est remplacé par une touche neutre, ce qui ouvre LiteStart sans le menu d'origine. Piège prouvé en VM :
une touche injectée depuis le crochet est traitée **avant** l'événement en cours, d'où ce choix.

## Apparence Windows 11 dans les applications

- **Style visuel de Windows 11** (`aero11.msstyles`, le `aero.msstyles` signé de Windows 11 24H2, accepté
  tel quel par Windows 10) : boutons, champs de saisie, cases, onglets, barres de défilement arrondis dans
  toutes les applications classiques (Explorateur, Panneau de configuration, boîtes de dialogue, Bloc-notes…).
- **Icônes de Windows 11** partout (dossiers, lecteurs, Panneau de configuration, boîtes « Enregistrer
  sous ») via le mod Windhawk *Resource Redirect* : en mémoire seulement, aucun fichier système modifié.
  Corrigé : Windhawk lit les réglages Include/Architecture d'un mod en texte séparé par « | » ; écrits en
  liste multi-chaînes, le mod ne se chargeait nulle part. Chargé ensuite dans 17 processus, explorer
  compris, sans coût mémoire mesurable.
- **Barres de titre** : avec ce style, Windows 10 les peint toutes avec la couleur d'accent (bleu) et la
  remet à chaque ouverture de session. LiteStart les remet en **gris foncé** (#202020, gris clair en mode
  clair) comme sous Windows 11, et laisse l'accent si « Afficher la couleur d'accentuation sur les barres
  de titre » est coché. Vérifié : bleu forcé → gris en moins de 8 s.
- **Barre des tâches robuste** : si l'Explorateur redémarre, TaskbarX ne recentrait plus la barre et le
  bouton Démarrer de Windows 10 réapparaissait ; LiteStart relance désormais TaskbarX (tâche
  `\Win10Lite\TaskbarX`, sans droits admin). Vérifié en VM.
- **Ruban de l'Explorateur** replié par défaut (plus proche de la barre de commandes de Windows 11).
- **Limites honnêtes** : pas de coins arrondis ni d'effet Mica sur les fenêtres (gérés par le DWM de
  Windows 11 seulement) ; les applis modernes (Paramètres, Store, Calculatrice…) gardent leur dessin
  Windows 10 ; barre de titre inactive en gris clair ; le ruban reste un ruban.

## Ce que la VM ne peut pas prouver

- Le fonctionnement réel des pilotes sur le matériel : la VM n'a ni RTX 2060 ni AX210. Le test vérifie
  qu'ils sont installés dans le magasin de pilotes, pas qu'ils pilotent le matériel.
- Le démarrage en BIOS hérité (MBR) de l'ASUS M5A78L-M LX3 : la VM démarre en UEFI. L'ISO est bien
  amorçable en BIOS et en UEFI.
- Le comportement sur un disque dur à côté de Linux (choix de la partition, GRUB) : voir le README.
- Les performances : l'émulation est 10 à 50 fois plus lente qu'un vrai PC.

## Points relevés (non bloquants)

- À la toute 1ʳᵉ session, LiteStart démarre avant que toutes les applis soient enregistrées (48 applis
  au lancement) ; sa liste se rafraîchit menu fermé, d'où 15 épingles à la 1ʳᵉ ouverture et 16 après
  redémarrage (Windhawk en plus).
- La position Y relevée par l'autotest (−6) inclut la marge d'ombre de 28 px de la fenêtre : c'est normal.
- La section « Recommandé » reste vide sur un compte neuf (« Vos fichiers récents s'afficheront ici »).
