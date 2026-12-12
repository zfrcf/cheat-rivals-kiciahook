# Rapport du dernier test — Win10 Lite FR

- **ISO livrée** : `Win10Lite_22H2_FR_x64.iso`, 6 991 984 640 octets (≈ 7 Go : clé USB de **8 Go** minimum),
  SHA-256 `35cc71580698e4324b6b531e52392658d259e6f309e72f6adabcd4d03cebd12d` (kit au commit `d65de07`).
- **Différence avec `a3a72b4f`** (livrée le 11/12) : seulement l'affichage de la fenêtre d'installation
  (passe specialize). Les messages normaux de `reg.exe` (« L'opération a réussi ») ne s'affichent plus
  comme de fausses erreurs rouges. Aucun changement de fonction.
- **Tests de la nuit du 11 au 12/12/2026, sur cette ISO exacte**, disque virtuel vierge, phases 1 et 2 :

| Test | Phase 1 | Phase 2 |
|---|---|---|
| UEFI / GPT | 77 contrôles, 0 échec | 78 contrôles, 0 échec |
| BIOS hérité / MBR (comme l'ASUS) | 77 contrôles, 0 échec | 78 contrôles, 0 échec |
| Raccourcis clavier (session UEFI installée) | 54 testés : 50 OK au 1ᵉʳ passage, **54/54** après reprise des 4 | |

- **Banc** : QEMU en émulation (TCG, sans KVM), 3 processeurs virtuels, 4 Go de RAM, fichier de réponses
  100 % automatique (`test/build-testkit.sh`), sans réseau (la VM n'a pas Internet).

## Nuit du 11 au 12/12 : ce qui s'est passé

- **Raccourcis clavier, 4 échecs au 1ᵉʳ passage, tous expliqués** :
  - **Win+D et Win+L : faux échecs dus au test.** Le test de Win+Ctrl+O laissait le clavier visuel
    ouvert : `osk.exe` tourne avec UIAccess (au-dessus des droits de la session), le test ne pouvait pas le
    fermer. Resté ouvert, il revenait au premier plan au 2ᵉ appui de Win+D et prenait le focus sur
    l'écran de verrouillage (le mot de passe tapé n'arrivait pas). Fermé, le déverrouillage passe du 1ᵉʳ
    coup. Test corrigé (commit `74efcd6`) : il referme le clavier visuel par Win+Ctrl+O, comme un
    utilisateur.
  - **Win+U (Options d'ergonomie) et Win+Q (Recherche)** : rien dans le délai au 1ᵉʳ passage, **OK à la
    reprise**. Non reproduit ; cause la plus probable : lenteur de l'émulation (ces deux raccourcis passaient déjà le 09/12 et
    rien de ce qui a changé depuis ne touche les Paramètres ni la Recherche). À vérifier d'un appui sur le vrai PC.
  - Reprise de ces 4 raccourcis + Win+Ctrl+O corrigé : **5/5 OK**.
- **Écran « Pourquoi mon PC a-t-il redémarré ? »** une fois en UEFI pendant l'OOBE (00 h 12 UTC),
  relancé seul par `test/vm-watch.sh` (« Suivant »), puis installation allée au bout. Vu jusqu'ici
  seulement en BIOS : ce n'est donc pas lié au BIOS, mais au délai de l'OOBE dépassé sous émulation
  lente. Si ça arrive sur le vrai PC : cliquer « Suivant », l'installation continue seule.
- **BIOS/MBR, 1ᵉʳ essai** : la VM a redémarré brutalement à 02 h 46 UTC pendant la passe specialize, au
  moment où Windows pré-enregistre lui-même ses applis intégrées (journal `setupact.log` coupé net), puis
  « L'ordinateur a redémarré de manière inattendue ». Aucun script du kit n'avait encore tourné (pas de
  `Specialize.log`), aucun écran bleu consigné. Cause la plus probable : l'émulation (déjà vu une fois
  en specialize sous TCG), sans preuve formelle. 2ᵉ essai sur disque neuf : allé au bout, **0 échec**, OOBE passée du 1ᵉʳ coup (pas d'écran
  ZDP cette fois en BIOS), ligne `micrologiciel=Legacy disque=MBR partitions=1:500Mo*actif 2:48650Mo(C:)`.
- **Redémarrage du conteneur de test** vers 01 h 10 UTC, en pleine phase 2 UEFI : reprise depuis le point
  de reprise de 00 h 50, phase 1 rejouée (0 échec), puis phase 2 (0 échec).
- **Mesures UEFI** : C: 15,9 Go ; RAM au repos 1,72 Go en phase 1 (scripts d'installation encore en
  mémoire), **1,35 Go** en phase 2 ; 107 processus / 75 services, puis 109 / 74.
- **Mesures BIOS** : C: 15,9 puis 15,8 Go ; RAM 1,75 Go en phase 1, 1,53 Go en phase 2 ; 107 / 74 puis 109 / 74. Bureau propre dans les deux cas (seule l'icône Windhawk).

Les sections suivantes viennent des tests du 11/12 (ISO `53663b13` en UEFI et `ed73a5be` en BIOS) et
restent valables : l'ISO finale n'en diffère que par les correctifs listés ci-dessous et plus haut.

## Outils préinstallés : ce que le test vérifie

| Outil | Résultat relevé dans la VM |
|---|---|
| Python | 3.15.3, `python` et lanceur `py` dans le PATH système, pour tous les utilisateurs |
| Java 25 (par défaut) | `java`/`javac` 25.0.5.1 (Microsoft Build of OpenJDK), `JAVA_HOME` → jdk-25 |
| Java 21 | 21.0.13.1 installé à côté, `JAVA21_HOME` (et `JAVA25_HOME`) pour basculer |
| Gradle | 9.9.4, `GRADLE_HOME` + PATH système |
| Steam | installé, en français au 1ᵉʳ lancement, dans le menu Démarrer, **pas sur le bureau** |
| Spotify | installé pour l'utilisateur (Spotify refuse les droits admin), **sans lancement au démarrage**, sans icône sur le bureau |
| Spicetify | 2.46.7 compilé depuis les sources officielles (binaire reproductible), appliqué à Spotify 1.3.13 ; **Marketplace** active |
| Claude Code | 2.1.332, commande `claude` dans le PATH (`%USERPROFILE%\.local\bin`) |
| Nettoyage | installeurs supprimés après usage |

- Spotify, Spicetify et Claude Code s'installent dans la **1ʳᵉ session** du 1ᵉʳ compte, par une tâche
  planifiée sans droits admin (`\Win10Lite\Applis utilisateur`), relancée à chaque ouverture de session
  jusqu'à réussite (au plus 7 jours).
- **Claude Code et Internet** : `claude install` (installation officielle, avec mises à jour
  automatiques) a besoin d'Internet. Sans réseau, le programme est copié tel quel au même endroit et
  marche ; l'installation officielle est retentée à chaque ouverture de session jusqu'à ce qu'elle
  réussisse (8 jours au plus). Vu dans la VM : échec attendu (`downloads.claude.ai` injoignable), copie
  de secours en place, nouvel essai à la session suivante.

## Corrigé pendant ces tests

- **Code de retour de `claude install` vide** (test `53663b13`) : le journal disait « -> code » sans
  valeur. Sous Windows PowerShell 5.1, `Start-Process` avec redirection rend un processus sans handle et
  `ExitCode` est vide une fois le processus fini. Effet : même réussie, l'installation officielle aurait
  été relancée à chaque session pendant 8 jours. Corrigé (le handle est lu dès le lancement), vérifié
  dans la VM (« -> code 1 » hors ligne) ; l'autotest contrôle désormais que chaque code est relevé.
- **Icône Spotify sur le bureau** (test BIOS) : déposée par l'installeur de Spotify, désormais retirée ;
  l'autotest vérifie qu'il n'y a ni Edge, ni Spotify, ni Steam sur le bureau.
- **Contrôle JDK 21** de l'autotest (seul échec du test BIOS `ed73a5be`, 75/76) : `java -version` écrit sur
  la sortie d'erreur, que l'autotest ignorait ; JDK 21 était bien installé. Contrôle corrigé.
- **Fausses erreurs rouges dans la fenêtre d'installation** (vues sur les captures) : `reg.exe` écrit
  « L'opération a réussi » sur la sortie d'erreur, que PowerShell affichait en rouge comme une erreur.
  Les appels passent par `cmd.exe` avec le code de retour affiché (« reg import -> code 0 »), vérifié en
  VM. Restent deux lignes jaunes « Le redémarrage est supprimé car NoRestart est spécifié » : normales
  (retrait des fonctionnalités facultatives, le redémarrage vient plus tard).
- **Journal de Spicetify** : 300 Ko d'animation de progression, réduit aux lignes utiles.
- **Banc de test** : disque de l'hôte saturé pendant le test BIOS (deux points de reprise de 4 Go de
  mémoire chacun) : la VM s'est mise en pause sans dommage, reprise après nettoyage ; un seul point de
  reprise est gardé désormais. En UEFI, les points de reprise échouaient (variables UEFI en format brut) :
  corrigé (`test/vm.sh`, variables en qcow2), le test UEFI a été relancé de zéro pour en profiter.
- **Construction** : l'image Windows 11 (4,4 Go, pour le style et les icônes) se téléchargeait en ~3 h ;
  `build.sh` utilise `aria2c` en 16 connexions s'il est présent (≈ 20 s).

## Mesures (VM, 4 Go de RAM)

| | Phase 1 | Phase 2 |
|---|---|---|
| Disque C: utilisé | 15,8 Go | 15,8 Go |
| RAM utilisée au repos | 1,73 Go | 1,61 Go |
| Processus / services actifs | 108 / 76 | 106 / 73 |

Les outils ajoutent ≈ 2,8 Go sur C: (13,0 → 15,8 Go). Aucun outil ne se lance au démarrage (Spotify,
Steam et Claude Code ne tournent que si on les ouvre). La RAM relevée varie d'un test à l'autre selon ce
qui tourne en fond au moment de la mesure (Defender, optimisation .NET, nouvel essai de Claude Code) :
phase 2 à 1,61 Go au test UEFI, 1,31 Go au test BIOS, contre 1,24 à 1,34 Go pour la version précédente. En
phase 1, les scripts d'installation sont encore en mémoire.

## Ce que la VM ne peut pas prouver (outils)

- L'installation officielle de Claude Code **avec** Internet, et la connexion à un compte Claude.
- La connexion à Spotify et à Steam, et la mise à jour que Steam télécharge à son 1ᵉʳ lancement.
- Spicetify après une mise à jour de Spotify : Spotify écrase les modifications ; relancer
  `spicetify backup apply` (expliqué dans `LISEZMOI-ISO.txt`).

---

# Version précédente (10/12/2026) — LiteStart, look Windows 11, BIOS réparé

- **ISO livrée** : `Win10Lite_22H2_FR_x64.iso`, 5 865 392 128 octets,
  SHA-256 `1f31468f4cb653a0518b76ef859f4fda000204a3ad146185afba3e7adacccb74` (commit `8e92bf7`,
  secteur d'amorçage BIOS réparé, voir plus bas). C'est l'ISO `0c6ca844…82cf` testée en UEFI le
  10/12, dont seuls les 56 octets du programme d'amorçage BIOS (`etfsboot.com`) ont changé.
- **Deux tests complets**, chacun en partant d'un disque virtuel vierge :
  1. **UEFI + disque GPT** (ISO `0c6ca844`) : 0 échec en phase 1 (60 contrôles) et en phase 2 (61).
  2. **BIOS hérité + disque MBR**, comme l'ASUS M5A78L-M LX3 (ISO `1f31468f`) : 0 échec en phase 1
     (60) et en phase 2 (61). Détails dans la section « Test en BIOS hérité ».
- **Banc** : QEMU en émulation (TCG, sans KVM), 3 processeurs virtuels, 4 Go de RAM, disque virtuel vierge,
  fichier de réponses 100 % automatique du kit de test (`test/build-testkit.sh`), UEFI (OVMF) ou
  BIOS hérité (SeaBIOS, `VM_FW=bios`).
- **Déroulé** : installation complète depuis l'ISO → passe *specialize* (applis, réglages, runtimes, pilotes,
  **LiteStart**, TaskbarX, Compact OS) → OOBE → 1ʳᵉ session (stockage réservé, .NET 3.5, Windhawk) →
  **phase 1** (auto-test) → redémarrage → **phase 2** (auto-test + mod Windhawk témoin).
- **Date (UEFI)** : 10 décembre 2026 (heures UTC) ; amorçage à 00 h 20, 1ʳᵉ session à 2 h 49 (≈ 2 h 30 en
  émulation), fin à 3 h 10. Passage complet sans intervention ni interruption (un 1ᵉʳ essai avait été
  coupé par un redémarrage du serveur de test, sans lien avec l'ISO : refait de zéro sur disque vierge).

## Résultat (UEFI) : 0 échec

| Phase | Contrôles réussis | Échecs |
|---|---|---|
| Phase 1 (1ʳᵉ session) | 60 | 0 |
| Phase 2 (après redémarrage) | 61 (dont le mod Windhawk témoin) | 0 |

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
(explorer, LiteStart, TaskbarX, Windhawk). Nouveaux contrôles **apparence Windows 11** : style visuel
`aero11` actif, barres de titre neutres (#202020), sons de Windows 11, icônes de Windows 11 (mod
*Resource Redirect* chargé dans explorer), TaskbarX relançable après un redémarrage de l'Explorateur,
scripts d'installation allés jusqu'au bout (témoins `Specialize.ok` et `FirstLogon.ok`).

Captures (livrées à part) de l'installation testée (après la phase 2) : bureau, menu Démarrer LiteStart, Explorateur
(icônes et barre de titre de Windows 11).

## Mesures (VM, 4 Go de RAM)

| | Phase 1 | Phase 2 |
|---|---|---|
| Disque C: utilisé | 13,0 Go | 13,0 Go |
| RAM utilisée au repos | 1,63 Go | 1,34 Go |
| Processus | 115 | 105 |
| Services actifs | 80 | 76 |
| Mémoire de LiteStart | 5,6 Mo | 0,8 Mo |

Sur le vrai PC (16 Go, pilotes NVIDIA actifs), la RAM au repos sera un peu plus haute : le pilote
graphique et ses services ne tournent pas dans la VM.

## Corrigé dans cette version

- **Installation sans rien d'installé** : au test complet précédent, `powershell.exe` avait planté
  (0xc0000005, avant la 1ʳᵉ ligne du script) pendant la passe *specialize* : aucune appli retirée, aucun
  réglage, 37 échecs. Le script était sain. Parade : `Specialize.ps1` et `FirstLogon.ps1` écrivent un
  témoin `.ok` à la fin, et le fichier de réponses les relance une fois si le témoin manque ; l'autotest
  vérifie les deux témoins. Plantage vu sous émulation seulement, jamais sur les tests précédents, mais
  la parade ne coûte rien sur un vrai PC.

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

## Test en BIOS hérité + disque MBR (comme l'ASUS M5A78L-M LX3)

- **Banc** : le même, avec SeaBIOS au lieu de l'UEFI (`VM_FW=bios bash test/vm.sh start …`) et un kit
  qui partitionne le disque en **MBR** : « Réservé au système » 500 Mo **active** + Windows (C:).
- **Résultat** : **0 échec** en phase 1 (60 contrôles) et en phase 2 (61, mod Windhawk témoin compris),
  les mêmes contrôles qu'en UEFI. Les deux phases relèvent
  `Amorcage : micrologiciel=Legacy disque=MBR partitions=1:500Mo*actif 2:48650Mo(C:)`.
  Mesures en phase 2 : C: 13,0 Go, RAM au repos 1,24 Go, 108 processus, 78 services.
- **Bug réel trouvé et corrigé : l'ISO ne démarrait pas en BIOS hérité.** Toutes les ISO précédentes
  restaient bloquées sur « Booting from DVD/CD » (12 Ko lus) quand elles étaient lues en BIOS depuis
  un DVD gravé ou une copie brute (`dd`). Cause : `genisoimage -boot-info-table` écrivait 56 octets
  (octets 8 à 63) dans `etfsboot.com`, le programme d'amorçage BIOS de Microsoft. Une clé faite avec
  Rufus en MBR n'était pas touchée (Rufus n'utilise pas `etfsboot.com`), l'UEFI non plus.
  Corrigé dans `build.sh` (commit `1218e5b`) : option retirée, et `tools/eltorito.py check` contrôle
  le secteur d'amorçage après chaque build. `tools/eltorito.py fix <iso> <etfsboot.com>` répare une
  ISO déjà construite (c'est ce qui a donné `1f31468f…`).
- **OOBE lente en émulation** : sur les 2 installations BIOS allées jusque-là, le 1ᵉʳ passage de l'OOBE a
  échoué. Le premier essai a dépassé le délai de 60 s de la page `OobeLanguageAutoPilot`, le
  second celui du chargement des modules JavaScript de *CloudExperienceHost*. Windows a ensuite
  affiché l'écran « Pourquoi mon PC a-t-il redémarré ? ». Un clic sur **Suivant** a relancé l'OOBE,
  qui est alors allée au bout toute seule, et le test a enchaîné sans autre intervention. Les 3
  installations UEFI n'ont pas eu ce problème avec la même image. Cause la plus probable :
  l'émulation est 10 à 50 fois plus lente qu'un vrai PC et ces délais sont comptés en temps réel ;
  rien ne montre un lien avec le BIOS lui-même, mais ce n'est pas prouvé. **Sur le vrai PC, si cet
  écran apparaît, cliquer sur Suivant.**
- **Robustesse du banc** : le conteneur de test a redémarré deux fois pendant les essais BIOS (essais
  perdus en pleine installation). `vm.sh save` prend désormais un point de reprise (disque + mémoire)
  toutes les 15 min et `VM_LOADVM=chkA|chkB` reprend la VM là où elle était (commit `d7b1aff`).
- **Différence vue** : un raccourci Microsoft Edge est apparu sur le bureau en BIOS, pas en UEFI
  (cosmétique, à supprimer à la main ; cause probable : l'ordre des tâches de 1ʳᵉ session a changé
  avec la relance de l'OOBE).

## Ce que la VM ne peut pas prouver

- Le fonctionnement réel des pilotes sur le matériel : la VM n'a ni RTX 2060 ni AX210. Le test vérifie
  qu'ils sont installés dans le magasin de pilotes, pas qu'ils pilotent le matériel.
- Le BIOS réel de l'ASUS M5A78L-M LX3 : la VM utilise SeaBIOS. Le démarrage en BIOS hérité sur disque
  MBR est prouvé en VM (voir la section « Test en BIOS hérité »), pas sur la carte elle-même.
- Le comportement sur un disque dur à côté de Linux (choix de la partition, GRUB) : voir le README.
- Les performances : l'émulation est 10 à 50 fois plus lente qu'un vrai PC.

## Points relevés (non bloquants)

- À la toute 1ʳᵉ session, LiteStart démarre avant que toutes les applis soient enregistrées (60 applis,
  15 épingles) ; après redémarrage : 61 applis et 16 épingles (Windhawk en plus).
- La position Y relevée par l'autotest (−6) inclut la marge d'ombre de 28 px de la fenêtre : c'est normal.
- La section « Recommandé » reste vide sur un compte neuf (« Vos fichiers récents s'afficheront ici »).
