# Win10 Lite FR — Windows 10 22H2 allégé, look Windows 11, compatible Windhawk

ISO d'installation **Windows 10 22H2 (build 19045.3803) en français**, construite à partir des fichiers
**officiels Microsoft** (catalogue public de l'outil de création de média, empreinte SHA1 vérifiée),
allégée, avec une interface inspirée de Windows 11, sans Cortana ni IA, et Windhawk préinstallé.

## Ce que fait l'ISO

| Domaine | Contenu |
|---|---|
| Éditions | Famille, Famille Langue unique, Professionnel (les autres sont retirées) |
| Retiré | Cortana, Copilot, Actualités/Météo, Xbox (appli), Skype, Courrier/Calendrier, Cartes, Solitaire, Office Hub, OneNote, Contacts, Mobile connecté, Groove, Paint 3D, 3D Viewer, Réalité mixte, Hub de commentaires, Astuces, Wallet, OneDrive, Internet Explorer, Assistance rapide, Enregistreur d'actions, PowerShell 2.0 |
| Désactivé | Publicités et suggestions, applis installées en douce, recherche Bing dans Démarrer, télémétrie (minimum autorisé par l'édition), historique d'activité, ID publicitaire, Copilot/IA dans Windows **et** Edge, services DiagTrack/dmwappush/RetailDemo/Maps, tâches planifiées de télémétrie, **bascule forcée vers Windows 11** |
| Look Windows 11 | Thème sombre (appliqué à chaque nouveau compte), fond d'écran original « bloom », barre des tâches **centrée, bouton Démarrer en premier** puis les applis ouvertes, comme sous Windows 11 (icône originale ; bouton d'origine masqué par TaskbarX ; l'Explorateur n'est pas épinglé d'office car Windows 10 le forcerait devant Démarrer, Edge s'épingle seul après Démarrer comme sous Windows 11 : clic droit → « Détacher » pour le retirer), **bureau épuré** (ni corbeille ni raccourci Edge, Steam ou Spotify ; la corbeille reste dans l'Explorateur, la réafficher : Paramètres → Personnalisation → Thèmes → Paramètres des icônes du bureau), menu Démarrer maison **LiteStart** façon Windows 11 (voir plus bas), Explorateur ouvert sur « Ce PC », extensions visibles |
| Toutes les applis fonctionnent | **.NET Framework 3.5** (sources du support officiel), **Visual C++ 2005 → 2022** (x86 + x64), **DirectX 12/11 natifs + DirectX 9/10/11 « juin 2010 »** (d3dx9, d3dx11, XInput, XAudio) et **PhysX** préinstallés ; Microsoft Store, App Installer (winget), WordPad, Paint et codecs conservés |
| Plus de stockage | **Compact OS** (système compressé, 2 à 4 Go), pas de fichier d'hibernation, pas de stockage réservé (~7 Go), installeurs supprimés après usage, Assistant de stockage actif |
| Pilotes (PC cible) | **NVIDIA 621.47 DCH** (RTX 2060 : affichage, audio HDMI/DP, USB-C ; sans télémétrie ni NVIDIA App — le panneau NVIDIA arrive par le Store), **Intel Wi-Fi 6E AX210 24.70.0.3**, **Intel Bluetooth 24.80.0.2**. Pack `Drivers\drivers.wim` hors install.esd, installé par `pnputil` pendant l'installation. Chipset AMD 760G/SB710, Realtek ALC887 et Atheros QCA8171 : pilotes intégrés à Windows, mis à jour par Windows Update |
| Plus de RAM | Windows Insider, Fax, suivi des liens distribués et Cartes hors ligne désactivés (SysMain **conservé** : sur disque dur il accélère l'ouverture des applis et n'occupe que de la mémoire cache libérable), indexation Windows Search en manuel, Edge sans démarrage anticipé ni arrière-plan, pas d'enregistrement vidéo de jeu en tâche de fond |
| Double démarrage Linux | Horloge matérielle lue en **UTC** comme sous Linux (plus de décalage d'1 h à chaque changement de système). Côté Linux, `timedatectl` doit afficher « RTC in local TZ: no » (sinon `sudo timedatectl set-local-rtc 0`). Pas de démarrage rapide (hibernation coupée) : la partition Windows reste lisible proprement depuis Linux |
| Outils de développement | **Python 3.15** (`python` et lanceur `py`, PATH système), **Java 25** par défaut (`java`, `javac`, `JAVA_HOME`) + **Java 21** (`JAVA21_HOME` ; `JAVA25_HOME` aussi défini) — Microsoft Build of OpenJDK, **Gradle 9.9** (`gradle`, `GRADLE_HOME`), **Claude Code** (`claude` dans `%USERPROFILE%\.local\bin` ; l'installation native officielle, qui apporte les mises à jour automatiques, a besoin d'Internet : sans réseau à la 1ʳᵉ session, une copie qui marche est posée et `claude install` est refait seul à chaque ouverture de session pendant 7 jours, sinon le lancer soi-même ; sans Git for Windows il utilise PowerShell, Git s'ajoute avec `winget install Git.Git`) |
| Applis | **Steam** (pour tous les comptes, en français, pas d'icône sur le bureau ; le client se met à jour au 1ᵉʳ lancement), **Spotify** + **Spicetify** et son **Marketplace** (thèmes et extensions depuis Spotify ; Spotify ne se lance pas au démarrage de Windows, réactivable dans ses paramètres, et n'a pas d'icône sur le bureau) |
| Windhawk | Installé à la 1ʳᵉ session, démarré en icône de notification, **fichier hosts intact** (le serveur de symboles `msdl.microsoft.com` dont dépendent les mods reste joignable), explorer/Start/ShellExperienceHost non modifiés |
| Conservé | Windows Update, Microsoft Store, Edge, Defender, Photos, Calculatrice, Capture d'écran, Pense-bêtes, Films & TV, Xbox Game Bar et composants Xbox nécessaires aux jeux |

L'installation reste **interactive sur les points sensibles** : clé/édition, **choix du disque** (aucun
effacement automatique) et nom du compte local. Tout le reste est automatique.

## Installer

1. Copier l'ISO sur une clé USB **de 8 Go minimum** (l'ISO fait ~7 Go) avec [Rufus](https://rufus.ie) ou [Ventoy](https://ventoy.net).
   Carte mère ASUS M5A78L-M LX3 (BIOS AMI, sans UEFI) : dans Rufus, choisir **MBR / BIOS (ou UEFI-CSM)**.
   **Laisser la clé branchée** jusqu'au bureau : pilotes, outils et applis sont lus dessus pendant l'installation.
   ⚠️ **Disque unique avec Linux** : à l'étape « Où installer Windows ? », ne supprimez/formatez QUE la partition
   prévue pour Windows (réduire la partition ext4 au préalable depuis Linux avec GParted, après sauvegarde).
   Windows remplacera le chargeur GRUB : le réinstaller ensuite depuis une clé Linux pour garder le double démarrage.
   En démarrage BIOS, Windows exige un disque **MBR** : vérifier sous Linux avec `sudo parted -l` (« Partition Table: msdos »).
   Si c'est « gpt », Windows refusera ce disque sans effacement complet : sauvegarder avant toute conversion.
   Un DVD gravé ou une copie brute (`dd`) démarre aussi en BIOS depuis l'ISO `1f31468f…` (les ISO antérieures au
   commit `1218e5b` restaient bloquées sur « Booting from DVD/CD » ; une clé Rufus n'était pas touchée).
2. Démarrer dessus, choisir l'édition correspondant à **votre licence** (aucune activation n'est incluse).
   Si l'écran « Pourquoi mon PC a-t-il redémarré ? » apparaît avant la 1ʳᵉ session, cliquer sur **Suivant** :
   l'accueil de Windows reprend et va au bout (vu seulement dans la VM d'émulation, très lente, en BIOS).
3. Le menu Démarrer LiteStart, TaskbarX et les runtimes s'installent pendant l'installation de Windows ; à la
   première session, le stockage réservé est coupé, .NET Framework 3.5 s'active (quelques minutes), Windhawk
   s'installe (hors ligne), puis Spotify + Spicetify et Claude Code s'installent **pour ce premier compte**, sans
   droits administrateur (Spotify et Spicetify les refusent). Python, Java, Gradle et Steam sont déjà là
   (installés pendant l'installation de Windows, pour tous les comptes).
4. Vérification : `powershell -ExecutionPolicy Bypass -File C:\Windows\Setup\Scripts\SelfTest.ps1`
   (rapport dans `C:\Windows\Setup\Scripts\SelfTest-manuel.txt`).

## Reconstruire l'ISO (Linux)

```bash
sudo apt install wimtools genisoimage python3-pil python3-numpy mtools dosfstools p7zip-full cabextract xz-utils \
                 zip git golang nodejs aria2   # + pnpm (corepack enable) : Spicetify est compilé depuis ses sources
./build.sh /chemin/travail      # ~30 Go libres, 40-90 min ; sortie : out/Win10Lite_22H2_FR_x64.iso (~7 Go)
```

Tout est paramétrable sans toucher aux scripts : `config/appx-remove.txt` (applis retirées),
`config/capabilities-remove.txt`, `payload/Scripts/machine.reg` et `defaultuser.reg` (réglages),
`payload/Scripts/taskbarx-args.txt` (barre des tâches). Les téléchargements sont épinglés par empreinte
dans `downloads.lock` (avec `aria2`, 16 connexions en parallèle : l'image Windows 11 de 4,4 Go
arrive en moins d'une minute au lieu de ~3 h avec `curl`). Le pack de pilotes est allégé puis contrôlé par `drivers/inf-files.py` : le build
s'arrête si un fichier déclaré dans un `.inf` manque (sinon `pnputil` refuserait le paquet entier).
Les outils et applis vont dans le dossier `Apps` du support, **hors install.esd** (qui frôle déjà la limite FAT32
de 4 Gio). Spotify et Steam n'ont pas d'adresse de téléchargement versionnée : quand ils publient une nouvelle
version, le build s'arrête sur l'empreinte ; reprendre la nouvelle dans les manifestes winget
(`microsoft/winget-pkgs`, dossiers `manifests/s/Spotify/Spotify` et `manifests/v/Valve/Steam`).
Spicetify et son Marketplace sont compilés depuis leurs sources officielles (version et commit épinglés,
même recette que leur publication officielle) par `tools/build-spicetify.sh` : le binaire obtenu est identique
d'un build à l'autre, mais n'est pas signé par ses auteurs.

## Menu Démarrer LiteStart

Écrit pour ce projet (`startmenu/LiteStart.cpp`, C++ natif Direct2D/DirectWrite, ~500 Ko, ~1 Mo de RAM au
repos), compilé pendant le build avec LLVM-MinGW. Il reprend la disposition du menu Windows 11 :

- **centré au-dessus de la barre**, sombre, coins arrondis, ombre douce, animation d'ouverture ;
  s'ouvre sur l'écran où se trouve la souris (adapté à 2 écrans et à la mise à l'échelle) ;
- **recherche** en haut (tapez directement) : applications, ~25 pages de Paramètres en français
  (« wifi », « son », « écran »…), et recherche dans vos fichiers ; Entrée lance le premier résultat ;
- **Épinglé** (grille de 18 applis, plusieurs pages à la molette) ; clic droit : épingler, désépingler,
  déplacer au début ; **Toutes les applications** (liste alphabétique avec lettres) ;
- **Recommandé** : vos 6 derniers fichiers ouverts ; en bas : compte (paramètres, verrouiller, se
  déconnecter), Explorateur, Paramètres, Alimentation (veille, arrêter, redémarrer).

La touche **Windows** seule et **Ctrl+Échap** l'ouvrent ; les raccourcis Windows+lettre restent
intacts. Il démarre à chaque session par la tâche planifiée `Win10Lite\LiteStart` (droits élevés,
pour capter la touche Windows même quand une fenêtre administrateur a le focus) ; les applications
qu'il lance passent par l'Explorateur et s'ouvrent donc **sans** droits administrateur. Épingles :
`%APPDATA%\LiteStart\epingles.txt`. Arrêter LiteStart (`LiteStart.exe -quit`) rend le menu d'origine.

## Si Defender bloque un mod Windhawk

Faux positif occasionnel sur les mods compilés localement. Aucune exclusion n'est ajoutée par défaut
(sécurité). Si besoin : Sécurité Windows → Protection contre les virus → Exclusions → ajouter
`C:\ProgramData\Windhawk`.

## Mods Windhawk conseillés (compatibles Windows 10)

La plupart des mods « Windows 11 … Styler » ne fonctionnent **que** sous Windows 11. Sous Windows 10 :
*Taskbar Volume Control*, *Middle click to close on the taskbar*, *Taskbar Clock Customization*,
*Cycle taskbar buttons with mouse wheel*, *Classic Taskbar and Start Menu Properties*.

## Limites (à connaître)

- **Sécurité** : Windows 10 n'a plus de mises à jour de sécurité grand public depuis octobre 2025
  (programme ESU grand public terminé le 13/10/2026). Pour un poste exposé à Internet, c'est le principal risque.
- Le « look Windows 11 » est une approximation : pas de coins arrondis ni de Mica sur les fenêtres
  (impossible sous le moteur graphique de Windows 10). Le menu Démarrer LiteStart reproduit la disposition
  de Windows 11 mais n'est pas le menu de Microsoft : pas de widgets ni de suggestions en ligne (voulu).
- Compact OS : quelques % de CPU en plus au chargement des fichiers système ; négligeable sur un PC récent.
  Hibernation coupée = « démarrage rapide » indisponible (démarrage à froid un peu plus long).
- Pilotes : figés à la date du build (NVIDIA 621.47, Intel 24.70/24.80) ; Windows Update et l'outil NVIDIA
  proposent les suivants. Si la clé est retirée avant la fin, Windows Update installe des pilotes plus anciens.
- Spotify se met à jour seul ; après une mise à jour, si les thèmes ou le Marketplace disparaissent :
  `spicetify backup apply` (ou `spicetify restore backup apply` en cas d'erreur).
- Spotify, Spicetify et Claude Code ne sont installés que pour le premier compte ; pour un autre compte :
  installeurs officiels (ou `winget install Spotify.Spotify`, puis Spicetify et Claude Code depuis leurs sites).
- Le support fait ~7 Go : il faut une clé de 8 Go (un DVD simple couche de 4,7 Go ne suffit plus).
- TaskbarX (dernier développement en 2022) est un logiciel tiers ; il se désinstalle depuis « Applications ».
  LiteStart se retire en supprimant la tâche `Win10Lite\LiteStart` et le dossier `C:\Program Files\LiteStart`.

## Test

`test/` contient le banc de test : `build-testkit.sh` génère une clé USB virtuelle avec un fichier de
réponses 100 % automatique (pour la VM uniquement) et un **mod Windhawk témoin** (`selftest-mod/`)
compilé avec la même chaîne LLVM-MinGW que Windhawk ; `vm.sh` pilote QEMU (UEFI, sans KVM).
Le rapport du dernier test est dans `test/RAPPORT-TEST.md`.
