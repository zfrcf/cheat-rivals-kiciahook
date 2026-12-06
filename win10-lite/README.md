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
| Look Windows 11 | Thème sombre (appliqué à chaque nouveau compte), fond d'écran original « bloom », barre des tâches **centrée avec le bouton Démarrer au centre** (icône originale ; bouton d'origine masqué par TaskbarX), menu Démarrer **Open-Shell** avec le skin maison **« Win10 Lite 11 »** (sombre, coins arrondis, liseré fin, sélection translucide) **centré au-dessus de la barre** et décollé de 12 px, Explorateur ouvert sur « Ce PC », extensions visibles |
| Toutes les applis fonctionnent | **.NET Framework 3.5** (sources du support officiel), **Visual C++ 2005 → 2022** (x86 + x64) et **DirectX 9** (juin 2010) préinstallés ; Microsoft Store, App Installer (winget), WordPad, Paint et codecs conservés |
| Plus de stockage | **Compact OS** (système compressé, 2 à 4 Go), pas de fichier d'hibernation, pas de stockage réservé (~7 Go), installeurs supprimés après usage, Assistant de stockage actif |
| Plus de RAM | SysMain (préchargement), Windows Insider et Fax désactivés, indexation Windows Search en manuel, Edge sans démarrage anticipé ni arrière-plan, pas d'enregistrement vidéo de jeu en tâche de fond |
| Windhawk | Installé à la 1ʳᵉ session, démarré en icône de notification, **fichier hosts intact** (le serveur de symboles `msdl.microsoft.com` dont dépendent les mods reste joignable), explorer/Start/ShellExperienceHost non modifiés |
| Conservé | Windows Update, Microsoft Store, Edge, Defender, Photos, Calculatrice, Capture d'écran, Pense-bêtes, Films & TV, Xbox Game Bar et composants Xbox nécessaires aux jeux |

L'installation reste **interactive sur les points sensibles** : clé/édition, **choix du disque** (aucun
effacement automatique) et nom du compte local. Tout le reste est automatique.

## Installer

1. Copier l'ISO sur une clé USB avec [Rufus](https://rufus.ie) (schéma GPT/UEFI) ou [Ventoy](https://ventoy.net).
2. Démarrer dessus, choisir l'édition correspondant à **votre licence** (aucune activation n'est incluse).
3. Open-Shell, TaskbarX et les runtimes s'installent pendant l'installation de Windows ; à la première session,
   Windhawk s'installe (hors ligne) et le menu Démarrer s'ouvre et se referme une fois pour mesurer sa largeur et se centrer.
4. Vérification : `powershell -ExecutionPolicy Bypass -File C:\Windows\Setup\Scripts\SelfTest.ps1`
   (rapport dans `C:\Windows\Setup\Scripts\SelfTest-manuel.txt`).

## Reconstruire l'ISO (Linux)

```bash
sudo apt install wimtools genisoimage python3-pil python3-numpy mtools dosfstools
./build.sh /chemin/travail      # ~25 Go libres, 30-60 min ; sortie : out/Win10Lite_22H2_FR_x64.iso
```

Tout est paramétrable sans toucher aux scripts : `config/appx-remove.txt` (applis retirées),
`config/capabilities-remove.txt`, `payload/Scripts/machine.reg` et `defaultuser.reg` (réglages),
`payload/Scripts/taskbarx-args.txt` (barre des tâches). Les téléchargements sont épinglés par empreinte
dans `downloads.lock`.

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
- Le « look Windows 11 » est une approximation : pas de coins arrondis ni de Mica (impossible sous le
  moteur graphique de Windows 10), menu Démarrer Open-Shell (disposition Windows 7 habillée en Windows 11) et non
  le vrai menu Windows 11 (grille d'applis épinglées + recommandations), qui n'existe pas sous Windows 10.
- Compact OS : quelques % de CPU en plus au chargement des fichiers système ; négligeable sur un PC récent.
  Hibernation coupée = « démarrage rapide » indisponible (démarrage à froid un peu plus long).
- TaskbarX (dernier développement en 2022) et Open-Shell sont des logiciels tiers ; ils se désinstallent
  normalement depuis « Applications ».

## Test

`test/` contient le banc de test : `build-testkit.sh` génère une clé USB virtuelle avec un fichier de
réponses 100 % automatique (pour la VM uniquement) et un **mod Windhawk témoin** (`selftest-mod/`)
compilé avec la même chaîne LLVM-MinGW que Windhawk ; `vm.sh` pilote QEMU (UEFI, sans KVM).
Le rapport du dernier test est dans `test/RAPPORT-TEST.md`.
