# Cristal — interface façon iOS pour Huawei P30 (Android 10 / EMUI)

Code : `cristal/` (Kotlin + Jetpack Compose). Compilation : `.github/workflows/cristal.yml`.
Une release GitHub est publiée quand un commit contient `[publier etape-N]`.
Lien permanent vers la dernière version : https://github.com/zfrcf/cheat-rivals-kiciahook/releases/latest/download/Cristal.apk

## Fait

### Étape 1 — Launcher (2/12/2026)
- [x] Projet Android (minSdk 29, targetSdk 28 volontaire, compileSdk 35), build release R8, police libre Inter (OFL)
- [x] Grille paginée + points + dock 4 apps, disposition persistée (JSON), nouvelles apps ajoutées en fin
- [x] Dossiers (fusion par glisser, renommage, pagination 3×3, sortie d'une app par glisser)
- [x] Mode jiggle, glisser-déposer (réordonnancement, dock, changement de page par les bords, création de page)
- [x] Menu contextuel (raccourcis d'app, infos, retirer, supprimer)
- [x] Widgets intégrés (horloge, calendrier, batterie, suggestions) en 3 tailles + widgets Android (AppWidgetHost)
- [x] Bibliothèque d'apps par catégories + recherche
- [x] Recherche « Spotlight » (apps, réglages, calculatrice, web)
- [x] Pastilles de notifications (service d'écoute des notifications)
- [x] Fonds d'écran originaux clair/sombre, photo perso, application au fond Android
- [x] Packs d'icônes (Cristal, formes d'origine, packs Nova/ADW), styles clair/sombre/teinté
- [x] Assistant de premier lancement (8 étapes dont EMUI : lancement d'apps, verrouillage multitâche)
- [x] Réglages : grille, icônes, apparence, fond, modules, « Revenir à EMUI »

### Étape 2 — Centre de contrôle et notifications (2/12/2026)
- [x] Service d'accessibilité (aucune lecture de contenu) avec zones de geste en haut (36 % droite = contrôle, reste = notifications)
- [x] Fenêtres TYPE_ACCESSIBILITY_OVERLAY hébergeant Compose (cycle de vie maison), suivi du doigt, ressort à l'ouverture/fermeture
- [x] Centre de contrôle : connectivité, lecteur multimédia (MediaSession), rotation, Ne pas déranger, mode sombre, réglages, curseurs luminosité/volume, lampe, minuteur, calculatrice, appareil photo
- [x] Centre de notifications : horloge, notifications groupées/empilées, dépliage, balayage pour effacer, ouverture de l'action, lampe/appareil photo

### Étape 3 — Écran de verrouillage (2/12/2026)
- [x] Activité `showWhenLocked` lancée à l'extinction de l'écran (exemption « affichage par-dessus »), retirée pendant les appels
- [x] Horloge, date, cadenas, complications batterie/alarme, lecteur, notifications (toucher = déverrouiller puis ouvrir)
- [x] Lampe, appareil photo sécurisé, balayage vers le haut → `requestDismissKeyguard` (code/empreinte EMUI)

### Étape 4 — Dynamic Island et gestes (2/12/2026)
- [x] Îlot (fenêtre WRAP_CONTENT en haut au centre) : musique, minuteur (notification à chronomètre), appels (état téléphonique + actions de la notification d'appel), charge
- [x] Barre d'accueil (vue native, gestes accueil / maintien = multitâche / latéral = changer d'app), historique des apps via les événements d'accessibilité
- [x] Multitâche en cartes (icône + nom), fermeture par glissement (killBackgroundProcesses)
- [x] Barre d'état dessinée (heure, signal, Wi-Fi, batterie) sur l'accueil et l'écran verrouillé

### Étape 5 — Correctifs EMUI + nouvelles fonctions (2/12/2026)
Premier test réel via PhonePilot (sans capture d'écran : Shizuku inactif, uniquement l'arbre d'interface).
- [x] Constaté : l'accueil Cristal s'affiche, pastilles OK ; « Choisir Cristal » sans effet ; un glisser depuis le haut faisait planter Cristal et EMUI remettait Huawei Home par défaut
- [x] Cause lue dans le journal ajouté (`Android/data/app.cristal.launcher/files/plantages.txt`) : `MonotonicFrameClock` absent (Animatable animé dans un MainScope) → scope `AndroidUiDispatcher.Main`
- [x] Rôle HOME demandé via startActivityForResult + repli « Applications par défaut »
- [x] Vue « Aujourd'hui », widgets Météo (Open-Meteo), Photos, Notes, événements dans Calendrier, contacts dans la recherche

## À faire
- [ ] Retester sur le P30 : centre de contrôle, centre de notifications, écran verrouillé, îlot (position par rapport à l'encoche), fluidité
- [ ] Masquer de l'accueil les apps système inutiles (vérificateurs Android…)
- [ ] Mode veille (StandBy), météo sur l'écran verrouillé
- [ ] Tester chaque étape sur le vrai P30 (aucun test sur l'appareil à ce jour)

## Limites rencontrées / choix
- **Signature** : l'accès aux secrets GitHub est refusé depuis la session cloud. L'APK est signé avec une clé « dev » versionnée (`cristal/signing/`), publique : n'importe qui pourrait signer un APK « Cristal ». N'installez Cristal que depuis les releases de ce dépôt. Pour durcir : ajouter les secrets `CRISTAL_KEYSTORE_B64` et `CRISTAL_KEYSTORE_PASSWORD` (le workflow les utilise automatiquement) — il faudra alors désinstaller/réinstaller une fois.
- **targetSdk 28** : seul moyen pour une app hors Play Store d'allumer/couper le Wi-Fi sur Android 10 (étape 2).
- **Flou** : Android 10 n'a pas de flou temps réel (API 31+). Dossiers, recherche et menus utilisent des fonds translucides et le fond d'écran redessiné.
- **Widgets Android** : un appui long sur un widget Android n'ouvre pas toujours le menu (le widget capte le geste) ; utiliser l'appui long sur le fond pour passer en mode édition.
- **Barre d'état** : à l'étape 1, c'est encore celle d'EMUI (icônes blanches).
- **Données mobiles / mode avion** : non modifiables par une app non système → le centre de contrôle ouvrira le réglage correspondant.
- **Écran de verrouillage** : impossible de remplacer le verrouillage sécurisé d'Android ; Cristal s'affichera par-dessus et le déverrouillage passera par le code/empreinte d'EMUI.
- **Multitâche** : les miniatures des apps ne sont pas accessibles sans droits système → cartes avec icône et nom.
